package com.dickshmiggletm.androllama.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// ─── Androllama Brand Colors ──────────────────────────────────────────────────

val OllamaGreen = Color(0xFF4CAF50)
val OllamaGreenDark = Color(0xFF388E3C)
val OllamaGreenLight = Color(0xFFA5D6A7)
val DeepCharcoal = Color(0xFF1A1A2E)
val SurfaceCharcoal = Color(0xFF16213E)
val CardCharcoal = Color(0xFF0F3460)
val NeonCyan = Color(0xFF00BCD4)
val TerminalGreen = Color(0xFF00E676)
val ErrorRed = Color(0xFFCF6679)

private val DarkColorScheme = darkColorScheme(
    primary = OllamaGreen,
    onPrimary = Color.White,
    primaryContainer = OllamaGreenDark,
    onPrimaryContainer = OllamaGreenLight,
    secondary = NeonCyan,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF004D5A),
    onSecondaryContainer = NeonCyan,
    tertiary = TerminalGreen,
    background = DeepCharcoal,
    onBackground = Color(0xFFE0E0E0),
    surface = SurfaceCharcoal,
    onSurface = Color(0xFFE0E0E0),
    surfaceVariant = CardCharcoal,
    onSurfaceVariant = Color(0xFFB0BEC5),
    error = ErrorRed,
    onError = Color.Black,
    outline = Color(0xFF546E7A),
    outlineVariant = Color(0xFF37474F)
)

private val LightColorScheme = lightColorScheme(
    primary = OllamaGreenDark,
    onPrimary = Color.White,
    primaryContainer = OllamaGreenLight,
    onPrimaryContainer = OllamaGreenDark,
    secondary = Color(0xFF0097A7),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFB2EBF2),
    onSecondaryContainer = Color(0xFF006064),
    tertiary = Color(0xFF2E7D32),
    background = Color(0xFFF8F9FA),
    onBackground = Color(0xFF1A1A2E),
    surface = Color.White,
    onSurface = Color(0xFF1A1A2E),
    surfaceVariant = Color(0xFFEEF2F5),
    onSurfaceVariant = Color(0xFF37474F),
    outline = Color(0xFF90A4AE)
)

@Composable
fun AndrollamaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context)
            else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AndrollamaTypography,
        content = content
    )
}
