package com.purefit.app.data.api

import com.purefit.app.data.api.models.AiChatRequest
import com.purefit.app.data.api.models.AiChatResponse
import com.purefit.app.data.api.models.BaseResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.Header
import retrofit2.http.POST

interface AiChatApi {
    @POST("api/ai/chat")
    suspend fun sendMessage(
        @Header("Authorization") bearer: String,
        @Body request: AiChatRequest
    ): Response<BaseResponse<AiChatResponse>>

    @DELETE("api/ai/chat/history")
    suspend fun clearHistory(
        @Header("Authorization") bearer: String
    ): Response<Unit>
}
