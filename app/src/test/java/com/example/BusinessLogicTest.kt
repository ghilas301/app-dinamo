package com.example

import com.example.domain.*
import org.junit.Assert.*
import org.junit.Test

class BusinessLogicTest {

    @Test
    fun `order totals calculate lines discounts shipping and adjustments accurately`() {
        val lines = listOf(
            OrderLineDraft(
                productId = "p1",
                variantId = "v1",
                productName = "Survêtement Pro",
                variantSku = "SURV-L-NOIR",
                size = "L",
                color = "Noir",
                quantity = 2L,
                catalogPriceDa = 4500.0,
                appliedPriceDa = 4200.0,
                purchaseCostSnapshotDa = 2500.0,
                lineDiscountDa = 200.0
            ),
            OrderLineDraft(
                productId = "p2",
                variantId = "v2",
                productName = "Maillot Sport",
                variantSku = "MAIL-M-BLANC",
                size = "M",
                color = "Blanc",
                quantity = 1L,
                catalogPriceDa = 2000.0,
                appliedPriceDa = 2000.0,
                purchaseCostSnapshotDa = 1100.0
            )
        )
        // Line 1 = 2*4200 - 200 = 8200; Line 2 = 2000 -> Subtotal = 10200
        // - 500 discount + 600 shipping - 100 adjustment = 10200
        val totals = BusinessCalculator.calculateOrderTotals(
            lines = lines,
            globalDiscountDa = 500.0,
            shippingFeeDa = 600.0,
            manualAdjustmentDa = -100.0
        )
        assertEquals(10200.0, totals.itemsSubtotalDa, 0.01)
        assertEquals(10200.0, totals.totalPayableDa, 0.01)
    }

    @Test
    fun `stock transition reserves on confirm deducts once on ship and releases on cancel or return`() {
        val settings = BusinessSettings(
            stockReservationStatus = OrderStatus.CONFIRMEE.name,
            stockDeductionStatus = OrderStatus.EXPEDIEE.name
        )

        // 1. NONE -> CONFIRMEE reserves stock
        val reservePlan = BusinessCalculator.planStockTransition(StockState.NONE, OrderStatus.CONFIRMEE, 3L, settings)
        assertEquals(0L, reservePlan.stockDelta)
        assertEquals(3L, reservePlan.reservedDelta)
        assertEquals(StockState.RESERVED, reservePlan.newStockState)
        assertEquals(MovementType.RESERVATION, reservePlan.movementType)

        // 2. RESERVED -> EXPEDIEE deducts physical and releases reservation
        val shipPlan = BusinessCalculator.planStockTransition(StockState.RESERVED, OrderStatus.EXPEDIEE, 3L, settings)
        assertEquals(-3L, shipPlan.stockDelta)
        assertEquals(-3L, shipPlan.reservedDelta)
        assertEquals(StockState.DEDUCTED, shipPlan.newStockState)
        assertEquals(MovementType.SORTIE_VENTE, shipPlan.movementType)

        // 3. DEDUCTED -> LIVREE does NOT double deduct
        val deliverPlan = BusinessCalculator.planStockTransition(StockState.DEDUCTED, OrderStatus.LIVREE, 3L, settings)
        assertEquals(0L, deliverPlan.stockDelta)
        assertEquals(0L, deliverPlan.reservedDelta)
        assertEquals(StockState.DEDUCTED, deliverPlan.newStockState)
        assertNull(deliverPlan.movementType)

        // 4. RESERVED -> ANNULEE releases reservation without changing physical stock
        val cancelReserved = BusinessCalculator.planStockTransition(StockState.RESERVED, OrderStatus.ANNULEE, 3L, settings)
        assertEquals(0L, cancelReserved.stockDelta)
        assertEquals(-3L, cancelReserved.reservedDelta)
        assertEquals(StockState.RELEASED, cancelReserved.newStockState)

        // 5. DEDUCTED -> RETOUR restores physical stock
        val returnDeducted = BusinessCalculator.planStockTransition(StockState.DEDUCTED, OrderStatus.RETOUR, 3L, settings)
        assertEquals(3L, returnDeducted.stockDelta)
        assertEquals(0L, returnDeducted.reservedDelta)
        assertEquals(StockState.RELEASED, returnDeducted.newStockState)
        assertEquals(MovementType.RETOUR_CLIENT, returnDeducted.movementType)
    }

