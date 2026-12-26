package com.purefit.app.ui.screens.progress

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import com.purefit.app.ui.theme.AppColors
import com.purefit.app.ui.theme.Error
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.LocalAppColors
import androidx.compose.ui.res.stringResource
import com.purefit.app.R
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

@Composable
fun ProgressScreen(onBack: (() -> Unit)? = null) {
    val colors = LocalAppColors.current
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
            .background(colors.screenBackground)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 56.dp, bottom = 32.dp)
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.offset(x = (-12).dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = colors.onBackground)
            }
            Spacer(Modifier.height(4.dp))
        }
        Text(stringResource(R.string.progress_title), style = MaterialTheme.typography.headlineLarge, color = colors.onBackground)
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.progress_subtitle), style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)

        Spacer(Modifier.height(28.dp))

        val latest = uiState.weightHistory.lastOrNull()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.card)
                    .padding(20.dp)
            ) {
                Column {
                    Text(stringResource(R.string.progress_current_weight), style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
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
                            Text("kg", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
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
                    .background(colors.card)
                    .padding(20.dp)
            ) {
                Column {
                    Text(stringResource(R.string.progress_entries), style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = uiState.weightHistory.size.toString(),
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.onBackground
                    )
                    Text(stringResource(R.string.progress_total_logs), style = MaterialTheme.typography.labelSmall, color = colors.textHint)
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        PureFitButton(
            text = stringResource(R.string.progress_log_button),
            onClick = { showDialog = true }
        )

        if (uiState.weightHistory.size >= 2) {
            Spacer(Modifier.height(28.dp))
            Text(stringResource(R.string.progress_history), style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
            Spacer(Modifier.height(12.dp))
            WeightChart(entries = uiState.weightHistory, colors = colors)
        }

        if (uiState.weightHistory.isNotEmpty()) {
            Spacer(Modifier.height(28.dp))
            Text(stringResource(R.string.progress_recent), style = MaterialTheme.typography.titleMedium, color = colors.onBackground)
            Spacer(Modifier.height(12.dp))
            uiState.weightHistory.reversed().take(10).forEach { entry ->
                WeightLogRow(entry, colors)
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false; weightInput = ""; weightError = null },
            containerColor = colors.surface,
            title = { Text(stringResource(R.string.progress_log_button), color = colors.onBackground) },
            text = {
                Column {
                    PureFitTextField(
                        value = weightInput,
                        onValueChange = { weightInput = it; weightError = null },
                        label = stringResource(R.string.progress_weight_label),
                        isError = weightError != null || uiState.updateError != null,
                        errorMessage = weightError ?: uiState.updateError,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
                }
            },
            confirmButton = {
                PureFitButton(
                    text = stringResource(R.string.common_save),
                    isLoading = uiState.isUpdating,
                    enabled = weightInput.isNotEmpty() && !uiState.isUpdating,
                    onClick = {
                        val w = weightInput.toDoubleOrNull()
                        if (w == null || w < 30 || w > 300) {
                            weightError = context.getString(R.string.progress_invalid_weight)
                        } else {
                            viewModel.updateWeight(w)
                        }
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false; weightInput = ""; weightError = null }) {
                    Text(stringResource(R.string.common_cancel), color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun WeightChart(entries: List<WeightEntryDto>, colors: AppColors) {
    val limeColor = Lime
    val hintColor = colors.textHint

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(colors.card)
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

            repeat(3) { i ->
                val y = size.height * (i + 1) / 4f
                drawLine(hintColor.copy(alpha = 0.2f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }

            val path = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (k in 1 until points.size) {
                    val cp1 = Offset((points[k - 1].x + points[k].x) / 2, points[k - 1].y)
                    val cp2 = Offset((points[k - 1].x + points[k].x) / 2, points[k].y)
                    cubicTo(cp1.x, cp1.y, cp2.x, cp2.y, points[k].x, points[k].y)
                }
            }
            drawPath(path, limeColor, style = Stroke(width = 3f, cap = StrokeCap.Round))

            points.forEach { pt ->
                drawCircle(limeColor, radius = 5f, center = pt)
                drawCircle(colors.background, radius = 3f, center = pt)
            }
        }
    }
}

@Composable
private fun WeightLogRow(entry: WeightEntryDto, colors: AppColors) {
    val date = try {
        ZonedDateTime.parse(entry.loggedAt)
            .format(DateTimeFormatter.ofPattern("d MMM, HH:mm"))
    } catch (e: Exception) { entry.loggedAt }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.card)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(date, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
        Text(
            text = "${"%.1f".format(entry.weightKg)} kg",
            style = MaterialTheme.typography.titleSmall,
            color = colors.onBackground,
            fontWeight = FontWeight.Medium
        )
    }
}
