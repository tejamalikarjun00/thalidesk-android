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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.FirebaseAiRepository
import com.example.data.billing.PlayBillingManager
import com.example.data.firebase.configureAppCheck
import com.example.data.model.UserRole
import com.example.data.repository.FirestoreAnnaRepository
import com.example.data.repository.RestaurantTeamRepository
import com.example.data.repository.WorkspaceSession
import com.example.ui.AnnaViewModel
import com.example.ui.components.TopAlertBanner
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BillerScreen
import com.example.ui.screens.ChefScreen
import com.example.ui.screens.CustomerScreen
import com.example.ui.screens.DishRatingDialog
import com.example.ui.screens.JoinRestaurantDialog
import com.example.ui.screens.OwnerScreen
import com.example.ui.screens.QrScannerOverlay
import com.example.ui.screens.RoleHubScreen
import com.example.ui.screens.findActivity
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
                        val teamRepo = remember(db) { RestaurantTeamRepository(db) }
                        var showJoinDialog by remember { mutableStateOf(false) }
                        var activeSession by remember(uid) {
                            mutableStateOf(
                                WorkspaceSession(
                                    restaurantId = uid,
                                    role = UserRole.OWNER,
                                    restaurantName = "",
                                )
                            )
                        }

                        LaunchedEffect(uid, teamRepo) {
                            teamRepo.observeMyWorkspaceProfile(uid) { /* Fallback cleanly to own workspace */ }
                                .collect { profile ->
                                    if (profile == null || profile.activeRestaurantId.isBlank() || profile.activeRestaurantId == uid) {
                                        activeSession = WorkspaceSession(uid, UserRole.OWNER, "")
                                    } else {
                                        val verifiedRole = teamRepo.verifyMembershipStillActive(profile.activeRestaurantId)
                                        if (verifiedRole != null) {
                                            activeSession = WorkspaceSession(
                                                restaurantId = profile.activeRestaurantId,
                                                role = verifiedRole,
                                                restaurantName = profile.activeRestaurantName,
                                                inviteCodeUsed = profile.inviteCodeUsed,
                                            )
                                        } else {
                                            Toast.makeText(
                                                context,
                                                "Your access to ${profile.activeRestaurantName.ifBlank { "that restaurant" }} ended. Returned to your own workspace.",
                                                Toast.LENGTH_LONG,
                                            ).show()
                                            teamRepo.leaveJoinedRestaurant(profile.activeRestaurantId)
                                            activeSession = WorkspaceSession(uid, UserRole.OWNER, "")
                                        }
                                    }
                                }
                        }

                        val session = activeSession
                        val vmKey = "$uid:${session.restaurantId}:${session.role.name}"
                        key(vmKey) {
                            val vm: AnnaViewModel = viewModel(
                                key = vmKey,
                                factory = viewModelFactory {
                                    initializer {
                                        AnnaViewModel(
                                            appContext = context.applicationContext,
                                            repository = FirestoreAnnaRepository(
                                                db = db,
                                                aiRepository = FirebaseAiRepository(),
                                                workspaceIdOverride = session.restaurantId,
                                                isOwnerWorkspace = session.isOwnerWorkspace,
                                            ),
                                            teamRepository = teamRepo,
                                            ownerUid = uid,
                                            lockedStaffRole = if (session.isOwnerWorkspace) null else session.role,
                                        )
                                    }
                                },
                            )
                            val billingManager = remember(uid, session.isOwnerWorkspace) {
                                if (session.isOwnerWorkspace) {
                                    PlayBillingManager(
                                        context = context.applicationContext,
                                        onVerifiedPurchase = { verifiedSub ->
                                            vm.onPlaySubscriptionVerified(verifiedSub)
                                        },
                                    )
                                } else null
                            }
                            val lifecycleOwner = LocalLifecycleOwner.current
                            DisposableEffect(billingManager, lifecycleOwner) {
                                billingManager?.connectAndRefresh()
                                val observer = LifecycleEventObserver { _, event ->
                                    if (event == Lifecycle.Event.ON_RESUME) {
                                        billingManager?.connectAndRefresh()
                                        if (!session.isOwnerWorkspace) {
                                            scope.launch {
                                                val stillValid = teamRepo.verifyMembershipStillActive(session.restaurantId)
                                                if (stillValid == null) {
                                                    Toast.makeText(
                                                        context,
                                                        "Your access was paused or revoked by the owner.",
                                                        Toast.LENGTH_LONG,
                                                    ).show()
                                                    teamRepo.leaveJoinedRestaurant(session.restaurantId)
                                                    activeSession = WorkspaceSession(uid, UserRole.OWNER, "")
                                                }
                                            }
                                        }
                                    }
                                }
                                lifecycleOwner.lifecycle.addObserver(observer)
                                onDispose {
                                    lifecycleOwner.lifecycle.removeObserver(observer)
                                    billingManager?.endConnection()
                                }
                            }
                            AnnaAiApp(
                                firebaseUid = uid,
                                viewModel = vm,
                                billingManager = billingManager,
                                onOpenJoinRestaurant = { showJoinDialog = true },
                                onLeaveRestaurant = {
                                    scope.launch {
                                        teamRepo.leaveJoinedRestaurant(session.restaurantId)
                                        activeSession = WorkspaceSession(uid, UserRole.OWNER, "")
                                    }
                                },
                                onSignOut = {
                                    scope.launch {
                                        signOutFromApp(context)
                                    }
                                },
                            )
                        }

                        if (showJoinDialog) {
                            JoinRestaurantDialog(
                                teamRepository = teamRepo,
                                onJoined = { joinedSession ->
                                    showJoinDialog = false
                                    activeSession = joinedSession
                                    Toast.makeText(
                                        context,
                                        "Joined ${joinedSession.restaurantName} as ${joinedSession.role.label}!",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                },
                                onDismiss = { showJoinDialog = false },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnnaAiApp(
    firebaseUid: String,
    viewModel: AnnaViewModel,
    billingManager: PlayBillingManager?,
    onOpenJoinRestaurant: () -> Unit,
    onLeaveRestaurant: () -> Unit,
    onSignOut: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snapshot by viewModel.dataState.collectAsStateWithLifecycle()
    val invites by viewModel.invitesState.collectAsStateWithLifecycle()
    val members by viewModel.membersState.collectAsStateWithLifecycle()
    val billingState = if (billingManager != null) {
        billingManager.state.collectAsStateWithLifecycle().value
    } else {
        com.example.data.billing.PlayBillingState()
    }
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
        val displayedRole = if (viewModel.lockedStaffRole != null && uiState.currentRole == UserRole.OWNER) {
            null
        } else uiState.currentRole

        when (displayedRole) {
            null -> RoleHubScreen(
                snapshot = snapshot,
                aiNoticeText = uiState.aiNoticeText,
                lockedStaffRole = viewModel.lockedStaffRole,
                onSelectRole = { role -> viewModel.selectRole(role) },
                onOpenScanner = { mode -> viewModel.openScanner(mode) },
                onOpenJoinRestaurant = onOpenJoinRestaurant,
                onLeaveRestaurant = onLeaveRestaurant,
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
                invites = invites,
                members = members,
                onBackToHub = { viewModel.selectRole(null) },
                onPhoneVerified = viewModel::onOwnerPhoneVerified,
                onGenerateInvite = viewModel::generateStaffInvite,
                onToggleInviteActive = viewModel::toggleInviteActive,
                onDeleteInvite = viewModel::deleteInvite,
                onToggleMemberActive = viewModel::toggleMemberActive,
                onRemoveMember = viewModel::removeMember,
                onSaveSetup = viewModel::saveOwnerSetup,
                onAddMenuItemMonthly = viewModel::addMenuItemMonthly,
                onRemoveMenuItemMonthly = viewModel::removeMenuItemMonthly,
                onToggleAvailability = viewModel::toggleAvailability,
                billingState = billingState,
                onLaunchPlaySubscription = { plan ->
                    billingManager?.launchSubscriptionFlow(
                        activity = context.findActivity(),
                        plan = plan,
                        firebaseUid = firebaseUid,
                    )
                },
                onRestorePurchases = { billingManager?.restorePurchases() },
                onManageInPlayStore = { sku -> PlayBillingManager.openManageSubscriptions(context, sku) },
                onRefreshBilling = { billingManager?.connectAndRefresh() },
                onToggleAutoRenew = viewModel::ownerToggleAutoRenew,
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
