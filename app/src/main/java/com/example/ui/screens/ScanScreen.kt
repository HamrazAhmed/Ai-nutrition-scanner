package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.ui.components.AppBottomNavigation
import com.example.ui.theme.Emerald40
import com.example.ui.util.SampleProducts
import com.example.ui.viewmodel.AppViewModel
import com.example.ui.viewmodel.ScanUiState
import com.example.ui.viewmodel.Screen
import com.example.util.BarcodeScannerUtil
import java.io.InputStream
import java.util.concurrent.Executors

enum class ScanMode {
    BARCODE,
    NUTRITION_LABEL,
    INGREDIENTS
}

@Composable
fun ScanScreen(viewModel: AppViewModel) {
    val context = LocalContext.current
    val scanState by viewModel.scanState.collectAsState()

    var selectedMode by remember { mutableStateOf(ScanMode.BARCODE) }
    var hasCameraPermission by remember { mutableStateOf(false) }
    var isFlashOn by remember { mutableStateOf(false) }
    var imageCapture: ImageCapture? by remember { mutableStateOf(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    // Gallery Picker
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val bitmap = uriToBitmap(context, uri)
            if (bitmap != null) {
                when (selectedMode) {
                    ScanMode.BARCODE -> {
                        val barcode = BarcodeScannerUtil.decodeBarcodeWithZxing(bitmap)
                        if (barcode != null) {
                            viewModel.handleBarcodeDetected(barcode)
                        } else {
                            viewModel.handleLabelCaptured(bitmap)
                        }
                    }
                    ScanMode.NUTRITION_LABEL -> viewModel.handleLabelCaptured(bitmap)
                    ScanMode.INGREDIENTS -> viewModel.handleIngredientsCaptured(bitmap)
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Camera Preview or Fallback
        if (hasCameraPermission) {
            CameraPreviewView(
                onImageCaptureReady = { capture -> imageCapture = capture },
                isFlashOn = isFlashOn
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text(
                        text = "Camera Permission Required",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Camera access allows real-time barcode, nutrition label, and ingredient scanning.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                        modifier = Modifier.testTag("grant_camera_permission_button")
                    ) {
                        Text("Grant Permission")
                    }
                }
            }
        }

        // Darkened Scan Frame Overlay
        ScanFrameOverlay(mode = selectedMode)

        // Top Controls: Mode Tabs & Flash / Cancel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 40.dp, start = 16.dp, end = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { viewModel.navigateBack() },
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.4f), CircleShape)
                        .testTag("scan_cancel_button")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.Black.copy(alpha = 0.5f)
                ) {
                    Row(modifier = Modifier.padding(4.dp)) {
                        ScanModeTab(
                            title = "Barcode",
                            isSelected = selectedMode == ScanMode.BARCODE,
                            onClick = { selectedMode = ScanMode.BARCODE }
                        )
                        ScanModeTab(
                            title = "Label",
                            isSelected = selectedMode == ScanMode.NUTRITION_LABEL,
                            onClick = { selectedMode = ScanMode.NUTRITION_LABEL }
                        )
                        ScanModeTab(
                            title = "Ingredients",
                            isSelected = selectedMode == ScanMode.INGREDIENTS,
                            onClick = { selectedMode = ScanMode.INGREDIENTS }
                        )
                    }
                }

                IconButton(
                    onClick = { isFlashOn = !isFlashOn },
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.4f), CircleShape)
                        .testTag("flash_toggle_button")
                ) {
                    Icon(
                        imageVector = if (isFlashOn) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                        contentDescription = "Flash",
                        tint = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Guidance instruction pill
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.6f)
                ) {
                    Text(
                        text = when (selectedMode) {
                            ScanMode.BARCODE -> "Align barcode inside frame"
                            ScanMode.NUTRITION_LABEL -> "Place nutrition facts table inside frame"
                            ScanMode.INGREDIENTS -> "Place ingredients list inside frame"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Bottom Controls: Shutter, Gallery, Demo Samples
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(bottom = 30.dp, start = 20.dp, end = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Demo Barcode / Label Presets for emulator convenience
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Black.copy(alpha = 0.6f),
                    modifier = Modifier.clickable {
                        // Quick demo barcode or label test
                        when (selectedMode) {
                            ScanMode.BARCODE -> {
                                val sample = SampleProducts.getSampleBarcode()
                                viewModel.handleBarcodeDetected(sample)
                            }
                            ScanMode.NUTRITION_LABEL -> {
                                val sampleBitmap = SampleProducts.createSampleNutritionBitmap()
                                viewModel.handleLabelCaptured(sampleBitmap)
                            }
                            ScanMode.INGREDIENTS -> {
                                val sampleBitmap = SampleProducts.createSampleIngredientsBitmap()
                                viewModel.handleIngredientsCaptured(sampleBitmap)
                            }
                        }
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.QrCodeScanner,
                            contentDescription = null,
                            tint = Emerald40,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Test with sample product",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Gallery picker button
                IconButton(
                    onClick = { galleryLauncher.launch("image/*") },
                    modifier = Modifier
                        .size(50.dp)
                        .background(Color.White.copy(alpha = 0.25f), CircleShape)
                        .testTag("gallery_picker_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhotoLibrary,
                        contentDescription = "Upload from Gallery",
                        tint = Color.White
                    )
                }

                // Shutter Capture Button
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable {
                            val capture = imageCapture
                            if (capture != null) {
                                capturePhoto(context, capture) { bitmap ->
                                    if (bitmap != null) {
                                        when (selectedMode) {
                                            ScanMode.BARCODE -> {
                                                val barcode = BarcodeScannerUtil.decodeBarcodeWithZxing(bitmap)
                                                if (barcode != null) {
                                                    viewModel.handleBarcodeDetected(barcode)
                                                } else {
                                                    viewModel.handleLabelCaptured(bitmap)
                                                }
                                            }
                                            ScanMode.NUTRITION_LABEL -> viewModel.handleLabelCaptured(bitmap)
                                            ScanMode.INGREDIENTS -> viewModel.handleIngredientsCaptured(bitmap)
                                        }
                                    }
                                }
                            } else {
                                // Fallback mock capture for testing
                                val bitmap = SampleProducts.createSampleNutritionBitmap()
                                viewModel.handleLabelCaptured(bitmap)
                            }
                        }
                        .testTag("capture_shutter_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .border(3.dp, Color.Black.copy(alpha = 0.2f), CircleShape)
                            .background(Emerald40)
                    )
                }

                // Manual Entry Shortcut
                IconButton(
                    onClick = { viewModel.navigateTo(Screen.ManualEntry) },
                    modifier = Modifier
                        .size(50.dp)
                        .background(Color.White.copy(alpha = 0.25f), CircleShape)
                        .testTag("manual_entry_shortcut_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.EditNote,
                        contentDescription = "Enter Manually",
                        tint = Color.White
                    )
                }
            }
        }

        // Processing Loading Overlay
        if (scanState is ScanUiState.Processing) {
            val message = (scanState as ScanUiState.Processing).message
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Analyzing...",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Barcode Not Found Dialog (PRD Section 13)
        if (scanState is ScanUiState.BarcodeNotFound) {
            val barcode = (scanState as ScanUiState.BarcodeNotFound).barcode
            AlertDialog(
                onDismissRequest = { viewModel.resetScanState() },
                title = { Text("Product Not Found") },
                text = {
                    Text("We couldn't find a product for barcode ($barcode). Never fabricate data—try scanning the nutrition label or ingredient list instead.")
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.resetScanState()
                            selectedMode = ScanMode.NUTRITION_LABEL
                        },
                        modifier = Modifier.testTag("dialog_scan_label_button")
                    ) {
                        Text("Scan Nutrition Label")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            viewModel.resetScanState()
                            viewModel.navigateTo(Screen.ManualEntry)
                        },
                        modifier = Modifier.testTag("dialog_manual_entry_button")
                    ) {
                        Text("Enter Manually")
                    }
                }
            )
        }

        // Generic Scan Error Dialog
        if (scanState is ScanUiState.Error) {
            val err = (scanState as ScanUiState.Error).message
            AlertDialog(
                onDismissRequest = { viewModel.resetScanState() },
                title = { Text("Scan Note") },
                text = { Text(err) },
                confirmButton = {
                    Button(onClick = { viewModel.resetScanState() }) {
                        Text("Try Again")
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        viewModel.resetScanState()
                        viewModel.navigateTo(Screen.ManualEntry)
                    }) {
                        Text("Enter Manually")
                    }
                }
            )
        }
    }
}

