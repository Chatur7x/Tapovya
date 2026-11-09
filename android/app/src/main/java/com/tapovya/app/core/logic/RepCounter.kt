package com.tapovya.app.core.logic

/**
 * Angle-based rep counting with hysteresis + confidence gating.
 *
 * Pure logic — unit tested with synthetic joint-angle signals. The camera layer
 * (MlKitPoseAnalyzer) feeds smoothed joint angles in; this decides reps.
 * Reps are only counted while confidence >= threshold; every count is user-correctable.
 */
class RepCounter(
    private val bottomAngleDeg: Double,
    private val topAngleDeg: Double,
    private val minConfidence: Double = 0.6,
    private val smoothingAlpha: Double = 0.35,
) {
    enum class Phase { TOP, DESCENDING, BOTTOM, ASCENDING }

    var phase: Phase = Phase.TOP
        private set
    var reps: Int = 0
        private set
    private var smoothedAngle: Double? = null

    sealed class Event {
        data class RepCompleted(val count: Int) : Event()
        data class PhaseChanged(val phase: Phase) : Event()
    }

    /**
     * Feed one angle sample (degrees) + landmark confidence (0..1).
     * Canonical hysteresis: a rep is one full bottom->top transition.
     * Returns an event when a rep completes or the phase flips.
     */
    fun onSample(rawAngleDeg: Double, confidence: Double): Event? {
        if (confidence < minConfidence) return null // low visibility: count nothing, say so
        val prev = smoothedAngle
        val angle = prev?.let { prev + smoothingAlpha * (rawAngleDeg - prev) } ?: rawAngleDeg
        smoothedAngle = angle

        val oldPhase = phase
        when (phase) {
            Phase.TOP -> if (angle < topAngleDeg) phase = Phase.DESCENDING
            Phase.DESCENDING -> if (angle <= bottomAngleDeg) phase = Phase.BOTTOM
            Phase.BOTTOM -> if (angle > bottomAngleDeg) phase = Phase.ASCENDING
            Phase.ASCENDING -> if (angle >= topAngleDeg) {
                reps += 1
                phase = Phase.TOP
                return Event.RepCompleted(reps)
            }
        }
        return if (oldPhase != phase) Event.PhaseChanged(phase) else null
    }

    /** User correction: +/- adjust (e.g., miscounted reps from a bad camera angle). */
    fun adjust(delta: Int) {
        reps = (reps + delta).coerceAtLeast(0)
    }

    fun reset() {
        reps = 0
        phase = Phase.TOP
        smoothedAngle = null
    }

    companion object {
        /** Configs for the explicitly supported movement set. */
        fun forExercise(exerciseId: String): RepCounter? = when (exerciseId) {
            "bodyweight_squat" -> RepCounter(bottomAngleDeg = 95.0, topAngleDeg = 160.0)
            "push_up" -> RepCounter(bottomAngleDeg = 85.0, topAngleDeg = 155.0)
            "bicep_curl" -> RepCounter(bottomAngleDeg = 45.0, topAngleDeg = 150.0)
            else -> null // unsupported movement: manual logging only
        }
    }
}
