package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.RemoveRedEye
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.core.firebase.onGoogleSignInClicked
import com.example.core.localization.AppLanguage
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.jexoraStrings
import com.example.ui.components.JexoraAvatar
import com.example.ui.components.JexoraGlassCard
import com.example.ui.components.JexoraGradientButton
import com.example.ui.components.JexoraLanguageThemeActions
import com.example.ui.theme.LocalJexoraColors
import com.example.ui.theme.ThemePreference
import com.example.ui.viewmodel.SessionViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WelcomeAuthScreen(
    themePreference: ThemePreference,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleTheme: () -> Unit,
    onAuthSuccess: () -> Unit,
    onExploreClick: () -> Unit = {},
    onOpenAbout: () -> Unit = {},
) {
    val strings = jexoraStrings
    val currentLang = LocalAppLanguage.current
    val ext = LocalJexoraColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        ext.heroGradientMid.copy(alpha = 0.28f),
                        MaterialTheme.colorScheme.background,
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().widthIn(max = 580.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_jexora_foreground_1796479825818),
                        contentDescription = strings.appName,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .border(1.dp, ext.cyanAccent.copy(alpha = 0.7f), CircleShape),
                        contentScale = ContentScale.Crop,
                    )
                    Text(
                        text = strings.appName,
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

            Spacer(modifier = Modifier.height(16.dp))

            // Hero Artwork Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 580.dp)
                    .height(190.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .border(
                        1.dp,
                        Brush.linearGradient(listOf(ext.cyanAccent.copy(alpha = 0.6f), ext.purpleAccent.copy(alpha = 0.5f))),
                        RoundedCornerShape(26.dp),
                    ),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_jexora_hero_banner_1796479825729),
                    contentDescription = strings.welcomeHeadline,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xCC060A17))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp),
                ) {
                    Text(
                        text = strings.welcomeHeadline,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strings.tagline,
                        style = MaterialTheme.typography.labelMedium,
                        color = ext.cyanAccent,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Language quick pills
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.widthIn(max = 580.dp),
            ) {
                AppLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = lang == currentLang,
                        onClick = { onSelectLanguage(lang) },
                        label = { Text(lang.nativeName) },
                        modifier = Modifier.testTag("welcome_lang_${lang.code}"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            JexoraGlassCard(
                modifier = Modifier.fillMaxWidth().widthIn(max = 580.dp),
            ) {
                Text(
                    text = strings.welcomeSubheadline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(16.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CapabilityChip(Icons.Rounded.AutoAwesome, strings.navAssistant)
                    CapabilityChip(Icons.Rounded.RemoveRedEye, strings.navVision)
                    CapabilityChip(Icons.Rounded.MedicalServices, strings.navMedical)
                    CapabilityChip(Icons.Rounded.GraphicEq, strings.navVoice)
                    CapabilityChip(Icons.Rounded.Forum, strings.navCommunity)
                    CapabilityChip(Icons.Rounded.Shield, strings.navMessenger)
                }

                Spacer(modifier = Modifier.height(22.dp))

                if (authError != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = authError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }

                JexoraGradientButton(
                    text = if (isLoading) strings.signingIn else strings.signInWithGoogle,
                    icon = Icons.Rounded.PersonAdd,
                    isLoading = isLoading,
                    testTag = "google_sign_in_button",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        authError = null
                        isLoading = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isLoading = false
                                onAuthSuccess()
                            },
                            onAuthError = { msg ->
                                isLoading = false
                                authError = msg
                            },
                            scope = scope,
                            onAuthCancelled = {
                                isLoading = false
                            },
                        )
                    },
                )

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onExploreClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("welcome_explore_button"),
                    ) {
                        Icon(Icons.Rounded.Explore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.exploreButton)
                    }
                    TextButton(
                        onClick = onOpenAbout,
                        modifier = Modifier.testTag("welcome_about_button"),
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(strings.aboutTitle, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun CapabilityChip(icon: ImageVector, label: String) {
    val ext = LocalJexoraColors.current
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = ext.cyanAccent, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun ProfileSetupScreen(
    sessionViewModel: SessionViewModel,
    initialName: String,
    initialEmail: String,
    isSaving: Boolean,
    errorMessage: String?,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSignOut: () -> Unit,
) {
    val strings = jexoraStrings
    val currentLang = LocalAppLanguage.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var fullName by rememberSaveable { mutableStateOf(initialName.ifBlank { "" }) }
    var jexoraId by rememberSaveable { mutableStateOf(sessionViewModel.suggestedJexoraId()) }
    var bio by rememberSaveable { mutableStateOf("") }
    var photoData by rememberSaveable { mutableStateOf("") }
    var selectedLang by rememberSaveable { mutableStateOf(currentLang) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val encoded = sessionViewModel.encodeAvatarFromUri(context, uri)
                if (encoded != null) photoData = encoded
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        JexoraGlassCard(modifier = Modifier.fillMaxWidth().widthIn(max = 580.dp)) {
            Text(
                text = strings.completeProfileTitle,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = strings.completeProfileSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(20.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                    .testTag("setup_avatar_picker"),
            ) {
                JexoraAvatar(
                    name = fullName.ifBlank { "JEXORA" },
                    photoData = photoData,
                    size = 72.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("setup_upload_photo_button"),
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.uploadPhoto)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = initialEmail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text(strings.fullNameLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("setup_full_name_input"),
            )

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = jexoraId,
                onValueChange = { jexoraId = it.filter { ch -> ch.isLetterOrDigit() || ch == '_' }.take(20) },
                label = { Text(strings.jexoraIdLabel) },
                supportingText = { Text(strings.jexoraIdHint) },
                prefix = { Text("@") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("setup_jexora_id_input"),
            )

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it.take(300) },
                label = { Text(strings.bioLabel) },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("setup_bio_input"),
            )

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = strings.languageSettings,
                style = MaterialTheme.typography.titleSmall,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = selectedLang == lang,
                        onClick = {
                            selectedLang = lang
                            onSelectLanguage(lang)
                        },
                        label = { Text(lang.nativeName) },
                    )
                }
            }

            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = errorMessage,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Start,
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
            JexoraGradientButton(
                text = strings.saveAndContinue,
                icon = Icons.Rounded.CheckCircle,
                isLoading = isSaving,
                testTag = "setup_save_button",
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    sessionViewModel.saveProfile(
                        fullName = fullName,
                        jexoraId = jexoraId,
                        bio = bio,
                        photoData = photoData,
                        language = selectedLang,
                    )
                },
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().testTag("setup_sign_out_button"),
            ) {
                Text(strings.signOut)
            }
        }
    }
}
