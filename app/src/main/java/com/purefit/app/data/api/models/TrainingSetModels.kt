package com.purefit.app.data.api.models

data class TrainingSetDto(
    val id: String,
    val name: String,
    val description: String?,
    val imageUrl: String?,
    val createdAt: String,
    val setAccessType: String,
    val trainingType: String?,
    val bodyPartFocus: String?,
    val createdByUserId: String?,
    val createdByUsername: String? = null,
    val createdByAvatarUrl: String? = null,
    val musclePercentages: Map<String, Float>?,
    val bodyPartPercentages: Map<String, Float>?,
    val totalSessionsCount: Int = 0,
    val uniqueUsersCount: Int = 0,
    val likesCount: Int = 0,
    val dislikesCount: Int = 0,
    val userVote: String? = null,
    val setBlocks: List<SetBlockDto>
)

data class SetPickerDto(
    val id: String,
    val name: String,
    val imageUrl: String? = null,
    val exerciseCount: Int = 0,
    val estimatedDurationMinutes: Int = 0,
    val setBlocks: List<BlockPickerDto>
)

data class BlockPickerDto(
    val id: String,
    val name: String?,
    val order: Int,
    val exercisesCount: Int = 0
)

data class SetBlockDto(
    val id: String,
    val name: String?,
    val order: Int,
    val setsCount: Int,
    val restBetweenSetsSeconds: Int,
    val restAfterBlockSeconds: Int,
    val exerciseEntries: List<ExerciseEntryDto>
)

data class ExerciseEntryDto(
    val id: String,
    val exerciseId: String,
    val exerciseName: String?,
    val exerciseImageUrl: String? = null,
    val exerciseTypeId: String,
    val order: Int,
    val reps: Int?,
    val durationSeconds: Int?,
    val distanceMeters: Float?,
    val weightKg: Float?,
    val speedKmh: Float?,
    val intensity: Int? = null,
    val restAfterCurrentEntrySeconds: Int,
    val intervals: List<ExerciseIntervalDto> = emptyList()
)

data class ExerciseIntervalDto(
    val id: String,
    val order: Int,
    val reps: Int?,
    val durationSeconds: Int?,
    val distanceMeters: Float?,
    val weightKg: Float?,
    val speedKmh: Float?
)

data class TrainingSetPagedResult(
    val items: List<TrainingSetDto>,
    val totalCount: Int,
    val page: Int,
    val pageSize: Int
)

data class VoteSetRequest(val isLike: Boolean)

data class CreateSetRequest(
    val name: String,
    val description: String?,
    val imageUrl: String?,
    val setAccessType: String,
    val trainingType: String?,
    val bodyPartFocus: String?
)

data class UpdateTrainingSetRequest(
    val name: String? = null,
    val description: String? = null,
    val imageUrl: String? = null,
    val setAccessType: String? = null,
    val trainingType: String? = null,
    val bodyPartFocus: String? = null
)

data class AddBlockRequest(
    val name: String? = null,
    val setsCount: Int,
    val restBetweenSetsSeconds: Int,
    val restAfterBlockSeconds: Int
)

data class UpdateBlockRequest(
    val name: String? = null,
    val setsCount: Int? = null,
    val restBetweenSetsSeconds: Int? = null,
    val restAfterBlockSeconds: Int? = null,
    val order: Int? = null
)

data class IntervalRequest(
    val reps: Int? = null,
    val durationSeconds: Int? = null,
    val distanceMeters: Float? = null,
    val weightKg: Float? = null,
    val speedKmh: Float? = null
)

data class UpdateEntryRequest(
    val reps: Int? = null,
    val durationSeconds: Int? = null,
    val distanceMeters: Float? = null,
    val weightKg: Float? = null,
    val speedKmh: Float? = null,
    val intensity: Int? = null,
    val restAfterCurrentEntrySeconds: Int? = null,
    val order: Int? = null,
    val intervals: List<IntervalRequest>? = null
)

data class AddExerciseEntryRequest(
    val exerciseId: String,
    val exerciseTypeId: String,
    val reps: Int?,
    val durationSeconds: Int?,
    val distanceMeters: Float?,
    val weightKg: Float?,
    val speedKmh: Float?,
    val intensity: Int? = null,
    val restAfterCurrentEntrySeconds: Int,
    val intervals: List<IntervalRequest> = emptyList()
)
