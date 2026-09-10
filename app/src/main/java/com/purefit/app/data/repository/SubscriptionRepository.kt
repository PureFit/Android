package com.purefit.app.data.repository

import com.purefit.app.data.api.ApiClient
import com.purefit.app.data.api.models.CreateCheckoutSessionRequest
import com.purefit.app.data.api.models.SubscriptionConfigDto
import com.purefit.app.data.local.TokenDataStore

class SubscriptionRepository(private val tokenDataStore: TokenDataStore) {

    private suspend fun bearer(): String? =
        tokenDataStore.getAccessToken()?.let { "Bearer $it" }

    suspend fun isProActive(): Boolean {
        return try {
            val token = bearer() ?: return false
            val response = ApiClient.subscriptionApi.getStatus(token)
            if (!response.isSuccessful) return false
            val status = response.body()?.data?.status ?: return false
            val nowUnix = System.currentTimeMillis() / 1000
            when (status) {
                "Active" -> true
                "Trial" -> {
                    val trialEndsAt = response.body()?.data?.trialEndsAt ?: return false
                    trialEndsAt > nowUnix
                }
                else -> false
            }
        } catch (e: Exception) { false }
    }

    suspend fun getConfig(): SubscriptionConfigDto? {
        return try {
            val token = bearer() ?: return null
            val response = ApiClient.subscriptionApi.getConfig(token)
            if (response.isSuccessful) response.body()?.data else null
        } catch (e: Exception) { null }
    }

    suspend fun createCheckoutUrl(priceId: String): String? {
        return try {
            val token = bearer() ?: return null
            val request = CreateCheckoutSessionRequest(
                priceId = priceId,
                successUrl = "https://purefit.app/subscription/success",
                cancelUrl = "https://purefit.app/subscription/cancel"
            )
            val response = ApiClient.subscriptionApi.createCheckout(token, request)
            if (response.isSuccessful) response.body()?.data?.url else null
        } catch (e: Exception) { null }
    }
}
