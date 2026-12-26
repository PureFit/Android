package com.purefit.app.ui.screens.progress

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.purefit.app.data.api.models.MuscleRecoveryDto
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.ExerciseRepository
import com.purefit.app.data.repository.RecoveryRepository
import com.purefit.app.ui.components.RecoveryDecay
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.Instant

// ── Time switcher offset options ──────────────────────────────────────────────

enum class RecoveryTimeOffset(val label: String, val hours: Float) {
    Now("Сейчас", 0f),
    Plus12h("+12 ч", 12f),
    PlusDay("+сутки", 24f),
    PlusTwoDays("+двое суток", 48f)
}

// ── Per-muscle display item ───────────────────────────────────────────────────

data class MuscleRecoveryItem(
    val muscleId: String,
    val nameRu: String,
    /** Readiness 0–100 at the selected time offset. */
    val readinessPct: Float,
    /** Hours remaining until fully recovered (from now). */
    val hoursRemaining: Float,
    /** True while AI is still calculating (previous fatigue shown). */
    val isCalculating: Boolean,
    /** Original DTO for further calculations. */
    val dto: MuscleRecoveryDto
)

data class RecoveryUiState(
    val isLoading: Boolean = true,
    val items: List<MuscleRecoveryItem> = emptyList(),
    val selectedOffset: RecoveryTimeOffset = RecoveryTimeOffset.Now,
    /** Selected muscleId — highlights on map and in list. */
    val selectedMuscleId: String? = null,
    val hasApproximate: Boolean = false,
    val nowInstant: Instant = Instant.now(),
    /** SVG content for muscle body map. */
    val muscleSvg: String? = null
)

// ── ViewModel ─────────────────────────────────────────────────────────────────

class RecoveryViewModel(
    private val repository: RecoveryRepository,
    private val exerciseRepository: ExerciseRepository
) : ViewModel() {

    private val _state = MutableStateFlow(RecoveryUiState())
    val state: StateFlow<RecoveryUiState> = _state

    init {
        load()
        startMinuteTick()
    }

    fun load() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true)
            val dtos = repository.getCurrent()
            updateItems(dtos)
            // Load body SVG for muscle map
            val percentMap = dtos.associate { it.muscleId to RecoveryDecay.readinessNow(it) }
            val svg = try { exerciseRepository.getMuscleSvgByPercentages(percentMap) } catch (_: Exception) { null }
            _state.value = _state.value.copy(isLoading = false, muscleSvg = svg)
        }
    }

    fun selectOffset(offset: RecoveryTimeOffset) {
        _state.value = _state.value.copy(selectedOffset = offset)
        rebuildDisplayItems()
    }

    fun selectMuscle(muscleId: String?) {
        _state.value = _state.value.copy(selectedMuscleId = muscleId)
    }

    // ── Private ───────────────────────────────────────────────────────────────

    private var _dtos: List<MuscleRecoveryDto> = emptyList()

    private fun updateItems(dtos: List<MuscleRecoveryDto>) {
        _dtos = dtos
        rebuildDisplayItems()
    }

    private fun rebuildDisplayItems() {
        val now = Instant.now()
        val offset = _state.value.selectedOffset
        val hasApprox = _dtos.any { it.aiApproximate }

        val items = _dtos.map { dto ->
            val baseInstant = if (offset == RecoveryTimeOffset.Now) {
                now
            } else {
                val workoutEnd = parseInstant(dto.workoutEndedAt)
                workoutEnd?.plusMillis((offset.hours * 3_600_000L).toLong()) ?: now
            }
            val readiness = if (offset == RecoveryTimeOffset.Now) {
                RecoveryDecay.readinessNow(dto, now)
            } else {
                RecoveryDecay.readinessAt(dto, offset.hours)
            }
            val hoursRemaining = RecoveryDecay.hoursRemaining(dto, now)
            MuscleRecoveryItem(
                muscleId = dto.muscleId,
                nameRu = muscleIdToRu(dto.muscleId),
                readinessPct = readiness,
                hoursRemaining = hoursRemaining,
                isCalculating = dto.status == "calculating",
                dto = dto
            )
        }.sortedByDescending { it.hoursRemaining }

        _state.value = _state.value.copy(
            items = items,
            hasApproximate = hasApprox,
            nowInstant = now
        )
    }

    private fun startMinuteTick() {
        viewModelScope.launch {
            while (true) {
                delay(60_000L)
                rebuildDisplayItems()
            }
        }
    }

    private fun parseInstant(s: String): Instant? = try {
        Instant.parse(s)
    } catch (_: Exception) { null }

    // ── Static helpers ────────────────────────────────────────────────────────

    companion object {
        /** Readable Russian name for each SVG muscle id.
         *  Uses the 15-group naming from MuscleSvgMap. */
        fun muscleIdToRu(id: String): String = when (id) {
            "chest"        -> "Грудь"
            "lats"         -> "Спина"
            "lowerBack"    -> "Поясница"
            "neck"         -> "Поясница"
            "rotatorCuffs" -> "Спина"
            "traps"        -> "Трапеции"
            "frontDelts"   -> "Плечи"
            "sideDelts"    -> "Плечи"
            "rearDelts"    -> "Плечи"
            "biceps"       -> "Бицепс"
            "triceps"      -> "Трицепс"
            "forearms"     -> "Предплечья"
            "abs"          -> "Пресс"
            "obliques"     -> "Косые"
            "glutes"       -> "Ягодицы"
            "quads"        -> "Квадрицепс"
            "hamstrings"   -> "Задняя часть бедра"
            "adductors"    -> "Внутренняя часть бедра"
            "abductors"    -> "Внутренняя часть бедра"
            "calves"       -> "Икры"
            "shins"        -> "Икры"
            else           -> { android.util.Log.w("RecoveryVM", "Unknown muscle id: '$id'"); "Неизвестная мышца" }
        }

        fun factory(context: Context) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val tokenDataStore = TokenDataStore(context)
                return RecoveryViewModel(
                    RecoveryRepository(tokenDataStore),
                    ExerciseRepository(tokenDataStore)
                ) as T
            }
        }
    }
}
