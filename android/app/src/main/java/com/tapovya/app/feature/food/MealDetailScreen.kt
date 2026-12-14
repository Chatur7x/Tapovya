package com.tapovya.app.feature.food

import androidx.compose.foundation.Image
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.tapovya.app.core.data.repo.AppRepository
import com.tapovya.app.core.model.Meal
import com.tapovya.app.core.ui.QuietNote
import com.tapovya.app.core.ui.SectionHeader
import com.tapovya.app.core.ui.TapCard
import com.tapovya.app.core.ui.TapPrimaryButton
import com.tapovya.app.core.ui.TapSecondaryButton
import com.tapovya.app.core.ui.TopBarScaffold
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable
fun MealDetailScreen(mealId: String, onBack: () -> Unit, onEdit: () -> Unit) {
    val repo = koinInject<AppRepository>()
    val scope = rememberCoroutineScope()
    var meal by remember(mealId) { mutableStateOf<Meal?>(null) }
    var loaded by remember(mealId) { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    LaunchedEffect(mealId) {
        meal = repo.mealById(mealId)
        loaded = true
    }

    TopBarScaffold(title = "Meal", onBack = onBack) {
        val current = meal
        if (current == null) {
            QuietNote(if (loaded) "This meal is no longer available." else "Loading meal…", Modifier.padding(20.dp))
        } else {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
                Text(current.mealType.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.headlineMedium)
                QuietNote(Instant.ofEpochMilli(current.loggedAtEpochMs).atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("EEEE, MMM d • HH:mm")))
                Spacer(Modifier.height(16.dp))
                current.photoUri?.let { path ->
                    Image(
                        painter = rememberAsyncImagePainter(File(path.removePrefix("file://"))),
                        contentDescription = "Meal photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(210.dp),
                    )
                    Spacer(Modifier.height(16.dp))
                }
                TapCard {
                    Column {
                        SectionHeader("What you logged")
                        current.items.forEach { item ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${item.foodName} • ${item.portionG.roundToInt()} g", modifier = Modifier.weight(1f))
                                Text("${item.kcal.roundToInt()} kcal")
                            }
                            QuietNote("P ${item.proteinG.roundToInt()} g  ·  C ${item.carbsG.roundToInt()} g  ·  F ${item.fatG.roundToInt()} g")
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("${current.items.sumOf { it.kcal }.roundToInt()} kcal total", style = MaterialTheme.typography.titleLarge)
                    }
                }
                current.notes?.takeIf { it.isNotBlank() }?.let { notes ->
                    Spacer(Modifier.height(12.dp))
                    TapCard { Column { SectionHeader("Notes"); Text(notes) } }
                }
                Spacer(Modifier.height(16.dp))
                TapPrimaryButton("Correct this meal", onClick = onEdit, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                TapSecondaryButton("Delete meal", onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                QuietNote("Nutrition is an estimate. Correct portions whenever your record needs it.")
            }
        }
    }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete this meal?") },
        text = { Text("The meal and its local photo will be removed from this device.") },
        confirmButton = {
            TextButton(onClick = {
                confirmDelete = false
                scope.launch { repo.deleteMeal(mealId); onBack() }
            }) { Text("Delete") }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Keep") } },
    )
}
