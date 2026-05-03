package com.purefit.app.data.api

import com.purefit.app.data.api.models.AuthTokenDto
import com.purefit.app.data.api.models.BaseResponse
import com.purefit.app.data.api.models.GoogleAuthRequest
import com.purefit.app.data.api.models.LoginRequest
import com.purefit.app.data.api.models.RefreshRequest
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part

interface AuthApi {

    @Multipart
    @POST("api/auth/register")
    suspend fun register(
        @Part("username") username: RequestBody,
        @Part("email") email: RequestBody,
        @Part("password") password: RequestBody,
        @Part("passwordConfirm") passwordConfirm: RequestBody,
        @Part avatarImg: MultipartBody.Part? = null
    ): Response<BaseResponse<AuthTokenDto>>

    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequest): Response<BaseResponse<AuthTokenDto>>

    @POST("api/auth/refresh")
    suspend fun refresh(@Body request: RefreshRequest): Response<BaseResponse<AuthTokenDto>>

    @POST("api/auth/google")
    suspend fun googleLogin(@Body request: GoogleAuthRequest): Response<BaseResponse<AuthTokenDto>>
}
