package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.MediaStore
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.data.BankAccountEntity
import com.example.data.FirmSettingsEntity
import com.example.data.StockItemEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherLineItemEntity
import com.example.domain.DateAndSeriesUtils
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToLong

/**
 * Unified Android GST PDF, Thermal Receipt, PrintManager, Live PdfRenderer Preview,
 * Downloads Export, and WhatsApp PDF Attachment Engine.
 *
 * Delegates layout geometry, 25-column resolution, HSN tax aggregation, and multi-page
 * slicing to [InvoiceDocumentPlanner] and visual drawing to [InvoiceTemplateRenderer].
 */
object InvoicePdfPrinter {

    private val ONES = arrayOf(
        "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
        "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen",
        "Seventeen", "Eighteen", "Nineteen"
    )
    private val TENS = arrayOf(
        "", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"
    )

    private fun twoDigitWords(n: Int): String {
        if (n <= 0) return ""
        if (n < 20) return ONES[n]
        val t = n / 10
        val o = n % 10
        return if (o == 0) TENS[t] else "${TENS[t]} ${ONES[o]}"
    }

    private fun threeDigitWords(n: Int): String {
        val h = n / 100
        val rem = n % 100
        return when {
            h > 0 && rem > 0 -> "${ONES[h]} Hundred ${twoDigitWords(rem)}"
            h > 0 -> "${ONES[h]} Hundred"
            else -> twoDigitWords(rem)
        }
    }

    fun formatDiscPct(pct: Double): String {
        if (!pct.isFinite() || pct <= 0.004) return "0%"
        val rounded = (pct * 100.0).roundToLong() / 100.0
        return when {
            rounded % 1.0 == 0.0 -> "${rounded.toInt()}%"
            (rounded * 10.0) % 1.0 == 0.0 -> String.format(Locale.US, "%.1f%%", rounded)
            else -> String.format(Locale.US, "%.2f%%", rounded)
        }
    }

    /** Exact Indian Rupee numbering system (Crore / Lakh / Thousand / Hundred / Paise). */
    fun amountToIndianWords(amount: Double): String {
        val safe = abs(amount)
        val totalPaise = (safe * 100.0).roundToLong()
        val rupees = totalPaise / 100L
        val paise = (totalPaise % 100L).toInt()

        if (rupees == 0L && paise == 0) return "Rupees Zero Only"

        val parts = mutableListOf<String>()
        var rem = rupees
        val crore = (rem / 10_000_000L).toInt()
        rem %= 10_000_000L
        val lakh = (rem / 100_000L).toInt()
        rem %= 100_000L
        val thousand = (rem / 1_000L).toInt()
        rem %= 1_000L
        val hundredPart = rem.toInt()

        if (crore > 0) parts.add("${threeDigitWords(crore)} Crore")
        if (lakh > 0) parts.add("${twoDigitWords(lakh)} Lakh")
        if (thousand > 0) parts.add("${twoDigitWords(thousand)} Thousand")
        if (hundredPart > 0) parts.add(threeDigitWords(hundredPart))

        val rupeeStr = if (parts.isEmpty()) "Zero" else parts.joinToString(" ")
        return if (paise > 0) {
            "Rupees $rupeeStr and ${twoDigitWords(paise)} Paise Only"
        } else {
            "Rupees $rupeeStr Only"
        }
    }

    data class InvoicePartyMeta(
        val companyAddress: String = "",
        val companyPhone: String = "",
        val companyEmail: String = "",
        val companyPan: String = "",
        val companyState: String = "",
        val partyAddress: String = "",
        val partyPhone: String = "",
        val partyState: String = "",
        val logoUri: String = "",
        val signatureUri: String = "",
        val partyPrevBalance: Double? = null,
        val supplierInvoiceNo: String = ""
    )

