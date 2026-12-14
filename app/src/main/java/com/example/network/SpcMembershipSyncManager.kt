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
     * and loaded their full live dashboard snapshot (allowing immediate entry into the Live
     * Website Member Dashboard and optional one-tap Google Cloud Sync).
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

    suspend fun fetchCurrentLiveDashboardSnapshot(
        fallbackCountryCode: String = "IN",
        fallbackLanguageCode: String = "en",
        fallbackTrack: String = "hospitality"
    ): SpcLiveDashboardSnapshot {
        val member = fetchCurrentMemberDashboard(
            fallbackCountryCode = fallbackCountryCode,
            fallbackLanguageCode = fallbackLanguageCode,
            fallbackTrack = fallbackTrack
        )
        return SpcLiveSessionStore.current()?.takeIf { it.member.membershipId == member.membershipId }
            ?: SpcLiveDashboardSnapshot(member = member)
    }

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
 * - GET  /api/member -> full live member record, digital membership card, balance, wallet,
 *   deposits, commissions, withdrawals, ledger, uplines, tree, promos & travelPayments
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
        if (!loginRes.isOk) {
            throw SpcSyncException.Unauthorized(
                loginRes.error ?: "Invalid email or password on skyprosperityclub.com."
            )
        }

        val dashboard = executeCall("member dashboard fetch") {
            service.getMemberDashboard()
        }
        val snapshot = SpcV90DashboardMapper.toLiveDashboardSnapshot(
            dashboard = dashboard,
            fallbackEmail = email
        )
        SpcLiveSessionStore.update(snapshot)

        val customToken = loginRes.firebaseCustomToken?.takeIf { it.isNotBlank() }
            ?: (dashboard.firebaseCustomToken as? String)?.takeIf { it.isNotBlank() }

        return SpcAuthResponse(
            firebaseCustomToken = customToken,
            existingMember = true,
            member = snapshot.member,
            dashboardSnapshot = snapshot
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
        if (!registerRes.isOk) {
            throw SpcSyncException.InvalidData(
                registerRes.error ?: "Registration was not accepted by skyprosperityclub.com."
            )
        }

        val dashboard = executeCall("new member dashboard fetch") {
            service.getMemberDashboard()
        }
        val snapshot = SpcV90DashboardMapper.toLiveDashboardSnapshot(
            dashboard = dashboard,
            fallbackEmail = email,
            fallbackDisplayName = name,
            fallbackCountryCode = preferredCountryCode,
            fallbackLanguageCode = preferredLanguageCode,
            fallbackTrack = preferredTrack
        )
        SpcLiveSessionStore.update(snapshot)

        val customToken = registerRes.firebaseCustomToken?.takeIf { it.isNotBlank() }
            ?: (dashboard.firebaseCustomToken as? String)?.takeIf { it.isNotBlank() }

        return SpcAuthResponse(
            firebaseCustomToken = customToken,
            existingMember = false,
            member = snapshot.member,
            dashboardSnapshot = snapshot
        )
    }

    override suspend fun fetchCurrentMemberDashboard(
        fallbackCountryCode: String,
        fallbackLanguageCode: String,
        fallbackTrack: String
    ): SpcRemoteMemberDto {
        return fetchCurrentLiveDashboardSnapshot(
            fallbackCountryCode = fallbackCountryCode,
            fallbackLanguageCode = fallbackLanguageCode,
            fallbackTrack = fallbackTrack
        ).member
    }

    override suspend fun fetchCurrentLiveDashboardSnapshot(
        fallbackCountryCode: String,
        fallbackLanguageCode: String,
        fallbackTrack: String
    ): SpcLiveDashboardSnapshot {
        if (!cookieJar.hasActiveSessionCookie()) {
            throw SpcSyncException.Unauthorized(
                "Your skyprosperityclub.com website session expired. Sign in again to refresh your live records."
            )
        }
        val dashboard = executeCall("member sync") {
            service.getMemberDashboard()
        }
        val snapshot = SpcV90DashboardMapper.toLiveDashboardSnapshot(
            dashboard = dashboard,
            fallbackCountryCode = fallbackCountryCode,
            fallbackLanguageCode = fallbackLanguageCode,
            fallbackTrack = fallbackTrack
        )
        SpcLiveSessionStore.update(snapshot)
        return snapshot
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
            SpcLiveSessionStore.clear()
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
 * Coordinates live authentication, verified account linking, authoritative registration, and
 * full member record synchronization between https://skyprosperityclub.com (v90) and Firestore.
 */
class SpcMembershipSyncManager(
    private val remoteClient: SpcMembershipRemoteClient,
    private val localStore: SpcMembershipLocalStore,
    private val authBridge: SpcFirebaseAuthBridge
) {
    /**
     * Flow 1: Existing SPC Website Member Sign-In from AuthScreen.
     * Calls live POST /api/account/login + GET /api/member on skyprosperityclub.com.
     * - Stores the full live `SpcLiveDashboardSnapshot` in `SpcLiveSessionStore` so the app can
     *   immediately open the member's live SKY Prosperity Club dashboard and records.
     * - If the staged Firebase custom-token bridge returns `firebaseCustomToken`, signs directly into
     *   Firebase and syncs to Firestore.
     * - Otherwise (published v90 cookie auth), caches the verified member in `SpcPendingWebsiteSession`
     *   so optional Google Sign-In auto-links Firestore cloud sync without retyping credentials.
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

            val snapshot = authResponse.dashboardSnapshot
                ?: SpcLiveSessionStore.current()
                ?: SpcLiveDashboardSnapshot(member = authResponse.member, email = cleanEmail)
            SpcLiveSessionStore.update(snapshot)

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

            SpcPendingWebsiteSession.store(authResponse.member)
            Result.failure(
                SpcSyncException.WebsiteVerifiedNeedsGoogleSignIn(
                    verifiedMember = authResponse.member,
                    message = "Signed in as ${authResponse.member.displayName} (ID: ${authResponse.member.membershipId}). Loading your live SKY Prosperity Club dashboard..."
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Refreshes the active website member's live GET /api/member dashboard snapshot directly
     * from skyprosperityclub.com without requiring Firebase Auth.
     */
    suspend fun refreshLiveWebsiteDashboard(): Result<SpcLiveDashboardSnapshot> {
        return try {
            val current = SpcLiveSessionStore.current()
            val refreshed = remoteClient.fetchCurrentLiveDashboardSnapshot(
                fallbackCountryCode = current?.member?.countryCode ?: "IN",
                fallbackLanguageCode = current?.member?.nativeLanguageCode ?: "en",
                fallbackTrack = current?.member?.interestTrack ?: "hospitality"
            )
            validateAuthoritativeMember(refreshed.member)
            SpcLiveSessionStore.update(refreshed)
            Result.success(refreshed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Completes automatic linking right after Google Sign-In if the user already verified their
     * skyprosperityclub.com account on AuthScreen or inside WebsiteMemberDashboardShell.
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
     * Flow 4: Re-sync card, financial records, and travelPayments from live GET /api/member.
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
        SpcLiveSessionStore.clear()
        remoteClient.logoutWebsiteSession()
    }

    companion object {
        private val MEMBERSHIP_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{4,64}$")
        private val ALPHANUMERIC_ONLY_REGEX = Regex("^[a-zA-Z0-9]+$")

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
