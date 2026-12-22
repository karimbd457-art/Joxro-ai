package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.example.ui.components.JexoraGlassCard
import com.example.ui.components.JexoraGradientButton
import com.example.ui.theme.LocalJexoraColors
import com.example.ui.viewmodel.MedicalReaderViewModel
import com.example.ui.viewmodel.MedicalUiState
import com.example.ui.viewmodel.ProfileStorageViewModel
import kotlinx.coroutines.launch

@Composable
fun MedicalReaderScreen(
    viewModel: MedicalReaderViewModel,
    storageViewModel: ProfileStorageViewModel,
    modifier: Modifier = Modifier,
) {
    val strings = jexoraStrings
    val language = LocalAppLanguage.current
    val ext = LocalJexoraColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val selectedBitmap by viewModel.selectedBitmap.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val editableText by viewModel.editableExtractedText.collectAsStateWithLifecycle()
    val savedRecords by viewModel.savedRecords.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var showCamera by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) showCamera = true
        else Toast.makeText(context, strings.cameraPermissionNeeded, Toast.LENGTH_SHORT).show()
    }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = ImageEncodingUtil.decodeBitmapFromUri(context, uri, 1440)
                if (bmp != null) viewModel.setPrescriptionImage(bmp)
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
                text = strings.medicalTitle,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(10.dp))

            // Mandatory Safety Banner
            Surface(
                color = ext.warningAmber.copy(alpha = 0.14f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ext.warningAmber.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = ext.warningAmber)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = strings.medicalSafetyNotice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                JexoraGradientButton(
                    text = strings.scanPrescription,
                    icon = Icons.Rounded.CameraAlt,
                    testTag = "medical_camera_button",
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
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f).height(52.dp).testTag("medical_gallery_button"),
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(strings.selectPrescriptionPhoto)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            selectedBitmap?.let { bmp ->
                JexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Prescription preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(14.dp)),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    JexoraGradientButton(
                        text = strings.scanPrescription,
                        icon = Icons.Rounded.MedicalServices,
                        isLoading = uiState is MedicalUiState.Analyzing,
                        testTag = "medical_analyze_button",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { viewModel.analyzePrescription(language) },
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            if (statusMessage != null) {
                Surface(
                    color = ext.verifiedGreen.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ext.verifiedGreen)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(statusMessage.orEmpty(), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            when (val state = uiState) {
                is MedicalUiState.Analyzing -> {
                    JexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                        JexoraAnimatedLoader(label = "Extracting OCR & verifying prescription clarity...")
                    }
                }
                is MedicalUiState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = state.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
                is MedicalUiState.Ready -> {
                    val res = state.result
                    val confidenceColor = when (res.overallConfidence) {
                        "HIGH" -> ext.verifiedGreen
                        "MEDIUM" -> ext.warningAmber
                        else -> MaterialTheme.colorScheme.error
                    }
                    val confidenceLabel = when (res.overallConfidence) {
                        "HIGH" -> strings.confidenceHigh
                        "MEDIUM" -> strings.confidenceMedium
                        else -> strings.confidenceLow
                    }

                    // Confidence & Unclear Warnings
                    JexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "OCR Assessment",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Surface(
                                color = confidenceColor.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(20.dp),
                            ) {
                                Text(
                                    text = confidenceLabel,
                                    color = confidenceColor,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                )
                            }
                        }

                        if (res.handwritingWarnings.isNotEmpty() || res.medicines.any { it.unclear }) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Rounded.WarningAmber,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = strings.unclearWarningTitle,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    res.handwritingWarnings.forEach { warn ->
                                        Text("• $warn", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = editableText,
                            onValueChange = { viewModel.updateEditableText(it) },
                            label = { Text(strings.extractedTextLabel) },
                            minLines = 3,
                            maxLines = 8,
                            modifier = Modifier.fillMaxWidth().testTag("medical_editable_text"),
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = strings.recognizedMedicines,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    if (res.medicines.isEmpty()) {
                        JexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "No clear medicine entries recognized. Review extracted text or retake a sharper photo.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        res.medicines.forEach { med ->
                            val medColor = if (med.unclear || med.confidence == "LOW") {
                                MaterialTheme.colorScheme.error
                            } else if (med.confidence == "MEDIUM") {
                                ext.warningAmber
                            } else {
                                ext.verifiedGreen
                            }
                            JexoraGlassCard(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Rounded.Medication, contentDescription = null, tint = ext.cyanAccent)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = med.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    Surface(
                                        color = medColor.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        Text(
                                            text = if (med.unclear) "UNCLEAR" else med.confidence,
                                            color = medColor,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Dosage: ${med.dosage}  •  Schedule: ${med.frequency}  •  Duration: ${med.duration}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (med.note.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = med.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (med.unclear) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        JexoraGradientButton(
                            text = strings.saveRecord,
                            icon = Icons.Rounded.BookmarkAdd,
                            testTag = "medical_save_button",
                            modifier = Modifier.weight(1f),
                            onClick = { viewModel.saveCurrentRecord() },
                        )
                        OutlinedButton(
                            onClick = {
                                val report = buildString {
                                    appendLine("JEXORA Medical Reader Summary (${res.overallConfidence})")
                                    appendLine(editableText)
                                    appendLine()
                                    res.medicines.forEach {
                                        appendLine("- ${it.name}: ${it.dosage}, ${it.frequency} (${it.confidence})")
                                    }
                                    appendLine("\nNote: Always verify with a pharmacist or doctor.")
                                }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, report)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, strings.shareResult))
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).height(52.dp).testTag("medical_share_button"),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.shareResult)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            val exportBody = buildString {
                                appendLine("JEXORA Medical Prescription Backup")
                                appendLine("Confidence: ${res.overallConfidence}")
                                appendLine("\nExtracted Text:\n$editableText\n")
                                appendLine("Medicines:")
                                res.medicines.forEach {
                                    appendLine("• ${it.name} | ${it.dosage} | ${it.frequency} | ${it.duration} [${it.confidence}]")
                                }
                            }
                            storageViewModel.saveFileToVaultAndOptionallyDrive(
                                fileName = "jexora_rx_${System.currentTimeMillis()}.txt",
                                mimeType = "text/plain",
                                bytes = exportBody.toByteArray(),
                                uploadToDriveNow = true,
                            )
                            Toast.makeText(context, "Saved to File Vault & attempting Drive backup.", Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("medical_backup_drive_button"),
                    ) {
                        Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.backupToDrive)
                    }
                }
                MedicalUiState.Idle -> Unit
            }

            if (savedRecords.isNotEmpty()) {
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = strings.savedRecords,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(8.dp))
                savedRecords.forEach { rec ->
                    JexoraGlassCard(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Confidence: ${rec.overallConfidence}" + if (rec.hasUnclear) " • Verify Unclear Items" else "",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (rec.hasUnclear) ext.warningAmber else ext.verifiedGreen,
                            )
                            IconButton(onClick = { viewModel.deleteRecord(rec.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete record")
                            }
                        }
                        Text(
                            text = rec.editedText.take(220),
                            style = MaterialTheme.typography.bodySmall,
                        )
                        if (rec.medicinesSummary.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = rec.medicinesSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCamera) {
        CameraXCaptureDialog(
            title = strings.medicalTitle,
            onCaptured = { bitmap ->
                showCamera = false
                viewModel.setPrescriptionImage(bitmap)
            },
            onDismiss = { showCamera = false },
        )
    }
}
