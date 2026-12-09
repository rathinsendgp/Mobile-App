package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.compose.material.icons.rounded.WarningAmber
import com.example.data.StockItemEntity
import com.example.data.VoucherEntity
import com.example.ui.theme.Primary
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateMuted
import com.example.util.BillItemMatchSource
import com.example.util.BillScanAliasStore
import com.example.util.OfflineBillOcrEngine
import com.example.util.OfflineBillParser
import com.example.util.ParsedBillDocument
import com.example.util.ProductSpecGuard
import com.example.util.RowMathDiscrepancy
import com.example.util.ScannedBillItem
import com.example.util.SpecConflict
import com.example.viewmodel.formatInr
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private val ScannerEmeraldBg = Color(0xFFECFDF5)
private val ScannerEmeraldBorder = Color(0xFFA7F3D0)
private val ScannerEmeraldText = Color(0xFF047857)
private val ScannerAmberBg = Color(0xFFFFFBEB)
private val ScannerAmberBorder = Color(0xFFFDE68A)
private val ScannerAmberText = Color(0xFFB45309)
private val ScannerBlueBg = Color(0xFFEFF6FF)
private val ScannerBlueBorder = Color(0xFFBFDBFE)
private val ScannerSurface = Color(0xFFF8FAFC)
private val ScannerDivider = Color(0xFFE2E8F0)
private val ScannerSlateDark = Color(0xFF0F172A)
private val ScannerSlateMid = Color(0xFF475569)
private val ScannerRose = Color(0xFFE11D48)
private val ScannerRoseBg = Color(0xFFFFF1F2)
private val ScannerRoseBorder = Color(0xFFFECDD3)

private val ScannerIndigoBg = Color(0xFFEEF2FF)
private val ScannerIndigoBorder = Color(0xFFC7D2FE)
private val ScannerIndigoText = Color(0xFF4338CA)

private val GST_SLAB_OPTIONS = listOf(0, 3, 5, 12, 18, 28)

private data class EditableScanRow(
    val id: Long,
    val rawDetectedName: String,
    val name: String,
    val hsnCode: String,
    val unit: String,
    val qtyText: String,
    val rateText: String,
    val scannedUnitPrice: Double = 0.0,
    val detectedMrp: Double = 0.0,
    val lineTotalHint: Double = 0.0,
    val discountText: String,
    val gstPercent: Int,
    val hasExplicitGst: Boolean = false,
    val matchedStockItem: StockItemEntity?,
    val conflictCandidateItem: StockItemEntity? = null,
    val specConflicts: List<SpecConflict> = emptyList(),
    val specConflictConfirmed: Boolean = false,
    val mathDiscrepancyConfirmed: Boolean = false,
    val wasUserEdited: Boolean = false,
    val matchScore: Double,
    val matchSource: BillItemMatchSource = BillItemMatchSource.NONE,
    val usingInventoryPrice: Boolean = false,
    val isTaxInclusive: Boolean = false,
    val isSelected: Boolean,
    val createInInventory: Boolean
) {
    val parsedQty: Double get() = OfflineBillParser.parseFlexibleDouble(qtyText)?.coerceAtLeast(0.01) ?: 1.0
    val parsedRate: Double get() = OfflineBillParser.parseFlexibleDouble(rateText)?.coerceAtLeast(0.0) ?: 0.0
    val parsedDisc: Double get() = OfflineBillParser.parseFlexibleDouble(discountText)?.coerceIn(0.0, 99.0) ?: 0.0
    val grossAmount: Double get() = parsedQty * parsedRate
    val discountAmount: Double get() = grossAmount * (parsedDisc / 100.0)
    val netAfterDiscount: Double get() = (grossAmount - discountAmount).coerceAtLeast(0.0)
    val taxableAmount: Double
        get() = if (isTaxInclusive && gstPercent > 0) {
            netAfterDiscount / (1.0 + gstPercent / 100.0)
        } else {
            netAfterDiscount
        }
    val gstAmount: Double
        get() = if (isTaxInclusive && gstPercent > 0) {
            netAfterDiscount - taxableAmount
        } else {
            taxableAmount * (gstPercent / 100.0)
        }
    val lineTotal: Double get() = taxableAmount + gstAmount
    val mathDiscrepancy: RowMathDiscrepancy?
        get() = OfflineBillParser.checkRowMathDiscrepancy(taxableAmount, lineTotal, lineTotalHint)
    val hasUnresolvedSpecConflict: Boolean
        get() = specConflicts.isNotEmpty() && !specConflictConfirmed
    val hasUnresolvedMatch: Boolean
        get() = matchedStockItem == null && !createInInventory
    val hasUnresolvedMath: Boolean
        get() = mathDiscrepancy != null && !mathDiscrepancyConfirmed
}

/**
 * Strictly keeps Purchase Rate and Sale Rate separate (never falls back across rate types).
 */
private fun resolveInventoryUnitPrice(stock: StockItemEntity?, isPurchase: Boolean): Double {
    if (stock == null) return 0.0
    return if (isPurchase) stock.purchasePrice else stock.salePrice
}

/**
 * Complete 100% Free & 100% Offline Bill Scanner Controller for Sale & Purchase Vouchers.
 * Supports:
 * 1) Camera capture (TakePicture + runtime CAMERA permission)
 * 2) Gallery photo (zero-permission Android Photo Picker)
 * 3) PDF invoice upload (zero-permission SAF OpenDocument -> offline PDFBox text + PdfRenderer OCR fallback)
 * 4) Strict Attribute & Spec Mismatch Guard, Per-Firm & Per-Supplier Self-Learning,
 *    Row + Bill Math Cross-Validation, Duplicate Invoice Alert, and Rules Export/Import.
 */
