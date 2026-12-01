package com.example.domain

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// --- Enums with French Labels & Safe Deserialization ---

enum class OrderStatus(val label: String) {
    NOUVELLE("Nouvelle"),
    A_CONFIRMER("À confirmer"),
    CONFIRMEE("Confirmée"),
    EN_PREPARATION("En préparation"),
    EXPEDIEE("Expédiée"),
    LIVREE("Livrée"),
    ANNULEE("Annulée"),
    RETOUR("Retour");

    companion object {
        fun fromRaw(raw: String?): OrderStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NOUVELLE
    }
}

enum class DeliveryMode(val label: String) {
    DOMICILE("Domicile"),
    BUREAU("Bureau"),
    MAIN_PROPRE("Main propre"),
    AUTRE("Autre");

    companion object {
        fun fromRaw(raw: String?): DeliveryMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DOMICILE
    }
}

enum class PaymentStatus(val label: String) {
    NON_PAYEE("Non payée"),
    PARTIELLE("Partielle"),
    ENCAISSEE("Encaissée");

    companion object {
        fun fromRaw(raw: String?): PaymentStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NON_PAYEE
    }
}

enum class StockState(val label: String) {
    NONE("Non réservé"),
    RESERVED("Réservé"),
    DEDUCTED("Déduit"),
    RELEASED("Libéré");

    companion object {
        fun fromRaw(raw: String?): StockState =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
    }
}

enum class MovementType(val label: String) {
    ENTREE_ACHAT("Entrée achat"),
    SORTIE_VENTE("Sortie vente"),
    RESERVATION("Réservation"),
    LIBERATION_ANNULATION("Libération annulation"),
    RETOUR_CLIENT("Retour client"),
    AJUSTEMENT_POSITIF("Ajustement +"),
    AJUSTEMENT_NEGATIF("Ajustement -");

    companion object {
        fun fromRaw(raw: String?): MovementType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AJUSTEMENT_POSITIF
    }
}

enum class PartnerTxType(val label: String) {
    AVANCE("Avance injectée"),
    REMBOURSEMENT("Remboursement reçu"),
    DEPENSE_PERSONNELLE("Dépense perso à rembourser"),
    RETRAIT("Retrait / prélèvement");

    companion object {
        fun fromRaw(raw: String?): PartnerTxType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AVANCE
    }
}

enum class ReturnShippingRule(val label: String) {
    DEDUCT_FROM_PROFIT("Déduire du bénéfice"),
    CHARGED_TO_CUSTOMER("Facturé / récupéré"),
    IGNORE("Ne pas compter (à valider)");

    companion object {
        fun fromRaw(raw: String?): ReturnShippingRule =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DEDUCT_FROM_PROFIT
    }
}

enum class DiscountScope(val label: String) {
    ORDER_ONLY("Remise globale commande"),
    LINE_AND_ORDER("Remise par ligne et globale");

    companion object {
        fun fromRaw(raw: String?): DiscountScope =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ORDER_ONLY
    }
}

