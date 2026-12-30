package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CardMembership
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.example.data.local.MenuItemEntity
import com.example.data.model.SubscriptionPlan
import com.example.data.util.SecurityValidators
import com.example.ui.AnnaDashboardSnapshot
import com.example.ui.AnnaUiState
import com.example.ui.components.DeterministicQrCode
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.BrassGold
import com.example.ui.theme.CardamomDeep
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.SaffronPrimary
import com.example.ui.theme.VerifiedContainer
import com.example.ui.theme.VerifiedEmerald

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerScreen(
    uiState: AnnaUiState,
    snapshot: AnnaDashboardSnapshot,
    onBackToHub: () -> Unit,
    onSendOtp: (String) -> Unit,
    onVerifyOtp: (String) -> Boolean,
    onUnlockOwnerDemo: () -> Unit,
    onSaveSetup: (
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
    ) -> Unit,
    onAddMenuItemMonthly: (
        name: String,
        description: String,
        category: String,
        priceRupees: Double,
        veg: Boolean,
        imageKey: String,
        spiceLevel: Int,
        prepMinutes: Int,
    ) -> Unit,
    onRemoveMenuItemMonthly: (MenuItemEntity) -> Unit,
    onToggleAvailability: (MenuItemEntity) -> Unit,
    onSubscribeOrRenew: (SubscriptionPlan, String, Boolean) -> Unit,
    onToggleAutoRenew: (Boolean) -> Unit,
    onSimulateSubscriptionAlert: (Int) -> Unit,
    onMarkSubscriptionAlertsRead: () -> Unit,
) {
    BackHandler { onBackToHub() }

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Menu, 1=Plan (Owner-only), 2=Setup, 3=QRs

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Owner Console", style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Text(
                            text = if (snapshot.monthlyLockState.canModifyThisMonth) "Monthly Menu Slot: Open"
                            else "Monthly Menu Slot: Locked until ${snapshot.monthlyLockState.nextWindowDateLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFD7EAE0),
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackToHub, modifier = Modifier.testTag("owner_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Switch role", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF264040)),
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
                    icon = { Icon(Icons.Default.RestaurantMenu, contentDescription = "Monthly Menu") },
                    label = { Text("Menu") },
                    modifier = Modifier.testTag("owner_tab_menu"),
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = {
                        BadgedBox(
                            badge = {
                                if (snapshot.unreadOwnerSubscriptionAlerts > 0) {
                                    Badge(containerColor = SaffronPrimary) {
                                        Text("${snapshot.unreadOwnerSubscriptionAlerts}", color = Color.White)
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Default.CardMembership, contentDescription = "Subscription Plan")
                        }
                    },
                    label = { Text("Plan") },
                    modifier = Modifier.testTag("owner_tab_plan"),
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    icon = { Icon(Icons.Default.Storefront, contentDescription = "Setup") },
                    label = { Text("Setup") },
                    modifier = Modifier.testTag("owner_tab_setup"),
                )
                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    icon = { Icon(Icons.Default.QrCode2, contentDescription = "Table QRs") },
                    label = { Text("QRs") },
                    modifier = Modifier.testTag("owner_tab_qrs"),
                )
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (!uiState.ownerAuthenticated) {
                OwnerOtpLoginCard(
                    defaultMobile = snapshot.config?.ownerMobile ?: "9845012345",
                    otpSentCode = uiState.ownerOtpSentCode,
                    onSendOtp = onSendOtp,
                    onVerifyOtp = onVerifyOtp,
                    onQuickContinue = onUnlockOwnerDemo,
                )
            } else {
                when (selectedTab) {
                    0 -> OwnerMenuMonthlyTab(
                        snapshot = snapshot,
                        onAddMenuItem = onAddMenuItemMonthly,
                        onRemoveMenuItem = onRemoveMenuItemMonthly,
                        onToggleAvailability = onToggleAvailability,
                    )
                    1 -> OwnerSubscriptionTab(
                        snapshot = snapshot,
                        onSubscribeOrRenew = onSubscribeOrRenew,
                        onToggleAutoRenew = onToggleAutoRenew,
                        onSimulateAlert = onSimulateSubscriptionAlert,
                        onMarkAlertsRead = onMarkSubscriptionAlertsRead,
                    )
                    2 -> OwnerSetupFormTab(
                        snapshot = snapshot,
                        onSaveSetup = onSaveSetup,
                    )
                    3 -> OwnerTableQrKitTab(
                        restaurantName = snapshot.config?.restaurantName ?: "Dakshin Spice House",
                        totalTables = snapshot.config?.totalTables ?: 12,
                    )
                }
            }
        }
    }
}

