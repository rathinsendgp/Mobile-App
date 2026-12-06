package com.example.util

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Xml
import com.example.data.PartyEntity
import com.example.data.StockItemEntity
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ImportItemRow(
    val rowId: Long,
    val name: String,
    val category: String,
    val itemType: String, // "GOODS" or "SERVICE"
    val hsnCode: String,
    val unit: String,
    val mrp: Double,
    val salePrice: Double,
    val purchasePrice: Double,
    val gstRate: Int,
    val sku: String,
    val openingStock: Int,
    val isUpdate: Boolean,
    val barcode: String = "",
    val wholesalePrice: Double = 0.0,
    val saleDiscount: Double = 0.0,
    val isSaleTaxInclusive: Boolean = false,
    val isPurchaseTaxInclusive: Boolean = false,
    val cessRate: Double = 0.0,
    val minStockAlert: Double = 0.0,
    val itemStatus: String = "ACTIVE",
    val description: String = "",
    val validationError: String? = null
)

data class ImportPartyRow(
    val rowId: Long,
    val name: String,
    val partyType: String, // "CUSTOMER", "SUPPLIER", "BOTH"
    val category: String,
    val phone: String,
    val gstin: String,
    val address: String,
    val openingBalance: Double,
    val isUpdate: Boolean
)

object SpreadsheetImportHelper {

    private const val MAX_SPREADSHEET_BYTES = 10 * 1024 * 1024
    private const val MAX_XLSX_ENTRIES = 128
    private const val MAX_XLSX_ENTRY_BYTES = 15 * 1024 * 1024

    private val validGstSlabs = setOf(0, 5, 12, 18, 28)

