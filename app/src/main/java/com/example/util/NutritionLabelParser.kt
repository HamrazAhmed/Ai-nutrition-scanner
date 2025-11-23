package com.example.util

import com.example.data.model.IngredientData
import com.example.data.model.NutritionFacts
import com.example.data.remote.ExtractedLabelData
import com.example.data.remote.OpenFoodFactsClient

object NutritionLabelParser {

    fun parseNutritionText(rawText: String): ExtractedLabelData {
        val lines = rawText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val textLower = rawText.lowercase()

        var calories: Double? = null
        var protein: Double? = null
        var carbs: Double? = null
        var fat: Double? = null
        var satFat: Double? = null
        var transFat: Double? = null
        var sugar: Double? = null
        var fiber: Double? = null
        var sodium: Double? = null
        var servingSize: String? = null

        // Serving size extraction
        val servingRegex = Regex("""serving\s*size[:\s]*([^\n,;]+)""", RegexOption.IGNORE_CASE)
        servingRegex.find(rawText)?.let {
            servingSize = it.groupValues[1].trim()
        }

        // Calories extraction (e.g. "Calories 230" or "Energy 230 kcal")
        val caloriesRegex = Regex("""(?:calories|energy|energie)[^\d]*(\d+(?:\.\d+)?)""", RegexOption.IGNORE_CASE)
        caloriesRegex.find(rawText)?.let {
            calories = it.groupValues[1].toDoubleOrNull()
        }

        // Protein extraction
        val proteinRegex = Regex("""protein[^\d]*(\d+(?:\.\d+)?)\s*(?:g|grams)?""", RegexOption.IGNORE_CASE)
        proteinRegex.find(rawText)?.let {
            protein = it.groupValues[1].toDoubleOrNull()
        }

        // Carbohydrates extraction
        val carbsRegex = Regex("""(?:carbohydrate|carbohydrates|total\s*carb|carbs|glucides)[^\d]*(\d+(?:\.\d+)?)\s*(?:g|grams)?""", RegexOption.IGNORE_CASE)
        carbsRegex.find(rawText)?.let {
            carbs = it.groupValues[1].toDoubleOrNull()
        }

        // Total Fat extraction
        val fatRegex = Regex("""(?:total\s*fat|fat|matières\s*grasses)[^\d]*(\d+(?:\.\d+)?)\s*(?:g|grams)?""", RegexOption.IGNORE_CASE)
        fatRegex.find(rawText)?.let {
            fat = it.groupValues[1].toDoubleOrNull()
        }

        // Saturated Fat extraction
        val satFatRegex = Regex("""(?:saturated\s*fat|saturates)[^\d]*(\d+(?:\.\d+)?)\s*(?:g|grams)?""", RegexOption.IGNORE_CASE)
        satFatRegex.find(rawText)?.let {
            satFat = it.groupValues[1].toDoubleOrNull()
        }

        // Trans Fat extraction
        val transFatRegex = Regex("""trans\s*fat[^\d]*(\d+(?:\.\d+)?)\s*(?:g|grams)?""", RegexOption.IGNORE_CASE)
        transFatRegex.find(rawText)?.let {
            transFat = it.groupValues[1].toDoubleOrNull()
        }

        // Sugars extraction
        val sugarRegex = Regex("""(?:total\s*sugars|sugars|sugar|sucres)[^\d]*(\d+(?:\.\d+)?)\s*(?:g|grams)?""", RegexOption.IGNORE_CASE)
        sugarRegex.find(rawText)?.let {
            sugar = it.groupValues[1].toDoubleOrNull()
        }

        // Dietary Fiber extraction
        val fiberRegex = Regex("""(?:dietary\s*fiber|fiber|fibres)[^\d]*(\d+(?:\.\d+)?)\s*(?:g|grams)?""", RegexOption.IGNORE_CASE)
        fiberRegex.find(rawText)?.let {
            fiber = it.groupValues[1].toDoubleOrNull()
        }

        // Sodium extraction
        val sodiumRegex = Regex("""sodium[^\d]*(\d+(?:\.\d+)?)\s*(?:mg|milligrams)?""", RegexOption.IGNORE_CASE)
        sodiumRegex.find(rawText)?.let {
            sodium = it.groupValues[1].toDoubleOrNull()
        }

        // Check if salt was specified instead of sodium (Salt g * 400 approx = Sodium mg)
        if (sodium == null) {
            val saltRegex = Regex("""salt[^\d]*(\d+(?:\.\d+)?)\s*(?:g)""", RegexOption.IGNORE_CASE)
            saltRegex.find(rawText)?.let {
                val saltGrams = it.groupValues[1].toDoubleOrNull()
                if (saltGrams != null) {
                    sodium = Math.round(saltGrams * 400.0 * 10.0) / 10.0
                }
            }
        }

        // Product Name heuristic (first or second non-empty title-looking line before nutrition facts)
        var inferredName: String? = null
        for (line in lines.take(4)) {
            val l = line.lowercase()
            if (!l.contains("nutrition") && !l.contains("facts") && !l.contains("serving") && !l.contains("calories") && line.length in 3..40) {
                inferredName = line
                break
            }
        }

        // Extract ingredients list if present
        val ingredients = extractIngredients(rawText)

        return ExtractedLabelData(
            productName = inferredName,
            brand = null,
            servingSize = servingSize,
            calories = calories,
            protein = protein,
            carbohydrates = carbs,
            fat = fat,
            saturatedFat = satFat,
            transFat = transFat,
            sugar = sugar,
            fiber = fiber,
            sodium = sodium,
            ingredients = ingredients
        )
    }

    fun extractIngredients(rawText: String): List<String> {
        val lower = rawText.lowercase()
        val index = lower.indexOf("ingredients")
        val textToProcess = if (index != -1) {
            rawText.substring(index).replaceFirst(Regex("""(?i)ingredients[:\s]*"""), "")
        } else {
            rawText
        }

        val clean = textToProcess
            .replace(Regex("""(?i)contains:.*"""), "")
            .replace(Regex("""(?i)may contain.*"""), "")

        return clean.split(",", ";", "•")
            .map { it.trim().trimStart('-', '*', '•') }
            .filter { it.length > 1 && !it.contains("calories", true) && !it.contains("serving", true) }
            .take(30)
    }
}
