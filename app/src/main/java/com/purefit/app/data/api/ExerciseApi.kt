package com.purefit.app.data.api

import com.purefit.app.data.api.models.BaseResponse
import com.purefit.app.data.api.models.BodyPartItemDto
import com.purefit.app.data.api.models.EquipmentItemDto
import com.purefit.app.data.api.models.ExerciseDetailsDto
import com.purefit.app.data.api.models.ExercisePagedResult
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query

interface ExerciseApi {

    @GET("api/exercises")
    suspend fun getExercises(
        @Header("Authorization") bearer: String,
        @Query("bodyPart") bodyPart: String? = null,
        @Query("muscle") muscle: String? = null,
        @Query("equipment") equipment: String? = null,
        @Query("type") type: String? = null,
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int = 20
    ): Response<BaseResponse<ExercisePagedResult>>

    @GET("api/exercises/{id}")
    suspend fun getExerciseById(
        @Header("Authorization") bearer: String,
        @Path("id") id: String
    ): Response<BaseResponse<ExerciseDetailsDto>>

    @GET("api/exercises/body-parts")
    suspend fun getBodyParts(
        @Header("Authorization") bearer: String
    ): Response<BaseResponse<List<BodyPartItemDto>>>

    @GET("api/exercises/muscles")
    suspend fun getMuscles(
        @Header("Authorization") bearer: String
    ): Response<BaseResponse<List<String>>>

    @GET("api/exercises/equipments")
    suspend fun getEquipments(
        @Header("Authorization") bearer: String
    ): Response<BaseResponse<List<EquipmentItemDto>>>

    @GET("api/exercises/types")
    suspend fun getTypes(
        @Header("Authorization") bearer: String
    ): Response<BaseResponse<List<String>>>
}
