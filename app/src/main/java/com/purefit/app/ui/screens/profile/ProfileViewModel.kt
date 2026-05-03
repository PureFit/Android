package com.purefit.app.ui.screens.profile

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.purefit.app.data.api.models.ProfileDto
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.GetProfileResult
import com.purefit.app.data.repository.ProfileRepository
import com.purefit.app.data.repository.ProfileResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed class ProfileUiState {
    object Idle : ProfileUiState()
    object Loading : ProfileUiState()
    object Success : ProfileUiState()
    data class Error(val message: String) : ProfileUiState()
}

data class UserProfileState(
    val isLoading: Boolean = true,
    val profile: ProfileDto? = null,
    val error: String? = null
)

data class CalendarState(
    val isLoading: Boolean = true,
    val isConnected: Boolean = false,
    val isActive: Boolean = false,
    val connectedEmail: String? = null,
    val isConnecting: Boolean = false,
    val connectError: String? = null
)

class ProfileViewModel(
    private val repository: ProfileRepository,
    private val tokenDataStore: TokenDataStore
) : ViewModel() {

    private val _setupState = MutableStateFlow<ProfileUiState>(ProfileUiState.Idle)
    val setupState: StateFlow<ProfileUiState> = _setupState

    private val _profileState = MutableStateFlow(UserProfileState())
    val profileState: StateFlow<UserProfileState> = _profileState

    private val _calendarState = MutableStateFlow(CalendarState())
    val calendarState: StateFlow<CalendarState> = _calendarState

    fun loadCalendarStatus() {
        viewModelScope.launch {
            _calendarState.value = CalendarState(isLoading = true)
            val status = repository.getCalendarStatus()
            _calendarState.value = CalendarState(
                isLoading = false,
                isConnected = status?.isConnected ?: false,
                isActive = status?.isActive ?: false,
                connectedEmail = status?.connectedEmail
            )
        }
    }

    fun connectGoogleCalendar(serverAuthCode: String) {
        viewModelScope.launch {
            _calendarState.value = _calendarState.value.copy(isConnecting = true, connectError = null)
            when (val result = repository.connectGoogleCalendar(serverAuthCode)) {
                is ProfileResult.Success -> loadCalendarStatus()
                is ProfileResult.Error -> _calendarState.value = _calendarState.value.copy(
                    isConnecting = false, connectError = result.message
                )
            }
        }
    }

    fun toggleCalendar(isActive: Boolean) {
        viewModelScope.launch {
            repository.toggleCalendar(isActive)
            _calendarState.value = _calendarState.value.copy(isActive = isActive)
        }
    }

    fun disconnectGoogleCalendar() {
        viewModelScope.launch {
            repository.disconnectGoogleCalendar()
            _calendarState.value = CalendarState(isLoading = false, isConnected = false, isActive = false)
        }
    }

    fun loadProfile() {
        viewModelScope.launch {
            _profileState.value = UserProfileState(isLoading = true)
            when (val result = repository.getProfile()) {
                is GetProfileResult.Success -> _profileState.value = UserProfileState(isLoading = false, profile = result.profile)
                is GetProfileResult.Error -> _profileState.value = UserProfileState(isLoading = false, error = result.message)
            }
        }
    }

    fun logout(onDone: () -> Unit) {
        viewModelScope.launch {
            tokenDataStore.clearTokens()
            onDone()
        }
    }

    fun completeProfile(
        sex: String,
        fitnessLevel: String,
        weightKg: Double,
        heightCm: Int,
        age: Int
    ) {
        viewModelScope.launch {
            _setupState.value = ProfileUiState.Loading
            _setupState.value = when (val result = repository.completeProfile(sex, fitnessLevel, weightKg, heightCm, age)) {
                is ProfileResult.Success -> ProfileUiState.Success
                is ProfileResult.Error -> ProfileUiState.Error(result.message)
            }
        }
    }

    fun resetState() {
        _setupState.value = ProfileUiState.Idle
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val tokenDataStore = TokenDataStore(context)
            val repository = ProfileRepository(tokenDataStore)
            return ProfileViewModel(repository, tokenDataStore) as T
        }
    }
}
