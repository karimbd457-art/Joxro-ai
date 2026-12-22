package com.example.data.repository

import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.data.drive.DRIVE_FILE_SCOPE
import com.example.data.model.DriveAccountLink
import com.example.data.model.StoredFileRecord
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

class StorageRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
) {
    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    fun observeDriveAccounts(uid: String): Flow<List<DriveAccountLink>> = flow {
        check(requireUid() == uid)
        val path = "users/$uid/drive_accounts"
        emitAll(
            db.collection("users").document(uid).collection("drive_accounts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(DriveAccountLink::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.preferred }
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

    fun observeStoredFiles(uid: String): Flow<List<StoredFileRecord>> = flow {
        check(requireUid() == uid)
        val path = "users/$uid/stored_files"
        emitAll(
            db.collection("users").document(uid).collection("stored_files")
                .snapshots()
                .map { snap ->
                    snap.toObjects(StoredFileRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    suspend fun upsertDriveAccount(
        uid: String,
        email: String,
        displayName: String,
        makePreferred: Boolean,
    ): Result<Unit> {
        val path = "users/$uid/drive_accounts"
        return try {
            check(requireUid() == uid)
            val cleanId = email.lowercase().replace(Regex("[^a-z0-9_-]"), "_").take(120)
            val col = db.collection("users").document(uid).collection("drive_accounts")
            val existingDocs = col.get().await()
            val batch = db.batch()
            val shouldBePreferred = makePreferred || existingDocs.isEmpty
            if (shouldBePreferred) {
                for (doc in existingDocs.documents) {
                    if (doc.id != cleanId) {
                        batch.update(
                            doc.reference,
                            mapOf("preferred" to false, "updatedAt" to FieldValue.serverTimestamp())
                        )
                    }
                }
            }
            val targetRef = col.document(cleanId)
            if (targetRef.get().await().exists()) {
                batch.update(
                    targetRef,
                    mapOf(
                        "displayName" to displayName.take(100),
                        "preferred" to shouldBePreferred,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            } else {
                batch.set(
                    targetRef,
                    mapOf(
                        "userId" to uid,
                        "email" to email.take(160),
                        "displayName" to displayName.take(100),
                        "preferred" to shouldBePreferred,
                        "scope" to DRIVE_FILE_SCOPE,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun setPreferredDriveAccount(uid: String, accountId: String): Result<Unit> {
        val path = "users/$uid/drive_accounts"
        return try {
            check(requireUid() == uid)
            val col = db.collection("users").document(uid).collection("drive_accounts")
            val docs = col.get().await()
            val batch = db.batch()
            for (doc in docs.documents) {
                batch.update(
                    doc.reference,
                    mapOf(
                        "preferred" to (doc.id == accountId),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun disconnectDriveAccount(uid: String, accountId: String): Result<Unit> {
        val path = "users/$uid/drive_accounts/$accountId"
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

    suspend fun recordStoredFile(
        uid: String,
        fileName: String,
        mimeType: String,
        sizeBytes: Long,
        storageLocation: String,
        driveAccountEmail: String? = null,
        driveFileId: String? = null,
        backupVerified: Boolean = false,
        localPath: String? = null,
    ): Result<String> {
        val path = "users/$uid/stored_files"
        return try {
            check(requireUid() == uid)
            val docRef = db.collection("users").document(uid).collection("stored_files").document()
            val payload = mapOf(
                "userId" to uid,
                "fileName" to fileName.take(220),
                "mimeType" to mimeType.take(120),
                "sizeBytes" to sizeBytes.coerceAtLeast(0L),
                "storageLocation" to storageLocation,
                "driveAccountEmail" to driveAccountEmail?.take(160),
                "driveFileId" to driveFileId?.take(200),
                "backupVerified" to backupVerified,
                "localPath" to localPath?.take(400),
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

    suspend fun markDriveBackupConfirmed(
        uid: String,
        fileId: String,
        driveAccountEmail: String,
        driveFileId: String,
    ): Result<Unit> {
        val path = "users/$uid/stored_files/$fileId"
        return try {
            check(requireUid() == uid)
            require(driveFileId.isNotBlank()) { "Confirmed Drive file ID required." }
            db.document(path).update(
                mapOf(
                    "storageLocation" to "GOOGLE_DRIVE",
                    "driveAccountEmail" to driveAccountEmail.take(160),
                    "driveFileId" to driveFileId.take(200),
                    "backupVerified" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStoredFileRecord(uid: String, fileId: String): Result<Unit> {
        val path = "users/$uid/stored_files/$fileId"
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
}
