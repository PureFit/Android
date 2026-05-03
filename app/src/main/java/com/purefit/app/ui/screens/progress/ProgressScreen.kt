package com.purefit.app.ui.screens.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.purefit.app.data.api.models.WeightEntryDto
import com.purefit.app.ui.components.PureFitButton
import com.purefit.app.ui.components.PureFitTextField
import com.purefit.app.ui.theme.*
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

@Composable
fun ProgressScreen() {
    val context = LocalContext.current
    val viewModel: ProgressViewModel = viewModel(factory = ProgressViewModel.Factory(context))
    val uiState by viewModel.uiState.collectAsState()

    var weightInput by remember { mutableStateOf("") }
    var weightError by remember { mutableStateOf<String?>(null) }
    var showDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.updateSuccess) {
        if (uiState.updateSuccess) {
            showDialog = false
            weightInput = ""
            viewModel.resetUpdateState()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Black)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 56.dp, bottom = 32.dp)
    ) {
        Text("Progress", style = MaterialTheme.typography.headlineLarge, color = White)
        Spacer(Modifier.height(4.dp))
        Text("Track your weight over time", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)

        Spacer(Modifier.height(28.dp))

        // Current weight card
        val latest = uiState.weightHistory.lastOrNull()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Card)
                    .padding(20.dp)
            ) {
                Column {
                    Text("Current weight", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = latest?.let { "%.1f".format(it.weightKg) } ?: "—",
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold,
                            color = Lime
                        )
                        if (latest != null) {
                            Spacer(Modifier.width(4.dp))
                            Text("kg", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    }
                    if (uiState.weightHistory.size >= 2) {
                        val prev = uiState.weightHistory[uiState.weightHistory.size - 2]
                        val diff = latest!!.weightKg - prev.weightKg
                        val sign = if (diff >= 0) "+" else ""
                        Text(
                            text = "$sign${"%.1f".format(diff)} kg from last",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (diff <= 0) Color(0xFF4CAF50) else Error
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Card)
                    .padding(20.dp)
            ) {
                Column {
                    Text("Entries", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = uiState.weightHistory.size.toString(),
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        color = White
                    )
                    Text("total logs", style = MaterialTheme.typography.labelSmall, color = TextHint)
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        PureFitButton(
            text = "Log Weight",
            onClick = { showDialog = true }
        )

        // Chart
        if (uiState.weightHistory.size >= 2) {
            Spacer(Modifier.height(28.dp))
            Text("History", style = MaterialTheme.typography.titleMedium, color = White)
            Spacer(Modifier.height(12.dp))
            WeightChart(entries = uiState.weightHistory)
        }

        // Recent entries list
        if (uiState.weightHistory.isNotEmpty()) {
            Spacer(Modifier.height(28.dp))
            Text("Recent entries", style = MaterialTheme.typography.titleMedium, color = White)
            Spacer(Modifier.height(12.dp))
            uiState.weightHistory.reversed().take(10).forEach { entry ->
                WeightLogRow(entry)
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    // Log weight dialog
    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false; weightInput = ""; weightError = null },
            containerColor = Surface,
            title = { Text("Log Weight", color = White) },
            text = {
                Column {
                    PureFitTextField(
                        value = weightInput,
                        onValueChange = { weightInput = it; weightError = null },
                        label = "Weight (kg)",
                        isError = weightError != null || uiState.updateError != null,
                        errorMessage = weightError ?: uiState.updateError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                }
            },
            confirmButton = {
                PureFitButton(
                    text = "Save",
                    isLoading = uiState.isUpdating,
                    enabled = weightInput.isNotEmpty() && !uiState.isUpdating,
                    onClick = {
                        val w = weightInput.toDoubleOrNull()
                        if (w == null || w < 30 || w > 300) {
                            weightError = "Enter a valid weight (30–300)"
                        } else {
                            viewModel.updateWeight(w)
                        }
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false; weightInput = ""; weightError = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun WeightChart(entries: List<WeightEntryDto>) {
    val limeColor = Lime
    val hintColor = TextHint

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Card)
            .padding(16.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val values = entries.map { it.weightKg.toFloat() }
            val minVal = values.min()
            val maxVal = values.max()
            val range = (maxVal - minVal).takeIf { it > 0 } ?: 1f

            val stepX = size.width / (values.size - 1).coerceAtLeast(1)
            val points = values.mapIndexed { i, v ->
                Offset(
                    x = i * stepX,
                    y = size.height - ((v - minVal) / range) * size.height * 0.8f - size.height * 0.1f
                )
            }

            // Grid lines
            repeat(3) { i ->
                val y = size.height * (i + 1) / 4f
                drawLine(hintColor.copy(alpha = 0.2f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }

            // Line path
            val path = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (k in 1 until points.size) {
                    val cp1 = Offset((points[k - 1].x + points[k].x) / 2, points[k - 1].y)
                    val cp2 = Offset((points[k - 1].x + points[k].x) / 2, points[k].y)
                    cubicTo(cp1.x, cp1.y, cp2.x, cp2.y, points[k].x, points[k].y)
                }
            }
            drawPath(path, limeColor, style = Stroke(width = 3f, cap = StrokeCap.Round))

            // Dots
            points.forEach { pt ->
                drawCircle(limeColor, radius = 5f, center = pt)
                drawCircle(Color(0xFF0A0A0A), radius = 3f, center = pt)
            }
        }
    }
}

@Composable
private fun WeightLogRow(entry: WeightEntryDto) {
    val date = try {
        ZonedDateTime.parse(entry.loggedAt)
            .format(DateTimeFormatter.ofPattern("d MMM, HH:mm"))
    } catch (e: Exception) { entry.loggedAt }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Card)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(date, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Text(
            text = "${"%.1f".format(entry.weightKg)} kg",
            style = MaterialTheme.typography.titleSmall,
            color = White,
            fontWeight = FontWeight.Medium
        )
    }
}
