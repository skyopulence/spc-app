package com.example.ui.guardian

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.LanguageOption
import com.example.guardian.GroupItineraryRecord
import com.example.guardian.GuardianAiUiState
import com.example.guardian.GuardianSystemIntents
import com.example.guardian.LocationSnapshot
import com.example.guardian.OfficialTravelAdvisory
import com.example.guardian.OfflineSafetyKitState
import com.example.guardian.SupportRequestTicket
import com.example.guardian.TravelAssistantGuidance
import com.example.guardian.VerifiedEmergencyDirectoryEntry
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.GuardianRoyalGold
import com.example.ui.theme.GuardianRoyalNavy
import com.example.ui.theme.ProsperityEmerald
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WarmGoldGlow

@Composable
fun GuardianSmartAssistantSection(
    countryName: String,
    activeLanguage: LanguageOption,
    isOnline: Boolean,
    officialAdvisories: List<OfficialTravelAdvisory>,
    groupItineraries: List<GroupItineraryRecord>,
    assistantState: GuardianAiUiState<TravelAssistantGuidance>,
    onAskAssistant: (String) -> Unit
) {
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. VERIFIED OFFICIAL ADVISORIES & GROUP ITINERARIES
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.2.dp, ProsperityEmerald.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Official Travel Advisories",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    ProvenanceBadge(isVerified = true)
                }

                if (officialAdvisories.isEmpty()) {
                    Text(
                        text = "No active verified advisories for $countryName. Always verify local government guidance prior to travel.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    officialAdvisories.forEach { adv ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = EmeraldContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(adv.title, fontWeight = FontWeight.Bold, color = GuardianRoyalNavy)
                                Text(adv.summary, style = MaterialTheme.typography.bodySmall, color = GuardianRoyalNavy)
                                Text(
                                    text = "Source: ${adv.sourceLabel} • Level: ${adv.severity.uppercase()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ProsperityEmerald
                                )
                            }
                        }
                    }
                }

                if (groupItineraries.isNotEmpty()) {
                    Text(
                        text = "Verified SPC Group Meeting Points",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    groupItineraries.forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, fontWeight = FontWeight.Bold)
                                    Text("${item.meetingPointName} • ${item.scheduleTime}", style = MaterialTheme.typography.bodySmall)
                                    Text(item.meetingAddress, style = MaterialTheme.typography.labelSmall)
                                }
                                IconButton(
                                    onClick = {
                                        GuardianSystemIntents.openGoogleMapsNavigation(
                                            context = context,
                                            label = item.meetingPointName,
                                            address = item.meetingAddress
                                        )
                                    }
                                ) {
                                    Icon(Icons.Default.Directions, contentDescription = "Navigate to meeting point", tint = GuardianRoyalNavy)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. AI SMART TRAVEL ASSISTANT (Explicitly distinguished as AI-Generated Suggestion)
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = GuardianRoyalNavy,
            border = BorderStroke(1.5.dp, GuardianRoyalGold),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = GuardianRoyalGold)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Smart Travel Assistant",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite
                        )
                    }
                    ProvenanceBadge(isVerified = false)
                }

                Text(
                    text = "Ask for personalized itinerary tips, cultural etiquette, currency norms, and safe local transport in $countryName (replied in ${activeLanguage.englishName}).",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarmGoldGlow
                )

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it.take(400) },
                    label = { Text("Ask about $countryName travel, etiquette, currency, transport...", color = WarmGoldGlow) },
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = { onAskAssistant(query) },
                    enabled = assistantState !is GuardianAiUiState.Loading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GuardianRoyalGold,
                        contentColor = GuardianRoyalNavy
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("guardian_ask_assistant_button")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Get AI Travel Guidance", fontWeight = FontWeight.Bold)
                }
            }
        }

        when (assistantState) {
            is GuardianAiUiState.Loading -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = GuardianRoyalGold)
                    Spacer(Modifier.width(10.dp))
                    Text("Generating AI travel guidance for $countryName...")
                }
            }
            is GuardianAiUiState.Error -> {
                GuardianWarningBanner(
                    icon = Icons.Default.AutoAwesome,
                    title = if (!isOnline) "Offline Mode" else "Assistant Unavailable",
                    body = assistantState.message
                )
            }
            is GuardianAiUiState.Success -> {
                val g = assistantState.data
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.2.dp, GuardianRoyalGold),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${g.destinationCountry} Guidance",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            ProvenanceBadge(isVerified = false)
                        }
                        if (g.itineraryTips.isNotEmpty()) {
                            Text("Itinerary & Destination Suggestions", fontWeight = FontWeight.Bold)
                            g.itineraryTips.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                        }
                        if (g.culturalEtiquette.isNotEmpty()) {
                            Text("Local Cultural Etiquette", fontWeight = FontWeight.Bold)
                            g.culturalEtiquette.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                        }
                        if (g.currencyAndPayments.isNotBlank()) {
                            Text("Currency & Payments", fontWeight = FontWeight.Bold)
                            Text(g.currencyAndPayments, style = MaterialTheme.typography.bodySmall)
                        }
                        if (g.localTransportTips.isNotEmpty()) {
                            Text("Local Transport Assistance", fontWeight = FontWeight.Bold)
                            g.localTransportTips.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
                        }
                        if (g.safetyReminder.isNotBlank()) {
                            Text(
                                text = "AI Safety Note: ${g.safetyReminder}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            GuardianAiUiState.Idle -> Unit
        }
    }
}

