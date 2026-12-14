package com.example.network

import com.example.data.CountryLanguageCatalog
import com.example.data.CountryOption
import com.example.data.InterestTrack
import com.example.data.LanguageOption
import com.example.data.MemberProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import retrofit2.Response
import java.io.IOException

/**
 * Typed domain exceptions surfaced by the SPC website membership sync pipeline.
 */
sealed class SpcSyncException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class Unauthorized(message: String) : SpcSyncException(message)
    class DuplicateConflict(message: String) : SpcSyncException(message)
    class EndpointUnavailable(message: String, cause: Throwable? = null) : SpcSyncException(message, cause)
    class InvalidData(message: String) : SpcSyncException(message)

    /**
     * Returned on AuthScreen when skyprosperityclub.com v90 verified the member's cookie session
     * and loaded their authoritative profile, and now needs Google Sign-In to complete Firebase sync
     * (because the staged Firebase custom-token bridge is not yet active on the published site).
     */
    class WebsiteVerifiedNeedsGoogleSignIn(
        val verifiedMember: SpcRemoteMemberDto,
        message: String
    ) : SpcSyncException(message)
}

/**
 * Abstraction over the live https://skyprosperityclub.com v90 HTTP API.
 */
interface SpcMembershipRemoteClient {
    suspend fun loginAndFetchMember(email: String, password: String): SpcAuthResponse
    suspend fun registerAndFetchMember(
        email: String,
        password: String,
        name: String,
        mobile: String,
        sponsor: String? = null,
        preferredCountryCode: String = "IN",
        preferredLanguageCode: String = "en",
        preferredTrack: String = "hospitality"
    ): SpcAuthResponse

    suspend fun fetchCurrentMemberDashboard(
        fallbackCountryCode: String = "IN",
        fallbackLanguageCode: String = "en",
        fallbackTrack: String = "hospitality"
    ): SpcRemoteMemberDto

    suspend fun logoutWebsiteSession()
}

/**
 * Abstraction over Firebase Auth custom token sign-in & current UID retrieval.
 */
interface SpcFirebaseAuthBridge {
    fun currentUserId(): String?
    fun currentUserEmail(): String?
    suspend fun signInWithCustomToken(customToken: String): String
}

/**
 * Abstraction over the Firestore persistence layer for atomic membership linking & booking sync.
 */
interface SpcMembershipLocalStore {
    suspend fun syncAuthoritativeWebsiteMember(
        userId: String,
        remoteMember: SpcRemoteMemberDto,
        accountSource: String
    ): Result<MemberProfile>
}

class FirebaseAuthBridgeImpl(
    private val auth: FirebaseAuth = Firebase.auth
) : SpcFirebaseAuthBridge {
    override fun currentUserId(): String? = auth.currentUser?.uid
    override fun currentUserEmail(): String? = auth.currentUser?.email

    override suspend fun signInWithCustomToken(customToken: String): String {
        val clean = customToken.trim()
        require(clean.isNotEmpty()) { "Firebase custom token must not be blank." }
        val result = auth.signInWithCustomToken(clean).await()
        return result.user?.uid
            ?: throw SpcSyncException.Unauthorized("Firebase custom authentication did not return a valid member UID.")
    }
}

/**
 * Real Retrofit client speaking directly to published skyprosperityclub.com v90 endpoints:
 * - POST /api/account/login -> __Host-sky_member session cookie
 * - POST /api/account/register -> __Host-sky_member session cookie
 * - GET  /api/member -> live member record, digital membership card & travelPayments
 * - POST /api/account/logout -> clears session cookie
 */
