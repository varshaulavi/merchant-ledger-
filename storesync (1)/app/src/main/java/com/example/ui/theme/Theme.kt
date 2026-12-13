package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val KhataLightColorScheme = lightColorScheme(
    primary = CobaltPrimary,
    onPrimary = OnCobaltPrimary,
    primaryContainer = CobaltContainer,
    onPrimaryContainer = OnCobaltContainer,
    secondary = ElectricTealSecondary,
    onSecondary = OnElectricTealSecondary,
    secondaryContainer = ElectricTealContainer,
    onSecondaryContainer = OnElectricTealContainer,
    tertiary = CoralTertiary,
    onTertiary = OnCoralTertiary,
    tertiaryContainer = CoralContainer,
    onTertiaryContainer = OnCoralContainer,
    background = PorcelainBg,
    onBackground = NavyInkDark,
    surface = CrispWhiteSurface,
    onSurface = NavyInkDark,
    surfaceVariant = IceSlateVariant,
    onSurfaceVariant = NavyInkMuted,
    outline = SlateOutline,
    outlineVariant = SlateOutlineSubtle,
    error = UdharDueRed,
    onError = Color.White,
    errorContainer = UdharDueRedContainer,
    onErrorContainer = UdharDueRed
)

private val KhataDarkColorScheme = darkColorScheme(
    primary = PeriwinkleDarkPrimary,
    onPrimary = OnPeriwinkleDarkPrimary,
    primaryContainer = PeriwinkleDarkContainer,
    onPrimaryContainer = OnPeriwinkleDarkContainer,
    secondary = AquaDarkSecondary,
    onSecondary = OnAquaDarkSecondary,
    secondaryContainer = AquaDarkContainer,
    onSecondaryContainer = OnAquaDarkContainer,
    tertiary = ApricotDarkTertiary,
    onTertiary = OnApricotDarkTertiary,
    tertiaryContainer = ApricotDarkContainer,
    onTertiaryContainer = OnApricotDarkContainer,
    background = ObsidianBg,
    onBackground = LightSlateInk,
    surface = MidnightSurface,
    onSurface = LightSlateInk,
    surfaceVariant = MidnightCardVariant,
    onSurfaceVariant = MutedSlateInk,
    outline = MidnightOutline,
    outlineVariant = MidnightOutline,
    error = UdharDueRedDark,
    onError = Color(0xFF3F0B0B),
    errorContainer = UdharDueRedDarkContainer,
    onErrorContainer = UdharDueRedDark
)

val KhataShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KhataFlowTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) KhataDarkColorScheme else KhataLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = KhataFlowTypography,
        shapes = KhataShapes,
        content = content
    )
}
