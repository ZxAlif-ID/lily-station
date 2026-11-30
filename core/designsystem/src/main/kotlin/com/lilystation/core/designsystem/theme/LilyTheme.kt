package com.lilystation.core.designsystem.theme

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset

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
    onSecondaryContainer = Color(0xFFC4F7D0),
    tertiary = Color(0xFFEFB8C8),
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
    onSecondaryContainer = Color(0xFF0A2A16),
    tertiary = Color(0xFF7D5260),
)

private val GothicRoseDarkScheme = darkColorScheme(
    primary = Color(0xFFF2B8C6),
    onPrimary = Color(0xFF4B1E2A),
    primaryContainer = Color(0xFF683340),
    onPrimaryContainer = Color(0xFFFFD9E2),
    secondary = Color(0xFFD0BCFF),
    onSecondary = Color(0xFF381E72),
    secondaryContainer = Color(0xFF4A3775),
    onSecondaryContainer = Color(0xFFEADDFF),
    tertiary = Color(0xFFA8DAB5),
    background = Color(0xFF151216),
    surface = Color(0xFF151216),
    surfaceContainer = Color(0xFF201B21),
    surfaceContainerHigh = Color(0xFF2B242D),
)

private val GothicRoseLightScheme = lightColorScheme(
    primary = Color(0xFF9C4059),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD9E2),
    onPrimaryContainer = Color(0xFF3E0019),
    secondary = Color(0xFF6750A4),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEADDFF),
    onSecondaryContainer = Color(0xFF21005D),
)

private val ForestSageDarkScheme = darkColorScheme(
    primary = Color(0xFFA8DAB5),
    onPrimary = Color(0xFF0F381E),
    primaryContainer = Color(0xFF244F32),
    onPrimaryContainer = Color(0xFFC4F7D0),
    secondary = Color(0xFFB5CCBA),
    onSecondary = Color(0xFF1F3527),
    secondaryContainer = Color(0xFF354B3D),
    onSecondaryContainer = Color(0xFFD1E8D5),
    tertiary = Color(0xFFD0BCFF),
    background = Color(0xFF111512),
    surface = Color(0xFF111512),
    surfaceContainer = Color(0xFF19201B),
    surfaceContainerHigh = Color(0xFF232C25),
)

private val ForestSageLightScheme = lightColorScheme(
    primary = Color(0xFF276A44),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB7F1C8),
    onPrimaryContainer = Color(0xFF00210F),
    secondary = Color(0xFF4F6354),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD1E8D5),
    onSecondaryContainer = Color(0xFF0C1F14),
)

private val OceanSlateDarkScheme = darkColorScheme(
    primary = Color(0xFF9ECAFF),
    onPrimary = Color(0xFF003258),
    primaryContainer = Color(0xFF1E4975),
    onPrimaryContainer = Color(0xFFD1E4FF),
    secondary = Color(0xFFA8DAB5),
    onSecondary = Color(0xFF0F381E),
    secondaryContainer = Color(0xFF254C36),
    onSecondaryContainer = Color(0xFFC4F7D0),
    tertiary = Color(0xFFD0BCFF),
    background = Color(0xFF111419),
    surface = Color(0xFF111419),
    surfaceContainer = Color(0xFF1A1F27),
    surfaceContainerHigh = Color(0xFF242B36),
)

private val OceanSlateLightScheme = lightColorScheme(
    primary = Color(0xFF225FA6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1E4FF),
    onPrimaryContainer = Color(0xFF001D36),
    secondary = Color(0xFF2E6846),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFB7F1C8),
    onSecondaryContainer = Color(0xFF002110),
)

private val AmberDuskDarkScheme = darkColorScheme(
    primary = Color(0xFFFFCC80),
    onPrimary = Color(0xFF452B00),
    primaryContainer = Color(0xFF634000),
    onPrimaryContainer = Color(0xFFFFDDB0),
    secondary = Color(0xFFD0BCFF),
    onSecondary = Color(0xFF381E72),
    secondaryContainer = Color(0xFF4F378B),
    onSecondaryContainer = Color(0xFFEADDFF),
    tertiary = Color(0xFFA8DAB5),
    background = Color(0xFF171310),
    surface = Color(0xFF171310),
    surfaceContainer = Color(0xFF221C17),
    surfaceContainerHigh = Color(0xFF2E261F),
)

private val AmberDuskLightScheme = lightColorScheme(
    primary = Color(0xFF8C5700),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDDB0),
    onPrimaryContainer = Color(0xFF2B1700),
    secondary = Color(0xFF6750A4),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEADDFF),
    onSecondaryContainer = Color(0xFF21005D),
)

@Composable
fun LilyStationTheme(
    personalization: LilyPersonalization = LilyPersonalization(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val darkTheme = personalization.isDark(isSystemInDarkTheme())
    val baseScheme: ColorScheme = when (personalization.colorPreset) {
        ColorPreset.DYNAMIC -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (darkTheme) LilyDarkScheme else LilyLightScheme
            }
        }
        ColorPreset.LILAC -> if (darkTheme) LilyDarkScheme else LilyLightScheme
        ColorPreset.GOTHIC_ROSE -> if (darkTheme) GothicRoseDarkScheme else GothicRoseLightScheme
        ColorPreset.FOREST_SAGE -> if (darkTheme) ForestSageDarkScheme else ForestSageLightScheme
        ColorPreset.OCEAN_SLATE -> if (darkTheme) OceanSlateDarkScheme else OceanSlateLightScheme
        ColorPreset.AMBER_DUSK -> if (darkTheme) AmberDuskDarkScheme else AmberDuskLightScheme
    }
    val accentAdjusted = baseScheme.withAccentIntensity(personalization.accentIntensity)
    val adjustedScheme = if (darkTheme && personalization.amoledBlack) {
        accentAdjusted.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xFF09090C),
            surfaceContainer = Color(0xFF101015),
            surfaceContainerHigh = Color(0xFF181820),
            surfaceContainerHighest = Color(0xFF22222C),
        )
    } else {
        accentAdjusted
    }

    CompositionLocalProvider(LocalLilyPersonalization provides personalization) {
        MaterialTheme(
            colorScheme = adjustedScheme,
            shapes = personalization.cornerStyle.toShapes(),
            content = content,
        )
    }
}

@Composable
fun LilyStationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    LilyStationTheme(
        personalization = LilyPersonalization(
            themeMode = if (darkTheme) ThemeMode.DARK else ThemeMode.LIGHT,
            colorPreset = if (dynamicColor) ColorPreset.DYNAMIC else ColorPreset.LILAC,
        ),
        content = content,
    )
}
