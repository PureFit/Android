package com.purefit.app.ui.screens.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.purefit.app.data.local.TokenDataStore
import com.purefit.app.data.repository.ProfileRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

class HomeViewModel(
    private val profileRepository: ProfileRepository,
    private val tokenDataStore: TokenDataStore
) : ViewModel() {

    private val _events = MutableStateFlow<List<WorkoutEvent>>(emptyList())
    val events: StateFlow<List<WorkoutEvent>> = _events

    private val _username = MutableStateFlow("Athlete")
    val username: StateFlow<String> = _username

    init {
        viewModelScope.launch {
            _username.value = tokenDataStore.getUsername() ?: "Athlete"
        }
        loadGoogleCalendarEvents()
    }

    fun loadGoogleCalendarEvents() {
        viewModelScope.launch {
            val now = LocalDateTime.now()
            val from = now.minusDays(7).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) + "Z"
            val to = now.plusDays(30).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) + "Z"

            val googleEvents = profileRepository.getCalendarEvents(from, to).mapNotNull { dto ->
                try {
                    val start = ZonedDateTime.parse(dto.startTime).toLocalDateTime()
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
            _events.value = googleEvents
        }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val tokenDataStore = TokenDataStore(context)
            val repository = ProfileRepository(tokenDataStore)
            return HomeViewModel(repository, tokenDataStore) as T
        }
    }
}
