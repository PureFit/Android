package com.purefit.app.data.api

import com.purefit.app.data.api.models.BaseResponse
import com.purefit.app.data.api.models.CalendarStatusDto
import com.purefit.app.data.api.models.CompleteProfileRequest
import com.purefit.app.data.api.models.GoogleCalendarConnectRequest
import com.purefit.app.data.api.models.GoogleCalendarEventDto
import com.purefit.app.data.api.models.ProfileDto
import com.purefit.app.data.api.models.UpdateWeightRequest
import com.purefit.app.data.api.models.WeightEntryDto
import com.purefit.app.data.api.models.WorkloadStatDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Query

interface ProfileApi {

    @GET("api/profile/has-profile")
    suspend fun hasProfile(
        @Header("Authorization") bearer: String
    ): Response<BaseResponse<Boolean>>

    @POST("api/profile/complete")
    suspend fun completeProfile(
        @Header("Authorization") bearer: String,
        @Body request: CompleteProfileRequest
    ): Response<BaseResponse<Boolean>>

    @POST("api/profile/weight")
    suspend fun updateWeight(
        @Header("Authorization") bearer: String,
        @Body request: UpdateWeightRequest
    ): Response<BaseResponse<Boolean>>

    @GET("api/profile/weight-history")
    suspend fun getWeightHistory(
        @Header("Authorization") bearer: String,
        @Query("limit") limit: Int = 30
    ): Response<BaseResponse<List<WeightEntryDto>>>

    @GET("api/profile")
    suspend fun getProfile(
        @Header("Authorization") bearer: String
    ): Response<BaseResponse<ProfileDto>>

    @POST("api/profile/calendar/connect")
    suspend fun connectCalendar(
        @Header("Authorization") bearer: String,
        @Body request: GoogleCalendarConnectRequest
    ): Response<BaseResponse<Boolean>>

    @DELETE("api/profile/calendar/disconnect")
    suspend fun disconnectCalendar(
        @Header("Authorization") bearer: String
    ): Response<BaseResponse<Boolean>>

    @GET("api/profile/calendar/status")
    suspend fun calendarStatus(
        @Header("Authorization") bearer: String
    ): Response<BaseResponse<CalendarStatusDto>>

    @PUT("api/profile/calendar/toggle")
    suspend fun toggleCalendar(
        @Header("Authorization") bearer: String,
        @Query("isActive") isActive: Boolean
    ): Response<BaseResponse<Boolean>>

    @GET("api/profile/workload-stats")
    suspend fun getWorkloadStats(
        @Header("Authorization") bearer: String
    ): Response<BaseResponse<List<WorkloadStatDto>>>

    @GET("api/profile/calendar/events")
    suspend fun getCalendarEvents(
        @Header("Authorization") bearer: String,
        @Query("from") from: String,
        @Query("to") to: String
    ): Response<BaseResponse<List<GoogleCalendarEventDto>>>
}
