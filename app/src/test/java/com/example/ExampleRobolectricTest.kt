package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.model.ScanRecordEntity
import com.example.data.repository.NutritionRepository
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("AI Nutrition Scanner", appName)
  }

  @Test
  fun `room stores scan history with product name timestamp macros and ai summary`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()

    try {
      val scanDao = db.scanRecordDao()
      val record = ScanRecordEntity(
        id = "scan-1",
        productId = "prod-1",
        productName = "Greek Yogurt",
        productBrand = "Chobani",
        calories = 140.0,
        protein = 14.0,
        carbs = 12.0,
        fat = 4.0,
        aiSummary = "High protein snack with moderate carbohydrates and low fat.",
        scanType = "BARCODE",
        timestamp = 1700000000000L
      )
      scanDao.insertScan(record)

      val latest = scanDao.getLatestScan().firstOrNull()
      assertNotNull(latest)
      assertEquals("Greek Yogurt", latest?.productName)
      assertEquals(1700000000000L, latest?.timestamp)
      assertEquals(14.0, latest?.protein)
      assertEquals(12.0, latest?.carbs)
      assertEquals(4.0, latest?.fat)
      assertEquals("High protein snack with moderate carbohydrates and low fat.", latest?.aiSummary)

      scanDao.updateAiSummaryForProduct("prod-1", "Updated AI nutritional summary.")
      val updatedLatest = scanDao.getLatestScan().firstOrNull()
      assertEquals("Updated AI nutritional summary.", updatedLatest?.aiSummary)
    } finally {
      db.close()
    }
  }

  @Test
  fun `room saves manual and ai diet plans with time quantity and sequence`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
      .allowMainThreadQueries()
      .build()

    try {
      val repo = NutritionRepository(db)

      // 1. Manual diet plan + items with time, quantity, and sequence
      val manualPlan = repo.createManualDietPlan("Weekday High Protein", "Higher Protein", 2100)
      repo.saveDietPlanItem(
        planId = manualPlan.id,
        existingItemId = null,
        mealSlot = "Dinner",
        scheduledTime = "07:30 PM",
        timeMinutes = 19 * 60 + 30,
        foodName = "Grilled Salmon Bowl",
        quantity = "180g salmon + 1 cup quinoa",
        desiredSequence = 1,
        calories = 580.0,
        protein = 42.0,
        carbs = 45.0,
        fat = 22.0,
        notes = null
      )
      repo.saveDietPlanItem(
        planId = manualPlan.id,
        existingItemId = null,
        mealSlot = "Breakfast",
        scheduledTime = "08:00 AM",
        timeMinutes = 8 * 60,
        foodName = "Oatmeal & Whey Shake",
        quantity = "1 bowl + 1 scoop",
        desiredSequence = 2,
        calories = 420.0,
        protein = 32.0,
        carbs = 48.0,
        fat = 9.0,
        notes = null
      )

      // Sort chronologically by time so 08:00 AM becomes #1
      repo.sortDietPlanByTime(manualPlan.id)
      val sortedItems = db.dietPlanDao().getItemsOrderedForPlan(manualPlan.id)
      assertEquals(2, sortedItems.size)
      assertEquals(1, sortedItems[0].sequenceOrder)
      assertEquals("08:00 AM", sortedItems[0].scheduledTime)
      assertEquals("1 bowl + 1 scoop", sortedItems[0].quantity)
      assertEquals(2, sortedItems[1].sequenceOrder)
      assertEquals("07:30 PM", sortedItems[1].scheduledTime)

      // 2. Move item #2 up -> becomes #1
      repo.moveDietPlanItem(manualPlan.id, sortedItems[1].id, -1)
      val reorderedItems = db.dietPlanDao().getItemsOrderedForPlan(manualPlan.id)
      assertEquals("Grilled Salmon Bowl", reorderedItems[0].foodName)
      assertEquals(1, reorderedItems[0].sequenceOrder)

      // 3. AI generated diet plan persisted to Room
      val aiPlan = repo.generateAndSaveAiDietPlan(
        goal = "Higher Protein",
        targetCalories = 2000,
        mealCount = 4,
        customNotes = "High fiber meals"
      )
      assertTrue(aiPlan.plan.isAiGenerated)
      assertEquals(4, aiPlan.items.size)
      assertEquals(listOf(1, 2, 3, 4), aiPlan.items.map { it.sequenceOrder })

      // 4. Encrypted backup export & full restore into fresh in-memory Room DB
      val encryptedBackup = repo.exportEncryptedBackup()
      val restoreDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
        .allowMainThreadQueries()
        .build()
      try {
        val restoreRepo = NutritionRepository(restoreDb)
        val restored = restoreRepo.restoreEncryptedBackup(encryptedBackup)
        assertTrue(restored)

        val restoredPlans = restoreDb.dietPlanDao().getAllPlansWithItems().firstOrNull() ?: emptyList()
        assertEquals(2, restoredPlans.size)
        val restoredManual = restoredPlans.firstOrNull { it.plan.id == manualPlan.id }
        assertNotNull(restoredManual)
        assertEquals(2, restoredManual?.items?.size)
      } finally {
        restoreDb.close()
      }
    } finally {
      db.close()
    }
  }
}
