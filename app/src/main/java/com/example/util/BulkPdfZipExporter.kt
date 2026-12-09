package com.example.util

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.BankAccountEntity
import com.example.data.FirmSettingsEntity
import com.example.data.PartyEntity
import com.example.data.SalesDocMode
import com.example.data.StockItemEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherLineItemEntity
import com.example.domain.DateAndSeriesUtils
import com.example.viewmodel.CompanyProfile
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * Streams one authentic GST PDF per matching Purchase Bill or Sale Invoice
 * into a single verified ZIP archive saved directly to the Android Downloads folder.
 *
 * Designed for large datasets (100+ bills): generates and writes one PDF at a time
 * into a staged temp ZIP file, validates ZIP integrity, streams to MediaStore.Downloads,
 * and cleans up all temporary files in `finally`.
 */
object BulkPdfZipExporter {

    data class BulkPdfBillInput(
        val voucher: VoucherEntity,
        val party: PartyEntity?,
        val lineItems: List<VoucherLineItemEntity>
    )

    data class BulkPdfZipExportResult(
        val zipFileName: String,
        val savedDisplayPath: String,
        val contentUri: Uri?,
        val localFilePath: String?,
        val pdfCount: Int,
        val entryNames: List<String>,
        val zipSizeBytes: Long
    )

