package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.*
import com.example.ui.components.DropdownSelector
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.state.DinamoWorkspaceBundle
import com.example.ui.theme.DinamoAmber
import com.example.ui.theme.DinamoCobalt
import com.example.ui.theme.DinamoEmerald
import com.example.ui.theme.DinamoOrangeBright
import com.example.ui.theme.DinamoRose
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinancesExpensesScreen(
    bundle: DinamoWorkspaceBundle,
    onBack: () -> Unit,
    onAddExpense: (category: String, amountDa: Double, date: String, desc: String, ref: String, receiptRef: String) -> Unit,
    onDeleteExpense: (expenseId: String) -> Unit,
) {
    BackHandler(onBack = onBack)
    var showAddDialog by remember { mutableStateOf(false) }

    val summary = remember(bundle) {
        BusinessCalculator.calculateFinancialSummary(
            orders = bundle.orders,
            orderItems = bundle.orderItems,
            expenses = bundle.expenses,
            purchases = bundle.purchases,
            partnerTransactions = bundle.partnerTransactions,
            profitDistributions = bundle.profitDistributions,
            settings = bundle.settings,
            partnerAName = bundle.workspace?.partnerAName ?: "Associé A",
            partnerBName = bundle.workspace?.partnerBName ?: "Associé B",
        )
    }

    if (showAddDialog) {
        AddExpenseDialog(
            categories = bundle.settings.expenseCategories.ifEmpty { DEFAULT_EXPENSE_CATEGORIES },
            onDismiss = { showAddDialog = false },
            onAdd = { cat, amt, date, desc, ref, receipt ->
                onAddExpense(cat, amt, date, desc, ref, receipt)
                showAddDialog = false
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Finances & Dépenses", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = DinamoOrangeBright,
                contentColor = Color.White
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Nouvelle dépense")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Synthèse comptable & trésorerie", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        FinanceLine("CA commandé (hors annulées/retours)", summary.orderedRevenueDa, DinamoCobalt)
                        FinanceLine("Ventes livrées", summary.deliveredSalesDa, DinamoEmerald)
                        FinanceLine("Montant réellement encaissé", summary.collectedRevenueDa, DinamoEmerald)
                        HorizontalDivider()
                        FinanceLine("Frais livraison (ventes livrées)", -summary.shippingFeesDeliveredDa)
                        FinanceLine("Coût d'achat produits vendus (COGS)", -summary.cogsDeliveredDa)
                        FinanceLine("Dépenses opérationnelles", -summary.expensesTotalDa, DinamoRose)
                        if (summary.returnShippingLossDa > 0) {
                            FinanceLine("Frais livraison sur retours", -summary.returnShippingLossDa, DinamoAmber)
                        }
                        HorizontalDivider()
                        FinanceLine("Résultat net estimé", summary.estimatedProfitDa, if (summary.estimatedProfitDa >= 0) DinamoEmerald else DinamoRose, bold = true)
                        FinanceLine("Bénéfice distribuable (50/50)", summary.distributableProfitDa, DinamoCobalt, bold = true)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Note trésorerie : Achats fournisseurs enregistrés = ${formatDa(summary.purchasesTotalDa)} (Payé : ${formatDa(summary.purchasesPaidDa)}, Reste dû : ${formatDa(summary.purchasesRemainingDueDa)}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (summary.expensesByCategory.isNotEmpty()) {
                item {
                    SectionHeader(title = "Dépenses par catégorie")
                }
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            summary.expensesByCategory.entries.sortedByDescending { it.value }.forEach { (cat, amt) ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(cat)
                                    Text(formatDa(amt), fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader(title = "Historique des dépenses (${bundle.expenses.size})")
            }

            if (bundle.expenses.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Receipt,
                        title = "Aucune dépense enregistrée",
                        description = "Enregistrez vos frais publicitaires (Meta/TikTok Ads), emballages, transport et charges.",
                        actionLabel = "Ajouter une dépense",
                        onAction = { showAddDialog = true }
                    )
                }
            } else {
                items(bundle.expenses, key = { it.id }) { exp ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("${exp.category} • ${exp.description}", fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${exp.expenseDate} • ${exp.userName}" +
                                        if (exp.reference.isNotBlank()) " • Réf: ${exp.reference}" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    formatDa(exp.amountDa),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = DinamoRose
                                )
                                IconButton(onClick = { onDeleteExpense(exp.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer dépense")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FinanceLine(
    label: String,
    amount: Double,
    color: Color = MaterialTheme.colorScheme.onSurface,
    bold: Boolean = false,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = formatDa(amount),
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = color
        )
    }
}

@Composable
private fun AddExpenseDialog(
    categories: List<String>,
    onDismiss: () -> Unit,
    onAdd: (category: String, amountDa: Double, date: String, desc: String, ref: String, receiptRef: String) -> Unit,
) {
    var category by remember { mutableStateOf(categories.first()) }
    var amountStr by remember { mutableStateOf("") }
    var dateStr by remember { mutableStateOf(todayIsoDate()) }
    var desc by remember { mutableStateOf("") }
    var ref by remember { mutableStateOf("") }
    var receiptRef by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nouvelle dépense") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DropdownSelector(
                    label = "Catégorie *",
                    selectedText = category,
                    options = categories,
                    optionLabel = { it },
                    onSelect = { category = it }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { amountStr = it },
                        label = { Text("Montant (DA) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dateStr,
                        onValueChange = { dateStr = it },
                        label = { Text("Date") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text("Réf. campagne / commande") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = receiptRef, onValueChange = { receiptRef = it }, label = { Text("Justificatif (facultatif)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            val amt = amountStr.toDoubleOrNull() ?: 0.0
            Button(
                onClick = { onAdd(category, amt, dateStr, desc, ref, receiptRef) },
                enabled = amt > 0.0 && desc.isNotBlank()
            ) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartnersAccountsScreen(
    bundle: DinamoWorkspaceBundle,
    onBack: () -> Unit,
    onAddPartnerTx: (partnerKey: String, partnerName: String, txType: PartnerTxType, amountDa: Double, date: String, reason: String, receiptRef: String) -> Unit,
    onAddProfitDistribution: (partnerKey: String, partnerName: String, amountDa: Double, date: String, periodLabel: String, notes: String) -> Unit,
) {
    BackHandler(onBack = onBack)

    var showTxDialog by remember { mutableStateOf(false) }
    var showDistDialog by remember { mutableStateOf(false) }

    val partnerAName = bundle.workspace?.partnerAName ?: "Associé A"
    val partnerBName = bundle.workspace?.partnerBName ?: "Associé B"

    val summary = remember(bundle, partnerAName, partnerBName) {
        BusinessCalculator.calculateFinancialSummary(
            orders = bundle.orders,
            orderItems = bundle.orderItems,
            expenses = bundle.expenses,
            purchases = bundle.purchases,
            partnerTransactions = bundle.partnerTransactions,
            profitDistributions = bundle.profitDistributions,
            settings = bundle.settings,
            partnerAName = partnerAName,
            partnerBName = partnerBName,
        )
    }

    if (showTxDialog) {
        PartnerTxDialog(
            partnerAName = partnerAName,
            partnerBName = partnerBName,
            onDismiss = { showTxDialog = false },
            onSave = { key, name, type, amt, date, reason, receipt ->
                onAddPartnerTx(key, name, type, amt, date, reason, receipt)
                showTxDialog = false
            }
        )
    }

    if (showDistDialog) {
        ProfitDistributionDialog(
            partnerAName = partnerAName,
            partnerBName = partnerBName,
            onDismiss = { showDistDialog = false },
            onSave = { key, name, amt, date, period, notes ->
                onAddProfitDistribution(key, name, amt, date, period, notes)
                showDistDialog = false
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Associés & Partage 50/50", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                ) {
                    Text(
                        text = "Règle stricte : les avances et remboursements restent séparés dans le compte personnel de chaque associé et ne modifient jamais le partage des bénéfices (50 % / 50 %).",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Section 1: Comptes personnels (Avances / Remboursements / Retraits)
            item {
                SectionHeader(
                    title = "Comptes personnels des associés",
                    subtitle = "Avances, dépenses perso, remboursements et soldes",
                    trailing = {
                        FilledTonalButton(onClick = { showTxDialog = true }) {
                            Text("+ Opération")
                        }
                    }
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PartnerAccountCard(summary.partnerA)
                    PartnerAccountCard(summary.partnerB)
                }
            }

            // Section 2: Partage des bénéfices 50 / 50
            item {
                SectionHeader(
                    title = "Partage des bénéfices (50 % / 50 %)",
                    subtitle = "Bénéfice distribuable : ${formatDa(summary.distributableProfitDa)}",
                    trailing = {
                        Button(onClick = { showDistDialog = true }) {
                            Text("+ Distribuer")
                        }
                    }
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PartnerProfitCard(summary.partnerA)
                    PartnerProfitCard(summary.partnerB)
                }
            }

            // Section 3: Historique opérations associés
            item {
                SectionHeader(title = "Historique des avances & remboursements (${bundle.partnerTransactions.size})")
            }

            if (bundle.partnerTransactions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.AccountBalance,
                        title = "Aucune opération d'associé",
                        description = "Enregistrez les avances de trésorerie, remboursements et retraits."
                    )
                }
            } else {
                items(bundle.partnerTransactions, key = { it.id }) { tx ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("${tx.partnerName} • ${tx.txTypeEnum.label}", fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${tx.txDate} • ${tx.reason}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                formatDa(tx.amountDa),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (bundle.profitDistributions.isNotEmpty()) {
                item {
                    SectionHeader(title = "Distributions de bénéfices (${bundle.profitDistributions.size})")
                }
                items(bundle.profitDistributions, key = { it.id }) { d ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("${d.partnerName} • ${d.periodLabel}", fontWeight = FontWeight.SemiBold)
                                Text("${d.distDate} • ${d.notes.ifBlank { "Distribution 50/50" }}", style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                formatDa(d.amountDa),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = DinamoEmerald
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PartnerAccountCard(p: PartnerAccountSummary) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(p.partnerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Solde : ${formatDa(p.accountBalanceDa)}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = if (p.accountBalanceDa >= 0) DinamoCobalt else DinamoRose
                )
            }
            Text(
                "Avances : ${formatDa(p.advancesDa)} • Dépenses perso : ${formatDa(p.personalExpensesDa)}",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                "Remboursements : ${formatDa(p.reimbursementsDa)} • Retraits : ${formatDa(p.withdrawalsDa)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                if (p.accountBalanceDa > 0) "L'entreprise doit ${formatDa(p.accountBalanceDa)} à ${p.partnerName}."
                else if (p.accountBalanceDa < 0) "${p.partnerName} doit ${formatDa(-p.accountBalanceDa)} à l'entreprise."
                else "Compte à l'équilibre.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PartnerProfitCard(p: PartnerAccountSummary) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("${p.partnerName} — Part 50 %", fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Part calculée (50 %)")
                Text(formatDa(p.profitShare50Da), fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.SemiBold)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Déjà distribué")
                Text(formatDa(p.profitDistributedDa), fontFamily = JetBrainsMonoFontFamily)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Reste à distribuer", fontWeight = FontWeight.Bold)
                Text(formatDa(p.profitRemainingToDistributeDa), fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = DinamoEmerald)
            }
        }
    }
}

@Composable
private fun PartnerTxDialog(
    partnerAName: String,
    partnerBName: String,
    onDismiss: () -> Unit,
    onSave: (key: String, name: String, type: PartnerTxType, amt: Double, date: String, reason: String, receipt: String) -> Unit,
) {
    var partnerKey by remember { mutableStateOf("A") }
    var txType by remember { mutableStateOf(PartnerTxType.AVANCE) }
    var amountStr by remember { mutableStateOf("") }
    var dateStr by remember { mutableStateOf(todayIsoDate()) }
    var reason by remember { mutableStateOf("") }
    var receipt by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Opération compte associé") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = partnerKey == "A", onClick = { partnerKey = "A" }, label = { Text(partnerAName) }, modifier = Modifier.weight(1f))
                    FilterChip(selected = partnerKey == "B", onClick = { partnerKey = "B" }, label = { Text(partnerBName) }, modifier = Modifier.weight(1f))
                }
                DropdownSelector(
                    label = "Type d'opération",
                    selectedText = txType.label,
                    options = PartnerTxType.entries,
                    optionLabel = { it.label },
                    onSelect = { txType = it }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amountStr, onValueChange = { amountStr = it }, label = { Text("Montant (DA) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = dateStr, onValueChange = { dateStr = it }, label = { Text("Date") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Motif *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = receipt, onValueChange = { receipt = it }, label = { Text("Justificatif") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            val amt = amountStr.toDoubleOrNull() ?: 0.0
            val pName = if (partnerKey == "A") partnerAName else partnerBName
            Button(
                onClick = { onSave(partnerKey, pName, txType, amt, dateStr, reason, receipt) },
                enabled = amt > 0.0 && reason.isNotBlank()
            ) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
private fun ProfitDistributionDialog(
    partnerAName: String,
    partnerBName: String,
    onDismiss: () -> Unit,
    onSave: (key: String, name: String, amt: Double, date: String, period: String, notes: String) -> Unit,
) {
    var partnerKey by remember { mutableStateOf("A") }
    var amountStr by remember { mutableStateOf("") }
    var dateStr by remember { mutableStateOf(todayIsoDate()) }
    var period by remember { mutableStateOf("Bilan mensuel") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Distribuer un bénéfice (50/50)") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = partnerKey == "A", onClick = { partnerKey = "A" }, label = { Text(partnerAName) }, modifier = Modifier.weight(1f))
                    FilterChip(selected = partnerKey == "B", onClick = { partnerKey = "B" }, label = { Text(partnerBName) }, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = amountStr, onValueChange = { amountStr = it }, label = { Text("Montant (DA) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = dateStr, onValueChange = { dateStr = it }, label = { Text("Date") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = period, onValueChange = { period = it }, label = { Text("Période *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            val amt = amountStr.toDoubleOrNull() ?: 0.0
            val pName = if (partnerKey == "A") partnerAName else partnerBName
            Button(
                onClick = { onSave(partnerKey, pName, amt, dateStr, period, notes) },
                enabled = amt > 0.0 && period.isNotBlank()
            ) { Text("Valider") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}
