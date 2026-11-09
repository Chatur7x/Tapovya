package com.tapovya.app.core.logic

import com.tapovya.app.core.model.FoodCandidate
import com.tapovya.app.core.model.FoodEntry
import com.tapovya.app.core.model.MealPhotoAnalysis
import kotlin.math.roundToInt

/**
 * DEMO meal-vision provider: deterministic, on-device, no network, no API key.
 *
 * IMPORTANT: this is a SIMULATED analysis — it does NOT recognize food in images.
 * Candidates are seeded by image bytes so the review/confirm flow is fully
 * exercisable offline. The UI labels every result "Demo analysis (simulated)".
 * Swap in a real provider via FoodVisionProvider (core/ai).
 */
object DemoFoodVision {

    const val PROVIDER_NAME = "demo-mock"
    const val DISCLAIMER =
        "Estimates only. Portion sizes and nutrition are approximations, not measurements. " +
            "Review and edit before saving — you confirm what goes in your log. " +
            "Simulated demo analysis — not real image recognition."

    fun analyze(
        imageBytes: ByteArray,
        mealType: String,
        dietaryPrefs: List<String>,
        allergies: List<String>,
        catalog: List<FoodEntry>,
        region: String = "global",
    ): MealPhotoAnalysis {
        val seed = imageBytes.fold(1125899906842597L) { acc, b -> 31 * acc + b }
        val rng = kotlin.random.Random(seed)

        val pool = catalog.filter {
            mealType in it.mealTypes && dietOk(it, dietaryPrefs, allergies)
        }.ifEmpty { catalog.filter { dietOk(it, dietaryPrefs, allergies) } }
        // Region bias: local foods first, but never exclude global staples.
        val sorted = pool.sortedBy { if (it.region == region) 0 else 1 }
        val candidates = sorted.take(maxOf(6, sorted.size / 2)).let { p ->
            rng.sample(p, if (mealType == "snack") 2 else 3).map { f ->
                val portion = (f.typicalPortionG * rng.nextDouble(0.85, 1.15)).roundToInt().coerceAtLeast(10).toDouble()
                candidate(f, portion, rng.nextDouble(0.35, 0.7))
            }
        }
        return MealPhotoAnalysis(PROVIDER_NAME, candidates, DISCLAIMER)
    }

    private fun dietOk(f: FoodEntry, dietaryPrefs: List<String>, allergies: List<String>): Boolean {
        val tags = f.tags.toSet()
        if (allergies.any { it in tags }) return false
        if ("vegan" in dietaryPrefs && "vegan" !in tags) return false
        if ("vegetarian" in dietaryPrefs && "vegetarian" !in tags) return false
        if ("pescatarian" in dietaryPrefs && "pescatarian" !in tags) return false
        return true
    }

    fun candidate(f: FoodEntry, portionG: Double, confidence: Double): FoodCandidate {
        val s = portionG / 100.0
        val options = (listOf(0.5, 1.0, 1.5).map { (f.typicalPortionG * it).roundToInt().toDouble() } + portionG).distinct().sorted()
        return FoodCandidate(
            foodId = f.id,
            foodName = f.name,
            portionOptionsG = options,
            selectedPortionG = portionG,
            kcal = (f.kcal100g * s * 10).roundToInt() / 10.0,
            proteinG = (f.protein100g * s * 10).roundToInt() / 10.0,
            carbsG = (f.carbs100g * s * 10).roundToInt() / 10.0,
            fatG = (f.fat100g * s * 10).roundToInt() / 10.0,
            confidence = (confidence * 100).roundToInt() / 100.0,
            rationale = "Reference values: ${f.kcal100g.roundToInt()} kcal per 100 g.",
        )
    }
}

private fun <T> kotlin.random.Random.sample(list: List<T>, n: Int): List<T> {
    if (n >= list.size) return list
    val copy = list.toMutableList()
    val out = mutableListOf<T>()
    repeat(n) {
        val idx = nextInt(copy.size)
        out += copy.removeAt(idx)
    }
    return out
}
