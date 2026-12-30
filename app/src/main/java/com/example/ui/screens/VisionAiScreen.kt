package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RemoveRedEye
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.localization.JexoraStrings
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.jexoraStrings
import com.example.core.util.ImageEncodingUtil
import com.example.data.model.VisionScan
import com.example.ui.components.CameraXCaptureDialog
import com.example.ui.components.JexoraAnimatedLoader
import com.example.ui.components.JexoraEmptyState
import com.example.ui.components.JexoraGlassCard
import com.example.ui.components.JexoraGradientButton
import com.example.ui.theme.LocalJexoraColors
import com.example.ui.viewmodel.VisionMode
import com.example.ui.viewmodel.VisionUiState
import com.example.ui.viewmodel.VisionViewModel
import kotlinx.coroutines.launch

@Composable
fun VisionAiScreen(
    viewModel: VisionViewModel,
    modifier: Modifier = Modifier,
) {
    val strings = jexoraStrings
    val language = LocalAppLanguage.current
    val ext = LocalJexoraColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val selectedBitmap by viewModel.selectedBitmap.collectAsStateWithLifecycle()
    val selectedMode by viewModel.selectedMode.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val history by viewModel.scanHistory.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var customPrompt by remember { mutableStateOf("") }
    var showCamera by remember { mutableStateOf(false) }
    var cameraDenied by remember { mutableStateOf(false) }
    var inspectedScan by remember { mutableStateOf<VisionScan?>(null) }

    LaunchedEffect(statusMessage) {
        when (statusMessage) {
            "SAVED" -> Toast.makeText(context, strings.visionSavedBadge, Toast.LENGTH_SHORT).show()
            "DELETED" -> Toast.makeText(context, strings.visionDeletedMsg, Toast.LENGTH_SHORT).show()
            null -> Unit
            else -> Toast.makeText(context, statusMessage, Toast.LENGTH_SHORT).show()
        }
        if (statusMessage != null) viewModel.clearStatusMessage()
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraDenied = false
            showCamera = true
        } else {
            cameraDenied = true
            Toast.makeText(context, strings.cameraPermissionNeeded, Toast.LENGTH_SHORT).show()
        }
    }

    val galleryPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = ImageEncodingUtil.decodeBitmapFromUri(context, uri, 1280)
                if (bmp != null) {
                    viewModel.setImage(bmp)
                } else {
                    Toast.makeText(context, "Could not open selected image.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun launchCameraFlow() {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            cameraDenied = false
            showCamera = true
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun copyText(text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("JEXORA Vision", text))
        Toast.makeText(context, strings.copiedToClipboard, Toast.LENGTH_SHORT).show()
    }

    fun shareText(text: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(sendIntent, strings.shareAnswer))
    }

    val isAnalyzing = uiState is VisionUiState.UploadingAndScanning || uiState is VisionUiState.Streaming
    val modeLabel = modeDisplayLabel(selectedMode, strings)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)) {
            Text(
                text = strings.visionTitle,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(12.dp))

            // Primary Capture Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                JexoraGradientButton(
                    text = strings.openCamera,
                    icon = Icons.Rounded.CameraAlt,
                    testTag = "vision_camera_button",
                    modifier = Modifier.weight(1f),
                    onClick = { launchCameraFlow() },
                )
                OutlinedButton(
                    onClick = {
                        galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("vision_gallery_button"),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.pickFromGallery, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            // Inline permission card when user declined Camera access
            AnimatedVisibility(visible = cameraDenied) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = strings.cameraPermissionNeeded,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        )
                        Button(
                            onClick = { launchCameraFlow() },
                            modifier = Modifier.testTag("vision_grant_camera_button"),
                        ) {
                            Text(strings.grantPermission)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Localized Mode Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VisionMode.entries.forEach { mode ->
                    FilterChip(
                        selected = selectedMode == mode,
                        onClick = { viewModel.selectMode(mode) },
                        leadingIcon = {
                            Icon(
                                imageVector = modeIcon(mode),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = { Text(modeDisplayLabel(mode, strings)) },
                        modifier = Modifier.testTag("vision_mode_${mode.name.lowercase()}"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val bitmap = selectedBitmap
            if (bitmap == null) {
                JexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                    JexoraEmptyState(
                        icon = Icons.Rounded.RemoveRedEye,
                        title = strings.visionTitle,
                        subtitle = strings.visionEmptyHint,
                    )
                }
            } else {
                JexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                    // Image preview with animated scanner sweep overlay while analyzing
                    val infinite = rememberInfiniteTransition(label = "vision_scan_sweep")
                    val sweep by infinite.animateFloat(
                        initialValue = 0f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(1500, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Reverse,
                        ),
                        label = "sweep_progress",
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(236.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(
                                width = 1.25.dp,
                                color = if (isAnalyzing) ext.cyanAccent else ext.cyanAccent.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(16.dp),
                            ),
                    ) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "Vision preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )

                        if (isAnalyzing) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val y = size.height * sweep
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            ext.cyanAccent.copy(alpha = 0.35f),
                                            ext.cyanAccent.copy(alpha = 0.85f),
                                            Color.Transparent,
                                        ),
                                        startY = (y - 36.dp.toPx()).coerceAtLeast(0f),
                                        endY = (y + 16.dp.toPx()).coerceAtMost(size.height),
                                    ),
                                )
                                drawLine(
                                    color = ext.cyanAccent,
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 2.5.dp.toPx(),
                                )
                            }
                        }

                        // Clear button overlay (48.dp touch target)
                        IconButton(
                            onClick = {
                                viewModel.clearImage()
                                customPrompt = ""
                            },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                                .testTag("vision_clear_image_button"),
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = strings.visionClear,
                                tint = Color.White,
                            )
                        }

                        // Quick resolution & retake bar
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                color = Color.Black.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Text(
                                    text = "${bitmap.width}×${bitmap.height}",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                            Surface(
                                onClick = { launchCameraFlow() },
                                color = Color.Black.copy(alpha = 0.65f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("vision_retake_chip"),
                            ) {
                                Text(
                                    text = strings.visionRetake,
                                    color = ext.cyanAccent,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // One-tap quick prompts tailored to selected Vision mode
                    val quickPrompts = remember(selectedMode) { quickPromptsForMode(selectedMode) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        quickPrompts.forEachIndexed { idx, prompt ->
                            FilterChip(
                                selected = customPrompt == prompt,
                                onClick = { customPrompt = prompt },
                                label = { Text(prompt, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.testTag("vision_quick_prompt_$idx"),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = customPrompt,
                        onValueChange = { customPrompt = it },
                        label = { Text(strings.visionPromptHint) },
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("vision_prompt_input"),
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    if (isAnalyzing) {
                        OutlinedButton(
                            onClick = { viewModel.cancelAnalysis() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("vision_stop_button"),
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.visionStop)
                        }
                    } else {
                        JexoraGradientButton(
                            text = strings.analyzeImage,
                            icon = Icons.Rounded.AutoAwesome,
                            testTag = "vision_analyze_button",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { viewModel.analyzeImage(selectedMode, modeLabel, customPrompt, language) },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            when (val state = uiState) {
                is VisionUiState.UploadingAndScanning -> {
                    JexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                        JexoraAnimatedLoader(label = strings.scanningImage)
                    }
                }

                is VisionUiState.Streaming -> {
                    JexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ext.cyanAccent, modifier = Modifier.size(18.dp))
                            Text(
                                text = strings.visionStreamingBadge,
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.cyanAccent,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(state.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }

                is VisionUiState.Success -> {
                    JexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "${strings.visionTitle} • ${state.mode}",
                            style = MaterialTheme.typography.titleMedium,
                            color = ext.cyanAccent,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(state.text, style = MaterialTheme.typography.bodyMedium)
                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            TextButton(
                                onClick = { copyText(state.text) },
                                modifier = Modifier.testTag("vision_copy_result_button"),
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.copyAnswer)
                            }
                            TextButton(
                                onClick = { shareText(state.text) },
                                modifier = Modifier.testTag("vision_share_result_button"),
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.shareAnswer)
                            }
                            if (selectedBitmap != null) {
                                TextButton(
                                    onClick = { viewModel.analyzeImage(selectedMode, modeLabel, customPrompt, language) },
                                    modifier = Modifier.testTag("vision_reanalyze_button"),
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.retryLabel)
                                }
                            }
                        }
                    }
                }

                is VisionUiState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = state.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            if (selectedBitmap != null) {
                                OutlinedButton(
                                    onClick = { viewModel.analyzeImage(selectedMode, modeLabel, customPrompt, language) },
                                    modifier = Modifier.testTag("vision_retry_error_button"),
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(strings.retryLabel)
                                }
                            }
                        }
                    }
                }

                VisionUiState.Idle -> Unit
            }

            if (history.isNotEmpty()) {
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "${strings.visionRecentScans} (${history.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(8.dp))
                history.take(8).forEach { scan ->
                    JexoraGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                            .clickable { inspectedScan = scan }
                            .testTag("vision_history_card_${scan.id}"),
                        contentPadding = PaddingValues(12.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val thumb = remember(scan.thumbnailData) {
                                ImageEncodingUtil.decodeDataUriToBitmap(scan.thumbnailData)
                            }
                            if (thumb != null) {
                                Image(
                                    bitmap = thumb.asImageBitmap(),
                                    contentDescription = scan.mode,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = scan.mode,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ext.cyanAccent,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = scan.analysis,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = { viewModel.deleteScan(scan.id) },
                                modifier = Modifier.testTag("vision_delete_scan_${scan.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = strings.visionDeleteLabel,
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCamera) {
        CameraXCaptureDialog(
            title = strings.visionTitle,
            hintText = strings.visionCameraHint,
            onCaptured = { bitmap ->
                showCamera = false
                viewModel.setImage(bitmap)
            },
            onOpenGallery = {
                galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onDismiss = { showCamera = false },
        )
    }

    inspectedScan?.let { scan ->
        val thumb = remember(scan.thumbnailData) {
            ImageEncodingUtil.decodeDataUriToBitmap(scan.thumbnailData)
        }
        AlertDialog(
            onDismissRequest = { inspectedScan = null },
            title = { Text(scan.mode, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (thumb != null) {
                        Image(
                            bitmap = thumb.asImageBitmap(),
                            contentDescription = scan.mode,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                    }
                    if (!scan.prompt.isNullOrBlank()) {
                        Text(
                            text = scan.prompt,
                            style = MaterialTheme.typography.labelMedium,
                            color = ext.cyanAccent,
                        )
                    }
                    Text(
                        text = scan.analysis,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { copyText(scan.analysis) }) {
                        Text(strings.copyAnswer)
                    }
                    TextButton(onClick = { shareText(scan.analysis) }) {
                        Text(strings.shareAnswer)
                    }
                    TextButton(onClick = { inspectedScan = null }) {
                        Text(strings.visionCloseLabel)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteScan(scan.id)
                        inspectedScan = null
                    },
                ) {
                    Text(strings.visionDeleteLabel, color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
}

private fun modeDisplayLabel(mode: VisionMode, strings: JexoraStrings): String = when (mode) {
    VisionMode.GENERAL -> strings.visionModeGeneral
    VisionMode.OCR -> strings.visionModeOcr
    VisionMode.CODE_MATH -> strings.visionModeCodeMath
    VisionMode.PRODUCT -> strings.visionModeProduct
    VisionMode.NATURE -> strings.visionModeNature
}

private fun modeIcon(mode: VisionMode) = when (mode) {
    VisionMode.GENERAL -> Icons.Rounded.Visibility
    VisionMode.OCR -> Icons.Rounded.Description
    VisionMode.CODE_MATH -> Icons.Rounded.Code
    VisionMode.PRODUCT -> Icons.Rounded.Inventory2
    VisionMode.NATURE -> Icons.Rounded.Eco
}

private fun quickPromptsForMode(mode: VisionMode): List<String> = when (mode) {
    VisionMode.GENERAL -> listOf("Describe everything", "Key details & risks", "Summarize in 3 bullets")
    VisionMode.OCR -> listOf("Extract all text verbatim", "Summarize this document", "List key dates & numbers")
    VisionMode.CODE_MATH -> listOf("Solve step by step", "Explain this code", "Find bugs or errors")
    VisionMode.PRODUCT -> listOf("Identify product & brand", "Read ingredients/specs", "Estimate typical use")
    VisionMode.NATURE -> listOf("Identify species", "Health & care tips", "Safety/toxicity check")
}
