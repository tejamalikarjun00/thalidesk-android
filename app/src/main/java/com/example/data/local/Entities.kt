package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "restaurant_config")
data class RestaurantConfigEntity(
    @PrimaryKey val id: Int = 1,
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

@Entity(tableName = "menu_items")
data class MenuItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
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

@Entity(tableName = "orders")
data class OrderEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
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

@Entity(tableName = "dish_ratings")
data class DishRatingEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val orderId: Int,
    val menuItemId: Int,
    val dishName: String,
    val tableNumber: Int,
    val stars: Int,
    val comment: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "customer_notifications")
data class CustomerNotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val orderId: Int,
    val orderCode: String,
    val tableNumber: Int,
    val title: String,
    val message: String,
    val readFlag: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "menu_change_logs")
data class MenuChangeLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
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
@Entity(tableName = "owner_subscription_alerts")
data class OwnerSubscriptionAlertEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val message: String,
    val severity: String, // INFO, WARNING, EXPIRED
    val readFlag: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "subscription_payment_logs")
data class SubscriptionPaymentLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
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
