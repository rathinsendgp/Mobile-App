package com.example.util.reports

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.pdf.PdfDocument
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
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

/**
 * Unified PDF Export, Save to Downloads, System Print (matching Portrait/Landscape orientation),
 * and PDF Share Engine for all Windows-parity Transaction Reports & Profit/P&L Statements.
 */
object TransactionReportPdfEngine {

    fun writeDocumentToStream(
        context: Context?,
        document: WindowsTransactionReportDocument,
        output: OutputStream
    ) {
        val pdf = PdfDocument()
        val palette = ReportPdfPalette(context)
        try {
            when (document) {
                is SalesPurchaseReportDoc ->
                    TransactionReportLandscapePdfRenderer.renderSalesOrPurchase(document, pdf, palette)
                is DayBookReportDoc ->
                    TransactionReportLandscapePdfRenderer.renderDayBook(document, pdf, palette)
                is BillWiseProfitReportDoc ->
                    TransactionReportLandscapePdfRenderer.renderBillWiseProfit(document, pdf, palette)
                is ProfitAndLossReportDoc ->
                    TransactionReportPortraitPdfRenderer.renderProfitAndLoss(document, pdf, palette)
                is BalanceSheetReportDoc ->
                    TransactionReportPortraitPdfRenderer.renderBalanceSheet(document, pdf, palette)
                is PartyStatementReportDoc ->
                    PartyReportStatementAndPnlPdfRenderer.renderPartyStatement(document, pdf, palette)
                is PartyWisePnlReportDoc ->
                    PartyReportStatementAndPnlPdfRenderer.renderPartyWisePnl(document, pdf, palette)
                is PartyReportByItemDoc ->
                    PartyReportItemAndSummaryPdfRenderer.renderPartyReportByItem(document, pdf, palette)
                is SalePurchaseByPartyDoc ->
                    PartyReportItemAndSummaryPdfRenderer.renderSalePurchaseByParty(document, pdf, palette)
                is SalePurchaseByPartyGroupDoc ->
                    PartyReportItemAndSummaryPdfRenderer.renderSalePurchaseByPartyGroup(document, pdf, palette)
                is StockSummaryReportDoc ->
                    ItemStockReportPdfRendererPart1.renderStockSummary(document, pdf, palette)
                is StockDetailLedgerReportDoc ->
                    ItemStockReportPdfRendererPart1.renderStockDetailLedger(document, pdf, palette)
                is LowStockSummaryReportDoc ->
                    ItemStockReportPdfRendererPart1.renderLowStockSummary(document, pdf, palette)
                is StockSummaryByCategoryReportDoc ->
                    ItemStockReportPdfRendererPart1.renderStockSummaryByCategory(document, pdf, palette)
                is SalePurchaseByCategoryReportDoc ->
                    ItemStockReportPdfRendererPart1.renderSalePurchaseByCategory(document, pdf, palette)
                is ItemWisePnlReportDoc ->
                    ItemStockReportPdfRendererPart2.renderItemWisePnl(document, pdf, palette)
                is CategoryWisePnlReportDoc ->
                    ItemStockReportPdfRendererPart2.renderCategoryWisePnl(document, pdf, palette)
                is ItemReportByPartyReportDoc ->
                    ItemStockReportPdfRendererPart2.renderItemReportByParty(document, pdf, palette)
                is ItemWiseDiscountReportDoc ->
                    ItemStockReportPdfRendererPart2.renderItemWiseDiscount(document, pdf, palette)
                is GenericWindowsReportDoc ->
                    TransactionReportLandscapePdfRenderer.renderGenericStyled(document, pdf, palette)
            }
            pdf.writeTo(output)
            output.flush()
        } finally {
            pdf.close()
        }
    }

    fun saveDocumentToDownloads(
        context: Context,
        document: WindowsTransactionReportDocument,
        fileBaseNameOverride: String? = null
    ): Result<String> = runCatching {
        val baos = ByteArrayOutputStream()
        writeDocumentToStream(context, document, baos)
        val pdfBytes = baos.toByteArray()
        val rawBase = (fileBaseNameOverride ?: document.fileBaseName)
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "BuildX_Report" }
        val fileName = if (rawBase.endsWith(".pdf", true)) rawBase else "$rawBase.pdf"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Unable to create Downloads entry for $fileName")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(pdfBytes)
                    out.flush()
                } ?: throw IllegalStateException("Unable to open output stream for $fileName")
                resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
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

    fun printDocument(
        context: Context,
        document: WindowsTransactionReportDocument
    ): Result<Unit> = runCatching {
        val pm = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: throw IllegalStateException("Print service unavailable")
        val mediaSize = if (document.isLandscape) {
            PrintAttributes.MediaSize.ISO_A4.asLandscape()
        } else {
            PrintAttributes.MediaSize.ISO_A4
        }
        val safeFile = "${document.fileBaseName.replace(Regex("[^A-Za-z0-9._-]"), "_")}.pdf"
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(safeFile)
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
                    FileOutputStream(destination.fileDescriptor).use { os ->
                        writeDocumentToStream(context, document, os)
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        pm.print(
            "BUILDxGST ${document.documentTitle}",
            adapter,
            PrintAttributes.Builder().setMediaSize(mediaSize).build()
        )
    }

    fun shareDocumentPdf(
        context: Context,
        document: WindowsTransactionReportDocument,
        fileBaseNameOverride: String? = null,
        extraCaption: String = ""
    ): Result<Unit> = runCatching {
        val cacheDir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val rawBase = (fileBaseNameOverride ?: document.fileBaseName)
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "BuildX_Report" }
        val fileName = if (rawBase.endsWith(".pdf", true)) rawBase else "$rawBase.pdf"
        val pdfFile = File(cacheDir, fileName)
        FileOutputStream(pdfFile).use { fos ->
            writeDocumentToStream(context, document, fos)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val caption = extraCaption.ifBlank { "${document.documentTitle} — ${document.company.name}" }
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${document.documentTitle} — ${document.company.name}")
            putExtra(Intent.EXTRA_TEXT, caption)
            clipData = android.content.ClipData.newRawUri(fileName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(shareIntent, "Share ${document.documentTitle} PDF")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        )
    }

    fun shareDocumentPdfOnWhatsApp(
        context: Context,
        document: WindowsTransactionReportDocument,
        recipientPhone: String = "",
        fileBaseNameOverride: String? = null,
        extraCaption: String = ""
    ): Result<com.example.util.WhatsAppLaunchResult> = runCatching {
        val cacheDir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val rawBase = (fileBaseNameOverride ?: document.fileBaseName)
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "BuildX_Report" }
        val fileName = if (rawBase.endsWith(".pdf", true)) rawBase else "$rawBase.pdf"
        val pdfFile = File(cacheDir, fileName)
        FileOutputStream(pdfFile).use { fos ->
            writeDocumentToStream(context, document, fos)
        }
        val caption = extraCaption.ifBlank { "${document.documentTitle} — ${document.company.name}" }
        com.example.util.WhatsAppShareHelper.sharePdfFileOnWhatsApp(
            context = context,
            pdfFile = pdfFile,
            recipientPhone = recipientPhone,
            caption = caption,
            chooserTitle = "Share ${document.documentTitle} PDF via WhatsApp"
        ).getOrThrow()
    }
}