@Composable
private fun OwnerOtpLoginCard(
    defaultMobile: String,
    otpSentCode: String?,
    onSendOtp: (String) -> Unit,
    onVerifyOtp: (String) -> Boolean,
    onQuickContinue: () -> Unit,
) {
    var mobile by remember(defaultMobile) { mutableStateOf(defaultMobile) }
    var enteredOtp by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.widthIn(max = 520.dp).fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(
                            Icons.Default.Security,
                            contentDescription = null,
                            tint = CardamomDeep,
                            modifier = Modifier.padding(12.dp).size(26.dp),
                        )
                    }
                    Text("Owner Mobile OTP Login", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "Verify the restaurant owner's mobile number to edit FSSAI, GST, UPI/bank details, and the monthly menu window.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    OutlinedTextField(
                        value = mobile,
                        onValueChange = { if (it.length <= 10) mobile = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Owner Mobile Number (10 digits)") },
                        prefix = { Text("+91 ") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth().testTag("owner_mobile_input"),
                    )

                    if (otpSentCode == null) {
                        Button(
                            onClick = { onSendOtp(mobile) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = CardamomDeep),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("owner_send_otp_button"),
                        ) {
                            Text("Send Verification OTP")
                        }
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Demo OTP: $otpSentCode",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = JetBrainsMonoFont,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                                Text(
                                    text = "Local verification mode (no external SMS gateway configured).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                            }
                        }

                        OutlinedTextField(
                            value = enteredOtp,
                            onValueChange = { if (it.length <= 6) enteredOtp = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Enter 6-Digit OTP") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.fillMaxWidth().testTag("owner_otp_input"),
                        )

                        Button(
                            onClick = { onVerifyOtp(enteredOtp) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VerifiedEmerald),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("owner_verify_otp_button"),
                        ) {
                            Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Verify & Open Console")
                        }
                    }

                    OutlinedButton(
                        onClick = onQuickContinue,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("owner_quick_enter_button"),
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Use Verified Owner Profile")
                    }
                }
            }
        }
    }
}

