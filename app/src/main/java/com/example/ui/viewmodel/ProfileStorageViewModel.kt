package com.example.ui.viewmodel

import android.content.Context
import android.content.IntentSender
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.firebase.extractFirestoreMessage
import com.example.core.notifications.JexoraNotificationHelper
import com.example.data.drive.DataRetentionManager
import com.example.data.drive.DriveAuthOutcome
import com.example.data.drive.DriveRemoteFile
import com.example.data.drive.DriveStorageQuota
import com.example.data.drive.GoogleDriveService
import com.example.data.drive.LocalVaultManager
import com.example.data.drive.ParsedAiWorkspaceBackup
import com.example.data.drive.RetentionEvaluation
import com.example.data.drive.RetentionMode
import com.example.data.model.AdminAnnouncement
import com.example.data.model.DriveAccountLink
import com.example.data.model.FcmDeviceToken
import com.example.data.model.StoredFileRecord
import com.example.data.repository.AdminAnnouncementRepository
import com.example.data.repository.AiWorkspaceRepository
import com.example.data.repository.FcmTokenRepository
import com.example.data.repository.StorageRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ProfileStorageViewModel(
    private val storageRepository: StorageRepository,
    private val driveService: GoogleDriveService,
    private val vaultManager: LocalVaultManager,
    private val aiWorkspaceRepository: AiWorkspaceRepository,
    private val fcmTokenRepository: FcmTokenRepository,
    private val adminAnnouncementRepository: AdminAnnouncementRepository,
    private val currentUserId: String,
    private val isAdmin: Boolean = false,
) : ViewModel() {

    val driveAccounts: StateFlow<List<DriveAccountLink>> = storageRepository.observeDriveAccounts(currentUserId)
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val storedFiles: StateFlow<List<StoredFileRecord>> = storageRepository.observeStoredFiles(currentUserId)
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val fcmTokens: StateFlow<List<FcmDeviceToken>> = fcmTokenRepository.observeDeviceTokens(currentUserId)
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val announcements: StateFlow<List<AdminAnnouncement>> = adminAnnouncementRepository.observeAnnouncements()
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _activeAccessToken = MutableStateFlow<String?>(null)
    val activeAccessToken: StateFlow<String?> = _activeAccessToken.asStateFlow()

    private val _driveQuota = MutableStateFlow<DriveStorageQuota?>(null)
    val driveQuota: StateFlow<DriveStorageQuota?> = _driveQuota.asStateFlow()

    private val _remoteFiles = MutableStateFlow<List<DriveRemoteFile>>(emptyList())
    val remoteFiles: StateFlow<List<DriveRemoteFile>> = _remoteFiles.asStateFlow()

    private val _uploadProgress = MutableStateFlow<Float?>(null)
    val uploadProgress: StateFlow<Float?> = _uploadProgress.asStateFlow()

    private val _vaultUsageBytes = MutableStateFlow(vaultManager.computeVaultUsageBytes())
    val vaultUsageBytes: StateFlow<Long> = _vaultUsageBytes.asStateFlow()

    private val _pendingRestoreBackup = MutableStateFlow<ParsedAiWorkspaceBackup?>(null)
    val pendingRestoreBackup: StateFlow<ParsedAiWorkspaceBackup?> = _pendingRestoreBackup.asStateFlow()

    private val _retentionEvaluation = MutableStateFlow<RetentionEvaluation?>(null)
    val retentionEvaluation: StateFlow<RetentionEvaluation?> = _retentionEvaluation.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _fcmStatus = MutableStateFlow<String?>(null)
    val fcmStatus: StateFlow<String?> = _fcmStatus.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun connectDriveAccount(
        context: Context,
        fallbackEmail: String,
        fallbackName: String,
        onNeedsResolution: (IntentSender) -> Unit,
    ) {
        viewModelScope.launch {
            _errorMessage.value = null
            when (val outcome = driveService.requestDriveAuthorization(context)) {
                is DriveAuthOutcome.Authorized -> {
                    handleAuthorizedToken(outcome.accessToken, outcome.email ?: fallbackEmail, outcome.displayName ?: fallbackName)
                }
                is DriveAuthOutcome.NeedsResolution -> {
                    onNeedsResolution(outcome.intentSender)
                }
                is DriveAuthOutcome.Error -> {
                    _errorMessage.value = outcome.message
                }
            }
        }
    }

    fun reconnectDriveAccount(
        context: Context,
        accountEmail: String,
        accountName: String,
        onNeedsResolution: (IntentSender) -> Unit,
    ) {
        connectDriveAccount(context, accountEmail, accountName, onNeedsResolution)
    }

    fun onDriveResolutionAuthorized(
        accessToken: String,
        email: String,
        displayName: String,
    ) {
        viewModelScope.launch {
            handleAuthorizedToken(accessToken, email, displayName)
        }
    }

    private suspend fun handleAuthorizedToken(
        token: String,
        fallbackEmail: String,
        fallbackName: String,
    ) {
        // OAuth access token is kept strictly in RAM only (never stored in Firestore or APK)
        _activeAccessToken.value = token
        val quotaRes = driveService.fetchStorageQuota(token)
        val quota = quotaRes.getOrNull()
        if (quota != null) {
            _driveQuota.value = quota
        }
        val email = quota?.accountEmail?.ifBlank { fallbackEmail } ?: fallbackEmail
        val name = quota?.displayName?.ifBlank { fallbackName } ?: fallbackName
        storageRepository.upsertDriveAccount(
            uid = currentUserId,
            email = email,
            displayName = name,
            makePreferred = true,
        )
        refreshDriveFiles()
        _statusMessage.value = "Connected Google Drive ($email) with least-privilege drive.file permission."
    }

    fun refreshDriveFiles() {
        val token = _activeAccessToken.value ?: return
        viewModelScope.launch {
            driveService.listAuthorizedFiles(token)
                .onSuccess { _remoteFiles.value = it }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Failed to browse Drive files."
                    if (msg.contains("401") || msg.contains("invalid_token", ignoreCase = true)) {
                        _activeAccessToken.value = null
                        _errorMessage.value = "Google Drive session expired. Please tap Reconnect."
                    } else {
                        _errorMessage.value = msg
                    }
                }
        }
    }

    fun setPreferredDrive(accountId: String) {
        viewModelScope.launch {
            storageRepository.setPreferredDriveAccount(currentUserId, accountId)
                .onSuccess { _statusMessage.value = "Preferred Google Drive updated." }
                .onFailure { _errorMessage.value = extractFirestoreMessage(it, "Failed to update preferred Drive.") }
        }
    }

    fun disconnectDrive(
        context: Context,
        accountId: String,
        accountEmail: String,
        notificationsEnabled: Boolean,
    ) {
        viewModelScope.launch {
            storageRepository.disconnectDriveAccount(currentUserId, accountId)
                .onSuccess {
                    if (driveAccounts.value.size <= 1) {
                        _activeAccessToken.value = null
                        _remoteFiles.value = emptyList()
                        _driveQuota.value = null
                    }
                    _statusMessage.value = "Google Drive account disconnected."
                    if (notificationsEnabled) {
                        JexoraNotificationHelper.showNotification(
                            context = context.applicationContext,
                            notificationId = ("drive_disc_$accountId").hashCode(),
                            type = "DRIVE_DISCONNECTED",
                            title = "Google Drive Disconnected",
                            body = "$accountEmail has been disconnected. Cloud backup before auto-cleanup is paused until reconnected.",
                            hidePrivatePreview = false,
                        )
                    }
                }
                .onFailure { _errorMessage.value = extractFirestoreMessage(it, "Failed to disconnect Drive.") }
        }
    }

    private suspend fun buildWorkspaceBackupPayload(): Result<Pair<String, ByteArray>> {
        val threadsRes = aiWorkspaceRepository.fetchThreadsWithMessagesOnce(currentUserId)
        val scansRes = aiWorkspaceRepository.fetchVisionScansOnce(currentUserId)
        val logsRes = aiWorkspaceRepository.fetchVoiceLogsOnce(currentUserId)

        if (threadsRes.isFailure) return Result.failure(threadsRes.exceptionOrNull()!!)
        if (scansRes.isFailure) return Result.failure(scansRes.exceptionOrNull()!!)
        if (logsRes.isFailure) return Result.failure(logsRes.exceptionOrNull()!!)

        val bytes = DataRetentionManager.serializeWorkspaceBackup(
            threadsWithMessages = threadsRes.getOrThrow(),
            visionScans = scansRes.getOrThrow(),
            voiceLogs = logsRes.getOrThrow(),
        )
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return Result.success("jexora_ai_history_backup_$stamp.json" to bytes)
    }

    fun exportWorkspaceBackupJson(onReady: (String, ByteArray) -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            buildWorkspaceBackupPayload()
                .onSuccess { (fileName, bytes) ->
                    _statusMessage.value = "Backup export prepared ($fileName)."
                    onReady(fileName, bytes)
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Failed to prepare backup export."
                }
            _isBusy.value = false
        }
    }

    fun backupAiWorkspaceToDrive(
        context: Context,
        notificationsEnabled: Boolean,
    ) {
        val token = _activeAccessToken.value
        val preferredEmail = driveAccounts.value.firstOrNull { it.preferred }?.email
            ?: _driveQuota.value?.accountEmail
        if (token.isNullOrBlank() || preferredEmail.isNullOrBlank()) {
            _errorMessage.value = "Please connect or reconnect your Google Drive account first."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _uploadProgress.value = 0.1f
            val payloadRes = buildWorkspaceBackupPayload()
            if (payloadRes.isFailure) {
                _uploadProgress.value = null
                _isBusy.value = false
                val msg = payloadRes.exceptionOrNull()?.localizedMessage ?: "Could not collect AI history."
                _errorMessage.value = msg
                return@launch
            }

            val (fileName, bytes) = payloadRes.getOrThrow()
            val localSave = vaultManager.saveFile(fileName, bytes)
            _vaultUsageBytes.value = vaultManager.computeVaultUsageBytes()
            val recordId = storageRepository.recordStoredFile(
                uid = currentUserId,
                fileName = fileName,
                mimeType = "application/json",
                sizeBytes = bytes.size.toLong(),
                storageLocation = "LOCAL_VAULT",
                backupVerified = false,
                localPath = localSave.getOrNull()?.absolutePath,
            ).getOrNull()

            val uploadRes = driveService.uploadFile(
                accessToken = token,
                fileName = fileName,
                mimeType = "application/json",
                bytes = bytes,
                onProgress = { _uploadProgress.value = it },
            )
            _uploadProgress.value = null
            _isBusy.value = false

            uploadRes.onSuccess { remote ->
                if (recordId != null) {
                    storageRepository.markDriveBackupConfirmed(
                        uid = currentUserId,
                        fileId = recordId,
                        driveAccountEmail = preferredEmail,
                        driveFileId = remote.id,
                    )
                }
                refreshDriveFiles()
                _statusMessage.value = "Verified Drive backup completed (${remote.name})."
                if (notificationsEnabled) {
                    JexoraNotificationHelper.showNotification(
                        context = context.applicationContext,
                        notificationId = ("backup_ok_${remote.id}").hashCode(),
                        type = "BACKUP_SUCCESS",
                        title = "Google Drive Backup Verified",
                        body = "${remote.name} was uploaded and confirmed on $preferredEmail.",
                        hidePrivatePreview = false,
                    )
                }
            }.onFailure { err ->
                Log.e("ProfileStorageVM", "Workspace Drive backup failed", err)
                val reason = err.localizedMessage ?: "Upload failed."
                _errorMessage.value = "Drive backup FAILED (no data deleted): $reason"
                if (notificationsEnabled) {
                    JexoraNotificationHelper.showNotification(
                        context = context.applicationContext,
                        notificationId = ("backup_fail_${System.currentTimeMillis()}").hashCode(),
                        type = "BACKUP_FAILED",
                        title = "Backup Failed — Data Protected",
                        body = "Google Drive backup could not be verified. Nothing was deleted.",
                        hidePrivatePreview = false,
                    )
                }
            }
        }
    }

    fun prepareRestoreFromDrive(remoteFile: DriveRemoteFile) {
        val token = _activeAccessToken.value ?: run {
            _errorMessage.value = "Please authorize or reconnect Google Drive first."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _uploadProgress.value = 0.3f
            val dl = driveService.downloadFile(token, remoteFile.id)
            _uploadProgress.value = null
            _isBusy.value = false
            dl.onSuccess { bytes ->
                prepareRestoreFromBytes(bytes, "Google Drive: ${remoteFile.name}")
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Could not download backup file."
            }
        }
    }

    fun prepareRestoreFromBytes(bytes: ByteArray, sourceLabel: String) {
        DataRetentionManager.parseWorkspaceBackup(bytes, sourceLabel)
            .onSuccess { parsed ->
                _pendingRestoreBackup.value = parsed
            }
            .onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Invalid backup JSON file."
            }
    }

    fun dismissPendingRestore() {
        _pendingRestoreBackup.value = null
    }

    fun confirmRestoreFromPendingBackup() {
        val backup = _pendingRestoreBackup.value ?: return
        _pendingRestoreBackup.value = null
        viewModelScope.launch {
            _isBusy.value = true
            var restoredThreads = 0
            var restoredScans = 0
            var restoredLogs = 0

            backup.threads.forEach { t ->
                aiWorkspaceRepository.restoreThreadWithMessages(
                    uid = currentUserId,
                    title = t.title,
                    language = t.language,
                    lastMessage = t.lastMessage,
                    messages = t.messages,
                ).onSuccess { restoredThreads++ }
            }
            backup.visionScans.forEach { s ->
                aiWorkspaceRepository.saveVisionScan(
                    uid = currentUserId,
                    mode = s.mode,
                    prompt = s.prompt,
                    analysis = s.analysis,
                    thumbnailData = s.thumbnailData,
                ).onSuccess { restoredScans++ }
            }
            backup.voiceLogs.forEach { l ->
                aiWorkspaceRepository.saveVoiceLog(
                    uid = currentUserId,
                    language = l.language,
                    userTranscript = l.userTranscript,
                    aiResponse = l.aiResponse,
                ).onSuccess { restoredLogs++ }
            }
            _isBusy.value = false
            _statusMessage.value = "Restored $restoredThreads chat(s), $restoredScans vision scan(s), and $restoredLogs voice log(s)."
        }
    }

    fun evaluateAndOptionallyApplyRetention(
        context: Context,
        modeCode: String,
        applyDeletionNow: Boolean,
        notificationsEnabled: Boolean,
    ) {
        val mode = RetentionMode.fromCode(modeCode)
        viewModelScope.launch {
            _isBusy.value = true
            val threads = aiWorkspaceRepository.fetchThreadsWithMessagesOnce(currentUserId).getOrNull()?.map { it.first }.orEmpty()
            val scans = aiWorkspaceRepository.fetchVisionScansOnce(currentUserId).getOrNull().orEmpty()
            val logs = aiWorkspaceRepository.fetchVoiceLogsOnce(currentUserId).getOrNull().orEmpty()

            val eval = DataRetentionManager.evaluateRetention(
                mode = mode,
                threads = threads,
                visionScans = scans,
                voiceLogs = logs,
                driveAccounts = driveAccounts.value,
                storedFiles = storedFiles.value,
                hasLiveDriveToken = !_activeAccessToken.value.isNullOrBlank(),
            )
            _retentionEvaluation.value = eval

            if (eval.totalExpired == 0) {
                _isBusy.value = false
                if (applyDeletionNow) {
                    _statusMessage.value = "No expired temporary AI records found for ${mode.code}."
                }
                return@launch
            }

            if (eval.blockReason != null) {
                _isBusy.value = false
                _errorMessage.value = eval.blockReason
                if (notificationsEnabled) {
                    JexoraNotificationHelper.showNotification(
                        context = context.applicationContext,
                        notificationId = 8042,
                        type = "RETENTION_WARNING",
                        title = "Auto-Cleanup Blocked (Backup Needed)",
                        body = eval.blockReason,
                        hidePrivatePreview = false,
                    )
                }
                return@launch
            }

            if (!applyDeletionNow) {
                _isBusy.value = false
                if (notificationsEnabled) {
                    JexoraNotificationHelper.showNotification(
                        context = context.applicationContext,
                        notificationId = 8041,
                        type = "RETENTION_WARNING",
                        title = "Temporary AI History Ready for Cleanup",
                        body = "${eval.totalExpired} expired item(s) found. Export or back up before clearing.",
                        hidePrivatePreview = false,
                    )
                }
                return@launch
            }

            var deletedCount = 0
            eval.expiredThreadIds.forEach { id ->
                aiWorkspaceRepository.deleteAiThread(currentUserId, id).onSuccess { deletedCount++ }
            }
            eval.expiredVisionScanIds.forEach { id ->
                aiWorkspaceRepository.deleteVisionScan(currentUserId, id).onSuccess { deletedCount++ }
            }
            eval.expiredVoiceLogIds.forEach { id ->
                aiWorkspaceRepository.deleteVoiceLog(currentUserId, id).onSuccess { deletedCount++ }
            }
            _retentionEvaluation.value = eval.copy(
                expiredThreadIds = emptyList(),
                expiredVisionScanIds = emptyList(),
                expiredVoiceLogIds = emptyList(),
                canDeleteSafely = false,
            )
            _isBusy.value = false
            _statusMessage.value = "Cleared $deletedCount expired temporary AI record(s). Essential & medical records preserved."
        }
    }

    fun registerCurrentFcmToken() {
        viewModelScope.launch {
            fcmTokenRepository.registerCurrentDeviceToken(currentUserId)
                .onSuccess {
                    _fcmStatus.value = "This device is registered for FCM notifications."
                }
                .onFailure { err ->
                    _fcmStatus.value = "FCM registration unavailable: ${err.localizedMessage ?: "Check Google Play Services"}"
                }
        }
    }

    fun publishAdminAnnouncement(title: String, body: String, onDone: () -> Unit = {}) {
        if (!isAdmin) return
        viewModelScope.launch {
            adminAnnouncementRepository.publishAnnouncement(title, body)
                .onSuccess {
                    _statusMessage.value = "Admin announcement published."
                    onDone()
                }
                .onFailure { err ->
                    _errorMessage.value = extractFirestoreMessage(err, "Failed to publish announcement.")
                }
        }
    }

    fun deleteAdminAnnouncement(id: String) {
        if (!isAdmin) return
        viewModelScope.launch {
            adminAnnouncementRepository.deleteAnnouncement(id)
                .onSuccess { _statusMessage.value = "Announcement removed." }
                .onFailure { err -> _errorMessage.value = extractFirestoreMessage(err, "Failed to remove announcement.") }
        }
    }

    fun saveFileToVaultAndOptionallyDrive(
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        uploadToDriveNow: Boolean,
    ) {
        viewModelScope.launch {
            _errorMessage.value = null
            _statusMessage.value = null
            val localSave = vaultManager.saveFile(fileName, bytes)
            if (localSave.isFailure) {
                _errorMessage.value = localSave.exceptionOrNull()?.localizedMessage ?: "Failed to save locally."
                return@launch
            }
            val savedFile = localSave.getOrThrow()
            _vaultUsageBytes.value = vaultManager.computeVaultUsageBytes()

            val recordRes = storageRepository.recordStoredFile(
                uid = currentUserId,
                fileName = fileName,
                mimeType = mimeType,
                sizeBytes = bytes.size.toLong(),
                storageLocation = "LOCAL_VAULT",
                backupVerified = false,
                localPath = savedFile.absolutePath,
            )
            val recordId = recordRes.getOrNull()

            if (!uploadToDriveNow) {
                _statusMessage.value = "Saved to persistent Local Vault (retained until you delete it)."
                return@launch
            }

            val token = _activeAccessToken.value
            val preferredEmail = driveAccounts.value.firstOrNull { it.preferred }?.email
            if (token.isNullOrBlank() || preferredEmail.isNullOrBlank()) {
                _statusMessage.value = "Saved locally. Connect and authorize Google Drive first to confirm cloud backup."
                return@launch
            }

            _uploadProgress.value = 0.05f
            val uploadRes = driveService.uploadFile(
                accessToken = token,
                fileName = fileName,
                mimeType = mimeType,
                bytes = bytes,
                onProgress = { prog -> _uploadProgress.value = prog },
            )
            _uploadProgress.value = null

            uploadRes.onSuccess { remote ->
                if (recordId != null) {
                    storageRepository.markDriveBackupConfirmed(
                        uid = currentUserId,
                        fileId = recordId,
                        driveAccountEmail = preferredEmail,
                        driveFileId = remote.id,
                    )
                }
                refreshDriveFiles()
                _statusMessage.value = "Upload confirmed to Google Drive (${remote.name})."
            }.onFailure { err ->
                Log.e("ProfileStorageVM", "Drive upload failed", err)
                _errorMessage.value = "Drive upload failed (saved locally, NOT backed up): ${err.localizedMessage}"
            }
        }
    }

    fun deleteStoredFile(record: StoredFileRecord) {
        viewModelScope.launch {
            if (record.localPath.isNotBlank()) {
                vaultManager.deleteFile(record.localPath)
                _vaultUsageBytes.value = vaultManager.computeVaultUsageBytes()
            }
            val token = _activeAccessToken.value
            if (!token.isNullOrBlank() && record.driveFileId.isNotBlank()) {
                driveService.deleteRemoteFile(token, record.driveFileId)
            }
            storageRepository.deleteStoredFileRecord(currentUserId, record.id)
                .onSuccess { _statusMessage.value = "Deleted ${record.fileName}." }
        }
    }

    fun downloadDriveFileToVault(remoteFile: DriveRemoteFile) {
        val token = _activeAccessToken.value ?: run {
            _errorMessage.value = "Authorize Google Drive to download files."
            return
        }
        viewModelScope.launch {
            _uploadProgress.value = 0.25f
            val dl = driveService.downloadFile(token, remoteFile.id)
            _uploadProgress.value = null
            dl.onSuccess { bytes ->
                val saved = vaultManager.saveFile(remoteFile.name, bytes)
                _vaultUsageBytes.value = vaultManager.computeVaultUsageBytes()
                if (saved.isSuccess) {
                    storageRepository.recordStoredFile(
                        uid = currentUserId,
                        fileName = remoteFile.name,
                        mimeType = remoteFile.mimeType,
                        sizeBytes = bytes.size.toLong(),
                        storageLocation = "GOOGLE_DRIVE",
                        driveAccountEmail = _driveQuota.value?.accountEmail,
                        driveFileId = remoteFile.id,
                        backupVerified = true,
                        localPath = saved.getOrNull()?.absolutePath,
                    )
                    _statusMessage.value = "Downloaded ${remoteFile.name} to Local Vault."
                }
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Download failed."
            }
        }
    }

    fun clearMessages() {
        _statusMessage.value = null
        _errorMessage.value = null
    }
}
