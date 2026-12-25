package com.purefit.app.data.api.models

data class AiChatRequest(
    val message: String
)

data class AiChatResponse(
    val message: String,
    val action: ReplaceAction? = null,
    val suggestAction: SuggestAction? = null
)

data class ReplaceAction(
    val fromEntryId: String,
    val fromExerciseId: String,
    val fromName: String,
    val toExerciseId: String,
    val toExerciseTypeId: String,
    val toName: String,
    val toGifUrl: String? = null,
    val setId: String,
    val blockId: String,
    val setsCount: Int,
    val reps: Int,
    val weightKg: Float? = null,
    val weightNote: String? = null,
    val weightReasoning: String? = null
)

data class SuggestAction(
    val exercises: List<ExerciseSuggestion> = emptyList()
)

data class ExerciseSuggestion(
    val exerciseId: String,
    val exerciseTypeId: String?,
    val name: String,
    val nameRu: String?,
    val gifUrl: String?,
    val category: String?,
    val bodyParts: List<String> = emptyList(),
    val primaryMuscles: List<String> = emptyList(),
    val equipment: List<String> = emptyList()
)

data class ChatMessage(
    val id: String,
    val role: String,   // "user" | "assistant"
    val content: String,
    val action: ReplaceAction? = null,
    val suggestAction: SuggestAction? = null
)
