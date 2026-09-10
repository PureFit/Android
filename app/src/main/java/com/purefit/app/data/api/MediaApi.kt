package com.purefit.app.data.api

import com.purefit.app.data.api.models.BaseResponse
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part

interface MediaApi {

    @Multipart
    @POST("api/media/upload")
    suspend fun uploadImage(
        @Header("Authorization") bearer: String,
        @Part image: MultipartBody.Part
    ): Response<BaseResponse<String>>
}
