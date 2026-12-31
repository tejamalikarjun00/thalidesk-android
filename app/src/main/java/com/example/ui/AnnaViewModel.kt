package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.billing.ActivePlaySubscription
import com.example.data.firebase.RestaurantInviteDoc
import com.example.data.firebase.RestaurantMemberDoc
import com.example.data.local.CustomerNotificationEntity
import com.example.data.local.DishRatingEntity
import com.example.data.local.MenuChangeLogEntity
import com.example.data.local.MenuItemEntity
import com.example.data.local.OrderEntity
import com.example.data.local.OwnerSubscriptionAlertEntity
import com.example.data.local.RestaurantConfigEntity
import com.example.data.local.SubscriptionPaymentLogEntity
import com.example.data.model.CartEntry
import com.example.data.model.MenuCategory
import com.example.data.model.MonthlyMenuLockState
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.SubscriptionPlan
import com.example.data.model.SubscriptionStateSummary
import com.example.data.model.UserRole
import com.example.data.model.computeSubscriptionState
import com.example.data.repository.FirestoreAnnaRepository
import com.example.data.repository.MonthlyMenuResult
import com.example.data.repository.RestaurantTeamRepository
import com.example.data.util.NotificationHelper
import com.example.data.util.SecurityValidators
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.random.Random

data class BannerMessage(
    val id: Long = System.nanoTime(),
    val title: String,
    val body: String,
    val isAlert: Boolean = false,
    val ownerOnly: Boolean = false,
)

data class AnnaUiState(
    val currentRole: UserRole? = null, // null = Welcome / Role Switcher Hub
    val activeTableNumber: Int? = null, // null until customer scans QR
    val selectedCategory: MenuCategory = MenuCategory.ALL,
    val cart: Map<String, Int> = emptyMap(),
    val ownerOtpVerified: Boolean = false,
    val ownerAuthenticated: Boolean = false,
    val ownerVerifiedPhoneE164: String? = null,
    val banner: BannerMessage? = null,
    val statusToast: String? = null,
    val isAiPlaceholderMode: Boolean = false,
    val aiNoticeText: String = "",
    val isSubmittingOrder: Boolean = false,
    val requestNotificationPermissionTrigger: Int = 0,
    val lastReadyOrderCode: String? = null,
    val scannerMode: ScannerMode? = null,
    val ratingTargetOrder: OrderEntity? = null,
)

enum class ScannerMode {
    ORDER_TABLE,
    RATE_FOOD,
}

data class AnnaDashboardSnapshot(
    val config: RestaurantConfigEntity? = null,
    val menuItems: List<MenuItemEntity> = emptyList(),
    val orders: List<OrderEntity> = emptyList(),
    val ratings: List<DishRatingEntity> = emptyList(),
    val notifications: List<CustomerNotificationEntity> = emptyList(),
    val menuLogs: List<MenuChangeLogEntity> = emptyList(),
    val ownerSubscriptionAlerts: List<OwnerSubscriptionAlertEntity> = emptyList(),
    val subscriptionPayments: List<SubscriptionPaymentLogEntity> = emptyList(),
) {
    val subscriptionState: SubscriptionStateSummary
        get() = computeSubscriptionState(
            planRaw = config?.subscriptionPlan,
            expiryMillis = config?.subscriptionExpiryMillis ?: (System.currentTimeMillis() + 4L * 24L * 60L * 60L * 1000L),
        )

    val unreadOwnerSubscriptionAlerts: Int
        get() = ownerSubscriptionAlerts.count { !it.readFlag }
    val spotlightDish: MenuItemEntity?
        get() = menuItems.filter { it.ratingCount > 0 }.maxByOrNull { it.averageRating * 10 + it.ratingCount * 0.05 }
            ?: menuItems.firstOrNull()

    val pendingBillerOrders: List<OrderEntity>
        get() = orders.filter {
            it.paymentStatus == PaymentStatus.PENDING_VERIFICATION.name &&
                it.orderStatus == OrderStatus.AWAITING_BILLER.name
        }

    val highRiskOrdersCount: Int
        get() = orders.count { it.fraudRiskScore >= 50 }

    val chefQueueOrders: List<OrderEntity>
        get() = orders.filter {
            it.orderStatus == OrderStatus.SENT_TO_CHEF.name ||
                it.orderStatus == OrderStatus.COOKING.name
        }

    val unacknowledgedChefAlerts: Int
        get() = orders.count {
            it.orderStatus == OrderStatus.SENT_TO_CHEF.name && !it.chefAlertAcknowledged
        }

    val readyOrders: List<OrderEntity>
        get() = orders.filter { it.orderStatus == OrderStatus.READY.name }

    val unreadCustomerNotifications: Int
        get() = notifications.count { !it.readFlag }

    val verifiedRevenueToday: Double
        get() {
            val startOfDay = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            return orders
                .filter { it.paymentStatus == PaymentStatus.VERIFIED.name && it.createdAt >= startOfDay }
                .sumOf { it.totalAmount }
        }

    val monthlyLockState: MonthlyMenuLockState
        get() = SecurityValidators.computeMonthlyMenuLockState(
            lastMenuChangeMonth = config?.lastMenuChangeMonth.orEmpty(),
            lastMenuChangeAction = config?.lastMenuChangeAction.orEmpty(),
        )
}

