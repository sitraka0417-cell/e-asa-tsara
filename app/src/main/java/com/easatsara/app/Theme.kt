package com.easatsara.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val Navy = Color(0xFF0F2C59)
val NavyLight = Color(0xFF1D4E9E)
val Gold = Color(0xFFE0A526)

private val LightColors = lightColorScheme(
    primary = Navy, onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6F7), onPrimaryContainer = Navy,
    secondary = Gold, onSecondary = Color(0xFF2B1E00),
    secondaryContainer = Color(0xFFFFEFC7), onSecondaryContainer = Color(0xFF2B1E00),
    background = Color(0xFFF5F7FB), onBackground = Color(0xFF14181F),
    surface = Color.White, onSurface = Color(0xFF14181F),
    surfaceVariant = Color(0xFFE8ECF4), onSurfaceVariant = Color(0xFF4A5366),
    outline = Color(0xFFB4BCCB)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA9C4F5), onPrimary = Color(0xFF0A1F44),
    primaryContainer = Color(0xFF1B3A6B), onPrimaryContainer = Color(0xFFDCE6F7),
    secondary = Gold, onSecondary = Color(0xFF2B1E00),
    secondaryContainer = Color(0xFF4A3A10), onSecondaryContainer = Color(0xFFFFEFC7),
    background = Color(0xFF0E1420), onBackground = Color(0xFFE6E9F0),
    surface = Color(0xFF161E2D), onSurface = Color(0xFFE6E9F0),
    surfaceVariant = Color(0xFF232C3F), onSurfaceVariant = Color(0xFFB4BCCB),
    outline = Color(0xFF5A6479)
)

@Composable
fun EasaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        shapes = Shapes(
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(24.dp)
        ),
        content = content
    )
}
