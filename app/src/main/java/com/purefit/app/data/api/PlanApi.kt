package com.purefit.app.data.api

import com.purefit.app.data.api.models.BaseResponse
import com.purefit.app.data.api.models.CreatePlanRequest
import com.purefit.app.data.api.models.PlanDto
import com.purefit.app.data.api.models.PlanStatusDto
import com.purefit.app.data.api.models.RescheduleTrainingRequest
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

interface PlanApi {

    @GET("api/plan/status")
    suspend fun getPlanStatus(
        @Header("Authorization") bearer: String
    ): Response<BaseResponse<PlanStatusDto>>

    @GET("api/plan/exists")
    suspend fun hasPlan(
        @Header("Authorization") bearer: String
    ): Response<BaseResponse<Boolean>>

    @GET("api/plan")
    suspend fun getPlan(
        @Header("Authorization") bearer: String
    ): Response<BaseResponse<PlanDto>>

    @POST("api/plan/create")
    suspend fun createPlan(
        @Header("Authorization") bearer: String,
        @Body request: CreatePlanRequest
    ): Response<BaseResponse<Boolean>>

    @DELETE("api/plan")
    suspend fun deletePlan(
        @Header("Authorization") bearer: String
    ): Response<BaseResponse<Boolean>>

    @PATCH("api/plan/training/{trainingId}/reschedule")
    suspend fun rescheduleTraining(
        @Header("Authorization") bearer: String,
        @Path("trainingId") trainingId: String,
        @Body request: RescheduleTrainingRequest
    ): Response<BaseResponse<Boolean>>
}
