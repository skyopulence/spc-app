package com.example

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.data.CountryLanguageCatalog
import com.example.guardian.ContentProvenance
import com.example.guardian.GpsSignalQuality
import com.example.guardian.GuardianCommunityPost
import com.example.guardian.GuardianConsentSettings
import com.example.guardian.GuardianLocationEvaluator
import com.example.guardian.GuardianSafetyPolicies
import com.example.guardian.LocationShareSession
import com.example.guardian.LocationSnapshot
import com.example.guardian.OfflineSafetyKitStore
import com.example.guardian.OfflineSurvivalPhrase
import com.example.guardian.SavedPlace
import com.example.guardian.SavedPlaceType
import com.example.guardian.SosDeliveryStatus
import com.example.guardian.TravelAssistantGuidance
import com.example.guardian.TrustedContact
import com.example.guardian.VerifiedEmergencyCatalog
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Date

/**
 * Local JVM verification suite for SKY Travel Guardian covering:
 * 1. Location permission denial & disabled GPS providers
 * 2. Inaccurate GPS detection and accurate GPS acceptance
 * 3. Expired and immediately revoked time-limited location sharing sessions
 * 4. Offline Safety Kit DataStore persistence & opt-in-by-default privacy consent
 * 5. Failed SOS notifications & honest status disclaimers (never fakes dispatch)
 * 6. Multilingual catalog coverage (10+ required languages) & AI vs Verified provenance
 * 7. Community safety moderation, user blocking, and minor-safety restrictions
 */
class SkyTravelGuardianTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun locationPermissionDenied_returnsPermissionDeniedStateWithWarning() {
        val snapshot = GuardianLocationEvaluator.evaluate(
            hasPermission = false,
            isLocationProviderEnabled = true,
            latitude = 16.0544,
            longitude = 108.2022,
            accuracyMeters = 10f
        )