@Composable
fun BillScannerController(
    showSourcePicker: Boolean,
    onDismissSourcePicker: () -> Unit,
    stockItems: List<StockItemEntity>,
    isPurchase: Boolean,
    isInterState: Boolean = false,
    firmKey: String = "local_0",
    supplierKey: String = "",
    supplierName: String = "",
    existingVouchers: List<VoucherEntity> = emptyList(),
    excludeVoucherId: Long? = null,
    onDetectedInvoiceNumber: ((String) -> Unit)? = null,
    onCreateNewProduct: ((name: String, hsnCode: String, unit: String, rate: Double, gstRate: Int) -> Unit)? = null,
    onConfirmItems: (List<SaleLineItem>) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var internalShowSourcePicker by remember { mutableStateOf(false) }
    var isScanning by remember { mutableStateOf(false) }
    var scanningStatus by remember { mutableStateOf("Initializing offline scanner...") }
    var showReviewModal by remember { mutableStateOf(false) }
    var showRulesManager by remember { mutableStateOf(false) }
    var scanSourceLabel by remember { mutableStateOf("Offline OCR") }
    var extractedRawText by remember { mutableStateOf("") }
    var parsedDocMeta by remember { mutableStateOf(ParsedBillDocument(emptyList())) }
    var learnedAliasCount by remember(firmKey) {
        mutableStateOf(BillScanAliasStore.getAliasCount(context, firmKey))
    }
    val reviewRows = remember { mutableStateListOf<EditableScanRow>() }

    var pendingPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var pendingPhotoFile by remember { mutableStateOf<File?>(null) }

    fun populateReviewRows(doc: ParsedBillDocument) {
        parsedDocMeta = doc
        reviewRows.clear()
        doc.items.forEach { scanned ->
            val matched = scanned.matchedStockItem
            val displayName = matched?.name ?: scanned.detectedName
            val invPrice = resolveInventoryUnitPrice(matched, isPurchase)
            // Always default to Scanned Bill Unit Price when detected (> 0); fallback to Inventory Price only if missing
            val hasScannedPrice = scanned.scannedUnitPrice > 0.0
            val useInvByDefault = !hasScannedPrice && invPrice > 0.0
            val initialRate = if (hasScannedPrice) scanned.scannedUnitPrice else invPrice
            val initialTaxInclusive = useInvByDefault && !isPurchase && (matched?.isTaxInclusive == true)
            reviewRows.add(
                EditableScanRow(
                    id = scanned.id,
                    rawDetectedName = scanned.detectedName,
                    name = displayName,
                    hsnCode = scanned.hsnCode,
                    unit = scanned.unit.ifBlank { "PCS" },
                    qtyText = formatCompactNum(scanned.quantity),
                    rateText = if (initialRate > 0.0) formatCompactNum(initialRate) else "",
                    scannedUnitPrice = scanned.scannedUnitPrice,
                    detectedMrp = scanned.mrp,
                    lineTotalHint = scanned.lineTotalHint,
                    discountText = if (scanned.discountPercent > 0.0) formatCompactNum(scanned.discountPercent) else "",
                    gstPercent = scanned.gstPercent,
                    hasExplicitGst = scanned.hasExplicitGst,
                    matchedStockItem = matched,
                    conflictCandidateItem = scanned.conflictCandidateItem,
                    specConflicts = scanned.specConflicts,
                    specConflictConfirmed = false,
                    mathDiscrepancyConfirmed = false,
                    wasUserEdited = false,
                    matchScore = scanned.matchScore,
                    matchSource = scanned.matchSource,
                    usingInventoryPrice = useInvByDefault,
                    isTaxInclusive = initialTaxInclusive,
                    isSelected = true,
                    createInInventory = false // Require explicit user match or explicit "Create New" confirmation
                )
            )
        }
    }

    fun processImageUri(uri: Uri, cleanupFile: File? = null) {
        onDismissSourcePicker()
        internalShowSourcePicker = false
        isScanning = true
        scanningStatus = "Running offline OCR on bill image..."
        scope.launch {
            try {
                val extraction = OfflineBillOcrEngine.extractFromImageUri(
                    context = context,
                    imageUri = uri,
                    onProgress = { msg -> scanningStatus = msg }
                )
                scanningStatus = "Validating specs & per-firm/supplier aliases..."
                val bundle = BillScanAliasStore.loadBundle(context, firmKey)
                learnedAliasCount = bundle.aliases.size
                val parsedDoc = OfflineBillParser.parseBillDocumentAndMatch(
                    lines = extraction.lines,
                    stockItems = stockItems,
                    isPurchase = isPurchase,
                    learnedAliases = bundle.aliases,
                    supplierKey = supplierKey,
                    supplierHint = bundle.supplierHints[supplierKey]
                )
                scanSourceLabel = extraction.sourceLabel
                extractedRawText = extraction.rawText
                populateReviewRows(parsedDoc)
                isScanning = false
                showReviewModal = true
            } catch (e: Exception) {
                isScanning = false
                onShowFeedback("Bill scan failed: ${e.message ?: "Unable to read image"}")
            } finally {
                cleanupFile?.delete()
            }
        }
    }

    fun processPdfUri(uri: Uri) {
        onDismissSourcePicker()
        internalShowSourcePicker = false
        isScanning = true
        scanningStatus = "Reading PDF bill offline..."
        scope.launch {
            try {
                val extraction = OfflineBillOcrEngine.extractFromPdfUri(
                    context = context,
                    pdfUri = uri,
                    onProgress = { msg -> scanningStatus = msg }
                )
                scanningStatus = "Validating specs & per-firm/supplier aliases..."
                val bundle = BillScanAliasStore.loadBundle(context, firmKey)
                learnedAliasCount = bundle.aliases.size
                val parsedDoc = OfflineBillParser.parseBillDocumentAndMatch(
                    lines = extraction.lines,
                    stockItems = stockItems,
                    isPurchase = isPurchase,
                    learnedAliases = bundle.aliases,
                    supplierKey = supplierKey,
                    supplierHint = bundle.supplierHints[supplierKey]
                )
                scanSourceLabel = extraction.sourceLabel
                extractedRawText = extraction.rawText
                populateReviewRows(parsedDoc)
                isScanning = false
                showReviewModal = true
            } catch (e: Exception) {
                isScanning = false
                onShowFeedback("PDF scan failed: ${e.message ?: "Unable to read PDF"}")
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingPhotoUri
        val file = pendingPhotoFile
        pendingPhotoUri = null
        pendingPhotoFile = null
        if (success && uri != null) {
            processImageUri(uri, cleanupFile = file)
        } else {
            file?.delete()
        }
    }

    fun launchCameraCapture() {
        runCatching {
            val (uri, file) = OfflineBillOcrEngine.createTempBillPhotoUri(context)
            pendingPhotoUri = uri
            pendingPhotoFile = file
            takePictureLauncher.launch(uri)
        }.onFailure { err ->
            onShowFeedback("Camera unavailable: ${err.message ?: "Try Gallery or PDF"}")
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            onShowFeedback("Camera permission denied. You can still upload from Gallery or PDF.")
        }
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            processImageUri(uri)
        }
    }

    val pdfPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            processPdfUri(uri)
        }
    }

    // 1. Source Chooser Dialog (Camera / Gallery / PDF)
    if (showSourcePicker || internalShowSourcePicker) {
        BillScanSourceDialog(
            isPurchase = isPurchase,
            onDismiss = {
                internalShowSourcePicker = false
                onDismissSourcePicker()
            },
            onCameraClick = {
                internalShowSourcePicker = false
                onDismissSourcePicker()
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    launchCameraCapture()
                } else {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            onGalleryClick = {
                internalShowSourcePicker = false
                onDismissSourcePicker()
                galleryPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onPdfClick = {
                internalShowSourcePicker = false
                onDismissSourcePicker()
                pdfPickerLauncher.launch(arrayOf("application/pdf"))
            }
        )
    }

    // 2. Offline Scanning Progress Dialog
    if (isScanning) {
        AlertDialog(
            onDismissRequest = { },
            containerColor = Color.White,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DocumentScanner,
                        contentDescription = null,
                        tint = Primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text("Scanning Bill Offline", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        color = Primary,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = scanningStatus,
                        fontSize = 13.sp,
                        color = ScannerSlateMid
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = ScannerEmeraldBg,
                        border = BorderStroke(1.dp, ScannerEmeraldBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OfflineBolt,
                                contentDescription = null,
                                tint = ScannerEmeraldText,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "100% On-Device • Zero Cloud Cost",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ScannerEmeraldText
                            )
                        }
                    }
                }
            },
            confirmButton = { }
        )
    }

    // 3. Review & Match Modal
    if (showReviewModal) {
        val duplicateVoucher = remember(parsedDocMeta.detectedInvoiceNumber, existingVouchers, isPurchase, excludeVoucherId) {
            OfflineBillParser.findDuplicateVoucher(
                detectedInvoiceNo = parsedDocMeta.detectedInvoiceNumber,
                existingVouchers = existingVouchers,
                isPurchase = isPurchase,
                excludeVoucherId = excludeVoucherId
            )
        }
        BillScanReviewModal(
            rows = reviewRows,
            stockItems = stockItems,
            isPurchase = isPurchase,
            isInterState = isInterState,
            supplierName = supplierName,
            sourceLabel = scanSourceLabel,
            rawText = extractedRawText,
            parsedDocMeta = parsedDocMeta,
            duplicateVoucher = duplicateVoucher,
            learnedAliasCount = learnedAliasCount,
            onDismiss = { showReviewModal = false },
            onRescan = {
                showReviewModal = false
                internalShowSourcePicker = true
            },
            onOpenRulesManager = { showRulesManager = true },
            onLearnCorrection = { rawAliasText, pickedStock, unit, gstPct, discPct, taxIncl ->
                val aliasSource = rawAliasText.trim()
                if (aliasSource.isNotEmpty()) {
                    val learned = BillScanAliasStore.learnCorrection(
                        context = context,
                        firmKey = firmKey,
                        supplierKey = supplierKey,
                        supplierName = supplierName,
                        detectedBillText = aliasSource,
                        stockItem = pickedStock,
                        correctedUnit = unit,
                        correctedGstPercent = gstPct,
                        correctedDiscountPercent = discPct,
                        taxInclusiveHint = taxIncl
                    )
                    if (learned) {
                        learnedAliasCount = BillScanAliasStore.getAliasCount(context, firmKey)
                        val scopeNote = if (supplierName.isNotBlank()) " for $supplierName" else ""
                        if (!aliasSource.equals(pickedStock.name, ignoreCase = true)) {
                            onShowFeedback("Learned$scopeNote: \"$aliasSource\" → ${pickedStock.name}")
                        }
                    }
                }
            },
            onCreateQuickStockItem = { rowIndex ->
                val row = reviewRows.getOrNull(rowIndex) ?: return@BillScanReviewModal
                val cleanName = row.name.trim()
                if (cleanName.isBlank()) {
                    onShowFeedback("Enter a product name first")
                    return@BillScanReviewModal
                }
                // Never modify existing Product Master records automatically!
                val alreadyExists = stockItems.any { !it.isDeleted && it.name.equals(cleanName, ignoreCase = true) }
                if (alreadyExists) {
                    onShowFeedback("\"$cleanName\" already exists in Inventory. Use 'Match Existing' instead.")
                    return@BillScanReviewModal
                }
                onCreateNewProduct?.invoke(
                    cleanName,
                    row.hsnCode.trim(),
                    row.unit.ifBlank { "PCS" },
                    row.parsedRate,
                    row.gstPercent
                )
                reviewRows[rowIndex] = row.copy(
                    createInInventory = true,
                    specConflicts = emptyList(),
                    conflictCandidateItem = null,
                    specConflictConfirmed = true
                )
                onShowFeedback("Created \"$cleanName\" in Inventory")
            },
            onConfirmImport = {
                val selected = reviewRows.filter { it.isSelected && it.name.trim().isNotBlank() }
                if (selected.isEmpty()) {
                    onShowFeedback("Select at least one valid product to import")
                    return@BillScanReviewModal
                }

                // Safely create ONLY genuinely new products (never auto-modify existing Product Master!)
                // and record per-firm / per-supplier self-learning corrections for confirmed matches.
                selected.forEach { row ->
                    val matched = row.matchedStockItem
                    if (matched != null) {
                        val rawAlias = row.rawDetectedName.trim()
                        if (rawAlias.length >= 2) {
                            BillScanAliasStore.learnCorrection(
                                context = context,
                                firmKey = firmKey,
                                supplierKey = supplierKey,
                                supplierName = supplierName,
                                detectedBillText = rawAlias,
                                stockItem = matched,
                                correctedUnit = if (row.wasUserEdited) row.unit else "",
                                correctedGstPercent = if (row.wasUserEdited || row.hasExplicitGst) row.gstPercent else null,
                                correctedDiscountPercent = if (row.wasUserEdited && row.parsedDisc > 0.0) row.parsedDisc else null,
                                taxInclusiveHint = if (row.wasUserEdited) row.isTaxInclusive else null
                            )
                        }
                    } else if (row.createInInventory) {
                        val exists = stockItems.any { !it.isDeleted && it.name.equals(row.name.trim(), ignoreCase = true) }
                        if (!exists) {
                            onCreateNewProduct?.invoke(
                                row.name.trim(),
                                row.hsnCode.trim(),
                                row.unit.ifBlank { "PCS" },
                                row.parsedRate,
                                row.gstPercent
                            )
                        }
                    }
                }
                learnedAliasCount = BillScanAliasStore.getAliasCount(context, firmKey)

                if (parsedDocMeta.detectedInvoiceNumber.isNotBlank()) {
                    onDetectedInvoiceNumber?.invoke(parsedDocMeta.detectedInvoiceNumber)
                }

                val baseId = System.currentTimeMillis()
                val importedLines = selected.mapIndexed { idx, row ->
                    val matched = row.matchedStockItem
                        ?: stockItems.firstOrNull { !it.isDeleted && it.name.equals(row.name.trim(), ignoreCase = true) }
                    val qtyDouble = row.parsedQty
                    val resolvedUnitPrice = row.parsedRate.takeIf { it > 0.0 }
                        ?: row.scannedUnitPrice.takeIf { it > 0.0 }
                        ?: resolveInventoryUnitPrice(matched, isPurchase)
                    SaleLineItem(
                        id = baseId + idx,
                        name = matched?.name ?: row.name.trim(),
                        hsnCode = row.hsnCode.trim().ifBlank { matched?.hsnCode ?: "" },
                        batch = "",
                        quantity = qtyDouble.roundToInt().coerceAtLeast(1),
                        unit = row.unit.trim().ifBlank { matched?.unit ?: "PCS" },
                        rate = resolvedUnitPrice,
                        discountPercent = row.parsedDisc,
                        gstPercent = row.gstPercent,
                        stockItemId = matched?.id ?: 0L,
                        fractionalQty = qtyDouble,
                        isTaxInclusive = row.isTaxInclusive,
                        mrp = row.detectedMrp.takeIf { it > 0.0 } ?: (matched?.mrp ?: 0.0)
                    )
                }

                showReviewModal = false
                onConfirmItems(importedLines)
            }
        )
    }

    // 4. Learned Alias Rules Manager (Inspect, Delete, Reset, Export/Import JSON)
    if (showRulesManager) {
        BillScanRulesManagerDialog(
            firmKey = firmKey,
            onDismiss = { showRulesManager = false },
            onRulesChanged = { newCount -> learnedAliasCount = newCount },
            onShowFeedback = onShowFeedback
        )
    }
}

