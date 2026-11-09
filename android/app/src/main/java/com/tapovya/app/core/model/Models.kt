package com.tapovya.app.core.model

import kotlinx.serialization.Serializable

/** Domain models. Room entities map to these; UUID strings are the id format everywhere. */

data class UserProfile(
    val displayName: String = "Athlete",
    val sex: String? = null,
    val birthYear: Int? = null,
    val heightCm: Double? = null,
    val weightKg: Double? = null,
    val experienceLevel: String = "beginner", // beginner|intermediate|advanced
    val units: String = "metric", // metric|imperial
)

data class Preferences(
    val goals: List<String> = emptyList(),
    val activityLevel: String = "moderate",
    val dietaryPrefs: List<String> = emptyList(),
    val allergies: List<String> = emptyList(),
    val equipment: List<String> = listOf("bodyweight"),
    val region: String = "global",
    val notificationsEnabled: Boolean = true,
    val cloudImageConsent: Boolean = false,
)

enum class ConsentKind { CAMERA_USE, MEDIA_STORAGE_LOCAL, CLOUD_IMAGE_ANALYSIS, HEALTH_CONNECT, NOTIFICATIONS }

data class Consent(val kind: ConsentKind, val granted: Boolean, val textVersion: String)

data class Exercise(
    val id: String,
    val name: String,
    val modes: List<String>,
    val equipment: String,
    val muscleGroups: List<String>,
    val met: Double,
    val instructions: String = "",
    val poseSupported: Boolean = false,
)

data class TemplateBlock(
    val exerciseId: String,
    val sets: Int,
    val reps: String, // "8-10", "45s", "5"
    val restSec: Int,
    val rpeTarget: Double? = null,
)

data class WorkoutTemplate(
    val id: String,
    val name: String,
    val mode: String,
    val goal: String,
    val daysPerWeek: Int,
    val blocks: List<TemplateBlock>,
)

data class SetLog(
    val id: String,
    val sessionId: String,
    val exerciseId: String,
    val setIndex: Int,
    val reps: Int,
    val loadKg: Double,
    val rpe: Double? = null,
    val restSec: Int = 90,
    val completedAtEpochMs: Long? = null,
    val source: String = "manual", // manual | camera_observed
)

data class TrainingSession(
    val id: String,
    val templateId: String? = null,
    val mode: String,
    val title: String,
    val startedAtEpochMs: Long,
    val endedAtEpochMs: Long? = null,
    val status: String = "active", // planned|active|completed|abandoned
    val notes: String? = null,
    val totalVolumeKg: Double = 0.0,
    val durationMin: Double = 0.0,
    val energyKcalLow: Double? = null,
    val energyKcalHigh: Double? = null,
    val avgRpe: Double? = null,
)

data class MovementObservation(
    val id: String,
    val sessionId: String,
    val exerciseId: String,
    val repCount: Int,
    val confidence: Double,
    val method: String = "pose_angle",
    val durationSec: Double? = null,
    val notes: String? = null,
)

data class MealItem(
    val id: String,
    val mealId: String,
    val foodName: String,
    val foodId: String? = null,
    val portionG: Double,
    val kcal: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val confidence: Double? = null, // present for vision estimates
    val source: String = "user_confirmed", // user_confirmed | vision_estimate
)

data class Meal(
    val id: String,
    val loggedAtEpochMs: Long,
    val mealType: String, // breakfast|lunch|dinner|snack
    val status: String = "draft", // draft|confirmed
    val source: String = "manual", // manual|photo
    val photoUri: String? = null, // local file uri (device-only)
    val notes: String? = null,
    val items: List<MealItem> = emptyList(),
)

data class FoodEntry(
    val id: String,
    val name: String,
    val kcal100g: Double,
    val protein100g: Double,
    val carbs100g: Double,
    val fat100g: Double,
    val typicalPortionG: Double,
    val portionLabel: String,
    val tags: List<String>,
    val mealTypes: List<String>,
    val region: String,
)

@Serializable
data class IngredientFinding(
    val name: String,
    val matched: Boolean,
    val category: String = "unknown",
    val allergenGroup: String? = null,
    val isAddedSugar: Boolean = false,
    val irritant: Boolean = false,
    val note: String? = null,
)

@Serializable
data class ProductAnalysisResult(
    val status: String, // analyzed | insufficient_data
    val source: String, // user_entry | openfoodfacts | local_rules
    val analyzedAtEpochMs: Long,
    val productName: String? = null,
    val barcode: String? = null,
    val ingredients: List<IngredientFinding>,
    val allergenHits: List<String>,
    val addedSugars: List<String>,
    val unknownCount: Int,
    val totalIngredients: Int,
    val alternatives: List<ProductAlternative>,
    val dataFreshness: String? = null,
    val disclaimer: String,
) {
    companion object {
        const val DISCLAIMER =
            "Ingredient analysis is informational, from the label text and a fixed reference knowledge base. " +
                "Not a safety verdict — all substances are chemicals; what matters is concentration, your " +
                "allergies, and your skin's tolerance. See a professional for medical decisions."
    }
}

@Serializable
data class ProductAlternative(val title: String, val why: String)

data class ProductScan(
    val id: String,
    val scannedAtEpochMs: Long,
    val barcode: String? = null,
    val productName: String? = null,
    val brand: String? = null,
    val source: String = "user_entry",
    val status: String = "analyzed",
    val result: ProductAnalysisResult? = null,
    val inputText: String? = null,
    val note: String? = null,
)

data class SkinHairEntry(
    val id: String,
    val journalType: String, // skin | hair
    val capturedAtEpochMs: Long,
    val zone: String = "face",
    val photoUri: String? = null, // local file (device-only by default)
    val lightingNote: String? = null,
    val angleNote: String? = null,
    val notes: String? = null,
    val routineSteps: List<String> = emptyList(),
    val concernTags: List<String> = emptyList(),
)

@Serializable
enum class GroundingSource { USER_DATA, GENERAL_GUIDANCE, ESTIMATE }

@Serializable
data class GroundedStatement(val statement: String, val source: GroundingSource)

@Serializable
data class CoachAction(val label: String, val target: String)

data class CoachMessage(
    val id: String,
    val role: String, // user | coach
    val text: String,
    val grounding: List<GroundedStatement> = emptyList(),
    val actions: List<CoachAction> = emptyList(),
    val createdAtEpochMs: Long,
)

data class FoodCandidate(
    val foodId: String?,
    val foodName: String,
    val portionOptionsG: List<Double>,
    val selectedPortionG: Double,
    val kcal: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val confidence: Double,
    val rationale: String,
)

data class MealPhotoAnalysis(
    val provider: String, // demo-mock | llm:<model>
    val candidates: List<FoodCandidate>,
    val disclaimer: String,
)

data class MealSuggestion(
    val title: String,
    val why: String,
    val foods: List<SuggestedFood>,
    val kcalEstimate: Double,
)

data class SuggestedFood(val name: String, val portionLabel: String, val kcal: Double)

data class WeeklyMetrics(
    val weekStartIso: String,
    val sessionsDone: Int,
    val sessionsPlanned: Int,
    val adherencePct: Double,
    val volumeKg: Double,
    val durationMin: Double,
    val mealsLoggedDays: Int,
    val avgKcalPerDay: Double?,
    val photoEntries: Int,
)

data class Citation(val refType: String, val refId: String, val date: String, val detail: String)

data class WeeklyReview(
    val metrics: WeeklyMetrics,
    val reviewText: String,
    val citations: List<Citation>,
)
