package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val PyGateDarkColorScheme = darkColorScheme(
    primary = PyAmberBright,
    onPrimary = Color(0xFF1F1600),
    primaryContainer = PyAmberDarkContainer,
    onPrimaryContainer = PyAmberOnDarkContainer,
    secondary = TransitSlateBlueOnDarkContainer,
    onSecondary = Color(0xFF0A1D3B),
    secondaryContainer = TransitSlateBlueDarkContainer,
    onSecondaryContainer = TransitSlateBlueOnDarkContainer,
    tertiary = GateOpenGreenBright,
    onTertiary = Color(0xFFFFFFFF),
    background = DarkBackground,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkMuted,
    surfaceContainerLow = DarkSurfaceContainerLow,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = GateClosedRedBright,
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFF4F130E),
    onErrorContainer = Color(0xFFFFD6D2)
)

private val PyGateLightColorScheme = lightColorScheme(
    primary = PyAmberDeep,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = PyAmberContainer,
    onPrimaryContainer = PyAmberOnContainer,
    secondary = TransitSlateBlue,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = TransitSlateBlueContainer,
    onSecondaryContainer = TransitSlateBlueOnContainer,
    tertiary = GateOpenGreen,
    onTertiary = Color(0xFFFFFFFF),
    background = LightBackground,
    onBackground = LightInk,
    surface = LightSurface,
    onSurface = LightInk,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightInkMuted,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = GateClosedRed,
    onError = Color(0xFFFFFFFF),
    errorContainer = GateClosedContainer,
    onErrorContainer = GateClosedOnContainer
)

private val PyGateShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PyGateTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) PyGateDarkColorScheme else PyGateLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = PyGateShapes,
        content = content
    )
}
