package com.purefit.app.data.repository

import com.purefit.app.data.api.ApiClient
import com.purefit.app.data.api.models.BodyPartItemDto
import com.purefit.app.data.api.models.EquipmentItemDto
import com.purefit.app.data.api.models.ExerciseDetailsDto
import com.purefit.app.data.api.models.ExerciseDto
import com.purefit.app.data.api.models.ExercisePagedResult
import com.purefit.app.data.api.models.MuscleDto
import com.purefit.app.data.api.models.MusclePercentageItem
import com.purefit.app.data.api.models.MuscleSvgPercentageRequest
import com.purefit.app.data.api.models.MuscleSvgTargetRequest
import com.purefit.app.data.local.TokenDataStore

class ExerciseRepository(private val tokenDataStore: TokenDataStore) {

    private suspend fun bearer(): String? =
        tokenDataStore.getAccessToken()?.let { "Bearer $it" }

    suspend fun getExercises(
        keywords: String? = null,
        bodyPart: String? = null,
        muscle: String? = null,
        equipment: String? = null,
        category: String? = null,
        page: Int = 1,
        pageSize: Int = 20
    ): ExercisePagedResult? {
        return try {
            val token = bearer() ?: return null
            val response = ApiClient.exerciseApi.getExercises(
                bearer = token,
                keywords = keywords,
                bodyPart = bodyPart,
                muscle = muscle,
                equipment = equipment,
                category = category,
                page = page,
                pageSize = pageSize
            )
            if (response.isSuccessful) response.body()?.data else null
        } catch (e: Exception) { null }
    }

    suspend fun getEquipments(): List<EquipmentItemDto> {
        return try {
            val token = bearer() ?: return emptyList()
            val response = ApiClient.exerciseApi.getEquipments(token)
            if (response.isSuccessful) response.body()?.data ?: emptyList() else emptyList()
        } catch (e: Exception) { emptyList() }
    }

    suspend fun getExerciseById(id: String): ExerciseDetailsDto? {
        return try {
            val token = bearer() ?: return null
            val response = ApiClient.exerciseApi.getExerciseById(token, id)
            if (response.isSuccessful) response.body()?.data else null
        } catch (e: Exception) { null }
    }

    suspend fun getBodyParts(): List<BodyPartItemDto> {
        return try {
            val token = bearer() ?: return emptyList()
            val response = ApiClient.exerciseApi.getBodyParts(token)
            if (response.isSuccessful) response.body()?.data ?: emptyList() else emptyList()
        } catch (e: Exception) { emptyList() }
    }

    suspend fun getMuscles(): List<MuscleDto> {
        return try {
            val token = bearer() ?: return emptyList()
            val response = ApiClient.exerciseApi.getMuscles(token)
            if (response.isSuccessful) response.body()?.data ?: emptyList() else emptyList()
        } catch (e: Exception) { emptyList() }
    }

    suspend fun getMuscleSvg(
        targetMuscles: List<String>,
        synergistMuscles: List<String>,
        isMale: Boolean = true
    ): String? {
        return try {
            val token = bearer() ?: return null
            val response = ApiClient.muscleApi.getTargetSvg(
                bearer = token,
                request = MuscleSvgTargetRequest(
                    isMale = isMale,
                    targetMuscles = targetMuscles,
                    synergistMuscles = synergistMuscles
                )
            )
            if (response.isSuccessful) response.body()?.string() else null
        } catch (e: Exception) { null }
    }

    suspend fun getMuscleSvgByPercentages(
        percentages: Map<String, Float>,
        isMale: Boolean = true
    ): String? {
        return try {
            val token = bearer() ?: return null
            val response = ApiClient.muscleApi.getPercentageSvg(
                bearer = token,
                request = MuscleSvgPercentageRequest(
                    isMale = isMale,
                    muscles = percentages.map { (name, pct) -> MusclePercentageItem(name, pct) }
                )
            )
            if (response.isSuccessful) response.body()?.string() else null
        } catch (e: Exception) { null }
    }

    suspend fun getRelatedExercises(bodyPart: String?, excludeId: String): List<ExerciseDto> {
        return try {
            val result = getExercises(bodyPart = bodyPart, pageSize = 10)
            result?.items?.filter { it.id != excludeId }?.take(6) ?: emptyList()
        } catch (e: Exception) { emptyList() }
    }
}
