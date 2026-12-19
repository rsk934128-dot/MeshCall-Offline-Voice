package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = SignalMint,
    onPrimary = Color(0xFF002117),
    primaryContainer = SignalMintContainerDark,
    onPrimaryContainer = Color(0xFF91F8D9),
    secondary = BluetoothCobalt,
    onSecondary = Color(0xFF061B3E),
    secondaryContainer = BluetoothContainerDark,
    onSecondaryContainer = Color(0xFFD0E2FF),
    tertiary = WifiCyan,
    onTertiary = Color(0xFF00262E),
    tertiaryContainer = WifiContainerDark,
    onTertiaryContainer = Color(0xFFAFF2FC),
    error = CallCrimson,
    onError = Color.White,
    errorContainer = Color(0xFF4B1113),
    onErrorContainer = Color(0xFFFFDADA),
    background = NavyBackground,
    onBackground = NavyTextPrimary,
    surface = NavySurface,
    onSurface = NavyTextPrimary,
    surfaceVariant = NavySurfaceVariant,
    onSurfaceVariant = NavyTextSecondary,
    surfaceContainerLowest = Color(0xFF070B11),
    surfaceContainerLow = NavySurface,
    surfaceContainer = NavySurfaceVariant,
    surfaceContainerHigh = NavyCardHigh,
    surfaceContainerHighest = Color(0xFF283A54),
    outline = NavyOutline,
    outlineVariant = Color(0xFF1D2A3D)
)

private val LightColorScheme = lightColorScheme(
    primary = SignalMintDark,
    onPrimary = Color.White,
    primaryContainer = SignalMintContainerLight,
    onPrimaryContainer = Color(0xFF002117),
    secondary = BluetoothCobaltLight,
    onSecondary = Color.White,
    secondaryContainer = BluetoothContainerLight,
    onSecondaryContainer = Color(0xFF0A2463),
    tertiary = WifiCyanLight,
    onTertiary = Color.White,
    tertiaryContainer = WifiContainerLight,
    onTertiaryContainer = Color(0xFF002B36),
    error = CallCrimsonLight,
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = MistBackground,
    onBackground = MistTextPrimary,
    surface = MistSurface,
    onSurface = MistTextPrimary,
    surfaceVariant = MistSurfaceVariant,
    onSurfaceVariant = MistTextSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = MistSurface,
    surfaceContainerHigh = MistSurfaceVariant,
    surfaceContainerHighest = MistCardHigh,
    outline = MistOutline,
    outlineVariant = Color(0xFFDDE5EF)
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TarongoCallTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
