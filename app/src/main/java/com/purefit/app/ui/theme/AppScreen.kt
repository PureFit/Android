package com.purefit.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier

/**
 * Full-screen wrapper that renders the proper background for every screen.
 *
 * In GRADIENT theme mode each screen gets its own [DeepAnimatedBackground]
 * so that overlapping screens never show through (no transparency dependency).
 *
 * In DARK / LIGHT / SYSTEM modes the wrapper fills with [AppColors.background].
 */
@Composable
fun AppScreen(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalAppColors.current
    val themeMode by ThemeManager.mode.collectAsState()
    val isGradient = themeMode == ThemeMode.GRADIENT

    if (isGradient) {
        DeepAnimatedBackground(
            animate = false,
            modifier = modifier.fillMaxSize()
        ) {
            content()
        }
    } else {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(colors.background)
        ) {
            content()
        }
    }
}
