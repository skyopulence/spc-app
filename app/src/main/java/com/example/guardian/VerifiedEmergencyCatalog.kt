package com.example.guardian

/**
 * Verified country-specific emergency numbers, official SPC support details,
 * default official travel advisories, and offline emergency phrases.
 * Always clearly distinguished from AI-generated travel suggestions.
 */
object VerifiedEmergencyCatalog {

    const val SPC_WEBSITE_URL = "https://skyprosperityclub.com"
    const val SPC_SUPPORT_EMAIL = "support@skyprosperityclub.com"
    const val SPC_SUPPORT_NOTE =
        "SPC Support assists with itinerary coordination & member welfare. For life-threatening emergencies, always call local Police, Ambulance, or Fire directly."

    val entries: List<VerifiedEmergencyDirectoryEntry> = listOf(
        VerifiedEmergencyDirectoryEntry(
            id = "IN",
            countryCode = "IN",
            countryName = "India",
            policeNumber = "112",
            ambulanceNumber = "108",
            fireNumber = "101",
            touristPoliceNumber = "1363",
            spcSupportPhone = "1363",
            verificationSource = "National Emergency Response System (India) — 112 / Ministry of Tourism 1363"
        ),
        VerifiedEmergencyDirectoryEntry(
            id = "VN",
            countryCode = "VN",
            countryName = "Vietnam",
            policeNumber = "113",
            ambulanceNumber = "115",
            fireNumber = "114",
            touristPoliceNumber = "1800-599-920",
            spcSupportPhone = "1800-599-920",
            verificationSource = "Vietnam Public Security Emergency Directory (113/114/115)"
        ),
        VerifiedEmergencyDirectoryEntry(
            id = "TH",
            countryCode = "TH",
            countryName = "Thailand",
            policeNumber = "191",
            ambulanceNumber = "1669",
            fireNumber = "199",
            touristPoliceNumber = "1155",
            spcSupportPhone = "1155",
            verificationSource = "Royal Thai Police & Thailand Tourist Police (1155)"
        ),
        VerifiedEmergencyDirectoryEntry(
            id = "PH",
            countryCode = "PH",
            countryName = "Philippines",
            policeNumber = "911",
            ambulanceNumber = "911",
            fireNumber = "911",
            touristPoliceNumber = "151-8687",
            spcSupportPhone = "911",
            verificationSource = "Philippines National Emergency Hotline (911)"
        ),
        VerifiedEmergencyDirectoryEntry(
            id = "ID",
            countryCode = "ID",
            countryName = "Indonesia",
            policeNumber = "110",
            ambulanceNumber = "118",
            fireNumber = "113",
            touristPoliceNumber = "112",
            spcSupportPhone = "112",
            verificationSource = "Indonesia National Emergency Directory (112 / 110 / 118)"
        ),
        VerifiedEmergencyDirectoryEntry(
            id = "CN",
            countryCode = "CN",
            countryName = "China",
            policeNumber = "110",
            ambulanceNumber = "120",
            fireNumber = "119",
            touristPoliceNumber = "12301",
            spcSupportPhone = "12301",
            verificationSource = "China Public Security & Tourism Hotline (110/120/119/12301)"
        ),
        VerifiedEmergencyDirectoryEntry(
            id = "KR",
            countryCode = "KR",
            countryName = "South Korea",
            policeNumber = "112",
            ambulanceNumber = "119",
            fireNumber = "119",
            touristPoliceNumber = "1330",
            spcSupportPhone = "1330",
            verificationSource = "Korea National Police (112) & 1330 Korea Travel Hotline"
        ),
        VerifiedEmergencyDirectoryEntry(
            id = "JP",
            countryCode = "JP",
            countryName = "Japan",
            policeNumber = "110",
            ambulanceNumber = "119",
            fireNumber = "119",
            touristPoliceNumber = "050-3816-2787",
            spcSupportPhone = "050-3816-2787",
            verificationSource = "Japan Emergency Services (110/119) & JNTO Visitor Hotline"
        ),
        VerifiedEmergencyDirectoryEntry(
            id = "MY",
            countryCode = "MY",
            countryName = "Malaysia",
            policeNumber = "999",
            ambulanceNumber = "999",
            fireNumber = "999",
            touristPoliceNumber = "03-2149-6590",
            spcSupportPhone = "999",
            verificationSource = "MERS 999 Malaysia & Tourist Police Unit"
        ),
        VerifiedEmergencyDirectoryEntry(
            id = "SG",
            countryCode = "SG",
            countryName = "Singapore",
            policeNumber = "999",
            ambulanceNumber = "995",
            fireNumber = "995",
            touristPoliceNumber = "1800-736-2000",
            spcSupportPhone = "1800-736-2000",
            verificationSource = "Singapore Police Force (999) & SCDF (995)"
        ),
        VerifiedEmergencyDirectoryEntry(
            id = "AE",
            countryCode = "AE",
            countryName = "United Arab Emirates",
            policeNumber = "999",
            ambulanceNumber = "998",
            fireNumber = "997",
            touristPoliceNumber = "901",
            spcSupportPhone = "901",
            verificationSource = "UAE Ministry of Interior Emergency Directory (999/998/997)"
        ),
        VerifiedEmergencyDirectoryEntry(
            id = "US",
            countryCode = "US",
            countryName = "United States",
            policeNumber = "911",
            ambulanceNumber = "911",
            fireNumber = "911",
            touristPoliceNumber = "311",
            spcSupportPhone = "911",
            verificationSource = "US National 911 Emergency System"
        ),
        VerifiedEmergencyDirectoryEntry(
            id = "GB",
            countryCode = "GB",
            countryName = "United Kingdom",
            policeNumber = "999",
            ambulanceNumber = "999",
            fireNumber = "999",
            touristPoliceNumber = "101",
            spcSupportPhone = "101",
            verificationSource = "UK Emergency Services (999 / 112)"
        )
    )