    private fun readBoundedBytes(inputStream: InputStream, maxBytes: Int): ByteArray? {
        val buffer = ByteArray(8192)
        val out = ByteArrayOutputStream()
        var total = 0
        while (true) {
            val read = inputStream.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) return null
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    fun resolveDisplayName(contentResolver: ContentResolver, uri: Uri): String {
        return try {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "Imported_Spreadsheet.xlsx"
        } catch (_: Exception) {
            uri.lastPathSegment?.substringAfterLast('/') ?: "Imported_Spreadsheet.xlsx"
        }
    }

    fun parseItemsFromUri(
        contentResolver: ContentResolver,
        uri: Uri,
        fileName: String,
        existingItems: List<StockItemEntity>
    ): List<ImportItemRow> {
        val rawTable = readSpreadsheetRows(contentResolver, uri, fileName)
        return parseItemsFromRows(rawTable, existingItems)
    }

    fun parseItemsFromRows(
        rawTable: List<List<String>>,
        existingItems: List<StockItemEntity>
    ): List<ImportItemRow> {
        if (rawTable.isEmpty()) return emptyList()

        val existingNames = existingItems.map { it.name.trim().lowercase(Locale.getDefault()) }.toSet()
        val existingBarcodes = existingItems.map { it.barcode.trim().lowercase(Locale.getDefault()) }.filter { it.isNotBlank() }.toSet()
        val existingCodes = existingItems.map { it.itemCode.trim().lowercase(Locale.getDefault()) }.filter { it.isNotBlank() }.toSet()
        val headerMap = detectHeaderIndices(rawTable.first())
        val hasHeader = headerMap.isNotEmpty()
        val dataRows = if (hasHeader) rawTable.drop(1) else rawTable

        val baseId = System.currentTimeMillis()
        val result = mutableListOf<ImportItemRow>()
        val seenNames = HashSet<String>()
        val seenSkus = HashSet<String>()
        val seenBarcodes = HashSet<String>()

        dataRows.forEachIndexed { idx, cols ->
            if (cols.all { it.isBlank() }) return@forEachIndexed
            val name = colAt(cols, headerMap, listOf("item_name", "item name", "name", "product", "product_name", "product name", "title"), 0).trim()
            if (name.isBlank()) return@forEachIndexed

            val errors = mutableListOf<String>()
            val normName = name.lowercase(Locale.getDefault())
            if (!seenNames.add(normName)) {
                errors.add("Duplicate item name in file")
            }

            // Empty Field Rule: NEVER auto-fill Category, SKU, Barcode, MRP, GST, Min Stock Alert
            val category = colAt(cols, headerMap, listOf("category", "item category", "item_category", "brand", "group"), -1).trim()
            val rawHsn = colAt(cols, headerMap, listOf("hsn/sac", "hsn / sac", "hsn", "hsn_code", "hsn code", "sac", "hsn_sac"), -1).trim()
            if (rawHsn.isNotBlank() && !Regex("^\\d{4,8}$").matches(rawHsn)) {
                errors.add("Invalid HSN/SAC \"$rawHsn\" (must be 4-8 digits)")
            }
            val rawUnit = colAt(cols, headerMap, listOf("unit", "uom", "primary unit"), -1).trim().uppercase(Locale.getDefault())
            val rawType = colAt(cols, headerMap, listOf("item type", "item_type", "type"), -1).trim().uppercase(Locale.getDefault())
            val itemType = when {
                rawType.contains("SERV") || rawType.contains("SAC") -> "SERVICE"
                rawType.contains("GOOD") || rawType.contains("PROD") -> "GOODS"
                rawUnit in setOf("HRS", "DAYS", "MONTH", "JOB", "VISIT", "SRV") || rawHsn.startsWith("99") -> "SERVICE"
                else -> "GOODS"
            }
            val unit = rawUnit.ifBlank { if (itemType == "SERVICE") "HRS" else "PCS" }

            val rawSaleStr = colAt(cols, headerMap, listOf("sale price", "sale_price", "sale", "rate", "price", "selling_price"), -1).trim()
            val salePrice = parseNumber(rawSaleStr, 0.0)
            if (salePrice < 0.0) errors.add("Sale Price cannot be negative")

            val rawSaleTax = colAt(cols, headerMap, listOf("sale tax type", "sale_tax_type", "sale tax"), -1).trim()
            val isSaleTaxInclusive = parseTaxInclusiveFlag(rawSaleTax, defaultVal = false)

            val rawWholesale = colAt(cols, headerMap, listOf("wholesale price", "wholesale_price", "wholesale"), -1).trim()
            val wholesalePrice = parseNumber(rawWholesale, 0.0)
            if (wholesalePrice < 0.0) errors.add("Wholesale Price cannot be negative")

            val rawSaleDisc = colAt(cols, headerMap, listOf("sale disc %", "sale disc", "sale discount", "discount %", "disc %"), -1).trim()
            val saleDiscount = parseNumber(rawSaleDisc, 0.0).coerceIn(0.0, 100.0)

            // Exact MRP: blank stays 0.0 (never copied from salePrice or multiplied by GST!)
            val rawMrpStr = colAt(cols, headerMap, listOf("mrp", "max_retail_price", "maximum retail price"), -1).trim()
            val mrp = parseNumber(rawMrpStr, 0.0)
            if (mrp < 0.0) errors.add("MRP cannot be negative")

            val rawPurStr = colAt(cols, headerMap, listOf("purchase price", "purchase_price", "purchase", "cost"), -1).trim()
            val purchasePrice = parseNumber(rawPurStr, 0.0)
            if (purchasePrice < 0.0) errors.add("Purchase Price cannot be negative")

            val rawPurTax = colAt(cols, headerMap, listOf("purchase tax type", "purchase_tax_type", "purchase tax"), -1).trim()
            val isPurchaseTaxInclusive = parseTaxInclusiveFlag(rawPurTax, defaultVal = false)

            // Blank GST defaults to 0 (NEVER auto-filled to 18!)
            val rawGstStr = colAt(cols, headerMap, listOf("gst %", "gst%", "gst_rate", "gst rate", "gst", "tax rate", "tax_rate", "tax %"), -1).trim()
            val parsedGst = if (rawGstStr.isBlank()) 0 else parseNumber(rawGstStr, -1.0).toInt()
            if (parsedGst !in validGstSlabs) {
                errors.add("Invalid GST slab ($rawGstStr%). Supported: 0, 5, 12, 18, 28")
            }
            val gstRate = if (parsedGst in validGstSlabs) parsedGst else 0

            val rawCessStr = colAt(cols, headerMap, listOf("cess %", "cess", "cess_rate", "cess rate"), -1).trim()
            val cessRate = parseNumber(rawCessStr, 0.0)
            if (cessRate < 0.0) errors.add("Cess cannot be negative")

            // NEVER auto-generate SKU or Barcode when blank
            val sku = colAt(cols, headerMap, listOf("sku", "item_code", "item code", "code"), -1).trim()
            val normSku = sku.lowercase(Locale.getDefault())
            if (normSku.isNotBlank() && !seenSkus.add(normSku)) {
                errors.add("Duplicate SKU \"$sku\" in file")
            }
            val barcode = if (itemType == "SERVICE") "" else colAt(cols, headerMap, listOf("barcode", "ean", "upc"), -1).trim()
            val normBarcode = barcode.lowercase(Locale.getDefault())
            if (normBarcode.isNotBlank() && !seenBarcodes.add(normBarcode)) {
                errors.add("Duplicate Barcode \"$barcode\" in file")
            }

            val rawStockStr = colAt(cols, headerMap, listOf("opening stock", "opening_stock", "stock", "qty", "quantity"), -1).trim()
            val rawStockVal = if (itemType == "SERVICE") 0.0 else parseNumber(rawStockStr, 0.0)
            if (rawStockVal < 0.0) errors.add("Opening Stock cannot be negative")
            val openingStock = rawStockVal.toInt().coerceAtLeast(0)

            val rawMinStockStr = colAt(cols, headerMap, listOf("min stock alert", "min_stock_alert", "low stock alert", "min stock"), -1).trim()
            val minStockAlert = if (itemType == "SERVICE") 0.0 else parseNumber(rawMinStockStr, 0.0)
            if (minStockAlert < 0.0) errors.add("Min Stock Alert cannot be negative")

            val rawStatus = colAt(cols, headerMap, listOf("item status", "item_status", "status"), -1).trim().uppercase(Locale.getDefault())
            val itemStatus = if (rawStatus.contains("INACT")) "INACTIVE" else "ACTIVE"
            val description = colAt(cols, headerMap, listOf("description", "remarks", "notes"), -1).trim()

            val isUpdate = normName in existingNames ||
                (normBarcode.isNotBlank() && normBarcode in existingBarcodes) ||
                (normSku.isNotBlank() && normSku in existingCodes)

            result.add(
                ImportItemRow(
                    rowId = baseId + idx,
                    name = name,
                    category = category,
                    itemType = itemType,
                    hsnCode = rawHsn,
                    unit = unit,
                    mrp = mrp.coerceAtLeast(0.0),
                    salePrice = salePrice.coerceAtLeast(0.0),
                    purchasePrice = purchasePrice.coerceAtLeast(0.0),
                    gstRate = gstRate,
                    sku = sku,
                    openingStock = openingStock,
                    isUpdate = isUpdate,
                    barcode = barcode,
                    wholesalePrice = wholesalePrice.coerceAtLeast(0.0),
                    saleDiscount = saleDiscount,
                    isSaleTaxInclusive = isSaleTaxInclusive,
                    isPurchaseTaxInclusive = isPurchaseTaxInclusive,
                    cessRate = cessRate.coerceAtLeast(0.0),
                    minStockAlert = minStockAlert.coerceAtLeast(0.0),
                    itemStatus = itemStatus,
                    description = description,
                    validationError = errors.takeIf { it.isNotEmpty() }?.joinToString("; ")
                )
            )
        }
        return result
    }

    private fun parseTaxInclusiveFlag(raw: String, defaultVal: Boolean): Boolean {
        if (raw.isBlank()) return defaultVal
        val s = raw.trim().lowercase(Locale.ENGLISH)
        if (s.contains("inc") || s.contains("with") || s == "yes" || s == "true" || s == "1") return true
        if (s.contains("exc") || s.contains("without") || s == "no" || s == "false" || s == "0") return false
        return defaultVal
    }

    fun parsePartiesFromUri(
        contentResolver: ContentResolver,
        uri: Uri,
        fileName: String,
        existingParties: List<PartyEntity>
    ): List<ImportPartyRow> {
        val rawTable = readSpreadsheetRows(contentResolver, uri, fileName)
        if (rawTable.isEmpty()) return emptyList()

        val existingNames = existingParties.map { it.name.trim().lowercase(Locale.getDefault()) }.toSet()
        val existingPhones = existingParties.map { normalizePhone(it.phone) }.filter { it.isNotBlank() }.toSet()
        val existingGstins = existingParties.map { it.gstin.trim().uppercase(Locale.getDefault()) }.filter { it.isNotBlank() }.toSet()

        val headerMap = detectHeaderIndices(rawTable.first())
        val hasHeader = headerMap.isNotEmpty()
        val dataRows = if (hasHeader) rawTable.drop(1) else rawTable

        val baseId = System.currentTimeMillis()
        val result = mutableListOf<ImportPartyRow>()

        dataRows.forEachIndexed { idx, cols ->
            val name = colAt(cols, headerMap, listOf("party_name", "party name", "name", "customer", "vendor", "company"), 0).trim()
            if (name.isBlank()) return@forEachIndexed

            val rawType = colAt(cols, headerMap, listOf("party_type", "party type", "type", "role"), 1).trim().uppercase(Locale.getDefault())
            val partyType = when {
                rawType.contains("BOTH") -> "BOTH"
                rawType.contains("SUPP") || rawType.contains("VEND") || rawType.contains("PAY") -> "SUPPLIER"
                else -> "CUSTOMER"
            }
            val category = colAt(cols, headerMap, listOf("category", "group", "party_group", "party group"), 2).trim().ifBlank {
                if (partyType == "SUPPLIER") "Suppliers" else "Retailers"
            }
            val phone = colAt(cols, headerMap, listOf("phone", "mobile", "contact", "phone_no"), 3).trim()
            val gstin = colAt(cols, headerMap, listOf("gstin", "gst_no", "gst", "gstin_no"), 4).trim().uppercase(Locale.getDefault())
            val address = colAt(cols, headerMap, listOf("address", "area", "city", "location", "billing_address"), 5).trim()
            val openingBalance = parseNumber(colAt(cols, headerMap, listOf("opening_balance", "opening balance", "balance", "amount"), 6), 0.0)

            val normPhone = normalizePhone(phone)
            val isUpdate = name.lowercase(Locale.getDefault()) in existingNames ||
                (normPhone.isNotBlank() && normPhone in existingPhones) ||
                (gstin.isNotBlank() && gstin in existingGstins)

            result.add(
                ImportPartyRow(
                    rowId = baseId + idx,
                    name = name,
                    partyType = partyType,
                    category = category,
                    phone = phone,
                    gstin = gstin,
                    address = address,
                    openingBalance = openingBalance.coerceAtLeast(0.0),
                    isUpdate = isUpdate
                )
            )
        }
        return result
    }

    fun writeItemsCsvTemplate(outputStream: OutputStream) {
        val rows = sampleItemTemplateRows()
        writeCsv(outputStream, rows)
    }

    /**
     * Generates Official 3-Sheet Excel Template identical to Windows EXE `itemImportService.ts`:
     * 1. Import Items  (blank ready-to-fill sheet with exact headers)
     * 2. Sample Data   (5 realistic Goods & Services examples)
     * 3. Instructions  (validation rules, GST slabs, empty-field policy)
     */
    fun writeItemsXlsxTemplate(outputStream: OutputStream) {
        val sample = sampleItemTemplateRows()
        val headersOnly = listOf(sample.first())
        val instructions = itemTemplateInstructionRows()
        writeMultiSheetXlsx(
            outputStream,
            listOf(
                "Import Items" to headersOnly,
                "Sample Data" to sample,
                "Instructions" to instructions
            )
        )
    }

    fun writePartiesCsvTemplate(outputStream: OutputStream) {
        val rows = samplePartyTemplateRows()
        writeCsv(outputStream, rows)
    }

    fun writePartiesXlsxTemplate(outputStream: OutputStream) {
        val rows = samplePartyTemplateRows()
        writeSimpleXlsx(outputStream, "Party_Master", rows)
    }

    fun writeExportedItemsCsv(
        outputStream: OutputStream,
        items: List<StockItemEntity>,
        inactiveItemIds: Set<Long>,
        itemCategories: Map<Long, String>,
        itemLowStockAlerts: Map<Long, Int>,
        itemDiscounts: Map<Long, Double>,
        itemBarcodes: Map<Long, String>
    ) {
        val rows = buildExportedItemRows(
            items = items,
            inactiveItemIds = inactiveItemIds,
            itemCategories = itemCategories,
            itemLowStockAlerts = itemLowStockAlerts,
            itemDiscounts = itemDiscounts,
            itemBarcodes = itemBarcodes
        )
        writeCsv(outputStream, rows)
    }

    fun writeExportedItemsXlsx(
        outputStream: OutputStream,
        items: List<StockItemEntity>,
        inactiveItemIds: Set<Long>,
        itemCategories: Map<Long, String>,
        itemLowStockAlerts: Map<Long, Int>,
        itemDiscounts: Map<Long, Double>,
        itemBarcodes: Map<Long, String>
    ) {
        val rows = buildExportedItemRows(
            items = items,
            inactiveItemIds = inactiveItemIds,
            itemCategories = itemCategories,
            itemLowStockAlerts = itemLowStockAlerts,
            itemDiscounts = itemDiscounts,
            itemBarcodes = itemBarcodes
        )
        writeSimpleXlsx(outputStream, "Item_Master_FY2627", rows)
    }

    private fun buildExportedItemRows(
        items: List<StockItemEntity>,
        inactiveItemIds: Set<Long>,
        itemCategories: Map<Long, String>,
        itemLowStockAlerts: Map<Long, Int>,
        itemDiscounts: Map<Long, Double>,
        itemBarcodes: Map<Long, String>
    ): List<List<String>> {
        val header = listOf(
            "SKU",
            "Item_Name",
            "Category",
            "HSN_SAC",
            "Unit",
            "MRP",
            "Purchase_Price",
            "Sale_Price_With_GST",
            "Sale_Price_Without_GST",
            "GST_Rate_Percent",
            "GST_Tax_Amount",
            "Discount_Percent",
            "Current_Stock_Qty",
            "Low_Stock_Alert",
            "Barcode_EAN13",
            "Status"
        )
        val rows = mutableListOf(header)
        items.forEach { item ->
            val sku = item.itemCode.trim()
            val category = item.category.trim().ifBlank {
                itemCategories[item.id]?.trim().orEmpty().ifBlank { "General" }
            }
            val rawSale = item.salePrice.coerceAtLeast(0.0)
            val rateFrac = item.gstRate.coerceAtLeast(0) / 100.0
            val (withGst, withoutGst) = if (item.isTaxInclusive) {
                val base = if (1.0 + rateFrac > 0.0) rawSale / (1.0 + rateFrac) else rawSale
                rawSale to base
            } else {
                (rawSale * (1.0 + rateFrac)) to rawSale
            }
            val taxAmount = (withGst - withoutGst).coerceAtLeast(0.0)
            val discount = itemDiscounts[item.id] ?: 0.0
            val alertThreshold = if (item.minStockAlert > 0.0) item.minStockAlert.toInt() else (itemLowStockAlerts[item.id] ?: 0)
            val barcode = item.barcode.trim().ifBlank { itemBarcodes[item.id].orEmpty().trim() }
            val qtyDisplay = if (item.stockQuantity % 1.0 == 0.0) item.stockQuantity.toInt().toString()
            else String.format(Locale.US, "%.2f", item.stockQuantity)
            val status = when {
                !item.isActive || item.id in inactiveItemIds -> "INACTIVE"
                item.trackInventory && !item.isService && item.stockQuantity <= 0.0 -> "OUT_OF_STOCK"
                else -> "ACTIVE"
            }
            rows.add(
                listOf(
                    sku,
                    item.name,
                    category,
                    item.hsnCode.trim(),
                    item.unit.ifBlank { if (item.isService) "SRV" else "PCS" },
                    String.format(Locale.US, "%.2f", item.mrp.coerceAtLeast(0.0)),
                    String.format(Locale.US, "%.2f", item.purchasePrice.coerceAtLeast(0.0)),
                    String.format(Locale.US, "%.2f", withGst),
                    String.format(Locale.US, "%.2f", withoutGst),
                    item.gstRate.toString(),
                    String.format(Locale.US, "%.2f", taxAmount),
                    String.format(Locale.US, "%.1f", discount),
                    qtyDisplay,
                    alertThreshold.toString(),
                    barcode,
                    status
                )
            )
        }
        return rows
    }

    fun inferBrandFromName(name: String): String {
        val upper = name.trim().uppercase(Locale.getDefault())
        return when {
            upper.startsWith("DOT & KEY") || upper.startsWith("DOT&KEY") -> "DOT & KEY"
            upper.startsWith("PLUM") -> "PLUM"
            upper.startsWith("LOUIS") -> "LOUIS"
            else -> upper.substringBefore(" ").ifBlank { "GENERAL" }
        }
    }

    private fun sampleItemTemplateRows(): List<List<String>> = listOf(
        listOf(
            "Item Name", "Item Type", "SKU", "Barcode", "Category", "HSN/SAC", "Unit",
            "Sale Price", "Sale Tax Type", "Wholesale Price", "Sale Disc %", "MRP",
            "Purchase Price", "Purchase Tax Type", "GST %", "Cess %",
            "Opening Stock", "Min Stock Alert", "Item Status", "Description"
        ),
        listOf("Jaquar Fusion Basin Mixer Tap", "Goods", "SKU-JQ-001", "890123450001", "Plumbing & Bath", "84818020", "PCS", "2850.00", "Inclusive", "2600.00", "5", "3200.00", "2150.00", "Exclusive", "18", "0", "24", "5", "ACTIVE", "Brass Chrome Finish Basin Tap"),
        listOf("Samsung 55 Inch 4K Smart TV", "Goods", "SKU-SM-002", "890123450002", "Electronics", "85287217", "SET", "42990.00", "Inclusive", "39500.00", "2", "48990.00", "34000.00", "Exclusive", "18", "0", "10", "2", "ACTIVE", "Crystal 4K UHD Smart LED TV"),
        listOf("Redmi Note 13 Pro 5G (8GB/256GB)", "Goods", "SKU-MI-003", "890123450003", "Mobiles & Gadgets", "85171300", "PCS", "21999.00", "Inclusive", "20500.00", "0", "24999.00", "18200.00", "Exclusive", "18", "0", "15", "3", "ACTIVE", "256GB Storage 8GB RAM Midnight Black"),
        listOf("Website Maintenance & IT Support", "Service", "SRV-IT-101", "", "IT Services", "998314", "MONTH", "8500.00", "Inclusive", "0", "0", "0", "4000.00", "Exclusive", "18", "0", "0", "0", "ACTIVE", "Monthly server maintenance & cloud backup"),
        listOf("GST Accounting & Advisory Consultation", "Service", "SRV-ACC-102", "", "Professional Services", "998222", "HRS", "1500.00", "Inclusive", "0", "0", "0", "0", "Exclusive", "18", "0", "0", "0", "ACTIVE", "Senior GST advisory and return filing")
    )

    private fun itemTemplateInstructionRows(): List<List<String>> = listOf(
        listOf("Column / Rule", "Required?", "Allowed Values & Business Rules"),
        listOf("Sheet to Fill", "IMPORTANT", "Enter your actual items in the 'Import Items' sheet. Do NOT rename the header row."),
        listOf("Item Name", "YES", "Unique product or service name. Cannot be blank."),
        listOf("Item Type", "Optional", "Goods or Service. Defaults to Goods (or Service if SAC starts with 99 / unit is HRS/MONTH)."),
        listOf("SKU", "Optional", "Leave blank if not used. Software will NEVER auto-generate SKU. Duplicate SKU in same file is rejected."),
        listOf("Barcode", "Optional", "Leave blank if not used. Software will NEVER auto-generate Barcode. Duplicate Barcode in same file is rejected."),
        listOf("Category", "Optional", "Item Category / Product Group. Remains blank if not provided."),
        listOf("HSN/SAC", "Optional", "Must be 4 to 8 numeric digits (e.g. 84818020 or 998314). Invalid values are rejected."),
        listOf("Unit", "Optional", "Standard GST unit code (PCS, BOX, KG, LTR, SET, HRS, MONTH). Defaults to PCS (Goods) or HRS (Service)."),
        listOf("Sale Price / Tax Type", "Optional", "Sale Price >= 0; Sale Tax Type: Inclusive or Exclusive (defaults to Exclusive)."),
        listOf("MRP", "Optional", "Exact printed MRP (>= 0). Stored verbatim — NEVER auto-calculated from Sale Price or GST."),
        listOf("Purchase Price / Tax Type", "Optional", "Purchase Price >= 0; Purchase Tax Type: Exclusive or Inclusive (defaults to Exclusive)."),
        listOf("GST % / Cess %", "Optional", "Valid GST slabs: 0, 5, 12, 18, 28. Blank defaults to 0 (never auto-filled to 18)."),
        listOf("Opening Stock / Min Alert", "Optional", "Numeric >= 0 for Goods (0 for Services). Blank defaults to 0 (never auto-filled to 10).")
    )

    private fun samplePartyTemplateRows(): List<List<String>> = listOf(
        listOf("Party_Name", "Party_Type", "Category", "Phone", "GSTIN", "Address", "Opening_Balance"),
        listOf("ALANKAR LADIES CORNER", "CUSTOMER", "Retailers", "+91 81162 34120", "19BBFAL5120R1Z7", "Arrah More, Durgapur", "1813.00"),
        listOf("CITY TRADERS", "CUSTOMER", "Wholesalers", "+91 98321 00234", "19AABCC4567D1Z8", "Benachity, Durgapur", "8931.00"),
        listOf("METRO PACKAGING SUPPLIERS", "SUPPLIER", "Distributors", "+91 94341 99201", "19AABCH3321D1ZZ", "City Centre, Durgapur", "4250.00")
    )

    private fun readSpreadsheetRows(
        contentResolver: ContentResolver,
        uri: Uri,
        fileName: String
    ): List<List<String>> {
        val bytes = contentResolver.openInputStream(uri)?.use {
            readBoundedBytes(it, MAX_SPREADSHEET_BYTES)
        } ?: return emptyList()
        if (bytes.isEmpty()) return emptyList()

        val isZipHeader = bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte() &&
            bytes[2] == 0x03.toByte() &&
            bytes[3] == 0x04.toByte()

        return if (isZipHeader || fileName.endsWith(".xlsx", ignoreCase = true)) {
            parseXlsxBytes(bytes).ifEmpty { parseCsvStream(ByteArrayInputStream(bytes)) }
        } else {
            parseCsvStream(ByteArrayInputStream(bytes))
        }
    }

    private fun parseCsvStream(inputStream: InputStream): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).use { reader ->
            var line = reader.readLine()
            var isFirst = true
            while (line != null) {
                if (isFirst) {
                    line = line.removePrefix("\uFEFF")
                    isFirst = false
                }
                if (line.isNotBlank()) {
                    rows.add(parseCsvLine(line))
                }
                line = reader.readLine()
            }
        }
        return rows
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                (ch == ',' || ch == '\t') && !inQuotes -> {
                    result.add(current.toString().trim())
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        result.add(current.toString().trim())
        return result
    }

