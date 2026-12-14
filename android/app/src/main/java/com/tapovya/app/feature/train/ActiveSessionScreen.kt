package com.tapovya.app.feature.train

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tapovya.app.core.data.Catalog
import com.tapovya.app.core.data.repo.AppRepository
import com.tapovya.app.core.logic.EnergyMath
import com.tapovya.app.core.logic.RepCounter
import com.tapovya.app.core.logic.WorkoutMath
import com.tapovya.app.core.model.MovementObservation
import com.tapovya.app.core.model.SetLog
import com.tapovya.app.core.model.TrainingSession
import com.tapovya.app.core.ui.Badge
import com.tapovya.app.core.ui.BadgeTone
import com.tapovya.app.core.ui.QuietNote
import com.tapovya.app.core.ui.TapCard
import com.tapovya.app.core.ui.TapPrimaryButton
import com.tapovya.app.core.ui.TapSecondaryButton
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import kotlin.math.roundToInt

/**
 * Active session: large timer, per-exercise set editor with reps/load/RPE,
 * rest countdown ring, camera rep counting for the supported movement set,
 * post-session summary with honest energy range.
 */
@Composable
fun ActiveSessionScreen(sessionId: String, onFinished: () -> Unit) {
    val repo = koinInject<AppRepository>()
    val vm: ActiveSessionViewModel = viewModel(
        key = sessionId,
        factory = ActiveSessionViewModel.factory(repo, sessionId),
    )
    val state by vm.state.collectAsState()
    var confirmAbandon by remember { androidx.compose.runtime.mutableStateOf(false) }

    // Elapsed timer (immediate feedback, no drift)
    LaunchedEffect(Unit) {
        while (true) {
            vm.tick()
            delay(1000)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text(
            "Session",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            state.title,
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            formatClock(state.elapsedSec),
            style = MaterialTheme.typography.displayLarge,
            modifier = Modifier.padding(vertical = 8.dp),
        )

        if (state.restRemaining > 0) {
            RestRing(
                restRemaining = state.restRemaining,
                restTotal = state.restTotal,
                onSkip = vm::skipRest,
            )
            Spacer(Modifier.height(12.dp))
        }

        state.exerciseUi.forEach { ex ->
            ExerciseBlock(
                ex = ex,
                onLogSet = { blockIndex -> vm.logSet(blockIndex) },
                onAdjustReps = { blockIndex, delta -> vm.adjustReps(blockIndex, delta) },
                onAdjustLoad = { blockIndex, delta -> vm.adjustLoad(blockIndex, delta) },
                onStartRest = { sec -> vm.startRest(sec) },
                onObservationSaved = { obs -> vm.saveObservation(obs) },
            )
            Spacer(Modifier.height(12.dp))
        }

        Spacer(Modifier.height(8.dp))
        TapPrimaryButton(
            "Finish session",
            onClick = vm::finish,
            enabled = !state.finishing,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        TapSecondaryButton(
            "Abandon",
            onClick = { confirmAbandon = true },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(24.dp))
    }

    if (state.showSummary) {
        SessionSummaryDialog(state = state, onDismiss = { vm.dismissSummary(); onFinished() })
    }
    if (confirmAbandon) AlertDialog(
        onDismissRequest = { confirmAbandon = false },
        title = { Text("Abandon session?") },
        text = { Text("The session and any sets already logged will remain in your history as abandoned.") },
        confirmButton = { TextButton(onClick = { confirmAbandon = false; vm.abandon(onFinished) }) { Text("Abandon") } },
        dismissButton = { TextButton(onClick = { confirmAbandon = false }) { Text("Keep training") } },
    )
}

@Composable
private fun RestRing(restRemaining: Int, restTotal: Int, onSkip: () -> Unit) {
    TapCard {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text("REST", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Box(contentAlignment = Alignment.Center) {
                val progress = if (restTotal > 0) restRemaining.toFloat() / restTotal else 0f
                val trackColor = MaterialTheme.colorScheme.surfaceVariant
                androidx.compose.foundation.Canvas(Modifier.size(120.dp)) {
                    drawCircle(
                        color = trackColor,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 8.dp.toPx()),
                    )
                    drawArc(
                        color = com.tapovya.app.core.theme.Accent,
                        startAngle = -90f,
                        sweepAngle = 360 * progress,
                        useCenter = false,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(8.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
                    )
                }
                Text(
                    formatClock(restRemaining),
                    style = MaterialTheme.typography.headlineMedium,
                )
            }
            TextButton(onClick = onSkip) { Text("Skip rest") }
        }
    }
}

@Composable
private fun ExerciseBlock(
    ex: ActiveSessionViewModel.ExerciseUi,
    onLogSet: (Int) -> Unit,
    onAdjustReps: (Int, Int) -> Unit,
    onAdjustLoad: (Int, Double) -> Unit,
    onStartRest: (Int) -> Unit,
    onObservationSaved: (MovementObservation) -> Unit,
) {
    TapCard {
        Column(Modifier.animateContentSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(ex.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${ex.setsDone}/${ex.plannedSets} sets • target ${ex.reps} ${ex.rpeTarget?.let { "• RPE $it" } ?: ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (ex.poseSupported) {
                    Badge("camera countable", BadgeTone.INFO)
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Stepper(
                    label = "REPS",
                    value = ex.currentReps,
                    onDelta = { onAdjustReps(ex.blockIndex, it) },
                    modifier = Modifier.weight(1f),
                )
                LoadStepper(
                    value = ex.currentLoad,
                    onDelta = { onAdjustLoad(ex.blockIndex, it) },
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(12.dp))
            TapPrimaryButton(
                "Complete set",
                onClick = {
                    onLogSet(ex.blockIndex)
                    onStartRest(ex.restSec)
                },
                modifier = Modifier.fillMaxWidth(),
            )
            if (ex.poseSupported) {
                Spacer(Modifier.height(8.dp))
                CameraCountRow(ex = ex, onSaveObservation = onObservationSaved)
            }
            if (ex.lastPerformance != null) {
                Spacer(Modifier.height(8.dp))
                QuietNote("Last time: ${ex.lastPerformance}")
            }
        }
    }
}

/**
 * Camera rep-count row. Requests camera permission inline; opens a counting sheet
 * driven by the on-device pose analyzer (MlKitPoseAnalyzer + RepCounter).
 * Reps are only counted with adequate landmark confidence and are user-adjustable.
 */
@Composable
private fun CameraCountRow(ex: ActiveSessionViewModel.ExerciseUi, onSaveObservation: (MovementObservation) -> Unit) {
    var counting by remember { androidx.compose.runtime.mutableStateOf(false) }
    var observation by remember { androidx.compose.runtime.mutableStateOf<MovementObservation?>(null) }

    if (!counting) {
        TapSecondaryButton(
            "Count with camera",
            onClick = { counting = true },
            modifier = Modifier.fillMaxWidth(),
        )
        observation?.let { obs ->
            Spacer(Modifier.height(6.dp))
            QuietNote(
                "Camera observed ${obs.repCount} reps (confidence ${(obs.confidence * 100).roundToInt()}%). " +
                    "Tap a completed set row to adopt camera reps — you stay in control.",
            )
        }
    } else {
        CameraRepCounterSheet(
            exerciseId = ex.exerciseId,
            sessionId = ex.sessionId,
            onClose = { counting = false },
            onObserved = { obs ->
                observation = obs
                onSaveObservation(obs)
                counting = false
            },
        )
    }
}

private fun formatClock(sec: Int): String =
    "%d:%02d".format(sec / 60, sec % 60)
class ActiveSessionViewModel(private val repo: AppRepository, private val sessionId: String) : ViewModel() {

    data class ExerciseUi(
        val blockIndex: Int,
        val sessionId: String,
        val exerciseId: String,
        val name: String,
        val instructions: String,
        val plannedSets: Int,
        val setsDone: Int,
        val reps: String,
        val rpeTarget: Double?,
        val restSec: Int,
        val currentReps: Int,
        val currentLoad: Double,
        val poseSupported: Boolean,
        val lastPerformance: String?,
    )

    data class UiState(
        val title: String = "Workout",
        val elapsedSec: Int = 0,
        val restRemaining: Int = 0,
        val restTotal: Int = 0,
        val exerciseUi: List<ExerciseUi> = emptyList(),
        val sets: List<SetLog> = emptyList(),
        val showSummary: Boolean = false,
        val summary: Summary? = null,
        val finishing: Boolean = false,
    ) {
        data class Summary(
            val durationMin: Double,
            val volumeKg: Double,
            val sets: Int,
            val kcalLow: Double,
            val kcalHigh: Double,
        )
    }

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state
    private var session: TrainingSession? = null
    private var blocks: List<com.tapovya.app.core.model.TemplateBlock> = emptyList()

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        session = repo.sessionById(sessionId) ?: return
        val s = session!!
        blocks = Catalog.templates.find { it.id == s.templateId }?.blocks ?: defaultBlocks(s.mode)
        val existing = repo.setsFor(sessionId)
        _state.value = _state.value.copy(
            title = s.title,
            elapsedSec = ((System.currentTimeMillis() - s.startedAtEpochMs) / 1000).toInt(),
            sets = existing,
            exerciseUi = blocks.mapIndexed { i, b ->
                val ex = Catalog.exerciseById(b.exerciseId)
                val done = existing.count { it.exerciseId == b.exerciseId }
                val last = existing.lastOrNull { it.exerciseId == b.exerciseId }
                val lastForExercise = repo.lastSetsFor(b.exerciseId).maxByOrNull { it.setIndex }
                ExerciseUi(
                    blockIndex = i,
                    sessionId = sessionId,
                    exerciseId = b.exerciseId,
                    name = ex?.name ?: b.exerciseId,
                    instructions = ex?.instructions.orEmpty(),
                    plannedSets = b.sets,
                    setsDone = done,
                    reps = b.reps,
                    rpeTarget = b.rpeTarget,
                    restSec = b.restSec,
                    currentReps = b.reps.removeSuffix("s").split("-").first().toIntOrNull() ?: 10,
                    currentLoad = lastForExercise?.loadKg ?: 0.0,
                    poseSupported = ex?.poseSupported == true,
                    lastPerformance = lastForExercise?.let { "Last time: ${it.reps} reps @ ${it.loadKg} kg" }
                        ?: "First time with this movement",
                )
            },
        )
    }

    private fun defaultBlocks(mode: String): List<com.tapovya.app.core.model.TemplateBlock> =
        Catalog.templates.find { it.mode == mode }?.blocks
            ?: Catalog.templates.first().blocks

    fun tick() {
        val s = session ?: return
        _state.value = _state.value.copy(
            elapsedSec = ((System.currentTimeMillis() - s.startedAtEpochMs) / 1000).toInt(),
        )
    }

    fun adjustReps(blockIndex: Int, delta: Int) = updateExercise(blockIndex) {
        it.copy(currentReps = (it.currentReps + delta).coerceAtLeast(0))
    }

    fun adjustLoad(blockIndex: Int, delta: Double) = updateExercise(blockIndex) {
        it.copy(currentLoad = (it.currentLoad + delta).coerceAtLeast(0.0))
    }

    private fun updateExercise(blockIndex: Int, transform: (ExerciseUi) -> ExerciseUi) {
        _state.value = _state.value.copy(
            exerciseUi = _state.value.exerciseUi.map { if (it.blockIndex == blockIndex) transform(it) else it },
        )
    }

    fun logSet(blockIndex: Int) {
        val ex = _state.value.exerciseUi.getOrNull(blockIndex) ?: return
        viewModelScope.launch {
            val set = SetLog(
                id = repo.newId(),
                sessionId = sessionId,
                exerciseId = ex.exerciseId,
                setIndex = ex.setsDone,
                reps = ex.currentReps,
                loadKg = ex.currentLoad,
                rpe = ex.rpeTarget,
                restSec = ex.restSec,
                completedAtEpochMs = System.currentTimeMillis(),
                source = "manual",
            )
            repo.upsertSets(listOf(set))
            _state.value = _state.value.copy(sets = _state.value.sets + set)
            updateExercise(blockIndex) { it.copy(setsDone = it.setsDone + 1) }
        }
    }

    fun saveObservation(obs: MovementObservation) {
        viewModelScope.launch { repo.upsertObservation(obs) }
    }

    fun startRest(sec: Int) {
        if (sec <= 0) return
        _state.value = _state.value.copy(restRemaining = sec, restTotal = sec)
        restJob?.cancel()
        restJob = viewModelScope.launch {
            while (_state.value.restRemaining > 0) {
                delay(1000)
                _state.value = _state.value.copy(restRemaining = (_state.value.restRemaining - 1).coerceAtLeast(0))
            }
        }
    }

    fun skipRest() {
        restJob?.cancel()
        _state.value = _state.value.copy(restRemaining = 0)
    }

    private var restJob: Job? = null

    fun finish() {
        if (_state.value.finishing || session?.status != "active") return
        _state.value = _state.value.copy(finishing = true)
        viewModelScope.launch {
            val s = session ?: return@launch
            val sets = _state.value.sets
            val mets = sets.map { Catalog.exerciseById(it.exerciseId)?.met ?: 5.0 }
            val weight = repo.profileWeightKg()?.takeIf { it > 0 } ?: 70.0
            val finished = s.copy(
                endedAtEpochMs = System.currentTimeMillis(),
                status = "completed",
            )
            val totals = WorkoutMath.finalize(finished, sets, mets, weight)
            repo.upsertSession(totals)
            _state.value = _state.value.copy(
                showSummary = true,
                summary = UiState.Summary(
                    durationMin = totals.durationMin,
                    volumeKg = totals.totalVolumeKg,
                    sets = sets.size,
                    kcalLow = totals.energyKcalLow ?: 0.0,
                    kcalHigh = totals.energyKcalHigh ?: 0.0,
                ),
            )
            session = totals
        }
    }

    fun dismissSummary() {
        _state.value = _state.value.copy(showSummary = false)
    }

    fun abandon(onDone: () -> Unit) {
        viewModelScope.launch {
            session?.let {
                repo.upsertSession(it.copy(status = "abandoned", endedAtEpochMs = System.currentTimeMillis()))
            }
            onDone()
        }
    }

    companion object {
        fun factory(repo: AppRepository, sessionId: String) =
            object : androidx.lifecycle.ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    ActiveSessionViewModel(repo, sessionId) as T
            }
    }
}

@Composable
private fun SessionSummaryDialog(state: ActiveSessionViewModel.UiState, onDismiss: () -> Unit) {
    val s = state.summary ?: return
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        title = { Text("Session complete") },
        text = {
            Column {
                Text("${s.durationMin.toInt()} minutes • ${s.sets} sets logged", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(6.dp))
                Text("Total volume: ${s.volumeKg.roundToInt()} kg", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Estimated energy: ${s.kcalLow.roundToInt()}–${s.kcalHigh.roundToInt()} kcal",
                    style = MaterialTheme.typography.bodyMedium,
                )
                QuietNote(
                    "Energy is a MET-formula estimate for population averages — not a measurement of your body.",
                )
            }
        },
    )
}
