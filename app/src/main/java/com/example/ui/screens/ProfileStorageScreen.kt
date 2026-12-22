package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.jexoraStrings
import com.example.core.notifications.JexoraNotificationHelper
import com.example.core.util.ImageEncodingUtil
import com.example.data.drive.RetentionMode
import com.example.data.model.PrivateUser
import com.example.ui.components.JexoraAvatar
import com.example.ui.components.JexoraEmptyState
import com.example.ui.components.JexoraGlassCard
import com.example.ui.theme.LocalJexoraColors
import com.example.ui.theme.ThemePreference
import com.example.ui.viewmodel.CommunityFeedState
import com.example.ui.viewmodel.CommunityViewModel
import com.example.ui.viewmodel.MessengerViewModel
import com.example.ui.viewmodel.ProfileStorageViewModel
import com.example.ui.viewmodel.SessionViewModel
import com.google.android.gms.auth.api.identity.Identity
import kotlinx.coroutines.launch

@Composable
fun ProfileStorageScreen(
    sessionViewModel: SessionViewModel,
    storageViewModel: ProfileStorageViewModel,
    communityViewModel: CommunityViewModel,
    messengerViewModel: MessengerViewModel,
    currentUser: PrivateUser,
    themePreference: ThemePreference,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectTheme: (ThemePreference) -> Unit,
    onSignOut: () -> Unit,
    onOpenAbout: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val strings = jexoraStrings
    val currentLanguage = LocalAppLanguage.current
    val ext = LocalJexoraColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val driveAccounts by storageViewModel.driveAccounts.collectAsStateWithLifecycle()
    val storedFiles by storageViewModel.storedFiles.collectAsStateWithLifecycle()
    val remoteFiles by storageViewModel.remoteFiles.collectAsStateWithLifecycle()
    val driveQuota by storageViewModel.driveQuota.collectAsStateWithLifecycle()
    val uploadProgress by storageViewModel.uploadProgress.collectAsStateWithLifecycle()
    val vaultUsageBytes by storageViewModel.vaultUsageBytes.collectAsStateWithLifecycle()
    val activeAccessToken by storageViewModel.activeAccessToken.collectAsStateWithLifecycle()
    val fcmTokens by storageViewModel.fcmTokens.collectAsStateWithLifecycle()
    val fcmStatus by storageViewModel.fcmStatus.collectAsStateWithLifecycle()
    val announcements by storageViewModel.announcements.collectAsStateWithLifecycle()
    val pendingRestoreBackup by storageViewModel.pendingRestoreBackup.collectAsStateWithLifecycle()
    val retentionEvaluation by storageViewModel.retentionEvaluation.collectAsStateWithLifecycle()
    val isStorageBusy by storageViewModel.isBusy.collectAsStateWithLifecycle()
    val storageStatus by storageViewModel.statusMessage.collectAsStateWithLifecycle()
    val storageError by storageViewModel.errorMessage.collectAsStateWithLifecycle()
    val sessionMsg by sessionViewModel.actionMessage.collectAsStateWithLifecycle()
    val sessionErr by sessionViewModel.errorMessage.collectAsStateWithLifecycle()

    val feedState by communityViewModel.feedState.collectAsStateWithLifecycle()
    val savedPosts by communityViewModel.savedPosts.collectAsStateWithLifecycle()
    val friends by messengerViewModel.friends.collectAsStateWithLifecycle()
    val blockedUsers by communityViewModel.blockedUsers.collectAsStateWithLifecycle()
    val reports by communityViewModel.reports.collectAsStateWithLifecycle()
    val isAdmin = communityViewModel.isAdmin

    val myPosts = remember(feedState, currentUser.userId) {
        (feedState as? CommunityFeedState.Ready)?.posts?.filter { it.authorId == currentUser.userId }.orEmpty()
    }

    var activeSection by remember { mutableIntStateOf(0) } // 0: Drive & Vault, 1: My Posts, 2: Saved, 3: Friends, 4: Settings, 5: Admin
    var showEditProfile by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var uploadToDriveWithFile by remember { mutableStateOf(true) }
    var pendingExportBytes by remember { mutableStateOf<ByteArray?>(null) }
    var hasNotifPermission by remember { mutableStateOf(JexoraNotificationHelper.hasNotificationPermission(context)) }
    var announcementTitle by remember { mutableStateOf("") }
    var announcementBody by remember { mutableStateOf("") }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        if (granted) {
            JexoraNotificationHelper.ensureChannels(context)
            storageViewModel.registerCurrentFcmToken()
            Toast.makeText(context, "Notifications enabled for this device.", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Notification permission denied. In-app alerts remain active.", Toast.LENGTH_LONG).show()
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val bytes = pendingExportBytes
        pendingExportBytes = null
        if (uri != null && bytes != null) {
            scope.launch {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(bytes)
                        out.flush()
                    } ?: error("Could not open export destination.")
                }.onSuccess {
                    Toast.makeText(context, "Backup JSON exported successfully.", Toast.LENGTH_LONG).show()
                }.onFailure { err ->
                    Toast.makeText(context, err.localizedMessage ?: "Export failed.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val restoreBackupPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                ImageEncodingUtil.readDocumentAttachment(context, uri).onSuccess { doc ->
                    storageViewModel.prepareRestoreFromBytes(doc.bytes, "Local File: ${doc.fileName}")
                }.onFailure { err ->
                    Toast.makeText(context, err.localizedMessage ?: "Could not read backup file.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val driveResolutionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            try {
                val authResult = Identity.getAuthorizationClient(context)
                    .getAuthorizationResultFromIntent(result.data!!)
                val token = authResult.accessToken
                if (!token.isNullOrBlank()) {
                    val acct = authResult.toGoogleSignInAccount()
                    storageViewModel.onDriveResolutionAuthorized(
                        accessToken = token,
                        email = acct?.email ?: currentUser.email,
                        displayName = acct?.displayName ?: currentUser.fullName,
                    )
                }
            } catch (e: Exception) {
                Toast.makeText(context, e.localizedMessage ?: "Drive authorization error", Toast.LENGTH_LONG).show()
            }
        }
    }

    val fileUploadPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                ImageEncodingUtil.readDocumentAttachment(context, uri).onSuccess { doc ->
                    storageViewModel.saveFileToVaultAndOptionallyDrive(
                        fileName = doc.fileName,
                        mimeType = doc.mimeType,
                        bytes = doc.bytes,
                        uploadToDriveNow = uploadToDriveWithFile,
                    )
                }.onFailure { err ->
                    Toast.makeText(context, err.localizedMessage ?: "Could not read file.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    LaunchedEffect(storageStatus, storageError, sessionMsg, sessionErr) {
        val msg = storageStatus ?: storageError ?: sessionMsg ?: sessionErr
        if (msg != null) {
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            storageViewModel.clearMessages()
            sessionViewModel.clearMessages()
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Profile Header Card
        item {
            JexoraGlassCard(modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    JexoraAvatar(
                        name = currentUser.fullName,
                        photoData = currentUser.photoData,
                        size = 68.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = currentUser.fullName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            if (isAdmin) {
                                Surface(
                                    color = ext.verifiedGreen.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            Icons.Rounded.VerifiedUser,
                                            contentDescription = strings.adminBadge,
                                            tint = ext.verifiedGreen,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = strings.adminBadge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.verifiedGreen,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                        Text(
                            text = "@${currentUser.jexoraId}",
                            style = MaterialTheme.typography.labelLarge,
                            color = ext.cyanAccent,
                        )
                        Text(
                            text = currentUser.email,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = { showEditProfile = true },
                        modifier = Modifier.testTag("profile_edit_button"),
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Edit Profile")
                    }
                }
                if (currentUser.bio.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(currentUser.bio, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        // Section Pills
        item {
            val sections = buildList {
                add(strings.googleDriveSection)
                add("${strings.myPosts} (${myPosts.size})")
                add("${strings.mySavedPosts} (${savedPosts.size})")
                add("${strings.myFriends} (${friends.size})")
                add(strings.privacySettings)
                if (isAdmin) add("${strings.adminPanelTitle} (${reports.size})")
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                sections.forEachIndexed { idx, label ->
                    FilterChip(
                        selected = activeSection == idx,
                        onClick = { activeSection = idx },
                        label = { Text(label) },
                        modifier = Modifier.testTag("profile_section_$idx"),
                    )
                }
            }
        }

        when (activeSection) {
            0 -> {
                // Google Accounts & Drive Management
                item {
                    JexoraGlassCard(modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                        Text(
                            text = strings.googleDriveSection,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Sign-In Account: ${currentUser.email}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            color = ext.cyanAccent.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = strings.localVaultRetentionNotice,
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.cyanAccent,
                                modifier = Modifier.padding(10.dp),
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Button(
                                onClick = {
                                    storageViewModel.connectDriveAccount(
                                        context = context,
                                        fallbackEmail = currentUser.email,
                                        fallbackName = currentUser.fullName,
                                        onNeedsResolution = { sender ->
                                            driveResolutionLauncher.launch(IntentSenderRequest.Builder(sender).build())
                                        },
                                    )
                                },
                                modifier = Modifier.weight(1f).testTag("connect_drive_button"),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (driveAccounts.isEmpty()) strings.connectGoogleDrive else strings.addDriveAccount)
                            }
                            if (activeAccessToken != null) {
                                IconButton(onClick = { storageViewModel.refreshDriveFiles() }) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh Drive")
                                }
                            }
                        }

                        if (driveQuota != null) {
                            val quota = driveQuota!!
                            val limitMb = (quota.limitBytes / (1024.0 * 1024.0)).coerceAtLeast(1.0)
                            val usedMb = quota.usedBytes / (1024.0 * 1024.0)
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Drive Usage (${quota.accountEmail}): ${"%.1f".format(usedMb)} MB / ${"%.0f".format(limitMb)} MB",
                                style = MaterialTheme.typography.labelMedium,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { (usedMb / limitMb).toFloat().coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Persistent Local Vault: ${vaultUsageBytes / 1024} KB used",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        if (uploadProgress != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { uploadProgress ?: 0f },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    uploadToDriveWithFile = false
                                    fileUploadPicker.launch(arrayOf("*/*"))
                                },
                                modifier = Modifier.weight(1f).testTag("upload_local_vault_button"),
                            ) {
                                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.saveToVaultLabel)
                            }
                            Button(
                                onClick = {
                                    uploadToDriveWithFile = true
                                    fileUploadPicker.launch(arrayOf("*/*"))
                                },
                                modifier = Modifier.weight(1f).testTag("upload_drive_button"),
                            ) {
                                Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(strings.uploadToDrive)
                            }
                        }

                        if (driveAccounts.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(10.dp))
                            driveAccounts.forEach { account ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(account.email, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = if (account.preferred) strings.preferredLabel else strings.connectedDriveScopeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (account.preferred) ext.verifiedGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (!account.preferred) {
                                        TextButton(onClick = { storageViewModel.setPreferredDrive(account.id) }) {
                                            Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(strings.setPreferred)
                                        }
                                    }
                                    TextButton(
                                        onClick = {
                                            storageViewModel.reconnectDriveAccount(
                                                context = context,
                                                accountEmail = account.email,
                                                accountName = account.displayName,
                                                onNeedsResolution = { sender ->
                                                    driveResolutionLauncher.launch(IntentSenderRequest.Builder(sender).build())
                                                },
                                            )
                                        },
                                        modifier = Modifier.testTag("reconnect_drive_button"),
                                    ) {
                                        Text(strings.reconnectLabel)
                                    }
                                    TextButton(
                                        onClick = {
                                            storageViewModel.disconnectDrive(
                                                context = context,
                                                accountId = account.id,
                                                accountEmail = account.email,
                                                notificationsEnabled = currentUser.notificationsEnabled,
                                            )
                                        },
                                        modifier = Modifier.testTag("disconnect_drive_button"),
                                    ) {
                                        Text(strings.disconnectLabel, color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(12.dp))

                        // AI Workspace Backup & Restore Controls
                        Text(
                            text = strings.backupSectionTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = strings.backupSectionDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = {
                                    storageViewModel.backupAiWorkspaceToDrive(
                                        context = context,
                                        notificationsEnabled = currentUser.notificationsEnabled,
                                    )
                                },
                                enabled = !isStorageBusy && activeAccessToken != null,
                                modifier = Modifier.weight(1f).testTag("backup_ai_drive_button"),
                            ) {
                                Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.backupToDriveButton)
                            }
                            OutlinedButton(
                                onClick = {
                                    storageViewModel.exportWorkspaceBackupJson { fileName, bytes ->
                                        pendingExportBytes = bytes
                                        exportBackupLauncher.launch(fileName)
                                    }
                                },
                                enabled = !isStorageBusy,
                                modifier = Modifier.weight(1f).testTag("export_backup_json_button"),
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.exportJsonButton)
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                restoreBackupPicker.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            enabled = !isStorageBusy,
                            modifier = Modifier.fillMaxWidth().testTag("restore_backup_local_button"),
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.restoreBackupLocalButton)
                        }
                    }
                }

                // Temporary Data Retention Policy Card
                item {
                    val activeRetention = RetentionMode.fromCode(currentUser.retentionMode)
                    JexoraGlassCard(modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = ext.cyanAccent)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.retentionTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = strings.retentionDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        ) {
                            listOf(
                                RetentionMode.KEEP to strings.retentionKeep,
                                RetentionMode.HOURS_24 to strings.retention24h,
                                RetentionMode.HOURS_72 to strings.retention72h,
                            ).forEach { (mode, label) ->
                                FilterChip(
                                    selected = activeRetention == mode,
                                    onClick = { sessionViewModel.updateRetentionMode(mode.code) },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("retention_${mode.code}"),
                                )
                            }
                        }
                        if (activeRetention != RetentionMode.KEEP) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                color = ext.cyanAccent.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = strings.retentionSafetyRule,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.cyanAccent,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }
                        val eval = retentionEvaluation
                        if (eval != null && eval.totalExpired > 0) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                color = if (eval.blockReason != null) {
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = if (eval.blockReason != null) MaterialTheme.colorScheme.error else ext.cyanAccent,
                                    )
                                    Text(
                                        text = eval.blockReason
                                            ?: "${eval.totalExpired} expired temporary item(s) ready (threads: ${eval.expiredThreadIds.size}, vision: ${eval.expiredVisionScanIds.size}, voice: ${eval.expiredVoiceLogIds.size}).",
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = {
                                    storageViewModel.evaluateAndOptionallyApplyRetention(
                                        context = context,
                                        modeCode = currentUser.retentionMode,
                                        applyDeletionNow = false,
                                        notificationsEnabled = currentUser.notificationsEnabled,
                                    )
                                },
                                enabled = !isStorageBusy,
                                modifier = Modifier.weight(1f).testTag("check_retention_button"),
                            ) {
                                Text(strings.checkExpiredButton)
                            }
                            if (eval?.canDeleteSafely == true) {
                                Button(
                                    onClick = {
                                        storageViewModel.evaluateAndOptionallyApplyRetention(
                                            context = context,
                                            modeCode = currentUser.retentionMode,
                                            applyDeletionNow = true,
                                            notificationsEnabled = currentUser.notificationsEnabled,
                                        )
                                    },
                                    enabled = !isStorageBusy,
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier.weight(1f).testTag("clear_expired_button"),
                                ) {
                                    Text(strings.clearExpiredButton)
                                }
                            }
                        }
                    }
                }

                // Stored Files List
                if (storedFiles.isNotEmpty()) {
                    item {
                        Text(
                            text = "Retained Files & Backups (${storedFiles.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
                        )
                    }
                    items(storedFiles, key = { it.id }) { file ->
                        JexoraGlassCard(
                            modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
                            contentPadding = PaddingValues(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(
                                        imageVector = if (file.backupVerified && file.driveFileId.isNotBlank()) Icons.Rounded.CloudDone else Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = if (file.backupVerified) ext.verifiedGreen else ext.cyanAccent,
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(file.fileName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        val statusLabel = if (file.backupVerified && file.driveFileId.isNotBlank()) {
                                            "Backed up to ${file.driveAccountEmail}"
                                        } else {
                                            "Local Vault only • ${file.sizeBytes / 1024} KB"
                                        }
                                        Text(statusLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                IconButton(onClick = { storageViewModel.deleteStoredFile(file) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete File", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                // Remote Authorized Google Drive Browser
                if (remoteFiles.isNotEmpty()) {
                    item {
                        Text(
                            text = "Authorized Google Drive Files (${remoteFiles.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
                        )
                    }
                    items(remoteFiles, key = { it.id }) { remote ->
                        JexoraGlassCard(
                            modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
                            contentPadding = PaddingValues(12.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(remote.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${remote.sizeBytes / 1024} KB • ${remote.mimeType}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (remote.name.endsWith(".json", ignoreCase = true) || remote.mimeType.contains("json", ignoreCase = true)) {
                                    IconButton(
                                        onClick = { storageViewModel.prepareRestoreFromDrive(remote) },
                                        modifier = Modifier.testTag("drive_restore_item"),
                                    ) {
                                        Icon(Icons.Rounded.Restore, contentDescription = "Restore from Drive Backup", tint = ext.verifiedGreen)
                                    }
                                }
                                IconButton(onClick = { storageViewModel.downloadDriveFileToVault(remote) }) {
                                    Icon(Icons.Rounded.Download, contentDescription = "Download to Vault", tint = ext.cyanAccent)
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                if (myPosts.isEmpty()) {
                    item {
                        JexoraEmptyState(
                            icon = Icons.Rounded.Forum,
                            title = strings.myPosts,
                            subtitle = "Posts you create in Community will appear here.",
                        )
                    }
                } else {
                    items(myPosts, key = { it.id }) { post ->
                        JexoraGlassCard(modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                            Text(post.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(post.body, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text("${post.category} • ${post.likesCount} likes • ${post.commentsCount} replies", style = MaterialTheme.typography.labelSmall, color = ext.cyanAccent)
                        }
                    }
                }
            }

            2 -> {
                if (savedPosts.isEmpty()) {
                    item {
                        JexoraEmptyState(
                            icon = Icons.Rounded.Bookmark,
                            title = strings.mySavedPosts,
                            subtitle = "Bookmark posts in Community to revisit them here.",
                        )
                    }
                } else {
                    items(savedPosts, key = { it.id }) { saved ->
                        JexoraGlassCard(modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                            Text(saved.postTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${saved.authorName} • ${saved.category}", style = MaterialTheme.typography.labelSmall, color = ext.cyanAccent)
                        }
                    }
                }
            }

            3 -> {
                if (friends.isEmpty() && blockedUsers.isEmpty()) {
                    item {
                        JexoraEmptyState(
                            icon = Icons.Rounded.People,
                            title = strings.myFriends,
                            subtitle = strings.searchByNameOrId,
                        )
                    }
                } else {
                    items(friends, key = { it.id }) { f ->
                        JexoraGlassCard(
                            modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
                            contentPadding = PaddingValues(12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                JexoraAvatar(name = f.friendName, photoData = f.friendPhotoData, size = 40.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(f.friendName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("@${f.friendJexoraId}", style = MaterialTheme.typography.labelSmall, color = ext.cyanAccent)
                                }
                            }
                        }
                    }
                    if (blockedUsers.isNotEmpty()) {
                        item {
                            Text(
                                text = "Blocked Users",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
                            )
                        }
                        items(blockedUsers, key = { it.id }) { blocked ->
                            JexoraGlassCard(
                                modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
                                contentPadding = PaddingValues(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(blocked.blockedName, style = MaterialTheme.typography.bodyMedium)
                                    TextButton(onClick = { communityViewModel.unblockUser(blocked.blockedUid) }) {
                                        Text("Unblock")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            4 -> {
                // Settings: Privacy, Language, Theme, About & Licenses, Sign Out, Account Deletion
                item {
                    JexoraGlassCard(modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = ext.cyanAccent)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.privacySettings, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(10.dp))

                        SettingToggleRow(
                            label = strings.allowFriendRequestsLabel,
                            checked = currentUser.allowFriendRequests,
                            onCheckedChange = {
                                sessionViewModel.updatePrivacy(it, currentUser.showInSearch, currentUser.readReceipts)
                            },
                        )
                        SettingToggleRow(
                            label = strings.showInSearchLabel,
                            checked = currentUser.showInSearch,
                            onCheckedChange = {
                                sessionViewModel.updatePrivacy(currentUser.allowFriendRequests, it, currentUser.readReceipts)
                            },
                        )
                        SettingToggleRow(
                            label = strings.sendReadReceiptsLabel,
                            checked = currentUser.readReceipts,
                            onCheckedChange = {
                                sessionViewModel.updatePrivacy(currentUser.allowFriendRequests, currentUser.showInSearch, it)
                            },
                        )

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(14.dp))

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = ext.cyanAccent)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.notifSectionTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        SettingToggleRow(
                            label = strings.enableNotificationsLabel,
                            checked = currentUser.notificationsEnabled,
                            onCheckedChange = { enabled ->
                                sessionViewModel.updateNotificationPrefs(enabled, currentUser.hideMessagePreview)
                            },
                        )
                        SettingToggleRow(
                            label = strings.hideMessagePreviewLabel,
                            checked = currentUser.hideMessagePreview,
                            onCheckedChange = { hide ->
                                sessionViewModel.updateNotificationPrefs(currentUser.notificationsEnabled, hide)
                            },
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${strings.registeredFcmDevicesLabel}: ${fcmTokens.size}" +
                                if (!fcmStatus.isNullOrBlank()) " • $fcmStatus" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                                Button(
                                    onClick = { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                    modifier = Modifier.weight(1f).testTag("request_notification_permission_button"),
                                ) {
                                    Text(strings.allowNotificationsButton)
                                }
                            }
                            OutlinedButton(
                                onClick = { storageViewModel.registerCurrentFcmToken() },
                                modifier = Modifier.weight(1f).testTag("refresh_fcm_token_button"),
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.refreshFcmTokenButton)
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(14.dp))

                        Text(strings.languageSettings, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = currentLanguage == lang,
                                    onClick = { onSelectLanguage(lang) },
                                    label = { Text(lang.nativeName) },
                                    modifier = Modifier.testTag("settings_lang_${lang.code}"),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Text(strings.themeSettings, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                ThemePreference.DARK to strings.darkMode,
                                ThemePreference.LIGHT to strings.lightMode,
                                ThemePreference.SYSTEM to strings.systemMode,
                            ).forEach { (pref, label) ->
                                FilterChip(
                                    selected = themePreference == pref,
                                    onClick = { onSelectTheme(pref) },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("settings_theme_${pref.name}"),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(14.dp))

                        OutlinedButton(
                            onClick = onOpenAbout,
                            modifier = Modifier.fillMaxWidth().testTag("profile_about_button"),
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.aboutTitle)
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier.fillMaxWidth().testTag("profile_sign_out_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.signOut)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = { showDeleteConfirm = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("profile_delete_account_button"),
                        ) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.deleteAccount)
                        }
                    }
                }
            }

            else -> {
                // Admin Moderation Panel (verified Google Sign-In only)
                item {
                    JexoraGlassCard(modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = ext.verifiedGreen)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.adminPanelTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Verified Administrator: ${currentUser.email} (Google Sign-In, no password required). Open reports: ${reports.size}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                item {
                    JexoraGlassCard(modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Campaign, contentDescription = null, tint = ext.cyanAccent)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.publishAnnouncementTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = strings.publishAnnouncementDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = announcementTitle,
                            onValueChange = { announcementTitle = it.take(120) },
                            label = { Text(strings.announcementTitleLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("admin_announcement_title"),
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = announcementBody,
                            onValueChange = { announcementBody = it.take(1500) },
                            label = { Text(strings.announcementBodyLabel) },
                            minLines = 2,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth().testTag("admin_announcement_body"),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                storageViewModel.publishAdminAnnouncement(
                                    title = announcementTitle,
                                    body = announcementBody,
                                    onDone = {
                                        announcementTitle = ""
                                        announcementBody = ""
                                    },
                                )
                            },
                            enabled = announcementTitle.isNotBlank() && announcementBody.isNotBlank(),
                            modifier = Modifier.fillMaxWidth().testTag("publish_announcement_button"),
                        ) {
                            Text(strings.publishAnnouncementButton)
                        }
                        if (announcements.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider()
                            Spacer(modifier = Modifier.height(8.dp))
                            announcements.take(5).forEach { ann ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ann.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text(ann.body, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton(onClick = { storageViewModel.deleteAdminAnnouncement(ann.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete Announcement", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
                if (reports.isEmpty()) {
                    item {
                        JexoraEmptyState(
                            icon = Icons.Rounded.VerifiedUser,
                            title = "All Clear",
                            subtitle = "No pending safety reports to review.",
                        )
                    }
                } else {
                    items(reports, key = { it.id }) { report ->
                        JexoraGlassCard(
                            modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
                            contentPadding = PaddingValues(12.dp),
                        ) {
                            Text(
                                text = "${report.targetType} • Target: ${report.targetId}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(report.reason, style = MaterialTheme.typography.bodyMedium)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (report.targetType == "POST") {
                                    OutlinedButton(onClick = { communityViewModel.adminDeletePost(report.targetId) }) {
                                        Text("Delete Post", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                                Button(onClick = { communityViewModel.resolveReport(report.id) }) {
                                    Text("Resolve Report")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditProfile) {
        EditProfileDialog(
            currentUser = currentUser,
            currentLanguage = currentLanguage,
            sessionViewModel = sessionViewModel,
            onDismiss = { showEditProfile = false },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(strings.deleteAccount) },
            text = { Text(strings.deleteAccountConfirm) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        sessionViewModel.deleteAccount { onSignOut() }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(strings.confirmLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text(strings.cancelLabel) }
            },
        )
    }

    pendingRestoreBackup?.let { backup ->
        AlertDialog(
            onDismissRequest = { storageViewModel.dismissPendingRestore() },
            title = { Text(strings.confirmRestoreTitle, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(backup.sourceLabel, style = MaterialTheme.typography.bodySmall)
                    Text("• AI Chat Threads: ${backup.threads.size} (${backup.totalMessages})")
                    Text("• Vision Scans: ${backup.visionScans.size}")
                    Text("• Voice Logs: ${backup.voiceLogs.size}")
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        strings.confirmRestoreNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { storageViewModel.confirmRestoreFromPendingBackup() },
                    modifier = Modifier.testTag("confirm_restore_button"),
                ) {
                    Text(strings.restoreNowButton)
                }
            },
            dismissButton = {
                TextButton(onClick = { storageViewModel.dismissPendingRestore() }) {
                    Text(strings.cancelLabel)
                }
            },
        )
    }
}

@Composable
private fun SettingToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun EditProfileDialog(
    currentUser: PrivateUser,
    currentLanguage: AppLanguage,
    sessionViewModel: SessionViewModel,
    onDismiss: () -> Unit,
) {
    val strings = jexoraStrings
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var fullName by remember { mutableStateOf(currentUser.fullName) }
    var jexoraId by remember { mutableStateOf(currentUser.jexoraId) }
    var bio by remember { mutableStateOf(currentUser.bio) }
    var photoData by remember { mutableStateOf(currentUser.photoData) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val encoded = sessionViewModel.encodeAvatarFromUri(context, uri)
                if (encoded != null) photoData = encoded
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Profile", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    JexoraAvatar(name = fullName, photoData = photoData, size = 56.dp)
                    OutlinedButton(onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Text(strings.uploadPhoto)
                    }
                }
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text(strings.fullNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = jexoraId,
                    onValueChange = { jexoraId = it.filter { ch -> ch.isLetterOrDigit() || ch == '_' }.take(20) },
                    label = { Text(strings.jexoraIdLabel) },
                    prefix = { Text("@") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it.take(300) },
                    label = { Text(strings.bioLabel) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                sessionViewModel.saveProfile(
                    fullName = fullName,
                    jexoraId = jexoraId,
                    bio = bio,
                    photoData = photoData,
                    language = currentLanguage,
                    allowFriendRequests = currentUser.allowFriendRequests,
                    showInSearch = currentUser.showInSearch,
                    readReceipts = currentUser.readReceipts,
                    onComplete = onDismiss,
                )
            }) {
                Text(strings.confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancelLabel) }
        },
    )
}
