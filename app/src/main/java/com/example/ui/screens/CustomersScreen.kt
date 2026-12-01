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

@Composable
fun CustomersScreen(
    bundle: DinamoWorkspaceBundle,
    onSaveCustomer: (
        existingId: String?,
        name: String,
        phone: String,
        instagram: String,
        wilaya: String,
        addresses: List<String>,
        notes: String,
    ) -> Unit,
    onDeleteCustomer: (Customer) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    var detailedMode by remember { mutableStateOf(false) } // Toggle Vue simplifiée vs Vue complète
    var selectedCustomerId by remember { mutableStateOf<String?>(null) }
    var editingCustomer by remember { mutableStateOf<Customer?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val ordersByCustomer = remember(bundle.orders) {
        bundle.orders.groupBy { it.customerId }
    }

    val filtered = remember(bundle.customers, query) {
        val q = query.trim()
        if (q.isEmpty()) bundle.customers
        else bundle.customers.filter {
            it.name.contains(q, true) ||
                it.phone.contains(q, true) ||
                it.normalizedPhone.contains(normalizeAlgerianPhone(q)) ||
                it.instagram.contains(q, true) ||
                it.wilaya.contains(q, true)
        }
    }

    val selectedCustomer = remember(selectedCustomerId, bundle.customers) {
        bundle.customers.firstOrNull { it.id == selectedCustomerId }
    }

    if (selectedCustomer != null) {
        CustomerFullProfileDialog(
            customer = selectedCustomer,
            orders = ordersByCustomer[selectedCustomer.id].orEmpty(),
            onDismiss = { selectedCustomerId = null },
            onDelete = {
                selectedCustomerId = null
                onDeleteCustomer(selectedCustomer)
            },
            onEdit = {
                editingCustomer = selectedCustomer
                selectedCustomerId = null
                showCreateDialog = true
            }
        )
    }

    if (showCreateDialog) {
        CustomerFormDialog(
            existing = editingCustomer,
            existingCustomers = bundle.customers,
            wilayas = bundle.settings.wilayas.ifEmpty { DEFAULT_ALGERIAN_WILAYAS },
            onDismiss = {
                showCreateDialog = false
                editingCustomer = null
            },
            onSave = { name, phone, insta, wilaya, addresses, notes ->
                onSaveCustomer(editingCustomer?.id, name, phone, insta, wilaya, addresses, notes)
                showCreateDialog = false
                editingCustomer = null
            }
        )
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingCustomer = null
                    showCreateDialog = true
                },
                containerColor = DinamoOrangeBright,
                contentColor = Color.White,
                modifier = Modifier.testTag("customers_fab_add")
            ) {
                Icon(Icons.Rounded.PersonAdd, contentDescription = "Nouveau client")
            }
        }
    ) { padding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(10.dp))
            SearchBarField(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Nom, téléphone, Instagram ou wilaya...",
                testTag = "customers_search_field"
            )
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${filtered.size} client(s)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !detailedMode,
                        onClick = { detailedMode = false },
                        label = { Text("Simplifiée") }
                    )
                    FilterChip(
                        selected = detailedMode,
                        onClick = { detailedMode = true },
                        label = { Text("Détaillée") }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.PeopleOutline,
                    title = "Aucun client enregistré",
                    description = "Les clients créés lors d'une commande ou manuellement apparaîtront ici sans doublon.",
                    actionLabel = "Ajouter un client",
                    onAction = {
                        editingCustomer = null
                        showCreateDialog = true
                    }
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 84.dp)
                ) {
                    items(filtered, key = { it.id }) { customer ->
                        val custOrders = ordersByCustomer[customer.id].orEmpty()
                        val lastOrder = custOrders.maxByOrNull { it.createdAt?.toDate()?.time ?: 0L }
                        val spent = custOrders
                            .filter { it.statusEnum == OrderStatus.LIVREE }
                            .sumOf { it.totalPayableDa }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedCustomerId = customer.id },
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(customer.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "${custOrders.size} cmd",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    PhoneContactAction(
                                        phone = customer.phone,
                                        modifier = Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        text = "• ${customer.wilaya}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                    if (customer.instagram.isNotBlank()) {
                                        InstagramProfileButton(customer.instagram, modifier = Modifier.size(40.dp))
                                    }
                                }
                                if (lastOrder != null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Dernière : ${lastOrder.orderNumber} (${formatDateShortFr(lastOrder.createdAt)})",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                        OrderStatusBadge(status = lastOrder.statusEnum)
                                    }
                                }
                                if (detailedMode) {
                                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                                    val deliveredCount = custOrders.count { it.statusEnum == OrderStatus.LIVREE }
                                    val cancelledCount = custOrders.count { it.statusEnum == OrderStatus.ANNULEE }
                                    val returnCount = custOrders.count { it.statusEnum == OrderStatus.RETOUR }
                                    Text(
                                        text = "Livrées: $deliveredCount • Annulées: $cancelledCount • Retours: $returnCount • Total dépensé (livrées): ${formatDa(spent)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = DinamoEmerald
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
private fun CustomerFullProfileDialog(
    customer: Customer,
    orders: List<Order>,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var showDeleteConfirmation by remember(customer.id) { mutableStateOf(false) }
    val sortedOrders = remember(orders) {
        orders.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
    }
    val delivered = orders.filter { it.statusEnum == OrderStatus.LIVREE }
    val cancelled = orders.count { it.statusEnum == OrderStatus.ANNULEE }
    val returned = orders.count { it.statusEnum == OrderStatus.RETOUR }
    val totalSpent = delivered.sumOf { it.totalPayableDa }
    val firstDate = sortedOrders.lastOrNull()?.createdAt
    val lastDate = sortedOrders.firstOrNull()?.createdAt

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(customer.name, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = { showDeleteConfirmation = true }) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Supprimer client")
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Modifier client")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Téléphone : ")
                    PhoneContactAction(
                        phone = customer.phone,
                        modifier = Modifier.weight(1f)
                    )
                    if (customer.instagram.isNotBlank()) {
                        InstagramProfileButton(customer.instagram, modifier = Modifier.size(40.dp))
                    }
                }
                Text("Wilaya : ${customer.wilaya}")
                if (customer.addresses.isNotEmpty()) {
                    Text("Adresse(s) :", fontWeight = FontWeight.SemiBold)
                    customer.addresses.forEach { addr -> Text("• $addr", style = MaterialTheme.typography.bodySmall) }
                }
                if (customer.notes.isNotBlank()) Text("Notes : ${customer.notes}", style = MaterialTheme.typography.bodySmall)

                HorizontalDivider()
                Text("Statistiques client", fontWeight = FontWeight.Bold)
                Text("Total commandes : ${orders.size} (Livrées : ${delivered.size}, Annulées : $cancelled, Retours : $returned)")
                Text(
                    "Total dépensé (ventes livrées) : ${formatDa(totalSpent)}",
                    fontWeight = FontWeight.Bold,
                    color = DinamoEmerald
                )
                Text("1ère commande : ${formatDateShortFr(firstDate)} • Dernière : ${formatDateShortFr(lastDate)}", style = MaterialTheme.typography.bodySmall)

                HorizontalDivider()
                Text("Historique des commandes", fontWeight = FontWeight.Bold)
                if (sortedOrders.isEmpty()) {
                    Text("Aucune commande pour ce client.", style = MaterialTheme.typography.bodySmall)
                } else {
                    sortedOrders.forEach { o ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${o.orderNumber} • ${formatDateShortFr(o.createdAt)}", fontWeight = FontWeight.SemiBold)
                                    Text(o.itemsSummary, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(formatDa(o.totalPayableDa), fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold)
                                    OrderStatusBadge(status = o.statusEnum)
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
            title = { Text("Supprimer cette fiche client ?") },
            text = {
                Text("La fiche sera supprimée définitivement. Les commandes déjà enregistrées et leurs coordonnées historiques seront conservées.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmation = false
                        onDelete()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Supprimer") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) { Text("Annuler") }
            }
        )
    }
}

@Composable
private fun CustomerFormDialog(
    existing: Customer?,
    existingCustomers: List<Customer>,
    wilayas: List<String>,
    onDismiss: () -> Unit,
    onSave: (name: String, phone: String, insta: String, wilaya: String, addresses: List<String>, notes: String) -> Unit,
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var phone by remember { mutableStateOf(existing?.phone.orEmpty()) }
    var insta by remember { mutableStateOf(existing?.instagram.orEmpty()) }
    var wilaya by remember { mutableStateOf(existing?.wilaya?.ifBlank { wilayas.first() } ?: wilayas.first()) }
    var addressesText by remember { mutableStateOf(existing?.addresses?.joinToString("\n").orEmpty()) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }

    val duplicateMatch = remember(phone, existingCustomers, existing) {
        val norm = normalizeAlgerianPhone(phone)
        if (norm.length >= 9) {
            existingCustomers.firstOrNull { it.normalizedPhone == norm && it.id != existing?.id }
        } else null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Nouveau client" else "Modifier client") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nom complet *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Téléphone *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (duplicateMatch != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = "Attention : un client existe déjà avec ce numéro (${duplicateMatch.name}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = insta,
                    onValueChange = { insta = it },
                    label = { Text("Instagram") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                DropdownSelector(
                    label = "Wilaya",
                    selectedText = wilaya,
                    options = wilayas,
                    optionLabel = { it },
                    onSelect = { wilaya = it }
                )
                OutlinedTextField(
                    value = addressesText,
                    onValueChange = { addressesText = it },
                    label = { Text("Adresse(s) (1 par ligne)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                if (existing != null) {
                    Text(
                        text = "Note : la modification des coordonnées n'altère pas l'adresse historique des anciennes commandes.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val addrs = addressesText.lines().map { it.trim() }.filter { it.isNotEmpty() }
                    onSave(name, phone, insta, wilaya, addrs, notes)
                },
                enabled = name.isNotBlank() && phone.isNotBlank()
            ) { Text("Enregistrer") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler") }
        }
    )
}
