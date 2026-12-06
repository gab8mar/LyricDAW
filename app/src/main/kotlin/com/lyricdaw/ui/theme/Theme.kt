package com.lyricdaw.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF7DD3FC),
    onPrimary = Color(0xFF003547),
    primaryContainer = Color(0xFF004D66),
    onPrimaryContainer = Color(0xFFC5EBFF),
    secondary = Color(0xFFFBBF24),
    onSecondary = Color(0xFF3E2D00),
    background = Color(0xFF0F1419),
    surface = Color(0xFF161D24),
    surfaceVariant = Color(0xFF232D37)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF026688),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC5EBFF),
    onPrimaryContainer = Color(0xFF001F2A),
    secondary = Color(0xFF9A6B00),
    onSecondary = Color.White,
    background = Color(0xFFF7FAFC),
    surface = Color.White,
    surfaceVariant = Color(0xFFE5EEF4)
)

@Composable
fun LyricDawTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = LyricDawTypography,
        content = content
    )
}
