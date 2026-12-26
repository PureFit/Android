package com.purefit.app.ui.screens.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.purefit.app.data.api.models.MuscleRecoveryDto
import com.purefit.app.data.api.models.TrainingSetDto
import com.purefit.app.data.api.models.WorkloadStatDto
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.ExerciseRepository
import com.purefit.app.data.repository.PlanRepository
import com.purefit.app.data.repository.ProfileRepository
import com.purefit.app.data.repository.RecoveryRepository
import com.purefit.app.data.repository.SessionRepository
import com.purefit.app.data.repository.TrainingSetRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

class HomeViewModel(
    private val profileRepository: ProfileRepository,
    private val planRepository: PlanRepository,
    private val sessionRepository: SessionRepository,
    private val trainingSetRepository: TrainingSetRepository,
    private val exerciseRepository: ExerciseRepository,
    private val recoveryRepository: RecoveryRepository,
    private val tokenDataStore: TokenDataStore
) : ViewModel() {

    private val _googleEvents = MutableStateFlow<List<WorkoutEvent>>(emptyList())
    private val _planEvents = MutableStateFlow<List<WorkoutEvent>>(emptyList())

    val events: StateFlow<List<WorkoutEvent>> get() = _allEvents
    private val _allEvents = MutableStateFlow<List<WorkoutEvent>>(emptyList())

    private val _username = MutableStateFlow("Athlete")
    val username: StateFlow<String> = _username

    private val _weight = MutableStateFlow<Double?>(null)
    val weight: StateFlow<Double?> = _weight

    private val _sessionCount = MutableStateFlow<Int?>(null)
    val sessionCount: StateFlow<Int?> = _sessionCount

    private val _streak = MutableStateFlow<Int?>(null)
    val streak: StateFlow<Int?> = _streak

    private val _avatarUrl = MutableStateFlow<String?>(null)
    val avatarUrl: StateFlow<String?> = _avatarUrl

    private val _quickWorkouts = MutableStateFlow<List<TrainingSetDto>>(emptyList())
    val quickWorkouts: StateFlow<List<TrainingSetDto>> = _quickWorkouts

    private val _muscleStats = MutableStateFlow<List<WorkloadStatDto>>(emptyList())
    val muscleStats: StateFlow<List<WorkloadStatDto>> = _muscleStats

    private val _recoveryDtos = MutableStateFlow<List<MuscleRecoveryDto>>(emptyList())
    val recoveryDtos: StateFlow<List<MuscleRecoveryDto>> = _recoveryDtos

    private val _muscleSvg = MutableStateFlow<String?>(null)
    val muscleSvg: StateFlow<String?> = _muscleSvg

    private val _todayExerciseImages = MutableStateFlow<List<String>>(emptyList())
    val todayExerciseImages: StateFlow<List<String>> = _todayExerciseImages

    init {
        viewModelScope.launch {
            _username.value = tokenDataStore.getUsername() ?: "Athlete"
        }
        loadWeight()
        loadGoogleCalendarEvents()
        loadPlanTrainings()
        loadStats()
        loadQuickWorkouts()
        loadMuscleStats()
    }

    fun loadQuickWorkouts() {
        viewModelScope.launch {
            val result = trainingSetRepository.getSets(pageSize = 10, sortByPopularity = true)
            _quickWorkouts.value = result?.items ?: emptyList()
        }
    }

    private fun mergeEvents() {
        _allEvents.value = (_googleEvents.value + _planEvents.value).sortedBy { it.startTime }
    }

    fun loadWeight() {
        viewModelScope.launch {
            val history = profileRepository.getWeightHistory()
            _weight.value = history.maxByOrNull { it.loggedAt }?.weightKg
        }
    }

    fun loadGoogleCalendarEvents() {
        viewModelScope.launch {
            val now = Instant.now()
            val from = now.minus(7, ChronoUnit.DAYS).toString()
            val to = now.plus(30, ChronoUnit.DAYS).toString()

            val googleEvents = profileRepository.getCalendarEvents(from, to).mapNotNull { dto ->
                try {
                    val start = ZonedDateTime.parse(dto.startTime)
                        .withZoneSameInstant(ZoneId.systemDefault())
                        .toLocalDateTime()
                    WorkoutEvent(
                        id = dto.id,
                        title = dto.title,
                        startTime = start,
                        durationMinutes = dto.durationMinutes.coerceAtLeast(30),
                        type = WorkoutEventType.GOOGLE_CALENDAR
                    )
                } catch (e: Exception) {
                    null
                }
            }
            _googleEvents.value = googleEvents
            mergeEvents()
        }
    }

    fun loadPlanTrainings() {
        viewModelScope.launch {
            val plan = planRepository.getPlan() ?: run {
                _planEvents.value = emptyList()
                mergeEvents()
                return@launch
            }
            val planEvents = plan.weeks.flatMap { week ->
                week.planTrainings.mapNotNull { training ->
                    try {
                        val start = LocalDateTime.parse(
                            training.startPlannedDate.trimEnd('Z'),
                            DateTimeFormatter.ISO_LOCAL_DATE_TIME
                        ).atOffset(ZoneOffset.UTC)
                            .atZoneSameInstant(ZoneId.systemDefault())
                            .toLocalDateTime()
                        WorkoutEvent(
                            id = training.id,
                            title = training.trainingSet?.name ?: "Training ${training.trainingNumber}",
                            startTime = start,
                            imageUrl = training.trainingSet?.imageUrl,
                            durationMinutes = try {
                                val endDt = LocalDateTime.parse(
                                    training.endPlannedDate.trimEnd('Z'),
                                    DateTimeFormatter.ISO_LOCAL_DATE_TIME
                                )
                                val startDt = LocalDateTime.parse(
                                    training.startPlannedDate.trimEnd('Z'),
                                    DateTimeFormatter.ISO_LOCAL_DATE_TIME
                                )
                                java.time.Duration.between(startDt, endDt).toMinutes().toInt().coerceAtLeast(30)
                            } catch (_: Exception) { 60 },
                            type = WorkoutEventType.PLANNED,
                            planTrainingId = training.id,
                            trainingSetId = training.trainingSet?.id,
                            exerciseCount = training.trainingSet?.exerciseCount ?: 0,
                            isCompleted = training.isCompleted
                        )
                    } catch (e: Exception) { null }
                }
            }
            _planEvents.value = planEvents
            mergeEvents()

            // Загружаем картинки упражнений для сегодняшней тренировки
            val todaySetId = planEvents.firstOrNull {
                it.startTime.toLocalDate() == LocalDate.now() && it.type == WorkoutEventType.PLANNED
            }?.trainingSetId
            if (todaySetId != null) loadTodayExerciseImages(todaySetId)
        }
    }

    private fun loadTodayExerciseImages(setId: String) {
        viewModelScope.launch {
            val set = trainingSetRepository.getSetById(setId) ?: return@launch
            val images = set.setBlocks
                .flatMap { it.exerciseEntries }
                .distinctBy { it.exerciseId }
                .take(5)
                .mapNotNull { it.exerciseImageUrl }
                .filter { it.isNotBlank() }
            _todayExerciseImages.value = images

            var totalSeconds = 0
            for (block in set.setBlocks) {
                val rounds = block.setsCount
                var perRound = 0
                for (entry in block.exerciseEntries) {
                    perRound += entry.durationSeconds ?: ((entry.reps ?: 10) * 3)
                    perRound += entry.restAfterCurrentEntrySeconds
                }
                totalSeconds += perRound * rounds
                totalSeconds += block.restBetweenSetsSeconds * (rounds - 1).coerceAtLeast(0)
                totalSeconds += block.restAfterBlockSeconds
            }
            val computedMinutes = (totalSeconds / 60).coerceAtLeast(1)
            _planEvents.value = _planEvents.value.map { event ->
                if (event.trainingSetId == setId) event.copy(durationMinutes = computedMinutes) else event
            }
            mergeEvents()
        }
    }

    fun loadStats() {
        viewModelScope.launch {
            val profileResult = profileRepository.getProfile()
            if (profileResult is com.purefit.app.data.repository.GetProfileResult.Success) {
                _avatarUrl.value = profileResult.profile.avatarUrl
            }
            val history = sessionRepository.getHistory(page = 1, pageSize = 200) ?: return@launch
            _sessionCount.value = history.totalCount
            val completedDates = history.items
                .filter { it.status == "Completed" }
                .mapNotNull {
                    try { LocalDate.parse(it.start.substring(0, 10)) } catch (e: Exception) { null }
                }
                .toSet()
            var streak = 0
            var date = LocalDate.now()
            if (!completedDates.contains(date)) date = date.minusDays(1)
            while (completedDates.contains(date)) {
                streak++
                date = date.minusDays(1)
            }
            _streak.value = streak
        }
    }

    fun loadMuscleStats() {
        viewModelScope.launch {
            // Load old workload stats for backward compatibility
            val stats = profileRepository.getWorkloadStats()
            val muscleOnly = stats.filter { it.category == "Muscle" }
            _muscleStats.value = muscleOnly

            // Load new recovery DTOs (AI-based, with correct linear decay)
            val recoveryList = recoveryRepository.getCurrent()
                .filter { it.status == "done" }
            _recoveryDtos.value = recoveryList

            // Build SVG using recovery DTOs if available, else fall back to old stats
            if (recoveryList.isNotEmpty()) {
                val percentMap = recoveryList.associate { dto ->
                    dto.muscleId to com.purefit.app.ui.components.RecoveryDecay.readinessNow(dto)
                }
                _muscleSvg.value = exerciseRepository.getMuscleSvgByPercentages(percentMap)
            } else if (muscleOnly.isNotEmpty()) {
                val percentMap = muscleOnly.associate { stat ->
                    stat.name to com.purefit.app.ui.components.RecoveryCalculator.readiness(stat)
                }
                _muscleSvg.value = exerciseRepository.getMuscleSvgByPercentages(percentMap)
            }
        }
    }

    fun rescheduleTraining(trainingId: String, newStartTime: LocalDateTime) {
        viewModelScope.launch {
            val success = planRepository.rescheduleTraining(trainingId, newStartTime)
            if (success) {
                _planEvents.value = _planEvents.value.map { event ->
                    if (event.planTrainingId == trainingId) event.copy(startTime = newStartTime)
                    else event
                }
                mergeEvents()
            }
        }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val tokenDataStore = TokenDataStore(context)
            return HomeViewModel(
                ProfileRepository(tokenDataStore),
                PlanRepository(tokenDataStore),
                SessionRepository(tokenDataStore),
                TrainingSetRepository(tokenDataStore),
                ExerciseRepository(tokenDataStore),
                RecoveryRepository(tokenDataStore),
                tokenDataStore
            ) as T
        }
    }
}
