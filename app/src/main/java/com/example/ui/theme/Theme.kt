package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SahurColorScheme = darkColorScheme(
    primary = LanternAmber,
    onPrimary = EspressoDeep,
    primaryContainer = MahoganyRaised,
    onPrimaryContainer = LanternAmberBright,
    secondary = TeakPrimary,
    onSecondary = EspressoDeep,
    secondaryContainer = MahoganyCard,
    onSecondaryContainer = CreamText,
    tertiary = CrimsonAlert,
    onTertiary = CreamText,
    tertiaryContainer = CrimsonDeep,
    onTertiaryContainer = CrimsonGlow,
    background = EspressoDeep,
    onBackground = CreamText,
    surface = EspressoSurface,
    onSurface = CreamText,
    surfaceVariant = MahoganyCard,
    onSurfaceVariant = MutedWoodText,
    outline = WarmBorder,
    error = CrimsonAlert,
    onError = CreamText,
)

private val SahurShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun TalkingSahurTheme(
    content: @Composable () -> Unit,
) {
    // Deliberately dark twilight mood to match the dimly lit 3 AM Sahur room atmosphere
    MaterialTheme(
        colorScheme = SahurColorScheme,
        typography = Typography,
        shapes = SahurShapes,
        content = content,
    )
}