@Composable
private fun BillScanSourceDialog(
    isPurchase: Boolean,
    onDismiss: () -> Unit,
    onCameraClick: () -> Unit,
    onGalleryClick: () -> Unit,
    onPdfClick: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DocumentScanner,
                        contentDescription = null,
                        tint = Primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = if (isPurchase) "Scan Purchase Bill" else "Scan Sale Bill",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = ScannerSlateDark
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = ScannerEmeraldBg,
                    border = BorderStroke(1.dp, ScannerEmeraldBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OfflineBolt,
                            contentDescription = null,
                            tint = ScannerEmeraldText,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "100% Free & Offline On-Device Scanner",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ScannerEmeraldText
                        )
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Extract product names, quantities, rates, discounts & GST automatically from a bill photo or PDF.",
                    fontSize = 12.sp,
                    color = ScannerSlateMid
                )
                ScanSourceOptionCard(
                    icon = Icons.Rounded.CameraAlt,
                    iconTint = Primary,
                    iconBg = ScannerBlueBg,
                    title = "Take Bill Photo",
                    subtitle = "Capture printed or retail bill with camera",
                    testTag = "bill_scan_source_camera",
                    onClick = onCameraClick
                )
                ScanSourceOptionCard(
                    icon = Icons.Rounded.PhotoLibrary,
                    iconTint = ScannerEmeraldText,
                    iconBg = ScannerEmeraldBg,
                    title = "Pick Photo from Gallery",
                    subtitle = "Import a bill screenshot or saved photo",
                    testTag = "bill_scan_source_gallery",
                    onClick = onGalleryClick
                )
                ScanSourceOptionCard(
                    icon = Icons.Rounded.PictureAsPdf,
                    iconTint = ScannerRose,
                    iconBg = Color(0xFFFFF1F2),
                    title = "Upload Bill PDF",
                    subtitle = "Reads both digital & scanned PDF invoices",
                    testTag = "bill_scan_source_pdf",
                    onClick = onPdfClick
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun ScanSourceOptionCard(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ScannerSurface,
        border = BorderStroke(1.dp, ScannerDivider),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = ScannerSlateDark
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    color = ScannerSlateMid
                )
            }
        }
    }
}

