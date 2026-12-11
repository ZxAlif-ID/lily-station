package com.lilystation.app.preview

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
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
import androidx.compose.ui.zIndex
import androidx.media3.common.Player
import com.lilystation.app.engine.ArchiveEngine
import com.lilystation.app.engine.ArchiveEntryInfo
import com.lilystation.app.engine.ChecksumEngine
import com.lilystation.app.engine.FavoritesStore
import com.lilystation.app.engine.SplitApkInstallerEngine
import com.lilystation.app.engine.SplitInstallState
import com.lilystation.app.util.AndroidFileIntents
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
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
    audioQueue: List<File> = emptyList(),
    sessionFiles: List<File> = emptyList(),
    initialSessionIndex: Int = 0,
    onDismiss: () -> Unit,
    onOpenExternal: ((File) -> Unit)? = null,
    onShare: ((File) -> Unit)? = null,
    onShowDetails: (File) -> Unit = {},
    onExtractRequest: (File) -> Unit = {},
    onToggleFavorite: ((File) -> Unit)? = null,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val favorites by FavoritesStore.favorites.collectAsState()
    val openHandler: (File) -> Unit = { target ->
        if (onOpenExternal != null) onOpenExternal(target) else AndroidFileIntents.openFile(context, target)
    }
    val shareHandler: (File) -> Unit = { target ->
        if (onShare != null) onShare(target) else AndroidFileIntents.shareFiles(context, listOf(target))
    }

    val effectiveSessionFiles = remember(sessionFiles, file.absolutePath) {
        if (sessionFiles.isNotEmpty()) sessionFiles else listOf(file)
    }
    val isSessionPager = effectiveSessionFiles.size > 1
    val safeInitialPage = initialSessionIndex.coerceIn(0, effectiveSessionFiles.lastIndex)
    val sessionPagerState = rememberPagerState(initialPage = safeInitialPage) { effectiveSessionFiles.size }
    val currentPageFile = effectiveSessionFiles.getOrNull(sessionPagerState.currentPage) ?: file

    val kind = remember(currentPageFile.absolutePath) { classifyPreviewKind(currentPageFile) }
    val globalAudioState by GlobalAudioPlayer.state.collectAsState()
    val activeFile = if (!isSessionPager && kind == PreviewKind.AUDIO) {
        globalAudioState.file ?: currentPageFile
    } else {
        currentPageFile
    }
    var activeFileSize by remember(activeFile.absolutePath) { mutableStateOf(0L) }
    LaunchedEffect(activeFile.absolutePath) {
        activeFileSize = withContext(Dispatchers.IO) { activeFile.length().coerceAtLeast(0L) }
    }
    val sizeLabel = remember(activeFileSize) { previewFormatBytes(activeFileSize) }
    val isCurrentFavorite = remember(favorites, activeFile.absolutePath) {
        favorites.any { it.path == activeFile.absolutePath }
    }
    val headerTitle = if (kind == PreviewKind.AUDIO && globalAudioState.file?.absolutePath == activeFile.absolutePath && globalAudioState.title.isNotBlank()) {
        globalAudioState.title
    } else {
        activeFile.name.ifEmpty { activeFile.absolutePath }
    }
    val pagePrefix = if (isSessionPager) "${sessionPagerState.currentPage + 1}/${effectiveSessionFiles.size} · " else ""
    val headerSubtitle = if (kind == PreviewKind.AUDIO && globalAudioState.file?.absolutePath == activeFile.absolutePath && globalAudioState.qualitySpec.isNotBlank()) {
        "$pagePrefix$sizeLabel · ${globalAudioState.qualitySpec}"
    } else {
        "$pagePrefix$sizeLabel · ${kindLabel(kind)}"
    }

    BackHandler(onBack = onDismiss)

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(10f)
            .pointerInput(Unit) { detectTapGestures {} },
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
                                text = headerTitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = headerSubtitle,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    actions = {
                        if (isSessionPager) {
                            IconButton(
                                onClick = {
                                    val prev = (sessionPagerState.currentPage - 1).coerceAtLeast(0)
                                    scope.launch { sessionPagerState.animateScrollToPage(prev) }
                                },
                                enabled = sessionPagerState.currentPage > 0,
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = "Previous favorite")
                            }
                            IconButton(
                                onClick = {
                                    val next = (sessionPagerState.currentPage + 1).coerceAtMost(effectiveSessionFiles.lastIndex)
                                    scope.launch { sessionPagerState.animateScrollToPage(next) }
                                },
                                enabled = sessionPagerState.currentPage < effectiveSessionFiles.lastIndex,
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = "Next favorite")
                            }
                        }
                        IconButton(
                            onClick = {
                                if (onToggleFavorite != null) {
                                    onToggleFavorite(activeFile)
                                } else {
                                    scope.launch { FavoritesStore.toggle(activeFile) }
                                }
                            },
                        ) {
                            Icon(
                                imageVector = if (isCurrentFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = if (isCurrentFavorite) "Remove from Favorites" else "Add to Favorites",
                                tint = if (isCurrentFavorite) Color(0xFFFFB300) else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { onShowDetails(activeFile) }) {
                            Icon(Icons.Rounded.Info, contentDescription = "Details")
                        }
                        IconButton(onClick = { shareHandler(activeFile) }) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share")
                        }
                        IconButton(onClick = { openHandler(activeFile) }) {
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
                if (isSessionPager) {
                    HorizontalPager(
                        state = sessionPagerState,
                        modifier = Modifier.fillMaxSize(),
                        key = { idx -> effectiveSessionFiles[idx].absolutePath },
                    ) { page ->
                        val pageFile = effectiveSessionFiles[page]
                        val pageKind = remember(pageFile.absolutePath) { classifyPreviewKind(pageFile) }
                        val isActivePage = page == sessionPagerState.currentPage
                        when (pageKind) {
                            PreviewKind.IMAGE -> ImagePreviewPane(file = pageFile, onOpenExternal = { openHandler(pageFile) })
                            PreviewKind.AUDIO -> AudioPreviewPane(
                                file = pageFile,
                                queue = audioQueue,
                                isActivePage = isActivePage,
                                enableCoverSwipe = false,
                                onMinimizeToMiniPlayer = onDismiss,
                            )
                            PreviewKind.PDF -> PdfPreviewPane(file = pageFile, onOpenExternal = { openHandler(pageFile) })
                            PreviewKind.TEXT -> TextPreviewPane(file = pageFile)
                            PreviewKind.ARCHIVE -> ArchivePreviewPane(
                                file = pageFile,
                                onExtractRequest = { onExtractRequest(pageFile) },
                            )
                            PreviewKind.APK -> ApkPreviewPane(file = pageFile)
                            PreviewKind.VIDEO -> VideoPreviewPane(
                                file = pageFile,
                                isActivePage = isActivePage,
                                onShare = { shareHandler(pageFile) },
                                onPlayExternal = { openHandler(pageFile) },
                            )
                            PreviewKind.BINARY -> FallbackPreviewPane(file = pageFile, onOpenExternal = { openHandler(pageFile) })
                        }
                    }
                } else {
                    when (kind) {
                        PreviewKind.IMAGE -> ImagePreviewPane(file = file, onOpenExternal = { openHandler(file) })
                        PreviewKind.AUDIO -> AudioPreviewPane(
                            file = file,
                            queue = audioQueue,
                            isActivePage = true,
                            enableCoverSwipe = true,
                            onMinimizeToMiniPlayer = onDismiss,
                        )
                        PreviewKind.PDF -> PdfPreviewPane(file = file, onOpenExternal = { openHandler(file) })
                        PreviewKind.TEXT -> TextPreviewPane(file = file)
                        PreviewKind.ARCHIVE -> ArchivePreviewPane(
                            file = file,
                            onExtractRequest = { onExtractRequest(file) },
                        )
                        PreviewKind.APK -> ApkPreviewPane(file = file)
                        PreviewKind.VIDEO -> VideoPreviewPane(
                            file = file,
                            isActivePage = true,
                            onShare = { shareHandler(file) },
                            onPlayExternal = { openHandler(file) },
                        )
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
        ext in SplitApkInstallerEngine.supportedExtensions -> PreviewKind.APK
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
    var imageSizeBytes by remember(file.absolutePath) { mutableStateOf(0L) }
    LaunchedEffect(file.absolutePath) {
        imageSizeBytes = withContext(Dispatchers.IO) { file.length().coerceAtLeast(0L) }
    }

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
                        .pointerInput(file, scale > 1.02f) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                do {
                                    val event = awaitPointerEvent()
                                    val pointerCount = event.changes.count { it.pressed }
                                    if (pointerCount >= 2 || scale > 1.02f) {
                                        val zoomChange = event.calculateZoom()
                                        val panChange = event.calculatePan()
                                        val newScale = (scale * zoomChange).coerceIn(1f, 6f)
                                        val maxX = ((boxSize.width * (newScale - 1f)) / 2f).coerceAtLeast(0f)
                                        val maxY = ((boxSize.height * (newScale - 1f)) / 2f).coerceAtLeast(0f)
                                        val nextOffset = if (newScale <= 1.01f) {
                                            Offset.Zero
                                        } else {
                                            Offset(
                                                x = (offset.x + panChange.x).coerceIn(-maxX, maxX),
                                                y = (offset.y + panChange.y).coerceIn(-maxY, maxY),
                                            )
                                        }
                                        scale = newScale
                                        offset = nextOffset
                                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                                    }
                                } while (event.changes.any { it.pressed })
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
                        Text(previewFormatBytes(imageSizeBytes), style = MaterialTheme.typography.labelMedium)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AudioPreviewPane(
    file: File,
    queue: List<File> = emptyList(),
    isActivePage: Boolean = true,
    enableCoverSwipe: Boolean = true,
    onMinimizeToMiniPlayer: () -> Unit = {},
) {
    val context = LocalContext.current
    val audioState by GlobalAudioPlayer.state.collectAsState()
    val effectiveQueue = remember(audioState.queue, file.absolutePath) {
        audioState.queue.ifEmpty { listOf(file) }
    }
    val activeIndex = audioState.currentIndex.coerceIn(0, (effectiveQueue.size - 1).coerceAtLeast(0))
    val activeFile = audioState.file ?: file
    val isActiveSession = audioState.file != null

    var isSeeking by remember(activeFile.absolutePath) { mutableStateOf(false) }
    var seekFractionDraft by remember(activeFile.absolutePath) { mutableFloatStateOf(0f) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showSleepMenu by remember { mutableStateOf(false) }

    LaunchedEffect(file.absolutePath, isActivePage) {
        if (isActivePage) {
            GlobalAudioPlayer.attachOrPlay(context, file, queue)
        }
    }

    LaunchedEffect(activeFile.absolutePath, audioState.isPlaying, isActiveSession) {
        while (isActive && isActiveSession) {
            if (!isSeeking) GlobalAudioPlayer.refreshProgress()
            delay(if (audioState.isPlaying) 200L else 500L)
        }
    }

    val pagerState = rememberPagerState(initialPage = activeIndex) { effectiveQueue.size }

    LaunchedEffect(activeIndex, effectiveQueue.size) {
        if (activeIndex in effectiveQueue.indices && pagerState.currentPage != activeIndex && !pagerState.isScrollInProgress) {
            pagerState.animateScrollToPage(activeIndex)
        }
    }

    LaunchedEffect(pagerState.settledPage, effectiveQueue.size) {
        val settled = pagerState.settledPage
        if (settled in effectiveQueue.indices && settled != activeIndex && !pagerState.isScrollInProgress) {
            GlobalAudioPlayer.skipToIndex(settled)
        }
    }

    val isPlaying = isActiveSession && audioState.isPlaying
    val isReady = isActiveSession && (audioState.isReady || audioState.durationMs > 0L)
    val errorMsg = if (isActiveSession) audioState.errorMsg else null
    val totalMs = if (isActiveSession) audioState.durationMs.coerceAtLeast(0L) else 0L
    val currentPosMs = if (isActiveSession) audioState.positionMs.coerceAtLeast(0L) else 0L

    val tintColor = audioState.artworkTintArgb?.let { Color(it) } ?: MaterialTheme.colorScheme.primaryContainer
    val backdropBrush = Brush.verticalGradient(
        listOf(
            tintColor.copy(alpha = 0.28f),
            MaterialTheme.colorScheme.surface,
        ),
    )

    val infiniteTransition = rememberInfiniteTransition(label = "audioSpin")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(8000, easing = LinearEasing), RepeatMode.Restart),
        label = "discRotation",
    )

    val sleepRemainingMin = audioState.sleepTimerEndMs?.let { endMs ->
        val rem = ((endMs - System.currentTimeMillis()) / 60_000L).coerceAtLeast(0L)
        "${rem + 1}m"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backdropBrush)
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Swipeable Cover Art Pager (Left/Right = Previous/Next track)
            Column(
                modifier = Modifier.weight(1f, fill = false),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = enableCoverSwipe && effectiveQueue.size > 1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(232.dp),
                    contentPadding = PaddingValues(horizontal = 36.dp),
                    pageSpacing = 16.dp,
                ) { page ->
                    val pageFile = effectiveQueue[page]
                    val isCurrentPage = page == activeIndex
                    val art = if (isCurrentPage) audioState.artworkBitmap else null
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(28.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            tonalElevation = 6.dp,
                            shadowElevation = 10.dp,
                            modifier = Modifier
                                .size(220.dp)
                                .border(
                                    width = 1.dp,
                                    color = Color.White.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(28.dp),
                                ),
                        ) {
                            if (art != null) {
                                Image(
                                    bitmap = art,
                                    contentDescription = pageFile.nameWithoutExtension,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.radialGradient(
                                                listOf(
                                                    MaterialTheme.colorScheme.primaryContainer,
                                                    MaterialTheme.colorScheme.surfaceContainerHighest,
                                                ),
                                            ),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(112.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.4f))
                                            .graphicsLayer {
                                                if (isCurrentPage && isPlaying) {
                                                    rotationZ = spinAngle
                                                }
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MusicNote,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(54.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Track title, artist, and audio quality badge
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = if (isActiveSession && audioState.title.isNotBlank()) audioState.title else activeFile.nameWithoutExtension,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val sub = if (isActiveSession) {
                        listOfNotNull(
                            audioState.artist.takeIf { it.isNotBlank() },
                            audioState.album.takeIf { it.isNotBlank() },
                        ).joinToString(" · ")
                    } else {
                        ""
                    }
                    if (sub.isNotBlank()) {
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val specText = audioState.qualitySpec.ifBlank {
                        activeFile.extension.uppercase(Locale.ROOT).ifBlank { "AUDIO" }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            shape = CircleShape,
                        ) {
                            Text(
                                text = specText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                        if (effectiveQueue.size > 1) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                shape = CircleShape,
                            ) {
                                Text(
                                    text = "${activeIndex + 1} / ${effectiveQueue.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                )
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val safeTotal = totalMs.coerceAtLeast(1L)
                    val liveFraction = if (totalMs > 0L) {
                        (currentPosMs.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    val shownFraction = if (isSeeking) seekFractionDraft else liveFraction
                    val shownPositionMs = if (isSeeking) {
                        (seekFractionDraft * safeTotal).toLong()
                    } else {
                        currentPosMs
                    }

                    Column(Modifier.fillMaxWidth()) {
                        SlimAudioSeekBar(
                            progressFraction = shownFraction,
                            enabled = isReady && totalMs > 0L,
                            onScrubStart = {
                                isSeeking = true
                                seekFractionDraft = liveFraction
                            },
                            onScrubMove = { fraction ->
                                seekFractionDraft = fraction
                            },
                            onScrubFinish = {
                                val target = (seekFractionDraft * safeTotal).toLong().coerceIn(0L, safeTotal)
                                GlobalAudioPlayer.seekTo(target)
                                isSeeking = false
                            },
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                previewFormatDuration(shownPositionMs),
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = FontFamily.Monospace,
                            )
                            Text(
                                previewFormatDuration(totalMs),
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }

                    // Main Transport Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { GlobalAudioPlayer.toggleShuffle() }) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = "Toggle shuffle",
                                tint = if (audioState.shuffleEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                        IconButton(
                            onClick = { GlobalAudioPlayer.skipToPrevious() },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = "Previous track",
                                modifier = Modifier.size(30.dp),
                            )
                        }
                        FilledIconButton(
                            enabled = isActiveSession,
                            onClick = { GlobalAudioPlayer.togglePlayPause() },
                            modifier = Modifier.size(66.dp),
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                modifier = Modifier.size(34.dp),
                            )
                        }
                        IconButton(
                            onClick = { GlobalAudioPlayer.skipToNext() },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = "Next track",
                                modifier = Modifier.size(30.dp),
                            )
                        }
                        IconButton(onClick = { GlobalAudioPlayer.cycleRepeatMode() }) {
                            val repeatActive = audioState.repeatMode != Player.REPEAT_MODE_OFF
                            Icon(
                                imageVector = if (audioState.repeatMode == Player.REPEAT_MODE_ONE) {
                                    Icons.Rounded.RepeatOne
                                } else {
                                    Icons.Rounded.Repeat
                                },
                                contentDescription = "Repeat mode",
                                tint = if (repeatActive) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }

                    // Bottom Utility Row: Queue, Sleep Timer, Minimize
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            onClick = { showQueueSheet = true },
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = CircleShape,
                            modifier = Modifier.weight(1f),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Queue (${effectiveQueue.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                )
                            }
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            val timerActive = audioState.sleepTimerEndMs != null || audioState.sleepAfterCurrentTrack
                            Surface(
                                onClick = { showSleepMenu = true },
                                color = if (timerActive) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                contentColor = if (timerActive) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Timer,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = when {
                                            audioState.sleepAfterCurrentTrack -> "Track end"
                                            sleepRemainingMin != null -> sleepRemainingMin
                                            else -> "Sleep"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showSleepMenu,
                                onDismissRequest = { showSleepMenu = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Off") },
                                    onClick = {
                                        GlobalAudioPlayer.setSleepTimerMinutes(null)
                                        showSleepMenu = false
                                    },
                                )
                                listOf(15, 30, 60).forEach { mins ->
                                    DropdownMenuItem(
                                        text = { Text("$mins minutes") },
                                        onClick = {
                                            GlobalAudioPlayer.setSleepTimerMinutes(mins)
                                            showSleepMenu = false
                                        },
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Stop after current track") },
                                    trailingIcon = if (audioState.sleepAfterCurrentTrack) {
                                        { Icon(Icons.Rounded.Check, contentDescription = null) }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        GlobalAudioPlayer.setSleepAfterCurrentTrack(!audioState.sleepAfterCurrentTrack)
                                        showSleepMenu = false
                                    },
                                )
                            }
                        }

                        Surface(
                            onClick = onMinimizeToMiniPlayer,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            shape = CircleShape,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Minimize to mini player",
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQueueSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showQueueSheet = false },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Up Next (${effectiveQueue.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    itemsIndexed(effectiveQueue, key = { idx, f -> "${idx}_${f.absolutePath}" }) { idx, track ->
                        val isCurrent = idx == activeIndex
                        Surface(
                            onClick = {
                                GlobalAudioPlayer.skipToIndex(idx)
                                showQueueSheet = false
                            },
                            color = if (isCurrent) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MusicNote,
                                    contentDescription = null,
                                    tint = if (isCurrent) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.nameWithoutExtension,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = track.parentFile?.name.orEmpty(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (isCurrent) {
                                    Text(
                                        text = "Playing",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SlimAudioSeekBar(
    progressFraction: Float,
    enabled: Boolean,
    onScrubStart: () -> Unit,
    onScrubMove: (Float) -> Unit,
    onScrubFinish: () -> Unit,
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val widthPx = size.width.toFloat().coerceAtLeast(1f)
                    onScrubStart()
                    onScrubMove((down.position.x / widthPx).coerceIn(0f, 1f))
                    while (true) {
                        val event = awaitPointerEvent()
                        val active = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                        if (active == null || !active.pressed) break
                        active.consume()
                        onScrubMove((active.position.x / widthPx).coerceIn(0f, 1f))
                    }
                    onScrubFinish()
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp),
        ) {
            val trackHeight = 4.dp.toPx()
            val radius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
            val centerY = size.height / 2f
            val topY = centerY - trackHeight / 2f
            val clamped = progressFraction.coerceIn(0f, 1f)

            drawRoundRect(
                color = trackColor,
                topLeft = Offset(0f, topY),
                size = Size(size.width, trackHeight),
                cornerRadius = radius,
            )
            val fillWidth = (size.width * clamped).coerceAtLeast(0f)
            if (fillWidth > 0f) {
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(0f, topY),
                    size = Size(fillWidth, trackHeight),
                    cornerRadius = radius,
                )
            }
            val thumbRadius = 7.dp.toPx()
            val thumbX = (size.width * clamped).coerceIn(thumbRadius, (size.width - thumbRadius).coerceAtLeast(thumbRadius))
            drawCircle(
                color = activeColor,
                radius = thumbRadius,
                center = Offset(thumbX, centerY),
            )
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

    LaunchedEffect(file.absolutePath) {
        holder = null
        errorMsg = null
        rendering = true
        val openResult = withContext(Dispatchers.IO) {
            runCatching {
                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(pfd)
                PdfHolder(pfd, renderer)
            }
        }
        openResult.onSuccess { created ->
            holder = created
            pageCount = created.renderer.pageCount
            if (created.renderer.pageCount <= 0) {
                errorMsg = "PDF has no pages"
                rendering = false
            }
        }.onFailure { err ->
            errorMsg = err.message ?: "Unable to open PDF (encrypted or corrupt)"
            rendering = false
        }
    }

    DisposableEffect(holder) {
        val activeHolder = holder
        onDispose {
            if (activeHolder != null) {
                CoroutineScope(Dispatchers.IO).launch {
                    activeHolder.close()
                }
            }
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
                        .pointerInput(file, currentPage, scale > 1.02f) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                do {
                                    val event = awaitPointerEvent()
                                    val pointerCount = event.changes.count { it.pressed }
                                    if (pointerCount >= 2 || scale > 1.02f) {
                                        val zoomChange = event.calculateZoom()
                                        val panChange = event.calculatePan()
                                        val newScale = (scale * zoomChange).coerceIn(1f, 5f)
                                        val maxX = ((boxSize.width * (newScale - 1f)) / 2f).coerceAtLeast(0f)
                                        val maxY = ((boxSize.height * (newScale - 1f)) / 2f).coerceAtLeast(0f)
                                        scale = newScale
                                        offset = if (newScale <= 1.01f) {
                                            Offset.Zero
                                        } else {
                                            Offset(
                                                x = (offset.x + panChange.x).coerceIn(-maxX, maxX),
                                                y = (offset.y + panChange.y).coerceIn(-maxY, maxY),
                                            )
                                        }
                                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                                    }
                                } while (event.changes.any { it.pressed })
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
    val scope = rememberCoroutineScope()
    val installState by SplitApkInstallerEngine.state.collectAsState()
    var loading by remember(file) { mutableStateOf(true) }
    var meta by remember(file) { mutableStateOf<ApkMetadata?>(null) }
    var sha256 by remember(file) { mutableStateOf<String?>(null) }
    var isInstalling by remember(file) { mutableStateOf(false) }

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

    val isBundle = SplitApkInstallerEngine.isSplitBundleFile(file)
    val preparingThis = isInstalling ||
        (installState is SplitInstallState.Preparing && (installState as SplitInstallState.Preparing).fileName == file.name)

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
                    if (m.bundleFormat != null && m.splitCount > 0) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ) {
                            Text(
                                text = "Split Bundle (.${m.bundleFormat.lowercase(Locale.ROOT)} · ${m.splitCount} APKs)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            )
                        }
                    }
                    HorizontalDivider()
                    ApkMetaLine("Version", "${m.versionName} (${m.versionCode})")
                    ApkMetaLine("SDK Target", "minSdk ${m.minSdk} · targetSdk ${m.targetSdk}")
                } else {
                    Text(
                        if (isBundle) {
                            "Split APK bundle ready to install on-device."
                        } else {
                            "Package metadata unavailable (split or corrupt APK)."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isBundle) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                }

                var apkSizeBytes by remember(file.absolutePath) { mutableStateOf(0L) }
                LaunchedEffect(file.absolutePath) {
                    apkSizeBytes = withContext(Dispatchers.IO) { file.length().coerceAtLeast(0L) }
                }
                ApkMetaLine("File Size", previewFormatBytes(apkSizeBytes))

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
                    enabled = !preparingThis,
                    onClick = {
                        isInstalling = true
                        scope.launch {
                            val res = AndroidFileIntents.installPackage(context, file)
                            isInstalling = false
                            res.onFailure { err ->
                                Toast.makeText(
                                    context,
                                    err.message ?: "Unable to launch package installer",
                                    Toast.LENGTH_LONG,
                                ).show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (preparingThis) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Preparing Installer...")
                    } else {
                        Icon(Icons.Rounded.InstallMobile, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        val splitLabel = meta?.splitCount?.takeIf { isBundle && it > 0 }
                        Text(
                            when {
                                splitLabel != null -> "Install Bundle ($splitLabel APKs)"
                                isBundle -> "Install Split Bundle"
                                else -> "Install APK"
                            },
                        )
                    }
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

@Composable
private fun VideoPreviewPane(
    file: File,
    isActivePage: Boolean = true,
    onShare: () -> Unit,
    onPlayExternal: () -> Unit,
) {
    var chromeVisible by remember(file.absolutePath) { mutableStateOf(true) }
    val resolvedUri = remember(file.absolutePath) { ThumbnailCache.uriForPath(file.absolutePath) }
    InAppVideoPlayerPane(
        file = file,
        contentUri = resolvedUri,
        isActivePage = isActivePage,
        chromeVisible = chromeVisible,
        onSetChromeVisible = { chromeVisible = it },
        onScrubbingChanged = {},
        onShare = onShare,
        onOpenExternal = onPlayExternal,
        onRequestDelete = null,
    )
}

@Composable
private fun FallbackPreviewPane(file: File, onOpenExternal: () -> Unit) {
    val category = remember(file) { previewCategoryOf(file) }
    val mime = remember(file) { AndroidFileIntents.getMimeType(file) }
    var fileStats by remember(file.absolutePath) { mutableStateOf(0L to 0L) }
    LaunchedEffect(file.absolutePath) {
        fileStats = withContext(Dispatchers.IO) {
            file.length().coerceAtLeast(0L) to file.lastModified()
        }
    }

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
                    text = "${previewFormatBytes(fileStats.first)} · $mime",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Modified ${previewFormatDate(fileStats.second)}",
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
