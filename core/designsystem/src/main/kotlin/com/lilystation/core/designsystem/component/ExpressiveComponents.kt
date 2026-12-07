package com.lilystation.core.designsystem.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.lilystation.core.designsystem.theme.LilyMotion
import com.lilystation.core.designsystem.theme.NavLabelMode
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Connected grouped settings section inspired by Material 3 Expressive / AZenith:
 * outermost corners are soft (`22.dp`), adjacent inner seams remain subtle (`6.dp`) with `3.dp` gaps.
 */
@Composable
fun ExpressiveSettingsGroup(
    title: String,
    icon: ImageVector,
    items: List<@Composable () -> Unit>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            items.forEachIndexed { index, itemContent ->
                val topRadius = if (index == 0) 22.dp else 6.dp
                val bottomRadius = if (index == items.lastIndex) 22.dp else 6.dp
                Surface(
                    shape = RoundedCornerShape(
                        topStart = topRadius,
                        topEnd = topRadius,
                        bottomStart = bottomRadius,
                        bottomEnd = bottomRadius,
                    ),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        itemContent()
                    }
                }
            }
        }
    }
}

enum class ThemeBarPhase { IDLE, APPLYING, APPLIED }

/**
 * Floating Save / Discard bar for live-staged theme customization (inspired by AZenith).
 */
@Composable
fun ThemeChangeBar(
    visible: Boolean,
    phase: ThemeBarPhase,
    onSave: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier,
) {
    androidx.compose.animation.AnimatedVisibility(
        visible = visible,
        enter = fadeIn(LilyMotion.EffectsSpring) + expandVertically(),
        exit = fadeOut(LilyMotion.EffectsSpring) + shrinkVertically(),
        modifier = modifier,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 4.dp,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TextButton(
                    onClick = onDiscard,
                    enabled = phase == ThemeBarPhase.IDLE,
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Discard")
                }
                Button(
                    onClick = onSave,
                    enabled = phase == ThemeBarPhase.IDLE,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Text(if (phase == ThemeBarPhase.IDLE) "Save Theme" else "Applying...")
                }
            }
        }
    }
}

/**
 * Centered non-blocking confirmation badge when committing staged theme settings.
 */
@Composable
fun ThemeAppliedOverlay(
    phase: ThemeBarPhase,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.animation.AnimatedVisibility(
            visible = phase != ThemeBarPhase.IDLE,
            enter = fadeIn(LilyMotion.EffectsSpring) + scaleIn(LilyMotion.TactileSpring, initialScale = 0.72f),
            exit = fadeOut(LilyMotion.EffectsSpring) + scaleOut(LilyMotion.EffectsSpring, targetScale = 0.72f),
        ) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                shadowElevation = 12.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            ) {
                Box(
                    modifier = Modifier.size(124.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AnimatedContent(
                        targetState = phase,
                        transitionSpec = {
                            (fadeIn(LilyMotion.EffectsSpring) + scaleIn(LilyMotion.TactileSpring, initialScale = 0.5f))
                                .togetherWith(fadeOut(LilyMotion.EffectsSpring) + scaleOut(LilyMotion.EffectsSpring, targetScale = 0.6f))
                        },
                        label = "themeAppliedPhase",
                    ) { state ->
                        when (state) {
                            ThemeBarPhase.APPLYING -> CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 4.dp,
                                modifier = Modifier.size(48.dp),
                            )
                            ThemeBarPhase.APPLIED -> Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Theme applied",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(52.dp),
                            )
                            ThemeBarPhase.IDLE -> Unit
                        }
                    }
                }
            }
        }
    }
}

@Immutable
data class FloatingNavItem(
    val label: String,
    val icon: ImageVector,
)

/**
 * Translucent Liquid / Wrapping Glass bottom navigation dock (ColorOS 17 / iOS style):
 * renders a single continuous sliding glass capsule that stretches fluidly between tabs
 * via spring physics and supports interactive finger dragging across slots.
 */
