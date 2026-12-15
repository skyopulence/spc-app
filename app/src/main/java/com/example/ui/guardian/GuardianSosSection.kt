package com.example.ui.guardian

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.guardian.GuardianSystemIntents
import com.example.guardian.LocationSnapshot
import com.example.guardian.SosDeliveryStatus
import com.example.guardian.SosExecutionReport
import com.example.guardian.TrustedContact
import com.example.guardian.VerifiedEmergencyCatalog
import com.example.guardian.VerifiedEmergencyDirectoryEntry
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.GuardianAmber
import com.example.ui.theme.GuardianAmberContainer
import com.example.ui.theme.GuardianRoyalGold
import com.example.ui.theme.GuardianRoyalNavy
import com.example.ui.theme.ProsperityEmerald
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WarmGoldGlow

@Composable
fun GuardianSosSection(
    emergencyEntry: VerifiedEmergencyDirectoryEntry,
    isOnline: Boolean,
    locationSnapshot: LocationSnapshot,
    approvedSosContacts: List<TrustedContact>,
    latestReport: SosExecutionReport?,
    onRefreshGps: () -> Unit,
    onTriggerSos: (emergencyType: String, note: String, includeLocation: Boolean, openSms: Boolean) -> Unit
) {
    val context = LocalContext.current
    var selectedType by rememberSaveable { mutableStateOf("medical") }
    var sosNote by rememberSaveable { mutableStateOf("") }
    var includeLocation by rememberSaveable { mutableStateOf(true) }
    var openSmsComposer by rememberSaveable { mutableStateOf(true) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Connectivity & GPS honesty warnings
        if (!isOnline) {
            GuardianWarningBanner(
                icon = Icons.Default.CloudOff,
                title = "Internet Offline — Direct Emergency Call Recommended",
                body = "Cloud emergency logs and AI translation cannot be delivered while offline. Dial local emergency services directly below."
            )
        }
        if (!locationSnapshot.hasCoordinates || locationSnapshot.isInaccurate) {
            GuardianWarningBanner(
                icon = Icons.Default.GpsOff,
                title = if (locationSnapshot.hasCoordinates) "Low GPS Accuracy Warning" else "GPS Location Unavailable",
                body = locationSnapshot.warningMessage
                    ?: "GPS coordinates are unavailable. State your hotel name or street landmark aloud when calling.",
                actionLabel = "Refresh GPS",
                onAction = onRefreshGps
            )
        }

        // Prominent SOS Emergency Assistance Card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = GuardianRoyalNavy,
            border = BorderStroke(1.5.dp, GuardianRoyalGold),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(GuardianRoyalNavy, CoralError.copy(alpha = 0.22f))
                        )
                    )
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = CoralError,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = "Tourist SOS emergency alert",
                                tint = PureWhite
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Tourist Emergency SOS",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite
                        )
                        Text(
                            text = "Verified numbers for ${emergencyEntry.countryName} (${emergencyEntry.countryCode})",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmGoldGlow
                        )
                    }
                }

                // Emergency Type Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "medical" to "Medical",
                        "police" to "Police",
                        "fire" to "Fire",
                        "travel_support" to "SPC Help"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = selectedType == key,
                            onClick = { selectedType = key },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                OutlinedTextField(
                    value = sosNote,
                    onValueChange = { sosNote = it.take(300) },
                    label = { Text("Optional situation note (landmark, room #, injury)", color = WarmGoldGlow) },
                    singleLine = false,
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Attach approximate GPS if available",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PureWhite,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = if (locationSnapshot.hasCoordinates) {
                                "Ready (±${locationSnapshot.accuracyMeters.toInt()}m)"
                            } else {
                                "GPS currently unavailable"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmGoldGlow
                        )
                    }
                    Switch(checked = includeLocation, onCheckedChange = { includeLocation = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Prepare SMS to Trusted Contacts (${approvedSosContacts.size})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PureWhite,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = if (approvedSosContacts.isEmpty()) {
                                "Add trusted contacts in GPS & Maps tab"
                            } else {
                                "Opens your device Messages app so you can confirm sending"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = WarmGoldGlow
                        )
                    }
                    Switch(checked = openSmsComposer, onCheckedChange = { openSmsComposer = it })
                }

                Button(
                    onClick = {
                        onTriggerSos(selectedType, sosNote, includeLocation, openSmsComposer)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CoralError,
                        contentColor = PureWhite
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("guardian_sos_trigger_button")
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "ACTIVATE SOS ASSISTANCE & NOTIFY",
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = "Transparency Notice: Tapping SOS logs your request and opens trusted-contact SMS if chosen. It does NOT automatically dispatch emergency responders — use the verified emergency call buttons below to dial directly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PureWhite.copy(alpha = 0.85f)
                )
            }
        }

        // Accurate Delivery Status Report
        if (latestReport != null) {
            val isFailure = latestReport.overallStatus == SosDeliveryStatus.FAILED_OFFLINE
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (isFailure) CoralContainer else GuardianAmberContainer,
                border = BorderStroke(1.dp, if (isFailure) CoralError else GuardianAmber),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("guardian_sos_delivery_report")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "SOS Delivery Status: ${latestReport.overallStatus.displayLabel}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isFailure) CoralError else GuardianRoyalNavy
                    )
                    Text(
                        text = latestReport.disclaimer,
                        style = MaterialTheme.typography.bodySmall,
                        color = GuardianRoyalNavy
                    )
                    if (latestReport.locationWarning != null) {
                        Text(
                            text = "Location Note: ${latestReport.locationWarning}",
                            style = MaterialTheme.typography.bodySmall,
                            color = CoralError
                        )
                    }
                    latestReport.contactStatuses.forEach { cs ->
                        Text(
                            text = "• ${cs.contactName} (${cs.phoneNumber}): ${cs.status}",
                            style = MaterialTheme.typography.bodySmall,
                            color = GuardianRoyalNavy
                        )
                    }
                }
            }
        }

        // Verified Country-Specific Emergency Dialer Cards
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, GuardianRoyalGold.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Verified, contentDescription = null, tint = ProsperityEmerald)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Verified Emergency Numbers — ${emergencyEntry.countryName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = emergencyEntry.verificationSource,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                EmergencyDialRow(
                    icon = Icons.Default.LocalPolice,
                    label = "Police Emergency",
                    number = emergencyEntry.policeNumber,
                    onDial = { GuardianSystemIntents.openEmergencyDialer(context, emergencyEntry.policeNumber) }
                )
                EmergencyDialRow(
                    icon = Icons.Default.LocalHospital,
                    label = "Ambulance / Medical",
                    number = emergencyEntry.ambulanceNumber,
                    onDial = { GuardianSystemIntents.openEmergencyDialer(context, emergencyEntry.ambulanceNumber) }
                )
                EmergencyDialRow(
                    icon = Icons.Default.Warning,
                    label = "Fire Brigade",
                    number = emergencyEntry.fireNumber,
                    onDial = { GuardianSystemIntents.openEmergencyDialer(context, emergencyEntry.fireNumber) }
                )
                EmergencyDialRow(
                    icon = Icons.Default.Shield,
                    label = "Tourist Police / Visitor Helpline",
                    number = emergencyEntry.touristPoliceNumber,
                    onDial = { GuardianSystemIntents.openEmergencyDialer(context, emergencyEntry.touristPoliceNumber) }
                )
            }
        }

        // SPC Support Contact Details
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, GuardianRoyalGold.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.SupportAgent, contentDescription = null, tint = GuardianRoyalNavy)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "SPC Member Support Desk",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = VerifiedEmergencyCatalog.SPC_SUPPORT_NOTE,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Portal: ${VerifiedEmergencyCatalog.SPC_WEBSITE_URL}\nEmail: ${VerifiedEmergencyCatalog.SPC_SUPPORT_EMAIL}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
                OutlinedButton(
                    onClick = {
                        GuardianSystemIntents.openWebsiteUrl(context, VerifiedEmergencyCatalog.SPC_WEBSITE_URL)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Default.OpenInBrowser, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Open skyprosperityclub.com Support Portal")
                }
            }
        }
    }
}

