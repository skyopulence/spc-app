package com.example

import com.example.data.CountryLanguageCatalog
import com.example.data.InterestTrack
import com.example.data.MemberProfile
import com.example.network.SpcAuthResponse
import com.example.network.SpcFirebaseAuthBridge
import com.example.network.SpcLiveSessionStore
import com.example.network.SpcMembershipApiFactory
import com.example.network.SpcMembershipLocalStore
import com.example.network.SpcMembershipRemoteClient
import com.example.network.SpcMembershipSyncManager
import com.example.network.SpcPendingWebsiteSession
import com.example.network.SpcRemoteBookingDto
import com.example.network.SpcRemoteMemberDto
import com.example.network.SpcSyncException
import com.example.network.SpcV90CardDto
import com.example.network.SpcV90DashboardMapper
import com.example.network.SpcV90MemberDashboardResponse
import com.example.network.SpcV90TravelPaymentDto
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Local JVM verification suite testing the live SKY Holistic Lifestyle (v90) integration:
 * 1. Published v90 GET /api/member JSON mapping (me, card, travelPayments, authenticatorActive)
 * 2. Existing member login with Firebase custom token AND cookie-based handoff -> Google Sign-In auto-link
 * 3. Verified Google account linking + duplicate Membership ID prevention
 * 4. Authoritative new member registration (/api/account/register) + v90 password validation (3-7 alnum)
 * 5. Profile & travel payment synchronization + mismatched ID protection
 * 6. Unauthorized access prevention & HTTPS host allowlist enforcement
 */
class SpcMembershipIntegrationTest {

    private lateinit var fakeRemote: FakeSpcV90RemoteClient
    private lateinit var fakeStore: FakeSpcLocalStore
    private lateinit var fakeAuth: FakeFirebaseAuthBridge
    private lateinit var syncManager: SpcMembershipSyncManager

    @Before
    fun setUp() {
        SpcPendingWebsiteSession.clear()
        SpcLiveSessionStore.clear()
        fakeRemote = FakeSpcV90RemoteClient()
        fakeStore = FakeSpcLocalStore()
        fakeAuth = FakeFirebaseAuthBridge()
        syncManager = SpcMembershipSyncManager(
            remoteClient = fakeRemote,
            localStore = fakeStore,
            authBridge = fakeAuth
        )
    }

    @After
    fun tearDown() {
        SpcPendingWebsiteSession.clear()
        SpcLiveSessionStore.clear()
    }

    @Test
    fun v90DashboardMapper_parsesRealMemberCardAndTravelPaymentsPayload() {
        val rawDashboard = SpcV90MemberDashboardResponse(
            me = mapOf(
                "id" to 42.0,
                "email" to "minh@skyprosperityclub.com",
                "name" to "Minh Nguyen",
                "country" to "Vietnam",
                "referralCode" to "SPC-VN-0042"
            ),
            card = SpcV90CardDto(
                number = 88420042.0,
                name = "Minh Nguyen",
                country = "Vietnam",
                photo = "data:image/jpeg;base64,/9j/4AAQ"
            ),
            travelPayments = listOf(
                SpcV90TravelPaymentDto(
                    tx = "0xabc123def4567890",
                    packageName = "Vietnam Coastal Retreat",
                    amount = 1500.0,
                    received = 1,
                    created = "2026-10-15",
                    bookingRef = "BK-VN-8841"
                ),
                SpcV90TravelPaymentDto(
                    tx = "0x999888777666555",
                    packageName = "Dubai Wellness Summit",
                    amount = 2200.0,
                    received = 0
                )
            ),
            authenticatorActive = true
        )

        val mapped = SpcV90DashboardMapper.toRemoteMember(rawDashboard)
        assertEquals("SPC-VN-0042", mapped.membershipId)
        assertEquals("Minh Nguyen", mapped.displayName)
        assertEquals("VN", mapped.countryCode)
        assertEquals("88420042", mapped.membershipCard?.cardNumber)
        assertTrue(mapped.authenticatorActive)
        assertEquals(2, mapped.travelBookings.size)
        assertEquals("confirmed", mapped.travelBookings[0].status)
        assertEquals("BK-VN-8841", mapped.travelBookings[0].bookingCode)
        assertEquals("pending", mapped.travelBookings[1].status)
    }

