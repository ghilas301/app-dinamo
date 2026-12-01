package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.*
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InstagramProfileButton
import com.example.ui.components.OrderStatusBadge
import com.example.ui.components.PhoneContactAction
import com.example.ui.components.SearchBarField
import com.example.ui.state.DinamoWorkspaceBundle
import com.example.ui.theme.DinamoEmerald
import com.example.ui.theme.DinamoOrangeBright
import com.example.ui.theme.JetBrainsMonoFontFamily

enum class OrderSortOption(val label: String) {
    DATE_DESC("Plus récentes"),
    DATE_ASC("Plus anciennes"),
    AMOUNT_DESC("Montant décroissant"),
    AMOUNT_ASC("Montant croissant"),
}

@Composable
fun OrdersScreen(
    bundle: DinamoWorkspaceBundle,
    initialStatusFilter: OrderStatus?,
    onClearInitialStatus: () -> Unit,
    onNewOrderClick: () -> Unit,
    onChangeOrderStatus: (Order, OrderStatus, String) -> Unit,
    onUpdateOrderDetails: (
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
    ) -> Unit,
    onDuplicateOrder: (Order, List<OrderItem>) -> Unit,
    onDeleteOrder: (Order, List<OrderItem>, List<OrderStatusHistory>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember(initialStatusFilter) { mutableStateOf(initialStatusFilter) }
    var wilayaFilter by remember { mutableStateOf<String?>(null) }
    var carrierFilter by remember { mutableStateOf<String?>(null) }
    var modeFilter by remember { mutableStateOf<DeliveryMode?>(null) }
    var sortOption by remember { mutableStateOf(OrderSortOption.DATE_DESC) }
    var selectedOrderId by remember { mutableStateOf<String?>(null) }
    var showAdvancedFilters by remember { mutableStateOf(false) }

    val filteredOrders = remember(
        bundle.orders, searchQuery, statusFilter, wilayaFilter, carrierFilter, modeFilter, sortOption
    ) {
        bundle.orders.filter { order ->
            val q = searchQuery.trim()
            val matchQuery = q.isEmpty() ||
                order.orderNumber.contains(q, true) ||
                order.customerName.contains(q, true) ||
                order.customerPhone.contains(q, true) ||
                order.itemsSummary.contains(q, true)
            val matchStatus = statusFilter == null || order.statusEnum == statusFilter
            val matchWilaya = wilayaFilter == null || order.wilaya == wilayaFilter
            val matchCarrier = carrierFilter == null || order.carrierId == carrierFilter
            val matchMode = modeFilter == null || order.deliveryModeEnum == modeFilter
            matchQuery && matchStatus && matchWilaya && matchCarrier && matchMode
        }.let { list ->
            when (sortOption) {
                OrderSortOption.DATE_DESC -> list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                OrderSortOption.DATE_ASC -> list.sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                OrderSortOption.AMOUNT_DESC -> list.sortedByDescending { it.totalPayableDa }
                OrderSortOption.AMOUNT_ASC -> list.sortedBy { it.totalPayableDa }
            }
        }
    }

    val selectedOrder = remember(selectedOrderId, bundle.orders) {
        bundle.orders.firstOrNull { it.id == selectedOrderId }
    }

    if (selectedOrder != null) {
        OrderDetailDialog(
            order = selectedOrder,
            items = bundle.orderItems.filter { it.orderId == selectedOrder.id },
            history = bundle.orderHistory.filter { it.orderId == selectedOrder.id },
            carriers = bundle.carriers,
            settings = bundle.settings,
            onDismiss = { selectedOrderId = null },
            onChangeStatus = { target, comment ->
                onChangeOrderStatus(selectedOrder, target, comment)
            },
            onUpdateDetails = { cId, cName, mode, track, fee, disc, adj, adjReason, paid, notes ->
                onUpdateOrderDetails(
                    selectedOrder.id, cId, cName, mode, track, fee, disc, adj, adjReason,
                    selectedOrder.itemsSubtotalDa, paid, notes
                )
            },
            onDuplicate = { items ->
                onDuplicateOrder(selectedOrder, items)
                selectedOrderId = null
            },
            onDelete = {
                onDeleteOrder(
                    selectedOrder,
                    bundle.orderItems.filter { it.orderId == selectedOrder.id },
                    bundle.orderHistory.filter { it.orderId == selectedOrder.id }
                )
                selectedOrderId = null
            }
        )
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNewOrderClick,
                containerColor = DinamoOrangeBright,
                contentColor = Color.White,
                modifier = Modifier.testTag("orders_fab_new")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Nouvelle commande")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SearchBarField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "N° commande, client, téléphone...",
                    testTag = "orders_search_field",
                    modifier = Modifier.weight(1f)
                )
                FilledTonalIconButton(
                    onClick = { showAdvancedFilters = !showAdvancedFilters },
                    modifier = Modifier.size(50.dp).testTag("orders_filter_toggle")
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = "Filtres avancés")
                }
            }

            Spacer(Modifier.height(8.dp))

            // Quick status chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = {
                        statusFilter = null
                        onClearInitialStatus()
                    },
                    label = { Text("Toutes (${bundle.orders.size})") }
                )
                OrderStatus.entries.forEach { st ->
                    val count = bundle.orders.count { it.statusEnum == st }
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = {
                            statusFilter = if (statusFilter == st) null else st
                            onClearInitialStatus()
                        },
                        label = { Text("${st.label} ($count)") }
                    )
                }
            }

            if (showAdvancedFilters) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DropdownSelector(
                                label = "Wilaya",
                                selectedText = wilayaFilter ?: "Toutes",
                                options = listOf("Toutes") + bundle.orders.map { it.wilaya }.distinct().sorted(),
                                optionLabel = { it },
                                onSelect = { wilayaFilter = if (it == "Toutes") null else it },
                                modifier = Modifier.weight(1f)
                            )
                            DropdownSelector(
                                label = "Tri",
                                selectedText = sortOption.label,
                                options = OrderSortOption.entries,
                                optionLabel = { it.label },
                                onSelect = { sortOption = it },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DropdownSelector(
                                label = "Transporteur",
                                selectedText = bundle.carriers.firstOrNull { it.id == carrierFilter }?.name ?: "Tous",
                                options = listOf(Carrier(id = "", name = "Tous")) + bundle.carriers,
                                optionLabel = { it.name },
                                onSelect = { carrierFilter = it.id.ifBlank { null } },
                                modifier = Modifier.weight(1f)
                            )
                            DropdownSelector(
                                label = "Mode",
                                selectedText = modeFilter?.label ?: "Tous",
                                options = listOf("Tous") + DeliveryMode.entries.map { it.label },
                                optionLabel = { it },
                                onSelect = { lbl ->
                                    modeFilter = DeliveryMode.entries.firstOrNull { it.label == lbl }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            if (filteredOrders.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.ShoppingBag,
                    title = "Aucune commande trouvée",
                    description = "Créez une nouvelle commande sur un seul écran ou modifiez vos filtres.",
                    actionLabel = "Nouvelle commande",
                    onAction = onNewOrderClick
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 84.dp)
                ) {
                    items(filteredOrders, key = { it.id }) { order ->
                        OrderCard(
                            order = order,
                            onClick = { selectedOrderId = order.id }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderCard(
    order: Order,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("order_card_${order.orderNumber}"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = order.orderNumber,
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = formatDateShortFr(order.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OrderStatusBadge(status = order.statusEnum)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = order.customerName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PhoneContactAction(
                            phone = order.customerPhone,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (order.customerInstagram.isNotBlank()) {
                            InstagramProfileButton(order.customerInstagram, modifier = Modifier.size(40.dp))
                        }
                    }
                    Text(
                        text = "${order.wilaya} • ${order.deliveryModeEnum.label}" +
                            if (order.carrierName.isNotBlank()) " (${order.carrierName})" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = formatDa(order.totalPayableDa),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    fontWeight = FontWeight.Bold,
                    color = DinamoEmerald
                )
            }

            if (order.itemsSummary.isNotBlank()) {
                Text(
                    text = order.itemsSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun OrderDetailDialog(
    order: Order,
    items: List<OrderItem>,
    history: List<OrderStatusHistory>,
    carriers: List<Carrier>,
    settings: BusinessSettings,
    onDismiss: () -> Unit,
    onChangeStatus: (OrderStatus, String) -> Unit,
    onUpdateDetails: (
        carrierId: String,
        carrierName: String,
        deliveryMode: DeliveryMode,
        trackingRef: String,
        shippingFeeDa: Double,
        discountDa: Double,
        manualAdjustmentDa: Double,
        manualAdjustmentReason: String,
        paidAmountDa: Double,
        notes: String,
    ) -> Unit,
    onDuplicate: (List<OrderItem>) -> Unit,
    onDelete: () -> Unit,
) {
    var showDeleteConfirmation by remember(order.id) { mutableStateOf(false) }
    val canDeleteOrder = order.stockStateEnum == StockState.NONE || order.stockStateEnum == StockState.RELEASED
    var tab by remember { mutableStateOf(0) } // 0=Détails, 1=Statut, 2=Modifier, 3=Historique
    var targetStatus by remember(order.status) { mutableStateOf(order.statusEnum) }
    var statusComment by remember { mutableStateOf("") }

    var editCarrier by remember(order.carrierId) {
        mutableStateOf(carriers.firstOrNull { it.id == order.carrierId })
    }
    var editMode by remember(order.deliveryMode) { mutableStateOf(order.deliveryModeEnum) }
    var editTracking by remember(order.trackingRef) { mutableStateOf(order.trackingRef) }
    var editShippingStr by remember(order.shippingFeeDa) { mutableStateOf(order.shippingFeeDa.toInt().toString()) }
    var editDiscountStr by remember(order.discountDa) { mutableStateOf(order.discountDa.toInt().toString()) }
    var editAdjStr by remember(order.manualAdjustmentDa) { mutableStateOf(order.manualAdjustmentDa.toInt().toString()) }
    var editAdjReason by remember(order.manualAdjustmentReason) { mutableStateOf(order.manualAdjustmentReason) }
    var editPaidStr by remember(order.paidAmountDa) { mutableStateOf(order.paidAmountDa.toInt().toString()) }
    var editNotes by remember(order.notes) { mutableStateOf(order.notes) }

    val stockPlanPreview = remember(targetStatus, order.stockState, settings) {
        BusinessCalculator.planStockTransition(order.stockStateEnum, targetStatus, 1L, settings)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = order.orderNumber,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { showDeleteConfirmation = true }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer commande")
                }
                OrderStatusBadge(status = order.statusEnum)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
            ) {
                TabRow(selectedTabIndex = tab) {
                    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Détails") })
                    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Statut") })
                    Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Éditer") })
                    Tab(selected = tab == 3, onClick = { tab = 3 }, text = { Text("Hist.") })
                }
                Spacer(Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (tab) {
                        0 -> {
                            Text("Client : ${order.customerName}", fontWeight = FontWeight.Bold)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Tél : ")
                                PhoneContactAction(
                                    phone = order.customerPhone,
                                    modifier = Modifier.weight(1f)
                                )
                                if (order.customerInstagram.isNotBlank()) {
                                    InstagramProfileButton(order.customerInstagram, modifier = Modifier.size(40.dp))
                                }
                            }
                            Text("Livraison : ${order.wilaya} — ${order.address.ifBlank { "Adresse non précisée" }}")
                            Text("Mode : ${order.deliveryModeEnum.label}" + if (order.carrierName.isNotBlank()) " via ${order.carrierName}" else "")
                            if (order.trackingRef.isNotBlank()) Text("Suivi : ${order.trackingRef}")
                            Text("État stock : ${order.stockStateEnum.label} • Paiement : ${order.paymentStatusEnum.label}")

                            HorizontalDivider()
                            Text("Articles (${items.size})", fontWeight = FontWeight.Bold)
                            items.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${item.quantity}x ${item.productName}", fontWeight = FontWeight.Medium)
                                        Text(
                                            "${item.variantSku} (${listOf(item.size, item.color).filter { it.isNotBlank() }.joinToString("/")}) • Cat: ${formatDa(item.catalogPriceDa)} / Appl: ${formatDa(item.appliedPriceDa)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(formatDa(item.lineTotalDa), fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold)
                                }
                            }
                            HorizontalDivider()
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Sous-total articles")
                                Text(formatDa(order.itemsSubtotalDa), fontFamily = JetBrainsMonoFontFamily)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Frais livraison")
                                Text(formatDa(order.shippingFeeDa), fontFamily = JetBrainsMonoFontFamily)
                            }
                            if (order.discountDa > 0) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Remise")
                                    Text("-${formatDa(order.discountDa)}", fontFamily = JetBrainsMonoFontFamily)
                                }
                            }
                            if (order.manualAdjustmentDa != 0.0) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Ajustement (${order.manualAdjustmentReason})")
                                    Text(formatDa(order.manualAdjustmentDa), fontFamily = JetBrainsMonoFontFamily)
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Total à payer", fontWeight = FontWeight.Bold)
                                Text(formatDa(order.totalPayableDa), fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = DinamoEmerald)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Montant encaissé")
                                Text(formatDa(order.paidAmountDa), fontFamily = JetBrainsMonoFontFamily)
                            }
                            if (order.notes.isNotBlank()) {
                                Text("Notes : ${order.notes}", style = MaterialTheme.typography.bodySmall)
                            }
                            OutlinedButton(
                                onClick = { onDuplicate(items) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Dupliquer la commande")
                            }
                        }

                        1 -> {
                            DropdownSelector(
                                label = "Nouveau statut",
                                selectedText = targetStatus.label,
                                options = OrderStatus.entries,
                                optionLabel = { it.label },
                                onSelect = { targetStatus = it }
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = "Impact stock : ${stockPlanPreview.reason} (Nouvel état : ${stockPlanPreview.newStockState.label})",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            OutlinedTextField(
                                value = statusComment,
                                onValueChange = { statusComment = it },
                                label = { Text("Commentaire (facultatif)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    onChangeStatus(targetStatus, statusComment)
                                    statusComment = ""
                                },
                                enabled = targetStatus != order.statusEnum,
                                modifier = Modifier.fillMaxWidth().testTag("confirm_status_change_button")
                            ) {
                                Text("Valider le changement de statut")
                            }
                        }

                        2 -> {
                            if (carriers.isNotEmpty()) {
                                DropdownSelector(
                                    label = "Transporteur",
                                    selectedText = editCarrier?.name ?: "Aucun",
                                    options = carriers,
                                    optionLabel = { it.name },
                                    onSelect = { editCarrier = it }
                                )
                            }
                            DropdownSelector(
                                label = "Mode de livraison",
                                selectedText = editMode.label,
                                options = DeliveryMode.entries,
                                optionLabel = { it.label },
                                onSelect = { editMode = it }
                            )
                            OutlinedTextField(
                                value = editTracking,
                                onValueChange = { editTracking = it },
                                label = { Text("Référence suivi") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = editShippingStr,
                                    onValueChange = { editShippingStr = it },
                                    label = { Text("Frais livr.") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = editDiscountStr,
                                    onValueChange = { editDiscountStr = it },
                                    label = { Text("Remise") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = editAdjStr,
                                    onValueChange = { editAdjStr = it },
                                    label = { Text("Ajustement") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = editPaidStr,
                                    onValueChange = { editPaidStr = it },
                                    label = { Text("Payé (DA)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            val adjVal = editAdjStr.toDoubleOrNull() ?: 0.0
                            if (adjVal != 0.0) {
                                OutlinedTextField(
                                    value = editAdjReason,
                                    onValueChange = { editAdjReason = it },
                                    label = { Text("Motif ajustement *") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            OutlinedTextField(
                                value = editNotes,
                                onValueChange = { editNotes = it },
                                label = { Text("Notes") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    onUpdateDetails(
                                        editCarrier?.id.orEmpty(),
                                        editCarrier?.name.orEmpty(),
                                        editMode,
                                        editTracking,
                                        editShippingStr.toDoubleOrNull() ?: 0.0,
                                        editDiscountStr.toDoubleOrNull() ?: 0.0,
                                        adjVal,
                                        editAdjReason,
                                        editPaidStr.toDoubleOrNull() ?: 0.0,
                                        editNotes
                                    )
                                },
                                enabled = adjVal == 0.0 || editAdjReason.isNotBlank(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Enregistrer les modifications")
                            }
                        }

                        3 -> {
                            if (history.isEmpty()) {
                                Text("Aucun historique enregistré.", style = MaterialTheme.typography.bodySmall)
                            } else {
                                history.forEach { h ->
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(Modifier.padding(10.dp)) {
                                            val fromLbl = if (h.fromStatus.isBlank()) "Création" else OrderStatus.fromRaw(h.fromStatus).label
                                            Text(
                                                "$fromLbl → ${OrderStatus.fromRaw(h.toStatus).label}",
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                "${h.changedByName} • ${formatTimestampFr(h.createdAt)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (h.comment.isNotBlank()) {
                                                Text(h.comment, style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fermer") }
        }
    )

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("Supprimer la commande ${order.orderNumber} ?") },
            text = {
                Text(
                    if (canDeleteOrder) {
                        "La commande, ses articles et son historique de statuts seront supprimés définitivement. Le journal des mouvements de stock sera conservé."
                    } else {
                        "Cette commande a encore du stock réservé ou déduit. Passez-la d'abord au statut Annulée ou Retour pour régulariser le stock, puis recommencez la suppression."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmation = false
                        onDelete()
                    },
                    enabled = canDeleteOrder,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Supprimer") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) { Text("Fermer") }
            }
        )
    }
}
