package com.example.ui.screens.settings

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.provider.OpenableColumns
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FormatAlignLeft
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BankAccountEntity
import com.example.data.FirmSettingsEntity
import com.example.data.PartyEntity
import com.example.data.StockItemEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherLineItemEntity
import com.example.data.VoucherType
import com.example.ui.theme.InterFontFamily
import com.example.util.InvoicePdfPrinter
import com.example.util.PrintColumnMasterLocks
import com.example.util.WindowsPrintCatalog
import com.example.util.WindowsPrintSettings
import com.example.viewmodel.CompanyProfile
import kotlinx.coroutines.delay
import java.io.ByteArrayOutputStream
import kotlin.math.min

private const val PREF_KEY_PRINT = "print_settings"

// Exact Palette from Uploaded Print Settings Mobile HTML
private val PrBlue50 = Color(0xFFEFF6FF)
private val PrBlue100 = Color(0xFFDBEAFE)
private val PrBlue200 = Color(0xFFBFDBFE)
private val PrBlue600 = Color(0xFF2563EB)
private val PrBlue700 = Color(0xFF1D4ED8)
private val PrBlue800 = Color(0xFF1E40AF)
private val PrBlue900 = Color(0xFF1E3A8A)

private val PrSlate50 = Color(0xFFF8FAFC)
private val PrSlate100 = Color(0xFFF1F5F9)
private val PrSlate200 = Color(0xFFE2E8F0)
private val PrSlate300 = Color(0xFFCBD5E1)
private val PrSlate500 = Color(0xFF64748B)
private val PrSlate600 = Color(0xFF475569)
private val PrSlate700 = Color(0xFF334155)
private val PrSlate800 = Color(0xFF1E293B)
private val PrSlate900 = Color(0xFF0F172A)

private val PrEmerald50 = Color(0xFFECFDF5)
private val PrEmerald100 = Color(0xFFD1FAE5)
private val PrEmerald200 = Color(0xFFA7F3D0)
private val PrEmerald300 = Color(0xFF6EE7B7)
private val PrEmerald400 = Color(0xFF34D399)
private val PrEmerald500 = Color(0xFF10B981)
private val PrEmerald700 = Color(0xFF047857)
private val PrEmerald800 = Color(0xFF065F46)

private val PrIndigo50 = Color(0xFFEEF2FF)
private val PrIndigo700 = Color(0xFF4338CA)
private val PrAmber50 = Color(0xFFFFFBEB)
private val PrAmber700 = Color(0xFFB45309)
private val PrPurple50 = Color(0xFFFAF5FF)
private val PrPurple700 = Color(0xFF7E22CE)
private val PrRed100 = Color(0xFFFEE2E2)
private val PrRed700 = Color(0xFFB91C1C)

@Immutable
data class PrintColumnUiItem(
    val key: String,
    val label: String,
    val widthPx: String,
    val visible: Boolean,
    val badge: String? = null,
    val required: Boolean = false,
    val masterOff: Boolean = false,
    val category: String = "Pricing & GST"
)

private val HEADING_FIELDS: List<Triple<String, String, String?>> = listOf(
    Triple("SALE_INVOICE", "Taxable GST Sale Invoice", "CGST Rule 46 — Cannot use \"Bill of Supply\""),
    Triple("BILL_OF_SUPPLY", "Exempt / Composition Bill of Supply", "CGST Rule 49 — Cannot use \"Tax Invoice\""),
    Triple("PURCHASE_BILL", "Purchase Bill / Tax Invoice", null),
    Triple("CREDIT_NOTE", "Sales Return / Credit Note", null),
    Triple("DEBIT_NOTE", "Purchase Return / Debit Note", null),
    Triple("ESTIMATE", "Estimate / Quotation", null),
    Triple("PROFORMA", "Proforma Invoice", null),
    Triple("SALE_ORDER", "Sale Order", null),
    Triple("PURCHASE_ORDER", "Purchase Order", null),
    Triple("DELIVERY_CHALLAN", "Delivery Challan (Rule 55)", null),
    Triple("PAYMENT_IN", "Payment In Receipt Voucher", null),
    Triple("PAYMENT_OUT", "Payment Out Voucher", null)
)

private fun toUiColumns(
    configs: List<com.example.util.PrintColumnConfig>,
    masterLocks: PrintColumnMasterLocks
): List<PrintColumnUiItem> = WindowsPrintSettings.normalizeColumns(configs).map { c ->
    val isMasterOff = masterLocks.isMasterOff(c.key)
    PrintColumnUiItem(
        key = c.key,
        label = c.title,
        widthPx = "${c.width} px",
        visible = if (c.key == "col_name") true else (c.show && !isMasterOff),
        badge = when {
            c.key == "col_name" -> "Required"
            c.key == "col_hsn" -> "HSN Col"
            isMasterOff -> "Master OFF"
            else -> null
        },
        required = c.key == "col_name",
        masterOff = isMasterOff,
        category = c.category
    )
}

private fun defaultUiColumns(masterLocks: PrintColumnMasterLocks = PrintColumnMasterLocks()): List<PrintColumnUiItem> =
    toUiColumns(WindowsPrintSettings.defaultPrintColumns(), masterLocks)

