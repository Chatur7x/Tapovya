package com.tapovya.app.feature.skinhair

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.rememberAsyncImagePainter
import com.tapovya.app.core.ai.CoachService
import com.tapovya.app.core.data.repo.AppRepository
import com.tapovya.app.core.model.SkinHairEntry
import com.tapovya.app.core.ui.QuietNote
import com.tapovya.app.core.ui.SectionHeader
import com.tapovya.app.core.ui.TapCard
import com.tapovya.app.core.ui.TopBarScaffold
import com.tapovya.app.core.theme.Accent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Side-by-side / slider comparison. The slider tracks the finger directly (1:1),
 * with a still-frame side-by-side alternative. The comparison NEVER claims
 * measured change — the uncertainty note is part of the screen.
 */
@Composable
fun CompareScreen(journalType: String, onBack: () -> Unit) {
    val repo = koinInject<AppRepository>()
    val vm: CompareViewModel = viewModel(factory = CompareViewModel.factory(repo, journalType))
    val state by vm.state.collectAsState()
    val photos = state.entries.filter { it.photoUri != null }

    TopBarScaffold(title = if (journalType == "skin") "Compare skin" else "Compare hair", onBack = onBack) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            if (photos.size < 2) {
                QuietNote("Need at least two entries with photos to compare. Text-only entries appear below.")
            } else {
                var sliderPos by remember { mutableFloatStateOf(0.5f) }
                var earlierIndex by remember(photos.size) { mutableIntStateOf(photos.lastIndex) }
                val first = photos[earlierIndex]
                val last = photos.first()

                Column {
                    Text(
                        "Slider comparison",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row {
                        TextButton(onClick = { earlierIndex-- }, enabled = earlierIndex > 1) { Text("Newer ›") }
                        TextButton(onClick = { earlierIndex++ }, enabled = earlierIndex < photos.lastIndex) { Text("‹ Older") }
                    }
                    QuietNote("Earlier photo ${earlierIndex + 1} of ${photos.size} compared with your latest photo")
                    Spacer(Modifier.height(8.dp))
                    CompareSlider(
                        first = first,
                        last = last,
                        position = sliderPos,
                        onPosition = { sliderPos = it },
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text(first.dateLabel(), style = MaterialTheme.typography.labelSmall)
                            first.lightingNote?.let { Text("Lighting: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                        Column {
                            Text(last.dateLabel(), style = MaterialTheme.typography.labelSmall)
                            last.lightingNote?.let { Text("Lighting: $it", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Still-frame view",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row {
                        Box(Modifier.weight(1f).height(160.dp).padding(end = 4.dp)) {
                            EntryImage(first, "earlier photo")
                        }
                        Box(Modifier.weight(1f).height(160.dp).padding(start = 4.dp)) {
                            EntryImage(last, "later photo")
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                TapCard {
                    Column {
                        SectionHeader("Journal summary")
                        Text(state.summary, style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(8.dp))
                        QuietNote(
                            "Photos are affected by lighting, angle, and camera differences. " +
                                "This comparison organizes your records — it does not measure or prove any change in skin or hair. " +
                                "For diagnosis or treatment, see a dermatologist.",
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            SectionHeader("All entries")
            state.entries.forEach { e ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Text(e.dateLabel(), style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                    Text(
                        e.notes?.take(60) ?: "—",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun EntryImage(entry: SkinHairEntry, description: String) {
    if (entry.photoUri != null) {
        Image(
            painter = rememberAsyncImagePainter(model = File(entry.photoUri)),
            contentDescription = description,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().clip(MaterialTheme.shapes.small),
        )
    } else {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small))
    }
}

/** 1:1 finger-tracked slider: left = first entry, right = last. */
@Composable
private fun CompareSlider(first: SkinHairEntry, last: SkinHairEntry, position: Float, onPosition: (Float) -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(300.dp)
            .clip(MaterialTheme.shapes.medium)
            .clipToBounds()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, dragAmount ->
                    change.consume()
                    onPosition((position + dragAmount / size.width).coerceIn(0f, 1f))
                }
            }
            .semantics { contentDescription = "Comparison slider between earlier and later photos" },
    ) {
        // Right (later) photo as the base
        if (last.photoUri != null) {
            Image(
                painter = rememberAsyncImagePainter(model = File(last.photoUri)),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        // Left (earlier) photo clipped by slider
        androidx.compose.foundation.layout.BoxWithConstraints {
            val clipWidth = maxWidth * position
            Box(Modifier.fillMaxSize()) {
                if (first.photoUri != null) {
                    Image(
                        painter = rememberAsyncImagePainter(model = File(first.photoUri)),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
                Canvas(Modifier.fillMaxSize()) {
                    // Cover the area right of the divider with the surface color
                    drawRect(
                        color = Color(0xFF121313),
                        topLeft = Offset(clipWidth.toPx(), 0f),
                        size = androidx.compose.ui.geometry.Size(size.width - clipWidth.toPx(), size.height),
                    )
                    drawLine(
                        color = Accent,
                        start = Offset(clipWidth.toPx(), 0f),
                        end = Offset(clipWidth.toPx(), size.height),
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}

private fun SkinHairEntry.dateLabel(): String =
    Instant.ofEpochMilli(capturedAtEpochMs).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("MMM d"))

class CompareViewModel(private val repo: AppRepository, journalType: String) : ViewModel() {

    data class UiState(
        val entries: List<SkinHairEntry> = emptyList(),
        val summary: String = "",
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state

    init {
        viewModelScope.launch {
            val all = repo.allSkinHairEntries().filter { it.journalType == journalType }
            val count = all.size
            val spanDays = if (all.size > 1) {
                ((all.maxOf { it.capturedAtEpochMs } - all.minOf { it.capturedAtEpochMs }) / 86_400_000L).toInt()
            } else 0
            val noteCount = all.count { !it.notes.isNullOrBlank() }
            val summary = buildString {
                append("You logged $count ${journalType} entries over $spanDays days")
                if (noteCount > 0) append(", $noteCount with notes")
                append(". Your own notes are the richest data here.")
            }
            _state.value = UiState(entries = all.sortedByDescending { it.capturedAtEpochMs }, summary = summary)
        }
    }

    companion object {
        fun factory(repo: AppRepository, journalType: String) =
            object : androidx.lifecycle.ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T =
                    CompareViewModel(repo, journalType) as T
            }
    }
}
