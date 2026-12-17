package com.rajiya.ai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val RajiyaDarkColors = darkColorScheme(
    primary = ArcCyan,
    secondary = ReactorBlue,
    tertiary = AmberAlert,
    background = VoidBlack,
    surface = HudSurface,
    surfaceVariant = HudSurface,
    outline = HudBorder,
    onPrimary = VoidBlack,
    onSecondary = InkPrimary,
    onBackground = InkPrimary,
    onSurface = InkPrimary
)

@Composable
fun RajiyaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = RajiyaDarkColors,
        typography = RajiyaTypography,
        content = content
    )
}
