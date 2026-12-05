package com.example.ui

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.LensNormalizedRect
import com.example.model.AppLanguage
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File
import java.util.concurrent.Executors

private const val TAG = "GoogleLensCamera"

@OptIn(ExperimentalGetImage::class)
@Composable
fun GoogleLensCameraOverlay(
    language: AppLanguage,
    autoCropEnabled: Boolean = false,
    onToggleAutoCrop: () -> Unit = {},
    onCapturedUri: (Uri) -> Unit,
    onPickGallery: () -> Unit,
    onOpenSystemCamera: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var flashEnabled by remember { mutableStateOf(false) }
    var isCapturing by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var liveDetectedBoxes by remember { mutableStateOf<List<LensNormalizedRect>>(emptyList()) }
    var liveSnippet by remember { mutableStateOf("") }

    var cameraControlRef by remember { mutableStateOf<Camera?>(null) }
    var imageCaptureRef by remember { mutableStateOf<ImageCapture?>(null) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }

    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
    val liveRecognizer = remember { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { analysisExecutor.shutdown() }
            runCatching { liveRecognizer.close() }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "lens_scan_line")
    val scanLineProgress by infiniteTransition.animateFloat(
        initialValue = 0.15f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scan_line"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (cameraError == null) {
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                        previewViewRef = this

                        val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                        cameraProviderFuture.addListener({
                            try {
                                val provider = cameraProviderFuture.get()
                                val preview = Preview.Builder().build().also {
                                    it.surfaceProvider = this.surfaceProvider
                                }
                                val imageCapture = ImageCapture.Builder()
                                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                    .build()
                                imageCaptureRef = imageCapture

                                var lastAnalyzedMs = 0L
                                val imageAnalysis = ImageAnalysis.Builder()
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .build()
                                imageAnalysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                    val now = SystemClock.elapsedRealtime()
                                    val mediaImage = imageProxy.image
                                    if (mediaImage == null || now - lastAnalyzedMs < 550L) {
                                        imageProxy.close()
                                        return@setAnalyzer
                                    }
                                    lastAnalyzedMs = now
                                    val rotation = imageProxy.imageInfo.rotationDegrees
                                    val rotatedW = if (rotation == 90 || rotation == 270) imageProxy.height else imageProxy.width
                                    val rotatedH = if (rotation == 90 || rotation == 270) imageProxy.width else imageProxy.height
                                    val inputImg = InputImage.fromMediaImage(mediaImage, rotation)

                                    liveRecognizer.process(inputImg)
                                        .addOnSuccessListener { visionText ->
                                            val w = rotatedW.toFloat().coerceAtLeast(1f)
                                            val h = rotatedH.toFloat().coerceAtLeast(1f)
                                            val boxes = visionText.textBlocks.take(18).mapNotNull { blk ->
                                                val r = blk.boundingBox ?: return@mapNotNull null
                                                LensNormalizedRect(
                                                    left = (r.left / w).coerceIn(0f, 1f),
                                                    top = (r.top / h).coerceIn(0f, 1f),
                                                    right = (r.right / w).coerceIn(0f, 1f),
                                                    bottom = (r.bottom / h).coerceIn(0f, 1f)
                                                )
                                            }
                                            liveDetectedBoxes = boxes
                                            liveSnippet = visionText.text
                                                .lineSequence()
                                                .map { it.trim() }
                                                .filter { it.isNotBlank() }
                                                .take(2)
                                                .joinToString(" • ")
                                                .take(90)
                                        }
                                        .addOnCompleteListener {
                                            imageProxy.close()
                                        }
                                }

                                val selector = if (provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) {
                                    CameraSelector.DEFAULT_BACK_CAMERA
                                } else {
                                    CameraSelector.DEFAULT_FRONT_CAMERA
                                }
                                provider.unbindAll()
                                val cam = provider.bindToLifecycle(
                                    lifecycleOwner,
                                    selector,
                                    preview,
                                    imageCapture,
                                    imageAnalysis
                                )
                                cameraControlRef = cam
                            } catch (e: Exception) {
                                Log.e(TAG, "CameraX bind failed", e)
                                cameraError = e.localizedMessage ?: "Camera preview unavailable on this device."
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            val pv = previewViewRef ?: return@detectTapGestures
                            val cam = cameraControlRef ?: return@detectTapGestures
                            runCatching {
                                val point = pv.meteringPointFactory.createPoint(offset.x, offset.y)
                                cam.cameraControl.startFocusAndMetering(
                                    FocusMeteringAction.Builder(point).build()
                                )
                            }
                        }
                    }
            )
        } else {
            // Graceful fallback when live CameraX preview isn't available on device/emulator
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    Icons.Default.DocumentScanner,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = cameraError ?: "",
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(onClick = onOpenSystemCamera) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (language == AppLanguage.BN) "সিস্টেম ক্যামেরা খুলুন" else "Open System Camera")
                }
                OutlinedButton(onClick = onPickGallery) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (language == AppLanguage.BN) "গ্যালারি থেকে নিন" else "Pick from Gallery")
                }
            }
        }

        // Google Lens Reticle & Live Text Detection Boxes
        if (cameraError == null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Live detected text highlight boxes
                liveDetectedBoxes.forEach { box ->
                    val bx = box.left * w
                    val by = box.top * h
                    val bw = ((box.right - box.left) * w).coerceAtLeast(12f)
                    val bh = ((box.bottom - box.top) * h).coerceAtLeast(12f)
                    drawRoundRect(
                        color = Color(0x334FC3F7),
                        topLeft = Offset(bx, by),
                        size = Size(bw, bh),
                        cornerRadius = CornerRadius(8f, 8f)
                    )
                    drawRoundRect(
                        color = Color(0xCC81D4FA),
                        topLeft = Offset(bx, by),
                        size = Size(bw, bh),
                        cornerRadius = CornerRadius(8f, 8f),
                        style = Stroke(width = 2.5f)
                    )
                }

                // Lens Frame Corners
                val padX = w * 0.10f
                val padTop = h * 0.18f
                val padBottom = h * 0.72f
                val cornerLen = 44f
                val strokeW = 5f
                val cornerColor = Color.White.copy(alpha = 0.88f)

                // Top-left
                drawLine(cornerColor, Offset(padX, padTop), Offset(padX + cornerLen, padTop), strokeW, StrokeCap.Round)
                drawLine(cornerColor, Offset(padX, padTop), Offset(padX, padTop + cornerLen), strokeW, StrokeCap.Round)
                // Top-right
                drawLine(cornerColor, Offset(w - padX, padTop), Offset(w - padX - cornerLen, padTop), strokeW, StrokeCap.Round)
                drawLine(cornerColor, Offset(w - padX, padTop), Offset(w - padX, padTop + cornerLen), strokeW, StrokeCap.Round)
                // Bottom-left
                drawLine(cornerColor, Offset(padX, padBottom), Offset(padX + cornerLen, padBottom), strokeW, StrokeCap.Round)
                drawLine(cornerColor, Offset(padX, padBottom), Offset(padX, padBottom - cornerLen), strokeW, StrokeCap.Round)
                // Bottom-right
                drawLine(cornerColor, Offset(w - padX, padBottom), Offset(w - padX - cornerLen, padBottom), strokeW, StrokeCap.Round)
                drawLine(cornerColor, Offset(w - padX, padBottom), Offset(w - padX, padBottom - cornerLen), strokeW, StrokeCap.Round)

                // Animated Lens scan sweep
                val sweepY = padTop + (padBottom - padTop) * scanLineProgress
                drawLine(
                    color = Color(0x884FC3F7),
                    start = Offset(padX + 12f, sweepY),
                    end = Offset(w - padX - 12f, sweepY),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round
                )
            }
        }

        // Top Google Lens Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
            ) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White)
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.55f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Default.CropFree,
                        contentDescription = null,
                        tint = Color(0xFF81D4FA),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = when {
                            autoCropEnabled && language == AppLanguage.BN -> "লেন্স অটো-ক্রপ চালু"
                            autoCropEnabled -> "Lens Auto-Crop ON"
                            language == AppLanguage.BN -> "লেন্স ডকুমেন্ট স্ক্যান"
                            else -> "Lens Smart Scan"
                        },
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                    onClick = {
                        val next = !flashEnabled
                        flashEnabled = next
                        runCatching { cameraControlRef?.cameraControl?.enableTorch(next) }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                ) {
                    Icon(
                        if (flashEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                        contentDescription = "Flash",
                        tint = if (flashEnabled) Color(0xFFFFD54F) else Color.White
                    )
                }
            }
        }

        // Bottom Controls & Live Text Pill
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.62f))
                .navigationBarsPadding()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (liveSnippet.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1E293B).copy(alpha = 0.9f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = liveSnippet,
                        color = Color(0xFFE0F2FE),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            } else {
                Text(
                    text = if (language == AppLanguage.BN) {
                        "রসিদ, খাতা বা বিল ফ্রেমে ধরুন • যেকোনো জায়গায় ট্যাপ করে ফোকাস করুন"
                    } else {
                        "Point at receipt, bazar list or khata • Tap anywhere to focus"
                    },
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Gallery button
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = onPickGallery,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = "Gallery", tint = Color.White)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (language == AppLanguage.BN) "গ্যালারি" else "Gallery",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall
                    )
                }

                // Lens Shutter Button
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .border(4.dp, Color.White, CircleShape)
                        .clickable(enabled = !isCapturing && imageCaptureRef != null) {
                            val capture = imageCaptureRef ?: return@clickable
                            isCapturing = true
                            val file = createLensTempFile(context)
                            val opts = ImageCapture.OutputFileOptions.Builder(file).build()
                            capture.takePicture(
                                opts,
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                        isCapturing = false
                                        val uri = FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            file
                                        )
                                        onCapturedUri(uri)
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        isCapturing = false
                                        Log.e(TAG, "ImageCapture failed", exception)
                                        cameraError = exception.localizedMessage ?: "Capture failed"
                                    }
                                }
                            )
                        }
                        .testTag("lens_shutter_button")
                ) {
                    if (isCapturing) {
                        CircularProgressIndicator(
                            color = Color(0xFF4FC3F7),
                            modifier = Modifier.size(34.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.DocumentScanner,
                                contentDescription = "Capture",
                                tint = Color(0xFF0F172A),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }

                // Built-in Document Auto-Crop Toggle
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = onToggleAutoCrop,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(CircleShape)
                            .background(
                                if (autoCropEnabled) Color(0xFF0284C7) else Color.White.copy(alpha = 0.16f)
                            )
                            .testTag("lens_auto_crop_toggle")
                    ) {
                        Icon(
                            Icons.Default.CropFree,
                            contentDescription = "Doc Auto-Crop",
                            tint = if (autoCropEnabled) Color.White else Color(0xFF81D4FA)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = when {
                            autoCropEnabled && language == AppLanguage.BN -> "ক্রপ চালু"
                            autoCropEnabled -> "Crop ON"
                            language == AppLanguage.BN -> "অটো ক্রপ"
                            else -> "Doc Crop"
                        },
                        color = if (autoCropEnabled) Color(0xFF81D4FA) else Color.White,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}

private fun createLensTempFile(context: Context): File {
    val scanDir = File(context.cacheDir, "scans").apply { mkdirs() }
    return File.createTempFile("lens_scan_${System.currentTimeMillis()}_", ".jpg", scanDir)
}