    @Test
    fun v90DashboardMapper_parsesFullFinancialAndNetworkRecordsIntoLiveSnapshot() {
        val rawDashboard = SpcV90MemberDashboardResponse(
            me = mapOf(
                "id" to 101.0,
                "email" to "sunil@skyprosperityclub.com",
                "name" to "Sunil Yadav",
                "mobile" to "+919876543210",
                "country" to "India",
                "referralCode" to "SKY-14F2FED597EF",
                "password_hash" to "SHOULD_BE_REDACTED"
            ),
            card = SpcV90CardDto(
                number = "88990011",
                name = "Sunil Yadav",
                country = "India",
                photo = "data:image/jpeg;base64,/9j/4AAQ"
            ),
            balance = 2450.75,
            wallet = mapOf("address" to "0xWallet123", "available" to 2450.75),
            deposits = listOf(
                mapOf("id" to 1, "amount" to 1000.0, "status" to "confirmed", "created" to "2026-11-01")
            ),
            commissions = listOf(
                mapOf("id" to 2, "amount" to 250.0, "description" to "Level 1 Bonus", "paid" to 1)
            ),
            inrCommissions = listOf(
                mapOf("id" to 3, "inr" to 15000.0, "description" to "India Partner Bonus", "status" to "paid")
            ),
            withdrawals = listOf(
                mapOf("id" to 4, "amount" to 500.0, "status" to "pending", "created" to "2026-12-01")
            ),
            ledger = listOf(
                mapOf("id" to 5, "type" to "Credit", "amount" to 250.0, "created" to "2026-11-15")
            ),
            uplines = listOf(
                mapOf("name" to "Global Founder", "code" to "SKY-0001")
            ),
            tree = listOf(
                mapOf(
                    "name" to "Aarav Sharma",
                    "code" to "SKY-TEAM-1",
                    "children" to listOf(mapOf("name" to "Neha Patel", "code" to "SKY-TEAM-2"))
                )
            ),
            promos = listOf(
                mapOf("title" to "Vietnam Retreat Q4", "status" to "active")
            ),
            authenticatorActive = true
        )

        val snapshot = SpcV90DashboardMapper.toLiveDashboardSnapshot(rawDashboard)
        assertEquals("SKY-14F2FED597EF", snapshot.member.membershipId)
        assertEquals("Sunil Yadav", snapshot.member.displayName)
        assertEquals("$2,450.75", snapshot.balanceDisplay)
        assertEquals(2, snapshot.walletSummary.size)
        assertEquals(1, snapshot.deposits.size)
        assertEquals(1, snapshot.commissions.size)
        assertEquals(1, snapshot.inrCommissions.size)
        assertEquals("₹15,000", snapshot.inrCommissions[0].amountText)
        assertEquals(1, snapshot.withdrawals.size)
        assertEquals(1, snapshot.ledger.size)
        assertEquals(1, snapshot.uplines.size)
        assertEquals(2, snapshot.teamMembers.size)
        assertEquals(1, snapshot.promos.size)
        assertTrue(snapshot.memberDetails.none { it.first.contains("Password", ignoreCase = true) })
    }

    @Test
    fun moshiDeserialization_handlesNullAdminAndNumericBooleansWithoutThrowing() {
        val rawJson = """
            {
              "me": {"id": 99, "name": "Sunil Yadav", "email": "sunil@example.com", "code": "SKY-14F2FED597EF"},
              "card": {"number": 123456, "name": "Sunil Yadav", "country": "India", "photo": null},
              "travelPayments": [{"tx": "0xabc", "package": "Bali Retreat", "amount": "1500", "received": 1}],
              "authenticatorActive": 0,
              "localLogin": 1,
              "admin": null,
              "balance": {"usd": 500},
              "deposits": [],
              "withdrawals": null,
              "commissions": [],
              "inrCommissions": [],
              "uplines": null,
              "tree": {},
              "ledger": [],
              "promos": []
            }
        """.trimIndent()

        val adapter = SpcMembershipApiFactory.sharedMoshi.adapter(SpcV90MemberDashboardResponse::class.java)
        val parsed = adapter.fromJson(rawJson)
        assertNotNull(parsed)
        val snapshot = SpcV90DashboardMapper.toLiveDashboardSnapshot(parsed!!)
        assertEquals("SKY-14F2FED597EF", snapshot.member.membershipId)
        assertEquals("$500", snapshot.balanceDisplay)
        assertEquals(1, snapshot.travelPayments.size)
        assertEquals("CONFIRMED", snapshot.travelPayments[0].statusText)
    }

