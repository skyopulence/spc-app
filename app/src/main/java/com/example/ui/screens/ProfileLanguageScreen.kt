package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AcademyCurriculum
import com.example.data.CountryLanguageCatalog
import com.example.data.CountryOption
import com.example.data.InterestTrack
import com.example.data.LanguageOption
import com.example.data.LocalizedUiStrings
import com.example.data.MemberProfile
import com.example.data.TrainingProgress
import com.example.data.TravelBooking
import com.example.network.SpcLiveDashboardSnapshot
import com.example.ui.components.CountryPickerSheet
import com.example.ui.components.LanguagePickerSheet
import com.example.ui.components.LiveAccountSummaryGrid
import com.example.ui.components.LiveKeyValueCard
import com.example.ui.components.LiveRecordItemCard
import com.example.ui.components.LiveRecordsEmptyCard
import com.example.ui.components.LiveRecordsFilterBar
import com.example.ui.components.decodeMemberCardPhotoBitmap
import com.example.ui.theme.CeruleanSky
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ImperialNavy
import com.example.ui.theme.MidnightObsidian
import com.example.ui.theme.ProsperityEmerald
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WarmGoldGlow
import com.example.viewmodel.MembershipSyncUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileLanguageScreen(
    profile: MemberProfile,
    activeLanguage: LanguageOption,
    uiStrings: LocalizedUiStrings,
    progressList: List<TrainingProgress>,
    travelBookings: List<TravelBooking>,
    liveDashboard: SpcLiveDashboardSnapshot? = null,
    syncState: MembershipSyncUiState,
    onUpdateCountryAndLanguage: (CountryOption, LanguageOption, InterestTrack) -> Unit,
    onLinkExistingMember: (identifier: String, password: String) -> Unit,
    onRefreshWebsiteSync: () -> Unit,
    onSignOut: () -> Unit
) {
    val currentCountry = remember(profile.countryCode) {
        CountryLanguageCatalog.findCountryByCode(profile.countryCode)
    }
    val currentTrack = remember(profile.interestTrack) {
        InterestTrack.fromKey(profile.interestTrack)
    }
    var showCountrySheet by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var selectedRecordFilter by remember { mutableStateOf("all") }

    val progressByModule = remember(progressList) { progressList.associateBy { it.moduleId } }
    val isSyncing = syncState is MembershipSyncUiState.Syncing
    val needsReverify = syncState is MembershipSyncUiState.NeedsReverification

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. Digital SPC Global Membership Card & Passport
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.linearGradient(listOf(ImperialNavy, MidnightObsidian)))
                            .padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = PureWhite,
                                    border = BorderStroke(1.2.dp, ChampagneGold),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_spc_official_logo),
                                        contentDescription = "SKY Prosperity Club official logo",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(3.dp)
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    imageVector = if (profile.membershipVerified) Icons.Default.Verified else Icons.Default.CreditCard,
                                    contentDescription = null,
                                    tint = if (profile.membershipVerified) ProsperityEmerald else WarmGoldGlow,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = if (profile.membershipVerified) {
                                        "VERIFIED SPC CARD"
                                    } else {
                                        uiStrings.passportTitle.uppercase()
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (profile.membershipVerified) ProsperityEmerald else WarmGoldGlow
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ChampagneGold.copy(alpha = 0.2f),
                                border = BorderStroke(1.dp, ChampagneGold)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.WorkspacePremium,
                                        contentDescription = null,
                                        tint = WarmGoldGlow,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = profile.membershipTier.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = WarmGoldGlow
                                    )
                                }
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val cardPhoto = remember(liveDashboard?.cardPhotoDataUrl) {
                                liveDashboard?.cardPhotoDataUrl?.let { decodeMemberCardPhotoBitmap(it) }
                            }
                            if (cardPhoto != null) {
                                Image(
                                    bitmap = cardPhoto,
                                    contentDescription = "Member card photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(54.dp)
                                        .background(PureWhite, RoundedCornerShape(50))
                                )
                            } else {
                                Text(
                                    text = profile.countryFlag,
                                    style = MaterialTheme.typography.displaySmall
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = profile.displayName,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = PureWhite
                                )
                                Text(
                                    text = "${profile.countryName} • ${activeLanguage.displayLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFCBD5E1)
                                )
                            }
                        }

                        // Authoritative SPC Membership ID & Digital Card Metadata
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = PureWhite.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(
                                            text = "MEMBERSHIP ID",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF9FB2CC)
                                        )
                                        Text(
                                            text = if (profile.membershipVerified) profile.membershipId else "UNLINKED",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = WarmGoldGlow,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "STANDING",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF9FB2CC)
                                        )
                                        Text(
                                            text = profile.membershipStatus.uppercase(),
                                            style = MaterialTheme.typography.titleSmall,
                                            color = if (profile.membershipVerified) ProsperityEmerald else Color(0xFFFBBF24),
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                if (profile.cardNumber.isNotBlank() || profile.cardValidThru.isNotBlank()) {
                                    HorizontalDivider(color = PureWhite.copy(alpha = 0.12f))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = profile.cardNumber.ifBlank { profile.membershipId },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = PureWhite
                                        )
                                        if (profile.cardValidThru.isNotBlank()) {
                                            Text(
                                                text = "VALID: ${profile.cardValidThru}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFCBD5E1)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.EmojiEvents,
                                        contentDescription = null,
                                        tint = ChampagneGold,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = "${profile.totalXp} XP",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = PureWhite
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = ProsperityEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(5.dp))
                                    Text(
                                        text = "${progressList.count { it.completed }}/${AcademyCurriculum.modules.size}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = PureWhite
                                    )
                                }
                            }

                            if (profile.membershipVerified) {
                                OutlinedButton(
                                    onClick = {
                                        if (needsReverify) showLinkDialog = true else onRefreshWebsiteSync()
                                    },
                                    enabled = !isSyncing,
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, ChampagneGold),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = WarmGoldGlow),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("profile_sync_website_button")
                                ) {
                                    if (isSyncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            color = WarmGoldGlow,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = if (needsReverify) "Re-verify" else "Sync",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            } else {
                                Button(
                                    onClick = { showLinkDialog = true },
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ChampagneGold,
                                        contentColor = MidnightObsidian
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("profile_link_spc_button")
                                ) {
                                    Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Link SPC ID", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // 1b. Live skyprosperityclub.com Financial, Wallet & Network Records (when live session active)
            if (liveDashboard != null) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "My Live skyprosperityclub.com Records",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        LiveAccountSummaryGrid(
                            snapshot = liveDashboard,
                            onSelectRecordTab = { selectedRecordFilter = it },
                            onSelectNetworkTab = { selectedRecordFilter = "all" }
                        )
                        if (liveDashboard.walletSummary.isNotEmpty()) {
                            LiveKeyValueCard(
                                title = "Wallet Summary",
                                entries = liveDashboard.walletSummary,
                                emptyMessage = "No wallet entries yet."
                            )
                        }
                        LiveRecordsFilterBar(
                            selectedFilter = selectedRecordFilter,
                            snapshot = liveDashboard,
                            onSelectFilter = { selectedRecordFilter = it }
                        )
                        val filteredRecords = when (selectedRecordFilter) {
                            "travel" -> liveDashboard.travelPayments
                            "deposit" -> liveDashboard.deposits
                            "commission" -> liveDashboard.commissions + liveDashboard.inrCommissions
                            "withdrawal" -> liveDashboard.withdrawals
                            "ledger" -> liveDashboard.ledger
                            else -> liveDashboard.allFinancialRecords
                        }
                        if (filteredRecords.isEmpty()) {
                            LiveRecordsEmptyCard(
                                title = "No records in this category yet",
                                subtitle = "Tap Sync on your card above to fetch the latest records from skyprosperityclub.com."
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                filteredRecords.forEach { record ->
                                    LiveRecordItemCard(record = record)
                                }
                            }
                        }
                        if (liveDashboard.uplines.isNotEmpty() || liveDashboard.teamMembers.isNotEmpty()) {
                            Text(
                                text = "Network (${liveDashboard.uplines.size} uplines • ${liveDashboard.teamMembers.size} team)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                (liveDashboard.uplines + liveDashboard.teamMembers).take(10).forEach { net ->
                                    LiveRecordItemCard(record = net)
                                }
                            }
                        }
                    }
                }
            }

            // 2. Synced Travel Bookings Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "My SPC Travel Bookings",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${travelBookings.size} synced",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(10.dp))

                if (travelBookings.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.FlightTakeoff,
                                contentDescription = null,
                                tint = CeruleanSky,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = if (profile.membershipVerified) {
                                    "No travel bookings synced from skyprosperityclub.com yet. Tap Sync on your card to check for new itineraries."
                                } else {
                                    "Link your existing skyprosperityclub.com Membership ID to import your confirmed travel bookings and reward-trip quotes."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        travelBookings.forEach { booking ->
                            TravelBookingCard(booking = booking)
                        }
                    }
                }
            }

            // 3. Country & Dynamic Native Language Settings
            item {
                Text(
                    text = uiStrings.countryAndLanguageTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showCountrySheet = true }
                            .testTag("profile_country_picker")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Public, contentDescription = null, tint = ChampagneGold)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${currentCountry.flag} ${currentCountry.name}",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = currentCountry.region,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(Icons.Default.ArrowDropDown, contentDescription = "Change country")
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.5.dp, ChampagneGold),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showLanguageSheet = true }
                            .testTag("profile_language_picker")
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Language, contentDescription = null, tint = ChampagneGold)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeLanguage.displayLabel,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = uiStrings.activeLanguageBanner,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = uiStrings.switchLanguage,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 4. Club Focus Track Selector
            item {
                Text(
                    text = "SPC Focus Track",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InterestTrack.entries.forEach { track ->
                        val selected = track == currentTrack
                        FilterChip(
                            selected = selected,
                            onClick = {
                                onUpdateCountryAndLanguage(currentCountry, activeLanguage, track)
                            },
                            label = { Text(track.defaultLabel) },
                            leadingIcon = if (selected) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null
                        )
                    }
                }
            }

            // 5. Academy Progress Ledger
            item {
                Text(
                    text = uiStrings.coursesDoneLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AcademyCurriculum.modules.forEach { module ->
                            val prog = progressByModule[module.id]
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${module.orderIndex}. ${module.title}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = "Audio ${prog?.audioProgressPercent ?: 0}% • Best Quiz ${prog?.bestQuizScore ?: 0}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (prog?.completed == true) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Completed",
                                        tint = ProsperityEmerald
                                    )
                                } else {
                                    Text(
                                        text = "+${module.xpReward} XP",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ChampagneGold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 6. Sign Out Button
            item {
                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(uiStrings.signOutLabel, style = MaterialTheme.typography.titleSmall)
                }
            }
        }
    }

    if (showLinkDialog) {
        LinkExistingSpcMemberDialog(
            isSyncing = isSyncing,
            onConfirm = { identifier, password ->
                onLinkExistingMember(identifier, password)
                showLinkDialog = false
            },
            onDismiss = { showLinkDialog = false }
        )
    }

    if (showCountrySheet) {
        CountryPickerSheet(
            selectedCountry = currentCountry,
            onSelect = { newCountry ->
                val suggestedLang = CountryLanguageCatalog.findLanguageByCode(newCountry.defaultLanguageCode)
                onUpdateCountryAndLanguage(newCountry, suggestedLang, currentTrack)
            },
            onDismiss = { showCountrySheet = false }
        )
    }

    if (showLanguageSheet) {
        LanguagePickerSheet(
            selectedLanguage = activeLanguage,
            prioritizedCountry = currentCountry,
            onSelect = { newLang ->
                onUpdateCountryAndLanguage(currentCountry, newLang, currentTrack)
            },
            onDismiss = { showLanguageSheet = false }
        )
    }
}

