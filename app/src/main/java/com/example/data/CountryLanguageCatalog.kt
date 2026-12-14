package com.example.data

data class LanguageOption(
    val code: String,
    val englishName: String,
    val nativeName: String,
    val ttsTag: String = code,
    val rtl: Boolean = false
) {
    val displayLabel: String
        get() = if (englishName.equals(nativeName, ignoreCase = true)) englishName else "$englishName ($nativeName)"
}

data class CountryOption(
    val code: String,
    val name: String,
    val flag: String,
    val region: String,
    val defaultLanguageCode: String,
    val regionalLanguageCodes: List<String>
)

object CountryLanguageCatalog {

    val languages: List<LanguageOption> = listOf(
        LanguageOption("en", "English", "English", "en-US"),
        LanguageOption("hi", "Hindi", "हिन्दी", "hi-IN"),
        LanguageOption("vi", "Vietnamese", "Tiếng Việt", "vi-VN"),
        LanguageOption("ar", "Arabic", "العربية", "ar-AE", rtl = true),
        LanguageOption("es", "Spanish", "Español", "es-ES"),
        LanguageOption("fr", "French", "Français", "fr-FR"),
        LanguageOption("de", "German", "Deutsch", "de-DE"),
        LanguageOption("zh", "Chinese (Simplified)", "简体中文", "zh-CN"),
        LanguageOption("zh-TW", "Chinese (Traditional)", "繁體中文", "zh-TW"),
        LanguageOption("ja", "Japanese", "日本語", "ja-JP"),
        LanguageOption("ko", "Korean", "한국어", "ko-KR"),
        LanguageOption("pt", "Portuguese", "Português", "pt-BR"),
        LanguageOption("ru", "Russian", "Русский", "ru-RU"),
        LanguageOption("it", "Italian", "Italiano", "it-IT"),
        LanguageOption("th", "Thai", "ไทย", "th-TH"),
        LanguageOption("id", "Indonesian", "Bahasa Indonesia", "id-ID"),
        LanguageOption("ms", "Malay", "Bahasa Melayu", "ms-MY"),
        LanguageOption("tl", "Filipino / Tagalog", "Filipino", "fil-PH"),
        LanguageOption("ta", "Tamil", "தமிழ்", "ta-IN"),
        LanguageOption("te", "Telugu", "తెలుగు", "te-IN"),
        LanguageOption("bn", "Bengali", "বাংলা", "bn-IN"),
        LanguageOption("mr", "Marathi", "मराठी", "mr-IN"),
        LanguageOption("gu", "Gujarati", "ગુજરાતી", "gu-IN"),
        LanguageOption("kn", "Kannada", "ಕನ್ನಡ", "kn-IN"),
        LanguageOption("ml", "Malayalam", "മലയാളം", "ml-IN"),
        LanguageOption("pa", "Punjabi", "ਪੰਜਾਬੀ", "pa-IN"),
        LanguageOption("ur", "Urdu", "اردو", "ur-PK", rtl = true),
        LanguageOption("ne", "Nepali", "नेपाली", "ne-NP"),
        LanguageOption("si", "Sinhala", "සිංහල", "si-LK"),
        LanguageOption("tr", "Turkish", "Türkçe", "tr-TR"),
        LanguageOption("nl", "Dutch", "Nederlands", "nl-NL"),
        LanguageOption("pl", "Polish", "Polski", "pl-PL"),
        LanguageOption("sv", "Swedish", "Svenska", "sv-SE"),
        LanguageOption("el", "Greek", "Ελληνικά", "el-GR"),
        LanguageOption("he", "Hebrew", "עברית", "he-IL", rtl = true),
        LanguageOption("uk", "Ukrainian", "Українська", "uk-UA"),
        LanguageOption("sw", "Swahili", "Kiswahili", "sw-KE"),
        LanguageOption("km", "Khmer", "ភាសាខ្មែរ", "km-KH"),
        LanguageOption("my", "Burmese", "မြန်မာဘာသာ", "my-MM"),
        LanguageOption("af", "Afrikaans", "Afrikaans", "af-ZA")
    )