@Composable
fun FloatingPillNavBar(
    items: List<FloatingNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    navScale: Float,
    navLabelMode: NavLabelMode,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val clampedScale = navScale.coerceIn(0.78f, 1.05f)
    val baseHeight = 64.dp * clampedScale
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val glassBase = lerp(
        MaterialTheme.colorScheme.surfaceContainerHigh,
        MaterialTheme.colorScheme.primary,
        0.07f,
    ).copy(alpha = if (isDark) 0.70f else 0.78f)
    val outerRimBrush = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (isDark) 0.34f else 0.72f),
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f),
        ),
    )
    val glassSheenBrush = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (isDark) 0.14f else 0.44f),
            Color.Transparent,
        ),
    )

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val posAnim = remember { Animatable(selectedIndex.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(selectedIndex, isDragging) {
        if (!isDragging) {
            posAnim.animateTo(
                targetValue = selectedIndex.toFloat().coerceIn(0f, items.lastIndex.toFloat()),
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 390f),
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = glassBase,
            tonalElevation = 0.dp,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, outerRimBrush),
            modifier = Modifier
                .fillMaxWidth()
                .height(baseHeight),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(glassSheenBrush),
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                ) {
                    val slotCount = items.size.coerceAtLeast(1)
                    val totalWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                    val slotWidthPx = totalWidthPx / slotCount.toFloat()
                    val slotWidthDp = with(density) { slotWidthPx.toDp() }
                    val maxIndexF = items.lastIndex.toFloat()

                    val capsuleTint = lerp(
                        MaterialTheme.colorScheme.secondaryContainer,
                        MaterialTheme.colorScheme.primary,
                        0.15f,
                    ).copy(alpha = if (isDark) 0.68f else 0.84f)
                    val primaryColor = MaterialTheme.colorScheme.primary
                    val capsuleBorderBrush = remember(isDark, primaryColor) {
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (isDark) 0.42f else 0.82f),
                                primaryColor.copy(alpha = 0.22f),
                            ),
                        )
                    }
                    val capsuleSheenBrush = remember(isDark) {
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (isDark) 0.16f else 0.46f),
                                Color.Transparent,
                            ),
                        )
                    }

                    // Single continuous liquid-glass capsule animated strictly via graphicsLayer (no relayout per frame)
                    Box(
                        modifier = Modifier
                            .width(slotWidthDp)
                            .fillMaxHeight()
                            .graphicsLayer {
                                val currentPos = posAnim.value.coerceIn(0f, maxIndexF)
                                val distFromWhole = min(
                                    abs(currentPos - floor(currentPos)),
                                    abs(ceil(currentPos) - currentPos),
                                ) * 2f
                                val stretchFraction = (
                                    distFromWhole * 0.24f + if (isDragging) 0.14f else 0f
                                ).coerceIn(0f, 0.34f)
                                val targetScaleX = 1f + stretchFraction
                                val capsuleWidthPx = (slotWidthPx * targetScaleX).coerceAtMost(totalWidthPx)
                                val effectiveScaleX = capsuleWidthPx / slotWidthPx
                                val rawOffsetPx = currentPos * slotWidthPx - (capsuleWidthPx - slotWidthPx) * 0.5f
                                val clampedOffsetPx = rawOffsetPx.coerceIn(
                                    0f,
                                    (totalWidthPx - capsuleWidthPx).coerceAtLeast(0f),
                                )
                                translationX = clampedOffsetPx + (capsuleWidthPx - slotWidthPx) * 0.5f
                                scaleX = effectiveScaleX
                                scaleY = 1f - stretchFraction * 0.18f
                            }
                            .clip(CircleShape)
                            .background(capsuleTint)
                            .background(capsuleSheenBrush)
                            .border(1.dp, capsuleBorderBrush, CircleShape),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(items.size, totalWidthPx) {
                                detectHorizontalDragGestures(
                                    onDragStart = {
                                        isDragging = true
                                        scope.launch { posAnim.stop() }
                                    },
                                    onHorizontalDrag = { change, dragAmount ->
                                        change.consume()
                                        val deltaSlots = dragAmount / slotWidthPx
                                        val nextPos = (posAnim.value + deltaSlots).coerceIn(0f, maxIndexF)
                                        scope.launch { posAnim.snapTo(nextPos) }
                                    },
                                    onDragEnd = {
                                        val targetIdx = posAnim.value.roundToInt().coerceIn(0, items.lastIndex)
                                        isDragging = false
                                        onSelect(targetIdx)
                                    },
                                    onDragCancel = {
                                        val targetIdx = posAnim.value.roundToInt().coerceIn(0, items.lastIndex)
                                        isDragging = false
                                        onSelect(targetIdx)
                                    },
                                )
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val baseIconDp = (21.dp * clampedScale).coerceIn(17.dp, 24.dp)
                        items.forEachIndexed { index, item ->
                            val selected = index == selectedIndex
                            val showLabel = when (navLabelMode) {
                                NavLabelMode.ALWAYS -> true
                                NavLabelMode.SELECTED_ONLY -> selected
                                NavLabelMode.NEVER -> false
                            }
                            val contentColor by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f),
                                label = "navItemColor",
                            )
                            val interactionSource = remember { MutableInteractionSource() }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                                    .clip(CircleShape)
                                    .clickable(
                                        interactionSource = interactionSource,
                                        indication = null,
                                        onClick = { onSelect(index) },
                                    )
                                    .padding(horizontal = 4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = item.label,
                                        tint = contentColor,
                                        modifier = Modifier
                                            .size(baseIconDp)
                                            .graphicsLayer {
                                                val proximity = (1f - abs(posAnim.value - index)).coerceIn(0f, 1f)
                                                val s = 1f + 0.08f * proximity
                                                scaleX = s
                                                scaleY = s
                                            },
                                    )
                                    if (showLabel) {
                                        Text(
                                            text = item.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = contentColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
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
}

@Composable
fun BlurCrossfadeText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (fadeIn(LilyMotion.EffectsSpring) + scaleIn(LilyMotion.TactileSpring, initialScale = 0.94f))
                .togetherWith(fadeOut(LilyMotion.EffectsSpring) + scaleOut(LilyMotion.EffectsSpring, targetScale = 0.96f))
        },
        label = "blurCrossfadeText",
        modifier = modifier,
    ) { value ->
        Text(
            text = value,
            style = style,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
