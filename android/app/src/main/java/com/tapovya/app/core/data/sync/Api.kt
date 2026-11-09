package com.tapovya.app.core.data.sync

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.MultipartBody
import retrofit2.http.Multipart
import retrofit2.http.Part
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.DELETE
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * DTOs mirror docs/openapi.json (generated from the FastAPI app).
 * Client-generated UUIDs make every POST an idempotent upsert — safe retries, offline queue.
 */
object SyncDtos {

    @Serializable
    data class RegisterIn(val email: String, val password: String, val displayName: String? = null)

    @Serializable
    data class LoginIn(val email: String, val password: String)

    @Serializable
    data class VisionPreferencesIn(
        val cloudImageConsent: Boolean,
        val dietaryPrefs: List<String>,
        val allergies: List<String>,
        val region: String,
    )

    @Serializable
    data class FoodCandidateOut(
        val foodId: String? = null,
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

    @Serializable
    data class MealPhotoAnalysisOut(
        val provider: String,
        val candidates: List<FoodCandidateOut>,
        val disclaimer: String,
    )

    @Serializable
    data class ProductAnalyzeIn(
        val barcode: String? = null,
        val productName: String? = null,
        val ingredientText: String? = null,
    )

    @Serializable
    data class IngredientFindingOut(
        val name: String,
        val matched: Boolean,
        val category: String,
        val allergenGroup: String? = null,
        val isAddedSugar: Boolean = false,
        val irritant: Boolean = false,
        val note: String? = null,
    )

    @Serializable
    data class ProductAlternativeOut(val title: String, val why: String)

    @Serializable
    data class ProductAnalysisOut(
        val status: String,
        val source: String,
        val analyzedAt: String,
        val productName: String? = null,
        val barcode: String? = null,
        val ingredients: List<IngredientFindingOut>,
        val allergenHits: List<String>,
        val addedSugars: List<String>,
        val unknownCount: Int,
        val totalIngredients: Int,
        val alternatives: List<ProductAlternativeOut>,
        val dataFreshness: String? = null,
        val disclaimer: String,
    )

    @Serializable
    data class TokenOut(val token: String, val tokenExpiresAt: String, val userId: String, val email: String)

    @Serializable
    data class SessionIn(
        val id: String,
        val templateId: String? = null,
        val mode: String,
        val title: String,
        val startedAt: String,
        val endedAt: String? = null,
        val status: String = "active",
        val notes: String? = null,
        val totalVolumeKg: Double = 0.0,
        val durationMin: Double = 0.0,
        val energyKcalLow: Double? = null,
        val energyKcalHigh: Double? = null,
        val avgRpe: Double? = null,
    )

    @Serializable
    data class SetIn(
        val id: String,
        val sessionId: String,
        val exerciseId: String,
        val setIndex: Int,
        val reps: Int,
        val loadKg: Double = 0.0,
        val rpe: Double? = null,
        val restSec: Int = 90,
        val completedAt: String? = null,
        val source: String = "manual",
    )

    @Serializable
    data class MealIn(
        val id: String,
        val loggedAt: String,
        val mealType: String,
        val status: String = "draft",
        val source: String = "manual",
        val notes: String? = null,
    )

    @Serializable
    data class MealItemIn(
        val id: String,
        val foodName: String,
        val foodId: String? = null,
        val portionG: Double,
        val kcal: Double,
        val proteinG: Double = 0.0,
        val carbsG: Double = 0.0,
        val fatG: Double = 0.0,
        val confidence: Double? = null,
        val source: String = "user_confirmed",
    )

    @Serializable
    data class MealWithItems(val meal: MealIn, val items: List<MealItemIn>)

    @Serializable
    data class SkinHairEntryIn(
        val id: String,
        val journalType: String,
        val capturedAt: String,
        val zone: String = "face",
        val lightingNote: String? = null,
        val angleNote: String? = null,
        val notes: String? = null,
        val routineSteps: List<String> = emptyList(),
        val concernTags: List<String> = emptyList(),
        val deletedAt: String? = null,
    )

    @Serializable
    data class ProductScanIn(
        val id: String,
        val scannedAt: String,
        val barcode: String? = null,
        val productName: String? = null,
        val brand: String? = null,
        val source: String = "user_entry",
        val status: String = "analyzed",
        val result: Map<String, String> = emptyMap(), // provenance summary only; full analysis stays local
        val inputText: String? = null,
        val note: String? = null,
    )

    @Serializable
    data class MovementObservationIn(
        val id: String,
        val sessionId: String,
        val exerciseId: String,
        val repCount: Int,
        val confidence: Double,
        val method: String = "pose_angle",
        @SerialName("duration_s") val durationSec: Double? = null,
        val notes: String? = null,
    )

    @Serializable
    data class SyncPullOut(
        val serverTime: String,
        val sessions: List<SessionIn> = emptyList(),
        val sets: List<SetIn> = emptyList(),
        val movementObservations: List<MovementObservationIn> = emptyList(),
        val meals: List<MealPull> = emptyList(),
        val productScans: List<ProductScanPull> = emptyList(),
        val skinhairEntries: List<SkinHairEntryIn> = emptyList(),
    ) {
        @Serializable
        data class MealPull(
            val id: String,
            val loggedAt: String,
            val mealType: String,
            val status: String,
            val source: String,
            val notes: String? = null,
            val items: List<MealItemIn> = emptyList(),
            val deletedAt: String? = null,
        )

        @Serializable
        data class ProductScanPull(
            val id: String,
            val scannedAt: String,
            val barcode: String? = null,
            val productName: String? = null,
            val brand: String? = null,
            val source: String = "user_entry",
            val status: String = "analyzed",
            val inputText: String? = null,
            val note: String? = null,
            val deletedAt: String? = null,
        )
    }

    @Serializable
    data class ErrorBody(val code: String? = null, val message: String? = null, val traceId: String? = null)
}

interface TapovyaApi {
    @POST("api/auth/register")
    suspend fun register(@Body body: SyncDtos.RegisterIn): SyncDtos.TokenOut