    fun findByCountryCode(
        countryCode: String,
        cloudOverrides: List<VerifiedEmergencyDirectoryEntry> = emptyList()
    ): VerifiedEmergencyDirectoryEntry {
        val upper = countryCode.trim().uppercase()
        cloudOverrides.firstOrNull { it.countryCode.equals(upper, ignoreCase = true) }?.let { return it }
        return entries.firstOrNull { it.countryCode.equals(upper, ignoreCase = true) }
            ?: entries.first()
    }

    val baselineAdvisories: List<OfficialTravelAdvisory> = listOf(
        OfficialTravelAdvisory(
            id = "adv_vn_01",
            advisoryId = "adv_vn_01",
            countryCode = "VN",
            title = "Keep Passport Copy & Hotel Address Offline",
            summary = "Carry a photo of your passport bio-page and visa stamp. Save your hotel name and street address in Vietnamese in your Offline Safety Kit for taxi drivers.",
            severity = "info",
            sourceLabel = "SPC Verified Travel Safety Desk"
        ),
        OfficialTravelAdvisory(
            id = "adv_in_01",
            advisoryId = "adv_in_01",
            countryCode = "IN",
            title = "Unified Emergency Helpline 112 & Tourist Helpline 1363",
            summary = "Dial 112 across India for Police, Fire, or Medical emergencies. Use 1363 for 24/7 multilingual Tourist Helpline assistance.",
            severity = "info",
            sourceLabel = "Ministry of Tourism / SPC Verified"
        ),
        OfficialTravelAdvisory(
            id = "adv_th_01",
            advisoryId = "adv_th_01",
            countryCode = "TH",
            title = "Tourist Police Multilingual Assistance (1155)",
            summary = "Thailand Tourist Police (1155) offers English and regional language support. Use metered taxis or verified ride-hailing apps from airports.",
            severity = "caution",
            sourceLabel = "SPC Verified Travel Safety Desk"
        ),
        OfficialTravelAdvisory(
            id = "adv_jp_01",
            advisoryId = "adv_jp_01",
            countryCode = "JP",
            title = "Earthquake & Weather Alerts Preparedness",
            summary = "Follow hotel evacuation guidance and official local notices. Police is 110 and Fire/Ambulance is 119 nationwide.",
            severity = "info",
            sourceLabel = "JNTO / SPC Verified"
        )
    )

