package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.*
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.PeriodFilterRow
import com.example.ui.components.SectionHeader
import com.example.ui.state.DinamoWorkspaceBundle
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    bundle: DinamoWorkspaceBundle,
    selectedPeriod: ReportPeriod,
    customRange: Pair<Long, Long>?,
    onSelectPeriod: (ReportPeriod, Pair<Long, Long>?) -> Unit,
    onNewOrderClick: () -> Unit,
    onOpenOrdersWithStatus: (OrderStatus?) -> Unit,
    onOpenLowStock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showDateRangeDialog by remember { mutableStateOf(false) }

    val (startMs, endMs) = remember(selectedPeriod, customRange) {
        BusinessCalculator.periodBounds(selectedPeriod, customRange?.first, customRange?.second)
    }

    val filteredOrders = remember(bundle.orders, startMs, endMs) {
        bundle.orders.filter { BusinessCalculator.isDateInPeriod(it.createdAt?.toDate()?.time, startMs, endMs) }
    }
    val filteredExpenses = remember(bundle.expenses, startMs, endMs) {
        bundle.expenses.filter {
            val ms = BusinessCalculator.parseIsoDateMillis(it.expenseDate) ?: it.createdAt?.toDate()?.time
            BusinessCalculator.isDateInPeriod(ms, startMs, endMs)
        }
    }
    val filteredPurchases = remember(bundle.purchases, startMs, endMs) {
        bundle.purchases.filter {
            val ms = BusinessCalculator.parseIsoDateMillis(it.purchaseDate) ?: it.createdAt?.toDate()?.time
            BusinessCalculator.isDateInPeriod(ms, startMs, endMs)
        }
    }

    val summary = remember(filteredOrders, bundle.orderItems, filteredExpenses, filteredPurchases, bundle.partnerTransactions, bundle.profitDistributions, bundle.settings, bundle.workspace) {
        BusinessCalculator.calculateFinancialSummary(
            orders = filteredOrders,
            orderItems = bundle.orderItems,
            expenses = filteredExpenses,
            purchases = filteredPurchases,
            partnerTransactions = bundle.partnerTransactions,
            profitDistributions = bundle.profitDistributions,
            settings = bundle.settings,
            partnerAName = bundle.workspace?.partnerAName ?: "Associé A",
            partnerBName = bundle.workspace?.partnerBName ?: "Associé B",
        )
    }

    val lowStockVariants = remember(bundle.variants) {
        bundle.variants.filter { it.lowStock }
    }

    val statusCounts = remember(filteredOrders) {
        OrderStatus.entries.associateWith { st -> filteredOrders.count { it.statusEnum == st } }
    }

    if (showDateRangeDialog) {
        val pickerState = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showDateRangeDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val s = pickerState.selectedStartDateMillis
                        val e = pickerState.selectedEndDateMillis?.let { it + 86_399_000L }
                        if (s != null && e != null) {
                            onSelectPeriod(ReportPeriod.CUSTOM, s to e)
                        }
                        showDateRangeDialog = false
                    }
                ) { Text("Appliquer") }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangeDialog = false }) { Text("Annuler") }
            }
        ) {
            DateRangePicker(state = pickerState, modifier = Modifier.height(420.dp))
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Banner + CTA
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = DinamoNavy900,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .background(
                            Brush.horizontalGradient(
                                listOf(DinamoNavy900, DinamoNavy800)
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bundle.workspace?.name ?: "DINAMO SPORT",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                val membersCount = bundle.workspace?.memberUids?.size ?: 1
                                Text(
                                    text = "Cloud actif • $membersCount associé(s) connecté(s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF94A3B8)
                                )
                            }
                            Surface(
                                color = DinamoEmerald.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudDone,
                                        contentDescription = null,
                                        tint = Color(0xFF34D399),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Synchronisé",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF34D399)
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = onNewOrderClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DinamoOrangeBright,
                                contentColor = Color.White
                            ),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("dashboard_new_order_button")
                        ) {
                            Icon(Icons.Rounded.AddShoppingCart, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Nouvelle commande (1 écran)",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }

        // Period Filter
        item {
            PeriodFilterRow(
                selectedPeriod = selectedPeriod,
                onSelectPeriod = { onSelectPeriod(it, null) },
                onOpenCustomPicker = { showDateRangeDialog = true }
            )
        }

        // Low Stock Alerts
        if (lowStockVariants.isNotEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = DinamoAmberContainer,
                    border = BorderStroke(1.dp, DinamoAmber.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenLowStock)
                        .testTag("low_stock_alert_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = "Alerte stock faible",
                            tint = Color(0xFF92400E)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${lowStockVariants.size} variante(s) en stock faible ou rupture",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color(0xFF78350F),
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = lowStockVariants.take(2).joinToString(" • ") {
                                    "${it.productName} (${it.displayLabel}): ${it.availableStock} dispo"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF92400E),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Voir stock",
                            tint = Color(0xFF78350F)
                        )
                    }
                }
            }
        }

        // Financial KPIs with clear indicator definitions
        item {
            SectionHeader(
                title = "Chiffres clés (${selectedPeriod.label})",
                subtitle = "Distinction stricte entre commandé, livré/encaissé et dépenses"
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricCard(
                        title = "CA Commandé",
                        value = formatDa(summary.orderedRevenueDa),
                        subtitle = "${summary.activeOrdersCount} cmd actives (hors annulées/retours)",
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        accentColor = DinamoCobalt,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenOrdersWithStatus(null) }
                    )
                    KpiMetricCard(
                        title = "CA Encaissé",
                        value = formatDa(summary.collectedRevenueDa),
                        subtitle = "${summary.deliveredOrdersCount} livrées (${formatDa(summary.deliveredSalesDa)})",
                        icon = Icons.Rounded.Payments,
                        accentColor = DinamoEmerald,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenOrdersWithStatus(OrderStatus.LIVREE) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    KpiMetricCard(
                        title = "Frais livraison",
                        value = formatDa(summary.shippingFeesActiveDa),
                        subtitle = "Inclus dans les commandes actives",
                        icon = Icons.Rounded.LocalShipping,
                        accentColor = DinamoOrange,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        title = "Dépenses",
                        value = formatDa(summary.expensesTotalDa),
                        subtitle = "${filteredExpenses.size} opération(s) enregistrée(s)",
                        icon = Icons.Rounded.AccountBalanceWallet,
                        accentColor = DinamoRose,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Orders by Status Pipeline
        item {
            SectionHeader(
                title = "Suivi des commandes par statut",
                subtitle = "Appuyez sur un statut pour filtrer"
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val rows = listOf(
                    listOf(OrderStatus.NOUVELLE, OrderStatus.A_CONFIRMER, OrderStatus.CONFIRMEE),
                    listOf(OrderStatus.EN_PREPARATION, OrderStatus.EXPEDIEE, OrderStatus.LIVREE),
                )
                rows.forEach { rowStatuses ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowStatuses.forEach { status ->
                            val count = statusCounts[status] ?: 0
                            StatusCountTile(
                                label = status.label,
                                count = count,
                                accent = when (status) {
                                    OrderStatus.LIVREE -> DinamoEmerald
                                    OrderStatus.NOUVELLE -> DinamoCobalt
                                    OrderStatus.A_CONFIRMER -> DinamoAmber
                                    OrderStatus.EN_PREPARATION -> DinamoOrange
                                    else -> DinamoNavy700
                                },
                                onClick = { onOpenOrdersWithStatus(status) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusCountTile(
                        label = "Annulées",
                        count = statusCounts[OrderStatus.ANNULEE] ?: 0,
                        accent = DinamoRose,
                        onClick = { onOpenOrdersWithStatus(OrderStatus.ANNULEE) },
                        modifier = Modifier.weight(1f)
                    )
                    StatusCountTile(
                        label = "Retours",
                        count = statusCounts[OrderStatus.RETOUR] ?: 0,
                        accent = Color(0xFF7E22CE),
                        onClick = { onOpenOrdersWithStatus(OrderStatus.RETOUR) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Recent Activity
        item {
            SectionHeader(
                title = "Activité récente",
                subtitle = "Derniers mouvements de commandes et opérations"
            )
        }

        if (bundle.orderHistory.isEmpty() && bundle.auditLogs.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.History,
                    title = "Aucune activité enregistrée",
                    description = "Commencez par créer vos produits dans Catalogue ou enregistrer votre première commande.",
                    actionLabel = "Créer une commande",
                    onAction = onNewOrderClick
                )
            }
        } else {
            val recentItems = bundle.orderHistory.take(8)
            items(recentItems, key = { it.id }) { hist ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SyncAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${hist.orderNumber} → ${OrderStatus.fromRaw(hist.toStatus).label}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${hist.changedByName} • ${formatTimestampFr(hist.createdAt)}" +
                                    if (hist.comment.isNotBlank()) " • ${hist.comment}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusCountTile(
    label: String,
    count: Int,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