@Composable
fun SettingsPrintScreen(
    companyName: String,
    gstin: String,
    firmSettings: FirmSettingsEntity = FirmSettingsEntity("local_0"),
    companyProfile: CompanyProfile? = null,
    primaryBank: BankAccountEntity? = null,
    vouchers: List<VoucherEntity> = emptyList(),
    voucherLineItems: List<VoucherLineItemEntity> = emptyList(),
    parties: List<PartyEntity> = emptyList(),
    stockItems: List<StockItemEntity> = emptyList(),
    onUpdateFirmSettings: ((FirmSettingsEntity) -> Unit)? = null,
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val initialWin = remember(firmSettings.firmKey, firmSettings.updatedAt) {
        WindowsPrintSettings.loadForFirm(context, firmSettings, firmSettings.firmKey)
    }
    val masterLocks = remember(firmSettings.firmKey, firmSettings.updatedAt) {
        WindowsPrintSettings.loadMasterColumnLocks(context, firmSettings, firmSettings.firmKey)
    }

    // Section 2: Printer Hardware & Output
    var isThermalPrinter by remember(initialWin) { mutableStateOf(initialWin.isThermal) }
    var selectedTemplateId by remember(initialWin) { mutableStateOf(initialWin.templateId) }
    var masterPageSizeLabel by remember(initialWin) {
        mutableStateOf(
            when {
                initialWin.isThermal && initialWin.effectiveThermalWidth == "58mm" -> "Thermal 58mm Roll"
                initialWin.isThermal -> "Thermal 80mm Roll (Auto-Cut)"
                initialWin.effectiveMasterOption == "A4_LANDSCAPE" -> "A4 Landscape (297 x 210 mm)"
                initialWin.effectiveMasterOption == "A5_PORTRAIT" -> "A5 Portrait (148 x 210 mm)"
                initialWin.effectiveMasterOption == "A5_LANDSCAPE" -> "A5 Landscape (210 x 148 mm)"
                else -> "A4 Portrait (210 x 297 mm)"
            }
        )
    }
    var companyNameSize by remember(initialWin) { mutableStateOf(initialWin.companyNameSize) }
    var invoiceTextSize by remember(initialWin) {
        mutableStateOf(
            when {
                initialWin.invoiceTextSize.contains("8") -> "Compact (8pt)"
                initialWin.invoiceTextSize.contains("11") -> "Large / Spacious (11pt)"
                else -> "Standard / Medium (9.5pt)"
            }
        )
    }

    // Section 3: Header Metadata & Brand
    var printLegalName by remember(initialWin) { mutableStateOf(initialWin.printLegalName) }
    var includeGstin by remember(initialWin) { mutableStateOf(initialWin.includeGstin) }
    var includeContactEmail by remember(initialWin) { mutableStateOf(initialWin.includeContactEmail) }
    var copyStampMode by remember(initialWin) { mutableStateOf(initialWin.copyStampMode) }
    var topMarginMm by remember(initialWin) { mutableIntStateOf(initialWin.topMarginMm) }
    var docTitles by remember(initialWin) { mutableStateOf(initialWin.docTitles) }

    // Section 4: Line Item Matrix & Table
    var stretchItemTable by remember(initialWin) { mutableStateOf(initialWin.stretchItemTable) }
    var showProductImage by remember(initialWin) { mutableStateOf(initialWin.showProductImage) }
    var showQuantitySummation by remember(initialWin) { mutableStateOf(initialWin.showQuantitySummation) }
    var displayDecimals by remember(initialWin) { mutableStateOf(initialWin.displayDecimals) }
    var minLineRows by remember(initialWin) { mutableIntStateOf(initialWin.minLineRows) }
    var uiColumns by remember(initialWin, masterLocks) {
        mutableStateOf(toUiColumns(initialWin.columns, masterLocks))
    }

    // Section 5: Financial Totals & Legal Clauses
    var displayTaxSummary by remember(initialWin) { mutableStateOf(initialWin.displayTaxSummary) }
    var printAmountInWords by remember(initialWin) { mutableStateOf(initialWin.printAmountInWords) }
    var includeYouSavedBanner by remember(initialWin) { mutableStateOf(initialWin.includeYouSavedBanner) }
    var showTotalMrpDiscount by remember(initialWin) { mutableStateOf(initialWin.showTotalMrpDiscount) }
    var showBankQr by remember(initialWin) { mutableStateOf(initialWin.showBankQr) }
    var printTerms by remember(initialWin) { mutableStateOf(initialWin.printTerms) }
    var defaultTermsText by remember(initialWin) { mutableStateOf(initialWin.defaultTermsText) }
    var printDispatchVerification by remember(initialWin) { mutableStateOf(initialWin.printDispatchVerification) }
    var showSignatoryBox by remember(initialWin) { mutableStateOf(initialWin.showSignatoryBox) }
    var signatoryName by remember(initialWin) { mutableStateOf(initialWin.authSignatoryName.ifBlank { "Authorized Signatory" }) }
    var signatoryRole by remember(initialWin) { mutableStateOf(initialWin.signatoryRole) }
    var signatoryActive by remember(initialWin) { mutableStateOf(initialWin.signatoryActive) }
    var signatureImage by remember(initialWin) { mutableStateOf(initialWin.signatureImage) }
    var signatureFileName by remember(initialWin) { mutableStateOf(initialWin.signatureFileName) }
    var preparedByName by remember(initialWin) { mutableStateOf(initialWin.preparedByName) }
    var checkedByName by remember(initialWin) { mutableStateOf(initialWin.checkedByName) }

    // Modals & Toast
    var hasUnsavedChanges by remember(initialWin) { mutableStateOf(false) }
    var toastMsg by remember { mutableStateOf<String?>(null) }
    var showResetConfirmDialog by remember { mutableStateOf(false) }
    var showCatalogModal by remember { mutableStateOf(false) }
    var showHeadingsModal by remember { mutableStateOf(false) }
    var showColumnsModal by remember { mutableStateOf(false) }
    var showSignatoryModal by remember { mutableStateOf(false) }
    var showPdfPreviewDialog by remember { mutableStateOf(false) }

    // Zero-permission Android Photo Picker for Authorized Signature Stamp (PNG/JPEG/WebP, max 2 MB)
    val signaturePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Unable to read selected image")
            if (rawBytes.size > 2 * 1024 * 1024) {
                toastMsg = "Image exceeds 2 MB limit. Please select a smaller signature PNG."
                return@runCatching
            }
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                ?: throw IllegalStateException("Unsupported image format")
            val maxW = 540
            val scaled = if (decoded.width > maxW) {
                val ratio = maxW.toFloat() / decoded.width.toFloat()
                Bitmap.createScaledBitmap(decoded, maxW, (decoded.height * ratio).toInt().coerceAtLeast(1), true)
            } else decoded
            val pngBytes = ByteArrayOutputStream().use { baos ->
                scaled.compress(Bitmap.CompressFormat.PNG, 95, baos)
                baos.toByteArray()
            }
            val encoded = "data:image/png;base64," + Base64.encodeToString(pngBytes, Base64.NO_WRAP)
            val resolvedName = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }?.takeIf { it.isNotBlank() } ?: "signature_stamp.png"

            signatureImage = encoded
            signatureFileName = resolvedName
            hasUnsavedChanges = true
            toastMsg = "Signature uploaded: $resolvedName"
        }.onFailure { err ->
            toastMsg = "Signature upload failed: ${err.message ?: "error"}"
        }
    }

    val signaturePreviewBitmap = remember(signatureImage) {
        InvoicePdfPrinter.loadBitmapFromUriOrBase64(context, signatureImage)
    }

    LaunchedEffect(toastMsg) {
        if (toastMsg != null) {
            delay(2300)
            toastMsg = null
        }
    }

    fun buildCurrentSettings(
        overrideDocTitles: Map<String, String> = docTitles,
        overrideColumns: List<PrintColumnUiItem> = uiColumns
    ): WindowsPrintSettings {
        val resolvedMaster = when {
            masterPageSizeLabel.contains("A5") && masterPageSizeLabel.contains("Landscape") -> "A5_LANDSCAPE"
            masterPageSizeLabel.contains("A5") -> "A5_PORTRAIT"
            masterPageSizeLabel.contains("Landscape") || selectedTemplateId == "landscape" -> "A4_LANDSCAPE"
            else -> "A4_PORTRAIT"
        }
        val resolvedThermalW = if (selectedTemplateId == "thermal_2inch" || masterPageSizeLabel.contains("58")) "58mm" else "80mm"
        val cols = overrideColumns.map { c ->
            com.example.util.PrintColumnConfig(
                key = c.key,
                title = c.label,
                show = if (c.required) true else c.visible,
                width = c.widthPx.filter { it.isDigit() }.toIntOrNull()?.coerceIn(20, 500) ?: 85,
                category = c.category
            )
        }
        return WindowsPrintSettings(
            printerType = if (isThermalPrinter) "thermal" else "laser",
            templateId = selectedTemplateId,
            thermalWidth = resolvedThermalW,
            masterOption = resolvedMaster,
            companyNameSize = companyNameSize,
            invoiceTextSize = invoiceTextSize,
            topMarginMm = topMarginMm.coerceIn(0, 50),
            printLegalName = printLegalName,
            printLogo = initialWin.printLogo,
            includeGstin = includeGstin,
            includeContactEmail = includeContactEmail,
            copyStampMode = copyStampMode,
            stretchItemTable = stretchItemTable,
            showProductImage = showProductImage,
            showQuantitySummation = showQuantitySummation,
            displayDecimals = displayDecimals,
            displayDecimalPlaces = if (displayDecimals) initialWin.displayDecimalPlaces.coerceIn(1, 4) else 0,
            minLineRows = minLineRows.coerceIn(0, 50),
            displayTaxSummary = displayTaxSummary,
            printAmountInWords = printAmountInWords,
            includeYouSavedBanner = includeYouSavedBanner,
            showTotalMrpDiscount = showTotalMrpDiscount,
            showBankQr = showBankQr,
            printTerms = printTerms,
            defaultTermsText = defaultTermsText,
            printDispatchVerification = printDispatchVerification,
            showSignatoryBox = showSignatoryBox,
            showRoundOffLine = initialWin.showRoundOffLine,
            showPrevClosingBal = initialWin.showPrevClosingBal,
            showDeclaration = initialWin.showDeclaration,
            authSignatoryName = signatoryName,
            signatoryRole = signatoryRole,
            signatoryActive = signatoryActive,
            signatureImage = signatureImage,
            signatureFileName = signatureFileName,
            preparedByName = preparedByName,
            checkedByName = checkedByName,
            docTitles = overrideDocTitles,
            columns = cols,
            updatedAt = System.currentTimeMillis()
        )
    }

    fun applyFullDefaults() {
        val def = WindowsPrintSettings()
        isThermalPrinter = def.isThermal
        selectedTemplateId = def.templateId
        masterPageSizeLabel = "A4 Portrait (210 x 297 mm)"
        companyNameSize = def.companyNameSize
        invoiceTextSize = "Standard / Medium (9.5pt)"
        printLegalName = def.printLegalName
        includeGstin = def.includeGstin
        includeContactEmail = def.includeContactEmail
        copyStampMode = def.copyStampMode
        topMarginMm = def.topMarginMm
        docTitles = WindowsPrintSettings.DEFAULT_DOC_TITLES
        stretchItemTable = def.stretchItemTable
        showProductImage = def.showProductImage
        showQuantitySummation = def.showQuantitySummation
        displayDecimals = def.displayDecimals
        minLineRows = def.minLineRows
        uiColumns = defaultUiColumns(masterLocks)
        displayTaxSummary = def.displayTaxSummary
        printAmountInWords = def.printAmountInWords
        includeYouSavedBanner = def.includeYouSavedBanner
        showTotalMrpDiscount = def.showTotalMrpDiscount
        showBankQr = def.showBankQr
        printTerms = def.printTerms
        defaultTermsText = def.defaultTermsText
        printDispatchVerification = def.printDispatchVerification
        showSignatoryBox = def.showSignatoryBox
        signatoryName = def.authSignatoryName
        signatoryRole = def.signatoryRole
        signatoryActive = def.signatoryActive
        signatureImage = null
        signatureFileName = ""
        preparedByName = ""
        checkedByName = ""
        hasUnsavedChanges = true
        toastMsg = "All print settings reset to defaults"
    }

    fun persistAll(
        overrideDocTitles: Map<String, String> = docTitles,
        overrideColumns: List<PrintColumnUiItem> = uiColumns,
        customToast: String = "All print layout preferences saved & synced!"
    ) {
        val settings = buildCurrentSettings(
            overrideDocTitles = overrideDocTitles,
            overrideColumns = overrideColumns
        )
        val payload = settings.toJson()
        SettingsPrefsStore.saveJson(context, PREF_KEY_PRINT, payload, firmSettings.firmKey)
        onUpdateFirmSettings?.invoke(
            firmSettings.copy(
                extraSettingsJson = SettingsPrefsStore.mergeExtraSettingJson(
                    firmSettings.extraSettingsJson,
                    "printSettings",
                    payload
                ),
                updatedAt = System.currentTimeMillis()
            )
        )
        hasUnsavedChanges = false
        toastMsg = customToast
        onShowFeedback(customToast)
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.White)) {
        Scaffold(
            containerColor = PrSlate50,
            topBar = {
                // BEGIN: MainHeader
                Surface(color = Color.White, shadowElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.statusBarsPadding()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                IconButton(onClick = onBack, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Go back", tint = PrSlate700, modifier = Modifier.size(20.dp))
                                }
                                Spacer(Modifier.width(4.dp))
                                Column {
                                    Text("Print Settings", fontFamily = InterFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = PrSlate900, lineHeight = 18.sp)
                                    Text("Templates, printer layouts & print output", fontFamily = InterFontFamily, fontSize = 10.sp, color = PrSlate500, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = PrSlate50,
                                border = BorderStroke(1.dp, PrSlate200)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(PrEmerald500))
                                    Text(
                                        text = companyName.uppercase(),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = PrSlate800,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 88.dp)
                                    )
                                    Icon(Icons.Rounded.KeyboardArrowDown, null, tint = PrSlate500, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                        HorizontalDivider(color = PrSlate200)
                    }
                }
            },
            bottomBar = {
                // BEGIN: StickyFooterSaveBar
                Surface(color = Color.White, shadowElevation = 8.dp, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.navigationBarsPadding()) {
                        HorizontalDivider(color = PrSlate200)
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(if (hasUnsavedChanges) Color(0xFFF59E0B) else PrEmerald500))
                                Column {
                                    Text(if (hasUnsavedChanges) "Unsaved changes" else "All changes saved", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = PrSlate800, lineHeight = 16.sp)
                                    Text("Auto-sync with cloud ledger", fontSize = 10.sp, color = PrSlate500)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, PrSlate300),
                                    modifier = Modifier.testTag("print_cancel_btn").clickable {
                                        hasUnsavedChanges = false
                                        onBack()
                                    }
                                ) {
                                    Text("Cancel", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = PrSlate700, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = PrBlue900,
                                    shadowElevation = 1.dp,
                                    modifier = Modifier.testTag("print_save_changes_btn").clickable { persistAll() }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                        Text("Save Changes", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // ==================== SECTION 1: COMPLIANCE ENGINE CARD ====================
                item(key = "sec1_compliance") {
                    PrCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                Box(
                                    modifier = Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)).background(PrBlue50).border(1.dp, PrBlue200, RoundedCornerShape(8.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Description, null, tint = PrBlue700, modifier = Modifier.size(16.dp))
                                }
                                Column {
                                    Text("Tax Invoice Template Engine", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrSlate900)
                                    Text("Print Compliance Rules Engine", fontSize = 10.sp, fontWeight = FontWeight.Medium, color = PrSlate500)
                                }
                            }
                            Surface(shape = RoundedCornerShape(999.dp), color = PrEmerald100, border = BorderStroke(1.dp, PrEmerald300)) {
                                Text("V2.4 ACTIVE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PrEmerald800, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = PrSlate100)
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, PrSlate300),
                                modifier = Modifier.weight(1f).testTag("print_reset_defaults_btn").clickable {
                                    showResetConfirmDialog = true
                                }
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Refresh, null, tint = PrSlate500, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Reset Defaults", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = PrSlate700)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = PrBlue700,
                                shadowElevation = 1.dp,
                                modifier = Modifier.weight(1f).testTag("print_pdf_preview_btn").clickable { showPdfPreviewDialog = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.PictureAsPdf, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("PDF Preview", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                                }
                            }
                        }
                    }
                }

                // ==================== SECTION 2: PRINTER HARDWARE & OUTPUT ====================
                item(key = "sec2_hardware") {
                    PrCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)).background(PrIndigo50),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Print, null, tint = PrIndigo700, modifier = Modifier.size(16.dp))
                                }
                                Column {
                                    Text("Printer Hardware & Output", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrSlate900)
                                    Text("Output Template Architecture", fontSize = 10.sp, color = PrSlate500)
                                }
                            }
                            Text(
                                text = "Browse Formats",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PrBlue700,
                                modifier = Modifier.clickable { showCatalogModal = true }
                            )
                        }

                        Spacer(Modifier.height(10.dp))
                        // Segmented Printer Type Tab
                        Surface(shape = RoundedCornerShape(8.dp), color = PrSlate100, modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (!isThermalPrinter) Color.White else Color.Transparent,
                                    shadowElevation = if (!isThermalPrinter) 1.dp else 0.dp,
                                    modifier = Modifier.weight(1f).clickable {
                                        isThermalPrinter = false
                                        if (selectedTemplateId.startsWith("thermal")) selectedTemplateId = "modern"
                                        if (masterPageSizeLabel.contains("Thermal")) masterPageSizeLabel = "A4 Portrait (210 x 297 mm)"
                                        hasUnsavedChanges = true
                                    }
                                ) {
                                    Text(
                                        text = "Office Laser / Inkjet",
                                        fontSize = 10.sp,
                                        fontWeight = if (!isThermalPrinter) FontWeight.Bold else FontWeight.Medium,
                                        color = if (!isThermalPrinter) PrSlate900 else PrSlate600,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isThermalPrinter) Color.White else Color.Transparent,
                                    shadowElevation = if (isThermalPrinter) 1.dp else 0.dp,
                                    modifier = Modifier.weight(1f).clickable {
                                        isThermalPrinter = true
                                        if (!selectedTemplateId.startsWith("thermal")) selectedTemplateId = "thermal_3inch"
                                        masterPageSizeLabel = "Thermal 80mm Roll (Auto-Cut)"
                                        hasUnsavedChanges = true
                                    }
                                ) {
                                    Text(
                                        text = "Thermal Roll (58/80mm)",
                                        fontSize = 10.sp,
                                        fontWeight = if (isThermalPrinter) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isThermalPrinter) PrSlate900 else PrSlate600,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        Text("Choose Document Architecture", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrSlate800)
                        Spacer(Modifier.height(6.dp))

                        if (isThermalPrinter) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PrTemplateTile("Thermal 80mm (3-Inch)", selectedTemplateId == "thermal_3inch", Modifier.weight(1f)) {
                                    selectedTemplateId = "thermal_3inch"
                                    masterPageSizeLabel = "Thermal 80mm Roll (Auto-Cut)"
                                    hasUnsavedChanges = true
                                }
                                PrTemplateTile("Thermal 58mm (2-Inch)", selectedTemplateId == "thermal_2inch", Modifier.weight(1f)) {
                                    selectedTemplateId = "thermal_2inch"
                                    masterPageSizeLabel = "Thermal 58mm Roll"
                                    hasUnsavedChanges = true
                                }
                            }
                        } else {
                            // Exact 5 Laser Architecture Cards (2x2 + 1 Spanning Card)
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PrTemplateTile("Tally Classical", selectedTemplateId == "tally", Modifier.weight(1f)) {
                                        selectedTemplateId = "tally"; hasUnsavedChanges = true
                                    }
                                    PrTemplateTile("Landscape Ledger", selectedTemplateId == "landscape", Modifier.weight(1f)) {
                                        selectedTemplateId = "landscape"
                                        masterPageSizeLabel = "A4 Landscape (297 x 210 mm)"
                                        hasUnsavedChanges = true
                                    }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PrTemplateTile("Modern B2B GST", selectedTemplateId == "modern", Modifier.weight(1f)) {
                                        selectedTemplateId = "modern"; hasUnsavedChanges = true
                                    }
                                    PrTemplateTile("Minimal Tax", selectedTemplateId == "minimal", Modifier.weight(1f)) {
                                        selectedTemplateId = "minimal"; hasUnsavedChanges = true
                                    }
                                }
                                PrTemplateTile("Executive Theme", selectedTemplateId == "executive", Modifier.fillMaxWidth()) {
                                    selectedTemplateId = "executive"; hasUnsavedChanges = true
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = PrSlate100)
                        Spacer(Modifier.height(10.dp))

                        PrSelectDropdown(
                            label = "Master Page Size & Orientation",
                            selected = masterPageSizeLabel,
                            options = listOf(
                                "A4 Portrait (210 x 297 mm)",
                                "A4 Landscape (297 x 210 mm)",
                                "A5 Portrait (148 x 210 mm)",
                                "A5 Landscape (210 x 148 mm)",
                                "Thermal 80mm Roll (Auto-Cut)",
                                "Thermal 58mm Roll"
                            ),
                            onSelect = {
                                masterPageSizeLabel = it
                                if (it.contains("Thermal")) {
                                    isThermalPrinter = true
                                    selectedTemplateId = if (it.contains("58")) "thermal_2inch" else "thermal_3inch"
                                } else {
                                    isThermalPrinter = false
                                    if (selectedTemplateId.startsWith("thermal")) selectedTemplateId = "modern"
                                }
                                hasUnsavedChanges = true
                            }
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrSelectDropdown(
                                label = "Company Name Size",
                                selected = companyNameSize,
                                options = listOf("Small (11pt)", "Medium (13pt)", "Large (16pt)"),
                                onSelect = { companyNameSize = it; hasUnsavedChanges = true },
                                modifier = Modifier.weight(1f)
                            )
                            PrSelectDropdown(
                                label = "Invoice Text Size",
                                selected = invoiceTextSize,
                                options = listOf("Compact (8pt)", "Standard / Medium (9.5pt)", "Large / Spacious (11pt)"),
                                onSelect = { invoiceTextSize = it; hasUnsavedChanges = true },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // ==================== SECTION 3: HEADER METADATA & BRAND ====================
                item(key = "sec3_header_meta") {
                    PrCard {
                        PrSectionHeader(Icons.Rounded.FormatAlignLeft, PrAmber50, PrAmber700, "Header Metadata & Brand", "Business identification & legal masthead")
                        PrToggleRow("Print Company Legal Name", "Display registered trade alias & legal entity name", printLegalName) { printLegalName = it; hasUnsavedChanges = true }
                        HorizontalDivider(color = PrSlate100)
                        PrToggleRow("Include GSTIN / State Code", "Mandatory supplier identity with 2-digit state code", includeGstin, mandatoryBadge = true) { includeGstin = it; hasUnsavedChanges = true }
                        HorizontalDivider(color = PrSlate100)
                        PrToggleRow("Registered Contact & Email", "Include phone, WhatsApp support line & billing email", includeContactEmail) { includeContactEmail = it; hasUnsavedChanges = true }
                        HorizontalDivider(color = PrSlate100)

                        // Statutory Copy Marking Stamp
                        val copyOptions = listOf(
                            "NONE" to "None (Hide Copy Stamp)",
                            "ORIGINAL" to "Original for Recipient",
                            "DUPLICATE" to "Duplicate for Transporter",
                            "TRIPLICATE" to "Triplicate for Supplier"
                        )
                        val currentCopyLabel = copyOptions.firstOrNull { it.first == copyStampMode }?.second ?: copyOptions.first().second
                        Column(modifier = Modifier.padding(vertical = 8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Statutory Copy Marking Stamp", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = PrSlate800)
                                Text("Print copy stamp mark", fontSize = 10.sp, color = PrSlate500)
                            }
                            Spacer(Modifier.height(6.dp))
                            PrSelectDropdown(
                                label = null,
                                selected = currentCopyLabel,
                                options = copyOptions.map { it.second },
                                accentBorder = true,
                                onSelect = { lbl ->
                                    copyStampMode = copyOptions.firstOrNull { it.second == lbl }?.first ?: "NONE"
                                    hasUnsavedChanges = true
                                }
                            )
                        }
                        HorizontalDivider(color = PrSlate100)

                        // Top Margin Stepper
                        PrStepperRow(
                            title = "Top Margin Spacing (Header Offset)",
                            subtitle = "Accommodate pre-printed bill stationary",
                            valueText = "$topMarginMm mm",
                            onDecrement = { if (topMarginMm > 0) { topMarginMm -= 1; hasUnsavedChanges = true } },
                            onIncrement = { if (topMarginMm < 50) { topMarginMm += 1; hasUnsavedChanges = true } }
                        )

                        Spacer(Modifier.height(8.dp))
                        // Customize Document Titles & Aliases Button
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = PrSlate50,
                            border = BorderStroke(1.dp, PrSlate200),
                            modifier = Modifier.fillMaxWidth().clickable { showHeadingsModal = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Customize Document Titles & Aliases", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrSlate800, modifier = Modifier.weight(1f))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Surface(shape = RoundedCornerShape(4.dp), color = PrBlue100) {
                                        Text("12 Configured", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PrBlue800, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                    }
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = PrSlate500, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                // ==================== SECTION 4: LINE ITEM MATRIX & TABLE ====================
                item(key = "sec4_matrix") {
                    PrCard {
                        PrSectionHeader(Icons.Rounded.GridOn, PrPurple50, PrPurple700, "Line Item Matrix & Table", "Grid density & product breakdown columns")
                        PrToggleRow("Stretch Item Table Across Full Sheet", "Eliminate bottom blank gap on multi-page invoices", stretchItemTable) { stretchItemTable = it; hasUnsavedChanges = true }
                        HorizontalDivider(color = PrSlate100)
                        PrToggleRow("Show Product Image on Print", "Thumbnail 32x32px alongside description (consumes ink)", showProductImage) { showProductImage = it; hasUnsavedChanges = true }
                        HorizontalDivider(color = PrSlate100)
                        PrToggleRow("Total Unit Quantity Summation", "Display aggregated PCS / KGS total in table footer", showQuantitySummation) { showQuantitySummation = it; hasUnsavedChanges = true }
                        HorizontalDivider(color = PrSlate100)
                        PrToggleRow("Display Decimals (up to 2 places)", "Print ₹0.00 exact paise without truncation", displayDecimals) { displayDecimals = it; hasUnsavedChanges = true }
                        HorizontalDivider(color = PrSlate100)
                        PrStepperRow(
                            title = "Enforce Minimum Line Rows",
                            subtitle = "Default blank padding for aesthetics",
                            valueText = "$minLineRows Rows",
                            onDecrement = { if (minLineRows > 0) { minLineRows -= 1; hasUnsavedChanges = true } },
                            onIncrement = { if (minLineRows < 50) { minLineRows += 1; hasUnsavedChanges = true } }
                        )
                        Spacer(Modifier.height(8.dp))
                        // Active Column Layout Row
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = PrSlate50,
                            border = BorderStroke(1.dp, PrSlate200),
                            modifier = Modifier.fillMaxWidth().testTag("print_columns_row_btn").clickable { showColumnsModal = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Rounded.Menu, null, tint = PrBlue700, modifier = Modifier.size(15.dp))
                                    Text("Active Column Layout (${uiColumns.count { it.visible }} Selected)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrSlate800)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Reorder", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PrBlue700)
                                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = PrBlue700, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }

                // ==================== SECTION 5: FINANCIAL TOTALS & LEGAL CLAUSES ====================
                item(key = "sec5_totals_legal") {
                    PrCard {
                        PrSectionHeader(Icons.Rounded.CurrencyRupee, PrEmerald50, PrEmerald700, "Financial Totals & Legal Clauses", "Tax summary, banking details & signature verification")

                        Spacer(Modifier.height(6.dp))
                        Text("SUB-SECTION A: TAX & AMOUNT BREAKDOWN", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PrBlue900)
                        PrToggleRow("Display Tax Slabs Summary (HSN/SAC)", "Separate CGST, SGST, IGST rate-wise values", displayTaxSummary) { displayTaxSummary = it; hasUnsavedChanges = true }
                        HorizontalDivider(color = PrSlate100)
                        PrToggleRow("Print Amount in Words (Indian Currency)", "e.g., \"INR Twenty Two Thousand Three Hundred...\"", printAmountInWords) { printAmountInWords = it; hasUnsavedChanges = true }
                        HorizontalDivider(color = PrSlate100)
                        PrToggleRow("Include 'You Saved' Rebate Banner", "Highlight total customer trade discount savings", includeYouSavedBanner) { includeYouSavedBanner = it; hasUnsavedChanges = true }
                        HorizontalDivider(color = PrSlate100)
                        PrToggleRow("Show Total MRP & Gross Total", "Print pre-discount MRP and gross summary", showTotalMrpDiscount) { showTotalMrpDiscount = it; hasUnsavedChanges = true }
                        HorizontalDivider(color = PrSlate100)
                        PrToggleRow("Show Bank QR Code & UPI Details", "Dynamic BharatPe/UPI QR for instant scan & pay", showBankQr) { showBankQr = it; hasUnsavedChanges = true }

                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = PrSlate100)
                        Spacer(Modifier.height(10.dp))

                        Text("SUB-SECTION B: LEGAL DISCLOSURES & SIGNATURE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PrBlue900)
                        PrToggleRow("Print Standard Terms & Conditions", "Goods once sold cannot be returned; local jurisdiction", printTerms) { printTerms = it; hasUnsavedChanges = true }
                        HorizontalDivider(color = PrSlate100)
                        PrToggleRow("Print Dispatch & Delivery Verification", "Include receiver's stamp & signature acknowledgment line", printDispatchVerification) { printDispatchVerification = it; hasUnsavedChanges = true }
                        HorizontalDivider(color = PrSlate100)
                        PrToggleRow("Authorized Signatory Box", "Company seal and digital sign area at bottom right", showSignatoryBox) { showSignatoryBox = it; hasUnsavedChanges = true }

                        Spacer(Modifier.height(10.dp))
                        // Signatory Profile Card & Upload Dropzone
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = PrSlate50,
                            border = BorderStroke(1.dp, PrSlate200),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Signatory Profile", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrSlate800)
                                    Text("Edit Profile", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PrBlue700, modifier = Modifier.testTag("print_signatory_edit_btn").clickable { showSignatoryModal = true })
                                }
                                Surface(shape = RoundedCornerShape(6.dp), color = Color.White, border = BorderStroke(1.dp, PrSlate200), modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.padding(8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                            val initials = signatoryName.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1).uppercase() }.ifBlank { "AS" }
                                            Box(
                                                modifier = Modifier.size(26.dp).clip(RoundedCornerShape(4.dp)).background(PrBlue100),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(initials, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PrBlue800)
                                            }
                                            Column {
                                                Text(signatoryName, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = PrSlate800, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(signatoryRole, fontSize = 10.sp, color = PrSlate500, maxLines = 1)
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = if (signatoryActive) PrEmerald50 else PrSlate100,
                                            border = BorderStroke(1.dp, if (signatoryActive) PrEmerald200 else PrSlate300)
                                        ) {
                                            Text(
                                                text = if (signatoryActive) "Active" else "Inactive",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (signatoryActive) PrEmerald700 else PrSlate600,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Authorized Signature Stamp (PNG)", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = PrSlate600)
                                        if (!signatureImage.isNullOrBlank()) {
                                            Text(
                                                text = "Remove",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = PrRed700,
                                                modifier = Modifier.clickable {
                                                    signatureImage = null
                                                    signatureFileName = ""
                                                    hasUnsavedChanges = true
                                                    toastMsg = "Signature stamp removed"
                                                }
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.5.dp, if (signaturePreviewBitmap != null) PrEmerald300 else PrSlate300),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("print_signature_upload_btn")
                                            .clickable {
                                                signaturePickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            if (signaturePreviewBitmap != null) {
                                                Image(
                                                    bitmap = signaturePreviewBitmap.asImageBitmap(),
                                                    contentDescription = "Uploaded Authorized Signature",
                                                    contentScale = ContentScale.Fit,
                                                    modifier = Modifier.height(46.dp).fillMaxWidth(0.75f)
                                                )
                                                Spacer(Modifier.height(6.dp))
                                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Text(signatureFileName.ifBlank { "signature_stamp.png" }, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PrBlue700, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Surface(shape = RoundedCornerShape(4.dp), color = PrEmerald50, border = BorderStroke(1.dp, PrEmerald200)) {
                                                        Text("Uploaded", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = PrEmerald700, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                                    }
                                                }
                                                Spacer(Modifier.height(2.dp))
                                                Text("Tap to replace • PNG, JPEG, WebP • Max 2 MB", fontSize = 10.sp, color = PrSlate500)
                                            } else {
                                                Icon(Icons.Rounded.CloudUpload, null, tint = PrSlate500, modifier = Modifier.size(22.dp))
                                                Spacer(Modifier.height(4.dp))
                                                Text("Upload Signature PNG / Stamp", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PrBlue700)
                                                Spacer(Modifier.height(3.dp))
                                                Text("PNG, JPEG, WebP • Max size: 2 MB", fontSize = 10.sp, color = PrSlate500)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Top Dark Pill Toast
        AnimatedVisibility(
            visible = toastMsg != null,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 52.dp)
        ) {
            Surface(shape = RoundedCornerShape(999.dp), color = PrSlate900, shadowElevation = 6.dp) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(PrEmerald400))
                    Text(toastMsg.orEmpty(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
            }
        }
    }

    // ==================== MODAL 1: BROWSE ALL 18 CERTIFIED FORMATS ====================
    if (showCatalogModal) {
        AlertDialog(
            onDismissRequest = { showCatalogModal = false },
            containerColor = Color.White,
            title = { Text("Certified PDF Layout Library (18 Formats)", fontWeight = FontWeight.Bold, fontSize = 14.sp) },
            text = {
                Column(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    WindowsPrintCatalog.CERTIFIED_TEMPLATES.forEach { tpl ->
                        val active = selectedTemplateId == tpl.id
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (active) PrBlue50 else PrSlate50,
                            border = BorderStroke(if (active) 1.5.dp else 1.dp, if (active) PrBlue700 else PrSlate200),
                            modifier = Modifier.fillMaxWidth().clickable(enabled = tpl.available) {
                                selectedTemplateId = tpl.id
                                if (tpl.id == "thermal_3inch") {
                                    isThermalPrinter = true; masterPageSizeLabel = "Thermal 80mm Roll (Auto-Cut)"
                                } else if (tpl.id == "thermal_2inch") {
                                    isThermalPrinter = true; masterPageSizeLabel = "Thermal 58mm Roll"
                                } else if (tpl.id == "landscape") {
                                    isThermalPrinter = false; masterPageSizeLabel = "A4 Landscape (297 x 210 mm)"
                                } else {
                                    isThermalPrinter = false
                                    if (masterPageSizeLabel.contains("Thermal")) masterPageSizeLabel = "A4 Portrait (210 x 297 mm)"
                                }
                                hasUnsavedChanges = true
                                showCatalogModal = false
                            }
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(tpl.name, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (tpl.available) PrSlate900 else PrSlate500)
                                    Surface(shape = RoundedCornerShape(4.dp), color = if (tpl.available) PrEmerald100 else PrSlate100) {
                                        Text(
                                            text = if (tpl.available) (if (active) "ACTIVE" else tpl.category) else "UNAVAILABLE",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (tpl.available) PrEmerald800 else PrSlate500,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(tpl.description, fontSize = 10.sp, color = PrSlate600)
                                Text("Paper: ${tpl.paperSizes.joinToString(", ")}", fontSize = 10.sp, color = PrSlate500)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showCatalogModal = false }, colors = ButtonDefaults.buttonColors(containerColor = PrBlue900)) { Text("Close") }
            }
        )
    }

    // ==================== MODAL 2: CUSTOMIZE DOCUMENT HEADINGS & ALIASES (12 FIELDS) ====================
    if (showHeadingsModal) {
        var draftTitles by remember(showHeadingsModal, docTitles) { mutableStateOf(docTitles) }
        AlertDialog(
            onDismissRequest = { showHeadingsModal = false },
            containerColor = Color.White,
            title = {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Customize Document Headings & Aliases", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = PrSlate900)
                        Text("Each transaction type uses its own heading across all PDFs.", fontSize = 10.sp, color = PrSlate500)
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, PrBlue600),
                        modifier = Modifier.size(26.dp).clickable { showHeadingsModal = false }
                    ) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Close, null, tint = PrBlue700, modifier = Modifier.size(14.dp)) }
                    }
                }
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HEADING_FIELDS.forEach { (key, label, hint) ->
                        Column {
                            Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PrSlate700)
                            Spacer(Modifier.height(3.dp))
                            Surface(shape = RoundedCornerShape(6.dp), color = Color.White, border = BorderStroke(1.dp, PrSlate300), modifier = Modifier.fillMaxWidth()) {
                                BasicTextField(
                                    value = draftTitles[key] ?: WindowsPrintSettings.DEFAULT_DOC_TITLES[key].orEmpty(),
                                    onValueChange = { v -> draftTitles = draftTitles.toMutableMap().apply { put(key, v.uppercase()) } },
                                    singleLine = true,
                                    textStyle = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = PrSlate900, fontFamily = InterFontFamily),
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 7.dp).testTag("heading_input_$key")
                                )
                            }
                            if (hint != null) {
                                Text(hint, fontSize = 10.sp, color = PrSlate500, modifier = Modifier.padding(top = 2.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, PrSlate300),
                        modifier = Modifier.clickable { draftTitles = WindowsPrintSettings.DEFAULT_DOC_TITLES; toastMsg = "Standard titles restored" }
                    ) {
                        Text("Reset", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = PrSlate600, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = PrBlue900,
                        modifier = Modifier.testTag("apply_document_titles_btn").clickable {
                            val cleaned = WindowsPrintSettings.DEFAULT_DOC_TITLES.mapValues { (k, defVal) ->
                                draftTitles[k]?.trim()?.takeIf { it.isNotBlank() }?.take(60) ?: defVal
                            }
                            docTitles = cleaned
                            showHeadingsModal = false
                            persistAll(
                                overrideDocTitles = cleaned,
                                customToast = "Document titles saved & linked to all PDFs!"
                            )
                        }
                    ) {
                        Text("Apply Titles", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                    }
                }
            }
        )
    }

    // ==================== MODAL 3: ITEM TABLE COLUMN CUSTOMIZATION (25 ROWS) ====================
    if (showColumnsModal) {
        var draftCols by remember(showColumnsModal, uiColumns) { mutableStateOf(uiColumns) }
        var widthInputs by remember(showColumnsModal, uiColumns) {
            mutableStateOf(
                uiColumns.associate { col ->
                    col.key to (col.widthPx.filter { it.isDigit() }.ifBlank { "85" })
                }
            )
        }
        AlertDialog(
            onDismissRequest = { showColumnsModal = false },
            containerColor = Color.White,
            title = {
                Column {
                    Text("Item Table Column Customization", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = PrSlate900)
                    Text("Customize visibility, order & widths (px) — linked across all 5 PDF templates & all bills.", fontSize = 10.sp, color = PrSlate500)
                }
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    draftCols.forEachIndexed { idx, col ->
                        val rawDigits = widthInputs[col.key] ?: col.widthPx.filter { it.isDigit() }.ifBlank { "85" }
                        val widthInt = rawDigits.toIntOrNull() ?: col.widthPx.filter { it.isDigit() }.toIntOrNull() ?: 85
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = when {
                                col.required -> PrBlue50
                                col.masterOff -> PrSlate50
                                else -> Color.White
                            },
                            border = BorderStroke(1.dp, PrSlate200),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("${idx + 1}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PrSlate500, modifier = Modifier.width(15.dp))
                                Row {
                                    Text(
                                        text = "↑",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (idx > 0) PrBlue700 else PrSlate300,
                                        modifier = Modifier.clickable(enabled = idx > 0) {
                                            val list = draftCols.toMutableList()
                                            val tmp = list[idx - 1]; list[idx - 1] = list[idx]; list[idx] = tmp
                                            draftCols = list
                                        }.padding(horizontal = 2.dp)
                                    )
                                    Text(
                                        text = "↓",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (idx < draftCols.lastIndex) PrBlue700 else PrSlate300,
                                        modifier = Modifier.clickable(enabled = idx < draftCols.lastIndex) {
                                            val list = draftCols.toMutableList()
                                            val tmp = list[idx + 1]; list[idx + 1] = list[idx]; list[idx] = tmp
                                            draftCols = list
                                        }.padding(horizontal = 2.dp)
                                    )
                                }
                                Checkbox(
                                    checked = col.visible,
                                    enabled = !col.required && !col.masterOff,
                                    onCheckedChange = { checked ->
                                        draftCols = draftCols.toMutableList().also { it[idx] = col.copy(visible = checked) }
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = PrBlue900),
                                    modifier = Modifier.size(18.dp).testTag("col_check_${col.key}")
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(col.label, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = if (col.masterOff) PrSlate500 else PrSlate800, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (col.badge != null) {
                                        Text(col.badge, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (col.badge == "HSN Col") PrBlue700 else PrRed700)
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = PrSlate100,
                                        border = BorderStroke(0.5.dp, PrSlate300),
                                        modifier = Modifier.size(22.dp).testTag("col_width_dec_${col.key}").clickable {
                                            val nextW = (widthInt - 5).coerceIn(20, 500)
                                            widthInputs = widthInputs.toMutableMap().apply { put(col.key, nextW.toString()) }
                                            draftCols = draftCols.toMutableList().also { it[idx] = col.copy(widthPx = "$nextW px") }
                                        }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) { Text("-", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrSlate800) }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, PrBlue200),
                                        modifier = Modifier.width(48.dp).height(24.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxSize().padding(horizontal = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            BasicTextField(
                                                value = rawDigits,
                                                onValueChange = { typed ->
                                                    val digitsOnly = typed.filter { it.isDigit() }.take(3)
                                                    widthInputs = widthInputs.toMutableMap().apply { put(col.key, digitsOnly) }
                                                    val parsed = digitsOnly.toIntOrNull()
                                                    if (parsed != null) {
                                                        draftCols = draftCols.toMutableList().also {
                                                            it[idx] = col.copy(widthPx = "${parsed.coerceIn(20, 500)} px")
                                                        }
                                                    }
                                                },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                textStyle = TextStyle(
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = PrSlate900,
                                                    fontFamily = InterFontFamily,
                                                    textAlign = TextAlign.End
                                                ),
                                                modifier = Modifier.width(26.dp).testTag("col_width_input_${col.key}")
                                            )
                                            Text("px", fontSize = 10.sp, fontWeight = FontWeight.Medium, color = PrSlate500)
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = PrSlate100,
                                        border = BorderStroke(0.5.dp, PrSlate300),
                                        modifier = Modifier.size(22.dp).testTag("col_width_inc_${col.key}").clickable {
                                            val nextW = (widthInt + 5).coerceIn(20, 500)
                                            widthInputs = widthInputs.toMutableMap().apply { put(col.key, nextW.toString()) }
                                            draftCols = draftCols.toMutableList().also { it[idx] = col.copy(widthPx = "$nextW px") }
                                        }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) { Text("+", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrSlate800) }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, PrSlate300),
                        modifier = Modifier.clickable {
                            val resetCols = defaultUiColumns(masterLocks)
                            draftCols = resetCols
                            widthInputs = resetCols.associate { it.key to it.widthPx.filter(Char::isDigit).ifBlank { "85" } }
                            toastMsg = "Standard column order & widths restored"
                        }
                    ) {
                        Text("Reset Order", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = PrSlate600, modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp))
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = PrBlue900,
                        modifier = Modifier.testTag("apply_columns_btn").clickable {
                            val finalizedCols = draftCols.map { col ->
                                val parsed = widthInputs[col.key]?.toIntOrNull()
                                    ?: col.widthPx.filter { it.isDigit() }.toIntOrNull()
                                    ?: 85
                                col.copy(widthPx = "${parsed.coerceIn(20, 500)} px")
                            }
                            uiColumns = finalizedCols
                            showColumnsModal = false
                            persistAll(
                                overrideColumns = finalizedCols,
                                customToast = "Columns & widths saved across all 5 PDF templates!"
                            )
                        }
                    ) {
                        Text("Apply Columns", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                    }
                }
            }
        )
    }

    // ==================== MODAL 4: EDIT SIGNATORY PROFILE & TERMS ====================
    if (showSignatoryModal) {
        AlertDialog(
            onDismissRequest = { showSignatoryModal = false },
            containerColor = Color.White,
            title = { Text("Signatory Profile & Terms", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = signatoryName,
                        onValueChange = { signatoryName = it; hasUnsavedChanges = true },
                        label = { Text("Authorized Signatory Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = signatoryRole,
                        onValueChange = { signatoryRole = it; hasUnsavedChanges = true },
                        label = { Text("Designation / Role") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    PrToggleRow("Signatory Active", "Show signatory block on generated PDFs", signatoryActive) {
                        signatoryActive = it; hasUnsavedChanges = true
                    }
                    OutlinedTextField(
                        value = preparedByName,
                        onValueChange = { preparedByName = it; hasUnsavedChanges = true },
                        label = { Text("Prepared By (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = checkedByName,
                        onValueChange = { checkedByName = it; hasUnsavedChanges = true },
                        label = { Text("Checked By (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = defaultTermsText,
                        onValueChange = { defaultTermsText = it; hasUnsavedChanges = true },
                        label = { Text("Standard Terms & Conditions") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                signaturePickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.CloudUpload, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (signatureImage.isNullOrBlank()) "Upload PNG" else "Replace PNG", fontSize = 12.sp)
                        }
                        if (!signatureImage.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = {
                                    signatureImage = null
                                    signatureFileName = ""
                                    hasUnsavedChanges = true
                                }
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, null, tint = PrRed700, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showSignatoryModal = false }, colors = ButtonDefaults.buttonColors(containerColor = PrBlue900)) { Text("Done") }
            }
        )
    }

    // ==================== MODAL 4B: RESET DEFAULTS CONFIRMATION ====================
    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            containerColor = Color.White,
            title = { Text("Reset Print Defaults?", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = PrSlate900) },
            text = {
                Text(
                    "This will restore Modern B2B GST, A4 Portrait, standard typography, all 12 document titles, default item columns, and signatory settings for $companyName. Tap Save Changes afterward to persist.",
                    fontSize = 12.sp,
                    color = PrSlate600
                )
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showResetConfirmDialog = false },
                    modifier = Modifier.testTag("print_reset_cancel_btn")
                ) { Text("Cancel") }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirmDialog = false
                        applyFullDefaults()
                    },
                    modifier = Modifier.testTag("print_reset_confirm_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = PrBlue900)
                ) { Text("Reset Defaults") }
            }
        )
    }

    // ==================== MODAL 5: REAL WYSIWYG PdfRenderer LIVE PREVIEW ====================
    if (showPdfPreviewDialog) {
        val previewDocTypes = remember {
            listOf(
                Triple(VoucherType.SALE, false, "Tax Invoice"),
                Triple(VoucherType.SALE, true, "Bill of Supply"),
                Triple(VoucherType.PURCHASE, false, "Purchase Bill"),
                Triple(VoucherType.CREDIT_NOTE, false, "Credit Note"),
                Triple(VoucherType.DEBIT_NOTE, false, "Debit Note"),
                Triple(VoucherType.ESTIMATE, false, "Estimate"),
                Triple(VoucherType.PROFORMA_INVOICE, false, "Proforma"),
                Triple(VoucherType.SALE_ORDER, false, "Sale Order"),
                Triple(VoucherType.PURCHASE_ORDER, false, "Purchase Order"),
                Triple(VoucherType.DELIVERY_CHALLAN, false, "Delivery Challan"),
                Triple(VoucherType.PAY_IN, false, "Payment In"),
                Triple(VoucherType.PAY_OUT, false, "Payment Out")
            )
        }
        var selectedPreviewIdx by remember { mutableIntStateOf(0) }
        val (previewVoucherType, previewIsBillOfSupply, _) = previewDocTypes[selectedPreviewIdx.coerceIn(0, previewDocTypes.lastIndex)]
        val previewSettings = remember(
            isThermalPrinter, selectedTemplateId, masterPageSizeLabel, companyNameSize, invoiceTextSize,
            printLegalName, includeGstin, includeContactEmail, copyStampMode, topMarginMm,
            stretchItemTable, showQuantitySummation, displayDecimals, minLineRows,
            displayTaxSummary, printAmountInWords, includeYouSavedBanner, showTotalMrpDiscount,
            showBankQr, printTerms, defaultTermsText, printDispatchVerification, showSignatoryBox,
            signatoryName, signatoryRole, signatoryActive, signatureImage, preparedByName, checkedByName,
            docTitles, uiColumns
        ) { buildCurrentSettings() }

        val previewCompanyGstin = companyProfile?.gstin?.takeIf { it.isNotBlank() } ?: gstin
        val previewAddress = remember(companyProfile) {
            listOfNotNull(
                companyProfile?.fullAddress?.takeIf { it.isNotBlank() },
                companyProfile?.city?.takeIf { it.isNotBlank() },
                companyProfile?.pincode?.takeIf { it.isNotBlank() }
            ).joinToString(", ")
        }

        val (previewVoucher, previewLines, previewMeta) = remember(previewVoucherType, previewIsBillOfSupply, vouchers, voucherLineItems, parties, companyProfile) {
            val realVoucher = vouchers.firstOrNull {
                !it.isDeleted && it.voucherType == previewVoucherType &&
                    (previewVoucherType != VoucherType.SALE || it.isBillOfSupply == previewIsBillOfSupply)
            }
            val matchedParty = realVoucher?.let { rv ->
                parties.firstOrNull { (rv.partyId > 0L && it.id == rv.partyId) || it.name.equals(rv.partyName, true) }
            }
            val effectiveVoucher = realVoucher ?: VoucherEntity(
                id = 0L, companyId = companyProfile?.id ?: 1, partyId = 0L,
                partyName = if (previewVoucherType == VoucherType.PURCHASE || previewVoucherType == VoucherType.PURCHASE_ORDER || previewVoucherType == VoucherType.DEBIT_NOTE || previewVoucherType == VoucherType.PAY_OUT) "Sample Supplier Enterprise" else "Sample Customer Pvt. Ltd.",
                voucherType = previewVoucherType,
                isBillOfSupply = previewIsBillOfSupply,
                voucherNumber = when (previewVoucherType) {
                    VoucherType.PURCHASE -> "PB-0001"
                    VoucherType.CREDIT_NOTE -> "CN-0001"
                    VoucherType.DEBIT_NOTE -> "DN-0001"
                    VoucherType.PAY_IN -> "REC-0001"
                    VoucherType.PAY_OUT -> "PMT-0001"
                    VoucherType.ESTIMATE -> "EST-0001"
                    VoucherType.PROFORMA_INVOICE -> "PI-0001"
                    VoucherType.SALE_ORDER -> "SO-0001"
                    VoucherType.PURCHASE_ORDER -> "PO-0001"
                    VoucherType.DELIVERY_CHALLAN -> "DC-0001"
                    else -> if (previewIsBillOfSupply) "BOS-001" else "INV-001"
                },
                amount = 1043.0, remainingBalance = 1043.0, gstPercent = if (previewIsBillOfSupply) 0 else 18,
                dateLabel = "2026-12-04", timeLabel = "17:29", dueDate = "2027-01-03",
                status = "UNPAID", paymentMode = "CREDIT",
                taxableValue = 883.90, cgst = if (previewIsBillOfSupply) 0.0 else 79.55, sgst = if (previewIsBillOfSupply) 0.0 else 79.55, discountAmount = 447.0,
                partyGstin = matchedParty?.gstin.orEmpty(),
                placeOfSupply = companyProfile?.state.orEmpty().ifBlank { "West Bengal (19)" },
                referenceNumber = if (previewVoucherType == VoucherType.PAY_IN || previewVoucherType == VoucherType.PAY_OUT) "UTR4321987654" else ""
            )
            val realLines = realVoucher?.let { rv -> voucherLineItems.filter { it.voucherId == rv.id } }.orEmpty()
            val effectiveLines = if (previewVoucherType == VoucherType.PAY_IN || previewVoucherType == VoucherType.PAY_OUT) {
                emptyList()
            } else if (realLines.isNotEmpty()) {
                realLines
            } else {
                listOf(
                    VoucherLineItemEntity(
                        voucherId = 0L, itemName = "Sample GST Item A", hsnCode = "33049990",
                        qty = 2.0, unit = "PCS", mrp = 280.0, rate = 280.0,
                        discountPercent = 30.0, discountAmount = 168.0, taxableAmount = 332.21,
                        gstRate = if (previewIsBillOfSupply) 0.0 else 18.0,
                        cgst = if (previewIsBillOfSupply) 0.0 else 29.90,
                        sgst = if (previewIsBillOfSupply) 0.0 else 29.90, totalAmount = 392.0
                    ),
                    VoucherLineItemEntity(
                        voucherId = 0L, itemName = "Sample GST Item B", hsnCode = "33049990",
                        qty = 6.0, unit = "PCS", mrp = 155.0, rate = 155.0,
                        discountPercent = 30.0, discountAmount = 279.0, taxableAmount = 551.69,
                        gstRate = if (previewIsBillOfSupply) 0.0 else 18.0,
                        cgst = if (previewIsBillOfSupply) 0.0 else 49.65,
                        sgst = if (previewIsBillOfSupply) 0.0 else 49.65, totalAmount = 651.0
                    )
                )
            }
            val meta = InvoicePdfPrinter.InvoicePartyMeta(
                companyAddress = previewAddress,
                companyPhone = companyProfile?.phone.orEmpty(),
                companyEmail = companyProfile?.email.orEmpty(),
                companyPan = companyProfile?.pan.orEmpty(),
                companyState = companyProfile?.state.orEmpty(),
                partyAddress = matchedParty?.billingAddress?.ifBlank { matchedParty.area }.orEmpty(),
                partyPhone = matchedParty?.phone.orEmpty(),
                partyState = matchedParty?.state.orEmpty(),
                logoUri = companyProfile?.logoUri.orEmpty(),
                signatureUri = companyProfile?.signatureUri.orEmpty()
            )
            Triple(effectiveVoucher, effectiveLines, meta)
        }

        val previewPages = remember(previewSettings, previewVoucher, previewLines, previewMeta, primaryBank) {
            runCatching {
                val f = InvoicePdfPrinter.generatePreviewPdfFile(
                    context = context,
                    companyName = companyName,
                    companyGstin = previewCompanyGstin,
                    docTitle = previewSettings.resolveDocumentTitle(previewVoucher.voucherType, previewVoucher.isBillOfSupply),
                    voucher = previewVoucher,
                    lineItems = previewLines,
                    primaryBank = primaryBank,
                    termsText = defaultTermsText,
                    meta = previewMeta,
                    printSettings = previewSettings,
                    firmSettings = firmSettings,
                    stockItems = stockItems
                )
                InvoicePdfPrinter.renderPdfPagesToBitmaps(f, maxPages = 5)
            }.getOrDefault(emptyList())
        }

        AlertDialog(
            onDismissRequest = { showPdfPreviewDialog = false },
            containerColor = Color.White,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Live PDF Preview • ${WindowsPrintCatalog.findTemplate(selectedTemplateId).cardName}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = PrSlate900
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        previewDocTypes.forEachIndexed { idx, (_, _, label) ->
                            val selected = selectedPreviewIdx == idx
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) PrBlue900 else PrSlate100,
                                modifier = Modifier.clickable { selectedPreviewIdx = idx }
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) Color.White else PrSlate700,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (previewPages.isEmpty()) {
                        Text("Unable to render PDF preview on this device.", fontSize = 12.sp, color = PrSlate500)
                    } else {
                        previewPages.forEachIndexed { idx, bmp ->
                            Surface(shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, PrSlate200), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                                Column {
                                    Image(bitmap = bmp.asImageBitmap(), contentDescription = "PDF Preview Page ${idx + 1}", contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth())
                                    if (previewPages.size > 1) {
                                        Text("Page ${idx + 1} of ${previewPages.size}", fontSize = 10.sp, color = PrSlate500, modifier = Modifier.padding(4.dp).align(Alignment.End))
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = {
                        val res = InvoicePdfPrinter.printVoucher(
                            context = context,
                            companyName = companyName,
                            companyGstin = previewCompanyGstin,
                            docTitle = previewSettings.resolveDocumentTitle(previewVoucher.voucherType, previewVoucher.isBillOfSupply),
                            voucher = previewVoucher,
                            lineItems = previewLines,
                            primaryBank = primaryBank,
                            termsText = defaultTermsText,
                            meta = previewMeta,
                            printSettings = previewSettings,
                            firmSettings = firmSettings,
                            stockItems = stockItems
                        )
                        res.onFailure { toastMsg = "Print failed: ${it.message}" }
                    }) {
                        Icon(Icons.Rounded.Print, null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Print", fontSize = 12.sp)
                    }
                    OutlinedButton(onClick = {
                        val res = InvoicePdfPrinter.shareVoucherPdf(
                            context = context,
                            companyName = companyName,
                            companyGstin = previewCompanyGstin,
                            docTitle = previewSettings.resolveDocumentTitle(previewVoucher.voucherType, previewVoucher.isBillOfSupply),
                            voucher = previewVoucher,
                            lineItems = previewLines,
                            primaryBank = primaryBank,
                            termsText = defaultTermsText,
                            meta = previewMeta,
                            printSettings = previewSettings,
                            firmSettings = firmSettings,
                            stockItems = stockItems
                        )
                        res.onFailure { toastMsg = "Share failed: ${it.message}" }
                    }) {
                        Icon(Icons.Rounded.Share, null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share", fontSize = 12.sp)
                    }
                    Button(onClick = { showPdfPreviewDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = PrBlue900)) {
                        Text("Done", fontSize = 12.sp)
                    }
                }
            }
        )
    }
}

@Composable
private fun PrCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, PrSlate200),
        shadowElevation = 0.5.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) { content() }
    }
}

@Composable
private fun PrSectionHeader(icon: ImageVector, iconBg: Color, iconTint: Color, title: String, subtitle: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
        Box(modifier = Modifier.size(28.dp).clip(RoundedCornerShape(6.dp)).background(iconBg), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = iconTint, modifier = Modifier.size(16.dp))
        }
        Column {
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrSlate900)
            Text(subtitle, fontSize = 10.sp, color = PrSlate500)
        }
    }
}

@Composable
private fun PrTemplateTile(title: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) PrBlue50.copy(alpha = 0.6f) else PrSlate50,
        border = BorderStroke(if (selected) 1.6.dp else 1.dp, if (selected) PrBlue700 else PrSlate200),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (selected) PrBlue900 else PrSlate800, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(6.dp))
            if (selected) {
                Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(PrBlue700), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(11.dp))
                }
            } else {
                Box(modifier = Modifier.size(14.dp).clip(CircleShape).border(1.dp, PrSlate300, CircleShape))
            }
        }
    }
}

