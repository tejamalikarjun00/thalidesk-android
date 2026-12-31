package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.MenuItemEntity
import com.example.data.local.OrderEntity
import com.example.data.model.CartEntry
import com.example.data.model.PaymentMethod
import com.example.data.model.decodeLineItems
import com.example.data.util.SecurityValidators
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CardamomDeep
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.VerifiedEmerald
import java.util.Locale
import kotlin.random.Random

@Composable
fun CheckoutPaymentDialog(
    tableNumber: Int,
    upiId: String,
    gstRatePercent: Double,
    cartEntries: List<CartEntry>,
    onDismiss: () -> Unit,
    onConfirmPay: (String, PaymentMethod, String, Double) -> Unit,
) {
    val subtotal = cartEntries.sumOf { it.unitPrice * it.quantity }
    val gstAmount = subtotal * (gstRatePercent / 100.0)
    val totalAmount = subtotal + gstAmount

    var customerName by remember { mutableStateOf("") }
    var selectedMethod by remember { mutableStateOf(PaymentMethod.GPAY_UPI) }
    var simulateFakePayment by remember { mutableStateOf(false) }
    var utrText by remember { mutableStateOf("6${Random.nextLong(10000000000L, 99999999999L)}") }
    var claimedAmountText by remember { mutableStateOf(String.format(Locale.US, "%.2f", totalAmount)) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = VerifiedEmerald)
                    Column {
                        Text("Secure Table Checkout", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            text = "Table $tableNumber · Pay to $upiId",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Bill Summary
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        cartEntries.forEach { entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("${entry.quantity}x ${entry.name}", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    SecurityValidators.formatRupees(entry.unitPrice * entry.quantity),
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont),
                                )
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Subtotal", style = MaterialTheme.typography.bodySmall)
                            Text(SecurityValidators.formatRupees(subtotal), style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("CGST + SGST ($gstRatePercent%)", style = MaterialTheme.typography.bodySmall)
                            Text(SecurityValidators.formatRupees(gstAmount), style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total Payable", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text(
                                SecurityValidators.formatRupees(totalAmount),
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
                    value = customerName,
                    onValueChange = { customerName = it },
                    label = { Text("Your Name (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("checkout_name_input"),
                )

                Text("Payment Method", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PaymentMethod.entries.forEach { method ->
                        FilterChip(
                            selected = selectedMethod == method,
                            onClick = { selectedMethod = method },
                            label = { Text(method.label) },
                            modifier = Modifier.testTag("pay_method_${method.name.lowercase()}"),
                        )
                    }
                }

                OutlinedTextField(
                    value = utrText,
                    onValueChange = { utrText = it },
                    label = { Text("12-Digit UPI UTR / Ref Number") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    supportingText = {
                        Text(
                            if (SecurityValidators.isValidUtr(utrText)) "Valid 12-digit UTR format"
                            else "Biller will flag malformed UTRs as high risk",
                            color = if (SecurityValidators.isValidUtr(utrText)) VerifiedEmerald else AlertCrimson,
                        )
                    },
                    modifier = Modifier.fillMaxWidth().testTag("checkout_utr_input"),
                )

                // Demo toggle to test fraud shield directly!
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.35f)),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Default.Security, contentDescription = null, tint = BrassGold, modifier = Modifier.size(18.dp))
                            Column {
                                Text("Test Fraud Shield", style = MaterialTheme.typography.labelLarge)
                                Text("Simulate fake UTR & short amount", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Switch(
                            checked = simulateFakePayment,
                            onCheckedChange = { checked ->
                                simulateFakePayment = checked
                                if (checked) {
                                    utrText = "BADREF99"
                                    claimedAmountText = String.format(Locale.US, "%.2f", totalAmount * 0.1)
                                } else {
                                    utrText = "6${Random.nextLong(10000000000L, 99999999999L)}"
                                    claimedAmountText = String.format(Locale.US, "%.2f", totalAmount)
                                }
                            },
                            modifier = Modifier.testTag("simulate_fake_toggle"),
                        )
                    }
                }

                if (simulateFakePayment) {
                    Text(
                        text = "Simulated claim amount: ₹$claimedAmountText (vs payable ${SecurityValidators.formatRupees(totalAmount)})",
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont),
                        color = AlertCrimson,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val claimed = claimedAmountText.toDoubleOrNull() ?: totalAmount
                            onConfirmPay(customerName, selectedMethod, utrText, claimed)
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary),
                        modifier = Modifier.weight(1.4f).height(48.dp).testTag("checkout_submit_button"),
                    ) {
                        Text("Place & Verify")
                    }
                }
            }
        }
    }
}

@Composable
fun DishRatingDialog(
    order: OrderEntity?,
    menuItems: List<MenuItemEntity>,
    onDismiss: () -> Unit,
    onSubmitRating: (orderId: String, menuItemId: String, dishName: String, stars: Int, comment: String) -> Unit,
) {
    val lineItems = remember(order) { order?.let { decodeLineItems(it.itemsEncoded) }.orEmpty() }
    val selectableDishes = remember(lineItems, menuItems) {
        if (lineItems.isNotEmpty()) {
            lineItems.map { it.menuItemId to it.name }
        } else {
            menuItems.map { it.id to it.name }
        }
    }
    var selectedDishIdx by remember { mutableIntStateOf(0) }
    var stars by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Rate Your Meal", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = if (order != null) "Order ${order.orderCode} · Table ${order.tableNumber}. Top-rated dishes earn the Menu Spotlight!"
                    else "Top-rated dishes automatically become the Menu Spotlight!",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (selectableDishes.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        selectableDishes.forEachIndexed { idx, (_, name) ->
                            FilterChip(
                                selected = selectedDishIdx == idx,
                                onClick = { selectedDishIdx = idx },
                                label = { Text(name, maxLines = 1) },
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    (1..5).forEach { value ->
                        IconButton(
                            onClick = { stars = value },
                            modifier = Modifier.testTag("rating_star_$value"),
                        ) {
                            Icon(
                                imageVector = if (value <= stars) Icons.Default.Star else Icons.Outlined.StarOutline,
                                contentDescription = "$value stars",
                                tint = if (value <= stars) BrassGold else MaterialTheme.colorScheme.outline,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text("Quick note (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("rating_comment_input"),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Text("Later")
                    }
                    Button(
                        onClick = {
                            val (dishId, dishName) = selectableDishes.getOrElse(selectedDishIdx) {
                                (menuItems.firstOrNull()?.id.orEmpty()) to (menuItems.firstOrNull()?.name ?: "Dish")
                            }
                            onSubmitRating(order?.id.orEmpty(), dishId, dishName, stars, comment)
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrassGold),
                        modifier = Modifier.weight(1.3f).height(48.dp).testTag("submit_rating_button"),
                    ) {
                        Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Submit", color = Color.White)
                    }
                }
            }
        }
    }
}
