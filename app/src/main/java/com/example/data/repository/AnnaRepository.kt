package com.example.data.repository

import com.example.data.ai.AiRepository
import com.example.data.local.AnnaDao
import com.example.data.local.AnnaDatabase
import com.example.data.local.CustomerNotificationEntity
import com.example.data.local.DishRatingEntity
import com.example.data.local.MenuChangeLogEntity
import com.example.data.local.MenuItemEntity
import com.example.data.local.OrderEntity
import com.example.data.local.OwnerSubscriptionAlertEntity
import com.example.data.local.RestaurantConfigEntity
import com.example.data.local.SubscriptionPaymentLogEntity
import com.example.data.model.CartEntry
import com.example.data.model.OrderStatus
import com.example.data.model.OrderedLineItem
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.SubscriptionPlan
import com.example.data.model.encodeLineItems
import com.example.data.util.SecurityValidators
import kotlinx.coroutines.flow.Flow
import kotlin.random.Random

sealed interface MonthlyMenuResult {
    data class Success(val message: String) : MonthlyMenuResult
    data class Locked(val nextWindowDateLabel: String, val lastAction: String) : MonthlyMenuResult
    data class Error(val message: String) : MonthlyMenuResult
}

class AnnaRepository(
    private val dao: AnnaDao,
    val aiRepository: AiRepository,
) {
    val configFlow: Flow<RestaurantConfigEntity?> = dao.observeConfig()
    val menuItemsFlow: Flow<List<MenuItemEntity>> = dao.observeMenuItems()
    val ordersFlow: Flow<List<OrderEntity>> = dao.observeOrders()
    val ratingsFlow: Flow<List<DishRatingEntity>> = dao.observeRatings()
    val notificationsFlow: Flow<List<CustomerNotificationEntity>> = dao.observeNotifications()
    val menuChangeLogsFlow: Flow<List<MenuChangeLogEntity>> = dao.observeMenuChangeLogs()
    val ownerSubscriptionAlertsFlow: Flow<List<OwnerSubscriptionAlertEntity>> =
        dao.observeOwnerSubscriptionAlerts()
    val subscriptionPaymentsFlow: Flow<List<SubscriptionPaymentLogEntity>> =
        dao.observeSubscriptionPaymentLogs()

    suspend fun ensureSeeded() {
        AnnaDatabase.seedIfEmpty(dao)
    }

    suspend fun placeCustomerOrder(
        tableNumber: Int,
        customerName: String,
        cart: List<CartEntry>,
        paymentMethod: PaymentMethod,
        utrReference: String,
        claimedAmount: Double,
        gstRatePercent: Double,
    ): OrderEntity {
        val now = System.currentTimeMillis()
        val subtotal = cart.sumOf { it.unitPrice * it.quantity }
        val gstAmount = subtotal * (gstRatePercent / 100.0)
        val totalAmount = subtotal + gstAmount
        val totalQty = cart.sumOf { it.quantity }
        val summary = cart.joinToString(", ") { "${it.quantity}x ${it.name}" }
        val encoded = encodeLineItems(
            cart.map { OrderedLineItem(it.menuItemId, it.name, it.quantity, it.unitPrice) }
        )

        val cleanedUtr = utrReference.trim()
        val duplicateCount = if (cleanedUtr.isNotEmpty()) dao.countOrdersWithUtr(cleanedUtr) else 0
        val recentCount = dao.countRecentOrdersForTable(tableNumber, now - 5 * 60_000L)

        val risk = aiRepository.analyzeOrderRisk(
            tableNumber = tableNumber,
            totalQuantity = totalQty,
            totalAmount = totalAmount,
            claimedAmount = claimedAmount,
            utrReference = cleanedUtr,
            duplicateUtrCount = duplicateCount,
            recentTableOrdersCount = recentCount,
        )

        val orderCode = "ANN-${Random.nextInt(1050, 9999)}"
        val entity = OrderEntity(
            orderCode = orderCode,
            tableNumber = tableNumber,
            customerName = customerName.ifBlank { "Guest T$tableNumber" },
            itemsSummary = summary,
            itemsEncoded = encoded,
            subtotal = subtotal,
            gstAmount = gstAmount,
            totalAmount = totalAmount,
            paymentMethod = paymentMethod.name,
            utrReference = cleanedUtr,
            claimedAmount = claimedAmount,
            paymentStatus = PaymentStatus.PENDING_VERIFICATION.name,
            orderStatus = OrderStatus.AWAITING_BILLER.name,
            fraudRiskScore = risk.riskScore,
            fraudFlags = risk.flags.joinToString("|"),
            aiAnalysisSummary = risk.aiSummary,
            createdAt = now,
            updatedAt = now,
        )
        val insertedId = dao.insertOrder(entity).toInt()
        return entity.copy(id = insertedId)
    }

    suspend fun billerConfirmOrder(order: OrderEntity, note: String) {
        val now = System.currentTimeMillis()
        dao.updateOrder(
            order.copy(
                paymentStatus = PaymentStatus.VERIFIED.name,
                orderStatus = OrderStatus.SENT_TO_CHEF.name,
                billerNote = note.ifBlank { "Payment confirmed by Biller" },
                chefAlertAcknowledged = false,
                updatedAt = now,
            )
        )
        dao.insertNotification(
            CustomerNotificationEntity(
                orderId = order.id,
                orderCode = order.orderCode,
                tableNumber = order.tableNumber,
                title = "Payment Verified (${order.orderCode})",
                message = "Your bill of ${SecurityValidators.formatRupees(order.totalAmount)} is verified and sent to the Chef!",
                readFlag = false,
                createdAt = now,
            )
        )
    }

    suspend fun billerRejectFakeOrPrank(order: OrderEntity, isPrank: Boolean, note: String) {
        val now = System.currentTimeMillis()
        val reason = note.ifBlank {
            if (isPrank) "Flagged as prank order by Biller" else "Fake or unreceived payment rejected"
        }
        dao.updateOrder(
            order.copy(
                paymentStatus = PaymentStatus.REJECTED_FAKE.name,
                orderStatus = if (isPrank) OrderStatus.FLAGGED_PRANK.name else OrderStatus.CANCELLED.name,
                billerNote = reason,
                updatedAt = now,
            )
        )
        dao.insertNotification(
            CustomerNotificationEntity(
                orderId = order.id,
                orderCode = order.orderCode,
                tableNumber = order.tableNumber,
                title = "Action Needed on ${order.orderCode}",
                message = "$reason. Please visit the billing counter for assistance.",
                readFlag = false,
                createdAt = now,
            )
        )
    }

    suspend fun chefStartCooking(order: OrderEntity) {
        dao.updateOrder(
            order.copy(
                orderStatus = OrderStatus.COOKING.name,
                chefAlertAcknowledged = true,
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun chefAcknowledgeAlert(orderId: Int) {
        dao.acknowledgeChefAlert(orderId, System.currentTimeMillis())
    }

    suspend fun chefMarkReadyAndNotify(order: OrderEntity, message: String): CustomerNotificationEntity {
        val now = System.currentTimeMillis()
        val finalMsg = message.trim().ifBlank {
            "Your order is ready! Please collect at the pass or it will arrive at Table ${order.tableNumber}."
        }
        dao.updateOrder(
            order.copy(
                orderStatus = OrderStatus.READY.name,
                chefMessage = finalMsg,
                chefAlertAcknowledged = true,
                updatedAt = now,
            )
        )
        val notification = CustomerNotificationEntity(
            orderId = order.id,
            orderCode = order.orderCode,
            tableNumber = order.tableNumber,
            title = "Your order ${order.orderCode} is Ready!",
            message = finalMsg,
            readFlag = false,
            createdAt = now,
        )
        dao.insertNotification(notification)
        return notification
    }

    suspend fun markOrderServed(order: OrderEntity) {
        dao.updateOrder(
            order.copy(
                orderStatus = OrderStatus.SERVED.name,
                updatedAt = System.currentTimeMillis(),
            )
        )
    }

    suspend fun markNotificationsRead() {
        dao.markAllNotificationsRead()
    }

    suspend fun submitDishRating(
        orderId: Int,
        menuItemId: Int,
        dishName: String,
        tableNumber: Int,
        stars: Int,
        comment: String,
    ) {
        val clampedStars = stars.coerceIn(1, 5)
        dao.insertRating(
            DishRatingEntity(
                orderId = orderId,
                menuItemId = menuItemId,
                dishName = dishName,
                tableNumber = tableNumber,
                stars = clampedStars,
                comment = comment.trim(),
                createdAt = System.currentTimeMillis(),
            )
        )
        dao.addRatingToMenuItem(menuItemId, clampedStars.toDouble())
        if (orderId > 0) {
            dao.markOrderRated(orderId, System.currentTimeMillis())
        }
    }

    suspend fun saveOwnerSetup(config: RestaurantConfigEntity) {
        dao.saveConfig(config.copy(id = 1, setupCompleted = true))
    }

    /**
     * Enforces the strict business rule requested by the user:
     * Owner can add or remove a menu item ONCE per calendar month (YYYY-MM).
     */
    suspend fun addMenuItemMonthlyOnce(
        name: String,
        description: String,
        category: String,
        priceRupees: Double,
        veg: Boolean,
        imageKey: String,
        spiceLevel: Int,
        prepMinutes: Int,
    ): MonthlyMenuResult {
        val config = dao.getConfigOnce() ?: return MonthlyMenuResult.Error("Complete restaurant setup first.")
        val lock = SecurityValidators.computeMonthlyMenuLockState(
            config.lastMenuChangeMonth,
            config.lastMenuChangeAction,
        )
        if (!lock.canModifyThisMonth) {
            return MonthlyMenuResult.Locked(lock.nextWindowDateLabel, lock.lastActionSummary)
        }
        val trimmedName = name.trim()
        if (trimmedName.isBlank() || priceRupees <= 0.0) {
            return MonthlyMenuResult.Error("Enter a valid dish name and positive price.")
        }
        val now = System.currentTimeMillis()
        dao.insertMenuItem(
            MenuItemEntity(
                name = trimmedName,
                description = description.trim().ifBlank { "Chef's freshly added monthly specialty." },
                category = category,
                priceRupees = priceRupees,
                veg = veg,
                imageKey = imageKey,
                spiceLevel = spiceLevel.coerceIn(1, 3),
                prepMinutes = prepMinutes.coerceIn(5, 60),
                ratingSum = 0.0,
                ratingCount = 0,
                createdAt = now,
            )
        )
        val action = "Added \"$trimmedName\" (${SecurityValidators.formatRupees(priceRupees)})"
        dao.saveConfig(
            config.copy(
                lastMenuChangeMonth = lock.currentMonthKey,
                lastMenuChangeAction = action,
                lastMenuChangeTimestamp = now,
            )
        )
        dao.insertMenuChangeLog(
            MenuChangeLogEntity(
                monthKey = lock.currentMonthKey,
                actionType = "ADDED",
                itemName = trimmedName,
                priceRupees = priceRupees,
                ownerName = config.ownerName,
                createdAt = now,
            )
        )
        return MonthlyMenuResult.Success("$action. Monthly edit slot used until ${lock.nextWindowDateLabel}.")
    }

    suspend fun removeMenuItemMonthlyOnce(item: MenuItemEntity): MonthlyMenuResult {
        val config = dao.getConfigOnce() ?: return MonthlyMenuResult.Error("Complete restaurant setup first.")
        val lock = SecurityValidators.computeMonthlyMenuLockState(
            config.lastMenuChangeMonth,
            config.lastMenuChangeAction,
        )
        if (!lock.canModifyThisMonth) {
            return MonthlyMenuResult.Locked(lock.nextWindowDateLabel, lock.lastActionSummary)
        }
        val now = System.currentTimeMillis()
        dao.deleteMenuItemById(item.id)
        val action = "Removed \"${item.name}\" (${SecurityValidators.formatRupees(item.priceRupees)})"
        dao.saveConfig(
            config.copy(
                lastMenuChangeMonth = lock.currentMonthKey,
                lastMenuChangeAction = action,
                lastMenuChangeTimestamp = now,
            )
        )
        dao.insertMenuChangeLog(
            MenuChangeLogEntity(
                monthKey = lock.currentMonthKey,
                actionType = "REMOVED",
                itemName = item.name,
                priceRupees = item.priceRupees,
                ownerName = config.ownerName,
                createdAt = now,
            )
        )
        return MonthlyMenuResult.Success("$action. Monthly edit slot used until ${lock.nextWindowDateLabel}.")
    }

    suspend fun toggleMenuItemAvailability(itemId: Int, available: Boolean) {
        dao.setMenuItemAvailability(itemId, available)
    }

    suspend fun draftChefReadyMessage(order: OrderEntity): String {
        return aiRepository.draftReadyMessage(order.tableNumber, order.itemsSummary, "Head Chef")
    }

    suspend fun ownerSubscribeOrRenew(
        plan: SubscriptionPlan,
        paymentReference: String,
        autoRenew: Boolean,
    ): OwnerSubscriptionAlertEntity {
        val now = System.currentTimeMillis()
        val dayMs = 24L * 60L * 60L * 1000L
        val config = dao.getConfigOnce()
        val baseStart = if (config != null && config.subscriptionExpiryMillis > now) {
            config.subscriptionExpiryMillis
        } else {
            now
        }
        val newExpiry = baseStart + plan.durationDays.toLong() * dayMs
        val ref = paymentReference.trim().ifBlank { "SUB-${Random.nextLong(100000000000L, 999999999999L)}" }
        val gst = plan.priceRupees * 0.18
        val total = plan.priceRupees + gst

        if (config != null) {
            dao.saveConfig(
                config.copy(
                    subscriptionPlan = plan.name,
                    subscriptionStartMillis = now,
                    subscriptionExpiryMillis = newExpiry,
                    subscriptionAutoRenew = autoRenew,
                    lastSubscriptionRef = ref,
                )
            )
            dao.insertSubscriptionPaymentLog(
                SubscriptionPaymentLogEntity(
                    planName = plan.title,
                    durationDays = plan.durationDays,
                    amountRupees = plan.priceRupees,
                    gstRupees = gst,
                    totalRupees = total,
                    referenceId = ref,
                    ownerName = config.ownerName,
                    periodEndMillis = newExpiry,
                    createdAt = now,
                )
            )
        }

        dao.markAllOwnerSubscriptionAlertsRead()
        val alert = OwnerSubscriptionAlertEntity(
            title = "${plan.title} Activated",
            message = "Owner-only confirmation: ${plan.title} (${plan.billingLabel}, total ${SecurityValidators.formatRupees(total)} incl. 18% GST) active for ${plan.durationDays} days. Ref: $ref.",
            severity = "INFO",
            readFlag = false,
            createdAt = now,
        )
        dao.insertOwnerSubscriptionAlert(alert)
        return alert
    }

    suspend fun ownerToggleAutoRenew(enabled: Boolean) {
        val config = dao.getConfigOnce() ?: return
        dao.saveConfig(config.copy(subscriptionAutoRenew = enabled))
    }

    suspend fun ownerSimulateExpiryAlert(daysLeft: Int): OwnerSubscriptionAlertEntity {
        val now = System.currentTimeMillis()
        val dayMs = 24L * 60L * 60L * 1000L
        val config = dao.getConfigOnce()
        val newExpiry = if (daysLeft <= 0) now - 60_000L else now + daysLeft.toLong() * dayMs
        val plan = SubscriptionPlan.fromStored(config?.subscriptionPlan)

        if (config != null) {
            dao.saveConfig(config.copy(subscriptionExpiryMillis = newExpiry))
        }
        val alert = if (daysLeft <= 0) {
            OwnerSubscriptionAlertEntity(
                title = "Subscription Expired — Renewal Required",
                message = "Owner-only alert: Your ${plan.title} has expired. Renew with the Monthly Plan (₹999) or 3-Month Package (₹2,499) to prevent service interruption.",
                severity = "EXPIRED",
                readFlag = false,
                createdAt = now,
            )
        } else {
            OwnerSubscriptionAlertEntity(
                title = "Subscription Expiring in $daysLeft Days",
                message = "Owner-only reminder: Your ${plan.title} ends in $daysLeft days. Only the restaurant owner receives this alert.",
                severity = "WARNING",
                readFlag = false,
                createdAt = now,
            )
        }
        dao.insertOwnerSubscriptionAlert(alert)
        return alert
    }

    suspend fun ownerMarkSubscriptionAlertsRead() {
        dao.markAllOwnerSubscriptionAlertsRead()
    }
}
