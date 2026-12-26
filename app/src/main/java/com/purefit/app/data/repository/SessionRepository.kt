package com.purefit.app.data.repository

import com.purefit.app.data.api.ApiClient
import com.purefit.app.data.api.models.FinishSessionRequest
import com.purefit.app.data.api.models.SaveProgressRequest
import com.purefit.app.data.api.models.StartSessionRequest
import com.purefit.app.data.api.models.TrainingSessionDto
import com.purefit.app.data.local.TokenDataStore

class SessionRepository(private val tokenDataStore: TokenDataStore) {

    private suspend fun bearer(): String? =
        tokenDataStore.getAccessToken()?.let { "Bearer $it" }

    suspend fun startSession(trainingSetId: String, planTrainingId: String?): TrainingSessionDto? {
        return try {
            val token = bearer() ?: return null
            val response = ApiClient.sessionApi.start(token, StartSessionRequest(trainingSetId, planTrainingId))
            if (response.isSuccessful) response.body()?.data else null
        } catch (e: Exception) { null }
    }

    suspend fun finishSession(sessionId: String, feeling: String? = null): TrainingSessionDto? {
        return try {
            val token = bearer() ?: return null
            val response = ApiClient.sessionApi.finish(token, sessionId, FinishSessionRequest(feeling))
            if (response.isSuccessful) response.body()?.data else null
        } catch (e: Exception) { null }
    }

    suspend fun getSessionById(sessionId: String): TrainingSessionDto? {
        return try {
            val token = bearer() ?: return null
            val response = ApiClient.sessionApi.getById(token, sessionId)
            if (response.isSuccessful) response.body()?.data else null
        } catch (e: Exception) { null }
    }

    suspend fun abandonSession(sessionId: String): Boolean {
        return try {
            val token = bearer() ?: return false
            ApiClient.sessionApi.abandon(token, sessionId).isSuccessful
        } catch (e: Exception) { false }
    }

    suspend fun saveProgress(sessionId: String, stepIndex: Int): Boolean {
        return try {
            val token = bearer() ?: return false
            ApiClient.sessionApi.saveProgress(token, sessionId, SaveProgressRequest(stepIndex)).isSuccessful
        } catch (e: Exception) { false }
    }

    suspend fun getActiveBySet(setId: String): TrainingSessionDto? {
        return try {
            val token = bearer() ?: return null
            val response = ApiClient.sessionApi.getActiveBySet(token, setId)
            if (response.isSuccessful) response.body()?.data else null
        } catch (e: Exception) { null }
    }

    suspend fun getHistory(page: Int = 1, pageSize: Int = 20): com.purefit.app.data.api.models.SessionHistoryResponse? {
        return try {
            val token = bearer() ?: return null
            val response = ApiClient.sessionApi.getHistory(token, page, pageSize)
            if (response.isSuccessful) response.body()?.data else null
        } catch (e: Exception) { null }
    }
}
