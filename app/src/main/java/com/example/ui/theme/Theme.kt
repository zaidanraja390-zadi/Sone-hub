package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = AtelierBurgundy,
    onPrimary = CottonWhite,
    primaryContainer = DustyRoseContainer,
    onPrimaryContainer = DeepMulberryInk,
    secondary = AntiqueBrass,
    onSecondary = CottonWhite,
    secondaryContainer = ChampagneContainer,
    onSecondaryContainer = DeepBrassInk,
    tertiary = TailorSage,
    onTertiary = CottonWhite,
    tertiaryContainer = SoftSageContainer,
    onTertiaryContainer = DeepSageInk,
    background = IvoryCanvas,
    onBackground = EspressoInk,
    surface = CottonWhite,
    onSurface = EspressoInk,
    surfaceVariant = SandSurface,
    onSurfaceVariant = WarmTaupeText,
    surfaceContainerLowest = CottonWhite,
    surfaceContainerLow = ColorTokens.CreamLow,
    surfaceContainer = SandSurface,
    surfaceContainerHigh = SandSurfaceHigh,
    outline = SeamOutline,
    outlineVariant = SeamOutlineVariant,
    error = StatusRejectedFg,
    errorContainer = StatusRejectedBg,
    onError = CottonWhite,
    onErrorContainer = StatusRejectedFg,
)

private object ColorTokens {
    val CreamLow = androidx.compose.ui.graphics.Color(0xFFF6F0E8)
}

private val DarkColorScheme = darkColorScheme(
    primary = RoseThread,
    onPrimary = DeepMulberryInk,
    primaryContainer = DarkBurgundyContainer,
    onPrimaryContainer = DustyRoseContainer,
    secondary = SoftBrass,
    onSecondary = DeepBrassInk,
    secondaryContainer = DarkBrassContainer,
    onSecondaryContainer = ChampagneContainer,
    tertiary = SoftSage,
    onTertiary = DeepSageInk,
    tertiaryContainer = DarkSageContainer,
    onTertiaryContainer = SoftSageContainer,
    background = VelvetCharcoal,
    onBackground = CreamInk,
    surface = EspressoWool,
    onSurface = CreamInk,
    surfaceVariant = SmokedLinen,
    onSurfaceVariant = MutedStone,
    outline = DarkSeamOutline,
    outlineVariant = SmokedLinen,
)

val TailorShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun TailorShopTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = TailorTypography,
        shapes = TailorShapes,
        content = content,
    )
}