    @Test
    fun existingMemberLogin_withStagedCustomToken_syncsDirectlyWithoutDuplicate() = runTest {
        fakeRemote.issueCustomToken = true

        val result = syncManager.authenticateExistingWebsiteMember(
            email = "minh@skyprosperityclub.com",
            password = "Sky2026"
        )

        assertTrue("Expected custom-token login to succeed: ${result.exceptionOrNull()}", result.isSuccess)
        val profile = result.getOrThrow()
        assertEquals("SPC-VN-0042", profile.membershipId)
        assertEquals("88420042", profile.cardNumber)
        assertEquals(1, fakeStore.membershipIndex.size)
        assertEquals(1, fakeStore.bookingsByUser[profile.userId]?.size)
    }

    @Test
    fun existingMemberLogin_onPublishedV90CookieAuth_cachesVerifiedSessionAndAutoLinksAfterGoogleSignIn() = runTest {
        fakeRemote.issueCustomToken = false

        // Step 1: User verifies real skyprosperityclub.com credentials on AuthScreen
        val preAuthResult = syncManager.authenticateExistingWebsiteMember(
            email = "minh@skyprosperityclub.com",
            password = "Sky2026"
        )
        assertTrue(preAuthResult.isFailure)
        val handoff = preAuthResult.exceptionOrNull()
        assertTrue(handoff is SpcSyncException.WebsiteVerifiedNeedsGoogleSignIn)
        assertNotNull(SpcPendingWebsiteSession.peek())
        assertNotNull(SpcLiveSessionStore.current())
        assertEquals("SPC-VN-0042", SpcLiveSessionStore.current()?.member?.membershipId)

        // Step 2: User completes Google Sign-In -> ViewModel auto-links pending verified session
        fakeAuth.signedInUid = "google_uid_minh"
        val autoLinkResult = syncManager.completePendingVerifiedSessionIfPresent()
        assertNotNull(autoLinkResult)
        assertTrue(autoLinkResult!!.isSuccess)
        assertEquals("SPC-VN-0042", autoLinkResult.getOrThrow().membershipId)
        assertEquals("google_uid_minh", fakeStore.membershipIndex["SPC-VN-0042"])
        assertNull(SpcPendingWebsiteSession.peek())
    }

    @Test
    fun verifiedAccountLinking_blocksDuplicateClaimOfExistingMembershipIdBySecondAccount() = runTest {
        // Alice links SPC-VN-0042
        fakeAuth.signedInUid = "google_uid_alice"
        val aliceLink = syncManager.verifyAndLinkExistingMember("minh@skyprosperityclub.com", "Sky2026")
        assertTrue(aliceLink.isSuccess)
        assertEquals("google_uid_alice", fakeStore.membershipIndex["SPC-VN-0042"])

        // Bob tries to claim the exact same SPC-VN-0042 -> BLOCKED
        fakeAuth.signedInUid = "google_uid_bob"
        val bobDuplicate = syncManager.verifyAndLinkExistingMember("minh@skyprosperityclub.com", "Sky2026")
        assertTrue(bobDuplicate.isFailure)
        assertTrue(bobDuplicate.exceptionOrNull() is SpcSyncException.DuplicateConflict)
        assertEquals("google_uid_alice", fakeStore.membershipIndex["SPC-VN-0042"])
    }

    @Test
    fun newMemberRegistration_enforcesV90PasswordRule_andRegistersAuthoritativelyWithoutDuplicates() = runTest {
        fakeAuth.signedInUid = "google_uid_priya"
        val india = CountryLanguageCatalog.findCountryByCode("IN")
        val hindi = CountryLanguageCatalog.findLanguageByCode("hi")

        // Reject invalid v90 passwords (too long, missing uppercase, contains symbol)
        assertNotNull(SpcMembershipSyncManager.validateV90Password("TooLongPassword1"))
        assertNotNull(SpcMembershipSyncManager.validateV90Password("sky2026"))
        assertNotNull(SpcMembershipSyncManager.validateV90Password("Sky@26"))
        assertNull(SpcMembershipSyncManager.validateV90Password("Sky2026"))

        val regResult = syncManager.registerNewAuthoritativeMember(
            displayName = "Priya Verma",
            email = "priya@example.com",
            password = "Sky2026",
            mobileWithCountryCode = "+919876543210",
            sponsorCode = "SPC-VN-0042",
            country = india,
            language = hindi,
            track = InterestTrack.ACADEMY
        )

        assertTrue("Expected authoritative registration to succeed: ${regResult.exceptionOrNull()}", regResult.isSuccess)
        val profile = regResult.getOrThrow()
        assertEquals("SPC-NEW-1001", profile.membershipId)
        assertEquals("hi", profile.nativeLanguageCode)
        assertEquals("app_registered", profile.accountSource)

        // Duplicate registration with same email rejected with DuplicateConflict
        val dupReg = syncManager.registerNewAuthoritativeMember(
            displayName = "Priya Verma",
            email = "priya@example.com",
            password = "Sky2026",
            mobileWithCountryCode = "+919876543210",
            sponsorCode = null,
            country = india,
            language = hindi,
            track = InterestTrack.ACADEMY
        )
        assertTrue(dupReg.isFailure)
        assertTrue(dupReg.exceptionOrNull() is SpcSyncException.DuplicateConflict)
    }

