package com.purefit.app.ui.screens.session

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Warning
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.purefit.app.data.api.models.WorkloadStatDto
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.ProfileRepository
import com.purefit.app.data.repository.TrainingSetRepository
import com.purefit.app.ui.components.RecoveryCalculator
import com.purefit.app.ui.theme.Lime
import com.purefit.app.ui.theme.LocalAppColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

// ── Data ─────────────────────────────────────────────────────────────────────

data class MuscleWarning(
    val name: String,
    val nameRu: String,
    val readinessPct: Float,
    val hoursUntilReady: Long?
)

sealed class ReadyCheckState {
    object Loading : ReadyCheckState()
    object Clear : ReadyCheckState()         // No warnings — proceed immediately
    data class HasWarnings(val warnings: List<MuscleWarning>) : ReadyCheckState()
    object NoData : ReadyCheckState()        // No recovery data — proceed immediately
}

// ── ViewModel ─────────────────────────────────────────────────────────────────

class ReadyCheckViewModel(
    private val profileRepo: ProfileRepository,
    private val setRepo: TrainingSetRepository
) : ViewModel() {

    private val _state = MutableStateFlow<ReadyCheckState>(ReadyCheckState.Loading)
    val state: StateFlow<ReadyCheckState> = _state

    fun check(setId: String) {
        viewModelScope.launch {
            _state.value = ReadyCheckState.Loading
            try {
                val trainingSet = setRepo.getSetById(setId)
                val musclePercentages = trainingSet?.musclePercentages

                if (musclePercentages.isNullOrEmpty()) {
                    _state.value = ReadyCheckState.Clear
                    return@launch
                }

                val workloadStats = profileRepo.getWorkloadStats()
                if (workloadStats.isEmpty()) {
                    _state.value = ReadyCheckState.NoData
                    return@launch
                }

                // Max percentage for threshold calculation (≥10% of max = significant)
                val maxPct = musclePercentages.values.maxOrNull() ?: 1f
                val significantMuscles = musclePercentages
                    .filter { (_, pct) -> pct / maxPct >= 0.10f }
                    .keys
                    .map { it.lowercase() }

                // Cross-reference with workload stats
                val warnings = workloadStats
                    .filter { stat ->
                        stat.category == "Muscle" &&
                        significantMuscles.any { it.contains(stat.name.lowercase()) || stat.name.lowercase().contains(it) }
                    }
                    .mapNotNull { stat ->
                        val readiness = RecoveryCalculator.readiness(stat)
                        if (readiness < RecoveryCalculator.Config.PARTIAL_THRESHOLD) {
                            MuscleWarning(
                                name = stat.name,
                                nameRu = MuscleSvgRuName.get(stat.name),
                                readinessPct = readiness,
                                hoursUntilReady = RecoveryCalculator.hoursUntilReady(stat)
                            )
                        } else null
                    }
                    .sortedBy { it.readinessPct }

                _state.value = if (warnings.isEmpty()) ReadyCheckState.Clear
                               else ReadyCheckState.HasWarnings(warnings)
            } catch (_: Exception) {
                _state.value = ReadyCheckState.Clear
            }
        }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val token = TokenDataStore(context)
            return ReadyCheckViewModel(ProfileRepository(token), TrainingSetRepository(token)) as T
        }
    }
}

// Simple muscle name → Russian name mapping (subset)
private object MuscleSvgRuName {
    private val map = mapOf(
        "chest" to "Грудь", "pecs" to "Грудь", "pectorals" to "Грудь",
        "lats" to "Широчайшие", "back" to "Спина", "upperBack" to "Верхняя спина",
        "lowerBack" to "Нижняя спина", "traps" to "Трапеции",
        "deltoids" to "Дельты", "frontDelts" to "Передние дельты",
        "sideDelts" to "Боковые дельты", "rearDelts" to "Задние дельты",
        "biceps" to "Бицепс", "triceps" to "Трицепс", "forearms" to "Предплечья",
        "quads" to "Квадрицепс", "hamstrings" to "Бицепс бедра",
        "glutes" to "Ягодицы", "calves" to "Икры",
        "abs" to "Пресс", "obliques" to "Косые", "core" to "Корпус",
        "hipFlexors" to "Сгибатели бедра", "adductors" to "Приводящие",
        "abductors" to "Отводящие", "neck" to "Шея", "shins" to "Голени",
        "rotatorCuffs" to "Вращательная манжета"
    )
    fun get(name: String): String = map[name] ?: map.entries.firstOrNull {
        name.lowercase().contains(it.key.lowercase()) || it.key.lowercase().contains(name.lowercase())
    }?.value ?: name
}

