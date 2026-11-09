package com.tapovya.app

import com.tapovya.app.core.data.sync.SyncDtos
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalSerializationApi::class)
class SyncDtoTest {
    private val json = Json {
        ignoreUnknownKeys = true
        namingStrategy = JsonNamingStrategy.SnakeCase
    }

    @Test
    fun loginResponseMatchesBackendSnakeCase() {
        val token = json.decodeFromString<SyncDtos.TokenOut>(
            """{"token":"abc","token_expires_at":"2026-12-01T00:00:00Z","user_id":"user-1","email":"a@b.com"}""",
        )
        assertEquals("user-1", token.userId)
        assertEquals("2026-12-01T00:00:00Z", token.tokenExpiresAt)
    }

    @Test
    fun mealVisionResponseMatchesBackendSnakeCase() {
        val response = json.decodeFromString<SyncDtos.MealPhotoAnalysisOut>(
            """{"provider":"llm:vision","candidates":[{"food_id":"idli","food_name":"Idli","portion_options_g":[40.0,80.0],"selected_portion_g":80.0,"kcal":106.0,"protein_g":2.7,"carbs_g":22.4,"fat_g":0.3,"confidence":0.7,"rationale":"visible"}],"disclaimer":"estimate","trace_id":"t"}""",
        )
        assertEquals("idli", response.candidates.single().foodId)
        assertEquals(80.0, response.candidates.single().selectedPortionG, 0.001)
    }

    @Test
    fun productAnalysisResponseMatchesBackendSnakeCase() {
        val response = json.decodeFromString<SyncDtos.ProductAnalysisOut>(
            """{"status":"analyzed","source":"openfoodfacts","analyzed_at":"2026-11-08T10:00:00Z","ingredients":[{"name":"Sugar","matched":true,"category":"sweetener","allergen_group":null,"is_added_sugar":true,"irritant":false}],"allergen_hits":[],"added_sugars":["Sugar"],"unknown_count":0,"total_ingredients":1,"alternatives":[],"disclaimer":"info"}""",
        )
        assertEquals("openfoodfacts", response.source)
        assertTrue(response.ingredients.single().isAddedSugar)
    }

    @Test
    fun movementDurationUsesBackendField() {
        val body = json.encodeToString(
            SyncDtos.MovementObservationIn.serializer(),
            SyncDtos.MovementObservationIn("o", "s", "squat", 8, 0.9, durationSec = 15.0),
        )
        assertTrue(body.contains("\"duration_s\":15.0"))
    }

    @Test
    fun pullAcceptsNestedProductResults() {
        val body = """{"server_time":"2026-11-08T10:00:00Z","product_scans":[{"id":"p","scanned_at":"2026-11-08T10:00:00Z","result":{"ingredients":[{"name":"oats"}]},"updated_at":"2026-11-08T10:00:00Z"}]}"""
        val pull = json.decodeFromString<SyncDtos.SyncPullOut>(body)
        assertEquals("p", pull.productScans.single().id)
    }
}
