package com.lilystation.core.designsystem.theme

import android.content.Context
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light"),
}

enum class ColorPreset(val label: String, val swatchHex: Long) {
    DYNAMIC("Dynamic", 0xFFD0BCFF),
    LILAC("Soft Lilac", 0xFFD0BCFF),
    GOTHIC_ROSE("Gothic Rose", 0xFFF2B8C6),
    FOREST_SAGE("Forest Sage", 0xFFA8DAB5),
    OCEAN_SLATE("Ocean Slate", 0xFF9ECAFF),
    AMBER_DUSK("Amber Dusk", 0xFFFFCC80),
}

enum class AccentIntensity(val label: String, val saturationFactor: Float) {
    NEUTRAL("Neutral", 0.72f),
    BALANCED("Balanced", 1.0f),
    BRIGHT("Bright", 1.28f),
    VIBRANT("Vibrant", 1.55f),
}

enum class CornerStyle(val label: String, val baseRadiusDp: Float) {
    ROUNDED("Rounded", 26f),
    SMOOTH("Smooth", 18f),
    SOFT("Soft", 12f),
}

enum class NavLabelMode(val label: String) {
    ALWAYS("Always"),
    SELECTED_ONLY("Selected"),
    NEVER("Icons Only"),
}

@Immutable
data class LilyPersonalization(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val amoledBlack: Boolean = false,
    val colorPreset: ColorPreset = ColorPreset.LILAC,
    val accentIntensity: AccentIntensity = AccentIntensity.BALANCED,
    val cornerStyle: CornerStyle = CornerStyle.ROUNDED,
    val navScale: Float = 1.0f,
    val navLabelMode: NavLabelMode = NavLabelMode.ALWAYS,
    val motionScale: Float = 1.0f,
    val showHomeBanner: Boolean = true,
    val customBannerPath: String? = null,
)

val LocalLilyPersonalization = staticCompositionLocalOf { LilyPersonalization() }

fun LilyPersonalization.isDark(systemDark: Boolean): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> systemDark
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
}

fun CornerStyle.toShapes(): Shapes {
    val scale = baseRadiusDp / 26f
    return Shapes(
        small = RoundedCornerShape((12f * scale).coerceAtLeast(6f).dp),
        medium = RoundedCornerShape((20f * scale).coerceAtLeast(8f).dp),
        large = RoundedCornerShape((24f * scale).coerceAtLeast(10f).dp),
        extraLarge = RoundedCornerShape((28f * scale).coerceAtLeast(12f).dp),
    )
}

fun ColorScheme.withAccentIntensity(intensity: AccentIntensity): ColorScheme {
    val factor = intensity.saturationFactor
    if (factor == 1.0f) return this
    return copy(
        primary = primary.scaledSaturation(factor),
        primaryContainer = primaryContainer.scaledSaturation(factor),
        secondary = secondary.scaledSaturation(factor),
        secondaryContainer = secondaryContainer.scaledSaturation(factor),
        tertiary = tertiary.scaledSaturation(factor),
        tertiaryContainer = tertiaryContainer.scaledSaturation(factor),
    )
}

private fun Color.scaledSaturation(factor: Float): Color {
    val hsl = FloatArray(3)
    colorToHsl(this, hsl)
    hsl[1] = (hsl[1] * factor).coerceIn(0f, 1f)
    return hslToColor(hsl, alpha)
}

private fun colorToHsl(color: Color, out: FloatArray) {
    val r = color.red
    val g = color.green
    val b = color.blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val l = (max + min) / 2f
    out[2] = l
    if (max == min) {
        out[0] = 0f
        out[1] = 0f
        return
    }
    val d = max - min
    out[1] = if (l > 0.5f) d / (2f - max - min) else d / (max + min)
    out[0] = when (max) {
        r -> ((g - b) / d + if (g < b) 6f else 0f) / 6f
        g -> ((b - r) / d + 2f) / 6f
        else -> ((r - g) / d + 4f) / 6f
    }
}

