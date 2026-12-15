package com.example.guardian

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CountryLanguageCatalog
import com.example.data.LanguageOption
import com.example.data.QuickTranslationResult
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Pure domain policies for SKY Travel Guardian (tested directly in Robolectric/JUnit).
 */
object GuardianSafetyPolicies {

    fun buildSosDeliveryReport(
        alertId: String,
        emergencyType: String,
        countryCode: String,
        isOnline: Boolean,
        cloudLoggedSuccess: Boolean,
        smsComposerOpened: Boolean,
        approvedSosContacts: List<TrustedContact>,
        location: LocationSnapshot?,
        includeLocation: Boolean
    ): SosExecutionReport {
        val hasValidLoc = includeLocation && location?.hasCoordinates == true
        val locWarning = when {
            !includeLocation -> "Location was excluded per member choice."
            location == null || !location.hasCoordinates ->
                location?.warningMessage ?: "GPS coordinates unavailable; share your street or hotel landmark manually."
            location.isInaccurate -> location.warningMessage
            else -> null
        }

        val overall = when {
            !isOnline && !smsComposerOpened -> SosDeliveryStatus.FAILED_OFFLINE
            smsComposerOpened && !cloudLoggedSuccess -> SosDeliveryStatus.SMS_PREPARED
            cloudLoggedSuccess -> SosDeliveryStatus.LOGGED_CLOUD
            else -> SosDeliveryStatus.FAILED_OFFLINE
        }

        val contactStatuses = if (approvedSosContacts.isEmpty()) {
            emptyList()
        } else {
            approvedSosContacts.map { contact ->
                when {
                    smsComposerOpened -> TrustedContactDeliveryStatus(
                        contactName = contact.name,
                        phoneNumber = contact.phoneNumber,
                        status = "SMS composer opened — tap Send in your Messages app to deliver",
                        delivered = false
                    )
                    !isOnline -> TrustedContactDeliveryStatus(
                        contactName = contact.name,
                        phoneNumber = contact.phoneNumber,
                        status = "Not delivered (offline) — call or SMS directly",
                        delivered = false
                    )
                    cloudLoggedSuccess -> TrustedContactDeliveryStatus(
                        contactName = contact.name,
                        phoneNumber = contact.phoneNumber,
                        status = "Recorded in SPC cloud alert log — confirm via phone/SMS",
                        delivered = false
                    )
                    else -> TrustedContactDeliveryStatus(
                        contactName = contact.name,
                        phoneNumber = contact.phoneNumber,
                        status = "Delivery failed — call or SMS directly",
                        delivered = false
                    )
                }
            }
        }

        val disclaimer =
            "Important: SKY Travel Guardian does NOT dispatch police, ambulance, or fire services. " +
                "No emergency unit has been dispatched by this app. Tap a verified local emergency number below to call directly."

        return SosExecutionReport(
            alertId = alertId,
            emergencyType = emergencyType,
            countryCode = countryCode,
            overallStatus = overall,
            disclaimer = disclaimer,
            contactStatuses = contactStatuses,
            locationIncluded = hasValidLoc,
            locationWarning = locWarning
        )
    }

    fun filterCommunityPostsForSafety(
        posts: List<GuardianCommunityPost>,
        blockedUserIds: Set<String>,
        minorSafetyRestricted: Boolean
    ): List<GuardianCommunityPost> {
        return posts.filter { post ->
            post.moderationStatus != "removed" &&
                post.senderId !in blockedUserIds &&
                (!minorSafetyRestricted || post.ageAppropriateOnly || post.senderRole == "verified_support")
        }
    }

    fun formatSosSmsBody(
        memberName: String,
        membershipId: String,
        emergencyType: String,
        countryCode: String,
        note: String,
        location: LocationSnapshot?,
        includeLocation: Boolean
    ): String = buildString {
        append("SKY Travel Guardian SOS Alert — ")
        append(memberName.ifBlank { "SPC Member" })
        if (membershipId.isNotBlank()) append(" ($membershipId)")
        append("\nType: ${emergencyType.uppercase(Locale.US)} | Country: $countryCode")
        if (note.isNotBlank()) append("\nNote: $note")
        if (includeLocation && location?.hasCoordinates == true) {
            append(
                String.format(
                    Locale.US,
                    "\nApprox GPS (±%.0fm): https://maps.google.com/?q=%.6f,%.6f",
                    location.accuracyMeters,
                    location.latitude,
                    location.longitude
                )
            )
            if (location.isInaccurate) {
                append(" [Low GPS accuracy]")
            }
        } else {
            append("\nGPS: Unavailable or not attached.")
        }
        append("\nPlease contact me immediately to confirm I am safe.")
    }
}

