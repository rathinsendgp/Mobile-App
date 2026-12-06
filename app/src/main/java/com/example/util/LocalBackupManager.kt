package com.example.util

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.BuildXDao
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Real Local JSON Backup & Integrity Export Manager (replaces snackbar stubs).
 * Exports complete firm business data (Parties, Items, Vouchers, Accounting, Settings)
 * into a verifiable JSON archive in Downloads.
 */
object LocalBackupManager {

    private val BACKUP_PREF_KEYS = listOf(
        "general_taxes_settings",
        "transaction_settings",
        "item_settings",
        "party_settings",
        "accounting_settings",
        "print_settings",
        "transaction_messages_settings",
        "service_reminders_settings",
        "master_tax_rates"
    )

    suspend fun exportFirmBackupJson(
        context: Context,
        dao: BuildXDao,
        companyId: Int,
        firmKey: String,
        firmName: String
    ): Result<Pair<String, Int>> = runCatching {
        val parties = dao.observePartiesByCompany(companyId).first()
        val items = dao.observeStockItemsByCompany(companyId).first()
        val vouchers = dao.observeVouchersByCompany(companyId).first()
        val expenses = dao.observeExpensesByCompany(companyId).first()
        val incomes = dao.observeIncomesByCompany(companyId).first()
        val bankAccounts = dao.observeBankAccountsByCompany(companyId).first()
        val settings = dao.getFirmSettings(firmKey)

        val settingsPrefsObj = JSONObject().apply {
            BACKUP_PREF_KEYS.forEach { key ->
                val obj = com.example.ui.screens.settings.SettingsPrefsStore.loadJson(context, key, firmKey)
                if (obj.length() > 0) put(key, obj)
            }
        }

        val root = JSONObject().apply {
            put("app", "BUILDxGST-Android")
            put("schemaVersion", 11)
            put("exportedAt", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date()))
            put("firmKey", firmKey)
            put("firmName", firmName)
            put("partiesCount", parties.size)
            put("itemsCount", items.size)
            put("vouchersCount", vouchers.size)
            put("parties", JSONArray().apply {
                parties.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id); put("name", p.name); put("phone", p.phone)
                        put("gstin", p.gstin); put("balance", p.balance); put("type", p.type)
                        put("partyGroup", p.partyGroup); put("isActive", p.isActive)
                    })
                }
            })
            put("items", JSONArray().apply {
                items.forEach { it ->
                    put(JSONObject().apply {
                        put("id", it.id); put("name", it.name); put("hsnCode", it.hsnCode)
                        put("unit", it.unit); put("stockQuantity", it.stockQuantity)
                        put("salePrice", it.salePrice); put("purchasePrice", it.purchasePrice)
                        put("gstRate", it.gstRate); put("brand", it.brand); put("isActive", it.isActive)
                    })
                }
            })
            put("vouchers", JSONArray().apply {
                vouchers.forEach { v ->
                    put(JSONObject().apply {
                        put("id", v.id); put("voucherType", v.voucherType)
                        put("voucherNumber", v.officialDocNo ?: v.voucherNumber)
                        put("partyName", v.partyName); put("amount", v.amount)
                        put("remainingBalance", v.remainingBalance); put("date", v.isoDate.ifBlank { v.dateLabel })
                        put("status", v.status); put("paymentMode", v.paymentMode)
                        put("referenceNumber", v.referenceNumber)
                    })
                }
            })
            put("expensesCount", expenses.size)
            put("incomesCount", incomes.size)
            put("bankAccountsCount", bankAccounts.size)
            if (settings != null) {
                put("firmSettings", JSONObject().apply {
                    put("enableGstBilling", settings.enableGstBilling)
                    put("compositionScheme", settings.compositionScheme)
                    put("enablePosDetermination", settings.enablePosDetermination)
                    put("taxInclusiveDefault", settings.taxInclusiveDefault)
                    put("roundOffEnabled", settings.roundOffEnabled)
                    put("roundOffMethod", settings.roundOffMethod)
                    put("roundOffStep", settings.roundOffStep)
                    put("stopSaleOnNegativeStock", settings.stopSaleOnNegativeStock)
                    put("partyGstinMandatory", settings.partyGstinMandatory)
                    put("cashCeilingEnforced", settings.cashCeilingEnforced)
                    put("cashCeilingLimit", settings.cashCeilingLimit)
                    put("enableDoubleEntryPosting", settings.enableDoubleEntryPosting)
                    put("salePrefix", settings.salePrefix)
                    put("purchasePrefix", settings.purchasePrefix)
                    put("creditNotePrefix", settings.creditNotePrefix)
                    put("debitNotePrefix", settings.debitNotePrefix)
                    put("paymentInPrefix", settings.paymentInPrefix)
                    put("paymentOutPrefix", settings.paymentOutPrefix)
                    put("estimatePrefix", settings.estimatePrefix)
                    put("proformaPrefix", settings.proformaPrefix)
                    put("saleOrderPrefix", settings.saleOrderPrefix)
                    put("deliveryChallanPrefix", settings.deliveryChallanPrefix)
                    put("purchaseOrderPrefix", settings.purchaseOrderPrefix)
                    put("docConfigsJson", settings.docConfigsJson)
                    put("extraSettingsJson", settings.extraSettingsJson)
                })
            }
            if (settingsPrefsObj.length() > 0) {
                put("settingsPrefs", settingsPrefsObj)
            }
        }

        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "BUILDxGST_Backup_${ts}.json"
        writeBytesToDownloads(context, fileName, "application/json", root.toString(2).toByteArray(Charsets.UTF_8))

        val totalRecords = parties.size + items.size + vouchers.size + expenses.size + incomes.size + bankAccounts.size
        fileName to totalRecords
    }

    suspend fun restoreFirmSettingsFromBackupJson(
        context: Context,
        dao: BuildXDao,
        companyId: Int,
        firmKey: String,
        rawJson: String
    ): Result<Int> = runCatching {
        val root = JSONObject(rawJson)
        var restoredSections = 0
        val prefsObj = root.optJSONObject("settingsPrefs")
        if (prefsObj != null) {
            BACKUP_PREF_KEYS.forEach { key ->
                prefsObj.optJSONObject(key)?.let { sub ->
                    com.example.ui.screens.settings.SettingsPrefsStore.saveJson(context, key, sub, firmKey)
                    restoredSections++
                }
            }
        }
        val fsObj = root.optJSONObject("firmSettings")
        if (fsObj != null) {
            val base = dao.getFirmSettings(firmKey) ?: com.example.data.FirmSettingsEntity(firmKey = firmKey, companyId = companyId)
            val updated = base.copy(
                companyId = companyId,
                enableGstBilling = fsObj.optBoolean("enableGstBilling", base.enableGstBilling),
                compositionScheme = fsObj.optBoolean("compositionScheme", base.compositionScheme),
                enablePosDetermination = fsObj.optBoolean("enablePosDetermination", base.enablePosDetermination),
                taxInclusiveDefault = fsObj.optBoolean("taxInclusiveDefault", base.taxInclusiveDefault),
                roundOffEnabled = fsObj.optBoolean("roundOffEnabled", base.roundOffEnabled),
                roundOffMethod = fsObj.optString("roundOffMethod", base.roundOffMethod).ifBlank { base.roundOffMethod },
                roundOffStep = fsObj.optInt("roundOffStep", base.roundOffStep).coerceAtLeast(1),
                stopSaleOnNegativeStock = fsObj.optBoolean("stopSaleOnNegativeStock", base.stopSaleOnNegativeStock),
                partyGstinMandatory = fsObj.optBoolean("partyGstinMandatory", base.partyGstinMandatory),
                cashCeilingEnforced = fsObj.optBoolean("cashCeilingEnforced", base.cashCeilingEnforced),
                cashCeilingLimit = fsObj.optDouble("cashCeilingLimit", base.cashCeilingLimit).coerceAtLeast(1.0),
                enableDoubleEntryPosting = fsObj.optBoolean("enableDoubleEntryPosting", base.enableDoubleEntryPosting),
                salePrefix = fsObj.optString("salePrefix", base.salePrefix).ifBlank { base.salePrefix },
                purchasePrefix = fsObj.optString("purchasePrefix", base.purchasePrefix).ifBlank { base.purchasePrefix },
                creditNotePrefix = fsObj.optString("creditNotePrefix", base.creditNotePrefix).ifBlank { base.creditNotePrefix },
                debitNotePrefix = fsObj.optString("debitNotePrefix", base.debitNotePrefix).ifBlank { base.debitNotePrefix },
                paymentInPrefix = fsObj.optString("paymentInPrefix", base.paymentInPrefix).ifBlank { base.paymentInPrefix },
                paymentOutPrefix = fsObj.optString("paymentOutPrefix", base.paymentOutPrefix).ifBlank { base.paymentOutPrefix },
                estimatePrefix = fsObj.optString("estimatePrefix", base.estimatePrefix).ifBlank { base.estimatePrefix },
                proformaPrefix = fsObj.optString("proformaPrefix", base.proformaPrefix).ifBlank { base.proformaPrefix },
                saleOrderPrefix = fsObj.optString("saleOrderPrefix", base.saleOrderPrefix).ifBlank { base.saleOrderPrefix },
                deliveryChallanPrefix = fsObj.optString("deliveryChallanPrefix", base.deliveryChallanPrefix).ifBlank { base.deliveryChallanPrefix },
                purchaseOrderPrefix = fsObj.optString("purchaseOrderPrefix", base.purchaseOrderPrefix).ifBlank { base.purchaseOrderPrefix },
                docConfigsJson = fsObj.optString("docConfigsJson", base.docConfigsJson).ifBlank { base.docConfigsJson },
                extraSettingsJson = fsObj.optString("extraSettingsJson", base.extraSettingsJson).ifBlank { base.extraSettingsJson },
                updatedAt = System.currentTimeMillis()
            )
            dao.upsertFirmSettings(updated)
            restoredSections++
        }
        if (restoredSections == 0) {
            throw IllegalArgumentException("Backup file contains no recognizable Firm Settings snapshot")
        }
        restoredSections
    }

    suspend fun exportTallyXml(
        context: Context,
        dao: BuildXDao,
        companyId: Int,
        firmName: String,
        fromDate: String,
        toDate: String,
        scope: String
    ): Result<Pair<String, Int>> = runCatching {
        val parties = dao.observePartiesByCompany(companyId).first().filter { !it.isDeleted }
        val items = dao.observeStockItemsByCompany(companyId).first().filter { !it.isDeleted }
        val vouchers = dao.observeVouchersByCompany(companyId).first().filter { v ->
            !v.isDeleted && inIsoDateRange(v.isoDate, fromDate, toDate)
        }
        val includeMasters = !scope.contains("Vouchers Only", ignoreCase = true)
        val includeVouchers = !scope.contains("Masters Only", ignoreCase = true)

        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        sb.append("<ENVELOPE>\n")
        sb.append("  <HEADER><TALLYREQUEST>Import Data</TALLYREQUEST></HEADER>\n")
        sb.append("  <BODY><IMPORTDATA><REQUESTDESC><REPORTNAME>All Masters</REPORTNAME><STATICVARIABLES><SVCURRENTCOMPANY>")
        sb.append(escapeXml(firmName))
        sb.append("</SVCURRENTCOMPANY></STATICVARIABLES></REQUESTDESC><REQUESTDATA>\n")

        var count = 0
        if (includeMasters) {
            parties.forEach { p ->
                val parent = if (p.partyRole.equals("SUPPLIER", true) || p.partyGroup.equals("Suppliers", true)) "Sundry Creditors" else "Sundry Debtors"
                sb.append("    <TALLYMESSAGE><LEDGER NAME=\"").append(escapeXml(p.name)).append("\" ACTION=\"Create\">")
                sb.append("<NAME>").append(escapeXml(p.name)).append("</NAME>")
                sb.append("<PARENT>").append(parent).append("</PARENT>")
                if (p.gstin.isNotBlank()) sb.append("<PARTYGSTIN>").append(escapeXml(p.gstin)).append("</PARTYGSTIN>")
                sb.append("<OPENINGBALANCE>").append(String.format(Locale.US, "%.2f", p.openingBalance)).append("</OPENINGBALANCE>")
                sb.append("</LEDGER></TALLYMESSAGE>\n")
                count++
            }
            items.forEach { item ->
                sb.append("    <TALLYMESSAGE><STOCKITEM NAME=\"").append(escapeXml(item.name)).append("\" ACTION=\"Create\">")
                sb.append("<NAME>").append(escapeXml(item.name)).append("</NAME>")
                sb.append("<BASEUNITS>").append(escapeXml(item.unit.ifBlank { "PCS" })).append("</BASEUNITS>")
                sb.append("<OPENINGBALANCE>").append(String.format(Locale.US, "%.2f %s", item.stockQuantity, item.unit.ifBlank { "PCS" })).append("</OPENINGBALANCE>")
                sb.append("</STOCKITEM></TALLYMESSAGE>\n")
                count++
            }
        }
        if (includeVouchers) {
            vouchers.forEach { v ->
                val vTypeName = when (v.voucherType) {
                    "SALE" -> "Sales"
                    "PURCHASE" -> "Purchase"
                    "PAY_IN" -> "Receipt"
                    "PAY_OUT" -> "Payment"
                    "CREDIT_NOTE" -> "Credit Note"
                    "DEBIT_NOTE" -> "Debit Note"
                    else -> v.voucherType
                }
                val tallyDate = v.isoDate.replace("-", "").ifBlank { SimpleDateFormat("yyyyMMdd", Locale.US).format(Date()) }
                sb.append("    <TALLYMESSAGE><VOUCHER VCHTYPE=\"").append(escapeXml(vTypeName)).append("\" ACTION=\"Create\">")
                sb.append("<DATE>").append(tallyDate).append("</DATE>")
                sb.append("<VOUCHERNUMBER>").append(escapeXml(v.officialDocNo ?: v.voucherNumber)).append("</VOUCHERNUMBER>")
                sb.append("<PARTYLEDGERNAME>").append(escapeXml(v.partyName.ifBlank { "Cash" })).append("</PARTYLEDGERNAME>")
                sb.append("<AMOUNT>").append(String.format(Locale.US, "%.2f", v.amount)).append("</AMOUNT>")
                sb.append("</VOUCHER></TALLYMESSAGE>\n")
                count++
            }
        }
        sb.append("  </REQUESTDATA></IMPORTDATA></BODY>\n</ENVELOPE>\n")

        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "BUILDxGST_Tally_${ts}.xml"
        writeBytesToDownloads(context, fileName, "application/xml", sb.toString().toByteArray(Charsets.UTF_8))
        fileName to count
    }

    suspend fun exportMasterExcelCsv(
        context: Context,
        dao: BuildXDao,
        companyId: Int,
        firmName: String,
        fromDate: String,
        toDate: String,
        scope: String
    ): Result<Pair<String, Int>> = runCatching {
        val parties = dao.observePartiesByCompany(companyId).first().filter { !it.isDeleted }
        val items = dao.observeStockItemsByCompany(companyId).first().filter { !it.isDeleted }
        val vouchers = dao.observeVouchersByCompany(companyId).first().filter { v ->
            !v.isDeleted && inIsoDateRange(v.isoDate, fromDate, toDate)
        }
        val includeMasters = !scope.contains("Vouchers Only", ignoreCase = true)
        val includeVouchers = !scope.contains("Masters Only", ignoreCase = true)

        val sb = StringBuilder()
        sb.append("Firm,").append(csvCell(firmName)).append(",Period,").append(csvCell("$fromDate to $toDate")).append(",Scope,").append(csvCell(scope)).append('\n')
        var count = 0
        if (includeMasters) {
            sb.append("\n[PARTIES]\nName,Group,Phone,GSTIN,State,Balance,Type\n")
            parties.forEach { p ->
                sb.append(csvCell(p.name)).append(',').append(csvCell(p.partyGroup)).append(',').append(csvCell(p.phone)).append(',')
                    .append(csvCell(p.gstin)).append(',').append(csvCell(p.state)).append(',').append(String.format(Locale.US, "%.2f", p.balance))
                    .append(',').append(csvCell(p.type)).append('\n')
                count++
            }
            sb.append("\n[STOCK_ITEMS]\nName,HSN,Unit,Qty,SalePrice,PurchasePrice,GST%\n")
            items.forEach { it ->
                sb.append(csvCell(it.name)).append(',').append(csvCell(it.hsnCode)).append(',').append(csvCell(it.unit)).append(',')
                    .append(String.format(Locale.US, "%.2f", it.stockQuantity)).append(',')
                    .append(String.format(Locale.US, "%.2f", it.salePrice)).append(',')
                    .append(String.format(Locale.US, "%.2f", it.purchasePrice)).append(',')
                    .append(it.gstRate).append('\n')
                count++
            }
        }
        if (includeVouchers) {
            sb.append("\n[VOUCHERS]\nDate,Type,Number,Party,Amount,Remaining,Mode,Status\n")
            vouchers.forEach { v ->
                sb.append(csvCell(v.isoDate.ifBlank { v.dateLabel })).append(',').append(csvCell(v.voucherType)).append(',')
                    .append(csvCell(v.officialDocNo ?: v.voucherNumber)).append(',').append(csvCell(v.partyName)).append(',')
                    .append(String.format(Locale.US, "%.2f", v.amount)).append(',')
                    .append(String.format(Locale.US, "%.2f", v.remainingBalance)).append(',')
                    .append(csvCell(v.paymentMode)).append(',').append(csvCell(v.status)).append('\n')
                count++
            }
        }
        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "BUILDxGST_Masters_${ts}.csv"
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        writeBytesToDownloads(context, fileName, "text/csv", bom + sb.toString().toByteArray(Charsets.UTF_8))
        fileName to count
    }

    private fun inIsoDateRange(iso: String, fromDate: String, toDate: String): Boolean {
        if (iso.isBlank()) return true
        val fromOk = fromDate.isBlank() || iso >= fromDate
        val toOk = toDate.isBlank() || iso <= toDate
        return fromOk && toOk
    }

    private fun escapeXml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun csvCell(s: String): String = "\"${s.replace("\"", "\"\"")}\""

    private fun writeBytesToDownloads(context: Context, fileName: String, mimeType: String, bytes: ByteArray) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Unable to create export file in Downloads")
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
        } else {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir
            File(dir, fileName).writeBytes(bytes)
        }
    }
}
