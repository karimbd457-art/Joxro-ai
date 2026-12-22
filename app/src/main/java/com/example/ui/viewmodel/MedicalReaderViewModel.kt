package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.firebase.extractFirestoreMessage
import com.example.core.localization.AppLanguage
import com.example.data.ai.JexoraAiService
import com.example.data.ai.MedicalAnalysisResult
import com.example.data.model.MedicalRecord
import com.example.data.repository.AiWorkspaceRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface MedicalUiState {
    data object Idle : MedicalUiState
    data object Analyzing : MedicalUiState
    data class Ready(val result: MedicalAnalysisResult) : MedicalUiState
    data class Error(val message: String) : MedicalUiState
}

class MedicalReaderViewModel(
    private val repository: AiWorkspaceRepository,
    private val aiService: JexoraAiService,
    private val currentUserId: String,
) : ViewModel() {

    val savedRecords: StateFlow<List<MedicalRecord>> = repository.observeMedicalRecords(currentUserId)
        .catch { error ->
            val fe = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fe == null && error is CancellationException) throw error
            Log.w("MedicalVM", "Medical records observe error", fe ?: error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _selectedBitmap = MutableStateFlow<Bitmap?>(null)
    val selectedBitmap: StateFlow<Bitmap?> = _selectedBitmap.asStateFlow()

    private val _uiState = MutableStateFlow<MedicalUiState>(MedicalUiState.Idle)
    val uiState: StateFlow<MedicalUiState> = _uiState.asStateFlow()

    private val _editableExtractedText = MutableStateFlow("")
    val editableExtractedText: StateFlow<String> = _editableExtractedText.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun setPrescriptionImage(bitmap: Bitmap?) {
        _selectedBitmap.value = bitmap
        _uiState.value = MedicalUiState.Idle
        _editableExtractedText.value = ""
        _statusMessage.value = null
    }

    fun updateEditableText(newText: String) {
        _editableExtractedText.value = newText
    }

    fun analyzePrescription(language: AppLanguage) {
        val bitmap = _selectedBitmap.value ?: return
        viewModelScope.launch {
            _uiState.value = MedicalUiState.Analyzing
            _statusMessage.value = null
            try {
                val result = aiService.analyzePrescription(bitmap, language)
                _editableExtractedText.value = result.rawExtractedText
                _uiState.value = MedicalUiState.Ready(result)
            } catch (e: TimeoutCancellationException) {
                _uiState.value = MedicalUiState.Error("Prescription analysis timed out. Please retry with a clearer photo.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("MedicalVM", "Prescription analysis failed", e)
                _uiState.value = MedicalUiState.Error(e.localizedMessage ?: "Failed to analyze prescription.")
            }
        }
    }

    fun saveCurrentRecord() {
        val state = _uiState.value as? MedicalUiState.Ready ?: return
        val result = state.result
        val summary = result.medicines.joinToString("\n") { med ->
            "• ${med.name} | Dose: ${med.dosage} | Freq: ${med.frequency} | Dur: ${med.duration} [${med.confidence}]"
        }
        val warningsText = result.handwritingWarnings.joinToString("\n")
        val hasUnclear = result.overallConfidence != "HIGH" ||
            result.handwritingWarnings.isNotEmpty() ||
            result.medicines.any { it.unclear }

        viewModelScope.launch {
            val res = repository.saveMedicalRecord(
                uid = currentUserId,
                rawText = result.rawExtractedText,
                editedText = _editableExtractedText.value.ifBlank { result.rawExtractedText },
                overallConfidence = result.overallConfidence,
                warnings = warningsText,
                medicinesSummary = summary,
                hasUnclear = hasUnclear,
            )
            res.onSuccess {
                _statusMessage.value = "Medical record saved securely."
            }.onFailure { err ->
                _statusMessage.value = extractFirestoreMessage(err, "Failed to save medical record.")
            }
        }
    }

    fun deleteRecord(recordId: String) {
        viewModelScope.launch {
            repository.deleteMedicalRecord(currentUserId, recordId)
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }
}
