package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.OrderStatus
import com.example.data.model.OrderedLineItem
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.encodeLineItems

@Database(
    entities = [
        RestaurantConfigEntity::class,
        MenuItemEntity::class,
        OrderEntity::class,
        DishRatingEntity::class,
        CustomerNotificationEntity::class,
        MenuChangeLogEntity::class,
        OwnerSubscriptionAlertEntity::class,
        SubscriptionPaymentLogEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class AnnaDatabase : RoomDatabase() {
    abstract fun annaDao(): AnnaDao

    companion object {
        @Volatile
        private var INSTANCE: AnnaDatabase? = null

        fun getInstance(context: Context): AnnaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AnnaDatabase::class.java,
                    "anna_ai_restaurant.db",
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        suspend fun seedIfEmpty(dao: AnnaDao) {
            val now = System.currentTimeMillis()
            if (dao.getConfigOnce() == null) {
                dao.saveConfig(
                    RestaurantConfigEntity(
                        id = 1,
                        ownerName = "Raghavendra Rao",
                        ownerMobile = "9845012345",
                        otpVerified = true,
                        restaurantName = "Dakshin Spice House",
                        restaurantAddress = "42 MG Road, Indiranagar, Bengaluru 560038",
                        totalTables = 12,
                        upiId = "dakshin.spice@okaxis",
                        bankAccountHolder = "Dakshin Spice Hospitality LLP",
                        bankName = "Axis Bank",
                        bankAccountLast4 = "4829",
                        bankIfsc = "UTIB0000142",
                        fssaiNumber = "11223344556677",
                        fssaiVerified = true,
                        gstNumber = "29AAACD1234F1Z5",
                        gstRatePercent = 5.0,
                        lastMenuChangeMonth = "",
                        lastMenuChangeAction = "No menu changes yet this month",
                        lastMenuChangeTimestamp = 0L,
                        setupCompleted = true,
                        subscriptionPlan = "MONTHLY",
                        subscriptionStartMillis = now - 26L * 24L * 60L * 60L * 1000L,
                        subscriptionExpiryMillis = now + 4L * 24L * 60L * 60L * 1000L,
                        subscriptionAutoRenew = true,
                        lastSubscriptionRef = "SUB-634190881245",
                    )
                )
            }

            if (dao.countOwnerSubscriptionAlerts() == 0) {
                dao.insertOwnerSubscriptionAlert(
                    OwnerSubscriptionAlertEntity(
                        title = "Monthly Subscription Expiring in 4 Days",
                        message = "Owner-only notice: Your ThaliDesk Monthly Plan (₹999/mo) expires in 4 days. Renew monthly or upgrade to the 3-Month Package (₹2,499) to keep ordering active.",
                        severity = "WARNING",
                        readFlag = false,
                        createdAt = now - 900_000L,
                    )
                )
                dao.insertSubscriptionPaymentLog(
                    SubscriptionPaymentLogEntity(
                        planName = "Monthly Plan",
                        durationDays = 30,
                        amountRupees = 999.0,
                        gstRupees = 179.82,
                        totalRupees = 1178.82,
                        referenceId = "SUB-634190881245",
                        ownerName = "Raghavendra Rao",
                        periodEndMillis = now + 4L * 24L * 60L * 60L * 1000L,
                        createdAt = now - 26L * 24L * 60L * 60L * 1000L,
                    )
                )
            }

            if (dao.countMenuItems() == 0) {
                val seededItems = listOf(
                    MenuItemEntity(
                        name = "Ghee Roast Masala Dosa",
                        description = "Crisp fermented crepe roasted in cultured ghee, stuffed with tempered potato masala, served with sambar & twin chutneys.",
                        category = "Tiffin",
                        priceRupees = 180.0,
                        veg = true,
                        imageKey = "dosa",
                        spiceLevel = 2,
                        prepMinutes = 12,
                        ratingSum = 49.0,
                        ratingCount = 10,
                    ),
                    MenuItemEntity(
                        name = "Hyderabadi Dum Biryani",
                        description = "Slow-cooked copper handi basmati rice layered with saffron, mint, caramelized onions, and spiced roasted vegetables or chicken.",
                        category = "Mains",
                        priceRupees = 340.0,
                        veg = false,
                        imageKey = "biryani",
                        spiceLevel = 3,
                        prepMinutes = 22,
                        ratingSum = 42.0,
                        ratingCount = 9,
                    ),
                    MenuItemEntity(
                        name = "Madras Filter Coffee",
                        description = "Single-estate Chikmagalur decoction frothed high in a gleaming brass davara tumbler.",
                        category = "Beverages",
                        priceRupees = 75.0,
                        veg = true,
                        imageKey = "coffee",
                        spiceLevel = 1,
                        prepMinutes = 5,
                        ratingSum = 38.0,
                        ratingCount = 8,
                    ),
                    MenuItemEntity(
                        name = "Royal South Indian Thali",
                        description = "Curated brass platter with mini masala dosa, idli, sambar, seasonal poriyal, rasam, curd, papad, and payasam.",
                        category = "Mains",
                        priceRupees = 420.0,
                        veg = true,
                        imageKey = "thali",
                        spiceLevel = 2,
                        prepMinutes = 18,
                        ratingSum = 37.6,
                        ratingCount = 8,
                    ),
                    MenuItemEntity(
                        name = "Mysore Bonda & Chutney",
                        description = "Golden crisp lentil fritters spiced with curry leaves and crushed black pepper.",
                        category = "Tiffin",
                        priceRupees = 130.0,
                        veg = true,
                        imageKey = "dosa",
                        spiceLevel = 2,
                        prepMinutes = 10,
                        ratingSum = 22.0,
                        ratingCount = 5,
                    ),
                    MenuItemEntity(
                        name = "Elaneer Payasam",
                        description = "Chilled tender coconut milk pudding finished with toasted cashews and green cardamom.",
                        category = "Desserts",
                        priceRupees = 160.0,
                        veg = true,
                        imageKey = "coffee",
                        spiceLevel = 1,
                        prepMinutes = 6,
                        ratingSum = 28.2,
                        ratingCount = 6,
                    ),
                )
                dao.insertMenuItems(seededItems)

                val sampleOrders = listOf(
                    OrderEntity(
                        orderCode = "ANN-1041",
                        tableNumber = 4,
                        customerName = "Ananya K.",
                        itemsSummary = "2x Ghee Roast Masala Dosa, 2x Madras Filter Coffee",
                        itemsEncoded = encodeLineItems(
                            listOf(
                                OrderedLineItem(1, "Ghee Roast Masala Dosa", 2, 180.0),
                                OrderedLineItem(3, "Madras Filter Coffee", 2, 75.0),
                            )
                        ),
                        subtotal = 510.0,
                        gstAmount = 25.5,
                        totalAmount = 535.5,
                        paymentMethod = PaymentMethod.GPAY_UPI.name,
                        utrReference = "634589120477",
                        claimedAmount = 535.5,
                        paymentStatus = PaymentStatus.PENDING_VERIFICATION.name,
                        orderStatus = OrderStatus.AWAITING_BILLER.name,
                        fraudRiskScore = 10,
                        fraudFlags = "",
                        aiAnalysisSummary = "Sample local check: Valid 12-digit UTR format, exact payable amount match, normal table cadence.",
                        createdAt = now - 180_000L,
                        updatedAt = now - 180_000L,
                    ),
                    OrderEntity(
                        orderCode = "ANN-1042",
                        tableNumber = 7,
                        customerName = "Guest T7",
                        itemsSummary = "8x Hyderabadi Dum Biryani",
                        itemsEncoded = encodeLineItems(
                            listOf(OrderedLineItem(2, "Hyderabadi Dum Biryani", 8, 340.0))
                        ),
                        subtotal = 2720.0,
                        gstAmount = 136.0,
                        totalAmount = 2856.0,
                        paymentMethod = PaymentMethod.UPI.name,
                        utrReference = "FAKE9900",
                        claimedAmount = 285.6,
                        paymentStatus = PaymentStatus.PENDING_VERIFICATION.name,
                        orderStatus = OrderStatus.AWAITING_BILLER.name,
                        fraudRiskScore = 88,
                        fraudFlags = "Malformed UTR reference|Claimed payment ₹285.60 < Bill ₹2856.00|Unusually large single-item quantity (8)",
                        aiAnalysisSummary = "Sample local check: High prank/fake payment risk. Do not send to chef until bank credit is confirmed.",
                        createdAt = now - 120_000L,
                        updatedAt = now - 120_000L,
                    ),
                    OrderEntity(
                        orderCode = "ANN-1040",
                        tableNumber = 2,
                        customerName = "Karthik M.",
                        itemsSummary = "1x Royal South Indian Thali, 1x Madras Filter Coffee",
                        itemsEncoded = encodeLineItems(
                            listOf(
                                OrderedLineItem(4, "Royal South Indian Thali", 1, 420.0),
                                OrderedLineItem(3, "Madras Filter Coffee", 1, 75.0),
                            )
                        ),
                        subtotal = 495.0,
                        gstAmount = 24.75,
                        totalAmount = 519.75,
                        paymentMethod = PaymentMethod.PHONEPE_UPI.name,
                        utrReference = "634589004218",
                        claimedAmount = 519.75,
                        paymentStatus = PaymentStatus.VERIFIED.name,
                        orderStatus = OrderStatus.SENT_TO_CHEF.name,
                        fraudRiskScore = 8,
                        fraudFlags = "",
                        aiAnalysisSummary = "Sample local check: Verified UTR & amount matched by biller.",
                        billerNote = "UTR matched on Axis merchant feed.",
                        chefAlertAcknowledged = false,
                        createdAt = now - 420_000L,
                        updatedAt = now - 300_000L,
                    ),
                    OrderEntity(
                        orderCode = "ANN-1039",
                        tableNumber = 1,
                        customerName = "Priya N.",
                        itemsSummary = "1x Hyderabadi Dum Biryani, 1x Elaneer Payasam",
                        itemsEncoded = encodeLineItems(
                            listOf(
                                OrderedLineItem(2, "Hyderabadi Dum Biryani", 1, 340.0),
                                OrderedLineItem(6, "Elaneer Payasam", 1, 160.0),
                            )
                        ),
                        subtotal = 500.0,
                        gstAmount = 25.0,
                        totalAmount = 525.0,
                        paymentMethod = PaymentMethod.APPLE_PAY_PASS.name,
                        utrReference = "634588773190",
                        claimedAmount = 525.0,
                        paymentStatus = PaymentStatus.VERIFIED.name,
                        orderStatus = OrderStatus.READY.name,
                        fraudRiskScore = 5,
                        fraudFlags = "",
                        aiAnalysisSummary = "Sample local check: Payment verified cleanly.",
                        chefMessage = "Hot copper handi biryani & chilled payasam are ready for Table 1! Enjoy your meal.",
                        billerNote = "Cleared cleanly",
                        chefAlertAcknowledged = true,
                        createdAt = now - 900_000L,
                        updatedAt = now - 60_000L,
                    ),
                )
                dao.insertOrders(sampleOrders)

                dao.insertNotification(
                    CustomerNotificationEntity(
                        orderId = 4,
                        orderCode = "ANN-1039",
                        tableNumber = 1,
                        title = "Order ANN-1039 is Ready!",
                        message = "Hot copper handi biryani & chilled payasam are ready for Table 1! Enjoy your meal.",
                        readFlag = false,
                        createdAt = now - 60_000L,
                    )
                )
            }
        }
    }
}
