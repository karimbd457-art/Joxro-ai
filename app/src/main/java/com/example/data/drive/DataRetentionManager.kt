package com.example.data.drive

import com.example.data.model.AiMessage
import com.example.data.model.AiThread
import com.example.data.model.DriveAccountLink
import com.example.data.model.StoredFileRecord
import com.example.data.model.VisionScan
import com.example.data.model.VoiceLog
import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject

enum class RetentionMode(val code: String, val maxAgeMillis: Long?) {
    KEEP("KEEP", null),
    HOURS_24("HOURS_24", 24L * 60L * 60L * 1000L),
    HOURS_72("HOURS_72", 72L * 60L * 60L * 1000L);

    companion object {
        fun fromCode(code: String?): RetentionMode =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: KEEP
    }
}

data class RestorableThread(
    val title: String,
    val language: String,
    val lastMessage: String,
    val messages: List<Triple<String, String, Pair<String, String>>>,
)

data class RestorableVisionScan(
    val mode: String,
    val prompt: String,
    val analysis: String,
    val thumbnailData: String?,
)

data class RestorableVoiceLog(
    val language: String,
    val userTranscript: String,
    val aiResponse: String,
)

data class ParsedAiWorkspaceBackup(
    val version: Int,
    val exportedAtMillis: Long,
    val threads: List<RestorableThread>,
    val visionScans: List<RestorableVisionScan>,
    val voiceLogs: List<RestorableVoiceLog>,
    val sourceLabel: String = "",
) {
    val totalItems: Int get() = threads.size + visionScans.size + voiceLogs.size
    val totalMessages: Int get() = threads.sumOf { it.messages.size }
}

data class RetentionEvaluation(
    val mode: RetentionMode,
    val expiredThreadIds: List<String>,
    val expiredVisionScanIds: List<String>,
    val expiredVoiceLogIds: List<String>,
    val latestExpiredMillis: Long,
    val driveConnected: Boolean,
    val hasVerifiedDriveBackup: Boolean,
    val canDeleteSafely: Boolean,
    val blockReason: String? = null,
) {
    val totalExpired: Int
        get() = expiredThreadIds.size + expiredVisionScanIds.size + expiredVoiceLogIds.size
}

object DataRetentionManager {
    const val BACKUP_FORMAT_VERSION = 1

    /**
     * Serializes only temporary AI workspace records (Chat threads & messages, Vision scans,
     * Voice logs). Account credentials, security settings, Drive metadata, OAuth tokens, and
     * medical records are NEVER included or auto-deleted.
     */
    fun serializeWorkspaceBackup(
        threadsWithMessages: List<Pair<AiThread, List<AiMessage>>>,
        visionScans: List<VisionScan>,
        voiceLogs: List<VoiceLog>,
    ): ByteArray {
        val root = JSONObject().apply {
            put("app", "JEXORA_AI")
            put("backupType", "TEMPORARY_AI_HISTORY")
            put("version", BACKUP_FORMAT_VERSION)
            put("exportedAtMillis", System.currentTimeMillis())

            put("aiThreads", JSONArray().apply {
                threadsWithMessages.forEach { (thread, messages) ->
                    put(JSONObject().apply {
                        put("title", thread.title)
                        put("language", thread.language)
                        put("lastMessage", thread.lastMessage)
                        put("createdAtMillis", thread.createdAt?.toDate()?.time ?: 0L)
                        put("messages", JSONArray().apply {
                            messages.forEach { msg ->
                                put(JSONObject().apply {
                                    put("role", msg.role)
                                    put("text", msg.text)
                                    put("attachmentName", msg.attachmentName)
                                    put("attachmentType", msg.attachmentType)
                                })
                            }
                        })
                    })
                }
            })

            put("visionScans", JSONArray().apply {
                visionScans.forEach { scan ->
                    put(JSONObject().apply {
                        put("mode", scan.mode)
                        put("prompt", scan.prompt)
                        put("analysis", scan.analysis)
                        put("thumbnailData", scan.thumbnailData)
                        put("createdAtMillis", scan.createdAt?.toDate()?.time ?: 0L)
                    })
                }
            })

            put("voiceLogs", JSONArray().apply {
                voiceLogs.forEach { log ->
                    put(JSONObject().apply {
                        put("language", log.language)
                        put("userTranscript", log.userTranscript)
                        put("aiResponse", log.aiResponse)
                        put("createdAtMillis", log.createdAt?.toDate()?.time ?: 0L)
                    })
                }
            })
        }
        return root.toString(2).toByteArray(Charsets.UTF_8)
    }

