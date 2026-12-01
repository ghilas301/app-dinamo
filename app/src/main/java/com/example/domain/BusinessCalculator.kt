package com.example.domain

import java.util.Calendar
import java.util.Date

data class OrderLineDraft(
    val productId: String,
    val variantId: String,
    val productName: String,
    val variantSku: String,
    val size: String,
    val color: String,
    val quantity: Long,
    val catalogPriceDa: Double,
    val appliedPriceDa: Double,
    val purchaseCostSnapshotDa: Double,
    val lineDiscountDa: Double = 0.0,
    val notes: String = "",
) {
    val lineTotalDa: Double
        get() = BusinessCalculator.calculateLineTotal(appliedPriceDa, quantity, lineDiscountDa)
}

data class OrderTotals(
    val itemsSubtotalDa: Double,
    val discountDa: Double,
    val shippingFeeDa: Double,
    val manualAdjustmentDa: Double,
    val totalPayableDa: Double,
)

data class StockTransitionPlan(
    val stockDelta: Long,
    val reservedDelta: Long,
    val newStockState: StockState,
    val movementType: MovementType?,
    val reason: String,
)

data class PartnerAccountSummary(
    val partnerKey: String,
    val partnerName: String,
    val advancesDa: Double,
    val personalExpensesDa: Double,
    val reimbursementsDa: Double,
    val withdrawalsDa: Double,
    val accountBalanceDa: Double, // Positive = entreprise doit à l'associé
    val profitShare50Da: Double,
    val profitDistributedDa: Double,
    val profitRemainingToDistributeDa: Double,
)

data class FinancialSummary(
    val totalOrdersCount: Int,
    val activeOrdersCount: Int,
    val deliveredOrdersCount: Int,
    val cancelledOrReturnCount: Int,
    val orderedRevenueDa: Double,
    val deliveredSalesDa: Double,
    val collectedRevenueDa: Double,
    val shippingFeesActiveDa: Double,
    val shippingFeesDeliveredDa: Double,
    val returnShippingLossDa: Double,
    val cogsDeliveredDa: Double,
    val expensesTotalDa: Double,
    val expensesByCategory: Map<String, Double>,
    val purchasesTotalDa: Double,
    val purchasesPaidDa: Double,
    val purchasesRemainingDueDa: Double,
    val estimatedProfitDa: Double,
    val distributableProfitDa: Double,
    val partnerA: PartnerAccountSummary,
    val partnerB: PartnerAccountSummary,
)

enum class ReportPeriod(val label: String) {
    TODAY("Aujourd'hui"),
    THIS_WEEK("Cette semaine"),
    THIS_MONTH("Ce mois"),
    ALL("Tout"),
    CUSTOM("Personnalisée");
}

object BusinessCalculator {

    fun calculateLineTotal(
        appliedPriceDa: Double,
        quantity: Long,
        lineDiscountDa: Double = 0.0,
    ): Double {
        val raw = (appliedPriceDa * quantity.coerceAtLeast(0L)) - lineDiscountDa.coerceAtLeast(0.0)
        return raw.coerceAtLeast(0.0)
    }

    fun calculateOrderTotals(
        lines: List<OrderLineDraft>,
        globalDiscountDa: Double,
        shippingFeeDa: Double,
        manualAdjustmentDa: Double = 0.0,
    ): OrderTotals {
        val subtotal = lines.sumOf { it.lineTotalDa }
        val discount = globalDiscountDa.coerceAtLeast(0.0)
        val shipping = shippingFeeDa.coerceAtLeast(0.0)
        val total = (subtotal - discount + shipping + manualAdjustmentDa).coerceAtLeast(0.0)
        return OrderTotals(
            itemsSubtotalDa = subtotal,
            discountDa = discount,
            shippingFeeDa = shipping,
            manualAdjustmentDa = manualAdjustmentDa,
            totalPayableDa = total
        )
    }

    private fun statusRank(status: OrderStatus): Int = when (status) {
        OrderStatus.NOUVELLE -> 0
        OrderStatus.A_CONFIRMER -> 1
        OrderStatus.CONFIRMEE -> 2
        OrderStatus.EN_PREPARATION -> 3
        OrderStatus.EXPEDIEE -> 4
        OrderStatus.LIVREE -> 5
        OrderStatus.ANNULEE -> -1
        OrderStatus.RETOUR -> -2
    }

