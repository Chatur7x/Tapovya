package com.tapovya.app.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TrainingDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(s: SessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSets(sets: List<SetLogEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertObservation(o: MovementObservationEntity)

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun sessionById(id: String): SessionEntity?

    @Query("SELECT id FROM set_logs WHERE id = :id")
    suspend fun setId(id: String): String?

    @Query("SELECT id FROM movement_observations WHERE id = :id")
    suspend fun observationId(id: String): String?

    @Query("SELECT * FROM sessions ORDER BY startedAt DESC LIMIT :limit")
    fun sessionsFlow(limit: Int = 100): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions WHERE startedAt >= :sinceEpochMs AND status = 'completed' ORDER BY startedAt DESC")
    suspend fun completedSince(sinceEpochMs: Long): List<SessionEntity>

    @Query("SELECT * FROM sessions WHERE startedAt >= :sinceEpochMs ORDER BY startedAt DESC")
    suspend fun sessionsSince(sinceEpochMs: Long): List<SessionEntity>

    @Query("SELECT * FROM sessions WHERE syncedAt = 0")
    suspend fun pendingSessions(): List<SessionEntity>

    @Query("UPDATE sessions SET syncedAt = :at WHERE id IN (:ids)")
    suspend fun markSessionsSynced(ids: List<String>, at: Long)

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun deleteSession(id: String)

    @Query("SELECT * FROM set_logs WHERE sessionId = :sessionId ORDER BY setIndex")
    suspend fun setsForSession(sessionId: String): List<SetLogEntity>

    @Query("SELECT * FROM set_logs WHERE syncedAt = 0")
    suspend fun pendingSets(): List<SetLogEntity>

    @Query("UPDATE set_logs SET syncedAt = :at WHERE id IN (:ids)")
    suspend fun markSetsSynced(ids: List<String>, at: Long)

    @Query("DELETE FROM set_logs WHERE sessionId = :sessionId")
    suspend fun deleteSetsFor(sessionId: String)

    @Query("SELECT * FROM movement_observations WHERE syncedAt = 0")
    suspend fun pendingObservations(): List<MovementObservationEntity>

    @Query("UPDATE movement_observations SET syncedAt = :at WHERE id IN (:ids)")
    suspend fun markObservationsSynced(ids: List<String>, at: Long)
}

@Dao
interface MealDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeal(m: MealEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItems(items: List<MealItemEntity>)

    @Query("SELECT * FROM meals WHERE deleted = 0 ORDER BY loggedAt DESC")
    fun mealsFlow(): Flow<List<MealEntity>>

    @Query("SELECT * FROM meals WHERE loggedAt BETWEEN :from AND :to AND deleted = 0")
    suspend fun mealsBetween(from: Long, to: Long): List<MealEntity>

    @Query("SELECT * FROM meals WHERE id = :id")
    suspend fun mealById(id: String): MealEntity?

    @Query("SELECT * FROM meal_items WHERE mealId = :id")
    suspend fun itemsFor(id: String): List<MealItemEntity>

    @Query("SELECT * FROM meal_items WHERE mealId IN (:ids)")
    suspend fun itemsForMeals(ids: List<String>): List<MealItemEntity>

    @Query("SELECT id FROM meal_items WHERE id = :id")
    suspend fun itemId(id: String): String?

    @Query("SELECT * FROM meals WHERE syncedAt = 0")
    suspend fun pendingMeals(): List<MealEntity>

    @Query("SELECT meal_items.* FROM meal_items JOIN meals ON meals.id = meal_items.mealId WHERE meal_items.syncedAt = 0 AND meals.deleted = 0")
    suspend fun pendingItems(): List<MealItemEntity>

    @Query("UPDATE meals SET syncedAt = :at WHERE id IN (:ids)")
    suspend fun markMealsSynced(ids: List<String>, at: Long)

    @Query("UPDATE meal_items SET syncedAt = :at WHERE id IN (:ids)")
    suspend fun markItemsSynced(ids: List<String>, at: Long)

    @Query("UPDATE meals SET deleted = 1, syncedAt = 0 WHERE id = :id")
    suspend fun softDeleteMeal(id: String)

    @Query("DELETE FROM meal_items WHERE id = :id")
    suspend fun deleteItem(id: String)

    @Query("DELETE FROM sessions")
    suspend fun clearSessions()

    @Query("DELETE FROM set_logs")
    suspend fun clearSets()

    @Query("DELETE FROM movement_observations")
    suspend fun clearObservations()
}

@Dao
interface ProductDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScan(s: ProductScanEntity)

    @Query("SELECT id FROM product_scans WHERE id = :id")
    suspend fun scanId(id: String): String?

    @Query("SELECT * FROM product_scans WHERE deleted = 0 ORDER BY scannedAt DESC")
    fun scansFlow(): Flow<List<ProductScanEntity>>

    @Query("SELECT * FROM product_scans WHERE syncedAt = 0")
    suspend fun pendingScans(): List<ProductScanEntity>

    @Query("UPDATE product_scans SET syncedAt = :at WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<String>, at: Long)

    @Query("UPDATE product_scans SET deleted = 1, syncedAt = 0 WHERE id = :id")
    suspend fun softDelete(id: String)
}

@Dao
interface SkinHairDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntry(e: SkinHairEntryEntity)

    @Query("SELECT * FROM skinhair_entries WHERE deleted = 0 ORDER BY capturedAt DESC")
    fun entriesFlow(): Flow<List<SkinHairEntryEntity>>

    @Query("SELECT * FROM skinhair_entries WHERE deleted = 0 AND journalType = :type ORDER BY capturedAt DESC")
    fun entriesForTypeFlow(type: String): Flow<List<SkinHairEntryEntity>>

    @Query("SELECT * FROM skinhair_entries WHERE deleted = 0 ORDER BY capturedAt ASC")
    suspend fun allEntries(): List<SkinHairEntryEntity>

    @Query("SELECT * FROM skinhair_entries WHERE id = :id")
    suspend fun entryById(id: String): SkinHairEntryEntity?

    @Query("SELECT * FROM skinhair_entries WHERE syncedAt = 0")
    suspend fun pendingEntries(): List<SkinHairEntryEntity>

    @Query("UPDATE skinhair_entries SET syncedAt = :at WHERE id IN (:ids)")
    suspend fun markSynced(ids: List<String>, at: Long)

    @Query("UPDATE skinhair_entries SET deleted = 1, syncedAt = 0 WHERE id = :id")
    suspend fun softDelete(id: String)

    @Query("DELETE FROM skinhair_entries WHERE id = :id")
    suspend fun hardDelete(id: String)
}

@Dao
interface CoachDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(m: CoachMessageEntity)

    @Query("SELECT * FROM coach_messages ORDER BY createdAt ASC")
    fun messagesFlow(): Flow<List<CoachMessageEntity>>

    @Query("DELETE FROM coach_messages")
    suspend fun clear()
}

@Dao
interface WipeDao {
    @Query("DELETE FROM sessions") suspend fun sessions()
    @Query("DELETE FROM set_logs") suspend fun sets()
    @Query("DELETE FROM movement_observations") suspend fun observations()
    @Query("DELETE FROM meals") suspend fun meals()
    @Query("DELETE FROM meal_items") suspend fun mealItems()
    @Query("DELETE FROM product_scans") suspend fun scans()
    @Query("DELETE FROM skinhair_entries") suspend fun skinhair()
    @Query("DELETE FROM coach_messages") suspend fun coach()
}
