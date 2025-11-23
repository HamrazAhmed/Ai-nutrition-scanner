package com.example.data.remote

import com.example.data.model.IngredientData
import com.example.data.model.NutritionFacts
import com.example.data.model.ProductEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

class OpenFoodFactsClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun lookupBarcode(barcode: String): ProductEntity? = withContext(Dispatchers.IO) {
        try {
            val url = "https://world.openfoodfacts.org/api/v2/product/$barcode.json"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "AINutritionScannerAndroid/1.0 (contact@example.com)")
                .build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) return@withContext null
            val body = response.body?.string() ?: return@withContext null

            val json = JSONObject(body)
            val status = json.optInt("status", 0)
            if (status != 1) return@withContext null

            val productJson = json.optJSONObject("product") ?: return@withContext null
            val productName = productJson.optString("product_name").ifEmpty {
                productJson.optString("product_name_en").ifEmpty { "Scanned Food Product" }
            }
            val brand = productJson.optString("brands").ifEmpty { null }
            val imageUri = productJson.optString("image_front_url").ifEmpty { null }
            val servingSize = productJson.optString("serving_size").ifEmpty { null }
            val servingQuantity = productJson.optDouble("serving_quantity", Double.NaN).let {
                if (it.isNaN() || it <= 0.0) parseGramsFromServing(servingSize) else it
            }

            val nutriments = productJson.optJSONObject("nutriments")
            var calories: Double? = null
            var protein: Double? = null
            var carbs: Double? = null
            var fat: Double? = null
            var satFat: Double? = null
            var transFat: Double? = null
            var sugar: Double? = null
            var fiber: Double? = null
            var sodium: Double? = null

            if (nutriments != null) {
                // Try serving first, fallback to 100g calculation
                calories = getDoubleOrNull(nutriments, "energy-kcal_serving")
                    ?: getDoubleOrNull(nutriments, "energy-kcal_100g")?.let {
                        if (servingQuantity != null && servingQuantity > 0) Math.round(it * (servingQuantity / 100.0) * 10.0) / 10.0 else it
                    }

                protein = getDoubleOrNull(nutriments, "proteins_serving")
                    ?: getDoubleOrNull(nutriments, "proteins_100g")?.let {
                        if (servingQuantity != null && servingQuantity > 0) Math.round(it * (servingQuantity / 100.0) * 10.0) / 10.0 else it
                    }

                carbs = getDoubleOrNull(nutriments, "carbohydrates_serving")
                    ?: getDoubleOrNull(nutriments, "carbohydrates_100g")?.let {
                        if (servingQuantity != null && servingQuantity > 0) Math.round(it * (servingQuantity / 100.0) * 10.0) / 10.0 else it
                    }

                fat = getDoubleOrNull(nutriments, "fat_serving")
                    ?: getDoubleOrNull(nutriments, "fat_100g")?.let {
                        if (servingQuantity != null && servingQuantity > 0) Math.round(it * (servingQuantity / 100.0) * 10.0) / 10.0 else it
                    }

                satFat = getDoubleOrNull(nutriments, "saturated-fat_serving")
                    ?: getDoubleOrNull(nutriments, "saturated-fat_100g")?.let {
                        if (servingQuantity != null && servingQuantity > 0) Math.round(it * (servingQuantity / 100.0) * 10.0) / 10.0 else it
                    }

                transFat = getDoubleOrNull(nutriments, "trans-fat_serving")
                    ?: getDoubleOrNull(nutriments, "trans-fat_100g")

                sugar = getDoubleOrNull(nutriments, "sugars_serving")
                    ?: getDoubleOrNull(nutriments, "sugars_100g")?.let {
                        if (servingQuantity != null && servingQuantity > 0) Math.round(it * (servingQuantity / 100.0) * 10.0) / 10.0 else it
                    }

                fiber = getDoubleOrNull(nutriments, "fiber_serving")
                    ?: getDoubleOrNull(nutriments, "fiber_100g")?.let {
                        if (servingQuantity != null && servingQuantity > 0) Math.round(it * (servingQuantity / 100.0) * 10.0) / 10.0 else it
                    }

                // Sodium is usually in grams in OpenFoodFacts, convert to mg
                val sodiumGrams = getDoubleOrNull(nutriments, "sodium_serving")
                    ?: getDoubleOrNull(nutriments, "sodium_100g")?.let {
                        if (servingQuantity != null && servingQuantity > 0) it * (servingQuantity / 100.0) else it
                    }
                sodium = sodiumGrams?.let { Math.round(it * 1000.0 * 10.0) / 10.0 }
            }

            // Ingredients & Allergens
            val ingredientsText = productJson.optString("ingredients_text").ifEmpty {
                productJson.optString("ingredients_text_en", "")
            }
            val normalizedList = if (ingredientsText.isNotBlank()) {
                ingredientsText.split(",", ";", "•")
                    .map { it.trim().trimStart('-', '*', '•') }
                    .filter { it.length > 1 }
            } else emptyList()

            val allergensTags = productJson.optJSONArray("allergens_tags")
            val allergensList = mutableListOf<String>()
            if (allergensTags != null) {
                for (i in 0 until allergensTags.length()) {
                    val tag = allergensTags.getString(i).replace("en:", "").replace("-", " ")
                        .replaceFirstChar { it.uppercase() }
                    if (!allergensList.contains(tag)) allergensList.add(tag)
                }
            }

            // If allergens tags is empty, parse from ingredients
            if (allergensList.isEmpty() && ingredientsText.isNotBlank()) {
                allergensList.addAll(detectAllergensFromText(ingredientsText))
            }

            ProductEntity(
                id = UUID.randomUUID().toString(),
                barcode = barcode,
                name = productName,
                brand = brand,
                imageUri = imageUri,
                servingSize = servingSize ?: (if (servingQuantity != null) "${servingQuantity}g" else "1 serving"),
                servingSizeGrams = servingQuantity,
                servingsPerPackage = 1.0,
                source = "BARCODE_DATABASE",
                sourceTimestamp = System.currentTimeMillis(),
                isSaved = false,
                nutritionFacts = NutritionFacts(
                    calories = calories,
                    protein = protein,
                    carbohydrates = carbs,
                    fat = fat,
                    saturatedFat = satFat,
                    transFat = transFat,
                    sugar = sugar,
                    fiber = fiber,
                    sodium = sodium
                ),
                ingredientData = IngredientData(
                    rawText = ingredientsText,
                    normalizedIngredients = normalizedList,
                    detectedAllergens = allergensList
                )
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun getDoubleOrNull(json: JSONObject, key: String): Double? {
        if (!json.has(key)) return null
        val value = json.optDouble(key, Double.NaN)
        return if (value.isNaN()) null else Math.round(value * 10.0) / 10.0
    }

    private fun parseGramsFromServing(servingSize: String?): Double? {
        if (servingSize.isNullOrBlank()) return null
        val regex = Regex("""(\d+(?:\.\d+)?)\s*(?:g|ml|grams)""", RegexOption.IGNORE_CASE)
        val match = regex.find(servingSize) ?: return null
        return match.groupValues[1].toDoubleOrNull()
    }

    companion object {
        fun detectAllergensFromText(text: String): List<String> {
            val lower = text.lowercase()
            val allergens = mutableListOf<String>()
            if (lower.contains("milk") || lower.contains("dairy") || lower.contains("whey") || lower.contains("casein")) allergens.add("Milk")
            if (lower.contains("egg") || lower.contains("albumin")) allergens.add("Eggs")
            if (lower.contains("peanut")) allergens.add("Peanuts")
            if (lower.contains("almond") || lower.contains("cashew") || lower.contains("walnut") || lower.contains("pecan") || lower.contains("pistachio") || lower.contains("hazelnut")) allergens.add("Tree Nuts")
            if (lower.contains("wheat") || lower.contains("gluten") || lower.contains("barley") || lower.contains("rye")) allergens.add("Wheat")
            if (lower.contains("soy") || lower.contains("soya") || lower.contains("soybean") || lower.contains("lecithin")) allergens.add("Soy")
            if (lower.contains("fish") || lower.contains("salmon") || lower.contains("tuna") || lower.contains("cod")) allergens.add("Fish")
            if (lower.contains("crustacean") || lower.contains("shrimp") || lower.contains("crab") || lower.contains("lobster") || lower.contains("prawn")) allergens.add("Shellfish")
            if (lower.contains("sesame")) allergens.add("Sesame")
            if (lower.contains("sulfite") || lower.contains("sulphite")) allergens.add("Sulfites")
            return allergens.distinct()
        }
    }
}