    val baselineGroupItineraries: List<GroupItineraryRecord> = listOf(
        GroupItineraryRecord(
            id = "itin_vn_danang",
            itineraryId = "itin_vn_danang",
            countryCode = "VN",
            title = "SPC Da Nang Coastal Welcome Meetup",
            meetingPointName = "My Khe Beachfront Main Lobby",
            meetingAddress = "Vo Nguyen Giap Street, Son Tra, Da Nang, Vietnam",
            scheduleTime = "08:30 Local Time",
            notes = "Bring your SPC Digital Membership Card and stay with your verified tour coordinator."
        ),
        GroupItineraryRecord(
            id = "itin_in_goa",
            itineraryId = "itin_in_goa",
            countryCode = "IN",
            title = "SPC India Hospitality Orientation",
            meetingPointName = "Resort Concierge Pavilion",
            meetingAddress = "Panaji Waterfront, Goa, India",
            scheduleTime = "09:00 IST",
            notes = "Verified SPC support coordinators wear Royal Gold lanyards."
        )
    )

    val defaultSavedPlaces: List<SavedPlace> = listOf(
        SavedPlace(
            id = "place_danang_hotel",
            name = "SKY Partner Beachfront Hotel",
            address = "Vo Nguyen Giap, My Khe Beach, Da Nang, Vietnam",
            countryCode = "VN",
            type = SavedPlaceType.HOTEL,
            notes = "24h front desk — show address to taxi driver"
        ),
        SavedPlace(
            id = "place_meeting_lobby",
            name = "SPC Group Tour Meeting Point",
            address = "Da Nang International Airport Arrival Gate 2, Da Nang, Vietnam",
            countryCode = "VN",
            type = SavedPlaceType.MEETING_POINT,
            notes = "Look for verified SPC Travel Guardian coordinator"
        )
    )

    val defaultOfflinePhrases: List<OfflineSurvivalPhrase> = listOf(
        OfflineSurvivalPhrase(
            id = "phr_help_vi",
            category = "Emergency",
            englishText = "Please help me, I need a doctor.",
            translatedText = "Làm ơn giúp tôi, tôi cần bác sĩ.",
            languageCode = "vi",
            languageName = "Vietnamese",
            pronunciationHint = "Lam on zoop toy, toy kan bak see"
        ),
        OfflineSurvivalPhrase(
            id = "phr_hotel_vi",
            category = "Navigation",
            englishText = "Please take me to this hotel address.",
            translatedText = "Làm ơn đưa tôi đến địa chỉ khách sạn này.",
            languageCode = "vi",
            languageName = "Vietnamese",
            pronunciationHint = "Lam on dua toy den dia chi khach san nay"
        ),
        OfflineSurvivalPhrase(
            id = "phr_police_th",
            category = "Emergency",
            englishText = "Please call the tourist police.",
            translatedText = "กรุณาโทรหาตำรวจท่องเที่ยว",
            languageCode = "th",
            languageName = "Thai",
            pronunciationHint = "Karuna toh haa tam-ruat thong-thiao"
        ),
        OfflineSurvivalPhrase(
            id = "phr_help_hi",
            category = "Emergency",
            englishText = "Please help me, this is an emergency.",
            translatedText = "कृपया मेरी मदद करें, यह एक आपात स्थिति है।",
            languageCode = "hi",
            languageName = "Hindi",
            pronunciationHint = "Kripya meri madad karein, yah ek aapaat sthiti hai"
        ),
        OfflineSurvivalPhrase(
            id = "phr_hospital_ja",
            category = "Medical",
            englishText = "Where is the nearest hospital?",
            translatedText = "一番近い病院はどこですか？",
            languageCode = "ja",
            languageName = "Japanese",
            pronunciationHint = "Ichiban chikai byouin wa doko desu ka?"
        )
    )

    /**
     * Core Guardian supported languages explicitly requested + full catalog coverage.
     */
    val priorityLanguageCodes: List<String> = listOf(
        "en", "hi", "vi", "th", "tl", "id", "zh", "ko", "ja", "ms", "ar", "es", "fr", "de"
    )
}
