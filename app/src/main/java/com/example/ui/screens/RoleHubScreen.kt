package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.UserRole
import com.example.ui.AnnaDashboardSnapshot
import com.example.ui.ScannerMode
import com.example.ui.components.AiPlaceholderNotice
import com.example.ui.components.BrandRasterImage
import com.example.ui.components.drawableForImageKey
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CardamomDeep
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.VerifiedContainer
import com.example.ui.theme.VerifiedEmerald

@Composable
fun RoleHubScreen(
    snapshot: AnnaDashboardSnapshot,
    aiNoticeText: String,
    lockedStaffRole: UserRole? = null,
    onSelectRole: (UserRole) -> Unit,
    onOpenScanner: (ScannerMode) -> Unit,
    onOpenJoinRestaurant: () -> Unit = {},
    onLeaveRestaurant: () -> Unit = {},
    onSignOut: () -> Unit = {},
) {
    val config = snapshot.config
    val spotlight = snapshot.spotlightDish
    val lockState = snapshot.monthlyLockState

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Editorial Deep Cardamom Hero Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(CardamomDeep, Color(0xFF143023))
                        )
                    )
                    .drawBehind {
                        val brass = Color(0xFFD8AA3B).copy(alpha = 0.14f)
                        drawCircle(
                            color = brass,
                            radius = size.width * 0.42f,
                            center = Offset(size.width * 0.92f, size.height * 0.18f),
                            style = Stroke(width = 2.dp.toPx()),
                        )
                        drawCircle(
                            color = brass,
                            radius = size.width * 0.28f,
                            center = Offset(size.width * 0.92f, size.height * 0.18f),
                            style = Stroke(width = 1.5.dp.toPx()),
                        )
                    }
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 54.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = CardamomDeep,
                            border = BorderStroke(2.dp, BrassGold.copy(alpha = 0.65f)),
                            shadowElevation = 8.dp,
                        ) {
                            BrandRasterImage(
                                resId = R.drawable.img_anna_logo,
                                contentDescription = "ThaliDesk Indian waiter logo",
                                modifier = Modifier.size(72.dp),
                                shape = RoundedCornerShape(18.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ThaliDesk",
                                style = MaterialTheme.typography.displaySmall,
                                color = Color(0xFFFFF8EC),
                            )
                            Text(
                                text = "Smart Table QR, Secure UPI & Fraud Shield",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFD7EAE0),
                            )
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("sign_out_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Sign out of Google account",
                                tint = Color(0xFFFFE599),
                            )
                        }
                    }

                    // Compliance pill row
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ComplianceChip(
                            text = if (config?.fssaiVerified == true) "FSSAI Verified" else "FSSAI Pending",
                            bg = VerifiedContainer.copy(alpha = 0.18f),
                            fg = Color(0xFFA2F0C9),
                        )
                        ComplianceChip(
                            text = "GST ${config?.gstRatePercent?.toInt() ?: 5}% Ready",
                            bg = Color(0xFFD8AA3B).copy(alpha = 0.22f),
                            fg = Color(0xFFFFE599),
                        )
                        ComplianceChip(
                            text = "${config?.totalTables ?: 12} Tables",
                            bg = Color.White.copy(alpha = 0.14f),
                            fg = Color.White,
                        )
                    }
                }
            }

            // Overlapping Quick Scan & Spotlight Restaurant Card
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .offset(y = (-34).dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = config?.restaurantName ?: "Dakshin Spice House",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = config?.restaurantAddress ?: "42 MG Road, Indiranagar, Bengaluru",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Verified,
                                    contentDescription = "Verified restaurant",
                                    tint = VerifiedEmerald,
                                    modifier = Modifier.padding(8.dp).size(18.dp),
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onOpenScanner(ScannerMode.ORDER_TABLE) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("hub_scan_order_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = SaffronPrimary),
                            ) {
                                Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Scan Table QR", maxLines = 1)
                            }
                            Surface(
                                onClick = { onOpenScanner(ScannerMode.RATE_FOOD) },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("hub_scan_rate_button"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        Icons.Default.Star,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "Rate",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                }
                            }
                        }
                    }
                }

                // Shared Workspace Join / Leave Bar
                if (lockedStaffRole == null) {
                    OutlinedButton(
                        onClick = onOpenJoinRestaurant,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("hub_join_restaurant_button"),
                    ) {
                        Icon(Icons.Default.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Join a Restaurant (Staff / Customer Code)")
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CardamomDeep.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Joined as ${lockedStaffRole.label}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = CardamomDeep,
                                )
                                Text(
                                    text = "Connected with your own Google account.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CardamomDeep,
                                )
                            }
                            OutlinedButton(
                                onClick = onLeaveRestaurant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("hub_leave_restaurant_button"),
                            ) {
                                Text("Leave")
                            }
                        }
                    }
                }

                // Role Header
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (lockedStaffRole == null) "Choose Workspace Role" else "Your Assigned Workspace",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = if (lockedStaffRole == null) {
                            "Owner mode: manage all roles or invite Chef, Biller & Customers with their own Google accounts."
                        } else {
                            "Your access is restricted to ${lockedStaffRole.label} by the restaurant owner."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // 2x2 Role Grid (or locked single role card for joined staff/customers)
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val isWide = maxWidth >= 520.dp
                    val roleCards: List<@Composable (Modifier) -> Unit> = listOf(
                        { mod ->
                            RoleTile(
                                title = "Customer",
                                subtitle = "Scan QR, order & pay UPI",
                                icon = Icons.Default.QrCodeScanner,
                                accent = SaffronPrimary,
                                badgeText = if (snapshot.unreadCustomerNotifications > 0) "${snapshot.unreadCustomerNotifications} Ready" else null,
                                badgeIsAlert = snapshot.unreadCustomerNotifications > 0,
                                tag = "role_card_customer",
                                onClick = { onSelectRole(UserRole.CUSTOMER) },
                                modifier = mod,
                            )
                        },
                        { mod ->
                            RoleTile(
                                title = "Chef",
                                subtitle = "Instant alerts & ready ping",
                                icon = Icons.Default.Restaurant,
                                accent = CardamomDeep,
                                badgeText = when {
                                    snapshot.unacknowledgedChefAlerts > 0 -> "${snapshot.unacknowledgedChefAlerts} New!"
                                    snapshot.chefQueueOrders.isNotEmpty() -> "${snapshot.chefQueueOrders.size} Active"
                                    else -> null
                                },
                                badgeIsAlert = snapshot.unacknowledgedChefAlerts > 0,
                                tag = "role_card_chef",
                                onClick = { onSelectRole(UserRole.CHEF) },
                                modifier = mod,
                            )
                        },
                        { mod ->
                            RoleTile(
                                title = "Biller",
                                subtitle = "Verify bills & block fakes",
                                icon = Icons.Default.PointOfSale,
                                accent = Color(0xFF8C4A03),
                                badgeText = if (snapshot.pendingBillerOrders.isNotEmpty()) "${snapshot.pendingBillerOrders.size} Pending" else null,
                                badgeIsAlert = snapshot.pendingBillerOrders.any { it.fraudRiskScore >= 50 },
                                tag = "role_card_biller",
                                onClick = { onSelectRole(UserRole.BILLER) },
                                modifier = mod,
                            )
                        },
                        { mod ->
                            RoleTile(
                                title = "Owner",
                                subtitle = "OTP setup, plan & menu",
                                icon = Icons.Default.AdminPanelSettings,
                                accent = Color(0xFF2F4F4F),
                                badgeText = when {
                                    snapshot.unreadOwnerSubscriptionAlerts > 0 -> "Alert"
                                    lockState.canModifyThisMonth -> "Slot Open"
                                    else -> "Locked"
                                },
                                badgeIsAlert = snapshot.unreadOwnerSubscriptionAlerts > 0,
                                tag = "role_card_owner",
                                onClick = { onSelectRole(UserRole.OWNER) },
                                modifier = mod,
                            )
                        },
                    )

                    if (lockedStaffRole != null) {
                        val idx = when (lockedStaffRole) {
                            UserRole.CUSTOMER -> 0
                            UserRole.CHEF -> 1
                            UserRole.BILLER -> 2
                            UserRole.OWNER -> 3
                        }
                        roleCards[idx](Modifier.fillMaxWidth())
                    } else if (isWide) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            roleCards.forEach { card -> card(Modifier.weight(1f)) }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                roleCards[0](Modifier.weight(1f))
                                roleCards[1](Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                roleCards[2](Modifier.weight(1f))
                                roleCards[3](Modifier.weight(1f))
                            }
                        }
                    }
                }

                // Current Spotlight Dish Card
                if (spotlight != null) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectRole(UserRole.CUSTOMER) }
                            .testTag("hub_spotlight_card"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.4f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            BrandRasterImage(
                                resId = drawableForImageKey(spotlight.imageKey),
                                contentDescription = spotlight.name,
                                modifier = Modifier.size(72.dp),
                                shape = RoundedCornerShape(14.dp),
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    shape = RoundedCornerShape(50),
                                ) {
                                    Text(
                                        text = "MENU SPOTLIGHT",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                                Text(
                                    text = spotlight.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        Icons.Default.Star,
                                        contentDescription = null,
                                        tint = BrassGold,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = "${"%.1f".format(spotlight.averageRating)} (${spotlight.ratingCount} ratings)",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Open menu",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                AiPlaceholderNotice(text = aiNoticeText)
            }
        }
    }
}

@Composable
private fun ComplianceChip(text: String, bg: Color, fg: Color) {
    Surface(color = bg, shape = RoundedCornerShape(50)) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun RoleTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    badgeText: String?,
    badgeIsAlert: Boolean,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag(tag),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = accent.copy(alpha = 0.14f),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accent,
                        modifier = Modifier.padding(10.dp).size(24.dp),
                    )
                }
                if (badgeText != null) {
                    Surface(
                        color = if (badgeIsAlert) SaffronPrimary else MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(50),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            if (badgeIsAlert) {
                                Icon(
                                    Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(11.dp),
                                )
                            }
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (badgeIsAlert) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                )
            }
        }
    }
}
