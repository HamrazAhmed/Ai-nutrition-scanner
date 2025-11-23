package com.example.data.repository

import android.content.Context
import android.graphics.Bitmap
import com.example.data.local.AppDatabase
import com.example.data.model.AIAnalysis
import com.example.data.model.DietPlanEntity
import com.example.data.model.DietPlanItemEntity
import com.example.data.model.DietPlanWithItems
import com.example.data.model.IngredientData
import com.example.data.model.NutritionFacts
import com.example.data.model.ProductEntity
import com.example.data.model.ScanRecordEntity
import com.example.data.model.UserEntity
import com.example.data.model.UserPreferencesEntity
import com.example.data.remote.ExtractedLabelData
import com.example.data.remote.GeminiClient
import com.example.data.remote.GoogleDriveBackupClient
import com.example.data.remote.GoogleDriveUserInfo
import com.example.data.remote.OpenFoodFactsClient
import com.example.data.security.SecurityManager
import com.example.util.NutritionLabelParser
import com.example.util.TextRecognitionUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID

data class DriveSyncResult(
    val fileId: String,
    val fileName: String,
    val accountEmail: String?,
    val syncedAt: Long
)

class NutritionRepository(
    private val database: AppDatabase,
    private val openFoodFactsClient: OpenFoodFactsClient = OpenFoodFactsClient(),
    private val geminiClient: GeminiClient = GeminiClient(),
    private val googleDriveClient: GoogleDriveBackupClient = GoogleDriveBackupClient()
) {
    val allProducts: Flow<List<ProductEntity>> = database.productDao().getAllProducts()
    val savedProducts: Flow<List<ProductEntity>> = database.productDao().getSavedProducts()
    val allScans: Flow<List<ScanRecordEntity>> = database.scanRecordDao().getAllScans()
    val latestScan: Flow<ScanRecordEntity?> = database.scanRecordDao().getLatestScan()
    val recentScans: Flow<List<ScanRecordEntity>> = database.scanRecordDao().getRecentScans(10)
    val userPreferences: Flow<UserPreferencesEntity?> = database.userPreferencesDao().getPreferences()
    val currentUser: Flow<UserEntity?> = database.userDao().getCurrentUser()
    val allDietPlans: Flow<List<DietPlanWithItems>> = database.dietPlanDao().getAllPlansWithItems()

    fun getTodayScanCount(): Flow<Int> {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return database.scanRecordDao().getScanCountSince(calendar.timeInMillis)
    }

    suspend fun getProductById(id: String): ProductEntity? = withContext(Dispatchers.IO) {
        database.productDao().getProductById(id)
    }

    suspend fun lookupBarcode(barcode: String): ProductEntity? = withContext(Dispatchers.IO) {
        // Check local DB first
        val existing = database.productDao().getProductByBarcode(barcode)
        if (existing != null) {
            recordScan(existing, "BARCODE", "SUCCESS")
            return@withContext existing
        }

        // Query OpenFoodFacts
        val remoteProduct = openFoodFactsClient.lookupBarcode(barcode)
        if (remoteProduct != null) {
            database.productDao().insertProduct(remoteProduct)
            recordScan(remoteProduct, "BARCODE", "SUCCESS")
            return@withContext remoteProduct
        }

        null
    }

    suspend fun processNutritionLabelImage(bitmap: Bitmap): ExtractedLabelData? = withContext(Dispatchers.IO) {
        // Step 1: On-device OCR
        val localOcrText = TextRecognitionUtil.recognizeText(bitmap)
        var extracted: ExtractedLabelData? = null

        if (!localOcrText.isNullOrBlank()) {
            val parsed = NutritionLabelParser.parseNutritionText(localOcrText)
            // If we detected at least calories or protein, local OCR succeeded!
            if (parsed.calories != null || parsed.protein != null) {
                extracted = parsed
            }
        }

        // Step 2: If local OCR was partial or empty, use Gemini multimodal vision API
        if (extracted == null || extracted.calories == null) {
            val aiExtracted = geminiClient.analyzeLabelImage(bitmap)
            if (aiExtracted != null) {
                extracted = aiExtracted
            }
        }

        extracted
    }

    suspend fun processIngredientImage(bitmap: Bitmap): IngredientData = withContext(Dispatchers.IO) {
        val ocrText = TextRecognitionUtil.recognizeText(bitmap) ?: ""
        val ingredientsList = NutritionLabelParser.extractIngredients(ocrText)
        val allergens = OpenFoodFactsClient.detectAllergensFromText(ocrText)

        IngredientData(
            rawText = ocrText,
            normalizedIngredients = ingredientsList,
            detectedAllergens = allergens
        )
    }

    suspend fun saveProduct(product: ProductEntity) = withContext(Dispatchers.IO) {
        database.productDao().insertProduct(product)
    }

    suspend fun updateProduct(product: ProductEntity) = withContext(Dispatchers.IO) {
        database.productDao().updateProduct(product)
    }

    suspend fun setSavedStatus(id: String, isSaved: Boolean) = withContext(Dispatchers.IO) {
        database.productDao().setSavedStatus(id, isSaved)
    }

    suspend fun deleteProduct(id: String) = withContext(Dispatchers.IO) {
        database.productDao().deleteProduct(id)
    }

    suspend fun recordScan(
        product: ProductEntity,
        scanType: String,
        status: String = "SUCCESS",
        imageUri: String? = null
    ) = withContext(Dispatchers.IO) {
        val record = ScanRecordEntity(
            id = UUID.randomUUID().toString(),
            productId = product.id,
            productName = product.name,
            productBrand = product.brand,
            calories = product.nutritionFacts.calories,
            protein = product.nutritionFacts.protein,
            carbs = product.nutritionFacts.carbohydrates,
            fat = product.nutritionFacts.fat,
            aiSummary = product.aiAnalysis?.summary,
            scanType = scanType,
            timestamp = System.currentTimeMillis(),
            imageUri = imageUri,
            extractionStatus = status
        )
        database.scanRecordDao().insertScan(record)
    }

    suspend fun deleteScan(scanId: String) = withContext(Dispatchers.IO) {
        database.scanRecordDao().deleteScan(scanId)
    }

    suspend fun clearAllScans() = withContext(Dispatchers.IO) {
        database.scanRecordDao().clearAllScans()
    }

    suspend fun getPreferencesSync(): UserPreferencesEntity {
        return database.userPreferencesDao().getPreferencesSync() ?: UserPreferencesEntity()
    }

    suspend fun updatePreferences(preferences: UserPreferencesEntity) = withContext(Dispatchers.IO) {
        database.userPreferencesDao().insertOrUpdate(preferences)
    }

    suspend fun saveUser(user: UserEntity) = withContext(Dispatchers.IO) {
        database.userDao().insertUser(user)
    }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        database.userDao().clearUser()
    }

    suspend fun explainProduct(product: ProductEntity): AIAnalysis? = withContext(Dispatchers.IO) {
        val prefs = getPreferencesSync()
        val analysis = geminiClient.explainProduct(
            productName = product.name,
            servingSize = product.servingSize,
            nutrition = product.nutritionFacts,
            ingredients = product.ingredientData.normalizedIngredients,
            userGoal = prefs.goal,
            dietaryPreferences = prefs.dietaryPreferences
        )
        if (analysis != null) {
            val updated = product.copy(aiAnalysis = analysis)
            database.productDao().updateProduct(updated)
            database.scanRecordDao().updateAiSummaryForProduct(product.id, analysis.summary)
        }
        analysis
    }

    suspend fun askProductQuestion(product: ProductEntity, question: String): String = withContext(Dispatchers.IO) {
        val prefs = getPreferencesSync()
        geminiClient.askNutritionQuestion(
            productName = product.name,
            servingSize = product.servingSize,
            nutrition = product.nutritionFacts,
            ingredients = product.ingredientData.normalizedIngredients,
            question = question,
            userGoal = prefs.goal
        )
    }

    suspend fun explainIngredient(ingredientName: String, product: ProductEntity): String = withContext(Dispatchers.IO) {
        geminiClient.explainIngredient(ingredientName, product.name)
    }

    suspend fun compareProducts(productA: ProductEntity, productB: ProductEntity): String = withContext(Dispatchers.IO) {
        val prefs = getPreferencesSync()
        geminiClient.compareProducts(
            prodA = productA.name,
            nutriA = productA.nutritionFacts,
            prodB = productB.name,
            nutriB = productB.nutritionFacts,
            userGoal = prefs.goal
        )
    }

    // Diet Plans (Manual + AI Generated with Time, Quantity & Sequence)
    suspend fun createManualDietPlan(
        title: String,
        goal: String,
        targetCalories: Int?
    ): DietPlanEntity = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val plan = DietPlanEntity(
            id = UUID.randomUUID().toString(),
            title = title.ifBlank { "My Custom Diet Plan" },
            goal = goal.ifBlank { "Balanced Nutrition" },
            targetCalories = targetCalories,
            isAiGenerated = false,
            aiNotes = null,
            createdAt = now,
            updatedAt = now
        )
        database.dietPlanDao().insertPlan(plan)
        plan
    }

    suspend fun generateAndSaveAiDietPlan(
        goal: String,
        targetCalories: Int,
        mealCount: Int,
        customNotes: String
    ): DietPlanWithItems = withContext(Dispatchers.IO) {
        val prefs = getPreferencesSync()
        val generated = geminiClient.generateDietPlan(
            goal = goal,
            targetCalories = targetCalories,
            mealCount = mealCount,
            dietaryPreferences = prefs.dietaryPreferences,
            allergies = prefs.allergies,
            customNotes = customNotes
        )

        val now = System.currentTimeMillis()
        val planId = UUID.randomUUID().toString()
        val plan = DietPlanEntity(
            id = planId,
            title = generated.planTitle,
            goal = goal,
            targetCalories = targetCalories,
            isAiGenerated = true,
            aiNotes = generated.aiNotes,
            createdAt = now,
            updatedAt = now
        )

        val items = generated.meals.mapIndexed { idx, meal ->
            DietPlanItemEntity(
                id = UUID.randomUUID().toString(),
                planId = planId,
                sequenceOrder = idx + 1,
                mealSlot = meal.mealSlot,
                scheduledTime = meal.scheduledTime,
                timeMinutes = meal.timeMinutes,
                foodName = meal.foodName,
                quantity = meal.quantity,
                calories = meal.calories,
                protein = meal.protein,
                carbs = meal.carbs,
                fat = meal.fat,
                notes = meal.notes,
                isCompleted = false
            )
        }

        database.dietPlanDao().insertPlan(plan)
        database.dietPlanDao().insertItems(items)
        DietPlanWithItems(plan = plan, items = items)
    }

    suspend fun saveDietPlanItem(
        planId: String,
        existingItemId: String?,
        mealSlot: String,
        scheduledTime: String,
        timeMinutes: Int,
        foodName: String,
        quantity: String,
        desiredSequence: Int?,
        calories: Double?,
        protein: Double?,
        carbs: Double?,
        fat: Double?,
        notes: String?
    ) = withContext(Dispatchers.IO) {
        val currentItems = database.dietPlanDao().getItemsOrderedForPlan(planId).toMutableList()
        val existing = existingItemId?.let { id -> currentItems.firstOrNull { it.id == id } }

        val targetItem = DietPlanItemEntity(
            id = existing?.id ?: UUID.randomUUID().toString(),
            planId = planId,
            sequenceOrder = desiredSequence ?: (currentItems.size + 1),
            mealSlot = mealSlot.ifBlank { "Meal" },
            scheduledTime = scheduledTime.ifBlank { "12:00 PM" },
            timeMinutes = timeMinutes,
            foodName = foodName.trim(),
            quantity = quantity.ifBlank { "1 serving" },
            calories = calories,
            protein = protein,
            carbs = carbs,
            fat = fat,
            notes = notes?.ifBlank { null },
            isCompleted = existing?.isCompleted ?: false
        )

        if (existing != null) {
            currentItems.removeAll { it.id == existing.id }
        }
        val insertIndex = ((desiredSequence ?: (currentItems.size + 1)) - 1).coerceIn(0, currentItems.size)
        currentItems.add(insertIndex, targetItem)

        val reindexed = currentItems.mapIndexed { index, item ->
            item.copy(sequenceOrder = index + 1)
        }
        database.dietPlanDao().insertItems(reindexed)
        database.dietPlanDao().touchPlan(planId)
    }

    suspend fun moveDietPlanItem(planId: String, itemId: String, direction: Int) = withContext(Dispatchers.IO) {
        val items = database.dietPlanDao().getItemsOrderedForPlan(planId).toMutableList()
        val index = items.indexOfFirst { it.id == itemId }
        if (index == -1) return@withContext
        val targetIndex = (index + direction).coerceIn(0, items.lastIndex)
        if (targetIndex == index) return@withContext

        val moved = items.removeAt(index)
        items.add(targetIndex, moved)
        val reindexed = items.mapIndexed { idx, item -> item.copy(sequenceOrder = idx + 1) }
        database.dietPlanDao().updateItems(reindexed)
        database.dietPlanDao().touchPlan(planId)
    }

    suspend fun sortDietPlanByTime(planId: String) = withContext(Dispatchers.IO) {
        val items = database.dietPlanDao().getItemsOrderedForPlan(planId)
            .sortedBy { it.timeMinutes }
            .mapIndexed { idx, item -> item.copy(sequenceOrder = idx + 1) }
        if (items.isNotEmpty()) {
            database.dietPlanDao().updateItems(items)
            database.dietPlanDao().touchPlan(planId)
        }
    }

    suspend fun deleteDietPlanItem(planId: String, itemId: String) = withContext(Dispatchers.IO) {
        database.dietPlanDao().deleteItemById(itemId)
        val remaining = database.dietPlanDao().getItemsOrderedForPlan(planId)
            .mapIndexed { idx, item -> item.copy(sequenceOrder = idx + 1) }
        if (remaining.isNotEmpty()) {
            database.dietPlanDao().updateItems(remaining)
        }
        database.dietPlanDao().touchPlan(planId)
    }

    suspend fun toggleDietPlanItemCompleted(itemId: String, completed: Boolean) = withContext(Dispatchers.IO) {
        database.dietPlanDao().setItemCompleted(itemId, completed)
    }

    suspend fun resetDietPlanChecklist(planId: String) = withContext(Dispatchers.IO) {
        database.dietPlanDao().resetDailyChecks(planId)
    }

    suspend fun deleteDietPlan(planId: String) = withContext(Dispatchers.IO) {
        database.dietPlanDao().deletePlan(planId)
    }

    suspend fun exportEncryptedBackup(): String = withContext(Dispatchers.IO) {
        val products = database.productDao().getAllProducts().firstOrNull() ?: emptyList()
        val scans = database.scanRecordDao().getAllScans().firstOrNull() ?: emptyList()
        val dietPlans = database.dietPlanDao().getAllPlansWithItems().firstOrNull() ?: emptyList()
        val prefs = getPreferencesSync()

        val rootJson = JSONObject().apply {
            put("version", 1)
            put("timestamp", System.currentTimeMillis())

            val productsArray = JSONArray()
            for (p in products) {
                productsArray.put(JSONObject().apply {
                    put("id", p.id)
                    put("barcode", p.barcode)
                    put("name", p.name)
                    put("brand", p.brand)
                    put("servingSize", p.servingSize)
                    put("source", p.source)
                    put("isSaved", p.isSaved)
                    put("calories", p.nutritionFacts.calories ?: JSONObject.NULL)
                    put("protein", p.nutritionFacts.protein ?: JSONObject.NULL)
                    put("carbs", p.nutritionFacts.carbohydrates ?: JSONObject.NULL)
                    put("fat", p.nutritionFacts.fat ?: JSONObject.NULL)
                    put("sugar", p.nutritionFacts.sugar ?: JSONObject.NULL)
                    put("fiber", p.nutritionFacts.fiber ?: JSONObject.NULL)
                    put("sodium", p.nutritionFacts.sodium ?: JSONObject.NULL)
                })
            }
            put("products", productsArray)

            val scansArray = JSONArray()
            for (s in scans) {
                scansArray.put(JSONObject().apply {
                    put("id", s.id)
                    put("productId", s.productId)
                    put("productName", s.productName)
                    put("productBrand", s.productBrand ?: JSONObject.NULL)
                    put("calories", s.calories ?: JSONObject.NULL)
                    put("protein", s.protein ?: JSONObject.NULL)
                    put("carbs", s.carbs ?: JSONObject.NULL)
                    put("fat", s.fat ?: JSONObject.NULL)
                    put("aiSummary", s.aiSummary ?: JSONObject.NULL)
                    put("scanType", s.scanType)
                    put("timestamp", s.timestamp)
                })
            }
            put("scans", scansArray)

            val plansArray = JSONArray()
            for (planWithItems in dietPlans) {
                val plan = planWithItems.plan
                val itemsArray = JSONArray()
                for (item in planWithItems.items.sortedBy { it.sequenceOrder }) {
                    itemsArray.put(JSONObject().apply {
                        put("id", item.id)
                        put("planId", item.planId)
                        put("sequenceOrder", item.sequenceOrder)
                        put("mealSlot", item.mealSlot)
                        put("scheduledTime", item.scheduledTime)
                        put("timeMinutes", item.timeMinutes)
                        put("foodName", item.foodName)
                        put("quantity", item.quantity)
                        put("calories", item.calories ?: JSONObject.NULL)
                        put("protein", item.protein ?: JSONObject.NULL)
                        put("carbs", item.carbs ?: JSONObject.NULL)
                        put("fat", item.fat ?: JSONObject.NULL)
                        put("notes", item.notes ?: JSONObject.NULL)
                        put("isCompleted", item.isCompleted)
                    })
                }
                plansArray.put(JSONObject().apply {
                    put("id", plan.id)
                    put("title", plan.title)
                    put("goal", plan.goal)
                    put("targetCalories", plan.targetCalories ?: JSONObject.NULL)
                    put("isAiGenerated", plan.isAiGenerated)
                    put("aiNotes", plan.aiNotes ?: JSONObject.NULL)
                    put("createdAt", plan.createdAt)
                    put("updatedAt", plan.updatedAt)
                    put("items", itemsArray)
                })
            }
            put("dietPlans", plansArray)

            put("preferences", JSONObject().apply {
                put("goal", prefs.goal)
                put("dietaryPreferences", JSONArray(prefs.dietaryPreferences))
                put("allergies", JSONArray(prefs.allergies))
            })
        }

        val encrypted = SecurityManager.encryptData(rootJson.toString())
        updatePreferences(prefs.copy(lastBackupTime = System.currentTimeMillis()))
        encrypted
    }

    suspend fun restoreEncryptedBackup(encryptedData: String): Boolean = withContext(Dispatchers.IO) {
        try {
            val decrypted = SecurityManager.decryptData(encryptedData) ?: return@withContext false
            val root = JSONObject(decrypted)
            val version = root.optInt("version", 0)
            if (version < 1) return@withContext false

            val productsArray = root.optJSONArray("products")
            if (productsArray != null) {
                for (i in 0 until productsArray.length()) {
                    val obj = productsArray.getJSONObject(i)
                    val p = ProductEntity(
                        id = obj.getString("id"),
                        barcode = obj.optString("barcode").ifEmpty { null },
                        name = obj.getString("name"),
                        brand = obj.optString("brand").ifEmpty { null },
                        servingSize = obj.optString("servingSize").ifEmpty { null },
                        source = obj.optString("source", "RESTORED_BACKUP"),
                        isSaved = obj.optBoolean("isSaved", false),
                        nutritionFacts = NutritionFacts(
                            calories = if (obj.isNull("calories")) null else obj.optDouble("calories"),
                            protein = if (obj.isNull("protein")) null else obj.optDouble("protein"),
                            carbohydrates = if (obj.isNull("carbs")) null else obj.optDouble("carbs"),
                            fat = if (obj.isNull("fat")) null else obj.optDouble("fat"),
                            sugar = if (obj.isNull("sugar")) null else obj.optDouble("sugar"),
                            fiber = if (obj.isNull("fiber")) null else obj.optDouble("fiber"),
                            sodium = if (obj.isNull("sodium")) null else obj.optDouble("sodium")
                        )
                    )
                    database.productDao().insertProduct(p)
                }
            }

            val scansArray = root.optJSONArray("scans")
            if (scansArray != null) {
                for (i in 0 until scansArray.length()) {
                    val obj = scansArray.getJSONObject(i)
                    val s = ScanRecordEntity(
                        id = obj.getString("id"),
                        productId = obj.getString("productId"),
                        productName = obj.getString("productName"),
                        productBrand = if (obj.isNull("productBrand")) null else obj.optString("productBrand").ifEmpty { null },
                        calories = if (obj.isNull("calories")) null else obj.optDouble("calories"),
                        protein = if (obj.isNull("protein")) null else obj.optDouble("protein"),
                        carbs = if (obj.isNull("carbs")) null else obj.optDouble("carbs"),
                        fat = if (obj.isNull("fat")) null else obj.optDouble("fat"),
                        aiSummary = if (obj.isNull("aiSummary")) null else obj.optString("aiSummary").ifEmpty { null },
                        scanType = obj.optString("scanType", "BACKUP"),
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                    )
                    database.scanRecordDao().insertScan(s)
                }
            }

            val plansArray = root.optJSONArray("dietPlans")
            if (plansArray != null) {
                for (i in 0 until plansArray.length()) {
                    val obj = plansArray.getJSONObject(i)
                    val plan = DietPlanEntity(
                        id = obj.getString("id"),
                        title = obj.getString("title"),
                        goal = obj.optString("goal", "Balanced Nutrition"),
                        targetCalories = if (obj.isNull("targetCalories")) null else obj.optInt("targetCalories"),
                        isAiGenerated = obj.optBoolean("isAiGenerated", false),
                        aiNotes = if (obj.isNull("aiNotes")) null else obj.optString("aiNotes").ifEmpty { null },
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                    )
                    database.dietPlanDao().insertPlan(plan)

                    val itemsArr = obj.optJSONArray("items")
                    if (itemsArr != null) {
                        val restoredItems = mutableListOf<DietPlanItemEntity>()
                        for (j in 0 until itemsArr.length()) {
                            val itemObj = itemsArr.getJSONObject(j)
                            restoredItems.add(
                                DietPlanItemEntity(
                                    id = itemObj.getString("id"),
                                    planId = plan.id,
                                    sequenceOrder = itemObj.optInt("sequenceOrder", j + 1),
                                    mealSlot = itemObj.optString("mealSlot", "Meal"),
                                    scheduledTime = itemObj.optString("scheduledTime", "12:00 PM"),
                                    timeMinutes = itemObj.optInt("timeMinutes", 12 * 60),
                                    foodName = itemObj.getString("foodName"),
                                    quantity = itemObj.optString("quantity", "1 serving"),
                                    calories = if (itemObj.isNull("calories")) null else itemObj.optDouble("calories"),
                                    protein = if (itemObj.isNull("protein")) null else itemObj.optDouble("protein"),
                                    carbs = if (itemObj.isNull("carbs")) null else itemObj.optDouble("carbs"),
                                    fat = if (itemObj.isNull("fat")) null else itemObj.optDouble("fat"),
                                    notes = if (itemObj.isNull("notes")) null else itemObj.optString("notes").ifEmpty { null },
                                    isCompleted = itemObj.optBoolean("isCompleted", false)
                                )
                            )
                        }
                        database.dietPlanDao().insertItems(restoredItems)
                    }
                }
            }

            val prefsObj = root.optJSONObject("preferences")
            if (prefsObj != null) {
                val currentPrefs = getPreferencesSync()
                val diets = mutableListOf<String>()
                prefsObj.optJSONArray("dietaryPreferences")?.let { arr ->
                    for (i in 0 until arr.length()) diets.add(arr.getString(i))
                }
                val allergies = mutableListOf<String>()
                prefsObj.optJSONArray("allergies")?.let { arr ->
                    for (i in 0 until arr.length()) allergies.add(arr.getString(i))
                }
                updatePreferences(
                    currentPrefs.copy(
                        goal = prefsObj.optString("goal", currentPrefs.goal),
                        dietaryPreferences = diets,
                        allergies = allergies
                    )
                )
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun fetchGoogleUserInfo(accessToken: String): GoogleDriveUserInfo? {
        return googleDriveClient.fetchUserInfo(accessToken)
    }

    suspend fun pushBackupToGoogleDrive(
        accessToken: String,
        accountEmailOverride: String? = null
    ): Result<DriveSyncResult> = withContext(Dispatchers.IO) {
        val prefs = getPreferencesSync()
        val resolvedEmail = accountEmailOverride
            ?: prefs.driveAccountEmail
            ?: database.userDao().getCurrentUserSync()?.email
            ?: googleDriveClient.fetchUserInfo(accessToken)?.email

        val encrypted = exportEncryptedBackup()
        val productsCount = (database.productDao().getAllProducts().firstOrNull() ?: emptyList()).size
        val scansCount = (database.scanRecordDao().getAllScans().firstOrNull() ?: emptyList()).size
        val plansCount = (database.dietPlanDao().getAllPlansWithItems().firstOrNull() ?: emptyList()).size
        val now = System.currentTimeMillis()

        val envelopeJson = JSONObject().apply {
            put("app", "AI Nutrition Scanner")
            put("schemaVersion", 2)
            put("accountEmail", resolvedEmail ?: JSONObject.NULL)
            put("updatedAt", now)
            put("summary", JSONObject().apply {
                put("products", productsCount)
                put("scans", scansCount)
                put("dietPlans", plansCount)
            })
            put("encryptedBackup", encrypted)
        }.toString()

        val uploadResult = googleDriveClient.uploadOrUpdateBackup(
            accessToken = accessToken,
            existingFileId = prefs.driveBackupFileId,
            backupEnvelopeJson = envelopeJson
        )

        uploadResult.map { driveFile ->
            val latestPrefs = getPreferencesSync()
            updatePreferences(
                latestPrefs.copy(
                    lastDriveBackupTime = now,
                    driveAccountEmail = resolvedEmail ?: latestPrefs.driveAccountEmail,
                    driveBackupFileId = driveFile.id
                )
            )
            DriveSyncResult(
                fileId = driveFile.id,
                fileName = driveFile.name,
                accountEmail = resolvedEmail,
                syncedAt = now
            )
        }
    }

    suspend fun restoreBackupFromGoogleDrive(accessToken: String): Result<Boolean> = withContext(Dispatchers.IO) {
        val prefs = getPreferencesSync()
        val downloadResult = googleDriveClient.downloadBackup(
            accessToken = accessToken,
            preferredFileId = prefs.driveBackupFileId
        )
        downloadResult.fold(
            onSuccess = { rawContent ->
                val payload = try {
                    val json = JSONObject(rawContent)
                    json.optString("encryptedBackup").ifBlank { rawContent }
                } catch (_: Exception) {
                    rawContent
                }
                val restored = restoreEncryptedBackup(payload)
                if (restored) {
                    val latestPrefs = getPreferencesSync()
                    updatePreferences(latestPrefs.copy(lastDriveBackupTime = System.currentTimeMillis()))
                    Result.success(true)
                } else {
                    Result.failure(IllegalStateException("Backup file could not be decrypted or parsed"))
                }
            },
            onFailure = { e ->
                Result.failure(e)
            }
        )
    }
}
