package com.purefit.app.data.repository

import com.purefit.app.data.api.ApiClient
import com.purefit.app.data.api.models.CompleteProfileRequest
import com.purefit.app.data.api.models.GoogleCalendarConnectRequest
import com.purefit.app.data.api.models.GoogleCalendarEventDto
import com.purefit.app.data.api.models.ProfileDto
import com.purefit.app.data.api.models.WorkloadStatDto
import com.purefit.app.data.api.models.mapServerError
import com.purefit.app.data.local.TokenDataStore

sealed class ProfileResult {
    object Success : ProfileResult()
    data class Error(val message: String) : ProfileResult()
}

sealed class HasProfileResult {
    data class Result(val hasProfile: Boolean) : HasProfileResult()
    data class Error(val message: String) : HasProfileResult()
}

sealed class GetProfileResult {
    data class Success(val profile: ProfileDto) : GetProfileResult()
    data class Error(val message: String) : GetProfileResult()
}

class ProfileRepository(private val tokenDataStore: TokenDataStore) {

    suspend fun hasProfile(): HasProfileResult {
        return try {
            val token = tokenDataStore.getAccessToken()
                ?: return HasProfileResult.Error("Not authenticated")
            val response = ApiClient.profileApi.hasProfile("Bearer $token")
            val body = response.body()
            if (response.isSuccessful && body?.success == true) {
                HasProfileResult.Result(body.data == true)
            } else {
                HasProfileResult.Error("Failed to check profile")
            }
        } catch (e: Exception) {
            HasProfileResult.Error("No connection to server")
        }
    }

    suspend fun updateWeight(weightKg: Double): ProfileResult {
        return try {
            val token = tokenDataStore.getAccessToken() ?: return ProfileResult.Error("Not authenticated")
            val response = ApiClient.profileApi.updateWeight(
                bearer = "Bearer $token",
                request = com.purefit.app.data.api.models.UpdateWeightRequest(weightKg)
            )
            val body = response.body()
            if (response.isSuccessful && body?.success == true) ProfileResult.Success
            else ProfileResult.Error(mapServerError(body?.message))
        } catch (e: Exception) {
            ProfileResult.Error("No connection to server")
        }
    }

    suspend fun getWeightHistory(): List<com.purefit.app.data.api.models.WeightEntryDto> {
        return try {
            val token = tokenDataStore.getAccessToken() ?: return emptyList()
            val response = ApiClient.profileApi.getWeightHistory("Bearer $token")
            if (response.isSuccessful) response.body()?.data ?: emptyList()
            else emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun connectGoogleCalendar(serverAuthCode: String): ProfileResult {
        return try {
            val token = tokenDataStore.getAccessToken() ?: return ProfileResult.Error("Not authenticated")
            val response = ApiClient.profileApi.connectCalendar(
                "Bearer $token", GoogleCalendarConnectRequest(serverAuthCode)
            )
            val body = response.body()
            if (response.isSuccessful && body?.success == true) ProfileResult.Success
            else ProfileResult.Error(mapServerError(body?.message))
        } catch (e: Exception) {
            ProfileResult.Error("No connection to server")
        }
    }

    suspend fun disconnectGoogleCalendar(): ProfileResult {
        return try {
            val token = tokenDataStore.getAccessToken() ?: return ProfileResult.Error("Not authenticated")
            val response = ApiClient.profileApi.disconnectCalendar("Bearer $token")
            val body = response.body()
            if (response.isSuccessful && body?.success == true) ProfileResult.Success
            else ProfileResult.Error(mapServerError(body?.message))
        } catch (e: Exception) {
            ProfileResult.Error("No connection to server")
        }
    }

    suspend fun getCalendarStatus(): com.purefit.app.data.api.models.CalendarStatusDto? {
        return try {
            val token = tokenDataStore.getAccessToken() ?: return null
            val response = ApiClient.profileApi.calendarStatus("Bearer $token")
            if (response.isSuccessful) response.body()?.data else null
        } catch (e: Exception) {
            null
        }
    }

    suspend fun toggleCalendar(isActive: Boolean): ProfileResult {
        return try {
            val token = tokenDataStore.getAccessToken() ?: return ProfileResult.Error("Not authenticated")
            val response = ApiClient.profileApi.toggleCalendar("Bearer $token", isActive)
            val body = response.body()
            if (response.isSuccessful && body?.success == true) ProfileResult.Success
            else ProfileResult.Error(mapServerError(body?.message))
        } catch (e: Exception) {
            ProfileResult.Error("No connection to server")
        }
    }

    suspend fun getCalendarEvents(from: String, to: String): List<GoogleCalendarEventDto> {
        return try {
            val token = tokenDataStore.getAccessToken() ?: return emptyList()
            val response = ApiClient.profileApi.getCalendarEvents("Bearer $token", from, to)
            if (response.isSuccessful) response.body()?.data ?: emptyList()
            else emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun getProfile(): GetProfileResult {
        return try {
            val token = tokenDataStore.getAccessToken()
                ?: return GetProfileResult.Error("Not authenticated")
            val response = ApiClient.profileApi.getProfile("Bearer $token")
            val body = response.body()
            if (response.isSuccessful && body?.success == true && body.data != null) {
                GetProfileResult.Success(body.data)
            } else {
                GetProfileResult.Error(mapServerError(body?.message))
            }
        } catch (e: Exception) {
            GetProfileResult.Error("No connection to server")
        }
    }

    suspend fun getWorkloadStats(): List<WorkloadStatDto> {
        return try {
            val token = tokenDataStore.getAccessToken() ?: return emptyList()
            val response = ApiClient.profileApi.getWorkloadStats("Bearer $token")
            if (response.isSuccessful) response.body()?.data ?: emptyList()
            else emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun completeProfile(
        sex: String,
        fitnessLevel: String,
        weightKg: Double,
        heightCm: Int,
        dateOfBirth: String
    ): ProfileResult {
        return try {
            val token = tokenDataStore.getAccessToken()
                ?: return ProfileResult.Error("Not authenticated")

            val response = ApiClient.profileApi.completeProfile(
                bearer = "Bearer $token",
                request = CompleteProfileRequest(
                    sex = sex,
                    fitnessLevel = fitnessLevel,
                    weightKg = weightKg,
                    heightCm = heightCm,
                    dateOfBirth = dateOfBirth
                )
            )
            val body = response.body()
            if (response.isSuccessful && body?.success == true) {
                tokenDataStore.saveHasProfile(true)
                ProfileResult.Success
            } else {
                ProfileResult.Error(mapServerError(body?.message))
            }
        } catch (e: Exception) {
            ProfileResult.Error("No connection to server")
        }
    }
}
