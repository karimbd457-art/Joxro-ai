package com.example.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.localization.AppLanguage
import com.example.core.localization.jexoraStrings
import com.example.ui.components.JexoraGlassCard
import com.example.ui.theme.LocalJexoraColors
import com.example.ui.viewmodel.TranslationSource
import com.example.ui.viewmodel.TranslationTurn
import com.example.ui.viewmodel.VoicePhase
import java.util.Locale

@Composable
internal fun LiveTranslateSection(
    phase: VoicePhase,
    sourceLang: TranslationSource,
    targetLang: AppLanguage,
    continuousTranslate: Boolean,
    isLiveLoopActive: Boolean,
    autoSpeak: Boolean,
    speechRate: Float,
    liveSourceText: String,
    liveTranslatedText: String,
    typedInput: String,
    errorMessage: String?,
    turns: List<TranslationTurn>,
    onSelectSource: (TranslationSource) -> Unit,
    onSelectTarget: (AppLanguage) -> Unit,
    onSwapLanguages: () -> Unit,
    onOrbToggle: () -> Unit,
    onStopAudio: () -> Unit,
    onContinuousChange: (Boolean) -> Unit,
    onAutoSpeakChange: (Boolean) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onTypedInputChange: (String) -> Unit,
    onSendTyped: () -> Unit,
    onReplay: (String, AppLanguage) -> Unit,
    onCopy: (String) -> Unit,
    onShare: (String, String) -> Unit,
    onSaveTurn: (TranslationTurn) -> Unit,
    onClearSession: () -> Unit,
) {
    val strings = jexoraStrings
    val ext = LocalJexoraColors.current

    val infinite = rememberInfiniteTransition(label = "translate_orb")
    val pulse by infinite.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.13f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "translate_pulse",
    )

    // Language pair selector card with 1-tap swap
    JexoraGlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(12.dp),
    ) {
        Text(
            text = strings.sourceLanguageLabel,
            style = MaterialTheme.typography.labelMedium,
            color = ext.cyanAccent,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TranslationSource.entries.forEach { src ->
                val label = when (src) {
                    TranslationSource.AUTO -> strings.autoDetectLabel
                    TranslationSource.ENGLISH -> AppLanguage.ENGLISH.nativeName
                    TranslationSource.BENGALI -> AppLanguage.BENGALI.nativeName
                    TranslationSource.ARABIC -> AppLanguage.ARABIC.nativeName
                }
                FilterChip(
                    selected = sourceLang == src,
                    onClick = { onSelectSource(src) },
                    label = { Text(label) },
                    modifier = Modifier.testTag("translate_src_${src.code}"),
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            HorizontalDivider(modifier = Modifier.weight(1f))
            FilledTonalIconButton(
                onClick = onSwapLanguages,
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .testTag("translate_swap_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapHoriz,
                    contentDescription = strings.swapLanguagesLabel,
                    tint = ext.cyanAccent,
                )
            }
            HorizontalDivider(modifier = Modifier.weight(1f))
        }

        Text(
            text = strings.targetLanguageLabel,
            style = MaterialTheme.typography.labelMedium,
            color = ext.purpleAccent,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppLanguage.entries.forEach { lang ->
                FilterChip(
                    selected = targetLang == lang,
                    onClick = { onSelectTarget(lang) },
                    label = { Text(lang.nativeName) },
                    modifier = Modifier.testTag("translate_tgt_${lang.code}"),
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(18.dp))

    // Interactive Live Translate Orb
    val isActive = isLiveLoopActive || phase == VoicePhase.LISTENING || phase == VoicePhase.SPEAKING
    Box(
        modifier = Modifier
            .size(196.dp)
            .clickable(onClick = onOrbToggle)
            .testTag("translate_orb_button"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val factor = if (isActive) pulse else 1f
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(
                        (if (isActive) ext.verifiedGreen else ext.purpleAccent).copy(alpha = 0.28f),
                        ext.cyanAccent.copy(alpha = 0.03f),
                    )
                ),
                radius = (size.minDimension / 2f) * factor,
            )
            drawCircle(
                color = (if (isActive) ext.verifiedGreen else ext.purpleAccent).copy(alpha = 0.55f),
                radius = (size.minDimension * 0.43f) * factor,
                style = Stroke(width = 2.dp.toPx()),
            )
        }
        Image(
            painter = painterResource(id = R.drawable.img_voice_orb_1796479826546),
            contentDescription = if (isActive) strings.stopLiveTranslate else strings.startLiveTranslate,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(134.dp)
                .clip(CircleShape),
        )
        Icon(
            imageVector = when {
                phase == VoicePhase.LISTENING -> Icons.Rounded.GraphicEq
                phase == VoicePhase.SPEAKING -> Icons.AutoMirrored.Rounded.VolumeUp
                isLiveLoopActive -> Icons.Rounded.Stop
                else -> Icons.Rounded.Translate
            },
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .size(34.dp)
                .background(
                    (if (isActive) ext.verifiedGreen else ext.purpleAccent).copy(alpha = 0.80f),
                    CircleShape,
                )
                .padding(6.dp),
        )
    }

    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = when (phase) {
            VoicePhase.LISTENING -> strings.listening
            VoicePhase.THINKING -> strings.thinking
            VoicePhase.SPEAKING -> strings.speaking
            VoicePhase.ERROR -> errorMessage ?: "Error"
            VoicePhase.IDLE -> if (isLiveLoopActive) strings.stopLiveTranslate else strings.startLiveTranslate
        },
        style = MaterialTheme.typography.titleMedium,
        color = when {
            phase == VoicePhase.ERROR -> MaterialTheme.colorScheme.error
            isActive -> ext.verifiedGreen
            else -> ext.cyanAccent
        },
        textAlign = TextAlign.Center,
    )

    AnimatedVisibility(visible = phase == VoicePhase.THINKING) {
        LinearProgressIndicator(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
        )
    }

    if (phase == VoicePhase.SPEAKING || isLiveLoopActive) {
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = onStopAudio,
            modifier = Modifier.testTag("translate_stop_button"),
        ) {
            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(strings.stopLiveTranslate)
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Live Output Card
    if (liveSourceText.isNotBlank() || liveTranslatedText.isNotBlank()) {
        val latestTurn = turns.firstOrNull {
            it.sourceText == liveSourceText && it.translatedText == liveTranslatedText
        }
        JexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
            if (liveSourceText.isNotBlank()) {
                Text(
                    text = sourceDisplayLabel(sourceLang, strings.autoDetectLabel),
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.cyanAccent,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(liveSourceText, style = MaterialTheme.typography.bodyMedium)
            }
            if (liveTranslatedText.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${strings.translatedOutputLabel} • ${targetLang.nativeName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.purpleAccent,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = liveTranslatedText,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = { onReplay(liveTranslatedText, targetLang) },
                        modifier = Modifier.testTag("translate_replay_live"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.replayLabel)
                    }
                    IconButton(
                        onClick = { onCopy(liveTranslatedText) },
                        modifier = Modifier.testTag("translate_copy_live"),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = strings.copyAnswer)
                    }
                    IconButton(
                        onClick = { onShare(liveSourceText, liveTranslatedText) },
                        modifier = Modifier.testTag("translate_share_live"),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = strings.shareAnswer)
                    }
                    if (latestTurn != null) {
                        TextButton(
                            onClick = { onSaveTurn(latestTurn) },
                            enabled = !latestTurn.saved,
                            modifier = Modifier.testTag("translate_save_live"),
                        ) {
                            Icon(
                                imageVector = if (latestTurn.saved) Icons.Rounded.BookmarkAdded else Icons.Rounded.BookmarkAdd,
                                contentDescription = null,
                                tint = if (latestTurn.saved) ext.verifiedGreen else ext.cyanAccent,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (latestTurn.saved) strings.transcriptSavedLabel else strings.saveTranscriptLabel)
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }

    // Typed instant translate composer
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedTextField(
            value = typedInput,
            onValueChange = onTypedInputChange,
            placeholder = { Text(strings.translateInputHint) },
            singleLine = true,
            modifier = Modifier
                .weight(1f)
                .testTag("translate_text_input"),
        )
        FilledIconButton(
            onClick = onSendTyped,
            enabled = typedInput.isNotBlank() && phase != VoicePhase.THINKING,
            modifier = Modifier
                .size(48.dp)
                .testTag("translate_send_button"),
        ) {
            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = strings.startLiveTranslate)
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // Voice & continuous loop controls
    JexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(strings.continuousModeLabel, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Switch(
                checked = continuousTranslate,
                onCheckedChange = onContinuousChange,
                modifier = Modifier.testTag("translate_continuous_switch"),
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(strings.autoSpeakResponses, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Switch(
                checked = autoSpeak,
                onCheckedChange = onAutoSpeakChange,
                modifier = Modifier.testTag("translate_autospeak_switch"),
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "${String.format(Locale.US, "%.1fx", speechRate)}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Slider(
            value = speechRate,
            onValueChange = onSpeechRateChange,
            valueRange = 0.6f..1.6f,
        )
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Session transcript list (unsaved unless user explicitly taps Save)
    if (turns.isEmpty()) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = null, tint = ext.cyanAccent)
                Text(
                    text = strings.liveTranslateEmptyHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${strings.liveTranslateTab} (${turns.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            TextButton(
                onClick = onClearSession,
                modifier = Modifier.testTag("translate_clear_session_button"),
            ) {
                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(strings.clearSessionLabel)
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        turns.forEach { turn ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "${turn.sourceCode.uppercase(Locale.US)} → ${turn.targetLanguage.nativeName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.cyanAccent,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = turn.sourceText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = turn.translatedText,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { onReplay(turn.translatedText, turn.targetLanguage) }) {
                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = strings.replayLabel)
                        }
                        IconButton(onClick = { onCopy(turn.translatedText) }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = strings.copyAnswer)
                        }
                        IconButton(onClick = { onShare(turn.sourceText, turn.translatedText) }) {
                            Icon(Icons.Rounded.Share, contentDescription = strings.shareAnswer)
                        }
                        IconButton(
                            onClick = { onSaveTurn(turn) },
                            enabled = !turn.saved,
                            modifier = Modifier.testTag("translate_save_turn_${turn.id}"),
                        ) {
                            Icon(
                                imageVector = if (turn.saved) Icons.Rounded.BookmarkAdded else Icons.Rounded.BookmarkAdd,
                                contentDescription = if (turn.saved) strings.transcriptSavedLabel else strings.saveTranscriptLabel,
                                tint = if (turn.saved) ext.verifiedGreen else ext.cyanAccent,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun sourceDisplayLabel(source: TranslationSource, autoLabel: String): String = when (source) {
    TranslationSource.AUTO -> autoLabel
    TranslationSource.ENGLISH -> AppLanguage.ENGLISH.nativeName
    TranslationSource.BENGALI -> AppLanguage.BENGALI.nativeName
    TranslationSource.ARABIC -> AppLanguage.ARABIC.nativeName
}
