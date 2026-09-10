package com.purefit.app.ui.screens.plan

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.purefit.app.data.api.models.PlanDto
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.PlanRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed class PlanScreenState {
    object Loading : PlanScreenState()
    object Generating : PlanScreenState()   // план создаётся на беке
    data class Active(val plan: PlanDto) : PlanScreenState()
    object Failed : PlanScreenState()
    object NoPlan : PlanScreenState()
}

class TrainingPlanViewModel(
    private val planRepository: PlanRepository
) : ViewModel() {

    private val _state = MutableStateFlow<PlanScreenState>(PlanScreenState.Loading)
    val state: StateFlow<PlanScreenState> = _state

    private var pollingJob: Job? = null

    init { loadPlan() }

    fun loadPlan() {
        viewModelScope.launch {
            _state.value = PlanScreenState.Loading
            val plan = planRepository.getPlan()
            handlePlanResponse(plan)
        }
    }

    private fun handlePlanResponse(plan: PlanDto?) {
        when {
            plan == null -> _state.value = PlanScreenState.NoPlan
            plan.status == "Generating" -> {
                _state.value = PlanScreenState.Generating
                startPolling()
            }
            plan.status == "Active" -> {
                stopPolling()
                _state.value = PlanScreenState.Active(plan)
            }
            plan.status == "Failed" -> {
                stopPolling()
                _state.value = PlanScreenState.Failed
            }
            else -> _state.value = PlanScreenState.NoPlan
        }
    }

    // Поллинг пока план генерируется — каждые 4 секунды, максимум 3 минуты
    private fun startPolling() {
        if (pollingJob?.isActive == true) return
        pollingJob = viewModelScope.launch {
            repeat(POLL_MAX_ATTEMPTS) {
                delay(POLL_INTERVAL_MS)
                val plan = planRepository.getPlan()
                if (plan?.status != "Generating") {
                    handlePlanResponse(plan)
                    return@launch
                }
            }
            // Таймаут — генерация слишком долго
            stopPolling()
            _state.value = PlanScreenState.Failed
        }
    }

    private fun stopPolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    fun deletePlan(onDone: () -> Unit) {
        viewModelScope.launch {
            planRepository.deletePlan()
            onDone()
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopPolling()
    }

    companion object {
        private const val POLL_INTERVAL_MS = 4_000L
        private const val POLL_MAX_ATTEMPTS = 45  // 45 × 4s = 3 min
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            TrainingPlanViewModel(PlanRepository(TokenDataStore(context))) as T
    }
}
