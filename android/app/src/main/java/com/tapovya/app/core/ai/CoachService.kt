package com.tapovya.app.core.ai

import com.tapovya.app.core.data.Catalog
import com.tapovya.app.core.data.repo.AppRepository
import com.tapovya.app.core.data.db.TapovyaDatabase
import com.tapovya.app.core.data.sync.SyncDtos
import com.tapovya.app.core.data.sync.SyncEngine
import com.tapovya.app.core.logic.CoachRules
import com.tapovya.app.core.logic.DemoFoodVision
import com.tapovya.app.core.logic.IngredientAnalyzer
import com.tapovya.app.core.logic.MealSuggester
import com.tapovya.app.core.model.CoachMessage
import com.tapovya.app.core.model.FoodCandidate
import com.tapovya.app.core.model.MealPhotoAnalysis
import com.tapovya.app.core.model.MealSuggestion
import com.tapovya.app.core.model.ProductAnalysisResult
import com.tapovya.app.core.model.IngredientFinding
import com.tapovya.app.core.model.ProductAlternative
import kotlinx.coroutines.flow.first
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.LocalDate

/**
 * The single user-facing "Tapovya Coach" facade. Internally it routes to narrowly
 * scoped services (training, meal vision, product, skin/hair) — but the user only
 * ever talks to one coach.
 *
 * DEFAULT: fully local, deterministic, offline. No API keys, no network.
 * The optional LLM layer (when configured in Settings) only rewrites explanation
 * text; numbers always come from the deterministic calculators.
 */
