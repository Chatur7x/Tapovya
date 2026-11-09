package com.tapovya.app.core.data.sync

import android.content.Context
import androidx.room.withTransaction
import com.tapovya.app.core.data.db.SessionEntity
import com.tapovya.app.core.data.db.SetLogEntity
import com.tapovya.app.core.data.db.MovementObservationEntity
import com.tapovya.app.core.data.db.MealEntity
import com.tapovya.app.core.data.db.MealItemEntity
import com.tapovya.app.core.data.db.ProductScanEntity
import com.tapovya.app.core.data.db.SkinHairEntryEntity
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.tapovya.app.core.data.db.TapovyaDatabase
import com.tapovya.app.core.data.prefs.SettingsStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNamingStrategy
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.io.File
import retrofit2.HttpException
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit

/**
 * Push-pull sync. Local Room is the source of truth for the UI; the server is a mirror.
 *
 * Conflict policy: last-write-wins by updated_at (documented in docs/api-contract.md).
 * Push is idempotent (client UUID upserts); pull applies server rows that are newer
 * than the last sync cursor.
 */
@OptIn(ExperimentalSerializationApi::class)
class SyncEngine(
    private val db: TapovyaDatabase,
    private val settings: SettingsStore,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        namingStrategy = JsonNamingStrategy.SnakeCase
    }

    fun apiFor(url: String, token: String? = null): TapovyaApi {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request().newBuilder().apply {
                    if (!token.isNullOrBlank()) header("Authorization", "Bearer $token")
                }.build()
                chain.proceed(request)
            }
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
        return Retrofit.Builder()
            .baseUrl("$url/")
            .client(client)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(TapovyaApi::class.java)
    }

    suspend fun syncNow(): Result<String> {
        val config = settings.serverConfig.first()
        if (!config.connected) return Result.failure(IllegalStateException("Not connected to a server."))
        return try {
            val api = apiFor(config.url, config.token)
            val summary = pull(api)
            push(api)
            Result.success(summary)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private suspend fun push(api: TapovyaApi) {
        val training = db.trainingDao()
        val fmt = DateTimeFormatter.ISO_INSTANT

        training.pendingSessions().forEach { s ->
            api.upsertSession(
                SyncDtos.SessionIn(
                    id = s.id, templateId = s.templateId, mode = s.mode, title = s.title,
                    startedAt = fmt.format(Instant.ofEpochMilli(s.startedAt)),
                    endedAt = s.endedAt?.let { fmt.format(Instant.ofEpochMilli(it)) },
                    status = s.status, notes = s.notes, totalVolumeKg = s.totalVolumeKg,
                    durationMin = s.durationMin, energyKcalLow = s.energyKcalLow,
                    energyKcalHigh = s.energyKcalHigh, avgRpe = s.avgRpe,
                ),
            )
        }
        training.markSessionsSynced(training.pendingSessions().map { it.id }, System.currentTimeMillis())

        val pendingSets = training.pendingSets()
        if (pendingSets.isNotEmpty()) {
            api.upsertSets(pendingSets.map {
                SyncDtos.SetIn(
                    id = it.id, sessionId = it.sessionId, exerciseId = it.exerciseId, setIndex = it.setIndex,
                    reps = it.reps, loadKg = it.loadKg, rpe = it.rpe, restSec = it.restSec,
                    completedAt = it.completedAt?.let { ms -> fmt.format(Instant.ofEpochMilli(ms)) },
                    source = it.source,
                )
            })
            training.markSetsSynced(pendingSets.map { it.id }, System.currentTimeMillis())
        }

        val pendingObs = training.pendingObservations()
        pendingObs.forEach {
            api.upsertObservation(
                SyncDtos.MovementObservationIn(
                    id = it.id, sessionId = it.sessionId, exerciseId = it.exerciseId,
                    repCount = it.repCount, confidence = it.confidence, method = it.method,
                    durationSec = it.durationSec, notes = it.notes,
                ),
            )
        }
        training.markObservationsSynced(pendingObs.map { it.id }, System.currentTimeMillis())

        val meals = db.mealDao()
        meals.pendingMeals().forEach { m ->
            if (m.deleted) {
                ignoreMissing { api.deleteMeal(m.id) }
                meals.markItemsSynced(meals.itemsFor(m.id).map { it.id }, System.currentTimeMillis())
                meals.markMealsSynced(listOf(m.id), System.currentTimeMillis())
                return@forEach
            }
            api.upsertMeal(
                SyncDtos.MealIn(
                    id = m.id, loggedAt = fmt.format(Instant.ofEpochMilli(m.loggedAt)),
                    mealType = m.mealType, status = m.status, source = m.source, notes = m.notes,
                ),
            )
            val items = meals.itemsFor(m.id)
            if (items.isNotEmpty()) {
                api.upsertMealItems(
                    m.id,
                    items.map {
                        SyncDtos.MealItemIn(
                            id = it.id, foodName = it.foodName, foodId = it.foodId, portionG = it.portionG,
                            kcal = it.kcal, proteinG = it.proteinG, carbsG = it.carbsG, fatG = it.fatG,
                            confidence = it.confidence, source = it.source,
                        )
                    },
                )
            }
        }
        meals.markMealsSynced(meals.pendingMeals().map { it.id }, System.currentTimeMillis())
        val pendingItems = meals.pendingItems()
        if (pendingItems.isNotEmpty()) {
            // items whose meal already synced: push through their meal id
            pendingItems.groupBy { it.mealId }.forEach { (mealId, items) ->
                api.upsertMealItems(
                    mealId,
                    items.map {
                        SyncDtos.MealItemIn(
                            id = it.id, foodName = it.foodName, foodId = it.foodId, portionG = it.portionG,
                            kcal = it.kcal, proteinG = it.proteinG, carbsG = it.carbsG, fatG = it.fatG,
                            confidence = it.confidence, source = it.source,
                        )
                    },
                )
            }
            meals.markItemsSynced(pendingItems.map { it.id }, System.currentTimeMillis())
        }

        val skin = db.skinHairDao()
        val pendingSkin = skin.pendingEntries()
        pendingSkin.forEach { e ->
            if (e.deleted) {
                ignoreMissing { api.deleteSkinHair(e.id) }
                skin.markSynced(listOf(e.id), System.currentTimeMillis())
                return@forEach
            }
            api.upsertSkinHair(
                SyncDtos.SkinHairEntryIn(
                    id = e.id, journalType = e.journalType,
                    capturedAt = fmt.format(Instant.ofEpochMilli(e.capturedAt)),
                    zone = e.zone, lightingNote = e.lightingNote, angleNote = e.angleNote,
                    notes = e.notes,
                    routineSteps = parseStrings(e.routineStepsJson),
                    concernTags = parseStrings(e.concernTagsJson),
                ),
            )
        }
        skin.markSynced(pendingSkin.map { it.id }, System.currentTimeMillis())

        val products = db.productDao()
        val pendingScans = products.pendingScans()
        pendingScans.forEach { s ->
            if (s.deleted) {
                ignoreMissing { api.deleteScan(s.id) }
                products.markSynced(listOf(s.id), System.currentTimeMillis())
                return@forEach
            }
            api.upsertScan(
                SyncDtos.ProductScanIn(
                    id = s.id, scannedAt = fmt.format(Instant.ofEpochMilli(s.scannedAt)),
                    barcode = s.barcode, productName = s.productName, brand = s.brand,
                    source = s.source, status = s.status,
                    result = mapOf("analyzedAt" to s.scannedAt.toString()),
                    inputText = s.inputText, note = s.note,
                ),
            )
        }
        products.markSynced(pendingScans.map { it.id }, System.currentTimeMillis())
    }

    private suspend fun ignoreMissing(action: suspend () -> Unit) {
        try { action() } catch (e: HttpException) { if (e.code() != 404) throw e }
    }

    private suspend fun pull(api: TapovyaApi): String {
        val out = api.pull()
        // Legacy installs must reconnect once to bind their local database to an account.
        if (settings.boundUserId.first().isBlank()) return "Uploaded local records. Reconnect this account to enable recovery on this device."
        val at = System.currentTimeMillis()
        var imported = 0
        val training = db.trainingDao()
        val meals = db.mealDao()
        val products = db.productDao()
        val skin = db.skinHairDao()
        db.withTransaction {
            out.sessions.forEach { r ->
                if (training.sessionById(r.id) == null) {
                    training.upsertSession(SessionEntity(
                        id = r.id, templateId = r.templateId, mode = r.mode, title = r.title,
                        startedAt = epoch(r.startedAt), endedAt = r.endedAt?.let(::epoch),
                        status = r.status, notes = r.notes, totalVolumeKg = r.totalVolumeKg,
                        durationMin = r.durationMin, energyKcalLow = r.energyKcalLow,
                        energyKcalHigh = r.energyKcalHigh, avgRpe = r.avgRpe, syncedAt = at,
                    ))
                    imported++
                }
            }
            out.sets.forEach { r ->
                if (training.sessionById(r.sessionId) != null && training.setId(r.id) == null) {
                    training.upsertSets(listOf(SetLogEntity(
                        id = r.id, sessionId = r.sessionId, exerciseId = r.exerciseId,
                        setIndex = r.setIndex, reps = r.reps, loadKg = r.loadKg, rpe = r.rpe,
                        restSec = r.restSec, completedAt = r.completedAt?.let(::epoch),
                        source = r.source, syncedAt = at,
                    )))
                    imported++
                }
            }
            out.movementObservations.forEach { r ->
                if (training.sessionById(r.sessionId) != null && training.observationId(r.id) == null) {
                    training.upsertObservation(MovementObservationEntity(
                        id = r.id, sessionId = r.sessionId, exerciseId = r.exerciseId,
                        repCount = r.repCount, confidence = r.confidence, method = r.method,
                        durationSec = r.durationSec, notes = r.notes, syncedAt = at,
                    ))
                    imported++
                }
            }
            out.meals.forEach { r ->
                if (r.deletedAt != null) {
                    if (meals.mealById(r.id) != null) {
                        meals.softDeleteMeal(r.id)
                        meals.markMealsSynced(listOf(r.id), at)
                    }
                    return@forEach
                }
                if (meals.mealById(r.id) == null) {
                    meals.upsertMeal(MealEntity(
                        id = r.id, loggedAt = epoch(r.loggedAt), mealType = r.mealType,
                        status = r.status, source = r.source, notes = r.notes, syncedAt = at,
                    ))
                    imported++
                }
                r.items.forEach { item ->
                    if (meals.itemId(item.id) == null) {
                        meals.upsertItems(listOf(MealItemEntity(
                            id = item.id, mealId = r.id, foodName = item.foodName, foodId = item.foodId,
                            portionG = item.portionG, kcal = item.kcal, proteinG = item.proteinG,
                            carbsG = item.carbsG, fatG = item.fatG, confidence = item.confidence,
                            source = item.source, syncedAt = at,
                        )))
                        imported++
                    }
                }
            }
            out.productScans.forEach { r ->
                if (r.deletedAt != null) {
                    if (products.scanId(r.id) != null) {
                        products.softDelete(r.id)
                        products.markSynced(listOf(r.id), at)
                    }
                    return@forEach
                }
                if (products.scanId(r.id) == null) {
                    products.upsertScan(ProductScanEntity(
                        id = r.id, scannedAt = epoch(r.scannedAt), barcode = r.barcode,
                        productName = r.productName, brand = r.brand, source = r.source,
                        status = r.status, inputText = r.inputText, note = r.note, syncedAt = at,
                    ))
                    imported++
                }
            }
            out.skinhairEntries.forEach { r ->
                if (r.deletedAt != null) {
                    skin.entryById(r.id)?.let { local ->
                        local.photoUri?.let { runCatching { File(it.removePrefix("file://")).delete() } }
                        skin.softDelete(r.id)
                        skin.markSynced(listOf(r.id), at)
                    }
                    return@forEach
                }
                if (skin.entryById(r.id) == null) {
                    skin.upsertEntry(SkinHairEntryEntity(
                        id = r.id, journalType = r.journalType, capturedAt = epoch(r.capturedAt),
                        zone = r.zone, lightingNote = r.lightingNote, angleNote = r.angleNote,
                        notes = r.notes, routineStepsJson = json.encodeToString(
                            ListSerializer(String.serializer()), r.routineSteps,
                        ), concernTagsJson = json.encodeToString(
                            ListSerializer(String.serializer()), r.concernTags,
                        ), syncedAt = at,
                    ))
                    imported++
                }
            }
        }
        return "$imported new records restored from your account; local changes uploaded. Photos stay on their original device."
    }

    private fun epoch(value: String): Long = runCatching { Instant.parse(value).toEpochMilli() }
        .getOrElse { LocalDateTime.parse(value).toInstant(ZoneOffset.UTC).toEpochMilli() }

    private fun parseStrings(raw: String): List<String> =
        runCatching { json.decodeFromString(ListSerializer(String.serializer()), raw) }.getOrDefault(emptyList())
}

class SyncWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val settings = SettingsStore(applicationContext)
        if (!settings.serverConfig.first().connected) return Result.success()
        val db = TapovyaDatabase.get(applicationContext)
        val engine = SyncEngine(db, settings)
        val result = engine.syncNow()
        return if (result.isSuccess) Result.success() else Result.retry()
    }

    companion object {
        const val WORK_NAME = "tapovya_periodic_sync"
    }
}