@Composable
private fun BillScanReviewModal(
    rows: MutableList<EditableScanRow>,
    stockItems: List<StockItemEntity>,
    isPurchase: Boolean,
    isInterState: Boolean,
    supplierName: String,
    sourceLabel: String,
    rawText: String,
    parsedDocMeta: ParsedBillDocument,
    duplicateVoucher: VoucherEntity?,
    learnedAliasCount: Int,
    onDismiss: () -> Unit,
    onRescan: () -> Unit,
    onOpenRulesManager: () -> Unit,
    onLearnCorrection: (
        rawBillText: String,
        pickedStock: StockItemEntity,
        unit: String,
        gstPct: Int?,
        discPct: Double?,
        taxIncl: Boolean?
    ) -> Unit,
    onCreateQuickStockItem: (Int) -> Unit,
    onConfirmImport: () -> Unit
) {
    var showRawText by remember(rawText) { mutableStateOf(rows.isEmpty()) }
    var pickingForRowIndex by remember { mutableStateOf<Int?>(null) }
    var duplicateConfirmed by remember(duplicateVoucher?.id) { mutableStateOf(false) }
    var billTotalMismatchConfirmed by remember(parsedDocMeta.detectedBillGrandTotal, parsedDocMeta.detectedBillSubtotal) {
        mutableStateOf(false)
    }

    val selectedRows = rows.filter { it.isSelected && it.name.trim().isNotBlank() }
    val matchedCount = rows.count { it.matchedStockItem != null }
    val conflictCount = selectedRows.count { it.hasUnresolvedSpecConflict }
    val unmatchedCount = selectedRows.count { it.hasUnresolvedMatch && !it.hasUnresolvedSpecConflict }
    val zeroRateCount = selectedRows.count { it.parsedRate <= 0.0 }
    val rowMathIssueCount = selectedRows.count { it.hasUnresolvedMath }
    val learnedCount = rows.count {
        it.matchSource == BillItemMatchSource.LEARNED_EXACT ||
            it.matchSource == BillItemMatchSource.LEARNED_FUZZY ||
            it.matchSource == BillItemMatchSource.SUPPLIER_LEARNED
    }
    val totalTaxable = selectedRows.sumOf { it.taxableAmount }
    val totalGst = selectedRows.sumOf { it.gstAmount }
    val estimatedGrandTotal = selectedRows.sumOf { it.lineTotal }

    // Bill-level Subtotal, GST, and Total Payable Cross-Validation
    val billValidationIssues = buildList {
        parsedDocMeta.detectedBillSubtotal?.let { billSub ->
            val diff = abs(totalTaxable - billSub)
            if (diff > max(2.0, billSub * 0.015)) {
                add("Subtotal: Calc ${formatInr(totalTaxable)} vs Bill ${formatInr(billSub)}")
            }
        }
        parsedDocMeta.detectedBillGst?.let { billGst ->
            val diff = abs(totalGst - billGst)
            if (diff > max(2.0, billGst * 0.02)) {
                add("GST: Calc ${formatInr(totalGst)} vs Bill ${formatInr(billGst)}")
            }
        }
        parsedDocMeta.detectedBillGrandTotal?.let { billGrand ->
            val diff = abs(estimatedGrandTotal - billGrand)
            if (diff > max(2.0, billGrand * 0.015)) {
                add("Grand Total: Calc ${formatInr(estimatedGrandTotal)} vs Bill ${formatInr(billGrand)}")
            }
        }
    }
    val hasBillSummaryDetected = parsedDocMeta.detectedBillSubtotal != null ||
        parsedDocMeta.detectedBillGst != null ||
        parsedDocMeta.detectedBillGrandTotal != null

    // Strict Save-Blocking Guard List
    val blockingReasons = buildList {
        if (conflictCount > 0) add("$conflictCount spec mismatch(es)")
        if (unmatchedCount > 0) add("$unmatchedCount unmatched item(s)")
        if (zeroRateCount > 0) add("$zeroRateCount item(s) missing unit price")
        if (rowMathIssueCount > 0) add("$rowMathIssueCount row math issue(s)")
        if (billValidationIssues.isNotEmpty() && !billTotalMismatchConfirmed) add("bill total discrepancy")
        if (duplicateVoucher != null && !duplicateConfirmed) add("duplicate invoice #")
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 620.dp)
                .fillMaxHeight(0.92f)
                .testTag("bill_scan_review_modal")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ScannerSurface)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Review & Match Items",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = ScannerSlateDark
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = sourceLabel,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ScannerEmeraldText
                            )
                            Text("•", fontSize = 11.sp, color = SlateMuted)
                            Text(
                                text = buildString {
                                    append("${rows.size} detected ($matchedCount matched")
                                    if (learnedCount > 0) append(", $learnedCount learned")
                                    append(")")
                                },
                                fontSize = 11.sp,
                                color = ScannerSlateMid,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (supplierName.isNotBlank() || parsedDocMeta.detectedInvoiceNumber.isNotBlank()) {
                            Text(
                                text = buildList {
                                    if (supplierName.isNotBlank()) add("Party: $supplierName")
                                    if (parsedDocMeta.detectedInvoiceNumber.isNotBlank()) add("Bill #: ${parsedDocMeta.detectedInvoiceNumber}")
                                }.joinToString(" • "),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = ScannerIndigoText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = ScannerSlateMid)
                    }
                }

                HorizontalDivider(color = ScannerDivider)

                // Utility Action Strip (+ Add Row | Rules Manager | Toggle Extracted Text)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ScannerBlueBg,
                            border = BorderStroke(1.dp, ScannerBlueBorder),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    rows.add(
                                        EditableScanRow(
                                            id = System.currentTimeMillis() + rows.size,
                                            rawDetectedName = "",
                                            name = "",
                                            hsnCode = "",
                                            unit = "PCS",
                                            qtyText = "1",
                                            rateText = "",
                                            discountText = "",
                                            gstPercent = 18,
                                            matchedStockItem = null,
                                            matchScore = 0.0,
                                            matchSource = BillItemMatchSource.NONE,
                                            isSelected = true,
                                            createInInventory = true
                                        )
                                    )
                                }
                                .testTag("bill_scan_add_manual_row_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Add, null, tint = Primary, modifier = Modifier.size(15.dp))
                                Text("Add Row", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Primary)
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ScannerIndigoBg,
                            border = BorderStroke(1.dp, ScannerIndigoBorder),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onOpenRulesManager)
                                .testTag("bill_scan_learned_memory_chip")
                        ) {
                            Text(
                                text = "Rules ($learnedAliasCount)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ScannerIndigoText,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (showRawText) ScannerAmberBg else ScannerSurface,
                        border = BorderStroke(1.dp, if (showRawText) ScannerAmberBorder else ScannerDivider),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showRawText = !showRawText }
                            .testTag("bill_scan_toggle_raw_text_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Description,
                                contentDescription = null,
                                tint = if (showRawText) ScannerAmberText else ScannerSlateMid,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (showRawText) "Hide Raw Text" else "View OCR Text",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (showRawText) ScannerAmberText else ScannerSlateMid
                            )
                        }
                    }
                }

                // Scrollable Body
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Duplicate Invoice Guard Alert
                    if (duplicateVoucher != null) {
                        item(key = "duplicate_invoice_alert") {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ScannerRoseBg,
                                border = BorderStroke(1.dp, ScannerRoseBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("duplicate_invoice_alert_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.WarningAmber,
                                            contentDescription = null,
                                            tint = ScannerRose,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Duplicate Invoice #${parsedDocMeta.detectedInvoiceNumber} Detected",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = ScannerRose
                                        )
                                    }
                                    Text(
                                        text = "Existing record: ${duplicateVoucher.voucherNumber} • ${duplicateVoucher.partyName} • ${duplicateVoucher.dateLabel} • ${formatInr(duplicateVoucher.amount)}",
                                        fontSize = 11.sp,
                                        color = ScannerSlateDark
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clickable { duplicateConfirmed = !duplicateConfirmed }
                                            .padding(top = 2.dp)
                                    ) {
                                        Checkbox(
                                            checked = duplicateConfirmed,
                                            onCheckedChange = { duplicateConfirmed = it },
                                            colors = CheckboxDefaults.colors(checkedColor = ScannerRose),
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "I verified this is not an accidental double entry",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ScannerRose
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Bill-Level Subtotal / GST / Grand Total Cross-Validation Banner
                    if (hasBillSummaryDetected) {
                        item(key = "bill_totals_cross_check") {
                            if (billValidationIssues.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = ScannerEmeraldBg,
                                    border = BorderStroke(1.dp, ScannerEmeraldBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = ScannerEmeraldText,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "Bill Totals Cross-Checked ✓ (${parsedDocMeta.detectedBillGrandTotal?.let { "Bill Total ${formatInr(it)}" } ?: "Subtotal & GST match"})",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ScannerEmeraldText
                                        )
                                    }
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = ScannerAmberBg,
                                    border = BorderStroke(1.dp, ScannerAmberBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("bill_totals_discrepancy_card")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.WarningAmber,
                                                contentDescription = null,
                                                tint = ScannerAmberText,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Bill Total Cross-Check Mismatch",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = ScannerAmberText
                                            )
                                        }
                                        billValidationIssues.forEach { issue ->
                                            Text(
                                                text = "• $issue",
                                                fontSize = 11.sp,
                                                color = ScannerSlateDark
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .clickable { billTotalMismatchConfirmed = !billTotalMismatchConfirmed }
                                                .padding(top = 2.dp)
                                        ) {
                                            Checkbox(
                                                checked = billTotalMismatchConfirmed,
                                                onCheckedChange = { billTotalMismatchConfirmed = it },
                                                colors = CheckboxDefaults.colors(checkedColor = ScannerAmberText),
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = "I verified the totals — allow import",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = ScannerAmberText
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (showRawText) {
                        item(key = "raw_text_box") {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ScannerSurface,
                                border = BorderStroke(1.dp, ScannerDivider),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "EXTRACTED TEXT (LOCAL OFFLINE)",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ScannerSlateMid
                                    )
                                    Text(
                                        text = rawText.ifBlank { "(No readable text was detected in this document.)" },
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = ScannerSlateDark,
                                        maxLines = 12,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    if (rows.isEmpty()) {
                        item(key = "empty_scan_state") {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ScannerAmberBg,
                                border = BorderStroke(1.dp, ScannerAmberBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "No structured item rows detected automatically",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ScannerAmberText
                                    )
                                    Text(
                                        text = "Try a clearer well-lit photo of the item table, upload a digital PDF invoice, or tap 'Add Row' above using the extracted text.",
                                        fontSize = 12.sp,
                                        color = ScannerSlateMid
                                    )
                                }
                            }
                        }
                    }

                    items(rows.size, key = { idx -> rows[idx].id }) { index ->
                        val row = rows[index]
                        ScannedItemReviewCard(
                            row = row,
                            isPurchase = isPurchase,
                            isInterState = isInterState,
                            onUpdate = { updated -> rows[index] = updated },
                            onDelete = { rows.removeAt(index) },
                            onPickExisting = { pickingForRowIndex = index },
                            onCreateNow = { onCreateQuickStockItem(index) }
                        )
                    }
                }

                HorizontalDivider(color = ScannerDivider)

                // Footer Summary, Save-Blocker Notice & Confirm CTA
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ScannerSurface)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (blockingReasons.isNotEmpty() && selectedRows.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = ScannerRoseBg,
                            border = BorderStroke(1.dp, ScannerRoseBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bill_scan_save_blocker_banner")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = ScannerRose,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Resolve before import: ${blockingReasons.joinToString(" • ")}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ScannerRose
                                    )
                                }
                                if (unmatchedCount > 0 || rowMathIssueCount > 0) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (unmatchedCount > 0) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = Color.White,
                                                border = BorderStroke(1.dp, ScannerIndigoBorder),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .clickable {
                                                        for (idx in rows.indices) {
                                                            val r = rows[idx]
                                                            if (r.isSelected && r.name.isNotBlank() && r.hasUnresolvedMatch && !r.hasUnresolvedSpecConflict) {
                                                                rows[idx] = r.copy(createInInventory = true)
                                                            }
                                                        }
                                                    }
                                                    .testTag("bill_scan_bulk_create_new_btn")
                                            ) {
                                                Text(
                                                    text = "+ Add $unmatchedCount as New",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = ScannerIndigoText,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        if (rowMathIssueCount > 0) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = Color.White,
                                                border = BorderStroke(1.dp, ScannerAmberBorder),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .clickable {
                                                        for (idx in rows.indices) {
                                                            val r = rows[idx]
                                                            if (r.isSelected && r.hasUnresolvedMath) {
                                                                rows[idx] = r.copy(mathDiscrepancyConfirmed = true)
                                                            }
                                                        }
                                                    }
                                                    .testTag("bill_scan_bulk_verify_math_btn")
                                            ) {
                                                Text(
                                                    text = "✓ Confirm $rowMathIssueCount Math",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = ScannerAmberText,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${selectedRows.size} item(s) selected",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ScannerSlateMid
                            )
                            Text(
                                text = "Total Payable: ${formatInr(estimatedGrandTotal)}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = Primary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Subtotal: ${formatInr(totalTaxable)}",
                                fontSize = 11.sp,
                                color = ScannerSlateMid
                            )
                            Text(
                                text = if (isInterState) {
                                    "IGST: ${formatInr(totalGst)}"
                                } else {
                                    "CGST ${formatInr(totalGst / 2.0)} + SGST ${formatInr(totalGst / 2.0)}"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = ScannerEmeraldText
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRescan,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(0.36f).height(44.dp)
                        ) {
                            Text("Rescan", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = onConfirmImport,
                            enabled = selectedRows.isNotEmpty() && blockingReasons.isEmpty(),
                            colors = ButtonDefaults.buttonColors(containerColor = Primary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(0.64f)
                                .height(44.dp)
                                .testTag("confirm_bill_scan_import_btn")
                        ) {
                            Text(
                                text = "Add ${selectedRows.size} Item${if (selectedRows.size == 1) "" else "s"} to Bill",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    // Searchable Inventory Picker Dialog for quick matching (saves per-firm & per-supplier self-learning correction!)
    val targetIdx = pickingForRowIndex
    if (targetIdx != null && targetIdx in rows.indices) {
        val activeRow = rows[targetIdx]
        InventoryQuickMatchDialog(
            initialQuery = activeRow.rawDetectedName.ifBlank { activeRow.name },
            stockItems = stockItems,
            isPurchase = isPurchase,
            onDismiss = { pickingForRowIndex = null },
            onSelectStock = { picked ->
                val invPrice = resolveInventoryUnitPrice(picked, isPurchase)
                val aliasToLearn = activeRow.rawDetectedName.ifBlank { activeRow.name }
                val pickedConflicts = ProductSpecGuard.detectConflicts(aliasToLearn, picked)
                if (aliasToLearn.isNotBlank() && pickedConflicts.isEmpty()) {
                    onLearnCorrection(
                        aliasToLearn,
                        picked,
                        activeRow.unit,
                        if (activeRow.hasExplicitGst) activeRow.gstPercent else picked.gstRate,
                        activeRow.parsedDisc.takeIf { it > 0.0 },
                        activeRow.isTaxInclusive
                    )
                }
                // Keep scanned bill unit price by default; only fall back to inventory price if bill price was missing
                val hasScannedPrice = activeRow.scannedUnitPrice > 0.0
                val existingEnteredRate = activeRow.parsedRate
                val useInv = !hasScannedPrice && existingEnteredRate <= 0.0 && invPrice > 0.0
                val nextRateText = when {
                    existingEnteredRate > 0.0 -> activeRow.rateText
                    hasScannedPrice -> formatCompactNum(activeRow.scannedUnitPrice)
                    invPrice > 0.0 -> formatCompactNum(invPrice)
                    else -> ""
                }
                rows[targetIdx] = activeRow.copy(
                    name = picked.name,
                    hsnCode = picked.hsnCode.ifBlank { activeRow.hsnCode },
                    unit = picked.unit.ifBlank { activeRow.unit },
                    rateText = nextRateText,
                    gstPercent = if (activeRow.hasExplicitGst) activeRow.gstPercent else picked.gstRate,
                    matchedStockItem = picked,
                    conflictCandidateItem = null,
                    specConflicts = pickedConflicts,
                    // Explicit manual pick acknowledges conflict if user knowingly chose it
                    specConflictConfirmed = true,
                    wasUserEdited = true,
                    matchScore = 1.0,
                    matchSource = BillItemMatchSource.LEARNED_EXACT,
                    usingInventoryPrice = useInv,
                    isTaxInclusive = useInv && !isPurchase && picked.isTaxInclusive,
                    createInInventory = false
                )
                pickingForRowIndex = null
            }
        )
    }
}

@Composable
private fun ScannedItemReviewCard(
    row: EditableScanRow,
    isPurchase: Boolean,
    isInterState: Boolean,
    onUpdate: (EditableScanRow) -> Unit,
    onDelete: () -> Unit,
    onPickExisting: () -> Unit,
    onCreateNow: () -> Unit
) {
    var gstMenuExpanded by remember { mutableStateOf(false) }
    val isMatched = row.matchedStockItem != null
    val hasConflict = row.hasUnresolvedSpecConflict
    val rowMathIssue = row.mathDiscrepancy
    val inventoryPrice = resolveInventoryUnitPrice(row.matchedStockItem, isPurchase)
    val isLearnedMatch = isMatched && (
        row.matchSource == BillItemMatchSource.LEARNED_EXACT ||
            row.matchSource == BillItemMatchSource.LEARNED_FUZZY ||
            row.matchSource == BillItemMatchSource.SUPPLIER_LEARNED
        )
    val invRateLabel = if (isPurchase) "PURCHASE RATE" else "SALE RATE"

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (row.isSelected) Color.White else ScannerSurface,
        border = BorderStroke(
            width = if (hasConflict) 1.5.dp else 1.dp,
            color = when {
                !row.isSelected -> ScannerDivider
                hasConflict -> ScannerRose
                rowMathIssue != null && !row.mathDiscrepancyConfirmed -> ScannerAmberBorder
                isLearnedMatch -> ScannerIndigoBorder
                isMatched -> ScannerEmeraldBorder
                else -> ScannerAmberBorder
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Row 1: Checkbox + Match Status Badge + Line Total + Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Checkbox(
                        checked = row.isSelected,
                        onCheckedChange = { onUpdate(row.copy(isSelected = it)) },
                        colors = CheckboxDefaults.colors(checkedColor = Primary),
                        modifier = Modifier.size(22.dp)
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = when {
                            hasConflict -> ScannerRoseBg
                            isLearnedMatch -> ScannerIndigoBg
                            isMatched -> ScannerEmeraldBg
                            else -> ScannerAmberBg
                        },
                        border = BorderStroke(
                            1.dp,
                            when {
                                hasConflict -> ScannerRoseBorder
                                isLearnedMatch -> ScannerIndigoBorder
                                isMatched -> ScannerEmeraldBorder
                                else -> ScannerAmberBorder
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = when {
                                    hasConflict -> Icons.Rounded.WarningAmber
                                    isLearnedMatch -> Icons.Rounded.OfflineBolt
                                    isMatched -> Icons.Rounded.CheckCircle
                                    else -> Icons.Rounded.AddBox
                                },
                                contentDescription = null,
                                tint = when {
                                    hasConflict -> ScannerRose
                                    isLearnedMatch -> ScannerIndigoText
                                    isMatched -> ScannerEmeraldText
                                    else -> ScannerAmberText
                                },
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = when {
                                    hasConflict -> "Spec Mismatch"
                                    row.matchSource == BillItemMatchSource.SUPPLIER_LEARNED -> "Supplier Learned"
                                    isLearnedMatch -> "Learned Match"
                                    isMatched && row.matchScore >= 0.85 -> "Exact Match"
                                    isMatched -> "Auto Matched"
                                    row.createInInventory -> "Create New"
                                    else -> "Needs Match"
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    hasConflict -> ScannerRose
                                    isLearnedMatch -> ScannerIndigoText
                                    isMatched -> ScannerEmeraldText
                                    else -> ScannerAmberText
                                }
                            )
                        }
                    }
                    if (row.unit.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = ScannerSurface,
                            border = BorderStroke(1.dp, ScannerDivider)
                        ) {
                            Text(
                                text = row.unit,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = ScannerSlateMid,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = formatInr(row.lineTotal),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = ScannerSlateDark
                    )
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove row",
                            tint = ScannerRose,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Strict Attribute & Spec Conflict Guard Warning Box
            if (hasConflict) {
                val candidate = row.conflictCandidateItem
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ScannerRoseBg,
                    border = BorderStroke(1.dp, ScannerRoseBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("spec_conflict_card_${row.id}")
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Auto-match blocked: Spec conflict with \"${candidate?.name ?: "Inventory item"}\"",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = ScannerRose
                        )
                        row.specConflicts.forEach { conflict ->
                            Text(
                                text = "• ${conflict.toShortMessage()}",
                                fontSize = 10.sp,
                                color = ScannerSlateDark
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, ScannerBlueBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(onClick = onPickExisting)
                            ) {
                                Text(
                                    text = "Pick Correct",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Primary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = ScannerEmeraldBg,
                                border = BorderStroke(1.dp, ScannerEmeraldBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        onUpdate(
                                            row.copy(
                                                matchedStockItem = null,
                                                conflictCandidateItem = null,
                                                specConflicts = emptyList(),
                                                specConflictConfirmed = true,
                                                createInInventory = true
                                            )
                                        )
                                    }
                            ) {
                                Text(
                                    text = "Create New",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ScannerEmeraldText,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp)
                                )
                            }
                            if (candidate != null) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, ScannerRoseBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            onUpdate(
                                                row.copy(
                                                    name = candidate.name,
                                                    hsnCode = candidate.hsnCode.ifBlank { row.hsnCode },
                                                    unit = candidate.unit.ifBlank { row.unit },
                                                    matchedStockItem = candidate,
                                                    specConflictConfirmed = true,
                                                    wasUserEdited = true,
                                                    createInInventory = false
                                                )
                                            )
                                        }
                                ) {
                                    Text(
                                        text = "Confirm Anyway",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ScannerRose,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Row 2: Product Name Input (+ original bill text hint when mapped)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                CompactFieldBox(label = "PRODUCT NAME") {
                    BasicTextField(
                        value = row.name,
                        onValueChange = { onUpdate(row.copy(name = it, wasUserEdited = true)) },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ScannerSlateDark
                        ),
                        cursorBrush = SolidColor(Primary),
                        decorationBox = { inner ->
                            if (row.name.isEmpty()) {
                                Text("Enter product name...", fontSize = 13.sp, color = SlateMuted)
                            }
                            inner()
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (row.rawDetectedName.isNotBlank() &&
                    !row.rawDetectedName.equals(row.name.trim(), ignoreCase = true)
                ) {
                    Text(
                        text = "Bill text: \"${row.rawDetectedName}\" (remembered locally)",
                        fontSize = 10.sp,
                        color = ScannerIndigoText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            // Row 3: Inventory Match Link / Quick Create Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = ScannerBlueBg,
                    border = BorderStroke(1.dp, ScannerBlueBorder),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(7.dp))
                        .clickable(onClick = onPickExisting)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (isMatched) Icons.Rounded.SwapHoriz else Icons.Rounded.Inventory2,
                            contentDescription = null,
                            tint = Primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (isMatched) "Change Match" else "Match Existing",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (!isMatched) {
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = if (row.createInInventory) ScannerEmeraldBg else ScannerSurface,
                        border = BorderStroke(
                            1.dp,
                            if (row.createInInventory) ScannerEmeraldBorder else ScannerDivider
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(7.dp))
                            .clickable {
                                onUpdate(
                                    row.copy(
                                        createInInventory = !row.createInInventory,
                                        specConflicts = if (!row.createInInventory) emptyList() else row.specConflicts,
                                        specConflictConfirmed = if (!row.createInInventory) true else row.specConflictConfirmed
                                    )
                                )
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddBox,
                                contentDescription = null,
                                tint = if (row.createInInventory) ScannerEmeraldText else ScannerSlateMid,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (row.createInInventory) "Create New: ON" else "Create New",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (row.createInInventory) ScannerEmeraldText else ScannerSlateMid,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Stock: ${formatCompactNum(row.matchedStockItem.stockQuantity)} ${row.matchedStockItem.unit.ifBlank { "PCS" }}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = ScannerEmeraldText,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            // Row 3.5: Scanned Bill Unit Price vs Strict Purchase/Sale Inventory Rate 1-click toggle
            if (isMatched && (row.scannedUnitPrice > 0.0 || inventoryPrice > 0.0)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val billActive = !row.usingInventoryPrice && row.scannedUnitPrice > 0.0
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = if (billActive) ScannerEmeraldBg else ScannerSurface,
                        border = BorderStroke(
                            1.dp,
                            if (billActive) ScannerEmeraldBorder else ScannerDivider
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(7.dp))
                            .clickable(enabled = row.scannedUnitPrice > 0.0) {
                                onUpdate(
                                    row.copy(
                                        rateText = formatCompactNum(row.scannedUnitPrice),
                                        usingInventoryPrice = false,
                                        isTaxInclusive = false,
                                        mathDiscrepancyConfirmed = false
                                    )
                                )
                            }
                            .testTag("use_bill_price_chip_${row.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = if (billActive) "BILL PRICE ✓" else "USE BILL PRICE",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (billActive) ScannerEmeraldText else SlateMuted
                            )
                            Text(
                                text = if (row.scannedUnitPrice > 0.0) formatInr(row.scannedUnitPrice) else "Not detected",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (billActive) ScannerEmeraldText else ScannerSlateDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val invActive = row.usingInventoryPrice && inventoryPrice > 0.0
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = if (invActive) ScannerIndigoBg else ScannerSurface,
                        border = BorderStroke(
                            1.dp,
                            if (invActive) ScannerIndigoBorder else ScannerDivider
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(7.dp))
                            .clickable(enabled = inventoryPrice > 0.0) {
                                onUpdate(
                                    row.copy(
                                        rateText = formatCompactNum(inventoryPrice),
                                        usingInventoryPrice = true,
                                        isTaxInclusive = !isPurchase && row.matchedStockItem.isTaxInclusive,
                                        mathDiscrepancyConfirmed = true
                                    )
                                )
                            }
                            .testTag("use_inventory_price_chip_${row.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = if (invActive) "$invRateLabel ✓" else "USE $invRateLabel",
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (invActive) ScannerIndigoText else SlateMuted
                            )
                            Text(
                                text = if (inventoryPrice > 0.0) formatInr(inventoryPrice) else "Not set",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (invActive) ScannerIndigoText else ScannerSlateDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Row 4: Editable Qty | Unit Price | Disc % | GST %
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CompactNumericInput(
                    label = "QTY",
                    value = row.qtyText,
                    onValueChange = {
                        onUpdate(
                            row.copy(
                                qtyText = filterDecimalInput(it),
                                mathDiscrepancyConfirmed = false,
                                wasUserEdited = true
                            )
                        )
                    },
                    modifier = Modifier.weight(0.85f)
                )
                CompactNumericInput(
                    label = if (row.isTaxInclusive) "UNIT PRICE (INCL)" else "UNIT PRICE (₹)",
                    value = row.rateText,
                    onValueChange = { next ->
                        val cleaned = filterDecimalInput(next)
                        onUpdate(
                            row.copy(
                                rateText = cleaned,
                                usingInventoryPrice = false,
                                isTaxInclusive = false,
                                mathDiscrepancyConfirmed = false,
                                wasUserEdited = true
                            )
                        )
                    },
                    modifier = Modifier.weight(1.35f)
                )
                CompactNumericInput(
                    label = "DISC %",
                    value = row.discountText,
                    onValueChange = {
                        onUpdate(
                            row.copy(
                                discountText = filterDecimalInput(it),
                                mathDiscrepancyConfirmed = false,
                                wasUserEdited = true
                            )
                        )
                    },
                    modifier = Modifier.weight(0.85f)
                )
                Box(modifier = Modifier.weight(0.95f)) {
                    CompactFieldBox(
                        label = "GST %",
                        modifier = Modifier.clickable { gstMenuExpanded = true }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${row.gstPercent}%",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Primary
                            )
                            Icon(
                                imageVector = Icons.Rounded.ExpandMore,
                                contentDescription = "Select GST",
                                tint = ScannerSlateMid,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = gstMenuExpanded,
                        onDismissRequest = { gstMenuExpanded = false },
                        modifier = Modifier.background(Color.White)
                    ) {
                        GST_SLAB_OPTIONS.forEach { slab ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "$slab% GST",
                                        fontWeight = if (slab == row.gstPercent) FontWeight.Bold else FontWeight.Normal,
                                        color = if (slab == row.gstPercent) Primary else ScannerSlateDark
                                    )
                                },
                                onClick = {
                                    onUpdate(
                                        row.copy(
                                            gstPercent = slab,
                                            hasExplicitGst = true,
                                            mathDiscrepancyConfirmed = false,
                                            wasUserEdited = true
                                        )
                                    )
                                    gstMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // Row-Level Math Discrepancy Cross-Validation Strip
            if (rowMathIssue != null) {
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = if (row.mathDiscrepancyConfirmed) ScannerSurface else ScannerAmberBg,
                    border = BorderStroke(
                        1.dp,
                        if (row.mathDiscrepancyConfirmed) ScannerDivider else ScannerAmberBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Math check: Calc ${formatInr(rowMathIssue.calculatedTotal)} vs Bill ${formatInr(rowMathIssue.billHintTotal)}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (row.mathDiscrepancyConfirmed) ScannerSlateMid else ScannerAmberText,
                            modifier = Modifier.weight(1f)
                        )
                        if (!row.mathDiscrepancyConfirmed) {
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, ScannerAmberBorder),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .clickable { onUpdate(row.copy(mathDiscrepancyConfirmed = true)) }
                            ) {
                                Text(
                                    text = "Verify OK",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ScannerAmberText,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        } else {
                            Text(
                                text = "Verified ✓",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = ScannerEmeraldText
                            )
                        }
                    }
                }
            }

            // Row 5: Live Taxable & CGST/SGST or IGST breakdown
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = buildString {
                        append("Taxable: ${formatInr(row.taxableAmount)}")
                        if (row.detectedMrp > 0.0) {
                            append(" • MRP ${formatInr(row.detectedMrp)}")
                        }
                    },
                    fontSize = 10.sp,
                    color = ScannerSlateMid
                )
                Text(
                    text = if (isInterState) {
                        "IGST ${row.gstPercent}%: ${formatInr(row.gstAmount)}"
                    } else {
                        val half = row.gstPercent / 2.0
                        val halfLabel = if (half % 1.0 == 0.0) half.toInt().toString() else String.format(Locale.US, "%.1f", half)
                        "CGST $halfLabel% + SGST $halfLabel%: ${formatInr(row.gstAmount)}"
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = ScannerEmeraldText
                )
            }
        }
    }
}

@Composable
private fun CompactFieldBox(
    label: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(ScannerSurface)
            .border(1.dp, SlateBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = SlateMuted
        )
        content()
    }
}

@Composable
private fun CompactNumericInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    CompactFieldBox(label = label, modifier = modifier) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            textStyle = TextStyle(
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = ScannerSlateDark
            ),
            cursorBrush = SolidColor(Primary),
            decorationBox = { inner ->
                if (value.isEmpty()) {
                    Text("0", fontSize = 13.sp, color = SlateMuted)
                }
                inner()
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun InventoryQuickMatchDialog(
    initialQuery: String,
    stockItems: List<StockItemEntity>,
    isPurchase: Boolean,
    onDismiss: () -> Unit,
    onSelectStock: (StockItemEntity) -> Unit
) {
    var searchQuery by remember(initialQuery) { mutableStateOf("") }
    val filtered = remember(searchQuery, stockItems, initialQuery) {
        val active = stockItems.filter { !it.isDeleted }
        if (searchQuery.isBlank()) {
            // Sort by similarity to scanned name first so likely matches appear at the top!
            active.sortedByDescending { stock ->
                OfflineBillParser.computeSimilarityScore(initialQuery, "", stock)
            }
        } else {
            val q = searchQuery.trim().lowercase(Locale.US)
            active.filter { stock ->
                stock.name.lowercase(Locale.US).contains(q) ||
                    stock.itemCode.lowercase(Locale.US).contains(q) ||
                    stock.hsnCode.lowercase(Locale.US).contains(q) ||
                    stock.brand.lowercase(Locale.US).contains(q)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Text("Match Inventory Product", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search product name, SKU or HSN...", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (filtered.isEmpty()) {
                    Text(
                        text = "No matching inventory items found.",
                        fontSize = 12.sp,
                        color = SlateMuted,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filtered, key = { it.id }) { stock ->
                            val price = resolveInventoryUnitPrice(stock, isPurchase)
                            val conflicts = ProductSpecGuard.detectConflicts(initialQuery, stock)
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (conflicts.isNotEmpty()) ScannerRoseBg else ScannerSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (conflicts.isNotEmpty()) ScannerRoseBorder else ScannerDivider
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onSelectStock(stock) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stock.name,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ScannerSlateDark,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "HSN: ${stock.hsnCode.ifBlank { "-" }} • GST ${stock.gstRate}% • Stock: ${formatCompactNum(stock.stockQuantity)} ${stock.unit.ifBlank { "PCS" }}",
                                            fontSize = 10.sp,
                                            color = ScannerSlateMid
                                        )
                                        if (conflicts.isNotEmpty()) {
                                            Text(
                                                text = "⚠ ${conflicts.first().toShortMessage()}",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = ScannerRose,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (price > 0.0) formatInr(price) else "Rate N/A",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (price > 0.0) Primary else SlateMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

private fun filterDecimalInput(raw: String): String {
    val sb = StringBuilder()
    var seenDot = false
    for (ch in raw) {
        if (ch.isDigit()) {
            sb.append(ch)
        } else if (ch == '.' && !seenDot) {
            seenDot = true
            sb.append(ch)
        }
    }
    return sb.toString()
}

private fun formatCompactNum(v: Double): String {
    return if (kotlin.math.abs(v - v.roundToInt()) < 0.005) {
        v.roundToInt().toString()
    } else {
        String.format(Locale.US, "%.2f", v)
    }
}