    private fun parseXlsxBytes(bytes: ByteArray): List<List<String>> {
        var sharedStringsXml: ByteArray? = null
        var sheetXml: ByteArray? = null

        try {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
                var entry = zis.nextEntry
                var entryCount = 0
                while (entry != null) {
                    entryCount++
                    if (entryCount > MAX_XLSX_ENTRIES) return emptyList()
                    val lower = entry.name.lowercase(Locale.ENGLISH)
                    when {
                        lower == "xl/sharedstrings.xml" -> {
                            sharedStringsXml = readBoundedBytes(zis, MAX_XLSX_ENTRY_BYTES) ?: return emptyList()
                        }
                        lower == "xl/worksheets/sheet1.xml" -> {
                            sheetXml = readBoundedBytes(zis, MAX_XLSX_ENTRY_BYTES) ?: return emptyList()
                        }
                        sheetXml == null && lower.startsWith("xl/worksheets/sheet") && lower.endsWith(".xml") -> {
                            sheetXml = readBoundedBytes(zis, MAX_XLSX_ENTRY_BYTES) ?: return emptyList()
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        } catch (_: Exception) {
            return emptyList()
        }

        val targetSheet = sheetXml ?: return emptyList()
        val sharedStrings = sharedStringsXml?.let { parseSharedStrings(it) } ?: emptyList()
        return parseWorksheetXml(targetSheet, sharedStrings)
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val strings = mutableListOf<String>()
        try {
            val parser = Xml.newPullParser()
            parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
            var event = parser.eventType
            var insideSi = false
            val buffer = StringBuilder()
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        if (parser.name == "si") {
                            insideSi = true
                            buffer.clear()
                        } else if (insideSi && parser.name == "t") {
                            buffer.append(parser.nextText())
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == "si") {
                            strings.add(buffer.toString())
                            insideSi = false
                        }
                    }
                }
                event = parser.next()
            }
        } catch (_: Exception) {
            // Return whatever strings were parsed
        }
        return strings
    }

