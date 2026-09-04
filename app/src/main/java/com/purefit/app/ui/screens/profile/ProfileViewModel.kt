package com.purefit.app.ui.screens.profile

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.purefit.app.data.api.models.AchievementDto
import com.purefit.app.data.signalr.SignalRManager
import com.purefit.app.data.api.models.ProfileDto
import com.purefit.app.data.api.models.WorkloadStatDto
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.AchievementRepository
import com.purefit.app.data.repository.ExerciseRepository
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

data class AchievementsUiState(
    val isLoading: Boolean = false,
    val achievements: List<AchievementDto> = emptyList()
)

data class WorkloadUiState(
    val isLoading: Boolean = false,
    val muscleStats: List<WorkloadStatDto> = emptyList(),
    val bodyPartStats: List<WorkloadStatDto> = emptyList(),
    val muscleSvg: String? = null,
    val svgLoading: Boolean = false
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
    private val exerciseRepository: ExerciseRepository,
    private val achievementRepository: AchievementRepository,
    private val tokenDataStore: TokenDataStore
) : ViewModel() {

    private val _setupState = MutableStateFlow<ProfileUiState>(ProfileUiState.Idle)
    val setupState: StateFlow<ProfileUiState> = _setupState

    private val _profileState = MutableStateFlow(UserProfileState())
    val profileState: StateFlow<UserProfileState> = _profileState

    private val _calendarState = MutableStateFlow(CalendarState())
    val calendarState: StateFlow<CalendarState> = _calendarState

    private val _workloadState = MutableStateFlow(WorkloadUiState())
    val workloadState: StateFlow<WorkloadUiState> = _workloadState

    private val _achievementsState = MutableStateFlow(AchievementsUiState())
    val achievementsState: StateFlow<AchievementsUiState> = _achievementsState

    fun loadWorkloadStats() {
        viewModelScope.launch {
            _workloadState.value = WorkloadUiState(isLoading = true)
            val stats = repository.getWorkloadStats()
            val muscleStats   = stats.filter { it.category == "Muscle" }.sortedByDescending { it.percent }
            val bodyPartStats = stats.filter { it.category == "BodyPart" }.sortedByDescending { it.percent }
            _workloadState.value = WorkloadUiState(
                isLoading = false,
                muscleStats = muscleStats,
                bodyPartStats = bodyPartStats,
                svgLoading = muscleStats.isNotEmpty()
            )
            if (muscleStats.isNotEmpty()) {
                val percentMap = muscleStats.associate { it.name to it.percent }
                val svg = exerciseRepository.getMuscleSvgByPercentages(percentMap)
                _workloadState.value = _workloadState.value.copy(muscleSvg = svg, svgLoading = false)
            }
        }
    }

    fun loadAchievements() {
        viewModelScope.launch {
            _achievementsState.value = AchievementsUiState(isLoading = true)
            val list = achievementRepository.getMyAchievements()
            _achievementsState.value = AchievementsUiState(isLoading = false, achievements = list)
        }
    }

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
            SignalRManager.disconnect()
            tokenDataStore.clearTokens()
            onDone()
        }
    }

    fun completeProfile(
        sex: String,
        fitnessLevel: String,
        weightKg: Double,
        heightCm: Int,
        dateOfBirth: String
    ) {
        viewModelScope.launch {
            _setupState.value = ProfileUiState.Loading
            _setupState.value = when (val result = repository.completeProfile(sex, fitnessLevel, weightKg, heightCm, dateOfBirth)) {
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
            val exerciseRepository = ExerciseRepository(tokenDataStore)
            val achievementRepository = AchievementRepository(tokenDataStore)
            return ProfileViewModel(repository, exerciseRepository, achievementRepository, tokenDataStore) as T
        }
    }
}
