package com.purefit.app.ui.screens.ai

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.purefit.app.data.api.ApiClient
import com.purefit.app.data.api.models.AiChatRequest
import com.purefit.app.data.api.models.ChatMessage
import com.purefit.app.data.local.TokenDataStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.UUID

class AiTrainerViewModel(private val tokenDataStore: TokenDataStore) : ViewModel() {

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages

    private val _isTyping = MutableStateFlow(false)
    val isTyping: StateFlow<Boolean> = _isTyping

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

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
                    val reply = response.body()?.data?.message ?: "..."
                    _messages.value = _messages.value + ChatMessage(
                        id = UUID.randomUUID().toString(),
                        role = "assistant",
                        content = reply
                    )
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

    fun clearHistory() {
        viewModelScope.launch {
            try {
                val token = tokenDataStore.getAccessToken() ?: return@launch
                ApiClient.aiChatApi.clearHistory("Bearer $token")
                _messages.value = emptyList()
                _error.value = null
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
            return AiTrainerViewModel(TokenDataStore(context)) as T
        }
    }
}
