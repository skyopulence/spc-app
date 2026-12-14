package com.example.network

import androidx.annotation.Keep
import com.example.BuildConfig
import com.squareup.moshi.Json
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

// --- PUBLISHED SKYPROSPERITYCLUB.COM (v90) REQUEST & RESPONSE DTOS ---

@Keep
data class SpcAccountLoginRequest(
    @Json(name = "email") val email: String,
    @Json(name = "password") val password: String
)

@Keep
data class SpcAccountRegisterRequest(
    @Json(name = "email") val email: String,
    @Json(name = "password") val password: String,
    @Json(name = "name") val name: String,
    @Json(name = "mobile") val mobile: String,
    @Json(name = "sponsor") val sponsor: String? = null
)

@Keep
data class SpcOkResponse(
    @Json(name = "ok") val ok: Boolean = false,
    @Json(name = "error") val error: String? = null,
    // Optional future staged Firebase bridge field (supported automatically when enabled on server)
    @Json(name = "firebaseCustomToken") val firebaseCustomToken: String? = null
)

@Keep
data class SpcErrorResponse(
    @Json(name = "error") val error: String? = null
)

@Keep
data class SpcV90CardDto(
    @Json(name = "number") val number: Any? = null,
    @Json(name = "name") val name: String? = null,
    @Json(name = "country") val country: String? = null,
    @Json(name = "photo") val photo: String? = null
)

@Keep
data class SpcV90TravelPaymentDto(
    @Json(name = "tx") val tx: String? = null,
    @Json(name = "package") val packageName: String? = null,
    @Json(name = "amount") val amount: Double? = null,
    @Json(name = "received") val received: Int? = null,
    @Json(name = "created") val created: Any? = null,
    @Json(name = "booking_ref") val bookingRef: String? = null
)

@Keep
data class SpcV90MemberDashboardResponse(
    @Json(name = "me") val me: Map<String, Any?>? = null,
    @Json(name = "card") val card: SpcV90CardDto? = null,
    @Json(name = "travelPayments") val travelPayments: List<SpcV90TravelPaymentDto>? = null,
    @Json(name = "authenticatorActive") val authenticatorActive: Boolean = false,
    @Json(name = "localLogin") val localLogin: Boolean? = null,
    @Json(name = "balance") val balance: Any? = null,
    @Json(name = "error") val error: String? = null,
    // Optional future staged Firebase bridge field
    @Json(name = "firebaseCustomToken") val firebaseCustomToken: String? = null
)

// --- NORMALIZED INTERNAL SYNC MODELS (MAPPED FROM LIVE v90 API) ---

@Keep
data class SpcRemoteCardDto(
    val cardNumber: String = "",
    val validThru: String = "",
    val status: String = "active",
    val tier: String = "explorer"
)

@Keep
data class SpcRemoteBookingDto(
    val bookingId: String,
    val bookingCode: String,
    val destination: String,
    val resortName: String,
    val checkInDate: String,
    val checkOutDate: String,
    val status: String = "confirmed",
    val guestCount: Int = 1,
    val itineraryNotes: String = ""
)

@Keep
data class SpcRemoteMemberDto(
    val membershipId: String,
    val displayName: String,
    val countryCode: String = "IN",
    val nativeLanguageCode: String = "en",
    val interestTrack: String = "hospitality",
    val membershipTier: String = "explorer",
    val membershipStatus: String = "active",
    val authenticatorActive: Boolean = false,
    val membershipCard: SpcRemoteCardDto? = null,
    val travelBookings: List<SpcRemoteBookingDto> = emptyList()
)

@Keep
data class SpcAuthResponse(
    val firebaseCustomToken: String? = null,
    val existingMember: Boolean = true,
    val member: SpcRemoteMemberDto
)

/**
 * Retrofit contract matching the published SKY Holistic Lifestyle (v90) backend
 * at https://skyprosperityclub.com.
 */
interface SpcMembershipRetrofitService {

    @POST("api/account/login")
    suspend fun loginAccount(
        @Body request: SpcAccountLoginRequest
    ): Response<SpcOkResponse>

    @POST("api/account/register")
    suspend fun registerAccount(
        @Body request: SpcAccountRegisterRequest
    ): Response<SpcOkResponse>

    @POST("api/account/logout")
    suspend fun logoutAccount(): Response<SpcOkResponse>

    @GET("api/member")
    suspend fun getMemberDashboard(): Response<SpcV90MemberDashboardResponse>
}

/**
 * Strictly in-memory HTTPS-only CookieJar for the `__Host-sky_member` session cookie.
 * Cookies are never persisted to plaintext storage and are scoped strictly to skyprosperityclub.com.
 */
