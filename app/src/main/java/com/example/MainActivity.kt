package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.*
import com.example.domain.OrderStatus
import com.example.ui.screens.*
import com.example.ui.state.DinamoViewModel
import com.example.ui.state.DinamoWorkspaceBundle
import com.example.ui.state.UiState
import com.example.ui.theme.DinamoSportTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DinamoSportTheme {
                DinamoRootApp()
            }
        }
    }
}

private enum class MainTab(
    val label: String,
    val icon: ImageVector,
    val testTag: String,
) {
    DASHBOARD("Accueil", Icons.Rounded.Dashboard, "nav_accueil"),
    ORDERS("Commandes", Icons.Rounded.ShoppingBag, "nav_commandes"),
    CUSTOMERS("Clients", Icons.Rounded.People, "nav_clients"),
    CATALOG("Catalogue", Icons.Rounded.Inventory2, "nav_catalogue"),
    MORE("Plus", Icons.Rounded.Apps, "nav_plus"),
}

@Composable
fun DinamoRootApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val currentUser by Firebase.auth.authStateFlow().collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    var autoSignInChecked by remember { mutableStateOf(Firebase.auth.currentUser != null) }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { autoSignInChecked = true },
                onUnauthenticated = { autoSignInChecked = true },
                scope = scope
            )
        } else {
            autoSignInChecked = true
        }
    }

    val user = currentUser
    if (!autoSignInChecked && user == null) {
        Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
        return
    }

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
        return
    }

    key(user.uid) {
        val viewModel: DinamoViewModel = viewModel(
            key = "dinamo_vm_${user.uid}",
            factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val wsRepo = DinamoWorkspaceRepository(context.applicationContext)
                    val opsRepo = DinamoOperationsRepository(wsRepo.db)
                    val impRepo = DinamoImportRepository(wsRepo.db)
                    return DinamoViewModel(wsRepo, opsRepo, impRepo, user.uid) as T
                }
            }
        )

        val appState by viewModel.appState.collectAsStateWithLifecycle()
        val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
        val selectedPeriod by viewModel.selectedPeriod.collectAsStateWithLifecycle()
        val customRange by viewModel.customPeriodRange.collectAsStateWithLifecycle()
        val snackbarHostState = remember { SnackbarHostState() }

        LaunchedEffect(viewModel) {
            viewModel.feedback.collect { fb ->
                snackbarHostState.showSnackbar(
                    message = fb.message,
                    duration = if (fb.isError) SnackbarDuration.Long else SnackbarDuration.Short
                )
            }
        }

        val handleSignOut: () -> Unit = {
            signOut(credentialManager = credentialManager, scope = scope)
        }

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                )
            }
        ) { outerPadding ->
            Box(modifier = Modifier.fillMaxSize().padding(outerPadding)) {
                when (val state = appState) {
                    is UiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = "Synchronisation DINAMO SPORT...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    is UiState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.safeDrawing)
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CloudOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = "Connexion cloud interrompue",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(onClick = handleSignOut) {
                                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Se déconnecter")
                                }
                            }
                        }
                    }

                    is UiState.Success -> {
                        val bundle = state.data
                        val ws = bundle.workspace
                        if (ws == null) {
                            val defaultName = user.displayName?.takeIf { it.isNotBlank() }
                                ?: user.email?.substringBefore("@")
                                ?: "Associé"
                            WorkspaceSetupScreen(
                                defaultDisplayName = defaultName,
                                isBusy = isBusy,
                                onCreateWorkspace = { wsName, pName ->
                                    viewModel.createWorkspace(wsName, pName)
                                },
                                onJoinWorkspace = { code, pName ->
                                    viewModel.joinWorkspace(code, pName)
                                },
                                onSignOut = handleSignOut
                            )
                        } else {
                            DinamoAuthenticatedShell(
                                bundle = bundle,
                                viewModel = viewModel,
                                isBusy = isBusy,
                                selectedPeriod = selectedPeriod,
                                customRange = customRange,
                                onSignOut = handleSignOut
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DinamoAuthenticatedShell(
    bundle: DinamoWorkspaceBundle,
    viewModel: DinamoViewModel,
    isBusy: Boolean,
    selectedPeriod: com.example.domain.ReportPeriod,
    customRange: Pair<Long, Long>?,
    onSignOut: () -> Unit,
) {
    val ws = bundle.workspace ?: return

    var selectedTab by remember { mutableStateOf(MainTab.DASHBOARD) }
    var creatingOrder by remember { mutableStateOf(false) }
    var ordersStatusFilter by remember { mutableStateOf<OrderStatus?>(null) }
    var catalogInitialTab by remember { mutableStateOf(0) }
    var moreSection by remember { mutableStateOf(MoreSection.HUB) }

    if (creatingOrder) {
        BackHandler { creatingOrder = false }
        CreateOrderScreen(
            bundle = bundle,
            isBusy = isBusy,
            onBack = { creatingOrder = false },
            onSubmitOrder = { customerId, cName, cPhone, cInsta, wilaya, addr, carrierId, carrierName, mode, track, fee, disc, adj, adjReason, initStatus, notes, lines ->
                viewModel.createOrder(
                    bundle = bundle,
                    customerId = customerId,
                    customerName = cName,
                    customerPhone = cPhone,
                    customerInstagram = cInsta,
                    wilaya = wilaya,
                    address = addr,
                    carrierId = carrierId,
                    carrierName = carrierName,
                    deliveryMode = mode,
                    trackingRef = track,
                    shippingFeeDa = fee,
                    discountDa = disc,
                    manualAdjustmentDa = adj,
                    manualAdjustmentReason = adjReason,
                    initialStatus = initStatus,
                    notes = notes,
                    lines = lines,
                    onCreated = {
                        creatingOrder = false
                        selectedTab = MainTab.ORDERS
                    }
                )
            }
        )
        return
    }

    if (selectedTab == MainTab.MORE && moreSection != MoreSection.HUB) {
        when (moreSection) {
            MoreSection.CARRIERS -> CarriersScreen(
                bundle = bundle,
                onBack = { moreSection = MoreSection.HUB },
                onSaveCarrier = { existingId, name, phone, contact, notes, active ->
                    viewModel.saveCarrier(ws.id, ws.memberUids, existingId, name, phone, contact, notes, active)
                },
                onSaveRate = { existingId, carrierId, wilaya, mode, fee ->
                    viewModel.saveCarrierRate(ws.id, ws.memberUids, existingId, carrierId, wilaya, mode, fee)
                },
                onDeleteRate = { rateId ->
                    viewModel.deleteCarrierRate(ws.id, rateId)
                }
            )

            MoreSection.SUPPLIERS -> SuppliersPurchasesScreen(
                bundle = bundle,
                onBack = { moreSection = MoreSection.HUB },
                onSaveSupplier = { existingId, name, phone, contact, addr, notes, active ->
                    viewModel.saveSupplier(ws.id, ws.memberUids, existingId, name, phone, contact, addr, notes, active)
                },
                onCreatePurchase = { sup, date, extra, paid, validate, ref, notes, lines ->
                    viewModel.createPurchase(ws.id, ws.memberUids, sup, date, extra, paid, validate, ref, notes, lines)
                },
                onValidatePurchase = { p ->
                    viewModel.validatePurchase(bundle, p)
                },
                onUpdatePurchasePayment = { p, newPaid ->
                    viewModel.updatePurchasePayment(ws.id, p, newPaid)
                }
            )

            MoreSection.FINANCES -> FinancesExpensesScreen(
                bundle = bundle,
                onBack = { moreSection = MoreSection.HUB },
                onAddExpense = { cat, amt, date, desc, ref, receipt ->
                    viewModel.addExpense(ws.id, ws.memberUids, cat, amt, date, desc, ref, receipt)
                },
                onDeleteExpense = { expId ->
                    viewModel.deleteExpense(ws.id, expId)
                }
            )

            MoreSection.PARTNERS -> PartnersAccountsScreen(
                bundle = bundle,
                onBack = { moreSection = MoreSection.HUB },
                onAddPartnerTx = { key, name, type, amt, date, reason, receipt ->
                    viewModel.addPartnerTransaction(ws.id, ws.memberUids, key, name, type, amt, date, reason, receipt)
                },
                onAddProfitDistribution = { key, name, amt, date, periodLabel, notes ->
                    viewModel.addProfitDistribution(ws.id, ws.memberUids, key, name, amt, date, periodLabel, notes)
                }
            )

            MoreSection.REPORTS -> ReportsScreen(
                bundle = bundle,
                onBack = { moreSection = MoreSection.HUB }
            )

            MoreSection.SETTINGS -> ImportAndSettingsScreen(
                bundle = bundle,
                isBusy = isBusy,
                onBack = { moreSection = MoreSection.HUB },
                onUpdateSettings = { newSettings -> viewModel.updateSettings(ws.id, newSettings) },
                onUpdatePartnerNames = { a, b -> viewModel.updatePartnerNames(ws.id, a, b) },
                onSyncMembers = { workspace -> viewModel.syncMembers(workspace) },
                onImportVariants = { rows -> viewModel.importVariants(bundle, rows) },
                onImportOrders = { rows -> viewModel.importOrders(bundle, rows) },
                onSignOut = onSignOut
            )

            MoreSection.HUB -> Unit
        }
        return
    }

    if (selectedTab != MainTab.DASHBOARD) {
        BackHandler {
            selectedTab = MainTab.DASHBOARD
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        val activeContent: @Composable (Modifier) -> Unit = { contentMod ->
            when (selectedTab) {
                MainTab.DASHBOARD -> DashboardScreen(
                    bundle = bundle,
                    selectedPeriod = selectedPeriod,
                    customRange = customRange,
                    onSelectPeriod = { period, range -> viewModel.setPeriod(period, range) },
                    onNewOrderClick = { creatingOrder = true },
                    onOpenOrdersWithStatus = { st ->
                        ordersStatusFilter = st
                        selectedTab = MainTab.ORDERS
                    },
                    onOpenLowStock = {
                        catalogInitialTab = 1
                        selectedTab = MainTab.CATALOG
                    },
                    modifier = contentMod
                )

                MainTab.ORDERS -> OrdersScreen(
                    bundle = bundle,
                    initialStatusFilter = ordersStatusFilter,
                    onClearInitialStatus = { ordersStatusFilter = null },
                    onNewOrderClick = { creatingOrder = true },
                    onChangeOrderStatus = { order, target, comment ->
                        viewModel.updateOrderStatus(bundle, order, target, comment)
                    },
                    onUpdateOrderDetails = { orderId, cId, cName, mode, track, fee, disc, adj, adjReason, subtotal, paid, notes ->
                        viewModel.updateOrderDetails(
                            ws.id, orderId, cId, cName, mode, track, fee, disc, adj, adjReason, subtotal, paid, notes
                        )
                    },
                    onDuplicateOrder = { order, items ->
                        viewModel.duplicateOrder(bundle, order, items)
                    },
                    onDeleteOrder = { order, items, history ->
                        viewModel.deleteOrder(ws.id, ws.memberUids, order, items, history)
                    },
                    modifier = contentMod
                )

                MainTab.CUSTOMERS -> CustomersScreen(
                    bundle = bundle,
                    onSaveCustomer = { existingId, name, phone, insta, wilaya, addresses, notes ->
                        viewModel.saveCustomer(ws.id, ws.memberUids, existingId, name, phone, insta, wilaya, addresses, notes)
                    },
                    onDeleteCustomer = { customer ->
                        viewModel.deleteCustomer(ws.id, customer)
                    },
                    modifier = contentMod
                )

                MainTab.CATALOG -> CatalogStockScreen(
                    bundle = bundle,
                    initialTab = catalogInitialTab,
                    onSaveProduct = { existingId, ref, name, type, desc, comp, active, notes ->
                        viewModel.saveProduct(ws.id, ws.memberUids, existingId, ref, name, type, desc, comp, active, notes)
                    },
                    onSaveVariant = { existingId, pId, pName, sku, size, color, extra, sale, buy, stock, thresh, active ->
                        viewModel.saveVariant(ws.id, ws.memberUids, existingId, pId, pName, sku, size, color, extra, sale, buy, stock, thresh, active)
                    },
                    onAdjustStock = { variantId, delta, reason ->
                        viewModel.adjustStock(ws.id, ws.memberUids, variantId, delta, reason, bundle.settings.allowNegativeStock)
                    },
                    modifier = contentMod
                )

                MainTab.MORE -> MoreHubScreen(
                    bundle = bundle,
                    onNavigateSection = { sec -> moreSection = sec },
                    modifier = contentMod
                )
            }
        }

        if (useRail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            ) {
                NavigationRail {
                    Spacer(Modifier.height(8.dp))
                    MainTab.entries.forEach { tab ->
                        NavigationRailItem(
                            selected = selectedTab == tab,
                            onClick = {
                                if (tab != MainTab.CATALOG) catalogInitialTab = 0
                                if (tab == MainTab.MORE) moreSection = MoreSection.HUB
                                selectedTab = tab
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = {
                                Text(
                                    tab.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
                activeContent(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar {
                        MainTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = selectedTab == tab,
                                onClick = {
                                    if (tab != MainTab.CATALOG) catalogInitialTab = 0
                                    if (tab == MainTab.MORE) moreSection = MoreSection.HUB
                                    selectedTab = tab
                                },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = {
                                    Text(
                                        tab.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            ) { innerPadding ->
                activeContent(Modifier.fillMaxSize().padding(innerPadding))
            }
        }
    }
}
