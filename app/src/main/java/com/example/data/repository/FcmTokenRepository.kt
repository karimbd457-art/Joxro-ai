package com.example.data.repository

import android.os.Build
import com.example.BuildConfig
import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.data.model.FcmDeviceToken
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

class FcmTokenRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
) {
    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    /**
     * Produces a Firestore-safe deterministic document ID for an FCM token so colons/special
     * characters in raw tokens never violate document ID validation rules.
     */
    private fun tokenDocId(token: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8))
        return "tok_" + digest.joinToString("") { "%02x".format(it) }.take(40)
    }

    fun observeDeviceTokens(uid: String): Flow<List<FcmDeviceToken>> = flow {
        check(requireUid() == uid)
        val path = "users/$uid/fcm_tokens"
        emitAll(
            db.collection("users").document(uid).collection("fcm_tokens")
                .snapshots()
                .map { snap ->
                    snap.toObjects(FcmDeviceToken::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    suspend fun registerCurrentDeviceToken(uid: String): Result<String> {
        return try {
            check(requireUid() == uid)
            val token = FirebaseMessaging.getInstance().token.await()
            if (token.isBlank()) {
                Result.failure(IllegalStateException("Empty FCM token returned"))
            } else {
                registerToken(uid, token).map { token }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun registerToken(uid: String, token: String): Result<Unit> {
        val docId = tokenDocId(token)
        val path = "users/$uid/fcm_tokens/$docId"
        return try {
            check(requireUid() == uid)
            require(token.isNotBlank() && token.length <= 512) { "Invalid FCM token" }
            val ref = db.document(path)
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "token" to token,
                        "platform" to "ANDROID_API_${Build.VERSION.SDK_INT}",
                        "appVersion" to BuildConfig.VERSION_NAME,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "token" to token,
                        "platform" to "ANDROID_API_${Build.VERSION.SDK_INT}",
                        "appVersion" to BuildConfig.VERSION_NAME,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun unregisterCurrentDeviceToken(uid: String): Result<Unit> {
        return try {
            check(requireUid() == uid)
            val token = runCatching { FirebaseMessaging.getInstance().token.await() }.getOrNull()
                ?: return Result.success(Unit)
            val docId = tokenDocId(token)
            val ref = db.collection("users").document(uid).collection("fcm_tokens").document(docId)
            if (ref.get().await().exists()) {
                ref.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
