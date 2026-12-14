package com.tapovya.app.feature.settings

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tapovya.app.core.data.db.TapovyaDatabase
import com.tapovya.app.core.data.prefs.SettingsStore
import com.tapovya.app.core.data.repo.AppRepository
import com.tapovya.app.core.data.sync.SyncEngine
import com.tapovya.app.core.model.ConsentKind
import com.tapovya.app.core.ui.QuietNote
import com.tapovya.app.core.ui.SectionHeader
import com.tapovya.app.core.ui.TapCard
import com.tapovya.app.core.ui.TapPrimaryButton
import com.tapovya.app.core.ui.TapSecondaryButton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.io.File

/**
 * Settings: profile, consents (granular + revocable), connect to server (sync),
 * export (JSON share), delete everything, about/licenses.
 */
@Composable
fun SettingsScreen() {
    val settings = koinInject<SettingsStore>()
    val repo = koinInject<AppRepository>()
    val db = koinInject<TapovyaDatabase>()
    val vm: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(settings, repo, db))
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.displaySmall)

        // ---------------------------------------------------- privacy & consents
        SectionHeader("Privacy & consents", Modifier.padding(top = 16.dp))
        TapCard {
            Column {
                state.consents.forEach { consent ->
                    ConsentToggle(
                        title = when (consent.kind) {
                            ConsentKind.CAMERA_USE -> "Camera use"
                            ConsentKind.MEDIA_STORAGE_LOCAL -> "Store photos on device"
                            ConsentKind.CLOUD_IMAGE_ANALYSIS -> "Cloud image analysis"
                            ConsentKind.HEALTH_CONNECT -> "Health Connect (planned)"
                            ConsentKind.NOTIFICATIONS -> "Reminders"
                        },
                        body = when (consent.kind) {
                            ConsentKind.CAMERA_USE -> "Used only on capture screens. Revoking disables capture until you allow it again."
                            ConsentKind.MEDIA_STORAGE_LOCAL -> "Photos stay in app-private storage. Deleting an entry deletes its photo."
                            ConsentKind.CLOUD_IMAGE_ANALYSIS -> "OFF by default. When off, photos never leave this device."
                            ConsentKind.HEALTH_CONNECT -> "Not yet implemented. Consent will be requested when it ships."
                            ConsentKind.NOTIFICATIONS -> "Local reminders only. No marketing, no analytics."
                        },
                        granted = consent.granted,
                        enabled = consent.kind != ConsentKind.HEALTH_CONNECT,
                        onToggle = { vm.setConsent(consent.kind, it) },
                    )
                }
            }
        }

        // ---------------------------------------------------- sync
        SectionHeader("Account & backup")
        TapCard {
            Column {
                if (state.connected) {
                    Text("Connected to ${state.serverUrl}", style = MaterialTheme.typography.bodyLarge)
                    Text("Signed in as ${state.serverEmail}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    state.lastSyncText?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TapPrimaryButton(
                            "Sync now",
                            onClick = { vm.syncNow() },
                            modifier = Modifier.weight(1f),
                        )
                        TapSecondaryButton(
                            "Disconnect",
                            onClick = { vm.disconnect() },
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    var url by remember { mutableStateOf("http://10.0.2.2:8000") }
                    var email by remember { mutableStateOf("") }
                    var password by remember { mutableStateOf("") }
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Server URL") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TapPrimaryButton(
                            "Sign in",
                            onClick = { vm.connect(url, email, password, createAccount = false) },
                            enabled = email.isNotBlank() && password.isNotBlank(),
                            modifier = Modifier.weight(1f),
                        )
                        TapSecondaryButton(
                            "Create account",
                            onClick = { vm.connect(url, email, password, createAccount = true) },
                            enabled = email.isNotBlank() && password.length >= 8,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    state.lastSyncText?.let {
                        Spacer(Modifier.height(8.dp))
                        QuietNote(it)
                    }
                    QuietNote(
                        "Offline mode needs no account. For local development, run the Tapovya backend " +
                            "and use http://10.0.2.2:8000 from the emulator. Hosted accounts require HTTPS.",
                    )
                }
            }
        }

        // ---------------------------------------------------- export & delete
        SectionHeader("Your data")
        TapCard {
            Column {
                TapSecondaryButton(
                    "Export records (JSON)",
                    onClick = {
                        scope.launch {
                            val path = vm.exportAll()
                            val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", File(path))
                            context.startActivity(
                                Intent.createChooser(
                                    Intent(Intent.ACTION_SEND).apply {
                                        type = "application/json"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    },
                                    "Export Tapovya data",
                                ),
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                QuietNote("The JSON includes your record details. Photo files remain on this device.")
                Spacer(Modifier.height(8.dp))
                Text(
                    "Delete all local data",
                    style = MaterialTheme.typography.labelLarge,
                    color = com.tapovya.app.core.theme.Danger,
                    modifier = Modifier
                        .clickable { showDeleteConfirm = true }
                        .padding(vertical = 8.dp),
                )
                QuietNote("Removes every session, meal, scan, journal entry, and photo from this device. Cannot be undone.")
            }
        }

        // ---------------------------------------------------- about
        SectionHeader("About")
        TapCard {
            Column {
                Text("Tapovya ${context.packageManager.getPackageInfo(context.packageName, 0).versionName}",
                    style = MaterialTheme.typography.titleSmall)
                QuietNote(
                    "Estimates are estimates: nutrition, energy, and photo comparisons are approximations, " +
                        "never measurements. Nothing here is medical advice — see a professional for diagnosis or treatment.",
                )
                QuietNote("Fonts: Chakra Petch, Geist, Geist Mono (SIL OFL 1.1). See licenses/ in the repository.")
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete all local data?") },
            text = { Text("This permanently removes your training history, meals, scans, journal entries, and photos from this device. Server data (if connected) is not deleted by this action.") },
            confirmButton = {
                TextButton(onClick = {
                    vm.wipeAll()
                    showDeleteConfirm = false
                }) { Text("Delete everything", color = com.tapovya.app.core.theme.Danger) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ConsentToggle(
    title: String,
    body: String,
    granted: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (enabled) {
                SwitchLike(checked = granted, onChecked = onToggle)
            } else {
                Text("soon", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SwitchLike(checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row {
        Text(
            if (checked) "ON" else "OFF",
            style = MaterialTheme.typography.labelLarge,
            color = if (checked) com.tapovya.app.core.theme.Accent else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .clickable { onChecked(!checked) }
                .background(
                    if (checked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    MaterialTheme.shapes.extraSmall,
                )
                .padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

class SettingsViewModel(
    private val settings: SettingsStore,
    private val repo: AppRepository,
    private val db: TapovyaDatabase,
) : ViewModel() {

    data class UiState(
        val consents: List<com.tapovya.app.core.model.Consent> = emptyList(),
        val connected: Boolean = false,
        val serverUrl: String = "",
        val serverEmail: String = "",
        val lastSyncText: String? = null,
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    init {
        viewModelScope.launch {
            settings.consents.collect { consents ->
                val cfg = settings.serverConfig.first()
                val lastSync = settings.lastSyncAt.first()
                _state.value = UiState(
                    consents = consents,
                    connected = cfg.connected,
                    serverUrl = cfg.url,
                    serverEmail = cfg.email,
                    lastSyncText = if (lastSync > 0) "Last sync: ${java.time.Instant.ofEpochMilli(lastSync)}" else null,
                )
            }
        }
    }

    fun setConsent(kind: ConsentKind, granted: Boolean) {
        viewModelScope.launch {
            settings.setConsent(kind, granted)
            if (kind == ConsentKind.CLOUD_IMAGE_ANALYSIS) {
                val config = settings.serverConfig.first()
                if (config.connected) {
                    runCatching {
                        val prefs = settings.snapshotPrefs()
                        SyncEngine(db, settings).apiFor(config.url, config.token)
                            .updateVisionPreferences(
                                com.tapovya.app.core.data.sync.SyncDtos.VisionPreferencesIn(
                                    granted, prefs.dietaryPrefs, prefs.allergies, prefs.region,
                                ),
                            )
                    }.onFailure {
                        _state.value = _state.value.copy(
                            lastSyncText = "Local consent changed; server update pending. Connect again before cloud analysis.",
                        )
                    }
                }
            }
        }
    }

    fun connect(url: String, email: String, password: String, createAccount: Boolean) {
        viewModelScope.launch {
            val engine = SyncEngine(db, settings)
            try {
                val serverUrl = url.trim().trimEnd('/')
                val parsed = android.net.Uri.parse(serverUrl)
                require(parsed.scheme == "https" || (parsed.scheme == "http" && parsed.host in listOf("10.0.2.2", "localhost"))) {
                    "Use HTTPS for hosted servers. HTTP is allowed only for local development."
                }
                val api = engine.apiFor(serverUrl)
                val token = if (createAccount) {
                    api.register(com.tapovya.app.core.data.sync.SyncDtos.RegisterIn(email.trim(), password))
                } else {
                    api.login(com.tapovya.app.core.data.sync.SyncDtos.LoginIn(email.trim(), password))
                }
                try {
                    settings.saveServerConfig(serverUrl, token.token, email.trim(), token.userId)
                } catch (t: IllegalArgumentException) {
                    runCatching { engine.apiFor(serverUrl, token.token).logout() }
                    throw t
                }
                refreshState()
            } catch (t: Throwable) {
                _state.value = _state.value.copy(lastSyncText = "Account connection failed: ${t.message ?: "check URL and credentials"}")
            }
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            val engine = SyncEngine(db, settings)
            val result = engine.syncNow()
            refreshState()
            _state.value = _state.value.copy(
                lastSyncText = result.fold(
                    onSuccess = { "Synced: $it" },
                    onFailure = { "Sync failed: ${it.message}" },
                ),
            )
        }
    }

    fun disconnect() {
        viewModelScope.launch {
            val config = settings.serverConfig.first()
            if (config.connected) {
                runCatching { SyncEngine(db, settings).apiFor(config.url, config.token).logout() }
                    .onFailure { _state.value = _state.value.copy(lastSyncText = "Disconnected locally; server session could not be revoked.") }
            }
            settings.clearServerConfig()
            refreshState()
        }
    }

    suspend fun exportAll(): String = repo.exportAll()

    fun wipeAll() {
        viewModelScope.launch { repo.wipeAllLocalData() }
    }

    private suspend fun refreshState() {
        val cfg = settings.serverConfig.first()
        _state.value = _state.value.copy(connected = cfg.connected, serverUrl = cfg.url, serverEmail = cfg.email)
    }

    companion object {
        fun factory(settings: SettingsStore, repo: AppRepository, db: TapovyaDatabase) =
            object : androidx.lifecycle.ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    SettingsViewModel(settings, repo, db) as T
            }
    }
}
