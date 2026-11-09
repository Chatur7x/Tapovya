package com.tapovya.app

import com.tapovya.app.core.logic.RepCounter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

/**
 * RepCounter tests: synthetic joint-angle waves stand in for camera data.
 * A clean sine between 60° and 180° should produce exactly one rep per cycle.
 */
class RepCounterTest {

    /**
     * Synthetic signal: cosine starting at the TOP of the movement, completing
     * `cycles` full bottom->top cycles (inclusive range so the final top-arrival
     * is sampled). One rep per cycle.
     */
    private fun feedSine(counter: RepCounter, cycles: Int, samplesPerCycle: Int = 40,
                         minAngle: Double = 60.0, maxAngle: Double = 180.0): Int {
        var reps = 0
        for (i in 0..cycles * samplesPerCycle) {
            val phase = 2 * PI * i / samplesPerCycle
            val angle = minAngle + (maxAngle - minAngle) * (0.5 + 0.5 * kotlin.math.cos(phase))
            val event = counter.onSample(angle, confidence = 0.9)
            if (event is RepCounter.Event.RepCompleted) reps = event.count
        }
        return reps
    }

    @Test
    fun `sine wave counts one rep per cycle`() {
        val counter = RepCounter(bottomAngleDeg = 95.0, topAngleDeg = 160.0)
        val reps = feedSine(counter, cycles = 10, minAngle = 60.0, maxAngle = 180.0)
        assertEquals(10, reps)
    }

    @Test
    fun `low confidence samples are ignored`() {
        val counter = RepCounter(bottomAngleDeg = 95.0, topAngleDeg = 160.0)
        var reps = 0
        for (i in 0 until 400) {
            val phase = 2 * PI * i / 40
            val angle = 60.0 + 120.0 * (0.5 + 0.5 * sin(phase))
            val event = counter.onSample(angle, confidence = 0.3) // below threshold
            if (event is RepCounter.Event.RepCompleted) reps = event.count
        }
        assertEquals(0, reps)
    }

    @Test
    fun `flat signal produces no reps`() {
        val counter = RepCounter(bottomAngleDeg = 95.0, topAngleDeg = 160.0)
        repeat(500) {
            val event = counter.onSample(140.0, confidence = 0.9)
            assertNull(event as? RepCounter.Event.RepCompleted)
        }
        assertEquals(0, counter.reps)
    }

    @Test
    fun `partial movement below bottom threshold does not count`() {
        val counter = RepCounter(bottomAngleDeg = 95.0, topAngleDeg = 160.0)
        // oscillate only between 100 and 150 — never crosses either threshold fully
        repeat(600) { i ->
            val angle = 125.0 + 25.0 * sin(2 * PI * i / 30)
            counter.onSample(angle, confidence = 0.9)
        }
        assertEquals(0, counter.reps)
    }

    @Test
    fun `user can correct the count`() {
        val counter = RepCounter(bottomAngleDeg = 95.0, topAngleDeg = 160.0)
        feedSine(counter, cycles = 5)
        counter.adjust(+2)
        assertEquals(7, counter.reps)
        counter.adjust(-10)
        assertEquals(0, counter.reps) // clamped at zero
    }

    @Test
    fun `factory config exists only for supported movements`() {
        assertNotNull(RepCounter.forExercise("bodyweight_squat"))
        assertNotNull(RepCounter.forExercise("push_up"))
        assertNotNull(RepCounter.forExercise("bicep_curl"))
        assertNull(RepCounter.forExercise("back_squat")) // unsupported -> manual logging
        assertNull(RepCounter.forExercise("kata_practice"))
    }
}
