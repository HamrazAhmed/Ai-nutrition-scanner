package com.example.data.remote

import android.graphics.Bitmap
import android.util.Base64
import com.example.BuildConfig
import com.example.data.model.AIAnalysis
import com.example.data.model.NutritionFacts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

class GeminiClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val mediaType = "application/json; charset=utf-8".toMediaType()
    private val model = "gemini-flash-latest"

    private fun getApiKey(): String {
        return try {
            BuildConfig.GEMINI_API_KEY
        } catch (e: Exception) {
            ""
        }
    }

    private fun hasValidApiKey(): Boolean {
        val key = getApiKey()
        return key.isNotBlank() && key != "MY_GEMINI_API_KEY"
    }

    suspend fun explainProduct(
        productName: String,
        servingSize: String?,
        nutrition: NutritionFacts,
        ingredients: List<String>,
        userGoal: String,
        dietaryPreferences: List<String>
    ): AIAnalysis? = withContext(Dispatchers.IO) {
        if (!hasValidApiKey()) {
            return@withContext fallbackLocalExplanation(productName, nutrition, userGoal)
        }
        val apiKey = getApiKey()

        try {
            val prompt = """
You are an expert, objective food nutrition educator and wellness interpreter.
Analyze the following food product strictly based on the provided data.
DO NOT invent or guess missing numbers. Treat unavailable fields as unavailable, not zero.
Never make medical diagnoses, disease cure claims, or fear-mongering statements about ingredients.

Product Information:
- Name: $productName
- Serving Size: ${servingSize ?: "Standard serving"}
- Calories: ${nutrition.calories?.toString() ?: "Not specified"} kcal
- Protein: ${nutrition.protein?.toString() ?: "Not specified"} g
- Carbohydrates: ${nutrition.carbohydrates?.toString() ?: "Not specified"} g
- Total Fat: ${nutrition.fat?.toString() ?: "Not specified"} g
- Saturated Fat: ${nutrition.saturatedFat?.toString() ?: "Not specified"} g
- Trans Fat: ${nutrition.transFat?.toString() ?: "Not specified"} g
- Sugars: ${nutrition.sugar?.toString() ?: "Not specified"} g
- Dietary Fiber: ${nutrition.fiber?.toString() ?: "Not specified"} g
- Sodium: ${nutrition.sodium?.toString() ?: "Not specified"} mg
- Ingredients: ${ingredients.joinToString(", ").ifEmpty { "Not specified" }}

User Context:
- Primary Goal: $userGoal
- Dietary Preferences: ${dietaryPreferences.joinToString(", ").ifEmpty { "None specified" }}

Respond ONLY with a valid JSON object matching this schema:
{
  "summary": "Short 2-3 sentence overview of this food's nutritional profile in simple language.",
  "strengths": ["Nutritional strength 1", "Nutritional strength 2"],
  "thingsToConsider": ["Point to be mindful of 1 (e.g. sodium or added sugar)"],
  "goalFit": "Clear explanation of how this fits user's goal ($userGoal).",
  "ingredientNotes": ["Notable ingredient insight without fearmongering"],
  "disclaimer": "This is an educational nutrition summary for general wellness, not medical advice. Verify actual label packaging."
}
""".trimIndent()

            val requestJson = JSONObject().apply {
                val contents = JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().put("text", prompt))
                        })
                    })
                }
                put("contents", contents)
                put("generationConfig", JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("temperature", 0.3)
                })
            }

            val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
            val request = Request.Builder()
                .url(url)
                .post(requestJson.toString().toRequestBody(mediaType))
                .build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) return@withContext fallbackLocalExplanation(productName, nutrition, userGoal)

            val body = response.body?.string() ?: return@withContext fallbackLocalExplanation(productName, nutrition, userGoal)
            val jsonResponse = JSONObject(body)
            val text = jsonResponse.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text") ?: return@withContext fallbackLocalExplanation(productName, nutrition, userGoal)

            val parsedJson = JSONObject(text)
            val strengths = mutableListOf<String>()
            parsedJson.optJSONArray("strengths")?.let { arr ->
                for (i in 0 until arr.length()) strengths.add(arr.getString(i))
            }
            val considerations = mutableListOf<String>()
            parsedJson.optJSONArray("thingsToConsider")?.let { arr ->
                for (i in 0 until arr.length()) considerations.add(arr.getString(i))
            }
            val ingredientNotes = mutableListOf<String>()
            parsedJson.optJSONArray("ingredientNotes")?.let { arr ->
                for (i in 0 until arr.length()) ingredientNotes.add(arr.getString(i))
            }

            AIAnalysis(
                summary = parsedJson.optString("summary", "Nutritional summary based on label values."),
                strengths = strengths,
                thingsToConsider = considerations,
                goalFit = parsedJson.optString("goalFit", "Consider your overall daily intake."),
                ingredientNotes = ingredientNotes,
                disclaimer = parsedJson.optString("disclaimer", "Educational nutrition summary, not medical advice.")
            )
        } catch (e: Exception) {
            fallbackLocalExplanation(productName, nutrition, userGoal)
        }
    }

    suspend fun explainIngredient(
        ingredientName: String,
        productName: String
    ): String = withContext(Dispatchers.IO) {
        if (!hasValidApiKey()) {
            return@withContext "Ingredient explanation: $ingredientName is commonly used in packaged foods for taste, texture, or preservation. For specific dietary sensitivities, check the manufacturer statement."
        }
        val apiKey = getApiKey()

        try {
            val prompt = """
Explain the food ingredient "$ingredientName" found in the product "$productName" for an everyday shopper.
Provide an objective, scientifically accurate explanation:
1. What it is
2. Why it is used
3. Practical context in this food
Do NOT use alarmist, sensational, or fear-based language. Avoid claiming it is toxic unless scientifically established as dangerous. Keep it under 120 words.
""".trimIndent()

            val requestJson = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().put("text", prompt))
                        })
                    })
                })
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.2)
                })
            }

            val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
            val request = Request.Builder()
                .url(url)
                .post(requestJson.toString().toRequestBody(mediaType))
                .build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) return@withContext "Information for $ingredientName is currently unavailable."
            val body = response.body?.string() ?: return@withContext "Information unavailable."
            val jsonResponse = JSONObject(body)
            jsonResponse.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text") ?: "Information unavailable."
        } catch (e: Exception) {
            "Information for $ingredientName could not be loaded at this time."
        }
    }

    suspend fun compareProducts(
        prodA: String,
        nutriA: NutritionFacts,
        prodB: String,
        nutriB: NutritionFacts,
        userGoal: String
    ): String = withContext(Dispatchers.IO) {
        if (!hasValidApiKey()) {
            return@withContext "$prodA has ${nutriA.calories ?: "?"} kcal and ${nutriA.protein ?: "?"}g protein, while $prodB has ${nutriB.calories ?: "?"} kcal and ${nutriB.protein ?: "?"}g protein."
        }
        val apiKey = getApiKey()

        try {
            val prompt = """
Compare these two food products based on their nutrition profiles and the user goal ($userGoal):
Product A: $prodA (Calories: ${nutriA.calories} kcal, Protein: ${nutriA.protein}g, Carbs: ${nutriA.carbohydrates}g, Fat: ${nutriA.fat}g, Sugar: ${nutriA.sugar}g, Sodium: ${nutriA.sodium}mg)
Product B: $prodB (Calories: ${nutriB.calories} kcal, Protein: ${nutriB.protein}g, Carbs: ${nutriB.carbohydrates}g, Fat: ${nutriB.fat}g, Sugar: ${nutriB.sugar}g, Sodium: ${nutriB.sodium}mg)

Provide a 3-4 sentence neutral comparison highlighting key trade-offs and which aligns better with the user's goal of $userGoal. Do not invent missing facts.
""".trimIndent()

            val requestJson = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().put("text", prompt))
                        })
                    })
                })
            }

            val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
            val request = Request.Builder()
                .url(url)
                .post(requestJson.toString().toRequestBody(mediaType))
                .build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) return@withContext "Comparison summary is unavailable offline."
            val body = response.body?.string() ?: return@withContext "Comparison unavailable."
            val jsonResponse = JSONObject(body)
            jsonResponse.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text") ?: "Comparison unavailable."
        } catch (e: Exception) {
            "Comparison could not be completed at this time."
        }
    }

    suspend fun analyzeLabelImage(bitmap: Bitmap): ExtractedLabelData? = withContext(Dispatchers.IO) {
        if (!hasValidApiKey()) return@withContext null
        val apiKey = getApiKey()

        try {
            val outputStream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, outputStream)
            val base64Image = Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)

            val prompt = """
Look at this photo of a food product's Nutrition Facts label and/or Ingredients list.
Extract the nutrition values visible on the label.
DO NOT guess or invent numbers. If a field is not present or unreadable, return null for that field.

Respond strictly in JSON matching this schema:
{
  "productName": "Name or title of product if visible, else null",
  "brand": "Brand name if visible, else null",
  "servingSize": "e.g. 45g or 1 cup",
  "calories": 230.0,
  "protein": 20.0,
  "carbohydrates": 24.0,
  "fat": 8.0,
  "saturatedFat": 2.5,
  "transFat": 0.0,
  "sugar": 7.0,
  "fiber": 5.0,
  "sodium": 180.0,
  "ingredients": ["ingredient 1", "ingredient 2"]
}
""".trimIndent()

            val requestJson = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().put("text", prompt))
                            put(JSONObject().apply {
                                put("inlineData", JSONObject().apply {
                                    put("mimeType", "image/jpeg")
                                    put("data", base64Image)
                                })
                            })
                        })
                    })
                })
                put("generationConfig", JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("temperature", 0.1)
                })
            }

            val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
            val request = Request.Builder()
                .url(url)
                .post(requestJson.toString().toRequestBody(mediaType))
                .build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) return@withContext null
            val body = response.body?.string() ?: return@withContext null
            val jsonResponse = JSONObject(body)
            val text = jsonResponse.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text") ?: return@withContext null

            val parsed = JSONObject(text)
            val ingList = mutableListOf<String>()
            parsed.optJSONArray("ingredients")?.let { arr ->
                for (i in 0 until arr.length()) ingList.add(arr.getString(i))
            }

            ExtractedLabelData(
                productName = parsed.optString("productName").ifBlank { null },
                brand = parsed.optString("brand").ifBlank { null },
                servingSize = parsed.optString("servingSize").ifBlank { null },
                calories = getDoubleOrNull(parsed, "calories"),
                protein = getDoubleOrNull(parsed, "protein"),
                carbohydrates = getDoubleOrNull(parsed, "carbohydrates"),
                fat = getDoubleOrNull(parsed, "fat"),
                saturatedFat = getDoubleOrNull(parsed, "saturatedFat"),
                transFat = getDoubleOrNull(parsed, "transFat"),
                sugar = getDoubleOrNull(parsed, "sugar"),
                fiber = getDoubleOrNull(parsed, "fiber"),
                sodium = getDoubleOrNull(parsed, "sodium"),
                ingredients = ingList
            )
        } catch (e: Exception) {
            null
        }
    }

    suspend fun askNutritionQuestion(
        productName: String,
        servingSize: String?,
        nutrition: NutritionFacts,
        ingredients: List<String>,
        question: String,
        userGoal: String
    ): String = withContext(Dispatchers.IO) {
        if (!hasValidApiKey()) {
            val fallback = fallbackLocalExplanation(productName, nutrition, userGoal)
            return@withContext "${fallback.summary} ${fallback.goalFit}"
        }
        val apiKey = getApiKey()
        try {
            val prompt = """
You are a helpful, accurate nutrition assistant answering a user's question about a scanned food product.
Strictly use only the provided facts. Do not invent missing numbers or give medical advice.

Product: $productName (Serving: ${servingSize ?: "Standard"})
Calories: ${nutrition.calories ?: "Unknown"} kcal | Protein: ${nutrition.protein ?: "Unknown"}g | Carbs: ${nutrition.carbohydrates ?: "Unknown"}g | Fat: ${nutrition.fat ?: "Unknown"}g | Sugar: ${nutrition.sugar ?: "Unknown"}g | Fiber: ${nutrition.fiber ?: "Unknown"}g | Sodium: ${nutrition.sodium ?: "Unknown"}mg
Ingredients: ${ingredients.joinToString(", ").ifEmpty { "Not specified" }}
User Goal: $userGoal

Question: $question

Provide a clear, concise 2-3 sentence answer in plain language.
""".trimIndent()

            val requestJson = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().put("text", prompt))
                        })
                    })
                })
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.3)
                })
            }

            val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
            val request = Request.Builder()
                .url(url)
                .post(requestJson.toString().toRequestBody(mediaType))
                .build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                val fallback = fallbackLocalExplanation(productName, nutrition, userGoal)
                return@withContext "${fallback.summary} ${fallback.goalFit}"
            }
            val body = response.body?.string() ?: return@withContext "Unable to answer right now."
            val jsonResponse = JSONObject(body)
            jsonResponse.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text") ?: "Unable to answer right now."
        } catch (e: Exception) {
            val fallback = fallbackLocalExplanation(productName, nutrition, userGoal)
            "${fallback.summary} ${fallback.goalFit}"
        }
    }

    suspend fun generateDietPlan(
        goal: String,
        targetCalories: Int,
        mealCount: Int,
        dietaryPreferences: List<String>,
        allergies: List<String>,
        customNotes: String
    ): GeneratedDietPlan = withContext(Dispatchers.IO) {
        if (!hasValidApiKey()) {
            return@withContext fallbackLocalDietPlan(
                goal = goal,
                targetCalories = targetCalories,
                mealCount = mealCount,
                dietaryPreferences = dietaryPreferences,
                allergies = allergies,
                customNotes = customNotes
            )
        }
        val apiKey = getApiKey()

        try {
            val prompt = """
You are a practical nutrition planner helping a user create a structured daily meal schedule.
Create a realistic $mealCount-meal daily diet plan in chronological sequence tailored to:
- Goal: $goal
- Target Daily Calories: ~$targetCalories kcal
- Dietary Preferences: ${dietaryPreferences.joinToString(", ").ifEmpty { "Balanced / No restrictions" }}
- Allergies / Avoid strictly: ${allergies.joinToString(", ").ifEmpty { "None" }}
- User Preferences / Notes: ${customNotes.ifBlank { "Simple everyday whole foods" }}

Respond ONLY with a valid JSON object matching this schema:
{
  "planTitle": "Short catchy title (max 36 chars)",
  "aiNotes": "2-sentence overview of why this meal timing & macro balance supports the goal.",
  "meals": [
    {
      "sequenceOrder": 1,
      "mealSlot": "Breakfast",
      "scheduledTime": "08:00 AM",
      "foodName": "Greek Yogurt Parfait with Chia & Berries",
      "quantity": "1 bowl (220g yogurt + 60g berries)",
      "calories": 340.0,
      "protein": 24.0,
      "carbs": 36.0,
      "fat": 9.0,
      "notes": "Steady morning protein and fiber."
    }
  ]
}
Ensure exactly $mealCount items, ordered sequentially (sequenceOrder 1..$mealCount), with realistic portions/quantities and times (e.g. 08:00 AM, 12:30 PM, 04:00 PM, 07:30 PM).
""".trimIndent()

            val requestJson = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().put("text", prompt))
                        })
                    })
                })
                put("generationConfig", JSONObject().apply {
                    put("responseMimeType", "application/json")
                    put("temperature", 0.35)
                })
            }

            val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
            val request = Request.Builder()
                .url(url)
                .post(requestJson.toString().toRequestBody(mediaType))
                .build()

            val response = client.newCall(request).execute()
            if (!response.isSuccessful) {
                return@withContext fallbackLocalDietPlan(goal, targetCalories, mealCount, dietaryPreferences, allergies, customNotes)
            }
            val body = response.body?.string()
                ?: return@withContext fallbackLocalDietPlan(goal, targetCalories, mealCount, dietaryPreferences, allergies, customNotes)
            val jsonResponse = JSONObject(body)
            val text = jsonResponse.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text")
                ?: return@withContext fallbackLocalDietPlan(goal, targetCalories, mealCount, dietaryPreferences, allergies, customNotes)

            val parsed = JSONObject(text)
            val mealsArray = parsed.optJSONArray("meals")
                ?: return@withContext fallbackLocalDietPlan(goal, targetCalories, mealCount, dietaryPreferences, allergies, customNotes)

            val meals = mutableListOf<GeneratedDietMeal>()
            for (i in 0 until mealsArray.length()) {
                val obj = mealsArray.optJSONObject(i) ?: continue
                val timeStr = obj.optString("scheduledTime", "12:00 PM").ifBlank { "12:00 PM" }
                meals.add(
                    GeneratedDietMeal(
                        sequenceOrder = obj.optInt("sequenceOrder", i + 1),
                        mealSlot = obj.optString("mealSlot", "Meal ${i + 1}").ifBlank { "Meal ${i + 1}" },
                        scheduledTime = timeStr,
                        timeMinutes = parseTimeToMinutes(timeStr),
                        foodName = obj.optString("foodName", "Balanced Meal").ifBlank { "Balanced Meal" },
                        quantity = obj.optString("quantity", "1 serving").ifBlank { "1 serving" },
                        calories = getDoubleOrNull(obj, "calories"),
                        protein = getDoubleOrNull(obj, "protein"),
                        carbs = getDoubleOrNull(obj, "carbs"),
                        fat = getDoubleOrNull(obj, "fat"),
                        notes = obj.optString("notes").ifBlank { null }
                    )
                )
            }
            if (meals.isEmpty()) {
                return@withContext fallbackLocalDietPlan(goal, targetCalories, mealCount, dietaryPreferences, allergies, customNotes)
            }

            GeneratedDietPlan(
                planTitle = parsed.optString("planTitle", "$goal Plan").ifBlank { "$goal Plan" },
                aiNotes = parsed.optString("aiNotes", "Structured daily meal schedule tailored to $goal."),
                meals = meals.sortedBy { it.sequenceOrder }.mapIndexed { idx, m -> m.copy(sequenceOrder = idx + 1) }
            )
        } catch (e: Exception) {
            fallbackLocalDietPlan(goal, targetCalories, mealCount, dietaryPreferences, allergies, customNotes)
        }
    }

    private fun getDoubleOrNull(json: JSONObject, key: String): Double? {
        if (!json.has(key)) return null
        val v = json.optDouble(key, Double.NaN)
        return if (v.isNaN()) null else v
    }

    private fun fallbackLocalExplanation(name: String, nutrition: NutritionFacts, userGoal: String): AIAnalysis {
        val strengths = mutableListOf<String>()
        val considerations = mutableListOf<String>()

        nutrition.protein?.let {
            if (it >= 15.0) strengths.add("High protein source (${it}g per serving)")
            else if (it >= 8.0) strengths.add("Moderate protein (${it}g per serving)")
        }
        nutrition.fiber?.let {
            if (it >= 5.0) strengths.add("High in dietary fiber (${it}g per serving)")
            else if (it >= 3.0) strengths.add("Good source of fiber (${it}g per serving)")
        }
        nutrition.sugar?.let {
            if (it > 15.0) considerations.add("High in sugar (${it}g per serving)")
            else if (it <= 5.0) strengths.add("Low in sugar (${it}g per serving)")
        }
        nutrition.sodium?.let {
            if (it > 400.0) considerations.add("Elevated sodium (${it}mg per serving)")
            else if (it <= 140.0) strengths.add("Low sodium profile (${it}mg per serving)")
        }

        val goalFit = when (userGoal.lowercase()) {
            "higher protein" -> if ((nutrition.protein ?: 0.0) >= 12.0) "Aligns well with your higher protein goal." else "Lower in protein than typical high-protein choices."
            "lower sugar" -> if ((nutrition.sugar ?: 0.0) <= 6.0) "Great match for your lower sugar goal." else "Contains moderate to high sugar."
            "lower sodium" -> if ((nutrition.sodium ?: 0.0) <= 200.0) "Fits your lower sodium preference well." else "Contains moderate sodium levels."
            else -> "Provides ${nutrition.calories ?: 0.0} kcal per serving."
        }

        return AIAnalysis(
            summary = "$name provides ${nutrition.calories?.toInt() ?: 0} calories per serving with a balance of ${nutrition.protein ?: 0.0}g protein and ${nutrition.carbohydrates ?: 0.0}g carbs.",
            strengths = if (strengths.isEmpty()) listOf("Provides dietary energy") else strengths,
            thingsToConsider = if (considerations.isEmpty()) listOf("Check serving size for portion control") else considerations,
            goalFit = goalFit,
            ingredientNotes = listOf("Ingredients listed on product label determine quality and allergen presence."),
            disclaimer = "This is an automated nutrition summary. Always check actual manufacturer packaging."
        )
    }

    private fun fallbackLocalDietPlan(
        goal: String,
        targetCalories: Int,
        mealCount: Int,
        dietaryPreferences: List<String>,
        allergies: List<String>,
        customNotes: String
    ): GeneratedDietPlan {
        val isVegan = dietaryPreferences.any { it.equals("Vegan", ignoreCase = true) }
        val isVegetarian = isVegan || dietaryPreferences.any { it.equals("Vegetarian", ignoreCase = true) }
        val avoidDairy = isVegan || allergies.any { it.equals("Milk", ignoreCase = true) || it.equals("Dairy", ignoreCase = true) }
        val avoidNuts = allergies.any {
            it.equals("Peanuts", ignoreCase = true) || it.equals("Tree Nuts", ignoreCase = true)
        }
        val avoidGluten = dietaryPreferences.any { it.equals("Gluten-Free", ignoreCase = true) } ||
            allergies.any { it.equals("Wheat", ignoreCase = true) }

        val scale = (targetCalories.coerceIn(1200, 3600) / 2000.0)

        fun scaled(v: Double): Double = Math.round(v * scale).toDouble()

        val breakfast = if (avoidDairy) {
            GeneratedDietMeal(
                sequenceOrder = 1,
                mealSlot = "Breakfast",
                scheduledTime = "08:00 AM",
                timeMinutes = 8 * 60,
                foodName = if (avoidGluten) "Chia & Berry Quinoa Porridge" else "Rolled Oats with Chia & Mixed Berries",
                quantity = "1 bowl (60g grain + 100g berries)",
                calories = scaled(390.0),
                protein = scaled(16.0),
                carbs = scaled(58.0),
                fat = scaled(10.0),
                notes = "Plant-based sustained morning energy."
            )
        } else {
            GeneratedDietMeal(
                sequenceOrder = 1,
                mealSlot = "Breakfast",
                scheduledTime = "08:00 AM",
                timeMinutes = 8 * 60,
                foodName = "Greek Yogurt, Berries & Chia Bowl",
                quantity = "1 bowl (220g yogurt + 80g berries)",
                calories = scaled(380.0),
                protein = scaled(26.0),
                carbs = scaled(40.0),
                fat = scaled(10.0),
                notes = "High-protein start with gut-friendly fiber."
            )
        }

        val morningSnack = GeneratedDietMeal(
            sequenceOrder = 2,
            mealSlot = "Morning Snack",
            scheduledTime = "10:45 AM",
            timeMinutes = 10 * 60 + 45,
            foodName = if (avoidNuts) "Crisp Apple & Roasted Pumpkin Seeds" else "Apple Slices with Almond Butter",
            quantity = if (avoidNuts) "1 medium apple + 25g seeds" else "1 medium apple + 1.5 tbsp (24g)",
            calories = scaled(220.0),
            protein = scaled(6.0),
            carbs = scaled(27.0),
            fat = scaled(11.0),
            notes = "Mid-morning fiber and healthy fats."
        )

        val lunch = GeneratedDietMeal(
            sequenceOrder = 3,
            mealSlot = "Lunch",
            scheduledTime = "01:00 PM",
            timeMinutes = 13 * 60,
            foodName = if (isVegetarian) "Quinoa, Chickpea & Avocado Power Bowl" else "Grilled Chicken Breast, Quinoa & Greens Bowl",
            quantity = if (isVegetarian) "1 large bowl (340g)" else "150g chicken + 130g quinoa + greens",
            calories = scaled(560.0),
            protein = scaled(if (isVegetarian) 24.0 else 44.0),
            carbs = scaled(52.0),
            fat = scaled(18.0),
            notes = "Balanced lunch for steady afternoon focus."
        )

        val afternoonSnack = GeneratedDietMeal(
            sequenceOrder = 4,
            mealSlot = "Afternoon Snack",
            scheduledTime = "04:15 PM",
            timeMinutes = 16 * 60 + 15,
            foodName = if (avoidDairy) "Roasted Edamame & Bell Pepper Strips" else "Cottage Cheese & Cucumber Mint Cup",
            quantity = if (avoidDairy) "1 cup (120g edamame)" else "170g cup + 80g cucumber",
            calories = scaled(210.0),
            protein = scaled(19.0),
            carbs = scaled(14.0),
            fat = scaled(7.0),
            notes = "Curbs late-afternoon cravings with lean protein."
        )

        val dinner = GeneratedDietMeal(
            sequenceOrder = 5,
            mealSlot = "Dinner",
            scheduledTime = "07:30 PM",
            timeMinutes = 19 * 60 + 30,
            foodName = if (isVegetarian) "Herb Baked Tofu, Sweet Potato & Broccoli" else "Baked Salmon, Roasted Sweet Potato & Broccoli",
            quantity = if (isVegetarian) "180g tofu + 150g potato + 120g broccoli" else "160g salmon + 150g potato + 120g broccoli",
            calories = scaled(590.0),
            protein = scaled(if (isVegetarian) 28.0 else 39.0),
            carbs = scaled(46.0),
            fat = scaled(24.0),
            notes = "Nutrient-dense dinner to support recovery."
        )

        val selected = when (mealCount.coerceIn(3, 5)) {
            3 -> listOf(breakfast, lunch, dinner)
            4 -> listOf(breakfast, lunch, afternoonSnack, dinner)
            else -> listOf(breakfast, morningSnack, lunch, afternoonSnack, dinner)
        }.mapIndexed { idx, meal -> meal.copy(sequenceOrder = idx + 1) }

        val customSuffix = if (customNotes.isNotBlank()) " Custom note considered: ${customNotes.take(60)}." else ""
        return GeneratedDietPlan(
            planTitle = "$goal • ${targetCalories} kcal",
            aiNotes = "Structured $mealCount-meal sequence aligned to your \"$goal\" goal (~${targetCalories} kcal/day).$customSuffix",
            meals = selected
        )
    }

    companion object {
        fun parseTimeToMinutes(timeString: String): Int {
            return try {
                val clean = timeString.trim().uppercase()
                val isPm = clean.endsWith("PM")
                val isAm = clean.endsWith("AM")
                val numeric = clean.removeSuffix("AM").removeSuffix("PM").trim()
                val parts = numeric.split(":")
                var hour = parts.getOrNull(0)?.toIntOrNull() ?: 12
                val minute = parts.getOrNull(1)?.toIntOrNull() ?: 0
                if (isPm && hour < 12) hour += 12
                if (isAm && hour == 12) hour = 0
                (hour.coerceIn(0, 23) * 60) + minute.coerceIn(0, 59)
            } catch (e: Exception) {
                12 * 60
            }
        }
    }
}

data class ExtractedLabelData(
    val productName: String? = null,
    val brand: String? = null,
    val servingSize: String? = null,
    val calories: Double? = null,
    val protein: Double? = null,
    val carbohydrates: Double? = null,
    val fat: Double? = null,
    val saturatedFat: Double? = null,
    val transFat: Double? = null,
    val sugar: Double? = null,
    val fiber: Double? = null,
    val sodium: Double? = null,
    val ingredients: List<String> = emptyList()
)

data class GeneratedDietPlan(
    val planTitle: String,
    val aiNotes: String,
    val meals: List<GeneratedDietMeal>
)

data class GeneratedDietMeal(
    val sequenceOrder: Int,
    val mealSlot: String,
    val scheduledTime: String,
    val timeMinutes: Int,
    val foodName: String,
    val quantity: String,
    val calories: Double? = null,
    val protein: Double? = null,
    val carbs: Double? = null,
    val fat: Double? = null,
    val notes: String? = null
)