    fun planStockTransition(
        currentState: StockState,
        targetStatus: OrderStatus,
        quantity: Long,
        settings: BusinessSettings,
    ): StockTransitionPlan {
        val reserveRank = statusRank(OrderStatus.fromRaw(settings.stockReservationStatus))
        val deductRank = statusRank(OrderStatus.fromRaw(settings.stockDeductionStatus))
        val targetRank = statusRank(targetStatus)

        if (targetStatus == OrderStatus.ANNULEE) {
            return when (currentState) {
                StockState.RESERVED -> StockTransitionPlan(
                    stockDelta = 0L,
                    reservedDelta = -quantity,
                    newStockState = StockState.RELEASED,
                    movementType = MovementType.LIBERATION_ANNULATION,
                    reason = "Libération réservation suite annulation"
                )
                StockState.DEDUCTED -> StockTransitionPlan(
                    stockDelta = quantity,
                    reservedDelta = 0L,
                    newStockState = StockState.RELEASED,
                    movementType = MovementType.LIBERATION_ANNULATION,
                    reason = "Réintégration stock suite annulation"
                )
                else -> StockTransitionPlan(0L, 0L, StockState.RELEASED, null, "Aucun mouvement")
            }
        }

        if (targetStatus == OrderStatus.RETOUR) {
            return when (currentState) {
                StockState.DEDUCTED -> StockTransitionPlan(
                    stockDelta = quantity,
                    reservedDelta = 0L,
                    newStockState = StockState.RELEASED,
                    movementType = MovementType.RETOUR_CLIENT,
                    reason = "Réintégration stock suite retour client"
                )
                StockState.RESERVED -> StockTransitionPlan(
                    stockDelta = 0L,
                    reservedDelta = -quantity,
                    newStockState = StockState.RELEASED,
                    movementType = MovementType.LIBERATION_ANNULATION,
                    reason = "Libération réservation suite retour"
                )
                else -> StockTransitionPlan(0L, 0L, StockState.RELEASED, null, "Aucun mouvement")
            }
        }

        if (targetRank >= deductRank) {
            return when (currentState) {
                StockState.DEDUCTED -> StockTransitionPlan(0L, 0L, StockState.DEDUCTED, null, "Déjà déduit")
                StockState.RESERVED -> StockTransitionPlan(
                    stockDelta = -quantity,
                    reservedDelta = -quantity,
                    newStockState = StockState.DEDUCTED,
                    movementType = MovementType.SORTIE_VENTE,
                    reason = "Sortie stock définitive (${targetStatus.label})"
                )
                StockState.NONE, StockState.RELEASED -> StockTransitionPlan(
                    stockDelta = -quantity,
                    reservedDelta = 0L,
                    newStockState = StockState.DEDUCTED,
                    movementType = MovementType.SORTIE_VENTE,
                    reason = "Sortie stock vente (${targetStatus.label})"
                )
            }
        }

        if (targetRank >= reserveRank) {
            return when (currentState) {
                StockState.NONE, StockState.RELEASED -> StockTransitionPlan(
                    stockDelta = 0L,
                    reservedDelta = quantity,
                    newStockState = StockState.RESERVED,
                    movementType = MovementType.RESERVATION,
                    reason = "Réservation stock (${targetStatus.label})"
                )
                StockState.RESERVED -> StockTransitionPlan(0L, 0L, StockState.RESERVED, null, "Déjà réservé")
                StockState.DEDUCTED -> StockTransitionPlan(0L, 0L, StockState.DEDUCTED, null, "Déjà déduit")
            }
        }

        return StockTransitionPlan(0L, 0L, currentState, null, "Aucun mouvement")
    }

