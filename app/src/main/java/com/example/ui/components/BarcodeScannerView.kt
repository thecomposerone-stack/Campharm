package com.example.ui.components

import android.util.Log
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@OptIn(ExperimentalGetImage::class)
@Composable
fun BarcodeScannerView(
    modifier: Modifier = Modifier,
    torchEnabled: Boolean = false,
    isScanningPaused: Boolean = false,
    accentColor: Color = Color(0xFF72D9C2),
    onBarcodeDetected: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current

    var camera by remember { mutableStateOf<Camera?>(null) }
    var heldBarcode by remember { mutableStateOf<String?>(null) }
    var lastBarcodeSeenTime by remember { mutableLongStateOf(0L) }
    val pausedState = rememberUpdatedState(isScanningPaused)
    val onDetectedState = rememberUpdatedState(onBarcodeDetected)

    val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }
    val barcodeScanner = remember {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_EAN_8,
                Barcode.FORMAT_UPC_A,
                Barcode.FORMAT_UPC_E,
                Barcode.FORMAT_CODE_128,
                Barcode.FORMAT_CODE_39,
                Barcode.FORMAT_CODE_93,
                Barcode.FORMAT_ITF,
                Barcode.FORMAT_QR_CODE,
                Barcode.FORMAT_DATA_MATRIX,
            )
            .build()
        BarcodeScanning.getClient(options)
    }

    val previewView = remember {
        PreviewView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    LaunchedEffect(torchEnabled, camera) {
        runCatching {
            if (camera?.cameraInfo?.hasFlashUnit() == true) {
                camera?.cameraControl?.enableTorch(torchEnabled)
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val isDisposed = AtomicBoolean(false)
        val inFlightFrames = AtomicInteger(0)
        val scannerClosed = AtomicBoolean(false)
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)

        fun closeScannerIfSafe() {
            if (isDisposed.get() && inFlightFrames.get() == 0 && scannerClosed.compareAndSet(false, true)) {
                runCatching { barcodeScanner.close() }
                runCatching { analyzerExecutor.shutdown() }
            }
        }

        val listener = Runnable {
            if (isDisposed.get()) return@Runnable
            try {
                val cameraProvider = cameraProviderFuture.get()
                if (isDisposed.get()) return@Runnable
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                imageAnalysis.setAnalyzer(analyzerExecutor) { imageProxy ->
                    if (isDisposed.get()) {
                        imageProxy.close()
                        return@setAnalyzer
                    }
                    val mediaImage = imageProxy.image
                    if (mediaImage != null && !pausedState.value) {
                        inFlightFrames.incrementAndGet()
                        try {
                            val inputImage = InputImage.fromMediaImage(
                                mediaImage,
                                imageProxy.imageInfo.rotationDegrees,
                            )
                            barcodeScanner.process(inputImage)
                                .addOnSuccessListener { barcodes ->
                                    if (isDisposed.get()) return@addOnSuccessListener
                                    val now = System.currentTimeMillis()
                                    val value = barcodes.firstNotNullOfOrNull { it.rawValue?.trim() }
                                    if (value.isNullOrEmpty()) {
                                        // Allow re-scanning the same barcode only after it leaves the viewfinder briefly.
                                        if (heldBarcode != null && (now - lastBarcodeSeenTime) >= 1200L) {
                                            heldBarcode = null
                                        }
                                    } else if (!pausedState.value) {
                                        if (value == heldBarcode) {
                                            lastBarcodeSeenTime = now
                                        } else {
                                            heldBarcode = value
                                            lastBarcodeSeenTime = now
                                            runCatching {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            }
                                            onDetectedState.value(value)
                                        }
                                    }
                                }
                                .addOnFailureListener { e ->
                                    Log.w("BarcodeScannerView", "Offline scan failed", e)
                                }
                                .addOnCompleteListener {
                                    imageProxy.close()
                                    inFlightFrames.decrementAndGet()
                                    closeScannerIfSafe()
                                }
                        } catch (e: Exception) {
                            Log.w("BarcodeScannerView", "Image analysis failed", e)
                            imageProxy.close()
                            inFlightFrames.decrementAndGet()
                            closeScannerIfSafe()
                        }
                    } else {
                        imageProxy.close()
                    }
                }

                val selector = when {
                    runCatching { cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) }.getOrDefault(true) ->
                        CameraSelector.DEFAULT_BACK_CAMERA
                    runCatching { cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) }.getOrDefault(false) ->
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    else -> null
                }
                if (selector == null || isDisposed.get()) {
                    Log.w("BarcodeScannerView", "No available camera on device")
                    return@Runnable
                }

                cameraProvider.unbindAll()
                camera = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    preview,
                    imageAnalysis,
                )
            } catch (e: Exception) {
                Log.e("BarcodeScannerView", "CameraX bind failed", e)
            }
        }
        cameraProviderFuture.addListener(listener, ContextCompat.getMainExecutor(context))

        onDispose {
            isDisposed.set(true)
            camera = null
            if (cameraProviderFuture.isDone) {
                runCatching {
                    cameraProviderFuture.get().unbindAll()
                }
            }
            closeScannerIfSafe()
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize(),
        )
        ScannerViewfinderOverlay(
            accentColor = accentColor,
            animate = !isScanningPaused,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
private fun ScannerViewfinderOverlay(
    accentColor: Color,
    animate: Boolean,
    modifier: Modifier = Modifier,
) {
    val infiniteTransition = rememberInfiniteTransition(label = "scan_line")
    val scanProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scan_progress",
    )

    Canvas(modifier = modifier) {
        val frameWidth = size.width * 0.78f
        val frameHeight = (frameWidth * 0.62f).coerceAtMost(size.height * 0.48f)
        val left = (size.width - frameWidth) / 2f
        val top = (size.height - frameHeight) / 2.25f
        val cornerRadius = 22.dp.toPx()

        val cutoutPath = Path().apply {
            addRoundRect(
                RoundRect(
                    rect = Rect(Offset(left, top), Size(frameWidth, frameHeight)),
                    cornerRadius = CornerRadius(cornerRadius, cornerRadius),
                ),
            )
        }

        // Dim outside viewfinder
        clipPath(cutoutPath, clipOp = ClipOp.Difference) {
            drawRect(color = Color.Black.copy(alpha = 0.56f))
        }

        // Subtle frame border
        drawRoundRect(
            color = Color.White.copy(alpha = 0.3f),
            topLeft = Offset(left, top),
            size = Size(frameWidth, frameHeight),
            cornerRadius = CornerRadius(cornerRadius, cornerRadius),
            style = Stroke(width = 1.5.dp.toPx()),
        )

        // Corner brackets
        val strokeWidth = 4.dp.toPx()
        val bracketLen = 30.dp.toPx()
        val right = left + frameWidth
        val bottom = top + frameHeight

        // Top-left
        drawLine(accentColor, Offset(left, top + bracketLen), Offset(left, top + cornerRadius), strokeWidth, StrokeCap.Round)
        drawLine(accentColor, Offset(left + cornerRadius, top), Offset(left + bracketLen, top), strokeWidth, StrokeCap.Round)
        // Top-right
        drawLine(accentColor, Offset(right, top + bracketLen), Offset(right, top + cornerRadius), strokeWidth, StrokeCap.Round)
        drawLine(accentColor, Offset(right - cornerRadius, top), Offset(right - bracketLen, top), strokeWidth, StrokeCap.Round)
        // Bottom-left
        drawLine(accentColor, Offset(left, bottom - bracketLen), Offset(left, bottom - cornerRadius), strokeWidth, StrokeCap.Round)
        drawLine(accentColor, Offset(left + cornerRadius, bottom), Offset(left + bracketLen, bottom), strokeWidth, StrokeCap.Round)
        // Bottom-right
        drawLine(accentColor, Offset(right, bottom - bracketLen), Offset(right, bottom - cornerRadius), strokeWidth, StrokeCap.Round)
        drawLine(accentColor, Offset(right - cornerRadius, bottom), Offset(right - bracketLen, bottom), strokeWidth, StrokeCap.Round)

        // Animated laser line inside frame
        if (animate) {
            val linePadding = 16.dp.toPx()
            val yPos = top + linePadding + (frameHeight - linePadding * 2f) * scanProgress
            drawLine(
                color = accentColor.copy(alpha = 0.9f),
                start = Offset(left + linePadding, yPos),
                end = Offset(right - linePadding, yPos),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
            drawLine(
                color = accentColor.copy(alpha = 0.25f),
                start = Offset(left + linePadding, yPos),
                end = Offset(right - linePadding, yPos),
                strokeWidth = 10.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}
