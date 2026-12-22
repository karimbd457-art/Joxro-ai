package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.jexoraStrings
import com.example.core.util.ImageEncodingUtil
import com.example.data.model.AiMessage
import com.example.ui.components.JexoraAnimatedLoader
import com.example.ui.components.JexoraEmptyState
import com.example.ui.components.JexoraGlassCard
import com.example.ui.theme.LocalJexoraColors
import com.example.ui.viewmodel.AiAssistantViewModel
import com.example.ui.viewmodel.AiStreamState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantScreen(
    viewModel: AiAssistantViewModel,
    modifier: Modifier = Modifier,
) {
    val strings = jexoraStrings
    val language = LocalAppLanguage.current
    val ext = LocalJexoraColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val threads by viewModel.threads.collectAsStateWithLifecycle()
    val activeThreadId by viewModel.activeThreadId.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val streamState by viewModel.streamState.collectAsStateWithLifecycle()
    val attachedBitmap by viewModel.attachedBitmap.collectAsStateWithLifecycle()
    val attachedDoc by viewModel.attachedDocument.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    var showHistorySheet by remember { mutableStateOf(false) }
    var isDictating by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, streamState) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = ImageEncodingUtil.decodeBitmapFromUri(context, uri, 1280)
                viewModel.attachImage(bmp)
            }
        }
    }

    val docPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                ImageEncodingUtil.readDocumentAttachment(context, uri)
                    .onSuccess { viewModel.attachDocument(it) }
                    .onFailure { Toast.makeText(context, it.localizedMessage ?: "File error", Toast.LENGTH_SHORT).show() }
            }
        }
    }

    val speechRecognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) SpeechRecognizer.createSpeechRecognizer(context) else null
    }
    DisposableEffect(speechRecognizer) {
        onDispose { speechRecognizer?.destroy() }
    }

    fun startDictation() {
        val recognizer = speechRecognizer
        if (recognizer == null) {
            Toast.makeText(context, "Speech recognition service unavailable on this device.", Toast.LENGTH_SHORT).show()
            return
        }
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { isDictating = true }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isDictating = false }
            override fun onError(error: Int) { isDictating = false }
            override fun onResults(results: Bundle?) {
                isDictating = false
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!text.isNullOrBlank()) {
                    inputText = if (inputText.isBlank()) text else "$inputText $text"
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.speechLocaleTag)
        }
        recognizer.startListening(intent)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startDictation()
        else Toast.makeText(context, strings.micPermissionNeeded, Toast.LENGTH_SHORT).show()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
    ) {
        // Top action bar for New Chat & History
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AssistChip(
                onClick = { viewModel.startNewConversation() },
                label = { Text(strings.newConversation) },
                leadingIcon = { Icon(Icons.Rounded.AddComment, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("ai_new_chat_button"),
            )
            AssistChip(
                onClick = { showHistorySheet = true },
                label = { Text("${strings.chatHistory} (${threads.size})") },
                leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("ai_history_button"),
            )
        }

        // Chat Messages Area
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (messages.isEmpty() && streamState is AiStreamState.Idle) {
                JexoraEmptyState(
                    icon = Icons.Rounded.AutoAwesome,
                    title = strings.aiEmptyTitle,
                    subtitle = strings.aiEmptySubtitle,
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(messages, key = { it.id.ifEmpty { it.hashCode().toString() } }) { msg ->
                        AiMessageBubble(
                            message = msg,
                            onCopy = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("JEXORA AI", msg.text))
                                Toast.makeText(context, strings.copiedToClipboard, Toast.LENGTH_SHORT).show()
                            },
                            onShare = {
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, msg.text)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, strings.shareAnswer))
                            },
                        )
                    }

                    when (val state = streamState) {
                        is AiStreamState.Loading -> {
                            item(key = "loading_bubble") {
                                JexoraGlassCard(modifier = Modifier.fillMaxWidth(0.85f)) {
                                    JexoraAnimatedLoader(label = strings.thinking)
                                }
                            }
                        }
                        is AiStreamState.Streaming -> {
                            item(key = "streaming_bubble") {
                                AiMessageBubble(
                                    message = AiMessage(role = "model", text = state.partialText),
                                    onCopy = {},
                                    onShare = {},
                                    isStreaming = true,
                                )
                            }
                        }
                        is AiStreamState.Error -> {
                            item(key = "error_bubble") {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = state.message,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.weight(1f),
                                        )
                                        TextButton(onClick = { viewModel.clearError() }) {
                                            Text(strings.cancelLabel)
                                        }
                                    }
                                }
                            }
                        }
                        AiStreamState.Idle -> Unit
                    }
                }
            }
        }

        // Attachment Preview Chip Row
        if (attachedBitmap != null || attachedDoc != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                attachedBitmap?.let { bmp ->
                    Box(modifier = Modifier.size(56.dp)) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Attached image",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, ext.cyanAccent, RoundedCornerShape(12.dp)),
                        )
                        IconButton(
                            onClick = { viewModel.attachImage(null) },
                            modifier = Modifier
                                .size(22.dp)
                                .align(Alignment.TopEnd)
                                .background(Color.Black.copy(alpha = 0.7f), CircleShape),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                    }
                }
                attachedDoc?.let { doc ->
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = doc.fileName,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.widthIn(max = 160.dp),
                            )
                            IconButton(
                                onClick = { viewModel.attachDocument(null) },
                                modifier = Modifier.size(24.dp),
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        // Composer Bar
        JexoraGlassCard(
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text(strings.askAnythingHint) },
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_prompt_input"),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = {
                            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.testTag("ai_attach_image_button"),
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = strings.attachImage, tint = ext.cyanAccent)
                    }
                    IconButton(
                        onClick = {
                            docPicker.launch(arrayOf("application/pdf", "text/*"))
                        },
                        modifier = Modifier.testTag("ai_attach_doc_button"),
                    ) {
                        Icon(Icons.Rounded.AttachFile, contentDescription = strings.attachDocument, tint = ext.purpleAccent)
                    }
                    IconButton(
                        onClick = {
                            if (isDictating) {
                                speechRecognizer?.stopListening()
                                isDictating = false
                            } else {
                                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                                    PackageManager.PERMISSION_GRANTED
                                if (granted) startDictation()
                                else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        modifier = Modifier.testTag("ai_voice_input_button"),
                    ) {
                        Icon(
                            imageVector = if (isDictating) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = strings.voiceInput,
                            tint = if (isDictating) MaterialTheme.colorScheme.error else ext.electricBlue,
                        )
                    }
                }

                val canSend = (inputText.isNotBlank() || attachedBitmap != null || attachedDoc != null) &&
                    streamState !is AiStreamState.Loading && streamState !is AiStreamState.Streaming
                FilledIconButton(
                    onClick = {
                        val prompt = inputText
                        inputText = ""
                        viewModel.sendMessage(prompt, language)
                    },
                    enabled = canSend,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = ext.electricBlue,
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.testTag("ai_send_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send")
                }
            }
        }
    }

    if (showHistorySheet) {
        ModalBottomSheet(onDismissRequest = { showHistorySheet = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text(
                    text = strings.chatHistory,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (threads.isEmpty()) {
                    Text(
                        text = strings.aiEmptySubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                    ) {
                        items(threads, key = { it.id }) { thread ->
                            val isSelected = thread.id == activeThreadId
                            Surface(
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        viewModel.selectThread(thread.id)
                                        showHistorySheet = false
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = thread.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (thread.lastMessage.isNotBlank()) {
                                            Text(
                                                text = thread.lastMessage,
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    IconButton(onClick = { viewModel.deleteThread(thread.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete thread")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiMessageBubble(
    message: AiMessage,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    isStreaming: Boolean = false,
) {
    val isUser = message.role == "user"
    val ext = LocalJexoraColors.current
    val strings = jexoraStrings

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            color = if (isUser) {
                ext.electricBlue
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = if (isUser) 20.dp else 6.dp,
                bottomEnd = if (isUser) 6.dp else 20.dp,
            ),
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth(if (isUser) 0.84f else 0.92f)
                .then(
                    if (!isUser) {
                        Modifier.border(
                            1.dp,
                            Brush.linearGradient(listOf(ext.cyanAccent.copy(alpha = 0.4f), ext.purpleAccent.copy(alpha = 0.3f))),
                            RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp),
                        )
                    } else Modifier
                ),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                if (message.attachmentName.isNotBlank()) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.padding(bottom = 6.dp),
                    ) {
                        Text(
                            text = "📎 ${message.attachmentName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isUser) Color.White else ext.cyanAccent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface,
                )
                if (!isUser && !isStreaming) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(
                            onClick = onCopy,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.copyAnswer, style = MaterialTheme.typography.labelSmall)
                        }
                        TextButton(
                            onClick = onShare,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.shareAnswer, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}
