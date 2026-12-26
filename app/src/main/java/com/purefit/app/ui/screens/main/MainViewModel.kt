package com.purefit.app.ui.screens.main

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import com.purefit.app.data.api.models.AchievementDto
import com.purefit.app.data.api.models.CreatePlanRequest
import com.purefit.app.data.api.models.PlanStatusDto
import com.purefit.app.data.api.models.PlanWeekSkeletonDto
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
    private val subscriptionRepository: SubscriptionRepository,
    private val tokenDataStore: TokenDataStore
) : ViewModel() {

    // null = still loading
    private val _hasPlan = MutableStateFlow<Boolean?>(null)
    val hasPlan: StateFlow<Boolean?> = _hasPlan

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating

    /** true на ~2 секунды после нажатия «Собрать план» — первый этап «Анализируем запрос» */
    private val _isAnalyzing = MutableStateFlow(false)
    val isAnalyzing: StateFlow<Boolean> = _isAnalyzing

    private val _planGenerationFailed = MutableStateFlow(false)
    val planGenerationFailed: StateFlow<Boolean> = _planGenerationFailed

    private val _planStatus = MutableStateFlow<PlanStatusDto?>(null)
    val planStatus: StateFlow<PlanStatusDto?> = _planStatus

    /** Навигировать на экран сборки: план Active, но пользователь ещё не открыл его */
    private val _shouldShowBuilding = MutableStateFlow(false)
    val shouldShowBuilding: StateFlow<Boolean> = _shouldShowBuilding

    /** Экран сборки сейчас открыт — плашка не нужна */
    private val _buildingScreenOpen = MutableStateFlow(false)
    val buildingScreenOpen: StateFlow<Boolean> = _buildingScreenOpen

    /** Кэш недель скелета — сохраняется при получении SkeletonReady/ExercisesReady,
     *  не сбрасывается при переходе в Active, чтобы диаграмма не пропадала */
    private val _cachedSkeletonWeeks = MutableStateFlow<List<PlanWeekSkeletonDto>?>(null)
    val cachedSkeletonWeeks: StateFlow<List<PlanWeekSkeletonDto>?> = _cachedSkeletonWeeks

    /** JSON сохранённого CreatePlanRequest — для повтора и экрана «Ответы» */
    private val _planRequestJson = MutableStateFlow<String?>(null)
    val planRequestJson: StateFlow<String?> = _planRequestJson

    private val _workoutFinishCount = MutableStateFlow(0)
    val workoutFinishCount: StateFlow<Int> = _workoutFinishCount

    private val _unlockedAchievement = MutableStateFlow<AchievementDto?>(null)
    val unlockedAchievement: StateFlow<AchievementDto?> = _unlockedAchievement

    private val _isPro = MutableStateFlow<Boolean?>(null)
    val isPro: StateFlow<Boolean?> = _isPro

    private val gson = Gson()

    fun onWorkoutFinished() {
        _workoutFinishCount.value++
    }

    fun clearAchievement() {
        _unlockedAchievement.value = null
    }

    fun onBuildingOpened()  { _buildingScreenOpen.value = true  }
    fun onBuildingClosed()  { _buildingScreenOpen.value = false }

    init {
        loadPlanStatus()
        loadSubscriptionStatus()
        viewModelScope.launch {
            _planRequestJson.value = tokenDataStore.getPlanRequestJson()
        }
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
            if (!_isGenerating.value) {
                _planGenerationFailed.value = false
            }
            val result = planRepository.hasPlan()
            _hasPlan.value = result == true

            if (!_isGenerating.value) {
                val statusDto = planRepository.getPlanStatus()
                _planStatus.value = statusDto
                when (statusDto?.status) {
                    "Active" -> {
                        _hasPlan.value = true
                        // Only show the building/ready screen if the plan just finished
                        // generating in this session. If the app cold-started and the plan
                        // is already Active, the user has seen it before — mark as shown.
                        val shown = tokenDataStore.getPlanReadyShown()
                        if (!shown && _cachedSkeletonWeeks.value != null) {
                            // We have cached weeks → plan finished generating this session
                            _shouldShowBuilding.value = true
                        } else if (!shown) {
                            // Cold start with an already-active plan — don't show building screen
                            tokenDataStore.savePlanReadyShown(true)
                        }
                    }
                    "Failed" -> {
                        _planGenerationFailed.value = true
                        _hasPlan.value = false
                    }
                    "Generating", "SkeletonReady", "ExercisesReady" -> {
                        // Приложение перезапустили пока шла генерация — возобновляем polling
                        onPlanCreationStarted()
                    }
                }
            }
        }
    }

    fun onPlanCreationStarted() {
        _isAnalyzing.value = true
        _isGenerating.value = true
        _planGenerationFailed.value = false
        _shouldShowBuilding.value = false
        viewModelScope.launch {
            _planRequestJson.value = tokenDataStore.getPlanRequestJson()
        }
        viewModelScope.launch {
            // Этап 0 «Анализируем запрос» — пока готовится запрос (~2 секунды)
            delay(2000)
            _isAnalyzing.value = false

            var attempts = 0
            val maxAttempts = 90 // 90 × 4s = 6 минут
            while (_isGenerating.value) {
                delay(4000)
                attempts++
                val statusDto = planRepository.getPlanStatus()

                // Кэшируем недели как только они появились — не теряем при переходе в Active
                statusDto?.skeletonWeeks?.takeIf { it.isNotEmpty() }?.let {
                    _cachedSkeletonWeeks.value = it
                }

                _planStatus.value = statusDto
                when (statusDto?.status) {
                    "Active" -> {
                        _hasPlan.value = true
                        _isGenerating.value = false
                        // BuildingScreen сам покажет ready-state и вызовет onPlanOpened
                    }
                    "Failed" -> {
                        _planGenerationFailed.value = true
                        _isGenerating.value = false
                    }
                    // ExercisesReady, SkeletonReady, Generating — продолжаем опрос
                    else -> if (attempts >= maxAttempts) {
                        _planGenerationFailed.value = true
                        _isGenerating.value = false
                    }
                }
            }
        }
    }

    /** Пользователь нажал «Открыть план» */
    fun onPlanOpened() {
        _shouldShowBuilding.value = false
        viewModelScope.launch { tokenDataStore.savePlanReadyShown(true) }
    }

    fun dismissGenerationError() {
        _planGenerationFailed.value = false
        _hasPlan.value = false
        viewModelScope.launch {
            planRepository.deletePlan()
        }
    }

    /** Повторить сборку по сохранённому запросу */
    fun retryPlanCreation() {
        viewModelScope.launch {
            val json = tokenDataStore.getPlanRequestJson() ?: return@launch
            val request = try {
                gson.fromJson(json, CreatePlanRequest::class.java)
            } catch (_: Exception) { return@launch }

            planRepository.deletePlan()
            tokenDataStore.savePlanReadyShown(false)
            _cachedSkeletonWeeks.value = null

            val accepted = planRepository.createPlan(request)
            if (accepted) {
                _planGenerationFailed.value = false
                onPlanCreationStarted()
            }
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
                SubscriptionRepository(tokenDataStore),
                tokenDataStore
            ) as T
        }
    }
}