class RetrofitSpcMembershipClient(
    private val service: SpcMembershipRetrofitService = SpcMembershipApiFactory.create(),
    private val cookieJar: SpcInMemoryCookieJar = SpcMembershipApiFactory.sharedCookieJar
) : SpcMembershipRemoteClient {

    override suspend fun loginAndFetchMember(email: String, password: String): SpcAuthResponse {
        val loginRes = executeCall("member login") {
            service.loginAccount(SpcAccountLoginRequest(email = email, password = password))
        }
        if (!loginRes.ok) {
            throw SpcSyncException.Unauthorized(
                loginRes.error ?: "Invalid email or password on skyprosperityclub.com."
            )
        }

        val dashboard = executeCall("member dashboard fetch") {
            service.getMemberDashboard()
        }
        val member = SpcV90DashboardMapper.toRemoteMember(
            dashboard = dashboard,
            fallbackEmail = email
        )
        val customToken = loginRes.firebaseCustomToken?.takeIf { it.isNotBlank() }
            ?: dashboard.firebaseCustomToken?.takeIf { it.isNotBlank() }

        return SpcAuthResponse(
            firebaseCustomToken = customToken,
            existingMember = true,
            member = member
        )
    }

    override suspend fun registerAndFetchMember(
        email: String,
        password: String,
        name: String,
        mobile: String,
        sponsor: String?,
        preferredCountryCode: String,
        preferredLanguageCode: String,
        preferredTrack: String
    ): SpcAuthResponse {
        val registerRes = executeCall("member registration") {
            service.registerAccount(
                SpcAccountRegisterRequest(
                    email = email,
                    password = password,
                    name = name,
                    mobile = mobile,
                    sponsor = sponsor?.trim()?.takeIf { it.isNotEmpty() }
                )
            )
        }
        if (!registerRes.ok) {
            throw SpcSyncException.InvalidData(
                registerRes.error ?: "Registration was not accepted by skyprosperityclub.com."
            )
        }

        val dashboard = executeCall("new member dashboard fetch") {
            service.getMemberDashboard()
        }
        val member = SpcV90DashboardMapper.toRemoteMember(
            dashboard = dashboard,
            fallbackEmail = email,
            fallbackDisplayName = name,
            fallbackCountryCode = preferredCountryCode,
            fallbackLanguageCode = preferredLanguageCode,
            fallbackTrack = preferredTrack
        )
        val customToken = registerRes.firebaseCustomToken?.takeIf { it.isNotBlank() }
            ?: dashboard.firebaseCustomToken?.takeIf { it.isNotBlank() }

        return SpcAuthResponse(
            firebaseCustomToken = customToken,
            existingMember = false,
            member = member
        )
    }

    override suspend fun fetchCurrentMemberDashboard(
        fallbackCountryCode: String,
        fallbackLanguageCode: String,
        fallbackTrack: String
    ): SpcRemoteMemberDto {
        if (!cookieJar.hasActiveSessionCookie()) {
            throw SpcSyncException.Unauthorized(
                "Your skyprosperityclub.com website session expired. Tap 'Re-verify Website Session' to sign in and sync your latest card and travel payments."
            )
        }
        val dashboard = executeCall("member sync") {
            service.getMemberDashboard()
        }
        return SpcV90DashboardMapper.toRemoteMember(
            dashboard = dashboard,
            fallbackCountryCode = fallbackCountryCode,
            fallbackLanguageCode = fallbackLanguageCode,
            fallbackTrack = fallbackTrack
        )
    }

    override suspend fun logoutWebsiteSession() {
        try {
            if (cookieJar.hasActiveSessionCookie()) {
                service.logoutAccount()
            }
        } catch (_: Exception) {
            // Always clear local cookie jar even if network logout fails
        } finally {
            cookieJar.clear()
        }
    }

    private suspend fun <T> executeCall(
        operationName: String,
        call: suspend () -> Response<T>
    ): T {
        val response = try {
            call()
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            throw SpcSyncException.EndpointUnavailable(
                "Could not reach skyprosperityclub.com for $operationName. Please check your internet connection.",
                e
            )
        } catch (e: Exception) {
            throw SpcSyncException.EndpointUnavailable(
                "Unexpected error from skyprosperityclub.com during $operationName: ${e.localizedMessage ?: "connection error"}",
                e
            )
        }

        if (response.isSuccessful) {
            return response.body()
                ?: throw SpcSyncException.InvalidData("Empty response returned by skyprosperityclub.com.")
        }

        val serverErrorMsg = parseServerErrorMessage(response)

        throw when (response.code()) {
            401, 403 -> SpcSyncException.Unauthorized(
                serverErrorMsg
                    ?: "Authentication failed on skyprosperityclub.com (HTTP ${response.code()}). Check your email and password."
            )
            409 -> SpcSyncException.DuplicateConflict(
                serverErrorMsg
                    ?: "An account with this email already exists on skyprosperityclub.com. Please link your existing account instead of registering again."
            )
            in 400..499 -> {
                val msg = serverErrorMsg ?: "Request rejected by skyprosperityclub.com (HTTP ${response.code()})."
                if (msg.contains("already", ignoreCase = true) || msg.contains("exists", ignoreCase = true)) {
                    SpcSyncException.DuplicateConflict(msg)
                } else {
                    SpcSyncException.InvalidData(msg)
                }
            }
            else -> SpcSyncException.EndpointUnavailable(
                serverErrorMsg ?: "skyprosperityclub.com returned HTTP ${response.code()}. Please try again shortly."
            )
        }
    }

    private fun parseServerErrorMessage(response: Response<*>): String? {
        return try {
            val raw = response.errorBody()?.string()?.trim().orEmpty()
            if (raw.isBlank()) return null
            val adapter = SpcMembershipApiFactory.sharedMoshi.adapter(SpcErrorResponse::class.java)
            adapter.fromJson(raw)?.error?.trim()?.takeIf { it.isNotEmpty() }
        } catch (_: Exception) {
            null
        }
    }
}

