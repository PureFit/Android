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
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.RecoveryRepository
import com.purefit.app.data.repository.TrainingSetRepository
import com.purefit.app.ui.components.RecoveryDecay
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

/**
 * Task-05: uses GET /api/recovery/current + WorkoutLoad to decide warnings.
 * Rule: warn if fatigue > 40 AND the workout's planned load on that muscle >= 40.
 */
class ReadyCheckViewModel(
    private val recoveryRepo: RecoveryRepository,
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

                val recoveryStates = recoveryRepo.getCurrent()
                if (recoveryStates.isEmpty()) {
                    _state.value = ReadyCheckState.NoData
                    return@launch
                }

                // Build a map: muscleId (lowercase) → plannedLoad (from musclePercentages)
                val plannedLoadByMuscle: Map<String, Float> = musclePercentages
                    .mapKeys { it.key.lowercase() }

                // Warn if: fatigue > 40 AND plannedLoad >= 40
                val warnings = recoveryStates.mapNotNull { dto ->
                    val fatigueNow = RecoveryDecay.fatigueNow(dto)
                    val plannedLoad = plannedLoadByMuscle[dto.muscleId.lowercase()] ?: 0f

                    if (fatigueNow > 40f && plannedLoad >= 40f) {
                        val readiness = 100f - fatigueNow
                        val hoursRem = RecoveryDecay.hoursRemaining(dto)
                        MuscleWarning(
                            name = dto.muscleId,
                            nameRu = MuscleSvgDisplayName.get(dto.muscleId),
                            readinessPct = readiness,
                            hoursUntilReady = if (hoursRem > 0f) hoursRem.toLong() else null
                        )
                    } else null
                }.sortedBy { it.readinessPct }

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
            return ReadyCheckViewModel(RecoveryRepository(token), TrainingSetRepository(token)) as T
        }
    }
}

// Simple muscle name -> English name mapping (subset)
private object MuscleSvgDisplayName {
    private val map = mapOf(
        "chest" to "Chest", "pecs" to "Chest", "pectorals" to "Chest",
        "lats" to "Lats", "back" to "Back", "upperBack" to "Upper back",
        "lowerBack" to "Lower back", "traps" to "Traps",
        "deltoids" to "Delts", "frontDelts" to "Front delts",
        "sideDelts" to "Side delts", "rearDelts" to "Rear delts",
        "biceps" to "Biceps", "triceps" to "Triceps", "forearms" to "Forearms",
        "quads" to "Quads", "hamstrings" to "Hamstrings",
        "glutes" to "Glutes", "calves" to "Calves",
        "abs" to "Abs", "obliques" to "Obliques", "core" to "Core",
        "hipFlexors" to "Hip flexors", "adductors" to "Adductors",
        "abductors" to "Abductors", "neck" to "Neck", "shins" to "Shins",
        "rotatorCuffs" to "Rotator cuffs"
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
        1 -> "${warnings[0].nameRu} not fully recovered"
        2 -> "${warnings[0].nameRu} and ${warnings[1].nameRu} not recovered"
        else -> "Not all muscles are recovered"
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
                "Before you start",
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
                    "Based on workout load. If something hurts, trust how you feel.",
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
                Text("Start anyway", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun MuscleWarningRow(warning: MuscleWarning, colors: com.purefit.app.ui.theme.AppColors) {
    val barColor = when {
        warning.readinessPct >= RecoveryDecay.PARTIAL_THRESHOLD -> Lime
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
                    "in ${formatHours(warning.hoursUntilReady)}",
                    fontSize = 11.sp,
                    color = colors.textSecondary
                )
            }
        }
    }
}

private fun formatHours(hours: Long): String = when {
    hours < 1  -> "< 1 h"
    hours < 24 -> "$hours h"
    else       -> "${hours / 24} d ${hours % 24} h"
}