@Composable
private fun EmergencyDialRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    number: String,
    onDial: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(icon, contentDescription = null, tint = GuardianRoyalNavy, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = number,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = CoralError
                    )
                }
            }
            Button(
                onClick = onDial,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GuardianRoyalNavy,
                    contentColor = WarmGoldGlow
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Default.Call, contentDescription = "Dial $label", modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Call")
            }
        }
    }
}

@Composable
fun GuardianWarningBanner(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = GuardianAmberContainer,
        border = BorderStroke(1.dp, GuardianAmber),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = GuardianAmber, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = GuardianRoyalNavy
                )
            }
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = GuardianRoyalNavy
            )
            if (actionLabel != null && onAction != null) {
                OutlinedButton(
                    onClick = onAction,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun ProvenanceBadge(isVerified: Boolean) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (isVerified) EmeraldContainer else GuardianAmberContainer,
        border = BorderStroke(1.dp, if (isVerified) ProsperityEmerald else GuardianAmber)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isVerified) Icons.Default.Verified else Icons.Default.Info,
                contentDescription = null,
                tint = if (isVerified) ProsperityEmerald else GuardianAmber,
                modifier = Modifier.size(14.dp)
            )
            Spacer(Modifier.width(4.dp))
            Text(
                text = if (isVerified) "VERIFIED OFFICIAL" else "AI-GENERATED SUGGESTION",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = GuardianRoyalNavy
            )
        }
    }
}