private fun hslToColor(hsl: FloatArray, alpha: Float): Color {
    val (h, s, l) = hsl
    if (s == 0f) return Color(l, l, l, alpha)
    val q = if (l < 0.5f) l * (1f + s) else l + s - l * s
    val p = 2f * l - q
    fun channel(t: Float): Float {
        var tt = t
        if (tt < 0f) tt += 1f
        if (tt > 1f) tt -= 1f
        return when {
            tt < 1f / 6f -> p + (q - p) * 6f * tt
            tt < 1f / 2f -> q
            tt < 2f / 3f -> p + (q - p) * (2f / 3f - tt) * 6f
            else -> p
        }
    }
    return Color(channel(h + 1f / 3f), channel(h), channel(h - 1f / 3f), alpha)
}

object LilyPersonalizationStore {
    private const val PREFS_NAME = "lily_personalization"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_AMOLED_BLACK = "amoled_black"
    private const val KEY_COLOR_PRESET = "color_preset"
    private const val KEY_ACCENT_INTENSITY = "accent_intensity"
    private const val KEY_CORNER_STYLE = "corner_style"
    private const val KEY_NAV_SCALE = "nav_scale"
    private const val KEY_NAV_LABEL_MODE = "nav_label_mode"
    private const val KEY_MOTION_SCALE = "motion_scale"
    private const val KEY_SHOW_HOME_BANNER = "show_home_banner"
    private const val KEY_CUSTOM_BANNER_PATH = "custom_banner_path"

    fun load(context: Context): LilyPersonalization {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val defaults = LilyPersonalization()
        return LilyPersonalization(
            themeMode = parseEnum(prefs.getString(KEY_THEME_MODE, null), defaults.themeMode),
            amoledBlack = prefs.getBoolean(KEY_AMOLED_BLACK, defaults.amoledBlack),
            colorPreset = parseEnum(prefs.getString(KEY_COLOR_PRESET, null), defaults.colorPreset),
            accentIntensity = parseEnum(prefs.getString(KEY_ACCENT_INTENSITY, null), defaults.accentIntensity),
            cornerStyle = parseEnum(prefs.getString(KEY_CORNER_STYLE, null), defaults.cornerStyle),
            navScale = prefs.getFloat(KEY_NAV_SCALE, defaults.navScale).coerceIn(0.78f, 1.05f),
            navLabelMode = parseEnum(prefs.getString(KEY_NAV_LABEL_MODE, null), defaults.navLabelMode),
            motionScale = prefs.getFloat(KEY_MOTION_SCALE, defaults.motionScale).coerceIn(0.5f, 1.5f),
            showHomeBanner = prefs.getBoolean(KEY_SHOW_HOME_BANNER, defaults.showHomeBanner),
            customBannerPath = prefs.getString(KEY_CUSTOM_BANNER_PATH, null)?.takeIf { it.isNotBlank() },
        )
    }

    fun save(context: Context, value: LilyPersonalization) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().apply {
            putString(KEY_THEME_MODE, value.themeMode.name)
            putBoolean(KEY_AMOLED_BLACK, value.amoledBlack)
            putString(KEY_COLOR_PRESET, value.colorPreset.name)
            putString(KEY_ACCENT_INTENSITY, value.accentIntensity.name)
            putString(KEY_CORNER_STYLE, value.cornerStyle.name)
            putFloat(KEY_NAV_SCALE, value.navScale.coerceIn(0.78f, 1.05f))
            putString(KEY_NAV_LABEL_MODE, value.navLabelMode.name)
            putFloat(KEY_MOTION_SCALE, value.motionScale.coerceIn(0.5f, 1.5f))
            putBoolean(KEY_SHOW_HOME_BANNER, value.showHomeBanner)
            if (value.customBannerPath.isNullOrBlank()) {
                remove(KEY_CUSTOM_BANNER_PATH)
            } else {
                putString(KEY_CUSTOM_BANNER_PATH, value.customBannerPath)
            }
            apply()
        }
    }

    private inline fun <reified E : Enum<E>> parseEnum(raw: String?, fallback: E): E =
        raw?.let { name -> enumValues<E>().firstOrNull { it.name == name } } ?: fallback
}
