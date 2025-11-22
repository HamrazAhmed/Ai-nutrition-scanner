package com.example.data.model

data class NutritionFacts(
    val calories: Double? = null,
    val protein: Double? = null,
    val carbohydrates: Double? = null,
    val fat: Double? = null,
    val saturatedFat: Double? = null,
    val transFat: Double? = null,
    val sugar: Double? = null,
    val addedSugar: Double? = null,
    val fiber: Double? = null,
    val sodium: Double? = null,
    val cholesterol: Double? = null,
    val calcium: Double? = null,
    val iron: Double? = null,
    val potassium: Double? = null
) {
    /**
     * Normalizes nutrient values to per 100g if serving size in grams is available
     */
    fun toPer100g(servingSizeGrams: Double?): NutritionFacts {
        if (servingSizeGrams == null || servingSizeGrams <= 0.0) return this
        val factor = 100.0 / servingSizeGrams
        return NutritionFacts(
            calories = calories?.let { Math.round(it * factor * 10.0) / 10.0 },
            protein = protein?.let { Math.round(it * factor * 10.0) / 10.0 },
            carbohydrates = carbohydrates?.let { Math.round(it * factor * 10.0) / 10.0 },
            fat = fat?.let { Math.round(it * factor * 10.0) / 10.0 },
            saturatedFat = saturatedFat?.let { Math.round(it * factor * 10.0) / 10.0 },
            transFat = transFat?.let { Math.round(it * factor * 10.0) / 10.0 },
            sugar = sugar?.let { Math.round(it * factor * 10.0) / 10.0 },
            addedSugar = addedSugar?.let { Math.round(it * factor * 10.0) / 10.0 },
            fiber = fiber?.let { Math.round(it * factor * 10.0) / 10.0 },
            sodium = sodium?.let { Math.round(it * factor * 10.0) / 10.0 },
            cholesterol = cholesterol?.let { Math.round(it * factor * 10.0) / 10.0 },
            calcium = calcium?.let { Math.round(it * factor * 10.0) / 10.0 },
            iron = iron?.let { Math.round(it * factor * 10.0) / 10.0 },
            potassium = potassium?.let { Math.round(it * factor * 10.0) / 10.0 }
        )
    }
}

data class IngredientData(
    val rawText: String = "",
    val normalizedIngredients: List<String> = emptyList(),
    val detectedAllergens: List<String> = emptyList(),
    val ingredientNotes: String = ""
)

data class AIAnalysis(
    val summary: String = "",
    val strengths: List<String> = emptyList(),
    val thingsToConsider: List<String> = emptyList(),
    val goalFit: String = "",
    val ingredientNotes: List<String> = emptyList(),
    val disclaimer: String = "This is an AI-generated explanation for informational purposes only, not a medical or dietary prescription."
)
