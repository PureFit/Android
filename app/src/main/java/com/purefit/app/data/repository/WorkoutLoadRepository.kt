package com.purefit.app.data.repository

import com.purefit.app.data.api.ApiClient
import com.purefit.app.data.api.models.WorkoutLoadDto
import com.purefit.app.data.local.TokenDataStore

class WorkoutLoadRepository(private val tokenDataStore: TokenDataStore) {

    private suspend fun bearer(): String? =
        tokenDataStore.getAccessToken()?.let { "Bearer $it" }

    suspend fun getLoad(workoutId: String): WorkoutLoadDto? {
        return try {
            val token = bearer() ?: return null
            val response = ApiClient.workoutLoadApi.getLoad(token, workoutId)
            if (response.isSuccessful) response.body() else null
        } catch (e: Exception) { null }
    }

    suspend fun triggerLoad(workoutId: String): Boolean {
        return try {
            val token = bearer() ?: return false
            val response = ApiClient.workoutLoadApi.triggerLoad(token, workoutId)
            response.isSuccessful
        } catch (e: Exception) { false }
    }
}