    @Test
    fun `financial summary separates ordered vs delivered revenue and keeps 50-50 profit share independent of partner advances`() {
        val orders = listOf(
            Order(id = "o1", status = OrderStatus.CONFIRMEE.name, totalPayableDa = 5000.0, shippingFeeDa = 500.0, paidAmountDa = 0.0),
            Order(id = "o2", status = OrderStatus.LIVREE.name, totalPayableDa = 8600.0, shippingFeeDa = 600.0, paidAmountDa = 8600.0),
            Order(id = "o3", status = OrderStatus.RETOUR.name, totalPayableDa = 3500.0, shippingFeeDa = 500.0, paidAmountDa = 0.0),
        )
        val orderItems = listOf(
            OrderItem(orderId = "o2", quantity = 2L, purchaseCostSnapshotDa = 2000.0) // COGS = 4000
        )
        val expenses = listOf(
            Expense(category = "Publicité", amountDa = 1000.0)
        )
        val partnerTxs = listOf(
            PartnerTransaction(partnerKey = "A", partnerName = "Amine", txType = PartnerTxType.AVANCE.name, amountDa = 20000.0),
            PartnerTransaction(partnerKey = "A", partnerName = "Amine", txType = PartnerTxType.REMBOURSEMENT.name, amountDa = 5000.0),
        )
        val distributions = listOf(
            ProfitDistribution(partnerKey = "B", partnerName = "Karim", amountDa = 500.0)
        )
        val settings = BusinessSettings(
            deliveredCountsAsPaid = true,
            returnShippingCostRule = ReturnShippingRule.DEDUCT_FROM_PROFIT.name
        )

        val summary = BusinessCalculator.calculateFinancialSummary(
            orders = orders,
            orderItems = orderItems,
            expenses = expenses,
            purchases = emptyList(),
            partnerTransactions = partnerTxs,
            profitDistributions = distributions,
            settings = settings,
            partnerAName = "Amine",
            partnerBName = "Karim"
        )

        // Ordered active = o1 (5000) + o2 (8600) = 13600 (excludes return o3)
        assertEquals(13600.0, summary.orderedRevenueDa, 0.01)
        // Delivered = o2 (8600)
        assertEquals(8600.0, summary.deliveredSalesDa, 0.01)
        // Estimated Profit = 8600 - 600 (ship) - 4000 (cogs) - 1000 (exp) - 500 (return ship) = 2500
        assertEquals(2500.0, summary.estimatedProfitDa, 0.01)
        // Partner A personal balance = 20000 - 5000 = 15000, but 50% profit share MUST still be 1250!
        assertEquals(15000.0, summary.partnerA.accountBalanceDa, 0.01)
        assertEquals(1250.0, summary.partnerA.profitShare50Da, 0.01)
        assertEquals(1250.0, summary.partnerB.profitShare50Da, 0.01)
        assertEquals(750.0, summary.partnerB.profitRemainingToDistributeDa, 0.01)
    }

    @Test
    fun `algerian phone normalization unifies local and international prefixes`() {
        assertEquals("0550123456", normalizeAlgerianPhone("+213 550 12 34 56"))
        assertEquals("0550123456", normalizeAlgerianPhone("00213-550-123-456"))
        assertEquals("0550123456", normalizeAlgerianPhone("0550 12 34 56"))
    }

    @Test
    fun `csv preview catches blank price error duplicate phone and formula mismatch`() {
        val variantsCsv = """
            Référence variante;Produit;Taille;Couleur;Prix de vente;Prix d'achat;Stock;Actif
            SURV-L-NOIR;Survêtement Pro;L;Noir;4500;2500;12;Oui
            SURV-M-BLEU;Survêtement Pro;M;Bleu;;2500;8;Oui
        """.trimIndent()

        val vPreview = CsvTools.previewVariantsCsv(variantsCsv)
        assertEquals(2, vPreview.totalRows)
        assertEquals(1, vPreview.validRows)
        assertEquals(1, vPreview.errorRows)

        val existingCustomers = listOf(
            Customer(id = "c1", name = "Yacine", phone = "0550112233", normalizedPhone = "0550112233")
        )
        val ordersCsv = """
            N° commande;Nom client;Téléphone;Wilaya;Mode;Frais livraison;Statut;Produit;Quantité;Prix unitaire;Total à payer
            CMD-001;Yacine;+213 550 11 22 33;16 - Alger;Domicile;500;Livrée;Survêtement Pro;2;4000;9000
        """.trimIndent()

        val oPreview = CsvTools.previewOrdersCsv(ordersCsv, existingCustomers)
        assertEquals(1, oPreview.validRows)
        assertEquals(1, oPreview.duplicatePhonesCount)
        assertEquals(1, oPreview.mismatchTotalsCount)
        assertTrue(oPreview.orderRows.first().isDuplicateCustomer)
        assertTrue(oPreview.orderRows.first().hasTotalMismatch)
        assertEquals(8500.0, oPreview.orderRows.first().recalculatedTotalDa, 0.01)
    }
}
