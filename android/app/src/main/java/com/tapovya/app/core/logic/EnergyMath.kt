package com.tapovya.app.core.logic

import kotlin.math.roundToInt

/**
 * Energy expenditure — MET formula with an honest range. Docs: docs/calculations.md.
 *
 * kcal/min = MET x 3.5 x weightKg / 200   (population-average approximation)
 * Reported range: central x 0.8 .. central x 1.2 — an ESTIMATE, never "calories burned".
 */
object EnergyMath {

    fun kcalPerMinute(met: Double, weightKg: Double): Double =
        met * 3.5 * weightKg / 200.0

    fun range(met: Double, weightKg: Double, durationMin: Double): Pair<Double, Double> {
        if (met <= 0 || weightKg <= 0 || durationMin <= 0) return 0.0 to 0.0
        val central = kcalPerMinute(met, weightKg) * durationMin
        return (central * 0.8).roundToInt().toDouble() to (central * 1.2).roundToInt().toDouble()
    }

    /** Blended MET for a session mixing exercises (time-weighted by sets as a proxy). */
    fun blendedMet(mets: List<Double>): Double =
        if (mets.isEmpty()) 5.0 else mets.average().coerceIn(1.5, 14.0)

    fun formatRange(range: Pair<Double, Double>): String =
        "${range.first.roundToInt()}–${range.second.roundToInt()} kcal (est.)"
}
