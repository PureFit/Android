package com.purefit.app.ui.screens.plan

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import com.purefit.app.data.api.models.CreatePlanRequest
import com.purefit.app.data.api.models.GoalMetadataState
import com.purefit.app.data.api.models.PlanSubType
import com.purefit.app.data.api.models.PlanType
import com.purefit.app.data.api.models.emptyMetadataState
import com.purefit.app.data.api.models.subTypes
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.PlanRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

// Шаги опросника
enum class QuestionnaireStep {
    PlanTypeSelection,   // 1 — выбор категории
    SubTypeSelection,    // 2 — выбор подкатегории
    GoalMetadata,        // 3 — специфичные поля для подтипа
    CommonParams,        // 4 — общие параметры тренировок
}

data class CommonParamsState(
    val trainingDays: Set<Int> = setOf(0, 2, 4), // 0=Пн, 1=Вт, 2=Ср, 3=Чт, 4=Пт, 5=Сб, 6=Вс
    val sessionDurationMinutes: Int = 45,
    val location: String = "gym",               // "gym" | "home" | "bodyweight"
    val planDurationWeeks: Int = 8,
    val freeTextWish: String = ""
)

data class QuestionnaireUiState(
    val step: QuestionnaireStep = QuestionnaireStep.PlanTypeSelection,
    val selectedPlanType: PlanType? = null,
    val selectedSubType: PlanSubType? = null,
    val goalMetadata: GoalMetadataState = GoalMetadataState.Empty,
    val commonParams: CommonParamsState = CommonParamsState(),
    val isSubmitting: Boolean = false,
    val error: String? = null,
    val done: Boolean = false  // план создан → перейти на экран ожидания
)

