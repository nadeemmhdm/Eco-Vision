package org.ecovision.app.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class ThemeMode {
    SYSTEM, // Auto-detect based on Android system setting
    LIGHT,  // Force crisp Light Theme
    DARK    // Force sleek Eco Dark Theme
}

private val DarkColorScheme = darkColorScheme(
    primary = EcoEmerald400,
    onPrimary = Color(0xFF022C22),
    primaryContainer = EcoEmerald900,
    onPrimaryContainer = EcoEmerald100,
    secondary = LeafCoinGold,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF78350F),
    onSecondaryContainer = LeafCoinGoldLight,
    tertiary = TechBlue,
    onTertiary = Color.White,
    background = Slate950,
    onBackground = Color(0xFFF1F5F9),
    surface = Slate900,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Slate850,
    onSurfaceVariant = Slate400,
    outline = CardBorderBright,
    outlineVariant = CardBorder,
    error = CoralRed,
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = EcoEmerald600,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = EcoEmerald500,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFA7F3D0),
    onSecondaryContainer = Color(0xFF065F46),
    tertiary = LeafCoinGold,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF92400E),
    background = LightCanvas,
    onBackground = Color(0xFF0D1F18),
    surface = Color.White,
    onSurface = Color(0xFF0D1F18),
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = Color(0xFF475E54),
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = Color(0xFFDC2626),
    onError = Color.White
)

@Composable
fun EcoVisionTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isSystemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
