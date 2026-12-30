package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.UserRole
import com.example.ui.AnnaViewModel
import com.example.ui.components.TopAlertBanner
import com.example.ui.screens.BillerScreen
import com.example.ui.screens.ChefScreen
import com.example.ui.screens.CustomerScreen
import com.example.ui.screens.DishRatingDialog
import com.example.ui.screens.OwnerScreen
import com.example.ui.screens.QrScannerOverlay
import com.example.ui.screens.RoleHubScreen
import com.example.ui.theme.AnnaAiTheme
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AnnaAiTheme {
                AnnaAiApp()
            }
        }
    }
}

@Composable
private fun AnnaAiApp(viewModel: AnnaViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snapshot by viewModel.dataState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Graceful fallback: in-app banners always display */ }

    LaunchedEffect(uiState.requestNotificationPermissionTrigger) {
        if (uiState.requestNotificationPermissionTrigger > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(uiState.statusToast) {
        uiState.statusToast?.let { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            viewModel.consumeToast()
        }
    }

    LaunchedEffect(uiState.banner?.id) {
        if (uiState.banner != null) {
            delay(4500L)
            viewModel.dismissBanner()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (uiState.currentRole) {
            null -> RoleHubScreen(
                snapshot = snapshot,
                aiNoticeText = uiState.aiNoticeText,
                onSelectRole = { role -> viewModel.selectRole(role) },
                onOpenScanner = { mode -> viewModel.openScanner(mode) },
            )
            UserRole.CUSTOMER -> CustomerScreen(
                uiState = uiState,
                snapshot = snapshot,
                onBackToHub = { viewModel.selectRole(null) },
                onOpenScanner = { mode -> viewModel.openScanner(mode) },
                onSelectCategory = viewModel::selectCategory,
                onIncrementCart = viewModel::incrementCart,
                onDecrementCart = viewModel::decrementCart,
                onPlaceOrder = viewModel::placeOrder,
                onMarkNotificationsRead = viewModel::markNotificationsRead,
                onOpenRatingForOrder = viewModel::openRatingForOrder,
            )
            UserRole.CHEF -> ChefScreen(
                snapshot = snapshot,
                aiNoticeText = uiState.aiNoticeText,
                onBackToHub = { viewModel.selectRole(null) },
                onAcknowledgeAlert = viewModel::chefAcknowledge,
                onStartCooking = viewModel::chefStartCooking,
                onDraftReadyMessage = viewModel::getChefDraftMessage,
                onSendReadyNotification = viewModel::chefSendReadyNotification,
                onMarkServed = viewModel::markServed,
            )
            UserRole.BILLER -> BillerScreen(
                snapshot = snapshot,
                aiNoticeText = uiState.aiNoticeText,
                onBackToHub = { viewModel.selectRole(null) },
                onConfirmOrder = viewModel::billerConfirm,
                onRejectOrder = viewModel::billerReject,
            )
            UserRole.OWNER -> OwnerScreen(
                uiState = uiState,
                snapshot = snapshot,
                onBackToHub = { viewModel.selectRole(null) },
                onSendOtp = viewModel::sendOwnerOtp,
                onVerifyOtp = viewModel::verifyOwnerOtp,
                onUnlockOwnerDemo = viewModel::unlockOwnerDemoSession,
                onSaveSetup = viewModel::saveOwnerSetup,
                onAddMenuItemMonthly = viewModel::addMenuItemMonthly,
                onRemoveMenuItemMonthly = viewModel::removeMenuItemMonthly,
                onToggleAvailability = viewModel::toggleAvailability,
                onSubscribeOrRenew = viewModel::ownerSubscribeOrRenew,
                onToggleAutoRenew = viewModel::ownerToggleAutoRenew,
                onSimulateSubscriptionAlert = viewModel::ownerSimulateSubscriptionAlert,
                onMarkSubscriptionAlertsRead = viewModel::ownerMarkSubscriptionAlertsRead,
            )
        }

        // Unified QR Scanner Overlay (Order & Rating modes)
        uiState.scannerMode?.let { mode ->
            QrScannerOverlay(
                mode = mode,
                totalTables = snapshot.config?.totalTables ?: 12,
                restaurantName = snapshot.config?.restaurantName ?: "Dakshin Spice House",
                onTableScanned = viewModel::scanTableQr,
                onDismiss = viewModel::closeScanner,
            )
        }

        // Floating animated in-app notification banner (strictly hides ownerOnly alerts from other roles)
        val visibleBanner = uiState.banner?.takeIf { !it.ownerOnly || uiState.currentRole == UserRole.OWNER }
        TopAlertBanner(
            banner = visibleBanner,
            onDismiss = viewModel::dismissBanner,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 8.dp),
        )

        // Post-meal dish rating dialog
        if (uiState.ratingTargetOrder != null) {
            DishRatingDialog(
                order = uiState.ratingTargetOrder,
                menuItems = snapshot.menuItems,
                onDismiss = viewModel::dismissRatingSheet,
                onSubmitRating = viewModel::submitDishRating,
            )
        }
    }
}
