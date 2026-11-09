package com.tapovya.app.core.data.prefs

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences as DataStorePrefs
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tapovya.app.core.model.Consent
import com.tapovya.app.core.model.ConsentKind
import com.tapovya.app.core.model.Preferences
import com.tapovya.app.core.model.UserProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<DataStorePrefs> by preferencesDataStore(name = "tapovya_settings")

/**
 * Local settings: profile, preferences, consents, onboarding state, server config.
 * Wellness data lives in Room; this store holds only configuration + consent state.
 */
class SettingsStore(private val context: Context) {

    private object Keys {
        val onboardingDone = booleanPreferencesKey("onboarding_done")
        val demoMode = booleanPreferencesKey("demo_mode")
        val displayName = stringPreferencesKey("display_name")
        val sex = stringPreferencesKey("sex")
        val birthYear = stringPreferencesKey("birth_year")
        val heightCm = stringPreferencesKey("height_cm")
        val weightKg = stringPreferencesKey("weight_kg")
        val experience = stringPreferencesKey("experience_level")
        val units = stringPreferencesKey("units")
        val goals = stringSetPreferencesKey("goals")
        val activityLevel = stringPreferencesKey("activity_level")
        val dietaryPrefs = stringSetPreferencesKey("dietary_prefs")
        val allergies = stringSetPreferencesKey("allergies")
        val equipment = stringSetPreferencesKey("equipment")
        val region = stringPreferencesKey("region")
        val notificationsEnabled = booleanPreferencesKey("notifications_enabled")
        val cloudImageConsent = booleanPreferencesKey("cloud_image_consent")
        val cameraConsent = booleanPreferencesKey("consent_camera_use")
        val mediaConsent = booleanPreferencesKey("consent_media_storage_local")
        val healthConnectConsent = booleanPreferencesKey("consent_health_connect")
        val notificationConsent = booleanPreferencesKey("consent_notifications")
        val serverUrl = stringPreferencesKey("server_url")
        val serverToken = stringPreferencesKey("server_token")
        val serverEmail = stringPreferencesKey("server_email")
        val boundUserId = stringPreferencesKey("bound_user_id")
        val boundEmail = stringPreferencesKey("bound_email")
        val lastSyncAt = stringPreferencesKey("last_sync_at")
        val lastNudgeAt = stringPreferencesKey("last_skinhair_nudge_at")
    }

    val onboardingDone: Flow<Boolean> = context.dataStore.data.map { it[Keys.onboardingDone] ?: false }
    val demoMode: Flow<Boolean> = context.dataStore.data.map { it[Keys.demoMode] ?: false }

    val profile: Flow<UserProfile> = context.dataStore.data.map { p ->
        UserProfile(
            displayName = p[Keys.displayName] ?: "Athlete",
            sex = p[Keys.sex],
            birthYear = p[Keys.birthYear]?.toIntOrNull(),
            heightCm = p[Keys.heightCm]?.toDoubleOrNull(),
            weightKg = p[Keys.weightKg]?.toDoubleOrNull(),
            experienceLevel = p[Keys.experience] ?: "beginner",
            units = p[Keys.units] ?: "metric",
        )
    }

    val prefs: Flow<Preferences> = context.dataStore.data.map { p ->
        Preferences(
            goals = (p[Keys.goals] ?: emptySet()).toList(),
            activityLevel = p[Keys.activityLevel] ?: "moderate",
            dietaryPrefs = (p[Keys.dietaryPrefs] ?: emptySet()).toList(),
            allergies = (p[Keys.allergies] ?: emptySet()).toList(),
            equipment = (p[Keys.equipment] ?: setOf("bodyweight")).toList(),
            region = p[Keys.region] ?: "global",
            notificationsEnabled = p[Keys.notificationsEnabled] ?: true,
            cloudImageConsent = p[Keys.cloudImageConsent] ?: false,
        )
    }

    val consents: Flow<List<Consent>> = context.dataStore.data.map { p ->
        listOf(
            Consent(ConsentKind.CAMERA_USE, p[Keys.cameraConsent] ?: false, "2026-11-v1"),
            Consent(ConsentKind.MEDIA_STORAGE_LOCAL, p[Keys.mediaConsent] ?: false, "2026-11-v1"),
            Consent(ConsentKind.CLOUD_IMAGE_ANALYSIS, p[Keys.cloudImageConsent] ?: false, "2026-11-v1"),
            Consent(ConsentKind.HEALTH_CONNECT, p[Keys.healthConnectConsent] ?: false, "2026-11-v1"),
            Consent(ConsentKind.NOTIFICATIONS, p[Keys.notificationConsent] ?: false, "2026-11-v1"),
        )
    }

    data class ServerConfig(val url: String, val token: String, val email: String) {
        val connected: Boolean get() = url.isNotBlank() && token.isNotBlank()
    }

    val serverConfig: Flow<ServerConfig> = context.dataStore.data.map { p ->
        val saved = p[Keys.serverToken].orEmpty()
        ServerConfig(p[Keys.serverUrl] ?: "", if (saved.startsWith("v1:")) TokenVault.decrypt(saved) else saved, p[Keys.serverEmail] ?: "")
    }

