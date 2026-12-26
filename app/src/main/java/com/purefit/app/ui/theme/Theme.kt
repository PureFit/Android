package com.purefit.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary           = Lime,
    onPrimary         = Color(0xFF0A0A0A),
    background        = Color(0xFF0A0A0A),
    onBackground      = Color(0xFFFFFFFF),
    surface           = Color(0xFF141414),
    onSurface         = Color(0xFFFFFFFF),
    surfaceVariant    = Color(0xFF1E1E1E),
    onSurfaceVariant  = Color(0xFF8A8A8A),
    error             = Error,
    onError           = Color(0xFFFFFFFF)
)

private val LightColorScheme = lightColorScheme(
    primary           = Lime,
    onPrimary         = Color(0xFF0D0D0D),
    background        = Color(0xFFF6F6F3),
    onBackground      = Color(0xFF0D0D0D),
    surface           = Color(0xFFFFFFFF),
    onSurface         = Color(0xFF0D0D0D),
    surfaceVariant    = Color(0xFFEEEDEA),
    onSurfaceVariant  = Color(0xFF606060),
    error             = Error,
    onError           = Color(0xFFFFFFFF)
)

@Composable
fun PureFitTheme(
    darkTheme: Boolean = true,
    gradientMode: Boolean = false,
    content: @Composable () -> Unit
) {
    val appColors = when {
        gradientMode -> gradientAppColors()
        darkTheme    -> darkAppColors()
        else         -> lightAppColors()
    }
    val colorScheme = if (darkTheme || gradientMode) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalAppColors provides appColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography  = Typography,
            content     = content
        )
    }
}
