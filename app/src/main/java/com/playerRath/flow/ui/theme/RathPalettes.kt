package com.playerRath.flow.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

enum class RathThemeMode(val title: String) {
    MATERIAL_YOU("Material You"),
    FLOW_DEFAULT("Flow Default"),
    CATPPUCCIN("Catppuccin"),
    NORD("Nordic Horizon"),
    TOKYO_NIGHT("Tokyo Night"),
    DRACULA("Dracula"),
    GREEN_APPLE("Green Apple"),
    MONOCHROME("Monochrome"),
}

enum class RathThemeVariant(val title: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED"),
}

val FlowBrandRed = Color(0xFFFF0000)

private data class SeedPalette(
    val primary: Color,
    val onPrimary: Color,
    val secondary: Color,
    val background: Color,
    val surface: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val outline: Color,
    val error: Color,
)

private val FlowDefaultDark = SeedPalette(
    primary = Color(0xFFFF3B30),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFFAAAAAA),
    background = Color(0xFF0F0F0F),
    surface = Color(0xFF1B1B1B),
    onSurface = Color(0xFFF4F4F4),
    onSurfaceVariant = Color(0xFFB8B8B8),
    outline = Color(0xFF343434),
    error = Color(0xFFEF5350),
)

private val FlowDefaultLight = SeedPalette(
    primary = Color(0xFFE60012),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF606060),
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFF3F3F3),
    onSurface = Color(0xFF111111),
    onSurfaceVariant = Color(0xFF5F5F5F),
    outline = Color(0xFFD7D7D7),
    error = Color(0xFFD32F2F),
)

private val CatppuccinDark = SeedPalette(
    primary = Color(0xFFCBA6F7),
    onPrimary = Color(0xFF1E1E2E),
    secondary = Color(0xFF89B4FA),
    background = Color(0xFF11111B),
    surface = Color(0xFF1E1E2E),
    onSurface = Color(0xFFCDD6F4),
    onSurfaceVariant = Color(0xFFA6ADC8),
    outline = Color(0xFF45475A),
    error = Color(0xFFF38BA8),
)

private val CatppuccinLight = SeedPalette(
    primary = Color(0xFF8839EF),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF7287FD),
    background = Color(0xFFEFF1F5),
    surface = Color(0xFFE6E9EF),
    onSurface = Color(0xFF4C4F69),
    onSurfaceVariant = Color(0xFF6C6F85),
    outline = Color(0xFFBCC0CC),
    error = Color(0xFFD20F39),
)

private val NordDark = SeedPalette(
    primary = Color(0xFF88C0D0),
    onPrimary = Color(0xFF1B212A),
    secondary = Color(0xFF81A1C1),
    background = Color(0xFF1B212A),
    surface = Color(0xFF242B36),
    onSurface = Color(0xFFECEFF4),
    onSurfaceVariant = Color(0xFFD8DEE9),
    outline = Color(0xFF3B4252),
    error = Color(0xFFBF616A),
)

private val TokyoNightDark = SeedPalette(
    primary = Color(0xFF7AA2F7),
    onPrimary = Color(0xFF141622),
    secondary = Color(0xFFBB9AF7),
    background = Color(0xFF141622),
    surface = Color(0xFF1D2030),
    onSurface = Color(0xFFC0CAF5),
    onSurfaceVariant = Color(0xFF9AA5CE),
    outline = Color(0xFF363B54),
    error = Color(0xFFF7768E),
)

private val DraculaDark = SeedPalette(
    primary = Color(0xFFBD93F9),
    onPrimary = Color(0xFF1B1C26),
    secondary = Color(0xFFFF79C6),
    background = Color(0xFF191A21),
    surface = Color(0xFF242632),
    onSurface = Color(0xFFF8F8F2),
    onSurfaceVariant = Color(0xFFBFBFCE),
    outline = Color(0xFF44475A),
    error = Color(0xFFFF5555),
)

private val GreenAppleDark = SeedPalette(
    primary = Color(0xFFA5D66A),
    onPrimary = Color(0xFF1D3700),
    secondary = Color(0xFF89B75A),
    background = Color(0xFF10150C),
    surface = Color(0xFF1A2214),
    onSurface = Color(0xFFE7F0DF),
    onSurfaceVariant = Color(0xFFBDCBB3),
    outline = Color(0xFF3B4932),
    error = Color(0xFFFFB4AB),
)

private val MonochromeDark = SeedPalette(
    primary = Color(0xFFEEEEEE),
    onPrimary = Color(0xFF111111),
    secondary = Color(0xFFBCBCBC),
    background = Color(0xFF111111),
    surface = Color(0xFF1D1D1D),
    onSurface = Color(0xFFF3F3F3),
    onSurfaceVariant = Color(0xFFBCBCBC),
    outline = Color(0xFF3A3A3A),
    error = Color(0xFFE06C6C),
)

private fun SeedPalette.toDarkScheme(amoled: Boolean): ColorScheme {
    val bg = if (amoled) Color.Black else background
    val surf = if (amoled) Color(0xFF0B0B0B) else surface
    val surfHigh = if (amoled) Color(0xFF161616) else surface.copy(alpha = 0.96f)
    return darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primary.copy(alpha = 0.22f),
        onPrimaryContainer = primary,
        secondary = secondary,
        onSecondary = onPrimary,
        secondaryContainer = surfHigh,
        onSecondaryContainer = onSurface,
        tertiary = secondary,
        background = bg,
        onBackground = onSurface,
        surface = surf,
        onSurface = onSurface,
        surfaceVariant = surfHigh,
        onSurfaceVariant = onSurfaceVariant,
        surfaceContainerLowest = bg,
        surfaceContainerLow = surf,
        surfaceContainer = surf,
        surfaceContainerHigh = surfHigh,
        surfaceContainerHighest = outline.copy(alpha = 0.45f),
        outline = outline,
        outlineVariant = outline.copy(alpha = 0.6f),
        error = error,
    )
}

private fun SeedPalette.toLightScheme(): ColorScheme = lightColorScheme(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primary.copy(alpha = 0.14f),
    onPrimaryContainer = primary,
    secondary = secondary,
    onSecondary = onPrimary,
    secondaryContainer = surface,
    onSecondaryContainer = onSurface,
    background = background,
    onBackground = onSurface,
    surface = surface,
    onSurface = onSurface,
    surfaceVariant = surface,
    onSurfaceVariant = onSurfaceVariant,
    surfaceContainerLowest = background,
    surfaceContainerLow = surface,
    surfaceContainer = surface,
    surfaceContainerHigh = surface.copy(alpha = 0.85f),
    surfaceContainerHighest = outline.copy(alpha = 0.45f),
    outline = outline,
    outlineVariant = outline.copy(alpha = 0.65f),
    error = error,
)

fun buildBuiltInColorScheme(
    mode: RathThemeMode,
    isDark: Boolean,
    amoled: Boolean,
): ColorScheme {
    if (!isDark) {
        return when (mode) {
            RathThemeMode.CATPPUCCIN -> CatppuccinLight.toLightScheme()
            else -> FlowDefaultLight.toLightScheme()
        }
    }
    val seed = when (mode) {
        RathThemeMode.CATPPUCCIN -> CatppuccinDark
        RathThemeMode.NORD -> NordDark
        RathThemeMode.TOKYO_NIGHT -> TokyoNightDark
        RathThemeMode.DRACULA -> DraculaDark
        RathThemeMode.GREEN_APPLE -> GreenAppleDark
        RathThemeMode.MONOCHROME -> MonochromeDark
        else -> FlowDefaultDark
    }
    return seed.toDarkScheme(amoled)
}
