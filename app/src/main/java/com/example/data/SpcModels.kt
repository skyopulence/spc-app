package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class MemberProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val membershipId: String = "UNLINKED",
    val membershipStatus: String = "unlinked",
    val cardNumber: String = "",
    val cardValidThru: String = "",
    val accountSource: String = "pending_link",
    val membershipVerified: Boolean = false,
    val displayName: String = "",
    val countryCode: String = "IN",
    val countryName: String = "India",
    val countryFlag: String = "🇮🇳",
    val nativeLanguageCode: String = "en",
    val nativeLanguageName: String = "English",
    val interestTrack: String = "hospitality",
    val membershipTier: String = "explorer",
    val totalXp: Long = 0L,
    val completedModulesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TravelBooking(
    @DocumentId val id: String = "",
    val bookingId: String = "",
    val membershipId: String = "",
    val bookingCode: String = "",
    val destination: String = "",
    val resortName: String = "",
    val checkInDate: String = "",
    val checkOutDate: String = "",
    val status: String = "confirmed",
    val guestCount: Long = 1L,
    val itineraryNotes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TrainingProgress(
    @DocumentId val id: String = "",
    val moduleId: String = "",
    val completed: Boolean = false,
    val audioProgressPercent: Long = 0L,
    val bestQuizScore: Long = 0L,
    val quizAttempts: Long = 0L,
    val lastLanguageCode: String = "en",
    val xpEarned: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunityMessage(
    @DocumentId val id: String = "",
    val channelId: String = "global_lounge",
    val channelScope: String = "club:global_lounge",
    val senderId: String = "",
    val senderName: String = "",
    val senderCountry: String = "",
    val senderCountryFlag: String = "🌐",
    val sourceLanguageCode: String = "en",
    val sourceLanguageName: String = "English",
    val originalText: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class SpcChannel(
    val id: String,
    val defaultTitle: String,
    val defaultDescription: String
) {
    GLOBAL_LOUNGE(
        id = "global_lounge",
        defaultTitle = "Global Lounge",
        defaultDescription = "Connect across every country with real-time native translation"
    ),
    HOSPITALITY_TRAVEL(
        id = "hospitality_travel",
        defaultTitle = "Hospitality & Travel",
        defaultDescription = "Curated retreats, India-Vietnam corridors & group itineraries"
    ),
    BUSINESS_ACADEMY(
        id = "business_academy",
        defaultTitle = "Business Academy",
        defaultDescription = "Discuss leadership lessons, quizzes & entrepreneurial growth"
    ),
    WELLNESS_RETREATS(
        id = "wellness_retreats",
        defaultTitle = "Wellness & Retreats",
        defaultDescription = "Mindful travel, restorative getaways & community well-being"
    );

    companion object {
        fun fromId(raw: String): SpcChannel =
            entries.firstOrNull { it.id == raw } ?: GLOBAL_LOUNGE
    }
}

enum class InterestTrack(val key: String, val defaultLabel: String) {
    HOSPITALITY("hospitality", "Global Hospitality & Travel"),
    ACADEMY("academy", "Business Academy"),
    LEADERSHIP("leadership", "Ethical Leadership"),
    WELLNESS("wellness", "Wellness Retreats");

    companion object {
        fun fromKey(raw: String): InterestTrack =
            entries.firstOrNull { it.key == raw } ?: HOSPITALITY
    }
}

data class QuizQuestion(
    val prompt: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

data class AcademyModule(
    val id: String,
    val trackKey: String,
    val orderIndex: Int,
    val durationMinutes: Int,
    val xpReward: Int,
    val title: String,
    val subtitle: String,
    val categoryLabel: String,
    val keyTakeaways: List<String>,
    val audioScriptSentences: List<String>,
    val quizQuestions: List<QuizQuestion>
)

data class LocalizedAcademyModule(
    val moduleId: String,
    val languageCode: String,
    val title: String,
    val subtitle: String,
    val categoryLabel: String,
    val keyTakeaways: List<String>,
    val audioScriptSentences: List<String>,
    val quizQuestions: List<QuizQuestion>
)

data class ClubHighlight(
    val id: String,
    val title: String,
    val subtitle: String,
    val locationTag: String
)

data class QuickTranslationResult(
    val originalText: String,
    val translatedText: String,
    val pronunciationHint: String,
    val targetLanguage: LanguageOption
)

/**
 * Dynamic UI dictionary converted in real time into the member's selected native language.
 */
data class LocalizedUiStrings(
    val languageCode: String = "en",
    val clubTitle: String = "SKY Prosperity Club",
    val clubTagline: String = "Global Hospitality, Travel & Business Academy",
    val navHome: String = "Home",
    val navCommunity: String = "Global Chat",
    val navAcademy: String = "Academy",
    val navProfile: String = "Passport",
    val welcomeBack: String = "Welcome back",
    val activeLanguageBanner: String = "Live Native Language Active",
    val switchLanguage: String = "Switch Language",
    val globalHighlightsTitle: String = "SPC Global Pillars",
    val continueLearning: String = "Continue Academy Training",
    val joinGlobalChat: String = "Join Live Multilingual Chat",
    val xpLabel: String = "Academy XP",
    val coursesDoneLabel: String = "Modules Completed",
    val memberTierLabel: String = "Club Tier",
    val communitySubtitle: String = "Write in your own language — every member reads & listens in theirs.",
    val chatInputPlaceholder: String = "Write in your native language...",
    val sendButton: String = "Send",
    val translatingLabel: String = "Translating live...",
    val showOriginal: String = "Show original",
    val showTranslated: String = "Show translation",
    val listenAudio: String = "Listen",
    val liveInterpreterTitle: String = "Live Phrase Interpreter",
    val liveInterpreterSubtitle: String = "Translate & speak any phrase for a fellow global member",
    val academyTitle: String = "SPC Business Academy",
    val academySubtitle: String = "Listen in your local language, master lessons & pass interactive quizzes",
    val startLesson: String = "Listen & Learn",
    val reviewLesson: String = "Review Module",
    val audioLessonHeader: String = "Local-Language Audio Lesson",
    val keyTakeawaysHeader: String = "Key Takeaways",
    val startQuizButton: String = "Take Interactive Quiz",
    val submitAnswerButton: String = "Submit Answer",
    val nextQuestionButton: String = "Next Question",
    val finishQuizButton: String = "Complete & Save Progress",
    val quizPassedTitle: String = "Module Mastered!",
    val quizTryAgainTitle: String = "Keep Growing — Try Again",
    val retakeQuiz: String = "Retake Quiz",
    val passportTitle: String = "Member Passport",
    val countryAndLanguageTitle: String = "Country & Native Language",
    val signOutLabel: String = "Sign Out",
    val emptyChatPrompt: String = "Start the global conversation! Write in your native language and members worldwide will read it in theirs.",
    val channelGlobal: String = "Global Lounge",
    val channelHospitality: String = "Hospitality & Travel",
    val channelAcademy: String = "Business Academy",
    val channelWellness: String = "Wellness & Retreats",
    val highlight1Title: String = "Global Hospitality Corridors",
    val highlight1Subtitle: String = "Curated coastal resorts & cross-border experiences across India, Vietnam & beyond.",
    val highlight2Title: String = "SPC Business Academy",
    val highlight2Subtitle: String = "Practical entrepreneurship, ethical leadership & real-world project evaluation.",
    val highlight3Title: String = "Community Travel Funds",
    val highlight3Subtitle: String = "Purposeful group itineraries connecting wellness practitioners, operators & families."
)
