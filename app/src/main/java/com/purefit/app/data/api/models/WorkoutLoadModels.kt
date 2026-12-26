package com.purefit.app.data.api.models

data class WorkoutLoadDto(
    val status: String,          // "calculating" | "done" | "failed"
    val overall: Int?,
    val muscles: List<MuscleLoadItem> = emptyList(),
    val summary: String?,
    val approximate: Boolean = false,
    val calculatedAt: String?
)

data class MuscleLoadItem(
    val id: String,
    val load: Int
)
