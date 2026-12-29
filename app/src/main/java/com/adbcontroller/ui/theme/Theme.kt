package com.adbcontroller.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.remember
import androidx.core.graphics.ColorUtils
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.adbcontroller.data.ThemeMode

private val LightColors = lightColorScheme(
    primary = Color(0xFF1B5FD9),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCE6FF),
    onPrimaryContainer = Color(0xFF001A43),
    secondary = Color(0xFF00796B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFB7EFE6),
    onSecondaryContainer = Color(0xFF00201C),
    tertiary = Color(0xFF7A4FC4),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFEDDCFF),
    onTertiaryContainer = Color(0xFF2A0A5E),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFF7F8FC),
    onBackground = Color(0xFF1A1C20),
    surface = Color(0xFFF7F8FC),
    onSurface = Color(0xFF1A1C20),
    surfaceVariant = Color(0xFFE4E7F1),
    onSurfaceVariant = Color(0xFF44474F),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F3F9),
    surfaceContainer = Color(0xFFEBEEF5),
    surfaceContainerHigh = Color(0xFFE6E9F1),
    surfaceContainerHighest = Color(0xFFE0E3EC),
    outline = Color(0xFF74777F),
    outlineVariant = Color(0xFFC4C6D0),
    inverseSurface = Color(0xFF2F3036),
    inverseOnSurface = Color(0xFFF1F0F7),
    inversePrimary = Color(0xFFB0C6FF)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFADC6FF),
    onPrimary = Color(0xFF002E6B),
    primaryContainer = Color(0xFF1F4593),
    onPrimaryContainer = Color(0xFFDCE6FF),
    secondary = Color(0xFF83D5C8),
    onSecondary = Color(0xFF003731),
    secondaryContainer = Color(0xFF005047),
    onSecondaryContainer = Color(0xFFA0F2E4),
    tertiary = Color(0xFFD4BBFF),
    onTertiary = Color(0xFF41207A),
    tertiaryContainer = Color(0xFF593892),
    onTertiaryContainer = Color(0xFFEDDCFF),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF0F1115),
    onBackground = Color(0xFFE2E2E9),
    surface = Color(0xFF0F1115),
    onSurface = Color(0xFFE2E2E9),
    surfaceVariant = Color(0xFF2A2E36),
    onSurfaceVariant = Color(0xFFC4C6D0),
    surfaceContainerLowest = Color(0xFF0A0C10),
    surfaceContainerLow = Color(0xFF171A20),
    surfaceContainer = Color(0xFF1C1F26),
    surfaceContainerHigh = Color(0xFF242830),
    surfaceContainerHighest = Color(0xFF2F333B),
    outline = Color(0xFF8E9099),
    outlineVariant = Color(0xFF44474F),
    inverseSurface = Color(0xFFE2E2E9),
    inverseOnSurface = Color(0xFF2F3036),
    inversePrimary = Color(0xFF1B5FD9)
)

@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK, ThemeMode.AMOLED -> true
}

@Composable
fun AdbControllerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    accent: Int? = null,
    amoled: Boolean = false,
    content: @Composable () -> Unit
) {
    val base = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    val colors = remember(base, accent, dynamicColor, darkTheme, amoled) {
        val tinted = if (accent != null && !dynamicColor) base.withAccent(accent, darkTheme) else base
        if (amoled) tinted.copy(
            surface = Color.Black, background = Color.Black, surfaceContainerLowest = Color.Black,
            surfaceContainerLow = Color(0xff101012), surfaceContainer = Color(0xff161618),
            surfaceContainerHigh = Color(0xff202023), surfaceContainerHighest = Color(0xff29292d)
        ) else tinted
    }
    MaterialTheme(
        colorScheme = colors,
        typography = Typography(),
        content = content
    )
}

// Keep the chosen hue, adjusting the tone for contrast on both light and dark surfaces.
private fun ColorScheme.withAccent(seed: Int, dark: Boolean): ColorScheme {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(seed, hsl)
    fun tone(lightness: Float, saturation: Float = 1f) =
        Color(ColorUtils.HSLToColor(floatArrayOf(hsl[0], hsl[1] * saturation, lightness)))
    var lightness = if (dark) .72f else .42f
    val backdrop = if (dark) 0xff222222.toInt() else 0xfff0f0f0.toInt()
    while (ColorUtils.calculateContrast(ColorUtils.HSLToColor(floatArrayOf(hsl[0], hsl[1], lightness)), backdrop) < 4.5) {
        lightness += if (dark) .02f else -.02f
    }
    val main = tone(lightness)
    val ink = if (dark) Color.Black else Color.White
    val surfaceTinted = tone(if (dark) .22f else .90f, .55f)
    val text = tone(if (dark) .94f else .11f)
    return copy(
        primary = main, onPrimary = ink, primaryContainer = surfaceTinted, onPrimaryContainer = text,
        secondary = main, onSecondary = ink, secondaryContainer = surfaceTinted, onSecondaryContainer = text,
        tertiary = main, onTertiary = ink, tertiaryContainer = surfaceTinted, onTertiaryContainer = text,
        surfaceTint = main
    )
}
