package com.lilystation.app.preview

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.drawable.Drawable
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.view.LayoutInflater
import android.widget.ImageView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.lilystation.app.R
import com.lilystation.app.engine.FavoritesStore
import com.lilystation.app.util.AndroidFileIntents
import com.lilystation.app.util.LilyDiagnostics
import com.lilystation.core.designsystem.theme.LilyMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

@Immutable
data class GalleryMediaItem(
    val file: File,
    val lastModifiedMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val durationMs: Long = 0L,
    val contentUri: Uri? = null,
)

private data class ViewportTile(
    val bitmap: ImageBitmap,
    val normL: Float,
    val normT: Float,
    val normR: Float,
    val normB: Float,
)

/**
 * Full-screen Google Photos-grade Photo & Video gallery viewer hosted inside the main
 * edge-to-edge Activity window with:
 * - ±1 neighbor pre-caching (`GalleryProEngine`)
 * - 1:1 `BitmapRegionDecoder` viewport tile overlay when zoomed (`1x`–`8x`)
 * - Animated GIF/WebP playback & Android 14+ Ultra HDR gainmap support
 * - 1-tap Clean Share (EXIF/GPS metadata stripped)
 * - Built-in Media3 ExoPlayer with Fit/Fill toggle, edge brightness/volume swipe,
 *   frame capture, and lossless MediaMuxer quick trim/mute
 */
