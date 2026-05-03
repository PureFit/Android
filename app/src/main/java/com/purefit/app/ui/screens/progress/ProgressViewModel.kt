package com.purefit.app.ui.screens.progress

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.purefit.app.data.api.models.WeightEntryDto
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.ProfileRepository
import com.purefit.app.data.repository.ProfileResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class ProgressUiState(
    val isLoading: Boolean = false,
    val weightHistory: List<WeightEntryDto> = emptyList(),
    val isUpdating: Boolean = false,
    val updateError: String? = null,
    val updateSuccess: Boolean = false
)

class ProgressViewModel(private val repository: ProfileRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(ProgressUiState())
    val uiState: StateFlow<ProgressUiState> = _uiState

    init {
        loadHistory()
    }

    fun loadHistory() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val history = repository.getWeightHistory()
            _uiState.value = _uiState.value.copy(isLoading = false, weightHistory = history)
        }
    }

    fun updateWeight(weightKg: Double) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isUpdating = true, updateError = null)
            when (val result = repository.updateWeight(weightKg)) {
                is ProfileResult.Success -> {
                    _uiState.value = _uiState.value.copy(isUpdating = false, updateSuccess = true)
                    loadHistory()
                }
                is ProfileResult.Error -> {
                    _uiState.value = _uiState.value.copy(isUpdating = false, updateError = result.message)
                }
            }
        }
    }

    fun resetUpdateState() {
        _uiState.value = _uiState.value.copy(updateSuccess = false, updateError = null)
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val tokenDataStore = TokenDataStore(context)
            val repository = ProfileRepository(tokenDataStore)
            return ProgressViewModel(repository) as T
        }
    }
}
