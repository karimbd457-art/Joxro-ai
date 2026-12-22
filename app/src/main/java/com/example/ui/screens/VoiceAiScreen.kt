package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.jexoraStrings
import com.example.ui.components.JexoraGlassCard
import com.example.ui.theme.LocalJexoraColors
import com.example.ui.viewmodel.TranslationSource
import com.example.ui.viewmodel.VoiceAiViewModel
import com.example.ui.viewmodel.VoicePhase
import com.example.ui.viewmodel.VoiceStudioMode
import java.util.Locale

@Composable
fun VoiceAiScreen(
    viewModel: VoiceAiViewModel,
    onSelectLanguage: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = jexoraStrings
    val currentLanguage = LocalAppLanguage.current
    val ext = LocalJexoraColors.current
    val context = LocalContext.current

    val studioMode by viewModel.studioMode.collectAsStateWithLifecycle()
    val phase by viewModel.phase.collectAsStateWithLifecycle()
    val transcript by viewModel.transcript.collectAsStateWithLifecycle()
    val aiReply by viewModel.aiReply.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val autoSpeak by viewModel.autoSpeak.collectAsStateWithLifecycle()
    val speechRate by viewModel.speechRate.collectAsStateWithLifecycle()
    val logs by viewModel.voiceLogs.collectAsStateWithLifecycle()

    val sourceLang by viewModel.sourceLang.collectAsStateWithLifecycle()
    val targetLang by viewModel.targetLang.collectAsStateWithLifecycle()
    val continuousTranslate by viewModel.continuousTranslate.collectAsStateWithLifecycle()
    val isLiveLoopActive by viewModel.isLiveLoopActive.collectAsStateWithLifecycle()
    val liveSourceText by viewModel.liveSourceText.collectAsStateWithLifecycle()
    val liveTranslatedText by viewModel.liveTranslatedText.collectAsStateWithLifecycle()
    val translationTurns by viewModel.translationTurns.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    var fallbackText by remember { mutableStateOf("") }
    var translateTypedText by remember { mutableStateOf("") }
    var ttsReady by remember { mutableStateOf(false) }

    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var restartLoopRunnable by remember { mutableStateOf<Runnable?>(null) }

    val latestStudioMode by rememberUpdatedState(studioMode)
    val latestCurrentLanguage by rememberUpdatedState(currentLanguage)
    val latestSourceLang by rememberUpdatedState(sourceLang)
    val latestContinuous by rememberUpdatedState(continuousTranslate)
    val latestLoopActive by rememberUpdatedState(isLiveLoopActive)
    val latestSpeechRate by rememberUpdatedState(speechRate)

    LaunchedEffect(statusMessage) {
        if (statusMessage == "SAVED") {
            Toast.makeText(context, strings.transcriptSavedLabel, Toast.LENGTH_SHORT).show()
            viewModel.clearStatusMessage()
        }
    }

    val speechRecognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    fun cancelScheduledRestart() {
        restartLoopRunnable?.let { mainHandler.removeCallbacks(it) }
        restartLoopRunnable = null
    }

    val ttsRef = remember { arrayOfNulls<TextToSpeech>(1) }
    var beginListeningRef: (() -> Unit)? = remember { null }

    fun scheduleLoopRestart(delayMs: Long = 350L) {
        cancelScheduledRestart()
        val runnable = Runnable {
            if (latestStudioMode == VoiceStudioMode.TRANSLATE && latestLoopActive && latestContinuous) {
                beginListeningRef?.invoke()
            }
        }
        restartLoopRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    val tts = remember(context) {
        var instance: TextToSpeech? = null
        instance = TextToSpeech(context) { status ->
            ttsReady = (status == TextToSpeech.SUCCESS)
            if (ttsReady) {
                instance?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        mainHandler.post {
                            viewModel.setPhase(VoicePhase.IDLE)
                            if (latestStudioMode == VoiceStudioMode.TRANSLATE && latestLoopActive && latestContinuous) {
                                scheduleLoopRestart(350L)
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        mainHandler.post {
                            viewModel.setPhase(VoicePhase.IDLE)
                            if (latestStudioMode == VoiceStudioMode.TRANSLATE && latestLoopActive && latestContinuous) {
                                scheduleLoopRestart(450L)
                            }
                        }
                    }
                })
            }
        }
        ttsRef[0] = instance
        instance
    }

    DisposableEffect(Unit) {
        onDispose {
            cancelScheduledRestart()
            tts.stop()
            tts.shutdown()
            speechRecognizer?.destroy()
        }
    }

    fun speakOut(text: String, language: AppLanguage) {
        if (!ttsReady) {
            mainHandler.post {
                viewModel.setPhase(VoicePhase.IDLE)
                if (latestStudioMode == VoiceStudioMode.TRANSLATE && latestLoopActive && latestContinuous) {
                    scheduleLoopRestart(350L)
                }
            }
            return
        }
        val locale = Locale.forLanguageTag(language.speechLocaleTag)
        tts.language = locale
        tts.setSpeechRate(latestSpeechRate)
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jexora_voice_${System.currentTimeMillis()}")
    }

    fun stopAllAudioAndLoop() {
        cancelScheduledRestart()
        viewModel.setLiveLoopActive(false)
        speechRecognizer?.stopListening()
        speechRecognizer?.cancel()
        tts.stop()
        viewModel.setPhase(VoicePhase.IDLE)
    }

    fun beginListening() {
        val recognizer = speechRecognizer
        if (recognizer == null) {
            viewModel.setLiveLoopActive(false)
            viewModel.setError("On-device Speech Recognition service is not installed. Use the text prompt below.")
            return
        }
        cancelScheduledRestart()
        tts.stop()
        val modeAtStart = latestStudioMode
        val sourceAtStart = latestSourceLang
        val uiLangAtStart = latestCurrentLanguage

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                viewModel.setPhase(VoicePhase.LISTENING)
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                val isQuietTimeout = error == SpeechRecognizer.ERROR_NO_MATCH ||
                    error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                if (modeAtStart == VoiceStudioMode.TRANSLATE &&
                    isQuietTimeout &&
                    latestLoopActive &&
                    latestContinuous
                ) {
                    scheduleLoopRestart(400L)
                    return
                }
                viewModel.setLiveLoopActive(false)
                viewModel.setError("Could not capture clear speech (code $error). Try again or type below.")
            }

            override fun onResults(results: Bundle?) {
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (spoken.isNotBlank()) {
                    if (modeAtStart == VoiceStudioMode.TRANSLATE) {
                        viewModel.submitLiveTranslation(spoken) { translated, tgtLang ->
                            speakOut(translated, tgtLang)
                        }
                    } else {
                        viewModel.submitVoiceQuery(spoken, uiLangAtStart) { reply ->
                            speakOut(reply, uiLangAtStart)
                        }
                    }
                } else if (modeAtStart == VoiceStudioMode.TRANSLATE && latestLoopActive && latestContinuous) {
                    scheduleLoopRestart(350L)
                } else {
                    viewModel.setPhase(VoicePhase.IDLE)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!partial.isNullOrBlank()) {
                    if (modeAtStart == VoiceStudioMode.TRANSLATE) {
                        viewModel.updateLiveSourceText(partial)
                    } else {
                        viewModel.updateTranscript(partial)
                    }
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            if (modeAtStart == VoiceStudioMode.TRANSLATE) {
                if (sourceAtStart != TranslationSource.AUTO) {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, sourceAtStart.speechLocaleTag)
                }
            } else {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, uiLangAtStart.speechLocaleTag)
            }
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        recognizer.startListening(intent)
    }
    beginListeningRef = { beginListening() }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (latestStudioMode == VoiceStudioMode.TRANSLATE && latestContinuous) {
                viewModel.setLiveLoopActive(true)
            }
            beginListening()
        } else {
            viewModel.setLiveLoopActive(false)
            Toast.makeText(context, strings.micPermissionNeeded, Toast.LENGTH_LONG).show()
        }
    }

    fun startMicWithPermission(enableLoop: Boolean) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            if (enableLoop) viewModel.setLiveLoopActive(true)
            beginListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun copyText(value: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("JEXORA Translation", value))
        Toast.makeText(context, strings.copiedToClipboard, Toast.LENGTH_SHORT).show()
    }

    fun shareTranslation(source: String, translated: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "$source\n\n$translated")
        }
        context.startActivity(Intent.createChooser(intent, strings.shareAnswer))
    }

    val infinite = rememberInfiniteTransition(label = "voice_orb")
    val pulse by infinite.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 620.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = strings.voiceTitle,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(10.dp))

            // Mode switcher: AI Voice Chat vs Live Translate
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth(),
            ) {
                SegmentedButton(
                    selected = studioMode == VoiceStudioMode.CHAT,
                    onClick = {
                        stopAllAudioAndLoop()
                        viewModel.setStudioMode(VoiceStudioMode.CHAT)
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = { Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("voice_mode_chat"),
                ) {
                    Text(strings.voiceChatTab, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                SegmentedButton(
                    selected = studioMode == VoiceStudioMode.TRANSLATE,
                    onClick = {
                        stopAllAudioAndLoop()
                        viewModel.setStudioMode(VoiceStudioMode.TRANSLATE)
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = { Icon(Icons.Rounded.Translate, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("voice_mode_translate"),
                ) {
                    Text(strings.liveTranslateTab, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (studioMode == VoiceStudioMode.TRANSLATE) {
                LiveTranslateSection(
                    phase = phase,
                    sourceLang = sourceLang,
                    targetLang = targetLang,
                    continuousTranslate = continuousTranslate,
                    isLiveLoopActive = isLiveLoopActive,
                    autoSpeak = autoSpeak,
                    speechRate = speechRate,
                    liveSourceText = liveSourceText,
                    liveTranslatedText = liveTranslatedText,
                    typedInput = translateTypedText,
                    errorMessage = errorMessage,
                    turns = translationTurns,
                    onSelectSource = { viewModel.setSourceLanguage(it) },
                    onSelectTarget = { viewModel.setTargetLanguage(it) },
                    onSwapLanguages = { viewModel.swapLanguages(currentLanguage) },
                    onOrbToggle = {
                        if (isLiveLoopActive || phase == VoicePhase.LISTENING || phase == VoicePhase.SPEAKING) {
                            stopAllAudioAndLoop()
                        } else {
                            startMicWithPermission(enableLoop = continuousTranslate)
                        }
                    },
                    onStopAudio = { stopAllAudioAndLoop() },
                    onContinuousChange = { viewModel.setContinuousTranslate(it) },
                    onAutoSpeakChange = { viewModel.setAutoSpeak(it) },
                    onSpeechRateChange = { viewModel.setSpeechRate(it) },
                    onTypedInputChange = { translateTypedText = it },
                    onSendTyped = {
                        val q = translateTypedText
                        translateTypedText = ""
                        cancelScheduledRestart()
                        viewModel.submitLiveTranslation(q) { translated, tgtLang ->
                            speakOut(translated, tgtLang)
                        }
                    },
                    onReplay = { text, lang ->
                        cancelScheduledRestart()
                        viewModel.setPhase(VoicePhase.SPEAKING)
                        speakOut(text, lang)
                    },
                    onCopy = { copyText(it) },
                    onShare = { src, tgt -> shareTranslation(src, tgt) },
                    onSaveTurn = { viewModel.saveTranslationTurn(it) },
                    onClearSession = {
                        stopAllAudioAndLoop()
                        viewModel.clearTranslationSession()
                    },
                )
            } else {
                // Existing AI Voice Chat mode preserved intact
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = lang == currentLanguage,
                            onClick = { onSelectLanguage(lang) },
                            label = { Text(lang.nativeName) },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Box(
                    modifier = Modifier
                        .size(210.dp)
                        .clickable {
                            when (phase) {
                                VoicePhase.LISTENING -> {
                                    speechRecognizer?.stopListening()
                                    viewModel.setPhase(VoicePhase.IDLE)
                                }
                                VoicePhase.SPEAKING -> {
                                    tts.stop()
                                    viewModel.setPhase(VoicePhase.IDLE)
                                }
                                else -> startMicWithPermission(enableLoop = false)
                            }
                        }
                        .testTag("voice_orb_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val activeFactor = if (phase == VoicePhase.LISTENING || phase == VoicePhase.SPEAKING) pulse else 1f
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(ext.cyanAccent.copy(alpha = 0.25f), ext.purpleAccent.copy(alpha = 0.02f))
                            ),
                            radius = (size.minDimension / 2f) * activeFactor,
                        )
                        drawCircle(
                            color = ext.cyanAccent.copy(alpha = 0.45f),
                            radius = (size.minDimension * 0.43f) * activeFactor,
                            style = Stroke(width = 2.dp.toPx()),
                        )
                    }
                    Image(
                        painter = painterResource(id = R.drawable.img_voice_orb_1796479826546),
                        contentDescription = strings.tapToSpeak,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(144.dp)
                            .clip(CircleShape),
                    )
                    Icon(
                        imageVector = when (phase) {
                            VoicePhase.LISTENING -> Icons.Rounded.GraphicEq
                            VoicePhase.SPEAKING -> Icons.AutoMirrored.Rounded.VolumeUp
                            else -> Icons.Rounded.Mic
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier
                            .size(34.dp)
                            .background(ext.electricBlue.copy(alpha = 0.72f), CircleShape)
                            .padding(6.dp),
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = when (phase) {
                        VoicePhase.IDLE -> strings.tapToSpeak
                        VoicePhase.LISTENING -> strings.listening
                        VoicePhase.THINKING -> strings.thinking
                        VoicePhase.SPEAKING -> strings.speaking
                        VoicePhase.ERROR -> errorMessage ?: "Error"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (phase == VoicePhase.ERROR) MaterialTheme.colorScheme.error else ext.cyanAccent,
                    textAlign = TextAlign.Center,
                )

                if (phase == VoicePhase.SPEAKING) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            tts.stop()
                            viewModel.setPhase(VoicePhase.IDLE)
                        },
                        modifier = Modifier.testTag("voice_stop_tts_button"),
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.stopSpeaking)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                JexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(strings.autoSpeakResponses, style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = autoSpeak,
                            onCheckedChange = { viewModel.setAutoSpeak(it) },
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${String.format(Locale.US, "%.1fx", speechRate)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = speechRate,
                        onValueChange = { viewModel.setSpeechRate(it) },
                        valueRange = 0.6f..1.6f,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (transcript.isNotBlank() || aiReply.isNotBlank()) {
                    JexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                        if (transcript.isNotBlank()) {
                            Text("You:", style = MaterialTheme.typography.labelMedium, color = ext.cyanAccent)
                            Text(transcript, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (aiReply.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("JEXORA AI:", style = MaterialTheme.typography.labelMedium, color = ext.purpleAccent)
                                OutlinedButton(onClick = {
                                    viewModel.setPhase(VoicePhase.SPEAKING)
                                    speakOut(aiReply, currentLanguage)
                                }) {
                                    Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(strings.replayLabel)
                                }
                            }
                            Text(aiReply, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = fallbackText,
                        onValueChange = { fallbackText = it },
                        placeholder = { Text(strings.voiceTypeFallbackHint) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("voice_text_input"),
                    )
                    FilledIconButton(
                        onClick = {
                            val q = fallbackText
                            fallbackText = ""
                            viewModel.submitVoiceQuery(q, currentLanguage) { reply -> speakOut(reply, currentLanguage) }
                        },
                        enabled = fallbackText.isNotBlank(),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("voice_send_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send")
                    }
                }

                if (logs.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = strings.chatHistory,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    logs.take(6).forEach { log ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(log.userTranscript, style = MaterialTheme.typography.labelLarge, color = ext.cyanAccent)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(log.aiResponse, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