    @Test
    fun profileSynchronization_andUnauthorizedAccessPrevention() = runTest {
        // 1. Invalid credentials rejected
        val badLogin = syncManager.authenticateExistingWebsiteMember("minh@skyprosperityclub.com", "Bad1")
        assertTrue(badLogin.exceptionOrNull() is SpcSyncException.Unauthorized)

        // 2. Unauthenticated linking rejected
        fakeAuth.signedInUid = null
        assertTrue(
            syncManager.verifyAndLinkExistingMember("minh@skyprosperityclub.com", "Sky2026")
                .exceptionOrNull() is SpcSyncException.Unauthorized
        )

        // 3. Cross-user sync rejected
        fakeAuth.signedInUid = "attacker_uid"
        val victimProfile = MemberProfile(
            userId = "victim_uid",
            membershipId = "SPC-VN-0042",
            membershipVerified = true
        )
        assertTrue(
            syncManager.refreshMemberFromWebsite(victimProfile)
                .exceptionOrNull() is SpcSyncException.Unauthorized
        )

        // 4. Legitimate member sync updates travel payments and rejects mismatched membership ID
        fakeAuth.signedInUid = "google_uid_minh"
        val linked = syncManager.verifyAndLinkExistingMember("minh@skyprosperityclub.com", "Sky2026").getOrThrow()
        assertEquals(1, fakeStore.bookingsByUser["google_uid_minh"]?.size)

        fakeRemote.dashboardMember = fakeRemote.dashboardMember.copy(
            travelBookings = fakeRemote.dashboardMember.travelBookings + SpcRemoteBookingDto(
                bookingId = "tp_second",
                bookingCode = "TX-SECOND",
                destination = "Goa Retreat",
                resortName = "SKY Prosperity Club • Confirmed Travel Package",
                checkInDate = "2026-12-01",
                checkOutDate = "Verified",
                status = "confirmed",
                guestCount = 1,
                itineraryNotes = "Amount: 1200 USDT"
            )
        )
        val synced = syncManager.refreshMemberFromWebsite(linked)
        assertTrue(synced.isSuccess)
        assertEquals(2, fakeStore.bookingsByUser["google_uid_minh"]?.size)

        // Mismatched membershipId from server must be refused
        fakeRemote.dashboardMember = fakeRemote.dashboardMember.copy(membershipId = "SPC-OTHER-999")
        val mismatched = syncManager.refreshMemberFromWebsite(linked)
        assertTrue(mismatched.exceptionOrNull() is SpcSyncException.DuplicateConflict)

        // 5. HTTPS & skyprosperityclub.com host allowlist blocks plaintext HTTP / phishing domains
        assertEquals(
            "https://skyprosperityclub.com/",
            SpcMembershipApiFactory.validateHttpsBaseUrl("https://skyprosperityclub.com")
        )
        var blocked = false
        try {
            SpcMembershipApiFactory.validateHttpsBaseUrl("http://skyprosperityclub.com/")
        } catch (_: IllegalArgumentException) {
            blocked = true
        }
        assertTrue(blocked)
    }

    // --- TEST DOUBLES (STRICTLY IN src/test/) ---

    private class FakeFirebaseAuthBridge : SpcFirebaseAuthBridge {
        var signedInUid: String? = null
        var signedInEmail: String? = null

        override fun currentUserId(): String? = signedInUid
        override fun currentUserEmail(): String? = signedInEmail

        override suspend fun signInWithCustomToken(customToken: String): String {
            val uid = customToken.removePrefix("custom_")
            signedInUid = uid
            return uid
        }
    }

