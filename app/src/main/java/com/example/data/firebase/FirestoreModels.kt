package com.example.data.firebase

import androidx.annotation.Keep
import com.example.data.local.CustomerNotificationEntity
import com.example.data.local.DishRatingEntity
import com.example.data.local.MenuChangeLogEntity
import com.example.data.local.MenuItemEntity
import com.example.data.local.OrderEntity
import com.example.data.local.OwnerSubscriptionAlertEntity
import com.example.data.local.RestaurantConfigEntity
import com.example.data.local.SubscriptionPaymentLogEntity
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class RestaurantConfigDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val ownerName: String = "",
    val ownerMobile: String = "",
    val otpVerified: Boolean = false,
    val restaurantName: String = "",
    val restaurantAddress: String = "",
    val totalTables: Int = 12,
    val upiId: String = "",
    val bankAccountHolder: String = "",
    val bankName: String = "",
    val bankAccountLast4: String = "",
    val bankIfsc: String = "",
    val fssaiNumber: String = "",
    val fssaiVerified: Boolean = false,
    val gstNumber: String = "",
    val gstRatePercent: Double = 5.0,
    val lastMenuChangeMonth: String = "",
    val lastMenuChangeAction: String = "",
    val lastMenuChangeTimestamp: Long = 0L,
    val setupCompleted: Boolean = false,
    val subscriptionPlan: String = "MONTHLY",
    val subscriptionStartMillis: Long = 0L,
    val subscriptionExpiryMillis: Long = 0L,
    val subscriptionAutoRenew: Boolean = true,
    val lastSubscriptionRef: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toEntity(): RestaurantConfigEntity = RestaurantConfigEntity(
        id = id.ifBlank { "main" },
        ownerName = ownerName,
        ownerMobile = ownerMobile,
        otpVerified = otpVerified,
        restaurantName = restaurantName,
        restaurantAddress = restaurantAddress,
        totalTables = totalTables,
        upiId = upiId,
        bankAccountHolder = bankAccountHolder,
        bankName = bankName,
        bankAccountLast4 = bankAccountLast4,
        bankIfsc = bankIfsc,
        fssaiNumber = fssaiNumber,
        fssaiVerified = fssaiVerified,
        gstNumber = gstNumber,
        gstRatePercent = gstRatePercent,
        lastMenuChangeMonth = lastMenuChangeMonth,
        lastMenuChangeAction = lastMenuChangeAction,
        lastMenuChangeTimestamp = lastMenuChangeTimestamp,
        setupCompleted = setupCompleted,
        subscriptionPlan = subscriptionPlan,
        subscriptionStartMillis = subscriptionStartMillis,
        subscriptionExpiryMillis = subscriptionExpiryMillis,
        subscriptionAutoRenew = subscriptionAutoRenew,
        lastSubscriptionRef = lastSubscriptionRef,
    )
}

@Keep
@IgnoreExtraProperties
data class MenuItemDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val category: String = "",
    val priceRupees: Double = 0.0,
    val veg: Boolean = true,
    val imageKey: String = "dosa",
    val spiceLevel: Int = 2,
    val prepMinutes: Int = 12,
    val ratingSum: Double = 0.0,
    val ratingCount: Int = 0,
    val available: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toEntity(): MenuItemEntity = MenuItemEntity(
        id = id,
        name = name,
        description = description,
        category = category,
        priceRupees = priceRupees,
        veg = veg,
        imageKey = imageKey,
        spiceLevel = spiceLevel,
        prepMinutes = prepMinutes,
        ratingSum = ratingSum,
        ratingCount = ratingCount,
        available = available,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    )
}

