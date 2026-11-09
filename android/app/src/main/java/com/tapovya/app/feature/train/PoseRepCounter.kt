package com.tapovya.app.feature.train

import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseLandmark
import com.tapovya.app.core.data.repo.AppRepository
import com.tapovya.app.core.logic.RepCounter
import com.tapovya.app.core.model.MovementObservation
import com.tapovya.app.core.ui.QuietNote
import com.tapovya.app.core.ui.TapPrimaryButton
import com.tapovya.app.core.ui.TapSecondaryButton
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * On-device pose-based rep counting.
 *
 * Movement set (explicitly supported): bodyweight squat, push-up, bicep curl.
 * Pipeline: ML Kit Pose (on-device) -> joint angle -> RepCounter (hysteresis +
 * confidence gating). Reps only count while landmark visibility is adequate;
 * the user can always adjust or log manually. Nothing here is "verification".
 */
object PoseRepAnalyzer {

    data class Frame(val angleDeg: Double, val confidence: Double, val cue: String)

    fun analyze(pose: Pose, exerciseId: String): Frame? {
        val (a, b, c) = when (exerciseId) {
            "bodyweight_squat" -> Triple(PoseLandmark.LEFT_HIP, PoseLandmark.LEFT_KNEE, PoseLandmark.LEFT_ANKLE)
            "push_up" -> Triple(PoseLandmark.LEFT_SHOULDER, PoseLandmark.LEFT_ELBOW, PoseLandmark.LEFT_WRIST)
            "bicep_curl" -> Triple(PoseLandmark.LEFT_SHOULDER, PoseLandmark.LEFT_ELBOW, PoseLandmark.LEFT_WRIST)
            else -> return null
        }
        val la = pose.getPoseLandmark(a) ?: return null
        val lb = pose.getPoseLandmark(b) ?: return null
        val lc = pose.getPoseLandmark(c) ?: return null
        val confidence = minOf(la.inFrameLikelihood, lb.inFrameLikelihood, lc.inFrameLikelihood).toDouble()
        val angle = jointAngle(
            Triple(la.position.x.toDouble(), la.position.y.toDouble(), 0.0),
            Triple(lb.position.x.toDouble(), lb.position.y.toDouble(), 0.0),
            Triple(lc.position.x.toDouble(), lc.position.y.toDouble(), 0.0),
        )
        val cue = when {
            confidence < 0.6 -> "Move so your whole body is visible"
            angle < if (exerciseId == "bicep_curl") 60 else 100 -> "Good depth — now extend"
            else -> "Keep going"
        }
        return Frame(angle, confidence, cue)
    }

    /** Interior angle at point b (degrees), 2D projected. */
    fun jointAngle(a: Triple<Double, Double, Double>, b: Triple<Double, Double, Double>, c: Triple<Double, Double, Double>): Double {
        val abx = a.first - b.first
        val aby = a.second - b.second
        val cbx = c.first - b.first
        val cby = c.second - b.second
        val dot = abx * cbx + aby * cby
        val magAb = sqrt(abx * abx + aby * aby)
        val magCb = sqrt(cbx * cbx + cby * cby)
        if (magAb == 0.0 || magCb == 0.0) return 180.0
        val cos = (dot / (magAb * magCb)).coerceIn(-1.0, 1.0)
        return Math.toDegrees(atan2(sqrt((1 - cos * cos).coerceAtLeast(0.0)), cos))
    }
}

/**
 * Full-screen counting sheet: camera + live rep count + guidance cue + save/discard.
 * Degrades gracefully: if pose detection is unavailable or the camera fails, the
 * user simply logs manually.
 */