    private fun parseWorksheetXml(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        try {
            val parser = Xml.newPullParser()
            parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
            var event = parser.eventType
            var currentRow: MutableMap<Int, String>? = null
            var currentColIdx = 0
            var currentCellType: String? = null
            var currentValue = StringBuilder()
            var insideCell = false

            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        when (parser.name) {
                            "row" -> {
                                currentRow = mutableMapOf()
                                currentColIdx = 0
                            }
                            "c" -> {
                                insideCell = true
                                currentValue.clear()
                                currentCellType = parser.getAttributeValue(null, "t")
                                val cellRef = parser.getAttributeValue(null, "r")
                                currentColIdx = parseColumnIndex(cellRef, currentColIdx)
                            }
                            "v", "t" -> {
                                if (insideCell) {
                                    currentValue.append(parser.nextText())
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        when (parser.name) {
                            "c" -> {
                                val raw = currentValue.toString().trim()
                                val resolved = if (currentCellType == "s") {
                                    raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: raw
                                } else {
                                    raw
                                }
                                currentRow?.put(currentColIdx, resolved)
                                currentColIdx++
                                insideCell = false
                            }
                            "row" -> {
                                val rowMap = currentRow
                                if (!rowMap.isNullOrEmpty()) {
                                    val maxCol = rowMap.keys.maxOrNull() ?: 0
                                    val list = (0..maxCol).map { rowMap[it].orEmpty().trim() }
                                    if (list.any { it.isNotBlank() }) {
                                        rows.add(list)
                                    }
                                }
                                currentRow = null
                            }
                        }
                    }
                }
                event = parser.next()
            }
        } catch (_: Exception) {
            // Return parsed rows
        }
        return rows
    }