@Keep
@IgnoreExtraProperties
data class OrderDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val orderCode: String = "",
    val tableNumber: Int = 1,
    val customerName: String = "",
    val itemsSummary: String = "",
    val itemsEncoded: String = "",
    val subtotal: Double = 0.0,
    val gstAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val paymentMethod: String = "UPI",
    val utrReference: String = "",
    val claimedAmount: Double = 0.0,
    val paymentStatus: String = "PENDING_VERIFICATION",
    val orderStatus: String = "AWAITING_BILLER",
    val fraudRiskScore: Int = 0,
    val fraudFlags: String = "",
    val aiAnalysisSummary: String = "",
    val chefMessage: String = "",
    val billerNote: String = "",
    val chefAlertAcknowledged: Boolean = false,
    val rated: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toEntity(): OrderEntity = OrderEntity(
        id = id,
        orderCode = orderCode,
        tableNumber = tableNumber,
        customerName = customerName,
        itemsSummary = itemsSummary,
        itemsEncoded = itemsEncoded,
        subtotal = subtotal,
        gstAmount = gstAmount,
        totalAmount = totalAmount,
        paymentMethod = paymentMethod,
        utrReference = utrReference,
        claimedAmount = claimedAmount,
        paymentStatus = paymentStatus,
        orderStatus = orderStatus,
        fraudRiskScore = fraudRiskScore,
        fraudFlags = fraudFlags,
        aiAnalysisSummary = aiAnalysisSummary,
        chefMessage = chefMessage,
        billerNote = billerNote,
        chefAlertAcknowledged = chefAlertAcknowledged,
        rated = rated,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        updatedAt = updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
    )
}

@Keep
@IgnoreExtraProperties
data class DishRatingDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val orderId: String = "",
    val menuItemId: String = "",
    val dishName: String = "",
    val tableNumber: Int = 1,
    val stars: Int = 5,
    val comment: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    fun toEntity(): DishRatingEntity = DishRatingEntity(
        id = id,
        orderId = orderId,
        menuItemId = menuItemId,
        dishName = dishName,
        tableNumber = tableNumber,
        stars = stars,
        comment = comment,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    )
}

@Keep
@IgnoreExtraProperties
data class CustomerNotificationDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val orderId: String = "",
    val orderCode: String = "",
    val tableNumber: Int = 1,
    val title: String = "",
    val message: String = "",
    val readFlag: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    fun toEntity(): CustomerNotificationEntity = CustomerNotificationEntity(
        id = id,
        orderId = orderId,
        orderCode = orderCode,
        tableNumber = tableNumber,
        title = title,
        message = message,
        readFlag = readFlag,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    )
}

@Keep
@IgnoreExtraProperties
data class MenuChangeLogDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val monthKey: String = "",
    val actionType: String = "ADDED",
    val itemName: String = "",
    val priceRupees: Double = 0.0,
    val ownerName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    fun toEntity(): MenuChangeLogEntity = MenuChangeLogEntity(
        id = id,
        monthKey = monthKey,
        actionType = actionType,
        itemName = itemName,
        priceRupees = priceRupees,
        ownerName = ownerName,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    )
}

@Keep
@IgnoreExtraProperties
data class OwnerSubscriptionAlertDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val message: String = "",
    val severity: String = "INFO",
    val readFlag: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    fun toEntity(): OwnerSubscriptionAlertEntity = OwnerSubscriptionAlertEntity(
        id = id,
        title = title,
        message = message,
        severity = severity,
        readFlag = readFlag,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    )
}

@Keep
@IgnoreExtraProperties
data class SubscriptionPaymentLogDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val planName: String = "",
    val durationDays: Int = 30,
    val amountRupees: Double = 0.0,
    val gstRupees: Double = 0.0,
    val totalRupees: Double = 0.0,
    val referenceId: String = "",
    val ownerName: String = "",
    val periodEndMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    fun toEntity(): SubscriptionPaymentLogEntity = SubscriptionPaymentLogEntity(
        id = id,
        planName = planName,
        durationDays = durationDays,
        amountRupees = amountRupees,
        gstRupees = gstRupees,
        totalRupees = totalRupees,
        referenceId = referenceId,
        ownerName = ownerName,
        periodEndMillis = periodEndMillis,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
    )
}

@Keep
@IgnoreExtraProperties
data class RestaurantInviteDoc(
    @DocumentId val code: String = "",
    val restaurantId: String = "",
    val restaurantName: String = "",
    val role: String = "CHEF",
    val createdBy: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class RestaurantMemberDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val restaurantId: String = "",
    val role: String = "CUSTOMER",
    val displayName: String = "",
    val email: String = "",
    val inviteCode: String = "",
    val active: Boolean = true,
    @ServerTimestamp val joinedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserWorkspaceProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val activeRestaurantId: String = "",
    val activeRole: String = "OWNER",
    val activeRestaurantName: String = "",
    val inviteCodeUsed: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

