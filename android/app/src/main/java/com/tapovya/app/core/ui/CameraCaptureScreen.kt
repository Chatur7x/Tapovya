package com.tapovya.app.core.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview as CameraPreview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.tapovya.app.core.theme.Accent
import java.io.File

/**
 * Shared capture screen: CameraX preview + framing guide + shutter with feedback.
 * Handles: permission denied (with manual fallback), no camera (emulator), capture errors.
 * Photos are written to app-private storage — they never leave the device by default.
 */
@Composable
fun CameraCaptureScreen(
    title: String,
    guideText: String,
    manualFallbackLabel: String = "Enter manually instead",
    onManualFallback: (() -> Unit)? = null,
    onImageCaptured: (File) -> Unit,
    newPhotoFile: () -> File,
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var denied by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPermission = granted
        denied = !granted
    }
    var busy by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(16.dp),
        )

        when {
            !hasPermission -> {
                Column(
                    Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        if (denied) "Camera permission was declined" else "Camera permission needed",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    QuietNote(
                        "The camera is used only on capture screens (meals, product labels, skin & hair, form checks). " +
                            "Photos stay on your device unless you separately enable cloud analysis in Settings.",
                    )
                    Spacer(Modifier.height(16.dp))
                    if (!denied) {
                        TapPrimaryButton("Allow camera", onClick = { launcher.launch(Manifest.permission.CAMERA) })
                    }
                    if (onManualFallback != null) {
                        Spacer(Modifier.height(8.dp))
                        TapSecondaryButton(manualFallbackLabel, onClick = onManualFallback)
                    }
                }
            }
            else -> {
                val imageCapture = remember { ImageCapture.Builder().build() }
                Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp)) {
                    val lifecycleOwner = LocalLifecycleOwner.current
                    val previewView = remember { PreviewView(context) }

                    AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
                    DisposableEffect(Unit) {
                        var provider: ProcessCameraProvider? = null
                        val future = ProcessCameraProvider.getInstance(context)
                        future.addListener({
                            runCatching {
                                provider = future.get()
                                val preview = CameraPreview.Builder().build().also {
                                    it.setSurfaceProvider(previewView.surfaceProvider)
                                }
                                provider?.unbindAll()
                                provider?.bindToLifecycle(
                                    lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture,
                                )
                            }
                        }, ContextCompat.getMainExecutor(context))
                        onDispose { runCatching { provider?.unbindAll() } }
                    }

                    // Framing guide — restrained corner brackets
                    Canvas(Modifier.fillMaxSize()) {
                        val inset = 36.dp.toPx()
                        val len = 42.dp.toPx()
                        val stroke = 2.dp.toPx()
                        val w = size.width
                        val h = size.height
                        fun corners() = listOf(
                            Offset(inset, inset) to listOf(Offset(1f, 0f), Offset(0f, 1f)),
                            Offset(w - inset, inset) to listOf(Offset(-1f, 0f), Offset(0f, 1f)),
                            Offset(inset, h - inset) to listOf(Offset(1f, 0f), Offset(0f, -1f)),
                            Offset(w - inset, h - inset) to listOf(Offset(-1f, 0f), Offset(0f, -1f)),
                        )
                        corners().forEach { (corner, dirs) ->
                            dirs.forEach { dir ->
                                drawLine(
                                    color = Accent.copy(alpha = 0.85f),
                                    start = corner,
                                    end = Offset(corner.x + dir.x * len, corner.y + dir.y * len),
                                    strokeWidth = stroke,
                                    cap = StrokeCap.Round,
                                )
                            }
                        }
                    }
                    Text(
                        guideText,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.92f),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 20.dp)
                            .background(Color.Black.copy(alpha = 0.45f), MaterialTheme.shapes.extraSmall)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }

                Row(
                    Modifier.fillMaxWidth().padding(20.dp),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Surface(
                        onClick = {
                            if (busy) return@Surface
                            busy = true
                            val file = newPhotoFile()
                            val options = ImageCapture.OutputFileOptions.Builder(file).build()
                            imageCaptureAsync(context, imageCapture, options, file,
                                onSuccess = { busy = false; onImageCaptured(file) },
                                onError = { busy = false },
                            )
                        },
                        shape = CircleShape,
                        color = if (busy) MaterialTheme.colorScheme.surfaceVariant else Accent,
                        modifier = Modifier
                            .size(72.dp)
                            .semantics { contentDescription = "Take photo" },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                Modifier
                                    .size(56.dp)
                                    .border(3.dp, MaterialTheme.colorScheme.background, CircleShape)
                                    .background(Color.Transparent, CircleShape),
                            )
                        }
                    }
                }
                if (onManualFallback != null) {
                    TapSecondaryButton(
                        manualFallbackLabel,
                        onClick = onManualFallback,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp).fillMaxWidth(),
                    )
                }
            }
        }
    }
}

private fun imageCaptureAsync(
    context: android.content.Context,
    imageCapture: ImageCapture,
    options: ImageCapture.OutputFileOptions,
    file: File,
    onSuccess: () -> Unit,
    onError: () -> Unit,
) {
    imageCapture.takePicture(
        options,
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) = onSuccess()
            override fun onError(exception: ImageCaptureException) = onError()
        },
    )
}
