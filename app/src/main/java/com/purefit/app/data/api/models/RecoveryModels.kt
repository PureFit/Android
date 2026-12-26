package com.purefit.app.data.api.models

/**
 * Returned by GET /api/recovery/current.
 *
 * Client-side decay formula (apply every minute):
 *   hoursElapsed = (now - workoutEndedAt) in hours
 *   fatigueNow   = max(0, fatigue - hoursElapsed / fullRecoveryHours * 100)
 *   readiness    = 100 - fatigueNow
 */
data class MuscleRecoveryDto(
    val muscleId: String,
    /** Fatigue 0–100 as assigned by AI at the moment the workout ended. */
    val fatigue: Float,
    /** UTC ISO-8601 string — when the workout that produced this fatigue ended. */
    val workoutEndedAt: String,
    /** Hours to recover from 100 % fatigue to 0 % (48 for most, 72 for legs/glutes). */
    val fullRecoveryHours: Float,
    /** True when AI flagged this result as approximate. */
    val aiApproximate: Boolean = false,
    /** "done" or "calculating" */
    val status: String = "done"
)
