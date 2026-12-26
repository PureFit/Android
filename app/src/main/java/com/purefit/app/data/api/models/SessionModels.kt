package com.purefit.app.data.api.models

data class StartSessionRequest(
    val trainingSetId: String,
    val planTrainingId: String? = null
)

data class TrainingSessionDto(
    val id: String,
    val status: String,             // InProgress | Completed | Abandoned
    val start: String,
    val end: String?,
    val durationMinutes: Int?,
    val trainingSetId: String,
    val trainingSetName: String,
    val planTrainingId: String?,
    val lastStepIndex: Int = 0
)

data class SaveProgressRequest(val stepIndex: Int)

/**
 * Optional body for POST api/sessions/{id}/finish.
 * Pass feeling to improve AI recovery accuracy.
 * Values: "легко" | "в самый раз" | "тяжело"
 */
data class FinishSessionRequest(val feeling: String? = null)

data class SessionHistoryResponse(
    val items: List<TrainingSessionDto>,
    val totalCount: Int
)

data class WorkloadStatDto(
    val name: String,
    val category: String,           // "Muscle" | "BodyPart"
    val percent: Float,             // normalized 0–100 within category
    val rawVolume: Float = 0f,
    val sessionCount: Int,
    val lastUpdatedAt: String,
    val recoveryHoursMin: Int = 48, // per-muscle recovery window from DB
    val recoveryHoursMax: Int = 72
)
