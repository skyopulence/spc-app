package com.example.guardian

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class GuardianSection(val key: String, val label: String) {
    SOS("sos", "SOS"),
    GPS_MAPS("gps", "GPS & Maps"),
    TRANSLATOR("translator", "Translator"),
    COMMUNITY("community", "Community"),
    ASSISTANT("assistant", "Assistant"),
    OFFLINE_KIT("offline", "Offline Kit"),
    SUPPORT_ADMIN("admin", "Support")
}

enum class SavedPlaceType(val key: String, val label: String) {
    HOTEL("hotel", "Hotel"),
    DESTINATION("destination", "Destination"),
    MEETING_POINT("meeting_point", "Meeting Point");

    companion object {
        fun fromKey(raw: String): SavedPlaceType =
            entries.firstOrNull { it.key == raw } ?: HOTEL
    }
}

enum class ContentProvenance(val badgeLabel: String) {
    VERIFIED_OFFICIAL("VERIFIED OFFICIAL"),
    AI_SUGGESTION("AI-GENERATED SUGGESTION")
}

enum class GpsSignalQuality {
    UNAVAILABLE,
    PERMISSION_DENIED,
    LOW_ACCURACY,
    GOOD
}

data class LocationSnapshot(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val accuracyMeters: Float = 0f,
    val timestampMillis: Long = 0L,
    val provider: String = "",
    val signalQuality: GpsSignalQuality = GpsSignalQuality.UNAVAILABLE,
    val warningMessage: String? = null
) {
    val hasCoordinates: Boolean
        get() = signalQuality == GpsSignalQuality.GOOD || signalQuality == GpsSignalQuality.LOW_ACCURACY

    val isInaccurate: Boolean
        get() = signalQuality == GpsSignalQuality.LOW_ACCURACY || accuracyMeters > INACCURATE_GPS_THRESHOLD_METERS

    companion object {
        const val INACCURATE_GPS_THRESHOLD_METERS = 50f
    }
}

enum class SosDeliveryStatus(val code: String, val displayLabel: String) {
    LOGGED_CLOUD("logged_cloud", "Logged to SPC Cloud — Not Yet Acknowledged"),
    SMS_PREPARED("sms_prepared", "Emergency SMS Composer Opened — Confirm Send on Device"),
    FAILED_OFFLINE("failed_offline", "Delivery Failed (Offline) — Call Local Emergency Directly"),
    ACKNOWLEDGED_BY_SUPPORT("acknowledged_by_support", "Acknowledged by SPC Support");

    companion object {
        fun fromCode(raw: String): SosDeliveryStatus =
            entries.firstOrNull { it.code == raw } ?: FAILED_OFFLINE
    }
}

data class TrustedContactDeliveryStatus(
    val contactName: String,
    val phoneNumber: String,
    val status: String,
    val delivered: Boolean
)

data class SosExecutionReport(
    val alertId: String,
    val emergencyType: String,
    val countryCode: String,
    val overallStatus: SosDeliveryStatus,
    val disclaimer: String,
    val contactStatuses: List<TrustedContactDeliveryStatus>,
    val locationIncluded: Boolean,
    val locationWarning: String? = null,
    val timestampMillis: Long = System.currentTimeMillis()
)

