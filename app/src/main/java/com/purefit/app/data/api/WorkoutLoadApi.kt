package com.purefit.app.data.api

import com.purefit.app.data.api.models.WorkoutLoadDto
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

interface WorkoutLoadApi {

    @GET("api/workout-load/{workoutId}")
    suspend fun getLoad(
        @Header("Authorization") bearer: String,
        @Path("workoutId") workoutId: String
    ): Response<WorkoutLoadDto>

    @POST("api/workout-load/{workoutId}/trigger")
    suspend fun triggerLoad(
        @Header("Authorization") bearer: String,
        @Path("workoutId") workoutId: String
    ): Response<Unit>
}
