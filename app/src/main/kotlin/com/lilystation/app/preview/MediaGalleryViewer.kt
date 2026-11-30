package com.lilystation.app.preview

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.view.LayoutInflater
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
 * Full-screen Files-by-Google-style Photo & Video gallery viewer hosted directly inside the main
 * edge-to-edge Activity window so system bar insets, centering, and swipe gestures are exact.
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
    val currentIsVideo = remember(currentItem.file.name) {
        currentItem.file.extension.lowercase(Locale.ROOT) in ThumbnailCache.videoExtensions
    }

    val scope = rememberCoroutineScope()
    val view = LocalView.current

    // Force light icons on dark viewer backdrop while open; restore theme icons on close.
    DisposableEffect(view) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevLightStatus = controller?.isAppearanceLightStatusBars
        val prevLightNav = controller?.isAppearanceLightNavigationBars
        if (controller != null) {
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
        }
        onDispose {
            if (controller != null) {
                if (prevLightStatus != null) controller.isAppearanceLightStatusBars = prevLightStatus
                if (prevLightNav != null) controller.isAppearanceLightNavigationBars = prevLightNav
            }
        }
    }

    BackHandler(onBack = onDismiss)

    var chromeVisible by remember { mutableStateOf(true) }
    var isCurrentZoomed by remember { mutableStateOf(false) }
    var currentZoomScale by remember { mutableFloatStateOf(1f) }
    var resetZoomToken by remember { mutableIntStateOf(0) }
    var isVideoScrubbing by remember { mutableStateOf(false) }

    var activeFileSize by remember(currentItem.file.absolutePath) {
        mutableLongStateOf(currentItem.sizeBytes)
    }
    LaunchedEffect(currentItem.file.absolutePath, currentItem.sizeBytes) {
        if (currentItem.sizeBytes <= 0L) {
            activeFileSize = withContext(Dispatchers.IO) { currentItem.file.length() }
        }
    }

    // Interruptible swipe-down-to-dismiss spring state
    val dismissOffsetY = remember { Animatable(0f) }
    val dragProgress = (abs(dismissOffsetY.value) / 520f).coerceIn(0f, 1f)
    val backdropAlpha = (1f - dragProgress * 0.72f).coerceIn(0.25f, 1f)
    val contentScale = 1f - dragProgress * 0.14f

    LaunchedEffect(pagerState.currentPage) {
        isCurrentZoomed = false
        currentZoomScale = 1f
        isVideoScrubbing = false
    }

    val latestIsCurrentZoomed by rememberUpdatedState(isCurrentZoomed)
    val latestIsVideoScrubbing by rememberUpdatedState(isVideoScrubbing)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(12f)
            .background(Color.Black.copy(alpha = backdropAlpha)),
    ) {
        // Sibling click absorber behind pager so background UI cannot be tapped,
        // without interfering with HorizontalPager swipe pointers.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = dismissOffsetY.value
                    scaleX = contentScale
                    scaleY = contentScale
                }
                .pointerInput(Unit) {
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val pointerId = down.id
                        var totalDx = 0f
                        var totalDy = 0f
                        var verticalLocked = false
                        var aborted = false

                        while (true) {
                            val event = awaitPointerEvent()
                            if (latestIsCurrentZoomed || latestIsVideoScrubbing || event.changes.count { it.pressed } > 1) {
                                aborted = true
                                break
                            }
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) break
                            if (change.isConsumed) {
                                aborted = true
                                break
                            }

                            val delta = change.position - change.previousPosition
                            totalDx += delta.x
                            totalDy += delta.y

                            if (!verticalLocked) {
                                if (abs(totalDx) > touchSlop && abs(totalDx) >= abs(totalDy)) {
                                    aborted = true
                                    break
                                }
                                if (abs(totalDy) > touchSlop * 1.3f && abs(totalDy) > abs(totalDx) * 1.6f) {
                                    verticalLocked = true
                                    scope.launch { dismissOffsetY.stop() }
                                }
                            }

                            if (verticalLocked && delta.y != 0f) {
                                change.consume()
                                scope.launch {
                                    val next = (dismissOffsetY.value + delta.y).coerceIn(-680f, 680f)
                                    dismissOffsetY.snapTo(next)
                                }
                            }
                        }

                        if (verticalLocked && !aborted) {
                            scope.launch {
                                if (abs(dismissOffsetY.value) > 165f) {
                                    val target = if (dismissOffsetY.value >= 0f) 900f else -900f
                                    dismissOffsetY.animateTo(target, LilyMotion.SpatialSpring)
                                    onDismiss()
                                } else {
                                    dismissOffsetY.animateTo(0f, LilyMotion.SpatialSpring)
                                }
                            }
                        } else if (dismissOffsetY.value != 0f) {
                            scope.launch {
                                dismissOffsetY.animateTo(0f, LilyMotion.SpatialSpring)
                            }
                        }
                    }
                },
        ) {
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                userScrollEnabled = !isVideoScrubbing,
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
                        onSetChromeVisible = { chromeVisible = it },
                        onScrubbingChanged = { scrubbing ->
                            if (isActivePage) isVideoScrubbing = scrubbing
                        },
                        onShare = { onShare(item.file) },
                        onOpenExternal = { onOpenExternal(item.file) },
                        onRequestDelete = { onRequestDelete(item.file) },
                    )
                } else {
                    ZoomableImagePage(
                        item = item,
                        resetZoomToken = if (isActivePage) resetZoomToken else 0,
                        onTap = { chromeVisible = !chromeVisible },
                        onZoomChanged = { scale ->
                            if (isActivePage) {
                                currentZoomScale = scale
                                isCurrentZoomed = scale > 1.03f
                            }
                        },
                        onOpenExternal = { onOpenExternal(item.file) },
                    )
                }
            }
        }

        // Unified translucent Top Bar
        androidx.compose.animation.AnimatedVisibility(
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
                            listOf(
                                Color.Black.copy(alpha = 0.78f),
                                Color.Black.copy(alpha = 0.36f),
                                Color.Transparent,
                            ),
                        ),
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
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
                        val sizePart = if (activeFileSize > 0L) " · ${formatGalleryBytes(activeFileSize)}" else ""
                        Text(
                            text = "${pagerState.currentPage + 1} / ${items.size}$sizePart",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f),
                        )
                    }
                    if (!currentIsVideo && currentZoomScale > 1.05f) {
                        Surface(
                            onClick = { resetZoomToken++ },
                            color = Color.White.copy(alpha = 0.16f),
                            contentColor = Color.White,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.1fx", currentZoomScale),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                        Spacer(Modifier.width(4.dp))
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

        // Photo-only centered floating pill action dock (Video renders its own unified HUD)
        androidx.compose.animation.AnimatedVisibility(
            visible = chromeVisible && !currentIsVideo,
            enter = fadeIn(LilyMotion.EffectsSpring),
            exit = fadeOut(LilyMotion.EffectsSpring),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f)),
                        ),
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = Color(0xFF141418).copy(alpha = 0.80f),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(28.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GalleryBarButton(
                            icon = Icons.Rounded.Share,
                            label = "Share",
                            onClick = { onShare(currentItem.file) },
                        )
                        GalleryBarButton(
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            label = "Open",
                            onClick = { onOpenExternal(currentItem.file) },
                        )
                        GalleryBarButton(
                            icon = Icons.Rounded.Info,
                            label = "Info",
                            onClick = { onShowDetails(currentItem.file) },
                        )
                        GalleryBarButton(
                            icon = Icons.Rounded.Delete,
                            label = "Delete",
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.92f),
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
    icon: ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        contentColor = tint,
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint.copy(alpha = 0.92f),
            )
        }
    }
}

