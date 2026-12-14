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

private val ColorSurfaceVariantLight = Color(0xFFF2EDE1)

private val SpcLightColorScheme = lightColorScheme(
    primary = ImperialNavy,
    onPrimary = PureWhite,
    primaryContainer = SoftGoldTint,
    onPrimaryContainer = ImperialNavy,
    secondary = RichGold,
    onSecondary = PureWhite,
    secondaryContainer = SoftGoldTint,
    onSecondaryContainer = ImperialNavy,
    tertiary = CeruleanSky,
    onTertiary = PureWhite,
    tertiaryContainer = SkyMist,
    onTertiaryContainer = DeepSapphire,
    background = IvoryPearl,
    onBackground = SlateInk,
    surface = PureWhite,
    onSurface = SlateInk,
    surfaceVariant = ColorSurfaceVariantLight,
    onSurfaceVariant = MutedSlate,
    outline = SoftOutline,
    error = CoralError,
    onError = PureWhite,
    errorContainer = CoralContainer,
    onErrorContainer = CoralError
)

private val SpcDarkColorScheme = darkColorScheme(
    primary = ChampagneGold,
    onPrimary = MidnightObsidian,
    primaryContainer = DeepSapphire,
    onPrimaryContainer = WarmGoldGlow,
    secondary = WarmGoldGlow,
    onSecondary = MidnightObsidian,
    secondaryContainer = DarkSurfaceElevated,
    onSecondaryContainer = WarmGoldGlow,
    tertiary = SkyGlow,
    onTertiary = MidnightObsidian,
    tertiaryContainer = DeepSapphire,
    onTertiaryContainer = SkyMist,
    background = MidnightObsidian,
    onBackground = LightIceText,
    surface = DarkSurface,
    onSurface = LightIceText,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = SoftBlueGray,
    outline = DarkOutline,
    error = Color(0xFFF87171),
    onError = MidnightObsidian,
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = Color(0xFFFECACA)
)

private val SpcShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SpcTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) SpcDarkColorScheme else SpcLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SpcTypography,
        shapes = SpcShapes,
        content = content
    )
}
