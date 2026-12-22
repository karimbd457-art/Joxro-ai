package com.example.data.repository

import com.example.core.config.AppConfig
import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.data.model.AdminAnnouncement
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

class AdminAnnouncementRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
) {
    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    fun observeAnnouncements(): Flow<List<AdminAnnouncement>> = flow {
        requireUid()
        val path = "admin_announcements"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AdminAnnouncement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                        .take(30)
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser != null) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun publishAnnouncement(title: String, body: String): Result<String> {
        val path = "admin_announcements"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Sign in required.")
            check(AppConfig.isVerifiedAdmin(user)) { "Verified admin privileges required." }
            val cleanTitle = title.trim().take(120)
            val cleanBody = body.trim().take(1500)
            require(cleanTitle.isNotEmpty() && cleanBody.isNotEmpty()) {
                "Announcement title and message are required."
            }
            val ref = db.collection(path).document()
            ref.set(
                mapOf(
                    "authorId" to user.uid,
                    "title" to cleanTitle,
                    "body" to cleanBody,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAnnouncement(id: String): Result<Unit> {
        val path = "admin_announcements/$id"
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Sign in required.")
            check(AppConfig.isVerifiedAdmin(user)) { "Verified admin privileges required." }
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