@Composable
private fun ZoomableImagePage(
    item: GalleryMediaItem,
    resetZoomToken: Int,
    onTap: () -> Unit,
    onZoomChanged: (Float) -> Unit,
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
    val offsetXAnim = remember(item.file.absolutePath) { Animatable(0f) }
    val offsetYAnim = remember(item.file.absolutePath) { Animatable(0f) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(scaleAnim.value) {
        onZoomChanged(scaleAnim.value)
        if (scaleAnim.value <= 1.03f && (offsetXAnim.value != 0f || offsetYAnim.value != 0f)) {
            offsetXAnim.snapTo(0f)
            offsetYAnim.snapTo(0f)
        }
    }

    LaunchedEffect(resetZoomToken) {
        if (resetZoomToken > 0 && scaleAnim.value > 1.01f) {
            launch { scaleAnim.animateTo(1f, LilyMotion.SpatialSpring) }
            launch { offsetXAnim.animateTo(0f, LilyMotion.SpatialSpring) }
            launch { offsetYAnim.animateTo(0f, LilyMotion.SpatialSpring) }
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
            .pointerInput(item.file.absolutePath, boxSize) {
                detectTapGestures(
                    onTap = { onTap() },
                    onDoubleTap = { tapOffset ->
                        scope.launch {
                            if (scaleAnim.value > 1.08f) {
                                launch { scaleAnim.animateTo(1f, LilyMotion.SpatialSpring) }
                                launch { offsetXAnim.animateTo(0f, LilyMotion.SpatialSpring) }
                                launch { offsetYAnim.animateTo(0f, LilyMotion.SpatialSpring) }
                            } else {
                                val targetScale = 2.5f
                                val cx = boxSize.width / 2f
                                val cy = boxSize.height / 2f
                                val maxX = ((boxSize.width * (targetScale - 1f)) / 2f).coerceAtLeast(0f)
                                val maxY = ((boxSize.height * (targetScale - 1f)) / 2f).coerceAtLeast(0f)
                                val tx = (-(tapOffset.x - cx) * (targetScale - 1f)).coerceIn(-maxX, maxX)
                                val ty = (-(tapOffset.y - cy) * (targetScale - 1f)).coerceIn(-maxY, maxY)
                                launch { scaleAnim.animateTo(targetScale, LilyMotion.SpatialSpring) }
                                launch { offsetXAnim.animateTo(tx, LilyMotion.SpatialSpring) }
                                launch { offsetYAnim.animateTo(ty, LilyMotion.SpatialSpring) }
                            }
                        }
                    },
                )
            }
            // Single unified gesture detector: pinch zooms from 1x, 1-finger pans ONLY when zoomed,
            // and never consumes 1-finger unzoomed drags so HorizontalPager swipes effortlessly.
            .pointerInput(item.file.absolutePath, boxSize) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var hadMultiTouch = false
                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        if (pressedCount >= 2) {
                            hadMultiTouch = true
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            val newScale = (scaleAnim.value * zoom).coerceIn(1f, 6f)
                            val maxX = ((boxSize.width * (newScale - 1f)) / 2f).coerceAtLeast(0f)
                            val maxY = ((boxSize.height * (newScale - 1f)) / 2f).coerceAtLeast(0f)
                            val nextX = if (newScale <= 1.02f) {
                                0f
                            } else {
                                (offsetXAnim.value + pan.x).coerceIn(-maxX, maxX)
                            }
                            val nextY = if (newScale <= 1.02f) {
                                0f
                            } else {
                                (offsetYAnim.value + pan.y).coerceIn(-maxY, maxY)
                            }
                            scope.launch {
                                scaleAnim.snapTo(newScale)
                                offsetXAnim.snapTo(nextX)
                                offsetYAnim.snapTo(nextY)
                            }
                            event.changes.forEach { if (it.pressed) it.consume() }
                        } else if (pressedCount == 1 && !hadMultiTouch && scaleAnim.value > 1.03f) {
                            val pan = event.calculatePan()
                            if (pan != Offset.Zero) {
                                val currentScale = scaleAnim.value
                                val maxX = ((boxSize.width * (currentScale - 1f)) / 2f).coerceAtLeast(0f)
                                val maxY = ((boxSize.height * (currentScale - 1f)) / 2f).coerceAtLeast(0f)
                                val atLeftEdge = offsetXAnim.value >= maxX - 1f && pan.x > 0f
                                val atRightEdge = offsetXAnim.value <= -maxX + 1f && pan.x < 0f
                                val handoffHorizontal = (maxX <= 1f || atLeftEdge || atRightEdge) &&
                                    abs(pan.x) > abs(pan.y) * 1.1f
                                if (!handoffHorizontal) {
                                    val nextX = (offsetXAnim.value + pan.x).coerceIn(-maxX, maxX)
                                    val nextY = (offsetYAnim.value + pan.y).coerceIn(-maxY, maxY)
                                    scope.launch {
                                        offsetXAnim.snapTo(nextX)
                                        offsetYAnim.snapTo(nextY)
                                    }
                                    event.changes.forEach { if (it.pressed) it.consume() }
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    if (hadMultiTouch && scaleAnim.value < 1.06f) {
                        scope.launch {
                            launch { scaleAnim.animateTo(1f, LilyMotion.SpatialSpring) }
                            launch { offsetXAnim.animateTo(0f, LilyMotion.SpatialSpring) }
                            launch { offsetYAnim.animateTo(0f, LilyMotion.SpatialSpring) }
                        }
                    }
                }
            },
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
                filterQuality = FilterQuality.High,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = scaleAnim.value
                        scaleX = s
                        scaleY = s
                        translationX = offsetXAnim.value
                        translationY = offsetYAnim.value
                    },
            )
        }
    }
}

