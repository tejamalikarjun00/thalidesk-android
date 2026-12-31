package com.example.data.model

/**
 * Strictly 4 roles as required by Anna ai: Customer, Chef, Biller, and Owner only.
 */
enum class UserRole(val label: String, val subtitle: String) {
    CUSTOMER("Customer", "Scan QR, Order & Rate"),
    CHEF("Chef", "Kitchen Alerts & Ready Ping"),
    BILLER("Biller", "Verify Bills & Payments"),
    OWNER("Owner", "Setup, FSSAI, GST & Menu"),
}

enum class OrderStatus(val label: String) {
    AWAITING_BILLER("Awaiting Biller"),
    SENT_TO_CHEF("Sent to Chef"),
    COOKING("Cooking"),
    READY("Ready to Serve"),
    SERVED("Served"),
    FLAGGED_PRANK("Flagged Prank"),
    CANCELLED("Rejected"),
}

enum class PaymentStatus(val label: String) {
    PENDING_VERIFICATION("Pending Check"),
    VERIFIED("Verified"),
    REJECTED_FAKE("Fake / Rejected"),
}

enum class PaymentMethod(val label: String, val shortCode: String) {
    UPI("UPI Instant", "UPI"),
    GPAY_UPI("Google Pay", "GPay"),
    PHONEPE_UPI("PhonePe", "PhonePe"),
    PAYTM_UPI("Paytm UPI", "Paytm"),
}

enum class MenuCategory(val label: String) {
    ALL("All"),
    TIFFIN("Tiffin"),
    MAINS("Mains"),
    BEVERAGES("Beverages"),
    DESSERTS("Desserts"),
}

enum class SubscriptionPlan(
    val productId: String,
    val title: String,
    val durationDays: Int,
    val priceRupees: Double,
    val billingLabel: String,
    val badgeText: String?,
) {
    MONTHLY(
        productId = "thalidesk_monthly",
        title = "Monthly Plan",
        durationDays = 30,
        priceRupees = 999.0,
        billingLabel = "₹999 / month",
        badgeText = null,
    ),
    THREE_MONTHS(
        productId = "thalidesk_quarterly",
        title = "3-Month Package",
        durationDays = 90,
        priceRupees = 2499.0,
        billingLabel = "₹2,499 / 3 months",
        badgeText = "Save ₹498",
    );

    companion object {
        fun fromStored(raw: String?): SubscriptionPlan =
            entries.firstOrNull { it.name == raw } ?: MONTHLY

        fun fromProductId(productId: String): SubscriptionPlan? =
            entries.firstOrNull { it.productId == productId }
    }
}

enum class SubscriptionStatus(val label: String) {
    ACTIVE("Active"),
    EXPIRING_SOON("Expiring Soon"),
    EXPIRED("Expired"),
}

data class SubscriptionStateSummary(
    val plan: SubscriptionPlan,
    val status: SubscriptionStatus,
    val daysRemaining: Int,
    val expiryMillis: Long,
)

fun computeSubscriptionState(
    planRaw: String?,
    expiryMillis: Long,
    nowMillis: Long = System.currentTimeMillis(),
): SubscriptionStateSummary {
    val plan = SubscriptionPlan.fromStored(planRaw)
    val diffMs = expiryMillis - nowMillis
    val dayMs = 24L * 60L * 60L * 1000L
    val daysLeft = if (diffMs <= 0L) 0 else ((diffMs + dayMs - 1L) / dayMs).toInt()
    val status = when {
        diffMs <= 0L -> SubscriptionStatus.EXPIRED
        daysLeft <= 7 -> SubscriptionStatus.EXPIRING_SOON
        else -> SubscriptionStatus.ACTIVE
    }
    return SubscriptionStateSummary(
        plan = plan,
        status = status,
        daysRemaining = daysLeft,
        expiryMillis = expiryMillis,
    )
}

data class OrderedLineItem(
    val menuItemId: String,
    val name: String,
    val quantity: Int,
    val unitPrice: Double,
)

data class CartEntry(
    val menuItemId: String,
    val name: String,
    val unitPrice: Double,
    val veg: Boolean,
    val imageKey: String,
    val quantity: Int,
)

data class FraudCheckResult(
    val riskScore: Int, // 0..100
    val isHighRisk: Boolean,
    val flags: List<String>,
    val aiSummary: String,
    val isPlaceholderAi: Boolean = true,
)

data class MonthlyMenuLockState(
    val currentMonthKey: String,
    val currentMonthLabel: String,
    val nextWindowDateLabel: String,
    val canModifyThisMonth: Boolean,
    val lastActionSummary: String,
)

fun encodeLineItems(items: List<OrderedLineItem>): String =
    items.joinToString("|") { line ->
        val safeId = line.menuItemId.replace(":", "").replace("|", "")
        val safeName = line.name.replace(":", " ").replace("|", " ")
        "$safeId:$safeName:${line.quantity}:${line.unitPrice}"
    }

fun decodeLineItems(raw: String): List<OrderedLineItem> {
    if (raw.isBlank()) return emptyList()
    return raw.split("|").mapNotNull { token ->
        val parts = token.split(":")
        if (parts.size < 4) return@mapNotNull null
        val id = parts[0].trim()
        if (id.isEmpty()) return@mapNotNull null
        val name = parts[1]
        val qty = parts[2].toIntOrNull() ?: 1
        val price = parts[3].toDoubleOrNull() ?: 0.0
        OrderedLineItem(id, name, qty, price)
    }
}
