package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val GreycardDarkColorScheme = darkColorScheme(
    primary = SafelightAmber,
    onPrimary = CarbonCanvas,
    primaryContainer = SafelightAmberDim,
    onPrimaryContainer = TextPrimary,
    secondary = Rec2020Cyan,
    onSecondary = CarbonCanvas,
    tertiary = AiMaskMagenta,
    background = CarbonCanvas,
    onBackground = TextPrimary,
    surface = DarkroomSurface,
    onSurface = TextPrimary,
    surfaceVariant = PanelBackground,
    onSurfaceVariant = TextSecondary,
    outline = HairlineBorder,
    outlineVariant = HairlineBorder
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = GreycardDarkColorScheme,
        typography = Typography,
        content = content
    )
}
