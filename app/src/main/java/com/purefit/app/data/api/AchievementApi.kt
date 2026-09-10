package com.purefit.app.data.api

import com.purefit.app.data.api.models.AchievementDto
import com.purefit.app.data.api.models.BaseResponse
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Header

interface AchievementApi {

    @GET("api/achievements")
    suspend fun getMyAchievements(
        @Header("Authorization") bearer: String
    ): Response<BaseResponse<List<AchievementDto>>>
}