/**
 * In-app Media3 [ExoPlayer] video player with dead-centered playback controls,
 * double-tap +/-10s seek zones, slim custom Canvas seekbar, loop toggle, and unified bottom dock.
 */
@SuppressLint("ClickableViewAccessibility")
@Composable
fun InAppVideoPlayerPane(
    file: File,
    contentUri: Uri?,
    isActivePage: Boolean,
    chromeVisible: Boolean,
    onSetChromeVisible: (Boolean) -> Unit,
    onScrubbingChanged: (Boolean) -> Unit,
    onShare: (() -> Unit)? = null,
    onOpenExternal: () -> Unit,
    onRequestDelete: (() -> Unit)? = null,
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
    var bufferedMs by remember(file.absolutePath) { mutableLongStateOf(0L) }
    var isMuted by remember { mutableStateOf(false) }
    var isLooping by remember { mutableStateOf(false) }
    var speedIdx by remember { mutableIntStateOf(1) }
    val speedOptions = remember { listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f) }

    var isSeeking by remember { mutableStateOf(false) }
    var seekFractionDraft by remember { mutableFloatStateOf(0f) }
    var paneSize by remember { mutableStateOf(IntSize.Zero) }
    var interactionNonce by remember { mutableIntStateOf(0) }
    var seekFeedbackLabel by remember { mutableStateOf<String?>(null) }

    if (isActivePage) {
        DisposableEffect(file.absolutePath, contentUri) {
            val player = ExoPlayer.Builder(context.applicationContext).build()
            val mediaUri = contentUri ?: Uri.fromFile(file)
            player.setMediaItem(MediaItem.fromUri(mediaUri))
            player.repeatMode = if (isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            player.volume = if (isMuted) 0f else 1f
            player.setPlaybackSpeed(speedOptions[speedIdx])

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
                        onSetChromeVisible(true)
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
                    bufferedMs = p.bufferedPosition.coerceAtLeast(0L)
                    if (p.duration > 0L) durationMs = p.duration
                }
                delay(if (isPlaying) 150L else 450L)
            }
        }

        // Auto-hide HUD after idle playback
        LaunchedEffect(chromeVisible, isPlaying, isSeeking, interactionNonce) {
            if (chromeVisible && isPlaying && !isSeeking) {
                delay(3200L)
                onSetChromeVisible(false)
            }
        }
    }

    LaunchedEffect(seekFeedbackLabel) {
        if (seekFeedbackLabel != null) {
            delay(700L)
            seekFeedbackLabel = null
        }
    }

    val performSeekDelta: (Long) -> Unit = { deltaMs ->
        val p = playerInstance
        if (p != null) {
            val maxDur = durationMs.coerceAtLeast(p.duration.coerceAtLeast(0L))
            val target = (positionMs + deltaMs).coerceIn(0L, maxDur.coerceAtLeast(0L))
            p.seekTo(target)
            positionMs = target
            interactionNonce++
            seekFeedbackLabel = if (deltaMs < 0) "-10s" else "+10s"
        }
    }

    val togglePlayPause: () -> Unit = {
        playerInstance?.let { p ->
            if (p.isPlaying) {
                p.pause()
            } else {
                if (p.playbackState == Player.STATE_ENDED) p.seekTo(0L)
                p.play()
            }
            interactionNonce++
        }
    }

    val latestChromeVisible by rememberUpdatedState(chromeVisible)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { paneSize = it },
        contentAlignment = Alignment.Center,
    ) {
        val player = playerInstance
        if (player != null && playbackError == null) {
            AndroidView(
                factory = { ctx ->
                    (LayoutInflater.from(ctx).inflate(R.layout.view_lily_video_player, null) as PlayerView).apply {
                        useController = false
                        isClickable = false
                        isFocusable = false
                        isFocusableInTouchMode = false
                        setOnTouchListener { _, _ -> false }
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

        // Compose tap/double-tap overlay above PlayerView so HorizontalPager receives horizontal swipes cleanly
        if (playbackError == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(file.absolutePath, paneSize) {
                        detectTapGestures(
                            onTap = {
                                onSetChromeVisible(!latestChromeVisible)
                                interactionNonce++
                            },
                            onDoubleTap = { offset ->
                                val width = paneSize.width.toFloat().coerceAtLeast(1f)
                                when {
                                    offset.x < width * 0.35f -> performSeekDelta(-10_000L)
                                    offset.x > width * 0.65f -> performSeekDelta(10_000L)
                                    else -> togglePlayPause()
                                }
                            },
                        )
                    },
            )
        }

        if (isBuffering && playbackError == null && player != null) {
            CircularProgressIndicator(
                color = Color.White.copy(alpha = 0.88f),
                modifier = Modifier.size(44.dp),
            )
        }

        // Transient double-tap seek indicator
        androidx.compose.animation.AnimatedVisibility(
            visible = seekFeedbackLabel != null,
            enter = fadeIn(LilyMotion.EffectsSpring) + scaleIn(LilyMotion.TactileSpring),
            exit = fadeOut(LilyMotion.EffectsSpring) + scaleOut(LilyMotion.TactileSpring),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                contentColor = Color.White,
                shape = CircleShape,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
            ) {
                Text(
                    text = seekFeedbackLabel.orEmpty(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
        }

        // Dead-centered floating Play / Pause / +/-10s overlay
        androidx.compose.animation.AnimatedVisibility(
            visible = chromeVisible && playbackError == null && player != null && !isBuffering,
            enter = fadeIn(LilyMotion.EffectsSpring),
            exit = fadeOut(LilyMotion.EffectsSpring),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(26.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = { performSeekDelta(-10_000L) },
                    color = Color.Black.copy(alpha = 0.56f),
                    contentColor = Color.White,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Replay10,
                            contentDescription = "Back 10 seconds",
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }

                Surface(
                    onClick = togglePlayPause,
                    color = Color.Black.copy(alpha = 0.64f),
                    contentColor = Color.White,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                    modifier = Modifier.size(64.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }

                Surface(
                    onClick = { performSeekDelta(10_000L) },
                    color = Color.Black.copy(alpha = 0.56f),
                    contentColor = Color.White,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Forward10,
                            contentDescription = "Forward 10 seconds",
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }
            }
        }

        // Unified bottom HUD (scrubber + timestamps + actions) with exact nav bar insets
        androidx.compose.animation.AnimatedVisibility(
            visible = chromeVisible && playbackError == null && player != null,
            enter = fadeIn(LilyMotion.EffectsSpring),
            exit = fadeOut(LilyMotion.EffectsSpring),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.62f),
                                Color.Black.copy(alpha = 0.88f),
                            ),
                        ),
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Surface(
                    color = Color(0xFF141418).copy(alpha = 0.82f),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        val safeDur = durationMs.coerceAtLeast(1L)
                        val progressFraction = if (isSeeking) {
                            seekFractionDraft
                        } else {
                            (positionMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
                        }
                        val bufferedFraction = (bufferedMs.toFloat() / safeDur.toFloat()).coerceIn(0f, 1f)
                        val shownPositionMs = if (isSeeking) {
                            (seekFractionDraft * safeDur).toLong()
                        } else {
                            positionMs
                        }

                        SlimVideoSeekBar(
                            progressFraction = progressFraction,
                            bufferedFraction = bufferedFraction,
                            isScrubbing = isSeeking,
                            enabled = durationMs > 0L,
                            onScrubStart = {
                                isSeeking = true
                                seekFractionDraft = progressFraction
                                onScrubbingChanged(true)
                                interactionNonce++
                            },
                            onScrubMove = { fraction ->
                                seekFractionDraft = fraction
                                interactionNonce++
                            },
                            onScrubFinish = {
                                val seekTarget = (seekFractionDraft * safeDur).toLong().coerceIn(0L, safeDur)
                                playerInstance?.seekTo(seekTarget)
                                positionMs = seekTarget
                                isSeeking = false
                                onScrubbingChanged(false)
                                interactionNonce++
                            },
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = formatGalleryDuration(shownPositionMs),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = Color.White.copy(alpha = 0.92f),
                            )
                            Text(
                                text = formatGalleryDuration(durationMs),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = Color.White.copy(alpha = 0.68f),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = {
                                    isMuted = !isMuted
                                    playerInstance?.volume = if (isMuted) 0f else 1f
                                    interactionNonce++
                                },
                                modifier = Modifier.size(38.dp),
                            ) {
                                Icon(
                                    imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = if (isMuted) "Unmute" else "Mute",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp),
                                )
                            }

                            Surface(
                                onClick = {
                                    speedIdx = (speedIdx + 1) % speedOptions.size
                                    playerInstance?.setPlaybackSpeed(speedOptions[speedIdx])
                                    interactionNonce++
                                },
                                color = Color.White.copy(alpha = 0.14f),
                                shape = CircleShape,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Speed,
                                        contentDescription = "Playback speed",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "${speedOptions[speedIdx]}x",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = Color.White,
                                    )
                                }
                            }

                            IconButton(
                                onClick = {
                                    isLooping = !isLooping
                                    playerInstance?.repeatMode =
                                        if (isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                                    interactionNonce++
                                },
                                modifier = Modifier.size(38.dp),
                            ) {
                                Icon(
                                    imageVector = if (isLooping) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                    contentDescription = if (isLooping) "Loop enabled" else "Loop disabled",
                                    tint = if (isLooping) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.8f),
                                    modifier = Modifier.size(20.dp),
                                )
                            }

                            if (onShare != null) {
                                IconButton(
                                    onClick = onShare,
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = "Share video",
                                        tint = Color.White,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }

                            IconButton(
                                onClick = onOpenExternal,
                                modifier = Modifier.size(38.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = "Open externally",
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp),
                                )
                            }

                            if (onRequestDelete != null) {
                                IconButton(
                                    onClick = onRequestDelete,
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "Delete video",
                                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.92f),
                                        modifier = Modifier.size(19.dp),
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
private fun SlimVideoSeekBar(
    progressFraction: Float,
    bufferedFraction: Float,
    isScrubbing: Boolean,
    enabled: Boolean,
    onScrubStart: () -> Unit,
    onScrubMove: (Float) -> Unit,
    onScrubFinish: () -> Unit,
) {
    val activeColor = MaterialTheme.colorScheme.primary
    val thumbRadiusDp by animateFloatAsState(
        targetValue = if (isScrubbing) 8f else 6f,
        animationSpec = LilyMotion.TactileSpring,
        label = "seekThumbRadius",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(30.dp)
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
                .height(24.dp),
        ) {
            val trackHeight = 3.5.dp.toPx()
            val radius = CornerRadius(trackHeight / 2f, trackHeight / 2f)
            val centerY = size.height / 2f
            val topY = centerY - trackHeight / 2f
            val clampedProgress = progressFraction.coerceIn(0f, 1f)
            val clampedBuffered = bufferedFraction.coerceIn(clampedProgress, 1f)

            drawRoundRect(
                color = Color.White.copy(alpha = 0.24f),
                topLeft = Offset(0f, topY),
                size = Size(size.width, trackHeight),
                cornerRadius = radius,
            )

            if (clampedBuffered > 0f) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.42f),
                    topLeft = Offset(0f, topY),
                    size = Size(size.width * clampedBuffered, trackHeight),
                    cornerRadius = radius,
                )
            }

            val fillWidth = (size.width * clampedProgress).coerceAtLeast(0f)
            if (fillWidth > 0f) {
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(0f, topY),
                    size = Size(fillWidth, trackHeight),
                    cornerRadius = radius,
                )
            }

            val thumbRadiusPx = thumbRadiusDp.dp.toPx()
            val thumbX = (size.width * clampedProgress).coerceIn(thumbRadiusPx, size.width - thumbRadiusPx)
            drawCircle(
                color = Color.White,
                radius = thumbRadiusPx,
                center = Offset(thumbX, centerY),
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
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

private fun formatGalleryBytes(bytes: Long): String {
    if (bytes <= 0L) return ""
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes >= gb -> String.format(Locale.US, "%.1f GB", bytes / gb)
        bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
        bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}
