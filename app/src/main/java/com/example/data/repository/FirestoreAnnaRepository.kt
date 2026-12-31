package com.example.data.repository

import android.util.Log
import com.example.data.ai.AiRepository
import com.example.data.firebase.CustomerNotificationDoc
import com.example.data.firebase.DishRatingDoc
import com.example.data.firebase.MenuChangeLogDoc
import com.example.data.firebase.MenuItemDoc
import com.example.data.firebase.OperationType
import com.example.data.firebase.OrderDoc
import com.example.data.firebase.OwnerSubscriptionAlertDoc
import com.example.data.firebase.RestaurantConfigDoc
import com.example.data.firebase.SubscriptionPaymentLogDoc
import com.example.data.firebase.handleFirestoreError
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
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

private const val TAG = "FirestoreAnnaRepo"
private const val CONFIG_DOC_ID = "main"

sealed interface MonthlyMenuResult {
    data class Success(val message: String) : MonthlyMenuResult
    data class Locked(val nextWindowDateLabel: String, val lastAction: String) : MonthlyMenuResult
    data class Error(val message: String) : MonthlyMenuResult
}

class FirestoreAnnaRepository(
    private val db: FirebaseFirestore,
    val aiRepository: AiRepository,
    private val auth: FirebaseAuth = Firebase.auth,
    private val workspaceIdOverride: String? = null,
    val isOwnerWorkspace: Boolean = true,
) {
    private val estimate = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    private fun requireUserId(): String {
        val signedIn = auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google to access ThaliDesk cloud data.")
        return workspaceIdOverride?.takeIf { it.isNotBlank() } ?: signedIn
    }

    private fun activeRestaurantIdOrNull(): String? {
        val signedIn = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return null
        return workspaceIdOverride?.takeIf { it.isNotBlank() } ?: signedIn
    }

    private fun userRoot(uid: String) = db.collection("users").document(uid)
    private fun configDoc(uid: String) = userRoot(uid).collection("config").document(CONFIG_DOC_ID)
    private fun menuCol(uid: String) = userRoot(uid).collection("menuItems")
    private fun ordersCol(uid: String) = userRoot(uid).collection("orders")
    private fun ratingsCol(uid: String) = userRoot(uid).collection("ratings")
    private fun notifsCol(uid: String) = userRoot(uid).collection("notifications")
    private fun logsCol(uid: String) = userRoot(uid).collection("menuLogs")
    private fun ownerAlertsCol(uid: String) = userRoot(uid).collection("ownerAlerts")
    private fun paymentsCol(uid: String) = userRoot(uid).collection("subscriptionPayments")

    private fun <T> Flow<T>.guardStream(op: OperationType, path: String, onError: (String) -> Unit): Flow<T> =
        catch { e ->
            if (e is CancellationException) throw e
            val message = handleFirestoreError(e, op, path)
            onError(message)
        }

    fun observeConfig(onError: (String) -> Unit): Flow<RestaurantConfigEntity?> {
        val uid = requireUserId()
        val path = "users/$uid/config/$CONFIG_DOC_ID"
        return configDoc(uid)
            .snapshots()
            .map { snap -> snap.toObject(RestaurantConfigDoc::class.java, estimate)?.toEntity() }
            .guardStream(OperationType.GET, path, onError)
    }

    fun observeMenuItems(onError: (String) -> Unit): Flow<List<MenuItemEntity>> {
        val uid = requireUserId()
        val path = "users/$uid/menuItems"
        return menuCol(uid)
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.toObject(MenuItemDoc::class.java, estimate)?.toEntity() }
            }
            .guardStream(OperationType.LIST, path, onError)
    }

    fun observeOrders(onError: (String) -> Unit): Flow<List<OrderEntity>> {
        val uid = requireUserId()
        val path = "users/$uid/orders"
        return ordersCol(uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.toObject(OrderDoc::class.java, estimate)?.toEntity() }
            }
            .guardStream(OperationType.LIST, path, onError)
    }

    fun observeRatings(onError: (String) -> Unit): Flow<List<DishRatingEntity>> {
        val uid = requireUserId()
        val path = "users/$uid/ratings"
        return ratingsCol(uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.toObject(DishRatingDoc::class.java, estimate)?.toEntity() }
            }
            .guardStream(OperationType.LIST, path, onError)
    }

    fun observeNotifications(onError: (String) -> Unit): Flow<List<CustomerNotificationEntity>> {
        val uid = requireUserId()
        val path = "users/$uid/notifications"
        return notifsCol(uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.toObject(CustomerNotificationDoc::class.java, estimate)?.toEntity() }
            }
            .guardStream(OperationType.LIST, path, onError)
    }

    fun observeMenuChangeLogs(onError: (String) -> Unit): Flow<List<MenuChangeLogEntity>> {
        if (!isOwnerWorkspace) return kotlinx.coroutines.flow.flowOf(emptyList())
        val uid = requireUserId()
        val path = "users/$uid/menuLogs"
        return logsCol(uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.toObject(MenuChangeLogDoc::class.java, estimate)?.toEntity() }
            }
            .guardStream(OperationType.LIST, path, onError)
    }

    fun observeOwnerSubscriptionAlerts(onError: (String) -> Unit): Flow<List<OwnerSubscriptionAlertEntity>> {
        if (!isOwnerWorkspace) return kotlinx.coroutines.flow.flowOf(emptyList())
        val uid = requireUserId()
        val path = "users/$uid/ownerAlerts"
        return ownerAlertsCol(uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.toObject(OwnerSubscriptionAlertDoc::class.java, estimate)?.toEntity() }
            }
            .guardStream(OperationType.LIST, path, onError)
    }

    fun observeSubscriptionPayments(onError: (String) -> Unit): Flow<List<SubscriptionPaymentLogEntity>> {
        if (!isOwnerWorkspace) return kotlinx.coroutines.flow.flowOf(emptyList())
        val uid = requireUserId()
        val path = "users/$uid/subscriptionPayments"
        return paymentsCol(uid)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.toObject(SubscriptionPaymentLogDoc::class.java, estimate)?.toEntity() }
            }
            .guardStream(OperationType.LIST, path, onError)
    }

    suspend fun ensureSeeded(): Result<Unit> {
        if (!isOwnerWorkspace) return Result.success(Unit)
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "users/$uid/config/$CONFIG_DOC_ID"
        return try {
            val snap = configDoc(uid).get().await()
            if (snap.exists()) return Result.success(Unit)

            val now = System.currentTimeMillis()
            val dayMs = 24L * 60L * 60L * 1000L
            val displayName = auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "Raghavendra Rao"
            val batch = db.batch()

            batch.set(
                configDoc(uid),
                mapOf(
                    "userId" to uid,
                    "ownerName" to displayName,
                    "ownerMobile" to "",
                    "otpVerified" to false,
                    "restaurantName" to "Dakshin Spice House",
                    "restaurantAddress" to "42 MG Road, Indiranagar, Bengaluru 560038",
                    "totalTables" to 12,
                    "upiId" to "dakshin.spice@okaxis",
                    "bankAccountHolder" to "Dakshin Spice Hospitality LLP",
                    "bankName" to "Axis Bank",
                    "bankAccountLast4" to "4829",
                    "bankIfsc" to "UTIB0000142",
                    "fssaiNumber" to "11223344556677",
                    "fssaiVerified" to true,
                    "gstNumber" to "29AAACD1234F1Z5",
                    "gstRatePercent" to 5.0,
                    "lastMenuChangeMonth" to "",
                    "lastMenuChangeAction" to "No menu changes yet this month",
                    "lastMenuChangeTimestamp" to 0L,
                    "setupCompleted" to true,
                    "subscriptionPlan" to SubscriptionPlan.MONTHLY.name,
                    "subscriptionStartMillis" to (now - 26L * dayMs),
                    "subscriptionExpiryMillis" to (now + 4L * dayMs),
                    "subscriptionAutoRenew" to true,
                    "lastSubscriptionRef" to "SUB-634190881245",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            val seedMenu = listOf(
                Triple("item_dosa", "Ghee Roast Masala Dosa", mapOf(
                    "userId" to uid,
                    "name" to "Ghee Roast Masala Dosa",
                    "description" to "Crisp fermented crepe roasted in cultured ghee, stuffed with tempered potato masala, served with sambar & twin chutneys.",
                    "category" to "Tiffin",
                    "priceRupees" to 180.0,
                    "veg" to true,
                    "imageKey" to "dosa",
                    "spiceLevel" to 2,
                    "prepMinutes" to 12,
                    "ratingSum" to 49.0,
                    "ratingCount" to 10,
                    "available" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )),
                Triple("item_biryani", "Hyderabadi Dum Biryani", mapOf(
                    "userId" to uid,
                    "name" to "Hyderabadi Dum Biryani",
                    "description" to "Slow-cooked copper handi basmati rice layered with saffron, mint, caramelized onions, and spiced roasted vegetables or chicken.",
                    "category" to "Mains",
                    "priceRupees" to 340.0,
                    "veg" to false,
                    "imageKey" to "biryani",
                    "spiceLevel" to 3,
                    "prepMinutes" to 22,
                    "ratingSum" to 42.0,
                    "ratingCount" to 9,
                    "available" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )),
                Triple("item_coffee", "Madras Filter Coffee", mapOf(
                    "userId" to uid,
                    "name" to "Madras Filter Coffee",
                    "description" to "Single-estate Chikmagalur decoction frothed high in a gleaming brass davara tumbler.",
                    "category" to "Beverages",
                    "priceRupees" to 75.0,
                    "veg" to true,
                    "imageKey" to "coffee",
                    "spiceLevel" to 1,
                    "prepMinutes" to 5,
                    "ratingSum" to 38.0,
                    "ratingCount" to 8,
                    "available" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )),
                Triple("item_thali", "Royal South Indian Thali", mapOf(
                    "userId" to uid,
                    "name" to "Royal South Indian Thali",
                    "description" to "Curated brass platter with mini masala dosa, idli, sambar, seasonal poriyal, rasam, curd, papad, and payasam.",
                    "category" to "Mains",
                    "priceRupees" to 420.0,
                    "veg" to true,
                    "imageKey" to "thali",
                    "spiceLevel" to 2,
                    "prepMinutes" to 18,
                    "ratingSum" to 37.6,
                    "ratingCount" to 8,
                    "available" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )),
                Triple("item_bonda", "Mysore Bonda & Chutney", mapOf(
                    "userId" to uid,
                    "name" to "Mysore Bonda & Chutney",
                    "description" to "Golden crisp lentil fritters spiced with curry leaves and crushed black pepper.",
                    "category" to "Tiffin",
                    "priceRupees" to 130.0,
                    "veg" to true,
                    "imageKey" to "dosa",
                    "spiceLevel" to 2,
                    "prepMinutes" to 10,
                    "ratingSum" to 22.0,
                    "ratingCount" to 5,
                    "available" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )),
                Triple("item_payasam", "Elaneer Payasam", mapOf(
                    "userId" to uid,
                    "name" to "Elaneer Payasam",
                    "description" to "Chilled tender coconut milk pudding finished with toasted cashews and green cardamom.",
                    "category" to "Desserts",
                    "priceRupees" to 160.0,
                    "veg" to true,
                    "imageKey" to "coffee",
                    "spiceLevel" to 1,
                    "prepMinutes" to 6,
                    "ratingSum" to 28.2,
                    "ratingCount" to 6,
                    "available" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )),
            )
            seedMenu.forEach { (id, _, data) ->
                batch.set(menuCol(uid).document(id), data)
            }

            val seedOrders = listOf(
                "ord_1041" to mapOf(
                    "userId" to uid,
                    "orderCode" to "ANN-1041",
                    "tableNumber" to 4,
                    "customerName" to "Ananya K.",
                    "itemsSummary" to "2x Ghee Roast Masala Dosa, 2x Madras Filter Coffee",
                    "itemsEncoded" to encodeLineItems(
                        listOf(
                            OrderedLineItem("item_dosa", "Ghee Roast Masala Dosa", 2, 180.0),
                            OrderedLineItem("item_coffee", "Madras Filter Coffee", 2, 75.0),
                        )
                    ),
                    "subtotal" to 510.0,
                    "gstAmount" to 25.5,
                    "totalAmount" to 535.5,
                    "paymentMethod" to PaymentMethod.GPAY_UPI.name,
                    "utrReference" to "634589120477",
                    "claimedAmount" to 535.5,
                    "paymentStatus" to PaymentStatus.PENDING_VERIFICATION.name,
                    "orderStatus" to OrderStatus.AWAITING_BILLER.name,
                    "fraudRiskScore" to 10,
                    "fraudFlags" to "",
                    "aiAnalysisSummary" to "Valid 12-digit UTR format, exact payable amount match, normal table cadence.",
                    "chefMessage" to "",
                    "billerNote" to "",
                    "chefAlertAcknowledged" to false,
                    "rated" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
                "ord_1042" to mapOf(
                    "userId" to uid,
                    "orderCode" to "ANN-1042",
                    "tableNumber" to 7,
                    "customerName" to "Guest T7",
                    "itemsSummary" to "8x Hyderabadi Dum Biryani",
                    "itemsEncoded" to encodeLineItems(
                        listOf(OrderedLineItem("item_biryani", "Hyderabadi Dum Biryani", 8, 340.0))
                    ),
                    "subtotal" to 2720.0,
                    "gstAmount" to 136.0,
                    "totalAmount" to 2856.0,
                    "paymentMethod" to PaymentMethod.UPI.name,
                    "utrReference" to "FAKE9900",
                    "claimedAmount" to 285.6,
                    "paymentStatus" to PaymentStatus.PENDING_VERIFICATION.name,
                    "orderStatus" to OrderStatus.AWAITING_BILLER.name,
                    "fraudRiskScore" to 88,
                    "fraudFlags" to "Malformed UTR reference|Claimed payment ₹285.60 < Bill ₹2856.00|Unusually large single-item quantity (8)",
                    "aiAnalysisSummary" to "High prank/fake payment risk. Hold at Biller counter until bank credit is confirmed.",
                    "chefMessage" to "",
                    "billerNote" to "",
                    "chefAlertAcknowledged" to false,
                    "rated" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
                "ord_1040" to mapOf(
                    "userId" to uid,
                    "orderCode" to "ANN-1040",
                    "tableNumber" to 2,
                    "customerName" to "Karthik M.",
                    "itemsSummary" to "1x Royal South Indian Thali, 1x Madras Filter Coffee",
                    "itemsEncoded" to encodeLineItems(
                        listOf(
                            OrderedLineItem("item_thali", "Royal South Indian Thali", 1, 420.0),
                            OrderedLineItem("item_coffee", "Madras Filter Coffee", 1, 75.0),
                        )
                    ),
                    "subtotal" to 495.0,
                    "gstAmount" to 24.75,
                    "totalAmount" to 519.75,
                    "paymentMethod" to PaymentMethod.PHONEPE_UPI.name,
                    "utrReference" to "634589004218",
                    "claimedAmount" to 519.75,
                    "paymentStatus" to PaymentStatus.VERIFIED.name,
                    "orderStatus" to OrderStatus.SENT_TO_CHEF.name,
                    "fraudRiskScore" to 8,
                    "fraudFlags" to "",
                    "aiAnalysisSummary" to "Verified UTR & amount matched by biller.",
                    "chefMessage" to "",
                    "billerNote" to "UTR matched on Axis merchant feed.",
                    "chefAlertAcknowledged" to false,
                    "rated" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
                "ord_1039" to mapOf(
                    "userId" to uid,
                    "orderCode" to "ANN-1039",
                    "tableNumber" to 1,
                    "customerName" to "Priya N.",
                    "itemsSummary" to "1x Hyderabadi Dum Biryani, 1x Elaneer Payasam",
                    "itemsEncoded" to encodeLineItems(
                        listOf(
                            OrderedLineItem("item_biryani", "Hyderabadi Dum Biryani", 1, 340.0),
                            OrderedLineItem("item_payasam", "Elaneer Payasam", 1, 160.0),
                        )
                    ),
                    "subtotal" to 500.0,
                    "gstAmount" to 25.0,
                    "totalAmount" to 525.0,
                    "paymentMethod" to PaymentMethod.PAYTM_UPI.name,
                    "utrReference" to "634588773190",
                    "claimedAmount" to 525.0,
                    "paymentStatus" to PaymentStatus.VERIFIED.name,
                    "orderStatus" to OrderStatus.READY.name,
                    "fraudRiskScore" to 5,
                    "fraudFlags" to "",
                    "aiAnalysisSummary" to "Payment verified cleanly.",
                    "chefMessage" to "Hot copper handi biryani & chilled payasam are ready for Table 1! Enjoy your meal.",
                    "billerNote" to "Cleared cleanly",
                    "chefAlertAcknowledged" to true,
                    "rated" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            seedOrders.forEach { (id, data) ->
                batch.set(ordersCol(uid).document(id), data)
            }

            batch.set(
                notifsCol(uid).document("notif_1039"),
                mapOf(
                    "userId" to uid,
                    "orderId" to "ord_1039",
                    "orderCode" to "ANN-1039",
                    "tableNumber" to 1,
                    "title" to "Order ANN-1039 is Ready!",
                    "message" to "Hot copper handi biryani & chilled payasam are ready for Table 1! Enjoy your meal.",
                    "readFlag" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )

            batch.set(
                ownerAlertsCol(uid).document("alert_initial_expiry"),
                mapOf(
                    "userId" to uid,
                    "title" to "Monthly Subscription Expiring in 4 Days",
                    "message" to "Owner-only notice: Your ThaliDesk Monthly Plan (₹999/mo) expires in 4 days. Renew monthly or upgrade to the 3-Month Package (₹2,499) to keep ordering active.",
                    "severity" to "WARNING",
                    "readFlag" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )

            batch.set(
                paymentsCol(uid).document("pay_initial"),
                mapOf(
                    "userId" to uid,
                    "planName" to "Monthly Plan",
                    "durationDays" to 30,
                    "amountRupees" to 999.0,
                    "gstRupees" to 179.82,
                    "totalRupees" to 1178.82,
                    "referenceId" to "SUB-634190881245",
                    "ownerName" to displayName,
                    "periodEndMillis" to (now + 4L * dayMs),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )

            batch.commit().await()
            Log.d(TAG, "Seeded initial ThaliDesk cloud workspace for uid=$uid")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(handleFirestoreError(e, OperationType.WRITE, path), e))
        }
    }

    suspend fun placeCustomerOrder(
        tableNumber: Int,
        customerName: String,
        cart: List<CartEntry>,
        paymentMethod: PaymentMethod,
        utrReference: String,
        claimedAmount: Double,
        gstRatePercent: Double,
        existingOrders: List<OrderEntity>,
    ): Result<OrderEntity> {
        val uid = activeRestaurantIdOrNull() ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "users/$uid/orders"
        return try {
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
            val duplicateCount = if (cleanedUtr.isNotEmpty()) {
                existingOrders.count { it.utrReference.equals(cleanedUtr, ignoreCase = true) }
            } else 0
            val recentCount = existingOrders.count {
                it.tableNumber == tableNumber && it.createdAt >= now - 5 * 60_000L
            }

            // Live Gemini AI Logic fraud analysis (surfaces real errors if AI/App Check fails)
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
            val docRef = ordersCol(uid).document()
            val safeCustomerName = customerName.trim().ifBlank { "Guest T$tableNumber" }.take(120)

            val data = mapOf(
                "userId" to uid,
                "orderCode" to orderCode,
                "tableNumber" to tableNumber.coerceIn(1, 200),
                "customerName" to safeCustomerName,
                "itemsSummary" to summary.take(1000),
                "itemsEncoded" to encoded.take(4000),
                "subtotal" to subtotal.coerceAtLeast(0.0),
                "gstAmount" to gstAmount.coerceAtLeast(0.0),
                "totalAmount" to totalAmount.coerceAtLeast(0.0),
                "paymentMethod" to paymentMethod.name,
                "utrReference" to cleanedUtr.take(64),
                "claimedAmount" to claimedAmount.coerceAtLeast(0.0),
                "paymentStatus" to PaymentStatus.PENDING_VERIFICATION.name,
                "orderStatus" to OrderStatus.AWAITING_BILLER.name,
                "fraudRiskScore" to risk.riskScore.coerceIn(0, 100),
                "fraudFlags" to risk.flags.joinToString("|").take(1500),
                "aiAnalysisSummary" to risk.aiSummary.take(1500),
                "chefMessage" to "",
                "billerNote" to "",
                "chefAlertAcknowledged" to false,
                "rated" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(data).await()

            Result.success(
                OrderEntity(
                    id = docRef.id,
                    orderCode = orderCode,
                    tableNumber = tableNumber.coerceIn(1, 200),
                    customerName = safeCustomerName,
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
                    fraudRiskScore = risk.riskScore.coerceIn(0, 100),
                    fraudFlags = risk.flags.joinToString("|"),
                    aiAnalysisSummary = risk.aiSummary,
                    createdAt = now,
                    updatedAt = now,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "placeCustomerOrder failed", e)
            val msg = if (e.message?.contains("App Check", ignoreCase = true) == true ||
                e.message?.contains("403") == true
            ) {
                "AI verification failed: ${e.localizedMessage ?: "App Check error"}"
            } else {
                handleFirestoreError(e, OperationType.CREATE, path)
            }
            Result.failure(IllegalStateException(msg, e))
        }
    }

    suspend fun billerConfirmOrder(order: OrderEntity, note: String): Result<Unit> {
        val uid = activeRestaurantIdOrNull() ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "users/$uid/orders/${order.id}"
        return try {
            val batch = db.batch()
            batch.update(
                ordersCol(uid).document(order.id),
                mapOf(
                    "paymentStatus" to PaymentStatus.VERIFIED.name,
                    "orderStatus" to OrderStatus.SENT_TO_CHEF.name,
                    "billerNote" to note.trim().ifBlank { "Payment confirmed by Biller" }.take(600),
                    "chefAlertAcknowledged" to false,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                notifsCol(uid).document(),
                mapOf(
                    "userId" to uid,
                    "orderId" to order.id,
                    "orderCode" to order.orderCode,
                    "tableNumber" to order.tableNumber,
                    "title" to "Payment Verified (${order.orderCode})",
                    "message" to "Your bill of ${SecurityValidators.formatRupees(order.totalAmount)} is verified and sent to the Chef!",
                    "readFlag" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun billerRejectFakeOrPrank(order: OrderEntity, isPrank: Boolean, note: String): Result<Unit> {
        val uid = activeRestaurantIdOrNull() ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "users/$uid/orders/${order.id}"
        return try {
            val reason = note.trim().ifBlank {
                if (isPrank) "Flagged as prank order by Biller" else "Fake or unreceived payment rejected"
            }.take(600)
            val batch = db.batch()
            batch.update(
                ordersCol(uid).document(order.id),
                mapOf(
                    "paymentStatus" to PaymentStatus.REJECTED_FAKE.name,
                    "orderStatus" to if (isPrank) OrderStatus.FLAGGED_PRANK.name else OrderStatus.CANCELLED.name,
                    "billerNote" to reason,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                notifsCol(uid).document(),
                mapOf(
                    "userId" to uid,
                    "orderId" to order.id,
                    "orderCode" to order.orderCode,
                    "tableNumber" to order.tableNumber,
                    "title" to "Action Needed on ${order.orderCode}",
                    "message" to "$reason. Please visit the billing counter for assistance.".take(800),
                    "readFlag" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun chefStartCooking(order: OrderEntity): Result<Unit> {
        val uid = activeRestaurantIdOrNull() ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "users/$uid/orders/${order.id}"
        return try {
            ordersCol(uid).document(order.id).update(
                mapOf(
                    "orderStatus" to OrderStatus.COOKING.name,
                    "chefAlertAcknowledged" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun chefAcknowledgeAlert(orderId: String): Result<Unit> {
        val uid = activeRestaurantIdOrNull() ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "users/$uid/orders/$orderId"
        return try {
            ordersCol(uid).document(orderId).update(
                mapOf(
                    "chefAlertAcknowledged" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun chefMarkReadyAndNotify(order: OrderEntity, message: String): Result<CustomerNotificationEntity> {
        val uid = activeRestaurantIdOrNull() ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "users/$uid/orders/${order.id}"
        return try {
            val finalMsg = message.trim().ifBlank {
                "Your order is ready! Please collect at the pass or it will arrive at Table ${order.tableNumber}."
            }.take(600)
            val title = "Your order ${order.orderCode} is Ready!"
            val notifRef = notifsCol(uid).document()
            val batch = db.batch()
            batch.update(
                ordersCol(uid).document(order.id),
                mapOf(
                    "orderStatus" to OrderStatus.READY.name,
                    "chefMessage" to finalMsg,
                    "chefAlertAcknowledged" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                notifRef,
                mapOf(
                    "userId" to uid,
                    "orderId" to order.id,
                    "orderCode" to order.orderCode,
                    "tableNumber" to order.tableNumber,
                    "title" to title,
                    "message" to finalMsg,
                    "readFlag" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(
                CustomerNotificationEntity(
                    id = notifRef.id,
                    orderId = order.id,
                    orderCode = order.orderCode,
                    tableNumber = order.tableNumber,
                    title = title,
                    message = finalMsg,
                    readFlag = false,
                    createdAt = System.currentTimeMillis(),
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun markOrderServed(order: OrderEntity): Result<Unit> {
        val uid = activeRestaurantIdOrNull() ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "users/$uid/orders/${order.id}"
        return try {
            ordersCol(uid).document(order.id).update(
                mapOf(
                    "orderStatus" to OrderStatus.SERVED.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun markNotificationsRead(): Result<Unit> {
        val uid = activeRestaurantIdOrNull() ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "users/$uid/notifications"
        return try {
            val unread = notifsCol(uid).whereEqualTo("readFlag", false).get().await()
            if (unread.isEmpty) return Result.success(Unit)
            val batch = db.batch()
            unread.documents.forEach { doc ->
                batch.update(doc.reference, mapOf("readFlag" to true))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun updateOwnerPhoneVerified(mobile10Digits: String): Result<Unit> {
        if (!isOwnerWorkspace) return Result.failure(IllegalStateException("Only the restaurant owner can update phone verification."))
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "users/$uid/config/$CONFIG_DOC_ID"
        return try {
            val digits = mobile10Digits.filter { it.isDigit() }.takeLast(10)
            configDoc(uid).update(
                mapOf(
                    "ownerMobile" to digits,
                    "otpVerified" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun submitDishRating(
        orderId: String,
        menuItemId: String,
        dishName: String,
        tableNumber: Int,
        stars: Int,
        comment: String,
    ): Result<Unit> {
        val uid = activeRestaurantIdOrNull() ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "users/$uid/ratings"
        return try {
            val clampedStars = stars.coerceIn(1, 5)
            val batch = db.batch()
            batch.set(
                ratingsCol(uid).document(),
                mapOf(
                    "userId" to uid,
                    "orderId" to orderId.take(128),
                    "menuItemId" to menuItemId.take(128),
                    "dishName" to dishName.trim().ifBlank { "Dish" }.take(120),
                    "tableNumber" to tableNumber.coerceIn(1, 200),
                    "stars" to clampedStars,
                    "comment" to comment.trim().take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            if (menuItemId.isNotBlank()) {
                val menuRef = menuCol(uid).document(menuItemId)
                if (menuRef.get().await().exists()) {
                    batch.update(
                        menuRef,
                        mapOf(
                            "ratingSum" to FieldValue.increment(clampedStars.toDouble()),
                            "ratingCount" to FieldValue.increment(1L),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }
            if (orderId.isNotBlank()) {
                val orderRef = ordersCol(uid).document(orderId)
                if (orderRef.get().await().exists()) {
                    batch.update(
                        orderRef,
                        mapOf(
                            "rated" to true,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(handleFirestoreError(e, OperationType.CREATE, path), e))
        }
    }

    suspend fun saveOwnerSetup(config: RestaurantConfigEntity): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "users/$uid/config/$CONFIG_DOC_ID"
        return try {
            val snap = configDoc(uid).get().await()
            val fields = mutableMapOf<String, Any>(
                "ownerName" to config.ownerName.trim().take(120),
                "ownerMobile" to config.ownerMobile.trim().take(20),
                "otpVerified" to config.otpVerified,
                "restaurantName" to config.restaurantName.trim().take(160),
                "restaurantAddress" to config.restaurantAddress.trim().take(400),
                "totalTables" to config.totalTables.coerceIn(1, 100),
                "upiId" to config.upiId.trim().take(160),
                "bankAccountHolder" to config.bankAccountHolder.trim().take(160),
                "bankName" to config.bankName.trim().take(120),
                "bankAccountLast4" to config.bankAccountLast4.trim().take(8),
                "bankIfsc" to config.bankIfsc.trim().take(20),
                "fssaiNumber" to config.fssaiNumber.trim().take(24),
                "fssaiVerified" to config.fssaiVerified,
                "gstNumber" to config.gstNumber.trim().take(24),
                "gstRatePercent" to config.gstRatePercent.coerceIn(0.0, 28.0),
                "lastMenuChangeMonth" to config.lastMenuChangeMonth.take(16),
                "lastMenuChangeAction" to config.lastMenuChangeAction.take(300),
                "lastMenuChangeTimestamp" to config.lastMenuChangeTimestamp.coerceAtLeast(0L),
                "setupCompleted" to true,
                "subscriptionPlan" to SubscriptionPlan.fromStored(config.subscriptionPlan).name,
                "subscriptionStartMillis" to config.subscriptionStartMillis.coerceAtLeast(0L),
                "subscriptionExpiryMillis" to config.subscriptionExpiryMillis.coerceAtLeast(0L),
                "subscriptionAutoRenew" to config.subscriptionAutoRenew,
                "lastSubscriptionRef" to config.lastSubscriptionRef.take(80),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (snap.exists()) {
                configDoc(uid).update(fields).await()
            } else {
                fields["userId"] = uid
                fields["createdAt"] = FieldValue.serverTimestamp()
                configDoc(uid).set(fields).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(handleFirestoreError(e, OperationType.WRITE, path), e))
        }
    }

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
        val uid = auth.currentUser?.uid ?: return MonthlyMenuResult.Error("Sign in with Google first.")
        val path = "users/$uid/menuItems"
        return try {
            val configSnap = configDoc(uid).get().await()
            val config = configSnap.toObject(RestaurantConfigDoc::class.java, estimate)
                ?: return MonthlyMenuResult.Error("Complete restaurant setup first.")
            val lock = SecurityValidators.computeMonthlyMenuLockState(
                config.lastMenuChangeMonth,
                config.lastMenuChangeAction,
            )
            if (!lock.canModifyThisMonth) {
                return MonthlyMenuResult.Locked(lock.nextWindowDateLabel, lock.lastActionSummary)
            }
            val trimmedName = name.trim().take(120)
            if (trimmedName.isBlank() || priceRupees <= 0.0) {
                return MonthlyMenuResult.Error("Enter a valid dish name and positive price.")
            }
            val now = System.currentTimeMillis()
            val action = "Added \"$trimmedName\" (${SecurityValidators.formatRupees(priceRupees)})"
            val batch = db.batch()
            batch.set(
                menuCol(uid).document(),
                mapOf(
                    "userId" to uid,
                    "name" to trimmedName,
                    "description" to description.trim().ifBlank { "Chef's freshly added monthly specialty." }.take(500),
                    "category" to category.take(60),
                    "priceRupees" to priceRupees.coerceAtMost(100000.0),
                    "veg" to veg,
                    "imageKey" to imageKey.take(40),
                    "spiceLevel" to spiceLevel.coerceIn(1, 5),
                    "prepMinutes" to prepMinutes.coerceIn(1, 240),
                    "ratingSum" to 0.0,
                    "ratingCount" to 0,
                    "available" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.update(
                configDoc(uid),
                mapOf(
                    "lastMenuChangeMonth" to lock.currentMonthKey,
                    "lastMenuChangeAction" to action.take(300),
                    "lastMenuChangeTimestamp" to now,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                logsCol(uid).document(),
                mapOf(
                    "userId" to uid,
                    "monthKey" to lock.currentMonthKey,
                    "actionType" to "ADDED",
                    "itemName" to trimmedName,
                    "priceRupees" to priceRupees,
                    "ownerName" to config.ownerName.take(120),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            MonthlyMenuResult.Success("$action. Monthly edit slot used until ${lock.nextWindowDateLabel}.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            MonthlyMenuResult.Error(handleFirestoreError(e, OperationType.WRITE, path))
        }
    }

    suspend fun removeMenuItemMonthlyOnce(item: MenuItemEntity): MonthlyMenuResult {
        val uid = auth.currentUser?.uid ?: return MonthlyMenuResult.Error("Sign in with Google first.")
        val path = "users/$uid/menuItems/${item.id}"
        return try {
            val configSnap = configDoc(uid).get().await()
            val config = configSnap.toObject(RestaurantConfigDoc::class.java, estimate)
                ?: return MonthlyMenuResult.Error("Complete restaurant setup first.")
            val lock = SecurityValidators.computeMonthlyMenuLockState(
                config.lastMenuChangeMonth,
                config.lastMenuChangeAction,
            )
            if (!lock.canModifyThisMonth) {
                return MonthlyMenuResult.Locked(lock.nextWindowDateLabel, lock.lastActionSummary)
            }
            val now = System.currentTimeMillis()
            val action = "Removed \"${item.name}\" (${SecurityValidators.formatRupees(item.priceRupees)})"
            val batch = db.batch()
            batch.delete(menuCol(uid).document(item.id))
            batch.update(
                configDoc(uid),
                mapOf(
                    "lastMenuChangeMonth" to lock.currentMonthKey,
                    "lastMenuChangeAction" to action.take(300),
                    "lastMenuChangeTimestamp" to now,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.set(
                logsCol(uid).document(),
                mapOf(
                    "userId" to uid,
                    "monthKey" to lock.currentMonthKey,
                    "actionType" to "REMOVED",
                    "itemName" to item.name.take(120),
                    "priceRupees" to item.priceRupees.coerceAtLeast(0.0),
                    "ownerName" to config.ownerName.take(120),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            MonthlyMenuResult.Success("$action. Monthly edit slot used until ${lock.nextWindowDateLabel}.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            MonthlyMenuResult.Error(handleFirestoreError(e, OperationType.DELETE, path))
        }
    }

    suspend fun toggleMenuItemAvailability(itemId: String, available: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "users/$uid/menuItems/$itemId"
        return try {
            menuCol(uid).document(itemId).update(
                mapOf(
                    "available" to available,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun draftChefReadyMessage(order: OrderEntity): Result<String> {
        return try {
            Result.success(aiRepository.draftReadyMessage(order.tableNumber, order.itemsSummary, "Head Chef"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "draftChefReadyMessage failed", e)
            Result.failure(e)
        }
    }

    suspend fun ownerSubscribeOrRenew(
        plan: SubscriptionPlan,
        paymentReference: String,
        autoRenew: Boolean,
        purchaseTimeMillis: Long? = null,
    ): Result<OwnerSubscriptionAlertEntity> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "users/$uid/subscriptionPayments"
        return try {
            val now = System.currentTimeMillis()
            val dayMs = 24L * 60L * 60L * 1000L
            val config = configDoc(uid).get().await().toObject(RestaurantConfigDoc::class.java, estimate)
            val newExpiry = if (purchaseTimeMillis != null && purchaseTimeMillis > 0L) {
                purchaseTimeMillis + plan.durationDays.toLong() * dayMs
            } else {
                val baseStart = if (config != null && config.subscriptionExpiryMillis > now) {
                    config.subscriptionExpiryMillis
                } else {
                    now
                }
                baseStart + plan.durationDays.toLong() * dayMs
            }
            val startMillis = purchaseTimeMillis?.takeIf { it > 0L } ?: now
            val ref = paymentReference.trim().ifBlank { "GP-${Random.nextLong(100000000000L, 999999999999L)}" }.take(80)
            val gst = plan.priceRupees * 0.18
            val total = plan.priceRupees + gst
            val ownerName = config?.ownerName?.take(120) ?: "Restaurant Owner"

            val unreadAlerts = ownerAlertsCol(uid).whereEqualTo("readFlag", false).get().await()
            val alertRef = ownerAlertsCol(uid).document()
            val alertTitle = "${plan.title} Verified via Google Play"
            val alertMessage = "Owner-only confirmation: ${plan.title} (${plan.billingLabel}, auto-renew ${if (autoRenew) "ON" else "OFF"}) synced with Google Play. Order ID: $ref."

            val batch = db.batch()
            if (config != null) {
                batch.update(
                    configDoc(uid),
                    mapOf(
                        "subscriptionPlan" to plan.name,
                        "subscriptionStartMillis" to startMillis,
                        "subscriptionExpiryMillis" to newExpiry,
                        "subscriptionAutoRenew" to autoRenew,
                        "lastSubscriptionRef" to ref,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                batch.set(
                    paymentsCol(uid).document(),
                    mapOf(
                        "userId" to uid,
                        "planName" to plan.title,
                        "durationDays" to plan.durationDays,
                        "amountRupees" to plan.priceRupees,
                        "gstRupees" to gst,
                        "totalRupees" to total,
                        "referenceId" to ref,
                        "ownerName" to ownerName,
                        "periodEndMillis" to newExpiry,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            unreadAlerts.documents.forEach { doc ->
                batch.update(doc.reference, mapOf("readFlag" to true))
            }
            batch.set(
                alertRef,
                mapOf(
                    "userId" to uid,
                    "title" to alertTitle,
                    "message" to alertMessage.take(1000),
                    "severity" to "INFO",
                    "readFlag" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()

            Result.success(
                OwnerSubscriptionAlertEntity(
                    id = alertRef.id,
                    title = alertTitle,
                    message = alertMessage,
                    severity = "INFO",
                    readFlag = false,
                    createdAt = now,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(handleFirestoreError(e, OperationType.WRITE, path), e))
        }
    }

    suspend fun ownerToggleAutoRenew(enabled: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "users/$uid/config/$CONFIG_DOC_ID"
        return try {
            configDoc(uid).update(
                mapOf(
                    "subscriptionAutoRenew" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }

    suspend fun ownerSimulateExpiryAlert(daysLeft: Int): Result<OwnerSubscriptionAlertEntity> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "users/$uid/ownerAlerts"
        return try {
            val now = System.currentTimeMillis()
            val dayMs = 24L * 60L * 60L * 1000L
            val config = configDoc(uid).get().await().toObject(RestaurantConfigDoc::class.java, estimate)
            val newExpiry = if (daysLeft <= 0) now - 60_000L else now + daysLeft.toLong() * dayMs
            val plan = SubscriptionPlan.fromStored(config?.subscriptionPlan)

            val alertRef = ownerAlertsCol(uid).document()
            val title = if (daysLeft <= 0) {
                "Subscription Expired — Renewal Required"
            } else {
                "Subscription Expiring in $daysLeft Days"
            }
            val message = if (daysLeft <= 0) {
                "Owner-only alert: Your ${plan.title} has expired. Renew with the Monthly Plan (₹999) or 3-Month Package (₹2,499) to prevent service interruption."
            } else {
                "Owner-only reminder: Your ${plan.title} ends in $daysLeft days. Only the restaurant owner receives this alert."
            }
            val severity = if (daysLeft <= 0) "EXPIRED" else "WARNING"

            val batch = db.batch()
            if (config != null) {
                batch.update(
                    configDoc(uid),
                    mapOf(
                        "subscriptionExpiryMillis" to newExpiry,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.set(
                alertRef,
                mapOf(
                    "userId" to uid,
                    "title" to title,
                    "message" to message,
                    "severity" to severity,
                    "readFlag" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(
                OwnerSubscriptionAlertEntity(
                    id = alertRef.id,
                    title = title,
                    message = message,
                    severity = severity,
                    readFlag = false,
                    createdAt = now,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(handleFirestoreError(e, OperationType.WRITE, path), e))
        }
    }

    suspend fun ownerMarkSubscriptionAlertsRead(): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in."))
        val path = "users/$uid/ownerAlerts"
        return try {
            val unread = ownerAlertsCol(uid).whereEqualTo("readFlag", false).get().await()
            if (unread.isEmpty) return Result.success(Unit)
            val batch = db.batch()
            unread.documents.forEach { doc ->
                batch.update(doc.reference, mapOf("readFlag" to true))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(handleFirestoreError(e, OperationType.UPDATE, path), e))
        }
    }
}
