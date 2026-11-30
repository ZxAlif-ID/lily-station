package com.lilystation.core.designsystem.theme

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

object LilyColors {
    val LilacPrimary = Color(0xFFD0BCFF)
    val OnLilacPrimary = Color(0xFF381E72)
    val LilacContainer = Color(0xFF4F378B)
    val OnLilacContainer = Color(0xFFEADDFF)

    val SageSecondary = Color(0xFFA8DAB5)
    val OnSageSecondary = Color(0xFF0F381E)
    val SageContainer = Color(0xFF244F32)

    val SlateSurface = Color(0xFF141318)
    val SlateSurfaceContainer = Color(0xFF1E1C24)
    val SlateSurfaceHigh = Color(0xFF282530)
}

/**
 * Physics-based, interruptible motion tokens inspired by fluid spring choreography
 * (damped spatial movement + elastic tactile touch feedback + fast non-bouncy opacity transitions).
 */
object LilyMotion {
    val SpatialSpring = spring<Float>(
        dampingRatio = 0.86f,
        stiffness = 420f,
    )

    val SpatialIntOffsetSpring = spring<IntOffset>(
        dampingRatio = 0.86f,
        stiffness = 420f,
    )

    val TactileSpring = spring<Float>(
        dampingRatio = 0.72f,
        stiffness = 560f,
    )

    val EffectsSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 700f,
    )

    val ProgressSpring = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 260f,
    )

    val ExpressiveSpring = TactileSpring
    val GentleSpring = ProgressSpring
}

private val LilyDarkScheme = darkColorScheme(
    primary = LilyColors.LilacPrimary,
    onPrimary = LilyColors.OnLilacPrimary,
    primaryContainer = LilyColors.LilacContainer,
    onPrimaryContainer = LilyColors.OnLilacContainer,
    secondary = LilyColors.SageSecondary,
    onSecondary = LilyColors.OnSageSecondary,
    secondaryContainer = LilyColors.SageContainer,
    background = LilyColors.SlateSurface,
    surface = LilyColors.SlateSurface,
    surfaceContainer = LilyColors.SlateSurfaceContainer,
    surfaceContainerHigh = LilyColors.SlateSurfaceHigh,
)

private val LilyLightScheme = lightColorScheme(
    primary = Color(0xFF6750A4),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEADDFF),
    onPrimaryContainer = Color(0xFF21005D),
    secondary = Color(0xFF336947),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFB7F1C8),
)

private val LilyShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun LilyStationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> LilyDarkScheme
        else -> LilyLightScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        shapes = LilyShapes,
        content = content,
    )
}
