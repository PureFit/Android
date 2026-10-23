package com.purefit.app.data.api.models

data class ExerciseTypeDto(
    val id: String,
    val name: String,
    val measureCategory: String,
    val coefficient: Float,
    val referenceSpeedKmh: Float?,
    val averageRepsPerMinute: Int?
)

data class MuscleDto(
    val id: String,
    val name: String,
    val nameRu: String? = null,
    val imageUrl: String
)

data class ExerciseDto(
    val id: String,
    val name: String,
    val nameRu: String? = null,
    val gifUrl: String?,
    val imageUrl: String? = null,
    val category: String,
    val allowsWeight: Boolean,
    val bodyParts: List<String>,
    val bodyPartsRu: List<String> = emptyList(),
    val primaryMuscles: List<String>,
    val primaryMusclesRu: List<String> = emptyList(),
    val equipments: List<String>,
    val equipmentsRu: List<String> = emptyList(),
    val exerciseTypes: List<ExerciseTypeDto>
)

data class ExerciseDetailsDto(
    val id: String,
    val name: String,
    val nameRu: String? = null,
    val gifUrl: String?,
    val imageUrl: String? = null,
    val overview: String,
    val category: String,
    val allowsWeight: Boolean,
    val baseWeightBodyRatio: Float?,
    val bodyParts: List<String>,
    val bodyPartsRu: List<String> = emptyList(),
    val primaryMuscles: List<String>,
    val primaryMusclesRu: List<String> = emptyList(),
    val secondaryMuscles: List<String>,
    val secondaryMusclesRu: List<String> = emptyList(),
    val equipments: List<String>,
    val equipmentsRu: List<String> = emptyList(),
    val exerciseTypes: List<ExerciseTypeDto>,
    val instructions: List<String>,
    val tips: List<String>,
    val variations: List<String>,
    val keywords: List<String>,
    val relatedExercises: List<ExerciseDto> = emptyList()
)

data class ExercisePagedResult(
    val items: List<ExerciseDto>,
    val totalCount: Int,
    val page: Int,
    val pageSize: Int
)

data class BodyPartItemDto(
    val id: String,
    val name: String,
    val nameRu: String? = null,
    val imageUrl: String,
    val muscles: List<MuscleDto>
)

data class EquipmentItemDto(
    val id: String,
    val name: String,
    val nameRu: String? = null,
    val imageUrl: String
)

data class MuscleSvgTargetRequest(
    val isMale: Boolean = true,
    val targetMuscles: List<String>,
    val synergistMuscles: List<String>
)

data class MuscleSvgPercentageRequest(
    val isMale: Boolean = true,
    val muscles: List<MusclePercentageItem>
)

data class MusclePercentageItem(
    val muscleName: String,
    val percentage: Float
)
