package com.purefit.app.ui.screens.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.PlanRepository
import com.purefit.app.data.repository.ProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

class HomeViewModel(
    private val profileRepository: ProfileRepository,
    private val planRepository: PlanRepository,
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

    init {
        viewModelScope.launch {
            _username.value = tokenDataStore.getUsername() ?: "Athlete"
        }
        loadWeight()
        loadGoogleCalendarEvents()
        loadPlanTrainings()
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
                            durationMinutes = plan.weeks.firstOrNull()
                                ?.let { 60 } ?: 60,
                            type = WorkoutEventType.PLANNED,
                            planTrainingId = training.id,
                            trainingSetId = training.trainingSet?.id
                        )
                    } catch (e: Exception) { null }
                }
            }
            _planEvents.value = planEvents
            mergeEvents()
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
                tokenDataStore
            ) as T
        }
    }
}
