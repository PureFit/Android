package com.purefit.app.ui.screens.ai

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.purefit.app.ui.theme.*

@Composable
fun AiTrainerScreen() {
    Box(
        modifier = Modifier.fillMaxSize().background(Black),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("🤖", style = MaterialTheme.typography.displayMedium)
            Spacer(Modifier.height(16.dp))
            Text("AI Trainer", style = MaterialTheme.typography.headlineMedium, color = White)
            Spacer(Modifier.height(8.dp))
            Text("Coming soon", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
    }
}