    fun parseWorkspaceBackup(bytes: ByteArray, sourceLabel: String = ""): Result<ParsedAiWorkspaceBackup> {
        return runCatching {
            val json = JSONObject(String(bytes, Charsets.UTF_8))
            val app = json.optString("app")
            require(app == "JEXORA_AI" || json.has("aiThreads") || json.has("visionScans") || json.has("voiceLogs")) {
                "Not a valid JEXORA AI backup file."
            }
            val version = json.optInt("version", 1)
            val exportedAt = json.optLong("exportedAtMillis", 0L)

            val threadsArr = json.optJSONArray("aiThreads") ?: JSONArray()
            val threads = (0 until threadsArr.length()).mapNotNull { i ->
                val obj = threadsArr.optJSONObject(i) ?: return@mapNotNull null
                val msgsArr = obj.optJSONArray("messages") ?: JSONArray()
                val msgs = (0 until msgsArr.length()).mapNotNull { j ->
                    val m = msgsArr.optJSONObject(j) ?: return@mapNotNull null
                    Triple(
                        m.optString("role", "user"),
                        m.optString("text", ""),
                        m.optString("attachmentName", "") to m.optString("attachmentType", ""),
                    )
                }
                RestorableThread(
                    title = obj.optString("title", "Restored Conversation"),
                    language = obj.optString("language", "en"),
                    lastMessage = obj.optString("lastMessage", ""),
                    messages = msgs,
                )
            }

            val scansArr = json.optJSONArray("visionScans") ?: JSONArray()
            val scans = (0 until scansArr.length()).mapNotNull { i ->
                val obj = scansArr.optJSONObject(i) ?: return@mapNotNull null
                RestorableVisionScan(
                    mode = obj.optString("mode", "GENERAL"),
                    prompt = obj.optString("prompt", ""),
                    analysis = obj.optString("analysis", ""),
                    thumbnailData = obj.optString("thumbnailData", "").ifBlank { null },
                )
            }

            val logsArr = json.optJSONArray("voiceLogs") ?: JSONArray()
            val logs = (0 until logsArr.length()).mapNotNull { i ->
                val obj = logsArr.optJSONObject(i) ?: return@mapNotNull null
                RestorableVoiceLog(
                    language = obj.optString("language", "en"),
                    userTranscript = obj.optString("userTranscript", ""),
                    aiResponse = obj.optString("aiResponse", ""),
                )
            }

            ParsedAiWorkspaceBackup(
                version = version,
                exportedAtMillis = exportedAt,
                threads = threads,
                visionScans = scans,
                voiceLogs = logs,
                sourceLabel = sourceLabel,
            )
        }
    }

    /**
     * Evaluates expired temporary AI items against server-side Firestore timestamps.
     * Deletion is strictly blocked if a Google Drive account is linked without a confirmed,
     * up-to-date Drive backup covering the expired records.
     */
    fun evaluateRetention(
        mode: RetentionMode,
        threads: List<AiThread>,
        visionScans: List<VisionScan>,
        voiceLogs: List<VoiceLog>,
        driveAccounts: List<DriveAccountLink>,
        storedFiles: List<StoredFileRecord>,
        hasLiveDriveToken: Boolean,
        referenceNow: Timestamp = Timestamp.now(),
    ): RetentionEvaluation {
        val maxAge = mode.maxAgeMillis
            ?: return RetentionEvaluation(
                mode = mode,
                expiredThreadIds = emptyList(),
                expiredVisionScanIds = emptyList(),
                expiredVoiceLogIds = emptyList(),
                latestExpiredMillis = 0L,
                driveConnected = driveAccounts.isNotEmpty(),
                hasVerifiedDriveBackup = false,
                canDeleteSafely = false,
            )

        val cutoffMillis = referenceNow.toDate().time - maxAge
        var latestExpired = 0L

        val expiredThreads = threads.filter { thread ->
            val ts = (thread.updatedAt ?: thread.createdAt)?.toDate()?.time ?: Long.MAX_VALUE
            if (ts <= cutoffMillis) {
                latestExpired = maxOf(latestExpired, ts)
                true
            } else false
        }.map { it.id }

        val expiredScans = visionScans.filter { scan ->
            val ts = scan.createdAt?.toDate()?.time ?: Long.MAX_VALUE
            if (ts <= cutoffMillis) {
                latestExpired = maxOf(latestExpired, ts)
                true
            } else false
        }.map { it.id }

        val expiredLogs = voiceLogs.filter { log ->
            val ts = log.createdAt?.toDate()?.time ?: Long.MAX_VALUE
            if (ts <= cutoffMillis) {
                latestExpired = maxOf(latestExpired, ts)
                true
            } else false
        }.map { it.id }

        val driveConnected = driveAccounts.isNotEmpty()
        val latestBackupMillis = storedFiles
            .filter {
                it.backupVerified &&
                    it.driveFileId.isNotBlank() &&
                    it.fileName.startsWith("jexora_ai_history_backup_")
            }
            .maxOfOrNull { (it.updatedAt ?: it.createdAt)?.toDate()?.time ?: 0L } ?: 0L
        val backupCoversExpired = latestExpired == 0L || latestBackupMillis >= latestExpired

        val blockReason = when {
            expiredThreads.isEmpty() && expiredScans.isEmpty() && expiredLogs.isEmpty() -> null
            driveConnected && !backupCoversExpired && !hasLiveDriveToken ->
                "Deletion aborted: Google Drive authorization expired or disconnected before verifying backup."
            driveConnected && !backupCoversExpired ->
                "Deletion paused: Please complete a verified Google Drive backup before deleting expired history."
            else -> null
        }

        return RetentionEvaluation(
            mode = mode,
            expiredThreadIds = expiredThreads,
            expiredVisionScanIds = expiredScans,
            expiredVoiceLogIds = expiredLogs,
            latestExpiredMillis = latestExpired,
            driveConnected = driveConnected,
            hasVerifiedDriveBackup = backupCoversExpired && latestBackupMillis > 0L,
            canDeleteSafely = blockReason == null && (expiredThreads.isNotEmpty() || expiredScans.isNotEmpty() || expiredLogs.isNotEmpty()),
            blockReason = blockReason,
        )
    }
}
