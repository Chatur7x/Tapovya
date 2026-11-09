package com.tapovya.app.core.logic

import com.tapovya.app.core.model.TrainingSession
import kotlin.math.roundToInt

/** Session totals — deterministic code, never LLM output. */
object WorkoutMath {

    /** Volume = sum(reps x load). Bodyweight exercises contribute 0 unless a load is entered. */
    fun totalVolume(sets: List<Pair<Int, Double>>): Double =
        sets.sumOf { (reps, load) -> reps * load }

    fun avgRpe(rpes: List<Double>): Double? =
        if (rpes.isEmpty()) null else (rpes.average() * 10).roundToInt() / 10.0

    fun durationMin(startEpochMs: Long, endEpochMs: Long): Double =
        ((endEpochMs - startEpochMs) / 60000.0).coerceAtLeast(0.0)

    /** Sets volume/duration/energy fields on a completed session (in place copy returned). */
    fun finalize(
        session: TrainingSession,
        sets: List<com.tapovya.app.core.model.SetLog>,
        mets: List<Double>,
        weightKg: Double,
    ): TrainingSession {
        val volume = totalVolume(sets.map { it.reps to it.loadKg })
        val duration = session.endedAtEpochMs?.let { durationMin(session.startedAtEpochMs, it) } ?: 0.0
        val (lo, hi) = EnergyMath.range(EnergyMath.blendedMet(mets), weightKg, duration)
        return session.copy(
            totalVolumeKg = (volume * 10).roundToInt() / 10.0,
            durationMin = (duration * 10).roundToInt() / 10.0,
            energyKcalLow = lo,
            energyKcalHigh = hi,
            avgRpe = avgRpe(sets.mapNotNull { it.rpe }),
        )
    }
}
