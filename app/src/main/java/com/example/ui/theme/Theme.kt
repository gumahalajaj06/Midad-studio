package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.core.ThemeMode

private val MidadDarkColorScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = ObsidianBlack,
    primaryContainer = EmeraldDeep,
    onPrimaryContainer = CrispWhite,
    secondary = ChampagneGold,
    onSecondary = ObsidianBlack,
    secondaryContainer = GoldMuted,
    onSecondaryContainer = ChampagneGold,
    tertiary = EmeraldDeep,
    onTertiary = CrispWhite,
    background = ObsidianBlack,
    onBackground = CrispWhite,
    surface = ObsidianSecondary,
    onSurface = CrispWhite,
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = SlateGray,
    outline = ObsidianBorder,
    outlineVariant = Color(0xFF1C232A),
    error = ErrorCrimson,
    onError = ObsidianBlack
)

private val MidadLightColorScheme = lightColorScheme(
    primary = LightEmerald,
    onPrimary = LightSurface,
    primaryContainer = Color(0xFFD5F5EB),
    onPrimaryContainer = Color(0xFF003828),
    secondary = LightGold,
    onSecondary = LightSurface,
    secondaryContainer = Color(0xFFF6ECD5),
    onSecondaryContainer = Color(0xFF3E2D05),
    tertiary = EmeraldDeep,
    onTertiary = LightSurface,
    background = LightCanvas,
    onBackground = LightInk,
    surface = LightSurface,
    onSurface = LightInk,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightMutedInk,
    outline = Color(0xFFD0DCE0),
    outlineVariant = Color(0xFFE3EBEE),
    error = ErrorCrimson,
    onError = LightSurface
)

private val MidadShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MidadStudioTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.AUTO -> isSystemInDarkTheme()
    }

    val colorScheme = if (useDark) MidadDarkColorScheme else MidadLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !useDark
                    isAppearanceLightNavigationBars = !useDark
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MidadTypography,
        shapes = MidadShapes,
        content = content
    )
}
