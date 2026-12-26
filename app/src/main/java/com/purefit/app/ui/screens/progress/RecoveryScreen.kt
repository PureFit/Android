package com.purefit.app.ui.screens.progress

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.purefit.app.ui.components.RecoveryDecay
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.LocalAppColors
import com.purefit.app.ui.theme.MuscleReady
import com.purefit.app.ui.theme.MuscleMedium
import com.purefit.app.ui.theme.MuscleRest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

@Composable
fun RecoveryScreen(
    onBack: () -> Unit,
    vm: RecoveryViewModel = viewModel(factory = RecoveryViewModel.factory(LocalContext.current))
) {
    val state by vm.state.collectAsState()
    val colors = LocalAppColors.current

    LaunchedEffect(Unit) { vm.load() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.screenBackground)
            .statusBarsPadding()
    ) {
        // ── Top bar ──────────────────────────────────────────────────────────
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Назад", tint = colors.onBackground)
            }
            Text(
                text = "Восстановление",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground,
                modifier = Modifier.padding(start = 8.dp)
            )
        }

        if (state.isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Lime)
            }
            return@Column
        }

        // ── Time switcher ─────────────────────────────────────────────────────
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surface),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            RecoveryTimeOffset.values().forEach { offset ->
                val selected = state.selectedOffset == offset
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) Lime else Color.Transparent)
                        .clickable { vm.selectOffset(offset) }
                        .padding(vertical = 8.dp, horizontal = 4.dp)
                ) {
                    Text(
                        text = offset.label,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = if (selected) Color(0xFF12160A) else colors.onBackground.copy(alpha = 0.6f)
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        if (state.items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Нет данных о восстановлении", color = colors.onBackground.copy(alpha = 0.5f))
            }
            return@Column
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(state.items, key = { it.muscleId }) { item ->
                MuscleRecoveryRow(
                    item = item,
                    isSelected = state.selectedMuscleId == item.muscleId,
                    onClick = {
                        vm.selectMuscle(if (state.selectedMuscleId == item.muscleId) null else item.muscleId)
                    }
                )
            }

            item {
                Spacer(Modifier.height(8.dp))
                // Bottom summary
                val readyCount = state.items.count { it.readinessPct >= RecoveryDecay.READY_THRESHOLD }
                val total = state.items.size
                val summaryText = if (readyCount == total)
                    "Все мышцы отдохнули"
                else
                    "Готовы: $readyCount из $total"
                Text(
                    text = summaryText,
                    color = if (readyCount == total) Lime else colors.onBackground.copy(alpha = 0.6f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                )
                // AI disclaimer note
                if (state.hasApproximate || state.items.any { it.isCalculating }) {
                    Text(
                        text = "Оценка. Если что-то болит, ориентируйся на самочувствие",
                        color = colors.onBackground.copy(alpha = 0.4f),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                } else if (state.items.isNotEmpty()) {
                    Text(
                        text = "Оценка. Если что-то болит, ориентируйся на самочувствие",
                        color = colors.onBackground.copy(alpha = 0.4f),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MuscleRecoveryRow(
    item: MuscleRecoveryItem,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalAppColors.current
    val barColor = readinessColor(item.readinessPct)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isSelected) colors.surfaceVariant else colors.surface)
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.nameRu,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onBackground,
                    fontSize = 15.sp
                )
                if (item.isCalculating) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Считаем усталость…",
                        color = colors.onBackground.copy(alpha = 0.4f),
                        fontSize = 12.sp
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            // Progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(colors.onBackground.copy(alpha = 0.1f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth((item.readinessPct / 100f).coerceIn(0f, 1f))
                        .clip(RoundedCornerShape(3.dp))
                        .background(barColor)
                )
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "${item.readinessPct.roundToInt()}%",
                fontWeight = FontWeight.Bold,
                color = barColor,
                fontSize = 15.sp
            )
            if (item.hoursRemaining > 0f) {
                Text(
                    text = formatReadyTime(item.hoursRemaining),
                    color = colors.onBackground.copy(alpha = 0.5f),
                    fontSize = 12.sp
                )
            } else {
                Text(
                    text = "готово",
                    color = MuscleReady,
                    fontSize = 12.sp
                )
            }
        }
    }
}

private fun readinessColor(pct: Float): Color = when {
    pct >= RecoveryDecay.READY_THRESHOLD   -> MuscleReady
    pct >= RecoveryDecay.PARTIAL_THRESHOLD -> MuscleMedium
    else                                   -> MuscleRest
}

/** e.g. 25.5h → "завтра в 14:00" or "через 3 ч" */
private fun formatReadyTime(hoursRemaining: Float): String {
    if (hoursRemaining <= 0f) return "готово"
    val totalMinutes = (hoursRemaining * 60).roundToInt()
    val h = totalMinutes / 60
    val m = totalMinutes % 60
    return when {
        h == 0 -> "через $m мин"
        h < 24 -> "через $h ч"
        else   -> {
            val readyAt = Instant.now().plus(hoursRemaining.toLong(), ChronoUnit.HOURS)
            val fmt = DateTimeFormatter.ofPattern("dd.MM в HH:mm").withZone(ZoneId.systemDefault())
            fmt.format(readyAt)
        }
    }
}
