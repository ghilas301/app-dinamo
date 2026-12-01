package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import com.example.ui.state.DinamoWorkspaceBundle
import com.example.ui.theme.DinamoAmber
import com.example.ui.theme.DinamoEmerald
import com.example.ui.theme.DinamoOrangeBright
import com.example.ui.theme.DinamoRose
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CarriersScreen(
    bundle: DinamoWorkspaceBundle,
    onBack: () -> Unit,
    onSaveCarrier: (existingId: String?, name: String, phone: String, contactInfo: String, notes: String, active: Boolean) -> Unit,
    onSaveRate: (existingId: String?, carrierId: String, wilaya: String, mode: DeliveryMode, feeDa: Double) -> Unit,
    onDeleteRate: (rateId: String) -> Unit,
) {
    BackHandler(onBack = onBack)

    var editingCarrier by remember { mutableStateOf<Carrier?>(null) }
    var showCarrierDialog by remember { mutableStateOf(false) }
    var rateCarrier by remember { mutableStateOf<Carrier?>(null) }

    if (showCarrierDialog) {
        CarrierFormDialog(
            existing = editingCarrier,
            onDismiss = {
                showCarrierDialog = false
                editingCarrier = null
            },
            onSave = { name, phone, contact, notes, active ->
                onSaveCarrier(editingCarrier?.id, name, phone, contact, notes, active)
                showCarrierDialog = false
                editingCarrier = null
            }
        )
    }

    if (rateCarrier != null) {
        val c = rateCarrier!!
        CarrierRatesDialog(
            carrier = c,
            rates = bundle.carrierRates.filter { it.carrierId == c.id },
            wilayas = bundle.settings.wilayas.ifEmpty { DEFAULT_ALGERIAN_WILAYAS },
            onDismiss = { rateCarrier = null },
            onSaveRate = { existingId, wilaya, mode, fee ->
                onSaveRate(existingId, c.id, wilaya, mode, fee)
            },
            onDeleteRate = onDeleteRate
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Transporteurs & Tarifs", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingCarrier = null
                    showCarrierDialog = true
                },
                containerColor = DinamoOrangeBright,
                contentColor = Color.White
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Nouveau transporteur")
            }
        }
    ) { padding ->
        if (bundle.carriers.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                EmptyStateCard(
                    icon = Icons.Rounded.LocalShipping,
                    title = "Aucun transporteur",
                    description = "Ajoutez vos transporteurs (Yalidine, ZR Express, etc.) et configurez leurs tarifs par wilaya et mode.",
                    actionLabel = "Ajouter un transporteur",
                    onAction = {
                        editingCarrier = null
                        showCarrierDialog = true
                    }
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(bundle.carriers, key = { it.id }) { carrier ->
                    val rateCount = bundle.carrierRates.count { it.carrierId == carrier.id }
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        carrier.name + if (!carrier.active) " (Inactif)" else "",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (carrier.phone.isNotBlank()) {
                                        Text(carrier.phone, style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (carrier.contactInfo.isNotBlank()) {
                                        Text(carrier.contactInfo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                IconButton(onClick = {
                                    editingCarrier = carrier
                                    showCarrierDialog = true
                                }) { Icon(Icons.Rounded.Edit, contentDescription = "Modifier") }
                            }
                            FilledTonalButton(
                                onClick = { rateCarrier = carrier },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.PriceChange, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Grille tarifaire ($rateCount tarif(s))")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CarrierFormDialog(
    existing: Carrier?,
    onDismiss: () -> Unit,
    onSave: (name: String, phone: String, contactInfo: String, notes: String, active: Boolean) -> Unit,
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var phone by remember { mutableStateOf(existing?.phone.orEmpty()) }
    var contact by remember { mutableStateOf(existing?.contactInfo.orEmpty()) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var active by remember { mutableStateOf(existing?.active ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Nouveau transporteur" else "Modifier transporteur") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nom *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Téléphone") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = contact, onValueChange = { contact = it }, label = { Text("Contact / Agence") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Actif")
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, phone, contact, notes, active) }, enabled = name.isNotBlank()) {
                Text("Enregistrer")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
private fun CarrierRatesDialog(
    carrier: Carrier,
    rates: List<CarrierRate>,
    wilayas: List<String>,
    onDismiss: () -> Unit,
    onSaveRate: (existingId: String?, wilaya: String, mode: DeliveryMode, feeDa: Double) -> Unit,
    onDeleteRate: (rateId: String) -> Unit,
) {
    var selectedWilaya by remember { mutableStateOf(wilayas.firstOrNull { it.contains("Alger") } ?: wilayas.first()) }
    var selectedMode by remember { mutableStateOf(DeliveryMode.DOMICILE) }
    var feeStr by remember { mutableStateOf("500") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tarifs — ${carrier.name}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DropdownSelector(
                    label = "Wilaya",
                    selectedText = selectedWilaya,
                    options = wilayas,
                    optionLabel = { it },
                    onSelect = { selectedWilaya = it }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DropdownSelector(
                        label = "Mode",
                        selectedText = selectedMode.label,
                        options = DeliveryMode.entries,
                        optionLabel = { it.label },
                        onSelect = { selectedMode = it },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = feeStr,
                        onValueChange = { feeStr = it },
                        label = { Text("Tarif (DA)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Button(
                    onClick = {
                        val existing = rates.firstOrNull {
                            it.wilaya == selectedWilaya && it.deliveryMode == selectedMode.name
                        }
                        onSaveRate(existing?.id, selectedWilaya, selectedMode, feeStr.toDoubleOrNull() ?: 0.0)
                    },
                    enabled = (feeStr.toDoubleOrNull() ?: -1.0) >= 0.0,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Ajouter / Mettre à jour ce tarif") }

                HorizontalDivider()
                if (rates.isEmpty()) {
                    Text("Aucun tarif configuré.", style = MaterialTheme.typography.bodySmall)
                } else {
                    rates.sortedBy { it.wilaya }.forEach { r ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("${r.wilaya} • ${DeliveryMode.fromRaw(r.deliveryMode).label}", fontWeight = FontWeight.Medium)
                                Text("En vigueur : ${r.effectiveDate}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(formatDa(r.feeDa), fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { onDeleteRate(r.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer tarif")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fermer") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuppliersPurchasesScreen(
    bundle: DinamoWorkspaceBundle,
    onBack: () -> Unit,
    onSaveSupplier: (existingId: String?, name: String, phone: String, contactInfo: String, address: String, notes: String, active: Boolean) -> Unit,
    onCreatePurchase: (
        supplier: Supplier,
        purchaseDate: String,
        extraFeesDa: Double,
        paidAmountDa: Double,
        validateAndEnterStock: Boolean,
        referenceDoc: String,
        notes: String,
        lines: List<Triple<ProductVariant, Long, Double>>,
    ) -> Unit,
    onValidatePurchase: (Purchase) -> Unit,
    onUpdatePurchasePayment: (Purchase, Double) -> Unit,
) {
    BackHandler(onBack = onBack)

    var tab by remember { mutableStateOf(0) } // 0 = Achats, 1 = Fournisseurs
    var showSupplierDialog by remember { mutableStateOf(false) }
    var editingSupplier by remember { mutableStateOf<Supplier?>(null) }
    var showPurchaseDialog by remember { mutableStateOf(false) }
    var paymentEditPurchase by remember { mutableStateOf<Purchase?>(null) }

    if (showSupplierDialog) {
        SupplierFormDialog(
            existing = editingSupplier,
            onDismiss = {
                showSupplierDialog = false
                editingSupplier = null
            },
            onSave = { name, phone, contact, addr, notes, active ->
                onSaveSupplier(editingSupplier?.id, name, phone, contact, addr, notes, active)
                showSupplierDialog = false
                editingSupplier = null
            }
        )
    }

    if (showPurchaseDialog && bundle.suppliers.isNotEmpty()) {
        PurchaseFormDialog(
            suppliers = bundle.suppliers.filter { it.active },
            variants = bundle.variants.filter { it.active },
            onDismiss = { showPurchaseDialog = false },
            onSave = { sup, date, extra, paid, validate, ref, notes, lines ->
                onCreatePurchase(sup, date, extra, paid, validate, ref, notes, lines)
                showPurchaseDialog = false
            }
        )
    }

    if (paymentEditPurchase != null) {
        val p = paymentEditPurchase!!
        var paidStr by remember { mutableStateOf(p.paidAmountDa.toInt().toString()) }
        AlertDialog(
            onDismissRequest = { paymentEditPurchase = null },
            title = { Text("Paiement — ${p.supplierName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Coût total : ${formatDa(p.totalCostDa)}")
                    OutlinedTextField(
                        value = paidStr,
                        onValueChange = { paidStr = it },
                        label = { Text("Montant payé (DA)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdatePurchasePayment(p, paidStr.toDoubleOrNull() ?: p.paidAmountDa)
                    paymentEditPurchase = null
                }) { Text("Enregistrer") }
            },
            dismissButton = { TextButton(onClick = { paymentEditPurchase = null }) { Text("Annuler") } }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Fournisseurs & Achats", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour")
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (tab == 1 || bundle.suppliers.isEmpty()) {
                        editingSupplier = null
                        showSupplierDialog = true
                    } else {
                        showPurchaseDialog = true
                    }
                },
                containerColor = DinamoOrangeBright,
                contentColor = Color.White
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Ajouter")
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Achats (${bundle.purchases.size})") })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Fournisseurs (${bundle.suppliers.size})") })
            }

            if (tab == 0) {
                if (bundle.purchases.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(16.dp)) {
                        EmptyStateCard(
                            icon = Icons.Rounded.ShoppingCartCheckout,
                            title = "Aucun achat fournisseur",
                            description = if (bundle.suppliers.isEmpty())
                                "Créez d'abord un fournisseur, puis enregistrez vos réapprovisionnements avec entrée de stock automatique."
                            else "Enregistrez un achat pour alimenter le stock et suivre les paiements.",
                            actionLabel = if (bundle.suppliers.isEmpty()) "Créer un fournisseur" else "Nouvel achat",
                            onAction = {
                                if (bundle.suppliers.isEmpty()) {
                                    tab = 1
                                    showSupplierDialog = true
                                } else showPurchaseDialog = true
                            }
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(bundle.purchases, key = { it.id }) { p ->
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(p.supplierName, fontWeight = FontWeight.Bold)
                                        Text(p.purchaseDate, style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text(
                                        "Total : ${formatDa(p.totalCostDa)} • Payé : ${formatDa(p.paidAmountDa)} • Reste dû : ${formatDa(p.remainingDueDa)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (p.remainingDueDa > 0) DinamoAmber else DinamoEmerald
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            if (p.stockEntered) "Stock entré" else "En attente validation stock",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (p.stockEntered) DinamoEmerald else DinamoRose
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            TextButton(onClick = { paymentEditPurchase = p }) { Text("Paiement") }
                                            if (!p.stockEntered) {
                                                Button(onClick = { onValidatePurchase(p) }) {
                                                    Text("Valider + Stock")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (bundle.suppliers.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(16.dp)) {
                        EmptyStateCard(
                            icon = Icons.Rounded.Store,
                            title = "Aucun fournisseur",
                            description = "Ajoutez vos fournisseurs pour suivre les achats et soldes dus.",
                            actionLabel = "Ajouter un fournisseur",
                            onAction = {
                                editingSupplier = null
                                showSupplierDialog = true
                            }
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(bundle.suppliers, key = { it.id }) { s ->
                            val supPurchases = bundle.purchases.filter { it.supplierId == s.id }
                            val totalPurchased = supPurchases.sumOf { it.totalCostDa }
                            val totalDue = supPurchases.sumOf { it.remainingDueDa }
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth().clickable {
                                    editingSupplier = s
                                    showSupplierDialog = true
                                }
                            ) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(s.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    if (s.phone.isNotBlank()) Text("${s.phone} • ${s.address}", style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        "${supPurchases.size} achat(s) • Total : ${formatDa(totalPurchased)} • Reste dû : ${formatDa(totalDue)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (totalDue > 0) DinamoAmber else DinamoEmerald
                                    )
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
private fun SupplierFormDialog(
    existing: Supplier?,
    onDismiss: () -> Unit,
    onSave: (name: String, phone: String, contactInfo: String, address: String, notes: String, active: Boolean) -> Unit,
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var phone by remember { mutableStateOf(existing?.phone.orEmpty()) }
    var contact by remember { mutableStateOf(existing?.contactInfo.orEmpty()) }
    var address by remember { mutableStateOf(existing?.address.orEmpty()) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }
    var active by remember { mutableStateOf(existing?.active ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Nouveau fournisseur" else "Modifier fournisseur") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nom *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Téléphone") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = contact, onValueChange = { contact = it }, label = { Text("Contact") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Adresse") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Actif")
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, phone, contact, address, notes, active) }, enabled = name.isNotBlank()) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
private fun PurchaseFormDialog(
    suppliers: List<Supplier>,
    variants: List<ProductVariant>,
    onDismiss: () -> Unit,
    onSave: (
        supplier: Supplier,
        purchaseDate: String,
        extraFeesDa: Double,
        paidAmountDa: Double,
        validateAndEnterStock: Boolean,
        referenceDoc: String,
        notes: String,
        lines: List<Triple<ProductVariant, Long, Double>>,
    ) -> Unit,
) {
    var selectedSupplier by remember { mutableStateOf(suppliers.first()) }
    var dateStr by remember { mutableStateOf(todayIsoDate()) }
    var extraStr by remember { mutableStateOf("0") }
    var paidStr by remember { mutableStateOf("0") }
    var refDoc by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var validateStock by remember { mutableStateOf(true) }

    val lines = remember { mutableStateListOf<Triple<ProductVariant, Long, Double>>() }
    var selectedVarToAdd by remember { mutableStateOf(variants.firstOrNull()) }
    var addQtyStr by remember { mutableStateOf("10") }
    var addCostStr by remember { mutableStateOf(variants.firstOrNull()?.purchasePriceDa?.toInt()?.toString() ?: "0") }

    val itemsTotal = lines.sumOf { (_, q, c) -> q * c }
    val totalCost = itemsTotal + (extraStr.toDoubleOrNull() ?: 0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nouvel achat fournisseur") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DropdownSelector(
                    label = "Fournisseur *",
                    selectedText = selectedSupplier.name,
                    options = suppliers,
                    optionLabel = { it.name },
                    onSelect = { selectedSupplier = it }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = dateStr, onValueChange = { dateStr = it }, label = { Text("Date (AAAA-MM-JJ)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = refDoc, onValueChange = { refDoc = it }, label = { Text("N° Facture / Bon") }, singleLine = true, modifier = Modifier.weight(1f))
                }

                HorizontalDivider()
                Text("Ajouter une variante", fontWeight = FontWeight.Bold)
                if (variants.isEmpty()) {
                    Text("Créez d'abord des variantes dans Catalogue.", style = MaterialTheme.typography.bodySmall)
                } else {
                    DropdownSelector(
                        label = "Variante",
                        selectedText = selectedVarToAdd?.let { "${it.productName} (${it.displayLabel})" }.orEmpty(),
                        options = variants,
                        optionLabel = { "${it.productName} • ${it.displayLabel}" },
                        onSelect = {
                            selectedVarToAdd = it
                            addCostStr = it.purchasePriceDa.toInt().toString()
                        }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = addQtyStr, onValueChange = { addQtyStr = it }, label = { Text("Qté") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = addCostStr, onValueChange = { addCostStr = it }, label = { Text("Coût U.") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                        FilledTonalButton(onClick = {
                            val v = selectedVarToAdd ?: return@FilledTonalButton
                            val q = addQtyStr.toLongOrNull() ?: 0L
                            val c = addCostStr.toDoubleOrNull() ?: 0.0
                            if (q > 0L && c >= 0.0) lines.add(Triple(v, q, c))
                        }) { Text("+") }
                    }
                }

                lines.forEachIndexed { idx, (v, q, c) ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("${q}x ${v.productName} (${v.displayLabel}) @ ${formatDa(c)}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        IconButton(onClick = { lines.removeAt(idx) }) { Icon(Icons.Rounded.Close, contentDescription = "Retirer") }
                    }
                }

                HorizontalDivider()
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = extraStr, onValueChange = { extraStr = it }, label = { Text("Frais annexes") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = paidStr, onValueChange = { paidStr = it }, label = { Text("Payé (DA)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                Text("Coût total : ${formatDa(totalCost)}", fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Valider & entrer en stock", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = validateStock, onCheckedChange = { validateStock = it })
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        selectedSupplier, dateStr, extraStr.toDoubleOrNull() ?: 0.0,
                        paidStr.toDoubleOrNull() ?: 0.0, validateStock, refDoc, notes, lines.toList()
                    )
                },
                enabled = lines.isNotEmpty()
            ) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}