@Composable
fun MediaGalleryViewer(
    items: List<GalleryMediaItem>,
    initialIndex: Int,
    onDismiss: () -> Unit,
    onShowDetails: (File) -> Unit,
    onShare: (File) -> Unit,
    onCleanShare: ((File) -> Unit)? = null,
    onOpenExternal: (File) -> Unit,
    onRequestDelete: (File) -> Unit,
    onCaptureVideoFrame: ((File, Long) -> Unit)? = null,
    onVideoFrameSaved: ((File) -> Unit)? = null,
    onRequestVideoTrim: ((File, Long) -> Unit)? = null,
    onToggleFavorite: ((File) -> Unit)? = null,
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
    val favorites by FavoritesStore.favorites.collectAsState()
    val isCurrentFavorite = remember(favorites, currentItem.file.absolutePath) {
        favorites.any { it.path == currentItem.file.absolutePath }
    }

    var chromeVisible by remember { mutableStateOf(true) }
    var isCurrentZoomed by remember { mutableStateOf(false) }
    var currentZoomScale by remember { mutableFloatStateOf(1f) }
    var resetZoomToken by remember { mutableIntStateOf(0) }
    var isVideoScrubbing by remember { mutableStateOf(false) }
    var isVideoLocked by remember { mutableStateOf(false) }
    var activeIsHdr by remember { mutableStateOf(false) }
    var activeDimensions by remember { mutableStateOf<Pair<Int, Int>?>(null) }

    // Restore window orientation on leaving gallery viewer cleanly
    DisposableEffect(view) {
        onDispose {
            view.context.findActivity()?.let { act ->
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                WindowCompat.getInsetsController(act.window, view).show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Force light system bar icons over dark backdrop + enable HDR color mode when viewing Ultra HDR.
    DisposableEffect(view, activeIsHdr) {
        val window = view.context.findActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevLightStatus = controller?.isAppearanceLightStatusBars
        val prevLightNav = controller?.isAppearanceLightNavigationBars
        val prevColorMode = window?.colorMode
        if (controller != null) {
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
        }
        if (window != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && activeIsHdr) {
            window.colorMode = ActivityInfo.COLOR_MODE_HDR
        }
        onDispose {
            if (controller != null) {
                if (prevLightStatus != null) controller.isAppearanceLightStatusBars = prevLightStatus
                if (prevLightNav != null) controller.isAppearanceLightNavigationBars = prevLightNav
            }
            if (window != null && prevColorMode != null) {
                window.colorMode = prevColorMode
            }
        }
    }

    // Smooth entry/exit + flagship Recent-Apps / one-finger 2D flick dismiss
    val entryScale = remember { Animatable(0.94f) }
    val entryAlpha = remember { Animatable(0f) }
    val dismissOffsetX = remember { Animatable(0f) }
    val dismissOffsetY = remember { Animatable(0f) }
    val dismissScaleExtra = remember { Animatable(1f) }
    val dismissAlpha = remember { Animatable(1f) }
    var isClosing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        launch { entryScale.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = 480f)) }
        launch { entryAlpha.animateTo(1f, tween(160)) }
    }

    val animateCloseAndDismiss: () -> Unit = {
        if (!isClosing) {
            isClosing = true
            scope.launch {
                val scaleJob = launch { dismissScaleExtra.animateTo(0.88f, tween(150, easing = FastOutLinearInEasing)) }
                val alphaJob = launch { dismissAlpha.animateTo(0f, tween(150, easing = FastOutLinearInEasing)) }
                scaleJob.join()
                alphaJob.join()
                onDismiss()
            }
        }
    }

    BackHandler(onBack = animateCloseAndDismiss)

    var activeFileSize by remember(currentItem.file.absolutePath) {
        mutableLongStateOf(currentItem.sizeBytes)
    }
    LaunchedEffect(currentItem.file.absolutePath, currentItem.sizeBytes) {
        if (currentItem.sizeBytes <= 0L) {
            activeFileSize = withContext(Dispatchers.IO) { currentItem.file.length() }
        }
    }

    // Prefetch ±1 neighbor images for instant crisp swiping
    LaunchedEffect(pagerState.currentPage, items) {
        isCurrentZoomed = false
        currentZoomScale = 1f
        isVideoScrubbing = false
        isVideoLocked = false
        activeIsHdr = false
        activeDimensions = null

        val neighbors = listOf(pagerState.currentPage - 1, pagerState.currentPage + 1)
        neighbors.forEach { idx ->
            items.getOrNull(idx)?.let { neighbor ->
                launch {
                    GalleryProEngine.prefetch(neighbor.file, maxPx = 2048)
                }
            }
        }
    }

    val dragDist = hypot(dismissOffsetX.value, dismissOffsetY.value)
    val dragProgress = (dragDist / 480f).coerceIn(0f, 1f)
    val isDismissDragging = dragProgress > 0.01f
    val backdropAlpha = ((1f - dragProgress * 0.92f) * dismissAlpha.value * entryAlpha.value).coerceIn(0f, 1f)
    val cardScale = ((1f - dragProgress * 0.28f).coerceIn(0.68f, 1f) * entryScale.value * dismissScaleExtra.value)
    val cardCornerDp = (dragProgress * 28f).dp
    val chromeDragAlpha = ((1f - dragProgress * 4.5f) * dismissAlpha.value * entryAlpha.value).coerceIn(0f, 1f)

    val latestIsCurrentZoomed by rememberUpdatedState(isCurrentZoomed)
    val latestIsVideoScrubbing by rememberUpdatedState(isVideoScrubbing)
    val latestIsVideoLocked by rememberUpdatedState(isVideoLocked)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(12f)
            .background(Color.Black.copy(alpha = backdropAlpha)),
    ) {
        // Sibling touch-absorber behind pager so tabs below cannot receive clicks without touching HorizontalPager swipes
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
                    translationX = dismissOffsetX.value
                    translationY = dismissOffsetY.value
                    scaleX = cardScale
                    scaleY = cardScale
                    alpha = dismissAlpha.value * entryAlpha.value
                }
                .clip(RoundedCornerShape(cardCornerDp))
                .pointerInput(Unit) {
                    val touchSlop = viewConfiguration.touchSlop
                    val dismissThresholdPx = 135.dp.toPx()
                    val velocityTracker = VelocityTracker()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val pointerId = down.id
                        velocityTracker.resetTracking()
                        velocityTracker.addPosition(down.uptimeMillis, down.position)
                        var totalDx = 0f
                        var totalDy = 0f
                        var verticalLocked = false
                        var aborted = false

                        while (true) {
                            val event = awaitPointerEvent()
                            if (isClosing || latestIsCurrentZoomed || latestIsVideoScrubbing || latestIsVideoLocked || event.changes.count { it.pressed } > 1) {
                                aborted = true
                                break
                            }
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) break
                            if (change.isConsumed) {
                                aborted = true
                                break
                            }

                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val delta = change.position - change.previousPosition
                            totalDx += delta.x
                            totalDy += delta.y

                            if (!verticalLocked) {
                                if (abs(totalDx) > touchSlop && abs(totalDx) >= abs(totalDy)) {
                                    aborted = true
                                    break
                                }
                                if (abs(totalDy) > touchSlop * 1.15f && abs(totalDy) > abs(totalDx) * 1.35f) {
                                    verticalLocked = true
                                    scope.launch {
                                        dismissOffsetX.stop()
                                        dismissOffsetY.stop()
                                    }
                                }
                            }

                            if (verticalLocked && (delta.x != 0f || delta.y != 0f)) {
                                change.consume()
                                scope.launch {
                                    dismissOffsetX.snapTo((dismissOffsetX.value + delta.x * 0.78f).coerceIn(-520f, 520f))
                                    dismissOffsetY.snapTo((dismissOffsetY.value + delta.y).coerceIn(-760f, 760f))
                                }
                            }
                        }

                        val velY = runCatching { velocityTracker.calculateVelocity().y }.getOrDefault(0f)
                        val shouldDismiss = verticalLocked && !aborted && (
                            abs(dismissOffsetY.value) > dismissThresholdPx || abs(velY) > 850f
                        )
                        if (shouldDismiss && !isClosing) {
                            isClosing = true
                            val dir = when {
                                abs(velY) > 250f -> if (velY >= 0f) 1f else -1f
                                dismissOffsetY.value >= 0f -> 1f
                                else -> -1f
                            }
                            scope.launch {
                                val targetY = dismissOffsetY.value + dir * 420f
                                val yJob = launch { dismissOffsetY.animateTo(targetY, tween(175, easing = FastOutLinearInEasing)) }
                                val sJob = launch { dismissScaleExtra.animateTo(0.76f, tween(175, easing = FastOutLinearInEasing)) }
                                val aJob = launch { dismissAlpha.animateTo(0f, tween(165, easing = FastOutLinearInEasing)) }
                                yJob.join()
                                sJob.join()
                                aJob.join()
                                onDismiss()
                            }
                        } else if (!isClosing && (dismissOffsetX.value != 0f || dismissOffsetY.value != 0f)) {
                            scope.launch {
                                val resetSpring = spring<Float>(dampingRatio = 0.82f, stiffness = 520f)
                                launch { dismissOffsetX.animateTo(0f, resetSpring) }
                                launch { dismissOffsetY.animateTo(0f, resetSpring) }
                            }
                        }
                    }
                },
        ) {
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                userScrollEnabled = !isCurrentZoomed && !isVideoScrubbing && !isVideoLocked && !isDismissDragging,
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
                        isDismissDragging = isDismissDragging,
                        isLocked = isVideoLocked,
                        onSetLocked = { locked ->
                            if (isActivePage) isVideoLocked = locked
                        },
                        onSetChromeVisible = { chromeVisible = it },
                        onScrubbingChanged = { scrubbing ->
                            if (isActivePage) isVideoScrubbing = scrubbing
                        },
                        onShare = { onShare(item.file) },
                        onOpenExternal = { onOpenExternal(item.file) },
                        onRequestDelete = { onRequestDelete(item.file) },
                        onVideoFrameSaved = onVideoFrameSaved,
                        onCaptureFrameFallback = onCaptureVideoFrame?.let { handler ->
                            { posMs -> handler(item.file, posMs) }
                        },
                        onRequestTrim = onRequestVideoTrim?.let { handler ->
                            { durMs -> handler(item.file, durMs) }
                        },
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
                        onDecodedMetadata = { decoded ->
                            if (isActivePage) {
                                activeIsHdr = decoded.hasGainmap
                                activeDimensions = decoded.sourceWidth to decoded.sourceHeight
                            }
                        },
                        onOpenExternal = { onOpenExternal(item.file) },
                    )
                }
            }
        }

        // Unified translucent Top Bar (fades immediately during dismiss drag so nothing overlaps screens below)
        androidx.compose.animation.AnimatedVisibility(
            visible = chromeVisible && (!currentIsVideo || !isVideoLocked) && !isDismissDragging,
            enter = fadeIn(LilyMotion.EffectsSpring),
            exit = fadeOut(LilyMotion.EffectsSpring),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .graphicsLayer { alpha = chromeDragAlpha },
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
                    IconButton(onClick = animateCloseAndDismiss) {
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
                        val dimPart = activeDimensions?.let { " · ${it.first}×${it.second}" }.orEmpty()
                        Text(
                            text = "${pagerState.currentPage + 1} / ${items.size}$sizePart$dimPart",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (!currentIsVideo && activeIsHdr) {
                        Surface(
                            color = Color(0xFFFFD54F).copy(alpha = 0.20f),
                            contentColor = Color(0xFFFFE082),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, Color(0xFFFFE082).copy(alpha = 0.45f)),
                        ) {
                            Text(
                                text = "HDR",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                        Spacer(Modifier.width(4.dp))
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
                    IconButton(
                        onClick = {
                            if (onToggleFavorite != null) {
                                onToggleFavorite(currentItem.file)
                            } else {
                                scope.launch { FavoritesStore.toggle(currentItem.file) }
                            }
                        },
                    ) {
                        Icon(
                            imageVector = if (isCurrentFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                            contentDescription = if (isCurrentFavorite) "Remove from Favorites" else "Add to Favorites",
                            tint = if (isCurrentFavorite) Color(0xFFFFD54F) else Color.White,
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

        // Photo-only centered floating pill action dock
        androidx.compose.animation.AnimatedVisibility(
            visible = chromeVisible && !currentIsVideo && !isDismissDragging,
            enter = fadeIn(LilyMotion.EffectsSpring),
            exit = fadeOut(LilyMotion.EffectsSpring),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .graphicsLayer { alpha = chromeDragAlpha },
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
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    color = Color(0xFF141418).copy(alpha = 0.82f),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(28.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                ) {
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GalleryBarButton(
                            icon = Icons.Rounded.Share,
                            label = "Share",
                            onClick = { onShare(currentItem.file) },
                        )
                        if (onCleanShare != null) {
                            GalleryBarButton(
                                icon = Icons.Rounded.PrivacyTip,
                                label = "Clean",
                                onClick = { onCleanShare(currentItem.file) },
                            )
                        }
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
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint.copy(alpha = 0.92f),
                maxLines = 1,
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
    onDecodedMetadata: (DecodedGalleryImage) -> Unit,
    onOpenExternal: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val preCached = remember(item.file.absolutePath) { GalleryProEngine.peek(item.file) }
    val quickThumb = remember(item.file.absolutePath, item.lastModifiedMs) {
        preCached?.bitmap
            ?: ThumbnailCache.peek(item.file.absolutePath, item.lastModifiedMs, sizePx = 280)
            ?: ThumbnailCache.peek(item.file.absolutePath, item.lastModifiedMs, sizePx = 192)
    }

    var fullBitmap by remember(item.file.absolutePath) { mutableStateOf<ImageBitmap?>(quickThumb) }
    var animatedDrawable by remember(item.file.absolutePath) { mutableStateOf<Drawable?>(null) }
    var isAnimated by remember(item.file.absolutePath) { mutableStateOf(preCached?.isAnimated ?: false) }
    var failed by remember(item.file.absolutePath) { mutableStateOf(false) }

    val scaleAnim = remember(item.file.absolutePath) { Animatable(1f) }
    val offsetXAnim = remember(item.file.absolutePath) { Animatable(0f) }
    val offsetYAnim = remember(item.file.absolutePath) { Animatable(0f) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var viewportTile by remember(item.file.absolutePath) { mutableStateOf<ViewportTile?>(null) }

    LaunchedEffect(preCached) {
        if (preCached != null) onDecodedMetadata(preCached)
    }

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
        val decoded = GalleryProEngine.loadDisplayImage(item.file, maxPx = 2048)
        if (decoded != null) {
            fullBitmap = decoded.bitmap
            isAnimated = decoded.isAnimated
            onDecodedMetadata(decoded)
            if (decoded.isAnimated) {
                animatedDrawable = GalleryProEngine.loadAnimatedDrawable(item.file)
            }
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

    // 1:1 BitmapRegionDecoder viewport tile when zoomed > 1.6x
    val activeBitmap = fullBitmap
    LaunchedEffect(scaleAnim.value, offsetXAnim.value, offsetYAnim.value, boxSize, activeBitmap, isAnimated) {
        if (scaleAnim.value <= 1.6f || isAnimated || activeBitmap == null || boxSize.width <= 0 || boxSize.height <= 0) {
            if (viewportTile != null) viewportTile = null
            return@LaunchedEffect
        }
        delay(140L)

        val boxW = boxSize.width.toFloat()
        val boxH = boxSize.height.toFloat()
        val imgW = activeBitmap.width.toFloat().coerceAtLeast(1f)
        val imgH = activeBitmap.height.toFloat().coerceAtLeast(1f)
        val fitScale = minOf(boxW / imgW, boxH / imgH)
        val fittedW = imgW * fitScale
        val fittedH = imgH * fitScale
        val imgLeft1x = (boxW - fittedW) / 2f
        val imgTop1x = (boxH - fittedH) / 2f

        val s = scaleAnim.value
        val ox = offsetXAnim.value
        val oy = offsetYAnim.value
        val cx = boxW / 2f
        val cy = boxH / 2f

        val visLeft1x = cx + (0f - cx - ox) / s
        val visRight1x = cx + (boxW - cx - ox) / s
        val visTop1x = cy + (0f - cy - oy) / s
        val visBottom1x = cy + (boxH - cy - oy) / s

        val normL = ((visLeft1x - imgLeft1x) / fittedW).coerceIn(0f, 1f)
        val normR = ((visRight1x - imgLeft1x) / fittedW).coerceIn(0f, 1f)
        val normT = ((visTop1x - imgTop1x) / fittedH).coerceIn(0f, 1f)
        val normB = ((visBottom1x - imgTop1x) / fittedH).coerceIn(0f, 1f)

        if ((normR - normL) <= 0.02f || (normB - normT) <= 0.02f) return@LaunchedEffect

        val tileBmp = GalleryProEngine.decodeViewportTile(
            file = item.file,
            normLeft = normL,
            normTop = normT,
            normRight = normR,
            normBottom = normB,
            maxOutputPx = 1600,
        )
        if (tileBmp != null) {
            viewportTile = ViewportTile(tileBmp, normL, normT, normR, normB)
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
                            val newScale = (scaleAnim.value * zoom).coerceIn(1f, 8f)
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

            isAnimated && animatedDrawable != null -> {
                AndroidView(
                    factory = { ctx ->
                        ImageView(ctx).apply {
                            scaleType = ImageView.ScaleType.FIT_CENTER
                            isClickable = false
                            isFocusable = false
                        }
                    },
                    update = { iv ->
                        val cur = animatedDrawable
                        if (iv.drawable !== cur) iv.setImageDrawable(cur)
                    },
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

            fullBitmap == null -> CircularProgressIndicator(color = Color.White)

            else -> {
                val base = fullBitmap!!
                Image(
                    bitmap = base,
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

                val tile = viewportTile
                if (tile != null && scaleAnim.value > 1.55f && boxSize.width > 0 && boxSize.height > 0) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val boxW = size.width
                        val boxH = size.height
                        val imgW = base.width.toFloat().coerceAtLeast(1f)
                        val imgH = base.height.toFloat().coerceAtLeast(1f)
                        val fitScale = minOf(boxW / imgW, boxH / imgH)
                        val fittedW = imgW * fitScale
                        val fittedH = imgH * fitScale
                        val imgLeft1x = (boxW - fittedW) / 2f
                        val imgTop1x = (boxH - fittedH) / 2f

                        val s = scaleAnim.value
                        val ox = offsetXAnim.value
                        val oy = offsetYAnim.value
                        val cx = boxW / 2f
                        val cy = boxH / 2f

                        val leftPx = cx + (imgLeft1x + tile.normL * fittedW - cx) * s + ox
                        val topPx = cy + (imgTop1x + tile.normT * fittedH - cy) * s + oy
                        val widthPx = (tile.normR - tile.normL) * fittedW * s
                        val heightPx = (tile.normB - tile.normT) * fittedH * s

                        drawImage(
                            image = tile.bitmap,
                            dstOffset = IntOffset(leftPx.roundToInt(), topPx.roundToInt()),
                            dstSize = IntSize(widthPx.roundToInt().coerceAtLeast(1), heightPx.roundToInt().coerceAtLeast(1)),
                            filterQuality = FilterQuality.High,
                        )
                    }
                }
            }
        }
    }
}

private enum class EdgeDragKind { BRIGHTNESS, VOLUME }

/**
 * In-app Media3 [ExoPlayer] video player hardened for large files with:
 * - Bounded `DefaultLoadControl` + decoder fallback + image-cache trim
 * - Automatic audio handoff (`GlobalAudioPlayer.pause()`) & long-video resume tracking
 * - Top-layer cumulative `-10s`/`+10s` side seek indicators, Hold-to-2x speed, & screen lock
 * - Portrait <-> Landscape rotation toggle with Auto-Fit & immersive fullscreen
 * - Crisp 1-row fixed bottom bar + `⋮` overflow menu + silent 4-corner glass screenshot animation
 */
@androidx.annotation.OptIn(UnstableApi::class)
@SuppressLint("ClickableViewAccessibility")
@Composable
fun InAppVideoPlayerPane(
    file: File,
    contentUri: Uri?,
    isActivePage: Boolean,
    chromeVisible: Boolean,
    isDismissDragging: Boolean = false,
    isLocked: Boolean = false,
    onSetLocked: (Boolean) -> Unit = {},
    onSetChromeVisible: (Boolean) -> Unit,
    onScrubbingChanged: (Boolean) -> Unit,
    onShare: (() -> Unit)? = null,
    onOpenExternal: () -> Unit,
    onRequestDelete: (() -> Unit)? = null,
    onVideoFrameSaved: ((File) -> Unit)? = null,
    onCaptureFrameFallback: ((Long) -> Unit)? = null,
    onRequestTrim: ((Long) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val audioManager = remember(context) {
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    var playerInstance by remember(file.absolutePath, isActivePage) { mutableStateOf<ExoPlayer?>(null) }
    var isPlaying by remember(file.absolutePath, isActivePage) { mutableStateOf(false) }
    var isBuffering by remember(file.absolutePath, isActivePage) { mutableStateOf(true) }
    var playbackError by remember(file.absolutePath, isActivePage) { mutableStateOf<String?>(null) }
    var durationMs by remember(file.absolutePath) { mutableLongStateOf(0L) }
    var positionMs by remember(file.absolutePath) { mutableLongStateOf(0L) }
    var bufferedMs by remember(file.absolutePath) { mutableLongStateOf(0L) }
    var isMuted by remember { mutableStateOf(false) }
    var isLooping by remember { mutableStateOf(false) }
    var fillCrop by remember { mutableStateOf(false) }
    var speedIdx by remember { mutableIntStateOf(1) }
    val speedOptions = remember { listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f) }

    var isSeeking by remember { mutableStateOf(false) }
    var seekFractionDraft by remember { mutableFloatStateOf(0f) }
    var paneSize by remember { mutableStateOf(IntSize.Zero) }
    var interactionNonce by remember { mutableIntStateOf(0) }

    // Cumulative seek feedback (separate display label prevents +0s glitch during fade-out)
    var seekFeedbackDir by remember { mutableIntStateOf(0) }
    var seekAccumSec by remember { mutableIntStateOf(0) }
    var seekPopupVisible by remember { mutableStateOf(false) }
    var lastSeekDir by remember { mutableIntStateOf(0) }
    var lastSeekLabel by remember { mutableStateOf("") }
    var seekResetJob by remember { mutableStateOf<Job?>(null) }

    var edgeHudState by remember { mutableStateOf<Pair<EdgeDragKind, Int>?>(null) }
    var holdFastForwardActive by remember { mutableStateOf(false) }
    var showUnlockPill by remember { mutableStateOf(false) }
    var resumeBadgeLabel by remember(file.absolutePath) { mutableStateOf<String?>(null) }
    var videoMenuExpanded by remember { mutableStateOf(false) }

    // Silent native screenshot effect state
    val shutterAnim = remember { Animatable(0f) }
    var shutterActive by remember { mutableStateOf(false) }
    var capturedCard by remember(file.absolutePath) { mutableStateOf<CapturedFrameResult?>(null) }

    // Immersive fullscreen bars when watching in Landscape with hidden chrome
    LaunchedEffect(isActivePage, isLandscape, chromeVisible, isLocked) {
        val window = view.context.findActivity()?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        if (isActivePage && isLandscape && (!chromeVisible || isLocked)) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Restore window brightness when leaving video
    DisposableEffect(view) {
        val window = view.context.findActivity()?.window
        val prevBrightness = window?.attributes?.screenBrightness
        onDispose {
            if (window != null && prevBrightness != null) {
                val lp = window.attributes
                lp.screenBrightness = prevBrightness
                window.attributes = lp
            }
        }
    }

    if (isActivePage) {
        DisposableEffect(file.absolutePath, contentUri) {
            val appCtx = context.applicationContext
            GlobalAudioPlayer.pause()
            val fileBytes = runCatching { file.length() }.getOrDefault(0L)
            if (fileBytes > 80L * 1024L * 1024L) {
                GalleryProEngine.clearCache()
            }
            LilyDiagnostics.log("Video", "Open ${file.name} (${formatGalleryBytes(fileBytes)})")

            val loadControl = DefaultLoadControl.Builder()
                .setBufferDurationsMs(3_000, 15_000, 1_000, 2_000)
                .setTargetBufferBytes(16 * 1024 * 1024)
                .setPrioritizeTimeOverSizeThresholds(false)
                .build()
            val renderersFactory = DefaultRenderersFactory(appCtx)
                .setEnableDecoderFallback(true)

            val player = ExoPlayer.Builder(appCtx, renderersFactory)
                .setLoadControl(loadControl)
                .setHandleAudioBecomingNoisy(true)
                .build()

            val mediaUri = contentUri ?: Uri.fromFile(file)
            player.setMediaItem(MediaItem.fromUri(mediaUri))
            player.repeatMode = if (isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            player.volume = if (isMuted) 0f else 1f
            player.setPlaybackSpeed(speedOptions[speedIdx])

            var resumeApplied = false
            val savedResumeMs = VideoResumeStore.load(appCtx, file.absolutePath)

            val listener = object : Player.Listener {
                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }

                override fun onPlaybackStateChanged(state: Int) {
                    isBuffering = state == Player.STATE_BUFFERING
                    if (state == Player.STATE_READY) {
                        val dur = player.duration.coerceAtLeast(0L)
                        durationMs = dur
                        if (!resumeApplied && savedResumeMs in 5_000L until (dur - 6_000L)) {
                            resumeApplied = true
                            player.seekTo(savedResumeMs)
                            positionMs = savedResumeMs
                            resumeBadgeLabel = "Resumed ${formatGalleryDuration(savedResumeMs)}"
                        }
                    } else if (state == Player.STATE_ENDED) {
                        isPlaying = false
                        positionMs = durationMs
                        VideoResumeStore.save(appCtx, file.absolutePath, 0L, durationMs)
                        onSetChromeVisible(true)
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    LilyDiagnostics.log("VideoError", "${file.name} [${error.errorCodeName}]: ${error.message}")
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
                    val cur = player.currentPosition.coerceAtLeast(0L)
                    val dur = player.duration.coerceAtLeast(durationMs)
                    VideoResumeStore.save(appCtx, file.absolutePath, cur, dur)
                    player.pause()
                }
            }
            lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

            onDispose {
                val cur = runCatching { player.currentPosition.coerceAtLeast(0L) }.getOrDefault(0L)
                val dur = runCatching { player.duration.coerceAtLeast(durationMs) }.getOrDefault(durationMs)
                VideoResumeStore.save(appCtx, file.absolutePath, cur, dur)
                lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
                player.removeListener(listener)
                runCatching { player.release() }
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

        LaunchedEffect(chromeVisible, isPlaying, isSeeking, interactionNonce, videoMenuExpanded) {
            if (chromeVisible && isPlaying && !isSeeking && !videoMenuExpanded) {
                delay(3200L)
                onSetChromeVisible(false)
            }
        }
    }

    LaunchedEffect(resumeBadgeLabel) {
        if (resumeBadgeLabel != null) {
            delay(2200L)
            resumeBadgeLabel = null
        }
    }

    LaunchedEffect(showUnlockPill, isLocked) {
        if (showUnlockPill && isLocked) {
            delay(2500L)
            showUnlockPill = false
        }
    }

    LaunchedEffect(capturedCard) {
        if (capturedCard != null) {
            delay(2800L)
            capturedCard = null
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

            val dir = if (deltaMs < 0L) -1 else 1
            val deltaSec = (abs(deltaMs) / 1000L).toInt().coerceAtLeast(1)
            val totalSec = if (seekFeedbackDir == dir) seekAccumSec + deltaSec else deltaSec
            seekAccumSec = totalSec
            seekFeedbackDir = dir
            lastSeekDir = dir
            lastSeekLabel = if (dir < 0) "« -${totalSec}s" else "+${totalSec}s »"
            seekPopupVisible = true
            seekResetJob?.cancel()
            seekResetJob = scope.launch {
                delay(800L)
                seekPopupVisible = false
                seekFeedbackDir = 0
                seekAccumSec = 0
            }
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

    val toggleOrientation: () -> Unit = {
        view.context.findActivity()?.let { act ->
            val enteringLandscape = !isLandscape
            fillCrop = false // Always Auto-Fit when rotating orientation
            act.requestedOrientation = if (enteringLandscape) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            }
            interactionNonce++
        }
    }

    val triggerSilentScreenshot: () -> Unit = {
        val capturePos = positionMs
        interactionNonce++
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        scope.launch {
            shutterActive = true
            shutterAnim.snapTo(0f)
            shutterAnim.animateTo(1f, tween(durationMillis = 280, easing = FastOutSlowInEasing))
            shutterActive = false
        }
        scope.launch {
            GalleryProEngine.captureVideoFrameWithPreview(context, file, capturePos)
                .onSuccess { result ->
                    capturedCard = result
                    onVideoFrameSaved?.invoke(result.file)
                }
                .onFailure {
                    onCaptureFrameFallback?.invoke(capturePos)
                }
        }
    }

    val latestChromeVisible by rememberUpdatedState(chromeVisible)
    val latestIsLocked by rememberUpdatedState(isLocked)
    val latestSpeedIdx by rememberUpdatedState(speedIdx)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(if (isDismissDragging) Color.Transparent else Color.Black)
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
                    pv.resizeMode = if (fillCrop) {
                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    } else {
                        AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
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

        // Transparent Compose overlay handling tap/double-tap, Hold-to-2x, & edge vertical swipe
        if (playbackError == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(file.absolutePath, paneSize) {
                        detectTapGestures(
                            onTap = {
                                if (latestIsLocked) {
                                    showUnlockPill = !showUnlockPill
                                } else {
                                    onSetChromeVisible(!latestChromeVisible)
                                    interactionNonce++
                                }
                            },
                            onDoubleTap = { offset ->
                                if (latestIsLocked) {
                                    showUnlockPill = true
                                    return@detectTapGestures
                                }
                                val width = paneSize.width.toFloat().coerceAtLeast(1f)
                                when {
                                    offset.x < width * 0.35f -> performSeekDelta(-10_000L)
                                    offset.x > width * 0.65f -> performSeekDelta(10_000L)
                                    else -> togglePlayPause()
                                }
                            },
                        )
                    }
                    .pointerInput(file.absolutePath, isActivePage) {
                        if (!isActivePage) return@pointerInput
                        val touchSlop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (latestIsLocked) return@awaitEachGesture
                            var movedTooMuch = false
                            var holdActivated = false
                            val holdJob = scope.launch {
                                delay(320L)
                                if (!movedTooMuch) {
                                    holdActivated = true
                                    holdFastForwardActive = true
                                    playerInstance?.setPlaybackSpeed(2.0f)
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                            }
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.changes.count { it.pressed } > 1) {
                                        movedTooMuch = true
                                        break
                                    }
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) break
                                    val dist = (change.position - down.position).getDistance()
                                    if (!holdActivated && dist > touchSlop) {
                                        movedTooMuch = true
                                        break
                                    }
                                    if (holdActivated) {
                                        change.consume()
                                    }
                                }
                            } finally {
                                holdJob.cancel()
                                if (holdActivated) {
                                    holdFastForwardActive = false
                                    playerInstance?.setPlaybackSpeed(speedOptions[latestSpeedIdx])
                                }
                            }
                        }
                    }
                    .pointerInput(file.absolutePath, paneSize) {
                        val touchSlop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (latestIsLocked) return@awaitEachGesture
                            val width = paneSize.width.toFloat().coerceAtLeast(1f)
                            val height = paneSize.height.toFloat().coerceAtLeast(1f)
                            val kind = when {
                                down.position.x < width * 0.25f -> EdgeDragKind.BRIGHTNESS
                                down.position.x > width * 0.75f -> EdgeDragKind.VOLUME
                                else -> return@awaitEachGesture
                            }

                            var totalDx = 0f
                            var totalDy = 0f
                            var locked = false
                            val window = view.context.findActivity()?.window
                            var brightnessFrac = window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: 0.5f
                            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                            var volFrac = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol.toFloat()

                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.changes.count { it.pressed } > 1) break
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break

                                val delta = change.position - change.previousPosition
                                totalDx += delta.x
                                totalDy += delta.y

                                if (!locked) {
                                    if (abs(totalDx) > touchSlop && abs(totalDx) >= abs(totalDy)) {
                                        break
                                    }
                                    if (abs(totalDy) > touchSlop * 1.1f && abs(totalDy) > abs(totalDx) * 1.6f) {
                                        locked = true
                                    }
                                }

                                if (locked && delta.y != 0f) {
                                    change.consume()
                                    val deltaFrac = -delta.y / (height * 0.65f)
                                    if (kind == EdgeDragKind.BRIGHTNESS && window != null) {
                                        brightnessFrac = (brightnessFrac + deltaFrac).coerceIn(0.05f, 1.0f)
                                        val lp = window.attributes
                                        lp.screenBrightness = brightnessFrac
                                        window.attributes = lp
                                        edgeHudState = EdgeDragKind.BRIGHTNESS to (brightnessFrac * 100f).roundToInt()
                                    } else if (kind == EdgeDragKind.VOLUME) {
                                        volFrac = (volFrac + deltaFrac).coerceIn(0f, 1f)
                                        val step = (volFrac * maxVol).roundToInt().coerceIn(0, maxVol)
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, step, 0)
                                        edgeHudState = EdgeDragKind.VOLUME to (volFrac * 100f).roundToInt()
                                    }
                                }
                            }
                            edgeHudState = null
                        }
                    },
            )
        }

        if (isBuffering && playbackError == null && player != null) {
            CircularProgressIndicator(
                color = Color.White.copy(alpha = 0.88f),
                modifier = Modifier.size(44.dp),
            )
        }

        // Transient Edge Brightness / Volume HUD
        AnimatedVisibility(
            visible = edgeHudState != null,
            enter = fadeIn(LilyMotion.EffectsSpring) + scaleIn(LilyMotion.TactileSpring),
            exit = fadeOut(LilyMotion.EffectsSpring) + scaleOut(LilyMotion.TactileSpring),
            modifier = Modifier.align(Alignment.Center),
        ) {
            edgeHudState?.let { (kind, pct) ->
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    contentColor = Color.White,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (kind == EdgeDragKind.BRIGHTNESS) {
                                Icons.Rounded.BrightnessMedium
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            },
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "$pct%",
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        // Hold-to-2x Speed top pill
        AnimatedVisibility(
            visible = holdFastForwardActive,
            enter = fadeIn(LilyMotion.EffectsSpring) + scaleIn(LilyMotion.TactileSpring),
            exit = fadeOut(LilyMotion.EffectsSpring) + scaleOut(LilyMotion.TactileSpring),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp),
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.76f),
                contentColor = Color.White,
                shape = CircleShape,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "2.0x ▶▶",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        // Resumed timestamp notification pill for long videos
        AnimatedVisibility(
            visible = resumeBadgeLabel != null && !holdFastForwardActive,
            enter = fadeIn(LilyMotion.EffectsSpring),
            exit = fadeOut(LilyMotion.EffectsSpring),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp),
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.72f),
                contentColor = Color.White,
                shape = CircleShape,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
            ) {
                Text(
                    text = resumeBadgeLabel.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }

        // Dead-centered floating Play / Pause / +/-10s overlay
        androidx.compose.animation.AnimatedVisibility(
            visible = chromeVisible && !isLocked && !isDismissDragging && playbackError == null && player != null && !isBuffering && edgeHudState == null,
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

        // Cumulative double-tap / seek indicator floating cleanly above center controls
        androidx.compose.animation.AnimatedVisibility(
            visible = seekPopupVisible && lastSeekLabel.isNotEmpty() && edgeHudState == null && !isDismissDragging,
            enter = fadeIn(LilyMotion.EffectsSpring) + scaleIn(LilyMotion.TactileSpring),
            exit = fadeOut(LilyMotion.EffectsSpring) + scaleOut(LilyMotion.TactileSpring),
            modifier = Modifier
                .align(Alignment.Center)
                .offset(x = if (lastSeekDir < 0) (-52).dp else 52.dp, y = (-76).dp),
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                contentColor = Color.White,
                shape = CircleShape,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
            ) {
                Text(
                    text = lastSeekLabel,
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                )
            }
        }

        // Floating Lock-Screen unlock pill
        androidx.compose.animation.AnimatedVisibility(
            visible = isLocked && showUnlockPill && !isDismissDragging,
            enter = fadeIn(LilyMotion.EffectsSpring) + scaleIn(LilyMotion.TactileSpring),
            exit = fadeOut(LilyMotion.EffectsSpring) + scaleOut(LilyMotion.TactileSpring),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 32.dp),
        ) {
            Surface(
                onClick = {
                    onSetLocked(false)
                    showUnlockPill = false
                    onSetChromeVisible(true)
                },
                color = Color(0xFF141418).copy(alpha = 0.82f),
                contentColor = Color.White,
                shape = CircleShape,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "Screen Locked • Tap to unlock",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }

        // Unified bottom HUD (scrubber + timestamps + fixed 1-row 6-action bar + overflow menu)
        androidx.compose.animation.AnimatedVisibility(
            visible = chromeVisible && !isLocked && !isDismissDragging && playbackError == null && player != null,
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
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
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

                        // Fixed 1-row 6-item primary bar (fits cleanly on 360dp+ without horizontal scroll)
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
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = if (isMuted) "Unmute" else "Mute",
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp),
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
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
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
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = if (isLooping) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                    contentDescription = if (isLooping) "Loop enabled" else "Loop disabled",
                                    tint = if (isLooping) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.82f),
                                    modifier = Modifier.size(19.dp),
                                )
                            }

                            IconButton(
                                onClick = toggleOrientation,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ScreenRotation,
                                    contentDescription = if (isLandscape) "Portrait mode" else "Landscape fullscreen",
                                    tint = if (isLandscape) MaterialTheme.colorScheme.primary else Color.White,
                                    modifier = Modifier.size(19.dp),
                                )
                            }

                            if (onShare != null) {
                                IconButton(
                                    onClick = onShare,
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = "Share video",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            Box {
                                IconButton(
                                    onClick = { videoMenuExpanded = true },
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = "Video tools",
                                        tint = Color.White,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                                DropdownMenu(
                                    expanded = videoMenuExpanded,
                                    onDismissRequest = { videoMenuExpanded = false },
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(if (fillCrop) "Zoom: Fill Screen (Active)" else "Zoom: Fit Screen") },
                                        leadingIcon = { Icon(Icons.Rounded.AspectRatio, contentDescription = null) },
                                        trailingIcon = if (fillCrop) {
                                            { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        } else {
                                            null
                                        },
                                        onClick = {
                                            videoMenuExpanded = false
                                            fillCrop = !fillCrop
                                            interactionNonce++
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Capture Frame (Screenshot)") },
                                        leadingIcon = { Icon(Icons.Rounded.PhotoCamera, contentDescription = null) },
                                        onClick = {
                                            videoMenuExpanded = false
                                            triggerSilentScreenshot()
                                        },
                                    )
                                    if (onRequestTrim != null && durationMs > 1000L) {
                                        DropdownMenuItem(
                                            text = { Text("Trim / Mute Clip") },
                                            leadingIcon = { Icon(Icons.Rounded.ContentCut, contentDescription = null) },
                                            onClick = {
                                                videoMenuExpanded = false
                                                playerInstance?.pause()
                                                onRequestTrim(durationMs)
                                            },
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Lock Screen") },
                                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                                        onClick = {
                                            videoMenuExpanded = false
                                            onSetLocked(true)
                                            onSetChromeVisible(false)
                                            showUnlockPill = true
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Open Externally") },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null) },
                                        onClick = {
                                            videoMenuExpanded = false
                                            onOpenExternal()
                                        },
                                    )
                                    if (onRequestDelete != null) {
                                        DropdownMenuItem(
                                            text = {
                                                Text("Delete Video", color = MaterialTheme.colorScheme.error)
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Rounded.Delete,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.error,
                                                )
                                            },
                                            onClick = {
                                                videoMenuExpanded = false
                                                onRequestDelete()
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Silent Native Android Screenshot 4-corner glass shutter & flash overlay
        if (shutterActive) {
            val t = shutterAnim.value
            val flashAlpha = ((1f - (t / 0.55f)).coerceIn(0f, 1f)) * 0.45f
            val cornerAlpha = (1f - ((t - 0.35f).coerceAtLeast(0f) / 0.65f)).coerceIn(0f, 1f)
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (flashAlpha > 0f) {
                    drawRect(color = Color.White.copy(alpha = flashAlpha))
                }
                val inset = (6.dp.toPx() + t * 20.dp.toPx())
                val len = 34.dp.toPx()
                val rad = 18.dp.toPx()
                val strokePx = 4.dp.toPx()
                val glowStrokePx = 9.dp.toPx()
                val w = size.width
                val h = size.height

                val cornersPath = Path().apply {
                    // Top-Left
                    moveTo(inset, inset + len)
                    lineTo(inset, inset + rad)
                    quadraticTo(inset, inset, inset + rad, inset)
                    lineTo(inset + len, inset)
                    // Top-Right
                    moveTo(w - inset - len, inset)
                    lineTo(w - inset - rad, inset)
                    quadraticTo(w - inset, inset, w - inset, inset + rad)
                    lineTo(w - inset, inset + len)
                    // Bottom-Right
                    moveTo(w - inset, h - inset - len)
                    lineTo(w - inset, h - inset - rad)
                    quadraticTo(w - inset, h - inset, w - inset - rad, h - inset)
                    lineTo(w - inset - len, h - inset)
                    // Bottom-Left
                    moveTo(inset + len, h - inset)
                    lineTo(inset + rad, h - inset)
                    quadraticTo(inset, h - inset, inset, h - inset - rad)
                    lineTo(inset, h - inset - len)
                }

                drawPath(
                    path = cornersPath,
                    color = Color.White.copy(alpha = cornerAlpha * 0.28f),
                    style = Stroke(width = glowStrokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                drawPath(
                    path = cornersPath,
                    color = Color.White.copy(alpha = cornerAlpha * 0.92f),
                    style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }

        // Floating glass thumbnail preview card on frame capture
        AnimatedVisibility(
            visible = capturedCard != null,
            enter = fadeIn(LilyMotion.EffectsSpring) + scaleIn(LilyMotion.TactileSpring, initialScale = 0.78f),
            exit = fadeOut(LilyMotion.EffectsSpring) + scaleOut(LilyMotion.EffectsSpring, targetScale = 0.82f),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .padding(start = 16.dp, bottom = if (chromeVisible && !isLocked) 136.dp else 24.dp),
        ) {
            capturedCard?.let { card ->
                Surface(
                    color = Color(0xFF16161C).copy(alpha = 0.86f),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.42f),
                                Color.White.copy(alpha = 0.14f),
                            ),
                        ),
                    ),
                    shadowElevation = 8.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Image(
                            bitmap = card.previewBitmap,
                            contentDescription = "Captured frame",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 50.dp, height = 64.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(end = 2.dp),
                        ) {
                            Text(
                                text = "Frame captured",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = card.file.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(
                            onClick = { AndroidFileIntents.shareFiles(context, listOf(card.file)) },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share frame",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp),
                            )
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