class PlanQuestionnaireViewModel(
    private val planRepository: PlanRepository,
    private val tokenDataStore: com.purefit.app.data.local.TokenDataStore
) : ViewModel() {

    private val _state = MutableStateFlow(QuestionnaireUiState())
    val state: StateFlow<QuestionnaireUiState> = _state

    private val gson = Gson()

    // ─── Навигация по шагам ───────────────────────────────────────────────────

    fun selectPlanType(type: PlanType) {
        val subTypes = type.subTypes()
        // Если только один подтип — пропускаем шаг SubType
        if (subTypes.size == 1) {
            val subType = subTypes.first()
            _state.value = _state.value.copy(
                selectedPlanType = type,
                selectedSubType = subType,
                goalMetadata = subType.emptyMetadataState(),
                step = if (subType.hasGoalMetadataFields()) QuestionnaireStep.GoalMetadata
                       else QuestionnaireStep.CommonParams
            )
        } else {
            _state.value = _state.value.copy(
                selectedPlanType = type,
                selectedSubType = null,
                step = QuestionnaireStep.SubTypeSelection
            )
        }
    }

    fun selectSubType(subType: PlanSubType) {
        _state.value = _state.value.copy(
            selectedSubType = subType,
            goalMetadata = subType.emptyMetadataState(),
            step = if (subType.hasGoalMetadataFields()) QuestionnaireStep.GoalMetadata
                   else QuestionnaireStep.CommonParams
        )
    }

    fun nextFromGoalMetadata() {
        var params = _state.value.commonParams
        val meta = _state.value.goalMetadata
        if (meta is GoalMetadataState.Competitions && meta.competitionDate.isNotBlank()) {
            val weeks = meta.competitionDate.parseCompetitionDateToWeeks()
            if (weeks != null) params = params.copy(planDurationWeeks = weeks.coerceIn(1, 52))
        }
        _state.value = _state.value.copy(step = QuestionnaireStep.CommonParams, commonParams = params)
    }

    fun goBack() {
        _state.value = when (_state.value.step) {
            QuestionnaireStep.SubTypeSelection -> _state.value.copy(step = QuestionnaireStep.PlanTypeSelection)
            QuestionnaireStep.GoalMetadata     -> {
                val type = _state.value.selectedPlanType ?: return
                if (type.subTypes().size == 1) _state.value.copy(step = QuestionnaireStep.PlanTypeSelection)
                else _state.value.copy(step = QuestionnaireStep.SubTypeSelection)
            }
            QuestionnaireStep.CommonParams     -> {
                val subType = _state.value.selectedSubType ?: return
                if (subType.hasGoalMetadataFields()) _state.value.copy(step = QuestionnaireStep.GoalMetadata)
                else {
                    val type = _state.value.selectedPlanType ?: return
                    if (type.subTypes().size == 1) _state.value.copy(step = QuestionnaireStep.PlanTypeSelection)
                    else _state.value.copy(step = QuestionnaireStep.SubTypeSelection)
                }
            }
            QuestionnaireStep.PlanTypeSelection -> _state.value  // нельзя идти назад с первого шага
        }
    }

    // ─── Мутации GoalMetadata ─────────────────────────────────────────────────

    fun updateMetadata(update: (GoalMetadataState) -> GoalMetadataState) {
        _state.value = _state.value.copy(goalMetadata = update(_state.value.goalMetadata))
    }

    // ─── Мутации CommonParams ─────────────────────────────────────────────────

    fun toggleTrainingDay(day: Int) {
        val current = _state.value.commonParams.trainingDays.toMutableSet()
        if (day in current) current.remove(day) else current.add(day)
        _state.value = _state.value.copy(commonParams = _state.value.commonParams.copy(trainingDays = current))
    }

    fun setSessionDuration(minutes: Int) {
        _state.value = _state.value.copy(commonParams = _state.value.commonParams.copy(sessionDurationMinutes = minutes))
    }

    fun setLocation(location: String) {
        _state.value = _state.value.copy(commonParams = _state.value.commonParams.copy(location = location))
    }

    fun setPlanDuration(weeks: Int) {
        _state.value = _state.value.copy(commonParams = _state.value.commonParams.copy(planDurationWeeks = weeks))
    }

    // ─── Отправка ─────────────────────────────────────────────────────────────

    fun submit() {
        val s = _state.value
        val planType = s.selectedPlanType ?: return
        val subType = s.selectedSubType ?: return

        _state.value = s.copy(isSubmitting = true, error = null)

        viewModelScope.launch {
            val equipment = when (s.commonParams.location) {
                "gym"  -> listOf("barbell", "olympic barbell", "ez barbell", "dumbbell", "kettlebell", "cable", "leverage machine", "smith machine", "body weight", "resistance band", "rope")
                "home" -> listOf("dumbbell", "resistance band", "band", "yoga mat", "body weight")
                else   -> listOf("body weight")
            }
            val request = CreatePlanRequest(
                planType = planType.name,
                planSubType = subType.name,
                goalMetadata = gson.toJson(metadataToMap(s.goalMetadata)),
                sessionsPerWeek = s.commonParams.trainingDays.size.coerceAtLeast(1),
                sessionDurationMinutes = s.commonParams.sessionDurationMinutes,
                availableEquipment = equipment,
                planDurationWeeks = s.commonParams.planDurationWeeks,
                freeTextWish = s.commonParams.freeTextWish.takeIf { it.isNotBlank() }
            )

            // Сохраняем запрос для повтора при ошибке
            tokenDataStore.savePlanRequestJson(gson.toJson(request))
            tokenDataStore.savePlanReadyShown(false)

            // Сервер возвращает 202 сразу — не ждём генерации AI
            val accepted = planRepository.createPlan(request)
            _state.value = if (accepted) {
                _state.value.copy(isSubmitting = false, done = true)
            } else {
                _state.value.copy(isSubmitting = false, error = "Не удалось отправить запрос. Попробуй снова.")
            }
        }
    }

    // ─── Сериализация GoalMetadata в Map ──────────────────────────────────────

    private fun metadataToMap(meta: GoalMetadataState): Map<String, Any?> = when (meta) {
        is GoalMetadataState.Competitions -> mapOf(
            "sport" to meta.sport,
            "competitionDate" to meta.competitionDate
        )
        is GoalMetadataState.StrengthGain -> mapOf(
            "targetBodyPart" to meta.targetBodyPart,
            "targetMuscle" to meta.targetMuscle,
            "targetExercise" to meta.targetExercise,
            "currentMaxKg" to meta.currentMaxKg.toFloatOrNull(),
            "targetMaxKg" to meta.targetMaxKg.toFloatOrNull()
        )
        is GoalMetadataState.Endurance -> mapOf(
            "activity" to meta.activity,
            "currentResult" to meta.currentResult,
            "targetResult" to meta.targetResult
        )
        is GoalMetadataState.Custom -> mapOf(
            "goals" to meta.goals,
            "focusMuscles" to meta.focusMuscles,
            "focusExercises" to meta.focusExercises
        )
        is GoalMetadataState.FatLoss -> mapOf(
            "estimatedDailyCalories" to meta.estimatedCalories.toIntOrNull(),
            "targetWeightKg" to meta.targetWeightKg.toFloatOrNull(),
            "targetDate" to meta.targetDate
        )
        is GoalMetadataState.Hypertrophy -> mapOf(
            "estimatedDailyCalories" to meta.estimatedCalories.toIntOrNull(),
            "targetWeightKg" to meta.targetWeightKg.toFloatOrNull(),
            "targetMuscles" to meta.targetMuscles
        )
        is GoalMetadataState.BodyPartFocus -> mapOf(
            "bodyPart" to meta.bodyPart,
            "characteristic" to meta.characteristic
        )
        is GoalMetadataState.PostureAndBack -> mapOf("symptoms" to meta.symptoms)
        is GoalMetadataState.GFP -> mapOf(
            "description" to meta.description
        )
        else -> emptyMap()
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val store = TokenDataStore(context)
            return PlanQuestionnaireViewModel(PlanRepository(store), store) as T
        }
    }
}

private fun PlanSubType.hasGoalMetadataFields(): Boolean = this !in listOf(
    PlanSubType.FullBodyRelief,
    PlanSubType.MobilityFlexibility
)

// Парсит "дд.мм.гггг" → количество недель от сегодня до даты
private fun String.parseCompetitionDateToWeeks(): Int? {
    return try {
        val parts = trim().split(".")
        if (parts.size != 3) return null
        val target = java.util.Calendar.getInstance().apply {
            set(parts[2].toInt(), parts[1].toInt() - 1, parts[0].toInt(), 0, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val diffDays = ((target.timeInMillis - System.currentTimeMillis()) / (1000L * 60 * 60 * 24)).toInt()
        if (diffDays <= 0) null else (diffDays / 7).coerceAtLeast(1)
    } catch (e: Exception) { null }
}
