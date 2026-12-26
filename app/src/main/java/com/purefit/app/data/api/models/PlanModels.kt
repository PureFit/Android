package com.purefit.app.data.api.models

// ─── Enums ────────────────────────────────────────────────────────────────────

enum class PlanType(val label: String, val description: String) {
    Performance("Sport & competitions", "Get stronger and faster for your sport, peak at race day."),
    Mix("A bit of everything", "Strength, cardio and mobility without going overboard."),
    BodyComposition("Body composition", "Reduce fat and tone up without the hassle."),
    AestheticShaping("Aesthetic shaping", "Highlight muscles, add definition and improve proportions."),
    HealthRehab("Health & recovery", "Improve health, reduce discomfort, become more mobile.")
}

enum class PlanSubType(val label: String, val description: String = "") {
    // Performance
    Competitions("Competition prep", "Plan builds up to a date: base first, then strength and peak, deload before the event."),
    StrengthGain("Strength gain", "Linear load progression: get stronger every week."),
    Endurance("Endurance", "Focus on cardio and functional training."),
    // Mix
    Custom("Custom mix", "Choose your own muscles, exercises and priorities."),
    // BodyComposition
    FatLoss("Fat loss", "Deficit through load: fat-burning protocols and cardio."),
    Hypertrophy("Hypertrophy", "Volume and progression: build muscle smart and evenly."),
    // AestheticShaping
    BodyPartFocus("Body part focus", "Focus on the target area, the rest is for support."),
    FullBodyRelief("Full body definition", "Interval and metabolic loads for the whole body."),
    // HealthRehab
    PostureAndBack("Posture & back", "Posture correction, tension relief, core strengthening."),
    MobilityFlexibility("Mobility", "Joint exercises, stretching and functional mobility."),
    GFP("General fitness", "Universal prep: strength, cardio, agility, coordination.")
}

fun PlanType.subTypes(): List<PlanSubType> = when (this) {
    PlanType.Performance    -> listOf(PlanSubType.Competitions, PlanSubType.StrengthGain, PlanSubType.Endurance)
    PlanType.Mix            -> listOf(PlanSubType.Custom)
    PlanType.BodyComposition -> listOf(PlanSubType.FatLoss, PlanSubType.Hypertrophy)
    PlanType.AestheticShaping -> listOf(PlanSubType.BodyPartFocus, PlanSubType.FullBodyRelief)
    PlanType.HealthRehab    -> listOf(PlanSubType.PostureAndBack, PlanSubType.MobilityFlexibility, PlanSubType.GFP)
}

// Subtypes without specific questions
fun PlanSubType.hasGoalMetadata(): Boolean = this !in listOf(
    PlanSubType.FullBodyRelief,
    PlanSubType.MobilityFlexibility,
    PlanSubType.Custom  // Custom has fields too, but they are optional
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
        var activity: String = "Running",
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
        var characteristic: String = "Definition"  // Definition | Mass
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
    val goalMetadata: String,       // JSON string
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

// ─── Common UI options ───────────────────────────────────────────────────────

// English values matching exercise catalog equipment names exactly
val equipmentOptions = listOf(
    "barbell", "olympic barbell", "ez barbell", "dumbbell", "kettlebell",
    "cable", "leverage machine", "smith machine", "body weight",
    "resistance band", "band", "stationary bike", "rowing machine",
    "rope", "medicine ball", "stability ball", "suspension", "yoga mat"
)

val muscleOptions = listOf(
    "Chest", "Back", "Shoulders", "Biceps", "Triceps",
    "Abs/Core", "Legs", "Glutes", "Forearms"
)

val bodyPartOptions = listOf(
    "Chest", "Back", "Shoulders", "Arms", "Abs", "Legs", "Glutes"
)

val enduranceActivities = listOf("Running", "Cycling", "Swimming", "Skiing", "Rowing")

val predefinedSports = listOf(
    "Running", "Swimming", "Cycling", "Triathlon", "Skiing",
    "Football", "Basketball", "Volleyball", "Tennis",
    "Wrestling", "Boxing", "MMA", "Judo",
    "Powerlifting", "Weightlifting", "CrossFit"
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