@Composable
fun GuardianOfflineKitSection(
    kit: OfflineSafetyKitState,
    emergencyEntry: VerifiedEmergencyDirectoryEntry,
    isOnline: Boolean,
    locationSnapshot: LocationSnapshot,
    onSpeakText: (String, String) -> Unit,
    onDeletePhrase: (String) -> Unit
) {
    val context = LocalContext.current

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (!isOnline) {
            GuardianWarningBanner(
                icon = Icons.Default.CloudOff,
                title = "You Are Offline — Offline Safety Kit Active",
                body = "Your saved hotel addresses, verified emergency numbers, and survival phrases below remain available without internet."
            )
        }
        if (!locationSnapshot.hasCoordinates) {
            GuardianWarningBanner(
                icon = Icons.Default.GpsOff,
                title = "GPS Currently Unavailable",
                body = locationSnapshot.warningMessage ?: "Show your saved hotel card or phrase card below to local staff."
            )
        }

        // Offline Verified Emergency Quick Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = GuardianRoyalNavy,
            border = BorderStroke(1.5.dp, GuardianRoyalGold),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.OfflinePin, contentDescription = null, tint = GuardianRoyalGold)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Offline Emergency Vault (${emergencyEntry.countryName})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite
                    )
                }
                Text(
                    text = "Police: ${emergencyEntry.policeNumber}  •  Ambulance: ${emergencyEntry.ambulanceNumber}  •  Fire: ${emergencyEntry.fireNumber}  •  Tourist Police: ${emergencyEntry.touristPoliceNumber}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WarmGoldGlow,
                    fontWeight = FontWeight.SemiBold
                )
                Button(
                    onClick = { GuardianSystemIntents.openEmergencyDialer(context, emergencyEntry.policeNumber) },
                    colors = ButtonDefaults.buttonColors(containerColor = GuardianRoyalGold, contentColor = GuardianRoyalNavy),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.Default.Call, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Dial Local Emergency (${emergencyEntry.policeNumber})", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Saved Offline Hotel & Meeting Addresses
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, GuardianRoyalGold.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Saved Hotels & Itinerary Addresses (${kit.savedPlaces.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                kit.savedPlaces.forEach { place ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${place.name} (${place.type.label})", fontWeight = FontWeight.Bold)
                                Text(place.address, style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(
                                onClick = {
                                    GuardianSystemIntents.openGoogleMapsNavigation(
                                        context = context,
                                        label = place.name,
                                        address = place.address
                                    )
                                }
                            ) {
                                Icon(Icons.Default.Directions, contentDescription = "Open in Maps", tint = GuardianRoyalNavy)
                            }
                        }
                    }
                }
            }
        }

        // Offline Essential Translated Survival Phrases
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, GuardianRoyalGold.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Essential Translated Phrases Offline (${kit.savedPhrases.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                kit.savedPhrases.forEach { phrase ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${phrase.category} • ${phrase.languageName}", style = MaterialTheme.typography.labelSmall, color = ProsperityEmerald)
                                Text(phrase.translatedText, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(phrase.englishText, style = MaterialTheme.typography.bodySmall)
                                if (phrase.pronunciationHint.isNotBlank()) {
                                    Text("Say: ${phrase.pronunciationHint}", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Row {
                                IconButton(
                                    onClick = { onSpeakText(phrase.translatedText, phrase.languageCode) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Speak phrase", tint = GuardianRoyalNavy)
                                }
                                IconButton(
                                    onClick = { onDeletePhrase(phrase.id) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete phrase", tint = CoralError)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Local Privacy & Consent Audit Log
        if (kit.localAuditEntries.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Privacy & Safety Audit Trail (Recent)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    kit.localAuditEntries.take(6).forEach { entry ->
                        Text("• $entry", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
fun GuardianSupportAdminSection(
    countryCode: String,
    isVerifiedSupportPersonnel: Boolean,
    supportTickets: List<SupportRequestTicket>,
    onSubmitSupportRequest: (subject: String, details: String, urgent: Boolean) -> Unit,
    onPublishOfficialAdvisory: (countryCode: String, title: String, summary: String, severity: String) -> Unit
) {
    var ticketSubject by rememberSaveable { mutableStateOf("") }
    var ticketDetails by rememberSaveable { mutableStateOf("") }
    var ticketUrgent by rememberSaveable { mutableStateOf(false) }

    var advTitle by rememberSaveable { mutableStateOf("") }
    var advSummary by rememberSaveable { mutableStateOf("") }
    var advSeverity by rememberSaveable { mutableStateOf("info") }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Member Support Request Form
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, GuardianRoyalGold.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.SupportAgent, contentDescription = null, tint = GuardianRoyalNavy)
                    Spacer(Modifier.width(8.dp))
                    Text("SPC Travel Support Request", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                OutlinedTextField(
                    value = ticketSubject,
                    onValueChange = { ticketSubject = it.take(120) },
                    label = { Text("Subject (Hotel transfer, itinerary change, lost card)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = ticketDetails,
                    onValueChange = { ticketDetails = it.take(800) },
                    label = { Text("Describe how authorized SPC Support can assist you") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Mark as urgent travel support", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = ticketUrgent, onCheckedChange = { ticketUrgent = it })
                }
                Button(
                    onClick = {
                        onSubmitSupportRequest(ticketSubject, ticketDetails, ticketUrgent)
                        ticketSubject = ""
                        ticketDetails = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GuardianRoyalNavy, contentColor = WarmGoldGlow),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Submit to SPC Support Desk", fontWeight = FontWeight.Bold)
                }

                if (supportTickets.isNotEmpty()) {
                    Text("Your Recent Support Tickets (${supportTickets.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    supportTickets.take(4).forEach { t ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("${t.subject} [${t.status.uppercase()}]", fontWeight = FontWeight.SemiBold)
                                Text(t.details, style = MaterialTheme.typography.bodySmall)
                                if (t.supportNote.isNotBlank()) {
                                    Text("Support Reply: ${t.supportNote}", style = MaterialTheme.typography.labelSmall, color = ProsperityEmerald)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Authorized Personnel Administration Console (Server-verified /support_roles/{uid})
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = GuardianRoyalNavy,
            border = BorderStroke(1.5.dp, GuardianRoyalGold),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("guardian_admin_console_card")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (isVerifiedSupportPersonnel) Icons.Default.AdminPanelSettings else Icons.Default.Lock,
                        contentDescription = null,
                        tint = GuardianRoyalGold
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Authorized Support Administration",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite
                        )
                        Text(
                            text = if (isVerifiedSupportPersonnel) {
                                "Server-verified SPC Support Personnel"
                            } else {
                                "Restricted — Server-verified support role required"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = WarmGoldGlow
                        )
                    }
                }

                if (!isVerifiedSupportPersonnel) {
                    Text(
                        text = "Access to emergency directory updates, official travel advisories, and community moderation is enforced server-side via Firestore /support_roles. Unrestricted tourist location surveillance is strictly disabled at the database rules layer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PureWhite.copy(alpha = 0.85f)
                    )
                } else {
                    Text(
                        text = "Publish Verified Official Travel Advisory ($countryCode)",
                        style = MaterialTheme.typography.titleSmall,
                        color = WarmGoldGlow,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("info" to "Info", "caution" to "Caution", "high_alert" to "High Alert").forEach { (k, label) ->
                            FilterChip(
                                selected = advSeverity == k,
                                onClick = { advSeverity = k },
                                label = { Text(label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = advTitle,
                        onValueChange = { advTitle = it.take(120) },
                        label = { Text("Official Advisory Title", color = WarmGoldGlow) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = advSummary,
                        onValueChange = { advSummary = it.take(600) },
                        label = { Text("Verified Guidance Summary", color = WarmGoldGlow) },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onPublishOfficialAdvisory(countryCode, advTitle, advSummary, advSeverity)
                            advTitle = ""
                            advSummary = ""
                        },
                        enabled = advTitle.isNotBlank() && advSummary.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = GuardianRoyalGold, contentColor = GuardianRoyalNavy),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Publish Official Advisory", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
