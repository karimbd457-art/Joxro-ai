package com.example.data.repository

import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.data.model.AiMessage
import com.example.data.model.AiThread
import com.example.data.model.MedicalRecord
import com.example.data.model.VisionScan
import com.example.data.model.VoiceLog
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AiWorkspaceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
) {
    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    fun observeAiThreads(uid: String): Flow<List<AiThread>> = flow {
        check(requireUid() == uid)
        val path = "users/$uid/ai_threads"
        emitAll(
            db.collection("users").document(uid).collection("ai_threads")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AiThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAiMessages(uid: String, threadId: String): Flow<List<AiMessage>> = flow {
        check(requireUid() == uid)
        val path = "users/$uid/ai_threads/$threadId/messages"
        emitAll(
            db.collection("users").document(uid)
                .collection("ai_threads").document(threadId)
                .collection("messages")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AiMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createAiThread(uid: String, title: String, language: String): Result<String> {
        val colPath = "users/$uid/ai_threads"
        return try {
            check(requireUid() == uid)
            val docRef = db.collection("users").document(uid).collection("ai_threads").document()
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().take(120).ifEmpty { "New Conversation" },
                "language" to language,
                "lastMessage" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, colPath)
            Result.failure(e)
        }
    }

    suspend fun appendAiMessage(
        uid: String,
        threadId: String,
        role: String,
        text: String,
        attachmentName: String? = null,
        attachmentType: String? = null,
        threadTitleIfNew: String? = null,
    ): Result<Unit> {
        val msgColPath = "users/$uid/ai_threads/$threadId/messages"
        return try {
            check(requireUid() == uid)
            val threadRef = db.collection("users").document(uid).collection("ai_threads").document(threadId)
            val msgRef = threadRef.collection("messages").document()
            val cleanText = text.trim().take(20_000).ifEmpty { "(attachment)" }
            val msgPayload = mapOf(
                "userId" to uid,
                "role" to role,
                "text" to cleanText,
                "attachmentName" to attachmentName?.take(200),
                "attachmentType" to attachmentType?.take(80),
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            val threadUpdate = mutableMapOf<String, Any>(
                "lastMessage" to cleanText.take(380),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (!threadTitleIfNew.isNullOrBlank()) {
                threadUpdate["title"] = threadTitleIfNew.trim().take(120)
            }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(threadRef, threadUpdate)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, msgColPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAiThread(uid: String, threadId: String): Result<Unit> {
        val path = "users/$uid/ai_threads/$threadId"
        return try {
            check(requireUid() == uid)
            val threadRef = db.document(path)
            val messages = threadRef.collection("messages").limit(200).get().await()
            for (m in messages.documents) {
                m.reference.delete().await()
            }
            threadRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeVisionScans(uid: String): Flow<List<VisionScan>> = flow {
        check(requireUid() == uid)
        val path = "users/$uid/vision_scans"
        emitAll(
            db.collection("users").document(uid).collection("vision_scans")
                .snapshots()
                .map { snap ->
                    snap.toObjects(VisionScan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveVisionScan(
        uid: String,
        mode: String,
        prompt: String,
        analysis: String,
        thumbnailData: String?,
    ): Result<Unit> {
        val path = "users/$uid/vision_scans"
        return try {
            check(requireUid() == uid)
            val docRef = db.collection("users").document(uid).collection("vision_scans").document()
            val payload = mapOf(
                "userId" to uid,
                "mode" to mode.take(60),
                "prompt" to prompt.take(500).ifBlank { null },
                "analysis" to analysis.take(20_000),
                "thumbnailData" to thumbnailData?.take(150_000),
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeMedicalRecords(uid: String): Flow<List<MedicalRecord>> = flow {
        check(requireUid() == uid)
        val path = "users/$uid/medical_records"
        emitAll(
            db.collection("users").document(uid).collection("medical_records")
                .snapshots()
                .map { snap ->
                    snap.toObjects(MedicalRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveMedicalRecord(
        uid: String,
        rawText: String,
        editedText: String,
        overallConfidence: String,
        warnings: String,
        medicinesSummary: String,
        hasUnclear: Boolean,
    ): Result<String> {
        val path = "users/$uid/medical_records"
        return try {
            check(requireUid() == uid)
            val docRef = db.collection("users").document(uid).collection("medical_records").document()
            val payload = mapOf(
                "userId" to uid,
                "rawText" to rawText.ifBlank { "[UNCLEAR]" }.take(12_000),
                "editedText" to editedText.ifBlank { "[UNCLEAR]" }.take(12_000),
                "overallConfidence" to overallConfidence,
                "warnings" to warnings.take(2_000).ifBlank { null },
                "medicinesSummary" to medicinesSummary.take(8_000).ifBlank { null },
                "hasUnclear" to hasUnclear,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMedicalRecord(uid: String, recordId: String): Result<Unit> {
        val path = "users/$uid/medical_records/$recordId"
        return try {
            check(requireUid() == uid)
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeVoiceLogs(uid: String): Flow<List<VoiceLog>> = flow {
        check(requireUid() == uid)
        val path = "users/$uid/voice_logs"
        emitAll(
            db.collection("users").document(uid).collection("voice_logs")
                .snapshots()
                .map { snap ->
                    snap.toObjects(VoiceLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveVoiceLog(
        uid: String,
        language: String,
        userTranscript: String,
        aiResponse: String,
    ): Result<Unit> {
        val path = "users/$uid/voice_logs"
        return try {
            check(requireUid() == uid)
            val docRef = db.collection("users").document(uid).collection("voice_logs").document()
            val payload = mapOf(
                "userId" to uid,
                "language" to language,
                "userTranscript" to userTranscript.take(5_000),
                "aiResponse" to aiResponse.take(15_000),
                "createdAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteVisionScan(uid: String, scanId: String): Result<Unit> {
        val path = "users/$uid/vision_scans/$scanId"
        return try {
            check(requireUid() == uid)
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteVoiceLog(uid: String, logId: String): Result<Unit> {
        val path = "users/$uid/voice_logs/$logId"
        return try {
            check(requireUid() == uid)
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchThreadsWithMessagesOnce(uid: String): Result<List<Pair<AiThread, List<AiMessage>>>> {
        val path = "users/$uid/ai_threads"
        return try {
            check(requireUid() == uid)
            val threadSnaps = db.collection(path).limit(100).get().await()
            val list = threadSnaps.toObjects(AiThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val result = list.map { thread ->
                val msgSnaps = db.collection(path).document(thread.id).collection("messages")
                    .limit(200).get().await()
                val msgs = msgSnaps.toObjects(AiMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                thread to msgs
            }
            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun fetchVisionScansOnce(uid: String): Result<List<VisionScan>> {
        val path = "users/$uid/vision_scans"
        return try {
            check(requireUid() == uid)
            val snap = db.collection(path).limit(100).get().await()
            Result.success(snap.toObjects(VisionScan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun fetchVoiceLogsOnce(uid: String): Result<List<VoiceLog>> {
        val path = "users/$uid/voice_logs"
        return try {
            check(requireUid() == uid)
            val snap = db.collection(path).limit(100).get().await()
            Result.success(snap.toObjects(VoiceLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun restoreThreadWithMessages(
        uid: String,
        title: String,
        language: String,
        lastMessage: String,
        messages: List<Triple<String, String, Pair<String, String>>>,
    ): Result<String> {
        val path = "users/$uid/ai_threads"
        return try {
            check(requireUid() == uid)
            val threadRef = db.collection(path).document()
            threadRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to title.trim().take(120).ifEmpty { "Restored Conversation" },
                    "language" to language.ifBlank { "en" }.take(8),
                    "lastMessage" to lastMessage.take(380),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            for ((role, text, attachment) in messages) {
                val safeRole = if (role == "model" || role == "assistant") "model" else "user"
                val msgPayload = mapOf(
                    "userId" to uid,
                    "role" to safeRole,
                    "text" to text.take(20_000).ifBlank { "(restored)" },
                    "attachmentName" to attachment.first.take(200).ifBlank { null },
                    "attachmentType" to attachment.second.take(80).ifBlank { null },
                    "createdAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                threadRef.collection("messages").document().set(msgPayload).await()
            }
            Result.success(threadRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
