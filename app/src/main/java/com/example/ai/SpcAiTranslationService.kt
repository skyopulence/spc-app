package com.example.ai

import android.util.Log
import com.example.data.AcademyModule
import com.example.data.CommunityMessage
import com.example.data.LanguageOption
import com.example.data.LocalizedAcademyModule
import com.example.data.LocalizedUiStrings
import com.example.data.QuickTranslationResult
import com.example.data.QuizQuestion
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "SpcAiTranslation"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class SpcAiTranslationService {

    // In-memory caches to keep switching tabs or re-opening lessons instant
    private val uiStringsCache = mutableMapOf<String, LocalizedUiStrings>(
        "en" to LocalizedUiStrings()
    )
    private val moduleCache = mutableMapOf<String, LocalizedAcademyModule>()

    // --- SCHEMAS ---

    private val uiStringsSchema = Schema.obj(
        properties = mapOf(
            "clubTagline" to Schema.string(),
            "navHome" to Schema.string(),
            "navCommunity" to Schema.string(),
            "navAcademy" to Schema.string(),
            "navProfile" to Schema.string(),
            "welcomeBack" to Schema.string(),
            "activeLanguageBanner" to Schema.string(),
            "switchLanguage" to Schema.string(),
            "globalHighlightsTitle" to Schema.string(),
            "continueLearning" to Schema.string(),
            "joinGlobalChat" to Schema.string(),
            "xpLabel" to Schema.string(),
            "coursesDoneLabel" to Schema.string(),
            "memberTierLabel" to Schema.string(),
            "communitySubtitle" to Schema.string(),
            "chatInputPlaceholder" to Schema.string(),
            "sendButton" to Schema.string(),
            "translatingLabel" to Schema.string(),
            "showOriginal" to Schema.string(),
            "showTranslated" to Schema.string(),
            "listenAudio" to Schema.string(),
            "liveInterpreterTitle" to Schema.string(),
            "liveInterpreterSubtitle" to Schema.string(),
            "academyTitle" to Schema.string(),
            "academySubtitle" to Schema.string(),
            "startLesson" to Schema.string(),
            "reviewLesson" to Schema.string(),
            "audioLessonHeader" to Schema.string(),
            "keyTakeawaysHeader" to Schema.string(),
            "startQuizButton" to Schema.string(),
            "submitAnswerButton" to Schema.string(),
            "nextQuestionButton" to Schema.string(),
            "finishQuizButton" to Schema.string(),
            "quizPassedTitle" to Schema.string(),
            "quizTryAgainTitle" to Schema.string(),
            "retakeQuiz" to Schema.string(),
            "passportTitle" to Schema.string(),
            "countryAndLanguageTitle" to Schema.string(),
            "signOutLabel" to Schema.string(),
            "emptyChatPrompt" to Schema.string(),
            "channelGlobal" to Schema.string(),
            "channelHospitality" to Schema.string(),
            "channelAcademy" to Schema.string(),
            "channelWellness" to Schema.string(),
            "highlight1Title" to Schema.string(),
            "highlight1Subtitle" to Schema.string(),
            "highlight2Title" to Schema.string(),
            "highlight2Subtitle" to Schema.string(),
            "highlight3Title" to Schema.string(),
            "highlight3Subtitle" to Schema.string()
        )
    )

    private val chatBatchSchema = Schema.obj(
        properties = mapOf(
            "translations" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "id" to Schema.string(),
                        "translatedText" to Schema.string()
                    )
                )
            )
        )
    )

    private val academyModuleSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(),
            "subtitle" to Schema.string(),
            "categoryLabel" to Schema.string(),
            "keyTakeaways" to Schema.array(items = Schema.string()),
            "audioScriptSentences" to Schema.array(items = Schema.string()),
            "quizQuestions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "prompt" to Schema.string(),
                        "options" to Schema.array(items = Schema.string()),
                        "explanation" to Schema.string()
                    )
                )
            )
        )
    )

    private val quickPhraseSchema = Schema.obj(
        properties = mapOf(
            "translatedText" to Schema.string(description = "Natural translation in the requested language"),
            "pronunciationHint" to Schema.string(description = "Easy phonetic guide or helpful cultural note")
        )
    )

    private val courseCatalogSchema = Schema.obj(
        properties = mapOf(
            "courses" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "id" to Schema.string(),
                        "title" to Schema.string(),
                        "subtitle" to Schema.string(),
                        "categoryLabel" to Schema.string()
                    )
                )
            )
        )
    )

    private val catalogCache = mutableMapOf<String, Map<String, Triple<String, String, String>>>()

    // --- LAZY MODELS (PRIMARY + FALLBACK) ---

    private fun structuredConfig(schema: Schema, maxTokens: Int, level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = schema
        maxOutputTokens = maxTokens
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryUiModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = structuredConfig(uiStringsSchema, 4096, ThinkingLevel.LOW)
        )
    }
    private val fallbackUiModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = structuredConfig(uiStringsSchema, 4096, ThinkingLevel.MINIMAL)
        )
    }

    private val primaryChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = structuredConfig(chatBatchSchema, 4096, ThinkingLevel.LOW)
        )
    }
    private val fallbackChatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = structuredConfig(chatBatchSchema, 4096, ThinkingLevel.MINIMAL)
        )
    }

    private val primaryAcademyModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = structuredConfig(academyModuleSchema, 8192, ThinkingLevel.LOW)
        )
    }
    private val fallbackAcademyModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = structuredConfig(academyModuleSchema, 8192, ThinkingLevel.MINIMAL)
        )
    }

    private val primaryPhraseModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = structuredConfig(quickPhraseSchema, 2048, ThinkingLevel.LOW)
        )
    }
    private val fallbackPhraseModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = structuredConfig(quickPhraseSchema, 2048, ThinkingLevel.MINIMAL)
        )
    }

    private val primaryCatalogModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = structuredConfig(courseCatalogSchema, 4096, ThinkingLevel.LOW)
        )
    }
    private val fallbackCatalogModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = structuredConfig(courseCatalogSchema, 4096, ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun streamJsonWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String
    ): String {
        suspend fun collectFrom(model: GenerativeModel): String {
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val text = chunk.text
                if (!text.isNullOrEmpty()) {
                    buffer.append(text)
                }
            }
            return buffer.toString()
        }

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { collectFrom(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; falling back to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { collectFrom(fallback) }
    }

    // --- 1. DYNAMIC APP UI LOCALIZATION ---

    suspend fun translateUiStrings(targetLang: LanguageOption): Result<LocalizedUiStrings> {
        if (targetLang.code.equals("en", ignoreCase = true)) {
            return Result.success(LocalizedUiStrings(languageCode = "en"))
        }
        uiStringsCache[targetLang.code]?.let { return Result.success(it) }

        val base = LocalizedUiStrings()
        val prompt = buildString {
            appendLine("Translate the following Android mobile app UI strings for SKY Prosperity Club (SPC) into natural, idiomatic ${targetLang.englishName} (${targetLang.nativeName}, BCP-47 code: ${targetLang.code}).")
            appendLine("Keep navigation labels concise (1-2 short words). Preserve 'SPC' or 'SKY Prosperity Club' brand identity naturally.")
            appendLine("Source JSON:")
            appendLine(
                JSONObject().apply {
                    put("clubTagline", base.clubTagline)
                    put("navHome", base.navHome)
                    put("navCommunity", base.navCommunity)
                    put("navAcademy", base.navAcademy)
                    put("navProfile", base.navProfile)
                    put("welcomeBack", base.welcomeBack)
                    put("activeLanguageBanner", base.activeLanguageBanner)
                    put("switchLanguage", base.switchLanguage)
                    put("globalHighlightsTitle", base.globalHighlightsTitle)
                    put("continueLearning", base.continueLearning)
                    put("joinGlobalChat", base.joinGlobalChat)
                    put("xpLabel", base.xpLabel)
                    put("coursesDoneLabel", base.coursesDoneLabel)
                    put("memberTierLabel", base.memberTierLabel)
                    put("communitySubtitle", base.communitySubtitle)
                    put("chatInputPlaceholder", base.chatInputPlaceholder)
                    put("sendButton", base.sendButton)
                    put("translatingLabel", base.translatingLabel)
                    put("showOriginal", base.showOriginal)
                    put("showTranslated", base.showTranslated)
                    put("listenAudio", base.listenAudio)
                    put("liveInterpreterTitle", base.liveInterpreterTitle)
                    put("liveInterpreterSubtitle", base.liveInterpreterSubtitle)
                    put("academyTitle", base.academyTitle)
                    put("academySubtitle", base.academySubtitle)
                    put("startLesson", base.startLesson)
                    put("reviewLesson", base.reviewLesson)
                    put("audioLessonHeader", base.audioLessonHeader)
                    put("keyTakeawaysHeader", base.keyTakeawaysHeader)
                    put("startQuizButton", base.startQuizButton)
                    put("submitAnswerButton", base.submitAnswerButton)
                    put("nextQuestionButton", base.nextQuestionButton)
                    put("finishQuizButton", base.finishQuizButton)
                    put("quizPassedTitle", base.quizPassedTitle)
                    put("quizTryAgainTitle", base.quizTryAgainTitle)
                    put("retakeQuiz", base.retakeQuiz)
                    put("passportTitle", base.passportTitle)
                    put("countryAndLanguageTitle", base.countryAndLanguageTitle)
                    put("signOutLabel", base.signOutLabel)
                    put("emptyChatPrompt", base.emptyChatPrompt)
                    put("channelGlobal", base.channelGlobal)
                    put("channelHospitality", base.channelHospitality)
                    put("channelAcademy", base.channelAcademy)
                    put("channelWellness", base.channelWellness)
                    put("highlight1Title", base.highlight1Title)
                    put("highlight1Subtitle", base.highlight1Subtitle)
                    put("highlight2Title", base.highlight2Title)
                    put("highlight2Subtitle", base.highlight2Subtitle)
                    put("highlight3Title", base.highlight3Title)
                    put("highlight3Subtitle", base.highlight3Subtitle)
                }.toString()
            )
        }

        return try {
            val raw = streamJsonWithFallback(primaryUiModel, fallbackUiModel, prompt)
            if (raw.isBlank()) {
                return Result.failure(IllegalStateException("Translation returned empty response."))
            }
            val json = JSONObject(raw)
            fun str(key: String, fallback: String): String = json.optString(key, fallback).ifBlank { fallback }

            val localized = LocalizedUiStrings(
                languageCode = targetLang.code,
                clubTitle = "SKY Prosperity Club",
                clubTagline = str("clubTagline", base.clubTagline),
                navHome = str("navHome", base.navHome),
                navCommunity = str("navCommunity", base.navCommunity),
                navAcademy = str("navAcademy", base.navAcademy),
                navProfile = str("navProfile", base.navProfile),
                welcomeBack = str("welcomeBack", base.welcomeBack),
                activeLanguageBanner = str("activeLanguageBanner", base.activeLanguageBanner),
                switchLanguage = str("switchLanguage", base.switchLanguage),
                globalHighlightsTitle = str("globalHighlightsTitle", base.globalHighlightsTitle),
                continueLearning = str("continueLearning", base.continueLearning),
                joinGlobalChat = str("joinGlobalChat", base.joinGlobalChat),
                xpLabel = str("xpLabel", base.xpLabel),
                coursesDoneLabel = str("coursesDoneLabel", base.coursesDoneLabel),
                memberTierLabel = str("memberTierLabel", base.memberTierLabel),
                communitySubtitle = str("communitySubtitle", base.communitySubtitle),
                chatInputPlaceholder = str("chatInputPlaceholder", base.chatInputPlaceholder),
                sendButton = str("sendButton", base.sendButton),
                translatingLabel = str("translatingLabel", base.translatingLabel),
                showOriginal = str("showOriginal", base.showOriginal),
                showTranslated = str("showTranslated", base.showTranslated),
                listenAudio = str("listenAudio", base.listenAudio),
                liveInterpreterTitle = str("liveInterpreterTitle", base.liveInterpreterTitle),
                liveInterpreterSubtitle = str("liveInterpreterSubtitle", base.liveInterpreterSubtitle),
                academyTitle = str("academyTitle", base.academyTitle),
                academySubtitle = str("academySubtitle", base.academySubtitle),
                startLesson = str("startLesson", base.startLesson),
                reviewLesson = str("reviewLesson", base.reviewLesson),
                audioLessonHeader = str("audioLessonHeader", base.audioLessonHeader),
                keyTakeawaysHeader = str("keyTakeawaysHeader", base.keyTakeawaysHeader),
                startQuizButton = str("startQuizButton", base.startQuizButton),
                submitAnswerButton = str("submitAnswerButton", base.submitAnswerButton),
                nextQuestionButton = str("nextQuestionButton", base.nextQuestionButton),
                finishQuizButton = str("finishQuizButton", base.finishQuizButton),
                quizPassedTitle = str("quizPassedTitle", base.quizPassedTitle),
                quizTryAgainTitle = str("quizTryAgainTitle", base.quizTryAgainTitle),
                retakeQuiz = str("retakeQuiz", base.retakeQuiz),
                passportTitle = str("passportTitle", base.passportTitle),
                countryAndLanguageTitle = str("countryAndLanguageTitle", base.countryAndLanguageTitle),
                signOutLabel = str("signOutLabel", base.signOutLabel),
                emptyChatPrompt = str("emptyChatPrompt", base.emptyChatPrompt),
                channelGlobal = str("channelGlobal", base.channelGlobal),
                channelHospitality = str("channelHospitality", base.channelHospitality),
                channelAcademy = str("channelAcademy", base.channelAcademy),
                channelWellness = str("channelWellness", base.channelWellness),
                highlight1Title = str("highlight1Title", base.highlight1Title),
                highlight1Subtitle = str("highlight1Subtitle", base.highlight1Subtitle),
                highlight2Title = str("highlight2Title", base.highlight2Title),
                highlight2Subtitle = str("highlight2Subtitle", base.highlight2Subtitle),
                highlight3Title = str("highlight3Title", base.highlight3Title),
                highlight3Subtitle = str("highlight3Subtitle", base.highlight3Subtitle)
            )
            uiStringsCache[targetLang.code] = localized
            Result.success(localized)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "UI translation timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "UI translation failed", e)
            Result.failure(e)
        }
    }

    // --- 2. REAL-TIME COMMUNITY CHAT BATCH TRANSLATION ---

    suspend fun translateMessagesBatch(
        messages: List<CommunityMessage>,
        targetLang: LanguageOption
    ): Result<Map<String, String>> {
        if (messages.isEmpty()) return Result.success(emptyMap())

        val inputArray = JSONArray()
        messages.forEach { msg ->
            inputArray.put(
                JSONObject().apply {
                    put("id", msg.id)
                    put("sourceLanguage", msg.sourceLanguageName)
                    put("text", msg.originalText)
                }
            )
        }

        val prompt = buildString {
            appendLine("Translate each community chat message below into natural, friendly ${targetLang.englishName} (${targetLang.nativeName}, BCP-47: ${targetLang.code}).")
            appendLine("Preserve tone, warmth, emojis, and proper nouns. Return each translated item with the exact same 'id'.")
            appendLine("Messages JSON:")
            appendLine(inputArray.toString())
        }

        return try {
            val raw = streamJsonWithFallback(primaryChatModel, fallbackChatModel, prompt)
            if (raw.isBlank()) {
                return Result.failure(IllegalStateException("Chat translation returned empty response."))
            }
            val json = JSONObject(raw)
            val arr = json.optJSONArray("translations") ?: JSONArray()
            val resultMap = mutableMapOf<String, String>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val id = item.optString("id")
                val translated = item.optString("translatedText")
                if (id.isNotBlank() && translated.isNotBlank()) {
                    resultMap[id] = translated
                }
            }
            Result.success(resultMap)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Chat translation timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Chat translation failed", e)
            Result.failure(e)
        }
    }

    // --- 3. DYNAMIC BUSINESS ACADEMY LESSON + AUDIO SCRIPT + QUIZ TRANSLATION ---

    suspend fun translateAcademyModule(
        module: AcademyModule,
        targetLang: LanguageOption
    ): Result<LocalizedAcademyModule> {
        if (targetLang.code.equals("en", ignoreCase = true)) {
            return Result.success(
                LocalizedAcademyModule(
                    moduleId = module.id,
                    languageCode = "en",
                    title = module.title,
                    subtitle = module.subtitle,
                    categoryLabel = module.categoryLabel,
                    keyTakeaways = module.keyTakeaways,
                    audioScriptSentences = module.audioScriptSentences,
                    quizQuestions = module.quizQuestions
                )
            )
        }

        val cacheKey = "${module.id}_${targetLang.code}"
        moduleCache[cacheKey]?.let { return Result.success(it) }

        val quizJsonArray = JSONArray()
        module.quizQuestions.forEach { q ->
            quizJsonArray.put(
                JSONObject().apply {
                    put("prompt", q.prompt)
                    put("options", JSONArray(q.options))
                    put("explanation", q.explanation)
                }
            )
        }

        val sourcePayload = JSONObject().apply {
            put("title", module.title)
            put("subtitle", module.subtitle)
            put("categoryLabel", module.categoryLabel)
            put("keyTakeaways", JSONArray(module.keyTakeaways))
            put("audioScriptSentences", JSONArray(module.audioScriptSentences))
            put("quizQuestions", quizJsonArray)
        }

        val prompt = buildString {
            appendLine("Translate this SKY Prosperity Club Business Academy lesson, spoken audio narration script, and multiple-choice quiz into clear, natural, warm spoken ${targetLang.englishName} (${targetLang.nativeName}, code: ${targetLang.code}).")
            appendLine("CRITICAL: Preserve the exact array count and order for keyTakeaways, audioScriptSentences, quizQuestions, and each question's 4 options so the correct answer index remains accurate.")
            appendLine("Source Lesson JSON:")
            appendLine(sourcePayload.toString())
        }

        return try {
            val raw = streamJsonWithFallback(primaryAcademyModel, fallbackAcademyModel, prompt)
            if (raw.isBlank()) {
                return Result.failure(IllegalStateException("Lesson translation returned empty response."))
            }
            val json = JSONObject(raw)

            fun readStringList(key: String, fallback: List<String>): List<String> {
                val arr = json.optJSONArray(key) ?: return fallback
                val parsed = (0 until arr.length()).mapNotNull { idx ->
                    arr.optString(idx).takeIf { it.isNotBlank() }
                }
                return if (parsed.isNotEmpty()) parsed else fallback
            }

            val parsedQuestions = mutableListOf<QuizQuestion>()
            val qArray = json.optJSONArray("quizQuestions")
            module.quizQuestions.forEachIndexed { idx, originalQ ->
                val obj = qArray?.optJSONObject(idx)
                if (obj != null) {
                    val optArr = obj.optJSONArray("options")
                    val translatedOptions = if (optArr != null && optArr.length() == originalQ.options.size) {
                        (0 until optArr.length()).map { optArr.optString(it, originalQ.options[it]) }
                    } else {
                        originalQ.options
                    }
                    parsedQuestions.add(
                        QuizQuestion(
                            prompt = obj.optString("prompt", originalQ.prompt).ifBlank { originalQ.prompt },
                            options = translatedOptions,
                            correctIndex = originalQ.correctIndex,
                            explanation = obj.optString("explanation", originalQ.explanation).ifBlank { originalQ.explanation }
                        )
                    )
                } else {
                    parsedQuestions.add(originalQ)
                }
            }

            val localized = LocalizedAcademyModule(
                moduleId = module.id,
                languageCode = targetLang.code,
                title = json.optString("title", module.title).ifBlank { module.title },
                subtitle = json.optString("subtitle", module.subtitle).ifBlank { module.subtitle },
                categoryLabel = json.optString("categoryLabel", module.categoryLabel).ifBlank { module.categoryLabel },
                keyTakeaways = readStringList("keyTakeaways", module.keyTakeaways),
                audioScriptSentences = readStringList("audioScriptSentences", module.audioScriptSentences),
                quizQuestions = parsedQuestions
            )
            moduleCache[cacheKey] = localized
            Result.success(localized)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Academy lesson translation timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Academy lesson translation failed", e)
            Result.failure(e)
        }
    }

    // --- 4. LIVE PHRASE INTERPRETER ---

    suspend fun translateQuickPhrase(
        phrase: String,
        targetLang: LanguageOption
    ): Result<QuickTranslationResult> {
        val clean = phrase.trim()
        if (clean.isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter a phrase to translate."))
        }

        val prompt = buildString {
            appendLine("Translate the following phrase into natural, polite ${targetLang.englishName} (${targetLang.nativeName}, BCP-47: ${targetLang.code}) for an international SKY Prosperity Club conversation.")
            appendLine("Also provide a short Latin-script pronunciation guide (or friendly usage tip if already Latin script).")
            appendLine("Phrase: $clean")
        }

        return try {
            val raw = streamJsonWithFallback(primaryPhraseModel, fallbackPhraseModel, prompt)
            if (raw.isBlank()) {
                return Result.failure(IllegalStateException("Interpreter returned empty response."))
            }
            val json = JSONObject(raw)
            val translated = json.optString("translatedText", "").ifBlank { clean }
            val hint = json.optString("pronunciationHint", "")
            Result.success(
                QuickTranslationResult(
                    originalText = clean,
                    translatedText = translated,
                    pronunciationHint = hint,
                    targetLanguage = targetLang
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Phrase translation timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Phrase translation failed", e)
            Result.failure(e)
        }
    }

    // --- 5. ACADEMY CATALOG PREVIEW TRANSLATION ---

    suspend fun translateCourseCatalog(
        modules: List<AcademyModule>,
        targetLang: LanguageOption
    ): Result<Map<String, Triple<String, String, String>>> {
        if (targetLang.code.equals("en", ignoreCase = true)) {
            return Result.success(
                modules.associate { it.id to Triple(it.title, it.subtitle, it.categoryLabel) }
            )
        }
        catalogCache[targetLang.code]?.let { return Result.success(it) }

        val arr = JSONArray()
        modules.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("title", m.title)
                    put("subtitle", m.subtitle)
                    put("categoryLabel", m.categoryLabel)
                }
            )
        }

        val prompt = buildString {
            appendLine("Translate these SKY Prosperity Club Business Academy course titles, subtitles, and category labels into natural ${targetLang.englishName} (${targetLang.nativeName}, BCP-47: ${targetLang.code}). Keep exact course 'id' values.")
            appendLine(arr.toString())
        }

        return try {
            val raw = streamJsonWithFallback(primaryCatalogModel, fallbackCatalogModel, prompt)
            if (raw.isBlank()) return Result.failure(IllegalStateException("Catalog translation returned empty response."))
            val json = JSONObject(raw)
            val list = json.optJSONArray("courses") ?: JSONArray()
            val mapped = mutableMapOf<String, Triple<String, String, String>>()
            for (i in 0 until list.length()) {
                val obj = list.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val title = obj.optString("title")
                val subtitle = obj.optString("subtitle")
                val cat = obj.optString("categoryLabel")
                if (id.isNotBlank() && title.isNotBlank()) {
                    mapped[id] = Triple(title, subtitle, cat)
                }
            }
            catalogCache[targetLang.code] = mapped
            Result.success(mapped)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Catalog translation timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Catalog translation failed", e)
            Result.failure(e)
        }
    }
}

