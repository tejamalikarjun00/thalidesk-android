package com.example

import com.example.data.firebase.MenuItemDoc
import com.example.data.firebase.OrderDoc
import com.example.data.firebase.RestaurantConfigDoc
import com.example.data.local.CustomerNotificationEntity
import com.example.data.local.MenuItemEntity
import com.example.data.local.OrderEntity
import com.example.data.local.OwnerSubscriptionAlertEntity
import com.example.data.local.RestaurantConfigEntity
import com.example.data.model.OrderStatus
import com.example.data.model.OrderedLineItem
import com.example.data.model.PaymentStatus
import com.example.data.model.SubscriptionPlan
import com.example.data.model.SubscriptionStatus
import com.example.data.model.computeSubscriptionState
import com.example.data.model.decodeLineItems
import com.example.data.model.encodeLineItems
import com.example.data.util.SecurityValidators
import com.example.ui.AnnaDashboardSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThaliDeskUserFlowTest {

    @Test
    fun ownerValidation_acceptsValidIndianCredentialsAndRejectsInvalid() {
        assertTrue(SecurityValidators.isValidMobile("9845012345"))
        assertFalse(SecurityValidators.isValidMobile("12345"))
        assertFalse(SecurityValidators.isValidMobile("5845012345"))

        assertTrue(SecurityValidators.isValidUpi("dakshin.spice@okaxis"))
        assertFalse(SecurityValidators.isValidUpi("not-a-upi"))

        assertTrue(SecurityValidators.isValidFssai("11223344556677"))
        assertFalse(SecurityValidators.isValidFssai("11223344"))

        assertTrue(SecurityValidators.isValidGst("29AAACD1234F1Z5"))
        assertFalse(SecurityValidators.isValidGst("29INVALID"))

        assertTrue(SecurityValidators.isValidIfsc("UTIB0000142"))
        assertFalse(SecurityValidators.isValidIfsc("UTIB1000142"))

        assertTrue(SecurityValidators.isValidUtr("634589120477"))
        assertFalse(SecurityValidators.isValidUtr("FAKE9900"))
    }

    @Test
    fun monthlyMenuLock_allowsOnceAndLocksCurrentMonth() {
        val currentMonth = SecurityValidators.currentMonthKey()
        val openState = SecurityValidators.computeMonthlyMenuLockState("", "")
        assertTrue(openState.canModifyThisMonth)

        val lockedState = SecurityValidators.computeMonthlyMenuLockState(
            lastMenuChangeMonth = currentMonth,
            lastMenuChangeAction = "Added \"Pesarattu\"",
        )
        assertFalse(lockedState.canModifyThisMonth)
        assertTrue(lockedState.lastActionSummary.contains("Pesarattu"))

        val oldMonthState = SecurityValidators.computeMonthlyMenuLockState("2020-01", "Added Old")
        assertTrue(oldMonthState.canModifyThisMonth)
    }

    @Test
    fun lineItemsEncodeDecode_roundTripsFirestoreStringIdsAndSanitizesDelimiters() {
        val items = listOf(
            OrderedLineItem("item_dosa", "Ghee: Roast | Dosa", 2, 180.0),
            OrderedLineItem("item:coffee|1", "Filter Coffee", 1, 75.0),
        )
        val encoded = encodeLineItems(items)
        val decoded = decodeLineItems(encoded)

        assertEquals(2, decoded.size)
        assertEquals("item_dosa", decoded[0].menuItemId)
        assertEquals(2, decoded[0].quantity)
        assertEquals(180.0, decoded[0].unitPrice, 0.001)
        assertEquals("itemcoffee1", decoded[1].menuItemId)
        assertEquals("Filter Coffee", decoded[1].name)
    }

    @Test
    fun subscriptionState_computesActiveExpiringAndExpired() {
        val now = 1_700_000_000_000L
        val day = 24L * 60L * 60L * 1000L

        val active = computeSubscriptionState("THREE_MONTHS", now + 20L * day, now)
        assertEquals(SubscriptionStatus.ACTIVE, active.status)
        assertEquals(20, active.daysRemaining)

        val expiring = computeSubscriptionState("MONTHLY", now + 4L * day, now)
        assertEquals(SubscriptionStatus.EXPIRING_SOON, expiring.status)
        assertEquals(4, expiring.daysRemaining)

        val expired = computeSubscriptionState("MONTHLY", now - 60_000L, now)
        assertEquals(SubscriptionStatus.EXPIRED, expired.status)
        assertEquals(0, expired.daysRemaining)
    }

    @Test
    fun dashboardSnapshot_tracksCustomerChefBillerAndOwnerStateSeparately() {
        val now = System.currentTimeMillis()
        val dosa = MenuItemEntity(
            id = "item_dosa",
            name = "Ghee Roast Dosa",
            description = "Crisp",
            category = "Tiffin",
            priceRupees = 180.0,
            veg = true,
            imageKey = "dosa",
            spiceLevel = 2,
            prepMinutes = 12,
            ratingSum = 49.0,
            ratingCount = 10,
        )
        val unrated = dosa.copy(id = "item_new", name = "New Dish", ratingSum = 0.0, ratingCount = 0)
        assertEquals(0.0, unrated.averageRating, 0.001)

        val pendingSafe = OrderEntity(
            id = "ord_1",
            orderCode = "ANN-1001",
            tableNumber = 1,
            customerName = "A",
            itemsSummary = "1x Dosa",
            itemsEncoded = "",
            subtotal = 180.0,
            gstAmount = 9.0,
            totalAmount = 189.0,
            paymentMethod = "GPAY_UPI",
            utrReference = "634589120477",
            claimedAmount = 189.0,
            paymentStatus = PaymentStatus.PENDING_VERIFICATION.name,
            orderStatus = OrderStatus.AWAITING_BILLER.name,
            fraudRiskScore = 10,
            fraudFlags = "",
            aiAnalysisSummary = "Low risk",
            createdAt = now,
            updatedAt = now,
        )
        val pendingRisk = pendingSafe.copy(
            id = "ord_2",
            orderCode = "ANN-1002",
            fraudRiskScore = 88,
            utrReference = "FAKE9900",
        )
        val sentToChef = pendingSafe.copy(
            id = "ord_3",
            orderCode = "ANN-1003",
            paymentStatus = PaymentStatus.VERIFIED.name,
            orderStatus = OrderStatus.SENT_TO_CHEF.name,
            chefAlertAcknowledged = false,
            totalAmount = 500.0,
        )
        val ready = sentToChef.copy(
            id = "ord_4",
            orderCode = "ANN-1004",
            orderStatus = OrderStatus.READY.name,
            chefAlertAcknowledged = true,
            totalAmount = 300.0,
        )
        val yesterdayVerified = sentToChef.copy(
            id = "ord_0",
            orderCode = "ANN-0999",
            orderStatus = OrderStatus.SERVED.name,
            chefAlertAcknowledged = true,
            createdAt = now - 2L * 24L * 60L * 60L * 1000L,
            updatedAt = now - 2L * 24L * 60L * 60L * 1000L,
            totalAmount = 999.0,
        )

        val snapshot = AnnaDashboardSnapshot(
            config = RestaurantConfigEntity(
                id = "main",
                ownerName = "Owner",
                ownerMobile = "9845012345",
                otpVerified = true,
                restaurantName = "Dakshin Spice House",
                restaurantAddress = "MG Road",
                totalTables = 12,
                upiId = "dakshin@okaxis",
                bankAccountHolder = "Dakshin",
                bankName = "Axis",
                bankAccountLast4 = "4829",
                bankIfsc = "UTIB0000142",
                fssaiNumber = "11223344556677",
                fssaiVerified = true,
                gstNumber = "29AAACD1234F1Z5",
                gstRatePercent = 5.0,
                lastMenuChangeMonth = "",
                lastMenuChangeAction = "",
                lastMenuChangeTimestamp = 0L,
                setupCompleted = true,
            ),
            menuItems = listOf(dosa, unrated),
            orders = listOf(pendingSafe, pendingRisk, sentToChef, ready, yesterdayVerified),
            notifications = listOf(
                CustomerNotificationEntity("n1", "ord_4", "ANN-1004", 1, "Ready", "Collect", readFlag = false),
                CustomerNotificationEntity("n2", "ord_3", "ANN-1003", 1, "Verified", "Sent", readFlag = true),
            ),
            ownerSubscriptionAlerts = listOf(
                OwnerSubscriptionAlertEntity("a1", "Expiring", "4 days left", "WARNING", readFlag = false),
            ),
        )

        assertEquals("item_dosa", snapshot.spotlightDish?.id)
        assertEquals(2, snapshot.pendingBillerOrders.size)
        assertEquals(1, snapshot.highRiskOrdersCount)
        assertEquals(1, snapshot.chefQueueOrders.size)
        assertEquals(1, snapshot.unacknowledgedChefAlerts)
        assertEquals(1, snapshot.readyOrders.size)
        assertEquals(1, snapshot.unreadCustomerNotifications)
        assertEquals(1, snapshot.unreadOwnerSubscriptionAlerts)
        assertEquals(800.0, snapshot.verifiedRevenueToday, 0.001)
    }

    @Test
    fun firestoreDtoMappers_preserveAllFieldsAndHandleBlankDocIds() {
        val cfgEntity = RestaurantConfigDoc(id = "", ownerName = "Rao", restaurantName = "Spice").toEntity()
        assertEquals("main", cfgEntity.id)
        assertEquals("Rao", cfgEntity.ownerName)

        val itemEntity = MenuItemDoc(id = "item_1", name = "Idli", priceRupees = 60.0, veg = true).toEntity()
        assertEquals("item_1", itemEntity.id)
        assertEquals(60.0, itemEntity.priceRupees, 0.001)

        val orderEntity = OrderDoc(id = "ord_1", orderCode = "ANN-9", tableNumber = 5, fraudRiskScore = 42).toEntity()
        assertEquals("ord_1", orderEntity.id)
        assertEquals("ANN-9", orderEntity.orderCode)
        assertEquals(42, orderEntity.fraudRiskScore)
    }

    @Test
    fun subscriptionProductIds_mapToValidPlansAndRejectUnknown() {
        assertEquals(SubscriptionPlan.MONTHLY, SubscriptionPlan.fromProductId("thalidesk_monthly"))
        assertEquals(SubscriptionPlan.THREE_MONTHS, SubscriptionPlan.fromProductId("thalidesk_quarterly"))
        assertNull(SubscriptionPlan.fromProductId("unknown_sku"))
        assertNull(SubscriptionPlan.fromProductId(""))
    }
}
