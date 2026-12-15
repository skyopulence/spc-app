package com.example.guardian

import android.util.Log
import com.example.data.LanguageOption
import com.example.data.QuickTranslationResult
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

private const val TAG = "GuardianAiService"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

/**
 * Firebase AI Logic service powering SKY Travel Guardian's Smart Travel Assistant
 * and Global Multilingual Communication engine.
 * Always marks AI travel guidance as ContentProvenance.AI_SUGGESTION to distinguish it
 * from verified official advisories and emergency directories.
 */
class GuardianAiService {

    private val assistantSchema = Schema.obj(
        properties = mapOf(
            "itineraryTips" to Schema.array(
                items = Schema.string(),
                description = "3-4 practical personalized itinerary and destination tips"
            ),
            "culturalEtiquette" to Schema.array(
                items = Schema.string(),
                description = "2-3 respectful local cultural etiquette tips"
            ),
            "currencyAndPayments" to Schema.string(
                description = "Local currency name, typical card vs cash guidance, and tipping norms"
            ),
            "localTransportTips" to Schema.array(
                items = Schema.string(),
                description = "2-3 safe local transport and airport transfer tips"
            ),
            "safetyReminder" to Schema.string(
                description = "Clear general tourist safety reminder noting to verify official government advisories"
            )
        )
    )

