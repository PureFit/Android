package com.purefit.app.data.api.models

data class ExerciseDto(
    val id: String,
    val name: String,
    val imageUrl: String,
    val bodyParts: List<String>,
    val targetMuscles: List<String>,
    val equipments: List<String>,
    val exerciseType: String
)

data class ExerciseDetailsDto(
    val id: String,
    val name: String,
    val imageUrl: String,
    val imageUrl480p: String?,
    val imageUrl720p: String?,
    val videoUrl: String?,
    val overview: String,
    val bodyParts: List<String>,
    val targetMuscles: List<String>,
    val secondaryMuscles: List<String>,
    val equipments: List<String>,
    val exerciseType: String,
    val instructions: List<String>,
    val exerciseTips: List<String>,
    val variations: List<String>,
    val keywords: List<String>
)

data class ExercisePagedResult(
    val items: List<ExerciseDto>,
    val hasNextPage: Boolean,
    val nextCursor: String?,
    val total: Int
)

data class BodyPartItemDto(
    val name: String,
    val imageUrl: String
)

data class EquipmentItemDto(
    val name: String,
    val imageUrl: String
)

data class MuscleSvgTargetRequest(
    val isMale: Boolean = true,
    val targetMuscles: List<String>,
    val synergistMuscles: List<String>
)
