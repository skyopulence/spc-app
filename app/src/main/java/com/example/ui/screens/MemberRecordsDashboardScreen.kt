package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.SpcAiTranslationService
import com.example.audio.LocalAudioPlayer
import com.example.data.AcademyCurriculum
import com.example.data.CountryLanguageCatalog
import com.example.data.LocalizedUiStrings
import com.example.data.TrainingProgress
import com.example.firebase.onGoogleSignInClicked
import com.example.network.SpcLiveDashboardSnapshot
import com.example.ui.components.LanguagePickerSheet
import com.example.ui.components.LiveAccountSummaryGrid
import com.example.ui.components.LiveDigitalMembershipCard
import com.example.ui.components.LiveKeyValueCard
import com.example.ui.components.LiveRecordItemCard
import com.example.ui.components.LiveRecordsEmptyCard
import com.example.ui.components.LiveRecordsFilterBar
import com.example.guardian.GuardianSection
import com.example.ui.guardian.SkyTravelGuardianScreen
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CoralError
import com.example.ui.theme.GuardianRoyalGold
import com.example.ui.theme.GuardianRoyalNavy
import com.example.ui.theme.ImperialNavy
import com.example.ui.theme.MidnightObsidian
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WarmGoldGlow
import com.example.viewmodel.LessonTranslationState
import kotlinx.coroutines.launch

