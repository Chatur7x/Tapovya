package com.tapovya.app

import com.tapovya.app.core.logic.EnergyMath
import com.tapovya.app.core.logic.NutritionMath
import com.tapovya.app.core.logic.WorkoutMath
import com.tapovya.app.core.model.SetLog
import com.tapovya.app.core.model.TrainingSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EnergyMathTest {

    @Test
    fun `MET formula matches hand calculation`() {
        // 6 MET * 3.5 * 70kg / 200 = 7.35 kcal/min; 45 min = 330.75
        val (lo, hi) = EnergyMath.range(6.0, 70.0, 45.0)
        assertEquals(264.0, lo, 1.0)   // 330.75 * 0.8 = 264.6
        assertEquals(397.0, hi, 1.0)   // 330.75 * 1.2 = 396.9
    }

    @Test
    fun `zero inputs produce zero range`() {
        assertEquals(0.0 to 0.0, EnergyMath.range(0.0, 70.0, 45.0))
        assertEquals(0.0 to 0.0, EnergyMath.range(6.0, 0.0, 45.0))
        assertEquals(0.0 to 0.0, EnergyMath.range(6.0, 70.0, 0.0))
    }

    @Test
    fun `blended MET is bounded`() {
        assertEquals(5.0, EnergyMath.blendedMet(emptyList()), 0.001)
        assertTrue(EnergyMath.blendedMet(listOf(20.0)) <= 14.0)
        assertTrue(EnergyMath.blendedMet(listOf(1.0)) >= 1.5)
    }

    @Test
    fun `range is always wider than central and ordered`() {
        val (lo, hi) = EnergyMath.range(8.0, 82.0, 30.0)
        assertTrue(lo < hi)
    }
}

class NutritionMathTest {

    @Test
    fun `portion scaling is linear`() {
        val t = NutritionMath.scale(NutritionMath.Per100(130.0, 2.7, 28.0, 0.3), 200.0)
        assertEquals(260.0, t.kcal, 0.01)
        assertEquals(5.4, t.proteinG, 0.01)
        assertEquals(56.0, t.carbsG, 0.01)
        assertEquals(0.6, t.fatG, 0.01)
    }

    @Test
    fun `macro cross-check flags inconsistent values`() {
        // macros say 850 kcal but stated is 100
        val warnings = NutritionMath.plausibilityWarnings(100.0, 50.0, 50.0, 50.0)
        assertTrue(warnings.isNotEmpty())
    }

    @Test
    fun `consistent values pass`() {
        val warnings = NutritionMath.plausibilityWarnings(260.0, 5.4, 56.0, 0.6)
        assertTrue(warnings.isEmpty())
    }

    @Test
    fun `daily bounds are supportive not judgmental`() {
        assertEquals(1, NutritionMath.dailyKcalNotes(500.0).size)
        assertEquals(1, NutritionMath.dailyKcalNotes(6000.0).size)
        assertTrue(NutritionMath.dailyKcalNotes(2000.0).isEmpty())
    }

    @Test
    fun `sum aggregates multiple items`() {
        val total = NutritionMath.sum(
            listOf(
                NutritionMath.Totals(100.0, 5.0, 10.0, 2.0),
                NutritionMath.Totals(50.0, 3.0, 6.0, 1.0),
            ),
        )
        assertEquals(150.0, total.kcal, 0.01)
        assertEquals(8.0, total.proteinG, 0.01)
    }
}

class WorkoutMathTest {

    private fun session() = TrainingSession(
        id = "s1", mode = "gym", title = "Test",
        startedAtEpochMs = 1_000_000L, endedAtEpochMs = 1_000_000L + 45 * 60_000L,
        status = "completed",
    )

    private fun sets() = listOf(
        SetLog("a", "s1", "back_squat", 0, reps = 5, loadKg = 100.0, rpe = 7.0),
        SetLog("b", "s1", "back_squat", 1, reps = 5, loadKg = 100.0, rpe = 8.0),
        SetLog("c", "s1", "bench_press", 0, reps = 8, loadKg = 60.0, rpe = 7.5),
    )

    @Test
    fun `volume is reps times load summed`() {
        assertEquals(5 * 100.0 + 5 * 100.0 + 8 * 60.0, WorkoutMath.totalVolume(listOf(5 to 100.0, 5 to 100.0, 8 to 60.0)), 0.01)
    }

    @Test
    fun `finalize computes duration, volume, energy range, avg rpe`() {
        val finalized = WorkoutMath.finalize(session(), sets(), mets = listOf(6.0, 5.5), weightKg = 70.0)
        assertEquals(45.0, finalized.durationMin, 0.01)
        assertEquals(1480.0, finalized.totalVolumeKg, 0.01)
        assertEquals(7.5, finalized.avgRpe!!, 0.01)
        assertTrue(finalized.energyKcalLow!! > 0 && finalized.energyKcalHigh!! > finalized.energyKcalLow!!)
    }

    @Test
    fun `avg rpe of empty list is null`() {
        assertNull(WorkoutMath.avgRpe(emptyList()))
    }

    @Test
    fun `bodyweight-only sets contribute zero volume unless loaded`() {
        assertEquals(0.0, WorkoutMath.totalVolume(listOf(10 to 0.0)), 0.001)
        assertFalse(WorkoutMath.totalVolume(listOf(10 to 2.5)) == 0.0)
    }
}
