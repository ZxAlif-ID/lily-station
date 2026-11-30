package com.lilystation.app.preview

import android.net.Uri
import android.view.LayoutInflater
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.lilystation.app.R
import com.lilystation.core.designsystem.theme.LilyMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.abs

@Immutable
data class GalleryMediaItem(
    val file: File,
    val lastModifiedMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val durationMs: Long = 0L,
    val contentUri: Uri? = null,
)

/**
 * Full-screen Files-by-Google-style Photo & Video gallery viewer with:
 * - [HorizontalPager] swipe across sibling photos & videos
 * - Built-in Media3 [ExoPlayer] video playback (texture surface, speed, seek, mute)
 * - Spring pinch-to-zoom & double-tap zoom for photos
 * - ColorOS-inspired interruptible swipe-down gesture to dismiss
 */
@Composable
fun MediaGalleryViewer(
    items: List<GalleryMediaItem>,
    initialIndex: Int,
    onDismiss: () -> Unit,
    onShowDetails: (File) -> Unit,
    onShare: (File) -> Unit,
    onOpenExternal: (File) -> Unit,
    onRequestDelete: (File) -> Unit,
) {
    if (items.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }

    val safeInitial = initialIndex.coerceIn(0, items.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeInitial) { items.size }
    val currentItem = items.getOrNull(pagerState.currentPage) ?: items.first()
    val scope = rememberCoroutineScope()

    var chromeVisible by remember { mutableStateOf(true) }
    var isCurrentZoomed by remember { mutableStateOf(false) }

    // Interruptible swipe-down-to-dismiss spring state
    val dismissOffsetY = remember { Animatable(0f) }
    val dragProgress = (abs(dismissOffsetY.value) / 520f).coerceIn(0f, 1f)
    val backdropAlpha = (1f - dragProgress * 0.72f).coerceIn(0.25f, 1f)
    val contentScale = 1f - dragProgress * 0.16f

    LaunchedEffect(pagerState.currentPage) {
        isCurrentZoomed = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = backdropAlpha)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = dismissOffsetY.value
                        scaleX = contentScale
                        scaleY = contentScale
                    }
                    .pointerInput(isCurrentZoomed) {
                        if (!isCurrentZoomed) {
                            detectVerticalDragGestures(
                                onDragStart = {
                                    scope.launch { dismissOffsetY.stop() }
                                },
                                onVerticalDrag = { _, dragAmount ->
                                    scope.launch {
                                        val next = (dismissOffsetY.value + dragAmount).coerceIn(-680f, 680f)
                                        dismissOffsetY.snapTo(next)
                                    }
                                },
                                onDragEnd = {
                                    scope.launch {
                                        if (abs(dismissOffsetY.value) > 165f) {
                                            val target = if (dismissOffsetY.value >= 0f) 900f else -900f
                                            dismissOffsetY.animateTo(target, LilyMotion.SpatialSpring)
                                            onDismiss()
                                        } else {
                                            dismissOffsetY.animateTo(0f, LilyMotion.SpatialSpring)
                                        }
                                    }
                                },
                                onDragCancel = {
                                    scope.launch {
                                        dismissOffsetY.animateTo(0f, LilyMotion.SpatialSpring)
                                    }
                                },
                            )
                        }
                    },
            ) {
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    userScrollEnabled = !isCurrentZoomed,
                    key = { idx -> items[idx].file.absolutePath },
                    modifier = Modifier.fillMaxSize(),
                ) { pageIndex ->
                    val item = items[pageIndex]
                    val isActivePage = pageIndex == pagerState.currentPage
                    val isVideo = remember(item.file.name) {
                        item.file.extension.lowercase(Locale.ROOT) in ThumbnailCache.videoExtensions
                    }

                    if (isVideo) {
                        InAppVideoPlayerPane(
                            file = item.file,
                            contentUri = item.contentUri,
                            isActivePage = isActivePage,
                            chromeVisible = chromeVisible,
                            onToggleChrome = { chromeVisible = !chromeVisible },
                            onOpenExternal = { onOpenExternal(item.file) },
                        )
                    } else {
                        ZoomableImagePage(
                            item = item,
                            onTap = { chromeVisible = !chromeVisible },
                            onZoomChanged = { zoomed ->
                                if (isActivePage) isCurrentZoomed = zoomed
                            },
                            onOpenExternal = { onOpenExternal(item.file) },
                        )
                    }
                }
            }

            // Auto-hiding translucent Top Bar
            AnimatedVisibility(
                visible = chromeVisible,
                enter = fadeIn(LilyMotion.EffectsSpring),
                exit = fadeOut(LilyMotion.EffectsSpring),
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent),
                            ),
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close viewer",
                                tint = Color.White,
                            )
                        }
                        Column(modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
                            Text(
                                text = currentItem.file.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${pagerState.currentPage + 1} / ${items.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.75f),
                            )
                        }
                        IconButton(onClick = { onShowDetails(currentItem.file) }) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = "File details",
                                tint = Color.White,
                            )
                        }
                    }
                }
            }

            // Bottom Action Bar
            AnimatedVisibility(
                visible = chromeVisible,
                enter = fadeIn(LilyMotion.EffectsSpring),
                exit = fadeOut(LilyMotion.EffectsSpring),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                            ),
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GalleryBarButton(
                            icon = Icons.Rounded.Share,
                            label = "Share",
                            onClick = { onShare(currentItem.file) },
                        )
                        GalleryBarButton(
                            icon = Icons.Rounded.Info,
                            label = "Info",
                            onClick = { onShowDetails(currentItem.file) },
                        )
                        GalleryBarButton(
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            label = "Open",
                            onClick = { onOpenExternal(currentItem.file) },
                        )
                        GalleryBarButton(
                            icon = Icons.Rounded.Delete,
                            label = "Delete",
                            onClick = { onRequestDelete(currentItem.file) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryBarButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = Color.White.copy(alpha = 0.14f),
        contentColor = Color.White,
        shape = CircleShape,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(20.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun ZoomableImagePage(
    item: GalleryMediaItem,
    onTap: () -> Unit,
    onZoomChanged: (Boolean) -> Unit,
    onOpenExternal: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val quickThumb = remember(item.file.absolutePath, item.lastModifiedMs) {
        ThumbnailCache.peek(item.file.absolutePath, item.lastModifiedMs, sizePx = 280)
            ?: ThumbnailCache.peek(item.file.absolutePath, item.lastModifiedMs, sizePx = 192)
    }
    var fullBitmap by remember(item.file.absolutePath) { mutableStateOf<ImageBitmap?>(quickThumb) }
    var failed by remember(item.file.absolutePath) { mutableStateOf(false) }

    val scaleAnim = remember(item.file.absolutePath) { Animatable(1f) }
    var offsetX by remember(item.file.absolutePath) { mutableFloatStateOf(0f) }
    var offsetY by remember(item.file.absolutePath) { mutableFloatStateOf(0f) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(scaleAnim.value) {
        onZoomChanged(scaleAnim.value > 1.03f)
        if (scaleAnim.value <= 1.03f) {
            offsetX = 0f
            offsetY = 0f
        }
    }

    LaunchedEffect(item.file.absolutePath) {
        failed = false
        val decoded = ThumbnailCache.loadSampledImage(item.file, maxPx = 2048)
        if (decoded != null) {
            fullBitmap = decoded
        } else if (fullBitmap == null) {
            val fallback = ThumbnailCache.loadThumbnail(
                context = context,
                file = item.file,
                lastModifiedMs = item.lastModifiedMs,
                targetPx = 1024,
                contentUri = item.contentUri,
            )
            if (fallback != null) fullBitmap = fallback else failed = true
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { boxSize = it }
            .pointerInput(item.file.absolutePath) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = {
                        scope.launch {
                            if (scaleAnim.value > 1.08f) {
                                offsetX = 0f
                                offsetY = 0f
                                scaleAnim.animateTo(1f, LilyMotion.SpatialSpring)
                            } else {
                                scaleAnim.animateTo(2.5f, LilyMotion.SpatialSpring)
                            }
                        }
                    },
                )
            }
            .then(
                if (scaleAnim.value > 1.03f) {
                    Modifier.pointerInput(item.file.absolutePath, boxSize) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scaleAnim.value * zoom).coerceIn(1f, 6f)
                            val maxX = ((boxSize.width * (newScale - 1f)) / 2f).coerceAtLeast(0f)
                            val maxY = ((boxSize.height * (newScale - 1f)) / 2f).coerceAtLeast(0f)
                            scope.launch { scaleAnim.snapTo(newScale) }
                            offsetX = if (newScale <= 1.02f) 0f else (offsetX + pan.x).coerceIn(-maxX, maxX)
                            offsetY = if (newScale <= 1.02f) 0f else (offsetY + pan.y).coerceIn(-maxY, maxY)
                        }
                    }
                } else {
                    Modifier.pointerInput(item.file.absolutePath) {
                        detectTransformGestures { _, _, zoom, _ ->
                            if (zoom > 1.02f) {
                                val newScale = (scaleAnim.value * zoom).coerceIn(1f, 6f)
                                scope.launch { scaleAnim.snapTo(newScale) }
                            }
                        }
                    }
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        when {
            failed -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(24.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.BrokenImage,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.size(48.dp),
                )
                Text(
                    text = "Cannot decode this image",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyLarge,
                )
                FilledTonalButton(onClick = onOpenExternal) {
                    Text("Open Externally")
                }
            }

            fullBitmap == null -> CircularProgressIndicator(color = Color.White)

            else -> Image(
                bitmap = fullBitmap!!,
                contentDescription = item.file.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = scaleAnim.value
                        scaleX = s
                        scaleY = s
                        translationX = offsetX
                        translationY = offsetY
                    },
            )
        }
    }
}

