package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.MenuItemEntity
import com.example.data.local.OrderEntity
import com.example.data.model.CartEntry
import com.example.data.model.MenuCategory
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentMethod
import com.example.data.util.SecurityValidators
import com.example.ui.AnnaDashboardSnapshot
import com.example.ui.AnnaUiState
import com.example.ui.ScannerMode
import com.example.ui.components.AiPlaceholderNotice
import com.example.ui.components.BrandRasterImage
import com.example.ui.components.VegIndicator
import com.example.ui.components.drawableForImageKey
import com.example.ui.theme.AlertContainer
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CardamomDeep
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.VerifiedContainer
import com.example.ui.theme.VerifiedEmerald

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerScreen(
    uiState: AnnaUiState,
    snapshot: AnnaDashboardSnapshot,
    onBackToHub: () -> Unit,
    onOpenScanner: (ScannerMode) -> Unit,
    onSelectCategory: (MenuCategory) -> Unit,
    onIncrementCart: (String) -> Unit,
    onDecrementCart: (String) -> Unit,
    onPlaceOrder: (String, PaymentMethod, String, Double) -> Unit,
    onMarkNotificationsRead: () -> Unit,
    onOpenRatingForOrder: (OrderEntity) -> Unit,
) {
    BackHandler { onBackToHub() }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showCheckout by remember { mutableStateOf(false) }

    val cartEntries = remember(uiState.cart, snapshot.menuItems) {
        val map = snapshot.menuItems.associateBy { it.id }
        uiState.cart.mapNotNull { (id, qty) ->
            val dish = map[id] ?: return@mapNotNull null
            CartEntry(dish.id, dish.name, dish.priceRupees, dish.veg, dish.imageKey, qty)
        }
    }
    val cartCount = cartEntries.sumOf { it.quantity }
    val cartSubtotal = cartEntries.sumOf { it.unitPrice * it.quantity }
    val gstRate = snapshot.config?.gstRatePercent ?: 5.0
    val tableNumber = uiState.activeTableNumber ?: 1

    LaunchedEffect(selectedTab) {
        if (selectedTab == 2 && snapshot.unreadCustomerNotifications > 0) {
            onMarkNotificationsRead()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = snapshot.config?.restaurantName ?: "ThaliDesk",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Table ${tableNumber.toString().padStart(2, '0')} · QR Verified",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                            color = VerifiedEmerald,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackToHub, modifier = Modifier.testTag("customer_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Switch role")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { onOpenScanner(ScannerMode.ORDER_TABLE) },
                        modifier = Modifier.testTag("customer_rescan_button"),
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan table QR")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )
        },
        bottomBar = {
            Column {
                if (selectedTab == 0 && cartCount > 0) {
                    Surface(
                        color = CardamomDeep,
                        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !uiState.isSubmittingOrder) { showCheckout = true }
                            .testTag("customer_checkout_bar"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(Icons.Default.ShoppingBag, contentDescription = null, tint = BrassGold)
                                Column {
                                    Text(
                                        text = "$cartCount ${if (cartCount == 1) "item" else "items"} · ${SecurityValidators.formatRupees(cartSubtotal)}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFont),
                                        color = Color.White,
                                    )
                                    Text(
                                        text = if (uiState.isSubmittingOrder) "Verifying order with Gemini AI..." else "Plus ${gstRate}% GST · Tap to pay UPI",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFD7EAE0),
                                    )
                                }
                            }
                            Surface(
                                color = SaffronPrimary,
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text(
                                    text = "Pay Now",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    windowInsets = WindowInsets.navigationBars,
                ) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = { Icon(Icons.Default.RestaurantMenu, contentDescription = "Menu") },
                        label = { Text("Menu") },
                        modifier = Modifier.testTag("customer_tab_menu"),
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = { Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = "Orders") },
                        label = { Text("Orders") },
                        modifier = Modifier.testTag("customer_tab_orders"),
                    )
                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = {
                            BadgedBox(
                                badge = {
                                    if (snapshot.unreadCustomerNotifications > 0) {
                                        Badge(containerColor = SaffronPrimary) {
                                            Text("${snapshot.unreadCustomerNotifications}", color = Color.White)
                                        }
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Notifications, contentDescription = "Alerts")
                            }
                        },
                        label = { Text("Alerts") },
                        modifier = Modifier.testTag("customer_tab_alerts"),
                    )
                }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            when (selectedTab) {
                0 -> CustomerMenuTab(
                    uiState = uiState,
                    snapshot = snapshot,
                    onSelectCategory = onSelectCategory,
                    onIncrementCart = onIncrementCart,
                    onDecrementCart = onDecrementCart,
                    onOpenRateScanner = { onOpenScanner(ScannerMode.RATE_FOOD) },
                )
                1 -> CustomerOrdersTab(
                    orders = snapshot.orders,
                    isSubmittingOrder = uiState.isSubmittingOrder,
                    onOpenRateScanner = { onOpenScanner(ScannerMode.RATE_FOOD) },
                    onRateOrder = onOpenRatingForOrder,
                    aiNoticeText = uiState.aiNoticeText,
                )
                2 -> CustomerAlertsTab(
                    snapshot = snapshot,
                )
            }
        }
    }

    if (showCheckout && cartEntries.isNotEmpty()) {
        CheckoutPaymentDialog(
            tableNumber = tableNumber,
            upiId = snapshot.config?.upiId ?: "dakshin.spice@okaxis",
            gstRatePercent = gstRate,
            cartEntries = cartEntries,
            onDismiss = { showCheckout = false },
            onConfirmPay = { customerName, method, utr, claimedAmount ->
                showCheckout = false
                onPlaceOrder(customerName, method, utr, claimedAmount)
                selectedTab = 1
            },
        )
    }
}