@Composable
private fun OwnerSetupFormTab(
    snapshot: AnnaDashboardSnapshot,
    onSaveSetup: (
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
    ) -> Unit,
) {
    val cfg = snapshot.config
    var ownerName by remember(cfg) { mutableStateOf(cfg?.ownerName.orEmpty()) }
    var ownerMobile by remember(cfg) { mutableStateOf(cfg?.ownerMobile.orEmpty()) }
    var restName by remember(cfg) { mutableStateOf(cfg?.restaurantName.orEmpty()) }
    var restAddress by remember(cfg) { mutableStateOf(cfg?.restaurantAddress.orEmpty()) }
    var totalTables by remember(cfg) { mutableStateOf((cfg?.totalTables ?: 12).toString()) }
    var upiId by remember(cfg) { mutableStateOf(cfg?.upiId.orEmpty()) }
    var bankHolder by remember(cfg) { mutableStateOf(cfg?.bankAccountHolder.orEmpty()) }
    var bankName by remember(cfg) { mutableStateOf(cfg?.bankName.orEmpty()) }
    var bankNumber by remember { mutableStateOf("") }
    var bankIfsc by remember(cfg) { mutableStateOf(cfg?.bankIfsc.orEmpty()) }
    var fssai by remember(cfg) { mutableStateOf(cfg?.fssaiNumber.orEmpty()) }
    var gst by remember(cfg) { mutableStateOf(cfg?.gstNumber.orEmpty()) }
    var gstRate by remember(cfg) { mutableStateOf((cfg?.gstRatePercent ?: 5.0).toString()) }

    val fssaiValid = SecurityValidators.isValidFssai(fssai)
    val gstValid = SecurityValidators.isValidGst(gst)
    val upiValid = SecurityValidators.isValidUpi(upiId)
    val ifscValid = SecurityValidators.isValidIfsc(bankIfsc)

    LazyColumn(
        modifier = Modifier.widthIn(max = 600.dp).fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Restaurant Setup & Compliance", style = MaterialTheme.typography.headlineSmall)
            Text(
                "All 7 onboarding details required for verified ordering & secure payouts.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Section 1: Owner & Restaurant Details
        item {
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Storefront, contentDescription = null, tint = CardamomDeep)
                        Text("1–3. Owner, Restaurant & Tables", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = ownerName,
                        onValueChange = { ownerName = it },
                        label = { Text("Owner Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = ownerMobile,
                        onValueChange = { ownerMobile = it.filter { c -> c.isDigit() }.take(10) },
                        label = { Text("Verified Mobile Number") },
                        prefix = { Text("+91 ") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        trailingIcon = {
                            if (SecurityValidators.isValidMobile(ownerMobile)) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "Valid", tint = VerifiedEmerald)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = restName,
                        onValueChange = { restName = it },
                        label = { Text("Restaurant Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = restAddress,
                        onValueChange = { restAddress = it },
                        label = { Text("Restaurant Address") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = totalTables,
                        onValueChange = { totalTables = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("Number of Tables (QR Codes)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Section 2: UPI & Bank Details
        item {
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AccountBalance, contentDescription = null, tint = SaffronPrimary)
                        Text("5. UPI ID & Bank Settlement", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = upiId,
                        onValueChange = { upiId = it },
                        label = { Text("Merchant UPI ID") },
                        singleLine = true,
                        isError = upiId.isNotBlank() && !upiValid,
                        supportingText = {
                            Text(if (upiValid) "Valid UPI format" else "Example: dakshin.spice@okaxis")
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = bankHolder,
                        onValueChange = { bankHolder = it },
                        label = { Text("Account Holder Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = bankName,
                        onValueChange = { bankName = it },
                        label = { Text("Bank Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = bankNumber,
                        onValueChange = { bankNumber = it.filter { c -> c.isDigit() }.take(18) },
                        label = { Text("Update Account No. (Stored masked ••••${cfg?.bankAccountLast4 ?: "4829"})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = bankIfsc,
                        onValueChange = { bankIfsc = it.uppercase().take(11) },
                        label = { Text("IFSC Code") },
                        singleLine = true,
                        isError = bankIfsc.isNotBlank() && !ifscValid,
                        supportingText = { Text(if (ifscValid) "Valid IFSC code" else "11-char code e.g. UTIB0000142") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        // Section 3: FSSAI & GST Compliance
        item {
            Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Verified, contentDescription = null, tint = VerifiedEmerald)
                        Text("6–7. FSSAI License & GST Tax", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = fssai,
                        onValueChange = { fssai = it.filter { c -> c.isDigit() }.take(14) },
                        label = { Text("FSSAI Licence Number (14 Digits)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = fssai.isNotBlank() && !fssaiValid,
                        supportingText = {
                            Text(
                                if (fssaiValid) "Format verified locally (14 digits)" else "Enter 14-digit FSSAI registration number",
                                color = if (fssaiValid) VerifiedEmerald else AlertCrimson,
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("owner_fssai_input"),
                    )
                    OutlinedTextField(
                        value = gst,
                        onValueChange = { gst = it.uppercase().take(15) },
                        label = { Text("GST Number (15-Char GSTIN)") },
                        singleLine = true,
                        isError = gst.isNotBlank() && !gstValid,
                        supportingText = {
                            Text(
                                if (gstValid) "Valid GSTIN format" else "Example: 29AAACD1234F1Z5",
                                color = if (gstValid) VerifiedEmerald else AlertCrimson,
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("owner_gst_input"),
                    )
                    OutlinedTextField(
                        value = gstRate,
                        onValueChange = { gstRate = it },
                        label = { Text("Total GST Rate % (Split equally CGST/SGST)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        item {
            Button(
                onClick = {
                    onSaveSetup(
                        ownerName,
                        ownerMobile,
                        restName,
                        restAddress,
                        totalTables.toIntOrNull() ?: 12,
                        upiId,
                        bankHolder,
                        bankName,
                        bankNumber,
                        bankIfsc,
                        fssai,
                        gst,
                        gstRate.toDoubleOrNull() ?: 5.0,
                    )
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = VerifiedEmerald),
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("owner_save_setup_button"),
            ) {
                Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Save Verified Restaurant Details")
            }
        }
    }
}

@Composable
private fun OwnerTableQrKitTab(
    restaurantName: String,
    totalTables: Int,
) {
    val tables = remember(totalTables) { (1..totalTables.coerceIn(1, 24)).toList() }
    Column(
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Table QR Kit ($totalTables Tables)", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Customers scan the same table QR to place orders, pay securely, and rate their meal.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 148.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f),
        ) {
            items(tables) { t ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = BorderStroke(1.dp, BrassGold.copy(alpha = 0.4f)),
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        DeterministicQrCode(
                            seedText = "THALIDESK:$restaurantName:TABLE:$t",
                            sizeDp = 112.dp,
                        )
                        Text(
                            text = "Table ${t.toString().padStart(2, '0')}",
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFont),
                            color = CardamomDeep,
                        )
                        Surface(color = VerifiedContainer, shape = RoundedCornerShape(50)) {
                            Text(
                                text = "Order · Rate",
                                style = MaterialTheme.typography.labelSmall,
                                color = VerifiedEmerald,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
