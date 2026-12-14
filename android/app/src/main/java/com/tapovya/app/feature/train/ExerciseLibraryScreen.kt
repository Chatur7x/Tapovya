package com.tapovya.app.feature.train

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tapovya.app.core.data.Catalog
import com.tapovya.app.core.ui.Badge
import com.tapovya.app.core.ui.BadgeTone
import com.tapovya.app.core.ui.QuietNote
import com.tapovya.app.core.ui.SectionHeader
import com.tapovya.app.core.ui.TapCard
import com.tapovya.app.core.ui.TopBarScaffold

/** Exercise library: instructions, MET, camera support flags. */
@Composable
fun ExerciseLibraryScreen(onBack: () -> Unit) {
    var mode by remember { mutableStateOf("all") }
    val all = Catalog.exercises
    val filtered = if (mode == "all") all else all.filter { mode in it.modes }

    TopBarScaffold(title = "Exercise library", onBack = onBack) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            SectionHeader(
                "Filter",
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf("all", "gym", "home", "calisthenics", "martial_arts").forEach { m ->
                    Text(
                        m.replace("_", " "),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (mode == m) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .androidClickable2 { mode = m }
                            .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.extraSmall)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(filtered, key = { it.id }) { ex ->
                    TapCard {
                        Column {
                            androidx.compose.foundation.layout.Row {
                                Text(ex.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                if (ex.poseSupported) Badge("camera countable", BadgeTone.INFO)
                            }
                            QuietNote(
                                "${ex.muscleGroups.joinToString(", ")} • ${ex.equipment.replace("_", " ")} • MET ${ex.met}",
                            )
                            if (ex.instructions.isNotBlank()) {
                                Text(
                                    ex.instructions,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun Modifier.androidClickable2(onClick: () -> Unit): Modifier = this.clickable(onClick = onClick)
