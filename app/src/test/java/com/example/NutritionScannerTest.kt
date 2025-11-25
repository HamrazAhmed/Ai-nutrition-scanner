package com.example

import com.example.data.model.NutritionFacts
import com.example.data.remote.OpenFoodFactsClient
import com.example.data.security.SecurityManager
import com.example.util.NutritionLabelParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NutritionScannerTest {

    @Test
    fun testNutritionLabelParser() {
        val sampleLabel = """
            Nutrition Facts
            Serving size: 1 bar (45g)
            Calories 230
            Total Fat 8g
            Saturated Fat 2.5g
            Trans Fat 0g
            Sodium 180mg
            Total Carbohydrate 24g
            Dietary Fiber 5g
            Total Sugars 7g
            Protein 20g
            Ingredients: Whey protein, oats, cocoa, almonds. Contains: Milk, Almonds.
        """.trimIndent()

        val parsed = NutritionLabelParser.parseNutritionText(sampleLabel)
        assertEquals(230.0, parsed.calories)
        assertEquals(20.0, parsed.protein)
        assertEquals(24.0, parsed.carbohydrates)
        assertEquals(8.0, parsed.fat)
        assertEquals(7.0, parsed.sugar)
        assertEquals(5.0, parsed.fiber)
        assertEquals(180.0, parsed.sodium)
    }

    @Test
    fun testAllergenDetection() {
        val ingredientsText = "Wheat flour, whey protein isolate (milk), soy lecithin, peanuts, sea salt."
        val allergens = OpenFoodFactsClient.detectAllergensFromText(ingredientsText)

        assertTrue(allergens.contains("Wheat"))
        assertTrue(allergens.contains("Milk"))
        assertTrue(allergens.contains("Soy"))
        assertTrue(allergens.contains("Peanuts"))
    }

    @Test
    fun testPinSecurityAndEncryption() {
        val pin = "1234"
        val hash = SecurityManager.hashPin(pin)
        assertTrue(SecurityManager.verifyPin(pin, hash))

        val plainText = """{"products":[{"name":"Protein Bar","calories":230}]}"""
        val encrypted = SecurityManager.encryptData(plainText)
        val decrypted = SecurityManager.decryptData(encrypted)

        assertEquals(plainText, decrypted)
    }

    @Test
    fun testNutritionNormalization() {
        val facts = NutritionFacts(
            calories = 200.0,
            protein = 10.0,
            carbohydrates = 20.0,
            fat = 5.0
        )
        // 50g serving size -> per 100g factor should be 2.0
        val per100g = facts.toPer100g(50.0)

        assertEquals(400.0, per100g.calories)
        assertEquals(20.0, per100g.protein)
        assertEquals(40.0, per100g.carbohydrates)
        assertEquals(10.0, per100g.fat)
    }
}
