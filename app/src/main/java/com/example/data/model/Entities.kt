package com.example.data.model

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "products",
    indices = [
        Index(value = ["barcode"], unique = false),
        Index(value = ["isSaved"])
    ]
)
data class ProductEntity(
    @PrimaryKey val id: String,
    val barcode: String? = null,
    val name: String,
    val brand: String? = null,
    val imageUri: String? = null,
    val servingSize: String? = null,
    val servingSizeGrams: Double? = null,
    val servingsPerPackage: Double? = null,
    val source: String, // "BARCODE_DATABASE", "LABEL_OCR", "MANUAL_ENTRY", "ESTIMATED"
    val sourceTimestamp: Long = System.currentTimeMillis(),
    val isSaved: Boolean = false,
    @Embedded val nutritionFacts: NutritionFacts = NutritionFacts(),
    @Embedded val ingredientData: IngredientData = IngredientData(),
    @Embedded(prefix = "ai_") val aiAnalysis: AIAnalysis? = null
)

@Entity(
    tableName = "scan_records",
    indices = [Index(value = ["timestamp"])]
)
data class ScanRecordEntity(
    @PrimaryKey val id: String,
    val productId: String,
    val productName: String,
    val productBrand: String? = null,
    val calories: Double? = null,
    val protein: Double? = null,
    val carbs: Double? = null,
    val fat: Double? = null,
    val aiSummary: String? = null,
    val scanType: String, // "BARCODE", "NUTRITION_LABEL", "INGREDIENTS", "GALLERY", "MANUAL"
    val timestamp: Long = System.currentTimeMillis(),
    val imageUri: String? = null,
    val extractionStatus: String = "SUCCESS" // "SUCCESS", "PARTIAL", "FAILED"
)

@Entity(tableName = "user_preferences")
data class UserPreferencesEntity(
    @PrimaryKey val id: Int = 1,
    val goal: String = "General Awareness", // "Higher Protein", "Lower Sugar", "Lower Sodium", "Weight Management", "General Awareness"
    val dietaryPreferences: List<String> = emptyList(), // "Vegetarian", "Vegan", "Halal", "Gluten-Free"
    val allergies: List<String> = emptyList(), // "Milk", "Eggs", "Wheat", "Soy", "Peanuts", etc.
    val highlightedNutrients: List<String> = listOf("Protein", "Sugar", "Calories"),
    val isAppLockEnabled: Boolean = false,
    val appLockPin: String? = null,
    val lastBackupTime: Long = 0L,
    val autoDriveBackup: Boolean = true,
    val lastDriveBackupTime: Long = 0L,
    val driveAccountEmail: String? = null,
    val driveBackupFileId: String? = null
)

@Entity(tableName = "app_user")
data class UserEntity(
    @PrimaryKey val id: String,
    val email: String,
    val displayName: String,
    val photoUrl: String? = null,
    val isSignedIn: Boolean = true
)

@Entity(tableName = "diet_plans")
data class DietPlanEntity(
    @PrimaryKey val id: String,
    val title: String,
    val goal: String,
    val targetCalories: Int? = null,
    val isAiGenerated: Boolean = false,
    val aiNotes: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "diet_plan_items",
    foreignKeys = [
        androidx.room.ForeignKey(
            entity = DietPlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["planId"],
            onDelete = androidx.room.ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["planId", "sequenceOrder"])]
)
data class DietPlanItemEntity(
    @PrimaryKey val id: String,
    val planId: String,
    val sequenceOrder: Int,
    val mealSlot: String, // "Breakfast", "Morning Snack", "Lunch", "Afternoon Snack", "Dinner", "Evening"
    val scheduledTime: String, // e.g., "08:00 AM"
    val timeMinutes: Int, // Minutes from midnight (0..1439) for chronological sorting
    val foodName: String,
    val quantity: String, // e.g., "1 bowl (250g)"
    val calories: Double? = null,
    val protein: Double? = null,
    val carbs: Double? = null,
    val fat: Double? = null,
    val notes: String? = null,
    val isCompleted: Boolean = false
)

data class DietPlanWithItems(
    @Embedded val plan: DietPlanEntity,
    @androidx.room.Relation(
        parentColumn = "id",
        entityColumn = "planId"
    )
    val items: List<DietPlanItemEntity>
)
