package com.example.data.ai

import com.example.data.model.FraudCheckResult
import java.util.Locale
import kotlin.math.abs

/**
 * Single AI gateway interface for Anna ai.
 * Because Firebase setup was declined, this uses a local placeholder implementation
 * that performs deterministic validation checks and returns clearly labeled sample insights.
 */
interface AiRepository {
    val isLiveAiConnected: Boolean
    val noticeText: String

    suspend fun analyzeOrderRisk(
        tableNumber: Int,
        totalQuantity: Int,
        totalAmount: Double,
        claimedAmount: Double,
        utrReference: String,
        duplicateUtrCount: Int,
        recentTableOrdersCount: Int,
    ): FraudCheckResult

    suspend fun draftReadyMessage(
        tableNumber: Int,
        itemsSummary: String,
        chefName: String = "Chef",
    ): String

    suspend fun spotlightSummary(
        dishName: String,
        avgRating: Double,
        reviewCount: Int,
    ): String
}

class PlaceholderAiRepository : AiRepository {
    override val isLiveAiConnected: Boolean = false
    override val noticeText: String =
        "AI insights currently show local sample checks. Enable Firebase AI Logic to connect live Gemini detection."

    override suspend fun analyzeOrderRisk(
        tableNumber: Int,
        totalQuantity: Int,
        totalAmount: Double,
        claimedAmount: Double,
        utrReference: String,
        duplicateUtrCount: Int,
        recentTableOrdersCount: Int,
    ): FraudCheckResult {
        val flags = mutableListOf<String>()
        var score = 6

        val cleanedUtr = utrReference.trim()
        if (!Regex("^[0-9]{12}$").matches(cleanedUtr)) {
            score += 42
            flags += "Malformed UTR reference (expected 12 digits)"
        }
        if (duplicateUtrCount > 0) {
            score += 50
            flags += "Duplicate UTR already used on a previous order"
        }
        if (abs(claimedAmount - totalAmount) > 0.5) {
            score += 45
            flags += "Claimed payment ₹${String.format(Locale.US, "%.2f", claimedAmount)} mismatches Bill ₹${String.format(Locale.US, "%.2f", totalAmount)}"
        }
        if (totalQuantity >= 6) {
            score += 24
            flags += "Unusually large single-table quantity ($totalQuantity items)"
        }
        if (recentTableOrdersCount >= 3) {
            score += 22
            flags += "Rapid repeat orders from Table $tableNumber ($recentTableOrdersCount in 5 min)"
        }
        if (tableNumber <= 0) {
            score += 35
            flags += "Invalid QR table identifier"
        }

        val bounded = score.coerceIn(0, 99)
        val highRisk = bounded >= 50
        val summary = when {
            highRisk -> "Sample local check (High Risk $bounded/100): Hold order at Biller desk and confirm real bank credit before dispatching to Chef."
            bounded >= 25 -> "Sample local check (Review $bounded/100): Verify the UTR reference inside your merchant UPI app."
            else -> "Sample local check (Low Risk $bounded/100): UTR format, payable amount, and table cadence look consistent."
        }

        return FraudCheckResult(
            riskScore = bounded,
            isHighRisk = highRisk,
            flags = flags,
            aiSummary = summary,
            isPlaceholderAi = true,
        )
    }

    override suspend fun draftReadyMessage(
        tableNumber: Int,
        itemsSummary: String,
        chefName: String,
    ): String {
        return "Table $tableNumber — your fresh order ($itemsSummary) is plated and ready! Prepared with care by $chefName."
    }

    override suspend fun spotlightSummary(
        dishName: String,
        avgRating: Double,
        reviewCount: Int,
    ): String {
        return "Sample spotlight note: $dishName leads the menu at ${String.format(Locale.US, "%.1f", avgRating)}★ across $reviewCount diner scans."
    }
}
