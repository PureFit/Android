package com.purefit.app.data.api.models

data class ExerciseRecordDto(
    val id: String,
    val exerciseId: String,
    val date: String,
    val achievedWeightKg: Float?,
    val achievedReps: Int?,
    val achievedDurationSeconds: Int?,
    val realOneRepMaxKg: Float?,
    val estimatedOneRepMaxKg: Float?
)

data class ExerciseRecordSummaryDto(
    val exerciseId: String,
    val allTimeBest: ExerciseRecordDto?,
    val todayBest: ExerciseRecordDto?,
    val isNewRecord: Boolean
)

data class TopExerciseRecordDto(
    val exerciseId: String,
    val exerciseName: String,
    val exerciseNameRu: String?,
    val bestWeightKg: Float,
    val bestReps: Int?
)

data class SaveExerciseRecordsRequest(
    val records: List<SaveExerciseRecordItem>,
    val trainingSessionId: String?
)

data class SaveExerciseRecordItem(
    val exerciseId: String,
    val weightKg: Float?,
    val reps: Int?,
    val durationSeconds: Int?
)