    val countries: List<CountryOption> = listOf(
        CountryOption("IN", "India", "🇮🇳", "South Asia", "hi", listOf("hi", "en", "ta", "te", "bn", "mr", "gu", "kn", "ml", "pa", "ur")),
        CountryOption("VN", "Vietnam", "🇻🇳", "Southeast Asia", "vi", listOf("vi", "en")),
        CountryOption("AE", "United Arab Emirates", "🇦🇪", "Middle East", "ar", listOf("ar", "en", "hi")),
        CountryOption("SG", "Singapore", "🇸🇬", "Southeast Asia", "en", listOf("en", "zh", "ms", "ta")),
        CountryOption("US", "United States", "🇺🇸", "North America", "en", listOf("en", "es")),
        CountryOption("GB", "United Kingdom", "🇬🇧", "Europe", "en", listOf("en")),
        CountryOption("TH", "Thailand", "🇹🇭", "Southeast Asia", "th", listOf("th", "en")),
        CountryOption("ID", "Indonesia", "🇮🇩", "Southeast Asia", "id", listOf("id", "en")),
        CountryOption("MY", "Malaysia", "🇲🇾", "Southeast Asia", "ms", listOf("ms", "en", "zh", "ta")),
        CountryOption("PH", "Philippines", "🇵🇭", "Southeast Asia", "tl", listOf("tl", "en")),
        CountryOption("JP", "Japan", "🇯🇵", "East Asia", "ja", listOf("ja", "en")),
        CountryOption("KR", "South Korea", "🇰🇷", "East Asia", "ko", listOf("ko", "en")),
        CountryOption("CN", "China", "🇨🇳", "East Asia", "zh", listOf("zh", "en")),
        CountryOption("TW", "Taiwan", "🇹🇼", "East Asia", "zh-TW", listOf("zh-TW", "en")),
        CountryOption("SA", "Saudi Arabia", "🇸🇦", "Middle East", "ar", listOf("ar", "en")),
        CountryOption("EG", "Egypt", "🇪🇬", "Middle East & Africa", "ar", listOf("ar", "en")),
        CountryOption("ES", "Spain", "🇪🇸", "Europe", "es", listOf("es", "en")),
        CountryOption("MX", "Mexico", "🇲🇽", "Americas", "es", listOf("es", "en")),
        CountryOption("CO", "Colombia", "🇨🇴", "Americas", "es", listOf("es", "en")),
        CountryOption("AR", "Argentina", "🇦🇷", "Americas", "es", listOf("es", "en")),
        CountryOption("FR", "France", "🇫🇷", "Europe", "fr", listOf("fr", "en")),
        CountryOption("DE", "Germany", "🇩🇪", "Europe", "de", listOf("de", "en")),
        CountryOption("IT", "Italy", "🇮🇹", "Europe", "it", listOf("it", "en")),
        CountryOption("BR", "Brazil", "🇧🇷", "Americas", "pt", listOf("pt", "en")),
        CountryOption("PT", "Portugal", "🇵🇹", "Europe", "pt", listOf("pt", "en")),
        CountryOption("CA", "Canada", "🇨🇦", "North America", "en", listOf("en", "fr")),
        CountryOption("AU", "Australia", "🇦🇺", "Oceania", "en", listOf("en")),
        CountryOption("BD", "Bangladesh", "🇧🇩", "South Asia", "bn", listOf("bn", "en")),
        CountryOption("PK", "Pakistan", "🇵🇰", "South Asia", "ur", listOf("ur", "en", "pa")),
        CountryOption("NP", "Nepal", "🇳🇵", "South Asia", "ne", listOf("ne", "hi", "en")),
        CountryOption("LK", "Sri Lanka", "🇱🇰", "South Asia", "si", listOf("si", "ta", "en")),
        CountryOption("TR", "Turkey", "🇹🇷", "Europe & Asia", "tr", listOf("tr", "en")),
        CountryOption("RU", "Russia", "🇷🇺", "Europe & Asia", "ru", listOf("ru", "en")),
        CountryOption("NL", "Netherlands", "🇳🇱", "Europe", "nl", listOf("nl", "en")),
        CountryOption("PL", "Poland", "🇵🇱", "Europe", "pl", listOf("pl", "en")),
        CountryOption("SE", "Sweden", "🇸🇪", "Europe", "sv", listOf("sv", "en")),
        CountryOption("GR", "Greece", "🇬🇷", "Europe", "el", listOf("el", "en")),
        CountryOption("IL", "Israel", "🇮🇱", "Middle East", "he", listOf("he", "ar", "en")),
        CountryOption("UA", "Ukraine", "🇺🇦", "Europe", "uk", listOf("uk", "en")),
        CountryOption("KE", "Kenya", "🇰🇪", "Africa", "sw", listOf("sw", "en")),
        CountryOption("NG", "Nigeria", "🇳🇬", "Africa", "en", listOf("en")),
        CountryOption("ZA", "South Africa", "🇿🇦", "Africa", "en", listOf("en", "af")),
        CountryOption("KH", "Cambodia", "🇰🇭", "Southeast Asia", "km", listOf("km", "en")),
        CountryOption("MM", "Myanmar", "🇲🇲", "Southeast Asia", "my", listOf("my", "en"))
    )

    fun findLanguageByCode(code: String): LanguageOption =
        languages.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: languages.first()

    fun findCountryByCode(code: String): CountryOption =
        countries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: countries.first()

    fun languagesForCountry(country: CountryOption): List<LanguageOption> {
        val prioritized = country.regionalLanguageCodes.mapNotNull { code ->
            languages.firstOrNull { it.code == code }
        }
        val remaining = languages.filter { lang -> prioritized.none { it.code == lang.code } }
        return prioritized + remaining
    }
}
