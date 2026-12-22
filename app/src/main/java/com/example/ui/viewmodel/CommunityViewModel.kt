package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.firebase.extractFirestoreMessage
import com.example.data.model.BlockedUser
import com.example.data.model.CommunityPost
import com.example.data.model.PostComment
import com.example.data.model.PrivateUser
import com.example.data.model.PublicProfile
import com.example.data.model.SafetyReport
import com.example.data.model.SavedPost
import com.example.data.model.UserNotification
import com.example.data.repository.CommunityRepository
import com.example.data.repository.UserRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CommunityFeedState {
    data object Loading : CommunityFeedState
    data class Ready(val posts: List<CommunityPost>) : CommunityFeedState
    data class Error(val message: String) : CommunityFeedState
}

@OptIn(ExperimentalCoroutinesApi::class)
class CommunityViewModel(
    private val communityRepository: CommunityRepository,
    private val userRepository: UserRepository,
    private val currentUserId: String,
    val isAdmin: Boolean = false,
) : ViewModel() {

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedPostId = MutableStateFlow<String?>(null)
    val selectedPostId: StateFlow<String?> = _selectedPostId.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _viewedProfile = MutableStateFlow<PublicProfile?>(null)
    val viewedProfile: StateFlow<PublicProfile?> = _viewedProfile.asStateFlow()

    val blockedUsers: StateFlow<List<BlockedUser>> = communityRepository.observeBlockedUsers(currentUserId)
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val savedPosts: StateFlow<List<SavedPost>> = communityRepository.observeSavedPosts(currentUserId)
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val notifications: StateFlow<List<UserNotification>> = communityRepository.observeNotifications(currentUserId)
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val reports: StateFlow<List<SafetyReport>> = if (isAdmin) {
        communityRepository.observeReports(currentUserId)
            .catch { error ->
                val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fe == null && error is CancellationException) throw error
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
    } else {
        MutableStateFlow<List<SafetyReport>>(emptyList()).asStateFlow()
    }

    private val rawPostsFlow = communityRepository.observePublicPosts(currentUserId)
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            Log.w("CommunityVM", "Posts stream error", fe ?: error)
            _feedError.value = extractFirestoreMessage(error, "Failed to load community feed")
            emit(emptyList())
        }

    private val _feedError = MutableStateFlow<String?>(null)

    val feedState: StateFlow<CommunityFeedState> = combine(
        rawPostsFlow,
        blockedUsers,
        _selectedCategory,
        _searchQuery,
        _feedError,
    ) { posts, blocked, category, query, errorMsg ->
        if (errorMsg != null && posts.isEmpty()) {
            CommunityFeedState.Error(errorMsg)
        } else {
            val blockedIds = blocked.map { it.blockedUid }.toSet()
            val q = query.trim().lowercase()
            val filtered = posts.filter { post ->
                post.authorId !in blockedIds &&
                    (category == "All" || post.category.equals(category, ignoreCase = true)) &&
                    (q.isBlank() ||
                        post.title.lowercase().contains(q) ||
                        post.body.lowercase().contains(q) ||
                        post.authorName.lowercase().contains(q) ||
                        post.authorJexoraId.lowercase().contains(q))
            }
            CommunityFeedState.Ready(filtered)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CommunityFeedState.Loading)

    val commentsForSelectedPost: StateFlow<List<PostComment>> = _selectedPostId
        .flatMapLatest { postId ->
            if (postId == null) flowOf(emptyList())
            else communityRepository.observeComments(currentUserId, postId)
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun selectCategory(category: String) {
        _selectedCategory.value = category
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun openPost(postId: String?) {
        _selectedPostId.value = postId
    }

    fun createPost(
        user: PrivateUser,
        title: String,
        body: String,
        category: String,
        imageData: String?,
        documentName: String?,
        onSuccess: () -> Unit,
    ) {
        viewModelScope.launch {
            val res = communityRepository.createPost(
                authorId = user.userId,
                authorName = user.fullName,
                authorJexoraId = user.jexoraId,
                authorPhotoData = user.photoData,
                title = title,
                body = body,
                category = category,
                imageData = imageData,
                documentName = documentName,
            )
            res.onSuccess {
                _statusMessage.value = "Post published to Community."
                onSuccess()
            }.onFailure { err ->
                _statusMessage.value = extractFirestoreMessage(err, "Failed to publish post.")
            }
        }
    }

    fun toggleLike(post: CommunityPost, currentUserName: String) {
        viewModelScope.launch {
            communityRepository.toggleLike(currentUserId, post, currentUserName)
                .onFailure { _statusMessage.value = extractFirestoreMessage(it, "Could not update like.") }
        }
    }

    fun addComment(
        user: PrivateUser,
        post: CommunityPost,
        body: String,
        parentCommentId: String? = null,
    ) {
        viewModelScope.launch {
            communityRepository.addComment(
                uid = user.userId,
                authorName = user.fullName,
                authorJexoraId = user.jexoraId,
                post = post,
                body = body,
                parentCommentId = parentCommentId,
            ).onFailure {
                _statusMessage.value = extractFirestoreMessage(it, "Failed to post comment.")
            }
        }
    }

    fun markAcceptedSolution(post: CommunityPost, comment: PostComment) {
        viewModelScope.launch {
            communityRepository.markAcceptedSolution(currentUserId, post, comment)
                .onSuccess { _statusMessage.value = "Marked as accepted solution." }
                .onFailure { _statusMessage.value = extractFirestoreMessage(it, "Could not mark solution.") }
        }
    }

    fun toggleSavePost(post: CommunityPost, currentlySaved: Boolean) {
        viewModelScope.launch {
            communityRepository.toggleSavePost(currentUserId, post, currentlySaved)
                .onSuccess {
                    _statusMessage.value = if (currentlySaved) "Removed from saved posts." else "Post saved."
                }
        }
    }

    fun loadPublicProfile(targetUid: String) {
        viewModelScope.launch {
            userRepository.getPublicProfile(targetUid)
                .onSuccess { _viewedProfile.value = it }
                .onFailure { _statusMessage.value = extractFirestoreMessage(it, "Could not load user profile.") }
        }
    }

    fun clearViewedProfile() {
        _viewedProfile.value = null
    }

    fun blockUser(targetUid: String, targetName: String) {
        viewModelScope.launch {
            communityRepository.blockUser(currentUserId, targetUid, targetName)
                .onSuccess {
                    _viewedProfile.value = null
                    _statusMessage.value = "$targetName has been blocked."
                }
        }
    }

    fun unblockUser(targetUid: String) {
        viewModelScope.launch {
            communityRepository.unblockUser(currentUserId, targetUid)
                .onSuccess { _statusMessage.value = "User unblocked." }
        }
    }

    fun reportContent(targetType: String, targetId: String, reason: String) {
        viewModelScope.launch {
            communityRepository.submitReport(currentUserId, targetType, targetId, reason)
                .onSuccess { _statusMessage.value = "Report submitted for review." }
                .onFailure { _statusMessage.value = extractFirestoreMessage(it, "Failed to submit report.") }
        }
    }

    fun markNotificationRead(notifId: String) {
        viewModelScope.launch {
            communityRepository.markNotificationRead(currentUserId, notifId)
        }
    }

    fun resolveReport(reportId: String) {
        if (!isAdmin) return
        viewModelScope.launch {
            communityRepository.resolveReport(reportId)
                .onSuccess { _statusMessage.value = "Report resolved and cleared." }
                .onFailure { _statusMessage.value = extractFirestoreMessage(it, "Could not resolve report.") }
        }
    }

    fun adminDeletePost(postId: String) {
        if (!isAdmin) return
        viewModelScope.launch {
            communityRepository.adminDeletePost(postId)
                .onSuccess { _statusMessage.value = "Post removed by admin." }
                .onFailure { _statusMessage.value = extractFirestoreMessage(it, "Could not remove post.") }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }
}
