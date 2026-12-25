package com.purefit.app.data.repository

import com.purefit.app.data.api.ApiClient
import com.purefit.app.data.api.models.CreatePlanRequest
import com.purefit.app.data.api.models.PlanDto
import com.purefit.app.data.api.models.PlanStatusDto
import com.purefit.app.data.api.models.RescheduleTrainingRequest
import com.purefit.app.data.local.TokenDataStore
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

class PlanRepository(private val tokenDataStore: TokenDataStore) {

    private suspend fun bearer(): String? =
        tokenDataStore.getAccessToken()?.let { "Bearer $it" }

    suspend fun getPlanStatus(): PlanStatusDto? {
        return try {
            val token = bearer() ?: return null
            val response = ApiClient.planApi.getPlanStatus(token)
            if (response.isSuccessful) response.body()?.data else null
        } catch (e: Exception) { null }
    }

    suspend fun hasPlan(): Boolean? {
        return try {
            val token = bearer() ?: return null
            val response = ApiClient.planApi.hasPlan(token)
            if (response.isSuccessful) response.body()?.data else null
        } catch (e: Exception) { null }
    }

    suspend fun getPlan(): PlanDto? {
        return try {
            val token = bearer() ?: return null
            val response = ApiClient.planApi.getPlan(token)
            if (response.isSuccessful) response.body()?.data else null
        } catch (e: Exception) { null }
    }

    suspend fun createPlan(request: CreatePlanRequest): Boolean {
        return try {
            val token = bearer() ?: return false
            ApiClient.planApi.createPlan(token, request).isSuccessful
        } catch (e: Exception) { false }
    }

    suspend fun deletePlan(): Boolean {
        return try {
            val token = bearer() ?: return false
            ApiClient.planApi.deletePlan(token).isSuccessful
        } catch (e: Exception) { false }
    }

    suspend fun rescheduleTraining(trainingId: String, newStartDate: LocalDateTime): Boolean {
        return try {
            val token = bearer() ?: return false
            val iso = newStartDate.atOffset(ZoneOffset.UTC).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
            ApiClient.planApi.rescheduleTraining(token, trainingId, RescheduleTrainingRequest(iso)).isSuccessful
        } catch (e: Exception) { false }
    }
}
