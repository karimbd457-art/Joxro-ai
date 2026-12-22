package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.localization.AppLanguage
import com.example.data.ai.JexoraAiService
import com.example.data.model.VoiceLog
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

enum class VoicePhase {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    ERROR,
}

enum class VoiceStudioMode {
    CHAT,
    TRANSLATE,
}

enum class TranslationSource(
    val code: String,
    val speechLocaleTag: String,
    val promptLabel: String,
) {
    AUTO("auto", "", "Auto-detect language (English, Bengali, or Arabic)"),
    ENGLISH("en", "en-US", "English"),
    BENGALI("bn", "bn-BD", "Bengali (বাংলা)"),
    ARABIC("ar", "ar-SA", "Arabic (العربية)");

    fun toAppLanguageOrNull(): AppLanguage? = when (this) {
        AUTO -> null
        ENGLISH -> AppLanguage.ENGLISH
        BENGALI -> AppLanguage.BENGALI
        ARABIC -> AppLanguage.ARABIC
    }

    companion object {
        fun fromAppLanguage(lang: AppLanguage): TranslationSource = when (lang) {
            AppLanguage.ENGLISH -> ENGLISH
            AppLanguage.BENGALI -> BENGALI
            AppLanguage.ARABIC -> ARABIC
        }
    }
}

data class TranslationTurn(
    val id: String,
    val sourceCode: String,
    val targetLanguage: AppLanguage,
    val sourceText: String,
    val translatedText: String,
    val saved: Boolean = false,
)

