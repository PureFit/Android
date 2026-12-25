package com.purefit.app.ui.components

import com.purefit.app.data.api.models.WorkloadStatDto
import kotlin.math.pow

/**
 * Client-side recovery formula.
 *
 * Immediately after workout:
 *   readiness_after = 100 × e^(−work / DECAY_K)
 *
 * Over time (halves every 24 hours):
 *   readiness(t) = 100 − (100 − readiness_after) × 0.5^(hoursElapsed / 24)
 *
 * "work" is rawVolume from the server divided by WORK_SCALE so that
 * ~4 heavy sets for a primary muscle ≈ work 4 → readiness ~51 %.
 *
 * All constants are grouped in [Config] for easy tuning.
 */
object RecoveryCalculator {

    object Config {
        /** Divides server rawVolume to get unitless "work" for the formula. */
        const val WORK_SCALE: Float = 25f

        /** Decay constant in the exponential: larger K = slower fatigue. */
        const val DECAY_K: Float = 6f

        /** Readiness thresholds (%). */
        const val READY_THRESHOLD: Float = 85f
        const val PARTIAL_THRESHOLD: Float = 60f
    }

    /**
     * Compute current readiness % [0, 100] from a single [WorkloadStatDto].
     * Accepts an optional [overrideWork] from an external source (future AI path).
     */
    fun readiness(stat: WorkloadStatDto, overrideWork: Float? = null): Float {
        val hoursElapsed = hoursElapsedSince(stat.lastUpdatedAt)
        val work = overrideWork ?: (stat.rawVolume / Config.WORK_SCALE)
        val readinessAfter = readinessImmediatelyAfter(work)
        return readinessAfterTime(readinessAfter, hoursElapsed)
    }

    /**
     * Readiness immediately after workout ends.
     * [work] is the total workload (role × intensity, summed across sets).
     */
    fun readinessImmediatelyAfter(work: Float): Float {
        if (work <= 0f) return 100f
        val exponent = -(work / Config.DECAY_K).toDouble()
        return (100.0 * Math.exp(exponent)).toFloat().coerceIn(0f, 100f)
    }

    /**
     * Readiness after [hoursElapsed] hours of recovery,
     * given [readinessAfterWorkout] at t=0.
     */
    fun readinessAfterTime(readinessAfterWorkout: Float, hoursElapsed: Long): Float {
        if (hoursElapsed <= 0) return readinessAfterWorkout
        val halfLifes = hoursElapsed / 24.0
        val fatigue = 100f - readinessAfterWorkout
        val remainingFatigue = (fatigue * 0.5.pow(halfLifes)).toFloat()
        return (100f - remainingFatigue).coerceIn(0f, 100f)
    }

    /**
     * Hours elapsed since [lastUpdatedAt] (ISO-8601 instant string).
     */
    fun hoursElapsedSince(lastUpdatedAt: String): Long = try {
        val updated = java.time.Instant.parse(lastUpdatedAt)
        java.time.Duration.between(updated, java.time.Instant.now()).toHours().coerceAtLeast(0)
    } catch (_: Exception) { 0L }

    /**
     * Hours until a muscle reaches [targetReadiness] from current state.
     * Returns null if already at or above target.
     */
    fun hoursUntilReady(stat: WorkloadStatDto, targetReadiness: Float = Config.READY_THRESHOLD): Long? {
        val current = readiness(stat)
        if (current >= targetReadiness) return null

        val work = stat.rawVolume / Config.WORK_SCALE
        val readinessAfterWorkout = readinessImmediatelyAfter(work)
        if (readinessAfterWorkout >= targetReadiness) return 0L // already there

        // Solve: targetReadiness = 100 - (100 - readinessAfterWorkout) × 0.5^(h/24)
        // → 0.5^(h/24) = (100 - targetReadiness) / (100 - readinessAfterWorkout)
        // → h = 24 × log2((100 - readinessAfterWorkout) / (100 - targetReadiness))
        val fatigue = 100.0 - readinessAfterWorkout
        val targetFatigue = 100.0 - targetReadiness
        if (targetFatigue <= 0) return null
        val hoursTotal = (24.0 * Math.log(fatigue / targetFatigue) / Math.log(2.0)).toLong()
        val hoursAlreadyElapsed = hoursElapsedSince(stat.lastUpdatedAt)
        val remaining = hoursTotal - hoursAlreadyElapsed
        return if (remaining <= 0) null else remaining
    }

    /** Three-state label for readiness %. */
    fun statusLabel(readinessPct: Float): String = when {
        readinessPct >= Config.READY_THRESHOLD    -> "готово"
        readinessPct >= Config.PARTIAL_THRESHOLD  -> "почти"
        else                                      -> "отдыхает"
    }

    /** Hex color for SVG coloring by readiness %. */
    fun svgColor(readinessPct: Float): String = when {
        readinessPct >= Config.READY_THRESHOLD    -> "#CCF71A"
        readinessPct >= Config.PARTIAL_THRESHOLD  -> "#FFC24A"
        else                                      -> "#FF7A3D"
    }
}
