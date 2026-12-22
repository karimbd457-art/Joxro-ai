package com.example.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object JexoraNotificationHelper {
    const val EXTRA_TARGET_SECTION = "jexora_target_section"
    const val EXTRA_TARGET_ID = "jexora_target_id"

    const val CHANNEL_MESSAGES = "jexora_messages"
    const val CHANNEL_COMMUNITY = "jexora_community"
    const val CHANNEL_STORAGE = "jexora_storage"
    const val CHANNEL_ANNOUNCEMENTS = "jexora_announcements"
    const val CHANNEL_GENERAL = "jexora_general"

    const val SECTION_MESSENGER = "messenger"
    const val SECTION_COMMUNITY = "community"
    const val SECTION_PROFILE = "my_profile"
    const val SECTION_ASSISTANT = "ai_assistant"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channels = listOf(
                NotificationChannel(
                    CHANNEL_MESSAGES,
                    "Direct & Group Messages",
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "Alerts for private messages and group chats"
                },
                NotificationChannel(
                    CHANNEL_COMMUNITY,
                    "Community & Friend Requests",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = "Alerts for posts, comments, replies, and friend requests"
                },
                NotificationChannel(
                    CHANNEL_STORAGE,
                    "Backup, Drive & Retention Alerts",
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "Alerts for Google Drive backups, disconnections, and retention warnings"
                },
                NotificationChannel(
                    CHANNEL_ANNOUNCEMENTS,
                    "Admin Announcements",
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = "Important announcements from JEXORA AI administrators"
                },
                NotificationChannel(
                    CHANNEL_GENERAL,
                    "General Notifications",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = "General JEXORA AI updates"
                },
            )
            manager.createNotificationChannels(channels)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun channelForType(type: String): String = when (type.uppercase()) {
        "DIRECT_MESSAGE", "GROUP_MESSAGE" -> CHANNEL_MESSAGES
        "COMMUNITY_POST", "COMMUNITY_COMMENT", "COMMUNITY_REPLY", "FRIEND_REQUEST", "ACCEPTED_SOLUTION" -> CHANNEL_COMMUNITY
        "BACKUP_SUCCESS", "BACKUP_FAILED", "DRIVE_DISCONNECTED", "RETENTION_WARNING" -> CHANNEL_STORAGE
        "ADMIN_ANNOUNCEMENT" -> CHANNEL_ANNOUNCEMENTS
        else -> CHANNEL_GENERAL
    }

    fun sectionForType(type: String): String = when (type.uppercase()) {
        "DIRECT_MESSAGE", "GROUP_MESSAGE", "FRIEND_REQUEST" -> SECTION_MESSENGER
        "COMMUNITY_POST", "COMMUNITY_COMMENT", "COMMUNITY_REPLY", "ACCEPTED_SOLUTION" -> SECTION_COMMUNITY
        "BACKUP_SUCCESS", "BACKUP_FAILED", "DRIVE_DISCONNECTED", "RETENTION_WARNING" -> SECTION_PROFILE
        "ADMIN_ANNOUNCEMENT" -> SECTION_COMMUNITY
        else -> SECTION_ASSISTANT
    }

    fun showNotification(
        context: Context,
        notificationId: Int,
        type: String,
        title: String,
        body: String,
        targetId: String = "",
        hidePrivatePreview: Boolean = true,
    ) {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) return

        val channelId = channelForType(type)
        val targetSection = sectionForType(type)
        val safeBody = if (
            hidePrivatePreview &&
            (type.equals("DIRECT_MESSAGE", ignoreCase = true) || type.equals("GROUP_MESSAGE", ignoreCase = true))
        ) {
            "Open JEXORA AI Messenger to view this message securely."
        } else {
            body.ifBlank { "Open JEXORA AI for details." }
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_TARGET_SECTION, targetSection)
            if (targetId.isNotBlank()) putExtra(EXTRA_TARGET_ID, targetId)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_jexora_foreground_1796479825818)
            .setContentTitle(title.ifBlank { "JEXORA AI" })
            .setContentText(safeBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(safeBody))
            .setPriority(
                if (channelId == CHANNEL_MESSAGES || channelId == CHANNEL_STORAGE || channelId == CHANNEL_ANNOUNCEMENTS) {
                    NotificationCompat.PRIORITY_HIGH
                } else {
                    NotificationCompat.PRIORITY_DEFAULT
                }
            )
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }
}
