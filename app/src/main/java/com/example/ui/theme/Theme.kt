package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val StreamFlixDarkScheme = darkColorScheme(
    primary = NetflixCrimson,
    onPrimary = PureWhite,
    primaryContainer = CrimsonDeep,
    onPrimaryContainer = PureWhite,
    secondary = PureWhite,
    onSecondary = ObsidianBlack,
    secondaryContainer = HighCardSurface,
    onSecondaryContainer = PureWhite,
    tertiary = MatchGreen,
    onTertiary = ObsidianBlack,
    background = ObsidianBlack,
    onBackground = PureWhite,
    surface = CharcoalSurface,
    onSurface = PureWhite,
    surfaceVariant = ElevatedCardSurface,
    onSurfaceVariant = SilverText,
    outline = SubtleBorder,
    outlineVariant = HighCardSurface,
    error = CrimsonBright,
    onError = PureWhite
)

@Composable
fun StreamFlixTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = StreamFlixDarkScheme,
        typography = StreamFlixTypography,
        content = content
    )
}