@Keep
@IgnoreExtraProperties
data class TrustedContact(
    @DocumentId val id: String = "",
    val contactId: String = "",
    val name: String = "",
    val relationship: String = "Family",
    val phoneNumber: String = "",
    val email: String = "",
    val contactUid: String = "",
    val approvedForLocation: Boolean = false,
    val approvedForSos: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GuardianConsentSettings(
    val locationSharingConsent: Boolean = false,
    val sosLocationConsent: Boolean = true,
    val ageVerifiedAdult: Boolean = true,
    val minorSafetyRestricted: Boolean = false,
    val preferredCountryCode: String = "IN",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LocationShareSession(
    @DocumentId val id: String = "",
    val shareId: String = "",
    val ownerUid: String = "",
    val ownerDisplayName: String = "",
    val approvedContactUids: List<String> = emptyList(),
    val approvedContactNames: List<String> = emptyList(),
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val accuracyMeters: Double = 0.0,
    val label: String = "",
    val active: Boolean = false,
    val expiresAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isCurrentlyValid(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val expMillis = expiresAt?.toDate()?.time ?: return false
        return active && expMillis > nowMillis
    }

    fun remainingMinutes(nowMillis: Long = System.currentTimeMillis()): Long {
        val expMillis = expiresAt?.toDate()?.time ?: return 0L
        if (!active || expMillis <= nowMillis) return 0L
        return ((expMillis - nowMillis) + 59_999L) / 60_000L
    }
}

@Keep
@IgnoreExtraProperties
data class SosAlertRecord(
    @DocumentId val id: String = "",
    val alertId: String = "",
    val userId: String = "",
    val membershipId: String = "",
    val countryCode: String = "IN",
    val emergencyType: String = "general",
    val note: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val accuracyMeters: Double = 0.0,
    val locationIncluded: Boolean = false,
    val deliveryStatus: String = SosDeliveryStatus.FAILED_OFFLINE.code,
    val trustedContactsNotifiedCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GuardianAuditLog(
    @DocumentId val id: String = "",
    val logId: String = "",
    val userId: String = "",
    val actionType: String = "consent_updated",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GuardianCommunityPost(
    @DocumentId val id: String = "",
    val postId: String = "",
    val countryCode: String = "VN",
    val countryScope: String = "country:VN",
    val category: String = "travel_info",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = "member",
    val sourceLanguageCode: String = "en",
    val sourceLanguageName: String = "English",
    val originalText: String = "",
    val ageAppropriateOnly: Boolean = true,
    val moderationStatus: String = "approved",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ModerationReport(
    @DocumentId val id: String = "",
    val reportId: String = "",
    val reporterUid: String = "",
    val targetType: String = "post",
    val targetId: String = "",
    val countryCode: String = "VN",
    val reason: String = "spam",
    val details: String = "",
    val status: String = "open",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SupportRequestTicket(
    @DocumentId val id: String = "",
    val ticketId: String = "",
    val requesterUid: String = "",
    val requesterName: String = "",
    val membershipId: String = "",
    val countryCode: String = "IN",
    val subject: String = "",
    val details: String = "",
    val priority: String = "normal",
    val status: String = "open",
    val supportNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VerifiedEmergencyDirectoryEntry(
    @DocumentId val id: String = "",
    val countryCode: String = "IN",
    val countryName: String = "India",
    val policeNumber: String = "112",
    val ambulanceNumber: String = "102",
    val fireNumber: String = "101",
    val touristPoliceNumber: String = "1363",
    val spcSupportPhone: String = "+91-1800-572-0000",
    val verificationSource: String = "Official National Emergency Directory",
    val updatedBy: String = "system",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OfficialTravelAdvisory(
    @DocumentId val id: String = "",
    val advisoryId: String = "",
    val countryCode: String = "VN",
    val title: String = "",
    val summary: String = "",
    val severity: String = "info",
    val sourceLabel: String = "SPC Verified Safety Desk",
    val updatedBy: String = "system",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GroupItineraryRecord(
    @DocumentId val id: String = "",
    val itineraryId: String = "",
    val countryCode: String = "VN",
    val title: String = "",
    val meetingPointName: String = "",
    val meetingAddress: String = "",
    val scheduleTime: String = "",
    val notes: String = "",
    val updatedBy: String = "system",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class SavedPlace(
    val id: String,
    val name: String,
    val address: String,
    val countryCode: String,
    val type: SavedPlaceType,
    val notes: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null
)

data class OfflineSurvivalPhrase(
    val id: String,
    val category: String,
    val englishText: String,
    val translatedText: String,
    val languageCode: String,
    val languageName: String,
    val pronunciationHint: String = ""
)

data class OfflineSafetyKitState(
    val selectedCountryCode: String = "VN",
    val savedPlaces: List<SavedPlace> = emptyList(),
    val savedPhrases: List<OfflineSurvivalPhrase> = emptyList(),
    val trustedContacts: List<TrustedContact> = emptyList(),
    val blockedUserIds: Set<String> = emptySet(),
    val consent: GuardianConsentSettings = GuardianConsentSettings(),
    val localAuditEntries: List<String> = emptyList(),
    val lastSyncedEpochMillis: Long = 0L
)

data class TravelAssistantGuidance(
    val destinationCountry: String,
    val query: String,
    val itineraryTips: List<String>,
    val culturalEtiquette: List<String>,
    val currencyAndPayments: String,
    val localTransportTips: List<String>,
    val safetyReminder: String,
    val provenance: ContentProvenance = ContentProvenance.AI_SUGGESTION
)
