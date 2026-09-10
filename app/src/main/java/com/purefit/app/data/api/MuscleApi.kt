package com.purefit.app.data.api

import com.purefit.app.data.api.models.MuscleSvgPercentageRequest
import com.purefit.app.data.api.models.MuscleSvgTargetRequest
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

interface MuscleApi {

    @POST("api/muscles/svg/target")
    suspend fun getTargetSvg(
        @Header("Authorization") bearer: String,
        @Body request: MuscleSvgTargetRequest
    ): Response<ResponseBody>

    @POST("api/muscles/svg/percentage")
    suspend fun getPercentageSvg(
        @Header("Authorization") bearer: String,
        @Body request: MuscleSvgPercentageRequest
    ): Response<ResponseBody>
}
