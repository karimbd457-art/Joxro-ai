package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.core.localization.AppLanguage
import com.example.core.util.DocumentAttachment
import com.example.data.model.AiMessage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "JexoraAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class RecognizedMedicine(
    val name: String,
    val dosage: String,
    val frequency: String,
    val duration: String,
    val confidence: String,
    val unclear: Boolean,
    val note: String,
)

data class MedicalAnalysisResult(
    val rawExtractedText: String,
    val overallConfidence: String,
    val handwritingWarnings: List<String>,
    val medicines: List<RecognizedMedicine>,
)

class JexoraAiService {

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun createAssistantModel(
        modelName: String,
        level: ThinkingLevel,
        language: AppLanguage,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        },
        systemInstruction = content {
            text(
                "You are JEXORA AI, a precise, helpful, multilingual assistant. " +
                    "Fluently support English, Bengali (বাংলা), and Arabic (العربية). " +
                    "Default UI language is ${language.geminiInstructionName}, and if the user writes in another language, respond naturally in their language. " +
                    "Be clear, structured, and accurate. Never fabricate facts or sources."
            )
        }
    )

    private fun createVisionModel(
        modelName: String,
        level: ThinkingLevel,
        language: AppLanguage,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        },
        systemInstruction = content {
            text(
                "You are JEXORA Vision AI. Analyze images clearly and thoroughly in ${language.geminiInstructionName} " +
                    "(or the language of the user's prompt). Identify objects, scenes, visible text, structure, and actionable insights. " +
                    "If part of an image is blurry or ambiguous, state that explicitly."
            )
        }
    )

    private val medicalSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "rawExtractedText" to Schema.string(
                    description = "Exact OCR transcription from the prescription. Use [UNCLEAR] for illegible handwriting spans."
                ),
                "overallConfidence" to Schema.enumeration(
                    values = listOf("HIGH", "MEDIUM", "LOW"),
                    description = "Overall legibility and OCR confidence level."
                ),
                "handwritingWarnings" to Schema.array(
                    items = Schema.string(),
                    description = "Explicit warnings about blurry areas, ambiguous handwriting, or missing units."
                ),
                "medicines" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "name" to Schema.string(description = "Exact visible medicine name or [UNCLEAR] if unreadable."),
                            "dosage" to Schema.string(description = "Exact visible dosage e.g. 500mg or [UNCLEAR] if unclear."),
                            "frequency" to Schema.string(description = "Exact visible schedule e.g. 1+0+1 or [UNCLEAR] if unclear."),
                            "duration" to Schema.string(description = "Exact visible duration or [UNCLEAR] / Not specified."),
                            "confidence" to Schema.enumeration(values = listOf("HIGH", "MEDIUM", "LOW")),
                            "unclear" to Schema.boolean(description = "True if any part of this entry is ambiguous or hard to read."),
                            "note" to Schema.string(description = "Verification note or readable instruction.")
                        ),
                        optionalProperties = listOf("note")
                    ),
                    description = "List of medicines visible on the prescription."
                )
            ),
            optionalProperties = listOf("handwritingWarnings")
        )
    }

    private fun createMedicalModel(
        modelName: String,
        level: ThinkingLevel,
        language: AppLanguage,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = medicalSchema
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        },
        systemInstruction = content {
            text(
                "You are JEXORA Medical Reader, a safety-critical prescription OCR assistant. " +
                    "CRITICAL SAFETY RULE: NEVER invent, guess, extrapolate, or autocomplete medicine names, dosages, frequencies, or instructions when handwriting or image quality is unclear. " +
                    "If any letter, number, unit, or medicine name is ambiguous or illegible, write '[UNCLEAR]' in that field, set unclear = true, add a specific entry to handwritingWarnings, and lower confidence accordingly. " +
                    "Provide warnings and notes in ${language.geminiInstructionName}."
            )
        }
    )

    private fun createVoiceModel(
        modelName: String,
        level: ThinkingLevel,
        language: AppLanguage,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        },
        systemInstruction = content {
            text(
                "You are JEXORA Voice AI. Reply in ${language.geminiInstructionName} (or match the speaker's language) " +
                    "in a natural, conversational, concise spoken style suitable for Text-to-Speech (2-4 crisp sentences without markdown symbols like ** or #)."
            )
        }
    )

    fun streamChatReply(
        history: List<AiMessage>,
        userPrompt: String,
        language: AppLanguage,
        imageBitmap: Bitmap? = null,
        document: DocumentAttachment? = null,
    ): Flow<String> = flow {
        val primary = createAssistantModel(PRIMARY_MODEL, ThinkingLevel.LOW, language)
        val fallback = createAssistantModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, language)

        val chatHistory: List<Content> = history.takeLast(14).map { msg ->
            content(if (msg.role == "model") "model" else "user") {
                text(msg.text)
            }
        }

        val currentTurnContent = content("user") {
            if (imageBitmap != null) {
                image(imageBitmap)
            }
            if (document != null) {
                if (document.mimeType.startsWith("text/")) {
                    val textSnippet = document.bytes.decodeToString().take(24_000)
                    text("[Attached document: ${document.fileName}]\n$textSnippet")
                } else {
                    inlineData(document.bytes, document.mimeType)
                    text("[Attached document: ${document.fileName}]")
                }
            }
            text(userPrompt.ifBlank { "Please analyze the attached file." })
        }

        val accumulated = StringBuilder()
        runWithFallback(primary, fallback) { model ->
            accumulated.clear()
            val chat = model.startChat(history = chatHistory)
            chat.sendMessageStream(currentTurnContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(accumulated.toString())
                }
            }
            if (accumulated.isBlank()) {
                throw IllegalStateException("Model returned an empty response.")
            }
        }
    }

    fun streamVisionAnalysis(
        bitmap: Bitmap,
        mode: String,
        customPrompt: String,
        language: AppLanguage,
    ): Flow<String> = flow {
        val primary = createVisionModel(PRIMARY_MODEL, ThinkingLevel.LOW, language)
        val fallback = createVisionModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, language)

        val promptText = buildString {
            append("Analysis Mode: ").append(mode).append(". ")
            if (customPrompt.isNotBlank()) {
                append("User Request: ").append(customPrompt)
            } else {
                append("Provide a clear, structured breakdown of everything visible in this image.")
            }
        }
        val promptContent = content {
            image(bitmap)
            text(promptText)
        }

        val accumulated = StringBuilder()
        runWithFallback(primary, fallback) { model ->
            accumulated.clear()
            model.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(accumulated.toString())
                }
            }
            if (accumulated.isBlank()) {
                throw IllegalStateException("Vision AI returned an empty response.")
            }
        }
    }

    suspend fun analyzePrescription(
        bitmap: Bitmap,
        language: AppLanguage,
    ): MedicalAnalysisResult {
        val primary = createMedicalModel(PRIMARY_MODEL, ThinkingLevel.LOW, language)
        val fallback = createMedicalModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, language)

        val promptContent = content {
            image(bitmap)
            text(
                "Extract all legible text and medicines from this prescription image. " +
                    "Never guess unclear handwriting; mark uncertain text as [UNCLEAR] and warn the user."
            )
        }

        val jsonString = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Medical Reader returned empty output.")
        }

        val json = JSONObject(jsonString)
        val rawText = json.optString("rawExtractedText", "[UNCLEAR]")
        val overallConfidence = json.optString("overallConfidence", "LOW")
        val warningsArray = json.optJSONArray("handwritingWarnings")
        val warnings = if (warningsArray != null) {
            (0 until warningsArray.length()).mapNotNull { i ->
                warningsArray.optString(i).takeIf { it.isNotBlank() }
            }
        } else emptyList()

        val medsArray = json.optJSONArray("medicines")
        val medicines = if (medsArray != null) {
            (0 until medsArray.length()).map { i ->
                val obj = medsArray.optJSONObject(i) ?: JSONObject()
                RecognizedMedicine(
                    name = obj.optString("name", "[UNCLEAR]"),
                    dosage = obj.optString("dosage", "[UNCLEAR]"),
                    frequency = obj.optString("frequency", "[UNCLEAR]"),
                    duration = obj.optString("duration", "[UNCLEAR]"),
                    confidence = obj.optString("confidence", "LOW"),
                    unclear = obj.optBoolean("unclear", true),
                    note = obj.optString("note", ""),
                )
            }
        } else emptyList()

        return MedicalAnalysisResult(
            rawExtractedText = rawText,
            overallConfidence = overallConfidence,
            handwritingWarnings = warnings,
            medicines = medicines,
        )
    }

    suspend fun generateVoiceReply(
        transcript: String,
        language: AppLanguage,
    ): String {
        val primary = createVoiceModel(PRIMARY_MODEL, ThinkingLevel.LOW, language)
        val fallback = createVoiceModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, language)

        val buffer = StringBuilder()
        runWithFallback(primary, fallback) { model ->
            buffer.clear()
            model.generateContentStream(transcript).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
        }
        val text = buffer.toString().trim()
        if (text.isBlank()) throw IllegalStateException("Voice AI returned an empty response.")
        return text
    }

    private fun createTranslatorModel(
        modelName: String,
        level: ThinkingLevel,
        sourceLangLabel: String,
        targetLanguage: AppLanguage,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        },
        systemInstruction = content {
            text(
                "You are JEXORA Live Translator, a real-time speech-to-speech interpreter. " +
                    "Source language: $sourceLangLabel. Target language: ${targetLanguage.geminiInstructionName}. " +
                    "Translate the speaker's words accurately, naturally, and concisely for spoken playback. " +
                    "Preserve tone, names, numbers, and intent. Output ONLY the translated text — no quotes, no labels, no notes, no markdown symbols."
            )
        }
    )

    fun streamLiveTranslation(
        spokenText: String,
        sourceLangLabel: String,
        targetLanguage: AppLanguage,
    ): Flow<String> = flow {
        val primary = createTranslatorModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, sourceLangLabel, targetLanguage)
        val fallback = createTranslatorModel(PRIMARY_MODEL, ThinkingLevel.LOW, sourceLangLabel, targetLanguage)

        val accumulated = StringBuilder()
        runWithFallback(primary, fallback) { model ->
            accumulated.clear()
            model.generateContentStream(spokenText.trim()).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(accumulated.toString())
                }
            }
            if (accumulated.isBlank()) {
                throw IllegalStateException("Translator returned an empty response.")
            }
        }
    }
}
