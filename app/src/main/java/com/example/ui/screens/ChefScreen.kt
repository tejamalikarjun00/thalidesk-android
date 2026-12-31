package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.local.OrderEntity
import com.example.data.model.OrderStatus
import com.example.data.model.decodeLineItems
import com.example.data.util.SecurityValidators
import com.example.ui.AnnaDashboardSnapshot
import com.example.ui.components.AiPlaceholderNotice
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CardamomDeep
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.VerifiedContainer
import com.example.ui.theme.VerifiedEmerald
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChefScreen(
    snapshot: AnnaDashboardSnapshot,
    aiNoticeText: String,
    onBackToHub: () -> Unit,
    onAcknowledgeAlert: (String) -> Unit,
    onStartCooking: (OrderEntity) -> Unit,
    onDraftReadyMessage: suspend (OrderEntity) -> String,
    onSendReadyNotification: (OrderEntity, String) -> Unit,
    onMarkServed: (OrderEntity) -> Unit,
) {
    BackHandler { onBackToHub() }

    var selectedTab by remember { mutableIntStateOf(0) }
    var orderToNotify by remember { mutableStateOf<OrderEntity?>(null) }

    val activeQueue = snapshot.chefQueueOrders
    val unacked = snapshot.unacknowledgedChefAlerts
    val cookingCount = activeQueue.count { it.orderStatus == OrderStatus.COOKING.name }
    val readyOrServed = remember(snapshot.orders) {
        snapshot.orders.filter {
            it.orderStatus == OrderStatus.READY.name || it.orderStatus == OrderStatus.SERVED.name
        }
    }

    val pulse = rememberInfiniteTransition(label = "chef_alert_pulse")
    val alertColor by pulse.animateColor(
        initialValue = SaffronPrimary,
        targetValue = Color(0xFFA63A05),
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "chef_alert_color",
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Chef Kitchen Board", style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Text(
                            text = "${snapshot.config?.restaurantName ?: "Dakshin Spice House"} · Verified Orders Only",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFD7EAE0),
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackToHub, modifier = Modifier.testTag("chef_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Switch role", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CardamomDeep),
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                windowInsets = WindowInsets.navigationBars,
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.LocalFireDepartment, contentDescription = "Active Queue") },
                    label = { Text("Active (${activeQueue.size})") },
                    modifier = Modifier.testTag("chef_tab_active"),
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.DoneAll, contentDescription = "Ready Pass") },
                    label = { Text("Ready (${readyOrServed.size})") },
                    modifier = Modifier.testTag("chef_tab_ready"),
                )
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Pulsing Instant Order Alert Banner
                if (unacked > 0) {
                    val newest = activeQueue.firstOrNull { !it.chefAlertAcknowledged }
                    item {
                        Surface(
                            color = alertColor,
                            shape = RoundedCornerShape(18.dp),
                            shadowElevation = 6.dp,
                            modifier = Modifier.fillMaxWidth().testTag("chef_instant_alert_banner"),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(color = Color.White.copy(alpha = 0.2f), shape = CircleShape) {
                                    Icon(
                                        Icons.Default.NotificationsActive,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.padding(10.dp).size(24.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "$unacked NEW VERIFIED ${if (unacked == 1) "ORDER" else "ORDERS"}!",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                    )
                                    Text(
                                        text = newest?.let { "Table ${it.tableNumber}: ${it.itemsSummary}" } ?: "Payment cleared by Biller — ready to cook.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.92f),
                                        maxLines = 2,
                                    )
                                }
                                if (newest != null) {
                                    Button(
                                        onClick = { onAcknowledgeAlert(newest.id) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = CardamomDeep),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.height(48.dp).testTag("chef_ack_alert_button"),
                                    ) {
                                        Text("Got It")
                                    }
                                }
                            }
                        }
                    }
                }

                // KPI Summary Strip
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ChefKpiCard("New Alerts", "$unacked", SaffronPrimary, Modifier.weight(1f))
                        ChefKpiCard("Cooking", "$cookingCount", BrassGold, Modifier.weight(1f))
                        ChefKpiCard("Ready Pass", "${snapshot.readyOrders.size}", VerifiedEmerald, Modifier.weight(1f))
                    }
                }

                // Security Guarantee Strip
                item {
                    Surface(
                        color = VerifiedContainer.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = VerifiedEmerald, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Prank shield active: Only Biller-verified orders appear on your kitchen screen.",
                                style = MaterialTheme.typography.bodySmall,
                                color = CardamomDeep,
                            )
                        }
                    }
                }

                val listToShow = if (selectedTab == 0) activeQueue else readyOrServed
                if (listToShow.isEmpty()) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Default.Restaurant, contentDescription = null, modifier = Modifier.size(40.dp))
                                Text(
                                    if (selectedTab == 0) "Kitchen queue is clear!" else "No completed tickets yet",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    "New orders appear instantly once verified by the Biller.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    items(listToShow, key = { it.id }) { order ->
                        ChefOrderTicketCard(
                            order = order,
                            onStartCooking = { onStartCooking(order) },
                            onOpenReadyComposer = { orderToNotify = order },
                            onMarkServed = { onMarkServed(order) },
                        )
                    }
                }

                item { AiPlaceholderNotice(text = aiNoticeText) }
            }
        }
    }

    orderToNotify?.let { target ->
        ChefReadyMessageDialog(
            order = target,
            onDraftAiMessage = { onDraftReadyMessage(target) },
            onDismiss = { orderToNotify = null },
            onSend = { customMsg ->
                orderToNotify = null
                onSendReadyNotification(target, customMsg)
            },
        )
    }
}

