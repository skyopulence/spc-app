package com.example.guardian

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.UUID

/**
 * Firestore repository for SKY Travel Guardian using the existing named database
 * (R.string.firestore_database_id) inside project gen-lang-client-0166556833.
 * All operations are strictly gated behind Firebase Authentication and mirror firestore.rules 1:1.
 */
class GuardianFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    val isFirebaseAuthenticated: Boolean
        get() = auth.currentUser != null

    private fun requireUid(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Google Sign-In is required for cloud Guardian sync.")

    suspend fun hasVerifiedSupportRole(): Boolean {
        val uid = auth.currentUser?.uid ?: return false
        val path = "support_roles/$uid"
        return try {
            val snap = db.collection("support_roles").document(uid).get().await()
            if (!snap.exists()) return false
            val active = snap.getBoolean("active") == true
            val role = snap.getString("role").orEmpty()
            active && role in setOf("support_agent", "safety_moderator", "super_admin")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            false
        }
    }

    // --- CONSENT & AUDIT LOGS ---

    suspend fun saveConsentSettings(consent: GuardianConsentSettings): Result<Unit> {
        var path = "users/unauthenticated/guardian_consent/settings"
        return try {
            val uid = requireUid()
            val ref = db.collection("users").document(uid)
                .collection("guardian_consent").document("settings")
            path = ref.path
            val payload = mapOf(
                "locationSharingConsent" to consent.locationSharingConsent,
                "sosLocationConsent" to consent.sosLocationConsent,
                "ageVerifiedAdult" to consent.ageVerifiedAdult,
                "minorSafetyRestricted" to consent.minorSafetyRestricted,
                "preferredCountryCode" to consent.preferredCountryCode.trim().uppercase().ifBlank { "IN" },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            appendAuditLog(
                actionType = "consent_updated",
                summary = "Updated privacy consent (locationSharing=${consent.locationSharingConsent}, minorSafe=${consent.minorSafetyRestricted})"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun appendAuditLog(actionType: String, summary: String): Result<Unit> {
        var path = "users/unauthenticated/audit_logs"
        return try {
            val uid = requireUid()
            val logId = "log_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val ref = db.collection("users").document(uid)
                .collection("audit_logs").document(logId)
            path = ref.path
            val payload = mapOf(
                "logId" to logId,
                "userId" to uid,
                "actionType" to actionType,
                "summary" to summary.trim().take(300).ifBlank { actionType },
                "createdAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- TRUSTED CONTACTS ---

    suspend fun saveTrustedContact(contact: TrustedContact): Result<Unit> {
        var path = "users/unauthenticated/trusted_contacts"
        return try {
            val uid = requireUid()
            val cid = contact.contactId.ifBlank {
                "tc_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            }
            val ref = db.collection("users").document(uid)
                .collection("trusted_contacts").document(cid)
            path = ref.path
            val payload = mapOf(
                "contactId" to cid,
                "name" to contact.name.trim().take(80),
                "relationship" to contact.relationship.trim().take(40).ifBlank { "Family" },
                "phoneNumber" to contact.phoneNumber.trim().take(32),
                "email" to contact.email.trim().take(120),
                "contactUid" to contact.contactUid.trim().take(128),
                "approvedForLocation" to contact.approvedForLocation,
                "approvedForSos" to contact.approvedForSos,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTrustedContact(contactId: String): Result<Unit> {
        var path = "users/unauthenticated/trusted_contacts/$contactId"
        return try {
            val uid = requireUid()
            val ref = db.collection("users").document(uid)
                .collection("trusted_contacts").document(contactId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- OPT-IN TIME-LIMITED LOCATION SHARING ---

    suspend fun startTimeLimitedLocationShare(
        ownerDisplayName: String,
        approvedContacts: List<TrustedContact>,
        location: LocationSnapshot,
        durationMinutes: Int,
        label: String
    ): Result<LocationShareSession> {
        var path = "location_shares"
        return try {
            val uid = requireUid()
            require(approvedContacts.isNotEmpty()) {
                "Approve at least one trusted contact before sharing your location."
            }
            require(location.hasCoordinates) {
                "Valid GPS coordinates are required to start a location share."
            }
            val safeDuration = durationMinutes.coerceIn(5, 240)
            val shareId = "share_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val ref = db.collection("location_shares").document(shareId)
            path = ref.path

            val expiresAtDate = Date(System.currentTimeMillis() + safeDuration * 60_000L)
            val expiresAtTs = Timestamp(expiresAtDate)
            val contactUids = approvedContacts.map { it.contactUid.trim() }.filter { it.isNotBlank() }.take(10)
            val contactNames = approvedContacts.map { it.name.trim().take(60) }.filter { it.isNotBlank() }.take(10)

            val payload = mapOf(
                "shareId" to shareId,
                "ownerUid" to uid,
                "ownerDisplayName" to ownerDisplayName.trim().take(80).ifBlank { "SPC Traveler" },
                "approvedContactUids" to contactUids,
                "approvedContactNames" to contactNames,
                "latitude" to location.latitude,
                "longitude" to location.longitude,
                "accuracyMeters" to location.accuracyMeters.toDouble(),
                "label" to label.trim().take(120),
                "active" to true,
                "expiresAt" to expiresAtTs,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            appendAuditLog(
                actionType = "location_share_started",
                summary = "Started ${safeDuration}m opt-in location share with ${contactNames.joinToString(", ")}"
            )
            Result.success(
                LocationShareSession(
                    id = shareId,
                    shareId = shareId,
                    ownerUid = uid,
                    ownerDisplayName = ownerDisplayName,
                    approvedContactUids = contactUids,
                    approvedContactNames = contactNames,
                    latitude = location.latitude,
                    longitude = location.longitude,
                    accuracyMeters = location.accuracyMeters.toDouble(),
                    label = label,
                    active = true,
                    expiresAt = expiresAtTs
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeLocationShare(shareId: String): Result<Unit> {
        var path = "location_shares/$shareId"
        return try {
            requireUid()
            val ref = db.collection("location_shares").document(shareId)
            path = ref.path
            ref.update(
                mapOf(
                    "active" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            appendAuditLog(
                actionType = "location_share_revoked",
                summary = "Immediately revoked location share $shareId"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- SOS ALERT LOGGING (HONEST DELIVERY STATUS) ---

    suspend fun logSosAlert(
        membershipId: String,
        countryCode: String,
        emergencyType: String,
        note: String,
        location: LocationSnapshot?,
        includeLocation: Boolean,
        deliveryStatus: SosDeliveryStatus,
        trustedContactsCount: Int
    ): Result<String> {
        var path = "users/unauthenticated/sos_alerts"
        return try {
            val uid = requireUid()
            val alertId = "sos_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val ref = db.collection("users").document(uid)
                .collection("sos_alerts").document(alertId)
            path = ref.path
            val safeStatus = when (deliveryStatus) {
                SosDeliveryStatus.ACKNOWLEDGED_BY_SUPPORT -> SosDeliveryStatus.LOGGED_CLOUD.code
                else -> deliveryStatus.code
            }
            val hasLoc = includeLocation && location?.hasCoordinates == true
            val payload = mapOf(
                "alertId" to alertId,
                "userId" to uid,
                "membershipId" to membershipId.trim().take(64).ifBlank { "SPC-MEMBER" },
                "countryCode" to countryCode.trim().uppercase().ifBlank { "IN" },
                "emergencyType" to emergencyType.takeIf {
                    it in setOf("medical", "police", "fire", "travel_support", "general")
                }.orEmpty().ifBlank { "general" },
                "note" to note.trim().take(500),
                "latitude" to if (hasLoc) location!!.latitude else 0.0,
                "longitude" to if (hasLoc) location!!.longitude else 0.0,
                "accuracyMeters" to if (hasLoc) location!!.accuracyMeters.toDouble() else 0.0,
                "locationIncluded" to hasLoc,
                "deliveryStatus" to safeStatus,
                "trustedContactsNotifiedCount" to trustedContactsCount.coerceIn(0, 20).toLong(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            appendAuditLog(
                actionType = "sos_triggered",
                summary = "SOS ($emergencyType) in $countryCode — status=$safeStatus"
            )
            Result.success(alertId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- COUNTRY-WISE MODERATED TRAVEL COMMUNITY ---

    fun observeCountryCommunityPosts(countryCode: String): Flow<List<GuardianCommunityPost>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val cleanCode = countryCode.trim().uppercase().ifBlank { "VN" }
        val scopeToken = "country:$cleanCode"
        val path = "guardian_communities/$cleanCode/posts"
        emitAll(
            db.collection("guardian_communities").document(cleanCode)
                .collection("posts")
                .whereEqualTo("countryScope", scopeToken)
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull { doc ->
                        doc.toObject(
                            GuardianCommunityPost::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }.filter { it.moderationStatus != "removed" }
                        .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    (fsErr ?: error as? Exception)?.let { handleFirestoreError(it, OperationType.LIST, path) }
                    throw error
                }
        )
    }

    suspend fun createCommunityPost(
        countryCode: String,
        category: String,
        senderName: String,
        isVerifiedSupport: Boolean,
        sourceLanguageCode: String,
        sourceLanguageName: String,
        text: String,
        ageAppropriateOnly: Boolean
    ): Result<Unit> {
        val cleanCode = countryCode.trim().uppercase().ifBlank { "VN" }
        var path = "guardian_communities/$cleanCode/posts"
        return try {
            val uid = requireUid()
            val cleanText = text.trim().take(1500)
            require(cleanText.isNotEmpty()) { "Message cannot be empty." }
            val postId = "post_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val ref = db.collection("guardian_communities").document(cleanCode)
                .collection("posts").document(postId)
            path = ref.path
            val safeRole = if (isVerifiedSupport) "verified_support" else "member"
            val payload = mapOf(
                "postId" to postId,
                "countryCode" to cleanCode,
                "countryScope" to "country:$cleanCode",
                "category" to category.takeIf {
                    it in setOf("travel_info", "itinerary_announcement", "safety_update", "assistance")
                }.orEmpty().ifBlank { "travel_info" },
                "senderId" to uid,
                "senderName" to senderName.trim().take(80).ifBlank { "SPC Member" },
                "senderRole" to safeRole,
                "sourceLanguageCode" to sourceLanguageCode.trim().take(16).ifBlank { "en" },
                "sourceLanguageName" to sourceLanguageName.trim().take(60).ifBlank { "English" },
                "originalText" to cleanText,
                "ageAppropriateOnly" to ageAppropriateOnly,
                "moderationStatus" to "approved",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitModerationReport(
        targetType: String,
        targetId: String,
        countryCode: String,
        reason: String,
        details: String
    ): Result<Unit> {
        var path = "moderation_reports"
        return try {
            val uid = requireUid()
            val reportId = "rep_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val ref = db.collection("moderation_reports").document(reportId)
            path = ref.path
            val payload = mapOf(
                "reportId" to reportId,
                "reporterUid" to uid,
                "targetType" to if (targetType == "user") "user" else "post",
                "targetId" to targetId.trim().take(128),
                "countryCode" to countryCode.trim().uppercase().ifBlank { "VN" },
                "reason" to reason.takeIf {
                    it in setOf("harassment", "spam", "minor_safety", "misinformation", "privacy_violation")
                }.orEmpty().ifBlank { "harassment" },
                "details" to details.trim().take(600),
                "status" to "open",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            appendAuditLog("post_reported", "Reported $targetType ($targetId) for $reason")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- SUPPORT TICKETS & AUTHORIZED ADMINISTRATION ---

    suspend fun submitSupportRequest(
        requesterName: String,
        membershipId: String,
        countryCode: String,
        subject: String,
        details: String,
        priority: String
    ): Result<Unit> {
        var path = "support_requests"
        return try {
            val uid = requireUid()
            val ticketId = "tkt_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val ref = db.collection("support_requests").document(ticketId)
            path = ref.path
            val payload = mapOf(
                "ticketId" to ticketId,
                "requesterUid" to uid,
                "requesterName" to requesterName.trim().take(80).ifBlank { "SPC Member" },
                "membershipId" to membershipId.trim().take(64).ifBlank { "SPC-MEMBER" },
                "countryCode" to countryCode.trim().uppercase().ifBlank { "IN" },
                "subject" to subject.trim().take(120),
                "details" to details.trim().take(1200),
                "priority" to if (priority == "urgent") "urgent" else "normal",
                "status" to "open",
                "supportNote" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeMySupportRequests(): Flow<List<SupportRequestTicket>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "support_requests"
        emitAll(
            db.collection("support_requests")
                .whereEqualTo("requesterUid", uid)
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull {
                        it.toObject(SupportRequestTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }.sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    (fsErr ?: error as? Exception)?.let { handleFirestoreError(it, OperationType.LIST, path) }
                    throw error
                }
        )
    }

    fun observeOfficialAdvisories(): Flow<List<OfficialTravelAdvisory>> = flow {
        if (auth.currentUser == null) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("travel_advisories")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull {
                        it.toObject(OfficialTravelAdvisory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        )
    }

    fun observeGroupItineraries(): Flow<List<GroupItineraryRecord>> = flow {
        if (auth.currentUser == null) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("group_itineraries")
                .snapshots()
                .map { snap ->
                    snap.documents.mapNotNull {
                        it.toObject(GroupItineraryRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        )
    }

    suspend fun publishOfficialAdvisory(
        countryCode: String,
        title: String,
        summary: String,
        severity: String,
        sourceLabel: String
    ): Result<Unit> {
        var path = "travel_advisories"
        return try {
            val uid = requireUid()
            val advisoryId = "adv_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val ref = db.collection("travel_advisories").document(advisoryId)
            path = ref.path
            val payload = mapOf(
                "advisoryId" to advisoryId,
                "countryCode" to countryCode.trim().uppercase().ifBlank { "VN" },
                "title" to title.trim().take(120),
                "summary" to summary.trim().take(600),
                "severity" to severity.takeIf { it in setOf("info", "caution", "high_alert") }.orEmpty().ifBlank { "info" },
                "sourceLabel" to sourceLabel.trim().take(100).ifBlank { "SPC Verified Safety Desk" },
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            appendAuditLog("admin_action", "Published official advisory $advisoryId for $countryCode")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun publishVerifiedEmergencyDirectory(entry: VerifiedEmergencyDirectoryEntry): Result<Unit> {
        val code = entry.countryCode.trim().uppercase().ifBlank { "VN" }
        var path = "verified_emergencies/$code"
        return try {
            val uid = requireUid()
            val ref = db.collection("verified_emergencies").document(code)
            path = ref.path
            val payload = mapOf(
                "countryCode" to code,
                "countryName" to entry.countryName.trim().take(80),
                "policeNumber" to entry.policeNumber.trim().take(32),
                "ambulanceNumber" to entry.ambulanceNumber.trim().take(32),
                "fireNumber" to entry.fireNumber.trim().take(32),
                "touristPoliceNumber" to entry.touristPoliceNumber.trim().take(32),
                "spcSupportPhone" to entry.spcSupportPhone.trim().take(32),
                "verificationSource" to entry.verificationSource.trim().take(120),
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            appendAuditLog("admin_action", "Updated verified emergency directory for $code")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
