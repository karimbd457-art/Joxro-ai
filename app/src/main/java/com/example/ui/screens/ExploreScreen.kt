package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.RemoveRedEye
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.config.AppConfig
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.jexoraStrings
import com.example.ui.components.JexoraGlassCard
import com.example.ui.components.JexoraGradientButton
import com.example.ui.components.JexoraLanguageThemeActions
import com.example.ui.theme.LocalJexoraColors
import com.example.ui.theme.ThemePreference

private data class ExploreModuleItem(
    val id: String,
    val title: String,
    val summary: String,
    val details: List<String>,
    val icon: ImageVector,
    val tag: String,
)

@Composable
fun ExploreScreen(
    themePreference: ThemePreference,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleTheme: () -> Unit,
    onBack: () -> Unit,
    onOpenAbout: () -> Unit,
    onSignInClick: () -> Unit,
) {
    val strings = jexoraStrings
    val currentLang = LocalAppLanguage.current
    val ext = LocalJexoraColors.current

    BackHandler { onBack() }

    val modules = remember(strings) {
        listOf(
            ExploreModuleItem(
                id = "ai",
                title = strings.navAssistant,
                summary = "Multi-turn streaming AI chat with images, documents, and voice input.",
                details = listOf(
                    "Powered by Firebase AI Logic with automatic model failover.",
                    "Attach photos (Photo Picker) or PDFs/documents (SAF).",
                    "Copy, share, and revisit full conversation history in EN, বাংলা & العربية.",
                ),
                icon = Icons.Rounded.AutoAwesome,
                tag = "Multimodal AI",
            ),
            ExploreModuleItem(
                id = "vision",
                title = strings.navVision,
                summary = "CameraX live scanning and gallery image inspection.",
                details = listOf(
                    "Modes for Scene, Document OCR, Code & Math, Objects, and Nature.",
                    "Zero broad storage permissions required.",
                    "Saves analyzed scans securely to your personal workspace.",
                ),
                icon = Icons.Rounded.RemoveRedEye,
                tag = "CameraX",
            ),
            ExploreModuleItem(
                id = "medical",
                title = strings.navMedical,
                summary = "Safety-first prescription OCR with editable results & confidence indicators.",
                details = listOf(
                    "Highlights High, Medium, and Low recognition confidence.",
                    "Automatically warns about unclear handwriting — never invents medicines or doses.",
                    "Save records privately, share, or back up to authorized Google Drive.",
                ),
                icon = Icons.Rounded.MedicalServices,
                tag = "Safety First",
            ),
            ExploreModuleItem(
                id = "voice",
                title = strings.navVoice,
                summary = "Interactive speech-to-text & text-to-speech voice studio.",
                details = listOf(
                    "Supports English, বাংলা, and العربية locales.",
                    "Includes auto-speak toggle, speech rate control, and text fallback.",
                    "Saves voice conversation logs privately.",
                ),
                icon = Icons.Rounded.GraphicEq,
                tag = "STT & TTS",
            ),
            ExploreModuleItem(
                id = "community",
                title = strings.navCommunity,
                summary = "Problem-solving social feed with accepted solutions.",
                details = listOf(
                    "Post questions with categories, images, and document attachments.",
                    "Like, comment, write nested replies, and mark accepted solutions.",
                    "Bookmark posts, search users, receive notifications, report & block.",
                ),
                icon = Icons.Rounded.Forum,
                tag = "Social",
            ),
            ExploreModuleItem(
                id = "messenger",
                title = strings.navMessenger,
                summary = "Private 1:1 & group text, image, and document messaging.",
                details = listOf(
                    "Search people by name or unique JEXORA ID.",
                    "Friend requests, read receipts, group creation, and member management.",
                    "Strictly no audio calls, video calls, or group calls.",
                ),
                icon = Icons.AutoMirrored.Rounded.Chat,
                tag = "Text & Media",
            ),
            ExploreModuleItem(
                id = "drive",
                title = strings.googleDriveSection,
                summary = "Multi-account Google Drive (drive.file) & permanent Local Vault.",
                details = listOf(
                    "Least-privilege OAuth scope (only files created or selected by JEXORA AI).",
                    "Confirmed-only backup status after real HTTP upload completion.",
                    "Local Vault retains files until you explicitly delete them (never auto-deleted after 5 days).",
                ),
                icon = Icons.Rounded.CloudDone,
                tag = "Storage",
            ),
        )
    }

    var expandedId by remember { mutableStateOf<String?>(modules.first().id) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        ext.heroGradientMid.copy(alpha = 0.22f),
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
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("explore_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.backLabel)
                    }
                    Text(
                        text = strings.exploreTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                JexoraLanguageThemeActions(
                    themePreference = themePreference,
                    onSelectLanguage = onSelectLanguage,
                    onToggleTheme = onToggleTheme,
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().widthIn(max = 680.dp),
                contentPadding = PaddingValues(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .border(
                                1.dp,
                                Brush.linearGradient(listOf(ext.cyanAccent.copy(alpha = 0.5f), ext.purpleAccent.copy(alpha = 0.5f))),
                                RoundedCornerShape(22.dp),
                            ),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_jexora_hero_banner_1796479825729),
                            contentDescription = strings.exploreTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xD9070B19))))
                        )
                        Column(
                            modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
                        ) {
                            Text(
                                text = strings.appName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                            Text(
                                text = strings.exploreSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f),
                            )
                        }
                    }
                }

                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = lang == currentLang,
                                onClick = { onSelectLanguage(lang) },
                                label = { Text(lang.nativeName) },
                            )
                        }
                    }
                }

                items(modules, key = { it.id }) { item ->
                    val expanded = expandedId == item.id
                    JexoraGlassCard(
                        onClick = { expandedId = if (expanded) null else item.id },
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("explore_module_${item.id}"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(ext.electricBlue.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(item.icon, contentDescription = item.title, tint = ext.cyanAccent)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Surface(
                                        color = ext.purpleAccent.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(8.dp),
                                    ) {
                                        Text(
                                            text = item.tag,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.purpleAccent,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = item.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                            )
                        }
                        AnimatedVisibility(visible = expanded) {
                            Column(modifier = Modifier.padding(top = 10.dp)) {
                                item.details.forEach { bullet ->
                                    Text(
                                        text = "• $bullet",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(vertical = 2.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    JexoraGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = ext.verifiedGreen)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${strings.ideaByLabel}: ${AppConfig.IDEA_CONTRIBUTOR}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = strings.signInToUnlock,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onOpenAbout,
                            modifier = Modifier.fillMaxWidth().testTag("explore_about_button"),
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(strings.aboutTitle)
                        }
                    }
                }
            }

            JexoraGradientButton(
                text = strings.signInWithGoogle,
                icon = Icons.Rounded.PersonAdd,
                testTag = "explore_sign_in_button",
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .padding(vertical = 12.dp),
                onClick = onSignInClick,
            )
        }
    }
}
