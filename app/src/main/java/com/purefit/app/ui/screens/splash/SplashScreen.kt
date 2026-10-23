package com.purefit.app.ui.screens.splash

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.purefit.app.R
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.LocalAppColors
import kotlinx.coroutines.delay

@Composable
fun SplashScreen(
    onLoggedIn: () -> Unit,
    onNeedsProfile: () -> Unit,
    onNotLoggedIn: () -> Unit
) {
    val context = LocalContext.current
    val colors = LocalAppColors.current

    // Fade + scale in
    val alpha = remember { Animatable(0f) }
    val scale = remember { Animatable(0.8f) }

    // Subtle pulse after appear
    val pulse = rememberInfiniteTransition(label = "pulse")
    val pulseScale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    LaunchedEffect(Unit) {
        // Animate in
        launch {
            alpha.animateTo(1f, animationSpec = tween(600))
        }
        scale.animateTo(1f, animationSpec = tween(600, easing = EaseOutBack))

        delay(800)

        val dataStore = TokenDataStore(context)
        when {
            !dataStore.isLoggedIn() -> onNotLoggedIn()
            !dataStore.hasProfile() -> onNeedsProfile()
            else -> onLoggedIn()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        colors.background,
                        colors.surface
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .alpha(alpha.value)
                .scale(scale.value * pulseScale)
        ) {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = Lime, fontWeight = FontWeight.Black)) {
                        append("Pure")
                    }
                    withStyle(SpanStyle(color = colors.onBackground, fontWeight = FontWeight.Light)) {
                        append("Fit")
                    }
                },
                fontSize = 56.sp,
                letterSpacing = (-1).sp
            )

            Spacer(Modifier.height(8.dp))

            Text(
                stringResource(R.string.splash_tagline),
                fontSize = 13.sp,
                color = colors.textSecondary,
                letterSpacing = 1.sp
            )
        }
    }
}