    private fun parseColumnIndex(cellRef: String?, fallback: Int): Int {
        if (cellRef.isNullOrBlank()) return fallback
        var col = 0
        var foundLetter = false
        for (ch in cellRef) {
            if (ch in 'A'..'Z' || ch in 'a'..'z') {
                foundLetter = true
                col = col * 26 + (ch.uppercaseChar() - 'A' + 1)
            } else {
                break
            }
        }
        return if (foundLetter) (col - 1).coerceAtLeast(0) else fallback
    }

    private fun detectHeaderIndices(firstRow: List<String>): Map<String, Int> {
        val knownTokens = setOf(
            "name", "item_name", "item name", "party_name", "party name",
            "category", "group", "party_group", "hsn", "hsn_code", "unit",
            "sale_price", "sale price", "mrp", "purchase_price", "gst", "gst_rate",
            "sku", "barcode", "stock", "opening_stock", "phone", "mobile",
            "gstin", "address", "area", "party_type", "party type", "opening_balance"
        )
        val map = mutableMapOf<String, Int>()
        firstRow.forEachIndexed { idx, raw ->
            val key = raw.trim().lowercase(Locale.ENGLISH)
            if (key.isNotEmpty()) map[key] = idx
        }
        val matchCount = map.keys.count { it in knownTokens }
        return if (matchCount >= 1) map else emptyMap()
    }