    private val postBatchSchema = Schema.obj(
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

    private val speechTranslationSchema = Schema.obj(
        properties = mapOf(
            "translatedText" to Schema.string(description = "Accurate, natural translation in the target language"),
            "pronunciationHint" to Schema.string(description = "Easy phonetic guide for speaking aloud")
        )
    )

    private fun structuredConfig(schema: Schema, maxTokens: Int, level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = schema
        maxOutputTokens = maxTokens
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryAssistantModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = structuredConfig(assistantSchema, 4096, ThinkingLevel.LOW)
        )
    }
    private val fallbackAssistantModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = structuredConfig(assistantSchema, 4096, ThinkingLevel.MINIMAL)
        )
    }

    private val primaryPostBatchModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = structuredConfig(postBatchSchema, 4096, ThinkingLevel.LOW)
        )
    }
    private val fallbackPostBatchModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = structuredConfig(postBatchSchema, 4096, ThinkingLevel.MINIMAL)
        )
    }

    private val primarySpeechModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = structuredConfig(speechTranslationSchema, 2048, ThinkingLevel.LOW)
        )
    }
    private val fallbackSpeechModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = structuredConfig(speechTranslationSchema, 2048, ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun streamJsonWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String
    ): String {
        suspend fun collect(model: GenerativeModel): String {
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val text = chunk.text
                if (!text.isNullOrEmpty()) buffer.append(text)
            }
            return buffer.toString()
        }

        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { collect(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; falling back to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { collect(fallback) }
    }

    suspend fun generateTravelGuidance(
        destinationCountry: String,
        userQuestion: String,
        preferredLanguage: LanguageOption,
        savedHotelsSummary: String
    ): Result<TravelAssistantGuidance> {
        val cleanQuery = userQuestion.trim().ifBlank {
            "Give me practical itinerary tips, cultural etiquette, currency guidance, and safe transport advice for $destinationCountry."
        }
        val prompt = buildString {
            appendLine("You are SKY Travel Guardian, a polite tourist travel assistant for SKY Prosperity Club members.")
            appendLine("Respond in ${preferredLanguage.englishName} (${preferredLanguage.nativeName}, BCP-47: ${preferredLanguage.code}).")
            appendLine("Destination country: $destinationCountry.")
            if (savedHotelsSummary.isNotBlank()) {
                appendLine("Member saved places/itinerary context: $savedHotelsSummary.")
            }
            appendLine("Member question: $cleanQuery")
            appendLine("Important: Never claim to dispatch emergency services. Always remind travelers to check official local government advisories for real-time restrictions.")
        }

        return try {
            val raw = streamJsonWithFallback(primaryAssistantModel, fallbackAssistantModel, prompt)
            if (raw.isBlank()) {
                return Result.failure(IllegalStateException("Travel Assistant returned an empty response."))
            }
            val json = JSONObject(raw)
            fun readList(key: String): List<String> {
                val arr = json.optJSONArray(key) ?: return emptyList()
                return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
            }
            Result.success(
                TravelAssistantGuidance(
                    destinationCountry = destinationCountry,
                    query = cleanQuery,
                    itineraryTips = readList("itineraryTips"),
                    culturalEtiquette = readList("culturalEtiquette"),
                    currencyAndPayments = json.optString("currencyAndPayments", ""),
                    localTransportTips = readList("localTransportTips"),
                    safetyReminder = json.optString("safetyReminder", ""),
                    provenance = ContentProvenance.AI_SUGGESTION
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Travel assistant timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Travel assistant failed", e)
            Result.failure(e)
        }
    }

    suspend fun translateCommunityPosts(
        posts: List<GuardianCommunityPost>,
        targetLanguage: LanguageOption
    ): Result<Map<String, String>> {
        val toTranslate = posts.filter {
            !it.sourceLanguageCode.equals(targetLanguage.code, ignoreCase = true) && it.originalText.isNotBlank()
        }
        if (toTranslate.isEmpty()) return Result.success(emptyMap())

        val inputArray = JSONArray()
        toTranslate.forEach { post ->
            inputArray.put(
                JSONObject().apply {
                    put("id", post.postId.ifBlank { post.id })
                    put("sourceLanguage", post.sourceLanguageName)
                    put("text", post.originalText)
                }
            )
        }
        val prompt = buildString {
            appendLine("Translate these moderated travel community posts into clear, natural ${targetLanguage.englishName} (${targetLanguage.nativeName}, BCP-47: ${targetLanguage.code}).")
            appendLine("Keep exact 'id' values and preserve proper nouns, times, and safety terms accurately.")
            appendLine(inputArray.toString())
        }

        return try {
            val raw = streamJsonWithFallback(primaryPostBatchModel, fallbackPostBatchModel, prompt)
            if (raw.isBlank()) return Result.failure(IllegalStateException("Empty community translation response."))
            val json = JSONObject(raw)
            val arr = json.optJSONArray("translations") ?: JSONArray()
            val mapped = mutableMapOf<String, String>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val translated = obj.optString("translatedText")
                if (id.isNotBlank() && translated.isNotBlank()) {
                    mapped[id] = translated
                }
            }
            Result.success(mapped)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Community post translation timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Community post translation failed", e)
            Result.failure(e)
        }
    }

    suspend fun translateTouristPhrase(
        sourceText: String,
        targetLanguage: LanguageOption
    ): Result<QuickTranslationResult> {
        val clean = sourceText.trim()
        if (clean.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter or speak a message to translate."))
        }
        val prompt = buildString {
            appendLine("Translate this tourist communication message accurately into polite, clear ${targetLanguage.englishName} (${targetLanguage.nativeName}, BCP-47: ${targetLanguage.code}).")
            appendLine("Also include a short phonetic pronunciation guide for speaking aloud.")
            appendLine("Message: $clean")
        }

        return try {
            val raw = streamJsonWithFallback(primarySpeechModel, fallbackSpeechModel, prompt)
            if (raw.isBlank()) return Result.failure(IllegalStateException("Translation returned empty response."))
            val json = JSONObject(raw)
            val translated = json.optString("translatedText", "").ifBlank { clean }
            val hint = json.optString("pronunciationHint", "")
            Result.success(
                QuickTranslationResult(
                    originalText = clean,
                    translatedText = translated,
                    pronunciationHint = hint,
                    targetLanguage = targetLanguage
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Speech phrase translation timed out", e)
            Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Speech phrase translation failed", e)
            Result.failure(e)
        }
    }
}