@Composable
private fun PrSelectDropdown(
    label: String?,
    selected: String,
    options: List<String>,
    accentBorder: Boolean = false,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier = modifier) {
        if (!label.isNullOrBlank()) {
            Text(label, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = PrSlate600)
            Spacer(Modifier.height(4.dp))
        }
        Box {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color.White,
                border = BorderStroke(1.dp, if (accentBorder) PrBlue700 else PrSlate300),
                modifier = Modifier.fillMaxWidth().clickable { expanded = true }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(selected, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = PrSlate800, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Icon(Icons.Rounded.KeyboardArrowDown, null, tint = PrSlate500, modifier = Modifier.size(16.dp))
                }
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { opt ->
                    DropdownMenuItem(text = { Text(opt, fontSize = 12.sp) }, onClick = { expanded = false; onSelect(opt) })
                }
            }
        }
    }
}

@Composable
private fun PrToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    mandatoryBadge: Boolean = false,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = PrSlate800)
                if (mandatoryBadge) {
                    Surface(shape = RoundedCornerShape(3.dp), color = PrRed100) {
                        Text("MANDATORY", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PrRed700, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                    }
                }
            }
            Text(subtitle, fontSize = 10.sp, color = PrSlate500, lineHeight = 14.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = PrBlue900,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = PrSlate200,
                uncheckedBorderColor = Color.Transparent
            ),
            modifier = Modifier.scale(0.76f).height(24.dp)
        )
    }
}

@Composable
private fun PrStepperRow(
    title: String,
    subtitle: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = PrSlate800)
            Text(subtitle, fontSize = 10.sp, color = PrSlate500, lineHeight = 14.sp)
        }
        Surface(shape = RoundedCornerShape(8.dp), color = PrSlate50, border = BorderStroke(1.dp, PrSlate300)) {
            Row(modifier = Modifier.padding(2.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = RoundedCornerShape(6.dp), color = Color.White, shadowElevation = 0.5.dp, modifier = Modifier.size(28.dp).clickable(onClick = onDecrement)) {
                    Box(contentAlignment = Alignment.Center) { Text("-", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = PrSlate700) }
                }
                Text(valueText, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PrSlate800, textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 48.dp).padding(horizontal = 4.dp))
                Surface(shape = RoundedCornerShape(6.dp), color = Color.White, shadowElevation = 0.5.dp, modifier = Modifier.size(28.dp).clickable(onClick = onIncrement)) {
                    Box(contentAlignment = Alignment.Center) { Text("+", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = PrSlate700) }
                }
            }
        }
    }
}