/**
 * Pure mapper converting published skyprosperityclub.com v90 `GET /api/member` JSON into
 * our authoritative normalized member, digital card, and travel payment/booking records.
 */
object SpcV90DashboardMapper {

    fun toRemoteMember(
        dashboard: SpcV90MemberDashboardResponse,
        fallbackEmail: String = "",
        fallbackDisplayName: String = "",
        fallbackCountryCode: String = "IN",
        fallbackLanguageCode: String = "en",
        fallbackTrack: String = "hospitality"
    ): SpcRemoteMemberDto {
        val me = dashboard.me
            ?: throw SpcSyncException.InvalidData(
                dashboard.error
                    ?: "No active SPC member record was returned by skyprosperityclub.com for this account."
            )

        val card = dashboard.card
        val rawCardNumber = formatIdValue(card?.number)

        // Extract deterministic authoritative Membership ID from `me` or `card.number` (NEVER mint a random ID)
        val rawIdCandidate = listOfNotNull(
            formatIdValue(me["membershipId"]),
            formatIdValue(me["membership_id"]),
            formatIdValue(me["memberId"]),
            formatIdValue(me["member_id"]),
            formatIdValue(me["memberCode"]),
            formatIdValue(me["member_code"]),
            formatIdValue(me["referralCode"]),
            formatIdValue(me["referral_code"]),
            formatIdValue(me["code"]),
            rawCardNumber.takeIf { it.isNotBlank() },
            formatIdValue(me["id"])
        ).firstOrNull { it.isNotBlank() }
            ?: throw SpcSyncException.InvalidData(
                "skyprosperityclub.com did not return a Membership ID or card number for this account."
            )

        val normalizedMembershipId = normalizeMembershipId(rawIdCandidate)

        val displayName = listOfNotNull(
            card?.name?.trim()?.takeIf { it.length >= 2 },
            formatTextValue(me["name"]).takeIf { it.length >= 2 },
            formatTextValue(me["fullName"]).takeIf { it.length >= 2 },
            fallbackDisplayName.trim().takeIf { it.length >= 2 },
            formatTextValue(me["email"]).substringBefore("@").takeIf { it.length >= 2 },
            fallbackEmail.substringBefore("@").takeIf { it.length >= 2 }
        ).firstOrNull() ?: "SPC Member"

        val resolvedCountry = resolveCountryFromWebsite(
            rawCountry = card?.country ?: formatTextValue(me["country"]),
            fallbackCode = fallbackCountryCode
        )

        val rawLang = formatTextValue(me["nativeLanguageCode"])
            .ifBlank { formatTextValue(me["language"]) }
            .ifBlank { fallbackLanguageCode }
            .ifBlank { resolvedCountry.defaultLanguageCode }
        val resolvedLang = CountryLanguageCatalog.findLanguageByCode(rawLang)

        val rawTier = formatTextValue(me["membershipTier"])
            .ifBlank { formatTextValue(me["tier"]) }
            .ifBlank { formatTextValue(me["rank"]) }
        val tier = SpcMembershipSyncManager.normalizeTier(rawTier)

        val rawStatus = formatTextValue(me["membershipStatus"])
            .ifBlank { formatTextValue(me["status"]) }
            .ifBlank { if (card != null) "active" else "active" }
        val status = SpcMembershipSyncManager.normalizeMembershipStatus(rawStatus)

        val normalizedCard = if (card != null || rawCardNumber.isNotBlank()) {
            SpcRemoteCardDto(
                cardNumber = rawCardNumber.ifBlank { normalizedMembershipId },
                validThru = formatTextValue(me["validThru"]).ifBlank { "ACTIVE MEMBER" },
                status = status,
                tier = tier
            )
        } else {
            null
        }

        val mappedBookings = dashboard.travelPayments.orEmpty().mapIndexedNotNull { idx, payment ->
            mapTravelPaymentToBooking(payment, idx)
        }

        return SpcRemoteMemberDto(
            membershipId = normalizedMembershipId,
            displayName = displayName.take(60),
            countryCode = resolvedCountry.code,
            nativeLanguageCode = resolvedLang.code,
            interestTrack = InterestTrack.fromKey(
                formatTextValue(me["interestTrack"]).ifBlank { fallbackTrack }
            ).key,
            membershipTier = tier,
            membershipStatus = status,
            authenticatorActive = dashboard.authenticatorActive,
            membershipCard = normalizedCard,
            travelBookings = mappedBookings
        )
    }

