package com.example.data.repository

import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.data.model.PrivateUser
import com.example.data.model.PublicProfile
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

class UserRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
) {
    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in with Google.")

    fun observePrivateUser(uid: String): Flow<PrivateUser?> = flow {
        val current = requireUid()
        check(current == uid) { "UID mismatch" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(PrivateUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun isJexoraIdAvailable(jexoraId: String, currentUid: String): Result<Boolean> {
        val path = "public_profiles"
        return try {
            requireUid()
            val normalized = jexoraId.trim().lowercase()
            val snap = db.collection(path)
                .whereEqualTo("showInSearch", true)
                .whereEqualTo("jexoraIdLower", normalized)
                .limit(2)
                .get()
                .await()
            val takenByOther = snap.documents.any { it.id != currentUid }
            Result.success(!takenByOther)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun saveUserProfile(
        uid: String,
        fullName: String,
        jexoraId: String,
        email: String,
        bio: String,
        photoData: String,
        preferredLanguage: String,
        allowFriendRequests: Boolean = true,
        showInSearch: Boolean = true,
        readReceipts: Boolean = true,
    ): Result<Unit> {
        val privatePath = "users/$uid"
        val publicPath = "public_profiles/$uid"
        return try {
            val authUid = requireUid()
            check(authUid == uid) { "Cross-user write rejected" }
            val cleanName = fullName.trim().take(80)
            val cleanHandle = jexoraId.trim().take(20)
            require(cleanName.isNotEmpty()) { "Full name is required." }
            require(cleanHandle.matches(Regex("^[a-zA-Z0-9_]{4,20}$"))) {
                "JEXORA ID must be 4-20 letters, numbers, or underscores."
            }

            val existingPrivate = db.document(privatePath).get().await()
            val existingPublic = db.document(publicPath).get().await()

            val batch = db.batch()
            if (!existingPrivate.exists()) {
                val createPrivate = mapOf(
                    "userId" to uid,
                    "fullName" to cleanName,
                    "jexoraId" to cleanHandle,
                    "email" to email.ifBlank { auth.currentUser?.email ?: "user@jexora.ai" },
                    "bio" to bio.trim().take(300),
                    "photoData" to photoData.take(150_000),
                    "preferredLanguage" to preferredLanguage,
                    "allowFriendRequests" to allowFriendRequests,
                    "showInSearch" to showInSearch,
                    "readReceipts" to readReceipts,
                    "profileCompleted" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                batch.set(db.document(privatePath), createPrivate)
            } else {
                val updatePrivate = mapOf(
                    "fullName" to cleanName,
                    "jexoraId" to cleanHandle,
                    "bio" to bio.trim().take(300),
                    "photoData" to photoData.take(150_000),
                    "preferredLanguage" to preferredLanguage,
                    "allowFriendRequests" to allowFriendRequests,
                    "showInSearch" to showInSearch,
                    "readReceipts" to readReceipts,
                    "profileCompleted" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                batch.update(db.document(privatePath), updatePrivate)
            }

            if (!existingPublic.exists()) {
                val createPublic = mapOf(
                    "userId" to uid,
                    "fullName" to cleanName,
                    "fullNameLower" to cleanName.lowercase(),
                    "jexoraId" to cleanHandle,
                    "jexoraIdLower" to cleanHandle.lowercase(),
                    "bio" to bio.trim().take(300),
                    "photoData" to photoData.take(150_000),
                    "showInSearch" to showInSearch,
                    "allowFriendRequests" to allowFriendRequests,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                batch.set(db.document(publicPath), createPublic)
            } else {
                val updatePublic = mapOf(
                    "fullName" to cleanName,
                    "fullNameLower" to cleanName.lowercase(),
                    "jexoraId" to cleanHandle,
                    "jexoraIdLower" to cleanHandle.lowercase(),
                    "bio" to bio.trim().take(300),
                    "photoData" to photoData.take(150_000),
                    "showInSearch" to showInSearch,
                    "allowFriendRequests" to allowFriendRequests,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                batch.update(db.document(publicPath), updatePublic)
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, privatePath)
            Result.failure(e)
        }
    }

    suspend fun updatePrivacySettings(
        uid: String,
        allowFriendRequests: Boolean,
        showInSearch: Boolean,
        readReceipts: Boolean,
    ): Result<Unit> {
        val privatePath = "users/$uid"
        val publicPath = "public_profiles/$uid"
        return try {
            check(requireUid() == uid)
            val batch = db.batch()
            batch.update(
                db.document(privatePath),
                mapOf(
                    "allowFriendRequests" to allowFriendRequests,
                    "showInSearch" to showInSearch,
                    "readReceipts" to readReceipts,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            val publicSnap = db.document(publicPath).get().await()
            if (publicSnap.exists()) {
                batch.update(
                    db.document(publicPath),
                    mapOf(
                        "allowFriendRequests" to allowFriendRequests,
                        "showInSearch" to showInSearch,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, privatePath)
            Result.failure(e)
        }
    }

    suspend fun updatePreferredLanguage(uid: String, languageCode: String): Result<Unit> {
        val privatePath = "users/$uid"
        return try {
            check(requireUid() == uid)
            val snap = db.document(privatePath).get().await()
            if (snap.exists()) {
                db.document(privatePath).update(
                    mapOf(
                        "preferredLanguage" to languageCode,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, privatePath)
            Result.failure(e)
        }
    }

    suspend fun updateRetentionMode(uid: String, retentionMode: String): Result<Unit> {
        val privatePath = "users/$uid"
        return try {
            check(requireUid() == uid)
            require(retentionMode in setOf("KEEP", "HOURS_24", "HOURS_72")) {
                "Invalid retention mode."
            }
            val snap = db.document(privatePath).get().await()
            if (snap.exists()) {
                db.document(privatePath).update(
                    mapOf(
                        "retentionMode" to retentionMode,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, privatePath)
            Result.failure(e)
        }
    }

    suspend fun updateNotificationPrefs(
        uid: String,
        notificationsEnabled: Boolean,
        hideMessagePreview: Boolean,
    ): Result<Unit> {
        val privatePath = "users/$uid"
        return try {
            check(requireUid() == uid)
            val snap = db.document(privatePath).get().await()
            if (snap.exists()) {
                db.document(privatePath).update(
                    mapOf(
                        "notificationsEnabled" to notificationsEnabled,
                        "hideMessagePreview" to hideMessagePreview,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, privatePath)
            Result.failure(e)
        }
    }

    suspend fun getPublicProfile(targetUid: String): Result<PublicProfile?> {
        val path = "public_profiles/$targetUid"
        return try {
            requireUid()
            val snap = db.document(path).get().await()
            val profile = if (snap.exists()) {
                snap.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAccountData(uid: String): Result<Unit> {
        val privatePath = "users/$uid"
        return try {
            check(requireUid() == uid)
            val subCollections = listOf(
                "ai_threads", "vision_scans", "medical_records",
                "voice_logs", "saved_posts", "drive_accounts",
                "stored_files", "blocked_users", "friends",
                "notifications", "fcm_tokens"
            )
            for (sub in subCollections) {
                val docs = db.collection("users").document(uid).collection(sub).limit(100).get().await()
                for (doc in docs.documents) {
                    if (sub == "ai_threads") {
                        val msgs = doc.reference.collection("messages").limit(100).get().await()
                        for (msg in msgs.documents) msg.reference.delete().await()
                    }
                    doc.reference.delete().await()
                }
            }
            val publicRef = db.collection("public_profiles").document(uid)
            if (publicRef.get().await().exists()) {
                publicRef.delete().await()
            }
            val privateRef = db.collection("users").document(uid)
            if (privateRef.get().await().exists()) {
                privateRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, privatePath)
            Result.failure(e)
        }
    }
}
