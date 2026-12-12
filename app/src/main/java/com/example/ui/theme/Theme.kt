package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val FlowChatLightColorScheme = lightColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9EDFF),
    onPrimaryContainer = Color(0xFF002B59),
    secondary = StatusAiPurple,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE9FE),
    onSecondaryContainer = Color(0xFF3B0764),
    tertiary = StatusActiveGreen,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD1FAE5),
    onTertiaryContainer = Color(0xFF064E3B),
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    error = StatusDangerRed,
    onError = Color.White
)

private val FlowChatDarkColorScheme = darkColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF0A3264),
    onPrimaryContainer = Color(0xFFC8E4FF),
    secondary = Color(0xFFA78BFA),
    onSecondary = Color(0xFF1F0A4A),
    secondaryContainer = Color(0xFF311B69),
    onSecondaryContainer = Color(0xFFEDE9FE),
    tertiary = StatusActiveGreen,
    onTertiary = Color(0xFF022C22),
    tertiaryContainer = Color(0xFF064E3B),
    onTertiaryContainer = Color(0xFFA7F3D0),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A)
)

private val FlowChatShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FlowChatTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    useKhmerFont: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) FlowChatDarkColorScheme else FlowChatLightColorScheme
    val typography = remember(useKhmerFont) { buildFlowChatTypography(useKhmerFont) }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        shapes = FlowChatShapes,
        content = content
    )
}
