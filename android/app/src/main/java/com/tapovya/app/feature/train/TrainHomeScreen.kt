package com.tapovya.app.feature.train

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tapovya.app.core.data.Catalog
import com.tapovya.app.core.data.prefs.SettingsStore
import com.tapovya.app.core.data.repo.AppRepository
import com.tapovya.app.core.model.TrainingSession
import com.tapovya.app.core.model.WorkoutTemplate
import com.tapovya.app.core.ui.Badge
import com.tapovya.app.core.ui.BadgeTone
import com.tapovya.app.core.ui.QuietNote
import com.tapovya.app.core.ui.SectionHeader
import com.tapovya.app.core.ui.TapCard
import com.tapovya.app.core.ui.TapPrimaryButton
import com.tapovya.app.core.ui.TapSecondaryButton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Train home: mode selector, plan, history. */
@Composable
fun TrainHomeScreen(
    onStartSession: (String) -> Unit,
    onLibrary: () -> Unit,
    onOpenSession: (String) -> Unit,
) {
    val settings = koinInject<SettingsStore>()
    val repo = koinInject<AppRepository>()
    val vm: TrainViewModel = viewModel(factory = TrainViewModel.factory(settings, repo))
    val state by vm.state.collectAsState()
    LaunchedEffect(Unit) { vm.refresh() }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Text(
            "Train",
            style = MaterialTheme.typography.displaySmall,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 2.dp),
        )
        Text(
            "Choose your space. Build your strength.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("gym", "home", "calisthenics", "martial_arts").forEach { mode ->
                val active = state.mode == mode
                Surface(
                    onClick = { vm.setMode(mode) },
                    shape = CircleShape,
                    color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                    modifier = Modifier.height(48.dp).widthIn(min = 72.dp),
                ) {
                    androidx.compose.foundation.layout.Box(
                        Modifier.padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            mode.replace("_", " ").replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                val template = state.recommendedTemplate
                TapCard {
                    Column {
                        SectionHeader("Today's plan")
                        Text(template?.name ?: "General session", style = MaterialTheme.typography.titleLarge)
                        QuietNote(
                            "${template?.blocks?.size ?: 0} movements • ${template?.daysPerWeek ?: 3}x per week • goal: ${template?.goal?.replace("_", " ") ?: "general"}",
                        )
                        Spacer(Modifier.height(10.dp))
                        template?.blocks?.forEachIndexed { index, b ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${(index + 1).toString().padStart(2, '0')}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.widthIn(min = 34.dp),
                                )
                                Text(
                                    Catalog.exerciseById(b.exerciseId)?.name ?: b.exerciseId,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    "${b.sets} × ${b.reps}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        TapPrimaryButton(
                            if (state.activeSession != null) "Resume session" else "Start session",
                            onClick = { vm.startSession { id -> onStartSession(id) } },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
            item {
                TapSecondaryButton("Exercise library", onClick = onLibrary, modifier = Modifier.fillMaxWidth())
            }
            item { SectionHeader("History") }
            if (state.history.isEmpty()) {
                item {
                    QuietNote("No sessions yet. Your first workout shows up here.")
                }
            } else {
                items(state.history, key = { it.id }) { s ->
                    SessionRow(s, onClick = { onOpenSession(s.id) })
                }
            }
        }
    }
}

@Composable
private fun SessionRow(s: TrainingSession, onClick: () -> Unit) {
    TapCard(modifier = Modifier.clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(s.title, style = MaterialTheme.typography.titleSmall)
                Text(
                    Instant.ofEpochMilli(s.startedAtEpochMs).atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("EEE, MMM d")) +
                        " • ${s.mode.replace("_", " ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("${s.durationMin.toInt()} min", style = MaterialTheme.typography.labelLarge)
                Text(
                    "${s.totalVolumeKg.toInt()} kg vol",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (s.status != "completed") {
                    Badge(s.status, BadgeTone.WARN)
                }
            }
        }
    }
}

class TrainViewModel(
    private val settings: SettingsStore,
    private val repo: AppRepository,
) : ViewModel() {

    data class UiState(
        val mode: String = "home",
        val recommendedTemplate: WorkoutTemplate? = null,
        val history: List<TrainingSession> = emptyList(),
        val activeSession: TrainingSession? = null,
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    init {
        viewModelScope.launch { repo.sessionsFlow().collect { refresh() } }
    }

    fun setMode(mode: String) {
        _state.value = _state.value.copy(mode = mode)
        viewModelScope.launch { refresh() }
    }

    suspend fun refresh() {
        val prefs = settings.snapshotPrefs()
        val mode = _state.value.mode
        val goal = prefs.goals.firstOrNull() ?: "general_wellness"
        val templates = Catalog.templates.filter { it.mode == mode }
        val recommended = templates.sortedBy { if (it.goal == goal) 0 else 1 }.firstOrNull()
        val history = repo.sessionsSince(0)
        _state.value = _state.value.copy(
            recommendedTemplate = recommended,
            history = history,
            activeSession = history.firstOrNull { it.status == "active" },
        )
    }

    fun startSession(onStarted: (String) -> Unit) {
        viewModelScope.launch {
            _state.value.activeSession?.let { onStarted(it.id); return@launch }
            val template = _state.value.recommendedTemplate
            val session = TrainingSession(
                id = repo.newId(),
                templateId = template?.id,
                mode = _state.value.mode,
                title = template?.name ?: "Workout",
                startedAtEpochMs = System.currentTimeMillis(),
                status = "active",
            )
            repo.upsertSession(session)
            onStarted(session.id)
        }
    }

    companion object {
        fun factory(settings: SettingsStore, repo: AppRepository) =
            object : androidx.lifecycle.ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T = TrainViewModel(settings, repo) as T
            }
    }
}