class AnnaViewModel(
    private val appContext: Context,
    private val repository: FirestoreAnnaRepository,
    private val teamRepository: RestaurantTeamRepository? = null,
    private val ownerUid: String = Firebase.auth.currentUser?.uid.orEmpty(),
    val lockedStaffRole: UserRole? = null,
) : ViewModel() {

    private val initialVerifiedPhone = if (repository.isOwnerWorkspace) {
        Firebase.auth.currentUser?.phoneNumber?.takeIf { it.isNotBlank() }
    } else null

    private val _uiState = MutableStateFlow(
        AnnaUiState(
            ownerOtpVerified = initialVerifiedPhone != null,
            ownerAuthenticated = initialVerifiedPhone != null,
            ownerVerifiedPhoneE164 = initialVerifiedPhone,
            isAiPlaceholderMode = !repository.aiRepository.isLiveAiConnected,
            aiNoticeText = repository.aiRepository.noticeText,
        )
    )
    val uiState: StateFlow<AnnaUiState> = _uiState.asStateFlow()

    private val onStreamError: (String) -> Unit = { message ->
        showAlertBanner("Cloud Sync Issue", message)
    }

    val invitesState: StateFlow<List<RestaurantInviteDoc>> =
        if (repository.isOwnerWorkspace && teamRepository != null && ownerUid.isNotBlank()) {
            teamRepository.observeRestaurantInvites(ownerUid, onStreamError)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
        } else {
            MutableStateFlow(emptyList())
        }

    val membersState: StateFlow<List<RestaurantMemberDoc>> =
        if (repository.isOwnerWorkspace && teamRepository != null && ownerUid.isNotBlank()) {
            teamRepository.observeRestaurantMembers(ownerUid, onStreamError)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
        } else {
            MutableStateFlow(emptyList())
        }

    val dataState: StateFlow<AnnaDashboardSnapshot> = combine(
        repository.observeConfig(onStreamError),
        repository.observeMenuItems(onStreamError),
        repository.observeOrders(onStreamError),
        repository.observeRatings(onStreamError),
        repository.observeNotifications(onStreamError),
    ) { config, menu, orders, ratings, notifs ->
        AnnaDashboardSnapshot(
            config = config,
            menuItems = menu,
            orders = orders,
            ratings = ratings,
            notifications = notifs,
        )
    }.combine(repository.observeMenuChangeLogs(onStreamError)) { snapshot, logs ->
        snapshot.copy(menuLogs = logs)
    }.combine(repository.observeOwnerSubscriptionAlerts(onStreamError)) { snapshot, subAlerts ->
        snapshot.copy(ownerSubscriptionAlerts = subAlerts)
    }.combine(repository.observeSubscriptionPayments(onStreamError)) { snapshot, subPayments ->
        snapshot.copy(subscriptionPayments = subPayments)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AnnaDashboardSnapshot(),
    )

    init {
        viewModelScope.launch {
            NotificationHelper.ensureChannel(appContext)
            if (repository.isOwnerWorkspace) {
                repository.ensureSeeded().onFailure { e ->
                    showAlertBanner("Setup Issue", e.message ?: "Unable to initialize cloud restaurant profile.")
                }
            }
        }
    }

    fun selectRole(role: UserRole?) {
        val safeRole = if (lockedStaffRole != null && role != null) lockedStaffRole else role
        _uiState.update { it.copy(currentRole = safeRole, scannerMode = null, ratingTargetOrder = null) }
    }

    fun openScanner(mode: ScannerMode) {
        _uiState.update { it.copy(scannerMode = mode) }
    }

    fun closeScanner() {
        _uiState.update { it.copy(scannerMode = null) }
    }

    fun scanTableQr(tableNumber: Int) {
        val currentMode = _uiState.value.scannerMode ?: ScannerMode.ORDER_TABLE
        if (currentMode == ScannerMode.ORDER_TABLE) {
            _uiState.update {
                it.copy(
                    activeTableNumber = tableNumber,
                    scannerMode = null,
                    currentRole = UserRole.CUSTOMER,
                    statusToast = "Connected to Table $tableNumber QR menu",
                )
            }
        } else {
            val matchOrder = dataState.value.orders.firstOrNull {
                it.tableNumber == tableNumber &&
                    (it.orderStatus == OrderStatus.READY.name || it.orderStatus == OrderStatus.SERVED.name)
            } ?: dataState.value.orders.firstOrNull { it.tableNumber == tableNumber }
                ?: dataState.value.orders.firstOrNull()
            _uiState.update {
                it.copy(
                    activeTableNumber = tableNumber,
                    scannerMode = null,
                    ratingTargetOrder = matchOrder,
                    statusToast = "Table $tableNumber verified — rate your dish!",
                )
            }
        }
    }

    fun dismissRatingSheet() {
        _uiState.update { it.copy(ratingTargetOrder = null) }
    }

    fun openRatingForOrder(order: OrderEntity) {
        _uiState.update { it.copy(ratingTargetOrder = order, activeTableNumber = order.tableNumber) }
    }

    fun selectCategory(category: MenuCategory) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun incrementCart(itemId: String) {
        _uiState.update { state ->
            val current = state.cart[itemId] ?: 0
            state.copy(cart = state.cart + (itemId to (current + 1)))
        }
    }

    fun decrementCart(itemId: String) {
        _uiState.update { state ->
            val current = state.cart[itemId] ?: 0
            val next = if (current <= 1) state.cart - itemId else state.cart + (itemId to (current - 1))
            state.copy(cart = next)
        }
    }

    fun buildCartEntries(): List<CartEntry> {
        val items = dataState.value.menuItems.associateBy { it.id }
        return _uiState.value.cart.mapNotNull { (id, qty) ->
            val item = items[id] ?: return@mapNotNull null
            CartEntry(
                menuItemId = item.id,
                name = item.name,
                unitPrice = item.priceRupees,
                veg = item.veg,
                imageKey = item.imageKey,
                quantity = qty,
            )
        }
    }

    fun placeOrder(
        customerName: String,
        paymentMethod: PaymentMethod,
        utrReference: String,
        claimedAmount: Double,
    ) {
        if (_uiState.value.isSubmittingOrder) return
        val table = _uiState.value.activeTableNumber ?: 1
        val entries = buildCartEntries()
        if (entries.isEmpty()) {
            showToast("Add at least one dish before ordering.")
            return
        }
        val gstRate = dataState.value.config?.gstRatePercent ?: 5.0
        val existingOrders = dataState.value.orders
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingOrder = true) }
            val result = repository.placeCustomerOrder(
                tableNumber = table,
                customerName = customerName,
                cart = entries,
                paymentMethod = paymentMethod,
                utrReference = utrReference,
                claimedAmount = claimedAmount,
                gstRatePercent = gstRate,
                existingOrders = existingOrders,
            )
            _uiState.update { it.copy(isSubmittingOrder = false) }
            result.onSuccess { placed ->
                _uiState.update {
                    it.copy(
                        cart = emptyMap(),
                        banner = BannerMessage(
                            title = "Order ${placed.orderCode} Sent to Biller",
                            body = if (placed.fraudRiskScore >= 50) {
                                "Gemini AI flagged payment for manual check (Risk ${placed.fraudRiskScore}/100)."
                            } else {
                                "Gemini AI check cleared (${placed.fraudRiskScore}/100). Awaiting biller confirmation."
                            },
                            isAlert = placed.fraudRiskScore >= 50,
                        ),
                    )
                }
            }.onFailure { e ->
                showAlertBanner("Order Verification Failed", e.message ?: "Could not submit order.")
            }
        }
    }

    fun billerConfirm(order: OrderEntity, note: String) {
        viewModelScope.launch {
            repository.billerConfirmOrder(order, note).onSuccess {
                _uiState.update {
                    it.copy(
                        banner = BannerMessage(
                            title = "Sent to Chef: Table ${order.tableNumber}",
                            body = "${order.orderCode} payment verified cleanly. Instant kitchen alert triggered!",
                            isAlert = false,
                        )
                    )
                }
            }.onFailure { e ->
                showAlertBanner("Confirm Failed", e.message ?: "Unable to verify order.")
            }
        }
    }

    fun billerReject(order: OrderEntity, isPrank: Boolean, note: String) {
        viewModelScope.launch {
            repository.billerRejectFakeOrPrank(order, isPrank, note).onSuccess {
                _uiState.update {
                    it.copy(
                        banner = BannerMessage(
                            title = if (isPrank) "Prank Order Blocked" else "Fake Payment Rejected",
                            body = "${order.orderCode} stopped before reaching the kitchen.",
                            isAlert = true,
                        )
                    )
                }
            }.onFailure { e ->
                showAlertBanner("Action Failed", e.message ?: "Unable to reject order.")
            }
        }
    }

    fun chefStartCooking(order: OrderEntity) {
        viewModelScope.launch {
            repository.chefStartCooking(order).onSuccess {
                showToast("Table ${order.tableNumber} (${order.orderCode}) moved to Cooking.")
            }.onFailure { e ->
                showToast(e.message ?: "Failed to update kitchen status.")
            }
        }
    }

    fun chefAcknowledge(orderId: String) {
        viewModelScope.launch {
            repository.chefAcknowledgeAlert(orderId).onFailure { e ->
                showToast(e.message ?: "Failed to acknowledge alert.")
            }
        }
    }

    suspend fun getChefDraftMessage(order: OrderEntity): String {
        return repository.draftChefReadyMessage(order).getOrElse { e ->
            showToast(e.message ?: "Gemini draft failed. You can type a ready message manually.")
            ""
        }
    }

    fun chefSendReadyNotification(order: OrderEntity, message: String) {
        viewModelScope.launch {
            repository.chefMarkReadyAndNotify(order, message).onSuccess { notif ->
                val posted = NotificationHelper.showOrderReadyNotification(
                    context = appContext,
                    notificationId = order.id.hashCode() and 0x7FFFFFFF,
                    title = notif.title,
                    message = notif.message,
                )
                _uiState.update {
                    it.copy(
                        lastReadyOrderCode = order.orderCode,
                        requestNotificationPermissionTrigger = if (!posted) it.requestNotificationPermissionTrigger + 1 else it.requestNotificationPermissionTrigger,
                        banner = BannerMessage(
                            title = "Ready Alert Sent to Table ${order.tableNumber}!",
                            body = notif.message,
                            isAlert = false,
                        ),
                    )
                }
            }.onFailure { e ->
                showAlertBanner("Notify Failed", e.message ?: "Failed to send ready alert.")
            }
        }
    }

    fun markServed(order: OrderEntity) {
        viewModelScope.launch {
            repository.markOrderServed(order).onSuccess {
                showToast("${order.orderCode} marked as served.")
            }.onFailure { e ->
                showToast(e.message ?: "Failed to mark order served.")
            }
        }
    }

    fun markNotificationsRead() {
        viewModelScope.launch {
            repository.markNotificationsRead().onFailure { e ->
                showToast(e.message ?: "Failed to update notifications.")
            }
        }
    }

    fun submitDishRating(
        orderId: String,
        menuItemId: String,
        dishName: String,
        stars: Int,
        comment: String,
    ) {
        val table = _uiState.value.activeTableNumber ?: 1
        viewModelScope.launch {
            repository.submitDishRating(orderId, menuItemId, dishName, table, stars, comment).onSuccess {
                _uiState.update {
                    it.copy(
                        ratingTargetOrder = null,
                        banner = BannerMessage(
                            title = "Thanks for Rating $dishName!",
                            body = "Menu Spotlight updated automatically with your $stars-star review.",
                            isAlert = false,
                        ),
                    )
                }
            }.onFailure { e ->
                showAlertBanner("Rating Failed", e.message ?: "Unable to submit rating.")
            }
        }
    }

    // Real Firebase SMS OTP Owner Verification & Team Management
    fun onOwnerPhoneVerified(verifiedPhoneE164: String) {
        val digits10 = verifiedPhoneE164.filter { it.isDigit() }.takeLast(10)
        _uiState.update {
            it.copy(
                ownerOtpVerified = true,
                ownerAuthenticated = true,
                ownerVerifiedPhoneE164 = verifiedPhoneE164,
                statusToast = "Mobile number verified via SMS OTP!",
            )
        }
        viewModelScope.launch {
            repository.updateOwnerPhoneVerified(digits10).onFailure { e ->
                showToast(e.message ?: "Verified locally, but failed to save phone to cloud.")
            }
        }
    }

    fun generateStaffInvite(role: UserRole) {
        val repo = teamRepository ?: return
        val name = dataState.value.config?.restaurantName ?: "ThaliDesk Restaurant"
        viewModelScope.launch {
            repo.generateInvite(role, name)
                .onSuccess { code ->
                    _uiState.update {
                        it.copy(
                            banner = BannerMessage(
                                title = "${role.label} Invite Code Ready",
                                body = "Share code $code so your ${role.label.lowercase()} can sign in with their own Google account.",
                                ownerOnly = true,
                            )
                        )
                    }
                }
                .onFailure { e -> showAlertBanner("Invite Failed", e.message ?: "Unable to create invite code.") }
        }
    }

    fun toggleInviteActive(code: String, active: Boolean) {
        val repo = teamRepository ?: return
        viewModelScope.launch {
            repo.setInviteActive(code, active)
                .onSuccess { showToast(if (active) "Invite $code enabled." else "Invite $code paused.") }
                .onFailure { e -> showToast(e.message ?: "Could not update invite.") }
        }
    }

    fun deleteInvite(code: String) {
        val repo = teamRepository ?: return
        viewModelScope.launch {
            repo.deleteInvite(code)
                .onSuccess { showToast("Invite $code deleted.") }
                .onFailure { e -> showToast(e.message ?: "Could not delete invite.") }
        }
    }

    fun toggleMemberActive(memberUid: String, active: Boolean) {
        val repo = teamRepository ?: return
        viewModelScope.launch {
            repo.setMemberActive(ownerUid, memberUid, active)
                .onSuccess { showToast(if (active) "Staff access restored." else "Staff access paused.") }
                .onFailure { e -> showToast(e.message ?: "Could not update member.") }
        }
    }

    fun removeMember(memberUid: String) {
        val repo = teamRepository ?: return
        viewModelScope.launch {
            repo.removeMember(ownerUid, memberUid)
                .onSuccess { showToast("Member removed from restaurant.") }
                .onFailure { e -> showToast(e.message ?: "Could not remove member.") }
        }
    }

    fun saveOwnerSetup(
        ownerName: String,
        ownerMobile: String,
        restaurantName: String,
        restaurantAddress: String,
        totalTables: Int,
        upiId: String,
        bankAccountHolder: String,
        bankName: String,
        bankAccountNumber: String,
        bankIfsc: String,
        fssaiNumber: String,
        gstNumber: String,
        gstRatePercent: Double,
    ) {
        val cleanOwner = ownerName.trim()
        val cleanMobile = ownerMobile.trim()
        val cleanRestaurant = restaurantName.trim()
        val cleanUpi = upiId.trim()
        val cleanIfsc = bankIfsc.trim().uppercase()
        val cleanFssai = fssaiNumber.trim()
        val cleanGst = gstNumber.trim().uppercase()

        when {
            cleanOwner.isBlank() || cleanRestaurant.isBlank() -> {
                showToast("Enter both owner name and restaurant name.")
                return
            }
            !SecurityValidators.isValidMobile(cleanMobile) -> {
                showToast("Enter a valid 10-digit Indian mobile number.")
                return
            }
            !SecurityValidators.isValidUpi(cleanUpi) -> {
                showToast("Enter a valid merchant UPI ID (e.g. name@okaxis).")
                return
            }
            !SecurityValidators.isValidIfsc(cleanIfsc) -> {
                showToast("Enter a valid 11-character bank IFSC code.")
                return
            }
            !SecurityValidators.isValidFssai(cleanFssai) -> {
                showToast("Enter a valid 14-digit FSSAI licence number.")
                return
            }
            !SecurityValidators.isValidGst(cleanGst) -> {
                showToast("Enter a valid 15-character GSTIN number.")
                return
            }
        }

        val existing = dataState.value.config
        val last4 = if (bankAccountNumber.filter { it.isDigit() }.length >= 4) {
            SecurityValidators.maskAccountNumber(bankAccountNumber)
        } else {
            existing?.bankAccountLast4 ?: "4829"
        }

        val defaultExpiry = System.currentTimeMillis() + 4L * 24L * 60L * 60L * 1000L
        val updated = RestaurantConfigEntity(
            id = "main",
            ownerName = cleanOwner,
            ownerMobile = cleanMobile,
            otpVerified = _uiState.value.ownerOtpVerified || existing?.otpVerified == true,
            restaurantName = cleanRestaurant,
            restaurantAddress = restaurantAddress.trim(),
            totalTables = totalTables.coerceIn(1, 100),
            upiId = cleanUpi,
            bankAccountHolder = bankAccountHolder.trim(),
            bankName = bankName.trim(),
            bankAccountLast4 = last4,
            bankIfsc = cleanIfsc,
            fssaiNumber = cleanFssai,
            fssaiVerified = true,
            gstNumber = cleanGst,
            gstRatePercent = gstRatePercent.coerceIn(0.0, 28.0),
            lastMenuChangeMonth = existing?.lastMenuChangeMonth.orEmpty(),
            lastMenuChangeAction = existing?.lastMenuChangeAction.orEmpty(),
            lastMenuChangeTimestamp = existing?.lastMenuChangeTimestamp ?: 0L,
            setupCompleted = true,
            subscriptionPlan = existing?.subscriptionPlan ?: SubscriptionPlan.MONTHLY.name,
            subscriptionStartMillis = existing?.subscriptionStartMillis ?: 0L,
            subscriptionExpiryMillis = existing?.subscriptionExpiryMillis ?: defaultExpiry,
            subscriptionAutoRenew = existing?.subscriptionAutoRenew ?: true,
            lastSubscriptionRef = existing?.lastSubscriptionRef.orEmpty(),
        )
        viewModelScope.launch {
            repository.saveOwnerSetup(updated).onSuccess {
                _uiState.update {
                    it.copy(
                        banner = BannerMessage(
                            title = "Restaurant Profile Synced",
                            body = "FSSAI, GST (${updated.gstRatePercent}%), UPI & bank details saved to Cloud Firestore.",
                            isAlert = false,
                        )
                    )
                }
            }.onFailure { e ->
                showAlertBanner("Save Failed", e.message ?: "Unable to save restaurant profile.")
            }
        }
    }

    fun addMenuItemMonthly(
        name: String,
        description: String,
        category: String,
        priceRupees: Double,
        veg: Boolean,
        imageKey: String,
        spiceLevel: Int,
        prepMinutes: Int,
    ) {
        viewModelScope.launch {
            when (
                val result = repository.addMenuItemMonthlyOnce(
                    name, description, category, priceRupees, veg, imageKey, spiceLevel, prepMinutes
                )
            ) {
                is MonthlyMenuResult.Success -> _uiState.update {
                    it.copy(banner = BannerMessage(title = "Menu Updated", body = result.message, isAlert = false))
                }
                is MonthlyMenuResult.Locked -> _uiState.update {
                    it.copy(
                        banner = BannerMessage(
                            title = "Monthly Limit Reached",
                            body = "Already used this month (${result.lastAction}). Next window opens ${result.nextWindowDateLabel}.",
                            isAlert = true,
                        )
                    )
                }
                is MonthlyMenuResult.Error -> showToast(result.message)
            }
        }
    }

    fun removeMenuItemMonthly(item: MenuItemEntity) {
        viewModelScope.launch {
            when (val result = repository.removeMenuItemMonthlyOnce(item)) {
                is MonthlyMenuResult.Success -> _uiState.update {
                    it.copy(banner = BannerMessage(title = "Item Removed", body = result.message, isAlert = false))
                }
                is MonthlyMenuResult.Locked -> _uiState.update {
                    it.copy(
                        banner = BannerMessage(
                            title = "Monthly Limit Reached",
                            body = "Already used this month (${result.lastAction}). Next window opens ${result.nextWindowDateLabel}.",
                            isAlert = true,
                        )
                    )
                }
                is MonthlyMenuResult.Error -> showToast(result.message)
            }
        }
    }

    fun toggleAvailability(item: MenuItemEntity) {
        viewModelScope.launch {
            repository.toggleMenuItemAvailability(item.id, !item.available).onFailure { e ->
                showToast(e.message ?: "Failed to update dish availability.")
            }
        }
    }

    // Owner-only Subscription Management (strictly isolated to OWNER role)
    fun onPlaySubscriptionVerified(sub: ActivePlaySubscription) {
        val currentConfig = dataState.value.config
        if (currentConfig != null && currentConfig.lastSubscriptionRef == sub.orderId) {
            if (currentConfig.subscriptionAutoRenew != sub.isAutoRenewing) {
                ownerToggleAutoRenew(sub.isAutoRenewing)
            }
            return
        }
        ownerSubscribeOrRenew(
            plan = sub.plan,
            paymentRef = sub.orderId,
            autoRenew = sub.isAutoRenewing,
            purchaseTimeMillis = sub.purchaseTimeMillis,
        )
    }

    fun ownerSubscribeOrRenew(
        plan: SubscriptionPlan,
        paymentRef: String,
        autoRenew: Boolean,
        purchaseTimeMillis: Long? = null,
    ) {
        viewModelScope.launch {
            repository.ownerSubscribeOrRenew(plan, paymentRef, autoRenew, purchaseTimeMillis).onSuccess { alert ->
                val posted = if (_uiState.value.currentRole == UserRole.OWNER) {
                    NotificationHelper.showOwnerSubscriptionAlert(
                        context = appContext,
                        notificationId = 9001,
                        title = alert.title,
                        message = alert.message,
                    )
                } else true
                _uiState.update {
                    it.copy(
                        requestNotificationPermissionTrigger = if (!posted) it.requestNotificationPermissionTrigger + 1 else it.requestNotificationPermissionTrigger,
                        banner = BannerMessage(
                            title = alert.title,
                            body = "Owner-only confirmation: ${plan.title} active via Google Play.",
                            isAlert = false,
                            ownerOnly = true,
                        ),
                    )
                }
            }.onFailure { e ->
                showAlertBanner("Subscription Sync Failed", e.message ?: "Unable to sync Google Play plan.")
            }
        }
    }

    fun ownerToggleAutoRenew(enabled: Boolean) {
        viewModelScope.launch {
            repository.ownerToggleAutoRenew(enabled).onSuccess {
                showToast(if (enabled) "Auto-renewal enabled for owner reminders." else "Auto-renewal turned off.")
            }.onFailure { e ->
                showToast(e.message ?: "Unable to update auto-renew.")
            }
        }
    }

    fun ownerSimulateSubscriptionAlert(daysLeft: Int) {
        viewModelScope.launch {
            repository.ownerSimulateExpiryAlert(daysLeft).onSuccess { alert ->
                val posted = if (_uiState.value.currentRole == UserRole.OWNER) {
                    NotificationHelper.showOwnerSubscriptionAlert(
                        context = appContext,
                        notificationId = if (daysLeft <= 0) 9003 else 9002,
                        title = alert.title,
                        message = alert.message,
                    )
                } else true
                _uiState.update {
                    it.copy(
                        requestNotificationPermissionTrigger = if (!posted) it.requestNotificationPermissionTrigger + 1 else it.requestNotificationPermissionTrigger,
                        banner = BannerMessage(
                            title = alert.title,
                            body = "Sent strictly to Owner only (hidden from Chef, Biller & Customer).",
                            isAlert = true,
                            ownerOnly = true,
                        ),
                    )
                }
            }.onFailure { e ->
                showAlertBanner("Alert Failed", e.message ?: "Unable to create owner alert.")
            }
        }
    }

    fun ownerMarkSubscriptionAlertsRead() {
        viewModelScope.launch {
            repository.ownerMarkSubscriptionAlertsRead().onFailure { e ->
                showToast(e.message ?: "Failed to mark owner alerts read.")
            }
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(banner = null) }
    }

    fun consumeToast() {
        _uiState.update { it.copy(statusToast = null) }
    }

    private fun showToast(msg: String) {
        _uiState.update { it.copy(statusToast = msg) }
    }

    private fun showAlertBanner(title: String, body: String) {
        _uiState.update {
            it.copy(banner = BannerMessage(title = title, body = body, isAlert = true))
        }
    }
}
