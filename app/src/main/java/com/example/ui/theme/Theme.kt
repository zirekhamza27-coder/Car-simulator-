package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AsfaltColorScheme = darkColorScheme(
    primary = NitroOrange,
    onPrimary = CarbonBlack,
    primaryContainer = NitroOrangeContainer,
    onPrimaryContainer = NitroOrangeBright,
    secondary = TurboCyan,
    onSecondary = CarbonBlack,
    secondaryContainer = TurboCyanContainer,
    onSecondaryContainer = TurboCyan,
    tertiary = ParkEmerald,
    onTertiary = CarbonBlack,
    tertiaryContainer = ParkEmeraldContainer,
    onTertiaryContainer = ParkEmerald,
    error = RedlineCrimson,
    onError = TextPrimary,
    errorContainer = RedlineContainer,
    onErrorContainer = RedlineCrimson,
    background = CarbonBlack,
    onBackground = TextPrimary,
    surface = AsphaltDark,
    onSurface = TextPrimary,
    surfaceVariant = AsphaltCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = CarbonBlack,
    surfaceContainerLow = AsphaltDark,
    surfaceContainer = AsphaltCard,
    surfaceContainerHigh = AsphaltSurfaceHigh,
    surfaceContainerHighest = AsphaltBorder,
    outline = AsphaltBorder,
    outlineVariant = AsphaltSurfaceHigh
)

private val AsfaltShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AsfaltColorScheme,
        typography = Typography,
        shapes = AsfaltShapes,
        content = content
    )
}
