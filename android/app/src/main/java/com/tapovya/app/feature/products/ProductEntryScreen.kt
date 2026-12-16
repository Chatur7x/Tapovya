package com.tapovya.app.feature.products

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import com.tapovya.app.core.ui.QuietNote
import com.tapovya.app.core.ui.SectionHeader
import com.tapovya.app.core.ui.TapPrimaryButton
import com.tapovya.app.core.ui.TapSecondaryButton
import com.tapovya.app.core.ui.TopBarScaffold
import org.koin.compose.koinInject

/**
 * Product entry: three honest paths —
 * 1. Barcode scan (on-device ML Kit barcode detection; manual entry always available)
 * 2. Label photo -> on-device OCR -> editable text (nothing analyzed until you confirm)
 * 3. Type/paste the ingredient list directly
 */
@Composable
fun ProductEntryScreen(
    onResult: (String) -> Unit,
    onBack: () -> Unit,
    onHistory: () -> Unit,
) {
    val vm = org.koin.androidx.compose.koinViewModel<ProductEntryViewModel>()
    val state by vm.state.collectAsState()
    val backFromMode = {
        if (state.mode == ProductEntryViewModel.Mode.TEXT) onBack()
        else vm.switchMode(ProductEntryViewModel.Mode.TEXT)
    }
    BackHandler(enabled = state.mode != ProductEntryViewModel.Mode.TEXT) { backFromMode() }

    TopBarScaffold(title = "Scan product", onBack = backFromMode) {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            TapSecondaryButton("Saved scans", onClick = onHistory, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            when (state.mode) {
                ProductEntryViewModel.Mode.BARCODE -> BarcodeScanner(
                    onDetected = { code -> vm.setBarcode(code) },
                    onManual = { vm.switchMode(ProductEntryViewModel.Mode.TEXT) },
                )
                ProductEntryViewModel.Mode.OCR -> LabelScanner(
                    onText = { text -> vm.appendOcrText(text) },
                    onDone = { vm.switchMode(ProductEntryViewModel.Mode.TEXT) },
                )
                ProductEntryViewModel.Mode.TEXT -> TextEntry(state, vm, onResult)
            }
        }
    }
}

@Composable
@androidx.annotation.OptIn(markerClass = [ExperimentalGetImage::class])
private fun BarcodeScanner(onDetected: (String) -> Unit, onManual: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasPermission = it }
    var detected by remember { mutableStateOf<String?>(null) }
    val barcodeScanner = remember { com.google.mlkit.vision.barcode.BarcodeScanning.getClient() }
    DisposableEffect(barcodeScanner) { onDispose { barcodeScanner.close() } }

    if (!hasPermission) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("Camera permission needed", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            QuietNote("The camera is used only here, to read the barcode. Nothing is uploaded.")
            Spacer(Modifier.height(12.dp))
            TapPrimaryButton("Allow camera", onClick = { launcher.launch(Manifest.permission.CAMERA) })
            Spacer(Modifier.height(8.dp))
            TapSecondaryButton("Type the barcode instead", onClick = onManual)
        }
        return
    }

    Column {
        Box(Modifier.fillMaxWidth().height(320.dp)) {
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
                            analysis.setAnalyzer(executor) { proxy ->
                                val mediaImage = proxy.image
                                if (mediaImage != null) {
                                    val input = InputImage.fromMediaImage(mediaImage, proxy.imageInfo.rotationDegrees)
                                    barcodeScanner.process(input)
                                        .addOnSuccessListener { codes ->
                                            codes.firstOrNull()?.rawValue?.let { code ->
                                                if (detected == null) {
                                                    detected = code
                                                    onDetected(code)
                                                }
                                            }
                                        }
                                        .addOnCompleteListener { proxy.close() }
                                } else {
                                    proxy.close()
                                }
                            }
                            provider.unbindAll()
                            provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                        }
                    }, executor)
                    previewView
                },
                modifier = Modifier.fillMaxSize(),
            )
            if (detected != null) {
                Box(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background.copy(alpha = 0.85f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Barcode detected", style = MaterialTheme.typography.titleMedium)
                        Text(detected ?: "", style = MaterialTheme.typography.headlineSmall)
                        QuietNote("Fill in the ingredient list for a full analysis, or continue with the barcode only.")
                    }
                }
            }
        }
        TextButton(onClick = onManual) { Text("Type barcode or ingredients instead") }
    }
}