    private class FakeSpcV90RemoteClient : SpcMembershipRemoteClient {
        var issueCustomToken: Boolean = false
        private val registeredEmails = mutableSetOf("minh@skyprosperityclub.com")

        var dashboardMember = SpcV90DashboardMapper.toRemoteMember(
            SpcV90MemberDashboardResponse(
                me = mapOf(
                    "id" to 42.0,
                    "email" to "minh@skyprosperityclub.com",
                    "name" to "Minh Nguyen",
                    "country" to "Vietnam",
                    "referralCode" to "SPC-VN-0042"
                ),
                card = SpcV90CardDto(number = 88420042.0, name = "Minh Nguyen", country = "Vietnam"),
                travelPayments = listOf(
                    SpcV90TravelPaymentDto(
                        tx = "0xabc123def456",
                        packageName = "Vietnam Coastal Retreat",
                        amount = 1500.0,
                        received = 1,
                        created = "2026-10-15"
                    )
                ),
                authenticatorActive = true
            )
        )

        override suspend fun loginAndFetchMember(email: String, password: String): SpcAuthResponse {
            if (!email.equals("minh@skyprosperityclub.com", ignoreCase = true) || password != "Sky2026") {
                throw SpcSyncException.Unauthorized("Invalid email or password.")
            }
            return SpcAuthResponse(
                firebaseCustomToken = if (issueCustomToken) "custom_uid_minh_42" else null,
                existingMember = true,
                member = dashboardMember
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
            if (!registeredEmails.add(email.lowercase())) {
                throw SpcSyncException.DuplicateConflict("Email already registered on skyprosperityclub.com.")
            }
            val newMember = SpcV90DashboardMapper.toRemoteMember(
                dashboard = SpcV90MemberDashboardResponse(
                    me = mapOf(
                        "id" to 1001.0,
                        "email" to email,
                        "name" to name,
                        "referralCode" to "SPC-NEW-1001"
                    ),
                    card = null,
                    travelPayments = emptyList<SpcV90TravelPaymentDto>()
                ),
                fallbackEmail = email,
                fallbackDisplayName = name,
                fallbackCountryCode = preferredCountryCode,
                fallbackLanguageCode = preferredLanguageCode,
                fallbackTrack = preferredTrack
            )
            return SpcAuthResponse(
                firebaseCustomToken = null,
                existingMember = false,
                member = newMember
            )
        }

        override suspend fun fetchCurrentMemberDashboard(
            fallbackCountryCode: String,
            fallbackLanguageCode: String,
            fallbackTrack: String
        ): SpcRemoteMemberDto = dashboardMember

        override suspend fun logoutWebsiteSession() = Unit
    }

    private class FakeSpcLocalStore : SpcMembershipLocalStore {
        val membershipIndex = mutableMapOf<String, String>()
        val profilesByUid = mutableMapOf<String, MemberProfile>()
        val bookingsByUser = mutableMapOf<String, List<SpcRemoteBookingDto>>()

        override suspend fun syncAuthoritativeWebsiteMember(
            userId: String,
            remoteMember: SpcRemoteMemberDto,
            accountSource: String
        ): Result<MemberProfile> {
            val mid = remoteMember.membershipId
            val existingOwner = membershipIndex[mid]
            if (existingOwner != null && existingOwner != userId) {
                return Result.failure(SpcSyncException.DuplicateConflict("Membership ID $mid already claimed."))
            }
            membershipIndex[mid] = userId
            val (country, lang) = SpcMembershipSyncManager.resolveCountryAndLanguage(remoteMember)
            val profile = MemberProfile(
                id = userId,
                userId = userId,
                membershipId = mid,
                membershipStatus = remoteMember.membershipStatus,
                cardNumber = remoteMember.membershipCard?.cardNumber.orEmpty(),
                cardValidThru = remoteMember.membershipCard?.validThru.orEmpty(),
                accountSource = accountSource,
                membershipVerified = true,
                displayName = remoteMember.displayName,
                countryCode = country.code,
                countryName = country.name,
                countryFlag = country.flag,
                nativeLanguageCode = lang.code,
                nativeLanguageName = lang.displayLabel,
                interestTrack = remoteMember.interestTrack,
                membershipTier = remoteMember.membershipTier
            )
            profilesByUid[userId] = profile
            bookingsByUser[userId] = remoteMember.travelBookings
            return Result.success(profile)
        }
    }
}
