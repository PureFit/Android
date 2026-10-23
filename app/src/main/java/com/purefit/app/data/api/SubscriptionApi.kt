package com.purefit.app.data.api

import com.purefit.app.data.api.models.BaseResponse
import com.purefit.app.data.api.models.CheckoutSessionResponse
import com.purefit.app.data.api.models.CreateCheckoutSessionRequest
import com.purefit.app.data.api.models.SubscriptionStatusDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST

interface SubscriptionApi {

    @GET("api/subscription/status")
    suspend fun getStatus(
        @Header("Authorization") bearer: String
    ): Response<BaseResponse<SubscriptionStatusDto>>

    @POST("api/subscription/checkout")
    suspend fun createCheckout(
        @Header("Authorization") bearer: String,
        @Body request: CreateCheckoutSessionRequest
    ): Response<BaseResponse<CheckoutSessionResponse>>
}