class VoiceAiViewModel(
    private val repository: AiWorkspaceRepository,
    private val aiService: JexoraAiService,
    private val currentUserId: String,
) : ViewModel() {

    val voiceLogs: StateFlow<List<VoiceLog>> = repository.observeVoiceLogs(currentUserId)
        .catch { error ->
            val fe = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fe == null && error is CancellationException) throw error
            Log.w("VoiceVM", "Voice logs observe error", fe ?: error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _studioMode = MutableStateFlow(VoiceStudioMode.CHAT)
    val studioMode: StateFlow<VoiceStudioMode> = _studioMode.asStateFlow()

    private val _phase = MutableStateFlow(VoicePhase.IDLE)
    val phase: StateFlow<VoicePhase> = _phase.asStateFlow()

    private val _transcript = MutableStateFlow("")
    val transcript: StateFlow<String> = _transcript.asStateFlow()

    private val _aiReply = MutableStateFlow("")
    val aiReply: StateFlow<String> = _aiReply.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _autoSpeak = MutableStateFlow(true)
    val autoSpeak: StateFlow<Boolean> = _autoSpeak.asStateFlow()

    private val _speechRate = MutableStateFlow(1.0f)
    val speechRate: StateFlow<Float> = _speechRate.asStateFlow()

    // Live Translate state
    private val _sourceLang = MutableStateFlow(TranslationSource.AUTO)
    val sourceLang: StateFlow<TranslationSource> = _sourceLang.asStateFlow()

    private val _targetLang = MutableStateFlow(AppLanguage.BENGALI)
    val targetLang: StateFlow<AppLanguage> = _targetLang.asStateFlow()

    private val _continuousTranslate = MutableStateFlow(true)
    val continuousTranslate: StateFlow<Boolean> = _continuousTranslate.asStateFlow()

    private val _isLiveLoopActive = MutableStateFlow(false)
    val isLiveLoopActive: StateFlow<Boolean> = _isLiveLoopActive.asStateFlow()

    private val _liveSourceText = MutableStateFlow("")
    val liveSourceText: StateFlow<String> = _liveSourceText.asStateFlow()

    private val _liveTranslatedText = MutableStateFlow("")
    val liveTranslatedText: StateFlow<String> = _liveTranslatedText.asStateFlow()

    private val _translationTurns = MutableStateFlow<List<TranslationTurn>>(emptyList())
    val translationTurns: StateFlow<List<TranslationTurn>> = _translationTurns.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun setStudioMode(mode: VoiceStudioMode) {
        _studioMode.value = mode
        if (mode != VoiceStudioMode.TRANSLATE) {
            _isLiveLoopActive.value = false
        }
        _errorMessage.value = null
        _phase.value = VoicePhase.IDLE
    }

    fun setPhase(phase: VoicePhase) {
        _phase.value = phase
    }

    fun updateTranscript(text: String) {
        _transcript.value = text
    }

    fun updateLiveSourceText(text: String) {
        _liveSourceText.value = text
    }

    fun setAutoSpeak(enabled: Boolean) {
        _autoSpeak.value = enabled
    }

    fun setSpeechRate(rate: Float) {
        _speechRate.value = rate.coerceIn(0.6f, 1.6f)
    }

    fun setSourceLanguage(source: TranslationSource) {
        _sourceLang.value = source
    }

    fun setTargetLanguage(target: AppLanguage) {
        _targetLang.value = target
    }

    fun setContinuousTranslate(enabled: Boolean) {
        _continuousTranslate.value = enabled
        if (!enabled) {
            _isLiveLoopActive.value = false
        }
    }

    fun setLiveLoopActive(active: Boolean) {
        _isLiveLoopActive.value = active
        if (!active && _phase.value == VoicePhase.LISTENING) {
            _phase.value = VoicePhase.IDLE
        }
    }

    fun swapLanguages(fallbackUiLanguage: AppLanguage) {
        val currentSource = _sourceLang.value
        val currentTarget = _targetLang.value
        val newTarget = currentSource.toAppLanguageOrNull()
            ?: if (currentTarget == AppLanguage.ENGLISH) fallbackUiLanguage.takeIf { it != AppLanguage.ENGLISH } ?: AppLanguage.BENGALI else AppLanguage.ENGLISH
        _sourceLang.value = TranslationSource.fromAppLanguage(currentTarget)
        _targetLang.value = newTarget
    }

    fun setError(message: String) {
        _errorMessage.value = message
        _phase.value = VoicePhase.ERROR
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun clearTranslationSession() {
        _liveSourceText.value = ""
        _liveTranslatedText.value = ""
        _translationTurns.value = emptyList()
        _errorMessage.value = null
        _phase.value = VoicePhase.IDLE
    }

    fun submitVoiceQuery(
        spokenText: String,
        language: AppLanguage,
        onSpeakReply: (String) -> Unit,
    ) {
        val clean = spokenText.trim()
        if (clean.isEmpty()) {
            _phase.value = VoicePhase.IDLE
            return
        }
        _transcript.value = clean
        _errorMessage.value = null
        _phase.value = VoicePhase.THINKING

        viewModelScope.launch {
            try {
                val reply = aiService.generateVoiceReply(clean, language)
                _aiReply.value = reply
                repository.saveVoiceLog(currentUserId, language.code, clean, reply)
                if (_autoSpeak.value) {
                    _phase.value = VoicePhase.SPEAKING
                    onSpeakReply(reply)
                } else {
                    _phase.value = VoicePhase.IDLE
                }
            } catch (e: TimeoutCancellationException) {
                _errorMessage.value = "Voice AI timed out. Please try again."
                _phase.value = VoicePhase.ERROR
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("VoiceVM", "Voice query failed", e)
                _errorMessage.value = e.localizedMessage ?: "Voice AI failed."
                _phase.value = VoicePhase.ERROR
            }
        }
    }

    /**
     * Streams live translation without writing anything to Firestore.
     * Transcripts are saved only when the user explicitly taps Save.
     */
    fun submitLiveTranslation(
        spokenText: String,
        onSpeakTranslated: (String, AppLanguage) -> Unit,
    ) {
        val clean = spokenText.trim()
        if (clean.isEmpty()) {
            _phase.value = VoicePhase.IDLE
            return
        }
        val source = _sourceLang.value
        val target = _targetLang.value
        _liveSourceText.value = clean
        _liveTranslatedText.value = ""
        _errorMessage.value = null
        _phase.value = VoicePhase.THINKING

        viewModelScope.launch {
            try {
                var latest = ""
                aiService.streamLiveTranslation(
                    spokenText = clean,
                    sourceLangLabel = source.promptLabel,
                    targetLanguage = target,
                ).collect { partial ->
                    latest = partial
                    _liveTranslatedText.value = partial
                }
                val finalTranslation = latest.trim()
                if (finalTranslation.isNotEmpty()) {
                    val turn = TranslationTurn(
                        id = "${System.currentTimeMillis()}_${_translationTurns.value.size}",
                        sourceCode = source.code,
                        targetLanguage = target,
                        sourceText = clean,
                        translatedText = finalTranslation,
                        saved = false,
                    )
                    _translationTurns.value = listOf(turn) + _translationTurns.value.take(29)
                    if (_autoSpeak.value) {
                        _phase.value = VoicePhase.SPEAKING
                        onSpeakTranslated(finalTranslation, target)
                    } else {
                        _phase.value = VoicePhase.IDLE
                    }
                } else {
                    _phase.value = VoicePhase.IDLE
                }
            } catch (e: TimeoutCancellationException) {
                _errorMessage.value = "Live translation timed out. Please try again."
                _phase.value = VoicePhase.ERROR
                _isLiveLoopActive.value = false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("VoiceVM", "Live translation failed", e)
                _errorMessage.value = e.localizedMessage ?: "Live translation failed."
                _phase.value = VoicePhase.ERROR
                _isLiveLoopActive.value = false
            }
        }
    }

    fun saveTranslationTurn(turn: TranslationTurn) {
        if (turn.saved) return
        viewModelScope.launch {
            val labeledSource = "[TRANSLATE ${turn.sourceCode.uppercase()} -> ${turn.targetLanguage.code.uppercase()}] ${turn.sourceText}"
            repository.saveVoiceLog(
                uid = currentUserId,
                language = turn.targetLanguage.code,
                userTranscript = labeledSource,
                aiResponse = turn.translatedText,
            ).onSuccess {
                _translationTurns.value = _translationTurns.value.map {
                    if (it.id == turn.id) it.copy(saved = true) else it
                }
                _statusMessage.value = "SAVED"
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Could not save transcript."
            }
        }
    }
}
