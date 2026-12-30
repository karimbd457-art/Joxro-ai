package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.hardware.display.DisplayManager
import android.util.Log
import android.view.Display
import android.view.Surface
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Camera
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.util.ImageEncodingUtil
import com.example.ui.theme.LocalJexoraColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "CameraXCapture"

@Composable
fun CameraXCaptureDialog(
    title: String,
    onCaptured: (Bitmap) -> Unit,
    onDismiss: () -> Unit,
    onOpenGallery: (() -> Unit)? = null,
    hintText: String? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val ext = LocalJexoraColors.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var useBackCamera by remember { mutableStateOf(true) }
    var flashMode by remember { mutableIntStateOf(ImageCapture.FLASH_MODE_AUTO) }
    var hasFlashUnit by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var isCapturing by remember { mutableStateOf(false) }
    var shutterFlash by remember { mutableStateOf(false) }

    var activeCamera by remember { mutableStateOf<Camera?>(null) }
    var currentZoom by remember { mutableFloatStateOf(1f) }
    var minZoom by remember { mutableFloatStateOf(1f) }
    var maxZoom by remember { mutableFloatStateOf(4f) }

    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    val focusScale = remember { Animatable(1.35f) }

    val displayRotation = remember(context) { currentDisplayRotation(context) }

    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setTargetRotation(displayRotation)
            .setFlashMode(ImageCapture.FLASH_MODE_AUTO)
            .build()
    }

    DisposableEffect(useBackCamera, lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        var providerRef: ProcessCameraProvider? = null
        val listener = Runnable {
            try {
                val cameraProvider = cameraProviderFuture.get()
                providerRef = cameraProvider
                val preview = Preview.Builder()
                    .setTargetRotation(currentDisplayRotation(context))
                    .build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                val selector = if (useBackCamera) {
                    CameraSelector.DEFAULT_BACK_CAMERA
                } else {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                }
                imageCapture.targetRotation = currentDisplayRotation(context)
                cameraProvider.unbindAll()
                val camera = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    preview,
                    imageCapture,
                )
                activeCamera = camera
                hasFlashUnit = camera.cameraInfo.hasFlashUnit()
                val zoomState = camera.cameraInfo.zoomState.value
                minZoom = zoomState?.minZoomRatio ?: 1f
                maxZoom = (zoomState?.maxZoomRatio ?: 4f).coerceAtLeast(minZoom)
                currentZoom = zoomState?.zoomRatio ?: 1f
                cameraError = null
            } catch (e: Exception) {
                Log.e(TAG, "Camera bind failed", e)
                cameraError = e.localizedMessage ?: "Camera unavailable on this device."
                activeCamera = null
                hasFlashUnit = false
            }
        }
        cameraProviderFuture.addListener(listener, executor)
        onDispose {
            try {
                providerRef?.unbindAll()
            } catch (e: Exception) {
                Log.w(TAG, "Camera unbind warning", e)
            }
            activeCamera = null
        }
    }

    fun applyZoom(ratio: Float) {
        val clamped = ratio.coerceIn(minZoom, maxZoom)
        currentZoom = clamped
        activeCamera?.cameraControl?.setZoomRatio(clamped)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            if (cameraError == null) {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(activeCamera) {
                            detectTapGestures { offset ->
                                val camera = activeCamera ?: return@detectTapGestures
                                val factory = previewView.meteringPointFactory
                                val point = factory.createPoint(offset.x, offset.y)
                                val action = FocusMeteringAction.Builder(
                                    point,
                                    FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE,
                                )
                                    .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                    .build()
                                camera.cameraControl.startFocusAndMetering(action)
                                focusPoint = offset
                                scope.launch {
                                    focusScale.snapTo(1.4f)
                                    focusScale.animateTo(1f, tween(220))
                                    delay(900L)
                                    focusPoint = null
                                }
                            }
                        }
                        .pointerInput(minZoom, maxZoom, activeCamera) {
                            detectTransformGestures { _, _, zoom, _ ->
                                if (zoom != 1f) {
                                    applyZoom(currentZoom * zoom)
                                }
                            }
                        },
                )

                // Subtle futuristic corner-bracket viewfinder
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 36.dp, vertical = 140.dp),
                ) {
                    val corner = 30.dp.toPx()
                    val stroke = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    val color = ext.cyanAccent.copy(alpha = 0.72f)
                    val w = size.width
                    val h = size.height
                    // Top-left
                    drawLine(color, Offset(0f, corner), Offset(0f, 0f), stroke.width, StrokeCap.Round)
                    drawLine(color, Offset(0f, 0f), Offset(corner, 0f), stroke.width, StrokeCap.Round)
                    // Top-right
                    drawLine(color, Offset(w - corner, 0f), Offset(w, 0f), stroke.width, StrokeCap.Round)
                    drawLine(color, Offset(w, 0f), Offset(w, corner), stroke.width, StrokeCap.Round)
                    // Bottom-left
                    drawLine(color, Offset(0f, h - corner), Offset(0f, h), stroke.width, StrokeCap.Round)
                    drawLine(color, Offset(0f, h), Offset(corner, h), stroke.width, StrokeCap.Round)
                    // Bottom-right
                    drawLine(color, Offset(w - corner, h), Offset(w, h), stroke.width, StrokeCap.Round)
                    drawLine(color, Offset(w, h - corner), Offset(w, h), stroke.width, StrokeCap.Round)
                }

                // Focus reticle
                focusPoint?.let { pt ->
                    val halfPx = with(density) { 32.dp.toPx() }
                    Box(
                        modifier = Modifier
                            .offset { IntOffset((pt.x - halfPx).roundToInt(), (pt.y - halfPx).roundToInt()) }
                            .size((64 * focusScale.value).dp)
                            .border(2.dp, ext.cyanAccent, CircleShape),
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = cameraError ?: "Camera unavailable",
                        color = Color.White,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                    )
                    if (onOpenGallery != null) {
                        Surface(
                            onClick = {
                                onDismiss()
                                onOpenGallery()
                            },
                            color = ext.cyanAccent,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("camera_error_gallery_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = Color.Black)
                                Text("Gallery", color = Color.Black, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Shutter flash feedback
            AnimatedVisibility(
                visible = shutterFlash,
                enter = fadeIn(tween(40)),
                exit = fadeOut(tween(180)),
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(modifier = Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.55f)))
            }

            // Top overlay bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(16.dp)
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.58f), CircleShape)
                        .testTag("camera_close_button"),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close camera", tint = Color.White)
                }

                Surface(
                    color = Color.Black.copy(alpha = 0.58f),
                    shape = CircleShape,
                ) {
                    Text(
                        text = title,
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }

                IconButton(
                    onClick = {
                        if (!hasFlashUnit) return@IconButton
                        flashMode = when (flashMode) {
                            ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_AUTO
                            ImageCapture.FLASH_MODE_AUTO -> ImageCapture.FLASH_MODE_ON
                            else -> ImageCapture.FLASH_MODE_OFF
                        }
                        imageCapture.flashMode = flashMode
                    },
                    enabled = hasFlashUnit,
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.58f), CircleShape)
                        .testTag("camera_flash_button"),
                ) {
                    Icon(
                        imageVector = when (flashMode) {
                            ImageCapture.FLASH_MODE_ON -> Icons.Rounded.FlashOn
                            ImageCapture.FLASH_MODE_AUTO -> Icons.Rounded.FlashAuto
                            else -> Icons.Rounded.FlashOff
                        },
                        contentDescription = "Cycle flash mode",
                        tint = if (hasFlashUnit) Color.White else Color.White.copy(alpha = 0.35f),
                    )
                }
            }

            // Bottom controls (Zoom pills + hint + shutter row)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp, start = 24.dp, end = 24.dp)
                    .align(Alignment.BottomCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (cameraError == null && maxZoom > minZoom + 0.1f) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val targets = listOf(1f, 2f).filter { it <= maxZoom + 0.05f }
                        targets.forEach { z ->
                            val selected = kotlin.math.abs(currentZoom - z) < 0.25f
                            Surface(
                                onClick = { applyZoom(z) },
                                color = if (selected) ext.cyanAccent else Color.Black.copy(alpha = 0.55f),
                                shape = CircleShape,
                                modifier = Modifier.testTag("camera_zoom_${z.toInt()}x"),
                            ) {
                                Text(
                                    text = "${String.format(Locale.US, "%.0f", z)}x",
                                    color = if (selected) Color.Black else Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (!hintText.isNullOrBlank()) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(
                            text = hintText,
                            color = Color.White.copy(alpha = 0.9f),
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onOpenGallery != null) {
                        IconButton(
                            onClick = {
                                onDismiss()
                                onOpenGallery()
                            },
                            modifier = Modifier
                                .size(52.dp)
                                .background(Color.Black.copy(alpha = 0.58f), CircleShape)
                                .testTag("camera_gallery_button"),
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Pick from gallery", tint = Color.White)
                        }
                    } else {
                        Spacer(modifier = Modifier.size(52.dp))
                    }

                    IconButton(
                        enabled = !isCapturing && cameraError == null,
                        onClick = {
                            isCapturing = true
                            scope.launch {
                                shutterFlash = true
                                delay(110L)
                                shutterFlash = false
                            }
                            imageCapture.targetRotation = currentDisplayRotation(context)
                            imageCapture.takePicture(
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageCapturedCallback() {
                                    override fun onCaptureSuccess(image: ImageProxy) {
                                        val rotationDegrees = image.imageInfo.rotationDegrees
                                        val jpegBytes = extractJpegBytes(image)
                                        image.close()
                                        if (jpegBytes == null) {
                                            isCapturing = false
                                            cameraError = "Failed to read captured image."
                                            return
                                        }
                                        scope.launch {
                                            val bitmap = withContext(Dispatchers.IO) {
                                                decodeAndRotateBytes(jpegBytes, rotationDegrees, 1280)
                                            }
                                            isCapturing = false
                                            if (bitmap != null) {
                                                onCaptured(bitmap)
                                            } else {
                                                cameraError = "Failed to process captured photo."
                                            }
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        Log.e(TAG, "Capture error", exception)
                                        isCapturing = false
                                        cameraError = exception.localizedMessage ?: "Capture failed"
                                    }
                                },
                            )
                        },
                        modifier = Modifier
                            .size(76.dp)
                            .background(ext.cyanAccent.copy(alpha = 0.28f), CircleShape)
                            .border(3.dp, ext.cyanAccent, CircleShape)
                            .testTag("camera_shutter_button"),
                    ) {
                        if (isCapturing) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(28.dp),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Camera,
                                contentDescription = "Capture photo",
                                tint = Color.White,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            useBackCamera = !useBackCamera
                            currentZoom = 1f
                        },
                        modifier = Modifier
                            .size(52.dp)
                            .background(Color.Black.copy(alpha = 0.58f), CircleShape)
                            .testTag("camera_switch_button"),
                    ) {
                        Icon(Icons.Rounded.Cameraswitch, contentDescription = "Switch camera", tint = Color.White)
                    }
                }
            }
        }
    }
}

private fun currentDisplayRotation(context: Context): Int {
    val dm = context.getSystemService(DisplayManager::class.java)
    return dm?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
}

private fun extractJpegBytes(image: ImageProxy): ByteArray? {
    val buffer = image.planes.firstOrNull()?.buffer ?: return null
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    return bytes
}

private fun decodeAndRotateBytes(bytes: ByteArray, rotationDegrees: Int, maxDimension: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val largest = max(bounds.outWidth, bounds.outHeight)
    var sampleSize = 1
    while (maxDimension > 0 && largest / sampleSize > maxDimension * 2) {
        sampleSize *= 2
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
    val rotated = if (rotationDegrees != 0) {
        val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
        val r = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (r !== raw) raw.recycle()
        r
    } else {
        raw
    }
    val scaled = ImageEncodingUtil.scaleBitmapIfNeeded(rotated, maxDimension)
    if (scaled !== rotated) rotated.recycle()
    return scaled
}
