package com.tapovya.app.feature.train

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tapovya.app.core.data.Catalog
import com.tapovya.app.core.data.repo.AppRepository
import com.tapovya.app.core.model.SetLog
import com.tapovya.app.core.model.TrainingSession
import com.tapovya.app.core.ui.QuietNote
import com.tapovya.app.core.ui.SectionHeader
import com.tapovya.app.core.ui.StatBlock
import com.tapovya.app.core.ui.TapCard
import com.tapovya.app.core.ui.TopBarScaffold
import org.koin.compose.koinInject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable
fun SessionDetailScreen(sessionId: String, onBack: () -> Unit) {
    val repo = koinInject<AppRepository>()
    var session by remember(sessionId) { mutableStateOf<TrainingSession?>(null) }
    var sets by remember(sessionId) { mutableStateOf<List<SetLog>>(emptyList()) }
    var loaded by remember(sessionId) { mutableStateOf(false) }
    LaunchedEffect(sessionId) {
        session = repo.sessionById(sessionId)
        sets = repo.setsFor(sessionId)
        loaded = true
    }

    TopBarScaffold(title = "Workout record", onBack = onBack) {
        val current = session
        if (current == null) {
            QuietNote(if (loaded) "This session is no longer available." else "Loading session…", Modifier.padding(20.dp))
        } else {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
                Text(current.title, style = MaterialTheme.typography.headlineMedium)
                QuietNote("${current.mode.replace('_', ' ').replaceFirstChar { it.uppercase() }} • " +
                    Instant.ofEpochMilli(current.startedAtEpochMs).atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("EEE, MMM d • HH:mm")))
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatBlock("TIME", "${current.durationMin.roundToInt()} min", modifier = Modifier.weight(1f))
                    StatBlock("SETS", "${sets.size}", modifier = Modifier.weight(1f))
                    StatBlock("VOLUME", "${current.totalVolumeKg.roundToInt()} kg", modifier = Modifier.weight(1f))
                }
                current.energyKcalLow?.let { low ->
                    Spacer(Modifier.height(10.dp))
                    QuietNote("Estimated energy: ${low.roundToInt()}–${current.energyKcalHigh?.roundToInt() ?: low.roundToInt()} kcal")
                }
                Spacer(Modifier.height(20.dp))
                SectionHeader("Logged sets")
                if (sets.isEmpty()) QuietNote("No sets logged in this session.")
                sets.groupBy { it.exerciseId }.forEach { (exerciseId, exerciseSets) ->
                    TapCard(modifier = Modifier.padding(bottom = 10.dp)) {
                        Column {
                            Text(Catalog.exerciseById(exerciseId)?.name ?: exerciseId, style = MaterialTheme.typography.titleSmall)
                            exerciseSets.forEachIndexed { index, set ->
                                Text("${index + 1}. ${set.reps} reps × ${set.loadKg.roundToInt()} kg" +
                                    (set.rpe?.let { "  ·  RPE ${it.roundToInt()}" } ?: "") +
                                    "  ·  ${set.source.replace('_', ' ')}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(top = 7.dp))
                            }
                        }
                    }
                }
                current.notes?.takeIf { it.isNotBlank() }?.let {
                    Spacer(Modifier.height(10.dp))
                    SectionHeader("Notes")
                    Text(it)
                }
                Spacer(Modifier.height(16.dp))
                QuietNote("Camera observations are estimates; your saved set log is the final record.")
            }
        }
    }
}
