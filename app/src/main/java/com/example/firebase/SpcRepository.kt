package com.example.firebase

import android.content.Context
import com.example.R
import com.example.data.CommunityMessage
import com.example.data.CountryOption
import com.example.data.InterestTrack
import com.example.data.LanguageOption
import com.example.data.MemberProfile
import com.example.data.SpcChannel
import com.example.data.TrainingProgress
import com.example.data.TravelBooking
import com.example.network.SpcMembershipLocalStore
import com.example.network.SpcMembershipSyncManager
import com.example.network.SpcRemoteBookingDto
import com.example.network.SpcRemoteMemberDto
import com.example.network.SpcSyncException
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SpcRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : SpcMembershipLocalStore {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing Firestore.")

    // --- MEMBER PROFILE (/users/{userId}) ---

    fun observeMemberProfile(userId: String): Flow<MemberProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            MemberProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Creates a local/pending-link member profile when the member chooses to enter the app
     * before the skyprosperityclub.com API is connected. Never invents a fake SPC Membership ID
     * (explicitly marked UNLINKED until verified with skyprosperityclub.com).
     */
    suspend fun createMemberProfile(
        displayName: String,
        country: CountryOption,
        language: LanguageOption,
        track: InterestTrack
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(60)
            require(cleanName.length >= 2) { "Display name must be at least 2 characters." }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "membershipId" to "UNLINKED",
                "membershipStatus" to "unlinked",
                "cardNumber" to "",
                "cardValidThru" to "",
                "accountSource" to "pending_link",
                "membershipVerified" to false,
                "displayName" to cleanName,
                "countryCode" to country.code,
                "countryName" to country.name.take(80),
                "countryFlag" to country.flag.take(16),
                "nativeLanguageCode" to language.code.take(16),
                "nativeLanguageName" to language.displayLabel.take(60),
                "interestTrack" to track.key,
                "membershipTier" to "explorer",
                "totalXp" to 0L,
                "completedModulesCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    /**
     * Atomically claims /membership_index/{membershipId} (if not already owned by this UID) and
     * synchronizes the authoritative SPC MemberProfile + TravelBookings into the named Firestore
     * database without ever generating a duplicate membership ID.
     */
    override suspend fun syncAuthoritativeWebsiteMember(
        userId: String,
        remoteMember: SpcRemoteMemberDto,
        accountSource: String
    ): Result<MemberProfile> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId()
            if (uid != userId) {
                return Result.failure(
                    SpcSyncException.Unauthorized("Authenticated UID does not match target profile UID.")
                )
            }

            val mid = remoteMember.membershipId.trim()
            val (country, language) = SpcMembershipSyncManager.resolveCountryAndLanguage(remoteMember)
            val track = InterestTrack.fromKey(remoteMember.interestTrack)
            val tier = SpcMembershipSyncManager.normalizeTier(
                remoteMember.membershipCard?.tier?.ifBlank { remoteMember.membershipTier }
                    ?: remoteMember.membershipTier
            )
            val status = SpcMembershipSyncManager.normalizeMembershipStatus(
                remoteMember.membershipCard?.status?.ifBlank { remoteMember.membershipStatus }
                    ?: remoteMember.membershipStatus
            )
            val cleanName = remoteMember.displayName.trim().take(60)
            val cardNumber = remoteMember.membershipCard?.cardNumber?.trim()?.take(40).orEmpty()
            val cardValidThru = remoteMember.membershipCard?.validThru?.trim()?.take(24).orEmpty()
            val normalizedSource = when (accountSource) {
                "website_synced", "google_linked", "app_registered" -> accountSource
                else -> "website_synced"
            }

            val userRef = db.collection("users").document(uid)
            val indexRef = db.collection("membership_index").document(mid)

            docPath = userRef.path
            val existingUserSnap = userRef.get().await()
            val existingProfile = if (existingUserSnap.exists()) {
                existingUserSnap.toObject(MemberProfile::class.java)
            } else {
                null
            }

            // Prevent overwriting an already-linked different SPC Membership ID on the same Firebase account
            if (existingProfile != null &&
                existingProfile.membershipId.isNotBlank() &&
                existingProfile.membershipId != "UNLINKED" &&
                existingProfile.membershipId != mid
            ) {
                return Result.failure(
                    SpcSyncException.DuplicateConflict(
                        "This account is already linked to SPC Membership ID ${existingProfile.membershipId} and cannot be reassigned to $mid."
                    )
                )
            }

            // Check whether this UID already owns the membership_index lock
            val alreadyOwnsLock = try {
                val indexSnap = indexRef.get().await()
                indexSnap.exists() && indexSnap.getString("userId") == uid
            } catch (_: FirebaseFirestoreException) {
                // PERMISSION_DENIED on get means either doc does not exist or belongs to another user;
                // batch.set below will succeed ONLY if doc does not exist (rules block overwrite!)
                false
            }

            val batch = db.batch()
            if (!alreadyOwnsLock) {
                docPath = indexRef.path
                batch.set(
                    indexRef,
                    mapOf(
                        "membershipId" to mid,
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            docPath = userRef.path
            if (existingProfile == null) {
                batch.set(
                    userRef,
                    mapOf(
                        "userId" to uid,
                        "membershipId" to mid,
                        "membershipStatus" to status,
                        "cardNumber" to cardNumber,
                        "cardValidThru" to cardValidThru,
                        "accountSource" to normalizedSource,
                        "membershipVerified" to true,
                        "displayName" to cleanName,
                        "countryCode" to country.code,
                        "countryName" to country.name.take(80),
                        "countryFlag" to country.flag.take(16),
                        "nativeLanguageCode" to language.code.take(16),
                        "nativeLanguageName" to language.displayLabel.take(60),
                        "interestTrack" to track.key,
                        "membershipTier" to tier,
                        "totalXp" to 0L,
                        "completedModulesCount" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else if (existingProfile.membershipId == "UNLINKED") {
                // Action 3: One-time verified link from UNLINKED -> authoritative membershipId
                batch.update(
                    userRef,
                    mapOf(
                        "membershipId" to mid,
                        "membershipStatus" to status,
                        "cardNumber" to cardNumber,
                        "cardValidThru" to cardValidThru,
                        "accountSource" to normalizedSource,
                        "membershipVerified" to true,
                        "displayName" to cleanName,
                        "countryCode" to country.code,
                        "countryName" to country.name.take(80),
                        "countryFlag" to country.flag.take(16),
                        "nativeLanguageCode" to language.code.take(16),
                        "nativeLanguageName" to language.displayLabel.take(60),
                        "interestTrack" to track.key,
                        "membershipTier" to tier,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                // Action 4: Refresh authoritative profile & card fields while preserving immutable membershipId
                batch.update(
                    userRef,
                    mapOf(
                        "membershipStatus" to status,
                        "cardNumber" to cardNumber,
                        "cardValidThru" to cardValidThru,
                        "accountSource" to normalizedSource,
                        "displayName" to cleanName,
                        "countryCode" to country.code,
                        "countryName" to country.name.take(80),
                        "countryFlag" to country.flag.take(16),
                        "nativeLanguageCode" to language.code.take(16),
                        "nativeLanguageName" to language.displayLabel.take(60),
                        "interestTrack" to track.key,
                        "membershipTier" to tier,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            try {
                batch.commit().await()
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED && !alreadyOwnsLock) {
                    return Result.failure(
                        SpcSyncException.DuplicateConflict(
                            "SPC Membership ID $mid is already linked to another Firebase account. Duplicate claims are blocked."
                        )
                    )
                }
                throw e
            }

            // Upsert authoritative travel bookings under /users/{uid}/travel_bookings/{bookingId}
            val remoteBookings = remoteMember.travelBookings.orEmpty()
            if (remoteBookings.isNotEmpty()) {
                upsertSyncedTravelBookings(uid, mid, remoteBookings).getOrThrow()
            }

            val syncedProfile = MemberProfile(
                id = uid,
                userId = uid,
                membershipId = mid,
                membershipStatus = status,
                cardNumber = cardNumber,
                cardValidThru = cardValidThru,
                accountSource = normalizedSource,
                membershipVerified = true,
                displayName = cleanName,
                countryCode = country.code,
                countryName = country.name,
                countryFlag = country.flag,
                nativeLanguageCode = language.code,
                nativeLanguageName = language.displayLabel,
                interestTrack = track.key,
                membershipTier = tier,
                totalXp = existingProfile?.totalXp ?: 0L,
                completedModulesCount = existingProfile?.completedModulesCount ?: 0L
            )
            Result.success(syncedProfile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: SpcSyncException) {
            Result.failure(e)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMemberPreferences(
        displayName: String,
        country: CountryOption,
        language: LanguageOption,
        track: InterestTrack
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim().take(60)
            require(cleanName.length >= 2) { "Display name must be at least 2 characters." }
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val updates = mapOf(
                "displayName" to cleanName,
                "countryCode" to country.code,
                "countryName" to country.name.take(80),
                "countryFlag" to country.flag.take(16),
                "nativeLanguageCode" to language.code.take(16),
                "nativeLanguageName" to language.displayLabel.take(60),
                "interestTrack" to track.key,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- TRAVEL BOOKINGS (/users/{userId}/travel_bookings/{bookingId}) ---

    fun observeTravelBookings(userId: String): Flow<List<TravelBooking>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$userId/travel_bookings"
        emitAll(
            db.collection("users").document(userId)
                .collection("travel_bookings")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TravelBooking::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.checkInDate }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertSyncedTravelBookings(
        userId: String,
        membershipId: String,
        bookings: List<SpcRemoteBookingDto>
    ): Result<Unit> {
        var docPath = "users/$userId/travel_bookings"
        return try {
            val uid = requireUserId()
            if (uid != userId) {
                return Result.failure(
                    SpcSyncException.Unauthorized("Cannot write travel bookings for another user.")
                )
            }
            val collectionRef = db.collection("users").document(uid).collection("travel_bookings")
            val existingIds = collectionRef.get().await().documents.map { it.id }.toSet()
            val batch = db.batch()
            bookings.forEach { dto ->
                val safeId = dto.bookingId.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(64)
                if (safeId.isBlank()) return@forEach
                val docRef = collectionRef.document(safeId)
                docPath = docRef.path
                val normalizedStatus = SpcMembershipSyncManager.normalizeBookingStatus(dto.status)
                val safeGuests = dto.guestCount.coerceIn(1, 50).toLong()
                if (existingIds.contains(safeId)) {
                    batch.update(
                        docRef,
                        mapOf(
                            "bookingCode" to dto.bookingCode.trim().take(40).ifBlank { safeId },
                            "destination" to dto.destination.trim().take(100).ifBlank { "Global Corridor" },
                            "resortName" to dto.resortName.trim().take(120).ifBlank { "SPC Partner Resort" },
                            "checkInDate" to dto.checkInDate.trim().take(32).ifBlank { "TBD" },
                            "checkOutDate" to dto.checkOutDate.trim().take(32).ifBlank { "TBD" },
                            "status" to normalizedStatus,
                            "guestCount" to safeGuests,
                            "itineraryNotes" to dto.itineraryNotes.trim().take(500),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    batch.set(
                        docRef,
                        mapOf(
                            "bookingId" to safeId,
                            "membershipId" to membershipId,
                            "bookingCode" to dto.bookingCode.trim().take(40).ifBlank { safeId },
                            "destination" to dto.destination.trim().take(100).ifBlank { "Global Corridor" },
                            "resortName" to dto.resortName.trim().take(120).ifBlank { "SPC Partner Resort" },
                            "checkInDate" to dto.checkInDate.trim().take(32).ifBlank { "TBD" },
                            "checkOutDate" to dto.checkOutDate.trim().take(32).ifBlank { "TBD" },
                            "status" to normalizedStatus,
                            "guestCount" to safeGuests,
                            "itineraryNotes" to dto.itineraryNotes.trim().take(500),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- TRAINING PROGRESS (/users/{userId}/training_progress/{moduleId}) ---

    fun observeTrainingProgress(userId: String): Flow<List<TrainingProgress>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$userId/training_progress"
        emitAll(
            db.collection("users").document(userId)
                .collection("training_progress")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TrainingProgress::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveTrainingProgress(
        moduleId: String,
        completed: Boolean,
        audioProgressPercent: Int,
        quizScorePercent: Int,
        xpRewardIfCompleted: Int,
        languageCode: String,
        existingProgress: TrainingProgress?,
        allExistingProgress: List<TrainingProgress>
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/training_progress/$moduleId"
        return try {
            val uid = requireUserId()
            require(moduleId.isNotBlank() && moduleId.length <= 64) { "Invalid module ID." }
            val safeAudio = audioProgressPercent.coerceIn(0, 100).toLong()
            val safeScore = quizScorePercent.coerceIn(0, 100).toLong()
            val safeLang = languageCode.take(16).ifBlank { "en" }

            val mergedCompleted = (existingProgress?.completed == true) || completed
            val mergedAudio = maxOf(existingProgress?.audioProgressPercent ?: 0L, safeAudio)
            val mergedBestScore = maxOf(existingProgress?.bestQuizScore ?: 0L, safeScore)
            val mergedAttempts = (existingProgress?.quizAttempts ?: 0L) + if (quizScorePercent >= 0) 1L else 0L
            val mergedXp = if (mergedCompleted) {
                maxOf(existingProgress?.xpEarned ?: 0L, xpRewardIfCompleted.toLong())
            } else {
                maxOf(existingProgress?.xpEarned ?: 0L, (mergedAudio / 2L).coerceAtMost(50L))
            }

            val docRef = db.collection("users").document(uid)
                .collection("training_progress").document(moduleId)
            docPath = docRef.path

            if (existingProgress == null) {
                val createPayload = mapOf(
                    "moduleId" to moduleId,
                    "completed" to mergedCompleted,
                    "audioProgressPercent" to mergedAudio,
                    "bestQuizScore" to mergedBestScore,
                    "quizAttempts" to mergedAttempts.coerceAtMost(1000L),
                    "lastLanguageCode" to safeLang,
                    "xpEarned" to mergedXp.coerceIn(0L, 10000L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createPayload).await()
            } else {
                val updatePayload = mapOf(
                    "completed" to mergedCompleted,
                    "audioProgressPercent" to mergedAudio,
                    "bestQuizScore" to mergedBestScore,
                    "quizAttempts" to mergedAttempts.coerceAtMost(1000L),
                    "lastLanguageCode" to safeLang,
                    "xpEarned" to mergedXp.coerceIn(0L, 10000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updatePayload).await()
            }

            // Recompute total XP, completed modules count, and tier for profile summary
            val updatedByModule = allExistingProgress.associateBy { it.moduleId }.toMutableMap()
            updatedByModule[moduleId] = TrainingProgress(
                moduleId = moduleId,
                completed = mergedCompleted,
                audioProgressPercent = mergedAudio,
                bestQuizScore = mergedBestScore,
                quizAttempts = mergedAttempts,
                lastLanguageCode = safeLang,
                xpEarned = mergedXp
            )
            val totalXp = updatedByModule.values.sumOf { it.xpEarned }
            val completedCount = updatedByModule.values.count { it.completed }.toLong()
            val tier = when {
                completedCount >= 5L -> "visionary"
                completedCount >= 2L -> "ambassador"
                else -> "explorer"
            }

            val userRef = db.collection("users").document(uid)
            docPath = userRef.path
            userRef.update(
                mapOf(
                    "totalXp" to totalXp,
                    "completedModulesCount" to completedCount,
                    "membershipTier" to tier,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- COMMUNITY CHAT (/community_channels/{channelId}/messages/{messageId}) ---

    fun observeChannelMessages(channel: SpcChannel): Flow<List<CommunityMessage>> = flow {
        val uid = requireUserId()
        val channelId = channel.id
        val scopeToken = "club:$channelId"
        val path = "community_channels/$channelId/messages"
        emitAll(
            db.collection("community_channels").document(channelId)
                .collection("messages")
                .whereEqualTo("channelScope", scopeToken)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CommunityMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun sendChannelMessage(
        channel: SpcChannel,
        profile: MemberProfile,
        language: LanguageOption,
        text: String
    ): Result<Unit> {
        val channelId = channel.id
        var docPath = "community_channels/$channelId/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim()
            require(cleanText.isNotEmpty() && cleanText.length <= 1500) {
                "Message must be between 1 and 1500 characters."
            }
            val docRef = db.collection("community_channels").document(channelId)
                .collection("messages").document()
            docPath = docRef.path
            val payload = mapOf(
                "channelId" to channelId,
                "channelScope" to "club:$channelId",
                "senderId" to uid,
                "senderName" to profile.displayName.ifBlank { "SPC Member" }.take(60),
                "senderCountry" to profile.countryName.ifBlank { "Global" }.take(80),
                "senderCountryFlag" to profile.countryFlag.ifBlank { "🌐" }.take(16),
                "sourceLanguageCode" to language.code.take(16),
                "sourceLanguageName" to language.englishName.take(60),
                "originalText" to cleanText,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteChannelMessage(channel: SpcChannel, messageId: String): Result<Unit> {
        val docPath = "community_channels/${channel.id}/messages/$messageId"
        return try {
            requireUserId()
            require(messageId.isNotBlank()) { "Message ID cannot be blank." }
            db.collection("community_channels").document(channel.id)
                .collection("messages").document(messageId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
