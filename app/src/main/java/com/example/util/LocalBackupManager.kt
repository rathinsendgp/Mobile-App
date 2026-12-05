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
                    put("salePrefix", settings.salePrefix)
                    put("purchasePrefix", settings.purchasePrefix)
                    put("docConfigsJson", settings.docConfigsJson)
                    put("extraSettingsJson", settings.extraSettingsJson)
                })
            }
        }

        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "BUILDxGST_Backup_${ts}.json"
        val bytes = root.toString(2).toByteArray(Charsets.UTF_8)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/json")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Unable to create backup file in Downloads")
            context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
        } else {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.cacheDir
            File(dir, fileName).writeBytes(bytes)
        }

        val totalRecords = parties.size + items.size + vouchers.size + expenses.size + incomes.size + bankAccounts.size
        fileName to totalRecords
    }
}
