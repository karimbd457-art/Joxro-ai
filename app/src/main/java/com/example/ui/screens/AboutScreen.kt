package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.core.config.AppConfig
import com.example.core.localization.jexoraStrings
import com.example.ui.components.JexoraGlassCard
import com.example.ui.theme.LocalJexoraColors

private data class OpenSourceLicense(
    val library: String,
    val license: String,
    val purpose: String,
)

@Composable
fun AboutScreen(
    onBack: () -> Unit,
) {
    val strings = jexoraStrings
    val ext = LocalJexoraColors.current
    val context = LocalContext.current

    BackHandler { onBack() }

    val licenses = remember {
        listOf(
            OpenSourceLicense("Jetpack Compose & Material 3", "Apache License 2.0", "Modern declarative Android UI & theming"),
            OpenSourceLicense("Firebase BoM (Auth, Firestore, Messaging, AI Logic, App Check)", "Apache License 2.0", "Google Sign-In, cloud DB, FCM notifications, Gemini AI & integrity"),
            OpenSourceLicense("AndroidX CameraX", "Apache License 2.0", "Live camera scanning for Vision AI & Medical Reader"),
            OpenSourceLicense("AndroidX Credentials & Google Identity", "Apache License 2.0", "Secure Google Sign-In & Drive OAuth"),
            OpenSourceLicense("Google Play Services Auth", "Google APIs Terms", "Least-privilege Google Drive OAuth (drive.file)"),
            OpenSourceLicense("OkHttp", "Apache License 2.0", "Google Drive v3 REST upload/download client"),
            OpenSourceLicense("Coil Compose", "Apache License 2.0", "Efficient image rendering"),
            OpenSourceLicense("AndroidX DataStore Preferences", "Apache License 2.0", "Local language & theme preferences"),
            OpenSourceLicense("Kotlin Coroutines", "Apache License 2.0", "Structured asynchronous execution"),
            OpenSourceLicense("Space Grotesk, Plus Jakarta Sans & JetBrains Mono", "SIL Open Font License 1.1", "Bundled display, body & monospace typography"),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        ext.heroGradientMid.copy(alpha = 0.2f),
                        MaterialTheme.colorScheme.background,
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 680.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("about_back_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.backLabel)
                }
                Text(
                    text = strings.aboutTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().widthIn(max = 680.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // App Identity & Version Card
                item {
                    JexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ic_jexora_foreground_1796479825818),
                                contentDescription = strings.appName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, ext.cyanAccent.copy(alpha = 0.7f), CircleShape),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = strings.appName,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = strings.tagline,
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.cyanAccent,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(
                                    text = "${strings.versionLabel} ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Package: ${BuildConfig.APPLICATION_ID}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "Compatibility: Android 11.0 (API 30) and above • Target API 36",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // App Creator Card (Separate section)
                item {
                    JexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = ext.purpleAccent)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = strings.appCreatorTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = AppConfig.CREATOR_NAME,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(8.dp))

                        ContactActionRow(
                            icon = Icons.Rounded.Phone,
                            label = strings.primaryPhoneLabel,
                            value = AppConfig.CREATOR_PRIMARY_PHONE,
                            hint = strings.tapToCallHint,
                            testTag = "creator_primary_phone",
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_DIAL, Uri.parse("tel:${AppConfig.CREATOR_PRIMARY_PHONE}"))
                                    )
                                }.onFailure {
                                    Toast.makeText(context, AppConfig.CREATOR_PRIMARY_PHONE, Toast.LENGTH_SHORT).show()
                                }
                            },
                        )
                        ContactActionRow(
                            icon = Icons.Rounded.Phone,
                            label = strings.secondaryPhoneLabel,
                            value = AppConfig.CREATOR_SECONDARY_PHONE,
                            hint = strings.tapToCallHint,
                            testTag = "creator_secondary_phone",
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_DIAL, Uri.parse("tel:${AppConfig.CREATOR_SECONDARY_PHONE}"))
                                    )
                                }.onFailure {
                                    Toast.makeText(context, AppConfig.CREATOR_SECONDARY_PHONE, Toast.LENGTH_SHORT).show()
                                }
                            },
                        )
                        ContactActionRow(
                            icon = Icons.Rounded.Email,
                            label = strings.adminEmailLabel,
                            value = AppConfig.CREATOR_CONTACT_EMAIL,
                            hint = strings.tapToEmailHint,
                            testTag = "creator_admin_email",
                            onClick = {
                                runCatching {
                                    val intent = Intent(Intent.ACTION_SENDTO).apply {
                                        data = Uri.parse("mailto:${AppConfig.CREATOR_CONTACT_EMAIL}")
                                        putExtra(Intent.EXTRA_SUBJECT, "${strings.appName} Support")
                                    }
                                    context.startActivity(intent)
                                }.onFailure {
                                    Toast.makeText(context, AppConfig.CREATOR_CONTACT_EMAIL, Toast.LENGTH_SHORT).show()
                                }
                            },
                        )
                    }
                }

                // Idea Contributor Card (Separate section)
                item {
                    JexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = ext.cyanAccent)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = strings.ideaContributorTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = AppConfig.IDEA_CONTRIBUTOR,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(8.dp))

                        ContactActionRow(
                            icon = Icons.Rounded.Phone,
                            label = strings.phoneLabel,
                            value = AppConfig.IDEA_CONTRIBUTOR_PHONE,
                            hint = strings.tapToCallHint,
                            testTag = "idea_contributor_phone",
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_DIAL, Uri.parse("tel:${AppConfig.IDEA_CONTRIBUTOR_PHONE}"))
                                    )
                                }.onFailure {
                                    Toast.makeText(context, AppConfig.IDEA_CONTRIBUTOR_PHONE, Toast.LENGTH_SHORT).show()
                                }
                            },
                        )
                    }
                }

                // Safety & Privacy Commitments
                item {
                    JexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = ext.verifiedGreen)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.safetyCommitmentsTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        val commitments = listOf(
                            "Admin access (${AppConfig.ADMIN_EMAIL}) is strictly verified via Google Sign-In — no hardcoded passwords.",
                            "Medical Reader flags unclear handwriting and never invents medicine names or dosages.",
                            "Messenger supports text, images, and documents only — no audio or video calls.",
                            "Google Drive uses the least-privilege drive.file permission and marks files backed up only after confirmed upload.",
                            "Local Vault files are retained until you explicitly delete them; temporary AI retention requires verified Drive backup before cleanup.",
                            "FCM device tokens are stored per UID with no server credentials or API keys inside the APK.",
                            "AI features run via Firebase AI Logic with App Check — no API keys stored in the APK.",
                        )
                        commitments.forEach { item ->
                            Text(
                                text = "• $item",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(vertical = 2.dp),
                            )
                        }
                    }
                }

                // Open Source Licenses
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 4.dp),
                    ) {
                        Icon(Icons.Rounded.Code, contentDescription = null, tint = ext.cyanAccent)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.licensesTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                items(licenses, key = { it.library }) { lic ->
                    JexoraGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(lic.library, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(lic.purpose, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = ext.cyanAccent.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text(
                                    text = lic.license,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.cyanAccent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContactActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    hint: String,
    testTag: String,
    onClick: () -> Unit,
) {
    val ext = LocalJexoraColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp)
            .testTag(testTag),
    ) {
        Icon(icon, contentDescription = label, tint = ext.cyanAccent, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = ext.cyanAccent,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Text(
            text = hint,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
