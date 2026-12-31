package com.example.data.ai

import android.util.Log
import com.example.data.model.FraudCheckResult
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
import org.json.JSONObject
import java.util.Locale

private const val TAG = "FirebaseAiRepo"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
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

class FirebaseAiRepository : AiRepository {
    override val isLiveAiConnected: Boolean = true
    override val noticeText: String =
        "Live Gemini AI Logic connected via Firebase App Check for fraud risk analysis and kitchen alerts."

    private val fraudSchema = Schema.obj(
        properties = mapOf(
            "riskScore" to Schema.integer(description = "Integer risk score from 0 (safe) to 100 (high fraud/prank risk)"),
            "isHighRisk" to Schema.boolean(description = "True if riskScore >= 50 or payment appears fake/short-paid"),
            "flags" to Schema.array(
                items = Schema.string(),
                description = "Concise list of detected anomalies (empty array if none)"
            ),
            "summary" to Schema.string(description = "One or two sentence recommendation for the biller"),
        )
    )

    private fun fraudConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = fraudSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun textConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryFraudModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = fraudConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackFraudModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = fraudConfig(ThinkingLevel.MINIMAL),
        )
    }

    private val primaryTextModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = textConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackTextModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = textConfig(ThinkingLevel.MINIMAL),
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase(Locale.US)
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    override suspend fun analyzeOrderRisk(
        tableNumber: Int,
        totalQuantity: Int,
        totalAmount: Double,
        claimedAmount: Double,
        utrReference: String,
        duplicateUtrCount: Int,
        recentTableOrdersCount: Int,
    ): FraudCheckResult {
        val prompt = buildString {
            appendLine("You are the payment fraud and prank-order analyst for an Indian dine-in restaurant (ThaliDesk).")
            appendLine("Evaluate this pending order and return structured JSON matching the schema.")
            appendLine("Rules:")
            appendLine("- Valid Indian UPI UTR references are exactly 12 digits.")
            appendLine("- Duplicate UTR count > 0 or claimedAmount < totalAmount - 0.50 is severe fraud risk (>= 50).")
            appendLine("- High single-table quantity (>= 6) or rapid repeat orders (>= 3 in 5 min) raises prank risk.")
            appendLine("- Invalid tableNumber (<= 0) raises QR spoofing risk.")
            appendLine("Order telemetry:")
            appendLine("- tableNumber: $tableNumber")
            appendLine("- totalQuantity: $totalQuantity")
            appendLine("- totalAmountINR: ${String.format(Locale.US, "%.2f", totalAmount)}")
            appendLine("- claimedAmountINR: ${String.format(Locale.US, "%.2f", claimedAmount)}")
            appendLine("- utrReference: ${utrReference.trim()}")
            appendLine("- duplicateUtrCount: $duplicateUtrCount")
            appendLine("- recentTableOrdersCountLast5Min: $recentTableOrdersCount")
        }

        val jsonString = runWithFallback(primaryFraudModel, fallbackFraudModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Gemini returned an empty fraud risk response.")
        }

        val json = JSONObject(jsonString)
        val riskScore = json.getInt("riskScore").coerceIn(0, 100)
        val isHighRisk = json.optBoolean("isHighRisk", riskScore >= 50)
        val flagsArray = json.optJSONArray("flags")
        val flags = buildList {
            if (flagsArray != null) {
                for (i in 0 until flagsArray.length()) {
                    val value = flagsArray.optString(i).trim()
                    if (value.isNotEmpty()) add(value)
                }
            }
        }
        val summary = json.getString("summary").trim()

        return FraudCheckResult(
            riskScore = riskScore,
            isHighRisk = isHighRisk,
            flags = flags,
            aiSummary = summary,
            isPlaceholderAi = false,
        )
    }

    override suspend fun draftReadyMessage(
        tableNumber: Int,
        itemsSummary: String,
        chefName: String,
    ): String {
        val prompt =
            "Write one warm, crisp, appetizing restaurant ready-to-serve notification (under 25 words, no quotes, no markdown) " +
                "for Table $tableNumber. Items: $itemsSummary. Signed casually by $chefName."

        val text = runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString().trim()
        }

        if (text.isBlank()) {
            throw IllegalStateException("Gemini returned an empty chef ready message.")
        }
        return text
    }

    override suspend fun spotlightSummary(
        dishName: String,
        avgRating: Double,
        reviewCount: Int,
    ): String {
        val formattedRating = String.format(Locale.US, "%.1f", avgRating)
        val prompt =
            "Write a single short upbeat menu spotlight tagline (under 18 words, no markdown) " +
                "highlighting '$dishName' rated $formattedRating stars across $reviewCount diner reviews."

        val text = runWithFallback(primaryTextModel, fallbackTextModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString().trim()
        }

        if (text.isBlank()) {
            throw IllegalStateException("Gemini returned an empty spotlight summary.")
        }
        return text
    }
}
