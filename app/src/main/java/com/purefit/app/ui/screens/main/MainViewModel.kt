package com.purefit.app.ui.screens.main

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.purefit.app.data.api.models.AchievementDto
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.PlanRepository
import com.purefit.app.data.repository.SubscriptionRepository
import com.purefit.app.data.signalr.SignalRManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class MainViewModel(
    private val planRepository: PlanRepository,
    private val subscriptionRepository: SubscriptionRepository
) : ViewModel() {

    // null = still loading
    private val _hasPlan = MutableStateFlow<Boolean?>(null)
    val hasPlan: StateFlow<Boolean?> = _hasPlan

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating

    private val _planGenerationFailed = MutableStateFlow(false)
    val planGenerationFailed: StateFlow<Boolean> = _planGenerationFailed

    private val _workoutFinishCount = MutableStateFlow(0)
    val workoutFinishCount: StateFlow<Int> = _workoutFinishCount

    private val _unlockedAchievement = MutableStateFlow<AchievementDto?>(null)
    val unlockedAchievement: StateFlow<AchievementDto?> = _unlockedAchievement

    private val _isPro = MutableStateFlow<Boolean?>(null)
    val isPro: StateFlow<Boolean?> = _isPro

    fun onWorkoutFinished() {
        _workoutFinishCount.value++
    }

    fun clearAchievement() {
        _unlockedAchievement.value = null
    }

    init {
        loadPlanStatus()
        loadSubscriptionStatus()
        viewModelScope.launch {
            SignalRManager.newAchievement.collect { dto ->
                _unlockedAchievement.value = dto
            }
        }
    }

    fun loadSubscriptionStatus() {
        viewModelScope.launch {
            _isPro.value = subscriptionRepository.isProActive()
        }
    }

    fun loadPlanStatus() {
        viewModelScope.launch {
            val result = planRepository.hasPlan()
            _hasPlan.value = result == true
        }
    }

    fun onPlanCreationStarted() {
        _isGenerating.value = true
        _planGenerationFailed.value = false
        viewModelScope.launch {
            var attempts = 0
            val maxAttempts = 45 // 45 × 4s = 3 minutes
            while (_isGenerating.value) {
                delay(4000)
                attempts++
                when (planRepository.getPlanStatus()) {
                    "Active" -> {
                        _hasPlan.value = true
                        _isGenerating.value = false
                    }
                    "Failed" -> {
                        _planGenerationFailed.value = true
                        _isGenerating.value = false
                    }
                    else -> if (attempts >= maxAttempts) {
                        _planGenerationFailed.value = true
                        _isGenerating.value = false
                    }
                }
            }
        }
    }

    fun dismissGenerationError() {
        _planGenerationFailed.value = false
        _hasPlan.value = false
        viewModelScope.launch {
            planRepository.deletePlan()
        }
    }

    suspend fun getCheckoutUrl(priceId: String): String? =
        subscriptionRepository.createCheckoutUrl(priceId)

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val tokenDataStore = TokenDataStore(context)
            return MainViewModel(
                PlanRepository(tokenDataStore),
                SubscriptionRepository(tokenDataStore)
            ) as T
        }
    }
}