sealed interface GuardianAiUiState<out T> {
    data object Idle : GuardianAiUiState<Nothing>
    data object Loading : GuardianAiUiState<Nothing>
    data class Success<T>(val data: T) : GuardianAiUiState<T>
    data class Error(val message: String) : GuardianAiUiState<Nothing>
}

class GuardianViewModel(
    private val offlineStore: OfflineSafetyKitStore,
    private val locationHelper: GuardianLocationHelper,
    private val connectivityMonitor: GuardianConnectivityMonitor,
    private val aiService: GuardianAiService,
    private val firestoreRepository: GuardianFirestoreRepository,
    val memberDisplayName: String,
    val membershipId: String,
    val initialCountryCode: String,
    val websiteIsAdmin: Boolean = false
) : ViewModel() {

    val offlineKit: StateFlow<OfflineSafetyKitState> = offlineStore.state
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OfflineSafetyKitState(selectedCountryCode = initialCountryCode))

    val isOnline: StateFlow<Boolean> = connectivityMonitor.observeOnlineStatus()
        .catch { emit(false) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), connectivityMonitor.isOnlineNow())

    private val _locationSnapshot = MutableStateFlow(
        LocationSnapshot(
            signalQuality = if (locationHelper.hasForegroundLocationPermission()) {
                GpsSignalQuality.UNAVAILABLE
            } else {
                GpsSignalQuality.PERMISSION_DENIED
            },
            warningMessage = if (locationHelper.hasForegroundLocationPermission()) {
                "Tap Refresh GPS to fetch your current position when you want to navigate or share."
            } else {
                "Location access is off. Grant foreground location permission when you want GPS navigation."
            }
        )
    )
    val locationSnapshot: StateFlow<LocationSnapshot> = _locationSnapshot.asStateFlow()

    private val _isFetchingLocation = MutableStateFlow(false)
    val isFetchingLocation: StateFlow<Boolean> = _isFetchingLocation.asStateFlow()

    private val _activeLocationShare = MutableStateFlow<LocationShareSession?>(null)
    val activeLocationShare: StateFlow<LocationShareSession?> = _activeLocationShare.asStateFlow()

    private val _latestSosReport = MutableStateFlow<SosExecutionReport?>(null)
    val latestSosReport: StateFlow<SosExecutionReport?> = _latestSosReport.asStateFlow()

    private val _translatorState = MutableStateFlow<GuardianAiUiState<QuickTranslationResult>>(GuardianAiUiState.Idle)
    val translatorState: StateFlow<GuardianAiUiState<QuickTranslationResult>> = _translatorState.asStateFlow()

    private val _assistantState = MutableStateFlow<GuardianAiUiState<TravelAssistantGuidance>>(GuardianAiUiState.Idle)
    val assistantState: StateFlow<GuardianAiUiState<TravelAssistantGuidance>> = _assistantState.asStateFlow()

    private val _communityPosts = MutableStateFlow<List<GuardianCommunityPost>>(emptyList())
    val communityPosts: StateFlow<List<GuardianCommunityPost>> = _communityPosts.asStateFlow()

    private val _translatedPostMap = MutableStateFlow<Map<String, String>>(emptyMap())
    val translatedPostMap: StateFlow<Map<String, String>> = _translatedPostMap.asStateFlow()

    private val _isTranslatingPosts = MutableStateFlow(false)
    val isTranslatingPosts: StateFlow<Boolean> = _isTranslatingPosts.asStateFlow()

    private val _officialAdvisories = MutableStateFlow<List<OfficialTravelAdvisory>>(VerifiedEmergencyCatalog.baselineAdvisories)
    val officialAdvisories: StateFlow<List<OfficialTravelAdvisory>> = _officialAdvisories.asStateFlow()

    private val _groupItineraries = MutableStateFlow<List<GroupItineraryRecord>>(VerifiedEmergencyCatalog.baselineGroupItineraries)
    val groupItineraries: StateFlow<List<GroupItineraryRecord>> = _groupItineraries.asStateFlow()

    private val _supportTickets = MutableStateFlow<List<SupportRequestTicket>>(emptyList())
    val supportTickets: StateFlow<List<SupportRequestTicket>> = _supportTickets.asStateFlow()

    private val _isVerifiedSupportPersonnel = MutableStateFlow(false)
    val isVerifiedSupportPersonnel: StateFlow<Boolean> = _isVerifiedSupportPersonnel.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private var communityObserverJob: kotlinx.coroutines.Job? = null

    init {
        viewModelScope.launch {
            if (firestoreRepository.isFirebaseAuthenticated) {
                val hasCloudRole = firestoreRepository.hasVerifiedSupportRole()
                _isVerifiedSupportPersonnel.value = hasCloudRole
                launch {
                    firestoreRepository.observeOfficialAdvisories().collect { cloud ->
                        _officialAdvisories.value = if (cloud.isEmpty()) {
                            VerifiedEmergencyCatalog.baselineAdvisories
                        } else {
                            cloud + VerifiedEmergencyCatalog.baselineAdvisories.filter { base ->
                                cloud.none { it.advisoryId == base.advisoryId }
                            }
                        }
                    }
                }
                launch {
                    firestoreRepository.observeGroupItineraries().collect { cloud ->
                        _groupItineraries.value = if (cloud.isEmpty()) {
                            VerifiedEmergencyCatalog.baselineGroupItineraries
                        } else {
                            cloud + VerifiedEmergencyCatalog.baselineGroupItineraries.filter { base ->
                                cloud.none { it.itineraryId == base.itineraryId }
                            }
                        }
                    }
                }
                launch {
                    firestoreRepository.observeMySupportRequests()
                        .catch { emit(emptyList()) }
                        .collect { _supportTickets.value = it }
                }
            } else {
                _isVerifiedSupportPersonnel.value = false
            }
        }

        // Automatic client-side expiration watcher for active time-limited location sharing
        viewModelScope.launch {
            while (true) {
                delay(15_000L)
                val current = _activeLocationShare.value
                if (current != null && !current.isCurrentlyValid()) {
                    _activeLocationShare.value = current.copy(active = false)
                    offlineStore.appendLocalAudit("Location sharing session expired automatically.")
                    _statusBanner.value = "Time-limited location sharing expired automatically."
                }
            }
        }

        observeCommunityCountry(initialCountryCode.ifBlank { "VN" })
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun selectCountry(countryCode: String) {
        val clean = countryCode.trim().uppercase().ifBlank { "VN" }
        viewModelScope.launch {
            offlineStore.setSelectedCountry(clean)
            observeCommunityCountry(clean)
        }
    }

    // --- 1. GPS & OPT-IN TIME-LIMITED LOCATION SHARING ---

    fun refreshLocation() {
        viewModelScope.launch {
            _isFetchingLocation.value = true
            _locationSnapshot.value = locationHelper.fetchCurrentLocation()
            _isFetchingLocation.value = false
        }
    }

    fun onLocationPermissionResult(granted: Boolean) {
        if (granted) {
            refreshLocation()
        } else {
            _locationSnapshot.value = GuardianLocationEvaluator.evaluate(
                hasPermission = false,
                isLocationProviderEnabled = locationHelper.isLocationEnabled(),
                latitude = null,
                longitude = null,
                accuracyMeters = null
            )
            _statusBanner.value = "Location permission denied. You can still use saved hotel addresses and Offline Safety Kit."
        }
    }

    fun updateConsent(consent: GuardianConsentSettings) {
        viewModelScope.launch {
            offlineStore.updateConsent(consent)
            offlineStore.appendLocalAudit(
                "Consent updated: sharing=${consent.locationSharingConsent}, minorSafe=${consent.minorSafetyRestricted}"
            )
            if (!consent.locationSharingConsent) {
                revokeActiveLocationShare()
            }
            if (firestoreRepository.isFirebaseAuthenticated) {
                firestoreRepository.saveConsentSettings(consent)
            }
        }
    }

    fun startTimeLimitedShare(durationMinutes: Int, label: String) {
        viewModelScope.launch {
            val kit = offlineKit.value
            if (!kit.consent.locationSharingConsent) {
                _statusBanner.value = "Enable optional location sharing consent first. Sharing stays OFF by default."
                return@launch
            }
            val approvedContacts = kit.trustedContacts.filter { it.approvedForLocation }
            if (approvedContacts.isEmpty()) {
                _statusBanner.value = "Approve at least one trusted contact for location sharing first."
                return@launch
            }
            val loc = _locationSnapshot.value
            if (!loc.hasCoordinates) {
                _statusBanner.value = loc.warningMessage ?: "Acquire a valid GPS fix before sharing."
                return@launch
            }

            val safeMinutes = durationMinutes.coerceIn(5, 240)
            if (firestoreRepository.isFirebaseAuthenticated && isOnline.value) {
                val res = firestoreRepository.startTimeLimitedLocationShare(
                    ownerDisplayName = memberDisplayName,
                    approvedContacts = approvedContacts,
                    location = loc,
                    durationMinutes = safeMinutes,
                    label = label.ifBlank { "Travel Safety Check-In" }
                )
                res.fold(
                    onSuccess = { session ->
                        _activeLocationShare.value = session
                        offlineStore.appendLocalAudit("Started ${safeMinutes}m location share with ${approvedContacts.size} approved contact(s).")
                        _statusBanner.value = "Live location sharing active for $safeMinutes min. Revoke anytime."
                    },
                    onFailure = { err ->
                        _statusBanner.value = "Could not start cloud share: ${err.localizedMessage ?: "error"}"
                    }
                )
            } else {
                // Local timed share session when not linked to Google Cloud or offline
                val expiresAt = Timestamp(Date(System.currentTimeMillis() + safeMinutes * 60_000L))
                val session = LocationShareSession(
                    id = "local_${UUID.randomUUID().toString().take(10)}",
                    shareId = "local_${UUID.randomUUID().toString().take(10)}",
                    ownerUid = membershipId,
                    ownerDisplayName = memberDisplayName,
                    approvedContactNames = approvedContacts.map { it.name },
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    accuracyMeters = loc.accuracyMeters.toDouble(),
                    label = label.ifBlank { "Travel Safety Check-In" },
                    active = true,
                    expiresAt = expiresAt
                )
                _activeLocationShare.value = session
                offlineStore.appendLocalAudit("Started local ${safeMinutes}m share link (offline/unlinked mode).")
                _statusBanner.value = if (!isOnline.value) {
                    "Offline: timed share link prepared locally — connect or send via SMS to notify trusted contacts."
                } else {
                    "Timed share active for $safeMinutes min. Link Google account to sync live updates to trusted contacts."
                }
            }
        }
    }

    fun revokeActiveLocationShare() {
        viewModelScope.launch {
            val active = _activeLocationShare.value ?: return@launch
            _activeLocationShare.value = active.copy(active = false)
            offlineStore.appendLocalAudit("Immediately revoked active location sharing session.")
            if (firestoreRepository.isFirebaseAuthenticated && !active.shareId.startsWith("local_")) {
                firestoreRepository.revokeLocationShare(active.shareId)
            }
            _statusBanner.value = "Location sharing stopped and revoked immediately."
        }
    }

    // --- 2. TOURIST EMERGENCY ASSISTANCE (HONEST DELIVERY STATUS) ---

    fun triggerSosAssistance(
        context: Context,
        emergencyType: String,
        note: String,
        includeLocation: Boolean,
        openSmsComposer: Boolean
    ) {
        viewModelScope.launch {
            val kit = offlineKit.value
            val country = kit.selectedCountryCode
            val online = isOnline.value
            val approvedSosContacts = kit.trustedContacts.filter { it.approvedForSos }
            val currentLoc = _locationSnapshot.value

            var cloudLogged = false
            var alertId = "local_sos_${UUID.randomUUID().toString().take(10)}"

            if (online && firestoreRepository.isFirebaseAuthenticated) {
                val res = firestoreRepository.logSosAlert(
                    membershipId = membershipId,
                    countryCode = country,
                    emergencyType = emergencyType,
                    note = note,
                    location = currentLoc,
                    includeLocation = includeLocation,
                    deliveryStatus = if (openSmsComposer) SosDeliveryStatus.SMS_PREPARED else SosDeliveryStatus.LOGGED_CLOUD,
                    trustedContactsCount = approvedSosContacts.size
                )
                res.onSuccess { id ->
                    alertId = id
                    cloudLogged = true
                }
            }

            var smsOpened = false
            if (openSmsComposer && approvedSosContacts.isNotEmpty()) {
                val body = GuardianSafetyPolicies.formatSosSmsBody(
                    memberName = memberDisplayName,
                    membershipId = membershipId,
                    emergencyType = emergencyType,
                    countryCode = country,
                    note = note,
                    location = currentLoc,
                    includeLocation = includeLocation
                )
                smsOpened = GuardianSystemIntents.openTrustedContactSmsComposer(
                    context = context,
                    phoneNumbers = approvedSosContacts.map { it.phoneNumber },
                    messageBody = body
                )
            }

            val report = GuardianSafetyPolicies.buildSosDeliveryReport(
                alertId = alertId,
                emergencyType = emergencyType,
                countryCode = country,
                isOnline = online,
                cloudLoggedSuccess = cloudLogged,
                smsComposerOpened = smsOpened,
                approvedSosContacts = approvedSosContacts,
                location = currentLoc,
                includeLocation = includeLocation
            )
            _latestSosReport.value = report
            offlineStore.appendLocalAudit("SOS ($emergencyType) in $country: ${report.overallStatus.code}")
        }
    }

    // --- 3. GLOBAL AI COMMUNICATION & SMART TRAVEL ASSISTANT ---

    fun translatePhraseOrSpeech(inputText: String, targetLanguage: LanguageOption) {
        viewModelScope.launch {
            if (!isOnline.value) {
                _translatorState.value = GuardianAiUiState.Error(
                    "Internet connection is offline. Use your saved Offline Safety Kit phrases until connectivity returns."
                )
                return@launch
            }
            _translatorState.value = GuardianAiUiState.Loading
            val res = aiService.translateTouristPhrase(inputText, targetLanguage)
            _translatorState.value = res.fold(
                onSuccess = { GuardianAiUiState.Success(it) },
                onFailure = { GuardianAiUiState.Error(it.localizedMessage ?: "Translation failed.") }
            )
        }
    }

    fun askSmartTravelAssistant(question: String, preferredLanguage: LanguageOption) {
        viewModelScope.launch {
            if (!isOnline.value) {
                _assistantState.value = GuardianAiUiState.Error(
                    "Offline mode active. Official advisories and saved hotel/itinerary details remain available in your Offline Safety Kit."
                )
                return@launch
            }
            val kit = offlineKit.value
            val countryOption = CountryLanguageCatalog.findCountryByCode(kit.selectedCountryCode)
            val savedSummary = kit.savedPlaces
                .filter { it.countryCode.equals(kit.selectedCountryCode, ignoreCase = true) }
                .joinToString("; ") { "${it.type.label}: ${it.name} (${it.address})" }

            _assistantState.value = GuardianAiUiState.Loading
            val res = aiService.generateTravelGuidance(
                destinationCountry = countryOption.name,
                userQuestion = question,
                preferredLanguage = preferredLanguage,
                savedHotelsSummary = savedSummary
            )
            _assistantState.value = res.fold(
                onSuccess = { GuardianAiUiState.Success(it) },
                onFailure = { GuardianAiUiState.Error(it.localizedMessage ?: "Travel assistant unavailable right now.") }
            )
        }
    }

    // --- 4. COUNTRY-WISE MODERATED TRAVEL COMMUNITY ---

    private fun observeCommunityCountry(countryCode: String) {
        communityObserverJob?.cancel()
        val baselineAnnouncements = buildDefaultCountryAnnouncements(countryCode)
        _communityPosts.value = baselineAnnouncements
        if (!firestoreRepository.isFirebaseAuthenticated) return

        communityObserverJob = viewModelScope.launch {
            firestoreRepository.observeCountryCommunityPosts(countryCode)
                .catch { emit(emptyList()) }
                .collect { cloudPosts ->
                    _communityPosts.value = (cloudPosts + baselineAnnouncements)
                        .distinctBy { it.postId.ifBlank { it.id } }
                }
        }
    }

    fun translateVisibleCommunityPosts(targetLanguage: LanguageOption) {
        viewModelScope.launch {
            if (!isOnline.value) {
                _statusBanner.value = "Offline: cannot auto-translate community posts right now."
                return@launch
            }
            val posts = _communityPosts.value
            if (posts.isEmpty()) return@launch
            _isTranslatingPosts.value = true
            val res = aiService.translateCommunityPosts(posts, targetLanguage)
            _isTranslatingPosts.value = false
            res.onSuccess { map ->
                _translatedPostMap.value = _translatedPostMap.value + map
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Could not translate posts."
            }
        }
    }

    fun publishCommunityPost(
        countryCode: String,
        category: String,
        text: String,
        sourceLanguage: LanguageOption
    ) {
        viewModelScope.launch {
            val clean = text.trim()
            if (clean.isBlank()) return@launch
            if (!firestoreRepository.isFirebaseAuthenticated) {
                _statusBanner.value = "Link your Google account on the Dashboard to post in live moderated communities."
                return@launch
            }
            val kit = offlineKit.value
            val res = firestoreRepository.createCommunityPost(
                countryCode = countryCode,
                category = category,
                senderName = memberDisplayName,
                isVerifiedSupport = _isVerifiedSupportPersonnel.value,
                sourceLanguageCode = sourceLanguage.code,
                sourceLanguageName = sourceLanguage.englishName,
                text = clean,
                ageAppropriateOnly = true
            )
            res.fold(
                onSuccess = { _statusBanner.value = "Posted to $countryCode Travel Community." },
                onFailure = { err -> _statusBanner.value = err.localizedMessage ?: "Failed to publish post." }
            )
        }
    }

    fun reportCommunityPost(post: GuardianCommunityPost, reason: String) {
        viewModelScope.launch {
            offlineStore.appendLocalAudit("Reported post ${post.postId} ($reason)")
            if (firestoreRepository.isFirebaseAuthenticated && isOnline.value) {
                firestoreRepository.submitModerationReport(
                    targetType = "post",
                    targetId = post.postId.ifBlank { post.id },
                    countryCode = post.countryCode,
                    reason = reason,
                    details = "Reported from SKY Travel Guardian community feed."
                ).fold(
                    onSuccess = { _statusBanner.value = "Report submitted to authorized SPC moderators." },
                    onFailure = { err -> _statusBanner.value = err.localizedMessage ?: "Report failed." }
                )
            } else {
                _statusBanner.value = "Report logged locally. Connect Google Cloud to sync with SPC moderators."
            }
        }
    }

    fun blockCommunityUser(senderId: String, senderName: String) {
        viewModelScope.launch {
            offlineStore.blockUser(senderId)
            offlineStore.appendLocalAudit("Blocked community user $senderName ($senderId)")
            if (firestoreRepository.isFirebaseAuthenticated && isOnline.value) {
                firestoreRepository.appendAuditLog("user_blocked", "Blocked user $senderId in Guardian community")
            }
            _statusBanner.value = "Blocked $senderName. Their messages are now hidden."
        }
    }

    // --- 5. TRUSTED CONTACTS & OFFLINE SAFETY KIT ---

    fun addTrustedContact(
        name: String,
        relationship: String,
        phone: String,
        email: String,
        contactUid: String,
        approvedForLocation: Boolean,
        approvedForSos: Boolean
    ) {
        viewModelScope.launch {
            if (name.trim().length < 2 || phone.trim().length < 4) {
                _statusBanner.value = "Enter a valid contact name and phone number."
                return@launch
            }
            val contact = TrustedContact(
                id = "tc_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                contactId = "tc_${UUID.randomUUID().toString().replace("-", "").take(12)}",
                name = name.trim(),
                relationship = relationship.trim().ifBlank { "Family" },
                phoneNumber = phone.trim(),
                email = email.trim(),
                contactUid = contactUid.trim(),
                approvedForLocation = approvedForLocation,
                approvedForSos = approvedForSos
            )
            offlineStore.saveTrustedContact(contact)
            if (firestoreRepository.isFirebaseAuthenticated && isOnline.value) {
                firestoreRepository.saveTrustedContact(contact)
            }
            _statusBanner.value = "Saved trusted contact ${contact.name}."
        }
    }

    fun removeTrustedContact(contactId: String) {
        viewModelScope.launch {
            offlineStore.removeTrustedContact(contactId)
            if (firestoreRepository.isFirebaseAuthenticated && isOnline.value) {
                firestoreRepository.deleteTrustedContact(contactId)
            }
            _statusBanner.value = "Removed trusted contact."
        }
    }

    fun saveOfflinePlace(name: String, address: String, type: SavedPlaceType, notes: String) {
        viewModelScope.launch {
            if (name.trim().isBlank() || address.trim().isBlank()) {
                _statusBanner.value = "Enter both place name and street address."
                return@launch
            }
            val place = SavedPlace(
                id = "pl_${UUID.randomUUID().toString().take(10)}",
                name = name.trim(),
                address = address.trim(),
                countryCode = offlineKit.value.selectedCountryCode,
                type = type,
                notes = notes.trim()
            )
            offlineStore.savePlace(place)
            _statusBanner.value = "Saved ${place.name} to Offline Safety Kit."
        }
    }

    fun deleteOfflinePlace(placeId: String) {
        viewModelScope.launch { offlineStore.deletePlace(placeId) }
    }

    fun saveTranslatedPhraseOffline(result: QuickTranslationResult) {
        viewModelScope.launch {
            val phrase = OfflineSurvivalPhrase(
                id = "phr_${UUID.randomUUID().toString().take(10)}",
                category = "Saved Phrase",
                englishText = result.originalText,
                translatedText = result.translatedText,
                languageCode = result.targetLanguage.code,
                languageName = result.targetLanguage.englishName,
                pronunciationHint = result.pronunciationHint
            )
            offlineStore.savePhrase(phrase)
            _statusBanner.value = "Saved translated phrase for offline access."
        }
    }

    fun deleteOfflinePhrase(phraseId: String) {
        viewModelScope.launch { offlineStore.deletePhrase(phraseId) }
    }

    // --- 6. SUPPORT REQUESTS & AUTHORIZED ADMINISTRATION ---

    fun submitSupportRequest(subject: String, details: String, urgent: Boolean) {
        viewModelScope.launch {
            if (subject.trim().length < 3 || details.trim().length < 5) {
                _statusBanner.value = "Please enter a clear subject and description for SPC Support."
                return@launch
            }
            if (!firestoreRepository.isFirebaseAuthenticated || !isOnline.value) {
                offlineStore.appendLocalAudit("Support request saved locally (offline/unlinked): $subject")
                _statusBanner.value = "Offline or Google account unlinked: please reach SPC Support via skyprosperityclub.com."
                return@launch
            }
            firestoreRepository.submitSupportRequest(
                requesterName = memberDisplayName,
                membershipId = membershipId,
                countryCode = offlineKit.value.selectedCountryCode,
                subject = subject,
                details = details,
                priority = if (urgent) "urgent" else "normal"
            ).fold(
                onSuccess = { _statusBanner.value = "Support request sent to authorized SPC Support Desk." },
                onFailure = { err -> _statusBanner.value = err.localizedMessage ?: "Failed to submit support request." }
            )
        }
    }

    fun publishAdminOfficialAdvisory(countryCode: String, title: String, summary: String, severity: String) {
        viewModelScope.launch {
            if (!_isVerifiedSupportPersonnel.value) {
                _statusBanner.value = "Unauthorized: only server-verified SPC Support Personnel can publish official advisories."
                return@launch
            }
            firestoreRepository.publishOfficialAdvisory(
                countryCode = countryCode,
                title = title,
                summary = summary,
                severity = severity,
                sourceLabel = "SPC Authorized Support Desk"
            ).fold(
                onSuccess = { _statusBanner.value = "Published verified official advisory for $countryCode." },
                onFailure = { err -> _statusBanner.value = err.localizedMessage ?: "Authorization denied." }
            )
        }
    }

    private fun buildDefaultCountryAnnouncements(countryCode: String): List<GuardianCommunityPost> {
        val countryName = CountryLanguageCatalog.findCountryByCode(countryCode).name
        return listOf(
            GuardianCommunityPost(
                id = "verified_welcome_$countryCode",
                postId = "verified_welcome_$countryCode",
                countryCode = countryCode,
                countryScope = "country:$countryCode",
                category = "itinerary_announcement",
                senderId = "spc_verified_desk",
                senderName = "SPC Verified Support Desk",
                senderRole = "verified_support",
                sourceLanguageCode = "en",
                sourceLanguageName = "English",
                originalText = "Welcome to the moderated $countryName Travel Community. Save your hotel address in the Offline Safety Kit and never share private room numbers publicly.",
                ageAppropriateOnly = true,
                moderationStatus = "approved"
            )
        )
    }
}
