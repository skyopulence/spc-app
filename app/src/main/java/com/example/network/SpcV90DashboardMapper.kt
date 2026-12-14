package com.example.network

import com.example.data.CountryLanguageCatalog
import com.example.data.CountryOption
import com.example.data.InterestTrack
import java.util.Locale

/**
 * Pure mapper converting published skyprosperityclub.com v90 `GET /api/member` JSON into
 * both the normalized `SpcRemoteMemberDto` and the full `SpcLiveDashboardSnapshot` containing
 * all of the member's own financial, travel, card, network, and promo records.
 */
object SpcV90DashboardMapper {

    private val SENSITIVE_KEYS = setOf(
        "password", "password_hash", "passwordhash", "hash", "salt",
        "secret", "totp_secret", "totpsecret", "recovery_codes", "recoverycodes",
        "token", "session", "cookie", "firebasecustomtoken"
    )

    fun toRemoteMember(
        dashboard: SpcV90MemberDashboardResponse,
        fallbackEmail: String = "",
        fallbackDisplayName: String = "",
        fallbackCountryCode: String = "IN",
        fallbackLanguageCode: String = "en",
        fallbackTrack: String = "hospitality"
    ): SpcRemoteMemberDto = toLiveDashboardSnapshot(
        dashboard = dashboard,
        fallbackEmail = fallbackEmail,
        fallbackDisplayName = fallbackDisplayName,
        fallbackCountryCode = fallbackCountryCode,
        fallbackLanguageCode = fallbackLanguageCode,
        fallbackTrack = fallbackTrack
    ).member

    fun toLiveDashboardSnapshot(
        dashboard: SpcV90MemberDashboardResponse,
        fallbackEmail: String = "",
        fallbackDisplayName: String = "",
        fallbackCountryCode: String = "IN",
        fallbackLanguageCode: String = "en",
        fallbackTrack: String = "hospitality"
    ): SpcLiveDashboardSnapshot {
        val me: Map<*, *> = (dashboard.me as? Map<*, *>)
            ?: throw SpcSyncException.InvalidData(
                formatTextValue(dashboard.error).takeIf { it.isNotBlank() }
                    ?: "No active SPC member record was returned by skyprosperityclub.com for this account."
            )

        val card = coerceCard(dashboard.card)
        val rawCardNumber = formatIdValue(card?.number)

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
            .ifBlank { "active" }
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

        val parsedTravelPayments = coerceTravelPayments(dashboard.travelPayments)
        val mappedBookings = parsedTravelPayments.mapIndexedNotNull { idx, payment ->
            mapTravelPaymentToBooking(payment, idx)
        }

        val isAuthenticatorActive = toBooleanFlag(dashboard.authenticatorActive)
        val isAdminFlag = toBooleanFlag(dashboard.admin)

        val remoteMember = SpcRemoteMemberDto(
            membershipId = normalizedMembershipId,
            displayName = displayName.take(60),
            countryCode = resolvedCountry.code,
            nativeLanguageCode = resolvedLang.code,
            interestTrack = InterestTrack.fromKey(
                formatTextValue(me["interestTrack"]).ifBlank { fallbackTrack }
            ).key,
            membershipTier = tier,
            membershipStatus = status,
            authenticatorActive = isAuthenticatorActive,
            membershipCard = normalizedCard,
            travelBookings = mappedBookings
        )

        val email = formatTextValue(me["email"]).ifBlank { fallbackEmail }
        val mobile = formatTextValue(me["mobile"]).ifBlank { formatTextValue(me["phone"]) }
        val sponsor = formatTextValue(me["sponsor"])
            .ifBlank { formatTextValue(me["sponsorCode"]) }
            .ifBlank { formatTextValue(me["sponsor_code"]) }
            .ifBlank { formatTextValue(me["referredBy"]) }
        val referralCode = formatTextValue(me["referralCode"])
            .ifBlank { formatTextValue(me["referral_code"]) }
            .ifBlank { formatTextValue(me["code"]) }
            .ifBlank { normalizedMembershipId }

        val travelRecords = parsedTravelPayments.mapIndexedNotNull { idx, payment ->
            mapTravelPaymentToRecord(payment, idx)
        }

        return SpcLiveDashboardSnapshot(
            member = remoteMember,
            email = email,
            mobile = mobile,
            sponsor = sponsor,
            referralCode = referralCode,
            cardPhotoDataUrl = card?.photo?.trim().orEmpty(),
            balanceDisplay = formatBalanceSummary(dashboard.balance, dashboard.wallet),
            walletSummary = extractKeyValuePairs(dashboard.wallet),
            memberDetails = extractKeyValuePairs(me),
            travelPayments = travelRecords,
            deposits = parseGenericRecords(dashboard.deposits, category = "deposit", defaultTitle = "Club Deposit", currencyHint = "USD"),
            commissions = parseGenericRecords(dashboard.commissions, category = "commission", defaultTitle = "Commission", currencyHint = "USD"),
            inrCommissions = parseGenericRecords(dashboard.inrCommissions, category = "inr_commission", defaultTitle = "INR Commission", currencyHint = "INR"),
            withdrawals = parseGenericRecords(dashboard.withdrawals, category = "withdrawal", defaultTitle = "Withdrawal", currencyHint = "USD"),
            ledger = parseGenericRecords(dashboard.ledger, category = "ledger", defaultTitle = "Ledger Entry", currencyHint = "USD"),
            uplines = parseGenericRecords(dashboard.uplines, category = "upline", defaultTitle = "Upline Sponsor", currencyHint = ""),
            teamMembers = parseTreeRecords(dashboard.tree),
            promos = parseGenericRecords(dashboard.promos, category = "promo", defaultTitle = "Club Promotion", currencyHint = ""),
            isAdmin = isAdminFlag,
            lastSyncedAtMillis = System.currentTimeMillis()
        )
    }

