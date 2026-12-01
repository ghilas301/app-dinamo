package com.example.domain

data class ImportedVariantRow(
    val rowNumber: Int,
    val sku: String,
    val productName: String,
    val size: String,
    val color: String,
    val salePriceDa: Double,
    val purchasePriceDa: Double,
    val stock: Long,
    val active: Boolean,
    val error: String? = null,
)

data class ImportedOrderRow(
    val rowNumber: Int,
    val orderNumber: String,
    val customerName: String,
    val phone: String,
    val instagram: String,
    val wilaya: String,
    val address: String,
    val deliveryMode: DeliveryMode,
    val shippingFeeDa: Double,
    val status: OrderStatus,
    val totalSheetDa: Double,
    val productName: String,
    val size: String,
    val color: String,
    val quantity: Long,
    val unitPriceDa: Double,
    val recalculatedTotalDa: Double,
    val hasTotalMismatch: Boolean,
    val isDuplicateCustomer: Boolean,
    val error: String? = null,
)

data class ImportPreviewResult(
    val variantRows: List<ImportedVariantRow> = emptyList(),
    val orderRows: List<ImportedOrderRow> = emptyList(),
    val totalRows: Int = 0,
    val validRows: Int = 0,
    val errorRows: Int = 0,
    val duplicatePhonesCount: Int = 0,
    val mismatchTotalsCount: Int = 0,
)

object CsvTools {

