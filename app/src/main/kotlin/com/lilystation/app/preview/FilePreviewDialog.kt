package com.lilystation.app.preview

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.os.ParcelFileDescriptor
import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.lilystation.app.engine.ArchiveEngine
import com.lilystation.app.engine.ArchiveEntryInfo
import com.lilystation.app.engine.ChecksumEngine
import com.lilystation.app.util.AndroidFileIntents
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.Locale
import kotlin.math.roundToInt

private const val MAX_TEXT_PREVIEW_BYTES = 512 * 1024

private enum class PreviewKind {
    IMAGE,
    AUDIO,
    PDF,
    TEXT,
    ARCHIVE,
    APK,
    VIDEO,
    BINARY,
}

/**
 * Full-screen Material 3 built-in preview dialog supporting images, audio, PDFs, text/code,
 * multi-format archives, APKs, videos (metadata + thumbnail), and generic binary files.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilePreviewDialog(
    file: File,
    onDismiss: () -> Unit,
    onOpenExternal: ((File) -> Unit)? = null,
    onShare: ((File) -> Unit)? = null,
    onShowDetails: (File) -> Unit = {},
    onExtractRequest: (File) -> Unit = {},
) {
    val context = LocalContext.current
    val openHandler: (File) -> Unit = { target ->
        if (onOpenExternal != null) onOpenExternal(target) else AndroidFileIntents.openFile(context, target)
    }
    val shareHandler: (File) -> Unit = { target ->
        if (onShare != null) onShare(target) else AndroidFileIntents.shareFiles(context, listOf(target))
    }
    val kind = remember(file) { classifyPreviewKind(file) }
    val sizeLabel = remember(file) { previewFormatBytes(file.length()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        navigationIcon = {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close preview")
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = file.name.ifEmpty { file.absolutePath },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "$sizeLabel · ${kindLabel(kind)}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        actions = {
                            IconButton(onClick = { onShowDetails(file) }) {
                                Icon(Icons.Rounded.Info, contentDescription = "Details")
                            }
                            IconButton(onClick = { shareHandler(file) }) {
                                Icon(Icons.Rounded.Share, contentDescription = "Share")
                            }
                            IconButton(onClick = { openHandler(file) }) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open with")
                            }
                        },
                    )
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    when (kind) {
                        PreviewKind.IMAGE -> ImagePreviewPane(file = file, onOpenExternal = { openHandler(file) })
                        PreviewKind.AUDIO -> AudioPreviewPane(file = file)
                        PreviewKind.PDF -> PdfPreviewPane(file = file, onOpenExternal = { openHandler(file) })
                        PreviewKind.TEXT -> TextPreviewPane(file = file)
                        PreviewKind.ARCHIVE -> ArchivePreviewPane(
                            file = file,
                            onExtractRequest = { onExtractRequest(file) },
                        )
                        PreviewKind.APK -> ApkPreviewPane(file = file)
                        PreviewKind.VIDEO -> VideoPreviewPane(file = file, onPlayExternal = { openHandler(file) })
                        PreviewKind.BINARY -> FallbackPreviewPane(file = file, onOpenExternal = { openHandler(file) })
                    }
                }
            }
        }
    }
}

private fun classifyPreviewKind(file: File): PreviewKind {
    val name = file.name.lowercase(Locale.ROOT)
    val ext = name.substringAfterLast('.', "")
    return when {
        ext in ThumbnailCache.imageExtensions -> PreviewKind.IMAGE
        ext in ThumbnailCache.videoExtensions -> PreviewKind.VIDEO
        ext in setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "opus", "wma", "amr", "mid") -> PreviewKind.AUDIO
        ext == "pdf" -> PreviewKind.PDF
        ext == "apk" -> PreviewKind.APK
        isArchiveFileName(name) || name.endsWith(".tar.bz2") || name.endsWith(".tbz2") -> PreviewKind.ARCHIVE
        ext in PREVIEW_TEXT_EXTENSIONS || file.name in setOf("README", "LICENSE", "Makefile", "Dockerfile") -> PreviewKind.TEXT
        else -> PreviewKind.BINARY
    }
}

private fun kindLabel(kind: PreviewKind): String = when (kind) {
    PreviewKind.IMAGE -> "Image"
    PreviewKind.AUDIO -> "Audio"
    PreviewKind.PDF -> "PDF Document"
    PreviewKind.TEXT -> "Text"
    PreviewKind.ARCHIVE -> "Archive"
    PreviewKind.APK -> "Android Package"
    PreviewKind.VIDEO -> "Video"
    PreviewKind.BINARY -> "File"
}

// ---------------------------------------------------------------- Image Preview

@Composable
private fun ImagePreviewPane(file: File, onOpenExternal: () -> Unit) {
    var bitmap by remember(file) { mutableStateOf<ImageBitmap?>(null) }
    var bounds by remember(file) { mutableStateOf<Pair<Int, Int>?>(null) }
    var loading by remember(file) { mutableStateOf(true) }

    var scale by remember(file) { mutableFloatStateOf(1f) }
    var offset by remember(file) { mutableStateOf(Offset.Zero) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(file) {
        loading = true
        bounds = ThumbnailCache.imageBounds(file)
        bitmap = ThumbnailCache.loadSampledImage(file, maxPx = 2048)
        loading = false
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.92f))
            .onSizeChanged { boxSize = it },
        contentAlignment = Alignment.Center,
    ) {
        when {
            loading -> CircularProgressIndicator()
            bitmap == null -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(24.dp),
            ) {
                Text(
                    "Unable to decode this image format.",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyLarge,
                )
                FilledTonalButton(onClick = onOpenExternal) {
                    Text("Open With External App")
                }
            }
            else -> {
                val img = bitmap!!
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(file) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1.05f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        scale = 2.5f
                                    }
                                },
                            )
                        }
                        .pointerInput(file) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(1f, 6f)
                                val maxX = ((boxSize.width * (newScale - 1f)) / 2f).coerceAtLeast(0f)
                                val maxY = ((boxSize.height * (newScale - 1f)) / 2f).coerceAtLeast(0f)
                                val nextOffset = if (newScale <= 1.01f) {
                                    Offset.Zero
                                } else {
                                    Offset(
                                        x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                        y = (offset.y + pan.y).coerceIn(-maxY, maxY),
                                    )
                                }
                                scale = newScale
                                offset = nextOffset
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = img,
                        contentDescription = file.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            },
                    )
                }

                // Bottom resolution + zoom pill
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(16.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val res = bounds?.let { "${it.first} × ${it.second} px" } ?: "${img.width} × ${img.height}"
                        Text(res, style = MaterialTheme.typography.labelMedium)
                        Text("·", style = MaterialTheme.typography.labelMedium)
                        Text(previewFormatBytes(file.length()), style = MaterialTheme.typography.labelMedium)
                        Text("·", style = MaterialTheme.typography.labelMedium)
                        Text("${(scale * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                        if (scale > 1.05f) {
                            TextButton(
                                onClick = {
                                    scale = 1f
                                    offset = Offset.Zero
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            ) {
                                Icon(Icons.Rounded.ZoomOutMap, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Reset")
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Audio Preview

private data class AudioMeta(
    val title: String?,
    val artist: String?,
    val album: String?,
    val durationMs: Long,
)

@Composable
private fun AudioPreviewPane(file: File) {
    var mediaPlayer by remember(file) { mutableStateOf<MediaPlayer?>(null) }
    var prepared by remember(file) { mutableStateOf(false) }
    var isPlaying by remember(file) { mutableStateOf(false) }
    var durationMs by remember(file) { mutableIntStateOf(0) }
    var positionMs by remember(file) { mutableIntStateOf(0) }
    var isSeeking by remember(file) { mutableStateOf(false) }
    var seekDraft by remember(file) { mutableFloatStateOf(0f) }
    var errorMsg by remember(file) { mutableStateOf<String?>(null) }
    var meta by remember(file) { mutableStateOf<AudioMeta?>(null) }

    LaunchedEffect(file) {
        meta = withContext(Dispatchers.IO) {
            val mmr = MediaMetadataRetriever()
            try {
                mmr.setDataSource(file.absolutePath)
                AudioMeta(
                    title = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() },
                    artist = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() },
                    album = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() },
                    durationMs = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L,
                )
            } catch (_: Throwable) {
                null
            } finally {
                runCatching { mmr.release() }
            }
        }
    }

    DisposableEffect(file) {
        val player = MediaPlayer()
        mediaPlayer = player
        runCatching {
            player.setDataSource(file.absolutePath)
            player.setOnPreparedListener { mp ->
                durationMs = mp.duration.coerceAtLeast(0)
                prepared = true
            }
            player.setOnCompletionListener {
                isPlaying = false
                positionMs = durationMs
            }
            player.setOnErrorListener { _, what, extra ->
                errorMsg = "Playback error ($what/$extra)"
                isPlaying = false
                true
            }
            player.prepareAsync()
        }.onFailure {
            errorMsg = it.message ?: "Unable to open audio stream"
        }

        onDispose {
            mediaPlayer = null
            runCatching { if (player.isPlaying) player.stop() }
            runCatching { player.release() }
        }
    }

    LaunchedEffect(isPlaying, prepared) {
        while (isActive && isPlaying && prepared) {
            val current = runCatching { mediaPlayer?.currentPosition ?: positionMs }.getOrDefault(positionMs)
            if (!isSeeking) positionMs = current
            delay(200L)
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "audioSpin")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart),
        label = "discRotation",
    )
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "discPulse",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .size(116.dp)
                        .graphicsLayer {
                            if (isPlaying) {
                                rotationZ = spinAngle
                                scaleX = pulseScale
                                scaleY = pulseScale
                            }
                        },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            modifier = Modifier.size(54.dp),
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = meta?.title ?: file.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val sub = listOfNotNull(meta?.artist, meta?.album).joinToString(" · ")
                    if (sub.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    val totalMs = durationMs.takeIf { it > 0 } ?: (meta?.durationMs?.toInt() ?: 0)
                    val displayPos = if (isSeeking) seekDraft else positionMs.toFloat()

                    Column(Modifier.fillMaxWidth()) {
                        Slider(
                            value = displayPos.coerceIn(0f, totalMs.coerceAtLeast(1).toFloat()),
                            onValueChange = {
                                isSeeking = true
                                seekDraft = it
                            },
                            onValueChangeFinished = {
                                val target = seekDraft.roundToInt()
                                runCatching { mediaPlayer?.seekTo(target) }
                                positionMs = target
                                isSeeking = false
                            },
                            enabled = prepared && totalMs > 0,
                            valueRange = 0f..totalMs.coerceAtLeast(1).toFloat(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                previewFormatDuration(displayPos.toLong()),
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = FontFamily.Monospace,
                            )
                            Text(
                                previewFormatDuration(totalMs.toLong()),
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            enabled = prepared,
                            onClick = {
                                val target = (positionMs - 10_000).coerceAtLeast(0)
                                runCatching { mediaPlayer?.seekTo(target) }
                                positionMs = target
                            },
                        ) {
                            Icon(Icons.Rounded.Replay10, contentDescription = "Rewind 10s")
                        }

                        FilledIconButton(
                            enabled = prepared,
                            onClick = {
                                val mp = mediaPlayer ?: return@FilledIconButton
                                if (isPlaying) {
                                    runCatching { mp.pause() }
                                    isPlaying = false
                                } else {
                                    runCatching { mp.start() }
                                    isPlaying = true
                                }
                            },
                            modifier = Modifier.size(60.dp),
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                modifier = Modifier.size(32.dp),
                            )
                        }

                        IconButton(
                            enabled = prepared,
                            onClick = {
                                val target = (positionMs + 10_000).coerceAtMost(totalMs.coerceAtLeast(0))
                                runCatching { mediaPlayer?.seekTo(target) }
                                positionMs = target
                            },
                        ) {
                            Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10s")
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- PDF Preview

private class PdfHolder(
    val pfd: ParcelFileDescriptor,
    val renderer: PdfRenderer,
) {
    val lock = Any()
    @Volatile
    var closed = false

    fun renderPage(index: Int, targetWidthPx: Int): Bitmap? = synchronized(lock) {
        if (closed || index !in 0 until renderer.pageCount) return null
        var page: PdfRenderer.Page? = null
        try {
            page = renderer.openPage(index)
            val width = targetWidthPx.coerceIn(720, 2048)
            val height = ((page.height.toFloat() / page.width.coerceAtLeast(1)) * width)
                .roundToInt()
                .coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(android.graphics.Color.WHITE)
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bmp
        } finally {
            runCatching { page?.close() }
        }
    }

    fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            runCatching { renderer.close() }
            runCatching { pfd.close() }
        }
    }
}

@Composable
private fun PdfPreviewPane(file: File, onOpenExternal: () -> Unit) {
    var holder by remember(file) { mutableStateOf<PdfHolder?>(null) }
    var pageCount by remember(file) { mutableIntStateOf(0) }
    var currentPage by remember(file) { mutableIntStateOf(0) }
    var pageBitmap by remember(file) { mutableStateOf<ImageBitmap?>(null) }
    var errorMsg by remember(file) { mutableStateOf<String?>(null) }
    var rendering by remember(file) { mutableStateOf(true) }

    var scale by remember(file, currentPage) { mutableFloatStateOf(1f) }
    var offset by remember(file, currentPage) { mutableStateOf(Offset.Zero) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    DisposableEffect(file) {
        var created: PdfHolder? = null
        runCatching {
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            created = PdfHolder(pfd, renderer)
            holder = created
            pageCount = renderer.pageCount
            if (renderer.pageCount <= 0) errorMsg = "PDF has no pages"
        }.onFailure {
            errorMsg = it.message ?: "Unable to open PDF (encrypted or corrupt)"
            rendering = false
        }

        onDispose {
            holder = null
            created?.close()
        }
    }

    LaunchedEffect(holder, currentPage) {
        val activeHolder = holder ?: return@LaunchedEffect
        if (pageCount <= 0) {
            rendering = false
            return@LaunchedEffect
        }
        rendering = true
        val bmp = withContext(Dispatchers.IO) {
            runCatching { activeHolder.renderPage(currentPage, 1600) }.getOrNull()
        }
        pageBitmap = bmp?.asImageBitmap()
        rendering = false
    }

    Column(Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .onSizeChanged { boxSize = it },
            contentAlignment = Alignment.Center,
        ) {
            when {
                errorMsg != null -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(24.dp),
                ) {
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                    FilledTonalButton(onClick = onOpenExternal) {
                        Text("Open in PDF App")
                    }
                }
                rendering && pageBitmap == null -> CircularProgressIndicator()
                pageBitmap != null -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(file, currentPage) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1.05f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        scale = 2.2f
                                    }
                                },
                            )
                        }
                        .pointerInput(file, currentPage) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val newScale = (scale * zoom).coerceIn(1f, 5f)
                                val maxX = ((boxSize.width * (newScale - 1f)) / 2f).coerceAtLeast(0f)
                                val maxY = ((boxSize.height * (newScale - 1f)) / 2f).coerceAtLeast(0f)
                                scale = newScale
                                offset = if (newScale <= 1.01f) {
                                    Offset.Zero
                                } else {
                                    Offset(
                                        x = (offset.x + pan.x).coerceIn(-maxX, maxX),
                                        y = (offset.y + pan.y).coerceIn(-maxY, maxY),
                                    )
                                }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = pageBitmap!!,
                        contentDescription = "Page ${currentPage + 1}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(12.dp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            },
                    )
                    if (rendering) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(16.dp)
                                .size(24.dp),
                            strokeWidth = 2.dp,
                        )
                    }
                }
            }
        }

        if (pageCount > 0) {
            Surface(tonalElevation = 3.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FilledTonalButton(
                        enabled = currentPage > 0,
                        onClick = { currentPage = (currentPage - 1).coerceAtLeast(0) },
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Prev")
                    }
                    Text(
                        text = "${currentPage + 1} / $pageCount",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FilledTonalButton(
                        enabled = currentPage < pageCount - 1,
                        onClick = { currentPage = (currentPage + 1).coerceAtMost(pageCount - 1) },
                    ) {
                        Text("Next")
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = null)
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Text / Code Preview

private data class TextPayload(
    val text: String,
    val lineCount: Int,
    val charCount: Int,
    val truncated: Boolean,
    val totalBytes: Long,
)

@Composable
private fun TextPreviewPane(file: File) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var payload by remember(file) { mutableStateOf<TextPayload?>(null) }
    var errorMsg by remember(file) { mutableStateOf<String?>(null) }

    LaunchedEffect(file) {
        payload = null
        errorMsg = null
        try {
            payload = withContext(Dispatchers.IO) {
                val total = file.length()
                val readCap = total.coerceAtMost(MAX_TEXT_PREVIEW_BYTES.toLong()).toInt()
                val buf = ByteArray(readCap)
                var readTotal = 0
                FileInputStream(file).use { input ->
                    while (readTotal < readCap) {
                        val n = input.read(buf, readTotal, readCap - readTotal)
                        if (n <= 0) break
                        readTotal += n
                    }
                }
                val text = String(buf, 0, readTotal, Charsets.UTF_8)
                val lines = if (text.isEmpty()) 0 else text.count { it == '\n' } + 1
                TextPayload(
                    text = text,
                    lineCount = lines,
                    charCount = text.length,
                    truncated = total > MAX_TEXT_PREVIEW_BYTES.toLong(),
                    totalBytes = total,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            errorMsg = t.message ?: "Unable to read text file"
        }
    }

    when {
        errorMsg != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(errorMsg!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(24.dp))
        }
        payload == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        else -> {
            val data = payload!!
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${data.lineCount} lines · ${data.charCount} chars",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FilledTonalButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(data.text))
                            Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                        },
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy All")
                    }
                }

                if (data.truncated) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                    ) {
                        Text(
                            text = "Preview truncated at 512 KB (total ${previewFormatBytes(data.totalBytes)}).",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }

                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.weight(1f),
                ) {
                    SelectionContainer {
                        Text(
                            text = data.text.ifEmpty { "(empty file)" },
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp),
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Archive Preview

@Composable
private fun ArchivePreviewPane(
    file: File,
    onExtractRequest: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var loading by remember(file) { mutableStateOf(true) }
    var entries by remember(file) { mutableStateOf<List<ArchiveEntryInfo>>(emptyList()) }
    var errorMsg by remember(file) { mutableStateOf<String?>(null) }
    var password by remember(file) { mutableStateOf("") }
    var needsPassword by remember(file) { mutableStateOf(false) }

    suspend fun load(pwd: String?) {
        loading = true
        errorMsg = null
        val res = withContext(Dispatchers.IO) {
            ArchiveEngine.listEntries(file, pwd?.takeIf { it.isNotEmpty() })
        }
        res.onSuccess {
            entries = it
            needsPassword = false
        }.onFailure { err ->
            val msg = err.message ?: "Failed to inspect archive"
            errorMsg = msg
            if (msg.contains("password", ignoreCase = true) || msg.contains("encrypt", ignoreCase = true)) {
                needsPassword = true
            }
        }
        loading = false
    }

    LaunchedEffect(file) { load(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    val fileCount = entries.count { !it.isDirectory }
                    val dirCount = entries.count { it.isDirectory }
                    val uncompressed = entries.sumOf { it.sizeBytes.coerceAtLeast(0L) }
                    Text(
                        text = if (loading) "Inspecting archive…" else "$fileCount files, $dirCount folders",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (!loading && errorMsg == null) {
                        Text(
                            text = "Uncompressed: ${previewFormatBytes(uncompressed)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Button(onClick = onExtractRequest) {
                    Icon(Icons.Rounded.Unarchive, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Extract…")
                }
            }
        }

        if (needsPassword) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Archive password") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.weight(1f),
                )
                FilledTonalButton(onClick = { scope.launch { load(password) } }) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Unlock")
                }
            }
        }

        when {
            loading -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            errorMsg != null -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    text = errorMsg!!,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(16.dp),
                )
            }
            entries.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("Archive is empty", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            else -> LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(entries, key = { index, entry -> "$index:${entry.isDirectory}:${entry.path}" }) { _, entry ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (entry.isDirectory) Icons.Rounded.Folder else Icons.Rounded.InsertDriveFile,
                                contentDescription = null,
                                tint = if (entry.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = entry.path,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!entry.isDirectory) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = previewFormatBytes(entry.sizeBytes.coerceAtLeast(0L)),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- APK Preview

@Composable
private fun ApkPreviewPane(file: File) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var loading by remember(file) { mutableStateOf(true) }
    var meta by remember(file) { mutableStateOf<ApkMetadata?>(null) }
    var sha256 by remember(file) { mutableStateOf<String?>(null) }

    LaunchedEffect(file) {
        loading = true
        meta = ThumbnailCache.inspectApk(context, file)
        sha256 = withContext(Dispatchers.IO) { runCatching { ChecksumEngine.sha256(file) }.getOrNull() }
        loading = false
    }

    if (loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val icon = meta?.icon
                if (icon != null) {
                    Image(
                        bitmap = icon,
                        contentDescription = meta?.appLabel ?: file.name,
                        modifier = Modifier
                            .size(88.dp)
                            .clip(MaterialTheme.shapes.large),
                    )
                } else {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.size(88.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Android, contentDescription = null, modifier = Modifier.size(44.dp))
                        }
                    }
                }

                Text(
                    text = meta?.appLabel ?: file.name,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )

                if (meta != null) {
                    val m = meta!!
                    Text(
                        text = m.packageName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    HorizontalDivider()
                    ApkMetaLine("Version", "${m.versionName} (${m.versionCode})")
                    ApkMetaLine("SDK Target", "minSdk ${m.minSdk} · targetSdk ${m.targetSdk}")
                } else {
                    Text(
                        "Package metadata unavailable (split or corrupt APK).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                }

                ApkMetaLine("File Size", previewFormatBytes(file.length()))

                if (sha256 != null) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("SHA-256", style = MaterialTheme.typography.labelMedium)
                                SelectionContainer {
                                    Text(sha256!!, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                                }
                            }
                            IconButton(onClick = {
                                clipboard.setText(AnnotatedString(sha256!!))
                                Toast.makeText(context, "SHA-256 copied", Toast.LENGTH_SHORT).show()
                            }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy SHA-256")
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = { AndroidFileIntents.installApk(context, file) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.InstallMobile, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Install APK")
                }
            }
        }
    }
}

@Composable
private fun ApkMetaLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

// ---------------------------------------------------------------- Video & Fallback

private data class VideoMeta(
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val mimeType: String?,
)

@Composable
private fun VideoPreviewPane(file: File, onPlayExternal: () -> Unit) {
    val context = LocalContext.current
    var thumb by remember(file) { mutableStateOf<ImageBitmap?>(null) }
    var meta by remember(file) { mutableStateOf<VideoMeta?>(null) }
    var loading by remember(file) { mutableStateOf(true) }

    LaunchedEffect(file) {
        loading = true
        thumb = ThumbnailCache.loadThumbnail(context, file, targetPx = 720)
        meta = withContext(Dispatchers.IO) {
            val mmr = MediaMetadataRetriever()
            try {
                mmr.setDataSource(file.absolutePath)
                VideoMeta(
                    durationMs = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L,
                    width = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0,
                    height = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0,
                    mimeType = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE),
                )
            } catch (_: Throwable) {
                null
            } finally {
                runCatching { mmr.release() }
            }
        }
        loading = false
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(MaterialTheme.shapes.large)
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    if (thumb != null) {
                        Image(
                            bitmap = thumb!!,
                            contentDescription = file.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else if (loading) {
                        CircularProgressIndicator()
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.6f),
                        contentColor = Color.White,
                        onClick = onPlayExternal,
                        modifier = Modifier.size(64.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play video", modifier = Modifier.size(36.dp))
                        }
                    }
                }

                val infoParts = buildList {
                    meta?.takeIf { it.durationMs > 0 }?.let { add(previewFormatDuration(it.durationMs)) }
                    meta?.takeIf { it.width > 0 && it.height > 0 }?.let { add("${it.width}×${it.height}") }
                    add(previewFormatBytes(file.length()))
                    meta?.mimeType?.let { add(it) }
                }
                Text(
                    text = infoParts.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Button(onClick = onPlayExternal, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Play in Video Player")
                }
            }
        }
    }
}

@Composable
private fun FallbackPreviewPane(file: File, onOpenExternal: () -> Unit) {
    val category = remember(file) { previewCategoryOf(file) }
    val mime = remember(file) { AndroidFileIntents.getMimeType(file) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(72.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = previewCategoryIcon(category),
                            contentDescription = null,
                            modifier = Modifier.size(38.dp),
                        )
                    }
                }

                Text(
                    text = file.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "${previewFormatBytes(file.length())} · $mime",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Modified ${previewFormatDate(file.lastModified())}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(Modifier.height(4.dp))
                Button(onClick = onOpenExternal, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Open With…")
                }
            }
        }
    }
}
