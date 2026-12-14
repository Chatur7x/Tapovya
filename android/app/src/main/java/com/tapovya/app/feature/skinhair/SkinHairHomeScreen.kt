package com.tapovya.app.feature.skinhair

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.rememberAsyncImagePainter
import com.tapovya.app.core.data.repo.AppRepository
import com.tapovya.app.core.model.SkinHairEntry
import com.tapovya.app.core.ui.Badge
import com.tapovya.app.core.ui.BadgeTone
import com.tapovya.app.core.ui.QuietNote
import com.tapovya.app.core.ui.SectionHeader
import com.tapovya.app.core.ui.TapCard
import com.tapovya.app.core.ui.TapPrimaryButton
import com.tapovya.app.core.ui.TapSecondaryButton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Skin & hair home: two journals under one roof. Timeline entries, compare entry
 * point, honest framing about lighting/angle, no diagnosis ever.
 */
@Composable
fun SkinHairHomeScreen(
    onCapture: (String) -> Unit,
    onCompare: (String) -> Unit,
    onSettings: () -> Unit,
) {
    val repo = koinInject<AppRepository>()
    val vm: SkinHairViewModel = viewModel(factory = SkinHairViewModel.factory(repo))
    val state by vm.entries.collectAsState()
    var pendingDelete by remember { mutableStateOf<SkinHairEntry?>(null) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Text("Skin & hair", style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(16.dp))
        QuietNote(
            "A photo journal you control. Photos are stored on this device only (cloud upload is a separate, off-by-default consent). " +
                "Lighting and angle affect photos — comparisons organize your records, they don't measure or prove change. " +
                "For diagnosis or treatment, see a dermatologist.",
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TapPrimaryButton("Skin entry", onClick = { onCapture("skin") }, modifier = Modifier.weight(1f))
            TapPrimaryButton("Hair entry", onClick = { onCapture("hair") }, modifier = Modifier.weight(1f))
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            listOf("skin", "hair").forEach { type ->
                val entries = state.filter { it.journalType == type }
                item(key = "header_$type") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SectionHeader("${type} journal (${entries.size})", Modifier.weight(1f))
                        if (entries.size >= 2) {
                            Text(
                                "Compare ›",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clickable { onCompare(type) }
                                    .semantics { contentDescription = "Compare ${type} entries" },
                            )
                        }
                    }
                }
                if (entries.isEmpty()) {
                    item(key = "empty_$type") {
                        QuietNote("No ${type} entries yet. A quick photo with consistent lighting works best.")
                    }
                } else {
                    items(entries, key = { it.id }) { entry ->
                        EntryCard(entry, onDelete = { pendingDelete = entry })
                    }
                }
            }
            item {
                Spacer(Modifier.height(12.dp))
                QuietNote(
                    "Tip: same time of day, same room, same distance. Note your lighting — it's the biggest variable.",
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }
    pendingDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete ${entry.journalType} entry?") },
            text = { Text("This entry and its photo will be removed from this device.") },
            confirmButton = { TextButton(onClick = { vm.delete(entry.id); pendingDelete = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Keep") } },
        )
    }
}

@Composable
private fun EntryCard(entry: SkinHairEntry, onDelete: () -> Unit) {
    TapCard {
        Row {
            if (entry.photoUri != null) {
                Image(
                    painter = rememberAsyncImagePainter(model = File(entry.photoUri)),
                    contentDescription = "${entry.journalType} journal photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(64.dp).clip(MaterialTheme.shapes.small),
                )
                Spacer(Modifier.padding(8.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    Instant.ofEpochMilli(entry.capturedAtEpochMs).atZone(ZoneId.systemDefault())
                        .format(DateTimeFormatter.ofPattern("EEE, MMM d • HH:mm")) + " • ${entry.zone}",
                    style = MaterialTheme.typography.titleSmall,
                )
                if (!entry.notes.isNullOrBlank()) {
                    Text(
                        entry.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                entry.lightingNote?.let {
                    Text(
                        "Lighting: $it",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (entry.concernTags.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        entry.concernTags.forEach { Badge(it, BadgeTone.NEUTRAL) }
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    "Delete",
                    style = MaterialTheme.typography.labelSmall,
                    color = com.tapovya.app.core.theme.Danger,
                    modifier = Modifier
                        .clickable(onClick = onDelete)
                        .semantics { contentDescription = "Delete this entry and its photo" }
                        .padding(4.dp),
                )
            }
        }
    }
}

class SkinHairViewModel(private val repo: AppRepository) : ViewModel() {
    val entries: StateFlow<List<SkinHairEntry>> = repo.skinHairEntriesFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun delete(id: String) {
        viewModelScope.launch { repo.deleteEntry(id) }
    }

    private val _scope = viewModelScope

    companion object {
        fun factory(repo: AppRepository) = object : androidx.lifecycle.ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = SkinHairViewModel(repo) as T
        }
    }
}