    fun parseCsvLines(rawText: String): List<List<String>> {
        val cleaned = rawText.removePrefix("\uFEFF").trim()
        if (cleaned.isEmpty()) return emptyList()
        val firstLine = cleaned.lineSequence().firstOrNull().orEmpty()
        val delimiter = when {
            firstLine.count { it == ';' } > firstLine.count { it == ',' } -> ';'
            firstLine.count { it == '\t' } > firstLine.count { it == ',' } -> '\t'
            else -> ','
        }

        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val currentCell = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < cleaned.length) {
            val ch = cleaned[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < cleaned.length && cleaned[i + 1] == '"') {
                        currentCell.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    currentRow.add(currentCell.toString().trim())
                    currentCell.clear()
                }
                (ch == '\n' || ch == '\r') && !inQuotes -> {
                    if (ch == '\r' && i + 1 < cleaned.length && cleaned[i + 1] == '\n') i++
                    currentRow.add(currentCell.toString().trim())
                    currentCell.clear()
                    if (currentRow.any { it.isNotBlank() }) rows.add(currentRow.toList())
                    currentRow.clear()
                }
                else -> currentCell.append(ch)
            }
            i++
        }
        if (currentCell.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(currentCell.toString().trim())
            if (currentRow.any { it.isNotBlank() }) rows.add(currentRow.toList())
        }
        return rows
    }

    private fun parseNumberStrict(raw: String): Double? {
        val normalized = raw.replace("DA", "", ignoreCase = true)
            .replace("\u00A0", "")
            .replace(" ", "")
            .replace(",", ".")
            .trim()
        if (normalized.isEmpty()) return null
        return normalized.toDoubleOrNull()
    }

    fun previewVariantsCsv(rawCsv: String): ImportPreviewResult {
        val rows = parseCsvLines(rawCsv)
        if (rows.size < 2) return ImportPreviewResult()
        val headers = rows.first().map { it.lowercase() }

        fun col(vararg aliases: String): Int =
            headers.indexOfFirst { h -> aliases.any { h.contains(it) } }

        val idxSku = col("réf", "ref", "sku")
        val idxProd = col("produit", "product")
        val idxSize = col("taille", "pointure", "size")
        val idxColor = col("couleur", "color")
        val idxActive = col("actif", "active")
        val idxSale = col("prix de vente", "vente", "sale")
        val idxBuy = col("prix d'achat", "achat", "cost")
        val idxStock = col("stock")

        val parsed = rows.drop(1).mapIndexed { index, cols ->
            fun get(idx: Int): String = if (idx in cols.indices) cols[idx].trim() else ""
            val sku = get(idxSku)
            val prod = get(idxProd)
            val size = get(idxSize)
            val color = get(idxColor)
            val sale = parseNumberStrict(get(idxSale))
            val buy = parseNumberStrict(get(idxBuy)) ?: 0.0
            val stock = parseNumberStrict(get(idxStock))?.toLong()
            val activeRaw = get(idxActive).lowercase()
            val active = activeRaw.isEmpty() || activeRaw in listOf("oui", "yes", "true", "1", "actif")

            val err = when {
                prod.isBlank() -> "Nom produit manquant"
                sku.isBlank() -> "Référence variante manquante"
                sale == null || sale < 0.0 -> "Prix de vente manquant ou invalide (cellule vide ≠ 0)"
                buy < 0.0 -> "Prix d'achat négatif invalide"
                stock == null -> "Stock manquant ou invalide"
                else -> null
            }

            ImportedVariantRow(
                rowNumber = index + 2,
                sku = sku,
                productName = prod,
                size = size,
                color = color,
                salePriceDa = sale ?: 0.0,
                purchasePriceDa = buy,
                stock = stock ?: 0L,
                active = active,
                error = err
            )
        }
        return ImportPreviewResult(
            variantRows = parsed,
            totalRows = parsed.size,
            validRows = parsed.count { it.error == null },
            errorRows = parsed.count { it.error != null }
        )
    }

    fun previewOrdersCsv(rawCsv: String, existingCustomers: List<Customer>): ImportPreviewResult {
        val rows = parseCsvLines(rawCsv)
        if (rows.size < 2) return ImportPreviewResult()
        val headers = rows.first().map { it.lowercase() }
        val existingPhones = existingCustomers.map { it.normalizedPhone }.toSet()

        fun col(vararg aliases: String): Int =
            headers.indexOfFirst { h -> aliases.any { h.contains(it) } }

        val idxNum = col("n°", "num", "commande", "order")
        val idxName = col("nom", "client")
        val idxInsta = col("instagram", "social")
        val idxPhone = col("téléphone", "telephone", "tel", "phone")
        val idxWilaya = col("wilaya")
        val idxAddr = col("adresse", "address")
        val idxMode = col("mode")
        val idxFee = col("frais")
        val idxStatus = col("statut", "status")
        val idxTotal = col("total à payer", "total")
        val idxProd = col("produit")
        val idxSize = col("taille", "pointure")
        val idxColor = col("couleur")
        val idxQty = col("quantit", "qt")
        val idxUnit = col("prix unitaire", "pu")

        val parsed = rows.drop(1).mapIndexed { index, cols ->
            fun get(idx: Int): String = if (idx in cols.indices) cols[idx].trim() else ""
            val orderNum = get(idxNum).ifBlank { "IMP-${index + 1}" }
            val name = get(idxName)
            val phone = get(idxPhone)
            val normalized = normalizeAlgerianPhone(phone)
            val isDup = normalized.isNotBlank() && normalized in existingPhones
            val wilaya = get(idxWilaya).ifBlank { "16 - Alger" }
            val address = get(idxAddr)
            val mode = when (get(idxMode).lowercase()) {
                "bureau", "stopdesk" -> DeliveryMode.BUREAU
                "main propre" -> DeliveryMode.MAIN_PROPRE
                "autre" -> DeliveryMode.AUTRE
                else -> DeliveryMode.DOMICILE
            }
            val fee = parseNumberStrict(get(idxFee)) ?: 0.0
            val status = when {
                get(idxStatus).contains("confirm", true) && get(idxStatus).contains("à", true) -> OrderStatus.A_CONFIRMER
                get(idxStatus).contains("confirm", true) -> OrderStatus.CONFIRMEE
                get(idxStatus).contains("prépar", true) || get(idxStatus).contains("prepar", true) -> OrderStatus.EN_PREPARATION
                get(idxStatus).contains("expéd", true) || get(idxStatus).contains("exped", true) -> OrderStatus.EXPEDIEE
                get(idxStatus).contains("livr", true) -> OrderStatus.LIVREE
                get(idxStatus).contains("annul", true) -> OrderStatus.ANNULEE
                get(idxStatus).contains("retour", true) -> OrderStatus.RETOUR
                else -> OrderStatus.NOUVELLE
            }
            val qty = parseNumberStrict(get(idxQty))?.toLong() ?: 1L
            val unitPrice = parseNumberStrict(get(idxUnit))
            val totalSheet = parseNumberStrict(get(idxTotal))
            val recalc = if (unitPrice != null) (unitPrice * qty) + fee else (totalSheet ?: 0.0)
            val mismatch = totalSheet != null && unitPrice != null && kotlin.math.abs(totalSheet - recalc) > 0.5

            val err = when {
                name.isBlank() -> "Nom client manquant"
                phone.isBlank() -> "Téléphone manquant"
                get(idxProd).isBlank() -> "Produit manquant"
                qty < 1L -> "Quantité invalide (< 1)"
                fee < 0.0 -> "Frais livraison négatifs invalides"
                unitPrice == null && totalSheet == null -> "Prix unitaire et total manquants"
                (unitPrice ?: 0.0) < 0.0 || (totalSheet ?: 0.0) < 0.0 -> "Montant négatif invalide"
                else -> null
            }

            ImportedOrderRow(
                rowNumber = index + 2,
                orderNumber = orderNum,
                customerName = name,
                phone = phone,
                instagram = get(idxInsta),
                wilaya = wilaya,
                address = address,
                deliveryMode = mode,
                shippingFeeDa = fee,
                status = status,
                totalSheetDa = totalSheet ?: recalc,
                productName = get(idxProd),
                size = get(idxSize),
                color = get(idxColor),
                quantity = qty,
                unitPriceDa = unitPrice ?: (totalSheet ?: 0.0),
                recalculatedTotalDa = recalc,
                hasTotalMismatch = mismatch,
                isDuplicateCustomer = isDup,
                error = err
            )
        }

        return ImportPreviewResult(
            orderRows = parsed,
            totalRows = parsed.size,
            validRows = parsed.count { it.error == null },
            errorRows = parsed.count { it.error != null },
            duplicatePhonesCount = parsed.count { it.isDuplicateCustomer },
            mismatchTotalsCount = parsed.count { it.hasTotalMismatch }
        )
    }

    fun exportOrdersCsv(orders: List<Order>): String {
        val sb = StringBuilder()
        sb.appendLine("Numero;Date;Client;Telephone;Instagram;Wilaya;Adresse;Transporteur;Mode;Frais_Livraison_DA;Sous_Total_DA;Remise_DA;Ajustement_DA;Total_DA;Paye_DA;Statut;Articles")
        orders.forEach { o ->
            sb.appendLine(
                listOf(
                    o.orderNumber,
                    formatDateShortFr(o.createdAt),
                    o.customerName,
                    o.customerPhone,
                    o.customerInstagram,
                    o.wilaya,
                    o.address,
                    o.carrierName,
                    o.deliveryModeEnum.label,
                    o.shippingFeeDa.toString(),
                    o.itemsSubtotalDa.toString(),
                    o.discountDa.toString(),
                    o.manualAdjustmentDa.toString(),
                    o.totalPayableDa.toString(),
                    o.paidAmountDa.toString(),
                    o.statusEnum.label,
                    o.itemsSummary
                ).joinToString(";") { "\"${it.replace("\"", "\"\"")}\"" }
            )
        }
        return sb.toString()
    }
}
