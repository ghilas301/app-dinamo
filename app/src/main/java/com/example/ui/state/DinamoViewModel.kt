package com.example.ui.state

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DinamoImportRepository
import com.example.data.DinamoOperationsRepository
import com.example.data.DinamoWorkspaceRepository
import com.example.data.ImportReport
import com.example.data.friendlyFirestoreErrorMessage
import com.example.domain.*
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class UiFeedback(
    val message: String,
    val isError: Boolean = false,
)

data class DinamoWorkspaceBundle(
    val userProfile: UserProfile? = null,
    val workspace: Workspace? = null,
    val settings: BusinessSettings = BusinessSettings(),
    val customers: List<Customer> = emptyList(),
    val products: List<Product> = emptyList(),
    val variants: List<ProductVariant> = emptyList(),
    val orders: List<Order> = emptyList(),
    val orderItems: List<OrderItem> = emptyList(),
    val orderHistory: List<OrderStatusHistory> = emptyList(),
    val carriers: List<Carrier> = emptyList(),
    val carrierRates: List<CarrierRate> = emptyList(),
    val suppliers: List<Supplier> = emptyList(),
    val purchases: List<Purchase> = emptyList(),
    val purchaseItems: List<PurchaseItem> = emptyList(),
    val stockMovements: List<StockMovement> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val partnerTransactions: List<PartnerTransaction> = emptyList(),
    val profitDistributions: List<ProfitDistribution> = emptyList(),
    val auditLogs: List<AuditLog> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class DinamoViewModel(
    private val workspaceRepo: DinamoWorkspaceRepository,
    private val opsRepo: DinamoOperationsRepository,
    private val importRepo: DinamoImportRepository,
    val currentUserId: String,
) : ViewModel() {

    private val _feedback = MutableSharedFlow<UiFeedback>(extraBufferCapacity = 16)
    val feedback = _feedback.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy = _isBusy.asStateFlow()

    private val _selectedPeriod = MutableStateFlow(ReportPeriod.THIS_MONTH)
    val selectedPeriod = _selectedPeriod.asStateFlow()

    private val _customPeriodRange = MutableStateFlow<Pair<Long, Long>?>(null)
    val customPeriodRange = _customPeriodRange.asStateFlow()

    private var lastSyncedMemberKey: String = ""

    init {
        viewModelScope.launch {
            workspaceRepo.ensureUserProfile()
        }
    }

    private fun <T> Flow<T>.toSafeUiState(label: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val fsErr = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsErr == null && error is CancellationException) throw error
                val rootError = fsErr ?: error
                Log.w("DinamoVM", "Erreur flux $label", rootError)
                emit(UiState.Error(friendlyFirestoreErrorMessage(rootError)))
            }

    private val workspacesFlow = workspaceRepo.observeWorkspaces(currentUserId)
    private val userProfileFlow = workspaceRepo.observeUserProfile(currentUserId)

    val appState: StateFlow<UiState<DinamoWorkspaceBundle>> =
        combine(userProfileFlow, workspacesFlow) { profile, workspaces ->
            val activeWs = workspaces.firstOrNull { it.id == profile?.activeWorkspaceId }
                ?: workspaces.firstOrNull()
            profile to activeWs
        }.flatMapLatest { (profile, ws) ->
            if (ws == null) {
                flowOf(DinamoWorkspaceBundle(userProfile = profile, workspace = null))
            } else {
                // Trigger automatic partner member backfill if a second partner joined
                val memberKey = "${ws.id}:${ws.memberUids.sorted().joinToString(",")}"
                if (ws.memberUids.size > 1 && memberKey != lastSyncedMemberKey) {
                    lastSyncedMemberKey = memberKey
                    viewModelScope.launch {
                        workspaceRepo.syncWorkspaceMembersAcrossCollections(ws)
                    }
                }

                val coreFlow = combine(
                    workspaceRepo.observeSettings(ws.id, currentUserId),
                    opsRepo.observeCustomers(ws.id, currentUserId),
                    opsRepo.observeProducts(ws.id, currentUserId),
                    opsRepo.observeVariants(ws.id, currentUserId),
                    opsRepo.observeOrders(ws.id, currentUserId),
                ) { settings, customers, products, variants, orders ->
                    DinamoWorkspaceBundle(
                        userProfile = profile,
                        workspace = ws,
                        settings = settings ?: BusinessSettings(),
                        customers = customers.sortedBy { it.name.lowercase() },
                        products = products.sortedBy { it.name.lowercase() },
                        variants = variants.sortedBy { it.sku.lowercase() },
                        orders = orders.sortedByDescending { it.createdAt ?: Timestamp(0, 0) },
                    )
                }

                val logisticsFlow = combine(
                    opsRepo.observeOrderItems(ws.id, currentUserId),
                    opsRepo.observeOrderStatusHistory(ws.id, currentUserId),
                    opsRepo.observeCarriers(ws.id, currentUserId),
                    opsRepo.observeCarrierRates(ws.id, currentUserId),
                    opsRepo.observeStockMovements(ws.id, currentUserId),
                ) { orderItems, history, carriers, rates, movements ->
                    arrayOf(
                        orderItems,
                        history.sortedByDescending { it.createdAt ?: Timestamp(0, 0) },
                        carriers.sortedBy { it.name.lowercase() },
                        rates,
                        movements.sortedByDescending { it.createdAt ?: Timestamp(0, 0) },
                    )
                }

                val supplyFinanceFlow = combine(
                    opsRepo.observeSuppliers(ws.id, currentUserId),
                    opsRepo.observePurchases(ws.id, currentUserId),
                    opsRepo.observePurchaseItems(ws.id, currentUserId),
                    opsRepo.observeExpenses(ws.id, currentUserId),
                    opsRepo.observePartnerTransactions(ws.id, currentUserId),
                    opsRepo.observeProfitDistributions(ws.id, currentUserId),
                    opsRepo.observeAuditLogs(ws.id, currentUserId),
                ) { arr ->
                    arr
                }

                @Suppress("UNCHECKED_CAST")
                combine(coreFlow, logisticsFlow, supplyFinanceFlow) { core, logArr, finArr ->
                    core.copy(
                        orderItems = logArr[0] as List<OrderItem>,
                        orderHistory = logArr[1] as List<OrderStatusHistory>,
                        carriers = logArr[2] as List<Carrier>,
                        carrierRates = logArr[3] as List<CarrierRate>,
                        stockMovements = logArr[4] as List<StockMovement>,
                        suppliers = (finArr[0] as List<Supplier>).sortedBy { it.name.lowercase() },
                        purchases = (finArr[1] as List<Purchase>).sortedByDescending { it.createdAt ?: Timestamp(0, 0) },
                        purchaseItems = finArr[2] as List<PurchaseItem>,
                        expenses = (finArr[3] as List<Expense>).sortedByDescending { it.expenseDate },
                        partnerTransactions = (finArr[4] as List<PartnerTransaction>).sortedByDescending { it.txDate },
                        profitDistributions = (finArr[5] as List<ProfitDistribution>).sortedByDescending { it.distDate },
                        auditLogs = (finArr[6] as List<AuditLog>).sortedByDescending { it.createdAt ?: Timestamp(0, 0) },
                    )
                }
            }
        }
            .toSafeUiState("DinamoBundle")
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    fun setPeriod(period: ReportPeriod, customRange: Pair<Long, Long>? = null) {
        _selectedPeriod.value = period
        if (customRange != null) _customPeriodRange.value = customRange
    }

    private fun emitResult(result: Result<*>, successMessage: String) {
        result.onSuccess {
            _feedback.tryEmit(UiFeedback(successMessage, isError = false))
        }.onFailure { err ->
            _feedback.tryEmit(UiFeedback(friendlyFirestoreErrorMessage(err), isError = true))
        }
    }

    fun emitMessage(message: String, isError: Boolean = false) {
        _feedback.tryEmit(UiFeedback(message, isError))
    }

    private fun runMutation(successMessage: String, block: suspend () -> Result<*>) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = block()
                emitResult(res, successMessage)
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun createWorkspace(name: String, partnerName: String) =
        runMutation("Espace DINAMO SPORT créé et synchronisé.") {
            workspaceRepo.createWorkspace(name, partnerName)
        }

    fun joinWorkspace(code: String, partnerName: String) =
        runMutation("Vous avez rejoint l'espace DINAMO SPORT.") {
            workspaceRepo.joinWorkspaceByInviteCode(code, partnerName)
        }

    fun syncMembers(workspace: Workspace) = viewModelScope.launch {
        _isBusy.value = true
        try {
            val res = workspaceRepo.syncWorkspaceMembersAcrossCollections(workspace)
            res.onSuccess { count ->
                emitMessage("Synchronisation terminée ($count enregistrements mis à jour).")
            }.onFailure { err ->
                emitMessage(friendlyFirestoreErrorMessage(err), isError = true)
            }
        } finally {
            _isBusy.value = false
        }
    }

    fun updateSettings(wsId: String, settings: BusinessSettings) =
        runMutation("Paramètres enregistrés.") {
            workspaceRepo.updateBusinessSettings(wsId, settings)
        }

    fun updatePartnerNames(wsId: String, nameA: String, nameB: String) =
        runMutation("Noms des associés mis à jour.") {
            workspaceRepo.updatePartnerNames(wsId, nameA, nameB)
        }

    fun saveCustomer(
        wsId: String,
        members: List<String>,
        existingId: String?,
        name: String,
        phone: String,
        instagram: String,
        wilaya: String,
        addresses: List<String>,
        notes: String,
    ) = runMutation(if (existingId == null) "Client ajouté." else "Fiche client mise à jour.") {
        opsRepo.saveCustomer(wsId, members, existingId, name, phone, instagram, wilaya, addresses, notes)
    }

    fun deleteCustomer(wsId: String, customer: Customer) =
        runMutation("Fiche client supprimée. Les commandes historiques sont conservées.") {
            opsRepo.deleteCustomer(wsId, customer)
        }

    fun saveProduct(
        wsId: String,
        members: List<String>,
        existingId: String?,
        reference: String,
        name: String,
        type: String,
        description: String,
        compositionRule: String,
        active: Boolean,
        notes: String,
    ) = runMutation(if (existingId == null) "Produit créé." else "Produit mis à jour.") {
        opsRepo.saveProduct(wsId, members, existingId, reference, name, type, description, compositionRule, active, notes)
    }

    fun saveVariant(
        wsId: String,
        members: List<String>,
        existingId: String?,
        productId: String,
        productName: String,
        sku: String,
        size: String,
        color: String,
        extraAttributes: String,
        salePriceDa: Double,
        purchasePriceDa: Double,
        initialStock: Long,
        lowStockThreshold: Long,
        active: Boolean,
    ) = runMutation(if (existingId == null) "Variante créée." else "Variante mise à jour.") {
        opsRepo.saveVariant(
            wsId, members, existingId, productId, productName, sku, size, color,
            extraAttributes, salePriceDa, purchasePriceDa, initialStock, lowStockThreshold, active
        )
    }

    fun adjustStock(
        wsId: String,
        members: List<String>,
        variantId: String,
        delta: Long,
        reason: String,
        allowNegativeStock: Boolean,
    ) = runMutation("Mouvement de stock enregistré.") {
        opsRepo.adjustStockAtomic(wsId, members, variantId, delta, reason, allowNegativeStock)
    }

    fun createOrder(
        bundle: DinamoWorkspaceBundle,
        customerId: String?,
        customerName: String,
        customerPhone: String,
        customerInstagram: String,
        wilaya: String,
        address: String,
        carrierId: String,
        carrierName: String,
        deliveryMode: DeliveryMode,
        trackingRef: String,
        shippingFeeDa: Double,
        discountDa: Double,
        manualAdjustmentDa: Double,
        manualAdjustmentReason: String,
        initialStatus: OrderStatus,
        notes: String,
        lines: List<OrderLineDraft>,
        onCreated: () -> Unit,
    ) {
        val ws = bundle.workspace ?: return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = opsRepo.createOrderAtomic(
                    wsId = ws.id,
                    memberUids = ws.memberUids,
                    settings = bundle.settings,
                    customerId = customerId,
                    customerName = customerName,
                    customerPhone = customerPhone,
                    customerInstagram = customerInstagram,
                    wilaya = wilaya,
                    address = address,
                    carrierId = carrierId,
                    carrierName = carrierName,
                    deliveryMode = deliveryMode,
                    trackingRef = trackingRef,
                    shippingFeeDa = shippingFeeDa,
                    discountDa = discountDa,
                    manualAdjustmentDa = manualAdjustmentDa,
                    manualAdjustmentReason = manualAdjustmentReason,
                    initialStatus = initialStatus,
                    notes = notes,
                    lines = lines
                )
                emitResult(res, "Commande enregistrée dans le cloud.")
                if (res.isSuccess) onCreated()
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun duplicateOrder(bundle: DinamoWorkspaceBundle, order: Order, items: List<OrderItem>) {
        val ws = bundle.workspace ?: return
        if (items.isEmpty()) {
            emitMessage("Impossible de dupliquer une commande sans articles.", isError = true)
            return
        }
        val drafts = items.map { item ->
            val liveVariant = bundle.variants.firstOrNull { it.id == item.variantId }
            OrderLineDraft(
                productId = item.productId,
                variantId = item.variantId,
                productName = item.productName,
                variantSku = item.variantSku,
                size = item.size,
                color = item.color,
                quantity = item.quantity,
                catalogPriceDa = liveVariant?.salePriceDa ?: item.catalogPriceDa,
                appliedPriceDa = liveVariant?.salePriceDa ?: item.appliedPriceDa,
                purchaseCostSnapshotDa = liveVariant?.purchasePriceDa ?: item.purchaseCostSnapshotDa,
                lineDiscountDa = item.lineDiscountDa,
                notes = item.notes
            )
        }
        createOrder(
            bundle = bundle,
            customerId = order.customerId,
            customerName = order.customerName,
            customerPhone = order.customerPhone,
            customerInstagram = order.customerInstagram,
            wilaya = order.wilaya,
            address = order.address,
            carrierId = order.carrierId,
            carrierName = order.carrierName,
            deliveryMode = order.deliveryModeEnum,
            trackingRef = "",
            shippingFeeDa = order.shippingFeeDa,
            discountDa = order.discountDa,
            manualAdjustmentDa = 0.0,
            manualAdjustmentReason = "",
            initialStatus = OrderStatus.NOUVELLE,
            notes = "Dupliquée depuis ${order.orderNumber}",
            lines = drafts,
            onCreated = {}
        )
    }

    fun updateOrderStatus(
        bundle: DinamoWorkspaceBundle,
        order: Order,
        targetStatus: OrderStatus,
        comment: String,
    ) {
        val ws = bundle.workspace ?: return
        val items = bundle.orderItems.filter { it.orderId == order.id }
        runMutation("Statut mis à jour : ${targetStatus.label}") {
            opsRepo.updateOrderStatusAtomic(ws.id, ws.memberUids, order, items, targetStatus, comment, bundle.settings)
        }
    }

    fun deleteOrder(
        wsId: String,
        members: List<String>,
        order: Order,
        orderItems: List<OrderItem>,
        orderHistory: List<OrderStatusHistory>,
    ) = runMutation("Commande supprimée. Les mouvements de stock restent dans l'historique.") {
        opsRepo.deleteOrderAtomic(wsId, members, order, orderItems, orderHistory)
    }

    fun updateOrderDetails(
        wsId: String,
        orderId: String,
        carrierId: String,
        carrierName: String,
        deliveryMode: DeliveryMode,
        trackingRef: String,
        shippingFeeDa: Double,
        discountDa: Double,
        manualAdjustmentDa: Double,
        manualAdjustmentReason: String,
        itemsSubtotalDa: Double,
        paidAmountDa: Double,
        notes: String,
    ) = runMutation("Commande mise à jour.") {
        opsRepo.updateOrderDetails(
            wsId, orderId, carrierId, carrierName, deliveryMode, trackingRef,
            shippingFeeDa, discountDa, manualAdjustmentDa, manualAdjustmentReason,
            itemsSubtotalDa, paidAmountDa, notes
        )
    }

    fun saveCarrier(
        wsId: String,
        members: List<String>,
        existingId: String?,
        name: String,
        phone: String,
        contactInfo: String,
        notes: String,
        active: Boolean,
    ) = runMutation(if (existingId == null) "Transporteur ajouté." else "Transporteur mis à jour.") {
        opsRepo.saveCarrier(wsId, members, existingId, name, phone, contactInfo, notes, active)
    }

    fun saveCarrierRate(
        wsId: String,
        members: List<String>,
        existingId: String?,
        carrierId: String,
        wilaya: String,
        mode: DeliveryMode,
        feeDa: Double,
    ) = runMutation("Tarif de livraison enregistré.") {
        opsRepo.saveCarrierRate(wsId, members, existingId, carrierId, wilaya, mode, feeDa)
    }

    fun deleteCarrierRate(wsId: String, rateId: String) =
        runMutation("Tarif supprimé.") { opsRepo.deleteCarrierRate(wsId, rateId) }

    fun saveSupplier(
        wsId: String,
        members: List<String>,
        existingId: String?,
        name: String,
        phone: String,
        contactInfo: String,
        address: String,
        notes: String,
        active: Boolean,
    ) = runMutation(if (existingId == null) "Fournisseur ajouté." else "Fournisseur mis à jour.") {
        opsRepo.saveSupplier(wsId, members, existingId, name, phone, contactInfo, address, notes, active)
    }

    fun createPurchase(
        wsId: String,
        members: List<String>,
        supplier: Supplier,
        purchaseDate: String,
        extraFeesDa: Double,
        paidAmountDa: Double,
        validateAndEnterStock: Boolean,
        referenceDoc: String,
        notes: String,
        lines: List<Triple<ProductVariant, Long, Double>>,
    ) = runMutation(
        if (validateAndEnterStock) "Achat validé et stock mis à jour." else "Brouillon d'achat enregistré."
    ) {
        opsRepo.createPurchaseAtomic(
            wsId, members, supplier, purchaseDate, extraFeesDa,
            paidAmountDa, validateAndEnterStock, referenceDoc, notes, lines
        )
    }

    fun validatePurchase(bundle: DinamoWorkspaceBundle, purchase: Purchase) {
        val ws = bundle.workspace ?: return
        val items = bundle.purchaseItems.filter { it.purchaseId == purchase.id }
        runMutation("Achat validé et entrées de stock créées.") {
            opsRepo.validatePurchaseAndEnterStockAtomic(ws.id, ws.memberUids, purchase, items)
        }
    }

    fun updatePurchasePayment(wsId: String, purchase: Purchase, newPaidDa: Double) =
        runMutation("Paiement fournisseur mis à jour.") {
            opsRepo.updatePurchasePayment(wsId, purchase, newPaidDa)
        }

    fun addExpense(
        wsId: String,
        members: List<String>,
        category: String,
        amountDa: Double,
        expenseDate: String,
        description: String,
        reference: String,
        receiptRef: String,
    ) = runMutation("Dépense enregistrée.") {
        opsRepo.addExpense(wsId, members, category, amountDa, expenseDate, description, reference, receiptRef)
    }

    fun deleteExpense(wsId: String, expenseId: String) =
        runMutation("Dépense supprimée.") { opsRepo.deleteExpense(wsId, expenseId) }

    fun addPartnerTransaction(
        wsId: String,
        members: List<String>,
        partnerKey: String,
        partnerName: String,
        txType: PartnerTxType,
        amountDa: Double,
        txDate: String,
        reason: String,
        receiptRef: String,
    ) = runMutation("Opération associé enregistrée.") {
        opsRepo.addPartnerTransaction(wsId, members, partnerKey, partnerName, txType, amountDa, txDate, reason, receiptRef)
    }

    fun addProfitDistribution(
        wsId: String,
        members: List<String>,
        partnerKey: String,
        partnerName: String,
        amountDa: Double,
        distDate: String,
        periodLabel: String,
        notes: String,
    ) = runMutation("Distribution de bénéfice enregistrée.") {
        opsRepo.addProfitDistribution(wsId, members, partnerKey, partnerName, amountDa, distDate, periodLabel, notes)
    }

    suspend fun importVariants(
        bundle: DinamoWorkspaceBundle,
        rows: List<ImportedVariantRow>,
    ): Result<ImportReport> {
        val ws = bundle.workspace ?: return Result.failure(IllegalStateException("Espace manquant"))
        _isBusy.value = true
        return try {
            val res = importRepo.importVariants(ws.id, ws.memberUids, rows, bundle.products, bundle.variants)
            res.onSuccess { r ->
                emitMessage("${r.importedCount} variantes importées (${r.skippedCount} ignorées).")
            }.onFailure { err ->
                emitMessage(friendlyFirestoreErrorMessage(err), isError = true)
            }
            res
        } finally {
            _isBusy.value = false
        }
    }

    suspend fun importOrders(
        bundle: DinamoWorkspaceBundle,
        rows: List<ImportedOrderRow>,
    ): Result<ImportReport> {
        val ws = bundle.workspace ?: return Result.failure(IllegalStateException("Espace manquant"))
        _isBusy.value = true
        return try {
            val res = importRepo.importOrders(ws.id, ws.memberUids, rows, bundle.customers, bundle.orders)
            res.onSuccess { r ->
                emitMessage("${r.importedCount} commandes importées (${r.skippedCount} ignorées).")
            }.onFailure { err ->
                emitMessage(friendlyFirestoreErrorMessage(err), isError = true)
            }
            res
        } finally {
            _isBusy.value = false
        }
    }
}
