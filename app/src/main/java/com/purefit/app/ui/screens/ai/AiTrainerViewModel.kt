package com.purefit.app.ui.screens.ai

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.purefit.app.data.api.ApiClient
import com.purefit.app.data.api.models.AddExerciseEntryRequest
import com.purefit.app.data.api.models.AiChatRequest
import com.purefit.app.data.api.models.ChatMessage
import com.purefit.app.data.api.models.ReplaceAction
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.TrainingSetRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.UUID

enum class ActionState { IDLE, CONFIRMING, APPLYING, DONE, ERROR }

class AiTrainerViewModel(
    private val tokenDataStore: TokenDataStore,
    private val trainingSetRepository: TrainingSetRepository
) : ViewModel() {

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages

    private val _isTyping = MutableStateFlow(false)
    val isTyping: StateFlow<Boolean> = _isTyping

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    private val _actionState = MutableStateFlow(ActionState.IDLE)
    val actionState: StateFlow<ActionState> = _actionState

    // ID of the message whose action card is currently active
    private val _pendingActionMsgId = MutableStateFlow<String?>(null)
    val pendingActionMsgId: StateFlow<String?> = _pendingActionMsgId

    fun sendMessage(text: String) {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return

        val userMsg = ChatMessage(
            id = UUID.randomUUID().toString(),
            role = "user",
            content = trimmed
        )
        _messages.value = _messages.value + userMsg
        _isTyping.value = true
        _error.value = null

        viewModelScope.launch {
            try {
                val token = tokenDataStore.getAccessToken() ?: run {
                    _error.value = "Not authenticated"
                    _isTyping.value = false
                    return@launch
                }
                val response = ApiClient.aiChatApi.sendMessage("Bearer $token", AiChatRequest(trimmed))
                if (response.isSuccessful) {
                    val body = response.body()?.data
                    val reply = body?.message ?: "..."
                    val action = body?.action

                    val suggestAction = body?.suggestAction
                    val msgId = UUID.randomUUID().toString()
                    _messages.value = _messages.value + ChatMessage(
                        id = msgId,
                        role = "assistant",
                        content = reply,
                        action = action,
                        suggestAction = suggestAction
                    )
                    if (action != null) {
                        _pendingActionMsgId.value = msgId
                        _actionState.value = ActionState.CONFIRMING
                    }
                } else {
                    _error.value = "Failed to get response"
                }
            } catch (e: Exception) {
                _error.value = "Network error: ${e.localizedMessage}"
            } finally {
                _isTyping.value = false
            }
        }
    }

    fun confirmReplacement(action: ReplaceAction) {
        _actionState.value = ActionState.APPLYING
        viewModelScope.launch {
            val deleted = trainingSetRepository.deleteEntry(
                setId = action.setId,
                blockId = action.blockId,
                entryId = action.fromEntryId
            )
            if (!deleted) {
                _actionState.value = ActionState.ERROR
                _error.value = "Не удалось удалить упражнение"
                return@launch
            }
            val added = trainingSetRepository.addEntry(
                setId = action.setId,
                blockId = action.blockId,
                request = AddExerciseEntryRequest(
                    exerciseId = action.toExerciseId,
                    exerciseTypeId = action.toExerciseTypeId,
                    reps = action.reps,
                    durationSeconds = null,
                    distanceMeters = null,
                    weightKg = action.weightKg,
                    speedKmh = null,
                    restAfterCurrentEntrySeconds = 0
                )
            )
            if (added) {
                _actionState.value = ActionState.DONE
                _pendingActionMsgId.value = null
            } else {
                _actionState.value = ActionState.ERROR
                _error.value = "Не удалось добавить новое упражнение"
            }
        }
    }

    fun dismissAction() {
        _actionState.value = ActionState.IDLE
        _pendingActionMsgId.value = null
    }

    fun clearHistory() {
        viewModelScope.launch {
            try {
                val token = tokenDataStore.getAccessToken() ?: return@launch
                ApiClient.aiChatApi.clearHistory("Bearer $token")
                _messages.value = emptyList()
                _error.value = null
                _actionState.value = ActionState.IDLE
                _pendingActionMsgId.value = null
            } catch (_: Exception) {}
        }
    }

    fun dismissError() {
        _error.value = null
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            ApiClient.init(context)
            val tokenDataStore = TokenDataStore(context)
            return AiTrainerViewModel(
                tokenDataStore,
                TrainingSetRepository(tokenDataStore)
            ) as T
        }
    }
}
