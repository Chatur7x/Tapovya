package com.tapovya.app.core.logic

import kotlin.math.roundToInt

/**
 * Deterministic nutrition arithmetic. No LLM ever touches these numbers.
 * Values are reference-table estimates scaled by portion — labeled as estimates in UI.
 */
object NutritionMath {

    data class Per100(val kcal: Double, val proteinG: Double, val carbsG: Double, val fatG: Double)

    data class Totals(val kcal: Double, val proteinG: Double, val carbsG: Double, val fatG: Double) {
        operator fun plus(o: Totals) = Totals(
            kcal + o.kcal, proteinG + o.proteinG, carbsG + o.carbsG, fatG + o.fatG,
        )
    }

    fun scale(per100: Per100, grams: Double): Totals = Totals(
        kcal = per100.kcal * grams / 100.0,
        proteinG = per100.proteinG * grams / 100.0,
        carbsG = per100.carbsG * grams / 100.0,
        fatG = per100.fatG * grams / 100.0,
    )

    /** Macro-derived kcal (4/4/9) — used for plausibility cross-checks, never silently corrected. */
    fun kcalFromMacros(proteinG: Double, carbsG: Double, fatG: Double): Double =
        proteinG * 4 + carbsG * 4 + fatG * 9

    /** Returns warnings when stated kcal and macro-derived kcal disagree by more than 35%. */
    fun plausibilityWarnings(kcal: Double, proteinG: Double, carbsG: Double, fatG: Double): List<String> {
        val warnings = mutableListOf<String>()
        val fromMacros = kcalFromMacros(proteinG, carbsG, fatG)
        if (fromMacros > 0) {
            val diff = kotlin.math.abs(fromMacros - kcal) / maxOf(fromMacros, kcal)
            if (diff > 0.35) {
                warnings += "Stated kcal (${kcal.roundToInt()}) differs from macro-derived (${fromMacros.roundToInt()}) by ${(diff * 100).roundToInt()}%."
            }
        }
        if (listOf(kcal, proteinG, carbsG, fatG).any { it < 0 }) warnings += "Negative nutrition values."
        if (kcal > 5000) warnings += "Single item above 5000 kcal — please double-check the portion."
        return warnings
    }

    fun sum(items: List<Totals>): Totals =
        items.fold(Totals(0.0, 0.0, 0.0, 0.0)) { acc, t -> acc + t }

    /** Supportive daily bounds — flags for review, never judgement or restriction encouragement. */
    fun dailyKcalNotes(totalKcal: Double): List<String> = buildList {
        if (totalKcal in 1.0..799.0) add("Logged intake is very low today. Consider whether anything is missing.")
        if (totalKcal > 5000) add("Logged intake is very high today — a portion may need review.")
    }
}
