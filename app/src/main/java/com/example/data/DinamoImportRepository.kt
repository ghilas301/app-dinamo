package com.example.data

import com.example.domain.*
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.UUID

data class ImportReport(
    val importedCount: Int,
    val skippedCount: Int,
    val notes: List<String>,
)

class DinamoImportRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Connexion requise pour importer des données.")

    private fun actorName(): String =
        auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: auth.currentUser?.email?.substringBefore("@")
            ?: "Associé"

    suspend fun importVariants(
        wsId: String,
        memberUids: List<String>,
        rows: List<ImportedVariantRow>,
        existingProducts: List<Product>,
        existingVariants: List<ProductVariant>,
    ): Result<ImportReport> = try {
        val uid = requireUserId()
        val actor = actorName()
        val wsRef = db.collection("workspaces").document(wsId)
        val validRows = rows.filter { it.error == null }
        val existingSkus = existingVariants.map { it.sku.lowercase() }.toMutableSet()
        val productMap = existingProducts.associateBy { it.name.lowercase() }.toMutableMap()

        var imported = 0
        var skipped = 0
        val notes = mutableListOf<String>()
        val batch = db.batch()

        for (row in validRows) {
            if (row.sku.lowercase() in existingSkus) {
                skipped++
                notes.add("Ligne ${row.rowNumber} ignorée : SKU '${row.sku}' déjà existant.")
                continue
            }
            existingSkus.add(row.sku.lowercase())

            val prodKey = row.productName.lowercase()
            val productId = productMap[prodKey]?.id ?: run {
                val pRef = wsRef.collection("products").document()
                val pRefCode = "PRD-${UUID.randomUUID().toString().take(6).uppercase()}"
                batch.set(
                    pRef,
                    mapOf(
                        "memberUids" to memberUids,
                        "reference" to pRefCode,
                        "name" to row.productName.take(150),
                        "type" to "Importé",
                        "description" to "",
                        "compositionRule" to "",
                        "active" to true,
                        "notes" to "Importé depuis tableur",
                        "createdBy" to uid,
                        "updatedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                productMap[prodKey] = Product(id = pRef.id, name = row.productName)
                pRef.id
            }

            val vRef = wsRef.collection("variants").document()
            batch.set(
                vRef,
                mapOf(
                    "memberUids" to memberUids,
                    "productId" to productId,
                    "productName" to row.productName.take(150),
                    "sku" to row.sku.take(80),
                    "size" to row.size.take(50),
                    "color" to row.color.take(50),
                    "extraAttributes" to "",
                    "salePriceDa" to row.salePriceDa,
                    "purchasePriceDa" to row.purchasePriceDa,
                    "stock" to row.stock,
                    "reservedStock" to 0L,
                    "lowStockThreshold" to 5L,
                    "active" to row.active,
                    "createdBy" to uid,
                    "updatedBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            if (row.stock != 0L) {
                batch.set(
                    wsRef.collection("stock_movements").document(),
                    mapOf(
                        "memberUids" to memberUids,
                        "variantId" to vRef.id,
                        "productId" to productId,
                        "variantLabel" to "${row.productName} (${row.sku})".take(150),
                        "quantityDelta" to row.stock,
                        "movementType" to MovementType.AJUSTEMENT_POSITIF.name,
                        "reason" to "Import initial tableur",
                        "referenceType" to "AJUSTEMENT",
                        "referenceId" to vRef.id,
                        "referenceLabel" to row.sku.take(100),
                        "userId" to uid,
                        "userName" to actor,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            imported++
        }
        if (imported > 0) batch.commit().await()
        Result.success(ImportReport(imported, skipped + rows.count { it.error != null }, notes))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "workspaces/$wsId/variants")
        Result.failure(e)
    }

    suspend fun importOrders(
        wsId: String,
        memberUids: List<String>,
        rows: List<ImportedOrderRow>,
        existingCustomers: List<Customer>,
        existingOrders: List<Order>,
    ): Result<ImportReport> = try {
        val uid = requireUserId()
        val actor = actorName()
        val wsRef = db.collection("workspaces").document(wsId)
        val validRows = rows.filter { it.error == null }
        val existingNumbers = existingOrders.map { it.orderNumber.lowercase() }.toMutableSet()
        val customerByPhone = existingCustomers.associateBy { it.normalizedPhone }.toMutableMap()

        var imported = 0
        var skipped = 0
        val notes = mutableListOf<String>()
        val batch = db.batch()

        for (row in validRows) {
            if (row.orderNumber.lowercase() in existingNumbers) {
                skipped++
                notes.add("Ligne ${row.rowNumber} ignorée : N° commande '${row.orderNumber}' déjà présent.")
                continue
            }
            existingNumbers.add(row.orderNumber.lowercase())

            val normPhone = normalizeAlgerianPhone(row.phone).ifBlank { row.phone }.take(30)
            val customerId = customerByPhone[normPhone]?.id ?: run {
                val cRef = wsRef.collection("customers").document()
                batch.set(
                    cRef,
                    mapOf(
                        "memberUids" to memberUids,
                        "name" to row.customerName.take(120),
                        "phone" to row.phone.take(40),
                        "normalizedPhone" to normPhone,
                        "instagram" to row.instagram.take(100),
                        "wilaya" to row.wilaya.take(80),
                        "addresses" to listOf(row.address).filter { it.isNotBlank() },
                        "notes" to "Importé depuis tableur",
                        "createdBy" to uid,
                        "updatedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                customerByPhone[normPhone] = Customer(id = cRef.id, normalizedPhone = normPhone)
                cRef.id
            }

            val oRef = wsRef.collection("orders").document()
            val itemsSub = (row.unitPriceDa * row.quantity).coerceAtLeast(0.0)
            val adjustment = row.totalSheetDa - row.recalculatedTotalDa
            val finalTotal = row.totalSheetDa.coerceAtLeast(0.0)
            val paid = if (row.status == OrderStatus.LIVREE) finalTotal else 0.0
            val payStatus = if (paid >= finalTotal && finalTotal > 0) PaymentStatus.ENCAISSEE.name else PaymentStatus.NON_PAYEE.name

            batch.set(
                oRef,
                mapOf(
                    "memberUids" to memberUids,
                    "orderNumber" to row.orderNumber.take(40),
                    "customerId" to customerId,
                    "customerName" to row.customerName.take(120),
                    "customerPhone" to row.phone.take(40),
                    "customerInstagram" to row.instagram.take(100),
                    "wilaya" to row.wilaya.take(80),
                    "address" to row.address.take(300),
                    "carrierId" to "",
                    "carrierName" to "",
                    "deliveryMode" to row.deliveryMode.name,
                    "trackingRef" to "",
                    "shippingFeeDa" to row.shippingFeeDa,
                    "itemsSubtotalDa" to itemsSub,
                    "discountDa" to 0.0,
                    "manualAdjustmentDa" to adjustment,
                    "manualAdjustmentReason" to if (row.hasTotalMismatch) "Écart conservé depuis import tableur" else "",
                    "totalPayableDa" to finalTotal,
                    "paidAmountDa" to paid,
                    "paymentStatus" to payStatus,
                    "status" to row.status.name,
                    "stockState" to StockState.NONE.name,
                    "itemCount" to row.quantity,
                    "itemsSummary" to "${row.quantity}x ${row.productName} (${row.size} ${row.color})".trim().take(400),
                    "notes" to "Import historique tableur",
                    "createdBy" to uid,
                    "updatedBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            batch.set(
                wsRef.collection("order_items").document(),
                mapOf(
                    "memberUids" to memberUids,
                    "orderId" to oRef.id,
                    "orderNumber" to row.orderNumber.take(40),
                    "productId" to "import",
                    "variantId" to "import",
                    "productName" to row.productName.take(150),
                    "variantSku" to "IMPORT",
                    "size" to row.size.take(50),
                    "color" to row.color.take(50),
                    "quantity" to row.quantity,
                    "catalogPriceDa" to row.unitPriceDa,
                    "appliedPriceDa" to row.unitPriceDa,
                    "purchaseCostSnapshotDa" to 0.0,
                    "lineDiscountDa" to 0.0,
                    "lineTotalDa" to itemsSub,
                    "notes" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            batch.set(
                wsRef.collection("order_status_history").document(),
                mapOf(
                    "memberUids" to memberUids,
                    "orderId" to oRef.id,
                    "orderNumber" to row.orderNumber.take(40),
                    "fromStatus" to "",
                    "toStatus" to row.status.name,
                    "changedByUid" to uid,
                    "changedByName" to actor,
                    "comment" to "Import historique tableur",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            imported++
        }
        if (imported > 0) batch.commit().await()
        Result.success(ImportReport(imported, skipped + rows.count { it.error != null }, notes))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "workspaces/$wsId/orders")
        Result.failure(e)
    }
}
