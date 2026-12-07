package dev.krsachin.scrub.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BrandLight = Color(0xFFFF9A3C)
val BrandDark = Color(0xFFE4570F)

private val LightColors = lightColorScheme(
    primary = Color(0xFFE8650F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFEBDC),
    onPrimaryContainer = Color(0xFF9A3B06),
    secondary = Color(0xFF28324D),
    onSecondary = Color.White,
    background = Color(0xFFF8F5F3),
    onBackground = Color(0xFF201A17),
    surface = Color.White,
    onSurface = Color(0xFF201A17),
    surfaceVariant = Color(0xFFF3EDE9),
    onSurfaceVariant = Color(0xFF6B5F58),
    outlineVariant = Color(0xFFEADFD8),
    surfaceContainerLow = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFFFA266),
    onPrimary = Color(0xFF4A1C00),
    primaryContainer = Color(0xFF6E2C05),
    onPrimaryContainer = Color(0xFFFFDBC8),
    secondary = Color(0xFFB9C4E6),
    background = Color(0xFF17120F),
    surface = Color(0xFF221B17),
    surfaceVariant = Color(0xFF2E2520),
    onSurfaceVariant = Color(0xFFD7C3B8),
    outlineVariant = Color(0xFF3D332D),
    surfaceContainerLow = Color(0xFF221B17),
)

@Composable
fun ScrubTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
