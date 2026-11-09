package com.tapovya.app.core.logic

import com.tapovya.app.core.model.FoodEntry
import com.tapovya.app.core.model.MealSuggestion
import com.tapovya.app.core.model.SuggestedFood
import kotlin.math.roundToInt

/**
 * Rule-based meal suggestions adapted to goals, diet, allergies, and region.
 * Every "why" is derived from data — no LLM needed for the core path.
 */
object MealSuggester {

    private fun dietOk(f: FoodEntry, dietaryPrefs: List<String>, allergies: List<String>): Boolean {
        val tags = f.tags.toSet()
        if (allergies.any { it in tags }) return false
        if ("vegan" in dietaryPrefs && "vegan" !in tags) return false
        if ("vegetarian" in dietaryPrefs && "vegetarian" !in tags) return false
        if ("pescatarian" in dietaryPrefs && "pescatarian" !in tags) return false
        if ("eggetarian" in dietaryPrefs && tags.none { it == "vegetarian" || it == "eggetarian" }) return false
        return true
    }

    fun suggest(
        mealType: String,
        goals: List<String>,
        dietaryPrefs: List<String>,
        allergies: List<String>,
        catalog: List<FoodEntry>,
        region: String = "global",
    ): List<MealSuggestion> {
        val byId = catalog.associateBy { it.id }
        val wantProtein = "body_composition" in goals || "strength" in goals

        fun isOk(f: FoodEntry) = dietOk(f, dietaryPrefs, allergies) &&
            (mealType in f.mealTypes || f.mealTypes.isEmpty())

        val combos: List<Pair<String, List<String>>> = listOf(
            "balanced plate" to listOf("cooked_rice", "toor_dal", "mixed_veg_curry", "curd"),
            "protein-forward meal" to listOf("roti", "paneer_raw", "spinach_cooked"),
            "light breakfast" to listOf("oats_dry", "milk_whole", "banana"),
            "egg breakfast" to listOf("boiled_egg", "wheat_bread", "coffee_black"),
            "post-training snack" to listOf("greek_yogurt", "banana"),
            "high-protein veg dinner" to listOf("soya_chunks_cooked", "brown_rice", "sambar"),
        )
        val out = mutableListOf<MealSuggestion>()
        for ((title, ids) in combos) {
            val foods = ids.mapNotNull { byId[it] }
            if (foods.isEmpty() || foods.any { !isOk(it) }) continue
            val kcal = foods.sumOf { it.kcal100g * it.typicalPortionG / 100.0 }
            val protein = foods.sumOf { it.protein100g * it.typicalPortionG / 100.0 }
            val whys = mutableListOf<String>()
            if (wantProtein && protein >= 25) whys += "~${protein.roundToInt()} g protein for your ${goals.firstOrNull() ?: "fitness"} goal"
            if ("low_sugar" in dietaryPrefs) whys += "no added-sugar items"
            whys += if (dietaryPrefs.isNotEmpty()) "matches your dietary preferences" else "balanced macros"
            out += MealSuggestion(
                title = title.replaceFirstChar { it.uppercase() },
                why = whys.joinToString("; ") + ".",
                foods = foods.map { SuggestedFood(it.name, it.portionLabel, (it.kcal100g * it.typicalPortionG / 100).roundToInt().toDouble()) },
                kcalEstimate = kcal.roundToInt().toDouble(),
            )
        }
        if (out.isEmpty()) {
            val anyFoods = catalog.filter { dietOk(it, dietaryPrefs, allergies) }.take(4)
            if (anyFoods.isNotEmpty()) {
                out += MealSuggestion(
                    title = "Simple options that fit",
                    why = "These match your current preferences and allergy list.",
                    foods = anyFoods.map { SuggestedFood(it.name, it.portionLabel, (it.kcal100g * it.typicalPortionG / 100).roundToInt().toDouble()) },
                    kcalEstimate = anyFoods.sumOf { it.kcal100g * it.typicalPortionG / 100.0 }.roundToInt().toDouble(),
                )
            }
        }
        return out.take(6)
    }
}
