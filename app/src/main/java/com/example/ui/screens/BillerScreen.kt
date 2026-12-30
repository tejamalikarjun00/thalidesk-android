package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.OrderEntity
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentStatus
import com.example.data.util.SecurityValidators
import com.example.ui.AnnaDashboardSnapshot
import com.example.ui.components.AiPlaceholderNotice
import com.example.ui.components.RiskBadge
import com.example.ui.theme.AlertContainer
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.CardamomDeep
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.VerifiedContainer
import com.example.ui.theme.VerifiedEmerald
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillerScreen(
    snapshot: AnnaDashboardSnapshot,
    aiNoticeText: String,
    onBackToHub: () -> Unit,
    onConfirmOrder: (OrderEntity, String) -> Unit,
    onRejectOrder: (OrderEntity, Boolean, String) -> Unit,
) {
    BackHandler { onBackToHub() }

    var filterIdx by remember { mutableIntStateOf(0) } // 0=Pending, 1=Flagged/Rejected, 2=Verified
    var highRiskConfirmTarget by remember { mutableStateOf<Pair<OrderEntity, String>?>(null) }

    val pending = snapshot.pendingBillerOrders
    val rejected = remember(snapshot.orders) {
        snapshot.orders.filter {
            it.paymentStatus == PaymentStatus.REJECTED_FAKE.name ||
                it.orderStatus == OrderStatus.FLAGGED_PRANK.name ||
                it.orderStatus == OrderStatus.CANCELLED.name
        }
    }
    val verified = remember(snapshot.orders) {
        snapshot.orders.filter { it.paymentStatus == PaymentStatus.VERIFIED.name }
    }

    val shownOrders = when (filterIdx) {
        0 -> pending
        1 -> rejected
        else -> verified
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Biller Payment Desk", style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Text(
                            text = "UPI · GST ${snapshot.config?.gstRatePercent ?: 5.0}% · Fake Payment Shield",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFFE6D6),
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackToHub, modifier = Modifier.testTag("biller_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Switch role", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF7B3807)),
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // KPI Strip
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        BillerKpiTile("Pending", "${pending.size}", SaffronPrimary, Modifier.weight(1f))
                        BillerKpiTile("High Risk", "${pending.count { it.fraudRiskScore >= 50 }}", AlertCrimson, Modifier.weight(1f))
                        BillerKpiTile(
                            "Verified ₹",
                            "${snapshot.verifiedRevenueToday.toInt()}",
                            VerifiedEmerald,
                            Modifier.weight(1.2f),
                        )
                    }
                }

                // Merchant UPI & GST Strip
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = "Merchant UPI: ${snapshot.config?.upiId ?: "dakshin.spice@okaxis"}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFont),
                                )
                                Text(
                                    text = "GSTIN: ${snapshot.config?.gstNumber ?: "29AAACD1234F1Z5"} · Bank ••••${snapshot.config?.bankAccountLast4 ?: "4829"}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(Icons.Default.Security, contentDescription = null, tint = CardamomDeep)
                        }
                    }
                }

                // Filter Chips
                item {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = filterIdx == 0,
                            onClick = { filterIdx = 0 },
                            label = { Text("Pending (${pending.size})") },
                            modifier = Modifier.testTag("biller_filter_pending"),
                        )
                        FilterChip(
                            selected = filterIdx == 1,
                            onClick = { filterIdx = 1 },
                            label = { Text("Blocked (${rejected.size})") },
                            modifier = Modifier.testTag("biller_filter_blocked"),
                        )
                        FilterChip(
                            selected = filterIdx == 2,
                            onClick = { filterIdx = 2 },
                            label = { Text("Verified (${verified.size})") },
                            modifier = Modifier.testTag("biller_filter_verified"),
                        )
                    }
                }

                item { AiPlaceholderNotice(text = aiNoticeText) }

                if (shownOrders.isEmpty()) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(36.dp))
                                Text(
                                    when (filterIdx) {
                                        0 -> "All incoming bills verified!"
                                        1 -> "No blocked prank or fake orders."
                                        else -> "No verified bills yet."
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }
                        }
                    }
                } else {
                    items(shownOrders, key = { it.id }) { order ->
                        BillerVerificationCard(
                            order = order,
                            gstRatePercent = snapshot.config?.gstRatePercent ?: 5.0,
                            onConfirm = { note ->
                                if (order.fraudRiskScore >= 50) {
                                    highRiskConfirmTarget = order to note
                                } else {
                                    onConfirmOrder(order, note)
                                }
                            },
                            onRejectFake = { note -> onRejectOrder(order, false, note) },
                            onFlagPrank = { note -> onRejectOrder(order, true, note) },
                        )
                    }
                }
            }
        }
    }

    highRiskConfirmTarget?.let { (order, note) ->
        AlertDialog(
            onDismissRequest = { highRiskConfirmTarget = null },
            icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = AlertCrimson) },
            title = { Text("High Fraud Risk (${order.fraudRiskScore}/100)") },
            text = {
                Text("This order triggered fake-payment or prank alerts. Confirm bank credit was actually received before dispatching to the Chef?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        highRiskConfirmTarget = null
                        onConfirmOrder(order, note.ifBlank { "Manually cleared after bank check" })
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlertCrimson),
                ) {
                    Text("Override & Send")
                }
            },
            dismissButton = {
                TextButton(onClick = { highRiskConfirmTarget = null }) {
                    Text("Go Back")
                }
            },
        )
    }
}