    @POST("api/auth/login")
    suspend fun login(@Body body: SyncDtos.LoginIn): SyncDtos.TokenOut

    @POST("api/auth/logout")
    suspend fun logout()

    @PATCH("api/preferences")
    suspend fun updateVisionPreferences(@Body body: SyncDtos.VisionPreferencesIn)

    @Multipart
    @POST("api/ai/meal-photo/analyze")
    suspend fun analyzeMealPhoto(
        @Query("meal_type") mealType: String,
        @Part image: MultipartBody.Part,
    ): SyncDtos.MealPhotoAnalysisOut

    @POST("api/products/analyze")
    suspend fun analyzeProduct(@Body body: SyncDtos.ProductAnalyzeIn): SyncDtos.ProductAnalysisOut

    @POST("api/sessions")
    suspend fun upsertSession(@Body body: SyncDtos.SessionIn)

    @POST("api/sets")
    suspend fun upsertSets(@Body body: List<SyncDtos.SetIn>)

    @POST("api/meals")
    suspend fun upsertMeal(@Body body: SyncDtos.MealIn)

    @DELETE("api/meals/{id}")
    suspend fun deleteMeal(@Path("id") id: String)

    @POST("api/meals/{id}/items")
    suspend fun upsertMealItems(@Path("id") mealId: String, @Body body: List<SyncDtos.MealItemIn>)

    @POST("api/skinhair/entries")
    suspend fun upsertSkinHair(@Body body: SyncDtos.SkinHairEntryIn)

    @DELETE("api/skinhair/entries/{id}")
    suspend fun deleteSkinHair(@Path("id") id: String)

    @POST("api/product-scans")
    suspend fun upsertScan(@Body body: SyncDtos.ProductScanIn)

    @DELETE("api/product-scans/{id}")
    suspend fun deleteScan(@Path("id") id: String)

    @POST("api/movement-observations")
    suspend fun upsertObservation(@Body body: SyncDtos.MovementObservationIn)

    @GET("api/sync/pull")
    suspend fun pull(@Query("since") since: String? = null): SyncDtos.SyncPullOut
}
