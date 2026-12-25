package com.purefit.app.data.api

import com.purefit.app.data.api.models.ExerciseRecordDto
import com.purefit.app.data.api.models.ExerciseRecordSummaryDto
import com.purefit.app.data.api.models.SaveExerciseRecordsRequest
import com.purefit.app.data.api.models.TopExerciseRecordDto
import retrofit2.Response
import retrofit2.http.*

interface ExerciseRecordApi {

    @POST("api/me/exercise-records/batch")
    suspend fun saveBatch(
        @Header("Authorization") bearer: String,
        @Body request: SaveExerciseRecordsRequest
    ): Response<ApiResponse<List<ExerciseRecordSummaryDto>>>

    @GET("api/me/exercise-records/{exerciseId}")
    suspend fun getSummary(
        @Header("Authorization") bearer: String,
        @Path("exerciseId") exerciseId: String
    ): Response<ApiResponse<ExerciseRecordSummaryDto>>

    @GET("api/me/exercise-records/top")
    suspend fun getTopRecords(
        @Header("Authorization") bearer: String,
        @Query("n") n: Int = 3
    ): Response<ApiResponse<List<TopExerciseRecordDto>>>

    @GET("api/me/exercise-records/{exerciseId}/history")
    suspend fun getHistory(
        @Header("Authorization") bearer: String,
        @Path("exerciseId") exerciseId: String
    ): Response<ApiResponse<List<ExerciseRecordDto>>>
}
