package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.firebase.extractFirestoreMessage
import com.example.core.localization.AppLanguage
import com.example.core.preferences.UserPreferencesRepository
import com.example.core.util.ImageEncodingUtil
import com.example.data.model.PrivateUser
import com.example.data.repository.UserRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ProfileLoadState {
    data object Loading : ProfileLoadState
    data class Ready(val user: PrivateUser?) : ProfileLoadState
    data class Error(val message: String) : ProfileLoadState
}

class SessionViewModel(
    private val userRepository: UserRepository,
    private val prefsRepository: UserPreferencesRepository,
    private val currentUserId: String,
    private val defaultName: String,
    private val defaultEmail: String,
) : ViewModel() {

    val profileState: StateFlow<ProfileLoadState> = userRepository.observePrivateUser(currentUserId)
        .map<PrivateUser?, ProfileLoadState> { ProfileLoadState.Ready(it) }
        .catch { error ->
            val fe = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fe == null && error is CancellationException) throw error
            Log.w("SessionVM", "Error observing user profile", fe ?: error)
            emit(ProfileLoadState.Error(extractFirestoreMessage(error, "Failed to load profile")))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = ProfileLoadState.Loading,
        )

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun suggestedJexoraId(): String {
        val base = defaultName.lowercase().replace(Regex("[^a-z0-9]"), "").take(10).ifEmpty { "jexora" }
        val suffix = currentUserId.takeLast(4).lowercase().replace(Regex("[^a-z0-9]"), "x")
        return "${base}_$suffix".take(20)
    }

    suspend fun encodeAvatarFromUri(context: Context, uri: Uri): String? {
        val bitmap = ImageEncodingUtil.decodeBitmapFromUri(context, uri, maxDimension = 256) ?: return null
        return ImageEncodingUtil.encodeBitmapToDataUri(bitmap, maxDimension = 256, quality = 70)
    }

    fun saveProfile(
        fullName: String,
        jexoraId: String,
        bio: String,
        photoData: String,
        language: AppLanguage,
        allowFriendRequests: Boolean = true,
        showInSearch: Boolean = true,
        readReceipts: Boolean = true,
        onComplete: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            _errorMessage.value = null
            _actionMessage.value = null

            val handle = jexoraId.trim()
            if (fullName.trim().isEmpty()) {
                _errorMessage.value = "Full name is required."
                _isSaving.value = false
                return@launch
            }
            if (!handle.matches(Regex("^[a-zA-Z0-9_]{4,20}$"))) {
                _errorMessage.value = "JEXORA ID must be 4-20 letters, numbers, or underscores."
                _isSaving.value = false
                return@launch
            }

            val availResult = userRepository.isJexoraIdAvailable(handle, currentUserId)
            if (availResult.isFailure) {
                _errorMessage.value = availResult.exceptionOrNull()?.localizedMessage ?: "Failed to verify JEXORA ID."
                _isSaving.value = false
                return@launch
            }
            if (availResult.getOrNull() == false) {
                _errorMessage.value = "That JEXORA ID is already taken. Please choose another."
                _isSaving.value = false
                return@launch
            }

            val saveResult = userRepository.saveUserProfile(
                uid = currentUserId,
                fullName = fullName,
                jexoraId = handle,
                email = defaultEmail,
                bio = bio,
                photoData = photoData,
                preferredLanguage = language.code,
                allowFriendRequests = allowFriendRequests,
                showInSearch = showInSearch,
                readReceipts = readReceipts,
            )
            _isSaving.value = false
            saveResult.onSuccess {
                prefsRepository.setLanguage(language)
                _actionMessage.value = "Profile saved."
                onComplete()
            }.onFailure { err ->
                _errorMessage.value = extractFirestoreMessage(err, "Failed to save profile.")
            }
        }
    }

    fun updatePrivacy(allowFriendRequests: Boolean, showInSearch: Boolean, readReceipts: Boolean) {
        viewModelScope.launch {
            val res = userRepository.updatePrivacySettings(
                uid = currentUserId,
                allowFriendRequests = allowFriendRequests,
                showInSearch = showInSearch,
                readReceipts = readReceipts,
            )
            res.onSuccess { _actionMessage.value = "Privacy settings updated." }
                .onFailure { _errorMessage.value = extractFirestoreMessage(it, "Failed to update privacy settings.") }
        }
    }

    fun updateLanguage(language: AppLanguage) {
        viewModelScope.launch {
            prefsRepository.setLanguage(language)
            userRepository.updatePreferredLanguage(currentUserId, language.code)
        }
    }

    fun updateRetentionMode(modeCode: String) {
        viewModelScope.launch {
            userRepository.updateRetentionMode(currentUserId, modeCode)
                .onSuccess { _actionMessage.value = "Retention policy updated." }
                .onFailure { _errorMessage.value = extractFirestoreMessage(it, "Failed to update retention policy.") }
        }
    }

    fun updateNotificationPrefs(notificationsEnabled: Boolean, hideMessagePreview: Boolean) {
        viewModelScope.launch {
            prefsRepository.setNotificationsEnabled(notificationsEnabled)
            prefsRepository.setHideMessagePreview(hideMessagePreview)
            userRepository.updateNotificationPrefs(currentUserId, notificationsEnabled, hideMessagePreview)
                .onSuccess { _actionMessage.value = "Notification privacy settings saved." }
                .onFailure { _errorMessage.value = extractFirestoreMessage(it, "Failed to save notification settings.") }
        }
    }

    fun deleteAccount(onDeleted: () -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = userRepository.deleteAccountData(currentUserId)
            _isSaving.value = false
            res.onSuccess { onDeleted() }
                .onFailure { _errorMessage.value = extractFirestoreMessage(it, "Failed to delete account data.") }
        }
    }

    fun clearMessages() {
        _errorMessage.value = null
        _actionMessage.value = null
    }
}
