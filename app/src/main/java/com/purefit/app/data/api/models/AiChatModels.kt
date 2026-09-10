package com.purefit.app.data.api.models

data class AiChatRequest(
    val message: String
)

data class AiChatResponse(
    val message: String
)

data class ChatMessage(
    val id: String,
    val role: String,   // "user" | "assistant"
    val content: String
)
