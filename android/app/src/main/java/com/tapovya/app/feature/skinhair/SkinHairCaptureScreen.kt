package com.tapovya.app.feature.skinhair

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.tapovya.app.core.data.repo.AppRepository
import com.tapovya.app.core.model.SkinHairEntry
import com.tapovya.app.core.ui.CameraCaptureScreen
import com.tapovya.app.core.ui.QuietNote
import com.tapovya.app.core.ui.SectionHeader
import com.tapovya.app.core.ui.TapPrimaryButton
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/**
 * Guided skin/hair capture: framing + lighting guidance before the shot, then
 * metadata (lighting, angle, notes, routine, concerns). No-photo entry is allowed too.
 */
@Composable
fun SkinHairCaptureScreen(journalType: String, onDone: () -> Unit) {
    val repo = koinInject<AppRepository>()
    var capturedPath by remember { mutableStateOf<String?>(null) }
    var entrySaved by remember { mutableStateOf(false) }
    val latestCapturedPath by rememberUpdatedState(capturedPath)
    val latestEntrySaved by rememberUpdatedState(entrySaved)
    DisposableEffect(Unit) {
        onDispose {
            if (!latestEntrySaved) latestCapturedPath?.takeIf { it.isNotBlank() }?.let(repo::deleteLocalPhoto)
        }
    }
    var lighting by remember { mutableStateOf("") }
    var angle by remember { mutableStateOf("front-facing") }
    var notes by remember { mutableStateOf("") }
    var routine by remember { mutableStateOf("") }
    var concern by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        if (capturedPath == null) {
            CameraCaptureScreen(
                title = if (journalType == "skin") "Skin journal" else "Hair journal",
                guideText = if (journalType == "skin") "Face the light, fill the frame" else "Part hair, expose the scalp area",
                manualFallbackLabel = "Add a text-only entry",
                onManualFallback = { capturedPath = "" }, // text-only entry
                onImageCaptured = { file -> capturedPath = file.absolutePath },
                newPhotoFile = { repo.newPhotoFile("skinhair") },
            )
        } else {
            Text(
                if (journalType == "skin") "Skin entry details" else "Hair entry details",
                style = MaterialTheme.typography.headlineMedium,
            )
            QuietNote("Details make comparisons useful later — lighting is the biggest variable.")

            Spacer(Modifier.height(16.dp))
            SectionHeader("Lighting conditions")
            OutlinedTextField(
                value = lighting,
                onValueChange = { lighting = it },
                label = { Text("e.g. evening lamp, left side") },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            SectionHeader("Angle")
            OutlinedTextField(
                value = angle,
                onValueChange = { angle = it },
                label = { Text("e.g. front-facing") },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            SectionHeader("Notes")
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("How does it feel? What changed?") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            SectionHeader("Routine today")
            OutlinedTextField(
                value = routine,
                onValueChange = { routine = it },
                label = { Text("e.g. cleanser, moisturizer, spf") },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            SectionHeader("Self-reported concerns")
            OutlinedTextField(
                value = concern,
                onValueChange = { concern = it },
                label = { Text("e.g. dryness, oiliness (your own words)") },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(20.dp))
            TapPrimaryButton(
                "Save entry",
                onClick = {
                    val entry = SkinHairEntry(
                        id = repo.newId(),
                        journalType = journalType,
                        capturedAtEpochMs = System.currentTimeMillis(),
                        zone = if (journalType == "hair") "scalp" else "face",
                        photoUri = capturedPath?.takeIf { it.isNotBlank() },
                        lightingNote = lighting.ifBlank { null },
                        angleNote = angle.ifBlank { null },
                        notes = notes.ifBlank { null },
                        routineSteps = routine.split(",").map { it.trim() }.filter { it.isNotBlank() },
                        concernTags = concern.split(",").map { it.trim().lowercase() }.filter { it.isNotBlank() },
                    )
                    scope.launch {
                        repo.upsertEntry(entry)
                        entrySaved = true
                        onDone()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            QuietNote("Photos stay on this device. Deleting an entry deletes its photo.")
        }
    }
}
