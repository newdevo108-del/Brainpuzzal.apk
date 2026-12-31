package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val BrainPuzzleLightColorScheme = lightColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    primaryContainer = BrandBlueSoft,
    onPrimaryContainer = BrandBlueDeep,
    secondary = BrandBlueBright,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F0FF),
    onSecondaryContainer = InkPrimary,
    tertiary = TrophyGold,
    onTertiary = InkPrimary,
    background = AppBackground,
    onBackground = InkPrimary,
    surface = CardSurface,
    onSurface = InkPrimary,
    surfaceVariant = CardSurfaceSubtle,
    onSurfaceVariant = InkSecondary,
    outline = DividerLight,
    outlineVariant = Color(0xFFDCE4F0),
    error = DangerRed,
    onError = Color.White
)

private val BrainPuzzleShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun BrainPuzzleTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BrainPuzzleLightColorScheme,
        typography = Typography,
        shapes = BrainPuzzleShapes,
        content = content
    )
}