class SpcInMemoryCookieJar : CookieJar {
    private val cookiesByName = ConcurrentHashMap<String, Cookie>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (!url.isHttps || !SpcMembershipApiFactory.isAllowedHost(url.host)) return
        val now = System.currentTimeMillis()
        cookies.forEach { cookie ->
            if (cookie.expiresAt <= now || cookie.value.isEmpty()) {
                cookiesByName.remove(cookie.name)
            } else {
                cookiesByName[cookie.name] = cookie
            }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        if (!url.isHttps || !SpcMembershipApiFactory.isAllowedHost(url.host)) return emptyList()
        val now = System.currentTimeMillis()
        val valid = mutableListOf<Cookie>()
        val iterator = cookiesByName.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.value.expiresAt <= now) {
                iterator.remove()
            } else if (entry.value.matches(url)) {
                valid.add(entry.value)
            }
        }
        return valid
    }

    fun hasActiveSessionCookie(): Boolean {
        val now = System.currentTimeMillis()
        return cookiesByName.values.any { it.expiresAt > now && it.value.isNotEmpty() }
    }

    fun clear() {
        cookiesByName.clear()
    }
}

/**
 * In-memory handoff holding a verified SPC website member session across the AuthScreen ->
 * Google Sign-In transition when the published v90 backend has not yet issued a Firebase custom token.
 */
object SpcPendingWebsiteSession {
    @Volatile
    private var pendingMember: SpcRemoteMemberDto? = null

    fun store(member: SpcRemoteMemberDto) {
        pendingMember = member
    }

    fun peek(): SpcRemoteMemberDto? = pendingMember

    fun consume(): SpcRemoteMemberDto? {
        val current = pendingMember
        pendingMember = null
        return current
    }

    fun clear() {
        pendingMember = null
    }
}

object SpcMembershipApiFactory {

    private val ALLOWED_HOSTS = setOf("skyprosperityclub.com", "www.skyprosperityclub.com")
    private const val SITE_ORIGIN = "https://skyprosperityclub.com"

    val sharedCookieJar: SpcInMemoryCookieJar = SpcInMemoryCookieJar()

    val sharedMoshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    fun isAllowedHost(host: String): Boolean {
        val lower = host.lowercase()
        return lower in ALLOWED_HOSTS || lower.endsWith(".skyprosperityclub.com")
    }

    fun validateHttpsBaseUrl(rawUrl: String): String {
        val parsed = rawUrl.toHttpUrlOrNull()
            ?: throw IllegalArgumentException("Invalid SPC API base URL.")
        require(parsed.isHttps) { "SPC membership API must use HTTPS." }
        require(isAllowedHost(parsed.host)) {
            "Untrusted SPC API host: ${parsed.host}"
        }
        return if (rawUrl.endsWith("/")) rawUrl else "$rawUrl/"
    }

    fun create(
        baseUrl: String = BuildConfig.SPC_API_BASE_URL,
        cookieJar: SpcInMemoryCookieJar = sharedCookieJar
    ): SpcMembershipRetrofitService {
        val validatedBaseUrl = validateHttpsBaseUrl(baseUrl)

        val clientBuilder = OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            // Disable automatic redirects so session cookies and credentials can never leak cross-origin
            .followRedirects(false)
            .followSslRedirects(false)
            .addInterceptor { chain ->
                val original = chain.request()
                val reqBuilder = original.newBuilder()
                    .header("Accept", "application/json")
                // Published v90 POST routes require the site's own Origin header on skyprosperityclub.com
                if (original.url.isHttps && isAllowedHost(original.url.host)) {
                    reqBuilder.header("Origin", SITE_ORIGIN)
                    reqBuilder.header("Referer", "$SITE_ORIGIN/")
                }
                chain.proceed(reqBuilder.build())
            }

        if (BuildConfig.DEBUG) {
            val logging = HttpLoggingInterceptor().apply {
                // BASIC only — never log request/response bodies containing passwords or session cookies
                level = HttpLoggingInterceptor.Level.BASIC
                redactHeader("Authorization")
                redactHeader("Cookie")
                redactHeader("Set-Cookie")
            }
            clientBuilder.addInterceptor(logging)
        }

        return Retrofit.Builder()
            .baseUrl(validatedBaseUrl)
            .client(clientBuilder.build())
            .addConverterFactory(MoshiConverterFactory.create(sharedMoshi))
            .build()
            .create(SpcMembershipRetrofitService::class.java)
    }
}
