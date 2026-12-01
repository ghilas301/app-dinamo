package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ImportReport
import com.example.domain.*
import com.example.ui.components.DropdownSelector
import com.example.ui.components.PeriodFilterRow
import com.example.ui.components.SectionHeader
import com.example.ui.state.DinamoWorkspaceBundle
import com.example.ui.theme.DinamoAmber
import com.example.ui.theme.DinamoCobalt
import com.example.ui.theme.DinamoEmerald
import com.example.ui.theme.DinamoRose
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    bundle: DinamoWorkspaceBundle,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    var period by remember { mutableStateOf(ReportPeriod.THIS_WEEK) }
    var customRange by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    val (startMs, endMs) = remember(period, customRange) {
        BusinessCalculator.periodBounds(period, customRange?.first, customRange?.second)
    }

    val periodOrders = remember(bundle.orders, startMs, endMs) {
        bundle.orders.filter { BusinessCalculator.isDateInPeriod(it.createdAt?.toDate()?.time, startMs, endMs) }
    }
    val periodExpenses = remember(bundle.expenses, startMs, endMs) {
        bundle.expenses.filter {
            val ms = BusinessCalculator.parseIsoDateMillis(it.expenseDate) ?: it.createdAt?.toDate()?.time
            BusinessCalculator.isDateInPeriod(ms, startMs, endMs)
        }
    }
    val periodPurchases = remember(bundle.purchases, startMs, endMs) {
        bundle.purchases.filter {
            val ms = BusinessCalculator.parseIsoDateMillis(it.purchaseDate) ?: it.createdAt?.toDate()?.time
            BusinessCalculator.isDateInPeriod(ms, startMs, endMs)
        }
    }

    val summary = remember(periodOrders, bundle.orderItems, periodExpenses, periodPurchases, bundle.settings) {
        BusinessCalculator.calculateFinancialSummary(
            orders = periodOrders,
            orderItems = bundle.orderItems,
            expenses = periodExpenses,
            purchases = periodPurchases,
            partnerTransactions = bundle.partnerTransactions,
            profitDistributions = bundle.profitDistributions,
            settings = bundle.settings,
            partnerAName = bundle.workspace?.partnerAName ?: "Associé A",
            partnerBName = bundle.workspace?.partnerBName ?: "Associé B",
        )
    }

    val periodOrderIds = remember(periodOrders) { periodOrders.map { it.id }.toSet() }
    val activePeriodOrderIds = remember(periodOrders) {
        periodOrders.filter { it.statusEnum != OrderStatus.ANNULEE && it.statusEnum != OrderStatus.RETOUR }.map { it.id }.toSet()
    }
    val productPerf = remember(bundle.orderItems, activePeriodOrderIds) {
        bundle.orderItems
            .filter { it.orderId in activePeriodOrderIds }
            .groupBy { "${it.productName} (${it.variantSku})" }
            .mapValues { (_, list) -> list.sumOf { it.quantity } to list.sumOf { it.lineTotalDa } }
            .entries.sortedByDescending { it.value.second }
    }
    val wilayaPerf = remember(periodOrders) {
        periodOrders
            .filter { it.statusEnum != OrderStatus.ANNULEE && it.statusEnum != OrderStatus.RETOUR }
            .groupBy { it.wilaya }
            .mapValues { (_, list) -> list.size to list.sumOf { it.totalPayableDa } }
            .entries.sortedByDescending { it.value.second }
    }
    val carrierPerf = remember(periodOrders) {
        periodOrders
            .groupBy { it.carrierName.ifBlank { "Non assigné" } }
            .mapValues { (_, list) ->
                val deliv = list.count { it.statusEnum == OrderStatus.LIVREE }
                val ret = list.count { it.statusEnum == OrderStatus.RETOUR || it.statusEnum == OrderStatus.ANNULEE }
                Triple(list.size, deliv, ret)
            }
            .entries.sortedByDescending { it.value.first }
    }

    // New vs recurring customers in period
    val customerOrderCountsAllTime = remember(bundle.orders) {
        bundle.orders.groupingBy { it.customerId }.eachCount()
    }
    val recurringClients = periodOrders.map { it.customerId }.distinct().count { (customerOrderCountsAllTime[it] ?: 0) > 1 }
    val newClients = periodOrders.map { it.customerId }.distinct().count() - recurringClients
    val cancelReturnRate = if (periodOrders.isNotEmpty()) {
        (summary.cancelledOrReturnCount.toDouble() / periodOrders.size.toDouble()) * 100.0
    } else 0.0

    if (showDatePicker) {
        val pickerState = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val s = pickerState.selectedStartDateMillis
                    val e = pickerState.selectedEndDateMillis?.let { it + 86_399_000L }
                    if (s != null && e != null) {
                        period = ReportPeriod.CUSTOM
                        customRange = s to e
                    }
                    showDatePicker = false
                }) { Text("Appliquer") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Annuler") } }
        ) {
            DateRangePicker(state = pickerState, modifier = Modifier.height(420.dp))
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Bilans & Rapports", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        val csv = CsvTools.exportOrdersCsv(periodOrders)
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(Intent.EXTRA_SUBJECT, "DINAMO SPORT — Export Commandes (${period.label})")
                            putExtra(Intent.EXTRA_TEXT, csv)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Exporter CSV"))
                    }) {
                        Icon(Icons.Rounded.IosShare, contentDescription = "Exporter CSV")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PeriodFilterRow(
                    selectedPeriod = period,
                    onSelectPeriod = { period = it },
                    onOpenCustomPicker = { showDatePicker = true }
                )
            }

            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Bilan de la période (${period.label})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        ReportRow("Nombre total de commandes", "${summary.totalOrdersCount}")
                        ReportRow("Montant total commandé (actives)", formatDa(summary.orderedRevenueDa))
                        ReportRow("Montant des ventes livrées", formatDa(summary.deliveredSalesDa))
                        ReportRow("Frais de livraison (actives)", formatDa(summary.shippingFeesActiveDa))
                        ReportRow("Dépenses opérationnelles", formatDa(summary.expensesTotalDa))
                        ReportRow("Achats fournisseurs", formatDa(summary.purchasesTotalDa))
                        ReportRow("Bénéfice estimé (ventes livrées)", formatDa(summary.estimatedProfitDa))
                        ReportRow("Taux annulation / retour", "${"%.1f".format(cancelReturnRate)} %")
                        ReportRow("Clients nouveaux / récurrents", "$newClients / $recurringClients")
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        Text(
                            text = "Définitions : CA commandé = commandes hors Annulée/Retour. Ventes livrées = statut Livrée uniquement. Bénéfice estimé = Ventes livrées − Frais livr. livrées − Coût d'achat (COGS) − Dépenses − Pertes retours.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item { SectionHeader(title = "Commandes par statut") }
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OrderStatus.entries.forEach { st ->
                            ReportRow(st.label, "${periodOrders.count { it.statusEnum == st }}")
                        }
                    }
                }
            }

            if (productPerf.isNotEmpty()) {
                item { SectionHeader(title = "Top produits & variantes") }
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            productPerf.take(10).forEach { (label, pair) ->
                                ReportRow("$label (${pair.first} u.)", formatDa(pair.second))
                            }
                        }
                    }
                }
            }

            if (wilayaPerf.isNotEmpty()) {
                item { SectionHeader(title = "Performances par wilaya") }
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            wilayaPerf.take(10).forEach { (w, pair) ->
                                ReportRow("$w (${pair.first} cmd)", formatDa(pair.second))
                            }
                        }
                    }
                }
            }

            if (carrierPerf.isNotEmpty()) {
                item { SectionHeader(title = "Performances par transporteur") }
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            carrierPerf.forEach { (name, triple) ->
                                ReportRow(name, "${triple.first} total • ${triple.second} livrées • ${triple.third} ann/ret")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily), fontWeight = FontWeight.SemiBold)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportAndSettingsScreen(
    bundle: DinamoWorkspaceBundle,
    isBusy: Boolean,
    onBack: () -> Unit,
    onUpdateSettings: (BusinessSettings) -> Unit,
    onUpdatePartnerNames: (String, String) -> Unit,
    onSyncMembers: (Workspace) -> Unit,
    onImportVariants: suspend (List<ImportedVariantRow>) -> Result<ImportReport>,
    onImportOrders: suspend (List<ImportedOrderRow>) -> Result<ImportReport>,
    onSignOut: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var tab by remember { mutableStateOf(0) } // 0 = Paramètres & Associés, 1 = Import CSV

    // Settings state
    val settings = bundle.settings
    var stockResStatus by remember(settings.stockReservationStatus) { mutableStateOf(OrderStatus.fromRaw(settings.stockReservationStatus)) }
    var stockDedStatus by remember(settings.stockDeductionStatus) { mutableStateOf(OrderStatus.fromRaw(settings.stockDeductionStatus)) }
    var allowNegative by remember(settings.allowNegativeStock) { mutableStateOf(settings.allowNegativeStock) }
    var deliveredPaid by remember(settings.deliveredCountsAsPaid) { mutableStateOf(settings.deliveredCountsAsPaid) }
    var returnRule by remember(settings.returnShippingCostRule) { mutableStateOf(ReturnShippingRule.fromRaw(settings.returnShippingCostRule)) }
    var discountScope by remember(settings.discountScope) { mutableStateOf(DiscountScope.fromRaw(settings.discountScope)) }
    var newCategoryText by remember { mutableStateOf("") }
    var partnerAName by remember(bundle.workspace?.partnerAName) { mutableStateOf(bundle.workspace?.partnerAName ?: "Associé A") }
    var partnerBName by remember(bundle.workspace?.partnerBName) { mutableStateOf(bundle.workspace?.partnerBName.orEmpty()) }

    // Import state
    var importType by remember { mutableStateOf(0) } // 0 = Variantes, 1 = Commandes
    var rawCsvText by remember { mutableStateOf("") }
    var previewResult by remember { mutableStateOf<ImportPreviewResult?>(null) }
    var importReport by remember { mutableStateOf<ImportReport?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                    rawCsvText = reader.readText()
                    previewResult = if (importType == 0) {
                        CsvTools.previewVariantsCsv(rawCsvText)
                    } else {
                        CsvTools.previewOrdersCsv(rawCsvText, bundle.customers)
                    }
                    importReport = null
                }
            } catch (_: Exception) {
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Paramètres & Import", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour")
                    }
                },
                actions = {
                    IconButton(onClick = onSignOut, modifier = Modifier.testTag("settings_sign_out")) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = "Déconnexion")
                    }
                }
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Paramètres & Règles") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Import Tableur CSV") })
            }

            if (tab == 0) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Workspace & Partner Invite Code
                    bundle.workspace?.let { ws ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Associés & Synchronisation", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Code d'invitation pour le 2e associé :", style = MaterialTheme.typography.bodySmall)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = ws.inviteCode,
                                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        fontWeight = FontWeight.Bold,
                                        color = DinamoCobalt
                                    )
                                    FilledTonalButton(onClick = {
                                        clipboard.setText(AnnotatedString(ws.inviteCode))
                                    }) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Copier")
                                    }
                                }
                                Text("Membres actifs : ${ws.memberUids.size} / 2 associés", style = MaterialTheme.typography.bodySmall)
                                OutlinedTextField(value = partnerAName, onValueChange = { partnerAName = it }, label = { Text("Nom Associé A") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = partnerBName, onValueChange = { partnerBName = it }, label = { Text("Nom Associé B") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onUpdatePartnerNames(partnerAName, partnerBName) }, modifier = Modifier.weight(1f)) {
                                        Text("Enregistrer noms")
                                    }
                                    OutlinedButton(onClick = { onSyncMembers(ws) }, enabled = !isBusy, modifier = Modifier.weight(1f)) {
                                        Text("Synchroniser")
                                    }
                                }
                            }
                        }
                    }

                    // Configurable Business Rules (Section 13 "À valider")
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Règles métier configurables (À valider)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            DropdownSelector(
                                label = "Statut de réservation du stock",
                                selectedText = stockResStatus.label,
                                options = listOf(OrderStatus.CONFIRMEE, OrderStatus.EN_PREPARATION, OrderStatus.EXPEDIEE, OrderStatus.LIVREE),
                                optionLabel = { it.label },
                                onSelect = { stockResStatus = it }
                            )
                            DropdownSelector(
                                label = "Statut de déduction définitive du stock",
                                selectedText = stockDedStatus.label,
                                options = listOf(OrderStatus.EXPEDIEE, OrderStatus.LIVREE),
                                optionLabel = { it.label },
                                onSelect = { stockDedStatus = it }
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Autoriser le stock négatif", modifier = Modifier.weight(1f))
                                Switch(checked = allowNegative, onCheckedChange = { allowNegative = it })
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Commande Livrée = Encaissée automatiquement", modifier = Modifier.weight(1f))
                                Switch(checked = deliveredPaid, onCheckedChange = { deliveredPaid = it })
                            }
                            DropdownSelector(
                                label = "Frais transporteur sur retours",
                                selectedText = returnRule.label,
                                options = ReturnShippingRule.entries,
                                optionLabel = { it.label },
                                onSelect = { returnRule = it }
                            )
                            DropdownSelector(
                                label = "Portée des remises",
                                selectedText = discountScope.label,
                                options = DiscountScope.entries,
                                optionLabel = { it.label },
                                onSelect = { discountScope = it }
                            )
                            Button(
                                onClick = {
                                    onUpdateSettings(
                                        settings.copy(
                                            stockReservationStatus = stockResStatus.name,
                                            stockDeductionStatus = stockDedStatus.name,
                                            allowNegativeStock = allowNegative,
                                            deliveredCountsAsPaid = deliveredPaid,
                                            returnShippingCostRule = returnRule.name,
                                            discountScope = discountScope.name
                                        )
                                    )
                                },
                                enabled = !isBusy,
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Enregistrer les règles métier") }
                        }
                    }

                    // Administrable Expense Categories
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Catégories de dépenses administrables", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(settings.expenseCategories.joinToString(" • "), style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = newCategoryText,
                                    onValueChange = { newCategoryText = it },
                                    label = { Text("Nouvelle catégorie") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        val clean = newCategoryText.trim()
                                        if (clean.isNotEmpty() && clean !in settings.expenseCategories) {
                                            onUpdateSettings(settings.copy(expenseCategories = settings.expenseCategories + clean))
                                            newCategoryText = ""
                                        }
                                    },
                                    enabled = newCategoryText.isNotBlank()
                                ) { Text("Ajouter") }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onSignOut,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DinamoRose),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Se déconnecter")
                    }
                }
            } else {
                // CSV Import Tab
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Importez vos exports CSV depuis Excel / Google Sheets (Dinamo_Sport_Suivi_Commandes_v4). Les formules sont recalculées et vérifiées avant validation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = importType == 0, onClick = { importType = 0; previewResult = null }, label = { Text("Variantes / Catalogue") })
                        FilterChip(selected = importType == 1, onClick = { importType = 1; previewResult = null }, label = { Text("Commandes") })
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { filePicker.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Choisir fichier CSV")
                        }
                        OutlinedButton(
                            onClick = {
                                previewResult = if (importType == 0) {
                                    CsvTools.previewVariantsCsv(rawCsvText)
                                } else {
                                    CsvTools.previewOrdersCsv(rawCsvText, bundle.customers)
                                }
                                importReport = null
                            },
                            enabled = rawCsvText.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        ) { Text("Prévisualiser") }
                    }

                    OutlinedTextField(
                        value = rawCsvText,
                        onValueChange = { rawCsvText = it },
                        label = { Text("Ou collez votre CSV ici (séparateur ; ou ,)") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )

                    previewResult?.let { prev ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Aperçu avant validation", fontWeight = FontWeight.Bold)
                                Text("Total lignes : ${prev.totalRows} • Valides : ${prev.validRows} • Erreurs : ${prev.errorRows}")
                                if (prev.duplicatePhonesCount > 0) {
                                    Text("${prev.duplicatePhonesCount} client(s) existant(s) détecté(s) par téléphone (seront reliés sans doublon).", color = DinamoAmber, style = MaterialTheme.typography.bodySmall)
                                }
                                if (prev.mismatchTotalsCount > 0) {
                                    Text("${prev.mismatchTotalsCount} écart(s) entre total tableur et calcul app (l'écart sera conservé avec trace).", color = DinamoAmber, style = MaterialTheme.typography.bodySmall)
                                }

                                prev.variantRows.take(5).forEach { r ->
                                    Text(
                                        "L${r.rowNumber}: ${r.productName} (${r.sku}) • ${formatDa(r.salePriceDa)} • Stock ${r.stock}" +
                                            (r.error?.let { " ❌ $it" } ?: " ✅"),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                prev.orderRows.take(5).forEach { r ->
                                    Text(
                                        "L${r.rowNumber}: ${r.orderNumber} ${r.customerName} (${r.phone}) • ${formatDa(r.totalSheetDa)}" +
                                            (r.error?.let { " ❌ $it" } ?: " ✅"),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }

                                Button(
                                    onClick = {
                                        scope.launch {
                                            val res = if (importType == 0) onImportVariants(prev.variantRows) else onImportOrders(prev.orderRows)
                                            res.onSuccess { importReport = it }
                                        }
                                    },
                                    enabled = !isBusy && prev.validRows > 0,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Valider l'import (${prev.validRows} lignes valides)")
                                }
                            }
                        }
                    }

                    importReport?.let { rep ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Rapport d'import", fontWeight = FontWeight.Bold, color = DinamoEmerald)
                                Text("Importées : ${rep.importedCount} • Ignorées : ${rep.skippedCount}")
                                rep.notes.take(8).forEach { n ->
                                    Text("• $n", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
