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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.*
import com.example.ui.components.DropdownSelector
import com.example.ui.components.SearchBarField
import com.example.ui.state.DinamoWorkspaceBundle
import com.example.ui.theme.DinamoEmerald
import com.example.ui.theme.DinamoOrangeBright
import com.example.ui.theme.JetBrainsMonoFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateOrderScreen(
    bundle: DinamoWorkspaceBundle,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSubmitOrder: (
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
    ) -> Unit,
) {
    val wilayas = bundle.settings.wilayas.ifEmpty { DEFAULT_ALGERIAN_WILAYAS }
    val activeCarriers = remember(bundle.carriers) { bundle.carriers.filter { it.active } }
    val activeVariants = remember(bundle.variants) { bundle.variants.filter { it.active } }

    // Client section state
    var selectedCustomer by remember { mutableStateOf<Customer?>(null) }
    var showCustomerPicker by remember { mutableStateOf(false) }
    var customerName by remember { mutableStateOf("") }
    var customerPhone by remember { mutableStateOf("") }
    var customerInstagram by remember { mutableStateOf("") }
    var wilaya by remember { mutableStateOf(wilayas.firstOrNull { it.contains("Alger") } ?: wilayas.first()) }
    var address by remember { mutableStateOf("") }

    // Duplicate phone detection when creating new client
    val matchingExistingCustomer = remember(customerPhone, selectedCustomer, bundle.customers) {
        if (selectedCustomer != null) null
        else {
            val norm = normalizeAlgerianPhone(customerPhone)
            if (norm.length >= 9) bundle.customers.firstOrNull { it.normalizedPhone == norm } else null
        }
    }

    // Delivery section state
    var selectedCarrier by remember(activeCarriers) { mutableStateOf(activeCarriers.firstOrNull()) }
    var deliveryMode by remember { mutableStateOf(DeliveryMode.DOMICILE) }
    var trackingRef by remember { mutableStateOf("") }
    var shippingFeeStr by remember { mutableStateOf("0") }
    var shippingManualOverride by remember { mutableStateOf(false) }

    // Auto-resolve shipping fee from CarrierRate when carrier/mode/wilaya changes
    val proposedRate = remember(selectedCarrier, wilaya, deliveryMode, bundle.carrierRates) {
        selectedCarrier?.let { carrier ->
            bundle.carrierRates.firstOrNull {
                it.carrierId == carrier.id && it.wilaya == wilaya && it.deliveryMode == deliveryMode.name
            }?.feeDa
        }
    }

    LaunchedEffect(proposedRate, shippingManualOverride) {
        if (!shippingManualOverride && proposedRate != null) {
            shippingFeeStr = if (proposedRate % 1.0 == 0.0) proposedRate.toInt().toString() else proposedRate.toString()
        }
    }

    // Order lines state
    val lines = remember { mutableStateListOf<OrderLineDraft>() }
    var showVariantPicker by remember { mutableStateOf(false) }

    // Totals & Summary state
    var discountStr by remember { mutableStateOf("0") }
    var manualAdjustmentStr by remember { mutableStateOf("0") }
    var manualAdjustmentReason by remember { mutableStateOf("") }
    var initialStatus by remember { mutableStateOf(OrderStatus.NOUVELLE) }
    var notes by remember { mutableStateOf("") }

    val shippingFee = shippingFeeStr.toDoubleOrNull() ?: 0.0
    val globalDiscount = discountStr.toDoubleOrNull() ?: 0.0
    val manualAdjustment = manualAdjustmentStr.toDoubleOrNull() ?: 0.0
    val totals = BusinessCalculator.calculateOrderTotals(lines, globalDiscount, shippingFee, manualAdjustment)

    val canSubmit = !isBusy &&
        customerName.isNotBlank() &&
        customerPhone.isNotBlank() &&
        lines.isNotEmpty() &&
        (manualAdjustment == 0.0 || manualAdjustmentReason.isNotBlank())

    if (showCustomerPicker) {
        CustomerPickerDialog(
            customers = bundle.customers,
            onDismiss = { showCustomerPicker = false },
            onSelect = { c ->
                selectedCustomer = c
                customerName = c.name
                customerPhone = c.phone
                customerInstagram = c.instagram
                if (c.wilaya.isNotBlank()) wilaya = c.wilaya
                if (c.addresses.isNotEmpty()) address = c.addresses.first()
                showCustomerPicker = false
            }
        )
    }

    if (showVariantPicker) {
        VariantPickerDialog(
            variants = activeVariants,
            onDismiss = { showVariantPicker = false },
            onSelect = { variant ->
                val idx = lines.indexOfFirst { it.variantId == variant.id }
                if (idx >= 0) {
                    val existing = lines[idx]
                    lines[idx] = existing.copy(quantity = existing.quantity + 1L)
                } else {
                    lines.add(
                        OrderLineDraft(
                            productId = variant.productId,
                            variantId = variant.id,
                            productName = variant.productName,
                            variantSku = variant.sku,
                            size = variant.size,
                            color = variant.color,
                            quantity = 1L,
                            catalogPriceDa = variant.salePriceDa,
                            appliedPriceDa = variant.salePriceDa,
                            purchaseCostSnapshotDa = variant.purchasePriceDa,
                        )
                    )
                }
                showVariantPicker = false
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Nouvelle commande", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("create_order_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour")
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Total à payer",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatDa(totals.totalPayableDa),
                            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            fontWeight = FontWeight.Bold,
                            color = DinamoEmerald
                        )
                    }
                    Button(
                        onClick = {
                            onSubmitOrder(
                                selectedCustomer?.id,
                                customerName,
                                customerPhone,
                                customerInstagram,
                                wilaya,
                                address,
                                selectedCarrier?.id.orEmpty(),
                                selectedCarrier?.name.orEmpty(),
                                deliveryMode,
                                trackingRef,
                                shippingFee,
                                globalDiscount,
                                manualAdjustment,
                                manualAdjustmentReason,
                                initialStatus,
                                notes,
                                lines.toList()
                            )
                        },
                        enabled = canSubmit,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DinamoOrangeBright,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("submit_order_button")
                    ) {
                        if (isBusy) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        else Text("Enregistrer")
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // SECTION 1: CLIENT
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("1. Client", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (selectedCustomer != null) {
                                TextButton(onClick = {
                                    selectedCustomer = null
                                    customerName = ""
                                    customerPhone = ""
                                    customerInstagram = ""
                                    address = ""
                                }) { Text("Nouveau") }
                            }
                            FilledTonalButton(
                                onClick = { showCustomerPicker = true },
                                modifier = Modifier.testTag("pick_existing_customer_button")
                            ) {
                                Icon(Icons.Rounded.PersonSearch, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Client existant")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = customerName,
                        onValueChange = { customerName = it },
                        label = { Text("Nom complet *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("order_customer_name")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = customerPhone,
                            onValueChange = { customerPhone = it },
                            label = { Text("Téléphone *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("order_customer_phone")
                        )
                        OutlinedTextField(
                            value = customerInstagram,
                            onValueChange = { customerInstagram = it },
                            label = { Text("Instagram") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (matchingExistingCustomer != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Client existant détecté : ${matchingExistingCustomer.name}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = {
                                    selectedCustomer = matchingExistingCustomer
                                    customerName = matchingExistingCustomer.name
                                    customerInstagram = matchingExistingCustomer.instagram
                                    if (matchingExistingCustomer.wilaya.isNotBlank()) wilaya = matchingExistingCustomer.wilaya
                                    if (matchingExistingCustomer.addresses.isNotEmpty()) address = matchingExistingCustomer.addresses.first()
                                }) { Text("Relier") }
                            }
                        }
                    }

                    DropdownSelector(
                        label = "Wilaya *",
                        selectedText = wilaya,
                        options = wilayas,
                        optionLabel = { it },
                        onSelect = {
                            wilaya = it
                            shippingManualOverride = false
                        }
                    )

                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Adresse de livraison") },
                        singleLine = false,
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // SECTION 2: LIVRAISON
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("2. Livraison & Transporteur", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    if (activeCarriers.isNotEmpty()) {
                        DropdownSelector(
                            label = "Transporteur",
                            selectedText = selectedCarrier?.name ?: "Aucun",
                            options = activeCarriers,
                            optionLabel = { it.name },
                            onSelect = {
                                selectedCarrier = it
                                shippingManualOverride = false
                            }
                        )
                    } else {
                        Text(
                            text = "Aucun transporteur configuré (modifiable dans Plus → Transporteurs).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DeliveryMode.entries.forEach { mode ->
                            FilterChip(
                                selected = deliveryMode == mode,
                                onClick = {
                                    deliveryMode = mode
                                    shippingManualOverride = false
                                },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = shippingFeeStr,
                            onValueChange = {
                                shippingFeeStr = it
                                shippingManualOverride = true
                            },
                            label = {
                                Text(
                                    if (proposedRate != null && !shippingManualOverride)
                                        "Frais livraison (Grille)"
                                    else "Frais livraison (DA)"
                                )
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("order_shipping_fee")
                        )
                        OutlinedTextField(
                            value = trackingRef,
                            onValueChange = { trackingRef = it },
                            label = { Text("Réf. suivi") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // SECTION 3: ARTICLES
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "3. Articles (${lines.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        FilledTonalButton(
                            onClick = { showVariantPicker = true },
                            modifier = Modifier.testTag("add_order_line_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Ajouter")
                        }
                    }

                    if (lines.isEmpty()) {
                        Text(
                            text = "Ajoutez au moins une variante produit. Les prix sont proposés depuis le catalogue et figés sur cette commande.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        lines.forEachIndexed { index, line ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(line.productName, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                "${line.variantSku} • ${listOf(line.size, line.color).filter { it.isNotBlank() }.joinToString(" / ")}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = { lines.removeAt(index) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer ligne")
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = {
                                                    if (line.quantity > 1L) lines[index] = line.copy(quantity = line.quantity - 1L)
                                                }
                                            ) { Icon(Icons.Rounded.RemoveCircleOutline, contentDescription = "Diminuer") }
                                            Text(
                                                text = line.quantity.toString(),
                                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                                fontWeight = FontWeight.Bold
                                            )
                                            IconButton(
                                                onClick = { lines[index] = line.copy(quantity = line.quantity + 1L) }
                                            ) { Icon(Icons.Rounded.AddCircleOutline, contentDescription = "Augmenter") }
                                        }

                                        var priceText by remember(line.variantId) {
                                            mutableStateOf(
                                                if (line.appliedPriceDa % 1.0 == 0.0) line.appliedPriceDa.toInt().toString()
                                                else line.appliedPriceDa.toString()
                                            )
                                        }
                                        OutlinedTextField(
                                            value = priceText,
                                            onValueChange = {
                                                priceText = it
                                                val p = it.toDoubleOrNull() ?: 0.0
                                                lines[index] = line.copy(appliedPriceDa = p.coerceAtLeast(0.0))
                                            },
                                            label = { Text("PU (DA)") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )

                                        Text(
                                            text = formatDa(line.lineTotalDa),
                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    OutlinedTextField(
                                        value = line.notes,
                                        onValueChange = { lines[index] = line.copy(notes = it) },
                                        label = { Text("Note ligne (facultatif)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // SECTION 4: RECAPITULATIF
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("4. Récapitulatif & Statut", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = discountStr,
                            onValueChange = { discountStr = it },
                            label = { Text("Remise (DA)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = manualAdjustmentStr,
                            onValueChange = { manualAdjustmentStr = it },
                            label = { Text("Ajustement (+/- DA)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (manualAdjustment != 0.0) {
                        OutlinedTextField(
                            value = manualAdjustmentReason,
                            onValueChange = { manualAdjustmentReason = it },
                            label = { Text("Motif de l'ajustement manuel *") },
                            isError = manualAdjustmentReason.isBlank(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    DropdownSelector(
                        label = "Statut initial",
                        selectedText = initialStatus.label,
                        options = OrderStatus.entries,
                        optionLabel = { it.label },
                        onSelect = { initialStatus = it }
                    )

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes générales") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )

                    HorizontalDivider()
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Sous-total articles")
                        Text(formatDa(totals.itemsSubtotalDa), fontFamily = JetBrainsMonoFontFamily)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Remise")
                        Text("-${formatDa(totals.discountDa)}", fontFamily = JetBrainsMonoFontFamily)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Frais de livraison")
                        Text("+${formatDa(totals.shippingFeeDa)}", fontFamily = JetBrainsMonoFontFamily)
                    }
                    if (totals.manualAdjustmentDa != 0.0) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Ajustement manuel")
                            Text(formatDa(totals.manualAdjustmentDa), fontFamily = JetBrainsMonoFontFamily)
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun CustomerPickerDialog(
    customers: List<Customer>,
    onDismiss: () -> Unit,
    onSelect: (Customer) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(customers, query) {
        if (query.isBlank()) customers
        else customers.filter {
            it.name.contains(query, true) || it.phone.contains(query, true) || it.wilaya.contains(query, true)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sélectionner un client") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.heightIn(max = 400.dp)) {
                SearchBarField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Nom ou téléphone...",
                    testTag = "customer_picker_search"
                )
                if (filtered.isEmpty()) {
                    Text("Aucun client trouvé.", style = MaterialTheme.typography.bodySmall)
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(filtered, key = { it.id }) { c ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(c) }
                            ) {
                                Column(Modifier.padding(10.dp)) {
                                    Text(c.name, fontWeight = FontWeight.SemiBold)
                                    Text("${c.phone} • ${c.wilaya}", style = MaterialTheme.typography.bodySmall)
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
}

@Composable
private fun VariantPickerDialog(
    variants: List<ProductVariant>,
    onDismiss: () -> Unit,
    onSelect: (ProductVariant) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(variants, query) {
        if (query.isBlank()) variants
        else variants.filter {
            it.productName.contains(query, true) ||
                it.sku.contains(query, true) ||
                it.size.contains(query, true) ||
                it.color.contains(query, true)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Choisir une variante") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.heightIn(max = 420.dp)) {
                SearchBarField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Produit, SKU, taille, couleur...",
                    testTag = "variant_picker_search"
                )
                if (filtered.isEmpty()) {
                    Text(
                        "Aucune variante active disponible. Créez vos produits dans Catalogue / Stock.",
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(filtered, key = { it.id }) { v ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(v) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(v.productName, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${v.displayLabel} • SKU: ${v.sku}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            "Dispo: ${v.availableStock} (Stock ${v.stock})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (v.lowStock) MaterialTheme.colorScheme.error else DinamoEmerald
                                        )
                                    }
                                    Text(
                                        formatDa(v.salePriceDa),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    )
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
}