@Composable
private fun TravelBookingCard(booking: TravelBooking) {
    val badgeColor = when (booking.status.lowercase()) {
        "confirmed" -> ProsperityEmerald
        "quoted", "pending" -> ChampagneGold
        "cancelled" -> MaterialTheme.colorScheme.error
        else -> CeruleanSky
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("travel_booking_${booking.bookingId}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = booking.destination,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = badgeColor.copy(alpha = 0.15f),
                    border = BorderStroke(1.dp, badgeColor)
                ) {
                    Text(
                        text = booking.status.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = booking.resortName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${booking.checkInDate} → ${booking.checkOutDate} • ${booking.guestCount} guest(s) • Ref ${booking.bookingCode}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (booking.itineraryNotes.isNotBlank()) {
                Text(
                    text = booking.itineraryNotes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun LinkExistingSpcMemberDialog(
    isSyncing: Boolean,
    onConfirm: (email: String, password: String) -> Unit,
    onDismiss: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Verify skyprosperityclub.com Account") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Verify your skyprosperityclub.com email and password to sync your authoritative Membership ID, digital card, and travel payments without creating a duplicate account.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { if (it.length <= 120) email = it },
                    label = { Text("SPC Registered Email") },
                    leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_link_identifier_input")
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { if (it.length <= 128) password = it },
                    label = { Text("SPC Website Password") },
                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_link_password_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(email.trim(), password) },
                enabled = !isSyncing && email.trim().contains("@") && password.length >= 3,
                modifier = Modifier.testTag("dialog_link_confirm_button")
            ) {
                Text("Verify & Sync")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
