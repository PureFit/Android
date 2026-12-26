package com.purefit.app.data.repository

import com.purefit.app.data.api.ApiClient
import com.purefit.app.data.api.models.MuscleRecoveryDto
import com.purefit.app.data.local.TokenDataStore

class RecoveryRepository(private val tokenDataStore: TokenDataStore) {

    private suspend fun bearer(): String? =
        tokenDataStore.getAccessToken()?.let { "Bearer $it" }

    suspend fun getCurrent(): List<MuscleRecoveryDto> {
        return try {
            val token = bearer() ?: return emptyList()
            val response = ApiClient.recoveryApi.getCurrent(token)
            if (response.isSuccessful) response.body() ?: emptyList()
            else emptyList()
        } catch (e: Exception) { emptyList() }
    }
}
