package com.example.data.local

data class RestaurantConfigEntity(
    val id: String = "main",
    val ownerName: String,
    val ownerMobile: String,
    val otpVerified: Boolean,
    val restaurantName: String,
    val restaurantAddress: String,
    val totalTables: Int,
    val upiId: String,
    val bankAccountHolder: String,
    val bankName: String,
    val bankAccountLast4: String,
    val bankIfsc: String,
    val fssaiNumber: String,
    val fssaiVerified: Boolean,
    val gstNumber: String,
    val gstRatePercent: Double,
    val lastMenuChangeMonth: String,
    val lastMenuChangeAction: String,
    val lastMenuChangeTimestamp: Long,
    val setupCompleted: Boolean,
    val subscriptionPlan: String = "MONTHLY",
    val subscriptionStartMillis: Long = 0L,
    val subscriptionExpiryMillis: Long = 0L,
    val subscriptionAutoRenew: Boolean = true,
    val lastSubscriptionRef: String = "",
)

data class MenuItemEntity(
    val id: String = "",
    val name: String,
    val description: String,
    val category: String,
    val priceRupees: Double,
    val veg: Boolean,
    val imageKey: String,
    val spiceLevel: Int,
    val prepMinutes: Int,
    val ratingSum: Double,
    val ratingCount: Int,
    val available: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val averageRating: Double
        get() = if (ratingCount > 0) ratingSum / ratingCount else 0.0
}

data class OrderEntity(
    val id: String = "",
    val orderCode: String,
    val tableNumber: Int,
    val customerName: String,
    val itemsSummary: String,
    val itemsEncoded: String,
    val subtotal: Double,
    val gstAmount: Double,
    val totalAmount: Double,
    val paymentMethod: String,
    val utrReference: String,
    val claimedAmount: Double,
    val paymentStatus: String,
    val orderStatus: String,
    val fraudRiskScore: Int,
    val fraudFlags: String,
    val aiAnalysisSummary: String,
    val chefMessage: String = "",
    val billerNote: String = "",
    val chefAlertAcknowledged: Boolean = false,
    val rated: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
)

data class DishRatingEntity(
    val id: String = "",
    val orderId: String,
    val menuItemId: String,
    val dishName: String,
    val tableNumber: Int,
    val stars: Int,
    val comment: String,
    val createdAt: Long = System.currentTimeMillis(),
)

data class CustomerNotificationEntity(
    val id: String = "",
    val orderId: String,
    val orderCode: String,
    val tableNumber: Int,
    val title: String,
    val message: String,
    val readFlag: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

data class MenuChangeLogEntity(
    val id: String = "",
    val monthKey: String,
    val actionType: String,
    val itemName: String,
    val priceRupees: Double,
    val ownerName: String,
    val createdAt: Long = System.currentTimeMillis(),
)

/**
 * Strictly Owner-only subscription alerts. Never exposed to Chef, Biller, or Customer views.
 */
data class OwnerSubscriptionAlertEntity(
    val id: String = "",
    val title: String,
    val message: String,
    val severity: String, // INFO, WARNING, EXPIRED
    val readFlag: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

data class SubscriptionPaymentLogEntity(
    val id: String = "",
    val planName: String,
    val durationDays: Int,
    val amountRupees: Double,
    val gstRupees: Double,
    val totalRupees: Double,
    val referenceId: String,
    val ownerName: String,
    val periodEndMillis: Long,
    val createdAt: Long = System.currentTimeMillis(),
)
