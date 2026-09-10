package com.purefit.app.data.api.models

// ─── Enums ────────────────────────────────────────────────────────────────────

enum class PlanType(val label: String) {
    Performance("Спортивная подготовка"),
    Mix("Микс"),
    BodyComposition("Изменение состава тела"),
    AestheticShaping("Эстетическая коррекция"),
    HealthRehab("Здоровье и реабилитация")
}

enum class PlanSubType(val label: String) {
    // Performance
    Competitions("Подготовка к соревнованиям"),
    StrengthGain("Увеличение силовых показателей"),
    Endurance("Выносливость и кардио"),
    // Mix
    Custom("Своя комбинация"),
    // BodyComposition
    FatLoss("Снижение жировой прослойки"),
    Hypertrophy("Набор мышечной массы"),
    // AestheticShaping
    BodyPartFocus("Акцент на часть тела"),
    FullBodyRelief("Рельеф всего тела"),
    // HealthRehab
    PostureAndBack("Осанка и здоровье спины"),
    MobilityFlexibility("Мобильность и гибкость"),
    GFP("Общая физическая подготовка")
}

fun PlanType.subTypes(): List<PlanSubType> = when (this) {
    PlanType.Performance    -> listOf(PlanSubType.Competitions, PlanSubType.StrengthGain, PlanSubType.Endurance)
    PlanType.Mix            -> listOf(PlanSubType.Custom)
    PlanType.BodyComposition -> listOf(PlanSubType.FatLoss, PlanSubType.Hypertrophy)
    PlanType.AestheticShaping -> listOf(PlanSubType.BodyPartFocus, PlanSubType.FullBodyRelief)
    PlanType.HealthRehab    -> listOf(PlanSubType.PostureAndBack, PlanSubType.MobilityFlexibility, PlanSubType.GFP)
}

// Подтипы без специфичных вопросов
fun PlanSubType.hasGoalMetadata(): Boolean = this !in listOf(
    PlanSubType.FullBodyRelief,
    PlanSubType.MobilityFlexibility,
    PlanSubType.Custom  // у Custom тоже есть поля, но они не обязательны
)

// ─── GoalMetadata state (ViewModel-side, не DTO) ───────────────────────────────

sealed class GoalMetadataState {
    data class Competitions(
        var sport: String = "",
        var competitionDate: String = ""
    ) : GoalMetadataState()

    data class StrengthGain(
        var targetBodyPart: String = "",
        var targetMuscle: String = "",
        var targetExercise: String = "",
        var currentMaxKg: String = "",
        var targetMaxKg: String = ""
    ) : GoalMetadataState()

    data class Endurance(
        var activity: String = "Бег",
        var currentResult: String = "",
        var targetResult: String = ""
    ) : GoalMetadataState()

    data class Custom(
        var goals: MutableList<String> = mutableListOf(),
        var focusMuscles: MutableList<String> = mutableListOf(),
        var focusExercises: String = ""
    ) : GoalMetadataState()

    data class FatLoss(
        var estimatedCalories: String = "",
        var targetWeightKg: String = "",
        var targetDate: String = ""
    ) : GoalMetadataState()

    data class Hypertrophy(
        var estimatedCalories: String = "",
        var targetWeightKg: String = "",
        var targetMuscles: MutableList<String> = mutableListOf()
    ) : GoalMetadataState()

    data class BodyPartFocus(
        var bodyPart: String = "",
        var characteristic: String = "Рельеф"  // Рельеф | Масса
    ) : GoalMetadataState()

    data class PostureAndBack(
        var symptoms: String = ""
    ) : GoalMetadataState()

    data class GFP(
        var description: String = ""
    ) : GoalMetadataState()

    object Empty : GoalMetadataState()
}

fun PlanSubType.emptyMetadataState(): GoalMetadataState = when (this) {
    PlanSubType.Competitions      -> GoalMetadataState.Competitions()
    PlanSubType.StrengthGain      -> GoalMetadataState.StrengthGain()
    PlanSubType.Endurance         -> GoalMetadataState.Endurance()
    PlanSubType.Custom            -> GoalMetadataState.Custom()
    PlanSubType.FatLoss           -> GoalMetadataState.FatLoss()
    PlanSubType.Hypertrophy       -> GoalMetadataState.Hypertrophy()
    PlanSubType.BodyPartFocus     -> GoalMetadataState.BodyPartFocus()
    PlanSubType.FullBodyRelief    -> GoalMetadataState.Empty
    PlanSubType.PostureAndBack    -> GoalMetadataState.PostureAndBack()
    PlanSubType.MobilityFlexibility -> GoalMetadataState.Empty
    PlanSubType.GFP               -> GoalMetadataState.GFP()
}

// ─── API Request ──────────────────────────────────────────────────────────────

data class CreatePlanRequest(
    val planType: String,
    val planSubType: String,
    val goalMetadata: String,       // JSON строка
    val sessionsPerWeek: Int,
    val sessionDurationMinutes: Int,
    val availableEquipment: List<String>,
    val planDurationWeeks: Int,
    val freeTextWish: String?
)

// ─── API Response DTOs ────────────────────────────────────────────────────────

data class PlanDto(
    val id: String,
    val status: String,             // Generating | Active | Failed | Completed
    val name: String?,
    val description: String?,
    val weeksDuration: Int,
    val planType: String,
    val planSubType: String,
    val weeks: List<WeekPlanDto> = emptyList()
)

data class WeekPlanDto(
    val id: String,
    val weekNumber: Int,
    val description: String,
    val startDate: String,
    val endDate: String,
    val weekStatus: String,         // Active | Past | Future
    val planTrainings: List<PlanTrainingDto> = emptyList()
)

// ─── Общие опции для UI ───────────────────────────────────────────────────────

// English values matching exercise catalog equipment names exactly
val equipmentOptions = listOf(
    "barbell", "olympic barbell", "ez barbell", "dumbbell", "kettlebell",
    "cable", "leverage machine", "smith machine", "body weight",
    "resistance band", "band", "stationary bike", "rowing machine",
    "rope", "medicine ball", "stability ball", "suspension", "yoga mat"
)

val muscleOptions = listOf(
    "Грудь", "Спина", "Плечи", "Бицепс", "Трицепс",
    "Пресс/Кор", "Ноги", "Ягодицы", "Предплечья"
)

val bodyPartOptions = listOf(
    "Грудь", "Спина", "Плечи", "Руки", "Пресс", "Ноги", "Ягодицы"
)

val enduranceActivities = listOf("Бег", "Велосипед", "Плавание", "Лыжи", "Гребля")

val predefinedSports = listOf(
    "Бег", "Плавание", "Велоспорт", "Триатлон", "Лыжи",
    "Футбол", "Баскетбол", "Волейбол", "Теннис",
    "Борьба", "Бокс", "ММА", "Дзюдо",
    "Пауэрлифтинг", "Тяжёлая атлетика", "Кроссфит"
)

val planDurationOptions = listOf(4, 6, 8, 10, 12)

data class RescheduleTrainingRequest(
    val newStartDate: String  // ISO-8601 UTC, e.g. "2026-05-15T09:00:00Z"
)

data class PlanTrainingSetRef(
    val id: String,
    val name: String
)

data class PlanTrainingDto(
    val id: String,
    val trainingNumber: Int,
    val description: String,
    val startPlannedDate: String,
    val endPlannedDate: String = "",
    val trainingSet: PlanTrainingSetRef?,
    val isCompleted: Boolean = false,
    val completedSessionId: String? = null
)