/**
 * In-app Media3 [ExoPlayer] video surface + translucent M3 controls.
 * Instantiates only one hardware decoder while [isActivePage] is true and pauses on lifecycle background.
 */
@Composable
fun InAppVideoPlayerPane(
    file: File,
    contentUri: Uri?,
    isActivePage: Boolean,
    chromeVisible: Boolean,
    onToggleChrome: () -> Unit,
    onOpenExternal: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var playerInstance by remember(file.absolutePath, isActivePage) { mutableStateOf<ExoPlayer?>(null) }
    var isPlaying by remember(file.absolutePath, isActivePage) { mutableStateOf(false) }
    var isBuffering by remember(file.absolutePath, isActivePage) { mutableStateOf(true) }
    var playbackError by remember(file.absolutePath, isActivePage) { mutableStateOf<String?>(null) }
    var durationMs by remember(file.absolutePath) { mutableLongStateOf(0L) }
    var positionMs by remember(file.absolutePath) { mutableLongStateOf(0L) }
    var isMuted by remember { mutableStateOf(false) }
    var speedIdx by remember { mutableIntStateOf(1) } // 0.5x, 1.0x, 1.5x, 2.0x
    val speedOptions = remember { listOf(0.5f, 1.0f, 1.5f, 2.0f) }

    var isSeeking by remember { mutableStateOf(false) }
    var seekDraft by remember { mutableFloatStateOf(0f) }

    if (isActivePage) {
        DisposableEffect(file.absolutePath, contentUri) {
            val player = ExoPlayer.Builder(context.applicationContext).build()
            val mediaUri = contentUri ?: Uri.fromFile(file)
            player.setMediaItem(MediaItem.fromUri(mediaUri))
            player.repeatMode = Player.REPEAT_MODE_OFF

            val listener = object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }

                override fun onPlaybackStateChanged(state: Int) {
                    isBuffering = state == Player.STATE_BUFFERING
                    if (state == Player.STATE_READY) {
                        durationMs = player.duration.coerceAtLeast(0L)
                    } else if (state == Player.STATE_ENDED) {
                        isPlaying = false
                        positionMs = durationMs
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    playbackError = error.localizedMessage ?: "Unsupported video codec"
                    isBuffering = false
                    isPlaying = false
                }
            }
            player.addListener(listener)
            player.prepare()
            player.playWhenReady = true
            playerInstance = player

            val lifecycleObserver = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                    player.pause()
                }
            }
            lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

            onDispose {
                lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
                player.removeListener(listener)
                player.release()
                playerInstance = null
            }
        }

        LaunchedEffect(playerInstance, isPlaying, isSeeking) {
            val p = playerInstance ?: return@LaunchedEffect
            while (isActive) {
                if (!isSeeking) {
                    positionMs = p.currentPosition.coerceAtLeast(0L)
                    if (p.duration > 0L) durationMs = p.duration
                }
                delay(if (isPlaying) 200L else 500L)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onToggleChrome() })
            },
        contentAlignment = Alignment.Center,
    ) {
        val player = playerInstance
        if (player != null && playbackError == null) {
            AndroidView(
                factory = { ctx ->
                    (LayoutInflater.from(ctx).inflate(R.layout.view_lily_video_player, null) as PlayerView).apply {
                        keepScreenOn = true
                    }
                },
                update = { pv ->
                    if (pv.player !== player) pv.player = player
                    pv.keepScreenOn = isPlaying
                },
                modifier = Modifier.fillMaxSize(),
            )
        } else if (playbackError != null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(24.dp),
            ) {
                Text(
                    text = playbackError ?: "Cannot play video",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
                FilledTonalButton(onClick = onOpenExternal) {
                    Text("Open With External Player")
                }
            }
        } else {
            CircularProgressIndicator(color = Color.White)
        }

        if (isBuffering && playbackError == null && player != null) {
            CircularProgressIndicator(
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(40.dp),
            )
        }

        // Translucent floating playback HUD positioned cleanly above bottom action bar
        AnimatedVisibility(
            visible = chromeVisible && playbackError == null && player != null,
            enter = fadeIn(LilyMotion.EffectsSpring),
            exit = fadeOut(LilyMotion.EffectsSpring),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 78.dp),
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.66f),
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val safeDur = durationMs.coerceAtLeast(1L).toFloat()
                    val sliderVal = if (isSeeking) seekDraft else positionMs.toFloat().coerceIn(0f, safeDur)
                    Slider(
                        value = sliderVal,
                        onValueChange = {
                            isSeeking = true
                            seekDraft = it
                        },
                        onValueChangeFinished = {
                            player?.seekTo(seekDraft.toLong())
                            positionMs = seekDraft.toLong()
                            isSeeking = false
                        },
                        valueRange = 0f..safeDur,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                        ),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = formatGalleryDuration(positionMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = {
                                    isMuted = !isMuted
                                    player?.volume = if (isMuted) 0f else 1f
                                },
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = "Toggle mute",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(
                                onClick = {
                                    val target = (positionMs - 10_000L).coerceAtLeast(0L)
                                    player?.seekTo(target)
                                    positionMs = target
                                },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(Icons.Rounded.Replay10, contentDescription = "Back 10s", tint = Color.White)
                            }
                            FilledIconButton(
                                onClick = {
                                    player?.let {
                                        if (it.isPlaying) {
                                            it.pause()
                                        } else {
                                            if (it.playbackState == Player.STATE_ENDED) it.seekTo(0)
                                            it.play()
                                        }
                                    }
                                },
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier.size(44.dp),
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause" else "Play",
                                )
                            }
                            IconButton(
                                onClick = {
                                    val target = (positionMs + 10_000L).coerceAtMost(durationMs)
                                    player?.seekTo(target)
                                    positionMs = target
                                },
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10s", tint = Color.White)
                            }
                            Surface(
                                onClick = {
                                    speedIdx = (speedIdx + 1) % speedOptions.size
                                    player?.setPlaybackSpeed(speedOptions[speedIdx])
                                },
                                color = Color.White.copy(alpha = 0.16f),
                                shape = CircleShape,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(Icons.Rounded.Speed, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                                    Text(
                                        text = "${speedOptions[speedIdx]}x",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                    )
                                }
                            }
                        }
                        Text(
                            text = formatGalleryDuration(durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                }
            }
        }
    }
}

private fun formatGalleryDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%d:%02d", m, s)
    }
}
