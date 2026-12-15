package com.example.ui.guardian

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.CountryLanguageCatalog
import com.example.data.LanguageOption
import com.example.guardian.GuardianAiService
import com.example.guardian.GuardianConnectivityMonitor
import com.example.guardian.GuardianFirestoreRepository
import com.example.guardian.GuardianLocationHelper
import com.example.guardian.GuardianSafetyPolicies
import com.example.guardian.GuardianSection
import com.example.guardian.GuardianViewModel
import com.example.guardian.OfflineSafetyKitStore
import com.example.guardian.VerifiedEmergencyCatalog
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.GuardianRoyalGold
import com.example.ui.theme.GuardianRoyalNavy
import com.example.ui.theme.ProsperityEmerald
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WarmGoldGlow

/**
 * SKY Travel Guardian — Integrated Tourist Safety & Multilingual Communication Hub
 * accessible directly inside the logged-in SKY Co-Pilot dashboard.
 */
@Composable
fun SkyTravelGuardianScreen(
    memberDisplayName: String,
    membershipId: String,
    initialCountryCode: String,
    activeLanguage: LanguageOption,
    websiteIsAdmin: Boolean = false,
    initialSection: GuardianSection = GuardianSection.SOS,
    onSpeakText: (text: String, ttsTag: String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val vmKey = "guardian_${membershipId.ifBlank { "member" }}"
    val guardianViewModel: GuardianViewModel = viewModel(
        key = vmKey,
        factory = viewModelFactory {
            initializer {
                GuardianViewModel(
                    offlineStore = OfflineSafetyKitStore(context.applicationContext),
                    locationHelper = GuardianLocationHelper(context.applicationContext),
                    connectivityMonitor = GuardianConnectivityMonitor(context.applicationContext),
                    aiService = GuardianAiService(),
                    firestoreRepository = GuardianFirestoreRepository(context.applicationContext),
                    memberDisplayName = memberDisplayName,
                    membershipId = membershipId,
                    initialCountryCode = initialCountryCode.ifBlank { "VN" },
                    websiteIsAdmin = websiteIsAdmin
                )
            }
        }
    )

    val offlineKit by guardianViewModel.offlineKit.collectAsStateWithLifecycle()
    val isOnline by guardianViewModel.isOnline.collectAsStateWithLifecycle()
    val locationSnapshot by guardianViewModel.locationSnapshot.collectAsStateWithLifecycle()
    val isFetchingLocation by guardianViewModel.isFetchingLocation.collectAsStateWithLifecycle()
    val activeLocationShare by guardianViewModel.activeLocationShare.collectAsStateWithLifecycle()
    val latestSosReport by guardianViewModel.latestSosReport.collectAsStateWithLifecycle()
    val translatorState by guardianViewModel.translatorState.collectAsStateWithLifecycle()
    val assistantState by guardianViewModel.assistantState.collectAsStateWithLifecycle()
    val communityPosts by guardianViewModel.communityPosts.collectAsStateWithLifecycle()
    val translatedPostMap by guardianViewModel.translatedPostMap.collectAsStateWithLifecycle()
    val isTranslatingPosts by guardianViewModel.isTranslatingPosts.collectAsStateWithLifecycle()
    val officialAdvisories by guardianViewModel.officialAdvisories.collectAsStateWithLifecycle()
    val groupItineraries by guardianViewModel.groupItineraries.collectAsStateWithLifecycle()
    val supportTickets by guardianViewModel.supportTickets.collectAsStateWithLifecycle()
    val isVerifiedSupport by guardianViewModel.isVerifiedSupportPersonnel.collectAsStateWithLifecycle()
    val statusBanner by guardianViewModel.statusBanner.collectAsStateWithLifecycle()

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            onShowMessage(msg)
            guardianViewModel.clearStatusBanner()
        }
    }

    var activeSection by rememberSaveable(initialSection) { mutableStateOf(initialSection) }
    val selectedCountryCode = offlineKit.selectedCountryCode.ifBlank { "VN" }
    val selectedCountryOption = remember(selectedCountryCode) {
        CountryLanguageCatalog.findCountryByCode(selectedCountryCode)
    }
    val emergencyEntry = remember(selectedCountryCode) {
        VerifiedEmergencyCatalog.findByCountryCode(selectedCountryCode)
    }
    val countryAdvisories = remember(officialAdvisories, selectedCountryCode) {
        officialAdvisories.filter { it.countryCode.equals(selectedCountryCode, ignoreCase = true) }
    }
    val countryItineraries = remember(groupItineraries, selectedCountryCode) {
        groupItineraries.filter { it.countryCode.equals(selectedCountryCode, ignoreCase = true) }
    }
    val visibleCommunityPosts = remember(communityPosts, offlineKit.blockedUserIds, offlineKit.consent.minorSafetyRestricted) {
        GuardianSafetyPolicies.filterCommunityPostsForSafety(
            posts = communityPosts,
            blockedUserIds = offlineKit.blockedUserIds,
            minorSafetyRestricted = offlineKit.consent.minorSafetyRestricted
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("sky_travel_guardian_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Branded Royal Navy (#061C3D) & Royal Gold (#D4AF37) Guardian Header
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = GuardianRoyalNavy,
                    border = BorderStroke(1.5.dp, GuardianRoyalGold),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = PureWhite,
                                    border = BorderStroke(1.5.dp, GuardianRoyalGold),
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_spc_official_logo),
                                        contentDescription = "SKY Prosperity Club logo",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(4.dp)
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Shield,
                                            contentDescription = null,
                                            tint = GuardianRoyalGold,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = "SKY Travel Guardian",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = PureWhite
                                        )
                                    }
                                    Text(
                                        text = "Tourist Safety & Multilingual AI • skyprosperityclub.com",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = WarmGoldGlow
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isOnline) EmeraldContainer else CoralContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (isOnline) Icons.Default.CloudDone else Icons.Default.CloudOff,
                                        contentDescription = null,
                                        tint = if (isOnline) ProsperityEmerald else CoralError,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (isOnline) "Online" else "Offline",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isOnline) ProsperityEmerald else CoralError
                                    )
                                }
                            }
                        }

                        // Country Destination Selector
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Public, contentDescription = null, tint = GuardianRoyalGold, modifier = Modifier.size(18.dp))
                            VerifiedEmergencyCatalog.entries.forEach { entry ->
                                val cOpt = CountryLanguageCatalog.findCountryByCode(entry.countryCode)
                                FilterChip(
                                    selected = entry.countryCode.equals(selectedCountryCode, ignoreCase = true),
                                    onClick = { guardianViewModel.selectCountry(entry.countryCode) },
                                    label = { Text("${cOpt.flag} ${entry.countryName}") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = GuardianRoyalGold,
                                        selectedLabelColor = GuardianRoyalNavy,
                                        labelColor = PureWhite
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Module Section Switcher
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GuardianSection.entries.forEach { section ->
                        FilterChip(
                            selected = activeSection == section,
                            onClick = { activeSection = section },
                            label = { Text(section.label, fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag("guardian_tab_${section.key}")
                        )
                    }
                }
            }

            // Active Guardian Section Body
            item {
                when (activeSection) {
                    GuardianSection.SOS -> GuardianSosSection(
                        emergencyEntry = emergencyEntry,
                        isOnline = isOnline,
                        locationSnapshot = locationSnapshot,
                        approvedSosContacts = offlineKit.trustedContacts.filter { it.approvedForSos },
                        latestReport = latestSosReport,
                        onRefreshGps = { guardianViewModel.refreshLocation() },
                        onTriggerSos = { type, note, includeLoc, openSms ->
                            guardianViewModel.triggerSosAssistance(
                                context = context,
                                emergencyType = type,
                                note = note,
                                includeLocation = includeLoc,
                                openSmsComposer = openSms
                            )
                        }
                    )

                    GuardianSection.GPS_MAPS -> GuardianGpsMapsSection(
                        locationSnapshot = locationSnapshot,
                        isFetchingLocation = isFetchingLocation,
                        consent = offlineKit.consent,
                        activeShare = activeLocationShare,
                        trustedContacts = offlineKit.trustedContacts,
                        savedPlaces = offlineKit.savedPlaces,
                        onLocationPermissionResult = { guardianViewModel.onLocationPermissionResult(it) },
                        onRefreshLocation = { guardianViewModel.refreshLocation() },
                        onUpdateConsent = { guardianViewModel.updateConsent(it) },
                        onStartLocationShare = { mins, label -> guardianViewModel.startTimeLimitedShare(mins, label) },
                        onRevokeLocationShare = { guardianViewModel.revokeActiveLocationShare() },
                        onAddTrustedContact = { name, rel, phone, email, uid, locOk, sosOk ->
                            guardianViewModel.addTrustedContact(name, rel, phone, email, uid, locOk, sosOk)
                        },
                        onRemoveTrustedContact = { guardianViewModel.removeTrustedContact(it) },
                        onSavePlace = { name, addr, type, notes ->
                            guardianViewModel.saveOfflinePlace(name, addr, type, notes)
                        },
                        onDeletePlace = { guardianViewModel.deleteOfflinePlace(it) }
                    )

                    GuardianSection.TRANSLATOR -> GuardianTranslatorSection(
                        activeLanguage = activeLanguage,
                        isOnline = isOnline,
                        translatorState = translatorState,
                        onTranslate = { txt, target -> guardianViewModel.translatePhraseOrSpeech(txt, target) },
                        onSpeakText = onSpeakText,
                        onSavePhraseOffline = { guardianViewModel.saveTranslatedPhraseOffline(it) }
                    )

                    GuardianSection.COMMUNITY -> GuardianCommunitySection(
                        countryCode = selectedCountryCode,
                        activeLanguage = activeLanguage,
                        consent = offlineKit.consent,
                        posts = visibleCommunityPosts,
                        translatedMap = translatedPostMap,
                        isTranslating = isTranslatingPosts,
                        onUpdateConsent = { guardianViewModel.updateConsent(it) },
                        onTranslateAll = { guardianViewModel.translateVisibleCommunityPosts(activeLanguage) },
                        onPostMessage = { cat, txt ->
                            guardianViewModel.publishCommunityPost(selectedCountryCode, cat, txt, activeLanguage)
                        },
                        onReportPost = { post, reason -> guardianViewModel.reportCommunityPost(post, reason) },
                        onBlockUser = { uid, name -> guardianViewModel.blockCommunityUser(uid, name) },
                        onSpeakText = onSpeakText
                    )

                    GuardianSection.ASSISTANT -> GuardianSmartAssistantSection(
                        countryName = selectedCountryOption.name,
                        activeLanguage = activeLanguage,
                        isOnline = isOnline,
                        officialAdvisories = countryAdvisories,
                        groupItineraries = countryItineraries,
                        assistantState = assistantState,
                        onAskAssistant = { q -> guardianViewModel.askSmartTravelAssistant(q, activeLanguage) }
                    )

                    GuardianSection.OFFLINE_KIT -> GuardianOfflineKitSection(
                        kit = offlineKit,
                        emergencyEntry = emergencyEntry,
                        isOnline = isOnline,
                        locationSnapshot = locationSnapshot,
                        onSpeakText = onSpeakText,
                        onDeletePhrase = { guardianViewModel.deleteOfflinePhrase(it) }
                    )

                    GuardianSection.SUPPORT_ADMIN -> GuardianSupportAdminSection(
                        countryCode = selectedCountryCode,
                        isVerifiedSupportPersonnel = isVerifiedSupport,
                        supportTickets = supportTickets,
                        onSubmitSupportRequest = { subj, det, urgent ->
                            guardianViewModel.submitSupportRequest(subj, det, urgent)
                        },
                        onPublishOfficialAdvisory = { cc, title, sum, sev ->
                            guardianViewModel.publishAdminOfficialAdvisory(cc, title, sum, sev)
                        }
                    )
                }
            }
        }
    }
}
