package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.local.MenuItemEntity
import com.example.data.util.SecurityValidators
import com.example.ui.AnnaDashboardSnapshot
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
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer

@Composable
fun OwnerMenuMonthlyTab(
    snapshot: AnnaDashboardSnapshot,
    onAddMenuItem: (
        name: String,
        description: String,
        category: String,
        priceRupees: Double,
        veg: Boolean,
        imageKey: String,
        spiceLevel: Int,
        prepMinutes: Int,
    ) -> Unit,
    onRemoveMenuItem: (MenuItemEntity) -> Unit,
    onToggleAvailability: (MenuItemEntity) -> Unit,
) {
    val lock = snapshot.monthlyLockState
    var showAddDialog by remember { mutableStateOf(false) }
    var itemToRemove by remember { mutableStateOf<MenuItemEntity?>(null) }

    LazyColumn(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Monthly-Once Menu Governance Lock Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (lock.canModifyThisMonth) VerifiedContainer.copy(alpha = 0.72f)
                    else WarningContainer.copy(alpha = 0.85f),
                ),
                border = BorderStroke(
                    1.5.dp,
                    if (lock.canModifyThisMonth) VerifiedEmerald else WarningAmber,
                ),
                modifier = Modifier.fillMaxWidth().testTag("monthly_menu_lock_card"),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            color = if (lock.canModifyThisMonth) VerifiedEmerald else WarningAmber,
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(
                                imageVector = if (lock.canModifyThisMonth) Icons.Default.LockOpen else Icons.Default.Lock,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.padding(8.dp).size(20.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (lock.canModifyThisMonth) "Monthly Menu Slot Available"
                                else "Monthly Menu Update Used",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (lock.canModifyThisMonth) CardamomDeep else Color(0xFF4F3100),
                            )
                            Text(
                                text = "${lock.currentMonthLabel} · 1 add OR remove allowed per month",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (lock.canModifyThisMonth) CardamomDeep.copy(alpha = 0.8f) else Color(0xFF6B4200),
                            )
                        }
                    }

                    Text(
                        text = if (lock.canModifyThisMonth) {
                            "You may add one new dish OR remove one existing item right now. Once saved, editing locks until ${lock.nextWindowDateLabel}."
                        } else {
                            "Last change: ${lock.lastActionSummary}. Next edit window opens on ${lock.nextWindowDateLabel}."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (lock.canModifyThisMonth) CardamomDeep else Color(0xFF4F3100),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Button(
                            onClick = { showAddDialog = true },
                            enabled = lock.canModifyThisMonth,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("owner_add_dish_button"),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (lock.canModifyThisMonth) "Add Monthly Item" else "Locked Until Next Month")
                        }
                    }
                }
            }
        }

        // Menu items list with availability toggle + monthly-once remove button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Menu Items (${snapshot.menuItems.size})", style = MaterialTheme.typography.titleLarge)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Text(lock.currentMonthKey, style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont))
                }
            }
        }

        items(snapshot.menuItems, key = { it.id }) { item ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BrandRasterImage(
                        resId = drawableForImageKey(item.imageKey),
                        contentDescription = item.name,
                        modifier = Modifier.size(58.dp),
                        shape = RoundedCornerShape(12.dp),
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            VegIndicator(item.veg)
                            Text(
                                item.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                SecurityValidators.formatRupees(item.priceRupees),
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold),
                                color = CardamomDeep,
                            )
                            Text(item.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (item.ratingCount > 0) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Star, contentDescription = null, tint = BrassGold, modifier = Modifier.size(12.dp))
                                    Text(
                                        "%.1f".format(item.averageRating),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                                    )
                                }
                            }
                        }
                    }

                    Switch(
                        checked = item.available,
                        onCheckedChange = { onToggleAvailability(item) },
                        modifier = Modifier.testTag("toggle_avail_${item.id}"),
                    )

                    IconButton(
                        onClick = { itemToRemove = item },
                        enabled = lock.canModifyThisMonth,
                        modifier = Modifier.testTag("remove_dish_${item.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Remove item (uses monthly slot)",
                            tint = if (lock.canModifyThisMonth) AlertCrimson else MaterialTheme.colorScheme.outlineVariant,
                        )
                    }
                }
            }
        }

        // Audit Log
        if (snapshot.menuLogs.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Text("Monthly Change Audit Log", style = MaterialTheme.typography.titleMedium)
            }
            items(snapshot.menuLogs, key = { it.id }) { log ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${log.actionType}: ${log.itemName}",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                "${log.monthKey} · by ${log.ownerName} · ${SecurityValidators.formatRupees(log.priceRupees)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            color = if (log.actionType == "ADDED") VerifiedContainer else AlertContainer,
                            shape = RoundedCornerShape(50),
                        ) {
                            Text(
                                log.actionType,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (log.actionType == "ADDED") VerifiedEmerald else AlertCrimson,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddMonthlyDishDialog(
            nextWindowDate = lock.nextWindowDateLabel,
            onDismiss = { showAddDialog = false },
            onConfirmAdd = { name, desc, cat, price, veg, imgKey, spice, prep ->
                showAddDialog = false
                onAddMenuItem(name, desc, cat, price, veg, imgKey, spice, prep)
            },
        )
    }

    itemToRemove?.let { target ->
        AlertDialog(
            onDismissRequest = { itemToRemove = null },
            icon = { Icon(Icons.Default.Warning, contentDescription = null, tint = AlertCrimson) },
            title = { Text("Remove \"${target.name}\"?") },
            text = {
                Text("This permanently removes the dish and uses your ONE allowed menu change for ${lock.currentMonthLabel}. Next change opens ${lock.nextWindowDateLabel}.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toDelete = target
                        itemToRemove = null
                        onRemoveMenuItem(toDelete)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlertCrimson),
                    modifier = Modifier.testTag("confirm_remove_dish_button"),
                ) {
                    Text("Remove & Lock Month")
                }
            },
            dismissButton = {
                TextButton(onClick = { itemToRemove = null }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun AddMonthlyDishDialog(
    nextWindowDate: String,
    onDismiss: () -> Unit,
    onConfirmAdd: (
        name: String,
        description: String,
        category: String,
        priceRupees: Double,
        veg: Boolean,
        imageKey: String,
        spiceLevel: Int,
        prepMinutes: Int,
    ) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var prepText by remember { mutableStateOf("15") }
    var category by remember { mutableStateOf("Tiffin") }
    var imageKey by remember { mutableStateOf("dosa") }
    var isVeg by remember { mutableStateOf(true) }

    val categories = listOf("Tiffin", "Mains", "Beverages", "Desserts")
    val photoKeys = listOf("dosa" to "Dosa", "biryani" to "Biryani", "coffee" to "Coffee", "thali" to "Thali")

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Add Monthly Menu Item", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Adding this dish locks your menu add/remove slot until $nextWindowDate.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarningAmber,
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Dish Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_dish_name_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("Price (₹)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("new_dish_price_input"),
                    )
                    OutlinedTextField(
                        value = prepText,
                        onValueChange = { prepText = it.filter { c -> c.isDigit() }.take(2) },
                        label = { Text("Prep Min") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.8f),
                    )
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Short Description") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    categories.forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                    }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    photoKeys.forEach { (k, label) ->
                        FilterChip(selected = imageKey == k, onClick = { imageKey = k }, label = { Text(label) })
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VegIndicator(isVeg)
                        Text(if (isVeg) "Vegetarian" else "Non-Vegetarian", style = MaterialTheme.typography.labelLarge)
                    }
                    Switch(checked = isVeg, onCheckedChange = { isVeg = it })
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
                        onClick = {
                            val parsedPrice = priceText.toDoubleOrNull() ?: 0.0
                            onConfirmAdd(
                                name,
                                description,
                                category,
                                parsedPrice,
                                isVeg,
                                imageKey,
                                2,
                                prepText.toIntOrNull() ?: 15,
                            )
                        },
                        enabled = name.isNotBlank() && (priceText.toDoubleOrNull() ?: 0.0) > 0.0,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary),
                        modifier = Modifier.weight(1.3f).height(48.dp).testTag("confirm_add_dish_button"),
                    ) {
                        Text("Add & Lock")
                    }
                }
            }
        }
    }
}
