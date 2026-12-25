package com.purefit.app.data.repository

import com.purefit.app.data.api.ApiClient
import com.purefit.app.data.api.models.ExerciseRecordDto
import com.purefit.app.data.api.models.ExerciseRecordSummaryDto
import com.purefit.app.data.api.models.SaveExerciseRecordsRequest
import com.purefit.app.data.api.models.TopExerciseRecordDto
import com.purefit.app.data.local.TokenDataStore

class ExerciseRecordRepository(private val tokenDataStore: TokenDataStore) {

    private suspend fun bearer(): String? =
        tokenDataStore.getAccessToken()?.let { "Bearer $it" }

    suspend fun saveBatch(request: SaveExerciseRecordsRequest): List<ExerciseRecordSummaryDto>? {
        return try {
            val token = bearer() ?: return null
            val response = ApiClient.exerciseRecordApi.saveBatch(token, request)
            if (response.isSuccessful) response.body()?.data else null
        } catch (e: Exception) { null }
    }

    suspend fun getSummary(exerciseId: String): ExerciseRecordSummaryDto? {
        return try {
            val token = bearer() ?: return null
            val response = ApiClient.exerciseRecordApi.getSummary(token, exerciseId)
            if (response.isSuccessful) response.body()?.data else null
        } catch (e: Exception) { null }
    }

    suspend fun getTopRecords(n: Int = 3): List<TopExerciseRecordDto> {
        return try {
            val token = bearer() ?: return emptyList()
            val response = ApiClient.exerciseRecordApi.getTopRecords(token, n)
            if (response.isSuccessful) response.body()?.data ?: emptyList() else emptyList()
        } catch (e: Exception) { emptyList() }
    }

    suspend fun getHistory(exerciseId: String): List<ExerciseRecordDto> {
        return try {
            val token = bearer() ?: return emptyList()
            val response = ApiClient.exerciseRecordApi.getHistory(token, exerciseId)
            if (response.isSuccessful) response.body()?.data ?: emptyList() else emptyList()
        } catch (e: Exception) { emptyList() }
    }
}