    private fun mapTravelPaymentToBooking(
        payment: SpcV90TravelPaymentDto,
        index: Int
    ): SpcRemoteBookingDto? {
        val rawTx = payment.tx?.trim().orEmpty()
        val rawPkg = payment.packageName?.trim().orEmpty()
        if (rawTx.isBlank() && rawPkg.isBlank()) return null

        val safeTxId = rawTx.replace(Regex("[^a-zA-Z0-9_\\-]"), "").take(36)
        val bookingId = if (safeTxId.isNotBlank()) "tp_$safeTxId" else "tp_pkg_${index + 1}"
        val bookingCode = payment.bookingRef?.trim()?.take(40)?.takeIf { it.length >= 2 }
            ?: if (rawTx.isNotBlank()) "TX-${rawTx.take(12)}" else "SPC-PKG-${index + 1}"

        val isConfirmed = (payment.received ?: 0) == 1
        val amountText = payment.amount?.let {
            if (it % 1.0 == 0.0) "${it.toLong()} USDT" else "$it USDT"
        } ?: "USDT Package"

        val createdStr = formatTextValue(payment.created).take(32).ifBlank {
            if (isConfirmed) "Confirmed" else "Submitted"
        }

        val destination = rawPkg.ifBlank { "SPC Global Travel Package" }.take(100)
        val resortName = if (isConfirmed) {
            "SKY Prosperity Club • Confirmed Travel Package"
        } else {
            "SKY Prosperity Club • Awaiting Payment Verification"
        }

        val notes = buildString {
            append("Amount: $amountText")
            if (rawTx.isNotBlank()) append(" • Tx: ${rawTx.take(20)}")
            if (isConfirmed) append(" • Verified on skyprosperityclub.com")
            else append(" • Pending confirmation")
        }.take(500)

        return SpcRemoteBookingDto(
            bookingId = bookingId.take(64),
            bookingCode = bookingCode,
            destination = destination,
            resortName = resortName,
            checkInDate = createdStr.padEnd(4, ' ').trim().ifBlank { "Active" }.let {
                if (it.length < 4) "Plan" else it
            },
            checkOutDate = if (isConfirmed) "Verified" else "Pending",
            status = if (isConfirmed) "confirmed" else "pending",
            guestCount = 1,
            itineraryNotes = notes
        )
    }

