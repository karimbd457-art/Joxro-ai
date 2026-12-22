package com.example.data.repository

import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.data.model.BlockedUser
import com.example.data.model.CommunityPost
import com.example.data.model.PostComment
import com.example.data.model.SafetyReport
import com.example.data.model.SavedPost
import com.example.data.model.UserNotification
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

class CommunityRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
) {
    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    fun observePublicPosts(uid: String): Flow<List<CommunityPost>> = flow {
        check(requireUid() == uid)
        val path = "community_posts"
        emitAll(
            db.collection(path)
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CommunityPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    fun observeComments(uid: String, postId: String): Flow<List<PostComment>> = flow {
        check(requireUid() == uid)
        val path = "community_posts/$postId/comments"
        emitAll(
            db.collection("community_posts").document(postId).collection("comments")
                .whereEqualTo("postVisibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.toObjects(PostComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    fun observeSavedPosts(uid: String): Flow<List<SavedPost>> = flow {
        check(requireUid() == uid)
        val path = "users/$uid/saved_posts"
        emitAll(
            db.collection("users").document(uid).collection("saved_posts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SavedPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    fun observeBlockedUsers(uid: String): Flow<List<BlockedUser>> = flow {
        check(requireUid() == uid)
        val path = "users/$uid/blocked_users"
        emitAll(
            db.collection("users").document(uid).collection("blocked_users")
                .snapshots()
                .map { snap ->
                    snap.toObjects(BlockedUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    fun observeNotifications(uid: String): Flow<List<UserNotification>> = flow {
        check(requireUid() == uid)
        val path = "users/$uid/notifications"
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    suspend fun createPost(
        authorId: String,
        authorName: String,
        authorJexoraId: String,
        authorPhotoData: String,
        title: String,
        body: String,
        category: String,
        imageData: String?,
        documentName: String?,
    ): Result<Unit> {
        val path = "community_posts"
        return try {
            check(requireUid() == authorId)
            val cleanTitle = title.trim().take(160)
            val cleanBody = body.trim().take(6000)
            require(cleanTitle.length >= 3) { "Post title must be at least 3 characters." }
            require(cleanBody.length >= 3) { "Post description must be at least 3 characters." }

            val docRef = db.collection(path).document()
            val payload = mapOf(
                "authorId" to authorId,
                "authorName" to authorName.take(80),
                "authorJexoraId" to authorJexoraId,
                "authorPhotoData" to authorPhotoData.take(150_000).ifBlank { null },
                "title" to cleanTitle,
                "body" to cleanBody,
                "category" to category.take(40),
                "imageData" to imageData?.take(220_000),
                "documentName" to documentName?.take(200),
                "visibility" to "PUBLIC",
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun toggleLike(uid: String, post: CommunityPost, currentUserName: String): Result<Boolean> {
        val likePath = "community_posts/${post.id}/likes/$uid"
        return try {
            check(requireUid() == uid)
            val postRef = db.collection("community_posts").document(post.id)
            val likeRef = postRef.collection("likes").document(uid)
            val existingLike = likeRef.get().await().exists()
            val batch = db.batch()
            if (existingLike) {
                batch.delete(likeRef)
                batch.update(
                    postRef,
                    mapOf(
                        "likesCount" to (post.likesCount - 1L).coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            } else {
                batch.set(
                    likeRef,
                    mapOf("userId" to uid, "createdAt" to FieldValue.serverTimestamp())
                )
                batch.update(
                    postRef,
                    mapOf(
                        "likesCount" to (post.likesCount + 1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()

            if (!existingLike && post.authorId != uid) {
                sendNotification(
                    targetUid = post.authorId,
                    senderUid = uid,
                    type = "LIKE",
                    title = "New Like on Your Post",
                    body = "$currentUserName liked \"${post.title.take(60)}\"",
                    refId = post.id,
                )
            }
            Result.success(!existingLike)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, likePath)
            Result.failure(e)
        }
    }

    suspend fun addComment(
        uid: String,
        authorName: String,
        authorJexoraId: String,
        post: CommunityPost,
        body: String,
        parentCommentId: String? = null,
    ): Result<Unit> {
        val colPath = "community_posts/${post.id}/comments"
        return try {
            check(requireUid() == uid)
            val cleanBody = body.trim().take(3000)
            require(cleanBody.isNotEmpty()) { "Comment cannot be empty." }

            val postRef = db.collection("community_posts").document(post.id)
            val commentRef = postRef.collection("comments").document()
            val payload = mapOf(
                "postId" to post.id,
                "postAuthorId" to post.authorId,
                "postVisibility" to "PUBLIC",
                "authorId" to uid,
                "authorName" to authorName.take(80),
                "authorJexoraId" to authorJexoraId,
                "parentCommentId" to parentCommentId?.takeIf { it.isNotBlank() },
                "body" to cleanBody,
                "acceptedSolution" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            val batch = db.batch()
            batch.set(commentRef, payload)
            batch.update(
                postRef,
                mapOf(
                    "commentsCount" to (post.commentsCount + 1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()

            if (post.authorId != uid) {
                sendNotification(
                    targetUid = post.authorId,
                    senderUid = uid,
                    type = "COMMENT",
                    title = "New Answer on Your Post",
                    body = "$authorName replied to \"${post.title.take(60)}\"",
                    refId = post.id,
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, colPath)
            Result.failure(e)
        }
    }

    suspend fun markAcceptedSolution(uid: String, post: CommunityPost, comment: PostComment): Result<Unit> {
        val postPath = "community_posts/${post.id}"
        return try {
            check(requireUid() == uid)
            check(post.authorId == uid) { "Only the post author can mark an accepted solution." }
            val postRef = db.document(postPath)
            val commentRef = postRef.collection("comments").document(comment.id)
            val batch = db.batch()
            batch.update(
                commentRef,
                mapOf("acceptedSolution" to true, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.update(
                postRef,
                mapOf("acceptedCommentId" to comment.id, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()

            if (comment.authorId != uid) {
                sendNotification(
                    targetUid = comment.authorId,
                    senderUid = uid,
                    type = "SOLUTION",
                    title = "Your Answer Was Accepted!",
                    body = "Your solution on \"${post.title.take(60)}\" was marked as accepted.",
                    refId = post.id,
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, postPath)
            Result.failure(e)
        }
    }

    suspend fun toggleSavePost(uid: String, post: CommunityPost, currentlySaved: Boolean): Result<Unit> {
        val path = "users/$uid/saved_posts/${post.id}"
        return try {
            check(requireUid() == uid)
            val ref = db.document(path)
            if (currentlySaved) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "postId" to post.id,
                        "postTitle" to post.title.take(160),
                        "authorName" to post.authorName.take(80),
                        "category" to post.category.take(40),
                        "createdAt" to FieldValue.serverTimestamp(),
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

    suspend fun blockUser(uid: String, targetUid: String, targetName: String): Result<Unit> {
        val path = "users/$uid/blocked_users/$targetUid"
        return try {
            check(requireUid() == uid)
            require(uid != targetUid)
            db.document(path).set(
                mapOf(
                    "userId" to uid,
                    "blockedUid" to targetUid,
                    "blockedName" to targetName.take(80).ifBlank { "User" },
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun unblockUser(uid: String, targetUid: String): Result<Unit> {
        val path = "users/$uid/blocked_users/$targetUid"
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

    suspend fun submitReport(
        uid: String,
        targetType: String,
        targetId: String,
        reason: String,
    ): Result<Unit> {
        val path = "reports"
        return try {
            check(requireUid() == uid)
            val cleanReason = reason.trim().take(500)
            require(cleanReason.length >= 3) { "Please provide a brief reason (3+ chars)." }
            db.collection(path).document().set(
                mapOf(
                    "reporterId" to uid,
                    "targetType" to targetType,
                    "targetId" to targetId.take(128),
                    "reason" to cleanReason,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(uid: String, notifId: String): Result<Unit> {
        val path = "users/$uid/notifications/$notifId"
        return try {
            check(requireUid() == uid)
            db.document(path).update(mapOf("unread" to false)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendNotification(
        targetUid: String,
        senderUid: String,
        type: String,
        title: String,
        body: String,
        refId: String? = null,
    ) {
        try {
            val payload = mapOf(
                "userId" to targetUid,
                "senderId" to senderUid,
                "type" to type.take(40),
                "title" to title.take(120),
                "body" to body.take(300),
                "refId" to refId?.take(128),
                "unread" to true,
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            db.collection("users").document(targetUid).collection("notifications")
                .document().set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$targetUid/notifications")
        }
    }

    fun observeReports(uid: String): Flow<List<SafetyReport>> = flow {
        check(requireUid() == uid)
        val path = "reports"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SafetyReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    suspend fun resolveReport(reportId: String): Result<Unit> {
        val path = "reports/$reportId"
        return try {
            requireUid()
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeletePost(postId: String): Result<Unit> {
        val path = "community_posts/$postId"
        return try {
            requireUid()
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
