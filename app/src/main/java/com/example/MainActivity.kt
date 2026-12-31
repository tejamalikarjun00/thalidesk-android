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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.FirebaseAiRepository
import com.example.data.firebase.configureAppCheck
import com.example.data.model.UserRole
import com.example.data.repository.FirestoreAnnaRepository
import com.example.ui.AnnaViewModel
import com.example.ui.components.TopAlertBanner
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BillerScreen
import com.example.ui.screens.ChefScreen
import com.example.ui.screens.CustomerScreen
import com.example.ui.screens.DishRatingDialog
import com.example.ui.screens.OwnerScreen
import com.example.ui.screens.QrScannerOverlay
import com.example.ui.screens.RoleHubScreen
import com.example.ui.screens.signOutFromApp
import com.example.ui.theme.AnnaAiTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure App Check with launch intent before any UI, ViewModel, or Firebase operations.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            AnnaAiTheme {
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

                DisposableEffect(Unit) {
                    val listener = FirebaseAuth.AuthStateListener { auth ->
                        currentUser = auth.currentUser
                    }
                    Firebase.auth.addAuthStateListener(listener)
                    onDispose { Firebase.auth.removeAuthStateListener(listener) }
                }

                val user = currentUser
                if (user == null) {
                    AuthScreen()
                } else {
                    val uid = user.uid
                    key(uid) {
                        val db = remember(context) {
                            FirebaseFirestore.getInstance(
                                context.getString(R.string.firestore_database_id)
                            )
                        }
                        val vm: AnnaViewModel = viewModel(
                            key = uid,
                            factory = viewModelFactory {
                                initializer {
                                    AnnaViewModel(
                                        appContext = context.applicationContext,
                                        repository = FirestoreAnnaRepository(
                                            db = db,
                                            aiRepository = FirebaseAiRepository(),
                                        ),
                                    )
                                }
                            },
                        )
                        AnnaAiApp(
                            viewModel = vm,
                            onSignOut = {
                                scope.launch {
                                    signOutFromApp(context)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AnnaAiApp(
    viewModel: AnnaViewModel,
    onSignOut: () -> Unit,
) {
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
                onSignOut = onSignOut,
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
