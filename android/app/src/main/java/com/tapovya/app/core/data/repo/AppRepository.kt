package com.tapovya.app.core.data.repo

import android.content.Context
import androidx.room.withTransaction
import com.tapovya.app.core.data.Catalog
import com.tapovya.app.core.data.db.CoachMessageEntity
import com.tapovya.app.core.data.db.MealEntity
import com.tapovya.app.core.data.db.MealItemEntity
import com.tapovya.app.core.data.db.MovementObservationEntity
import com.tapovya.app.core.data.db.ProductScanEntity
import com.tapovya.app.core.data.db.SessionEntity
import com.tapovya.app.core.data.db.SetLogEntity
import com.tapovya.app.core.data.db.SkinHairEntryEntity
import com.tapovya.app.core.data.db.TapovyaDatabase
import com.tapovya.app.core.data.prefs.SettingsStore
import com.tapovya.app.core.model.CoachAction
import com.tapovya.app.core.model.CoachMessage
import com.tapovya.app.core.model.GroundedStatement
import com.tapovya.app.core.model.Meal
import com.tapovya.app.core.model.MealItem
import com.tapovya.app.core.model.MovementObservation
import com.tapovya.app.core.model.ProductAnalysisResult
import com.tapovya.app.core.model.ProductScan
import com.tapovya.app.core.model.SetLog
import com.tapovya.app.core.model.SkinHairEntry
import com.tapovya.app.core.model.TrainingSession
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID

/**
 * Local-first repository. Every write lands in Room immediately (offline-first);
 * sync is a separate background concern (core/data/sync).
 */