private enum class WebsiteMemberTab(
    val routeKey: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("website_dashboard", "Dashboard", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    GUARDIAN("website_guardian", "Guardian", Icons.Filled.Shield, Icons.Outlined.Shield),
    RECORDS("website_records", "Records", Icons.Filled.ReceiptLong, Icons.Outlined.ReceiptLong),
    NETWORK("website_network", "Network", Icons.Filled.Groups, Icons.Outlined.Groups),
    ACADEMY("website_academy", "Academy", Icons.Filled.School, Icons.Outlined.School)
}

/**
 * Full live SKY Prosperity Club member dashboard opened immediately after authenticating
 * directly against https://skyprosperityclub.com (/api/account/login + /api/member).
 * Displays all of the member's live records (card, balance, wallet, travel payments, deposits,
 * commissions, withdrawals, ledger, uplines, team tree, promos) without requiring Google Sign-In first.
 */
@Composable
fun WebsiteMemberDashboardShell(
    snapshot: SpcLiveDashboardSnapshot,
    onRefreshLiveDashboard: suspend () -> Result<SpcLiveDashboardSnapshot>,
    onSignOutWebsite: suspend () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val audioPlayer = remember(context) { LocalAudioPlayer(context) }
    val aiService = remember { SpcAiTranslationService() }

    DisposableEffect(audioPlayer) {
        onDispose { audioPlayer.shutdown() }
    }

    var activeTab by rememberSaveable { mutableStateOf(WebsiteMemberTab.DASHBOARD) }
    var guardianInitialSection by rememberSaveable { mutableStateOf(GuardianSection.SOS) }
    var selectedRecordFilter by rememberSaveable { mutableStateOf("all") }
    var isRefreshing by remember { mutableStateOf(false) }
    var isLinkingGoogle by remember { mutableStateOf(false) }
    var openModuleId by rememberSaveable { mutableStateOf<String?>(null) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var activeLanguage by remember {
        mutableStateOf(CountryLanguageCatalog.findLanguageByCode(snapshot.member.nativeLanguageCode))
    }
    var uiStrings by remember { mutableStateOf(LocalizedUiStrings()) }
    var lessonState by remember { mutableStateOf<LessonTranslationState>(LessonTranslationState.Idle) }
    var localProgress by remember { mutableStateOf<List<TrainingProgress>>(emptyList()) }

    val audioState by audioPlayer.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    fun triggerRefresh() {
        if (isRefreshing) return
        scope.launch {
            isRefreshing = true
            val result = onRefreshLiveDashboard()
            isRefreshing = false
            result.fold(
                onSuccess = {
                    snackbarHostState.showSnackbar("Synced latest records from skyprosperityclub.com")
                },
                onFailure = { err ->
                    snackbarHostState.showSnackbar(err.localizedMessage ?: "Could not refresh records.")
                }
            )
        }
    }

    val currentLessonId = openModuleId
    if (currentLessonId != null) {
        val existingProgress = localProgress.firstOrNull { it.moduleId == currentLessonId }
        LessonPlayerScreen(
            moduleId = currentLessonId,
            activeLanguage = activeLanguage,
            uiStrings = uiStrings,
            lessonState = lessonState,
            existingProgress = existingProgress,
            audioState = audioState,
            onLoadModule = { modId ->
                val module = AcademyCurriculum.findModule(modId)
                if (module != null) {
                    scope.launch {
                        lessonState = LessonTranslationState.Loading
                        val res = aiService.translateAcademyModule(module, activeLanguage)
                        lessonState = res.fold(
                            onSuccess = { LessonTranslationState.Ready(it) },
                            onFailure = { LessonTranslationState.Error(it.localizedMessage ?: "Failed to load lesson.") }
                        )
                    }
                }
            },
            onPlayLesson = { modId, sentences, langTag, startIdx ->
                audioPlayer.playLesson(modId, sentences, langTag, startIdx) { pct ->
                    val current = localProgress.firstOrNull { it.moduleId == modId }
                    val updated = (current ?: TrainingProgress(id = modId, moduleId = modId)).copy(
                        audioProgressPercent = maxOf(current?.audioProgressPercent ?: 0L, pct.toLong())
                    )
                    localProgress = localProgress.filterNot { it.moduleId == modId } + updated
                }
            },
            onStopAudio = { audioPlayer.stop() },
            onSetSpeed = { audioPlayer.setSpeechRate(it) },
            onSubmitQuizResult = { modId, scorePct, audioPct ->
                val current = localProgress.firstOrNull { it.moduleId == modId }
                val updated = (current ?: TrainingProgress(id = modId, moduleId = modId)).copy(
                    completed = scorePct >= 75 || (current?.completed == true),
                    audioProgressPercent = maxOf(current?.audioProgressPercent ?: 0L, audioPct.toLong()),
                    bestQuizScore = maxOf(current?.bestQuizScore ?: 0L, scorePct.toLong())
                )
                localProgress = localProgress.filterNot { it.moduleId == modId } + updated
            },
            onOpenLanguagePicker = { showLanguageSheet = true },
            onBack = { openModuleId = null }
        )
    } else {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar {
                            WebsiteMemberTab.entries.forEach { tab ->
                                val selected = activeTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { activeTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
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
                            WebsiteMemberTab.entries.forEach { tab ->
                                val selected = activeTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { activeTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag("rail_${tab.routeKey}")
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        when (activeTab) {
                            WebsiteMemberTab.DASHBOARD -> {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .widthIn(max = 680.dp),
                                    contentPadding = PaddingValues(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    item {
                                        LiveDigitalMembershipCard(
                                            snapshot = snapshot,
                                            isRefreshing = isRefreshing,
                                            onRefresh = { triggerRefresh() }
                                        )
                                    }

                                    // Integrated SKY Travel Guardian Quick-Launch Card
                                    item {
                                        Surface(
                                            shape = RoundedCornerShape(22.dp),
                                            color = GuardianRoyalNavy,
                                            border = BorderStroke(1.5.dp, GuardianRoyalGold),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("dashboard_travel_guardian_card")
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(16.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Shield,
                                                        contentDescription = null,
                                                        tint = GuardianRoyalGold
                                                    )
                                                    Spacer(Modifier.width(8.dp))
                                                    Column {
                                                        Text(
                                                            text = "SKY Travel Guardian",
                                                            style = MaterialTheme.typography.titleMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            color = PureWhite
                                                        )
                                                        Text(
                                                            text = "SOS • GPS & Maps • AI Voice Translator • Offline Safety Kit",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = WarmGoldGlow
                                                        )
                                                    }
                                                }
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Button(
                                                        onClick = {
                                                            guardianInitialSection = GuardianSection.SOS
                                                            activeTab = WebsiteMemberTab.GUARDIAN
                                                        },
                                                        colors = ButtonDefaults.buttonColors(
                                                            containerColor = CoralError,
                                                            contentColor = PureWhite
                                                        ),
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(48.dp)
                                                            .testTag("dashboard_guardian_sos_button")
                                                    ) {
                                                        Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.size(18.dp))
                                                        Spacer(Modifier.width(6.dp))
                                                        Text("SOS Help", fontWeight = FontWeight.Bold)
                                                    }
                                                    Button(
                                                        onClick = {
                                                            guardianInitialSection = GuardianSection.GPS_MAPS
                                                            activeTab = WebsiteMemberTab.GUARDIAN
                                                        },
                                                        colors = ButtonDefaults.buttonColors(
                                                            containerColor = GuardianRoyalGold,
                                                            contentColor = GuardianRoyalNavy
                                                        ),
                                                        shape = RoundedCornerShape(12.dp),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(48.dp)
                                                            .testTag("dashboard_open_guardian_button")
                                                    ) {
                                                        Text("Open Guardian", fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    item {
                                        Text(
                                            text = "Live Account Overview",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                        Spacer(Modifier.height(10.dp))
                                        LiveAccountSummaryGrid(
                                            snapshot = snapshot,
                                            onSelectRecordTab = { filterKey ->
                                                selectedRecordFilter = filterKey
                                                activeTab = WebsiteMemberTab.RECORDS
                                            },
                                            onSelectNetworkTab = {
                                                activeTab = WebsiteMemberTab.NETWORK
                                            }
                                        )
                                    }

                                    if (snapshot.walletSummary.isNotEmpty()) {
                                        item {
                                            LiveKeyValueCard(
                                                title = "Wallet Details",
                                                entries = snapshot.walletSummary,
                                                emptyMessage = "No wallet details returned yet."
                                            )
                                        }
                                    }

                                    item {
                                        LiveKeyValueCard(
                                            title = "My Member Profile (skyprosperityclub.com)",
                                            entries = snapshot.memberDetails,
                                            emptyMessage = "No profile fields returned."
                                        )
                                    }

                                    if (snapshot.allFinancialRecords.isNotEmpty()) {
                                        item {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Recent Records",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                OutlinedButton(
                                                    onClick = { activeTab = WebsiteMemberTab.RECORDS },
                                                    shape = RoundedCornerShape(50),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                                ) {
                                                    Text("View All (${snapshot.allFinancialRecords.size})")
                                                }
                                            }
                                        }
                                        items(snapshot.allFinancialRecords.take(3), key = { it.id }) { record ->
                                            LiveRecordItemCard(record = record)
                                        }
                                    }

                                    // Optional non-blocking Google Cloud Sync Banner
                                    item {
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.6f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(16.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = Icons.Default.CloudSync,
                                                        contentDescription = null,
                                                        tint = ImperialNavy
                                                    )
                                                    Spacer(Modifier.width(8.dp))
                                                    Text(
                                                        text = "Optional: Connect Google for Global Chat",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                Text(
                                                    text = "Link your Google account anytime to unlock the multilingual Global Community Chat and cloud Academy XP backup while keeping your verified SPC ID (${snapshot.member.membershipId}).",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                                Button(
                                                    onClick = {
                                                        isLinkingGoogle = true
                                                        onGoogleSignInClicked(
                                                            context = context,
                                                            credentialManager = credentialManager,
                                                            onAuthSuccess = { isLinkingGoogle = false },
                                                            onAuthError = { msg ->
                                                                isLinkingGoogle = false
                                                                scope.launch { snackbarHostState.showSnackbar(msg) }
                                                            },
                                                            scope = scope,
                                                            onAuthCancelled = { isLinkingGoogle = false }
                                                        )
                                                    },
                                                    enabled = !isLinkingGoogle,
                                                    shape = RoundedCornerShape(14.dp),
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = ImperialNavy,
                                                        contentColor = PureWhite
                                                    ),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(48.dp)
                                                        .testTag("website_dashboard_link_google_button")
                                                ) {
                                                    if (isLinkingGoogle) {
                                                        CircularProgressIndicator(
                                                            modifier = Modifier.size(18.dp),
                                                            color = PureWhite,
                                                            strokeWidth = 2.dp
                                                        )
                                                    } else {
                                                        Text("Link Google Account")
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    item {
                                        OutlinedButton(
                                            onClick = {
                                                audioPlayer.stop()
                                                scope.launch { onSignOutWebsite() }
                                            },
                                            shape = RoundedCornerShape(16.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                contentColor = MaterialTheme.colorScheme.error
                                            ),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(50.dp)
                                                .testTag("website_sign_out_button")
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                                            Spacer(Modifier.width(8.dp))
                                            Text("Sign Out of skyprosperityclub.com")
                                        }
                                    }
                                }
                            }

                            WebsiteMemberTab.GUARDIAN -> {
                                SkyTravelGuardianScreen(
                                    memberDisplayName = snapshot.member.displayName,
                                    membershipId = snapshot.member.membershipId,
                                    initialCountryCode = snapshot.member.countryCode,
                                    activeLanguage = activeLanguage,
                                    websiteIsAdmin = snapshot.isAdmin,
                                    initialSection = guardianInitialSection,
                                    onSpeakText = { text, langTag -> audioPlayer.speakSingleText(text, langTag) },
                                    onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                                )
                            }

                            WebsiteMemberTab.RECORDS -> {
                                val filteredRecords = when (selectedRecordFilter) {
                                    "travel" -> snapshot.travelPayments
                                    "deposit" -> snapshot.deposits
                                    "commission" -> snapshot.commissions + snapshot.inrCommissions
                                    "withdrawal" -> snapshot.withdrawals
                                    "ledger" -> snapshot.ledger
                                    else -> snapshot.allFinancialRecords
                                }

                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .widthIn(max = 680.dp),
                                    contentPadding = PaddingValues(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    item {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(
                                                    text = "My SPC Records",
                                                    style = MaterialTheme.typography.headlineSmall,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "Live data for ${snapshot.member.membershipId}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = { triggerRefresh() },
                                                enabled = !isRefreshing,
                                                shape = RoundedCornerShape(50)
                                            ) {
                                                Text(if (isRefreshing) "Syncing..." else "Refresh")
                                            }
                                        }
                                    }

                                    item {
                                        LiveRecordsFilterBar(
                                            selectedFilter = selectedRecordFilter,
                                            snapshot = snapshot,
                                            onSelectFilter = { selectedRecordFilter = it }
                                        )
                                    }

                                    if (filteredRecords.isEmpty()) {
                                        item {
                                            LiveRecordsEmptyCard(
                                                title = "No records in this category yet",
                                                subtitle = "Any new travel payments, deposits, commissions, withdrawals, or ledger entries on skyprosperityclub.com will appear here when you tap Refresh."
                                            )
                                        }
                                    } else {
                                        items(filteredRecords, key = { it.id }) { record ->
                                            LiveRecordItemCard(record = record)
                                        }
                                    }
                                }
                            }

                            WebsiteMemberTab.NETWORK -> {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .widthIn(max = 680.dp),
                                    contentPadding = PaddingValues(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    item {
                                        Text(
                                            text = "My Network & Promos",
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    item {
                                        LiveKeyValueCard(
                                            title = "Referral & Security",
                                            entries = buildList {
                                                add("Membership ID" to snapshot.member.membershipId)
                                                if (snapshot.referralCode.isNotBlank()) add("Referral Code" to snapshot.referralCode)
                                                if (snapshot.sponsor.isNotBlank()) add("Sponsor" to snapshot.sponsor)
                                                if (snapshot.mobile.isNotBlank()) add("Mobile" to snapshot.mobile)
                                                add(
                                                    "Google Authenticator 2FA" to
                                                        if (snapshot.member.authenticatorActive) "Active" else "Not Enabled"
                                                )
                                            },
                                            emptyMessage = "No referral details found."
                                        )
                                    }

                                    item {
                                        Text(
                                            text = "Uplines (${snapshot.uplines.size})",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (snapshot.uplines.isEmpty()) {
                                        item {
                                            LiveRecordsEmptyCard(
                                                title = "No uplines listed",
                                                subtitle = "Upline sponsor details returned by skyprosperityclub.com appear here."
                                            )
                                        }
                                    } else {
                                        items(snapshot.uplines, key = { it.id }) { item ->
                                            LiveRecordItemCard(record = item)
                                        }
                                    }

                                    item {
                                        Text(
                                            text = "Team / Downline Tree (${snapshot.teamMembers.size})",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (snapshot.teamMembers.isEmpty()) {
                                        item {
                                            LiveRecordsEmptyCard(
                                                title = "No team members yet",
                                                subtitle = "Members who join using your referral code (${snapshot.referralCode}) will appear here."
                                            )
                                        }
                                    } else {
                                        items(snapshot.teamMembers, key = { it.id }) { item ->
                                            LiveRecordItemCard(record = item)
                                        }
                                    }

                                    item {
                                        Text(
                                            text = "Active Club Promos (${snapshot.promos.size})",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (snapshot.promos.isEmpty()) {
                                        item {
                                            LiveRecordsEmptyCard(
                                                title = "No active promotions",
                                                subtitle = "Special SKY Prosperity Club promotions from skyprosperityclub.com will appear here."
                                            )
                                        }
                                    } else {
                                        items(snapshot.promos, key = { it.id }) { promo ->
                                            LiveRecordItemCard(record = promo)
                                        }
                                    }
                                }
                            }

                            WebsiteMemberTab.ACADEMY -> {
                                AcademyScreen(
                                    uiStrings = uiStrings,
                                    activeLanguage = activeLanguage,
                                    progressList = localProgress,
                                    localizedCoursePreviews = emptyMap(),
                                    onOpenLanguagePicker = { showLanguageSheet = true },
                                    onSelectModule = { openModuleId = it }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLanguageSheet) {
        LanguagePickerSheet(
            selectedLanguage = activeLanguage,
            prioritizedCountry = CountryLanguageCatalog.findCountryByCode(snapshot.member.countryCode),
            title = uiStrings.switchLanguage,
            onSelect = { newLang ->
                activeLanguage = newLang
                scope.launch {
                    if (newLang.code.equals("en", ignoreCase = true)) {
                        uiStrings = LocalizedUiStrings(languageCode = "en")
                    } else {
                        aiService.translateUiStrings(newLang).onSuccess { uiStrings = it }
                    }
                }
            },
            onDismiss = { showLanguageSheet = false }
        )
    }
}
