package com.purefit.app.data.repository

import com.purefit.app.data.api.ApiClient
import com.purefit.app.data.api.models.AchievementDto
import com.purefit.app.data.local.TokenDataStore

class AchievementRepository(private val tokenDataStore: TokenDataStore) {

    suspend fun getMyAchievements(): List<AchievementDto> {
        return try {
            val token = tokenDataStore.getAccessToken() ?: return emptyList()
            val response = ApiClient.achievementApi.getMyAchievements("Bearer $token")
            if (response.isSuccessful) response.body()?.data ?: emptyList()
            else emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }
}
