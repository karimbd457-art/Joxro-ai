package com.example.data.repository

import com.example.core.firebase.OperationType
import com.example.core.firebase.handleFirestoreError
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.FriendLink
import com.example.data.model.FriendRequest
import com.example.data.model.PrivateUser
import com.example.data.model.PublicProfile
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

class MessengerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
) {
    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    suspend fun searchPeople(uid: String, queryText: String): Result<List<PublicProfile>> {
        val path = "public_profiles"
        return try {
            check(requireUid() == uid)
            val snap = db.collection(path)
                .whereEqualTo("showInSearch", true)
                .limit(60)
                .get()
                .await()
            val q = queryText.trim().lowercase()
            val results = snap.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .filter { profile ->
                    profile.userId != uid && (
                        q.isBlank() ||
                            profile.fullNameLower.contains(q) ||
                            profile.jexoraIdLower.contains(q)
                        )
                }
            Result.success(results)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    fun observeFriendRequests(uid: String): Flow<List<FriendRequest>> = flow {
        check(requireUid() == uid)
        val path = "friend_requests"
        emitAll(
            db.collection(path)
                .whereArrayContains("participants", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FriendRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    fun observeFriends(uid: String): Flow<List<FriendLink>> = flow {
        check(requireUid() == uid)
        val path = "users/$uid/friends"
        emitAll(
            db.collection("users").document(uid).collection("friends")
                .snapshots()
                .map { snap ->
                    snap.toObjects(FriendLink::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.friendName.lowercase() }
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

    suspend fun sendFriendRequest(sender: PrivateUser, target: PublicProfile): Result<Unit> {
        val path = "friend_requests"
        return try {
            check(requireUid() == sender.userId)
            require(sender.userId != target.userId) { "Cannot send request to yourself." }
            require(target.allowFriendRequests) { "This user is not accepting friend requests." }

            val requestId = listOf(sender.userId, target.userId).sorted().joinToString("_")
            val ref = db.collection(path).document(requestId)
            if (ref.get().await().exists()) {
                return Result.failure(IllegalStateException("A friend request already exists with this user."))
            }

            ref.set(
                mapOf(
                    "fromUid" to sender.userId,
                    "fromName" to sender.fullName.take(80),
                    "fromJexoraId" to sender.jexoraId,
                    "toUid" to target.userId,
                    "toName" to target.fullName.take(80),
                    "toJexoraId" to target.jexoraId,
                    "participants" to listOf(sender.userId, target.userId),
                    "status" to "PENDING",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            // Notify recipient
            db.collection("users").document(target.userId).collection("notifications").document().set(
                mapOf(
                    "userId" to target.userId,
                    "senderId" to sender.userId,
                    "type" to "FRIEND_REQUEST",
                    "title" to "New Friend Request",
                    "body" to "${sender.fullName} (@${sender.jexoraId}) wants to connect.",
                    "refId" to requestId,
                    "unread" to true,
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

    suspend fun respondToFriendRequest(
        currentUser: PrivateUser,
        request: FriendRequest,
        accept: Boolean,
    ): Result<Unit> {
        val reqPath = "friend_requests/${request.id}"
        return try {
            check(requireUid() == currentUser.userId)
            check(request.toUid == currentUser.userId) { "Only the recipient can respond." }
            val batch = db.batch()
            val reqRef = db.document(reqPath)
            batch.update(
                reqRef,
                mapOf(
                    "status" to if (accept) "ACCEPTED" else "REJECTED",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            if (accept) {
                val myFriendRef = db.collection("users").document(currentUser.userId)
                    .collection("friends").document(request.fromUid)
                val otherFriendRef = db.collection("users").document(request.fromUid)
                    .collection("friends").document(currentUser.userId)
                batch.set(
                    myFriendRef,
                    mapOf(
                        "userId" to currentUser.userId,
                        "friendUid" to request.fromUid,
                        "friendName" to request.fromName,
                        "friendJexoraId" to request.fromJexoraId,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
                batch.set(
                    otherFriendRef,
                    mapOf(
                        "userId" to request.fromUid,
                        "friendUid" to currentUser.userId,
                        "friendName" to currentUser.fullName,
                        "friendJexoraId" to currentUser.jexoraId,
                        "friendPhotoData" to currentUser.photoData.take(150_000).ifBlank { null },
                        "createdAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null }
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, reqPath)
            Result.failure(e)
        }
    }

    fun observeConversations(uid: String): Flow<List<Conversation>> = flow {
        check(requireUid() == uid)
        val path = "conversations"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastMessageAt ?: it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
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

    fun observeMessages(uid: String, conversationId: String): Flow<List<ChatMessage>> = flow {
        check(requireUid() == uid)
        val path = "conversations/$conversationId/messages"
        emitAll(
            db.collection("conversations").document(conversationId).collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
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

    suspend fun openOrCreateDirectConversation(
        currentUser: PrivateUser,
        peerUid: String,
        peerName: String,
    ): Result<String> {
        val path = "conversations"
        return try {
            check(requireUid() == currentUser.userId)
            val convId = "dm_" + listOf(currentUser.userId, peerUid).sorted().joinToString("_")
            val ref = db.collection(path).document(convId)
            if (!ref.get().await().exists()) {
                ref.set(
                    mapOf(
                        "type" to "DIRECT",
                        "title" to peerName.take(100),
                        "createdBy" to currentUser.userId,
                        "memberUids" to listOf(currentUser.userId, peerUid),
                        "adminUids" to listOf(currentUser.userId, peerUid),
                        "lastMessage" to "",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createGroupConversation(
        creatorUid: String,
        title: String,
        memberUids: List<String>,
    ): Result<String> {
        val path = "conversations"
        return try {
            check(requireUid() == creatorUid)
            val cleanTitle = title.trim().take(100)
            require(cleanTitle.isNotEmpty()) { "Group name is required." }
            val allMembers = (memberUids + creatorUid).distinct().take(50)
            val ref = db.collection(path).document()
            ref.set(
                mapOf(
                    "type" to "GROUP",
                    "title" to cleanTitle,
                    "createdBy" to creatorUid,
                    "memberUids" to allMembers,
                    "adminUids" to listOf(creatorUid),
                    "lastMessage" to "Group created",
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun updateGroupMembers(
        adminUid: String,
        conversationId: String,
        newTitle: String,
        updatedMemberUids: List<String>,
    ): Result<Unit> {
        val path = "conversations/$conversationId"
        return try {
            check(requireUid() == adminUid)
            db.document(path).update(
                mapOf(
                    "title" to newTitle.trim().take(100),
                    "memberUids" to updatedMemberUids.distinct().take(50),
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

    suspend fun leaveGroup(uid: String, conversation: Conversation): Result<Unit> {
        val path = "conversations/${conversation.id}"
        return try {
            check(requireUid() == uid)
            val remaining = conversation.memberUids.filter { it != uid }
            db.document(path).update(
                mapOf(
                    "memberUids" to remaining,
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

    suspend fun sendMessage(
        sender: PrivateUser,
        conversation: Conversation,
        text: String,
        attachmentName: String? = null,
        attachmentType: String? = null,
        imageData: String? = null,
    ): Result<Unit> {
        val path = "conversations/${conversation.id}/messages"
        return try {
            check(requireUid() == sender.userId)
            val cleanText = text.trim().take(4000)
            require(cleanText.isNotEmpty() || !attachmentName.isNullOrBlank() || !imageData.isNullOrBlank()) {
                "Message cannot be empty."
            }
            val convRef = db.collection("conversations").document(conversation.id)
            val msgRef = convRef.collection("messages").document()
            val payload = mapOf(
                "conversationId" to conversation.id,
                "senderId" to sender.userId,
                "senderName" to sender.fullName.take(80),
                "memberUids" to conversation.memberUids,
                "text" to cleanText,
                "attachmentName" to attachmentName?.take(200),
                "attachmentType" to attachmentType?.take(80),
                "imageData" to imageData?.take(220_000),
                "deliveryStatus" to "DELIVERED",
                "readBy" to listOf(sender.userId),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            val snippet = cleanText.ifBlank { attachmentName ?: "Image attachment" }.take(200)
            val batch = db.batch()
            batch.set(msgRef, payload)
            batch.update(
                convRef,
                mapOf(
                    "lastMessage" to snippet,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markUnreadMessagesAsRead(uid: String, conversationId: String, messages: List<ChatMessage>) {
        try {
            if (auth.currentUser?.uid != uid) return
            val unread = messages.filter { it.senderId != uid && uid !in it.readBy }
            if (unread.isEmpty()) return
            val batch = db.batch()
            for (msg in unread.take(25)) {
                val ref = db.collection("conversations").document(conversationId)
                    .collection("messages").document(msg.id)
                batch.update(
                    ref,
                    mapOf(
                        "deliveryStatus" to "READ",
                        "readBy" to (msg.readBy + uid).distinct(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId/messages")
        }
    }
}
