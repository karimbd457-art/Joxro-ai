package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RemoveRedEye
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.core.config.AppConfig
import com.example.core.firebase.attemptAutoSignIn
import com.example.core.firebase.authStateFlow
import com.example.core.firebase.onGoogleSignInClicked
import com.example.core.firebase.signOut
import com.example.core.localization.AppLanguage
import com.example.core.localization.JexoraStrings
import com.example.core.localization.LocalAppLanguage
import com.example.core.localization.LocalJexoraStrings
import com.example.core.localization.jexoraStrings
import com.example.core.localization.stringsFor
import com.example.core.notifications.JexoraNotificationHelper
import com.example.core.preferences.UserPreferencesRepository
import com.example.data.ai.JexoraAiService
import com.example.data.drive.GoogleDriveService
import com.example.data.drive.LocalVaultManager
import com.example.data.model.PrivateUser
import com.example.data.repository.AdminAnnouncementRepository
import com.example.data.repository.AiWorkspaceRepository
import com.example.data.repository.CommunityRepository
import com.example.data.repository.FcmTokenRepository
import com.example.data.repository.MessengerRepository
import com.example.data.repository.StorageRepository
import com.example.data.repository.UserRepository
import com.example.ui.components.JexoraAnimatedLoader
import com.example.ui.components.JexoraGlassCard
import com.example.ui.components.JexoraLanguageThemeActions
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.CommunityScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.MedicalReaderScreen
import com.example.ui.screens.MessengerScreen
import com.example.ui.screens.ProfileSetupScreen
import com.example.ui.screens.ProfileStorageScreen
import com.example.ui.screens.VisionAiScreen
import com.example.ui.screens.VoiceAiScreen
import com.example.ui.screens.WelcomeAuthScreen
import com.example.ui.theme.JexoraTheme
import com.example.ui.theme.LocalJexoraColors
import com.example.ui.theme.ThemePreference
import com.example.ui.viewmodel.AiAssistantViewModel
import com.example.ui.viewmodel.CommunityViewModel
import com.example.ui.viewmodel.MedicalReaderViewModel
import com.example.ui.viewmodel.MessengerViewModel
import com.example.ui.viewmodel.ProfileLoadState
import com.example.ui.viewmodel.ProfileStorageViewModel
import com.example.ui.viewmodel.SessionViewModel
import com.example.ui.viewmodel.VisionViewModel
import com.example.ui.viewmodel.VoiceAiViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

enum class JexoraSection(val routeTag: String) {
    AI_ASSISTANT("ai_assistant"),
    VISION_AI("vision_ai"),
    MEDICAL_READER("medical_reader"),
    VOICE_AI("voice_ai"),
    COMMUNITY("community"),
    MESSENGER("messenger"),
    MY_PROFILE("my_profile"),
}

private fun sectionLabel(section: JexoraSection, strings: JexoraStrings): String = when (section) {
    JexoraSection.AI_ASSISTANT -> strings.navAssistant
    JexoraSection.VISION_AI -> strings.navVision
    JexoraSection.MEDICAL_READER -> strings.navMedical
    JexoraSection.VOICE_AI -> strings.navVoice
    JexoraSection.COMMUNITY -> strings.navCommunity
    JexoraSection.MESSENGER -> strings.navMessenger
    JexoraSection.MY_PROFILE -> strings.navProfile
}

private fun sectionIcon(section: JexoraSection): ImageVector = when (section) {
    JexoraSection.AI_ASSISTANT -> Icons.Rounded.AutoAwesome
    JexoraSection.VISION_AI -> Icons.Rounded.RemoveRedEye
    JexoraSection.MEDICAL_READER -> Icons.Rounded.MedicalServices
    JexoraSection.VOICE_AI -> Icons.Rounded.GraphicEq
    JexoraSection.COMMUNITY -> Icons.Rounded.Forum
    JexoraSection.MESSENGER -> Icons.AutoMirrored.Rounded.Chat
    JexoraSection.MY_PROFILE -> Icons.Rounded.Person
}