    private fun colAt(
        cols: List<String>,
        headerMap: Map<String, Int>,
        keys: List<String>,
        fallbackIndex: Int
    ): String {
        for (key in keys) {
            val idx = headerMap[key]
            if (idx != null && idx in cols.indices) {
                return cols[idx]
            }
        }
        return if (fallbackIndex in cols.indices) cols[fallbackIndex] else ""
    }

    private fun parseNumber(raw: String, fallback: Double): Double {
        val cleaned = raw.replace("₹", "")
            .replace("%", "")
            .replace(",", "")
            .trim()
        return cleaned.toDoubleOrNull() ?: fallback
    }

    private fun snapGstSlab(rate: Int): Int {
        if (rate in validGstSlabs) return rate
        return validGstSlabs.minByOrNull { kotlin.math.abs(it - rate) } ?: 18
    }

    private fun normalizePhone(phone: String): String {
        val digits = phone.filter { it.isDigit() }
        return if (digits.length > 10) digits.takeLast(10) else digits
    }

    private fun sanitizeSpreadsheetFormula(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return raw
        val first = trimmed[0]
        val numericCandidate = trimmed.replace("₹", "").replace("INR", "").replace(",", "").trim()
        val isNumeric = numericCandidate.toDoubleOrNull()?.isFinite() == true
        return if (!isNumeric && (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r')) {
            "'$raw"
        } else {
            raw
        }
    }

    private fun writeCsv(outputStream: OutputStream, rows: List<List<String>>) {
        val sb = StringBuilder()
        rows.forEach { row ->
            sb.append(
                row.joinToString(",") { rawCell ->
                    val cell = sanitizeSpreadsheetFormula(rawCell)
                    if (cell.contains(',') || cell.contains('"') || cell.contains('\n') || cell.contains('\r')) {
                        "\"${cell.replace("\"", "\"\"")}\""
                    } else {
                        cell
                    }
                }
            )
            sb.append("\r\n")
        }
        outputStream.write(sb.toString().toByteArray(Charsets.UTF_8))
        outputStream.flush()
    }

    private fun writeSimpleXlsx(outputStream: OutputStream, sheetName: String, rows: List<List<String>>) {
        writeMultiSheetXlsx(outputStream, listOf(sheetName to rows))
    }

    fun writeMultiSheetXlsx(outputStream: OutputStream, sheets: List<Pair<String, List<List<String>>>>) {
        val safeSheets = if (sheets.isEmpty()) listOf("Sheet1" to emptyList()) else sheets

        val sheetOverrides = safeSheets.indices.joinToString("\n") { idx ->
            """  <Override PartName="/xl/worksheets/sheet${idx + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>"""
        }
        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
$sheetOverrides
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

        val sheetTags = safeSheets.mapIndexed { idx, (name, _) ->
            """    <sheet name="${escapeXml(name.take(31))}" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>"""
        }.joinToString("\n")
        val workbook = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
$sheetTags
  </sheets>
</workbook>"""

        val wbRelTags = safeSheets.indices.joinToString("\n") { idx ->
            """  <Relationship Id="rId${idx + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${idx + 1}.xml"/>"""
        }
        val workbookRels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
$wbRelTags
</Relationships>"""

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            fun addEntry(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            addEntry("[Content_Types].xml", contentTypes)
            addEntry("_rels/.rels", rels)
            addEntry("xl/workbook.xml", workbook)
            addEntry("xl/_rels/workbook.xml.rels", workbookRels)
            safeSheets.forEachIndexed { idx, (_, rows) ->
                val sheetBuilder = StringBuilder()
                sheetBuilder.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                sheetBuilder.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
                rows.forEachIndexed { rIdx, row ->
                    val rowNum = rIdx + 1
                    sheetBuilder.append("""<row r="$rowNum">""")
                    row.forEachIndexed { cIdx, value ->
                        val ref = "${colLetter(cIdx)}$rowNum"
                        sheetBuilder.append("""<c r="$ref" t="inlineStr"><is><t>${escapeXml(sanitizeSpreadsheetFormula(value))}</t></is></c>""")
                    }
                    sheetBuilder.append("</row>")
                }
                sheetBuilder.append("</sheetData></worksheet>")
                addEntry("xl/worksheets/sheet${idx + 1}.xml", sheetBuilder.toString())
            }
        }
        outputStream.write(baos.toByteArray())
        outputStream.flush()
    }

    private fun colLetter(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.insert(0, ('A' + rem))
            n = (n - 1) / 26
        }
        return sb.toString()
    }

    private fun escapeXml(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
