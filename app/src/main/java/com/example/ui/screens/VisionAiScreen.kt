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
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RemoveRedEye
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.jexoraStrings
import com.example.core.util.ImageEncodingUtil
import com.example.ui.components.CameraXCaptureDialog
import com.example.ui.components.JexoraAnimatedLoader
import com.example.ui.components.JexoraEmptyState
import com.example.ui.components.JexoraGlassCard
import com.example.ui.components.JexoraGradientButton
import com.example.ui.theme.LocalJexoraColors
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
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val history by viewModel.scanHistory.collectAsStateWithLifecycle()

    val modes = listOf("General Scene", "Document & OCR", "Code & Math", "Product & Object", "Plant & Nature")
    var selectedMode by remember { mutableStateOf(modes.first()) }
    var customPrompt by remember { mutableStateOf("") }
    var showCamera by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) showCamera = true
        else Toast.makeText(context, strings.cameraPermissionNeeded, Toast.LENGTH_SHORT).show()
    }

    val galleryPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = ImageEncodingUtil.decodeBitmapFromUri(context, uri, 1280)
                if (bmp != null) viewModel.setImage(bmp)
            }
        }
    }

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

            // Camera + Gallery Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                JexoraGradientButton(
                    text = strings.openCamera,
                    icon = Icons.Rounded.CameraAlt,
                    testTag = "vision_camera_button",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                            PackageManager.PERMISSION_GRANTED
                        if (granted) showCamera = true
                        else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                )
                OutlinedButton(
                    onClick = {
                        galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.weight(1f).height(52.dp).testTag("vision_gallery_button"),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.pickFromGallery)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Mode Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                modes.forEach { mode ->
                    FilterChip(
                        selected = selectedMode == mode,
                        onClick = { selectedMode = mode },
                        label = { Text(mode) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (selectedBitmap == null) {
                JexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                    JexoraEmptyState(
                        icon = Icons.Rounded.RemoveRedEye,
                        title = strings.visionTitle,
                        subtitle = strings.visionEmptyHint,
                    )
                }
            } else {
                JexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        bitmap = selectedBitmap!!.asImageBitmap(),
                        contentDescription = "Vision preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(1.dp, ext.cyanAccent.copy(alpha = 0.6f), RoundedCornerShape(16.dp)),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = customPrompt,
                        onValueChange = { customPrompt = it },
                        label = { Text(strings.visionPromptHint) },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("vision_prompt_input"),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    JexoraGradientButton(
                        text = strings.analyzeImage,
                        icon = Icons.Rounded.AutoAwesome,
                        isLoading = uiState is VisionUiState.UploadingAndScanning,
                        testTag = "vision_analyze_button",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { viewModel.analyzeImage(selectedMode, customPrompt, language) },
                    )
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
                        Text(state.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                is VisionUiState.Success -> {
                    JexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "AI Vision Analysis ($selectedMode)",
                            style = MaterialTheme.typography.titleMedium,
                            color = ext.cyanAccent,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(state.text, style = MaterialTheme.typography.bodyMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("JEXORA Vision", state.text))
                                Toast.makeText(context, strings.copiedToClipboard, Toast.LENGTH_SHORT).show()
                            }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.copyAnswer)
                            }
                            TextButton(onClick = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, state.text)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, strings.shareAnswer))
                            }) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.shareAnswer)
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
                        Text(
                            text = state.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
                VisionUiState.Idle -> Unit
            }

            if (history.isNotEmpty()) {
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "Recent Vision Scans",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(8.dp))
                history.take(5).forEach { scan ->
                    JexoraGlassCard(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            val thumb = remember(scan.thumbnailData) {
                                ImageEncodingUtil.decodeDataUriToBitmap(scan.thumbnailData)
                            }
                            if (thumb != null) {
                                Image(
                                    bitmap = thumb.asImageBitmap(),
                                    contentDescription = scan.mode,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(scan.mode, style = MaterialTheme.typography.labelLarge, color = ext.cyanAccent)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = scan.analysis.take(180) + if (scan.analysis.length > 180) "..." else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            onCaptured = { bitmap ->
                showCamera = false
                viewModel.setImage(bitmap)
            },
            onDismiss = { showCamera = false },
        )
    }
}
