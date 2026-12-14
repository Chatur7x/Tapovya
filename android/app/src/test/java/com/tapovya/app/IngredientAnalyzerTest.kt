package com.tapovya.app

import com.tapovya.app.core.logic.IngredientAnalyzer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IngredientAnalyzerTest {

    @Test
    fun `parses comma separated lists and strips percentages`() {
        val names = IngredientAnalyzer.parseIngredientList("wheat flour (72%), sugar, palm oil; salt")
        assertEquals(listOf("wheat flour", "sugar", "palm oil", "salt"), names)
    }

    @Test
    fun `milk sugar cocoa flags allergens and added sugar`() {
        val result = IngredientAnalyzer.analyze("milk solids, sugar, cocoa butter, wheat flour, almonds")
        assertEquals("analyzed", result.status)
        assertTrue("milk" in result.allergenHits)
        assertTrue("tree nuts" in result.allergenHits)
        assertTrue("wheat/gluten" in result.allergenHits)
        assertTrue("Sugar" in result.addedSugars)
        assertEquals(0, result.unknownCount)
        assertEquals(5, result.totalIngredients)
    }

    @Test
    fun `unknowns reported never guessed`() {
        val result = IngredientAnalyzer.analyze("quinoa extract, dragonfruit concentrate, fairy dust")
        assertEquals(3, result.unknownCount)
        assertTrue(result.ingredients.none { it.matched })
    }

    @Test
    fun `empty input is insufficient data`() {
        val result = IngredientAnalyzer.analyze(null)
        assertEquals("insufficient_data", result.status)
        assertTrue(result.ingredients.isEmpty())
        assertTrue(result.disclaimer.contains("Not enough data"))
    }

    @Test
    fun `multiple added sugars trigger alternatives`() {
        val result = IngredientAnalyzer.analyze("wheat flour, sugar, glucose syrup, invert syrup, palm oil")
        assertTrue(result.addedSugars.size >= 3)
        assertTrue(result.alternatives.any { it.title.contains("lower-sugar", ignoreCase = true) })
        // refined grain first triggers whole-grain alternative
        assertTrue(result.alternatives.any { it.title.contains("whole-grain", ignoreCase = true) })
    }

    @Test
    fun `oats and atta are not called refined grains`() {
        val oats = IngredientAnalyzer.analyze("oats, sugar, peanuts")
        val atta = IngredientAnalyzer.analyze("atta, sugar")
        assertTrue(oats.alternatives.none { it.title.contains("whole-grain", ignoreCase = true) })
        assertTrue(atta.alternatives.none { it.title.contains("whole-grain", ignoreCase = true) })
    }

    @Test
    fun `skincare irritants flagged`() {
        val result = IngredientAnalyzer.analyze("water, fragrance, alcohol denat., salicylic acid")
        assertTrue(result.ingredients.any { it.name == "Fragrance" && it.irritant })
        assertTrue(result.ingredients.any { it.name == "Salicylic acid" && it.irritant })
    }

    @Test
    fun `user allergy intersection`() {
        val result = IngredientAnalyzer.analyze("milk solids, sugar")
        assertEquals(listOf("milk"), IngredientAnalyzer.allergenConflicts(result, listOf("milk", "peanuts")))
        assertTrue(IngredientAnalyzer.allergenConflicts(result, listOf("peanuts")).isEmpty())
    }

    @Test
    fun `disclaimer never claims chemical-free`() {
        val result = IngredientAnalyzer.analyze("water, sugar")
        assertTrue(result.disclaimer.contains("chemicals"))
        assertTrue(!result.disclaimer.contains("chemical free", ignoreCase = true))
    }
}