    val lastSyncAt: Flow<Long> = context.dataStore.data.map { it[Keys.lastSyncAt]?.toLongOrNull() ?: 0L }
    val lastNudgeAt: Flow<Long> = context.dataStore.data.map { it[Keys.lastNudgeAt]?.toLongOrNull() ?: 0L }

    suspend fun setOnboardingDone(done: Boolean) = context.dataStore.edit { it[Keys.onboardingDone] = done }
    suspend fun setDemoMode(demo: Boolean) = context.dataStore.edit { it[Keys.demoMode] = demo }

    suspend fun saveProfile(profile: UserProfile) = context.dataStore.edit { p ->
        p[Keys.displayName] = profile.displayName
        profile.sex?.let { p[Keys.sex] = it } ?: p.remove(Keys.sex)
        profile.birthYear?.let { p[Keys.birthYear] = it.toString() } ?: p.remove(Keys.birthYear)
        profile.heightCm?.let { p[Keys.heightCm] = it.toString() } ?: p.remove(Keys.heightCm)
        profile.weightKg?.let { p[Keys.weightKg] = it.toString() } ?: p.remove(Keys.weightKg)
        p[Keys.experience] = profile.experienceLevel
        p[Keys.units] = profile.units
    }

    suspend fun savePrefs(prefs: Preferences) = context.dataStore.edit { p ->
        p[Keys.goals] = prefs.goals.toSet()
        p[Keys.activityLevel] = prefs.activityLevel
        p[Keys.dietaryPrefs] = prefs.dietaryPrefs.toSet()
        p[Keys.allergies] = prefs.allergies.toSet()
        p[Keys.equipment] = prefs.equipment.toSet()
        p[Keys.region] = prefs.region
        p[Keys.notificationsEnabled] = prefs.notificationsEnabled
        p[Keys.cloudImageConsent] = prefs.cloudImageConsent
    }

    suspend fun setConsent(kind: ConsentKind, granted: Boolean) = context.dataStore.edit { p ->
        when (kind) {
            ConsentKind.CAMERA_USE -> p[Keys.cameraConsent] = granted
            ConsentKind.MEDIA_STORAGE_LOCAL -> p[Keys.mediaConsent] = granted
            ConsentKind.CLOUD_IMAGE_ANALYSIS -> p[Keys.cloudImageConsent] = granted
            ConsentKind.HEALTH_CONNECT -> p[Keys.healthConnectConsent] = granted
            ConsentKind.NOTIFICATIONS -> p[Keys.notificationConsent] = granted
        }
    }

    val boundUserId: Flow<String> = context.dataStore.data.map { it[Keys.boundUserId].orEmpty() }

    suspend fun saveServerConfig(url: String, token: String, email: String, userId: String) = context.dataStore.edit { p ->
        val bound = p[Keys.boundUserId]
        require(bound == null || bound == userId) { "This device has another account's local data. Export and erase local data before switching accounts." }
        val priorEmail = p[Keys.boundEmail]
        require(priorEmail == null || priorEmail.equals(email, ignoreCase = true)) { "This device has another account's local data. Export and erase local data before switching accounts." }
        p[Keys.serverUrl] = url.trim().trimEnd('/')
        p[Keys.serverToken] = TokenVault.encrypt(token)
        p[Keys.serverEmail] = email
        p[Keys.boundUserId] = userId
        p[Keys.boundEmail] = email.trim().lowercase()
    }

    suspend fun migrateLegacyToken() = context.dataStore.edit { p ->
        val saved = p[Keys.serverToken].orEmpty()
        if (saved.isNotBlank() && !saved.startsWith("v1:")) p[Keys.serverToken] = TokenVault.encrypt(saved)
        if (p[Keys.boundEmail] == null && p[Keys.serverEmail] != null) p[Keys.boundEmail] = p[Keys.serverEmail]!!.lowercase()
    }

    suspend fun clearServerConfig() = context.dataStore.edit { p ->
        p.remove(Keys.serverUrl); p.remove(Keys.serverToken); p.remove(Keys.serverEmail)
    }

    suspend fun setLastSyncAt(at: Long) = context.dataStore.edit { it[Keys.lastSyncAt] = at.toString() }
    suspend fun setLastNudgeAt(at: Long) = context.dataStore.edit { it[Keys.lastNudgeAt] = at.toString() }

    suspend fun snapshotProfile(): UserProfile = profile.first()
    suspend fun snapshotPrefs(): Preferences = prefs.first()

    suspend fun wipeEverything() = context.dataStore.edit { it.clear() }
}

/** Android Keystore protects the API token at rest. Existing plain tokens migrate on next save. */
private object TokenVault {
    private const val ALIAS = "tapovya_api_token"
    private val key: SecretKey
        get() {
            val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            generator.init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true)
                    .build()
            )
            return generator.generateKey()
        }

    fun encrypt(token: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val bytes = cipher.iv + cipher.doFinal(token.toByteArray(Charsets.UTF_8))
        return "v1:" + Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun decrypt(saved: String): String = runCatching {
        val bytes = Base64.decode(saved.removePrefix("v1:"), Base64.NO_WRAP)
        require(bytes.size > 28)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
        String(cipher.doFinal(bytes.copyOfRange(12, bytes.size)), Charsets.UTF_8)
    }.getOrDefault("")
}
