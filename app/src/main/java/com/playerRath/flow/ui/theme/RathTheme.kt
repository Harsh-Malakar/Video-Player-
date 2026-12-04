package com.playerRath.flow.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

data class RathExtendedColors(
    val textSecondary: Color,
    val border: Color,
    val progressRed: Color,
    val likedAccent: Color,
)

val LocalRathExtendedColors = staticCompositionLocalOf {
    RathExtendedColors(
        textSecondary = Color.Gray,
        border = Color.DarkGray,
        progressRed = FlowBrandRed,
        likedAccent = FlowBrandRed,
    )
}

@Composable
fun RathTheme(
    themeMode: RathThemeMode = RathThemeMode.MATERIAL_YOU,
    themeVariant: RathThemeVariant = RathThemeVariant.DARK,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeVariant) {
        RathThemeVariant.SYSTEM -> systemDark
        RathThemeVariant.LIGHT -> false
        RathThemeVariant.DARK, RathThemeVariant.AMOLED -> true
    }
    val isAmoled = themeVariant == RathThemeVariant.AMOLED

    val colorScheme: ColorScheme = remember(themeMode, isDark, isAmoled) {
        if (themeMode == RathThemeMode.MATERIAL_YOU && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val base = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            if (isAmoled && isDark) {
                base.copy(
                    background = Color.Black,
                    surface = Color(0xFF0A0A0A),
                    surfaceContainerLowest = Color.Black,
                    surfaceContainerLow = Color(0xFF0F0F0F),
                    surfaceContainer = Color(0xFF141414),
                )
            } else {
                base
            }
        } else {
            buildBuiltInColorScheme(themeMode, isDark, isAmoled)
        }
    }

    val extended = remember(colorScheme) {
        RathExtendedColors(
            textSecondary = colorScheme.onSurfaceVariant,
            border = colorScheme.outlineVariant,
            progressRed = FlowBrandRed,
            likedAccent = colorScheme.primary,
        )
    }

    CompositionLocalProvider(LocalRathExtendedColors provides extended) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            typography = remember { rathTypography() },
            content = content,
        )
    }
}
