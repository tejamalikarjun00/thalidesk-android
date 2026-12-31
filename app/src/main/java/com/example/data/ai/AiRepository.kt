package com.example.data.ai

import com.example.data.model.FraudCheckResult

/**
 * Single AI gateway interface for ThaliDesk.
 * Implemented by [FirebaseAiRepository] using Firebase AI Logic (`Firebase.ai`) and App Check.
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
