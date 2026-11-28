package ru.college.simpsonslife.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val SimpsonsColors = lightColorScheme(
    primary = DeepBlue,
    onPrimary = White,
    primaryContainer = SkyBlueLight,
    onPrimaryContainer = TextDark,
    secondary = SimpsonsYellow,
    onSecondary = TextDark,
    secondaryContainer = SimpsonsYellowLight,
    onSecondaryContainer = TextDark,
    tertiary = DonutPink,
    onTertiary = White,
    background = Cream,
    onBackground = TextDark,
    surface = White,
    onSurface = TextDark,
    onSurfaceVariant = TextSecondary,
    error = NeedBad
)

@Composable
fun SimpsonsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SimpsonsColors,
        typography = AppTypography,
        content = content
    )
}