@Composable
@androidx.annotation.OptIn(markerClass = [ExperimentalGetImage::class])
private fun LabelScanner(onText: (String) -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasPermission = it }
    var captured by remember { mutableStateOf(false) }
    val textRecognizer = remember {
        com.google.mlkit.vision.text.TextRecognition.getClient(
            com.google.mlkit.vision.text.latin.TextRecognizerOptions.DEFAULT_OPTIONS,
        )
    }
    DisposableEffect(textRecognizer) { onDispose { textRecognizer.close() } }

    if (!hasPermission) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("Camera permission needed", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            QuietNote("OCR runs entirely on your device. The recognized text is shown for you to edit before analysis.")
            Spacer(Modifier.height(12.dp))
            TapPrimaryButton("Allow camera", onClick = { launcher.launch(Manifest.permission.CAMERA) })
            Spacer(Modifier.height(8.dp))
            TapSecondaryButton("Type the ingredients instead", onClick = onDone)
        }
        return
    }

    Column {
        Box(Modifier.fillMaxWidth().height(360.dp)) {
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
                            analysis.setAnalyzer(executor) { proxy ->
                                val mediaImage = proxy.image
                                if (mediaImage != null) {
                                    val input = InputImage.fromMediaImage(mediaImage, proxy.imageInfo.rotationDegrees)
                                    textRecognizer.process(input)
                                        .addOnSuccessListener { result ->
                                            val text = result.text.trim()
                                            if (!captured && text.length > 12) {
                                                captured = true
                                                onText(text)
                                            }
                                        }
                                        .addOnCompleteListener { proxy.close() }
                                } else {
                                    proxy.close()
                                }
                            }
                            provider.unbindAll()
                            provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
                        }
                    }, executor)
                    previewView
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
        QuietNote(
            "Point at the ingredient list. Recognized text appears below — edit it before analyzing. " +
                "OCR runs on-device.",
            modifier = Modifier.padding(vertical = 8.dp),
        )
        TextButton(onClick = onDone) { Text("I've captured enough — edit & analyze") }
    }
}

@Composable
private fun TextEntry(state: ProductEntryViewModel.UiState, vm: ProductEntryViewModel, onResult: (String) -> Unit) {
    Column {
        Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
            TapSecondaryButton("Scan barcode", onClick = { vm.switchMode(ProductEntryViewModel.Mode.BARCODE) }, modifier = Modifier.weight(1f))
            TapSecondaryButton("Scan label (OCR)", onClick = { vm.switchMode(ProductEntryViewModel.Mode.OCR) }, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(16.dp))
        SectionHeader("Barcode")
        OutlinedTextField(
            value = state.barcode,
            onValueChange = vm::setBarcode,
            label = { Text("Barcode number (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        SectionHeader("Product name")
        OutlinedTextField(
            value = state.productName,
            onValueChange = vm::setProductName,
            label = { Text("e.g. Muesli bar (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        SectionHeader("Ingredient list")
        OutlinedTextField(
            value = state.ingredientText,
            onValueChange = vm::setIngredientText,
            label = { Text("Paste, type, or scan the ingredient list") },
            minLines = 4,
            modifier = Modifier.fillMaxWidth(),
        )
        if (state.ocrHint) {
            QuietNote("Text captured from the label photo — edit anything the camera misread.")
        }
        Spacer(Modifier.height(16.dp))
        TapPrimaryButton(
            "Analyze",
            onClick = { vm.analyze(onResult) },
            enabled = state.ingredientText.isNotBlank() || state.barcode.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        QuietNote(
            "Without an ingredient list there's usually no reliable public data — we'll say so instead of guessing. " +
                "No product is ever called \"chemical-free\": everything is chemicals.",
        )
    }
}