@Composable
private fun BillerKpiTile(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = JetBrainsMonoFont,
                    fontWeight = FontWeight.Bold,
                ),
                color = accent,
            )
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun BillerVerificationCard(
    order: OrderEntity,
    gstRatePercent: Double,
    onConfirm: (String) -> Unit,
    onRejectFake: (String) -> Unit,
    onFlagPrank: (String) -> Unit,
) {
    var note by remember(order.id) { mutableStateOf(order.billerNote) }
    val isPending = order.paymentStatus == PaymentStatus.PENDING_VERIFICATION.name &&
        order.orderStatus == OrderStatus.AWAITING_BILLER.name
    val flags = remember(order.fraudFlags) { order.fraudFlags.split("|").filter { it.isNotBlank() } }
    val amountMismatch = abs(order.claimedAmount - order.totalAmount) > 0.5
    val halfGst = gstRatePercent / 2.0

    Card(
        modifier = Modifier.fillMaxWidth().testTag("biller_order_card_${order.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = when {
            order.fraudRiskScore >= 50 && isPending -> BorderStroke(2.dp, AlertCrimson)
            order.paymentStatus == PaymentStatus.VERIFIED.name -> BorderStroke(1.dp, VerifiedEmerald.copy(alpha = 0.5f))
            else -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        },
        elevation = CardDefaults.cardElevation(defaultElevation = if (isPending) 3.dp else 1.dp),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        "${order.orderCode} · Table ${order.tableNumber}",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFont),
                    )
                    Text(
                        "${order.customerName} · ${SecurityValidators.formatTimeAgo(order.createdAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                RiskBadge(riskScore = order.fraudRiskScore)
            }

            Text(order.itemsSummary, style = MaterialTheme.typography.bodyMedium)

            // GST & Payment Audit Box
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Subtotal", style = MaterialTheme.typography.labelMedium)
                        Text(SecurityValidators.formatRupees(order.subtotal), style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFont))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("CGST ($halfGst%) + SGST ($halfGst%)", style = MaterialTheme.typography.labelMedium)
                        Text(SecurityValidators.formatRupees(order.gstAmount), style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFont))
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 3.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Bill Total", style = MaterialTheme.typography.titleSmall)
                        Text(
                            SecurityValidators.formatRupees(order.totalAmount),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold),
                            color = CardamomDeep,
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Claimed Paid", style = MaterialTheme.typography.labelMedium)
                        Text(
                            SecurityValidators.formatRupees(order.claimedAmount),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFont,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = if (amountMismatch) AlertCrimson else VerifiedEmerald,
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("UTR Ref (${order.paymentMethod.replace("_", " ")})", style = MaterialTheme.typography.labelSmall)
                        Text(
                            order.utrReference.ifBlank { "MISSING" },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFont,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = if (SecurityValidators.isValidUtr(order.utrReference)) VerifiedEmerald else AlertCrimson,
                        )
                    }
                }
            }

            // Fraud flags & sample AI analysis
            if (flags.isNotEmpty() || order.aiAnalysisSummary.isNotBlank()) {
                Surface(
                    color = if (order.fraudRiskScore >= 50) AlertContainer.copy(alpha = 0.7f) else VerifiedContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        flags.forEach { flag ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = AlertCrimson, modifier = Modifier.size(14.dp))
                                Text(flag, style = MaterialTheme.typography.bodySmall, color = AlertCrimson)
                            }
                        }
                        if (order.aiAnalysisSummary.isNotBlank()) {
                            Text(
                                order.aiAnalysisSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (order.fraudRiskScore >= 50) Color(0xFF69110D) else CardamomDeep,
                            )
                        }
                    }
                }
            }

            if (isPending) {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Verification note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = { onConfirm(note) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VerifiedEmerald),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("biller_confirm_${order.id}"),
                ) {
                    Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Confirm Payment & Send to Chef")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onRejectFake(note) },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, AlertCrimson),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("biller_reject_fake_${order.id}"),
                    ) {
                        Icon(Icons.Default.Block, contentDescription = null, tint = AlertCrimson, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Fake Pay", color = AlertCrimson)
                    }
                    OutlinedButton(
                        onClick = { onFlagPrank(note) },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SaffronPrimary),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("biller_flag_prank_${order.id}"),
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = SaffronPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Prank Order", color = SaffronPrimary)
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        if (order.paymentStatus == PaymentStatus.VERIFIED.name) Icons.Default.CheckCircle else Icons.Default.Block,
                        contentDescription = null,
                        tint = if (order.paymentStatus == PaymentStatus.VERIFIED.name) VerifiedEmerald else AlertCrimson,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = order.billerNote.ifBlank { order.paymentStatus },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