// --- Firestore Data Models (All default values + @Keep + @IgnoreExtraProperties) ---

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val activeWorkspaceId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Workspace(
    @DocumentId val id: String = "",
    val name: String = "DINAMO SPORT",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val inviteCode: String = "",
    val lastJoinCode: String? = null,
    val partnerAName: String = "Associé A",
    val partnerAUid: String = "",
    val partnerBName: String? = null,
    val partnerBUid: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WorkspaceInvite(
    @DocumentId val id: String = "",
    val workspaceId: String = "",
    val workspaceName: String = "",
    val ownerId: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class BusinessSettings(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val stockReservationStatus: String = OrderStatus.CONFIRMEE.name,
    val stockDeductionStatus: String = OrderStatus.EXPEDIEE.name,
    val allowNegativeStock: Boolean = false,
    val deliveredCountsAsPaid: Boolean = true,
    val returnShippingCostRule: String = ReturnShippingRule.DEDUCT_FROM_PROFIT.name,
    val discountScope: String = DiscountScope.ORDER_ONLY.name,
    val wilayas: List<String> = DEFAULT_ALGERIAN_WILAYAS,
    val expenseCategories: List<String> = DEFAULT_EXPENSE_CATEGORIES,
    val nextOrderSeq: Long = 1L,
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Customer(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val phone: String = "",
    val normalizedPhone: String = "",
    val instagram: String = "",
    val wilaya: String = "",
    val addresses: List<String> = emptyList(),
    val notes: String = "",
    val createdBy: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val reference: String = "",
    val name: String = "",
    val type: String = "",
    val description: String = "",
    val compositionRule: String = "",
    val active: Boolean = true,
    val notes: String = "",
    val createdBy: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ProductVariant(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val productId: String = "",
    val productName: String = "",
    val sku: String = "",
    val size: String = "",
    val color: String = "",
    val extraAttributes: String = "",
    val salePriceDa: Double = 0.0,
    val purchasePriceDa: Double = 0.0,
    val stock: Long = 0L,
    val reservedStock: Long = 0L,
    val lowStockThreshold: Long = 5L,
    val active: Boolean = true,
    val createdBy: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val availableStock: Long get() = stock - reservedStock
    val displayLabel: String
        get() = listOf(size, color, extraAttributes)
            .filter { it.isNotBlank() }
            .joinToString(" • ")
            .ifBlank { sku }
    val lowStock: Boolean get() = active && availableStock <= lowStockThreshold
}

@Keep
@IgnoreExtraProperties
data class Order(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val orderNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val customerInstagram: String = "",
    val wilaya: String = "",
    val address: String = "",
    val carrierId: String = "",
    val carrierName: String = "",
    val deliveryMode: String = DeliveryMode.DOMICILE.name,
    val trackingRef: String = "",
    val shippingFeeDa: Double = 0.0,
    val itemsSubtotalDa: Double = 0.0,
    val discountDa: Double = 0.0,
    val manualAdjustmentDa: Double = 0.0,
    val manualAdjustmentReason: String = "",
    val totalPayableDa: Double = 0.0,
    val paidAmountDa: Double = 0.0,
    val paymentStatus: String = PaymentStatus.NON_PAYEE.name,
    val status: String = OrderStatus.NOUVELLE.name,
    val stockState: String = StockState.NONE.name,
    val itemCount: Long = 1L,
    val itemsSummary: String = "",
    val notes: String = "",
    val createdBy: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val statusEnum: OrderStatus get() = OrderStatus.fromRaw(status)
    val deliveryModeEnum: DeliveryMode get() = DeliveryMode.fromRaw(deliveryMode)
    val paymentStatusEnum: PaymentStatus get() = PaymentStatus.fromRaw(paymentStatus)
    val stockStateEnum: StockState get() = StockState.fromRaw(stockState)
}

@Keep
@IgnoreExtraProperties
data class OrderItem(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val orderId: String = "",
    val orderNumber: String = "",
    val productId: String = "",
    val variantId: String = "",
    val productName: String = "",
    val variantSku: String = "",
    val size: String = "",
    val color: String = "",
    val quantity: Long = 1L,
    val catalogPriceDa: Double = 0.0,
    val appliedPriceDa: Double = 0.0,
    val purchaseCostSnapshotDa: Double = 0.0,
    val lineDiscountDa: Double = 0.0,
    val lineTotalDa: Double = 0.0,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class OrderStatusHistory(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val orderId: String = "",
    val orderNumber: String = "",
    val fromStatus: String = "",
    val toStatus: String = OrderStatus.NOUVELLE.name,
    val changedByUid: String = "",
    val changedByName: String = "",
    val comment: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Carrier(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val phone: String = "",
    val contactInfo: String = "",
    val notes: String = "",
    val active: Boolean = true,
    val createdBy: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CarrierRate(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val carrierId: String = "",
    val wilaya: String = "",
    val deliveryMode: String = DeliveryMode.DOMICILE.name,
    val feeDa: Double = 0.0,
    val effectiveDate: String = "",
    val createdBy: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Supplier(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val phone: String = "",
    val contactInfo: String = "",
    val address: String = "",
    val notes: String = "",
    val active: Boolean = true,
    val createdBy: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Purchase(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val supplierId: String = "",
    val supplierName: String = "",
    val purchaseDate: String = "",
    val itemsTotalDa: Double = 0.0,
    val extraFeesDa: Double = 0.0,
    val totalCostDa: Double = 0.0,
    val paidAmountDa: Double = 0.0,
    val remainingDueDa: Double = 0.0,
    val validated: Boolean = false,
    val stockEntered: Boolean = false,
    val referenceDoc: String = "",
    val notes: String = "",
    val createdBy: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PurchaseItem(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val purchaseId: String = "",
    val productId: String = "",
    val variantId: String = "",
    val productName: String = "",
    val variantLabel: String = "",
    val quantity: Long = 1L,
    val unitCostDa: Double = 0.0,
    val lineTotalDa: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StockMovement(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val variantId: String = "",
    val productId: String = "",
    val variantLabel: String = "",
    val quantityDelta: Long = 0L,
    val movementType: String = MovementType.AJUSTEMENT_POSITIF.name,
    val reason: String = "",
    val referenceType: String = "AJUSTEMENT",
    val referenceId: String = "",
    val referenceLabel: String = "",
    val userId: String = "",
    val userName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val category: String = "",
    val amountDa: Double = 0.0,
    val expenseDate: String = "",
    val description: String = "",
    val reference: String = "",
    val receiptRef: String = "",
    val userId: String = "",
    val userName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PartnerTransaction(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val partnerKey: String = "A",
    val partnerName: String = "",
    val txType: String = PartnerTxType.AVANCE.name,
    val amountDa: Double = 0.0,
    val txDate: String = "",
    val reason: String = "",
    val receiptRef: String = "",
    val recordedByUid: String = "",
    val recordedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val txTypeEnum: PartnerTxType get() = PartnerTxType.fromRaw(txType)
}

@Keep
@IgnoreExtraProperties
data class ProfitDistribution(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val partnerKey: String = "A",
    val partnerName: String = "",
    val amountDa: Double = 0.0,
    val distDate: String = "",
    val periodLabel: String = "",
    val notes: String = "",
    val recordedByUid: String = "",
    val recordedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val action: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val details: String = "",
    val userId: String = "",
    val userName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

// --- Helpers & Defaults ---

fun formatDa(amount: Double): String {
    val formatter = NumberFormat.getNumberInstance(Locale.FRANCE).apply {
        maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
        minimumFractionDigits = 0
    }
    return "${formatter.format(amount)} DA"
}

fun normalizeAlgerianPhone(raw: String): String {
    val digits = raw.filter { it.isDigit() }
    return when {
        digits.startsWith("213") && digits.length >= 12 -> "0" + digits.substring(3)
        digits.startsWith("00213") && digits.length >= 14 -> "0" + digits.substring(5)
        else -> digits
    }
}

fun todayIsoDate(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

fun formatTimestampFr(ts: Timestamp?): String {
    if (ts == null) return "—"
    return SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE).format(ts.toDate())
}

fun formatDateShortFr(ts: Timestamp?): String {
    if (ts == null) return "—"
    return SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE).format(ts.toDate())
}

val DEFAULT_EXPENSE_CATEGORIES = listOf(
    "Publicité",
    "Transport",
    "Emballage",
    "Achat marchandise",
    "Autres frais"
)

val DEFAULT_ALGERIAN_WILAYAS = listOf(
    "01 - Adrar", "02 - Chlef", "03 - Laghouat", "04 - Oum El Bouaghi", "05 - Batna",
    "06 - Béjaïa", "07 - Biskra", "08 - Béchar", "09 - Blida", "10 - Bouira",
    "11 - Tamanrasset", "12 - Tébessa", "13 - Tlemcen", "14 - Tiaret", "15 - Tizi Ouzou",
    "16 - Alger", "17 - Djelfa", "18 - Jijel", "19 - Sétif", "20 - Saïda",
    "21 - Skikda", "22 - Sidi Bel Abbès", "23 - Annaba", "24 - Guelma", "25 - Constantine",
    "26 - Médéa", "27 - Mostaganem", "28 - M'Sila", "29 - Mascara", "30 - Ouargla",
    "31 - Oran", "32 - El Bayadh", "33 - Illizi", "34 - Bordj Bou Arreridj", "35 - Boumerdès",
    "36 - El Tarf", "37 - Tindouf", "38 - Tissemsilt", "39 - El Oued", "40 - Khenchela",
    "41 - Souk Ahras", "42 - Tipaza", "43 - Mila", "44 - Aïn Defla", "45 - Naâma",
    "46 - Aïn Témouchent", "47 - Ghardaïa", "48 - Relizane", "49 - Timimoun", "50 - Bordj Badji Mokhtar",
    "51 - Ouled Djellal", "52 - Béni Abbès", "53 - In Salah", "54 - In Guezzam", "55 - Touggourt",
    "56 - Djanet", "57 - El M'Ghair", "58 - El Meniaa"
)
