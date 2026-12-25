package com.purefit.app.ui.screens.home

import java.time.LocalDateTime

enum class WorkoutEventType {
    PLANNED,            // from training plan
    CUSTOM_EXTERNAL,    // e.g. judo, football
    CUSTOM_INTERNAL,    // user-created sets
    GOOGLE_CALENDAR     // synced from Google Calendar
}

data class WorkoutEvent(
    val id: String,
    val title: String,
    val startTime: LocalDateTime,
    val durationMinutes: Int,
    val type: WorkoutEventType,
    val planTrainingId: String? = null,  // только для PLANNED (plan training id для reschedule)
    val trainingSetId: String? = null,   // только для PLANNED (set id для навигации)
    val imageUrl: String? = null,        // обложка тренировочного набора
    val exerciseCount: Int = 0,
    val isCompleted: Boolean = false
)