@Composable
private fun ChefKpiCard(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f)),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = JetBrainsMonoFont,
                    fontWeight = FontWeight.Bold,
                ),
                color = accent,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ChefOrderTicketCard(
    order: OrderEntity,
    onStartCooking: () -> Unit,
    onOpenReadyComposer: () -> Unit,
    onMarkServed: () -> Unit,
) {
    val status = runCatching { OrderStatus.valueOf(order.orderStatus) }.getOrDefault(OrderStatus.SENT_TO_CHEF)
    val lines = remember(order.itemsEncoded) { decodeLineItems(order.itemsEncoded) }
    val isNewAlert = status == OrderStatus.SENT_TO_CHEF && !order.chefAlertAcknowledged

    Card(
        modifier = Modifier.fillMaxWidth().testTag("chef_ticket_${order.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = when {
            isNewAlert -> BorderStroke(2.dp, SaffronPrimary)
            status == OrderStatus.COOKING -> BorderStroke(1.5.dp, BrassGold)
            else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        },
        elevation = CardDefaults.cardElevation(defaultElevation = if (isNewAlert) 5.dp else 2.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        color = if (isNewAlert) SaffronPrimary else CardamomDeep,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("TABLE", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                            Text(
                                order.tableNumber.toString().padStart(2, '0'),
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFont),
                                color = Color.White,
                            )
                        }
                    }
                    Column {
                        Text(
                            order.orderCode,
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFont),
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(13.dp))
                            Text(
                                "${SecurityValidators.formatTimeAgo(order.updatedAt)} · ${order.customerName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Surface(
                    color = VerifiedContainer,
                    shape = RoundedCornerShape(50),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Default.Verified, contentDescription = null, tint = VerifiedEmerald, modifier = Modifier.size(13.dp))
                        Text(
                            "PAID",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = VerifiedEmerald,
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Kitchen Itemized Checklist
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (lines.isNotEmpty()) {
                    lines.forEach { line ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text(
                                    "${line.quantity}×",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFont),
                                    color = CardamomDeep,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                            Text(line.name, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                } else {
                    Text(order.itemsSummary, style = MaterialTheme.typography.titleSmall)
                }
            }

            if (order.billerNote.isNotBlank()) {
                Text(
                    text = "Biller note: ${order.billerNote}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (order.chefMessage.isNotBlank()) {
                Surface(color = VerifiedContainer.copy(alpha = 0.6f), shape = RoundedCornerShape(10.dp)) {
                    Text(
                        text = "Sent to customer: \"${order.chefMessage}\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = CardamomDeep,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }

            // Actions by Kitchen Stage
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                when (status) {
                    OrderStatus.SENT_TO_CHEF -> {
                        Button(
                            onClick = onStartCooking,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrassGold),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("chef_start_cooking_${order.id}"),
                        ) {
                            Icon(Icons.Default.LocalFireDepartment, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Start Cooking")
                        }
                        Button(
                            onClick = onOpenReadyComposer,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VerifiedEmerald),
                            modifier = Modifier.weight(1.2f).height(48.dp).testTag("chef_ready_btn_${order.id}"),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Mark Ready")
                        }
                    }
                    OrderStatus.COOKING -> {
                        Button(
                            onClick = onOpenReadyComposer,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VerifiedEmerald),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("chef_ready_btn_${order.id}"),
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Order Ready — Notify Table ${order.tableNumber}")
                        }
                    }
                    OrderStatus.READY -> {
                        OutlinedButton(
                            onClick = onMarkServed,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("chef_mark_served_${order.id}"),
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Mark Served")
                        }
                    }
                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun ChefReadyMessageDialog(
    order: OrderEntity,
    onDraftAiMessage: suspend () -> String,
    onDismiss: () -> Unit,
    onSend: (String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var message by remember {
        mutableStateOf("Your order ${order.orderCode} is fresh and ready for Table ${order.tableNumber}!")
    }
    var isDrafting by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        // Pre-populate nicely without overwriting if edited
    }

    val quickChips = listOf(
        "Piping hot & ready now!",
        "Served with fresh chutney.",
        "Collect at pass counter.",
    )

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = VerifiedEmerald)
                    Text("Notify Table ${order.tableNumber}", style = MaterialTheme.typography.headlineSmall)
                }
                Text(
                    text = "Send a mobile notification to the customer saying their food is ready.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    quickChips.forEach { preset ->
                        FilterChip(
                            selected = message.contains(preset),
                            onClick = { message = "Table ${order.tableNumber}: $preset" },
                            label = { Text(preset) },
                        )
                    }
                }

                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Chef's Message to Customer") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth().testTag("chef_message_input"),
                )

                OutlinedButton(
                    onClick = {
                        if (isDrafting) return@OutlinedButton
                        isDrafting = true
                        scope.launch {
                            try {
                                val drafted = onDraftAiMessage()
                                if (drafted.isNotBlank()) {
                                    message = drafted
                                }
                            } finally {
                                isDrafting = false
                            }
                        }
                    },
                    enabled = !isDrafting,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("chef_draft_ai_button"),
                ) {
                    if (isDrafting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Drafting with Gemini AI...")
                    } else {
                        Text("Draft Ready Note with Gemini AI")
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = { onSend(message) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VerifiedEmerald),
                        modifier = Modifier.weight(1.4f).height(48.dp).testTag("chef_send_ready_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Send Alert")
                    }
                }
            }
        }
    }
}
