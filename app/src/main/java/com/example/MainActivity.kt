package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutUser
import com.example.data.PackageRepository
import com.example.location.CarrierLocationTracker
import com.example.notifications.PackageNotificationHelper
import com.example.ui.PackageViewModel
import com.example.ui.UiState
import com.example.ui.components.CreateShipmentDialog
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.MapExplorerScreen
import com.example.ui.screens.PackageDetailScreen
import com.example.ui.theme.CamTrackTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class HomeTab(val label: String) {
    SHIPMENTS("Shipments"),
    MAP("Live Map"),
    ALERTS("Alerts")
}

private enum class SubScreen {
    NONE,
    DETAIL
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        PackageNotificationHelper.ensureChannel(this)
        setContent {
            CamTrackTheme {
                AppRoot()
            }
        }
    }
}

@Composable
private fun AppRoot() {
    val auth = Firebase.auth
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = user.uid
        // Key composition and ViewModel strictly by UID for clean multi-account isolation
        key(uid) {
            AuthenticatedCamTrackApp(
                currentUserId = uid,
                vendorDisplayName = user.displayName ?: "",
                vendorEmail = user.email ?: ""
            )
        }
    }
}

@Composable
private fun AuthenticatedCamTrackApp(
    currentUserId: String,
    vendorDisplayName: String,
    vendorEmail: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    // ViewModel instantiated via viewModelFactory with custom Firestore database ID
    val viewModel: PackageViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                PackageViewModel(
                    repository = PackageRepository(db),
                    locationTracker = CarrierLocationTracker(app.applicationContext),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val packagesState by viewModel.packagesState.collectAsStateWithLifecycle()
    val eventsState by viewModel.selectedPackageEvents.collectAsStateWithLifecycle()
    val alertsState by viewModel.alertsState.collectAsStateWithLifecycle()
    val carrierGpsState by viewModel.carrierGpsState.collectAsStateWithLifecycle()
    val selectedPackageId by viewModel.selectedPackageId.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val statusFilter by viewModel.statusFilter.collectAsStateWithLifecycle()
    val sortOrder by viewModel.sortOrder.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val lastSenderName by viewModel.lastSenderName.collectAsStateWithLifecycle()
    val lastSenderPhone by viewModel.lastSenderPhone.collectAsStateWithLifecycle()
    val lastSenderBusiness by viewModel.lastSenderBusiness.collectAsStateWithLifecycle()

    var activeTab by rememberSaveable { mutableStateOf(HomeTab.SHIPMENTS) }
    var activeSubScreen by rememberSaveable { mutableStateOf(SubScreen.NONE) }
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var dialogOriginCity by rememberSaveable { mutableStateOf("Douala") }
    var dialogDestCity by rememberSaveable { mutableStateOf("Yaoundé") }

    var hasNotifPermission by remember {
        mutableStateOf(PackageNotificationHelper.hasNotificationPermission(context))
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
    }

    // Request POST_NOTIFICATIONS gracefully on Android 13+ once signed in
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Collect real-time status notifications and post Android notifications
    LaunchedEffect(viewModel) {
        viewModel.notificationEvents.collect { event ->
            PackageNotificationHelper.showStatusNotification(
                context = context,
                notificationId = event.id,
                title = event.title,
                body = event.body
            )
        }
    }

    // Collect user feedback snackbars
    LaunchedEffect(viewModel) {
        viewModel.userFeedback.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val packages = (packagesState as? UiState.Success)?.data.orEmpty()
    val unreadAlertsCount = ((alertsState as? UiState.Success)?.data.orEmpty()).count { it.unread }
    val selectedPackage = packages.firstOrNull { it.id == selectedPackageId }

    when (activeSubScreen) {
        SubScreen.DETAIL -> {
            if (selectedPackage != null) {
                PackageDetailScreen(
                    pkg = selectedPackage,
                    eventsState = eventsState,
                    carrierGpsState = carrierGpsState,
                    isSubmitting = isSubmitting,
                    onBack = {
                        viewModel.selectPackage(null)
                        activeSubScreen = SubScreen.NONE
                    },
                    onStartCarrierGps = { viewModel.startCarrierGpsBroadcast(selectedPackage) },
                    onStopCarrierGps = { viewModel.stopCarrierGpsBroadcast(selectedPackage) },
                    onSendSingleGpsPing = { viewModel.sendSingleCarrierGpsPing(selectedPackage) },
                    onUpdateStatus = { newStatus, location, progress, desc, notes ->
                        viewModel.updatePackageStatus(
                            pkg = selectedPackage,
                            newStatus = newStatus,
                            checkpointLocation = location,
                            progress = progress,
                            description = desc,
                            notes = notes
                        )
                    },
                    onEditDetails = { title, carrier, payment, cod, oq, ol, dq, dl, sName, sPhone, sBiz, rName, rPhone, notes ->
                        viewModel.updatePackageDetails(
                            pkg = selectedPackage,
                            itemTitle = title,
                            carrier = carrier,
                            paymentMethod = payment,
                            codAmountXaf = cod,
                            originQuarter = oq,
                            originLandmark = ol,
                            destinationQuarter = dq,
                            destinationLandmark = dl,
                            senderName = sName,
                            senderPhone = sPhone,
                            senderBusiness = sBiz,
                            receiverName = rName,
                            receiverPhone = rPhone,
                            notes = notes
                        )
                    },
                    onDeletePackage = {
                        viewModel.deletePackage(selectedPackage.id) {
                            activeSubScreen = SubScreen.NONE
                        }
                    }
                )
            } else {
                // Fallback if package was removed
                LaunchedEffect(Unit) { activeSubScreen = SubScreen.NONE }
            }
        }

        SubScreen.NONE -> {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavRail = maxWidth >= 700.dp

                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    floatingActionButton = {
                        if (activeTab == HomeTab.SHIPMENTS || activeTab == HomeTab.MAP) {
                            ExtendedFloatingActionButton(
                                onClick = { showCreateDialog = true },
                                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                                text = { Text("New Shipment") },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("fab_new_shipment")
                            )
                        }
                    },
                    bottomBar = {
                        if (!useNavRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                HomeTab.entries.forEach { tab ->
                                    val selected = activeTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { activeTab = tab },
                                        icon = { TabIcon(tab, selected, unreadAlertsCount) },
                                        label = { Text(tab.label) },
                                        modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useNavRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                HomeTab.entries.forEach { tab ->
                                    val selected = activeTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { activeTab = tab },
                                        icon = { TabIcon(tab, selected, unreadAlertsCount) },
                                        label = { Text(tab.label) },
                                        modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        when (activeTab) {
                            HomeTab.SHIPMENTS -> {
                                DashboardScreen(
                                    vendorDisplayName = vendorDisplayName,
                                    packagesState = packagesState,
                                    searchQuery = searchQuery,
                                    statusFilter = statusFilter,
                                    sortOrder = sortOrder,
                                    onSearchQueryChange = viewModel::setSearchQuery,
                                    onStatusFilterChange = viewModel::setStatusFilter,
                                    onSortOrderChange = viewModel::setSortOrder,
                                    onCopyTrackingId = { code ->
                                        viewModel.notifyUser("Copied tracking ID $code")
                                    },
                                    onOpenPackage = { id ->
                                        viewModel.selectPackage(id)
                                        activeSubScreen = SubScreen.DETAIL
                                    },
                                    onCreatePackage = { showCreateDialog = true },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            HomeTab.MAP -> {
                                MapExplorerScreen(
                                    packagesState = packagesState,
                                    carrierGpsState = carrierGpsState,
                                    onStartCarrierGps = { pkg -> viewModel.startCarrierGpsBroadcast(pkg) },
                                    onStopCarrierGps = { pkg -> viewModel.stopCarrierGpsBroadcast(pkg) },
                                    onOpenPackageDetail = { id ->
                                        viewModel.selectPackage(id)
                                        activeSubScreen = SubScreen.DETAIL
                                    },
                                    onDispatchOnRoute = { pickup, dest ->
                                        dialogOriginCity = pickup
                                        dialogDestCity = dest
                                        showCreateDialog = true
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            HomeTab.ALERTS -> {
                                AlertsScreen(
                                    vendorName = vendorDisplayName,
                                    vendorEmail = vendorEmail,
                                    hasNotificationPermission = hasNotifPermission,
                                    onRequestNotificationPermission = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    },
                                    alertsState = alertsState,
                                    onAlertClick = { alert ->
                                        if (alert.unread) {
                                            viewModel.markAlertRead(alert.id)
                                        }
                                        if (packages.any { it.id == alert.packageId }) {
                                            viewModel.selectPackage(alert.packageId)
                                            activeSubScreen = SubScreen.DETAIL
                                        }
                                    },
                                    onMarkAllRead = viewModel::markAllAlertsRead,
                                    onSignOut = {
                                        signOutUser(
                                            credentialManager = credentialManager,
                                            scope = scope
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                if (showCreateDialog) {
                    CreateShipmentDialog(
                        defaultSenderName = lastSenderName.ifBlank { vendorDisplayName },
                        defaultSenderPhone = lastSenderPhone,
                        defaultSenderBusiness = lastSenderBusiness,
                        initialOriginCity = dialogOriginCity,
                        initialDestinationCity = dialogDestCity,
                        isSubmitting = isSubmitting,
                        onDismiss = { showCreateDialog = false },
                        onSubmit = { input ->
                            viewModel.createPackage(input) {
                                showCreateDialog = false
                                activeTab = HomeTab.SHIPMENTS
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun TabIcon(
    tab: HomeTab,
    selected: Boolean,
    unreadAlertsCount: Int
) {
    val icon = when (tab) {
        HomeTab.SHIPMENTS -> if (selected) Icons.Filled.LocalShipping else Icons.Outlined.LocalShipping
        HomeTab.MAP -> if (selected) Icons.Filled.Map else Icons.Outlined.Map
        HomeTab.ALERTS -> if (selected) Icons.Filled.Notifications else Icons.Outlined.Notifications
    }
    if (tab == HomeTab.ALERTS && unreadAlertsCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(if (unreadAlertsCount > 9) "9+" else unreadAlertsCount.toString())
                }
            }
        ) {
            Icon(icon, contentDescription = tab.label)
        }
    } else {
        Icon(icon, contentDescription = tab.label)
    }
}
