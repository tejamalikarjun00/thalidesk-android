package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardMembership
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.SubscriptionPlan
import com.example.data.model.SubscriptionStatus
import com.example.data.util.SecurityValidators
import com.example.ui.AnnaDashboardSnapshot
import com.example.ui.theme.AlertContainer
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CardamomDeep
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.VerifiedContainer
import com.example.ui.theme.VerifiedEmerald
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

@Composable
fun OwnerSubscriptionTab(
    snapshot: AnnaDashboardSnapshot,
    onSubscribeOrRenew: (SubscriptionPlan, String, Boolean) -> Unit,
    onToggleAutoRenew: (Boolean) -> Unit,
    onSimulateAlert: (Int) -> Unit,
    onMarkAlertsRead: () -> Unit,
) {
    val sub = snapshot.subscriptionState
    val autoRenew = snapshot.config?.subscriptionAutoRenew ?: true
    val dateFormatter = remember { SimpleDateFormat("d MMM yyyy", Locale.US) }
    val expiryLabel = remember(sub.expiryMillis) { dateFormatter.format(Date(sub.expiryMillis)) }

    var selectedPlan by remember(sub.plan) { mutableStateOf(sub.plan) }
    var checkoutPlan by remember { mutableStateOf<SubscriptionPlan?>(null) }

    val (statusBg, statusFg, headerColor) = when (sub.status) {
        SubscriptionStatus.ACTIVE -> Triple(VerifiedContainer, VerifiedEmerald, CardamomDeep)
        SubscriptionStatus.EXPIRING_SOON -> Triple(WarningContainer, WarningAmber, Color(0xFF7D4B00))
        SubscriptionStatus.EXPIRED -> Triple(AlertContainer, AlertCrimson, AlertCrimson)
    }

    LazyColumn(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Privacy / Owner-only Banner
        item {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, CardamomDeep.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = CardamomDeep, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Private to Restaurant Owner only. Subscription status and alerts are never shown to Chef, Biller, or Customer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CardamomDeep,
                    )
                }
            }
        }

        // Current Active Subscription Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth().testTag("owner_subscription_status_card"),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.5.dp, statusFg.copy(alpha = 0.55f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "CURRENT PACKAGE",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = sub.plan.title,
                                style = MaterialTheme.typography.headlineSmall,
                                color = headerColor,
                            )
                            Text(
                                text = sub.plan.billingLabel,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(color = statusBg, shape = RoundedCornerShape(50)) {
                            Text(
                                text = sub.status.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = statusFg,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }

                    // Days Remaining Progress Bar
                    val progress = (sub.daysRemaining.toFloat() / sub.plan.durationDays.toFloat()).coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (sub.daysRemaining > 0) "${sub.daysRemaining} days remaining" else "Expired — renew to restore",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold),
                                color = statusFg,
                            )
                            Text(
                                text = "Valid until $expiryLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(50))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progress)
                                    .height(8.dp)
                                    .background(statusFg, RoundedCornerShape(50))
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Owner Renewal Reminders", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Notify only the owner 7 days & 1 day before expiry",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = autoRenew,
                            onCheckedChange = onToggleAutoRenew,
                            modifier = Modifier.testTag("owner_autorenew_toggle"),
                        )
                    }
                }
            }
        }

        // Choose Package Section: Monthly vs 3-Month
        item {
            Text("Choose or Renew Package", style = MaterialTheme.typography.titleLarge)
            Text(
                "Paid by the restaurant owner only. Covers Customer, Chef, Biller, and Owner access.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SubscriptionPlan.entries.forEach { plan ->
                    val isSelected = selectedPlan == plan
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedPlan = plan }
                            .testTag("plan_card_${plan.name.lowercase()}"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.surfaceContainerLowest,
                        ),
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) SaffronPrimary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(plan.title, style = MaterialTheme.typography.titleMedium)
                                    plan.badgeText?.let { badge ->
                                        Surface(color = BrassGold, shape = RoundedCornerShape(50)) {
                                            Text(
                                                text = badge,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${plan.durationDays} days full access · Unlimited QR orders & fraud shield",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "₹${plan.priceRupees.toInt()}",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = JetBrainsMonoFont,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = if (isSelected) SaffronPrimary else CardamomDeep,
                                )
                                Text(
                                    text = if (plan == SubscriptionPlan.MONTHLY) "/ month" else "/ 3 mos",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = { checkoutPlan = selectedPlan },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary),
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("owner_subscribe_button"),
                ) {
                    Icon(Icons.Default.CardMembership, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Activate / Renew ${selectedPlan.title} (${selectedPlan.billingLabel})")
                }
            }
        }

        // Test Owner-Only Alert Controls
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Test Owner-Only Expiry Alerts", style = MaterialTheme.typography.labelLarge)
                    Text(
                        "Preview how alerts notify only the Owner console and private owner notification channel.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onSimulateAlert(3) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("owner_test_expiring_btn"),
                        ) {
                            Text("3 Days Left")
                        }
                        OutlinedButton(
                            onClick = { onSimulateAlert(0) },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, AlertCrimson),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("owner_test_expired_btn"),
                        ) {
                            Text("Expired", color = AlertCrimson)
                        }
                    }
                }
            }
        }

        // Owner-only Alerts Inbox
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Owner Alert Inbox", style = MaterialTheme.typography.titleMedium)
                if (snapshot.unreadOwnerSubscriptionAlerts > 0) {
                    TextButton(onClick = onMarkAlertsRead) {
                        Text("Mark all read")
                    }
                }
            }
        }

        if (snapshot.ownerSubscriptionAlerts.isEmpty()) {
            item {
                Text(
                    "No subscription alerts yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(snapshot.ownerSubscriptionAlerts, key = { it.id }) { alert ->
                val (bg, iconColor, icon) = when (alert.severity) {
                    "EXPIRED" -> Triple(AlertContainer, AlertCrimson, Icons.Default.Warning)
                    "WARNING" -> Triple(WarningContainer, WarningAmber, Icons.Default.NotificationsActive)
                    else -> Triple(VerifiedContainer, VerifiedEmerald, Icons.Default.CheckCircle)
                }
                Surface(
                    color = bg.copy(alpha = if (alert.readFlag) 0.45f else 0.9f),
                    shape = RoundedCornerShape(14.dp),
                    border = if (!alert.readFlag) BorderStroke(1.dp, iconColor.copy(alpha = 0.5f)) else null,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Surface(color = iconColor.copy(alpha = 0.16f), shape = CircleShape) {
                            Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.padding(7.dp).size(18.dp))
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(alert.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                Text(
                                    SecurityValidators.formatTimeAgo(alert.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(alert.message, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        // Billing Receipts History
        if (snapshot.subscriptionPayments.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Text("Billing Receipts", style = MaterialTheme.typography.titleMedium)
            }
            items(snapshot.subscriptionPayments, key = { it.id }) { receipt ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Default.Receipt, contentDescription = null, tint = CardamomDeep)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${receipt.planName} (${receipt.durationDays} days)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Ref ${receipt.referenceId} · ${SecurityValidators.formatTimeAgo(receipt.createdAt)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            SecurityValidators.formatRupees(receipt.totalRupees),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = JetBrainsMonoFont,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = VerifiedEmerald,
                        )
                    }
                }
            }
        }
    }

    checkoutPlan?.let { plan ->
        SubscriptionCheckoutDialog(
            plan = plan,
            autoRenew = autoRenew,
            onDismiss = { checkoutPlan = null },
            onConfirmPay = { ref ->
                checkoutPlan = null
                onSubscribeOrRenew(plan, ref, autoRenew)
            },
        )
    }
}

@Composable
private fun SubscriptionCheckoutDialog(
    plan: SubscriptionPlan,
    autoRenew: Boolean,
    onDismiss: () -> Unit,
    onConfirmPay: (String) -> Unit,
) {
    val gst = plan.priceRupees * 0.18
    val total = plan.priceRupees + gst
    var reference by remember { mutableStateOf("SUB-${Random.nextLong(100000000000L, 999999999999L)}") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Verified, contentDescription = null, tint = VerifiedEmerald)
                    Text("Owner Subscription Checkout", style = MaterialTheme.typography.headlineSmall)
                }
                Text(
                    "Local preview payment record (no live charge or gateway connected).",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarningAmber,
                )

                Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${plan.title} (${plan.durationDays} days)", style = MaterialTheme.typography.bodySmall)
                            Text(SecurityValidators.formatRupees(plan.priceRupees), style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("GST (18%)", style = MaterialTheme.typography.bodySmall)
                            Text(SecurityValidators.formatRupees(gst), style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont))
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total Payable", style = MaterialTheme.typography.titleSmall)
                            Text(
                                SecurityValidators.formatRupees(total),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFont,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = CardamomDeep,
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = reference,
                    onValueChange = { reference = it },
                    label = { Text("UPI / Bank Payment Reference") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("subscription_ref_input"),
                )

                Text(
                    text = if (autoRenew) "Renewal reminders will notify the Owner only." else "Auto-reminders are off.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = { onConfirmPay(reference) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VerifiedEmerald),
                        modifier = Modifier.weight(1.3f).height(48.dp).testTag("confirm_subscription_pay_button"),
                    ) {
                        Text("Confirm Plan")
                    }
                }
            }
        }
    }
}
