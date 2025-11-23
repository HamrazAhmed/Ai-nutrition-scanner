package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.model.AIAnalysis
import com.example.data.model.DietPlanWithItems
import com.example.data.model.IngredientData
import com.example.data.model.NutritionFacts
import com.example.data.model.ProductEntity
import com.example.data.model.ScanRecordEntity
import com.example.data.model.UserEntity
import com.example.data.model.UserPreferencesEntity
import com.example.data.remote.ExtractedLabelData
import com.example.data.remote.GoogleAuthHelper
import com.example.data.remote.OpenFoodFactsClient
import com.example.data.repository.NutritionRepository
import com.example.data.security.SecurityManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

sealed class Screen {
    object Welcome : Screen()
    object Onboarding : Screen()
    object Home : Screen()
    object Scan : Screen()
    object DietPlan : Screen()
    object History : Screen()
    object Saved : Screen()
    data class ProductDetail(val productId: String) : Screen()
    object OcrReview : Screen()
    object ManualEntry : Screen()
    object Compare : Screen()
    object Settings : Screen()
    object AppLock : Screen()
}

sealed class ScanUiState {
    object Idle : ScanUiState()
    data class Processing(val message: String) : ScanUiState()
    data class BarcodeNotFound(val barcode: String) : ScanUiState()
    data class Error(val message: String) : ScanUiState()
}

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = NutritionRepository(AppDatabase.getInstance(application))

    val currentUser: StateFlow<UserEntity?> = repository.currentUser
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val userPreferences: StateFlow<UserPreferencesEntity> = repository.userPreferences
        .map { it ?: UserPreferencesEntity() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferencesEntity())

    val todayScanCount: StateFlow<Int> = repository.getTodayScanCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val savedProducts: StateFlow<List<ProductEntity>> = repository.savedProducts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allProducts: StateFlow<List<ProductEntity>> = repository.allProducts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val latestScan: StateFlow<ScanRecordEntity?> = repository.latestScan
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val recentScans: StateFlow<List<ScanRecordEntity>> = repository.recentScans
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allScans: StateFlow<List<ScanRecordEntity>> = repository.allScans
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dietPlans: StateFlow<List<DietPlanWithItems>> = repository.allDietPlans
        .map { list ->
            list.map { planWithItems ->
                planWithItems.copy(items = planWithItems.items.sortedBy { it.sequenceOrder })
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedDietPlanId = MutableStateFlow<String?>(null)
    val selectedDietPlanId: StateFlow<String?> = _selectedDietPlanId.asStateFlow()

    val activeDietPlan: StateFlow<DietPlanWithItems?> = combine(
        dietPlans,
        _selectedDietPlanId
    ) { plans, selectedId ->
        plans.firstOrNull { it.plan.id == selectedId } ?: plans.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _isGeneratingDietPlan = MutableStateFlow(false)
    val isGeneratingDietPlan: StateFlow<Boolean> = _isGeneratingDietPlan.asStateFlow()

    private val _currentScreen = MutableStateFlow<Screen>(Screen.Home)
    val currentScreen: StateFlow<Screen> = _currentScreen.asStateFlow()

    private val _screenStack = mutableListOf<Screen>()

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _selectedProduct = MutableStateFlow<ProductEntity?>(null)
    val selectedProduct: StateFlow<ProductEntity?> = _selectedProduct.asStateFlow()

    private val _pendingOcrData = MutableStateFlow<ExtractedLabelData?>(null)
    val pendingOcrData: StateFlow<ExtractedLabelData?> = _pendingOcrData.asStateFlow()

    private val _scanState = MutableStateFlow<ScanUiState>(ScanUiState.Idle)
    val scanState: StateFlow<ScanUiState> = _scanState.asStateFlow()

    private val _isExplainingAi = MutableStateFlow(false)
    val isExplainingAi: StateFlow<Boolean> = _isExplainingAi.asStateFlow()

    private val _ingredientExplanation = MutableStateFlow<Pair<String, String>?>(null)
    val ingredientExplanation: StateFlow<Pair<String, String>?> = _ingredientExplanation.asStateFlow()

    // Comparison state
    private val _compareProductA = MutableStateFlow<ProductEntity?>(null)
    val compareProductA: StateFlow<ProductEntity?> = _compareProductA.asStateFlow()

    private val _compareProductB = MutableStateFlow<ProductEntity?>(null)
    val compareProductB: StateFlow<ProductEntity?> = _compareProductB.asStateFlow()

    private val _compareAiAnalysis = MutableStateFlow<String?>(null)
    val compareAiAnalysis: StateFlow<String?> = _compareAiAnalysis.asStateFlow()

    private val _isComparingAi = MutableStateFlow(false)
    val isComparingAi: StateFlow<Boolean> = _isComparingAi.asStateFlow()

    private val _aiQuestionAnswer = MutableStateFlow<Pair<String, String>?>(null)
    val aiQuestionAnswer: StateFlow<Pair<String, String>?> = _aiQuestionAnswer.asStateFlow()

    private val _isAskingQuestion = MutableStateFlow(false)
    val isAskingQuestion: StateFlow<Boolean> = _isAskingQuestion.asStateFlow()

    // Notification toast / message
    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    // Google Drive sync state (in-memory short-lived access token + sync indicator)
    private val _isDriveSyncing = MutableStateFlow(false)
    val isDriveSyncing: StateFlow<Boolean> = _isDriveSyncing.asStateFlow()

    private val _hasDriveSessionToken = MutableStateFlow(false)
    val hasDriveSessionToken: StateFlow<Boolean> = _hasDriveSessionToken.asStateFlow()

    @Volatile
    private var cachedDriveAccessToken: String? = null

    init {
        checkInitialDestination()
    }

    private fun checkInitialDestination() {
        viewModelScope.launch {
            val user = repository.currentUser.firstOrNull()
            val prefs = repository.getPreferencesSync()

            if (user == null || !user.isSignedIn) {
                _currentScreen.value = Screen.Welcome
            } else if (prefs.isAppLockEnabled && !_isUnlocked.value) {
                _currentScreen.value = Screen.AppLock
            } else {
                _currentScreen.value = Screen.Home
            }
        }
    }

    fun navigateTo(screen: Screen) {
        if (_currentScreen.value != screen) {
            _screenStack.add(_currentScreen.value)
            _currentScreen.value = screen
        }
    }

    fun navigateBack() {
        if (_screenStack.isNotEmpty()) {
            _currentScreen.value = _screenStack.removeAt(_screenStack.size - 1)
        } else {
            _currentScreen.value = Screen.Home
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun showMessage(msg: String) {
        _statusMessage.value = msg
    }

    // Auth
    fun completeGoogleSignIn(
        email: String,
        displayName: String,
        photoUrl: String?,
        navigateAfterSignIn: Boolean = true
    ) {
        viewModelScope.launch {
            val existingUser = repository.currentUser.firstOrNull()
            val user = UserEntity(
                id = existingUser?.id ?: UUID.randomUUID().toString(),
                email = email,
                displayName = displayName,
                photoUrl = photoUrl,
                isSignedIn = true
            )
            repository.saveUser(user)
            val prefs = repository.getPreferencesSync()
            repository.updatePreferences(prefs.copy(driveAccountEmail = email))
            if (navigateAfterSignIn) {
                _currentScreen.value = Screen.Onboarding
            }
        }
    }

    fun continueOfflineLocalMode() {
        viewModelScope.launch {
            val user = UserEntity(
                id = UUID.randomUUID().toString(),
                email = "Local Device Only",
                displayName = "Guest User",
                photoUrl = null,
                isSignedIn = true
            )
            repository.saveUser(user)
            _currentScreen.value = Screen.Onboarding
        }
    }

    fun signOut() {
        viewModelScope.launch {
            GoogleAuthHelper.clearSignInSession(getApplication())
            cachedDriveAccessToken = null
            _hasDriveSessionToken.value = false
            repository.signOut()
            _isUnlocked.value = false
            _currentScreen.value = Screen.Welcome
        }
    }

    fun getCachedDriveToken(): String? = cachedDriveAccessToken

    fun onDriveAccessTokenObtained(
        accessToken: String,
        triggerPushNow: Boolean = true,
        isRestore: Boolean = false,
        navigateToOnboardingIfWelcome: Boolean = false
    ) {
        cachedDriveAccessToken = accessToken
        _hasDriveSessionToken.value = true
        viewModelScope.launch {
            // Ensure real Gmail email/name from Google OAuth userinfo is saved
            val userInfo = repository.fetchGoogleUserInfo(accessToken)
            if (userInfo != null) {
                val existingUser = repository.currentUser.firstOrNull()
                repository.saveUser(
                    UserEntity(
                        id = existingUser?.id ?: UUID.randomUUID().toString(),
                        email = userInfo.email,
                        displayName = userInfo.name,
                        photoUrl = userInfo.pictureUrl ?: existingUser?.photoUrl,
                        isSignedIn = true
                    )
                )
                val prefs = repository.getPreferencesSync()
                repository.updatePreferences(prefs.copy(driveAccountEmail = userInfo.email))
            }

            if (isRestore) {
                restoreFromGoogleDrive(accessToken)
            } else if (triggerPushNow) {
                pushToGoogleDrive(accessToken)
            }

            if (navigateToOnboardingIfWelcome && _currentScreen.value is Screen.Welcome) {
                _currentScreen.value = Screen.Onboarding
            }
        }
    }

    fun pushToGoogleDrive(accessToken: String? = cachedDriveAccessToken) {
        if (accessToken.isNullOrBlank()) {
            showMessage("Connect Google Drive first to sync")
            return
        }
        viewModelScope.launch {
            _isDriveSyncing.value = true
            val result = repository.pushBackupToGoogleDrive(accessToken)
            _isDriveSyncing.value = false
            result.fold(
                onSuccess = { sync ->
                    val acct = sync.accountEmail?.let { " ($it)" } ?: ""
                    showMessage("Backed up locally & pushed to Google Drive$acct")
                },
                onFailure = { err ->
                    if (err.message?.contains("401") == true) {
                        cachedDriveAccessToken = null
                        _hasDriveSessionToken.value = false
                    }
                    showMessage("Saved locally; Drive push failed: ${err.message ?: "Network error"}")
                }
            )
        }
    }

    fun restoreFromGoogleDrive(accessToken: String? = cachedDriveAccessToken) {
        if (accessToken.isNullOrBlank()) {
            showMessage("Authorize Google Drive to restore backup")
            return
        }
        viewModelScope.launch {
            _isDriveSyncing.value = true
            val result = repository.restoreBackupFromGoogleDrive(accessToken)
            _isDriveSyncing.value = false
            result.fold(
                onSuccess = {
                    showMessage("Restored products, history & diet plans from Google Drive")
                },
                onFailure = { err ->
                    showMessage(err.message ?: "Failed to restore from Google Drive")
                }
            )
        }
    }

    fun setAutoDriveBackup(enabled: Boolean) {
        viewModelScope.launch {
            repository.updatePreferences(userPreferences.value.copy(autoDriveBackup = enabled))
            showMessage(if (enabled) "Auto-sync to Google Drive enabled" else "Auto-sync to Google Drive paused")
        }
    }

    private fun triggerAutoDriveSyncIfReady() {
        val token = cachedDriveAccessToken ?: return
        if (!userPreferences.value.autoDriveBackup) return
        viewModelScope.launch {
            repository.pushBackupToGoogleDrive(token)
        }
    }

    // App Lock PIN
    fun unlockWithPin(pin: String): Boolean {
        val storedHash = userPreferences.value.appLockPin
        if (SecurityManager.verifyPin(pin, storedHash)) {
            _isUnlocked.value = true
            _currentScreen.value = Screen.Home
            return true
        }
        return false
    }

    fun setAppLock(enabled: Boolean, pin: String? = null) {
        viewModelScope.launch {
            val current = userPreferences.value
            val updated = current.copy(
                isAppLockEnabled = enabled,
                appLockPin = if (enabled && pin != null) SecurityManager.hashPin(pin) else current.appLockPin
            )
            repository.updatePreferences(updated)
            showMessage(if (enabled) "App lock enabled" else "App lock disabled")
        }
    }

    // Preferences & Onboarding
    fun updateGoal(goal: String) {
        viewModelScope.launch {
            repository.updatePreferences(userPreferences.value.copy(goal = goal))
            triggerAutoDriveSyncIfReady()
        }
    }

    fun updateDietaryPreferences(dietary: List<String>) {
        viewModelScope.launch {
            repository.updatePreferences(userPreferences.value.copy(dietaryPreferences = dietary))
            triggerAutoDriveSyncIfReady()
        }
    }

    fun updateAllergies(allergies: List<String>) {
        viewModelScope.launch {
            repository.updatePreferences(userPreferences.value.copy(allergies = allergies))
            triggerAutoDriveSyncIfReady()
        }
    }

    fun completeOnboarding() {
        _currentScreen.value = Screen.Home
        triggerAutoDriveSyncIfReady()
    }

    // Barcode Scanning
    fun handleBarcodeDetected(barcode: String) {
        viewModelScope.launch {
            _scanState.value = ScanUiState.Processing("Looking up product in database...")
            val product = repository.lookupBarcode(barcode)
            if (product != null) {
                _selectedProduct.value = product
                _aiQuestionAnswer.value = null
                _scanState.value = ScanUiState.Idle
                navigateTo(Screen.ProductDetail(product.id))
                autoGenerateAiSummary(product)
                triggerAutoDriveSyncIfReady()
            } else {
                _scanState.value = ScanUiState.BarcodeNotFound(barcode)
            }
        }
    }

    // Label Image OCR
    fun handleLabelCaptured(bitmap: Bitmap) {
        viewModelScope.launch {
            _scanState.value = ScanUiState.Processing("Reading nutrition facts from label...")
            val extracted = repository.processNutritionLabelImage(bitmap)
            _scanState.value = ScanUiState.Idle
            if (extracted != null) {
                _pendingOcrData.value = extracted
                navigateTo(Screen.OcrReview)
            } else {
                _scanState.value = ScanUiState.Error("Could not read nutrition values clearly. Try again or enter manually.")
            }
        }
    }

    // Ingredient Image OCR
    fun handleIngredientsCaptured(bitmap: Bitmap) {
        viewModelScope.launch {
            _scanState.value = ScanUiState.Processing("Reading ingredient list & allergens...")
            val ingredientData = repository.processIngredientImage(bitmap)
            _scanState.value = ScanUiState.Idle

            val newProduct = ProductEntity(
                id = UUID.randomUUID().toString(),
                name = "Scanned Ingredients Product",
                brand = null,
                servingSize = "1 serving",
                source = "LABEL_OCR",
                ingredientData = ingredientData
            )
            repository.saveProduct(newProduct)
            repository.recordScan(newProduct, "INGREDIENTS", "SUCCESS")
            _selectedProduct.value = newProduct
            _aiQuestionAnswer.value = null
            navigateTo(Screen.ProductDetail(newProduct.id))
            autoGenerateAiSummary(newProduct)
            triggerAutoDriveSyncIfReady()
        }
    }

    // Save OCR confirmed product
    fun confirmOcrProduct(
        name: String,
        brand: String?,
        servingSize: String?,
        calories: Double?,
        protein: Double?,
        carbs: Double?,
        fat: Double?,
        satFat: Double?,
        transFat: Double?,
        sugar: Double?,
        fiber: Double?,
        sodium: Double?,
        ingredients: List<String>
    ) {
        viewModelScope.launch {
            val product = ProductEntity(
                id = UUID.randomUUID().toString(),
                name = name.ifBlank { "Nutrition Label Product" },
                brand = brand?.ifBlank { null },
                servingSize = servingSize?.ifBlank { "1 serving" },
                source = "LABEL_OCR",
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
                    rawText = ingredients.joinToString(", "),
                    normalizedIngredients = ingredients,
                    detectedAllergens = OpenFoodFactsClient.detectAllergensFromText(ingredients.joinToString(", "))
                )
            )
            repository.saveProduct(product)
            repository.recordScan(product, "NUTRITION_LABEL", "SUCCESS")
            _selectedProduct.value = product
            _aiQuestionAnswer.value = null
            _pendingOcrData.value = null
            navigateTo(Screen.ProductDetail(product.id))
            autoGenerateAiSummary(product)
            triggerAutoDriveSyncIfReady()
        }
    }

    // Manual Entry
    fun saveManualProduct(
        name: String,
        brand: String?,
        servingSize: String?,
        calories: Double?,
        protein: Double?,
        carbs: Double?,
        fat: Double?,
        sugar: Double?,
        fiber: Double?,
        sodium: Double?,
        ingredientsText: String
    ) {
        viewModelScope.launch {
            val ingredients = if (ingredientsText.isNotBlank()) {
                ingredientsText.split(",", ";").map { it.trim() }.filter { it.isNotEmpty() }
            } else emptyList()

            val product = ProductEntity(
                id = UUID.randomUUID().toString(),
                name = name.ifBlank { "Custom Food Item" },
                brand = brand?.ifBlank { null },
                servingSize = servingSize?.ifBlank { "1 serving" },
                source = "USER_ENTERED",
                nutritionFacts = NutritionFacts(
                    calories = calories,
                    protein = protein,
                    carbohydrates = carbs,
                    fat = fat,
                    sugar = sugar,
                    fiber = fiber,
                    sodium = sodium
                ),
                ingredientData = IngredientData(
                    rawText = ingredientsText,
                    normalizedIngredients = ingredients,
                    detectedAllergens = OpenFoodFactsClient.detectAllergensFromText(ingredientsText)
                )
            )
            repository.saveProduct(product)
            repository.recordScan(product, "MANUAL", "SUCCESS")
            _selectedProduct.value = product
            _aiQuestionAnswer.value = null
            navigateTo(Screen.ProductDetail(product.id))
            autoGenerateAiSummary(product)
            triggerAutoDriveSyncIfReady()
        }
    }

    fun openProduct(product: ProductEntity) {
        _selectedProduct.value = product
        _aiQuestionAnswer.value = null
        navigateTo(Screen.ProductDetail(product.id))
    }

    fun openProductById(productId: String) {
        viewModelScope.launch {
            val product = repository.getProductById(productId)
            if (product != null) {
                _selectedProduct.value = product
                _aiQuestionAnswer.value = null
                navigateTo(Screen.ProductDetail(product.id))
            } else {
                showMessage("Product details not found")
            }
        }
    }

    fun loadProductIfNeeded(productId: String) {
        if (_selectedProduct.value?.id == productId) return
        viewModelScope.launch {
            val product = repository.getProductById(productId)
            if (product != null) {
                _selectedProduct.value = product
                _aiQuestionAnswer.value = null
            }
        }
    }

    fun toggleSaveProduct(productId: String, currentSaved: Boolean) {
        viewModelScope.launch {
            val newSaved = !currentSaved
            repository.setSavedStatus(productId, newSaved)
            _selectedProduct.value = _selectedProduct.value?.let {
                if (it.id == productId) it.copy(isSaved = newSaved) else it
            }
            showMessage(if (newSaved) "Saved to your products" else "Removed from saved")
            triggerAutoDriveSyncIfReady()
        }
    }

    fun deleteScanRecord(scanId: String) {
        viewModelScope.launch {
            repository.deleteScan(scanId)
            showMessage("Scan removed from history")
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearAllScans()
            showMessage("All scan history cleared")
        }
    }

    // AI Explanation
    private fun autoGenerateAiSummary(product: ProductEntity) {
        if (product.aiAnalysis != null) return
        viewModelScope.launch {
            _isExplainingAi.value = true
            val analysis = repository.explainProduct(product)
            if (analysis != null && _selectedProduct.value?.id == product.id) {
                _selectedProduct.value = _selectedProduct.value?.copy(aiAnalysis = analysis)
            }
            _isExplainingAi.value = false
            if (analysis != null) {
                triggerAutoDriveSyncIfReady()
            }
        }
    }

    fun requestAiExplanation(product: ProductEntity) {
        viewModelScope.launch {
            _isExplainingAi.value = true
            val analysis = repository.explainProduct(product)
            if (analysis != null) {
                if (_selectedProduct.value?.id == product.id) {
                    _selectedProduct.value = product.copy(aiAnalysis = analysis)
                }
                triggerAutoDriveSyncIfReady()
            } else {
                showMessage("AI explanation unavailable right now")
            }
            _isExplainingAi.value = false
        }
    }

    fun askAiQuestion(product: ProductEntity, question: String) {
        if (question.isBlank()) return
        viewModelScope.launch {
            _isAskingQuestion.value = true
            val answer = repository.askProductQuestion(product, question.trim())
            _aiQuestionAnswer.value = Pair(question.trim(), answer)
            _isAskingQuestion.value = false
        }
    }

    fun explainIngredient(ingredientName: String, product: ProductEntity) {
        viewModelScope.launch {
            val explanation = repository.explainIngredient(ingredientName, product)
            _ingredientExplanation.value = Pair(ingredientName, explanation)
        }
    }

    fun dismissIngredientExplanation() {
        _ingredientExplanation.value = null
    }

    // Comparison
    fun startComparison(firstProduct: ProductEntity) {
        _compareProductA.value = firstProduct
        _compareProductB.value = null
        _compareAiAnalysis.value = null
        navigateTo(Screen.Compare)
    }

    fun selectSecondProductForComparison(secondProduct: ProductEntity) {
        _compareProductB.value = secondProduct
        val prodA = _compareProductA.value ?: return
        viewModelScope.launch {
            _isComparingAi.value = true
            val aiResult = repository.compareProducts(prodA, secondProduct)
            _compareAiAnalysis.value = aiResult
            _isComparingAi.value = false
        }
    }

    fun setCompareProductA(p: ProductEntity) {
        _compareProductA.value = p
        refreshComparisonIfReady()
    }

    fun setCompareProductB(p: ProductEntity) {
        _compareProductB.value = p
        refreshComparisonIfReady()
    }

    private fun refreshComparisonIfReady() {
        val a = _compareProductA.value
        val b = _compareProductB.value
        if (a != null && b != null) {
            viewModelScope.launch {
                _isComparingAi.value = true
                val aiResult = repository.compareProducts(a, b)
                _compareAiAnalysis.value = aiResult
                _isComparingAi.value = false
            }
        }
    }

    // Backup & Restore
    fun exportBackup(onResult: (String?) -> Unit) {
        viewModelScope.launch {
            try {
                val encrypted = repository.exportEncryptedBackup()
                onResult(encrypted)
                showMessage("Encrypted backup package generated")
            } catch (e: Exception) {
                onResult(null)
                showMessage("Backup generation failed")
            }
        }
    }

    fun restoreBackup(encryptedData: String, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            val success = repository.restoreEncryptedBackup(encryptedData)
            onComplete(success)
            if (success) {
                showMessage("Data successfully restored from backup")
            } else {
                showMessage("Invalid or corrupted backup package")
            }
        }
    }

    // Diet Plans (Manual + AI)
    fun selectDietPlan(planId: String) {
        _selectedDietPlanId.value = planId
    }

    fun createManualDietPlan(
        title: String,
        goal: String,
        targetCalories: Int?,
        onCreated: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val plan = repository.createManualDietPlan(title, goal, targetCalories)
            _selectedDietPlanId.value = plan.id
            showMessage("Created plan \"${plan.title}\"")
            triggerAutoDriveSyncIfReady()
            onCreated(plan.id)
        }
    }

    fun generateAiDietPlan(
        goal: String,
        targetCalories: Int,
        mealCount: Int,
        customNotes: String
    ) {
        viewModelScope.launch {
            _isGeneratingDietPlan.value = true
            try {
                val created = repository.generateAndSaveAiDietPlan(
                    goal = goal,
                    targetCalories = targetCalories,
                    mealCount = mealCount,
                    customNotes = customNotes
                )
                _selectedDietPlanId.value = created.plan.id
                showMessage("AI diet plan saved (${created.items.size} meals)")
                triggerAutoDriveSyncIfReady()
            } catch (e: Exception) {
                showMessage("Could not generate diet plan right now")
            } finally {
                _isGeneratingDietPlan.value = false
            }
        }
    }

    fun saveDietPlanMeal(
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
    ) {
        if (foodName.isBlank()) {
            showMessage("Please enter a food or meal name")
            return
        }
        viewModelScope.launch {
            repository.saveDietPlanItem(
                planId = planId,
                existingItemId = existingItemId,
                mealSlot = mealSlot,
                scheduledTime = scheduledTime,
                timeMinutes = timeMinutes,
                foodName = foodName,
                quantity = quantity,
                desiredSequence = desiredSequence,
                calories = calories,
                protein = protein,
                carbs = carbs,
                fat = fat,
                notes = notes
            )
            showMessage(if (existingItemId == null) "Meal saved to plan" else "Meal updated")
            triggerAutoDriveSyncIfReady()
        }
    }

    fun moveDietPlanItem(planId: String, itemId: String, direction: Int) {
        viewModelScope.launch {
            repository.moveDietPlanItem(planId, itemId, direction)
            triggerAutoDriveSyncIfReady()
        }
    }

    fun sortDietPlanByTime(planId: String) {
        viewModelScope.launch {
            repository.sortDietPlanByTime(planId)
            showMessage("Sequence ordered by time")
            triggerAutoDriveSyncIfReady()
        }
    }

    fun deleteDietPlanItem(planId: String, itemId: String) {
        viewModelScope.launch {
            repository.deleteDietPlanItem(planId, itemId)
            showMessage("Meal removed from sequence")
            triggerAutoDriveSyncIfReady()
        }
    }

    fun toggleMealCompleted(itemId: String, completed: Boolean) {
        viewModelScope.launch {
            repository.toggleDietPlanItemCompleted(itemId, completed)
            triggerAutoDriveSyncIfReady()
        }
    }

    fun resetDietPlanChecklist(planId: String) {
        viewModelScope.launch {
            repository.resetDietPlanChecklist(planId)
            showMessage("Daily meal progress reset")
            triggerAutoDriveSyncIfReady()
        }
    }

    fun deleteDietPlan(planId: String) {
        viewModelScope.launch {
            repository.deleteDietPlan(planId)
            if (_selectedDietPlanId.value == planId) {
                _selectedDietPlanId.value = null
            }
            showMessage("Diet plan deleted")
            triggerAutoDriveSyncIfReady()
        }
    }

    fun resetScanState() {
        _scanState.value = ScanUiState.Idle
    }
}
