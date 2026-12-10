package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val UnderModDarkColorScheme = darkColorScheme(
    primary = SoulCrimson,
    onPrimary = Color.White,
    primaryContainer = SoulCrimsonDark,
    onPrimaryContainer = SoulCrimsonGlow,
    secondary = BytecodeCyan,
    onSecondary = Color(0xFF041C28),
    secondaryContainer = BytecodeCyanDark,
    onSecondaryContainer = BytecodeCyan,
    tertiary = SaveGold,
    onTertiary = Color(0xFF241D00),
    tertiaryContainer = SaveGoldDark,
    onTertiaryContainer = SaveGold,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = ObsidianSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceElevated,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    surfaceContainerHighest = Color(0xFF2B3145),
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = Color(0xFFFF5C72),
    onError = Color.White
)

private val UnderModShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun UnderModTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = UnderModDarkColorScheme,
        typography = UnderModTypography,
        shapes = UnderModShapes,
        content = content
    )
}
