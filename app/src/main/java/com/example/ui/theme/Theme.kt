package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val IndustrialDarkColorScheme = darkColorScheme(
    primary = ArcAmber,
    onPrimary = OnArcAmber,
    primaryContainer = ArcAmberDark,
    onPrimaryContainer = ArcAmberBright,
    secondary = ArcCyan,
    onSecondary = OnArcCyan,
    secondaryContainer = ArcCyanDark,
    onSecondaryContainer = ArcCyan,
    tertiary = SignalGreen,
    onTertiary = GraphiteVoid,
    tertiaryContainer = SignalGreenDark,
    onTertiaryContainer = SignalGreenBright,
    background = CarbonBackground,
    onBackground = SteelWhite,
    surface = GunmetalSurface,
    onSurface = SteelWhite,
    surfaceVariant = GunmetalElevated,
    onSurfaceVariant = SteelMuted,
    surfaceContainerLowest = GraphiteVoid,
    surfaceContainerLow = CarbonBackground,
    surfaceContainer = GunmetalSurface,
    surfaceContainerHigh = GunmetalElevated,
    surfaceContainerHighest = GunmetalHigh,
    outline = SteelOutline,
    outlineVariant = SteelOutlineSubtle,
    error = HazardRed,
    onError = SteelWhite,
    errorContainer = HazardRedContainer,
    onErrorContainer = HazardRedBright,
)

private val IndustrialShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(18.dp),
)

@Composable
fun DoorWelderTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = IndustrialDarkColorScheme,
        typography = DoorWelderTypography,
        shapes = IndustrialShapes,
        content = content,
    )
}
