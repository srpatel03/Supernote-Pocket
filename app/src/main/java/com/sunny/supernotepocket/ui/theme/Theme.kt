package com.sunny.supernotepocket.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.sunny.supernotepocket.data.ThemeMode

val PaperBackground = Color(0xFFF5F5F2)
val PaperSurface = Color(0xFFECECE7)
val InkPrimary = Color(0xFF1F2421)
val InkSecondary = Color(0xFF4F5652)
val AccentForest = Color(0xFF2F5D50)
val BorderHairline = Color(0xFFD5D5CE)

private val SupernoteLightColors = lightColorScheme(
    primary = AccentForest,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8E6E0),
    onPrimaryContainer = Color(0xFF122821),
    secondary = InkSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE2E4DF),
    onSecondaryContainer = InkPrimary,
    background = PaperBackground,
    onBackground = InkPrimary,
    surface = PaperBackground,
    onSurface = InkPrimary,
    surfaceVariant = PaperSurface,
    onSurfaceVariant = InkSecondary,
    outline = BorderHairline,
    outlineVariant = Color(0xFFE1E1DA),
)

private val SupernoteDarkColors = darkColorScheme(
    primary = Color(0xFF73C2AC),
    onPrimary = Color(0xFF102B23),
    primaryContainer = Color(0xFF223D35),
    onPrimaryContainer = Color(0xFFC4EDE0),
    secondary = Color(0xFF9EB5AC),
    onSecondary = Color(0xFF16211D),
    secondaryContainer = Color(0xFF262D2A),
    onSecondaryContainer = Color(0xFFDCE3DF),
    background = Color(0xFF121413),
    onBackground = Color(0xFFEAECE8),
    surface = Color(0xFF1A1E1C),
    onSurface = Color(0xFFEAECE8),
    surfaceVariant = Color(0xFF1E2320),
    onSurfaceVariant = Color(0xFFA4ADA8),
    outline = Color(0xFF2F3632),
    outlineVariant = Color(0xFF2F3632),
)

@Composable
fun isAppInDarkTheme(themeMode: ThemeMode): Boolean {
    return when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
}

@Composable
fun SupernotePocketTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val useDarkTheme = isAppInDarkTheme(themeMode)
    MaterialTheme(
        colorScheme = if (useDarkTheme) SupernoteDarkColors else SupernoteLightColors,
        content = content,
    )
}
