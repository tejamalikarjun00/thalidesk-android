package com.example.data.billing

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.example.data.model.SubscriptionPlan
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.security.MessageDigest

enum class PlayBillingConnectionStatus {
    IDLE,
    CONNECTING,
    READY,
    UNAVAILABLE,
    ERROR,
}

data class ActivePlaySubscription(
    val plan: SubscriptionPlan,
    val orderId: String,
    val isAutoRenewing: Boolean,
    val purchaseTimeMillis: Long,
    val isAcknowledged: Boolean,
)

data class PlayBillingState(
    val connectionStatus: PlayBillingConnectionStatus = PlayBillingConnectionStatus.IDLE,
    val isLoadingProducts: Boolean = false,
    val isLaunchingPurchase: Boolean = false,
    val isRestoring: Boolean = false,
    val formattedPricesByPlan: Map<SubscriptionPlan, String> = emptyMap(),
    val availablePlans: Set<SubscriptionPlan> = emptySet(),
    val activeSubscription: ActivePlaySubscription? = null,
    val hasPendingPurchase: Boolean = false,
    val statusMessage: String? = null,
    val isError: Boolean = false,
)

class PlayBillingManager(
    context: Context,
    private val onVerifiedPurchase: (ActivePlaySubscription) -> Unit,
) : PurchasesUpdatedListener {

    private val appContext = context.applicationContext
    private val _state = MutableStateFlow(PlayBillingState())
    val state: StateFlow<PlayBillingState> = _state.asStateFlow()

    private val productDetailsMap = mutableMapOf<SubscriptionPlan, ProductDetails>()
    private val offerTokenMap = mutableMapOf<SubscriptionPlan, String>()
    private var isConnectingOrConnected = false

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .enableAutoServiceReconnection()
        .build()

    fun connectAndRefresh() {
        if (billingClient.isReady) {
            queryProductsAndPurchases(userInitiatedRestore = false)
            return
        }
        if (isConnectingOrConnected) return
        isConnectingOrConnected = true
        _state.update {
            it.copy(
                connectionStatus = PlayBillingConnectionStatus.CONNECTING,
                isLoadingProducts = true,
                statusMessage = null,
                isError = false,
            )
        }
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                isConnectingOrConnected = false
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    _state.update {
                        it.copy(
                            connectionStatus = PlayBillingConnectionStatus.READY,
                            isError = false,
                        )
                    }
                    queryProductsAndPurchases(userInitiatedRestore = false)
                } else {
                    val isUnavailable = billingResult.responseCode == BillingClient.BillingResponseCode.BILLING_UNAVAILABLE
                    val msg = describeBillingError(billingResult, fallback = "Google Play Billing is currently unavailable on this device.")
                    Log.w(TAG, "Billing setup finished with code=${billingResult.responseCode}")
                    _state.update {
                        it.copy(
                            connectionStatus = if (isUnavailable) {
                                PlayBillingConnectionStatus.UNAVAILABLE
                            } else {
                                PlayBillingConnectionStatus.ERROR
                            },
                            isLoadingProducts = false,
                            statusMessage = msg,
                            isError = true,
                        )
                    }
                }
            }

            override fun onBillingServiceDisconnected() {
                // Handled automatically by enableAutoServiceReconnection() in Billing Library 9.x
                isConnectingOrConnected = false
                Log.d(TAG, "Billing service disconnected; auto-reconnection enabled.")
            }
        })
    }

    fun restorePurchases() {
        if (!billingClient.isReady) {
            connectAndRefresh()
            return
        }
        _state.update { it.copy(isRestoring = true, statusMessage = "Checking Google Play purchases…", isError = false) }
        queryActivePurchases(userInitiatedRestore = true)
    }

    fun launchSubscriptionFlow(
        activity: Activity?,
        plan: SubscriptionPlan,
        firebaseUid: String,
    ) {
        if (activity == null) {
            _state.update {
                it.copy(
                    statusMessage = "Unable to open Google Play checkout from the current screen.",
                    isError = true,
                )
            }
            return
        }
        if (!billingClient.isReady) {
            connectAndRefresh()
            _state.update {
                it.copy(
                    statusMessage = "Connecting to Google Play Store. Please tap again in a moment.",
                    isError = false,
                )
            }
            return
        }
        val details = productDetailsMap[plan]
        val offerToken = offerTokenMap[plan]
        if (details == null || offerToken.isNullOrBlank()) {
            _state.update {
                it.copy(
                    statusMessage = "Product '${plan.productId}' is not active in Google Play Console yet. Create it under Monetize → Subscriptions to enable live payments.",
                    isError = true,
                )
            }
            return
        }

        val obfuscatedAccountId = sha256Hex(firebaseUid)
        val productDetailsParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(offerToken)
            .build()

        val billingFlowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productDetailsParams))
            .setObfuscatedAccountId(obfuscatedAccountId)
            .build()

        _state.update { it.copy(isLaunchingPurchase = true, statusMessage = null, isError = false) }
        val result = billingClient.launchBillingFlow(activity, billingFlowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            Log.w(TAG, "launchBillingFlow failed code=${result.responseCode}")
            _state.update {
                it.copy(
                    isLaunchingPurchase = false,
                    statusMessage = describeBillingError(result, fallback = "Could not start Google Play checkout."),
                    isError = result.responseCode != BillingClient.BillingResponseCode.USER_CANCELED,
                )
            }
        }
    }

    override fun onPurchasesUpdated(
        billingResult: BillingResult,
        purchases: MutableList<Purchase>?,
    ) {
        _state.update { it.copy(isLaunchingPurchase = false) }
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                if (!purchases.isNullOrEmpty()) {
                    handlePurchases(purchases, userInitiatedRestore = false)
                } else {
                    queryActivePurchases(userInitiatedRestore = false)
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _state.update {
                    it.copy(
                        statusMessage = "Purchase canceled. No charge was made.",
                        isError = false,
                    )
                }
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                _state.update {
                    it.copy(
                        statusMessage = "You already own this plan. Restoring your Google Play subscription…",
                        isError = false,
                    )
                }
                restorePurchases()
            }
            else -> {
                Log.w(TAG, "onPurchasesUpdated code=${billingResult.responseCode}")
                _state.update {
                    it.copy(
                        statusMessage = describeBillingError(billingResult, fallback = "Google Play purchase could not be completed."),
                        isError = true,
                    )
                }
            }
        }
    }

    private fun queryProductsAndPurchases(userInitiatedRestore: Boolean) {
        _state.update { it.copy(isLoadingProducts = true) }
        val productList = SubscriptionPlan.entries.map { plan ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(plan.productId)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        billingClient.queryProductDetailsAsync(params) { billingResult, queryProductDetailsResult ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                val list = queryProductDetailsResult.productDetailsList
                val priceMap = mutableMapOf<SubscriptionPlan, String>()
                val available = mutableSetOf<SubscriptionPlan>()
                productDetailsMap.clear()
                offerTokenMap.clear()

                list.forEach { details ->
                    val plan = SubscriptionPlan.fromProductId(details.productId) ?: return@forEach
                    val selectedOffer = details.subscriptionOfferDetails
                        ?.firstOrNull { it.offerId == null }
                        ?: details.subscriptionOfferDetails?.firstOrNull()
                    val recurringPhase = selectedOffer?.pricingPhases?.pricingPhaseList?.lastOrNull()
                    if (selectedOffer != null && recurringPhase != null) {
                        productDetailsMap[plan] = details
                        offerTokenMap[plan] = selectedOffer.offerToken
                        val periodSuffix = if (plan == SubscriptionPlan.MONTHLY) "/ month" else "/ 3 months"
                        priceMap[plan] = "${recurringPhase.formattedPrice} $periodSuffix"
                        available.add(plan)
                    }
                }

                val missingNote = if (available.isEmpty()) {
                    "Connected to Google Play. Create active subscriptions 'thalidesk_monthly' and 'thalidesk_quarterly' in Play Console to enable live checkout."
                } else null

                _state.update {
                    it.copy(
                        isLoadingProducts = false,
                        formattedPricesByPlan = priceMap,
                        availablePlans = available,
                        statusMessage = missingNote ?: it.statusMessage,
                        isError = false,
                    )
                }
            } else {
                Log.w(TAG, "queryProductDetailsAsync failed code=${billingResult.responseCode}")
                _state.update {
                    it.copy(
                        isLoadingProducts = false,
                        statusMessage = describeBillingError(billingResult, fallback = "Unable to load subscription prices from Google Play."),
                        isError = true,
                    )
                }
            }
            queryActivePurchases(userInitiatedRestore)
        }
    }

    private fun queryActivePurchases(userInitiatedRestore: Boolean) {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()

        billingClient.queryPurchasesAsync(params) { billingResult, purchases ->
            if (billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
                Log.w(TAG, "queryPurchasesAsync failed code=${billingResult.responseCode}")
                if (userInitiatedRestore) {
                    _state.update {
                        it.copy(
                            isRestoring = false,
                            statusMessage = describeBillingError(billingResult, fallback = "Could not restore purchases from Google Play."),
                            isError = true,
                        )
                    }
                }
                return@queryPurchasesAsync
            }
            handlePurchases(purchases, userInitiatedRestore)
        }
    }

    private fun handlePurchases(
        purchases: List<Purchase>,
        userInitiatedRestore: Boolean,
    ) {
        var sawPending = false
        var foundActive = false

        purchases.forEach { purchase ->
            val matchedInfo = purchase.productsList.firstNotNullOfOrNull { info ->
                SubscriptionPlan.fromProductId(info.productId)?.let { plan -> plan to info }
            } ?: return@forEach

            val (plan, productInfo) = matchedInfo
            when (purchase.purchaseState) {
                Purchase.PurchaseState.PENDING -> {
                    sawPending = true
                    Log.d(TAG, "Subscription pending for productId=${productInfo.productId}")
                }
                Purchase.PurchaseState.PURCHASED -> {
                    foundActive = true
                    val safeOrderId = purchase.orderId
                        ?.takeIf { it.isNotBlank() }
                        ?: "GP-${sha256Hex(purchase.purchaseToken).take(16)}"

                    val active = ActivePlaySubscription(
                        plan = plan,
                        orderId = safeOrderId,
                        isAutoRenewing = productInfo.isAutoRenewing == true,
                        purchaseTimeMillis = purchase.purchaseTime,
                        isAcknowledged = purchase.isAcknowledged,
                    )

                    if (!purchase.isAcknowledged) {
                        val ackParams = AcknowledgePurchaseParams.newBuilder()
                            .setPurchaseToken(purchase.purchaseToken)
                            .build()
                        billingClient.acknowledgePurchase(ackParams) { ackResult ->
                            if (ackResult.responseCode == BillingClient.BillingResponseCode.OK) {
                                Log.d(TAG, "Acknowledged subscription orderId=$safeOrderId productId=${productInfo.productId}")
                                val acknowledged = active.copy(isAcknowledged = true)
                                _state.update {
                                    it.copy(
                                        activeSubscription = acknowledged,
                                        hasPendingPurchase = sawPending,
                                        isRestoring = false,
                                        statusMessage = "${plan.title} confirmed via Google Play.",
                                        isError = false,
                                    )
                                }
                                onVerifiedPurchase(acknowledged)
                            } else {
                                Log.w(TAG, "acknowledgePurchase failed code=${ackResult.responseCode} orderId=$safeOrderId")
                                _state.update {
                                    it.copy(
                                        isRestoring = false,
                                        statusMessage = describeBillingError(ackResult, fallback = "Purchase received but could not be confirmed yet. Tap Restore Purchases to retry."),
                                        isError = true,
                                    )
                                }
                            }
                        }
                    } else {
                        _state.update {
                            it.copy(
                                activeSubscription = active,
                                hasPendingPurchase = sawPending,
                                isRestoring = false,
                                statusMessage = if (userInitiatedRestore) {
                                    "Restored active ${plan.title} from Google Play."
                                } else {
                                    it.statusMessage
                                },
                                isError = false,
                            )
                        }
                        onVerifiedPurchase(active)
                    }
                }
                else -> Unit
            }
        }

        if (!foundActive) {
            _state.update {
                it.copy(
                    activeSubscription = null,
                    hasPendingPurchase = sawPending,
                    isRestoring = false,
                    statusMessage = when {
                        sawPending -> "Payment is pending in Google Play. Access activates automatically once payment clears."
                        userInitiatedRestore -> "No active Google Play subscription found for this Google account."
                        else -> it.statusMessage
                    },
                    isError = false,
                )
            }
        }
    }

    fun endConnection() {
        isConnectingOrConnected = false
        billingClient.endConnection()
    }

    fun clearMessage() {
        _state.update { it.copy(statusMessage = null, isError = false) }
    }

    private fun describeBillingError(result: BillingResult, fallback: String): String {
        return when (result.responseCode) {
            BillingClient.BillingResponseCode.BILLING_UNAVAILABLE ->
                "Google Play Billing is unavailable. Make sure Google Play Store is installed, signed in, and not restricted."
            BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
            BillingClient.BillingResponseCode.NETWORK_ERROR ->
                "Could not reach Google Play. Check your internet connection and try again."
            BillingClient.BillingResponseCode.ITEM_UNAVAILABLE ->
                "This subscription plan is not yet available in Google Play Console."
            BillingClient.BillingResponseCode.USER_CANCELED ->
                "Purchase canceled."
            BillingClient.BillingResponseCode.DEVELOPER_ERROR ->
                "Google Play rejected the billing configuration. Verify product IDs and signing key in Play Console."
            else -> fallback
        }
    }

    companion object {
        private const val TAG = "PlayBillingManager"

        private fun sha256Hex(input: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }.take(64)
        }

        fun openManageSubscriptions(context: Context, activeSku: String?) {
            val uriString = if (!activeSku.isNullOrBlank()) {
                "https://play.google.com/store/account/subscriptions?sku=$activeSku&package=${context.packageName}"
            } else {
                "https://play.google.com/store/account/subscriptions?package=${context.packageName}"
            }
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriString)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }
                .onFailure {
                    runCatching {
                        context.startActivity(
                            Intent(
                                Intent.ACTION_VIEW,
                                Uri.parse("https://play.google.com/store/account/subscriptions")
                            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                        )
                    }
                }
        }
    }
}