    /** Builds descriptive ZIP filename e.g. `BUILDxGST_Purchase_Bills_20261205.zip`. */
    fun buildZipFileName(
        docMode: SalesDocMode,
        exportDate: Date = Date(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val dateStamp = SimpleDateFormat("yyyyMMdd", Locale.US).apply {
            this.timeZone = timeZone
        }.format(exportDate)
        val prefix = when (docMode) {
            SalesDocMode.PURCHASE -> "BUILDxGST_Purchase_Bills"
            SalesDocMode.SALE -> "BUILDxGST_Sale_Bills"
            else -> "BUILDxGST_${docMode.docPlural.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_')}"
        }
        return "${prefix}_${dateStamp}.zip"
    }

    /** Preserves original document numbers (e.g. `PB-0001.pdf`) while ensuring ZIP-safe unique filenames. */
    fun buildUniquePdfEntryName(
        voucherNumber: String,
        fallbackPrefix: String,
        index: Int,
        usedLowerNames: MutableSet<String>
    ): String {
        val cleaned = voucherNumber
            .trim()
            .replace(Regex("[/\\\\:*?\"<>|\\p{Cntrl}]+"), "_")
            .trim('_', '.', ' ')
            .ifBlank { "${fallbackPrefix}_${index + 1}" }
        val base = cleaned.removeSuffix(".pdf").removeSuffix(".PDF")
        var candidate = "$base.pdf"
        var suffix = 2
        while (!usedLowerNames.add(candidate.lowercase(Locale.US))) {
            candidate = "${base}_${suffix}.pdf"
            suffix++
        }
        return candidate
    }

    fun exportBillsToDownloadsZip(
        context: Context,
        docMode: SalesDocMode,
        companyName: String,
        companyProfile: CompanyProfile?,
        primaryBank: BankAccountEntity?,
        items: List<BulkPdfBillInput>,
        printSettings: WindowsPrintSettings? = null,
        firmSettings: FirmSettingsEntity? = null,
        stockItems: List<StockItemEntity> = emptyList(),
        exportDate: Date = Date(),
        timeZone: TimeZone = TimeZone.getDefault(),
        overrideDownloadsDir: File? = null,
        pdfGenerator: ((
            companyName: String,
            companyGstin: String,
            docTitle: String,
            voucher: VoucherEntity,
            lineItems: List<VoucherLineItemEntity>,
            output: java.io.OutputStream,
            primaryBank: BankAccountEntity?,
            meta: InvoicePdfPrinter.InvoicePartyMeta,
            printSettings: WindowsPrintSettings,
            context: Context
        ) -> Unit)? = null,
        onProgress: (completed: Int, total: Int, currentVoucherNumber: String) -> Unit = { _, _, _ -> }
    ): Result<BulkPdfZipExportResult> = runCatching {
        val deduplicated = items.distinctBy { it.voucher.id }
        require(deduplicated.isNotEmpty()) {
            "No matching ${docMode.docPlural.lowercase(Locale.US)} to export."
        }

        val resolvedSettings = printSettings ?: WindowsPrintSettings.loadForFirm(context, firmSettings)
        val resolvedCompanyGstin = companyProfile?.gstin.orEmpty()
        val companyAddressSummary = listOfNotNull(
            companyProfile?.fullAddress?.takeIf { it.isNotBlank() },
            companyProfile?.city?.takeIf { it.isNotBlank() },
            companyProfile?.pincode?.takeIf { it.isNotBlank() }
        ).joinToString(", ")
        val companyPanSummary = companyProfile?.pan?.takeIf { it.isNotBlank() }
            ?: resolvedCompanyGstin.takeIf { it.length >= 12 }?.substring(2, 12).orEmpty()
        val docTitle = docMode.docSingular.uppercase(Locale.US)
        val fallbackPrefix = if (docMode.isPurchase) "PB" else "INV"

        val tempDir = File(context.cacheDir, "bulk_pdf_zip_tmp").apply { mkdirs() }
        val tempZipFile = File(tempDir, "staging_${UUID.randomUUID()}.zip")
        val entryNames = ArrayList<String>(deduplicated.size)
        val usedLowerNames = HashSet<String>(deduplicated.size * 2)

        try {
            val total = deduplicated.size
            ZipOutputStream(BufferedOutputStream(FileOutputStream(tempZipFile), 32 * 1024)).use { zos ->
                deduplicated.forEachIndexed { idx, input ->
                    val voucher = input.voucher
                    val party = input.party
                    val pdfMeta = InvoicePdfPrinter.InvoicePartyMeta(
                        companyAddress = companyAddressSummary,
                        companyPhone = companyProfile?.phone.orEmpty(),
                        companyEmail = companyProfile?.email.orEmpty(),
                        companyPan = companyPanSummary,
                        companyState = companyProfile?.state.orEmpty(),
                        partyAddress = party?.billingAddress?.ifBlank { party.area }.orEmpty(),
                        partyPhone = party?.phone.orEmpty(),
                        partyState = party?.state.orEmpty(),
                        logoUri = companyProfile?.logoUri.orEmpty(),
                        signatureUri = companyProfile?.signatureUri.orEmpty()
                    )

                    // Generate one PDF at a time and flush immediately into ZIP stream
                    val pdfBytes = ByteArrayOutputStream(16 * 1024).use { baos ->
                        if (pdfGenerator != null) {
                            pdfGenerator(
                                companyName,
                                resolvedCompanyGstin,
                                docTitle,
                                voucher,
                                input.lineItems,
                                baos,
                                primaryBank,
                                pdfMeta,
                                resolvedSettings,
                                context
                            )
                        } else {
                            InvoicePdfPrinter.generateVoucherPdf(
                                companyName = companyName,
                                companyGstin = resolvedCompanyGstin,
                                docTitle = docTitle,
                                voucher = voucher,
                                lineItems = input.lineItems,
                                output = baos,
                                primaryBank = primaryBank,
                                meta = pdfMeta,
                                printSettings = resolvedSettings,
                                context = context,
                                firmSettings = firmSettings,
                                stockItems = stockItems
                            )
                        }
                        baos.toByteArray()
                    }

                    val displayDocNo = DateAndSeriesUtils.resolveDisplayDocNo(voucher)
                    require(
                        pdfBytes.size > 100 &&
                            pdfBytes[0] == '%'.code.toByte() &&
                            pdfBytes[1] == 'P'.code.toByte() &&
                            pdfBytes[2] == 'D'.code.toByte() &&
                            pdfBytes[3] == 'F'.code.toByte()
                    ) {
                        "Invalid PDF generated for $displayDocNo (${pdfBytes.size} bytes)"
                    }

                    val entryName = buildUniquePdfEntryName(
                        voucherNumber = displayDocNo,
                        fallbackPrefix = fallbackPrefix,
                        index = idx,
                        usedLowerNames = usedLowerNames
                    )
                    zos.putNextEntry(ZipEntry(entryName))
                    zos.write(pdfBytes)
                    zos.closeEntry()
                    zos.flush()

                    entryNames.add(entryName)
                    onProgress(idx + 1, total, displayDocNo)
                }
            }

            // Verify staged ZIP archive integrity before committing to Android Downloads
            require(tempZipFile.exists() && tempZipFile.length() > 0L) {
                "Generated ZIP archive is empty."
            }
            ZipFile(tempZipFile).use { verifyZip ->
                val actualCount = verifyZip.size()
                require(actualCount == deduplicated.size) {
                    "ZIP verification failed: expected ${deduplicated.size} PDFs, found $actualCount."
                }
            }

            val zipFileName = buildZipFileName(docMode, exportDate, timeZone)
            val zipSize = tempZipFile.length()

            val (savedDisplayPath, contentUri, localFilePath) = persistZipToDownloads(
                context = context,
                zipFileName = zipFileName,
                stagedZipFile = tempZipFile,
                overrideDownloadsDir = overrideDownloadsDir
            )

            BulkPdfZipExportResult(
                zipFileName = zipFileName,
                savedDisplayPath = savedDisplayPath,
                contentUri = contentUri,
                localFilePath = localFilePath,
                pdfCount = entryNames.size,
                entryNames = entryNames,
                zipSizeBytes = zipSize
            )
        } finally {
            runCatching { if (tempZipFile.exists()) tempZipFile.delete() }
            runCatching {
                if (tempDir.exists() && tempDir.listFiles().isNullOrEmpty()) {
                    tempDir.delete()
                }
            }
        }
    }

    private fun persistZipToDownloads(
        context: Context,
        zipFileName: String,
        stagedZipFile: File,
        overrideDownloadsDir: File?
    ): Triple<String, Uri?, String?> {
        if (overrideDownloadsDir != null) {
            overrideDownloadsDir.mkdirs()
            val target = resolveUniqueFile(overrideDownloadsDir, zipFileName)
            FileInputStream(stagedZipFile).use { input ->
                FileOutputStream(target).use { output ->
                    input.copyTo(output, bufferSize = 32 * 1024)
                    output.flush()
                }
            }
            return Triple("Downloads/${target.name}", null, target.absolutePath)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, zipFileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/zip")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("MediaStore failed to create Downloads entry for $zipFileName")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(stagedZipFile).use { input ->
                        input.copyTo(out, bufferSize = 32 * 1024)
                        out.flush()
                    }
                } ?: throw IllegalStateException("Unable to open Downloads output stream for $zipFileName")

                val finalized = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(uri, finalized, null, null)
                return Triple("Downloads/$zipFileName", uri, null)
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
        }

        @Suppress("DEPRECATION")
        val legacyDownloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val targetDir = if (legacyDownloads != null && (legacyDownloads.exists() || legacyDownloads.mkdirs()) && legacyDownloads.canWrite()) {
            legacyDownloads
        } else {
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        }
        targetDir.mkdirs()
        val target = resolveUniqueFile(targetDir, zipFileName)
        FileInputStream(stagedZipFile).use { input ->
            FileOutputStream(target).use { output ->
                input.copyTo(output, bufferSize = 32 * 1024)
                output.flush()
            }
        }
        return Triple("Downloads/${target.name}", null, target.absolutePath)
    }

    private fun resolveUniqueFile(dir: File, desiredName: String): File {
        val base = desiredName.removeSuffix(".zip")
        var candidate = File(dir, desiredName)
        var counter = 2
        while (candidate.exists()) {
            candidate = File(dir, "${base}_${counter}.zip")
            counter++
        }
        return candidate
    }
}
