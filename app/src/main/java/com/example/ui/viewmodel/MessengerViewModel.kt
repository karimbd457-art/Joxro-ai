package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.firebase.extractFirestoreMessage
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.FriendLink
import com.example.data.model.FriendRequest
import com.example.data.model.PrivateUser
import com.example.data.model.PublicProfile
import com.example.data.repository.CommunityRepository
import com.example.data.repository.MessengerRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MessengerViewModel(
    private val messengerRepository: MessengerRepository,
    private val communityRepository: CommunityRepository,
    private val currentUserId: String,
) : ViewModel() {

    val conversations: StateFlow<List<Conversation>> = messengerRepository.observeConversations(currentUserId)
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            Log.w("MessengerVM", "Conversations error", fe ?: error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val friendRequests: StateFlow<List<FriendRequest>> = messengerRepository.observeFriendRequests(currentUserId)
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val friends: StateFlow<List<FriendLink>> = messengerRepository.observeFriends(currentUserId)
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    val activeMessages: StateFlow<List<ChatMessage>> = _activeConversationId
        .flatMapLatest { convId ->
            if (convId == null) flowOf(emptyList())
            else messengerRepository.observeMessages(currentUserId, convId)
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _searchResults = MutableStateFlow<List<PublicProfile>>(emptyList())
    val searchResults: StateFlow<List<PublicProfile>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun openConversation(conversationId: String?) {
        _activeConversationId.value = conversationId
    }

    fun searchPeople(queryText: String) {
        viewModelScope.launch {
            _isSearching.value = true
            messengerRepository.searchPeople(currentUserId, queryText)
                .onSuccess { _searchResults.value = it }
                .onFailure { _statusMessage.value = extractFirestoreMessage(it, "Search failed.") }
            _isSearching.value = false
        }
    }

    fun sendFriendRequest(sender: PrivateUser, target: PublicProfile) {
        viewModelScope.launch {
            messengerRepository.sendFriendRequest(sender, target)
                .onSuccess { _statusMessage.value = "Friend request sent to ${target.fullName}." }
                .onFailure { _statusMessage.value = extractFirestoreMessage(it, "Could not send request.") }
        }
    }

    fun respondToRequest(currentUser: PrivateUser, request: FriendRequest, accept: Boolean) {
        viewModelScope.launch {
            messengerRepository.respondToFriendRequest(currentUser, request, accept)
                .onSuccess {
                    _statusMessage.value = if (accept) "Friend request accepted." else "Request declined."
                }
                .onFailure { _statusMessage.value = extractFirestoreMessage(it, "Could not update request.") }
        }
    }

    fun startDirectChat(currentUser: PrivateUser, friendUid: String, friendName: String) {
        viewModelScope.launch {
            messengerRepository.openOrCreateDirectConversation(currentUser, friendUid, friendName)
                .onSuccess { convId -> _activeConversationId.value = convId }
                .onFailure { _statusMessage.value = extractFirestoreMessage(it, "Could not open chat.") }
        }
    }

    fun createGroupChat(title: String, memberUids: List<String>, onCreated: () -> Unit) {
        viewModelScope.launch {
            messengerRepository.createGroupConversation(currentUserId, title, memberUids)
                .onSuccess { convId ->
                    _activeConversationId.value = convId
                    onCreated()
                }
                .onFailure { _statusMessage.value = extractFirestoreMessage(it, "Could not create group.") }
        }
    }

    fun updateGroup(conversationId: String, newTitle: String, updatedMembers: List<String>) {
        viewModelScope.launch {
            messengerRepository.updateGroupMembers(currentUserId, conversationId, newTitle, updatedMembers)
                .onSuccess { _statusMessage.value = "Group updated." }
                .onFailure { _statusMessage.value = extractFirestoreMessage(it, "Failed to update group.") }
        }
    }

    fun leaveGroup(conversation: Conversation) {
        viewModelScope.launch {
            messengerRepository.leaveGroup(currentUserId, conversation)
                .onSuccess {
                    _activeConversationId.value = null
                    _statusMessage.value = "Left group."
                }
                .onFailure { _statusMessage.value = extractFirestoreMessage(it, "Could not leave group.") }
        }
    }

    fun sendMessage(
        sender: PrivateUser,
        conversation: Conversation,
        text: String,
        attachmentName: String? = null,
        attachmentType: String? = null,
        imageData: String? = null,
    ) {
        viewModelScope.launch {
            messengerRepository.sendMessage(
                sender = sender,
                conversation = conversation,
                text = text,
                attachmentName = attachmentName,
                attachmentType = attachmentType,
                imageData = imageData,
            ).onFailure {
                _statusMessage.value = extractFirestoreMessage(it, "Failed to send message.")
            }
        }
    }

    fun markConversationRead(conversationId: String, messages: List<ChatMessage>, readReceiptsEnabled: Boolean) {
        if (!readReceiptsEnabled) return
        viewModelScope.launch {
            messengerRepository.markUnreadMessagesAsRead(currentUserId, conversationId, messages)
        }
    }

    fun blockAndReportPeer(targetUid: String, targetName: String, reason: String) {
        viewModelScope.launch {
            communityRepository.blockUser(currentUserId, targetUid, targetName)
            communityRepository.submitReport(currentUserId, "USER", targetUid, reason)
            _activeConversationId.value = null
            _statusMessage.value = "$targetName blocked and reported."
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }
}