    private fun buildUpiQrBitmap(upiId: String, payeeName: String, amount: Double, sizePx: Int): Bitmap? {
        if (upiId.isBlank()) return null
        return runCatching {
            val encodedName = URLEncoder.encode(payeeName.ifBlank { "Merchant" }, "UTF-8")
            val amtPart = if (amount > 0.0) "&am=${String.format(Locale.US, "%.2f", amount)}" else ""
            val uri = "upi://pay?pa=${upiId.trim()}&pn=$encodedName$amtPart&cu=INR"
            val hints = mapOf(EncodeHintType.MARGIN to 1)
            val bitMatrix = QRCodeWriter().encode(uri, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bmp.setPixel(x, y, if (bitMatrix[x, y]) Color.BLACK else Color.WHITE)
                }
            }
            bmp
        }.getOrNull()
    }

    internal fun loadBitmapFromUriOrBase64(context: Context?, uriOrData: String?): Bitmap? {
        if (uriOrData.isNullOrBlank()) return null
        return runCatching {
            when {
                uriOrData.startsWith("data:image", ignoreCase = true) -> {
                    val b64 = uriOrData.substringAfter(",", "")
                    if (b64.isBlank()) return null
                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
                uriOrData.startsWith("content://") || uriOrData.startsWith("file://") -> {
                    context?.contentResolver?.openInputStream(Uri.parse(uriOrData))?.use {
                        BitmapFactory.decodeStream(it)
                    }
                }
                else -> {
                    val appCtx = context?.applicationContext ?: return null
                    val candidate = File(uriOrData).canonicalFile
                    val allowedRoots = listOfNotNull(
                        appCtx.filesDir?.canonicalFile,
                        appCtx.cacheDir?.canonicalFile,
                        appCtx.getExternalFilesDir(null)?.canonicalFile
                    )
                    val isConfined = allowedRoots.any { root ->
                        val rootPrefix = root.path.trimEnd(File.separatorChar) + File.separator
                        candidate.path.startsWith(rootPrefix)
                    }
                    if (isConfined && candidate.isFile) {
                        BitmapFactory.decodeFile(candidate.path)
                    } else {
                        null
                    }
                }
            }
        }.getOrNull()
    }

    private fun resolveSettingsForFirm(
        context: Context,
        printSettings: WindowsPrintSettings?,
        firmSettings: FirmSettingsEntity?,
        firmKey: String?
    ): WindowsPrintSettings {
        val persisted = WindowsPrintSettings.loadForFirm(context, firmSettings, firmKey)
        if (printSettings == null) return persisted
        return if (printSettings.updatedAt >= persisted.updatedAt && printSettings.updatedAt > 0L) {
            printSettings
        } else if (persisted.updatedAt > printSettings.updatedAt) {
            persisted
        } else {
            printSettings
        }
    }

    fun buildDocumentPlan(
        companyName: String,
        companyGstin: String,
        docTitle: String,
        voucher: VoucherEntity,
        lineItems: List<VoucherLineItemEntity>,
        primaryBank: BankAccountEntity? = null,
        termsText: String = WindowsPrintSettings.DEFAULT_TERMS_TEXT,
        meta: InvoicePartyMeta = InvoicePartyMeta(),
        printSettings: WindowsPrintSettings = WindowsPrintSettings(),
        context: Context? = null,
        firmSettings: FirmSettingsEntity? = null,
        firmKey: String? = null,
        stockItems: List<StockItemEntity> = emptyList()
    ): InvoiceDocumentPlan {
        val resolvedKey = firmKey?.takeIf { it.isNotBlank() }
            ?: firmSettings?.firmKey?.takeIf { it.isNotBlank() }
            ?: "default"
        val locks = if (context != null) {
            WindowsPrintSettings.loadMasterColumnLocks(context, firmSettings, resolvedKey)
        } else {
            PrintColumnMasterLocks()
        }
        val txnJson = if (context != null) {
            if (firmSettings != null) {
                com.example.ui.screens.settings.SettingsPrefsStore.loadMergedJson(
                    context,
                    "transaction_settings",
                    firmSettings,
                    "transactionSettings"
                )
            } else {
                com.example.ui.screens.settings.SettingsPrefsStore.loadJson(context, "transaction_settings", resolvedKey)
            }
        } else null
        val taxJson = if (context != null) {
            if (firmSettings != null) {
                com.example.ui.screens.settings.SettingsPrefsStore.loadMergedJson(
                    context,
                    "general_taxes_settings",
                    firmSettings,
                    "taxSettings"
                )
            } else {
                com.example.ui.screens.settings.SettingsPrefsStore.loadJson(context, "general_taxes_settings", resolvedKey)
            }
        } else null

        val printPartyGstin = txnJson?.optBoolean("printGstin", true) ?: true
        val printPartyPhone = txnJson?.optBoolean("printPartyPhone", true) ?: true
        val printBillingAddr = txnJson?.optBoolean("printBillingAddr", true) ?: true
        val printCreditDue = txnJson?.optBoolean("printCreditDue", true) ?: true
        val printTimeOnInvoice = txnJson?.optBoolean("printTimeOnInvoice", true) ?: true
        val printAmountOnChallan = when {
            taxJson == null -> true
            taxJson.has("printAmountOnChallan") -> taxJson.optBoolean("printAmountOnChallan", false)
            taxJson.has("challanInSaleRegister") -> taxJson.optBoolean("challanInSaleRegister", false)
            else -> true
        }

        val effectiveVoucher = voucher.copy(
            partyGstin = if (printPartyGstin) voucher.partyGstin else "",
            timeLabel = if (printTimeOnInvoice) voucher.timeLabel else ""
        )
        val effectiveMeta = meta.copy(
            partyAddress = if (printBillingAddr) meta.partyAddress else "",
            partyPhone = if (printPartyPhone) meta.partyPhone else "",
            partyPrevBalance = if (printCreditDue) meta.partyPrevBalance else null
        )
        val isChallanHideAmount = voucher.voucherType == com.example.data.VoucherType.DELIVERY_CHALLAN && !printAmountOnChallan
        val monetaryColKeys = setOf(
            "col_mrp", "col_rate", "col_disc_pct", "col_disc_amt", "col_taxable",
            "col_gst_rate", "col_cgst_pct", "col_cgst_amt", "col_sgst_pct", "col_sgst_amt",
            "col_igst_pct", "col_tax_total", "col_total"
        )
        val effectiveSettings = if (isChallanHideAmount) {
            printSettings.copy(
                displayTaxSummary = false,
                printAmountInWords = false,
                includeYouSavedBanner = false,
                showTotalMrpDiscount = false,
                columns = printSettings.columns.map { col ->
                    if (col.key in monetaryColKeys) col.copy(show = false) else col
                }
            )
        } else {
            printSettings
        }

        val byId = if (stockItems.isNotEmpty()) stockItems.associateBy { it.id } else emptyMap()
        val byName = if (stockItems.isNotEmpty()) stockItems.associateBy { it.name.trim().lowercase(Locale.US) } else emptyMap()
        return InvoiceDocumentPlanner.buildPlan(
            companyName = companyName,
            companyGstin = companyGstin,
            explicitDocTitle = docTitle,
            voucher = effectiveVoucher,
            lineItems = GodownSplitUtils.collapseSplitPrintLineItems(lineItems),
            primaryBank = primaryBank,
            termsText = termsText,
            meta = effectiveMeta,
            settings = effectiveSettings,
            masterLocks = locks,
            stockItemsById = byId,
            stockItemsByName = byName
        )
    }

    fun generateVoucherPdf(
        companyName: String,
        companyGstin: String,
        docTitle: String,
        voucher: VoucherEntity,
        lineItems: List<VoucherLineItemEntity>,
        output: OutputStream,
        primaryBank: BankAccountEntity? = null,
        termsText: String = WindowsPrintSettings.DEFAULT_TERMS_TEXT,
        meta: InvoicePartyMeta = InvoicePartyMeta(),
        printSettings: WindowsPrintSettings = WindowsPrintSettings(),
        context: Context? = null,
        firmSettings: FirmSettingsEntity? = null,
        firmKey: String? = null,
        stockItems: List<StockItemEntity> = emptyList()
    ) {
        val plan = buildDocumentPlan(
            companyName = companyName,
            companyGstin = companyGstin,
            docTitle = docTitle,
            voucher = voucher,
            lineItems = lineItems,
            primaryBank = primaryBank,
            termsText = termsText,
            meta = meta,
            printSettings = printSettings,
            context = context,
            firmSettings = firmSettings,
            firmKey = firmKey,
            stockItems = stockItems
        )
        val logoBmp = if (printSettings.printLogo) loadBitmapFromUriOrBase64(context, meta.logoUri) else null
        val sigBmp = loadBitmapFromUriOrBase64(context, printSettings.signatureImage ?: meta.signatureUri)
        val qrBmp = if (printSettings.showBankQr && primaryBank != null && primaryBank.upiId.isNotBlank()) {
            val qrPayAmt = voucher.remainingBalance.takeIf { it > 0.004 } ?: voucher.amount
            buildUpiQrBitmap(primaryBank.upiId, companyName, qrPayAmt, 140)
        } else null

        InvoiceTemplateRenderer.render(
            plan = plan,
            output = output,
            context = context,
            logoBitmap = logoBmp,
            signatureBitmap = sigBmp,
            upiQrBitmap = qrBmp
        )
    }

    /**
     * Renders actual PDF pages to Bitmaps using Android's native PdfRenderer
     * so users get a true WYSIWYG Preview of the generated PDF.
     */
    fun renderPdfPagesToBitmaps(pdfFile: File, maxPages: Int = 5): List<Bitmap> {
        if (!pdfFile.exists() || pdfFile.length() < 100) return emptyList()
        val bitmaps = mutableListOf<Bitmap>()
        runCatching {
            ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val count = min(renderer.pageCount, maxPages)
                    for (i in 0 until count) {
                        renderer.openPage(i).use { page ->
                            val scale = 2
                            val bmp = Bitmap.createBitmap(page.width * scale, page.height * scale, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmaps.add(bmp)
                        }
                    }
                }
            }
        }
        return bitmaps
    }

    fun generatePreviewPdfFile(
        context: Context,
        companyName: String,
        companyGstin: String,
        docTitle: String,
        voucher: VoucherEntity,
        lineItems: List<VoucherLineItemEntity>,
        primaryBank: BankAccountEntity? = null,
        termsText: String = WindowsPrintSettings.DEFAULT_TERMS_TEXT,
        meta: InvoicePartyMeta = InvoicePartyMeta(),
        printSettings: WindowsPrintSettings? = null,
        firmSettings: FirmSettingsEntity? = null,
        firmKey: String? = null,
        stockItems: List<StockItemEntity> = emptyList()
    ): File {
        val resolvedSettings = resolveSettingsForFirm(context, printSettings, firmSettings, firmKey)
        val dir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val resolvedDocNo = DateAndSeriesUtils.resolveDisplayDocNo(voucher)
        val safeDoc = resolvedDocNo.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "Preview" }
        val outFile = File(dir, "preview_${safeDoc}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { fos ->
            generateVoucherPdf(
                companyName = companyName,
                companyGstin = companyGstin,
                docTitle = docTitle,
                voucher = voucher,
                lineItems = lineItems,
                output = fos,
                primaryBank = primaryBank,
                termsText = termsText,
                meta = meta,
                printSettings = resolvedSettings,
                context = context,
                firmSettings = firmSettings,
                firmKey = firmKey,
                stockItems = stockItems
            )
            fos.flush()
        }
        return outFile
    }

    fun savePdfToDownloads(
        context: Context,
        companyName: String,
        companyGstin: String,
        docTitle: String,
        voucher: VoucherEntity,
        lineItems: List<VoucherLineItemEntity>,
        primaryBank: BankAccountEntity? = null,
        termsText: String = WindowsPrintSettings.DEFAULT_TERMS_TEXT,
        meta: InvoicePartyMeta = InvoicePartyMeta(),
        printSettings: WindowsPrintSettings? = null,
        firmSettings: FirmSettingsEntity? = null,
        firmKey: String? = null,
        stockItems: List<StockItemEntity> = emptyList()
    ): Result<String> = runCatching {
        val resolvedSettings = resolveSettingsForFirm(context, printSettings, firmSettings, firmKey)
        val resolvedDocNo = DateAndSeriesUtils.resolveDisplayDocNo(voucher)
        val safeDoc = resolvedDocNo.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "Invoice" }
        val fileName = "$safeDoc.pdf"

        val pdfBytes = ByteArrayOutputStream().use { baos ->
            generateVoucherPdf(
                companyName = companyName,
                companyGstin = companyGstin,
                docTitle = docTitle,
                voucher = voucher,
                lineItems = lineItems,
                output = baos,
                primaryBank = primaryBank,
                termsText = termsText,
                meta = meta,
                printSettings = resolvedSettings,
                context = context,
                firmSettings = firmSettings,
                firmKey = firmKey,
                stockItems = stockItems
            )
            baos.toByteArray()
        }
        require(pdfBytes.size > 100 && pdfBytes[0] == '%'.code.toByte() && pdfBytes[1] == 'P'.code.toByte()) {
            "Generated PDF buffer is invalid (${pdfBytes.size} bytes)"
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("MediaStore failed to create Downloads entry for $fileName")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(pdfBytes)
                    out.flush()
                } ?: throw IllegalStateException("Unable to open output stream for $fileName")
                val doneValues = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
                resolver.update(uri, doneValues, null, null)
                "Downloads/$fileName"
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
        } else {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            val outFile = File(dir, fileName)
            FileOutputStream(outFile).use { fos ->
                fos.write(pdfBytes)
                fos.flush()
            }
            outFile.absolutePath
        }
    }

    fun shareVoucherPdf(
        context: Context,
        companyName: String,
        companyGstin: String,
        docTitle: String,
        voucher: VoucherEntity,
        lineItems: List<VoucherLineItemEntity>,
        primaryBank: BankAccountEntity? = null,
        termsText: String = WindowsPrintSettings.DEFAULT_TERMS_TEXT,
        meta: InvoicePartyMeta = InvoicePartyMeta(),
        printSettings: WindowsPrintSettings? = null,
        firmSettings: FirmSettingsEntity? = null,
        firmKey: String? = null,
        stockItems: List<StockItemEntity> = emptyList()
    ): Result<Unit> = runCatching {
        val resolvedSettings = resolveSettingsForFirm(context, printSettings, firmSettings, firmKey)
        val resolvedTitle = resolvedSettings.resolveDocumentTitle(voucher.voucherType, voucher.isBillOfSupply).ifBlank { docTitle }
        val cacheDir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val resolvedDocNo = DateAndSeriesUtils.resolveDisplayDocNo(voucher)
        val safeDoc = resolvedDocNo.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "Invoice" }
        val pdfFile = File(cacheDir, "$safeDoc.pdf")
        FileOutputStream(pdfFile).use { fos ->
            generateVoucherPdf(
                companyName = companyName,
                companyGstin = companyGstin,
                docTitle = resolvedTitle,
                voucher = voucher,
                lineItems = lineItems,
                output = fos,
                primaryBank = primaryBank,
                termsText = termsText,
                meta = meta,
                printSettings = resolvedSettings,
                context = context,
                firmSettings = firmSettings,
                firmKey = firmKey,
                stockItems = stockItems
            )
            fos.flush()
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "$resolvedTitle $resolvedDocNo — $companyName")
            putExtra(
                Intent.EXTRA_TEXT,
                "$resolvedTitle $resolvedDocNo for ${voucher.partyName} — Total ₹${DecimalPlacesUtils.formatAmountRaw(voucher.amount, resolvedSettings.effectiveDecimalPlaces)}"
            )
            clipData = android.content.ClipData.newRawUri(pdfFile.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(shareIntent, "Share $resolvedTitle PDF")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        )
    }

    /**
     * Direct WhatsApp / WhatsApp Business PDF Attachment Sharing.
     * Targets `com.whatsapp` (or `com.whatsapp.w4b`) with the actual PDF URI via FileProvider
     * and optional recipient `jid` (`91XXXXXXXXXX@s.whatsapp.net`), falling back cleanly to
     * Android's share chooser if neither WhatsApp app is installed.
     */
    private fun buildWhatsAppCaptionForVoucher(
        context: Context,
        companyName: String,
        resolvedTitle: String,
        resolvedDocNo: String,
        voucher: VoucherEntity,
        lineItems: List<VoucherLineItemEntity>,
        primaryBank: BankAccountEntity?,
        decimalPlaces: Int,
        firmSettings: FirmSettingsEntity?,
        firmKey: String?
    ): String {
        val resolvedKey = firmKey?.takeIf { it.isNotBlank() }
            ?: firmSettings?.firmKey?.takeIf { it.isNotBlank() }
            ?: "default"
        val msgPrefs = if (firmSettings != null) {
            com.example.ui.screens.settings.SettingsPrefsStore.loadMergedJson(
                context = context,
                key = "transaction_messages_settings",
                firmSettings = firmSettings,
                extraSubKey = "txnMessages",
                legacyAltKey = "txn_messages_settings"
            )
        } else {
            com.example.ui.screens.settings.SettingsPrefsStore.loadJson(
                context,
                "transaction_messages_settings",
                resolvedKey
            )
        }
        val schemaKey = when (voucher.voucherType) {
            com.example.data.VoucherType.PURCHASE -> "tpl_Purchase Transaction #BX-PR-402"
            com.example.data.VoucherType.PAY_IN -> "tpl_Payment In #BX-RC-308"
            com.example.data.VoucherType.PAY_OUT -> "tpl_Payment Out #BX-PO-119"
            com.example.data.VoucherType.CREDIT_NOTE -> "tpl_Credit Note #BX-CN-604"
            else -> "tpl_Tax Invoice #BX-TX-901"
        }
        val customTpl = msgPrefs.optString(schemaKey, "").trim()
        val partyDisplay = voucher.partyName.ifBlank { "Customer" }
        val grandTotalStr = DecimalPlacesUtils.formatAmountRaw(voucher.amount, decimalPlaces)
        val balanceDueVal = if (voucher.remainingBalance > 0.004) voucher.remainingBalance else 0.0
        val balanceDueStr = DecimalPlacesUtils.formatAmountRaw(balanceDueVal, decimalPlaces)
        val dateStr = voucher.dateLabel.ifBlank { voucher.isoDate }
        val upiId = primaryBank?.upiId?.trim().orEmpty()
        val upiLink = if (upiId.isNotBlank()) {
            "upi://pay?pa=$upiId&pn=${URLEncoder.encode(companyName.ifBlank { "Merchant" }, "UTF-8")}&am=${String.format(Locale.US, "%.2f", voucher.amount)}&cu=INR"
        } else ""

        val baseCaption = if (customTpl.isNotBlank()) {
            customTpl
                .replace("{PartyName}", partyDisplay)
                .replace("{party_name}", partyDisplay)
                .replace("{InvoiceNo}", resolvedDocNo)
                .replace("{doc_no}", resolvedDocNo)
                .replace("{InvoiceDate}", dateStr)
                .replace("{GrandTotal}", grandTotalStr)
                .replace("{net_amount}", grandTotalStr)
                .replace("{BalanceDue}", balanceDueStr)
                .replace("{balance_due}", balanceDueStr)
                .replace("{FirmName}", companyName)
                .replace("{DueDate}", dateStr)
                .replace("{InvoiceLink}", "")
                .replace("{UPIPayLink}", upiLink)
                .trim()
        } else {
            "$resolvedTitle $resolvedDocNo\nParty: $partyDisplay\nTotal: $grandTotalStr\n— $companyName"
        }

        val sb = StringBuilder(baseCaption)
        if (msgPrefs.optBoolean("includeItemSummary", false) && lineItems.isNotEmpty()) {
            val previewItems = lineItems.take(3).joinToString(", ") { "${it.itemName} x${it.qty.toInt()}" }
            sb.append("\nItems: ").append(previewItems)
            if (lineItems.size > 3) sb.append(" (+${lineItems.size - 3} more)")
        }
        if (msgPrefs.optBoolean("includeUpiQr", false) && upiLink.isNotBlank() && !sb.contains("upi://pay")) {
            sb.append("\nPay via UPI: ").append(upiLink)
        }
        return sb.toString()
    }

    fun shareVoucherOnWhatsApp(
        context: Context,
        companyName: String,
        companyGstin: String,
        docTitle: String,
        voucher: VoucherEntity,
        lineItems: List<VoucherLineItemEntity>,
        recipientPhone: String = "",
        primaryBank: BankAccountEntity? = null,
        termsText: String = WindowsPrintSettings.DEFAULT_TERMS_TEXT,
        meta: InvoicePartyMeta = InvoicePartyMeta(),
        printSettings: WindowsPrintSettings? = null,
        firmSettings: FirmSettingsEntity? = null,
        firmKey: String? = null,
        stockItems: List<StockItemEntity> = emptyList()
    ): Result<Unit> = runCatching {
        val resolvedSettings = resolveSettingsForFirm(context, printSettings, firmSettings, firmKey)
        val resolvedTitle = resolvedSettings.resolveDocumentTitle(voucher.voucherType, voucher.isBillOfSupply).ifBlank { docTitle }
        val cacheDir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val resolvedDocNo = DateAndSeriesUtils.resolveDisplayDocNo(voucher)
        val safeDoc = resolvedDocNo.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "Invoice" }
        val pdfFile = File(cacheDir, "$safeDoc.pdf")
        FileOutputStream(pdfFile).use { fos ->
            generateVoucherPdf(
                companyName = companyName,
                companyGstin = companyGstin,
                docTitle = resolvedTitle,
                voucher = voucher,
                lineItems = lineItems,
                output = fos,
                primaryBank = primaryBank,
                termsText = termsText,
                meta = meta,
                printSettings = resolvedSettings,
                context = context,
                firmSettings = firmSettings,
                firmKey = firmKey,
                stockItems = stockItems
            )
            fos.flush()
        }
        val caption = buildWhatsAppCaptionForVoucher(
            context = context,
            companyName = companyName,
            resolvedTitle = resolvedTitle,
            resolvedDocNo = resolvedDocNo,
            voucher = voucher,
            lineItems = lineItems,
            primaryBank = primaryBank,
            decimalPlaces = resolvedSettings.effectiveDecimalPlaces,
            firmSettings = firmSettings,
            firmKey = firmKey
        )

        WhatsAppShareHelper.sharePdfFileOnWhatsApp(
            context = context,
            pdfFile = pdfFile,
            recipientPhone = recipientPhone,
            caption = caption,
            chooserTitle = "Share $resolvedTitle PDF via WhatsApp"
        ).getOrThrow()
        Unit
    }

    fun shareVoucherOnWhatsAppWithResult(
        context: Context,
        companyName: String,
        companyGstin: String,
        docTitle: String,
        voucher: VoucherEntity,
        lineItems: List<VoucherLineItemEntity>,
        recipientPhone: String = "",
        primaryBank: BankAccountEntity? = null,
        termsText: String = WindowsPrintSettings.DEFAULT_TERMS_TEXT,
        meta: InvoicePartyMeta = InvoicePartyMeta(),
        printSettings: WindowsPrintSettings? = null,
        firmSettings: FirmSettingsEntity? = null,
        firmKey: String? = null,
        stockItems: List<StockItemEntity> = emptyList()
    ): Result<WhatsAppLaunchResult> = runCatching {
        val resolvedSettings = resolveSettingsForFirm(context, printSettings, firmSettings, firmKey)
        val resolvedTitle = resolvedSettings.resolveDocumentTitle(voucher.voucherType, voucher.isBillOfSupply).ifBlank { docTitle }
        val cacheDir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val resolvedDocNo = DateAndSeriesUtils.resolveDisplayDocNo(voucher)
        val safeDoc = resolvedDocNo.replace(Regex("[^A-Za-z0-9._-]"), "_").ifBlank { "Invoice" }
        val pdfFile = File(cacheDir, "$safeDoc.pdf")
        FileOutputStream(pdfFile).use { fos ->
            generateVoucherPdf(
                companyName = companyName,
                companyGstin = companyGstin,
                docTitle = resolvedTitle,
                voucher = voucher,
                lineItems = lineItems,
                output = fos,
                primaryBank = primaryBank,
                termsText = termsText,
                meta = meta,
                printSettings = resolvedSettings,
                context = context,
                firmSettings = firmSettings,
                firmKey = firmKey,
                stockItems = stockItems
            )
            fos.flush()
        }
        val caption = buildWhatsAppCaptionForVoucher(
            context = context,
            companyName = companyName,
            resolvedTitle = resolvedTitle,
            resolvedDocNo = resolvedDocNo,
            voucher = voucher,
            lineItems = lineItems,
            primaryBank = primaryBank,
            decimalPlaces = resolvedSettings.effectiveDecimalPlaces,
            firmSettings = firmSettings,
            firmKey = firmKey
        )

        WhatsAppShareHelper.sharePdfFileOnWhatsApp(
            context = context,
            pdfFile = pdfFile,
            recipientPhone = recipientPhone,
            caption = caption,
            chooserTitle = "Share $resolvedTitle PDF via WhatsApp"
        ).getOrThrow()
    }

    fun printVoucher(
        context: Context,
        companyName: String,
        companyGstin: String,
        docTitle: String,
        voucher: VoucherEntity,
        lineItems: List<VoucherLineItemEntity>,
        primaryBank: BankAccountEntity? = null,
        termsText: String = WindowsPrintSettings.DEFAULT_TERMS_TEXT,
        meta: InvoicePartyMeta = InvoicePartyMeta(),
        printSettings: WindowsPrintSettings? = null,
        firmSettings: FirmSettingsEntity? = null,
        firmKey: String? = null,
        stockItems: List<StockItemEntity> = emptyList()
    ): Result<Unit> = runCatching {
        val resolvedSettings = resolveSettingsForFirm(context, printSettings, firmSettings, firmKey)
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: throw IllegalStateException("Android PrintManager unavailable")
        val resolvedDocNo = DateAndSeriesUtils.resolveDisplayDocNo(voucher)
        val jobName = "BUILDxGST_$resolvedDocNo"
        val attrs = InvoiceDocumentPlanner.buildPrintAttributes(resolvedSettings)

        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("$resolvedDocNo.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileOutputStream(destination.fileDescriptor).use { out ->
                        generateVoucherPdf(
                            companyName = companyName,
                            companyGstin = companyGstin,
                            docTitle = docTitle,
                            voucher = voucher,
                            lineItems = lineItems,
                            output = out,
                            primaryBank = primaryBank,
                            termsText = termsText,
                            meta = meta,
                            printSettings = resolvedSettings,
                            context = context,
                            firmSettings = firmSettings,
                            firmKey = firmKey,
                            stockItems = stockItems
                        )
                        out.flush()
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, attrs)
    }
}