@Composable
private fun CustomerMenuTab(
    uiState: AnnaUiState,
    snapshot: AnnaDashboardSnapshot,
    onSelectCategory: (MenuCategory) -> Unit,
    onIncrementCart: (String) -> Unit,
    onDecrementCart: (String) -> Unit,
    onOpenRateScanner: () -> Unit,
) {
    val spotlightId = snapshot.spotlightDish?.id
    val filteredItems = remember(snapshot.menuItems, uiState.selectedCategory) {
        if (uiState.selectedCategory == MenuCategory.ALL) snapshot.menuItems
        else snapshot.menuItems.filter { it.category.equals(uiState.selectedCategory.label, ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
            ) {
                BrandRasterImage(
                    resId = R.drawable.img_hero_thali,
                    contentDescription = "Royal South Indian Feast banner",
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(22.dp),
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                            ),
                            shape = RoundedCornerShape(22.dp),
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Surface(
                        color = BrassGold,
                        shape = RoundedCornerShape(50),
                    ) {
                        Text(
                            text = "SPOTLIGHT: ${snapshot.spotlightDish?.name ?: "Chef's Pick"}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                    Text(
                        text = "Order fresh from your table",
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                    )
                    Text(
                        text = "FSSAI ${snapshot.config?.fssaiNumber?.take(6) ?: "112233"}•• • GST Verified Menu",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                        color = Color(0xFFE6EFE9),
                    )
                }
            }
        }

        // Category Filter Row + Rate QR button
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MenuCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = uiState.selectedCategory == cat,
                        onClick = { onSelectCategory(cat) },
                        label = { Text(cat.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CardamomDeep,
                            selectedLabelColor = Color.White,
                        ),
                        modifier = Modifier.testTag("category_chip_${cat.name.lowercase()}"),
                    )
                }
                OutlinedButton(
                    onClick = onOpenRateScanner,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BrassGold),
                    modifier = Modifier.height(48.dp).testTag("menu_rate_qr_button"),
                ) {
                    Icon(Icons.Default.Star, contentDescription = null, tint = BrassGold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Rate Meal", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }

        if (filteredItems.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Default.RestaurantMenu, contentDescription = null, modifier = Modifier.size(36.dp))
                        Text("No dishes in this category yet.", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        } else {
            items(filteredItems, key = { it.id }) { dish ->
                MenuDishCard(
                    dish = dish,
                    isSpotlight = dish.id == spotlightId,
                    quantityInCart = uiState.cart[dish.id] ?: 0,
                    onIncrement = { onIncrementCart(dish.id) },
                    onDecrement = { onDecrementCart(dish.id) },
                )
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun MenuDishCard(
    dish: MenuItemEntity,
    isSpotlight: Boolean,
    quantityInCart: Int,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("dish_card_${dish.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = if (isSpotlight) BorderStroke(1.5.dp, BrassGold) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSpotlight) 4.dp else 1.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(modifier = Modifier.size(96.dp)) {
                BrandRasterImage(
                    resId = drawableForImageKey(dish.imageKey),
                    contentDescription = dish.name,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(14.dp),
                )
                if (isSpotlight) {
                    Surface(
                        color = BrassGold,
                        shape = RoundedCornerShape(bottomEnd = 10.dp, topStart = 14.dp),
                        modifier = Modifier.align(Alignment.TopStart),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = Color.White, modifier = Modifier.size(10.dp))
                            Text(
                                text = "TOP",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                            )
                        }
                    }
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    VegIndicator(isVeg = dish.veg)
                    Text(
                        text = dish.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                Text(
                    text = dish.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (dish.ratingCount > 0) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = BrassGold, modifier = Modifier.size(14.dp))
                            Text(
                                text = "${"%.1f".format(dish.averageRating)} (${dish.ratingCount})",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                        Text(
                            text = "${dish.prepMinutes} min",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = SecurityValidators.formatRupees(dish.priceRupees),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFont,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (!dish.available) {
                        Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(10.dp)) {
                            Text(
                                text = "Sold Out",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    } else if (quantityInCart == 0) {
                        Button(
                            onClick = onIncrement,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                            modifier = Modifier.height(48.dp).testTag("add_dish_${dish.id}"),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add")
                        }
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = onDecrement,
                                    modifier = Modifier.testTag("dec_dish_${dish.id}"),
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "Decrease quantity", tint = CardamomDeep)
                                }
                                Text(
                                    text = "$quantityInCart",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFont),
                                    color = CardamomDeep,
                                )
                                IconButton(
                                    onClick = onIncrement,
                                    modifier = Modifier.testTag("inc_dish_${dish.id}"),
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Increase quantity", tint = CardamomDeep)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomerOrdersTab(
    orders: List<OrderEntity>,
    isSubmittingOrder: Boolean,
    onOpenRateScanner: () -> Unit,
    onRateOrder: (OrderEntity) -> Unit,
    aiNoticeText: String,
) {
    LazyColumn(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Live Table Orders", style = MaterialTheme.typography.headlineSmall)
                OutlinedButton(
                    onClick = onOpenRateScanner,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Scan to Rate")
                }
            }
        }

        if (isSubmittingOrder) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().testTag("order_submitting_card"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Verifying payment & checking fraud risk with Gemini AI...",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }

        if (orders.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = null, modifier = Modifier.size(38.dp))
                        Text("No orders placed yet", style = MaterialTheme.typography.titleMedium)
                        Text("Browse the Menu tab to place your first table order.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        } else {
            items(orders, key = { it.id }) { order ->
                val status = runCatching { OrderStatus.valueOf(order.orderStatus) }.getOrDefault(OrderStatus.AWAITING_BILLER)
                val (badgeBg, badgeFg) = when (status) {
                    OrderStatus.READY, OrderStatus.SERVED -> VerifiedContainer to VerifiedEmerald
                    OrderStatus.FLAGGED_PRANK, OrderStatus.CANCELLED -> AlertContainer to AlertCrimson
                    OrderStatus.COOKING, OrderStatus.SENT_TO_CHEF -> MaterialTheme.colorScheme.secondaryContainer to SaffronPrimary
                    else -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = if (status == OrderStatus.READY) BorderStroke(1.5.dp, VerifiedEmerald) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "${order.orderCode} · Table ${order.tableNumber}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFont),
                                )
                                Text(
                                    text = "${SecurityValidators.formatTimeAgo(order.updatedAt)} · ${order.customerName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Surface(color = badgeBg, shape = RoundedCornerShape(50)) {
                                Text(
                                    text = status.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = badgeFg,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }

                        Text(text = order.itemsSummary, style = MaterialTheme.typography.bodyMedium)

                        // Order progress strip
                        if (status != OrderStatus.FLAGGED_PRANK && status != OrderStatus.CANCELLED) {
                            val step = when (status) {
                                OrderStatus.AWAITING_BILLER -> 1
                                OrderStatus.SENT_TO_CHEF -> 2
                                OrderStatus.COOKING -> 3
                                OrderStatus.READY, OrderStatus.SERVED -> 4
                                else -> 1
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                listOf("Biller", "Chef", "Cooking", "Ready").forEachIndexed { idx, label ->
                                    val done = idx + 1 <= step
                                    Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(5.dp)
                                                .background(
                                                    if (done) VerifiedEmerald else MaterialTheme.colorScheme.outlineVariant,
                                                    RoundedCornerShape(50),
                                                )
                                        )
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (done) VerifiedEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        if (order.chefMessage.isNotBlank()) {
                            Surface(
                                color = VerifiedContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = VerifiedEmerald, modifier = Modifier.size(18.dp))
                                    Column {
                                        Text(
                                            text = "Message from Chef",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = VerifiedEmerald,
                                        )
                                        Text(
                                            text = order.chefMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CardamomDeep,
                                        )
                                    }
                                }
                            }
                        }

                        if (status == OrderStatus.FLAGGED_PRANK || status == OrderStatus.CANCELLED) {
                            Surface(
                                color = AlertContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Default.Warning, contentDescription = null, tint = AlertCrimson, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = order.billerNote.ifBlank { "Order stopped at billing desk." },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AlertCrimson,
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Paid ${SecurityValidators.formatRupees(order.totalAmount)} · ${order.paymentMethod.replace("_", " ")}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFont),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if ((status == OrderStatus.READY || status == OrderStatus.SERVED) && !order.rated) {
                                Button(
                                    onClick = { onRateOrder(order) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BrassGold),
                                    modifier = Modifier.height(48.dp).testTag("rate_order_${order.id}"),
                                ) {
                                    Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Rate Food")
                                }
                            } else if (order.rated) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = VerifiedEmerald, modifier = Modifier.size(16.dp))
                                    Text("Rated", style = MaterialTheme.typography.labelMedium, color = VerifiedEmerald)
                                }
                            }
                        }
                    }
                }
            }
        }

        item { AiPlaceholderNotice(text = aiNoticeText) }
    }
}

@Composable
private fun CustomerAlertsTab(snapshot: AnnaDashboardSnapshot) {
    LazyColumn(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text("Order Ready Notifications", style = MaterialTheme.typography.headlineSmall)
            Text(
                text = "Instant alerts sent by the Biller and Chef straight to your table.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (snapshot.notifications.isEmpty()) {
            item {
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(36.dp))
                        Text("You're all caught up", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        } else {
            items(snapshot.notifications, key = { it.id }) { notif ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = CircleShape,
                        ) {
                            Icon(
                                Icons.Default.NotificationsActive,
                                contentDescription = null,
                                tint = SaffronPrimary,
                                modifier = Modifier.padding(10.dp).size(20.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(notif.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                Text(
                                    SecurityValidators.formatTimeAgo(notif.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = notif.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "Table ${notif.tableNumber} · ${notif.orderCode}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}