    fun periodBounds(period: ReportPeriod, customStartMs: Long? = null, customEndMs: Long? = null): Pair<Long, Long> {
        val cal = Calendar.getInstance()
        val now = System.currentTimeMillis()
        return when (period) {
            ReportPeriod.TODAY -> {
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis to now
            }
            ReportPeriod.THIS_WEEK -> {
                cal.firstDayOfWeek = Calendar.SATURDAY
                cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                if (cal.timeInMillis > now) cal.add(Calendar.DAY_OF_YEAR, -7)
                cal.timeInMillis to now
            }
            ReportPeriod.THIS_MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                cal.timeInMillis to now
            }
            ReportPeriod.ALL -> 0L to Long.MAX_VALUE
            ReportPeriod.CUSTOM -> (customStartMs ?: 0L) to (customEndMs ?: now)
        }
    }

    fun calculateFinancialSummary(
        orders: List<Order>,
        orderItems: List<OrderItem>,
        expenses: List<Expense>,
        purchases: List<Purchase>,
        partnerTransactions: List<PartnerTransaction>,
        profitDistributions: List<ProfitDistribution>,
        settings: BusinessSettings,
        partnerAName: String,
        partnerBName: String,
    ): FinancialSummary {
        val activeOrders = orders.filter {
            val st = it.statusEnum
            st != OrderStatus.ANNULEE && st != OrderStatus.RETOUR
        }
        val deliveredOrders = orders.filter { it.statusEnum == OrderStatus.LIVREE }
        val returnOrders = orders.filter { it.statusEnum == OrderStatus.RETOUR }
        val cancelledOrReturn = orders.filter {
            it.statusEnum == OrderStatus.ANNULEE || it.statusEnum == OrderStatus.RETOUR
        }

        val orderedRevenue = activeOrders.sumOf { it.totalPayableDa }
        val deliveredSales = deliveredOrders.sumOf { it.totalPayableDa }
        val collectedRevenue = orders.sumOf { order ->
            when {
                order.statusEnum == OrderStatus.ANNULEE || order.statusEnum == OrderStatus.RETOUR -> 0.0
                order.statusEnum == OrderStatus.LIVREE && settings.deliveredCountsAsPaid ->
                    maxOf(order.paidAmountDa, order.totalPayableDa)
                else -> order.paidAmountDa
            }
        }

        val shippingActive = activeOrders.sumOf { it.shippingFeeDa }
        val shippingDelivered = deliveredOrders.sumOf { it.shippingFeeDa }
        val returnShippingLoss = when (ReturnShippingRule.fromRaw(settings.returnShippingCostRule)) {
            ReturnShippingRule.DEDUCT_FROM_PROFIT -> returnOrders.sumOf { it.shippingFeeDa }
            ReturnShippingRule.CHARGED_TO_CUSTOMER, ReturnShippingRule.IGNORE -> 0.0
        }

        val deliveredOrderIds = deliveredOrders.map { it.id }.toSet()
        val cogsDelivered = orderItems
            .filter { it.orderId in deliveredOrderIds }
            .sumOf { it.purchaseCostSnapshotDa * it.quantity }

        val expensesTotal = expenses.sumOf { it.amountDa }
        val expensesByCategory = expenses.groupBy { it.category.ifBlank { "Autres frais" } }
            .mapValues { (_, list) -> list.sumOf { it.amountDa } }

        val purchasesTotal = purchases.sumOf { it.totalCostDa }
        val purchasesPaid = purchases.sumOf { it.paidAmountDa }
        val purchasesRemaining = purchases.sumOf { it.remainingDueDa }

        // Bénéfice estimé sur ventes livrées (hors avances associés!)
        val estimatedProfit = deliveredSales - shippingDelivered - cogsDelivered - expensesTotal - returnShippingLoss
        val distributableProfit = estimatedProfit.coerceAtLeast(0.0)

        fun buildPartnerSummary(key: String, name: String): PartnerAccountSummary {
            val txs = partnerTransactions.filter { it.partnerKey == key }
            val advances = txs.filter { it.txTypeEnum == PartnerTxType.AVANCE }.sumOf { it.amountDa }
            val personalExp = txs.filter { it.txTypeEnum == PartnerTxType.DEPENSE_PERSONNELLE }.sumOf { it.amountDa }
            val reimbursements = txs.filter { it.txTypeEnum == PartnerTxType.REMBOURSEMENT }.sumOf { it.amountDa }
            val withdrawals = txs.filter { it.txTypeEnum == PartnerTxType.RETRAIT }.sumOf { it.amountDa }
            val balance = advances + personalExp - reimbursements - withdrawals

            // Règle impérative 50% / 50%, totalement indépendante des avances/remboursements
            val share50 = distributableProfit * 0.5
            val distributed = profitDistributions.filter { it.partnerKey == key }.sumOf { it.amountDa }
            return PartnerAccountSummary(
                partnerKey = key,
                partnerName = name,
                advancesDa = advances,
                personalExpensesDa = personalExp,
                reimbursementsDa = reimbursements,
                withdrawalsDa = withdrawals,
                accountBalanceDa = balance,
                profitShare50Da = share50,
                profitDistributedDa = distributed,
                profitRemainingToDistributeDa = (share50 - distributed).coerceAtLeast(0.0)
            )
        }

        return FinancialSummary(
            totalOrdersCount = orders.size,
            activeOrdersCount = activeOrders.size,
            deliveredOrdersCount = deliveredOrders.size,
            cancelledOrReturnCount = cancelledOrReturn.size,
            orderedRevenueDa = orderedRevenue,
            deliveredSalesDa = deliveredSales,
            collectedRevenueDa = collectedRevenue,
            shippingFeesActiveDa = shippingActive,
            shippingFeesDeliveredDa = shippingDelivered,
            returnShippingLossDa = returnShippingLoss,
            cogsDeliveredDa = cogsDelivered,
            expensesTotalDa = expensesTotal,
            expensesByCategory = expensesByCategory,
            purchasesTotalDa = purchasesTotal,
            purchasesPaidDa = purchasesPaid,
            purchasesRemainingDueDa = purchasesRemaining,
            estimatedProfitDa = estimatedProfit,
            distributableProfitDa = distributableProfit,
            partnerA = buildPartnerSummary("A", partnerAName),
            partnerB = buildPartnerSummary("B", partnerBName)
        )
    }

    fun isDateInPeriod(dateMs: Long?, startMs: Long, endMs: Long): Boolean {
        if (startMs == 0L && endMs == Long.MAX_VALUE) return true
        val ms = dateMs ?: return true
        return ms in startMs..endMs
    }

    fun parseIsoDateMillis(isoDate: String): Long? {
        return try {
            val parts = isoDate.trim().split("-")
            if (parts.size != 3) return null
            val cal = Calendar.getInstance()
            cal.set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt(), 12, 0, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.timeInMillis
        } catch (_: Exception) {
            null
        }
    }
}