    private fun toBooleanFlag(raw: Any?): Boolean = when (raw) {
        is Boolean -> raw
        is Number -> raw.toInt() != 0
        is String -> raw.equals("true", ignoreCase = true) || raw == "1" || raw.equals("yes", ignoreCase = true)
        is Map<*, *> -> raw.isNotEmpty()
        else -> false
    }

    private fun coerceCard(rawCard: Any?): SpcV90CardDto? = when (rawCard) {
        is SpcV90CardDto -> rawCard
        is Map<*, *> -> SpcV90CardDto(
            number = rawCard["number"],
            name = formatTextValue(rawCard["name"]).takeIf { it.isNotBlank() },
            country = formatTextValue(rawCard["country"]).takeIf { it.isNotBlank() },
            photo = formatTextValue(rawCard["photo"]).takeIf { it.isNotBlank() }
        )
        else -> null
    }

    private fun coerceTravelPayments(rawPayments: Any?): List<SpcV90TravelPaymentDto> {
        val list = rawPayments as? List<*> ?: return emptyList()
        return list.mapNotNull { item ->
            when (item) {
                is SpcV90TravelPaymentDto -> item
                is Map<*, *> -> {
                    val amt = when (val a = item["amount"]) {
                        is Number -> a.toDouble()
                        is String -> a.trim().toDoubleOrNull()
                        else -> null
                    }
                    val rec = when (val r = item["received"]) {
                        is Boolean -> if (r) 1 else 0
                        is Number -> r.toInt()
                        is String -> if (r.equals("true", ignoreCase = true) || r.trim() == "1") 1 else 0
                        else -> 0
                    }
                    SpcV90TravelPaymentDto(
                        tx = formatTextValue(item["tx"]).takeIf { it.isNotBlank() },
                        packageName = formatTextValue(item["package"]).takeIf { it.isNotBlank() },
                        amount = amt,
                        received = rec,
                        created = item["created"],
                        bookingRef = formatTextValue(item["booking_ref"]).takeIf { it.isNotBlank() }
                    )
                }
                else -> null
            }
        }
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
        val amountText = payment.amount?.let { formatNumber(it) + " USDT" } ?: "USDT Package"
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

    private fun mapTravelPaymentToRecord(
        payment: SpcV90TravelPaymentDto,
        index: Int
    ): SpcMemberRecordItem? {
        val rawTx = payment.tx?.trim().orEmpty()
        val rawPkg = payment.packageName?.trim().orEmpty()
        if (rawTx.isBlank() && rawPkg.isBlank()) return null

        val isConfirmed = (payment.received ?: 0) == 1
        val amountText = payment.amount?.let { "${formatNumber(it)} USDT" }.orEmpty()
        val dateText = formatTextValue(payment.created).take(32)
        val ref = payment.bookingRef?.trim().orEmpty()

        val details = buildList {
            if (ref.isNotBlank()) add("Booking Ref" to ref)
            if (rawTx.isNotBlank()) add("Transaction Hash" to rawTx)
            if (dateText.isNotBlank()) add("Created" to dateText)
            add("Verification" to if (isConfirmed) "Confirmed (Received)" else "Pending Verification")
        }

        return SpcMemberRecordItem(
            id = "travel_${index}_${rawTx.take(12)}",
            category = "travel",
            title = rawPkg.ifBlank { "SPC Travel Package" },
            subtitle = if (ref.isNotBlank()) "Ref: $ref" else if (rawTx.isNotBlank()) "Tx: ${rawTx.take(18)}" else "Travel Payment",
            amountText = amountText,
            statusText = if (isConfirmed) "CONFIRMED" else "PENDING",
            dateText = dateText,
            details = details
        )
    }

    private fun formatBalanceSummary(balance: Any?, wallet: Any?): String {
        when (balance) {
            is Number -> return formatCurrency(balance.toDouble(), "USD")
            is String -> {
                val trimmed = balance.trim()
                if (trimmed.isNotEmpty()) {
                    val parsed = trimmed.toDoubleOrNull()
                    return if (parsed != null) formatCurrency(parsed, "USD") else trimmed
                }
            }
            is Map<*, *> -> {
                val primary = listOf("available", "total", "balance", "usd", "usdt", "amount", "cents")
                    .firstNotNullOfOrNull { key ->
                        val v = balance[key]
                        if (v is Number) {
                            if (key.contains("cent", ignoreCase = true)) formatCurrency(v.toDouble() / 100.0, "USD")
                            else formatCurrency(v.toDouble(), "USD")
                        } else formatTextValue(v).takeIf { it.isNotBlank() }
                    }
                if (primary != null) return primary
            }
        }
        if (wallet is Map<*, *>) {
            val walletBal = listOf("balance", "available", "total", "usd", "usdt")
                .firstNotNullOfOrNull { key ->
                    val v = wallet[key]
                    if (v is Number) formatCurrency(v.toDouble(), "USD")
                    else formatTextValue(v).takeIf { it.isNotBlank() }
                }
            if (walletBal != null) return walletBal
        }
        return "$0.00"
    }

    private fun parseGenericRecords(
        raw: Any?,
        category: String,
        defaultTitle: String,
        currencyHint: String
    ): List<SpcMemberRecordItem> {
        val items = when (raw) {
            is List<*> -> raw
            is Map<*, *> -> raw.entries.map { (k, v) ->
                if (v is Map<*, *>) {
                    val combined = LinkedHashMap<String, Any?>()
                    combined["label"] = k?.toString()
                    v.forEach { (mk, mv) -> if (mk != null) combined[mk.toString()] = mv }
                    combined
                } else {
                    mapOf("label" to k?.toString(), "value" to v)
                }
            }
            else -> emptyList()
        }

        return items.mapIndexedNotNull { idx, entry ->
            when (entry) {
                is Map<*, *> -> mapObjectToRecord(entry, idx, category, defaultTitle, currencyHint)
                is String -> entry.trim().takeIf { it.isNotBlank() }?.let {
                    SpcMemberRecordItem(
                        id = "${category}_$idx",
                        category = category,
                        title = it
                    )
                }
                is Number -> SpcMemberRecordItem(
                    id = "${category}_$idx",
                    category = category,
                    title = defaultTitle,
                    amountText = formatCurrency(entry.toDouble(), currencyHint)
                )
                else -> null
            }
        }
    }

    private fun parseTreeRecords(rawTree: Any?): List<SpcMemberRecordItem> {
        val flattened = mutableListOf<SpcMemberRecordItem>()

        fun walk(node: Any?, depth: Int) {
            when (node) {
                is List<*> -> node.forEach { walk(it, depth) }
                is Map<*, *> -> {
                    val name = firstNonBlank(node, "name", "fullName", "member", "member_name", "email", "code", "id")
                    val children = node["children"] ?: node["downlines"] ?: node["members"] ?: node["referrals"]
                    if (name.isNotBlank()) {
                        val code = firstNonBlank(node, "code", "referralCode", "referral_code", "membershipId", "member_id", "id")
                        val email = firstNonBlank(node, "email")
                        val status = firstNonBlank(node, "status", "tier", "rank")
                        val details = extractKeyValuePairs(node).filterNot {
                            it.first.equals("Children", ignoreCase = true) ||
                                it.first.equals("Downlines", ignoreCase = true)
                        }
                        flattened.add(
                            SpcMemberRecordItem(
                                id = "team_${flattened.size}_${code.take(10)}",
                                category = "team",
                                title = name,
                                subtitle = buildString {
                                    if (depth > 0) append("Level $depth")
                                    if (code.isNotBlank() && code != name) {
                                        if (isNotEmpty()) append(" • ")
                                        append("ID: $code")
                                    }
                                    if (email.isNotBlank() && email != name) {
                                        if (isNotEmpty()) append(" • ")
                                        append(email)
                                    }
                                },
                                statusText = status.uppercase(),
                                details = details
                            )
                        )
                    }
                    if (children != null) {
                        walk(children, depth + 1)
                    }
                }
            }
        }

        walk(rawTree, 0)
        return flattened
    }

    private fun mapObjectToRecord(
        map: Map<*, *>,
        index: Int,
        category: String,
        defaultTitle: String,
        currencyHint: String
    ): SpcMemberRecordItem {
        val title = firstNonBlank(
            map,
            "package", "title", "name", "type", "kind", "reason",
            "description", "memo", "note", "label", "month", "member", "email"
        ).ifBlank { "$defaultTitle #${index + 1}" }

        val subtitle = firstNonBlank(
            map,
            "description", "note", "memo", "booking_ref", "ref", "reference",
            "tx", "txHash", "hash", "from", "source", "level", "country", "email", "code"
        ).let { if (it == title) "" else it }

        val dateText = firstNonBlank(
            map,
            "created", "created_at", "createdAt", "date", "paid_at", "updated_at", "month", "timestamp"
        ).take(32)

        val statusRaw = firstNonBlank(map, "status", "state")
        val statusText = when {
            statusRaw.isNotBlank() -> statusRaw.uppercase()
            map["received"] != null -> if (formatTextValue(map["received"]) == "1" || map["received"] == true) "CONFIRMED" else "PENDING"
            map["paid"] != null -> if (formatTextValue(map["paid"]) == "1" || map["paid"] == true) "PAID" else "PENDING"
            map["approved"] != null -> if (formatTextValue(map["approved"]) == "1" || map["approved"] == true) "APPROVED" else "PENDING"
            map["active"] != null -> if (formatTextValue(map["active"]) == "1" || map["active"] == true) "ACTIVE" else "INACTIVE"
            else -> ""
        }

        val amountText = extractAmountText(map, currencyHint)
        val details = extractKeyValuePairs(map)

        return SpcMemberRecordItem(
            id = "${category}_${index}_${firstNonBlank(map, "id", "tx", "ref").take(12)}",
            category = category,
            title = title,
            subtitle = subtitle,
            amountText = amountText,
            statusText = statusText,
            dateText = dateText,
            details = details
        )
    }

    private fun extractAmountText(map: Map<*, *>, currencyHint: String): String {
        val centsKeys = listOf("amount_cents", "investment_cents", "cents", "commission_cents", "usd_cents")
        for (key in centsKeys) {
            val v = map[key]
            if (v is Number) {
                return formatCurrency(v.toDouble() / 100.0, currencyHint.ifBlank { "USD" })
            }
        }
        val directKeys = listOf("amount", "inr", "usd", "usdt", "value", "total", "commission", "payout", "credit", "debit", "bonus")
        for (key in directKeys) {
            val v = map[key] ?: continue
            val inferredCurrency = when {
                key.equals("inr", ignoreCase = true) || currencyHint == "INR" -> "INR"
                key.equals("usdt", ignoreCase = true) -> "USDT"
                else -> currencyHint
            }
            if (v is Number) {
                return formatCurrency(v.toDouble(), inferredCurrency)
            }
            val str = formatTextValue(v)
            if (str.isNotBlank()) {
                val parsed = str.toDoubleOrNull()
                return if (parsed != null) formatCurrency(parsed, inferredCurrency) else str
            }
        }
        return ""
    }

    private fun extractKeyValuePairs(raw: Any?): List<Pair<String, String>> {
        if (raw == null) return emptyList()
        if (raw is String) {
            return raw.trim().takeIf { it.isNotBlank() }?.let { listOf("Details" to it) } ?: emptyList()
        }
        if (raw is Number) {
            return listOf("Value" to formatNumber(raw.toDouble()))
        }
        if (raw !is Map<*, *>) return emptyList()

        val result = mutableListOf<Pair<String, String>>()
        raw.forEach { (k, v) ->
            val keyStr = k?.toString()?.trim().orEmpty()
            if (keyStr.isBlank()) return@forEach
            val lowerKey = keyStr.lowercase(Locale.US)
            if (lowerKey in SENSITIVE_KEYS || lowerKey.contains("password") || lowerKey.contains("secret")) {
                return@forEach
            }
            if (v == null || v is Map<*, *> || v is List<*>) return@forEach
            val formattedValue = when {
                lowerKey.endsWith("_cents") && v is Number ->
                    formatCurrency(v.toDouble() / 100.0, "USD")
                else -> formatTextValue(v)
            }
            if (formattedValue.isNotBlank() && formattedValue.length <= 160) {
                result.add(prettifyFieldName(keyStr) to formattedValue)
            }
        }
        return result
    }

    private fun prettifyFieldName(raw: String): String {
        val spaced = raw
            .replace("_", " ")
            .replace(Regex("([a-z])([A-Z])"), "$1 $2")
            .trim()
        return spaced.split(Regex("\\s+")).joinToString(" ") { word ->
            when (word.lowercase(Locale.US)) {
                "id" -> "ID"
                "usd" -> "USD"
                "usdt" -> "USDT"
                "inr" -> "INR"
                "tx" -> "Tx"
                "ref" -> "Ref"
                else -> word.replaceFirstChar { it.uppercase() }
            }
        }
    }

    private fun firstNonBlank(map: Map<*, *>, vararg keys: String): String {
        for (key in keys) {
            val formatted = formatTextValue(map[key])
            if (formatted.isNotBlank()) return formatted
        }
        return ""
    }

    private fun formatCurrency(amount: Double, currency: String): String {
        val num = formatNumber(amount)
        return when (currency.uppercase(Locale.US)) {
            "INR" -> "₹$num"
            "USDT" -> "$num USDT"
            "USD" -> "$$num"
            else -> num
        }
    }

    private fun formatNumber(value: Double): String {
        return if (value % 1.0 == 0.0) {
            String.format(Locale.US, "%,d", value.toLong())
        } else {
            String.format(Locale.US, "%,.2f", value)
        }
    }

    private fun resolveCountryFromWebsite(rawCountry: String?, fallbackCode: String): CountryOption {
        val clean = rawCountry?.trim().orEmpty()
        if (clean.isEmpty()) return CountryLanguageCatalog.findCountryByCode(fallbackCode)
        CountryLanguageCatalog.countries.firstOrNull {
            it.code.equals(clean, ignoreCase = true)
        }?.let { return it }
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
        is Boolean -> if (value) "Yes" else "No"
        else -> value.toString().trim()
    }
}