        assertEquals(GpsSignalQuality.PERMISSION_DENIED, snapshot.signalQuality)
        assertFalse(snapshot.hasCoordinates)
        assertNotNull(snapshot.warningMessage)
        assertTrue(snapshot.warningMessage!!.contains("permission", ignoreCase = true))
    }

    @Test
    fun inaccurateGpsAndDisabledProvider_flagClearWarnings() {
        val disabledProvider = GuardianLocationEvaluator.evaluate(
            hasPermission = true,
            isLocationProviderEnabled = false,
            latitude = 16.0544,
            longitude = 108.2022,
            accuracyMeters = 10f
        )
        assertEquals(GpsSignalQuality.UNAVAILABLE, disabledProvider.signalQuality)
        assertFalse(disabledProvider.hasCoordinates)
        assertNotNull(disabledProvider.warningMessage)

        val inaccurate = GuardianLocationEvaluator.evaluate(
            hasPermission = true,
            isLocationProviderEnabled = true,
            latitude = 16.0544,
            longitude = 108.2022,
            accuracyMeters = 120f
        )
        assertEquals(GpsSignalQuality.LOW_ACCURACY, inaccurate.signalQuality)
        assertTrue(inaccurate.hasCoordinates)
        assertTrue(inaccurate.isInaccurate)
        assertNotNull(inaccurate.warningMessage)
        assertTrue(inaccurate.warningMessage!!.contains("Low GPS accuracy"))

        val accurate = GuardianLocationEvaluator.evaluate(
            hasPermission = true,
            isLocationProviderEnabled = true,
            latitude = 16.0544,
            longitude = 108.2022,
            accuracyMeters = 12f
        )
        assertEquals(GpsSignalQuality.GOOD, accurate.signalQuality)
        assertTrue(accurate.hasCoordinates)
        assertFalse(accurate.isInaccurate)
        assertNull(accurate.warningMessage)
    }

    @Test
    fun locationShareSession_enforcesExpirationAndImmediateRevocation() {
        val now = 1_800_000_000_000L

        val activeValid = LocationShareSession(
            id = "share_active",
            shareId = "share_active",
            ownerUid = "member_uid",
            active = true,
            expiresAt = Timestamp(Date(now + 30 * 60_000L))
        )
        assertTrue(activeValid.isCurrentlyValid(now))
        assertEquals(30L, activeValid.remainingMinutes(now))

        val expiredSession = activeValid.copy(
            expiresAt = Timestamp(Date(now - 60_000L))
        )
        assertFalse(expiredSession.isCurrentlyValid(now))
        assertEquals(0L, expiredSession.remainingMinutes(now))

        val revokedSession = activeValid.copy(active = false)
        assertFalse(revokedSession.isCurrentlyValid(now))
        assertEquals(0L, revokedSession.remainingMinutes(now))
    }

    @Test
    fun offlineSafetyKitStore_defaultsLocationSharingOff_andPersistsOfflineData() = runTest {
        val dataStoreFile = File(tempFolder.root, "guardian_offline_kit.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { dataStoreFile }
        )
        val store = OfflineSafetyKitStore(dataStore)

        val initial = store.state.first()
        assertFalse("Location sharing MUST be disabled by default", initial.consent.locationSharingConsent)
        assertTrue("Default offline places should be pre-populated", initial.savedPlaces.isNotEmpty())
        assertTrue("Default offline phrases should be pre-populated", initial.savedPhrases.isNotEmpty())

        val hotel = SavedPlace(
            id = "test_hotel_1",
            name = "Grand Royal Da Nang",
            address = "100 Bach Dang, Da Nang, Vietnam",
            countryCode = "VN",
            type = SavedPlaceType.HOTEL,
            notes = "Front desk open 24/7"
        )
        store.savePlace(hotel)

        val phrase = OfflineSurvivalPhrase(
            id = "test_phrase_1",
            category = "Emergency",
            englishText = "Please call an ambulance.",
            translatedText = "Vui lòng gọi xe cứu thương.",
            languageCode = "vi",
            languageName = "Vietnamese",
            pronunciationHint = "Voo-ee long goy seh koo thuong"
        )
        store.savePhrase(phrase)

        val trusted = TrustedContact(
            id = "tc_1",
            contactId = "tc_1",
            name = "Aarav Verma",
            relationship = "Spouse",
            phoneNumber = "+919876543210",
            approvedForLocation = true,
            approvedForSos = true
        )
        store.saveTrustedContact(trusted)
        store.blockUser("spam_user_99")
        store.appendLocalAudit("Saved offline hotel and trusted contact")

        val updated = store.state.first()
        assertTrue(updated.savedPlaces.any { it.id == "test_hotel_1" && it.name == "Grand Royal Da Nang" })
        assertTrue(updated.savedPhrases.any { it.id == "test_phrase_1" })
        assertTrue(updated.trustedContacts.any { it.contactId == "tc_1" && it.approvedForLocation })
        assertTrue("spam_user_99" in updated.blockedUserIds)
        assertTrue(updated.localAuditEntries.any { it.contains("Saved offline hotel") })

        // Verify consent update and revocation toggle persists
        store.updateConsent(
            GuardianConsentSettings(
                locationSharingConsent = true,
                minorSafetyRestricted = true,
                preferredCountryCode = "TH"
            )
        )
        val consented = store.state.first()
        assertTrue(consented.consent.locationSharingConsent)
        assertTrue(consented.consent.minorSafetyRestricted)
        assertEquals("TH", consented.selectedCountryCode)

        // Revoke back to OFF
        store.updateConsent(
            GuardianConsentSettings(
                locationSharingConsent = false,
                minorSafetyRestricted = false,
                preferredCountryCode = "VN"
            )
        )
        assertFalse(store.state.first().consent.locationSharingConsent)
    }

    @Test
    fun failedOfflineSosNotification_reportsHonestFailureAndNeverClaimsEmergencyDispatch() {
        val contacts = listOf(
            TrustedContact(contactId = "c1", name = "Meera", phoneNumber = "+911111111111", approvedForSos = true),
            TrustedContact(contactId = "c2", name = "Rohan", phoneNumber = "+912222222222", approvedForSos = true)
        )
        val inaccurateLoc = LocationSnapshot(
            latitude = 16.0544,
            longitude = 108.2022,
            accuracyMeters = 140f,
            signalQuality = GpsSignalQuality.LOW_ACCURACY,
            warningMessage = "Low GPS accuracy (±140 m)."
        )

        val offlineReport = GuardianSafetyPolicies.buildSosDeliveryReport(
            alertId = "local_sos_1",
            emergencyType = "medical",
            countryCode = "VN",
            isOnline = false,
            cloudLoggedSuccess = false,
            smsComposerOpened = false,
            approvedSosContacts = contacts,
            location = inaccurateLoc,
            includeLocation = true
        )

        assertEquals(SosDeliveryStatus.FAILED_OFFLINE, offlineReport.overallStatus)
        assertTrue(offlineReport.disclaimer.contains("does NOT dispatch", ignoreCase = true))
        assertTrue(offlineReport.disclaimer.contains("No emergency unit has been dispatched", ignoreCase = true))
        assertEquals(2, offlineReport.contactStatuses.size)
        assertTrue(offlineReport.contactStatuses.all { !it.delivered && it.status.contains("offline", ignoreCase = true) })
        assertNotNull(offlineReport.locationWarning)

        val smsBody = GuardianSafetyPolicies.formatSosSmsBody(
            memberName = "Sunil Yadav",
            membershipId = "SKY-1001",
            emergencyType = "medical",
            countryCode = "VN",
            note = "Need clinic help",
            location = inaccurateLoc,
            includeLocation = true
        )
        assertTrue(smsBody.contains("Low GPS accuracy"))
        assertTrue(smsBody.contains("maps.google.com"))

        val noLocationSms = GuardianSafetyPolicies.formatSosSmsBody(
            memberName = "Sunil Yadav",
            membershipId = "SKY-1001",
            emergencyType = "general",
            countryCode = "VN",
            note = "",
            location = inaccurateLoc,
            includeLocation = false
        )
        assertTrue(noLocationSms.contains("Unavailable or not attached"))
    }

    @Test
    fun multilingualCatalogAndProvenance_coverAllRequiredLanguagesAndDistinguishAiFromVerified() {
        val requiredCodes = listOf("hi", "en", "vi", "th", "tl", "id", "zh", "ko", "ja", "ms")
        val catalogCodes = CountryLanguageCatalog.languages.map { it.code }.toSet()
        requiredCodes.forEach { code ->
            assertTrue("Missing required language code: $code", code in catalogCodes)
        }

        val vn = VerifiedEmergencyCatalog.findByCountryCode("VN")
        assertEquals("113", vn.policeNumber)
        assertEquals("115", vn.ambulanceNumber)
        val india = VerifiedEmergencyCatalog.findByCountryCode("IN")
        assertEquals("112", india.policeNumber)

        val guidance = TravelAssistantGuidance(
            destinationCountry = "Vietnam",
            query = "Best way to reach hotel",
            itineraryTips = listOf("Use licensed airport taxi counters"),
            culturalEtiquette = listOf("Dress modestly at temples"),
            currencyAndPayments = "VND",
            localTransportTips = listOf("Ride-hailing apps"),
            safetyReminder = "Verify hotel address offline"
        )
        assertEquals(ContentProvenance.AI_SUGGESTION, guidance.provenance)
        assertEquals("AI-GENERATED SUGGESTION", guidance.provenance.badgeLabel)
        assertEquals("VERIFIED OFFICIAL", ContentProvenance.VERIFIED_OFFICIAL.badgeLabel)
    }

    @Test
    fun communitySafetyFilter_blocksReportedRemovedBlockedUsersAndNonMinorSafePosts() {
        val posts = listOf(
            GuardianCommunityPost(
                id = "p_verified",
                postId = "p_verified",
                senderId = "spc_desk",
                senderRole = "verified_support",
                ageAppropriateOnly = false,
                moderationStatus = "approved",
                originalText = "Official itinerary update"
            ),
            GuardianCommunityPost(
                id = "p_blocked",
                postId = "p_blocked",
                senderId = "bad_actor",
                senderRole = "member",
                ageAppropriateOnly = true,
                moderationStatus = "approved",
                originalText = "Unsolicited message"
            ),
            GuardianCommunityPost(
                id = "p_removed",
                postId = "p_removed",
                senderId = "other_member",
                senderRole = "member",
                ageAppropriateOnly = true,
                moderationStatus = "removed",
                originalText = "Removed by moderator"
            ),
            GuardianCommunityPost(
                id = "p_adult_only",
                postId = "p_adult_only",
                senderId = "nightlife_member",
                senderRole = "member",
                ageAppropriateOnly = false,
                moderationStatus = "approved",
                originalText = "Late-night bar meetup"
            ),
            GuardianCommunityPost(
                id = "p_safe_member",
                postId = "p_safe_member",
                senderId = "helpful_member",
                senderRole = "member",
                ageAppropriateOnly = true,
                moderationStatus = "approved",
                originalText = "Great family restaurant near My Khe beach"
            )
        )

        val minorSafeFiltered = GuardianSafetyPolicies.filterCommunityPostsForSafety(
            posts = posts,
            blockedUserIds = setOf("bad_actor"),
            minorSafetyRestricted = true
        )
        assertEquals(listOf("p_verified", "p_safe_member"), minorSafeFiltered.map { it.id })

        val adultFiltered = GuardianSafetyPolicies.filterCommunityPostsForSafety(
            posts = posts,
            blockedUserIds = setOf("bad_actor"),
            minorSafetyRestricted = false
        )
        assertEquals(listOf("p_verified", "p_adult_only", "p_safe_member"), adultFiltered.map { it.id })
    }
}
