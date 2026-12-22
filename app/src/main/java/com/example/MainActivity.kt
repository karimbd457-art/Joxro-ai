package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.example.core.firebase.configureAppCheck
import com.example.core.notifications.JexoraNotificationHelper
import com.example.ui.JexoraApp

class MainActivity : ComponentActivity() {
    private val pendingTargetSection = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        configureAppCheck(this, intent)
        super.onCreate(savedInstanceState)
        JexoraNotificationHelper.ensureChannels(this)
        handleNotificationIntent(intent)
        enableEdgeToEdge()
        setContent {
            JexoraApp(
                pendingTargetSection = pendingTargetSection.value,
                onTargetSectionConsumed = { pendingTargetSection.value = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        val target = intent?.getStringExtra(JexoraNotificationHelper.EXTRA_TARGET_SECTION)
        if (!target.isNullOrBlank()) {
            pendingTargetSection.value = target
            intent.removeExtra(JexoraNotificationHelper.EXTRA_TARGET_SECTION)
        }
    }
}
