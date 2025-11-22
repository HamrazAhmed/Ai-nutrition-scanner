package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.model.DietPlanEntity
import com.example.data.model.DietPlanItemEntity
import com.example.data.model.DietPlanWithItems
import com.example.data.model.ProductEntity
import com.example.data.model.ScanRecordEntity
import com.example.data.model.UserEntity
import com.example.data.model.UserPreferencesEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {
    @Query("SELECT * FROM products ORDER BY sourceTimestamp DESC")
    fun getAllProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE id = :id LIMIT 1")
    suspend fun getProductById(id: String): ProductEntity?

    @Query("SELECT * FROM products WHERE barcode = :barcode LIMIT 1")
    suspend fun getProductByBarcode(barcode: String): ProductEntity?

    @Query("SELECT * FROM products WHERE isSaved = 1 ORDER BY sourceTimestamp DESC")
    fun getSavedProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE name LIKE '%' || :query || '%' OR brand LIKE '%' || :query || '%'")
    fun searchProducts(query: String): Flow<List<ProductEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduct(product: ProductEntity)

    @Update
    suspend fun updateProduct(product: ProductEntity)

    @Query("UPDATE products SET isSaved = :isSaved WHERE id = :id")
    suspend fun setSavedStatus(id: String, isSaved: Boolean)

    @Query("DELETE FROM products WHERE id = :id")
    suspend fun deleteProduct(id: String)
}

@Dao
interface ScanRecordDao {
    @Query("SELECT * FROM scan_records ORDER BY timestamp DESC")
    fun getAllScans(): Flow<List<ScanRecordEntity>>

    @Query("SELECT * FROM scan_records ORDER BY timestamp DESC LIMIT 1")
    fun getLatestScan(): Flow<ScanRecordEntity?>

    @Query("SELECT * FROM scan_records ORDER BY timestamp DESC LIMIT :limit")
    fun getRecentScans(limit: Int = 10): Flow<List<ScanRecordEntity>>

    @Query("SELECT COUNT(*) FROM scan_records WHERE timestamp >= :sinceTimestamp")
    fun getScanCountSince(sinceTimestamp: Long): Flow<Int>

    @Query("SELECT * FROM scan_records WHERE productName LIKE '%' || :query || '%' OR productBrand LIKE '%' || :query || '%' OR aiSummary LIKE '%' || :query || '%'")
    fun searchScans(query: String): Flow<List<ScanRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScan(scan: ScanRecordEntity)

    @Query("UPDATE scan_records SET aiSummary = :aiSummary WHERE productId = :productId")
    suspend fun updateAiSummaryForProduct(productId: String, aiSummary: String)

    @Query("DELETE FROM scan_records WHERE id = :id")
    suspend fun deleteScan(id: String)

    @Query("DELETE FROM scan_records")
    suspend fun clearAllScans()
}

@Dao
interface UserPreferencesDao {
    @Query("SELECT * FROM user_preferences WHERE id = 1 LIMIT 1")
    fun getPreferences(): Flow<UserPreferencesEntity?>

    @Query("SELECT * FROM user_preferences WHERE id = 1 LIMIT 1")
    suspend fun getPreferencesSync(): UserPreferencesEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(preferences: UserPreferencesEntity)
}

@Dao
interface UserDao {
    @Query("SELECT * FROM app_user LIMIT 1")
    fun getCurrentUser(): Flow<UserEntity?>

    @Query("SELECT * FROM app_user LIMIT 1")
    suspend fun getCurrentUserSync(): UserEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: UserEntity)

    @Query("DELETE FROM app_user")
    suspend fun clearUser()
}

@Dao
interface DietPlanDao {
    @Transaction
    @Query("SELECT * FROM diet_plans ORDER BY updatedAt DESC")
    fun getAllPlansWithItems(): Flow<List<DietPlanWithItems>>

    @Transaction
    @Query("SELECT * FROM diet_plans WHERE id = :planId LIMIT 1")
    suspend fun getPlanWithItemsById(planId: String): DietPlanWithItems?

    @Query("SELECT * FROM diet_plan_items WHERE planId = :planId ORDER BY sequenceOrder ASC")
    suspend fun getItemsOrderedForPlan(planId: String): List<DietPlanItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlan(plan: DietPlanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<DietPlanItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: DietPlanItemEntity)

    @Update
    suspend fun updateItem(item: DietPlanItemEntity)

    @Update
    suspend fun updateItems(items: List<DietPlanItemEntity>)

    @Query("DELETE FROM diet_plan_items WHERE id = :itemId")
    suspend fun deleteItemById(itemId: String)

    @Query("DELETE FROM diet_plan_items WHERE planId = :planId")
    suspend fun deleteItemsForPlan(planId: String)

    @Query("DELETE FROM diet_plans WHERE id = :planId")
    suspend fun deletePlan(planId: String)

    @Query("UPDATE diet_plans SET updatedAt = :updatedAt WHERE id = :planId")
    suspend fun touchPlan(planId: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE diet_plan_items SET isCompleted = :isCompleted WHERE id = :itemId")
    suspend fun setItemCompleted(itemId: String, isCompleted: Boolean)

    @Query("UPDATE diet_plan_items SET isCompleted = 0 WHERE planId = :planId")
    suspend fun resetDailyChecks(planId: String)
}
