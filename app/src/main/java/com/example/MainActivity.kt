package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.SpcAiTranslationService
import com.example.audio.LocalAudioPlayer
import com.example.data.CountryLanguageCatalog
import com.example.firebase.SpcRepository
import com.example.firebase.authStateFlow
import com.example.firebase.configureAppCheck
import com.example.firebase.signOutFromClub
import com.example.network.FirebaseAuthBridgeImpl
import com.example.network.RetrofitSpcMembershipClient
import com.example.network.SpcLiveSessionStore
import com.example.network.SpcMembershipSyncManager
import com.example.ui.components.LanguagePickerSheet
import com.example.ui.screens.AcademyScreen
import com.example.ui.screens.AuthScreen
import kotlinx.coroutines.launch
import com.example.ui.screens.CommunityScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LessonPlayerScreen
import com.example.ui.screens.OnboardingCountryScreen
import com.example.ui.guardian.SkyTravelGuardianScreen
import com.example.ui.screens.ProfileLanguageScreen
import com.example.ui.screens.SkyCopilotIntroScreen
import com.example.ui.screens.WebsiteMemberDashboardShell
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.SpcTheme
import com.example.viewmodel.SpcMainViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI, ViewModel, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            SpcTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    var showCopilotIntro by rememberSaveable { mutableStateOf(true) }
                    Crossfade(
                        targetState = showCopilotIntro,
                        animationSpec = tween(durationMillis = 420),
                        label = "copilot_intro_transition"
                    ) { isIntroVisible ->
                        if (isIntroVisible) {
                            SkyCopilotIntroScreen(
                                onIntroFinished = { showCopilotIntro = false }
                            )
                        } else {
                            SpcAppRoot()
                        }
                    }
                }
            }
        }
    }
}

private enum class SpcTab(
    val routeKey: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", Icons.Filled.Home, Icons.Outlined.Home),
    GUARDIAN("guardian", Icons.Filled.Shield, Icons.Outlined.Shield),
    COMMUNITY("community", Icons.Filled.Forum, Icons.Outlined.Forum),
    ACADEMY("academy", Icons.Filled.School, Icons.Outlined.School),
    PROFILE("profile", Icons.Filled.Badge, Icons.Outlined.Badge)
}

@Composable
fun SpcAppRoot(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val liveWebsiteSession by SpcLiveSessionStore.snapshot.collectAsStateWithLifecycle()
    val user = currentUser

    val preAuthSyncManager = remember(context) {
        val db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
        SpcMembershipSyncManager(
            remoteClient = RetrofitSpcMembershipClient(),
            localStore = SpcRepository(db, auth),
            authBridge = FirebaseAuthBridgeImpl(auth)
        )
    }

    when {
        user != null -> {
            key(user.uid) {
                AuthenticatedSpcApp(
                    currentUserId = user.uid,
                    googleDisplayName = user.displayName.orEmpty(),
                    googleEmail = user.email.orEmpty()
                )
            }
        }
        liveWebsiteSession != null -> {
            WebsiteMemberDashboardShell(
                snapshot = liveWebsiteSession!!,
                onRefreshLiveDashboard = { preAuthSyncManager.refreshLiveWebsiteDashboard() },
                onSignOutWebsite = { preAuthSyncManager.clearWebsiteSession() }
            )
        }
        else -> {
            AuthScreen(
                onWebsiteMemberLogin = { identifier, password ->
                    preAuthSyncManager.authenticateExistingWebsiteMember(identifier, password).map { Unit }
                },
                onAuthSuccess = { /* Reactive authStateFlow & SpcLiveSessionStore transition automatically */ }
            )
        }
    }
}

