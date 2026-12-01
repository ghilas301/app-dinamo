package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.state.DinamoWorkspaceBundle
import com.example.ui.theme.DinamoAmber
import com.example.ui.theme.DinamoCobalt
import com.example.ui.theme.DinamoEmerald
import com.example.ui.theme.DinamoOrange
import com.example.ui.theme.DinamoRose

enum class MoreSection {
    HUB,
    CARRIERS,
    SUPPLIERS,
    FINANCES,
    PARTNERS,
    REPORTS,
    SETTINGS,
}

@Composable
fun MoreHubScreen(
    bundle: DinamoWorkspaceBundle,
    onNavigateSection: (MoreSection) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text = "Gestion avancée DINAMO SPORT",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Transporteurs, fournisseurs, finances, comptes associés 50/50, rapports et import",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
        }

        item {
            MoreMenuCard(
                title = "Transporteurs & Tarifs",
                subtitle = "${bundle.carriers.size} transporteur(s) • ${bundle.carrierRates.size} tarif(s) wilaya/mode",
                icon = Icons.Rounded.LocalShipping,
                accent = DinamoCobalt,
                testTag = "more_carriers_card",
                onClick = { onNavigateSection(MoreSection.CARRIERS) }
            )
        }
        item {
            MoreMenuCard(
                title = "Fournisseurs & Achats",
                subtitle = "${bundle.suppliers.size} fournisseur(s) • ${bundle.purchases.size} achat(s) & entrées stock",
                icon = Icons.Rounded.Store,
                accent = DinamoOrange,
                testTag = "more_suppliers_card",
                onClick = { onNavigateSection(MoreSection.SUPPLIERS) }
            )
        }
        item {
            MoreMenuCard(
                title = "Finances & Dépenses",
                subtitle = "${bundle.expenses.size} dépense(s) • CA commandé vs encaissé & rentabilité",
                icon = Icons.Rounded.AccountBalanceWallet,
                accent = DinamoRose,
                testTag = "more_finances_card",
                onClick = { onNavigateSection(MoreSection.FINANCES) }
            )
        }
        item {
            MoreMenuCard(
                title = "Associés & Partage 50 / 50",
                subtitle = "Avances, remboursements, soldes & distributions indépendantes",
                icon = Icons.Rounded.Handshake,
                accent = DinamoEmerald,
                testTag = "more_partners_card",
                onClick = { onNavigateSection(MoreSection.PARTNERS) }
            )
        }
        item {
            MoreMenuCard(
                title = "Bilans & Rapports",
                subtitle = "Bilan hebdomadaire, produits, wilayas, transporteurs & export CSV",
                icon = Icons.Rounded.BarChart,
                accent = DinamoCobalt,
                testTag = "more_reports_card",
                onClick = { onNavigateSection(MoreSection.REPORTS) }
            )
        }
        item {
            MoreMenuCard(
                title = "Import Tableur & Paramètres",
                subtitle = "Import CSV, code d'invitation associé, règles stock & wilayas",
                icon = Icons.Rounded.Settings,
                accent = DinamoAmber,
                testTag = "more_settings_card",
                onClick = { onNavigateSection(MoreSection.SETTINGS) }
            )
        }
    }
}

@Composable
private fun MoreMenuCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
