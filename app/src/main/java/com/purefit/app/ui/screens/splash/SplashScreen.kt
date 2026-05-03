package com.purefit.app.ui.screens.splash

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.ui.theme.Black
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.White

@Composable
fun SplashScreen(
    onLoggedIn: () -> Unit,
    onNeedsProfile: () -> Unit,
    onNotLoggedIn: () -> Unit
) {
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        val dataStore = TokenDataStore(context)
        when {
            !dataStore.isLoggedIn() -> onNotLoggedIn()
            !dataStore.hasProfile() -> onNeedsProfile()
            else -> onLoggedIn()
        }
    }

    Box(
        modifier = Modifier.fillMaxSize().background(Black),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = Lime)) { append("Pure") }
                append("Fit")
            },
            style = MaterialTheme.typography.displayLarge,
            color = White
        )
    }
}
