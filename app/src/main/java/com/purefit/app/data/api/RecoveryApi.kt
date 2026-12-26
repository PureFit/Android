package com.purefit.app.data.api

import com.purefit.app.data.api.models.MuscleRecoveryDto
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header

interface RecoveryApi {

    @GET("api/recovery/current")
    suspend fun getCurrent(
        @Header("Authorization") bearer: String
    ): Response<List<MuscleRecoveryDto>>
}
