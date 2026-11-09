package com.tapovya.app.core.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        SessionEntity::class, SetLogEntity::class, MovementObservationEntity::class,
        MealEntity::class, MealItemEntity::class, ProductScanEntity::class,
        SkinHairEntryEntity::class, CoachMessageEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class TapovyaDatabase : RoomDatabase() {
    abstract fun trainingDao(): TrainingDao
    abstract fun mealDao(): MealDao
    abstract fun productDao(): ProductDao
    abstract fun skinHairDao(): SkinHairDao
    abstract fun coachDao(): CoachDao
    abstract fun wipeDao(): WipeDao

    companion object {
        @Volatile
        private var instance: TapovyaDatabase? = null

        fun get(context: Context): TapovyaDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TapovyaDatabase::class.java,
                    "tapovya.db",
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
    }
}
