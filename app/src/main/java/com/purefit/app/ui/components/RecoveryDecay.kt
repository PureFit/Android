package com.purefit.app.ui.components

import com.purefit.app.data.api.models.MuscleRecoveryDto
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Task-05 client-side recovery decay.
 *
 * Formula: fatigueNow = max(0, fatigue - hoursElapsed / fullRecoveryHours * 100)
 * Readiness: 100 - fatigueNow
 *
 * Replaces the old exponential formula in [RecoveryCalculator].
 */
object RecoveryDecay {

    /** Readiness thresholds (%). */
    const val READY_THRESHOLD: Float = 85f
    const val PARTIAL_THRESHOLD: Float = 60f

    /**
     * Current fatigue [0, 100] for the given state at [atTime] (defaults to now).
     */
    fun fatigueNow(dto: MuscleRecoveryDto, atTime: Instant = Instant.now()): Float {
        val workoutEnd = parseInstant(dto.workoutEndedAt) ?: return dto.fatigue
        val hoursElapsed = ChronoUnit.MILLIS.between(workoutEnd, atTime) / 3_600_000.0
        val decayed = dto.fatigue - (hoursElapsed / dto.fullRecoveryHours * 100.0)
        return decayed.toFloat().coerceIn(0f, 100f)
    }

    /**
     * Current readiness [0, 100] = 100 - fatigueNow.
     */
    fun readinessNow(dto: MuscleRecoveryDto, atTime: Instant = Instant.now()): Float =
        100f - fatigueNow(dto, atTime)

    /**
     * Fatigue at [atTime] = workoutEndedAt + [offsetHours].
     * Used for the time switcher (+12h / +сутки / +двое).
     */
    fun fatigueAt(dto: MuscleRecoveryDto, offsetHours: Float): Float {
        val workoutEnd = parseInstant(dto.workoutEndedAt) ?: return dto.fatigue
        val futureTime = workoutEnd.plusMillis((offsetHours * 3_600_000L).toLong())
        return fatigueNow(dto, futureTime)
    }

    fun readinessAt(dto: MuscleRecoveryDto, offsetHours: Float): Float =
        100f - fatigueAt(dto, offsetHours)

    /**
     * Hours remaining until fatigue drops to 0 (muscle fully recovered).
     * Returns 0 if already recovered.
     */
    fun hoursRemaining(dto: MuscleRecoveryDto, atTime: Instant = Instant.now()): Float {
        val fatigue = fatigueNow(dto, atTime)
        if (fatigue <= 0f) return 0f
        // fatigue_remaining = fatigue
        // hours = fatigue / 100 * fullRecoveryHours
        return (fatigue / 100f * dto.fullRecoveryHours).coerceAtLeast(0f)
    }

    /** SVG hex color by readiness %. */
    fun svgColor(readinessPct: Float): String = when {
        readinessPct >= READY_THRESHOLD   -> "#CCF71A"
        readinessPct >= PARTIAL_THRESHOLD -> "#FFC24A"
        else                              -> "#FF7A3D"
    }

    /** Three-state label. */
    fun statusLabel(readinessPct: Float): String = when {
        readinessPct >= READY_THRESHOLD   -> "готово"
        readinessPct >= PARTIAL_THRESHOLD -> "почти"
        else                              -> "отдыхает"
    }

    private fun parseInstant(s: String): Instant? = try {
        Instant.parse(s)
    } catch (_: Exception) { null }
}
