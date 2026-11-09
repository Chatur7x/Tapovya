package com.tapovya.app.core.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Local-first schema. IDs are client-generated UUIDs (natural idempotency for sync). */

@Entity(tableName = "sessions", indices = [Index("startedAt")])
data class SessionEntity(
    @PrimaryKey val id: String,
    val templateId: String? = null,
    val mode: String,
    val title: String,
    val startedAt: Long,
    val endedAt: Long? = null,
    val status: String = "active",
    val notes: String? = null,
    val totalVolumeKg: Double = 0.0,
    val durationMin: Double = 0.0,
    val energyKcalLow: Double? = null,
    val energyKcalHigh: Double? = null,
    val avgRpe: Double? = null,
    @ColumnInfo(defaultValue = "0") val syncedAt: Long = 0, // 0 = pending push
)

@Entity(tableName = "set_logs", indices = [Index("sessionId"), Index("exerciseId")])
data class SetLogEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val exerciseId: String,
    val setIndex: Int,
    val reps: Int,
    val loadKg: Double,
    val rpe: Double? = null,
    val restSec: Int = 90,
    val completedAt: Long? = null,
    val source: String = "manual",
    @ColumnInfo(defaultValue = "0") val syncedAt: Long = 0,
)

@Entity(tableName = "movement_observations", indices = [Index("sessionId")])
data class MovementObservationEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val exerciseId: String,
    val repCount: Int,
    val confidence: Double,
    val method: String = "pose_angle",
    val durationSec: Double? = null,
    val notes: String? = null,
    @ColumnInfo(defaultValue = "0") val syncedAt: Long = 0,
)

@Entity(tableName = "meals", indices = [Index("loggedAt")])
data class MealEntity(
    @PrimaryKey val id: String,
    val loggedAt: Long,
    val mealType: String,
    val status: String = "draft", // draft | confirmed — vision data stays draft until user confirms
    val source: String = "manual",
    val photoUri: String? = null, // local device file
    val notes: String? = null,
    val deleted: Boolean = false,
    @ColumnInfo(defaultValue = "0") val syncedAt: Long = 0,
)

@Entity(tableName = "meal_items", indices = [Index("mealId")])
data class MealItemEntity(
    @PrimaryKey val id: String,
    val mealId: String,
    val foodName: String,
    val foodId: String? = null,
    val portionG: Double,
    val kcal: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val confidence: Double? = null,
    val source: String = "user_confirmed",
    @ColumnInfo(defaultValue = "0") val syncedAt: Long = 0,
)

@Entity(tableName = "product_scans", indices = [Index("scannedAt")])
data class ProductScanEntity(
    @PrimaryKey val id: String,
    val scannedAt: Long,
    val barcode: String? = null,
    val productName: String? = null,
    val brand: String? = null,
    val source: String = "user_entry",
    val status: String = "analyzed",
    val resultJson: String? = null,
    val inputText: String? = null,
    val note: String? = null,
    val deleted: Boolean = false,
    @ColumnInfo(defaultValue = "0") val syncedAt: Long = 0,
)

@Entity(tableName = "skinhair_entries", indices = [Index("capturedAt"), Index("journalType")])
data class SkinHairEntryEntity(
    @PrimaryKey val id: String,
    val journalType: String, // skin | hair
    val capturedAt: Long,
    val zone: String = "face",
    val photoUri: String? = null, // local device file
    val lightingNote: String? = null,
    val angleNote: String? = null,
    val notes: String? = null,
    val routineStepsJson: String = "[]",
    val concernTagsJson: String = "[]",
    val deleted: Boolean = false,
    @ColumnInfo(defaultValue = "0") val syncedAt: Long = 0,
)

@Entity(tableName = "coach_messages", indices = [Index("createdAt")])
data class CoachMessageEntity(
    @PrimaryKey val id: String,
    val role: String,
    val text: String,
    val groundingJson: String = "[]",
    val actionsJson: String = "[]",
    val createdAt: Long,
)