@Composable
fun JexoraApp(
    pendingTargetSection: String? = null,
    onTargetSectionConsumed: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefsRepository = remember(context) { UserPreferencesRepository(context.applicationContext) }
    val language by prefsRepository.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.ENGLISH)
    val themePreference by prefsRepository.themeFlow.collectAsStateWithLifecycle(initialValue = ThemePreference.DARK)

    val credentialManager = remember(context) { CredentialManager.create(context) }
    val authFlow = remember { Firebase.auth.authStateFlow() }
    val firebaseUser by authFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    var autoSignInAttempted by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!autoSignInAttempted && firebaseUser == null) {
            autoSignInAttempted = true
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope,
            )
        }
    }

    val localizedStrings = remember(language) { stringsFor(language) }

    var preLoginRoute by rememberSaveable { mutableStateOf("WELCOME") }
    var lastPreLoginRoute by rememberSaveable { mutableStateOf("WELCOME") }

    CompositionLocalProvider(
        LocalJexoraStrings provides localizedStrings,
        LocalAppLanguage provides language,
        LocalLayoutDirection provides language.layoutDirection,
    ) {
        JexoraTheme(themePreference = themePreference) {
            val activeUser = firebaseUser
            if (activeUser == null) {
                val selectLang: (AppLanguage) -> Unit = { lang ->
                    scope.launch { prefsRepository.setLanguage(lang) }
                }
                val toggleTheme: () -> Unit = {
                    scope.launch {
                        val next = if (themePreference == ThemePreference.LIGHT) {
                            ThemePreference.DARK
                        } else {
                            ThemePreference.LIGHT
                        }
                        prefsRepository.setTheme(next)
                    }
                }
                when (preLoginRoute) {
                    "EXPLORE" -> ExploreScreen(
                        themePreference = themePreference,
                        onSelectLanguage = selectLang,
                        onToggleTheme = toggleTheme,
                        onBack = { preLoginRoute = "WELCOME" },
                        onOpenAbout = {
                            lastPreLoginRoute = "EXPLORE"
                            preLoginRoute = "ABOUT"
                        },
                        onSignInClick = {
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = { preLoginRoute = "WELCOME" },
                                onAuthError = { msg ->
                                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_LONG).show()
                                },
                                scope = scope,
                            )
                        },
                    )
                    "ABOUT" -> AboutScreen(
                        onBack = { preLoginRoute = lastPreLoginRoute },
                    )
                    else -> WelcomeAuthScreen(
                        themePreference = themePreference,
                        onSelectLanguage = selectLang,
                        onToggleTheme = toggleTheme,
                        onAuthSuccess = {},
                        onExploreClick = { preLoginRoute = "EXPLORE" },
                        onOpenAbout = {
                            lastPreLoginRoute = "WELCOME"
                            preLoginRoute = "ABOUT"
                        },
                    )
                }
            } else {
                key(activeUser.uid) {
                    AuthenticatedJexoraRoot(
                        firebaseUser = activeUser,
                        prefsRepository = prefsRepository,
                        themePreference = themePreference,
                        onSelectTheme = { pref ->
                            scope.launch { prefsRepository.setTheme(pref) }
                        },
                        onSignOut = {
                            preLoginRoute = "WELCOME"
                            signOut(
                                credentialManager = credentialManager,
                                scope = scope,
                            )
                        },
                        pendingTargetSection = pendingTargetSection,
                        onTargetSectionConsumed = onTargetSectionConsumed,
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedJexoraRoot(
    firebaseUser: FirebaseUser,
    prefsRepository: UserPreferencesRepository,
    themePreference: ThemePreference,
    onSelectTheme: (ThemePreference) -> Unit,
    onSignOut: () -> Unit,
    pendingTargetSection: String? = null,
    onTargetSectionConsumed: () -> Unit = {},
) {
    val context = LocalContext.current
    val strings = jexoraStrings
    val scope = rememberCoroutineScope()

    val databaseId = remember(context) { context.getString(R.string.firestore_database_id) }
    val firestore = remember(databaseId) { FirebaseFirestore.getInstance(databaseId) }
    val firebaseAuth = remember { Firebase.auth }

    val userRepository = remember(firestore, firebaseAuth) { UserRepository(firestore, firebaseAuth) }
    val sessionViewModel: SessionViewModel = viewModel(
        key = "session_${firebaseUser.uid}",
        factory = viewModelFactory {
            initializer {
                SessionViewModel(
                    userRepository = userRepository,
                    prefsRepository = prefsRepository,
                    currentUserId = firebaseUser.uid,
                    defaultName = firebaseUser.displayName.orEmpty(),
                    defaultEmail = firebaseUser.email.orEmpty(),
                )
            }
        },
    )

    val profileState by sessionViewModel.profileState.collectAsStateWithLifecycle()
    val isSaving by sessionViewModel.isSaving.collectAsStateWithLifecycle()
    val errorMessage by sessionViewModel.errorMessage.collectAsStateWithLifecycle()

    when (val state = profileState) {
        ProfileLoadState.Loading -> {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    JexoraAnimatedLoader(label = strings.loadingLabel)
                }
            }
        }
        is ProfileLoadState.Error -> {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
            ) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    JexoraGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = state.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { scope.launch { prefsRepository.setLanguage(AppLanguage.ENGLISH) } }) {
                                Text(strings.retryLabel)
                            }
                            OutlinedButton(onClick = onSignOut) {
                                Text(strings.signOut)
                            }
                        }
                    }
                }
            }
        }
        is ProfileLoadState.Ready -> {
            val profile = state.user
            if (profile == null || !profile.profileCompleted) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    ProfileSetupScreen(
                        sessionViewModel = sessionViewModel,
                        initialName = profile?.fullName?.ifBlank { firebaseUser.displayName.orEmpty() }
                            ?: firebaseUser.displayName.orEmpty(),
                        initialEmail = profile?.email?.ifBlank { firebaseUser.email.orEmpty() }
                            ?: firebaseUser.email.orEmpty(),
                        isSaving = isSaving,
                        errorMessage = errorMessage,
                        onSelectLanguage = { lang ->
                            sessionViewModel.updateLanguage(lang)
                        },
                        onSignOut = onSignOut,
                    )
                }
            } else {
                JexoraMainScaffold(
                    uid = firebaseUser.uid,
                    currentUser = profile,
                    firestore = firestore,
                    userRepository = userRepository,
                    sessionViewModel = sessionViewModel,
                    themePreference = themePreference,
                    onSelectLanguage = { lang -> sessionViewModel.updateLanguage(lang) },
                    onSelectTheme = onSelectTheme,
                    onSignOut = onSignOut,
                    pendingTargetSection = pendingTargetSection,
                    onTargetSectionConsumed = onTargetSectionConsumed,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JexoraMainScaffold(
    uid: String,
    currentUser: PrivateUser,
    firestore: FirebaseFirestore,
    userRepository: UserRepository,
    sessionViewModel: SessionViewModel,
    themePreference: ThemePreference,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectTheme: (ThemePreference) -> Unit,
    onSignOut: () -> Unit,
    pendingTargetSection: String? = null,
    onTargetSectionConsumed: () -> Unit = {},
) {
    val context = LocalContext.current
    val strings = jexoraStrings
    val ext = LocalJexoraColors.current
    val firebaseAuth = remember { Firebase.auth }

    val aiService = remember { JexoraAiService() }
    val aiWorkspaceRepo = remember(firestore, firebaseAuth) { AiWorkspaceRepository(firestore, firebaseAuth) }
    val communityRepo = remember(firestore, firebaseAuth) { CommunityRepository(firestore, firebaseAuth) }
    val messengerRepo = remember(firestore, firebaseAuth) { MessengerRepository(firestore, firebaseAuth) }
    val storageRepo = remember(firestore, firebaseAuth) { StorageRepository(firestore, firebaseAuth) }
    val fcmTokenRepo = remember(firestore, firebaseAuth) { FcmTokenRepository(firestore, firebaseAuth) }
    val announcementRepo = remember(firestore, firebaseAuth) { AdminAnnouncementRepository(firestore, firebaseAuth) }
    val driveService = remember { GoogleDriveService() }
    val vaultManager = remember(context) { LocalVaultManager(context.applicationContext) }

    val aiAssistantVm: AiAssistantViewModel = viewModel(
        key = "ai_assistant_$uid",
        factory = viewModelFactory { initializer { AiAssistantViewModel(aiWorkspaceRepo, aiService, uid) } },
    )
    val visionVm: VisionViewModel = viewModel(
        key = "vision_$uid",
        factory = viewModelFactory { initializer { VisionViewModel(aiWorkspaceRepo, aiService, uid) } },
    )
    val medicalVm: MedicalReaderViewModel = viewModel(
        key = "medical_$uid",
        factory = viewModelFactory { initializer { MedicalReaderViewModel(aiWorkspaceRepo, aiService, uid) } },
    )
    val voiceVm: VoiceAiViewModel = viewModel(
        key = "voice_$uid",
        factory = viewModelFactory { initializer { VoiceAiViewModel(aiWorkspaceRepo, aiService, uid) } },
    )
    val isAdmin = remember(firebaseAuth.currentUser) {
        AppConfig.isVerifiedAdmin(firebaseAuth.currentUser)
    }
    val communityVm: CommunityViewModel = viewModel(
        key = "community_${uid}_$isAdmin",
        factory = viewModelFactory { initializer { CommunityViewModel(communityRepo, userRepository, uid, isAdmin = isAdmin) } },
    )
    val messengerVm: MessengerViewModel = viewModel(
        key = "messenger_$uid",
        factory = viewModelFactory { initializer { MessengerViewModel(messengerRepo, communityRepo, uid) } },
    )
    val storageVm: ProfileStorageViewModel = viewModel(
        key = "storage_${uid}_$isAdmin",
        factory = viewModelFactory {
            initializer {
                ProfileStorageViewModel(
                    storageRepository = storageRepo,
                    driveService = driveService,
                    vaultManager = vaultManager,
                    aiWorkspaceRepository = aiWorkspaceRepo,
                    fcmTokenRepository = fcmTokenRepo,
                    adminAnnouncementRepository = announcementRepo,
                    currentUserId = uid,
                    isAdmin = isAdmin,
                )
            }
        },
    )

    var currentSection by rememberSaveable { mutableStateOf(JexoraSection.AI_ASSISTANT) }
    var showAboutScreen by rememberSaveable { mutableStateOf(false) }

    // Deep-link routing when user taps a notification
    LaunchedEffect(pendingTargetSection) {
        if (!pendingTargetSection.isNullOrBlank()) {
            val matched = JexoraSection.entries.firstOrNull {
                it.routeTag.equals(pendingTargetSection, ignoreCase = true)
            }
            if (matched != null) {
                currentSection = matched
                showAboutScreen = false
            }
            onTargetSectionConsumed()
        }
    }

    // Android 13+ notification permission request (once per session, graceful deny)
    var notifPrompted by rememberSaveable { mutableStateOf(false) }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            JexoraNotificationHelper.ensureChannels(context)
            storageVm.registerCurrentFcmToken()
        }
    }

    LaunchedEffect(uid) {
        JexoraNotificationHelper.ensureChannels(context)
        storageVm.registerCurrentFcmToken()
        if (!notifPrompted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !JexoraNotificationHelper.hasNotificationPermission(context)
        ) {
            notifPrompted = true
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Spark-plan friendly foreground notifications via Firestore snapshot streams (deduped)
    val liveNotifications by communityVm.notifications.collectAsStateWithLifecycle()
    val liveAnnouncements by storageVm.announcements.collectAsStateWithLifecycle()
    val seenNotifIds = remember(uid) { mutableSetOf<String>() }
    var notifSeeded by remember(uid) { mutableStateOf(false) }
    LaunchedEffect(liveNotifications, currentUser.notificationsEnabled, currentUser.hideMessagePreview) {
        if (!notifSeeded && liveNotifications.isNotEmpty()) {
            seenNotifIds.addAll(liveNotifications.map { it.id })
            notifSeeded = true
        } else if (notifSeeded && currentUser.notificationsEnabled) {
            val fresh = liveNotifications.filter { it.id !in seenNotifIds && it.unread }
            fresh.forEach { n ->
                seenNotifIds.add(n.id)
                JexoraNotificationHelper.showNotification(
                    context = context,
                    notificationId = n.id.hashCode(),
                    type = n.type,
                    title = n.title,
                    body = n.body,
                    targetId = n.refId,
                    hidePrivatePreview = currentUser.hideMessagePreview,
                )
            }
        }
    }

    val seenAnnouncementIds = remember(uid) { mutableSetOf<String>() }
    var annSeeded by remember(uid) { mutableStateOf(false) }
    LaunchedEffect(liveAnnouncements, currentUser.notificationsEnabled) {
        if (!annSeeded && liveAnnouncements.isNotEmpty()) {
            seenAnnouncementIds.addAll(liveAnnouncements.map { it.id })
            annSeeded = true
        } else if (annSeeded && currentUser.notificationsEnabled) {
            val fresh = liveAnnouncements.filter { it.id !in seenAnnouncementIds }
            fresh.forEach { a ->
                seenAnnouncementIds.add(a.id)
                JexoraNotificationHelper.showNotification(
                    context = context,
                    notificationId = ("ann_${a.id}").hashCode(),
                    type = "ADMIN_ANNOUNCEMENT",
                    title = a.title,
                    body = a.body,
                    targetId = a.id,
                    hidePrivatePreview = false,
                )
            }
        }
    }

    if (showAboutScreen) {
        AboutScreen(onBack = { showAboutScreen = false })
        return
    }

    BackHandler(enabled = currentSection != JexoraSection.AI_ASSISTANT) {
        currentSection = JexoraSection.AI_ASSISTANT
    }

    val primaryBottomSections = remember {
        listOf(
            JexoraSection.AI_ASSISTANT,
            JexoraSection.VISION_AI,
            JexoraSection.MEDICAL_READER,
            JexoraSection.COMMUNITY,
            JexoraSection.MY_PROFILE,
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        ext.heroGradientMid.copy(alpha = 0.14f),
                        MaterialTheme.colorScheme.background,
                    )
                )
            ),
    ) {
        val useNavigationRail = maxWidth >= 700.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavigationRail) {
                NavigationRail(
                    modifier = Modifier.fillMaxHeight(),
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    header = {
                        Image(
                            painter = painterResource(id = R.drawable.ic_jexora_foreground_1796479825818),
                            contentDescription = strings.appName,
                            modifier = Modifier
                                .padding(top = 12.dp, bottom = 8.dp)
                                .size(40.dp)
                                .clip(CircleShape)
                                .border(1.dp, ext.cyanAccent.copy(alpha = 0.7f), CircleShape),
                            contentScale = ContentScale.Crop,
                        )
                    },
                ) {
                    JexoraSection.entries.forEach { section ->
                        val label = sectionLabel(section, strings)
                        NavigationRailItem(
                            selected = currentSection == section,
                            onClick = { currentSection = section },
                            icon = { Icon(sectionIcon(section), contentDescription = label) },
                            label = {
                                Text(
                                    text = label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            modifier = Modifier.testTag("rail_${section.routeTag}"),
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    Column {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                            ),
                            title = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (!useNavigationRail) {
                                        Image(
                                            painter = painterResource(id = R.drawable.ic_jexora_foreground_1796479825818),
                                            contentDescription = strings.appName,
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .border(1.dp, ext.cyanAccent.copy(alpha = 0.6f), CircleShape),
                                            contentScale = ContentScale.Crop,
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                    }
                                    Column {
                                        Text(
                                            text = strings.appName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = sectionLabel(currentSection, strings),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ext.cyanAccent,
                                        )
                                    }
                                }
                            },
                            actions = {
                                JexoraLanguageThemeActions(
                                    themePreference = themePreference,
                                    onSelectLanguage = onSelectLanguage,
                                    onToggleTheme = {
                                        val next = if (themePreference == ThemePreference.LIGHT) {
                                            ThemePreference.DARK
                                        } else {
                                            ThemePreference.LIGHT
                                        }
                                        onSelectTheme(next)
                                    },
                                )
                            },
                        )

                        // Futuristic 7-Section Suite Switcher (ensures all 7 sections are 1-tap reachable)
                        if (!useNavigationRail) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    JexoraSection.entries.forEach { section ->
                                        val selected = currentSection == section
                                        val label = sectionLabel(section, strings)
                                        FilterChip(
                                            selected = selected,
                                            onClick = { currentSection = section },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = sectionIcon(section),
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            },
                                            label = { Text(label, maxLines = 1) },
                                            shape = RoundedCornerShape(14.dp),
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = ext.electricBlue.copy(alpha = 0.24f),
                                                selectedLabelColor = ext.cyanAccent,
                                                selectedLeadingIconColor = ext.cyanAccent,
                                            ),
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("suite_${section.routeTag}"),
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        ) {
                            primaryBottomSections.forEach { section ->
                                val label = sectionLabel(section, strings)
                                NavigationBarItem(
                                    selected = currentSection == section,
                                    onClick = { currentSection = section },
                                    icon = { Icon(sectionIcon(section), contentDescription = label) },
                                    label = {
                                        Text(
                                            text = label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    modifier = Modifier.testTag("bottom_${section.routeTag}"),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    when (currentSection) {
                        JexoraSection.AI_ASSISTANT -> AiAssistantScreen(viewModel = aiAssistantVm)
                        JexoraSection.VISION_AI -> VisionAiScreen(viewModel = visionVm)
                        JexoraSection.MEDICAL_READER -> MedicalReaderScreen(
                            viewModel = medicalVm,
                            storageViewModel = storageVm,
                        )
                        JexoraSection.VOICE_AI -> VoiceAiScreen(
                            viewModel = voiceVm,
                            onSelectLanguage = onSelectLanguage,
                        )
                        JexoraSection.COMMUNITY -> CommunityScreen(
                            communityViewModel = communityVm,
                            messengerViewModel = messengerVm,
                            currentUser = currentUser,
                        )
                        JexoraSection.MESSENGER -> MessengerScreen(
                            messengerViewModel = messengerVm,
                            communityViewModel = communityVm,
                            currentUser = currentUser,
                        )
                        JexoraSection.MY_PROFILE -> ProfileStorageScreen(
                            sessionViewModel = sessionViewModel,
                            storageViewModel = storageVm,
                            communityViewModel = communityVm,
                            messengerViewModel = messengerVm,
                            currentUser = currentUser,
                            themePreference = themePreference,
                            onSelectLanguage = onSelectLanguage,
                            onSelectTheme = onSelectTheme,
                            onSignOut = onSignOut,
                            onOpenAbout = { showAboutScreen = true },
                        )
                    }
                }
            }
        }
    }
}
