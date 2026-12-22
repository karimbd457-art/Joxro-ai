package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.firebase.extractFirestoreMessage
import com.example.core.localization.AppLanguage
import com.example.core.util.ImageEncodingUtil
import com.example.data.ai.JexoraAiService
import com.example.data.model.VisionScan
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

sealed interface VisionUiState {
    data object Idle : VisionUiState
    data object UploadingAndScanning : VisionUiState
    data class Streaming(val text: String) : VisionUiState
    data class Success(val text: String) : VisionUiState
    data class Error(val message: String) : VisionUiState
}

class VisionViewModel(
    private val repository: AiWorkspaceRepository,
    private val aiService: JexoraAiService,
    private val currentUserId: String,
) : ViewModel() {

    val scanHistory: StateFlow<List<VisionScan>> = repository.observeVisionScans(currentUserId)
        .catch { error ->
            val fe = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fe == null && error is CancellationException) throw error
            Log.w("VisionVM", "Vision history error", fe ?: error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _selectedBitmap = MutableStateFlow<Bitmap?>(null)
    val selectedBitmap: StateFlow<Bitmap?> = _selectedBitmap.asStateFlow()

    private val _uiState = MutableStateFlow<VisionUiState>(VisionUiState.Idle)
    val uiState: StateFlow<VisionUiState> = _uiState.asStateFlow()

    fun setImage(bitmap: Bitmap?) {
        _selectedBitmap.value = bitmap
        _uiState.value = VisionUiState.Idle
    }

    fun analyzeImage(mode: String, customPrompt: String, language: AppLanguage) {
        val bitmap = _selectedBitmap.value ?: return
        viewModelScope.launch {
            _uiState.value = VisionUiState.UploadingAndScanning
            try {
                var finalAnalysis = ""
                aiService.streamVisionAnalysis(
                    bitmap = bitmap,
                    mode = mode,
                    customPrompt = customPrompt,
                    language = language,
                ).collect { partial ->
                    finalAnalysis = partial
                    _uiState.value = VisionUiState.Streaming(partial)
                }

                if (finalAnalysis.isNotBlank()) {
                    _uiState.value = VisionUiState.Success(finalAnalysis)
                    val thumb = ImageEncodingUtil.encodeBitmapToDataUri(bitmap, maxDimension = 260, quality = 65)
                    val saveRes = repository.saveVisionScan(
                        uid = currentUserId,
                        mode = mode,
                        prompt = customPrompt,
                        analysis = finalAnalysis,
                        thumbnailData = thumb,
                    )
                    saveRes.onFailure { err ->
                        Log.w("VisionVM", "Failed to save scan: ${extractFirestoreMessage(err, "")}")
                    }
                } else {
                    _uiState.value = VisionUiState.Error("Vision AI returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                _uiState.value = VisionUiState.Error("Vision analysis timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("VisionVM", "Vision analysis failed", e)
                _uiState.value = VisionUiState.Error(e.localizedMessage ?: "Vision analysis failed.")
            }
        }
    }
}
