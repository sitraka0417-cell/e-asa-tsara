package com.easatsara.app

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val Navy = Color(0xFF0F2C59)
val NavyLight = Color(0xFF1D5FD0)
val Gold = Color(0xFFE0A526)

private val LightColors = lightColorScheme(
    primary = Color(0xFF1346A8), onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E4FA), onPrimaryContainer = Navy,
    secondary = Gold, onSecondary = Color(0xFF2B1E00),
    secondaryContainer = Color(0xFFFFEFC7), onSecondaryContainer = Color(0xFF2B1E00),
    background = Color(0xFFEAF2FF), onBackground = Color(0xFF111827),
    surface = Color.White, onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFE3EBF8), onSurfaceVariant = Color(0xFF475069),
    outline = Color(0xFFB4BCCB)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9DBCF5), onPrimary = Color(0xFF0A1F44),
    primaryContainer = Color(0xFF1B3A6B), onPrimaryContainer = Color(0xFFDCE6F7),
    secondary = Gold, onSecondary = Color(0xFF2B1E00),
    secondaryContainer = Color(0xFF4A3A10), onSecondaryContainer = Color(0xFFFFEFC7),
    background = Color(0xFF0D1320), onBackground = Color(0xFFE6E9F0),
    surface = Color(0xFF1A2232), onSurface = Color(0xFFE6E9F0),
    surfaceVariant = Color(0xFF263044), onSurfaceVariant = Color(0xFFB4BCCB),
    outline = Color(0xFF5A6479)
)

private val GrayColors = darkColorScheme(
    primary = Color(0xFFB7C7E8), onPrimary = Color(0xFF1B2538),
    primaryContainer = Color(0xFF445068), onPrimaryContainer = Color(0xFFE3EAF7),
    secondary = Gold, onSecondary = Color(0xFF2B1E00),
    secondaryContainer = Color(0xFF5A4A22), onSecondaryContainer = Color(0xFFFFEFC7),
    background = Color(0xFF2B2D32), onBackground = Color(0xFFE8EAED),
    surface = Color(0xFF383B42), onSurface = Color(0xFFE8EAED),
    surfaceVariant = Color(0xFF4A4E57), onSurfaceVariant = Color(0xFFCDD1D8),
    outline = Color(0xFF7A808C)
)

@Composable
fun EasaTheme(dark: Boolean, gray: Boolean = false, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (gray) GrayColors else if (dark) DarkColors else LightColors,
        shapes = Shapes(
            small = RoundedCornerShape(10.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(24.dp)
        ),
        content = content
    )
}