// ── Screen ────────────────────────────────────────────────────────────────────

@Composable
fun ReadyCheckScreen(
    setId: String,
    onProceed: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val viewModel: ReadyCheckViewModel = viewModel(factory = ReadyCheckViewModel.Factory(context))
    val state by viewModel.state.collectAsState()
    val colors = LocalAppColors.current

    LaunchedEffect(setId) { viewModel.check(setId) }

    // Auto-proceed when no warnings or no data
    LaunchedEffect(state) {
        if (state is ReadyCheckState.Clear || state is ReadyCheckState.NoData) onProceed()
    }

    when (val s = state) {
        is ReadyCheckState.Loading -> Box(
            Modifier.fillMaxSize().background(colors.background),
            contentAlignment = Alignment.Center
        ) { CircularProgressIndicator(color = Lime) }

        is ReadyCheckState.HasWarnings -> ReadyCheckContent(
            warnings = s.warnings,
            onProceed = onProceed,
            onBack = onBack,
            colors = colors
        )

        else -> Box(Modifier.fillMaxSize().background(colors.background))
    }
}

@Composable
private fun ReadyCheckContent(
    warnings: List<MuscleWarning>,
    onProceed: () -> Unit,
    onBack: () -> Unit,
    colors: com.purefit.app.ui.theme.AppColors
) {
    val title = when (warnings.size) {
        1 -> "${warnings[0].nameRu} ещё не отдохнула"
        2 -> "${warnings[0].nameRu} и ${warnings[1].nameRu} ещё не отдохнули"
        else -> "Не все мышцы отдохнули"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .statusBarsPadding()
    ) {
        // Top bar
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, null, tint = colors.onBackground)
            }
            Text(
                "Перед стартом",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.onBackground,
                modifier = Modifier.weight(1f)
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                // Warning header
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFFFF7A3D).copy(alpha = 0.12f))
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Warning, null, tint = Color(0xFFFF7A3D), modifier = Modifier.size(24.dp))
                    Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
                }
            }

            items(warnings) { warning ->
                MuscleWarningRow(warning = warning, colors = colors)
            }

            item {
                Spacer(Modifier.height(8.dp))
                Text(
                    "Оценка по нагрузке. Если что-то болит, ориентируйся на самочувствие.",
                    fontSize = 12.sp,
                    color = colors.textSecondary
                )
            }
        }

        // Bottom buttons
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onProceed,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.surfaceVariant, contentColor = colors.onBackground)
            ) {
                Text("Начать как есть", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun MuscleWarningRow(warning: MuscleWarning, colors: com.purefit.app.ui.theme.AppColors) {
    val barColor = when {
        warning.readinessPct >= RecoveryCalculator.Config.PARTIAL_THRESHOLD -> Lime
        else -> Color(0xFFFF7A3D)
    }

    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.card)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(warning.nameRu, fontWeight = FontWeight.SemiBold, color = colors.onBackground, fontSize = 14.sp)
            LinearProgressIndicator(
                progress = { warning.readinessPct / 100f },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                color = barColor,
                trackColor = colors.surfaceVariant
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text("${warning.readinessPct.toInt()}%", fontWeight = FontWeight.Bold, color = barColor, fontSize = 15.sp)
            if (warning.hoursUntilReady != null) {
                Text(
                    "через ${formatHours(warning.hoursUntilReady)}",
                    fontSize = 11.sp,
                    color = colors.textSecondary
                )
            }
        }
    }
}

private fun formatHours(hours: Long): String = when {
    hours < 1  -> "< 1 ч"
    hours < 24 -> "$hours ч"
    else       -> "${hours / 24} д ${hours % 24} ч"
}
