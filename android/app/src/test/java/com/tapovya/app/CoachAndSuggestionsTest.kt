package com.tapovya.app

import com.tapovya.app.core.data.Catalog
import com.tapovya.app.core.logic.CoachRules
import com.tapovya.app.core.logic.DemoFoodVision
import com.tapovya.app.core.logic.MealSuggester
import com.tapovya.app.core.model.GroundingSource
import com.tapovya.app.core.model.Meal
import com.tapovya.app.core.model.MealItem
import com.tapovya.app.core.model.SkinHairEntry
import com.tapovya.app.core.model.TrainingSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CoachRulesTest {

    private fun snap(sessions: List<TrainingSession>, meals: List<Meal>) = CoachRules.Snapshot(
        last7dSessions = sessions, last7dMeals = meals, skinHairEntries = emptyList(),
    )

    @Test
    fun `progress answer cites real numbers with user_data grounding`() {
        val sessions = listOf(
            TrainingSession("s1", mode = "gym", title = "Push", startedAtEpochMs = 1L,
                endedAtEpochMs = 2L, status = "completed", totalVolumeKg = 1200.0, durationMin = 45.0),
            TrainingSession("s2", mode = "gym", title = "Pull", startedAtEpochMs = 3L,
                endedAtEpochMs = 4L, status = "completed", totalVolumeKg = 1000.0, durationMin = 40.0),
        )
        val grounds = CoachRules.answer("how is my progress?", snap(sessions, emptyList()), 70.0, "beginner")
        val userLine = grounds.first { it.source == GroundingSource.USER_DATA }
        assertTrue(userLine.statement.contains("2 workouts"))
        assertTrue(userLine.statement.contains("85 min"))
    }

    @Test
    fun `no meals yields honest insufficient-data line`() {
        val grounds = CoachRules.answer("my diet?", snap(emptyList(), emptyList()), 70.0, "beginner")
        assertTrue(grounds.any { it.statement.contains("Not enough logged meals") })
    }

    @Test
    fun `kcal estimate requires two plus days`() {
        val meals = listOf(
            Meal("m1", loggedAtEpochMs = 1L, mealType = "lunch", status = "confirmed",
                items = listOf(MealItem("i1", "m1", "rice", null, 200.0, 260.0, 5.0, 56.0, 1.0))),
        )
        val grounds = CoachRules.answer("my diet?", snap(emptyList(), meals), 70.0, "beginner")
        // only 1 day logged -> insufficient
        assertTrue(grounds.any { it.statement.contains("Not enough logged meals") })
    }

    @Test
    fun `grounding sources are only from the allowed set`() {
        val grounds = CoachRules.answer("help", snap(emptyList(), emptyList()), 70.0, "beginner")
        assertTrue(grounds.all { it.source in GroundingSource.entries.toSet() })
    }

    @Test
    fun `banned phrases never appear in coach text`() {
        val grounds = CoachRules.answer("energy burned today", snap(emptyList(), emptyList()), 70.0, "beginner")
        val text = grounds.joinToString(" ") { it.statement }
        for (banned in listOf("chemical free", "clinically proven", "verified", "guaranteed", "cure")) {
            assertTrue(banned !in text.lowercase())
        }
    }

    @Test
    fun `weekly review computes adherence and cites sessions`() {
        val week = LocalDate.of(2026, 11, 2) // a Monday
        val sessions = (0..2).map { i ->
            TrainingSession("s$i", mode = "home", title = "W$i",
                startedAtEpochMs = week.plusDays(i.toLong()).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli(),
                endedAtEpochMs = 0, status = "completed", totalVolumeKg = 1000.0 * (i + 1), durationMin = 40.0)
        }
        val review = CoachRules.weeklyReview(week, sessions, emptyList(), photoEntries = 2)
        assertEquals(3, review.metrics.sessionsDone)
        assertEquals(100.0, review.metrics.adherencePct, 0.01)
        assertEquals(6000.0, review.metrics.volumeKg, 0.01)
        assertEquals(3, review.citations.size)
        assertTrue(review.citations.all { it.refType == "session" })
        assertTrue(review.reviewText.contains("Session dates"))
    }

    @Test
    fun `empty week produces zero adherence without shame`() {
        val review = CoachRules.weeklyReview(LocalDate.of(2026, 11, 2), emptyList(), emptyList(), 0)
        assertEquals(0.0, review.metrics.adherencePct, 0.01)
        assertTrue(review.reviewText.contains("fresh week starts now"))
    }
}

class MealSuggesterTest {

    @Test
    fun `vegetarian non-dairy suggestions exclude allergens`() {
        val out = MealSuggester.suggest(
            "lunch", goals = listOf("strength"), dietaryPrefs = listOf("vegetarian"),
            allergies = listOf("milk", "peanuts"), catalog = Catalog.foods, region = "indian",
        )
        assertTrue(out.isNotEmpty())
        out.forEach { s ->
            s.foods.forEach { f ->
                assertTrue("milk" !in f.name.lowercase())
                assertTrue("peanut" !in f.name.lowercase())
            }
        }
    }

    @Test
    fun `vegan filters out dairy and eggs`() {
        val out = MealSuggester.suggest(
            "breakfast", goals = emptyList(), dietaryPrefs = listOf("vegan"),
            allergies = emptyList(), catalog = Catalog.foods,
        )
        out.flatMap { it.foods }.forEach { f ->
            assertTrue("yogurt" !in f.name.lowercase())
            assertTrue("milk" !in f.name.lowercase())
            assertTrue("egg" !in f.name.lowercase())
        }
    }

    @Test
    fun `every suggestion has a why`() {
        val out = MealSuggester.suggest("dinner", emptyList(), emptyList(), emptyList(), Catalog.foods)
        assertTrue(out.all { it.why.isNotBlank() })
    }
}

class DemoFoodVisionTest {

    @Test
    fun `same bytes produce identical candidates (deterministic)`() {
        val bytes = ByteArray(1024) { (it * 31).toByte() }
        val a = DemoFoodVision.analyze(bytes, "lunch", emptyList(), emptyList(), Catalog.foods)
        val b = DemoFoodVision.analyze(bytes, "lunch", emptyList(), emptyList(), Catalog.foods)
        assertEquals(a.candidates.map { it.foodName }, b.candidates.map { it.foodName })
        assertEquals(a.candidates.map { it.selectedPortionG }, b.candidates.map { it.selectedPortionG })
    }

    @Test
    fun `provider is labeled demo-mock and disclaimer says simulated`() {
        val out = DemoFoodVision.analyze(ByteArray(256), "lunch", emptyList(), emptyList(), Catalog.foods)
        assertEquals("demo-mock", out.provider)
        assertTrue(out.disclaimer.contains("Simulated"))
        assertTrue(out.disclaimer.contains("not real image recognition"))
    }

    @Test
    fun `allergies are respected in candidates`() {
        val out = DemoFoodVision.analyze(ByteArray(256), "lunch", emptyList(), listOf("milk"), Catalog.foods)
        val milkTagged = out.candidates.filter { c -> Catalog.foods.find { it.id == c.foodId }?.tags?.contains("milk") == true }
        assertTrue(milkTagged.isEmpty())
    }

    @Test
    fun `confidences are within 0-1 and portions have options`() {
        val out = DemoFoodVision.analyze(ByteArray(256), "snack", emptyList(), emptyList(), Catalog.foods)
        out.candidates.forEach { c ->
            assertTrue(c.confidence in 0.0..1.0)
            assertTrue(c.portionOptionsG.isNotEmpty())
            assertTrue(c.selectedPortionG > 0)
        }
    }
}
