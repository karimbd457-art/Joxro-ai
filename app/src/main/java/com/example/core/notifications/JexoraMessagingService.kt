package com.example.core.notifications

import android.util.Log
import com.example.R
import com.example.core.preferences.UserPreferencesRepository
import com.example.data.repository.FcmTokenRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private const val TAG = "JexoraMessagingSvc"

class JexoraMessagingService : FirebaseMessagingService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "FCM token refreshed")
        val uid = Firebase.auth.currentUser?.uid ?: return
        serviceScope.launch {
            runCatching {
                val dbId = getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                FcmTokenRepository(db, Firebase.auth).registerToken(uid, token)
            }.onFailure { err ->
                Log.w(TAG, "Failed to persist refreshed FCM token", err)
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val data = remoteMessage.data
        val type = data["type"] ?: "GENERAL"
        val title = data["title"] ?: remoteMessage.notification?.title ?: getString(R.string.app_name)
        val rawBody = data["body"] ?: remoteMessage.notification?.body.orEmpty()
        val targetId = data["refId"].orEmpty()

        serviceScope.launch {
            val prefs = UserPreferencesRepository(applicationContext)
            val enabled = runCatching { prefs.notificationsEnabledFlow.first() }.getOrDefault(true)
            if (!enabled) return@launch
            val hidePreview = runCatching { prefs.hideMessagePreviewFlow.first() }.getOrDefault(true)

            JexoraNotificationHelper.showNotification(
                context = applicationContext,
                notificationId = (System.currentTimeMillis() and 0x7FFFFFFF).toInt(),
                type = type,
                title = title,
                body = rawBody,
                targetId = targetId,
                hidePrivatePreview = hidePreview,
            )
        }
    }
}