@Composable
@androidx.annotation.OptIn(markerClass = [androidx.camera.core.ExperimentalGetImage::class])
fun CameraRepCounterSheet(
    exerciseId: String,
    sessionId: String,
    onClose: () -> Unit,
    onObserved: (MovementObservation) -> Unit,
) {
    val repo = org.koin.compose.koinInject<AppRepository>()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var reps by remember { mutableIntStateOf(0) }
    var confidence by remember { mutableStateOf(0.0) }
    var cue by remember { mutableStateOf("Getting into position…") }
    var tracking by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableIntStateOf(0) }
    val counter = remember { RepCounter.forExercise(exerciseId) }
    val startedAt = remember { System.currentTimeMillis() }
    val poseDetector = remember {
        com.google.mlkit.vision.pose.PoseDetection.getClient(
            com.google.mlkit.vision.pose.defaults.PoseDetectorOptions.Builder()
                .setDetectorMode(com.google.mlkit.vision.pose.defaults.PoseDetectorOptions.SINGLE_IMAGE_MODE)
                .build(),
        )
    }
    DisposableEffect(poseDetector) { onDispose { poseDetector.close() } }

    // elapsed ticker
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            elapsedSec = ((System.currentTimeMillis() - startedAt) / 1000).toInt()
            kotlinx.coroutines.delay(1000)
        }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(16.dp)) {
                AndroidView(
                    factory = { ctx ->
                        val previewView = PreviewView(ctx)
                        val executor = ContextCompat.getMainExecutor(ctx)
                        val future = ProcessCameraProvider.getInstance(ctx)
                        future.addListener({
                            runCatching {
                                val provider = future.get()
                                val preview = Preview.Builder().build().also {
                                    it.setSurfaceProvider(previewView.surfaceProvider)
                                }
                                val analysis = ImageAnalysis.Builder()
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()
                                analysis.setAnalyzer(executor) { imageProxy ->
                                    val mediaImage = imageProxy.image
                                    if (mediaImage != null && counter != null) {
                                        val input = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                                        poseDetector.process(input)
                                            .addOnSuccessListener { pose ->
                                                PoseRepAnalyzer.analyze(pose, exerciseId)?.let { frame ->
                                                    confidence = frame.confidence
                                                    cue = frame.cue
                                                    counter.onSample(frame.angleDeg, frame.confidence)?.let { event ->
                                                        if (event is RepCounter.Event.RepCompleted) {
                                                            reps = event.count
                                                        }
                                                    }
                                                }
                                            }
                                            .addOnCompleteListener { imageProxy.close() }
                                    } else {
                                        imageProxy.close()
                                    }
                                }
                                provider.unbindAll()
                                provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                                tracking = true
                            }
                        }, executor)
                        previewView
                    },
                    modifier = Modifier.fillMaxSize(),
                )
                Column(Modifier.align(Alignment.TopCenter).padding(top = 12.dp)) {
                    Text(
                        "$reps reps",
                        style = MaterialTheme.typography.displaySmall,
                        color = androidx.compose.ui.graphics.Color.White,
                    )
                    Text(
                        "$cue • ${"%d:%02d".format(elapsedSec / 60, elapsedSec % 60)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f),
                    )
                }
            }
            Column(Modifier.padding(16.dp)) {
                Row {
                    TapSecondaryButton("-1", onClick = { reps = (reps - 1).coerceAtLeast(0) }, modifier = Modifier.weight(1f))
                    Spacer(Modifier.padding(4.dp))
                    TapSecondaryButton("+1", onClick = { reps += 1 }, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                QuietNote(
                    "Counts only while your landmarks are clearly visible. Adjust with -1/+1 — " +
                        "camera-observed reps are labeled, never called verified.",
                )
                Spacer(Modifier.height(8.dp))
                TapPrimaryButton(
                    "Save observation",
                    onClick = {
                        val obs = MovementObservation(
                            id = repo.newId(),
                            sessionId = sessionId,
                            exerciseId = exerciseId,
                            repCount = reps,
                            confidence = confidence,
                            method = "pose_angle",
                            durationSec = elapsedSec.toDouble(),
                            notes = null,
                        )
                        onObserved(obs)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) {
                    Text("Cancel — I'll log manually")
                }
            }
        }
    }
}
