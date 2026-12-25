package com.purefit.app.data.api.models

// ─── Enums ────────────────────────────────────────────────────────────────────

enum class PlanType(val label: String, val description: String) {
    Performance("Спорт и соревнования", "Стать сильнее и быстрее в своём виде спорта, подойти к старту на пике."),
    Mix("Всего понемногу", "Немного всего: сила, кардио и подвижность — без фанатизма."),
    BodyComposition("Форма тела", "Снизить жир и подтянуть тело без лишних заморочек."),
    AestheticShaping("Красивый рельеф", "Выделить мышцы, добавить рельеф и улучшить пропорции."),
    HealthRehab("Здоровье и восстановление", "Укрепить здоровье, убрать дискомфорт, стать подвижнее.")
}

enum class PlanSubType(val label: String, val description: String = "") {
    // Performance
    Competitions("Подготовка к старту", "План подводит к дате: сначала база, потом сила и пик, за неделю до старта нагрузка снижается."),
    StrengthGain("Рост силовых", "Линейная прогрессия нагрузок: каждую неделю становишься сильнее."),
    Endurance("Выносливость", "Акцент на кардио и функциональные тренировки."),
    // Mix
    Custom("Своя комбинация", "Сам выбираешь мышцы, упражнения и приоритеты."),
    // BodyComposition
    FatLoss("Снижение жира", "Дефицит через нагрузку: жиросжигающие протоколы и кардио."),
    Hypertrophy("Набор массы", "Объём и прогрессия: растишь мышцы грамотно и равномерно."),
    // AestheticShaping
    BodyPartFocus("Акцент на зону", "Акцент на нужную зону — остальное для поддержки."),
    FullBodyRelief("Рельеф всего тела", "Интервальные и метаболические нагрузки на весь корпус."),
    // HealthRehab
    PostureAndBack("Осанка и спина", "Коррекция осанки, снятие напряжения, укрепление кора."),
    MobilityFlexibility("Мобильность", "Суставная гимнастика, растяжка и функциональная подвижность."),
    GFP("Общая физподготовка", "Универсальная подготовка: сила, кардио, ловкость, координация.")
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
    val alias: String? = null,
    val startDate: String,
    val endDate: String,
    val weekStatus: String,         // Active | Past | Future
    val loadPercent: Int = 50,
    val planTrainings: List<PlanTrainingDto> = emptyList()
)

data class PlanStatusDto(
    val status: String,             // None | Generating | SkeletonReady | Active | Failed | Completed
    val planType: String = "",
    val planSubType: String = "",
    val sessionsPerWeek: Int = 0,
    val sessionDurationMinutes: Int = 0,
    val planDurationWeeks: Int = 0,
    val goalMetadata: String? = null,
    val skeletonWeeks: List<PlanWeekSkeletonDto>? = null
)

data class PlanWeekSkeletonDto(
    val weekNumber: Int,
    val alias: String? = null,
    val description: String,
    val loadPercent: Int,
    val startDate: String,
    val endDate: String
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
    val name: String,
    val imageUrl: String? = null,
    val exerciseCount: Int = 0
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
