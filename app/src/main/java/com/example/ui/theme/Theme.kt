package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.core.ThemeMode

private val VikkuDarkColorScheme = darkColorScheme(
    primary = VikkuBlue,
    onPrimary = Color.White,
    primaryContainer = VikkuBlueGlow,
    onPrimaryContainer = VikkuCyan,
    secondary = VikkuCyan,
    onSecondary = VikkuAbyssNavy,
    secondaryContainer = VikkuElevatedDark,
    onSecondaryContainer = VikkuTextPrimary,
    tertiary = VikkuViolet,
    onTertiary = Color.White,
    background = VikkuAbyssNavy,
    onBackground = VikkuTextPrimary,
    surface = VikkuDarkCanvas,
    onSurface = VikkuTextPrimary,
    surfaceVariant = VikkuCardDark,
    onSurfaceVariant = VikkuTextSecondary,
    surfaceContainerLowest = VikkuAbyssNavy,
    surfaceContainerLow = VikkuSidebarDark,
    surfaceContainer = VikkuCardDark,
    surfaceContainerHigh = VikkuElevatedDark,
    outline = VikkuBorderDark,
    outlineVariant = VikkuBorderDark.copy(alpha = 0.6f),
    error = VikkuCoral,
    onError = Color.White
)

private val VikkuLightColorScheme = lightColorScheme(
    primary = VikkuDeepBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    secondaryContainer = VikkuLightElevated,
    onSecondaryContainer = VikkuLightTextPrimary,
    tertiary = Color(0xFF7C3AED),
    onTertiary = Color.White,
    background = VikkuLightCanvas,
    onBackground = VikkuLightTextPrimary,
    surface = VikkuLightCard,
    onSurface = VikkuLightTextPrimary,
    surfaceVariant = VikkuLightSidebar,
    onSurfaceVariant = VikkuLightTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = VikkuLightSidebar,
    surfaceContainer = VikkuLightCard,
    surfaceContainerHigh = VikkuLightElevated,
    outline = VikkuLightBorder,
    outlineVariant = VikkuLightBorder.copy(alpha = 0.7f),
    error = Color(0xFFDC2626),
    onError = Color.White
)

val VikkuShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun VikkuCodeTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (isDark) VikkuDarkColorScheme else VikkuLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = VikkuTypography,
        shapes = VikkuShapes,
        content = content
    )
}