@Composable
private fun ScanModeTab(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (isSelected) Emerald40 else Color.Transparent)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.7f)
        )
    }
}

@Composable
private fun CameraPreviewView(
    onImageCaptureReady: (ImageCapture) -> Unit,
    isFlashOn: Boolean
) {
    val context = LocalContext.current
    AndroidView(
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)

            cameraProviderFuture.addListener({
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }

                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setFlashMode(if (isFlashOn) ImageCapture.FLASH_MODE_ON else ImageCapture.FLASH_MODE_OFF)
                    .build()

                val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

                try {
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        ctx as androidx.lifecycle.LifecycleOwner,
                        cameraSelector,
                        preview,
                        capture
                    )
                    onImageCaptureReady(capture)
                } catch (e: Exception) {
                    // Camera binding failure fallback
                }
            }, ContextCompat.getMainExecutor(ctx))

            previewView
        },
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
private fun ScanFrameOverlay(mode: ScanMode) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val frameWidth = size.width * 0.8f
        val frameHeight = when (mode) {
            ScanMode.BARCODE -> size.width * 0.45f
            ScanMode.NUTRITION_LABEL -> size.height * 0.55f
            ScanMode.INGREDIENTS -> size.height * 0.50f
        }
        val left = (size.width - frameWidth) / 2f
        val top = (size.height - frameHeight) / 2.3f

        // Draw green corner borders
        drawRoundRect(
            color = Emerald40,
            topLeft = Offset(left, top),
            size = Size(frameWidth, frameHeight),
            cornerRadius = CornerRadius(20f, 20f),
            style = Stroke(width = 6f)
        )
    }
}

private fun capturePhoto(context: Context, imageCapture: ImageCapture, onCaptured: (Bitmap?) -> Unit) {
    val executor = Executors.newSingleThreadExecutor()
    val file = java.io.File.createTempFile("scan_", ".jpg", context.cacheDir)
    val outputOptions = ImageCapture.OutputFileOptions.Builder(file).build()

    imageCapture.takePicture(
        outputOptions,
        executor,
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                val bitmap = BitmapFactory.decodeFile(file.absolutePath)
                ContextCompat.getMainExecutor(context).execute {
                    onCaptured(bitmap)
                    file.delete()
                }
            }

            override fun onError(exception: ImageCaptureException) {
                ContextCompat.getMainExecutor(context).execute {
                    onCaptured(null)
                }
            }
        }
    )
}

private fun uriToBitmap(context: Context, uri: Uri): Bitmap? {
    return try {
        val inputStream: InputStream? = context.contentResolver.openInputStream(uri)
        BitmapFactory.decodeStream(inputStream)
    } catch (e: Exception) {
        null
    }
}
