package com.example.pz10_galli_pr25107.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFD0BCFF),
    onPrimary = Color(0xFF381E72),
    primaryContainer = Color(0xFF4F378B),
    onPrimaryContainer = Color(0xFFEADDFF),
    secondary = Color(0xFFE1BEE7),
    onSecondary = Color(0xFF4A148C),
    secondaryContainer = Color(0xFF6A1B9A),
    onSecondaryContainer = Color(0xFFF3E5F5),
    tertiary = Color(0xFFCE93D8),
    onTertiary = Color(0xFF4A148C),
    background = Color(0xFF1B1426),
    onBackground = Color(0xFFEDE7F6),
    surface = Color(0xFF241B33),
    onSurface = Color(0xFFEDE7F6),
    surfaceVariant = Color(0xFF322544),
    onSurfaceVariant = Color(0xFFD1C4E9),
    outline = Color(0xFF9E7CC4)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF6A1B9A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE1BEE7),
    onPrimaryContainer = Color(0xFF4A148C),
    secondary = Color(0xFF9C27B0),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF3E5F5),
    onSecondaryContainer = Color(0xFF6A1B9A),
    tertiary = Color(0xFF7E57C2),
    onTertiary = Color.White,
    background = Color(0xFFFBF7FF),
    onBackground = Color(0xFF2E2238),
    surface = Color.White,
    onSurface = Color(0xFF2E2238),
    surfaceVariant = Color(0xFFF3E5F5),
    onSurfaceVariant = Color(0xFF5E4A6E),
    outline = Color(0xFFB39DDB)
)

@Composable
fun PZ10_Galli_PR25107Theme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = (if (darkTheme) Color(0xFF1B1426) else Color(0xFF6A1B9A)).toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