    private fun resolveCountryFromWebsite(rawCountry: String?, fallbackCode: String): CountryOption {
        val clean = rawCountry?.trim().orEmpty()
        if (clean.isEmpty()) return CountryLanguageCatalog.findCountryByCode(fallbackCode)
        // Match by ISO code first
        CountryLanguageCatalog.countries.firstOrNull {
            it.code.equals(clean, ignoreCase = true)
        }?.let { return it }
        // Match by country display name (e.g., "India", "Vietnam", "United Arab Emirates")
        CountryLanguageCatalog.countries.firstOrNull {
            it.name.equals(clean, ignoreCase = true) ||
                it.name.contains(clean, ignoreCase = true)
        }?.let { return it }
        return CountryLanguageCatalog.findCountryByCode(fallbackCode)
    }

    fun normalizeMembershipId(raw: String): String {
        val sanitized = raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "-")
            .replace(Regex("-+"), "-")
            .trim('-')
        val withPrefix = if (sanitized.length < 4) "SPC-$sanitized" else sanitized
        return withPrefix.take(64)
    }

    private fun formatIdValue(value: Any?): String = when (value) {
        null -> ""
        is String -> value.trim()
        is Double -> if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
        is Number -> value.toString()
        else -> value.toString().trim()
    }

    private fun formatTextValue(value: Any?): String = when (value) {
        null -> ""
        is String -> value.trim()
        is Double -> if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
        else -> value.toString().trim()
    }
}

/**
 * Coordinates live authentication, verified account linking, authoritative registration, and
 * travel-payment/card synchronization between https://skyprosperityclub.com (v90) and Firestore.
 */
