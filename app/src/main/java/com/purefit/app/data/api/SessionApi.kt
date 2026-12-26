package com.purefit.app.data.api

import com.purefit.app.data.api.models.FinishSessionRequest
import com.purefit.app.data.api.models.SaveProgressRequest
import com.purefit.app.data.api.models.SessionHistoryResponse
import com.purefit.app.data.api.models.StartSessionRequest
import com.purefit.app.data.api.models.TrainingSessionDto
import retrofit2.Response
import retrofit2.http.*

interface SessionApi {

    @POST("api/sessions/start")
    suspend fun start(
        @Header("Authorization") bearer: String,
        @Body request: StartSessionRequest
    ): Response<ApiResponse<TrainingSessionDto>>

    @POST("api/sessions/{id}/finish")
    suspend fun finish(
        @Header("Authorization") bearer: String,
        @Path("id") sessionId: String,
        @Body request: FinishSessionRequest = FinishSessionRequest()
    ): Response<ApiResponse<TrainingSessionDto>>

    @POST("api/sessions/{id}/abandon")
    suspend fun abandon(
        @Header("Authorization") bearer: String,
        @Path("id") sessionId: String
    ): Response<ApiResponse<TrainingSessionDto>>

    @GET("api/sessions/{id}")
    suspend fun getById(
        @Header("Authorization") bearer: String,
        @Path("id") sessionId: String
    ): Response<ApiResponse<TrainingSessionDto>>

    @PATCH("api/sessions/{id}/progress")
    suspend fun saveProgress(
        @Header("Authorization") bearer: String,
        @Path("id") sessionId: String,
        @Body request: SaveProgressRequest
    ): Response<ApiResponse<TrainingSessionDto>>

    @GET("api/sessions/active")
    suspend fun getActiveBySet(
        @Header("Authorization") bearer: String,
        @Query("setId") setId: String
    ): Response<ApiResponse<TrainingSessionDto?>>

    @GET("api/sessions")
    suspend fun getHistory(
        @Header("Authorization") bearer: String,
        @Query("page") page: Int = 1,
        @Query("pageSize") pageSize: Int = 20
    ): Response<ApiResponse<SessionHistoryResponse>>
}

data class ApiResponse<T>(val success: Boolean, val data: T?, val message: String?)
