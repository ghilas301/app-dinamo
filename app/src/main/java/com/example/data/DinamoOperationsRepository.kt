package com.example.data

import android.content.Context
import com.example.R
import com.example.domain.*
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class DinamoOperationsRepository(
    val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("L'utilisateur doit être connecté avec Google.")

    private fun actorName(): String =
        auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: auth.currentUser?.email?.substringBefore("@")
            ?: "Associé"

    private fun <T> observeCollection(
        workspaceId: String,
        collectionName: String,
        userId: String,
        clazz: Class<T>,
    ): Flow<List<T>> = flow {
        require(workspaceId.isNotBlank() && userId.isNotBlank())
        val path = "workspaces/$workspaceId/$collectionName"
        emitAll(
            db.collection("workspaces").document(workspaceId)
                .collection(collectionName)
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snap -> snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsErr ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCustomers(wsId: String, uid: String) = observeCollection(wsId, "customers", uid, Customer::class.java)
    fun observeProducts(wsId: String, uid: String) = observeCollection(wsId, "products", uid, Product::class.java)
    fun observeVariants(wsId: String, uid: String) = observeCollection(wsId, "variants", uid, ProductVariant::class.java)
    fun observeOrders(wsId: String, uid: String) = observeCollection(wsId, "orders", uid, Order::class.java)
    fun observeOrderItems(wsId: String, uid: String) = observeCollection(wsId, "order_items", uid, OrderItem::class.java)
    fun observeOrderStatusHistory(wsId: String, uid: String) = observeCollection(wsId, "order_status_history", uid, OrderStatusHistory::class.java)
    fun observeCarriers(wsId: String, uid: String) = observeCollection(wsId, "carriers", uid, Carrier::class.java)
    fun observeCarrierRates(wsId: String, uid: String) = observeCollection(wsId, "carrier_rates", uid, CarrierRate::class.java)
    fun observeSuppliers(wsId: String, uid: String) = observeCollection(wsId, "suppliers", uid, Supplier::class.java)
    fun observePurchases(wsId: String, uid: String) = observeCollection(wsId, "purchases", uid, Purchase::class.java)
    fun observePurchaseItems(wsId: String, uid: String) = observeCollection(wsId, "purchase_items", uid, PurchaseItem::class.java)
    fun observeStockMovements(wsId: String, uid: String) = observeCollection(wsId, "stock_movements", uid, StockMovement::class.java)
    fun observeExpenses(wsId: String, uid: String) = observeCollection(wsId, "expenses", uid, Expense::class.java)
    fun observePartnerTransactions(wsId: String, uid: String) = observeCollection(wsId, "partner_transactions", uid, PartnerTransaction::class.java)
    fun observeProfitDistributions(wsId: String, uid: String) = observeCollection(wsId, "profit_distributions", uid, ProfitDistribution::class.java)
    fun observeAuditLogs(wsId: String, uid: String) = observeCollection(wsId, "audit_logs", uid, AuditLog::class.java)

    // --- Customers ---

    suspend fun saveCustomer(
        wsId: String,
        memberUids: List<String>,
        existingId: String?,
        name: String,
        phone: String,
        instagram: String,
        wilaya: String,
        addresses: List<String>,
        notes: String,
    ): Result<String> = try {
        val uid = requireUserId()
        val cleanName = name.trim().take(120)
        val cleanPhone = phone.trim().take(40)
        require(cleanName.isNotEmpty()) { "Le nom du client est obligatoire." }
        require(cleanPhone.isNotEmpty()) { "Le téléphone du client est obligatoire." }
        val normalized = normalizeAlgerianPhone(cleanPhone).ifBlank { cleanPhone }.take(30)
        val cleanAddresses = addresses.map { it.trim() }.filter { it.isNotEmpty() }.take(10)
        val col = db.collection("workspaces").document(wsId).collection("customers")

        if (existingId.isNullOrBlank()) {
            val docRef = col.document()
            val payload = mapOf(
                "memberUids" to memberUids,
                "name" to cleanName,
                "phone" to cleanPhone,
                "normalizedPhone" to normalized,
                "instagram" to instagram.trim().take(100),
                "wilaya" to wilaya.ifBlank { "16 - Alger" }.take(80),
                "addresses" to cleanAddresses,
                "notes" to notes.trim().take(1000),
                "createdBy" to uid,
                "updatedBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } else {
            val docRef = col.document(existingId)
            docRef.update(
                mapOf(
                    "name" to cleanName,
                    "phone" to cleanPhone,
                    "normalizedPhone" to normalized,
                    "instagram" to instagram.trim().take(100),
                    "wilaya" to wilaya.ifBlank { "16 - Alger" }.take(80),
                    "addresses" to cleanAddresses,
                    "notes" to notes.trim().take(1000),
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(existingId)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "workspaces/$wsId/customers")
        Result.failure(e)
    }

    suspend fun deleteCustomer(wsId: String, customer: Customer): Result<Unit> = try {
        val uid = requireUserId()
        require(customer.id.isNotBlank()) { "Identifiant client invalide." }
        val wsRef = db.collection("workspaces").document(wsId)
        val customerRef = wsRef.collection("customers").document(customer.id)
        val auditRef = wsRef.collection("audit_logs").document()
        val batch = db.batch()
        batch.delete(customerRef)
        batch.set(
            auditRef,
            mapOf(
                "memberUids" to customer.memberUids,
                "action" to "SUPPRESSION_CLIENT",
                "entityType" to "CUSTOMER",
                "entityId" to customer.id,
                "details" to "Fiche client supprimée. Les commandes historiques sont conservées.",
                "userId" to uid,
                "userName" to actorName(),
                "createdAt" to FieldValue.serverTimestamp(),
            )
        )
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "workspaces/$wsId/customers/${customer.id}")
        Result.failure(e)
    }

    // --- Products & Variants ---

    suspend fun saveProduct(
        wsId: String,
        memberUids: List<String>,
        existingId: String?,
        reference: String,
        name: String,
        type: String,
        description: String,
        compositionRule: String,
        active: Boolean,
        notes: String,
    ): Result<String> = try {
        val uid = requireUserId()
        val cleanRef = reference.trim().take(60)
        val cleanName = name.trim().take(150)
        require(cleanRef.isNotEmpty() && cleanName.isNotEmpty()) { "Référence et nom du produit requis." }
        val col = db.collection("workspaces").document(wsId).collection("products")
        if (existingId.isNullOrBlank()) {
            val docRef = col.document()
            docRef.set(
                mapOf(
                    "memberUids" to memberUids,
                    "reference" to cleanRef,
                    "name" to cleanName,
                    "type" to type.trim().take(80),
                    "description" to description.trim().take(1000),
                    "compositionRule" to compositionRule.trim().take(500),
                    "active" to active,
                    "notes" to notes.trim().take(1000),
                    "createdBy" to uid,
                    "updatedBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(docRef.id)
        } else {
            col.document(existingId).update(
                mapOf(
                    "reference" to cleanRef,
                    "name" to cleanName,
                    "type" to type.trim().take(80),
                    "description" to description.trim().take(1000),
                    "compositionRule" to compositionRule.trim().take(500),
                    "active" to active,
                    "notes" to notes.trim().take(1000),
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(existingId)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "workspaces/$wsId/products")
        Result.failure(e)
    }

    suspend fun saveVariant(
        wsId: String,
        memberUids: List<String>,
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
    ): Result<String> = try {
        val uid = requireUserId()
        require(sku.isNotBlank()) { "Référence SKU variante obligatoire." }
        require(salePriceDa >= 0 && purchasePriceDa >= 0 && lowStockThreshold >= 0)
        val wsRef = db.collection("workspaces").document(wsId)
        val col = wsRef.collection("variants")

        if (existingId.isNullOrBlank()) {
            val docRef = col.document()
            val batch = db.batch()
            batch.set(
                docRef,
                mapOf(
                    "memberUids" to memberUids,
                    "productId" to productId,
                    "productName" to productName.take(150),
                    "sku" to sku.trim().take(80),
                    "size" to size.trim().take(50),
                    "color" to color.trim().take(50),
                    "extraAttributes" to extraAttributes.trim().take(200),
                    "salePriceDa" to salePriceDa,
                    "purchasePriceDa" to purchasePriceDa,
                    "stock" to initialStock,
                    "reservedStock" to 0L,
                    "lowStockThreshold" to lowStockThreshold,
                    "active" to active,
                    "createdBy" to uid,
                    "updatedBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            if (initialStock != 0L) {
                val mvRef = wsRef.collection("stock_movements").document()
                batch.set(
                    mvRef,
                    mapOf(
                        "memberUids" to memberUids,
                        "variantId" to docRef.id,
                        "productId" to productId,
                        "variantLabel" to "$productName (${listOf(size, color).filter { it.isNotBlank() }.joinToString(" ").ifBlank { sku }})".take(150),
                        "quantityDelta" to initialStock,
                        "movementType" to MovementType.AJUSTEMENT_POSITIF.name,
                        "reason" to "Stock initial à la création de la variante",
                        "referenceType" to "AJUSTEMENT",
                        "referenceId" to docRef.id,
                        "referenceLabel" to sku.trim().take(100),
                        "userId" to uid,
                        "userName" to actorName(),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
            batch.commit().await()
            Result.success(docRef.id)
        } else {
            col.document(existingId).update(
                mapOf(
                    "productName" to productName.take(150),
                    "sku" to sku.trim().take(80),
                    "size" to size.trim().take(50),
                    "color" to color.trim().take(50),
                    "extraAttributes" to extraAttributes.trim().take(200),
                    "salePriceDa" to salePriceDa,
                    "purchasePriceDa" to purchasePriceDa,
                    "lowStockThreshold" to lowStockThreshold,
                    "active" to active,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(existingId)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "workspaces/$wsId/variants")
        Result.failure(e)
    }

    suspend fun adjustStockAtomic(
        wsId: String,
        memberUids: List<String>,
        variantId: String,
        delta: Long,
        reason: String,
        allowNegativeStock: Boolean,
    ): Result<Unit> = try {
        val uid = requireUserId()
        require(delta != 0L) { "La quantité d'ajustement ne peut pas être 0." }
        require(reason.isNotBlank()) { "Le motif d'ajustement est obligatoire." }
        val wsRef = db.collection("workspaces").document(wsId)
        val varRef = wsRef.collection("variants").document(variantId)
        val mvRef = wsRef.collection("stock_movements").document()

        db.runTransaction { tx ->
            val snap = tx.get(varRef)
            val currentStock = snap.getLong("stock") ?: 0L
            val newStock = currentStock + delta
            if (newStock < 0L && !allowNegativeStock) {
                throw IllegalStateException("Stock négatif interdit ($currentStock -> $newStock). Vérifiez vos paramètres.")
            }
            val pName = snap.getString("productName").orEmpty()
            val sku = snap.getString("sku").orEmpty()
            val size = snap.getString("size").orEmpty()
            val color = snap.getString("color").orEmpty()
            val label = "$pName (${listOf(size, color).filter { it.isNotBlank() }.joinToString(" ").ifBlank { sku }})".take(150)

            tx.update(
                varRef,
                mapOf(
                    "stock" to newStock,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            tx.set(
                mvRef,
                mapOf(
                    "memberUids" to memberUids,
                    "variantId" to variantId,
                    "productId" to snap.getString("productId").orEmpty(),
                    "variantLabel" to label,
                    "quantityDelta" to delta,
                    "movementType" to if (delta > 0) MovementType.AJUSTEMENT_POSITIF.name else MovementType.AJUSTEMENT_NEGATIF.name,
                    "reason" to reason.trim().take(300),
                    "referenceType" to "AJUSTEMENT",
                    "referenceId" to variantId,
                    "referenceLabel" to sku.take(100),
                    "userId" to uid,
                    "userName" to actorName(),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
        }.await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "workspaces/$wsId/variants/$variantId")
        Result.failure(e)
    }

    // --- Orders (Atomic Creation + Stock State Transition) ---

    suspend fun createOrderAtomic(
        wsId: String,
        memberUids: List<String>,
        settings: BusinessSettings,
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
        forcedOrderNumber: String? = null,
    ): Result<String> = try {
        val uid = requireUserId()
        val actor = actorName()
        require(customerName.isNotBlank() && customerPhone.isNotBlank()) { "Nom et téléphone client obligatoires." }
        require(lines.isNotEmpty()) { "Une commande doit contenir au moins un article." }
        if (manualAdjustmentDa != 0.0) {
            require(manualAdjustmentReason.isNotBlank()) { "Un motif est obligatoire pour un ajustement manuel." }
        }

        val totals = BusinessCalculator.calculateOrderTotals(lines, discountDa, shippingFeeDa, manualAdjustmentDa)
        val wsRef = db.collection("workspaces").document(wsId)
        val settingsRef = wsRef.collection("settings").document(settings.id.ifBlank { "config" })
        val orderRef = wsRef.collection("orders").document()
        val finalCustomerId: String
        val customerRef = if (customerId.isNullOrBlank()) {
            wsRef.collection("customers").document().also { finalCustomerId = it.id }
        } else {
            wsRef.collection("customers").document(customerId).also { finalCustomerId = customerId }
        }

        db.runTransaction { tx ->
            // 1. All reads FIRST
            val settingsSnap = tx.get(settingsRef)
            val seq = settingsSnap.getLong("nextOrderSeq") ?: settings.nextOrderSeq
            val orderNumber = forcedOrderNumber?.takeIf { it.isNotBlank() }
                ?: "CMD-${seq.toString().padStart(4, '0')}"

            val variantSnaps = lines.map { it.variantId }.distinct().associateWith { vId ->
                tx.get(wsRef.collection("variants").document(vId))
            }

            // 2. Plan stock impacts per variant
            val stockPlan = BusinessCalculator.planStockTransition(
                currentState = StockState.NONE,
                targetStatus = initialStatus,
                quantity = 1L,
                settings = settings
            )

            // Aggregate deltas per variant
            val variantDeltas = mutableMapOf<String, Pair<Long, Long>>() // stockDelta, reservedDelta
            if (stockPlan.movementType != null) {
                for (line in lines) {
                    val linePlan = BusinessCalculator.planStockTransition(
                        currentState = StockState.NONE,
                        targetStatus = initialStatus,
                        quantity = line.quantity,
                        settings = settings
                    )
                    val prev = variantDeltas[line.variantId] ?: (0L to 0L)
                    variantDeltas[line.variantId] = (prev.first + linePlan.stockDelta) to (prev.second + linePlan.reservedDelta)
                }
            }

            // Validate stock availability before any write
            for ((vId, deltas) in variantDeltas) {
                val snap = variantSnaps[vId] ?: continue
                val curStock = snap.getLong("stock") ?: 0L
                val curRes = snap.getLong("reservedStock") ?: 0L
                val newStock = curStock + deltas.first
                val newRes = (curRes + deltas.second).coerceAtLeast(0L)
                if ((newStock < 0L || (newStock - newRes) < 0L) && !settings.allowNegativeStock) {
                    val sku = snap.getString("sku") ?: vId
                    throw IllegalStateException("Stock insuffisant pour la variante $sku (disponible: ${curStock - curRes}).")
                }
            }

            // 3. Writes
            if (customerId.isNullOrBlank()) {
                val normalized = normalizeAlgerianPhone(customerPhone).ifBlank { customerPhone }.take(30)
                tx.set(
                    customerRef,
                    mapOf(
                        "memberUids" to memberUids,
                        "name" to customerName.trim().take(120),
                        "phone" to customerPhone.trim().take(40),
                        "normalizedPhone" to normalized,
                        "instagram" to customerInstagram.trim().take(100),
                        "wilaya" to wilaya.take(80),
                        "addresses" to listOf(address.trim()).filter { it.isNotEmpty() },
                        "notes" to "",
                        "createdBy" to uid,
                        "updatedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            val summaryText = lines.joinToString(", ") {
                val attr = listOf(it.size, it.color).filter { s -> s.isNotBlank() }.joinToString("/")
                if (attr.isNotBlank()) "${it.quantity}x ${it.productName} ($attr)" else "${it.quantity}x ${it.productName}"
            }.take(400)

            val paidAmount = if (initialStatus == OrderStatus.LIVREE && settings.deliveredCountsAsPaid) totals.totalPayableDa else 0.0
            val paymentStatus = if (paidAmount >= totals.totalPayableDa && totals.totalPayableDa > 0) PaymentStatus.ENCAISSEE.name else PaymentStatus.NON_PAYEE.name

            tx.set(
                orderRef,
                mapOf(
                    "memberUids" to memberUids,
                    "orderNumber" to orderNumber,
                    "customerId" to finalCustomerId,
                    "customerName" to customerName.trim().take(120),
                    "customerPhone" to customerPhone.trim().take(40),
                    "customerInstagram" to customerInstagram.trim().take(100),
                    "wilaya" to wilaya.take(80),
                    "address" to address.trim().take(300),
                    "carrierId" to carrierId,
                    "carrierName" to carrierName.take(100),
                    "deliveryMode" to deliveryMode.name,
                    "trackingRef" to trackingRef.trim().take(100),
                    "shippingFeeDa" to totals.shippingFeeDa,
                    "itemsSubtotalDa" to totals.itemsSubtotalDa,
                    "discountDa" to totals.discountDa,
                    "manualAdjustmentDa" to totals.manualAdjustmentDa,
                    "manualAdjustmentReason" to manualAdjustmentReason.trim().take(300),
                    "totalPayableDa" to totals.totalPayableDa,
                    "paidAmountDa" to paidAmount,
                    "paymentStatus" to paymentStatus,
                    "status" to initialStatus.name,
                    "stockState" to stockPlan.newStockState.name,
                    "itemCount" to lines.sumOf { it.quantity },
                    "itemsSummary" to summaryText,
                    "notes" to notes.trim().take(1000),
                    "createdBy" to uid,
                    "updatedBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            for (line in lines) {
                val itemRef = wsRef.collection("order_items").document()
                tx.set(
                    itemRef,
                    mapOf(
                        "memberUids" to memberUids,
                        "orderId" to orderRef.id,
                        "orderNumber" to orderNumber,
                        "productId" to line.productId,
                        "variantId" to line.variantId,
                        "productName" to line.productName.take(150),
                        "variantSku" to line.variantSku.take(80),
                        "size" to line.size.take(50),
                        "color" to line.color.take(50),
                        "quantity" to line.quantity,
                        "catalogPriceDa" to line.catalogPriceDa,
                        "appliedPriceDa" to line.appliedPriceDa,
                        "purchaseCostSnapshotDa" to line.purchaseCostSnapshotDa,
                        "lineDiscountDa" to line.lineDiscountDa,
                        "lineTotalDa" to line.lineTotalDa,
                        "notes" to line.notes.trim().take(500),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )

                if (stockPlan.movementType != null) {
                    val linePlan = BusinessCalculator.planStockTransition(
                        currentState = StockState.NONE,
                        targetStatus = initialStatus,
                        quantity = line.quantity,
                        settings = settings
                    )
                    val mvDelta = if (linePlan.stockDelta != 0L) linePlan.stockDelta else -linePlan.reservedDelta
                    val mvRef = wsRef.collection("stock_movements").document()
                    tx.set(
                        mvRef,
                        mapOf(
                            "memberUids" to memberUids,
                            "variantId" to line.variantId,
                            "productId" to line.productId,
                            "variantLabel" to "${line.productName} (${line.variantSku})".take(150),
                            "quantityDelta" to mvDelta,
                            "movementType" to linePlan.movementType!!.name,
                            "reason" to "${linePlan.reason} — $orderNumber".take(300),
                            "referenceType" to "COMMANDE",
                            "referenceId" to orderRef.id,
                            "referenceLabel" to orderNumber,
                            "userId" to uid,
                            "userName" to actor,
                            "createdAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }

            for ((vId, deltas) in variantDeltas) {
                val snap = variantSnaps[vId] ?: continue
                val curStock = snap.getLong("stock") ?: 0L
                val curRes = snap.getLong("reservedStock") ?: 0L
                tx.update(
                    snap.reference,
                    mapOf(
                        "stock" to (curStock + deltas.first),
                        "reservedStock" to (curRes + deltas.second).coerceAtLeast(0L),
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            tx.set(
                wsRef.collection("order_status_history").document(),
                mapOf(
                    "memberUids" to memberUids,
                    "orderId" to orderRef.id,
                    "orderNumber" to orderNumber,
                    "fromStatus" to "",
                    "toStatus" to initialStatus.name,
                    "changedByUid" to uid,
                    "changedByName" to actor,
                    "comment" to "Création de la commande",
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )

            tx.update(
                settingsRef,
                mapOf(
                    "nextOrderSeq" to (seq + 1L),
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            tx.set(
                wsRef.collection("audit_logs").document(),
                mapOf(
                    "memberUids" to memberUids,
                    "action" to "CREATION_COMMANDE",
                    "entityType" to "ORDER",
                    "entityId" to orderRef.id,
                    "details" to "Commande $orderNumber (${formatDa(totals.totalPayableDa)})",
                    "userId" to uid,
                    "userName" to actor,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
            orderNumber
        }.await()

        Result.success(orderRef.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "workspaces/$wsId/orders")
        Result.failure(e)
    }

    suspend fun updateOrderStatusAtomic(
        wsId: String,
        memberUids: List<String>,
        order: Order,
        orderItems: List<OrderItem>,
        targetStatus: OrderStatus,
        comment: String,
        settings: BusinessSettings,
    ): Result<Unit> = try {
        val uid = requireUserId()
        val actor = actorName()
        val wsRef = db.collection("workspaces").document(wsId)
        val orderRef = wsRef.collection("orders").document(order.id)

        db.runTransaction { tx ->
            val orderSnap = tx.get(orderRef)
            val curStatus = OrderStatus.fromRaw(orderSnap.getString("status"))
            val curStockState = StockState.fromRaw(orderSnap.getString("stockState"))
            val totalPayable = orderSnap.getDouble("totalPayableDa") ?: order.totalPayableDa
            val currentPaid = orderSnap.getDouble("paidAmountDa") ?: order.paidAmountDa

            val variantSnaps = orderItems.map { it.variantId }.distinct().associateWith { vId ->
                tx.get(wsRef.collection("variants").document(vId))
            }

            val samplePlan = BusinessCalculator.planStockTransition(curStockState, targetStatus, 1L, settings)
            val variantDeltas = mutableMapOf<String, Pair<Long, Long>>()
            for (item in orderItems) {
                val p = BusinessCalculator.planStockTransition(curStockState, targetStatus, item.quantity, settings)
                val prev = variantDeltas[item.variantId] ?: (0L to 0L)
                variantDeltas[item.variantId] = (prev.first + p.stockDelta) to (prev.second + p.reservedDelta)
            }

            for ((vId, deltas) in variantDeltas) {
                if (deltas.first == 0L && deltas.second == 0L) continue
                val snap = variantSnaps[vId] ?: continue
                val s = snap.getLong("stock") ?: 0L
                val r = snap.getLong("reservedStock") ?: 0L
                val newS = s + deltas.first
                val newR = (r + deltas.second).coerceAtLeast(0L)
                if ((newS < 0L || (newS - newR) < 0L) && !settings.allowNegativeStock && deltas.first < 0L) {
                    val sku = snap.getString("sku") ?: vId
                    throw IllegalStateException("Stock insuffisant pour $sku.")
                }
            }

            val newPaid = if (targetStatus == OrderStatus.LIVREE && settings.deliveredCountsAsPaid) {
                maxOf(currentPaid, totalPayable)
            } else {
                currentPaid
            }
            val newPayStatus = when {
                newPaid >= totalPayable && totalPayable > 0 -> PaymentStatus.ENCAISSEE.name
                newPaid > 0 -> PaymentStatus.PARTIELLE.name
                else -> PaymentStatus.NON_PAYEE.name
            }

            tx.update(
                orderRef,
                mapOf(
                    "status" to targetStatus.name,
                    "stockState" to samplePlan.newStockState.name,
                    "paidAmountDa" to newPaid,
                    "paymentStatus" to newPayStatus,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            for ((vId, deltas) in variantDeltas) {
                if (deltas.first == 0L && deltas.second == 0L) continue
                val snap = variantSnaps[vId] ?: continue
                val s = snap.getLong("stock") ?: 0L
                val r = snap.getLong("reservedStock") ?: 0L
                tx.update(
                    snap.reference,
                    mapOf(
                        "stock" to (s + deltas.first),
                        "reservedStock" to (r + deltas.second).coerceAtLeast(0L),
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }

            if (samplePlan.movementType != null) {
                for (item in orderItems) {
                    val p = BusinessCalculator.planStockTransition(curStockState, targetStatus, item.quantity, settings)
                    if (p.movementType != null) {
                        val mvDelta = if (p.stockDelta != 0L) p.stockDelta else -p.reservedDelta
                        tx.set(
                            wsRef.collection("stock_movements").document(),
                            mapOf(
                                "memberUids" to memberUids,
                                "variantId" to item.variantId,
                                "productId" to item.productId,
                                "variantLabel" to "${item.productName} (${item.variantSku})".take(150),
                                "quantityDelta" to mvDelta,
                                "movementType" to p.movementType.name,
                                "reason" to "${p.reason} — ${order.orderNumber}".take(300),
                                "referenceType" to "COMMANDE",
                                "referenceId" to order.id,
                                "referenceLabel" to order.orderNumber,
                                "userId" to uid,
                                "userName" to actor,
                                "createdAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    }
                }
            }

            tx.set(
                wsRef.collection("order_status_history").document(),
                mapOf(
                    "memberUids" to memberUids,
                    "orderId" to order.id,
                    "orderNumber" to order.orderNumber,
                    "fromStatus" to curStatus.name,
                    "toStatus" to targetStatus.name,
                    "changedByUid" to uid,
                    "changedByName" to actor,
                    "comment" to comment.trim().take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )

            tx.set(
                wsRef.collection("audit_logs").document(),
                mapOf(
                    "memberUids" to memberUids,
                    "action" to "STATUT_COMMANDE",
                    "entityType" to "ORDER",
                    "entityId" to order.id,
                    "details" to "${order.orderNumber}: ${curStatus.label} -> ${targetStatus.label}",
                    "userId" to uid,
                    "userName" to actor,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
        }.await()

        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "workspaces/$wsId/orders/${order.id}")
        Result.failure(e)
    }

    suspend fun deleteOrderAtomic(
        wsId: String,
        memberUids: List<String>,
        order: Order,
        orderItems: List<OrderItem>,
        orderHistory: List<OrderStatusHistory>,
    ): Result<Unit> = try {
        val uid = requireUserId()
        require(order.id.isNotBlank()) { "Identifiant commande invalide." }
        val wsRef = db.collection("workspaces").document(wsId)
        val orderRef = wsRef.collection("orders").document(order.id)
        val auditRef = wsRef.collection("audit_logs").document()
        val actor = actorName()

        db.runTransaction { tx ->
            val currentOrder = tx.get(orderRef)
            check(currentOrder.exists()) { "Cette commande n'existe plus." }
            val stockState = currentOrder.getString("stockState")
            check(stockState == StockState.NONE.name || stockState == StockState.RELEASED.name) {
                "Cette commande a encore du stock réservé ou déduit. Passez-la d'abord au statut Annulée ou Retour, puis réessayez."
            }
            val latestUpdatedAt = currentOrder.getTimestamp("updatedAt")
            if (order.updatedAt != null && latestUpdatedAt != order.updatedAt) {
                throw IllegalStateException("La commande vient d'être modifiée. Rouvrez-la puis réessayez.")
            }

            tx.delete(orderRef)
            orderItems.filter { it.orderId == order.id && it.id.isNotBlank() }.forEach { item ->
                tx.delete(wsRef.collection("order_items").document(item.id))
            }
            orderHistory.filter { it.orderId == order.id && it.id.isNotBlank() }.forEach { history ->
                tx.delete(wsRef.collection("order_status_history").document(history.id))
            }
            tx.set(
                auditRef,
                mapOf(
                    "memberUids" to memberUids,
                    "action" to "SUPPRESSION_COMMANDE",
                    "entityType" to "ORDER",
                    "entityId" to order.id,
                    "details" to "Commande ${order.orderNumber} supprimée avec ses articles et son historique. Les mouvements de stock sont conservés.",
                    "userId" to uid,
                    "userName" to actor,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            )
        }.await()

        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "workspaces/$wsId/orders/${order.id}")
        Result.failure(e)
    }

    suspend fun updateOrderDetails(        wsId: String,
        orderId: String,
        carrierId: String,
        carrierName: String,
        deliveryMode: DeliveryMode,
        trackingRef: String,
        shippingFeeDa: Double,
        discountDa: Double,
        manualAdjustmentDa: Double,
        manualAdjustmentReason: String,
        itemsSubtotalDa: Double,
        paidAmountDa: Double,
        notes: String,
    ): Result<Unit> = try {
        val uid = requireUserId()
        if (manualAdjustmentDa != 0.0) {
            require(manualAdjustmentReason.isNotBlank()) { "Un motif est requis pour un ajustement manuel." }
        }
        val totalPayable = (itemsSubtotalDa - discountDa + shippingFeeDa + manualAdjustmentDa).coerceAtLeast(0.0)
        val payStatus = when {
            paidAmountDa >= totalPayable && totalPayable > 0 -> PaymentStatus.ENCAISSEE.name
            paidAmountDa > 0 -> PaymentStatus.PARTIELLE.name
            else -> PaymentStatus.NON_PAYEE.name
        }
        db.collection("workspaces").document(wsId).collection("orders").document(orderId).update(
            mapOf(
                "carrierId" to carrierId,
                "carrierName" to carrierName.take(100),
                "deliveryMode" to deliveryMode.name,
                "trackingRef" to trackingRef.trim().take(100),
                "shippingFeeDa" to shippingFeeDa.coerceAtLeast(0.0),
                "discountDa" to discountDa.coerceAtLeast(0.0),
                "manualAdjustmentDa" to manualAdjustmentDa,
                "manualAdjustmentReason" to manualAdjustmentReason.trim().take(300),
                "totalPayableDa" to totalPayable,
                "paidAmountDa" to paidAmountDa.coerceAtLeast(0.0),
                "paymentStatus" to payStatus,
                "notes" to notes.trim().take(1000),
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "workspaces/$wsId/orders/$orderId")
        Result.failure(e)
    }

    // --- Carriers & Rates ---

    suspend fun saveCarrier(
        wsId: String,
        memberUids: List<String>,
        existingId: String?,
        name: String,
        phone: String,
        contactInfo: String,
        notes: String,
        active: Boolean,
    ): Result<String> = try {
        val uid = requireUserId()
        require(name.isNotBlank()) { "Nom du transporteur requis." }
        val col = db.collection("workspaces").document(wsId).collection("carriers")
        if (existingId.isNullOrBlank()) {
            val ref = col.document()
            ref.set(
                mapOf(
                    "memberUids" to memberUids,
                    "name" to name.trim().take(120),
                    "phone" to phone.trim().take(40),
                    "contactInfo" to contactInfo.trim().take(200),
                    "notes" to notes.trim().take(1000),
                    "active" to active,
                    "createdBy" to uid,
                    "updatedBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(ref.id)
        } else {
            col.document(existingId).update(
                mapOf(
                    "name" to name.trim().take(120),
                    "phone" to phone.trim().take(40),
                    "contactInfo" to contactInfo.trim().take(200),
                    "notes" to notes.trim().take(1000),
                    "active" to active,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(existingId)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "workspaces/$wsId/carriers")
        Result.failure(e)
    }

    suspend fun saveCarrierRate(
        wsId: String,
        memberUids: List<String>,
        existingId: String?,
        carrierId: String,
        wilaya: String,
        deliveryMode: DeliveryMode,
        feeDa: Double,
    ): Result<Unit> = try {
        val uid = requireUserId()
        require(feeDa >= 0) { "Tarif invalide." }
        val col = db.collection("workspaces").document(wsId).collection("carrier_rates")
        if (existingId.isNullOrBlank()) {
            col.document().set(
                mapOf(
                    "memberUids" to memberUids,
                    "carrierId" to carrierId,
                    "wilaya" to wilaya.take(80),
                    "deliveryMode" to deliveryMode.name,
                    "feeDa" to feeDa,
                    "effectiveDate" to todayIsoDate(),
                    "createdBy" to uid,
                    "updatedBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } else {
            col.document(existingId).update(
                mapOf(
                    "feeDa" to feeDa,
                    "effectiveDate" to todayIsoDate(),
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "workspaces/$wsId/carrier_rates")
        Result.failure(e)
    }

    suspend fun deleteCarrierRate(wsId: String, rateId: String): Result<Unit> = try {
        requireUserId()
        db.collection("workspaces").document(wsId).collection("carrier_rates").document(rateId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "workspaces/$wsId/carrier_rates/$rateId")
        Result.failure(e)
    }

    // --- Suppliers & Purchases ---

    suspend fun saveSupplier(
        wsId: String,
        memberUids: List<String>,
        existingId: String?,
        name: String,
        phone: String,
        contactInfo: String,
        address: String,
        notes: String,
        active: Boolean,
    ): Result<String> = try {
        val uid = requireUserId()
        require(name.isNotBlank()) { "Nom du fournisseur requis." }
        val col = db.collection("workspaces").document(wsId).collection("suppliers")
        if (existingId.isNullOrBlank()) {
            val ref = col.document()
            ref.set(
                mapOf(
                    "memberUids" to memberUids,
                    "name" to name.trim().take(120),
                    "phone" to phone.trim().take(40),
                    "contactInfo" to contactInfo.trim().take(200),
                    "address" to address.trim().take(300),
                    "notes" to notes.trim().take(1000),
                    "active" to active,
                    "createdBy" to uid,
                    "updatedBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(ref.id)
        } else {
            col.document(existingId).update(
                mapOf(
                    "name" to name.trim().take(120),
                    "phone" to phone.trim().take(40),
                    "contactInfo" to contactInfo.trim().take(200),
                    "address" to address.trim().take(300),
                    "notes" to notes.trim().take(1000),
                    "active" to active,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(existingId)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "workspaces/$wsId/suppliers")
        Result.failure(e)
    }

    suspend fun createPurchaseAtomic(
        wsId: String,
        memberUids: List<String>,
        supplier: Supplier,
        purchaseDate: String,
        extraFeesDa: Double,
        paidAmountDa: Double,
        validateAndEnterStock: Boolean,
        referenceDoc: String,
        notes: String,
        lines: List<Triple<ProductVariant, Long, Double>>, // variant, qty, unitCostDa
    ): Result<String> = try {
        val uid = requireUserId()
        val actor = actorName()
        require(lines.isNotEmpty()) { "Ajoutez au moins une variante à l'achat." }
        val itemsTotal = lines.sumOf { (_, qty, cost) -> qty * cost }
        val totalCost = itemsTotal + extraFeesDa.coerceAtLeast(0.0)
        val paid = paidAmountDa.coerceIn(0.0, totalCost)
        val remaining = (totalCost - paid).coerceAtLeast(0.0)

        val wsRef = db.collection("workspaces").document(wsId)
        val purchaseRef = wsRef.collection("purchases").document()

        db.runTransaction { tx ->
            val variantSnaps = if (validateAndEnterStock) {
                lines.map { it.first.id }.distinct().associateWith { vId ->
                    tx.get(wsRef.collection("variants").document(vId))
                }
            } else emptyMap()

            tx.set(
                purchaseRef,
                mapOf(
                    "memberUids" to memberUids,
                    "supplierId" to supplier.id,
                    "supplierName" to supplier.name.take(120),
                    "purchaseDate" to purchaseDate.ifBlank { todayIsoDate() },
                    "itemsTotalDa" to itemsTotal,
                    "extraFeesDa" to extraFeesDa.coerceAtLeast(0.0),
                    "totalCostDa" to totalCost,
                    "paidAmountDa" to paid,
                    "remainingDueDa" to remaining,
                    "validated" to validateAndEnterStock,
                    "stockEntered" to validateAndEnterStock,
                    "referenceDoc" to referenceDoc.trim().take(120),
                    "notes" to notes.trim().take(1000),
                    "createdBy" to uid,
                    "updatedBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            for ((variant, qty, unitCost) in lines) {
                tx.set(
                    wsRef.collection("purchase_items").document(),
                    mapOf(
                        "memberUids" to memberUids,
                        "purchaseId" to purchaseRef.id,
                        "productId" to variant.productId,
                        "variantId" to variant.id,
                        "productName" to variant.productName.take(150),
                        "variantLabel" to variant.displayLabel.take(150),
                        "quantity" to qty,
                        "unitCostDa" to unitCost,
                        "lineTotalDa" to (qty * unitCost),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )

                if (validateAndEnterStock) {
                    val snap = variantSnaps[variant.id]
                    if (snap != null && snap.exists()) {
                        val curStock = snap.getLong("stock") ?: 0L
                        tx.update(
                            snap.reference,
                            mapOf(
                                "stock" to (curStock + qty),
                                "purchasePriceDa" to unitCost,
                                "updatedBy" to uid,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    }
                    tx.set(
                        wsRef.collection("stock_movements").document(),
                        mapOf(
                            "memberUids" to memberUids,
                            "variantId" to variant.id,
                            "productId" to variant.productId,
                            "variantLabel" to "${variant.productName} (${variant.displayLabel})".take(150),
                            "quantityDelta" to qty,
                            "movementType" to MovementType.ENTREE_ACHAT.name,
                            "reason" to "Entrée achat fournisseur ${supplier.name}".take(300),
                            "referenceType" to "ACHAT",
                            "referenceId" to purchaseRef.id,
                            "referenceLabel" to referenceDoc.ifBlank { supplier.name }.take(100),
                            "userId" to uid,
                            "userName" to actor,
                            "createdAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
            }
        }.await()
        Result.success(purchaseRef.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "workspaces/$wsId/purchases")
        Result.failure(e)
    }

    suspend fun validatePurchaseAndEnterStockAtomic(
        wsId: String,
        memberUids: List<String>,
        purchase: Purchase,
        items: List<PurchaseItem>,
    ): Result<Unit> = try {
        val uid = requireUserId()
        val actor = actorName()
        val wsRef = db.collection("workspaces").document(wsId)
        val purchaseRef = wsRef.collection("purchases").document(purchase.id)

        db.runTransaction { tx ->
            val pSnap = tx.get(purchaseRef)
            if (pSnap.getBoolean("stockEntered") == true) {
                throw IllegalStateException("Les entrées de stock pour cet achat ont déjà été générées.")
            }
            val variantSnaps = items.map { it.variantId }.distinct().associateWith { vId ->
                tx.get(wsRef.collection("variants").document(vId))
            }

            tx.update(
                purchaseRef,
                mapOf(
                    "validated" to true,
                    "stockEntered" to true,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )

            for (item in items) {
                val snap = variantSnaps[item.variantId]
                if (snap != null && snap.exists()) {
                    val curStock = snap.getLong("stock") ?: 0L
                    tx.update(
                        snap.reference,
                        mapOf(
                            "stock" to (curStock + item.quantity),
                            "purchasePriceDa" to item.unitCostDa,
                            "updatedBy" to uid,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                tx.set(
                    wsRef.collection("stock_movements").document(),
                    mapOf(
                        "memberUids" to memberUids,
                        "variantId" to item.variantId,
                        "productId" to item.productId,
                        "variantLabel" to "${item.productName} (${item.variantLabel})".take(150),
                        "quantityDelta" to item.quantity,
                        "movementType" to MovementType.ENTREE_ACHAT.name,
                        "reason" to "Validation achat ${purchase.supplierName}".take(300),
                        "referenceType" to "ACHAT",
                        "referenceId" to purchase.id,
                        "referenceLabel" to purchase.referenceDoc.ifBlank { purchase.supplierName }.take(100),
                        "userId" to uid,
                        "userName" to actor,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                )
            }
        }.await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "workspaces/$wsId/purchases/${purchase.id}")
        Result.failure(e)
    }

    suspend fun updatePurchasePayment(
        wsId: String,
        purchase: Purchase,
        newPaidAmountDa: Double,
    ): Result<Unit> = try {
        val uid = requireUserId()
        val paid = newPaidAmountDa.coerceIn(0.0, purchase.totalCostDa)
        val remaining = (purchase.totalCostDa - paid).coerceAtLeast(0.0)
        db.collection("workspaces").document(wsId).collection("purchases").document(purchase.id)
            .update(
                mapOf(
                    "paidAmountDa" to paid,
                    "remainingDueDa" to remaining,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "workspaces/$wsId/purchases/${purchase.id}")
        Result.failure(e)
    }

    // --- Expenses, Partner Accounts, Profit Distributions ---

    suspend fun addExpense(
        wsId: String,
        memberUids: List<String>,
        category: String,
        amountDa: Double,
        expenseDate: String,
        description: String,
        reference: String,
        receiptRef: String,
    ): Result<Unit> = try {
        val uid = requireUserId()
        require(amountDa > 0.0) { "Le montant doit être supérieur à 0 DA." }
        require(description.isNotBlank()) { "Description obligatoire." }
        db.collection("workspaces").document(wsId).collection("expenses").document().set(
            mapOf(
                "memberUids" to memberUids,
                "category" to category.ifBlank { "Autres frais" }.take(80),
                "amountDa" to amountDa,
                "expenseDate" to expenseDate.ifBlank { todayIsoDate() },
                "description" to description.trim().take(400),
                "reference" to reference.trim().take(120),
                "receiptRef" to receiptRef.trim().take(200),
                "userId" to uid,
                "userName" to actorName(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "workspaces/$wsId/expenses")
        Result.failure(e)
    }

    suspend fun deleteExpense(wsId: String, expenseId: String): Result<Unit> = try {
        requireUserId()
        db.collection("workspaces").document(wsId).collection("expenses").document(expenseId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "workspaces/$wsId/expenses/$expenseId")
        Result.failure(e)
    }

    suspend fun addPartnerTransaction(
        wsId: String,
        memberUids: List<String>,
        partnerKey: String,
        partnerName: String,
        txType: PartnerTxType,
        amountDa: Double,
        txDate: String,
        reason: String,
        receiptRef: String,
    ): Result<Unit> = try {
        val uid = requireUserId()
        require(partnerKey in listOf("A", "B"))
        require(amountDa > 0.0) { "Montant > 0 DA requis." }
        require(reason.isNotBlank()) { "Motif obligatoire." }
        db.collection("workspaces").document(wsId).collection("partner_transactions").document().set(
            mapOf(
                "memberUids" to memberUids,
                "partnerKey" to partnerKey,
                "partnerName" to partnerName.take(120),
                "txType" to txType.name,
                "amountDa" to amountDa,
                "txDate" to txDate.ifBlank { todayIsoDate() },
                "reason" to reason.trim().take(400),
                "receiptRef" to receiptRef.trim().take(200),
                "recordedByUid" to uid,
                "recordedByName" to actorName(),
                "createdAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "workspaces/$wsId/partner_transactions")
        Result.failure(e)
    }

    suspend fun addProfitDistribution(
        wsId: String,
        memberUids: List<String>,
        partnerKey: String,
        partnerName: String,
        amountDa: Double,
        distDate: String,
        periodLabel: String,
        notes: String,
    ): Result<Unit> = try {
        val uid = requireUserId()
        require(partnerKey in listOf("A", "B"))
        require(amountDa > 0.0) { "Montant > 0 DA requis." }
        db.collection("workspaces").document(wsId).collection("profit_distributions").document().set(
            mapOf(
                "memberUids" to memberUids,
                "partnerKey" to partnerKey,
                "partnerName" to partnerName.take(120),
                "amountDa" to amountDa,
                "distDate" to distDate.ifBlank { todayIsoDate() },
                "periodLabel" to periodLabel.ifBlank { "Distribution" }.take(100),
                "notes" to notes.trim().take(500),
                "recordedByUid" to uid,
                "recordedByName" to actorName(),
                "createdAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "workspaces/$wsId/profit_distributions")
        Result.failure(e)
    }
}
