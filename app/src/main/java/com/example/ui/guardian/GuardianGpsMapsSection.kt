package com.example.ui.guardian

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.ShareLocation
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.guardian.GpsSignalQuality
import com.example.guardian.GuardianConsentSettings
import com.example.guardian.GuardianSystemIntents
import com.example.guardian.LocationShareSession
import com.example.guardian.LocationSnapshot
import com.example.guardian.SavedPlace
import com.example.guardian.SavedPlaceType
import com.example.guardian.TrustedContact
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralError
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.GuardianRoyalGold
import com.example.ui.theme.GuardianRoyalNavy
import com.example.ui.theme.ProsperityEmerald
import com.example.ui.theme.PureWhite
import com.example.ui.theme.WarmGoldGlow
import java.util.Locale

@Composable
fun GuardianGpsMapsSection(
    locationSnapshot: LocationSnapshot,
    isFetchingLocation: Boolean,
    consent: GuardianConsentSettings,
    activeShare: LocationShareSession?,
    trustedContacts: List<TrustedContact>,
    savedPlaces: List<SavedPlace>,
    onLocationPermissionResult: (Boolean) -> Unit,
    onRefreshLocation: () -> Unit,
    onUpdateConsent: (GuardianConsentSettings) -> Unit,
    onStartLocationShare: (durationMinutes: Int, label: String) -> Unit,
    onRevokeLocationShare: () -> Unit,
    onAddTrustedContact: (String, String, String, String, String, Boolean, Boolean) -> Unit,
    onRemoveTrustedContact: (String) -> Unit,
    onSavePlace: (String, String, SavedPlaceType, String) -> Unit,
    onDeletePlace: (String) -> Unit
) {
    val context = LocalContext.current

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        onLocationPermissionResult(granted)
    }

    var selectedDurationMin by rememberSaveable { mutableIntStateOf(30) }
    var shareLabel by rememberSaveable { mutableStateOf("Evening Hotel Return") }

    // Add trusted contact form
    var showAddContact by rememberSaveable { mutableStateOf(false) }
    var contactName by rememberSaveable { mutableStateOf("") }
    var contactRel by rememberSaveable { mutableStateOf("Family") }
    var contactPhone by rememberSaveable { mutableStateOf("") }
    var contactEmail by rememberSaveable { mutableStateOf("") }
    var approveLoc by rememberSaveable { mutableStateOf(true) }
    var approveSos by rememberSaveable { mutableStateOf(true) }

    // Add saved place form
    var showAddPlace by rememberSaveable { mutableStateOf(false) }
    var placeName by rememberSaveable { mutableStateOf("") }
    var placeAddress by rememberSaveable { mutableStateOf("") }
    var placeNotes by rememberSaveable { mutableStateOf("") }
    var placeType by rememberSaveable { mutableStateOf(SavedPlaceType.HOTEL) }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. Live Foreground GPS & User-Initiated Google Maps Card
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
                        Icon(Icons.Default.MyLocation, contentDescription = null, tint = GuardianRoyalGold)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "GPS & Google Maps Navigation",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = PureWhite
                            )
                            Text(
                                text = "Foreground only • Zero hidden tracking",
                                style = MaterialTheme.typography.labelSmall,
                                color = WarmGoldGlow
                            )
                        }
                    }
                }

                if (locationSnapshot.hasCoordinates) {
                    Text(
                        text = String.format(
                            Locale.US,
                            "Current Coordinates: %.5f, %.5f (±%.0f m)",
                            locationSnapshot.latitude,
                            locationSnapshot.longitude,
                            locationSnapshot.accuracyMeters
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = PureWhite,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (locationSnapshot.warningMessage != null) {
                    Text(
                        text = locationSnapshot.warningMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = WarmGoldGlow
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            if (locationSnapshot.signalQuality == GpsSignalQuality.PERMISSION_DENIED) {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                        Manifest.permission.ACCESS_FINE_LOCATION
                                    )
                                )
                            } else {
                                onRefreshLocation()
                            }
                        },
                        enabled = !isFetchingLocation,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GuardianRoyalGold,
                            contentColor = GuardianRoyalNavy
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("guardian_refresh_gps_button")
                    ) {
                        if (isFetchingLocation) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = GuardianRoyalNavy
                            )
                        } else {
                            Icon(Icons.Default.GpsFixed, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (locationSnapshot.signalQuality == GpsSignalQuality.PERMISSION_DENIED) {
                                    "Allow GPS"
                                } else {
                                    "Refresh GPS"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            GuardianSystemIntents.openGoogleMapsNavigation(
                                context = context,
                                label = "My Current Location",
                                latitude = if (locationSnapshot.hasCoordinates) locationSnapshot.latitude else null,
                                longitude = if (locationSnapshot.hasCoordinates) locationSnapshot.longitude else null
                            )
                        },
                        border = BorderStroke(1.dp, GuardianRoyalGold),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = WarmGoldGlow),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("guardian_open_maps_button")
                    ) {
                        Icon(Icons.Default.Directions, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Maps")
                    }
                }
            }
        }

        // 2. Active Location Sharing Banner (Highly Visible + Instant Revocation)
        val isShareActiveNow = activeShare?.isCurrentlyValid() == true
        if (isShareActiveNow && activeShare != null) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = EmeraldContainer,
                border = BorderStroke(1.5.dp, ProsperityEmerald),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("guardian_active_share_banner")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.ShareLocation, contentDescription = null, tint = ProsperityEmerald)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "LIVE LOCATION SHARING ACTIVE (${activeShare.remainingMinutes()}m left)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = GuardianRoyalNavy
                        )
                    }
                    Text(
                        text = "Shared strictly with approved contacts: ${activeShare.approvedContactNames.joinToString(", ")}. Automatically expires and stops.",
                        style = MaterialTheme.typography.bodySmall,
                        color = GuardianRoyalNavy
                    )
                    Button(
                        onClick = onRevokeLocationShare,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CoralError,
                            contentColor = PureWhite
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("guardian_revoke_share_button")
                    ) {
                        Icon(Icons.Default.StopCircle, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Stop Sharing Immediately", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 3. Opt-In Time-Limited Location Sharing Controls (OFF by default)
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Optional Time-Limited Location Sharing",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Disabled by default. Only individually approved trusted contacts can view until automatic expiration.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = consent.locationSharingConsent,
                        onCheckedChange = { enabled ->
                            onUpdateConsent(consent.copy(locationSharingConsent = enabled))
                        },
                        modifier = Modifier.testTag("guardian_location_consent_switch")
                    )
                }

                if (consent.locationSharingConsent) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(15, 30, 60, 120).forEach { mins ->
                            FilterChip(
                                selected = selectedDurationMin == mins,
                                onClick = { selectedDurationMin = mins },
                                label = { Text("${mins}m") },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = shareLabel,
                        onValueChange = { shareLabel = it.take(100) },
                        label = { Text("Trip / Check-in Label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = { onStartLocationShare(selectedDurationMin, shareLabel) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = GuardianRoyalNavy,
                            contentColor = WarmGoldGlow
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("guardian_start_share_button")
                    ) {
                        Icon(Icons.Default.ShareLocation, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Start ${selectedDurationMin}-Min Share with Approved Contacts")
                    }
                }
            }
        }

        // 4. Individually Approved Trusted Contacts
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Approved Trusted Contacts (${trustedContacts.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(
                        onClick = { showAddContact = !showAddContact },
                        shape = RoundedCornerShape(50)
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (showAddContact) "Close" else "Add")
                    }
                }

                if (showAddContact) {
                    OutlinedTextField(
                        value = contactName,
                        onValueChange = { contactName = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = contactPhone,
                        onValueChange = { contactPhone = it },
                        label = { Text("Mobile Phone (with country code)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = contactRel,
                        onValueChange = { contactRel = it },
                        label = { Text("Relationship (Family, Tour Leader, Friend)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = contactEmail,
                        onValueChange = { contactEmail = it },
                        label = { Text("Email (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Approve for time-limited location sharing", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = approveLoc, onCheckedChange = { approveLoc = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Approve for SOS emergency alerts", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = approveSos, onCheckedChange = { approveSos = it })
                    }
                    Button(
                        onClick = {
                            onAddTrustedContact(contactName, contactRel, contactPhone, contactEmail, "", approveLoc, approveSos)
                            contactName = ""
                            contactPhone = ""
                            contactEmail = ""
                            showAddContact = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GuardianRoyalNavy, contentColor = PureWhite),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Save Trusted Contact")
                    }
                }

                if (trustedContacts.isEmpty()) {
                    Text(
                        text = "No trusted contacts added yet. Add family members or your tour companion to enable SOS SMS preparation and opt-in location sharing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    trustedContacts.forEach { c ->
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
                                    Text("${c.name} (${c.relationship})", fontWeight = FontWeight.SemiBold)
                                    Text(c.phoneNumber, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text = buildString {
                                            if (c.approvedForSos) append("SOS Approved")
                                            if (c.approvedForSos && c.approvedForLocation) append(" • ")
                                            if (c.approvedForLocation) append("Location Approved")
                                        }.ifBlank { "No permissions enabled" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ProsperityEmerald
                                    )
                                }
                                IconButton(onClick = { onRemoveTrustedContact(c.contactId) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove ${c.name}", tint = CoralError)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Saved Hotels, Tourist Destinations & Itinerary Meeting Points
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Saved Hotels & Meeting Points (${savedPlaces.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(
                        onClick = { showAddPlace = !showAddPlace },
                        shape = RoundedCornerShape(50)
                    ) {
                        Icon(Icons.Default.AddLocationAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (showAddPlace) "Close" else "Save Place")
                    }
                }

                if (showAddPlace) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SavedPlaceType.entries.forEach { t ->
                            FilterChip(
                                selected = placeType == t,
                                onClick = { placeType = t },
                                label = { Text(t.label, maxLines = 1) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = placeName,
                        onValueChange = { placeName = it },
                        label = { Text("Hotel / Destination / Meeting Point Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = placeAddress,
                        onValueChange = { placeAddress = it },
                        label = { Text("Full Street Address") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = placeNotes,
                        onValueChange = { placeNotes = it },
                        label = { Text("Notes (check-in desk, gate, local landmark)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSavePlace(placeName, placeAddress, placeType, placeNotes)
                            placeName = ""
                            placeAddress = ""
                            placeNotes = ""
                            showAddPlace = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GuardianRoyalNavy, contentColor = PureWhite),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Save for Maps & Offline Access")
                    }
                }

                savedPlaces.forEach { place ->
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
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (place.type == SavedPlaceType.HOTEL) Icons.Default.Hotel else Icons.Default.Place,
                                        contentDescription = null,
                                        tint = GuardianRoyalNavy,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(place.name, fontWeight = FontWeight.Bold)
                                }
                                Text(place.address, style = MaterialTheme.typography.bodySmall)
                                if (place.notes.isNotBlank()) {
                                    Text(
                                        place.notes,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row {
                                IconButton(
                                    onClick = {
                                        GuardianSystemIntents.openGoogleMapsNavigation(
                                            context = context,
                                            label = place.name,
                                            address = place.address,
                                            latitude = place.latitude,
                                            longitude = place.longitude
                                        )
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Default.Directions, contentDescription = "Navigate to ${place.name}", tint = GuardianRoyalNavy)
                                }
                                IconButton(
                                    onClick = { onDeletePlace(place.id) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete ${place.name}", tint = CoralError)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
