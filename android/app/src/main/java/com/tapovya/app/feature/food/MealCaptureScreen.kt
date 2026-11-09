package com.tapovya.app.feature.food

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.tapovya.app.core.data.repo.AppRepository
import com.tapovya.app.core.ui.CameraCaptureScreen
import org.koin.compose.koinInject
import java.io.File

/** Meal photo capture. Camera-first, manual fallback always one tap away. */
@Composable
fun MealCaptureScreen(
    onCaptured: (String) -> Unit,
    onManual: () -> Unit,
    onBack: () -> Unit,
) {
    val repo = koinInject<AppRepository>()
    var captured by remember { mutableStateOf(false) }

    // Avoid double-navigation on recomposition after capture.
    LaunchedEffect(captured) {
        if (captured) return@LaunchedEffect
    }

    CameraCaptureScreen(
        title = "Log a meal",
        guideText = "Fill the frame with the food",
        manualFallbackLabel = "Add manually instead",
        onManualFallback = onManual,
        onImageCaptured = { file: File ->
            if (!captured) {
                captured = true
                onCaptured(file.absolutePath)
            }
        },
        newPhotoFile = { repo.newPhotoFile("meals") },
    )
}
