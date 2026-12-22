package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.firebase.extractFirestoreMessage
import com.example.core.localization.AppLanguage
import com.example.core.util.DocumentAttachment
import com.example.data.ai.JexoraAiService
import com.example.data.model.AiMessage
import com.example.data.model.AiThread
import com.example.data.repository.AiWorkspaceRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AiStreamState {
    data object Idle : AiStreamState
    data object Loading : AiStreamState
    data class Streaming(val partialText: String) : AiStreamState
    data class Error(val message: String) : AiStreamState
}

@OptIn(ExperimentalCoroutinesApi::class)
class AiAssistantViewModel(
    private val repository: AiWorkspaceRepository,
    private val aiService: JexoraAiService,
    private val currentUserId: String,
) : ViewModel() {

    val threads: StateFlow<List<AiThread>> = repository.observeAiThreads(currentUserId)
        .catch { error ->
            val fe = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fe == null && error is CancellationException) throw error
            Log.w("AiAssistantVM", "Threads observe error", fe ?: error)
            _streamState.value = AiStreamState.Error(extractFirestoreMessage(error, "Failed to load chat history"))
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _activeThreadId = MutableStateFlow<String?>(null)
    val activeThreadId: StateFlow<String?> = _activeThreadId.asStateFlow()

    val messages: StateFlow<List<AiMessage>> = _activeThreadId
        .flatMapLatest { threadId ->
            if (threadId == null) flowOf(emptyList())
            else repository.observeAiMessages(currentUserId, threadId)
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    _streamState.value = AiStreamState.Error(extractFirestoreMessage(error, "Failed to load messages"))
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _streamState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val streamState: StateFlow<AiStreamState> = _streamState.asStateFlow()

    private val _attachedBitmap = MutableStateFlow<Bitmap?>(null)
    val attachedBitmap: StateFlow<Bitmap?> = _attachedBitmap.asStateFlow()

    private val _attachedDocument = MutableStateFlow<DocumentAttachment?>(null)
    val attachedDocument: StateFlow<DocumentAttachment?> = _attachedDocument.asStateFlow()

    fun selectThread(threadId: String?) {
        _activeThreadId.value = threadId
        _streamState.value = AiStreamState.Idle
    }

    fun startNewConversation() {
        _activeThreadId.value = null
        _attachedBitmap.value = null
        _attachedDocument.value = null
        _streamState.value = AiStreamState.Idle
    }

    fun attachImage(bitmap: Bitmap?) {
        _attachedBitmap.value = bitmap
    }

    fun attachDocument(doc: DocumentAttachment?) {
        _attachedDocument.value = doc
    }

    fun clearAttachments() {
        _attachedBitmap.value = null
        _attachedDocument.value = null
    }

    fun deleteThread(threadId: String) {
        viewModelScope.launch {
            if (_activeThreadId.value == threadId) {
                _activeThreadId.value = null
            }
            repository.deleteAiThread(currentUserId, threadId)
        }
    }

    fun sendMessage(promptText: String, language: AppLanguage) {
        val image = _attachedBitmap.value
        val doc = _attachedDocument.value
        val trimmed = promptText.trim()
        if (trimmed.isEmpty() && image == null && doc == null) return

        viewModelScope.launch {
            _streamState.value = AiStreamState.Loading
            try {
                var threadId = _activeThreadId.value
                val isFirstMessage = threadId == null
                val titlePreview = trimmed.ifEmpty { doc?.fileName ?: "Visual Query" }.take(60)
                if (threadId == null) {
                    val created = repository.createAiThread(currentUserId, titlePreview, language.code)
                    threadId = created.getOrElse { err ->
                        _streamState.value = AiStreamState.Error(extractFirestoreMessage(err, "Failed to create thread."))
                        return@launch
                    }
                    _activeThreadId.value = threadId
                }

                val historySnapshot = messages.value
                val attachmentName = doc?.fileName ?: if (image != null) "Attached Image" else null
                val attachmentType = doc?.mimeType ?: if (image != null) "image/jpeg" else null
                val displayPrompt = trimmed.ifEmpty { "Analyze attached ${attachmentName ?: "media"}" }

                repository.appendAiMessage(
                    uid = currentUserId,
                    threadId = threadId,
                    role = "user",
                    text = displayPrompt,
                    attachmentName = attachmentName,
                    attachmentType = attachmentType,
                    threadTitleIfNew = if (isFirstMessage) titlePreview else null,
                )

                clearAttachments()

                var finalReply = ""
                aiService.streamChatReply(
                    history = historySnapshot,
                    userPrompt = trimmed,
                    language = language,
                    imageBitmap = image,
                    document = doc,
                ).collect { partial ->
                    finalReply = partial
                    _streamState.value = AiStreamState.Streaming(partial)
                }

                if (finalReply.isNotBlank()) {
                    repository.appendAiMessage(
                        uid = currentUserId,
                        threadId = threadId,
                        role = "model",
                        text = finalReply,
                    )
                    _streamState.value = AiStreamState.Idle
                } else {
                    _streamState.value = AiStreamState.Error("Model returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("AiAssistantVM", "Streaming timed out", e)
                _streamState.value = AiStreamState.Error("Request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AiAssistantVM", "AI chat error", e)
                _streamState.value = AiStreamState.Error(e.localizedMessage ?: "Failed to get AI response.")
            }
        }
    }

    fun clearError() {
        if (_streamState.value is AiStreamState.Error) {
            _streamState.value = AiStreamState.Idle
        }
    }
}
