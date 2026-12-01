package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.unit.dp
import com.example.domain.*
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SearchBarField
import com.example.ui.state.DinamoWorkspaceBundle
import com.example.ui.theme.DinamoAmber
import com.example.ui.theme.DinamoEmerald
import com.example.ui.theme.DinamoOrangeBright
import com.example.ui.theme.DinamoRose
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun CatalogStockScreen(
    bundle: DinamoWorkspaceBundle,
    initialTab: Int = 0,
    onSaveProduct: (
        existingId: String?,
        reference: String,
        name: String,
        type: String,
        description: String,
        compositionRule: String,
        active: Boolean,
        notes: String,
    ) -> Unit,
    onSaveVariant: (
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
    ) -> Unit,
    onAdjustStock: (variantId: String, delta: Long, reason: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }
    var searchQuery by remember { mutableStateOf("") }
    var lowStockOnly by remember(initialTab) { mutableStateOf(initialTab == 1) }

    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showProductDialog by remember { mutableStateOf(false) }

    var variantTargetProduct by remember { mutableStateOf<Product?>(null) }
    var editingVariant by remember { mutableStateOf<ProductVariant?>(null) }
    var showVariantDialog by remember { mutableStateOf(false) }

    var adjustTargetVariant by remember { mutableStateOf<ProductVariant?>(null) }

    val variantsByProduct = remember(bundle.variants) {
        bundle.variants.groupBy { it.productId }
    }

    if (showProductDialog) {
        ProductFormDialog(
            existing = editingProduct,
            onDismiss = {
                showProductDialog = false
                editingProduct = null
            },
            onSave = { ref, name, type, desc, comp, active, notes ->
                onSaveProduct(editingProduct?.id, ref, name, type, desc, comp, active, notes)
                showProductDialog = false
                editingProduct = null
            }
        )
    }

    if (showVariantDialog && variantTargetProduct != null) {
        val prod = variantTargetProduct!!
        VariantFormDialog(
            product = prod,
            existing = editingVariant,
            onDismiss = {
                showVariantDialog = false
                editingVariant = null
                variantTargetProduct = null
            },
            onSave = { sku, size, color, extra, sale, buy, stock, thresh, active ->
                onSaveVariant(
                    editingVariant?.id, prod.id, prod.name, sku, size, color,
                    extra, sale, buy, stock, thresh, active
                )
                showVariantDialog = false
                editingVariant = null
                variantTargetProduct = null
            }
        )
    }

    if (adjustTargetVariant != null) {
        val v = adjustTargetVariant!!
        StockAdjustmentDialog(
            variant = v,
            allowNegativeStock = bundle.settings.allowNegativeStock,
            onDismiss = { adjustTargetVariant = null },
            onConfirm = { delta, reason ->
                onAdjustStock(v.id, delta, reason)
                adjustTargetVariant = null
            }
        )
    }

    Scaffold(
        floatingActionButton = {
            if (selectedTab == 0) {
                FloatingActionButton(
                    onClick = {
                        editingProduct = null
                        showProductDialog = true
                    },
                    containerColor = DinamoOrangeBright,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("catalog_fab_add_product")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Nouveau produit")
                }
            }
        }
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Catalogue") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Stocks") })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Mouvements") })
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(Modifier.height(10.dp))
                SearchBarField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = when (selectedTab) {
                        0 -> "Produit, référence, type..."
                        1 -> "Variante, SKU, taille, couleur..."
                        else -> "Motif, référence, variante..."
                    },
                    testTag = "catalog_search_field"
                )
                Spacer(Modifier.height(8.dp))

                when (selectedTab) {
                    0 -> {
                        val filteredProds = remember(bundle.products, searchQuery) {
                            val q = searchQuery.trim()
                            if (q.isEmpty()) bundle.products
                            else bundle.products.filter {
                                it.name.contains(q, true) || it.reference.contains(q, true) || it.type.contains(q, true)
                            }
                        }
                        if (filteredProds.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Rounded.Inventory2,
                                title = "Catalogue vide",
                                description = "Ajoutez vos produits et leurs variantes (taille, pointure, couleur, prix, seuil d'alerte).",
                                actionLabel = "Ajouter un produit",
                                onAction = {
                                    editingProduct = null
                                    showProductDialog = true
                                }
                            )
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(bottom = 84.dp)
                            ) {
                                items(filteredProds, key = { it.id }) { prod ->
                                    val pVariants = variantsByProduct[prod.id].orEmpty()
                                    ProductCard(
                                        product = prod,
                                        variants = pVariants,
                                        onEditProduct = {
                                            editingProduct = prod
                                            showProductDialog = true
                                        },
                                        onAddVariant = {
                                            variantTargetProduct = prod
                                            editingVariant = null
                                            showVariantDialog = true
                                        },
                                        onEditVariant = { v ->
                                            variantTargetProduct = prod
                                            editingVariant = v
                                            showVariantDialog = true
                                        }
                                    )
                                }
                            }
                        }
                    }

                    1 -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = lowStockOnly,
                                onClick = { lowStockOnly = !lowStockOnly },
                                leadingIcon = { Icon(Icons.Rounded.WarningAmber, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Stock faible / rupture (${bundle.variants.count { it.lowStock }})") }
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        val filteredVars = remember(bundle.variants, searchQuery, lowStockOnly) {
                            val q = searchQuery.trim()
                            bundle.variants.filter { v ->
                                val matchQ = q.isEmpty() || v.productName.contains(q, true) ||
                                    v.sku.contains(q, true) || v.size.contains(q, true) || v.color.contains(q, true)
                                val matchLow = !lowStockOnly || v.lowStock
                                matchQ && matchLow
                            }
                        }
                        if (filteredVars.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Rounded.Inventory,
                                title = "Aucune variante affichée",
                                description = "Ajustez le filtre ou créez des variantes dans l'onglet Catalogue."
                            )
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 24.dp)
                            ) {
                                items(filteredVars, key = { it.id }) { v ->
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            1.dp,
                                            if (v.lowStock) DinamoAmber else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(v.productName, fontWeight = FontWeight.Bold)
                                                Text(
                                                    "${v.displayLabel} • SKU: ${v.sku}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                                    Text(
                                                        "Physique: ${v.stock}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontFamily = JetBrainsMonoFontFamily
                                                    )
                                                    Text(
                                                        "Réservé: ${v.reservedStock}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontFamily = JetBrainsMonoFontFamily
                                                    )
                                                    Text(
                                                        "Dispo: ${v.availableStock}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontFamily = JetBrainsMonoFontFamily,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (v.availableStock <= 0) DinamoRose else if (v.lowStock) DinamoAmber else DinamoEmerald
                                                    )
                                                }
                                                Text(
                                                    "Seuil alerte : ${v.lowStockThreshold}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            FilledTonalButton(
                                                onClick = { adjustTargetVariant = v },
                                                modifier = Modifier.testTag("adjust_stock_${v.sku}")
                                            ) {
                                                Text("+ / -")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        val filteredMv = remember(bundle.stockMovements, searchQuery) {
                            val q = searchQuery.trim()
                            if (q.isEmpty()) bundle.stockMovements
                            else bundle.stockMovements.filter {
                                it.variantLabel.contains(q, true) ||
                                    it.reason.contains(q, true) ||
                                    it.referenceLabel.contains(q, true)
                            }
                        }
                        if (filteredMv.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Rounded.SwapVert,
                                title = "Aucun mouvement de stock",
                                description = "Chaque entrée d'achat, réservation, vente ou ajustement manuel apparaîtra ici."
                            )
                        } else {
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(bottom = 24.dp)
                            ) {
                                items(filteredMv, key = { it.id }) { mv ->
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(mv.variantLabel, fontWeight = FontWeight.SemiBold)
                                                Text(
                                                    "${MovementType.fromRaw(mv.movementType).label} • ${mv.reason}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    "${mv.userName} • ${formatTimestampFr(mv.createdAt)}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            val sign = if (mv.quantityDelta > 0) "+" else ""
                                            Text(
                                                text = "$sign${mv.quantityDelta}",
                                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                                fontWeight = FontWeight.Bold,
                                                color = if (mv.quantityDelta >= 0) DinamoEmerald else DinamoRose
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
    }
}

@Composable
private fun ProductCard(
    product: Product,
    variants: List<ProductVariant>,
    onEditProduct: () -> Unit,
    onAddVariant: () -> Unit,
    onEditVariant: (ProductVariant) -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(product.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (!product.active) {
                            Text("(Inactif)", style = MaterialTheme.typography.labelSmall, color = DinamoRose)
                        }
                    }
                    Text(
                        "Réf: ${product.reference}" + if (product.type.isNotBlank()) " • ${product.type}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    IconButton(onClick = onEditProduct) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Modifier produit")
                    }
                    FilledTonalIconButton(onClick = onAddVariant) {
                        Icon(Icons.Rounded.Add, contentDescription = "Ajouter variante")
                    }
                }
            }

            if (variants.isEmpty()) {
                Text(
                    "Aucune variante. Appuyez sur + pour ajouter taille / couleur / prix.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                variants.forEach { v ->
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEditVariant(v) }
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${v.displayLabel}" + if (!v.active) " (Inactive)" else "",
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "SKU: ${v.sku} • Stock dispo: ${v.availableStock}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (v.lowStock) DinamoAmber else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    formatDa(v.salePriceDa),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Coût: ${formatDa(v.purchasePriceDa)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductFormDialog(
    existing: Product?,
    onDismiss: () -> Unit,
    onSave: (ref: String, name: String, type: String, desc: String, comp: String, active: Boolean, notes: String) -> Unit,
) {
    var reference by remember { mutableStateOf(existing?.reference.orEmpty()) }
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var type by remember { mutableStateOf(existing?.type.orEmpty()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var composition by remember { mutableStateOf(existing?.compositionRule.orEmpty()) }
    var active by remember { mutableStateOf(existing?.active ?: true) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Nouveau produit" else "Modifier produit") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = reference, onValueChange = { reference = it }, label = { Text("Référence / SKU *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nom du produit *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = type, onValueChange = { type = it }, label = { Text("Type / Catégorie") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = composition, onValueChange = { composition = it }, label = { Text("Composition / Règle") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Produit actif")
                    Switch(checked = active, onCheckedChange = { active = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(reference, name, type, description, composition, active, notes) },
                enabled = reference.isNotBlank() && name.isNotBlank()
            ) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
private fun VariantFormDialog(
    product: Product,
    existing: ProductVariant?,
    onDismiss: () -> Unit,
    onSave: (
        sku: String,
        size: String,
        color: String,
        extra: String,
        sale: Double,
        buy: Double,
        initialStock: Long,
        thresh: Long,
        active: Boolean,
    ) -> Unit,
) {
    var sku by remember { mutableStateOf(existing?.sku ?: "${product.reference}-") }
    var size by remember { mutableStateOf(existing?.size.orEmpty()) }
    var color by remember { mutableStateOf(existing?.color.orEmpty()) }
    var extra by remember { mutableStateOf(existing?.extraAttributes.orEmpty()) }
    var saleStr by remember { mutableStateOf(existing?.salePriceDa?.toInt()?.toString().orEmpty()) }
    var buyStr by remember { mutableStateOf(existing?.purchasePriceDa?.toInt()?.toString() ?: "0") }
    var stockStr by remember { mutableStateOf(existing?.stock?.toString() ?: "0") }
    var threshStr by remember { mutableStateOf(existing?.lowStockThreshold?.toString() ?: "5") }
    var active by remember { mutableStateOf(existing?.active ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Nouvelle variante — ${product.name}" else "Modifier variante") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = sku, onValueChange = { sku = it }, label = { Text("Référence SKU unique *") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = size, onValueChange = { size = it }, label = { Text("Taille / Pointure") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = color, onValueChange = { color = it }, label = { Text("Couleur") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = extra, onValueChange = { extra = it }, label = { Text("Attribut supplémentaire (optionnel)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = saleStr,
                        onValueChange = { saleStr = it },
                        label = { Text("Prix vente (DA) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = buyStr,
                        onValueChange = { buyStr = it },
                        label = { Text("Prix achat (DA)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (existing == null) {
                        OutlinedTextField(
                            value = stockStr,
                            onValueChange = { stockStr = it },
                            label = { Text("Stock initial") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = threshStr,
                        onValueChange = { threshStr = it },
                        label = { Text("Seuil alerte") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Variante active")
                    Switch(checked = active, onCheckedChange = { active = it })
                }
                if (existing != null) {
                    Text(
                        "Modifier le prix ici ne change jamais les anciennes commandes. Utilisez l'onglet Stocks pour ajuster la quantité.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            val sale = saleStr.toDoubleOrNull()
            Button(
                onClick = {
                    onSave(
                        sku, size, color, extra,
                        sale ?: 0.0,
                        buyStr.toDoubleOrNull() ?: 0.0,
                        stockStr.toLongOrNull() ?: 0L,
                        threshStr.toLongOrNull() ?: 5L,
                        active
                    )
                },
                enabled = sku.isNotBlank() && sale != null && sale >= 0.0
            ) { Text("Enregistrer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
private fun StockAdjustmentDialog(
    variant: ProductVariant,
    allowNegativeStock: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (delta: Long, reason: String) -> Unit,
) {
    var isAdd by remember { mutableStateOf(true) }
    var qtyStr by remember { mutableStateOf("1") }
    var reason by remember { mutableStateOf("") }

    val qty = qtyStr.toLongOrNull() ?: 0L
    val delta = if (isAdd) qty else -qty
    val projected = variant.stock + delta
    val blockedNegative = projected < 0L && !allowNegativeStock

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ajustement stock — ${variant.sku}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Stock physique actuel : ${variant.stock} (Réservé : ${variant.reservedStock})")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = isAdd, onClick = { isAdd = true }, label = { Text("+ Entrée") })
                    FilterChip(selected = !isAdd, onClick = { isAdd = false }, label = { Text("- Sortie / Perte") })
                }
                OutlinedTextField(
                    value = qtyStr,
                    onValueChange = { qtyStr = it },
                    label = { Text("Quantité *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Motif obligatoire *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Nouveau stock projeté : $projected" +
                        if (blockedNegative) " (Bloqué : stock négatif interdit)" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (blockedNegative) DinamoRose else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(delta, reason) },
                enabled = qty > 0L && reason.isNotBlank() && !blockedNegative
            ) { Text("Valider") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}
