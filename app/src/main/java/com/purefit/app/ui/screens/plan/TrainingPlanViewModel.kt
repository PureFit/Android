package com.purefit.app.ui.screens.plan

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.purefit.app.data.api.models.PlanDto
import com.purefit.app.data.api.models.PlanStatusDto
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.PlanRepository
import com.purefit.app.data.repository.TrainingSetRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed class PlanScreenState {
    object Loading : PlanScreenState()
    data class Generating(val status: PlanStatusDto? = null) : PlanScreenState()
    data class Active(val plan: PlanDto) : PlanScreenState()
    object Failed : PlanScreenState()
    object NoPlan : PlanScreenState()
}

class TrainingPlanViewModel(
    private val planRepository: PlanRepository,
    private val trainingSetRepository: TrainingSetRepository
) : ViewModel() {

    private val _state = MutableStateFlow<PlanScreenState>(PlanScreenState.Loading)
    val state: StateFlow<PlanScreenState> = _state

    // setId → list of exercise image URLs (gifs)
    private val _exerciseImages = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    val exerciseImages: StateFlow<Map<String, List<String>>> = _exerciseImages

    private var pollingJob: Job? = null

    init { loadPlan() }

    fun loadPlan() {
        viewModelScope.launch {
            _state.value = PlanScreenState.Loading
            val status = planRepository.getPlanStatus()
            applyStatus(status)
        }
    }

    private suspend fun applyStatus(status: PlanStatusDto?) {
        when (status?.status) {
            null, "None" -> _state.value = PlanScreenState.NoPlan
            "Generating", "SkeletonReady" -> {
                _state.value = PlanScreenState.Generating(status)
                startPolling()
            }
            "Active", "Completed", "Paused" -> {
                val plan = planRepository.getPlan()
                _state.value = if (plan != null) PlanScreenState.Active(plan) else PlanScreenState.NoPlan
            }
            "Failed" -> _state.value = PlanScreenState.Failed
            else -> _state.value = PlanScreenState.NoPlan
        }
    }

    private fun startPolling() {
        if (pollingJob?.isActive == true) return
        pollingJob = viewModelScope.launch {
            repeat(POLL_MAX_ATTEMPTS) {
                delay(POLL_INTERVAL_MS)
                val status = planRepository.getPlanStatus() ?: run {
                    _state.value = PlanScreenState.NoPlan
                    return@launch
                }
                when (status.status) {
                    "Generating", "SkeletonReady" -> _state.value = PlanScreenState.Generating(status)
                    "Active", "Completed", "Paused" -> {
                        val plan = planRepository.getPlan()
                        _state.value = if (plan != null) PlanScreenState.Active(plan) else PlanScreenState.NoPlan
                        return@launch
                    }
                    "Failed" -> { _state.value = PlanScreenState.Failed; return@launch }
                    else -> { _state.value = PlanScreenState.NoPlan; return@launch }
                }
            }
            _state.value = PlanScreenState.Failed
        }
    }

    private fun stopPolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    /** Load exercise gif URLs for the given training set IDs (up to 6 per set). */
    fun loadExerciseImagesForSets(setIds: List<String>) {
        viewModelScope.launch {
            val current = _exerciseImages.value.toMutableMap()
            setIds.filter { it !in current }.forEach { setId ->
                val set = trainingSetRepository.getSetById(setId) ?: return@forEach
                val urls = set.setBlocks
                    .flatMap { it.exerciseEntries }
                    .distinctBy { it.exerciseId }
                    .take(6)
                    .mapNotNull { it.exerciseImageUrl }
                    .filter { it.isNotBlank() }
                current[setId] = urls
            }
            _exerciseImages.value = current
        }
    }

    fun deletePlan(onDone: () -> Unit) {
        viewModelScope.launch {
            stopPolling()
            planRepository.deletePlan()
            _state.value = PlanScreenState.NoPlan
            onDone()
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopPolling()
    }

    companion object {
        private const val POLL_INTERVAL_MS = 4_000L
        private const val POLL_MAX_ATTEMPTS = 90  // 90 × 4s = 6 min
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val tokenDataStore = TokenDataStore(context)
            return TrainingPlanViewModel(
                PlanRepository(tokenDataStore),
                TrainingSetRepository(tokenDataStore)
            ) as T
        }
    }
}