class SpcMembershipSyncManager(
    private val remoteClient: SpcMembershipRemoteClient,
    private val localStore: SpcMembershipLocalStore,
    private val authBridge: SpcFirebaseAuthBridge
) {
    /**
     * Flow 1: Existing SPC Website Member Sign-In from AuthScreen.
     * Calls live POST /api/account/login + GET /api/member on skyprosperityclub.com.
     * - If the staged Firebase custom-token bridge returns `firebaseCustomToken`, signs directly into
     *   Firebase and syncs to Firestore.
     * - Otherwise (published v90 cookie auth), verifies the account live, holds the verified session
     *   in memory (`SpcPendingWebsiteSession`), and prompts Google Sign-In to finish syncing without
     *   retyping credentials.
     */
    suspend fun authenticateExistingWebsiteMember(
        email: String,
        password: String
    ): Result<MemberProfile> {
        val cleanEmail = email.trim()
        if (!cleanEmail.contains("@") || password.length < 3) {
            return Result.failure(
                SpcSyncException.InvalidData("Enter the email address and password registered on skyprosperityclub.com.")
            )
        }

        return try {
            val authResponse = remoteClient.loginAndFetchMember(cleanEmail, password)
            validateAuthoritativeMember(authResponse.member)

            val customToken = authResponse.firebaseCustomToken?.trim().orEmpty()
            if (customToken.isNotEmpty()) {
                val firebaseUid = authBridge.signInWithCustomToken(customToken)
                SpcPendingWebsiteSession.clear()
                return localStore.syncAuthoritativeWebsiteMember(
                    userId = firebaseUid,
                    remoteMember = authResponse.member,
                    accountSource = "website_synced"
                )
            }

            // Published v90 uses __Host-sky_member session cookies without Firebase custom tokens yet.
            // Store the verified live SPC member session in memory so Google Sign-In auto-links it immediately.
            SpcPendingWebsiteSession.store(authResponse.member)
            Result.failure(
                SpcSyncException.WebsiteVerifiedNeedsGoogleSignIn(
                    verifiedMember = authResponse.member,
                    message = "Verified SPC Member ${authResponse.member.displayName} (ID: ${authResponse.member.membershipId}). Tap 'Sign in with Google' below to finish syncing your card and travel payments."
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Completes automatic linking right after Google Sign-In if the user already verified their
     * skyprosperityclub.com account on AuthScreen.
     */
    suspend fun completePendingVerifiedSessionIfPresent(): Result<MemberProfile>? {
        val pending = SpcPendingWebsiteSession.peek() ?: return null
        val uid = authBridge.currentUserId() ?: return null
        val result = localStore.syncAuthoritativeWebsiteMember(
            userId = uid,
            remoteMember = pending,
            accountSource = "google_linked"
        )
        if (result.isSuccess) {
            SpcPendingWebsiteSession.consume()
        }
        return result
    }

    /**
     * Flow 2: Verified Account Linking after Google Sign-In.
     * Verifies existing skyprosperityclub.com credentials via POST /api/account/login + GET /api/member
     * and atomically binds their existing Membership ID, card, and travelPayments to the signed-in
     * Firebase UID with zero duplicate accounts.
     */
    suspend fun verifyAndLinkExistingMember(
        email: String,
        password: String
    ): Result<MemberProfile> {
        val cleanEmail = email.trim()
        if (!cleanEmail.contains("@") || password.length < 3) {
            return Result.failure(
                SpcSyncException.InvalidData("Enter the email address and password registered on skyprosperityclub.com.")
            )
        }

        return try {
            val uid = authBridge.currentUserId()
                ?: return Result.failure(
                    SpcSyncException.Unauthorized("You must be signed in before linking an SPC membership.")
                )

            val response = remoteClient.loginAndFetchMember(cleanEmail, password)
            validateAuthoritativeMember(response.member)

            localStore.syncAuthoritativeWebsiteMember(
                userId = uid,
                remoteMember = response.member,
                accountSource = "google_linked"
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Flow 3: Synchronized New Member Registration via live POST /api/account/register + GET /api/member.
     * Enforces skyprosperityclub.com v90 password rules (3–7 alphanumeric, upper + lower + digit)
     * and uses only the authoritative Membership ID returned by the backend.
     */
    suspend fun registerNewAuthoritativeMember(
        displayName: String,
        email: String,
        password: String,
        mobileWithCountryCode: String,
        sponsorCode: String?,
        country: CountryOption,
        language: LanguageOption,
        track: InterestTrack
    ): Result<MemberProfile> {
        val cleanName = displayName.trim()
        val cleanEmail = email.trim()
        val cleanMobile = mobileWithCountryCode.trim()

        if (cleanName.length < 2) {
            return Result.failure(SpcSyncException.InvalidData("Full name must be at least 2 characters."))
        }
        if (!cleanEmail.contains("@")) {
            return Result.failure(SpcSyncException.InvalidData("Enter a valid email address."))
        }
        if (cleanMobile.length < 7) {
            return Result.failure(
                SpcSyncException.InvalidData("Enter your mobile number including country code (e.g. +919876543210).")
            )
        }
        val passwordError = validateV90Password(password)
        if (passwordError != null) {
            return Result.failure(SpcSyncException.InvalidData(passwordError))
        }

        return try {
            val uid = authBridge.currentUserId()
                ?: return Result.failure(
                    SpcSyncException.Unauthorized("Sign in with Google first to register with SKY Prosperity Club.")
                )

            val response = remoteClient.registerAndFetchMember(
                email = cleanEmail,
                password = password,
                name = cleanName.take(60),
                mobile = cleanMobile.take(24),
                sponsor = sponsorCode?.trim()?.takeIf { it.isNotEmpty() },
                preferredCountryCode = country.code,
                preferredLanguageCode = language.code,
                preferredTrack = track.key
            )
            validateAuthoritativeMember(response.member)

            localStore.syncAuthoritativeWebsiteMember(
                userId = uid,
                remoteMember = response.member,
                accountSource = "app_registered"
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Flow 4: Re-sync card, authenticator standing, and travelPayments from live GET /api/member.
     */
    suspend fun refreshMemberFromWebsite(existingProfile: MemberProfile): Result<MemberProfile> {
        if (!existingProfile.membershipVerified || existingProfile.membershipId == "UNLINKED") {
            return Result.failure(
                SpcSyncException.Unauthorized("Link your SPC Membership ID before syncing with skyprosperityclub.com.")
            )
        }

        return try {
            val uid = authBridge.currentUserId()
                ?: return Result.failure(
                    SpcSyncException.Unauthorized("User session expired. Please sign in again.")
                )
            if (uid != existingProfile.userId) {
                return Result.failure(
                    SpcSyncException.Unauthorized("Unauthorized cross-account synchronization attempt blocked.")
                )
            }

            val remoteMember = remoteClient.fetchCurrentMemberDashboard(
                fallbackCountryCode = existingProfile.countryCode,
                fallbackLanguageCode = existingProfile.nativeLanguageCode,
                fallbackTrack = existingProfile.interestTrack
            )
            validateAuthoritativeMember(remoteMember)

            if (remoteMember.membershipId != existingProfile.membershipId) {
                return Result.failure(
                    SpcSyncException.DuplicateConflict(
                        "Sync halted: website session belongs to SPC ID ${remoteMember.membershipId}, which does not match your linked ID ${existingProfile.membershipId}."
                    )
                )
            }

            localStore.syncAuthoritativeWebsiteMember(
                userId = uid,
                remoteMember = remoteMember,
                accountSource = existingProfile.accountSource.ifBlank { "google_linked" }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun clearWebsiteSession() {
        SpcPendingWebsiteSession.clear()
        remoteClient.logoutWebsiteSession()
    }

    companion object {
        private val MEMBERSHIP_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{4,64}$")
        private val ALPHANUMERIC_ONLY_REGEX = Regex("^[a-zA-Z0-9]+$")

        /**
         * Published skyprosperityclub.com v90 password requirement:
         * 3–7 alphanumeric characters, including an uppercase letter, a lowercase letter, and a digit.
         */
        fun validateV90Password(password: String): String? {
            if (password.length !in 3..7 || !ALPHANUMERIC_ONLY_REGEX.matches(password)) {
                return "SPC website password must be 3–7 letters and digits only (no spaces or symbols)."
            }
            if (!password.any { it.isUpperCase() } ||
                !password.any { it.isLowerCase() } ||
                !password.any { it.isDigit() }
            ) {
                return "SPC website password must include at least 1 uppercase letter, 1 lowercase letter, and 1 digit (e.g. Sky2026)."
            }
            return null
        }

        fun validateAuthoritativeMember(member: SpcRemoteMemberDto) {
            val mid = member.membershipId.trim()
            if (mid.equals("UNLINKED", ignoreCase = true) || !MEMBERSHIP_ID_REGEX.matches(mid)) {
                throw SpcSyncException.InvalidData(
                    "Invalid authoritative SPC Membership ID returned by skyprosperityclub.com."
                )
            }
            if (member.displayName.trim().length < 2) {
                throw SpcSyncException.InvalidData("Member display name is missing or invalid.")
            }
        }

        fun normalizeTier(raw: String): String = when (raw.lowercase().trim()) {
            "visionary", "platinum", "founder", "diamond" -> "visionary"
            "ambassador", "gold", "silver", "executive" -> "ambassador"
            else -> "explorer"
        }

        fun normalizeMembershipStatus(raw: String): String = when (raw.lowercase().trim()) {
            "lifetime", "permanent" -> "lifetime"
            "pending", "review" -> "pending"
            else -> "active"
        }

        fun normalizeBookingStatus(raw: String): String = when (raw.lowercase().trim()) {
            "confirmed", "approved" -> "confirmed"
            "quoted", "quote" -> "quoted"
            "completed", "past" -> "completed"
            "cancelled", "canceled" -> "cancelled"
            else -> "pending"
        }

        fun resolveCountryAndLanguage(member: SpcRemoteMemberDto): Pair<CountryOption, LanguageOption> {
            val country = CountryLanguageCatalog.findCountryByCode(member.countryCode)
            val lang = CountryLanguageCatalog.findLanguageByCode(
                member.nativeLanguageCode.ifBlank { country.defaultLanguageCode }
            )
            return country to lang
        }
    }
}