@Composable
private fun AuthenticatedSpcApp(
    currentUserId: String,
    googleDisplayName: String,
    googleEmail: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    // Key ViewModel by currentUserId and resolve R.string.firestore_database_id at DI boundary
    val viewModel: SpcMainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val repository = SpcRepository(db)
                val syncManager = SpcMembershipSyncManager(
                    remoteClient = RetrofitSpcMembershipClient(),
                    localStore = repository,
                    authBridge = FirebaseAuthBridgeImpl()
                )
                SpcMainViewModel(
                    repository = repository,
                    aiService = SpcAiTranslationService(),
                    syncManager = syncManager,
                    currentUserId = currentUserId
                )
            }
        }
    )

    val audioPlayer = remember(context) { LocalAudioPlayer(context) }
    DisposableEffect(audioPlayer) {
        onDispose { audioPlayer.shutdown() }
    }

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val travelBookingsState by viewModel.travelBookingsState.collectAsStateWithLifecycle()
    val trainingProgressState by viewModel.trainingProgressState.collectAsStateWithLifecycle()
    val membershipSyncState by viewModel.membershipSyncState.collectAsStateWithLifecycle()
    val selectedChannel by viewModel.selectedChannel.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val translatedMessages by viewModel.translatedMessages.collectAsStateWithLifecycle()
    val isTranslatingChat by viewModel.isTranslatingChat.collectAsStateWithLifecycle()
    val activeLanguage by viewModel.activeLanguage.collectAsStateWithLifecycle()
    val uiStrings by viewModel.uiStrings.collectAsStateWithLifecycle()
    val isTranslatingUi by viewModel.isTranslatingUi.collectAsStateWithLifecycle()
    val localizedCoursePreviews by viewModel.localizedCoursePreviews.collectAsStateWithLifecycle()
    val lessonState by viewModel.lessonState.collectAsStateWithLifecycle()
    val interpreterState by viewModel.interpreterState.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val audioState by audioPlayer.state.collectAsStateWithLifecycle()
    val liveDashboard by SpcLiveSessionStore.snapshot.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearActionMessage()
        }
    }

    when (val pState = profileState) {
        is UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ChampagneGold)
            }
        }
        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = pState.message,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
        is UiState.Success -> {
            val profile = pState.data
            if (profile == null) {
                OnboardingCountryScreen(
                    initialDisplayName = googleDisplayName,
                    initialEmail = googleEmail,
                    isSaving = isSaving,
                    errorMessage = actionMessage,
                    onLinkExistingMember = { email, password ->
                        viewModel.linkExistingWebsiteMember(email, password)
                    },
                    onRegisterNewAuthoritativeMember = { name, email, password, mobile, sponsor, country, lang, track ->
                        viewModel.registerAuthoritativeWebsiteMember(
                            displayName = name,
                            email = email,
                            password = password,
                            mobileWithCountryCode = mobile,
                            sponsorCode = sponsor,
                            country = country,
                            language = lang,
                            track = track
                        )
                    },
                    onContinueUnlinked = { name, country, lang, track ->
                        viewModel.completePendingMemberOnboarding(name, country, lang, track)
                    }
                )
            } else {
                var activeTab by rememberSaveable { mutableStateOf(SpcTab.HOME) }
                var openModuleId by rememberSaveable { mutableStateOf<String?>(null) }
                var showGlobalLanguageSheet by remember { mutableStateOf(false) }

                val progressList = (trainingProgressState as? UiState.Success)?.data.orEmpty()
                val bookingsList = (travelBookingsState as? UiState.Success)?.data.orEmpty()

                val currentLessonId = openModuleId
                if (currentLessonId != null) {
                    val existingModuleProgress = progressList.firstOrNull { it.moduleId == currentLessonId }
                    LessonPlayerScreen(
                        moduleId = currentLessonId,
                        activeLanguage = activeLanguage,
                        uiStrings = uiStrings,
                        lessonState = lessonState,
                        existingProgress = existingModuleProgress,
                        audioState = audioState,
                        onLoadModule = { viewModel.loadAcademyModule(it) },
                        onPlayLesson = { modId, sentences, langTag, startIdx ->
                            audioPlayer.playLesson(
                                moduleId = modId,
                                scriptSentences = sentences,
                                languageTag = langTag,
                                startFromIndex = startIdx
                            ) { reachedPct ->
                                viewModel.recordAudioListeningProgress(modId, reachedPct)
                            }
                        },
                        onStopAudio = { audioPlayer.stop() },
                        onSetSpeed = { audioPlayer.setSpeechRate(it) },
                        onSubmitQuizResult = { modId, scorePct, audioPct ->
                            viewModel.recordQuizCompletion(modId, scorePct, audioPct)
                        },
                        onOpenLanguagePicker = { showGlobalLanguageSheet = true },
                        onBack = { openModuleId = null }
                    )
                } else {
                    fun tabLabel(tab: SpcTab): String = when (tab) {
                        SpcTab.HOME -> uiStrings.navHome
                        SpcTab.GUARDIAN -> "Guardian"
                        SpcTab.COMMUNITY -> uiStrings.navCommunity
                        SpcTab.ACADEMY -> uiStrings.navAcademy
                        SpcTab.PROFILE -> uiStrings.navProfile
                    }

                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useNavRail = maxWidth >= 600.dp

                        Scaffold(
                            contentWindowInsets = WindowInsets.safeDrawing,
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            bottomBar = {
                                if (!useNavRail) {
                                    NavigationBar {
                                        SpcTab.entries.forEach { tab ->
                                            val selected = activeTab == tab
                                            NavigationBarItem(
                                                selected = selected,
                                                onClick = { activeTab = tab },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = tabLabel(tab)
                                                    )
                                                },
                                                label = {
                                                    Text(
                                                        text = tabLabel(tab),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                },
                                                modifier = Modifier.testTag("nav_${tab.routeKey}")
                                            )
                                        }
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                                if (useNavRail) {
                                    NavigationRail {
                                        SpcTab.entries.forEach { tab ->
                                            val selected = activeTab == tab
                                            NavigationRailItem(
                                                selected = selected,
                                                onClick = { activeTab = tab },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = tabLabel(tab)
                                                    )
                                                },
                                                label = {
                                                    Text(
                                                        text = tabLabel(tab),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                },
                                                modifier = Modifier.testTag("rail_${tab.routeKey}")
                                            )
                                        }
                                    }
                                }

                                Box(modifier = Modifier.weight(1f)) {
                                    when (activeTab) {
                                        SpcTab.HOME -> HomeScreen(
                                            profile = profile,
                                            uiStrings = uiStrings,
                                            activeLanguage = activeLanguage,
                                            isTranslatingUi = isTranslatingUi,
                                            progressList = progressList,
                                            travelBookings = bookingsList,
                                            liveDashboard = liveDashboard,
                                            onOpenLanguagePicker = { showGlobalLanguageSheet = true },
                                            onNavigateToGuardian = { activeTab = SpcTab.GUARDIAN },
                                            onNavigateToCommunity = { activeTab = SpcTab.COMMUNITY },
                                            onNavigateToAcademy = { activeTab = SpcTab.ACADEMY },
                                            onNavigateToPassport = { activeTab = SpcTab.PROFILE },
                                            onOpenModule = { openModuleId = it }
                                        )
                                        SpcTab.GUARDIAN -> SkyTravelGuardianScreen(
                                            memberDisplayName = profile.displayName,
                                            membershipId = profile.membershipId,
                                            initialCountryCode = profile.countryCode,
                                            activeLanguage = activeLanguage,
                                            websiteIsAdmin = liveDashboard?.isAdmin == true,
                                            onSpeakText = { text, langTag -> audioPlayer.speakSingleText(text, langTag) },
                                            onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                                        )
                                        SpcTab.COMMUNITY -> CommunityScreen(
                                            currentUserId = currentUserId,
                                            selectedChannel = selectedChannel,
                                            messagesState = messagesState,
                                            translatedMessages = translatedMessages,
                                            isTranslatingChat = isTranslatingChat,
                                            activeLanguage = activeLanguage,
                                            uiStrings = uiStrings,
                                            interpreterState = interpreterState,
                                            onSelectChannel = { viewModel.selectChannel(it) },
                                            onSendMessage = { viewModel.sendCommunityMessage(it) },
                                            onDeleteMessage = { viewModel.deleteOwnMessage(it) },
                                            onSpeakText = { text, langTag -> audioPlayer.speakSingleText(text, langTag) },
                                            onOpenLanguagePicker = { showGlobalLanguageSheet = true },
                                            onTranslatePhrase = { phrase, targetLang ->
                                                viewModel.translateQuickPhrase(phrase, targetLang)
                                            },
                                            onResetInterpreter = { viewModel.resetInterpreter() }
                                        )
                                        SpcTab.ACADEMY -> AcademyScreen(
                                            uiStrings = uiStrings,
                                            activeLanguage = activeLanguage,
                                            progressList = progressList,
                                            localizedCoursePreviews = localizedCoursePreviews,
                                            onOpenLanguagePicker = { showGlobalLanguageSheet = true },
                                            onSelectModule = { openModuleId = it }
                                        )
                                        SpcTab.PROFILE -> ProfileLanguageScreen(
                                            profile = profile,
                                            activeLanguage = activeLanguage,
                                            uiStrings = uiStrings,
                                            progressList = progressList,
                                            travelBookings = bookingsList,
                                            liveDashboard = liveDashboard,
                                            syncState = membershipSyncState,
                                            onUpdateCountryAndLanguage = { country, lang, track ->
                                                viewModel.updateMemberCountryAndLanguage(
                                                    country = country,
                                                    language = lang,
                                                    trackOverride = track
                                                )
                                            },
                                            onLinkExistingMember = { identifier, password ->
                                                viewModel.linkExistingWebsiteMember(identifier, password)
                                            },
                                            onRefreshWebsiteSync = {
                                                viewModel.refreshWebsiteMembershipSync()
                                            },
                                            onSignOut = {
                                                audioPlayer.stop()
                                                viewModel.onBeforeSignOut()
                                                signOutFromClub(credentialManager, scope)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (showGlobalLanguageSheet) {
                    LanguagePickerSheet(
                        selectedLanguage = activeLanguage,
                        prioritizedCountry = CountryLanguageCatalog.findCountryByCode(profile.countryCode),
                        title = uiStrings.switchLanguage,
                        onSelect = { newLang ->
                            viewModel.switchNativeLanguageQuickly(newLang)
                        },
                        onDismiss = { showGlobalLanguageSheet = false }
                    )
                }
            }
        }
    }
}