class AppRepository(
    private val context: Context,
    private val db: TapovyaDatabase,
    private val settings: SettingsStore,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    fun newId(): String = UUID.randomUUID().toString()
    suspend fun profileWeightKg(): Double? = settings.snapshotProfile().weightKg

    // ------------------------------------------------------------ training

    fun sessionsFlow(): Flow<List<TrainingSession>> =
        db.trainingDao().sessionsFlow().map { rows -> rows.map { it.toDomain() } }

    suspend fun sessionById(id: String): TrainingSession? = db.trainingDao().sessionById(id)?.toDomain()

    suspend fun upsertSession(s: TrainingSession) =
        db.trainingDao().upsertSession(s.toEntity())

    suspend fun setsFor(sessionId: String): List<SetLog> =
        db.trainingDao().setsForSession(sessionId).map { it.toDomain() }

    suspend fun upsertSets(sets: List<SetLog>) =
        db.trainingDao().upsertSets(sets.map { it.toEntity() })

    suspend fun upsertObservation(o: MovementObservation) =
        db.trainingDao().upsertObservation(
            MovementObservationEntity(o.id, o.sessionId, o.exerciseId, o.repCount, o.confidence, o.method, o.durationSec, o.notes, 0),
        )

    suspend fun sessionsSince(epochMs: Long): List<TrainingSession> =
        db.trainingDao().sessionsSince(epochMs).map { it.toDomain() }

    suspend fun completedSince(epochMs: Long): List<TrainingSession> =
        db.trainingDao().completedSince(epochMs).map { it.toDomain() }

    suspend fun lastSetsFor(exerciseId: String): List<SetLog> {
        val sessions = db.trainingDao().completedSince(0)
        val byDate = sessions.sortedByDescending { it.startedAt }
        for (s in byDate) {
            val sets = db.trainingDao().setsForSession(s.id).filter { it.exerciseId == exerciseId }
            if (sets.isNotEmpty()) return sets.map { it.toDomain() }
        }
        return emptyList()
    }

    // ------------------------------------------------------------ meals

    fun mealsFlow(): Flow<List<Meal>> = db.mealDao().mealsFlow().map { rows ->
        if (rows.isEmpty()) emptyList() else {
            val itemsByMeal = rows.map { it.id }.chunked(500)
                .flatMap { db.mealDao().itemsForMeals(it) }.groupBy { it.mealId }
            rows.map { row -> row.toDomain(itemsByMeal[row.id].orEmpty().map { it.toDomain() }) }
        }
    }

    private suspend fun itemsFor(mealId: String): List<MealItem> =
        db.mealDao().itemsFor(mealId).map { it.toDomain() }

    suspend fun mealById(id: String): Meal? {
        val row = db.mealDao().mealById(id) ?: return null
        return row.toDomain(itemsFor(id))
    }

    suspend fun upsertMeal(m: Meal) = db.withTransaction {
        db.mealDao().upsertMeal(
            MealEntity(m.id, m.loggedAtEpochMs, m.mealType, m.status, m.source, m.photoUri, m.notes, false, 0),
        )
        if (m.items.isNotEmpty()) {
            db.mealDao().upsertItems(m.items.map { it.toEntity() })
        }
    }

    suspend fun upsertItems(items: List<MealItem>) =
        db.mealDao().upsertItems(items.map { it.toEntity() })

    suspend fun deleteMeal(id: String) {
        val photo = db.mealDao().mealById(id)?.photoUri
        db.mealDao().softDeleteMeal(id)
        photo?.let(::deleteLocalPhoto)
    }

    suspend fun replaceMeal(oldId: String, corrected: Meal) = db.withTransaction {
        require(corrected.id != oldId && corrected.items.isNotEmpty())
        db.mealDao().softDeleteMeal(oldId)
        db.mealDao().upsertMeal(
            MealEntity(corrected.id, corrected.loggedAtEpochMs, corrected.mealType,
                "confirmed", corrected.source, corrected.photoUri, corrected.notes, false, 0),
        )
        db.mealDao().upsertItems(corrected.items.map { it.toEntity() })
    }

    suspend fun mealsOn(date: LocalDate): List<Meal> {
        val zone = ZoneId.systemDefault()
        val from = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val to = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return db.mealDao().mealsBetween(from, to).map { it.toDomain(itemsFor(it.id)) }
    }

    // ------------------------------------------------------------ products

    fun scansFlow(): Flow<List<ProductScan>> = db.productDao().scansFlow().map { rows ->
        rows.map { it.toDomain(json) }
    }

    suspend fun upsertScan(s: ProductScan) = db.productDao().upsertScan(
        ProductScanEntity(
            s.id, s.scannedAtEpochMs, s.barcode, s.productName, s.brand, s.source, s.status,
            s.result?.let { json.encodeToString(ProductAnalysisResult.serializer(), it) },
            s.inputText, s.note, false, 0,
        ),
    )

    suspend fun deleteScan(id: String) = db.productDao().softDelete(id)

    // ------------------------------------------------------------ skin & hair

    fun skinHairEntriesFlow(): Flow<List<SkinHairEntry>> =
        db.skinHairDao().entriesFlow().map { rows -> rows.map { it.toDomain(json) } }

    fun entriesForTypeFlow(type: String): Flow<List<SkinHairEntry>> =
        db.skinHairDao().entriesForTypeFlow(type).map { rows -> rows.map { it.toDomain(json) } }

    suspend fun upsertEntry(e: SkinHairEntry) = db.skinHairDao().upsertEntry(
        SkinHairEntryEntity(
            e.id, e.journalType, e.capturedAtEpochMs, e.zone, e.photoUri, e.lightingNote, e.angleNote,
            e.notes, json.encodeToString(ListSerializer(String.serializer()), e.routineSteps),
            json.encodeToString(ListSerializer(String.serializer()), e.concernTags), false, 0,
        ),
    )

    suspend fun deleteEntry(id: String) {
        val row = db.skinHairDao().entryById(id)
        // Photos are device-local: deleting an entry deletes its local photo file too.
        db.skinHairDao().softDelete(id)
        row?.photoUri?.let(::deleteLocalPhoto)
    }

    suspend fun allSkinHairEntries(): List<SkinHairEntry> =
        db.skinHairDao().allEntries().map { it.toDomain(json) }

    // ------------------------------------------------------------ coach

    fun coachMessagesFlow(): Flow<List<CoachMessage>> =
        db.coachDao().messagesFlow().map { rows -> rows.map { it.toDomain(json) } }

    suspend fun addCoachMessage(m: CoachMessage) = db.coachDao().upsertMessage(
        CoachMessageEntity(
            m.id, m.role, m.text,
            json.encodeToString(ListSerializer(GroundedStatement.serializer()), m.grounding),
            json.encodeToString(ListSerializer(CoachAction.serializer()), m.actions),
            m.createdAtEpochMs,
        ),
    )

    // ------------------------------------------------------------ photos (device-local)

    fun newPhotoFile(purpose: String): File {
        val dir = File(context.filesDir, "photos/$purpose").apply { mkdirs() }
        return File(dir, "${UUID.randomUUID()}.jpg")
    }

    private fun deleteLocalPhoto(uri: String) {
        val photosRoot = File(context.filesDir, "photos").canonicalFile
        val photo = File(uri.removePrefix("file://")).canonicalFile
        if (photo.path.startsWith(photosRoot.path + File.separator)) photo.delete()
    }

    // ------------------------------------------------------------ export / wipe

    suspend fun exportAll(): String {
        val profile = settings.snapshotProfile()
        val prefs = settings.snapshotPrefs()
        val allSessions = mutableListOf<Map<String, Any?>>()
        db.trainingDao().sessionsSince(0).forEach { s ->
            allSessions += mapOf(
                "id" to s.id, "title" to s.title, "mode" to s.mode, "startedAt" to s.startedAt,
                "endedAt" to s.endedAt, "status" to s.status, "notes" to s.notes,
                "totalVolumeKg" to s.totalVolumeKg, "durationMin" to s.durationMin,
                "energyKcalLow" to s.energyKcalLow, "energyKcalHigh" to s.energyKcalHigh, "avgRpe" to s.avgRpe,
                "sets" to db.trainingDao().setsForSession(s.id).map {
                    mapOf("exerciseId" to it.exerciseId, "setIndex" to it.setIndex, "reps" to it.reps,
                          "loadKg" to it.loadKg, "rpe" to it.rpe, "source" to it.source)
                },
            )
        }
        val meals = mutableListOf<Map<String, Any?>>()
        db.mealDao().mealsBetween(0, Long.MAX_VALUE).forEach { m ->
            meals += mapOf(
                "id" to m.id, "loggedAt" to m.loggedAt, "mealType" to m.mealType, "status" to m.status,
                "source" to m.source, "notes" to m.notes,
                "items" to db.mealDao().itemsFor(m.id).map {
                    mapOf("foodName" to it.foodName, "portionG" to it.portionG, "kcal" to it.kcal,
                          "proteinG" to it.proteinG, "carbsG" to it.carbsG, "fatG" to it.fatG,
                          "confidence" to it.confidence, "source" to it.source)
                },
            )
        }
        val scans = db.productDao().scansFlow().first().map {
            mapOf("id" to it.id, "scannedAt" to it.scannedAt, "barcode" to it.barcode,
                  "productName" to it.productName, "status" to it.status)
        }
        val skin = db.skinHairDao().allEntries().map {
            mapOf("id" to it.id, "journalType" to it.journalType, "capturedAt" to it.capturedAt,
                  "zone" to it.zone, "notes" to it.notes)
        }
        val export = mapOf(
            "export_version" to 1,
            "generated_at" to LocalDateTime.now().toString(),
            "note" to "Photo binaries are not embedded; only local file references.",
            "profile" to mapOf("displayName" to profile.displayName, "experienceLevel" to profile.experienceLevel,
                               "units" to profile.units, "weightKg" to profile.weightKg, "heightCm" to profile.heightCm),
            "preferences" to mapOf("goals" to prefs.goals, "dietaryPrefs" to prefs.dietaryPrefs,
                                   "allergies" to prefs.allergies, "equipment" to prefs.equipment, "region" to prefs.region),
            "sessions" to allSessions,
            "meals" to meals,
            "product_scans" to scans,
            "skinhair_entries" to skin,
        )
        val dir = File(context.filesDir, "exports").apply { mkdirs() }
        val file = File(dir, "tapovya-export-${System.currentTimeMillis()}.json")
        file.writeText(json.encodeToString(kotlinx.serialization.json.JsonObject.serializer(),
            buildJsonObject(export)))
        return file.absolutePath
    }

    private fun buildJsonObject(value: Map<String, Any?>): kotlinx.serialization.json.JsonObject {
        val obj = kotlinx.serialization.json.JsonObject(
            value.mapValues { (_, v) -> toJsonElement(v) },
        )
        return obj
    }

    private fun toJsonElement(v: Any?): kotlinx.serialization.json.JsonElement = when (v) {
        null -> kotlinx.serialization.json.JsonNull
        is String -> kotlinx.serialization.json.JsonPrimitive(v)
        is Number -> kotlinx.serialization.json.JsonPrimitive(v)
        is Boolean -> kotlinx.serialization.json.JsonPrimitive(v)
        is List<*> -> kotlinx.serialization.json.JsonArray(v.map { toJsonElement(it) })
        is Map<*, *> -> buildJsonObject(v as Map<String, Any?>)
        else -> kotlinx.serialization.json.JsonPrimitive(v.toString())
    }

    suspend fun wipeAllLocalData() {
        db.withTransaction {
            db.wipeDao().run {
                sessions(); sets(); observations(); meals(); mealItems(); scans(); skinhair(); coach()
            }
        }
        settings.wipeEverything()
        File(context.filesDir, "photos").deleteRecursively()
        File(context.filesDir, "exports").deleteRecursively()
    }

    // ------------------------------------------------------------ demo seed

    /** Seeds ~3 weeks of synthetic history so Today/Progress are alive in demo mode. */
    suspend fun seedDemoData() {
        val rng = kotlin.random.Random(42)
        val now = System.currentTimeMillis()
        val dayMs = 24 * 60 * 60 * 1000L
        val zone = ZoneId.systemDefault()

        val plan = listOf("gym_strength_full_body_a", "home_full_body_bw", "conditioning_intervals")
        val templates = Catalog.templates.associateBy { it.id }
        for (week in 0..2) {
            for (slot in 0..2) {
                if (rng.nextDouble() < 0.15) continue
                val t = templates[plan[(week * 3 + slot) % plan.size]] ?: continue
                val daysAgo = (2 - week) * 7 + slot * 2 + 1
                val start = now - daysAgo * dayMs
                var volume = 0.0
                val sessionId = newId()
                val duration = 38.0 + rng.nextDouble(24.0)
                var metSum = 0.0
                val setsOut = mutableListOf<SetLog>()
                t.blocks.forEachIndexed { bi, b ->
                    val ex = Catalog.exerciseById(b.exerciseId) ?: return@forEachIndexed
                    metSum += ex.met
                    val baseLoad = if (ex.equipment == "bodyweight" || ex.equipment == "mat") 0.0 else 18.0 + rng.nextDouble(0.0, 40.0)
                    for (si in 0 until b.sets) {
                        val reps = b.reps.removeSuffix("s").split("-").first().toIntOrNull() ?: 12
                        val load = baseLoad + week * 2.5 + rng.nextDouble(-2.0, 2.0)
                        volume += reps * load
                        setsOut += SetLog(
                            id = newId(), sessionId = sessionId, exerciseId = b.exerciseId, setIndex = si,
                            reps = reps, loadKg = (load * 10).toInt() / 10.0,
                            rpe = (5.5 + rng.nextDouble(3.0)).let { (it * 10).toInt() / 10.0 },
                            restSec = b.restSec, completedAtEpochMs = start + (5 + bi * 8 + si * 2) * 60_000L,
                            source = "manual",
                        )
                    }
                }
                upsertSession(
                    TrainingSession(
                        id = sessionId, templateId = t.id, mode = t.mode, title = t.name,
                        startedAtEpochMs = start, endedAtEpochMs = start + (duration * 60_000).toLong(),
                        status = "completed", totalVolumeKg = (volume * 10).toInt() / 10.0,
                        durationMin = (duration * 10).toInt() / 10.0,
                        energyKcalLow = null, energyKcalHigh = null,
                        avgRpe = (6.5 + rng.nextDouble(1.5)).let { (it * 10).toInt() / 10.0 },
                    ),
                )
                upsertSets(setsOut)
            }
        }

        // Meals: last 10 days
        val foodsById = Catalog.foods.associateBy { it.id }
        val byMeal = mapOf(
            "breakfast" to listOf("idli", "oats_dry", "poha", "boiled_egg"),
            "lunch" to listOf("cooked_rice", "toor_dal", "curd", "roti", "paneer_raw", "sambar"),
            "dinner" to listOf("roti", "mixed_veg_curry", "soya_chunks_cooked", "khichdi"),
            "snack" to listOf("banana", "sprout_salad", "almonds", "greek_yogurt"),
        )
        for (d in 0 until 10) {
            for ((mealType, ids) in byMeal) {
                if (mealType == "snack" && rng.nextDouble() < 0.5) continue
                if (mealType in listOf("lunch", "dinner") && rng.nextDouble() < 0.1) continue
                val hour = mapOf("breakfast" to 8, "lunch" to 13, "dinner" to 20, "snack" to 17)[mealType]!!
                val at = (now - d * dayMs).let {
                    LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(it), zone)
                        .withHour(hour).withMinute(0).withSecond(0)
                        .atZone(zone).toInstant().toEpochMilli()
                }
                val mealId = newId()
                val items = ids.filter { rng.nextDouble() < 0.7 }.take(3).mapNotNull { fid ->
                    val f = foodsById[fid] ?: return@mapNotNull null
                    val portion = f.typicalPortionG * rng.nextDouble(0.8, 1.2)
                    MealItem(
                        id = newId(), mealId = mealId, foodName = f.name, foodId = f.id,
                        portionG = (portion * 10).toInt() / 10.0,
                        kcal = (f.kcal100g * portion / 100).toInt().toDouble(),
                        proteinG = ((f.protein100g * portion / 100) * 10).toInt() / 10.0,
                        carbsG = ((f.carbs100g * portion / 100) * 10).toInt() / 10.0,
                        fatG = ((f.fat100g * portion / 100) * 10).toInt() / 10.0,
                        confidence = null, source = "user_confirmed",
                    )
                }
                upsertMeal(
                    Meal(
                        id = mealId, loggedAtEpochMs = at, mealType = mealType, status = "confirmed",
                        source = "manual", photoUri = null, notes = null, items = items,
                    ),
                )
            }
        }

        // Skin & hair journal entries
        val skinNotes = listOf("Skin feels less dry after switching moisturizer.", "Small breakout on forehead.",
            "Noticed dullness this week.", "", "Post-run flush.")
        for ((i, d) in listOf(0, 3, 7, 10, 14).withIndex()) {
            upsertEntry(
                SkinHairEntry(
                    id = newId(), journalType = "skin", capturedAtEpochMs = now - d * dayMs, zone = "face",
                    photoUri = null,
                    lightingNote = listOf("evening lamp, left side", "morning window light", "bathroom light")[i % 3],
                    angleNote = "front-facing",
                    notes = skinNotes[i % skinNotes.size],
                    routineSteps = listOf("cleanser", "moisturizer", "spf").take(if (i % 2 == 0) 3 else 2),
                    concernTags = if (i % 2 == 0) listOf("dryness") else emptyList(),
                ),
            )
        }
        for (d in listOf(1, 8, 15)) {
            upsertEntry(
                SkinHairEntry(
                    id = newId(), journalType = "hair", capturedAtEpochMs = now - d * dayMs, zone = "scalp",
                    photoUri = null, lightingNote = "window light", angleNote = "top of head",
                    notes = "Shedding seems seasonal.", routineSteps = listOf("shampoo"),
                    concernTags = listOf("hair_fall"),
                ),
            )
        }
    }

    // ------------------------------------------------------------ mappers

    private fun SessionEntity.toDomain() = TrainingSession(
        id, templateId, mode, title, startedAt, endedAt, status, notes,
        totalVolumeKg, durationMin, energyKcalLow, energyKcalHigh, avgRpe,
    )

    private fun TrainingSession.toEntity() = SessionEntity(
        id, templateId, mode, title, startedAtEpochMs, endedAtEpochMs, status, notes,
        totalVolumeKg, durationMin, energyKcalLow, energyKcalHigh, avgRpe, 0,
    )

    private fun SetLogEntity.toDomain() = SetLog(id, sessionId, exerciseId, setIndex, reps, loadKg, rpe, restSec, completedAt, source)
    private fun SetLog.toEntity() = SetLogEntity(id, sessionId, exerciseId, setIndex, reps, loadKg, rpe, restSec, completedAtEpochMs, source, 0)

    private fun MealEntity.toDomain(items: List<MealItem>) = Meal(id, loggedAt, mealType, status, source, photoUri, notes, items)
    private fun MealItemEntity.toDomain() = MealItem(id, mealId, foodName, foodId, portionG, kcal, proteinG, carbsG, fatG, confidence, source)
    private fun MealItem.toEntity() = MealItemEntity(id, mealId, foodName, foodId, portionG, kcal, proteinG, carbsG, fatG, confidence, source, 0)

    private fun ProductScanEntity.toDomain(json: Json): ProductScan = ProductScan(
        id, scannedAt, barcode, productName, brand, source, status,
        resultJson?.let { runCatching { json.decodeFromString(ProductAnalysisResult.serializer(), it) }.getOrNull() },
        inputText, note,
    )

    private fun SkinHairEntryEntity.toDomain(json: Json): SkinHairEntry = SkinHairEntry(
        id, journalType, capturedAt, zone, photoUri, lightingNote, angleNote, notes,
        runCatching { json.decodeFromString(ListSerializer(String.serializer()), routineStepsJson) }.getOrDefault(emptyList()),
        runCatching { json.decodeFromString(ListSerializer(String.serializer()), concernTagsJson) }.getOrDefault(emptyList()),
    )

    private fun CoachMessageEntity.toDomain(json: Json): CoachMessage = CoachMessage(
        id, role, text,
        runCatching { json.decodeFromString(ListSerializer(GroundedStatement.serializer()), groundingJson) }.getOrDefault(emptyList()),
        runCatching { json.decodeFromString(ListSerializer(CoachAction.serializer()), actionsJson) }.getOrDefault(emptyList()),
        createdAt,
    )
}
