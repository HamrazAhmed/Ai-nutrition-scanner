package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.data.model.DietPlanEntity
import com.example.data.model.DietPlanItemEntity
import com.example.data.model.ProductEntity
import com.example.data.model.ScanRecordEntity
import com.example.data.model.UserEntity
import com.example.data.model.UserPreferencesEntity

@Database(
    entities = [
        ProductEntity::class,
        ScanRecordEntity::class,
        UserPreferencesEntity::class,
        UserEntity::class,
        DietPlanEntity::class,
        DietPlanItemEntity::class
    ],
    version = 4,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun scanRecordDao(): ScanRecordDao
    abstract fun userPreferencesDao(): UserPreferencesDao
    abstract fun userDao(): UserDao
    abstract fun dietPlanDao(): DietPlanDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "ai_nutrition_scanner.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