class CoachService(
    private val repo: AppRepository,
    private val settings: com.tapovya.app.core.data.prefs.SettingsStore,
    private val db: TapovyaDatabase,
    private val llm: CoachLlm? = null,
) {

    suspend fun ask(question: String): CoachMessage {
        val prefs = settings.snapshotPrefs()
        val profile = settings.snapshotProfile()
        val dayMs = 24 * 60 * 60 * 1000L
        val snap = CoachRules.Snapshot(
            last7dSessions = repo.sessionsSince(System.currentTimeMillis() - 7 * dayMs),
            last7dMeals = repo.mealsOn(LocalDate.now().minusDays(6)) +
                repo.mealsOn(LocalDate.now().minusDays(5)) + repo.mealsOn(LocalDate.now().minusDays(4)) +
                repo.mealsOn(LocalDate.now().minusDays(3)) + repo.mealsOn(LocalDate.now().minusDays(2)) +
                repo.mealsOn(LocalDate.now().minusDays(1)) + repo.mealsOn(LocalDate.now()),
            skinHairEntries = repo.allSkinHairEntries(),
        )
        val grounding = CoachRules.answer(question, snap, profile.weightKg, profile.experienceLevel)
        val actions = CoachRules.suggestedActions(question)
        var text = grounding.joinToString("\n") { it.statement }

        // Optional LLM polish — rewrite only, never recompute; silent fallback.
        llm?.let { provider ->
            text = runCatching { provider.rewrite(text, question) }.getOrDefault(text)
        }
        val msg = CoachMessage(
            id = repo.newId(), role = "coach", text = text,
            grounding = grounding, actions = actions,
            createdAtEpochMs = System.currentTimeMillis(),
        )
        repo.addCoachMessage(msg)
        return msg
    }

    /** Local (default) meal-vision: explicitly labeled demo simulation. */
    suspend fun analyzeMealPhoto(
        imageBytes: ByteArray,
        mealType: String,
        prefs: com.tapovya.app.core.model.Preferences,
    ): MealPhotoAnalysis {
        val server = settings.serverConfig.first()
        if (!server.connected || !prefs.cloudImageConsent) {
            return DemoFoodVision.analyze(imageBytes, mealType, prefs.dietaryPrefs, prefs.allergies, Catalog.foods, prefs.region)
        }
        val api = SyncEngine(db, settings).apiFor(server.url, server.token)
        api.updateVisionPreferences(
            SyncDtos.VisionPreferencesIn(true, prefs.dietaryPrefs, prefs.allergies, prefs.region),
        )
        val image = MultipartBody.Part.createFormData(
            "image",
            "meal.jpg",
            imageBytes.toRequestBody("image/jpeg".toMediaType()),
        )
        val result = api.analyzeMealPhoto(mealType, image)
        return MealPhotoAnalysis(
            provider = result.provider,
            candidates = result.candidates.map {
                FoodCandidate(
                    it.foodId, it.foodName, it.portionOptionsG, it.selectedPortionG,
                    it.kcal, it.proteinG, it.carbsG, it.fatG, it.confidence, it.rationale,
                )
            },
            disclaimer = result.disclaimer,
        )
    }

    fun scaleCandidate(candidate: FoodCandidate, portionG: Double): FoodCandidate {
        val food = Catalog.foods.find { it.id == candidate.foodId } ?: return candidate
        val s = portionG / candidate.selectedPortionG
        return candidate.copy(
            selectedPortionG = portionG,
            kcal = candidate.kcal * s,
            proteinG = candidate.proteinG * s,
            carbsG = candidate.carbsG * s,
            fatG = candidate.fatG * s,
        )
    }

    fun suggestions(mealType: String, prefs: com.tapovya.app.core.model.Preferences): List<MealSuggestion> =
        MealSuggester.suggest(mealType, prefs.goals, prefs.dietaryPrefs, prefs.allergies, Catalog.foods, prefs.region)

    suspend fun analyzeProduct(ingredientText: String?, barcode: String?, productName: String?): ProductAnalysisResult {
        val server = settings.serverConfig.first()
        if (!server.connected) return IngredientAnalyzer.analyze(ingredientText, barcode, productName)
        val remote = runCatching {
            SyncEngine(db, settings).apiFor(server.url, server.token)
                .analyzeProduct(SyncDtos.ProductAnalyzeIn(barcode, productName, ingredientText))
        }.getOrNull() ?: return IngredientAnalyzer.analyze(ingredientText, barcode, productName)
        return ProductAnalysisResult(
            status = remote.status,
            source = remote.source,
            analyzedAtEpochMs = java.time.Instant.parse(remote.analyzedAt).toEpochMilli(),
            productName = remote.productName,
            barcode = remote.barcode,
            ingredients = remote.ingredients.map {
                IngredientFinding(it.name, it.matched, it.category, it.allergenGroup, it.isAddedSugar, it.irritant, it.note)
            },
            allergenHits = remote.allergenHits,
            addedSugars = remote.addedSugars,
            unknownCount = remote.unknownCount,
            totalIngredients = remote.totalIngredients,
            alternatives = remote.alternatives.map { ProductAlternative(it.title, it.why) },
            dataFreshness = remote.dataFreshness,
            disclaimer = remote.disclaimer,
        )
    }

    fun weeklyReview(weekStart: LocalDate): com.tapovya.app.core.model.WeeklyReview {
        val zone = java.time.ZoneId.systemDefault()
        val from = weekStart.atStartOfDay(zone).toInstant().toEpochMilli()
        val to = weekStart.plusDays(7).atStartOfDay(zone).toInstant().toEpochMilli()
        val sessions = runBlocking { repo.sessionsSince(from).filter { it.startedAtEpochMs < to } }
        val meals = runBlocking {
            (0 until 7).flatMap { repo.mealsOn(weekStart.plusDays(it.toLong())) }
        }
        val photos = runBlocking { repo.allSkinHairEntries().count { it.photoUri != null } }
        return CoachRules.weeklyReview(weekStart, sessions, meals, photos)
    }

    private fun <T> runBlocking(block: suspend () -> T): T = kotlinx.coroutines.runBlocking { block() }
}

/** Optional text-rewrite layer backed by an OpenAI-compatible endpoint configured in Settings. */
interface CoachLlm {
    suspend fun rewrite(groundedText: String, question: String): String
}
