package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HighlightOff
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.EWayBillMeta
import com.example.data.PartyEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.util.WindowsExcelExporter
import com.example.ui.components.BuildXTopBar
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseHorizontalDragScroll
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.Error
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.Primary
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface as PageSurface
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceContainerLow
import com.example.viewmodel.formatInr
import java.util.Locale

private val EwbEmerald = Color(0xFF059669)
private val EwbEmeraldBg = Color(0xFFECFDF5)
private val EwbEmeraldDark = Color(0xFF047857)
private val EwbEmeraldBorder = Color(0xFFA7F3D0)

private val EwbAmber = Color(0xFFD97706)
private val EwbAmberBg = Color(0xFFFFFBEB)
private val EwbAmberDark = Color(0xFFB45309)
private val EwbAmberBorder = Color(0xFFFDE68A)

private val EwbRed = Color(0xFFE11D48)
private val EwbRedBg = Color(0xFFFFF1F2)
private val EwbRedBorder = Color(0xFFFECDD3)

private val EwbBlue = Color(0xFF1E40AF)
private val EwbBlueBg = Color(0xFFEFF6FF)

private enum class EwbStatusFilter(val label: String) {
    ALL("All Statuses"),
    ACTIVE("Generated / Active"),
    DRAFT("Drafts / Pending"),
    CANCELLED("Cancelled")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EWayBillsScreen(
    companyName: String,
    vouchers: List<VoucherEntity>,
    parties: List<PartyEntity>,
    syncedEwayBills: List<com.example.data.EWayBillEntity> = emptyList(),
    onBack: () -> Unit,
    onSaveEWayBill: (
        party: PartyEntity?,
        partyNameFallback: String,
        ewbNumber: String,
        dateLabel: String,
        validUntilLabel: String,
        totalValue: Double,
        isDraft: Boolean,
        meta: EWayBillMeta
    ) -> Unit,
    onUpdatePartB: (VoucherEntity, String, String, String) -> Unit,
    onActivateDraft: (VoucherEntity) -> Unit,
    onActivateDraftWithNumber: ((VoucherEntity, String) -> Unit)? = null,
    onCancelEWayBill: (VoucherEntity) -> Unit,
    onDeleteEWayBill: (VoucherEntity) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(EwbStatusFilter.ALL) }
    var statusMenuExpanded by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(emptySet<Long>()) }

    var showSourcePickerType by remember { mutableStateOf<String?>(null) } // VoucherType.SALE or VoucherType.DELIVERY_CHALLAN
    var showCreateSheet by remember { mutableStateOf(false) }
    var draftPrefillSource by remember { mutableStateOf<VoucherEntity?>(null) }
    var partBEditTarget by remember { mutableStateOf<VoucherEntity?>(null) }
    var activateDraftTarget by remember { mutableStateOf<VoucherEntity?>(null) }
    var activateDraftEwbInput by remember { mutableStateOf("") }
    var deleteCandidate by remember { mutableStateOf<VoucherEntity?>(null) }

    val allEwbList = remember(vouchers, syncedEwayBills) {
        val voucherEwbs = vouchers.filter { it.voucherType == VoucherType.E_WAY_BILL && !it.isDeleted }
        val existingNumbers = voucherEwbs.map { (it.officialDocNo ?: it.voucherNumber).trim().uppercase() }.toSet()
        val projectedSynced = syncedEwayBills
            .filter { !it.isDeleted && it.ewayBillNo.trim().uppercase() !in existingNumbers }
            .map { e ->
                val meta = EWayBillMeta(
                    docType = e.docType.ifBlank { "INV - Tax Invoice" },
                    docNumber = e.docNo,
                    fromPin = e.fromPincode,
                    toPin = e.toPincode,
                    distanceKm = e.distanceKm,
                    transportMode = e.transportMode,
                    vehicleNumber = e.vehicleNo,
                    transporterId = e.transporterId,
                    recipientGstin = e.partyGstin.ifBlank { "URP" },
                    destinationPlace = e.placeOfDelivery,
                    taxableValue = e.taxableValue,
                    cgst = e.cgstValue,
                    sgst = e.sgstValue,
                    igst = e.igstValue
                )
                VoucherEntity(
                    id = -e.id,
                    companyId = e.companyId,
                    partyId = e.partyId,
                    partyName = e.partyName,
                    voucherType = VoucherType.E_WAY_BILL,
                    voucherNumber = e.ewayBillNo,
                    officialDocNo = e.ewayBillNo,
                    amount = e.totalValue,
                    dateLabel = e.ewayBillDate,
                    isoDate = e.ewayBillDate,
                    dueDate = e.validUntil,
                    status = e.status.ifBlank { "ACTIVE" },
                    note = meta.encode(),
                    serverId = e.serverId,
                    syncStatus = e.syncStatus
                )
            }
        voucherEwbs + projectedSynced
    }
    val saleInvoices = remember(vouchers) {
        vouchers.filter { it.voucherType == VoucherType.SALE }
    }
    val deliveryChallans = remember(vouchers) {
        vouchers.filter { it.voucherType == VoucherType.DELIVERY_CHALLAN }
    }

    val totalCount = allEwbList.size
    val totalValue = remember(allEwbList) { allEwbList.sumOf { it.amount } }
    val activeCount = remember(allEwbList) {
        allEwbList.count { it.status.equals("ACTIVE", ignoreCase = true) || it.status.equals("GENERATED", ignoreCase = true) }
    }
    val draftCount = remember(allEwbList) { allEwbList.count { it.status.equals("DRAFT", ignoreCase = true) } }
    val cancelledCount = remember(allEwbList) { allEwbList.count { it.status.equals("CANCELLED", ignoreCase = true) } }

    val filteredBills = remember(allEwbList, searchQuery, statusFilter) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        allEwbList.filter { v ->
            val meta = EWayBillMeta.decode(v.note)
            val matchesStatus = when (statusFilter) {
                EwbStatusFilter.ALL -> true
                EwbStatusFilter.ACTIVE -> v.status.equals("ACTIVE", ignoreCase = true) || v.status.equals("GENERATED", ignoreCase = true)
                EwbStatusFilter.DRAFT -> v.status.equals("DRAFT", ignoreCase = true)
                EwbStatusFilter.CANCELLED -> v.status.equals("CANCELLED", ignoreCase = true)
            }
            val matchesQuery = q.isEmpty() ||
                v.voucherNumber.lowercase(Locale.getDefault()).contains(q) ||
                v.partyName.lowercase(Locale.getDefault()).contains(q) ||
                meta.docNumber.lowercase(Locale.getDefault()).contains(q) ||
                meta.vehicleNumber.lowercase(Locale.getDefault()).contains(q)
            matchesStatus && matchesQuery
        }
    }

    fun exportJsonForBills(bills: List<VoucherEntity>) {
        if (bills.isEmpty()) {
            onShowFeedback("Select at least one E-Way Bill for Bulk NIC JSON export")
            return
        }
        val jsonSnippet = buildString {
            append("{\"version\":\"1.0.0421\",\"billLists\":[")
            bills.forEachIndexed { idx, v ->
                val meta = EWayBillMeta.decode(v.note)
                if (idx > 0) append(",")
                append(
                    "{\"ewbNo\":\"${v.voucherNumber}\",\"subSupplyType\":\"${meta.subSupplyType}\",\"docType\":\"${meta.docType}\",\"docNo\":\"${meta.docNumber}\",\"docDate\":\"${v.dateLabel}\",\"toTrdName\":\"${v.partyName}\",\"toGstin\":\"${meta.recipientGstin}\",\"toPlace\":\"${meta.destinationPlace}\",\"toStateCode\":${meta.stateCode.ifBlank { "19" }},\"fromPincode\":\"${meta.fromPin}\",\"toPincode\":\"${meta.toPin}\",\"transDistance\":${meta.distanceKm},\"transMode\":\"${meta.transportMode}\",\"vehicleType\":\"${meta.vehicleType}\",\"vehicleNo\":\"${meta.vehicleNumber}\",\"taxableValue\":${meta.taxableValue},\"cgstValue\":${meta.cgst},\"sgstValue\":${meta.sgst},\"igstValue\":${meta.igst},\"totInvValue\":${v.amount}}"
                )
            }
            append("]}")
        }
        clipboard.setText(AnnotatedString(jsonSnippet))
        onShowFeedback("Exported ${bills.size} E-Way Bill(s) as NIC JSON (copied to clipboard)")
    }

    val listState = rememberLazyListState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageSurface)
    ) {
        BuildXTopBar(
            title = "E-Way Bills",
            subtitle = "Rule 138 • $companyName",
            badgeText = "NIC PORTAL-ASSISTED",
            onBack = onBack,
            backTestTag = "eway_bill_back_btn",
            trailingContent = {
                Surface(
                    onClick = {
                        draftPrefillSource = null
                        showCreateSheet = true
                    },
                    shape = CircleShape,
                    color = Secondary
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "New E-Way Bill",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .mouseVerticalDragScroll(listState)
                    .lazyColumnScrollbar(listState)
                    .testTag("eway_bills_lazy_list"),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Top Quick Action Strip (NIC Portal | From Sale Invoice | From Challan)
                item {
                    val actionScroll = rememberScrollState()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .mouseHorizontalDragScroll(actionScroll)
                            .horizontalScroll(actionScroll),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EwbActionChip(
                            label = "NIC Portal",
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            tint = Secondary,
                            bg = EwbBlueBg.copy(alpha = 0.55f),
                            border = Secondary.copy(alpha = 0.35f)
                        ) {
                            runCatching {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://ewaybillgst.gov.in"))
                                context.startActivity(intent)
                            }.onFailure {
                                onShowFeedback("NIC E-Way Bill Portal: ewaybillgst.gov.in")
                            }
                        }
                        EwbActionChip(
                            label = "From Sale Invoice",
                            icon = Icons.Rounded.Description,
                            tint = MaterialTheme.colorScheme.onSurface,
                            bg = Color.White,
                            border = SlateBorder
                        ) {
                            showSourcePickerType = VoucherType.SALE
                        }
                        EwbActionChip(
                            label = "From Challan",
                            icon = Icons.Rounded.LocalShipping,
                            tint = MaterialTheme.colorScheme.onSurface,
                            bg = Color.White,
                            border = SlateBorder
                        ) {
                            showSourcePickerType = VoucherType.DELIVERY_CHALLAN
                        }
                        EwbActionChip(
                            label = "Excel Export",
                            icon = Icons.Rounded.Download,
                            tint = Secondary,
                            bg = Color.White,
                            border = SlateBorder
                        ) {
                            val bytes = WindowsExcelExporter.buildVoucherRegisterXlsx(
                                registerTitle = "E-Way Bills Register",
                                vouchers = filteredBills
                            )
                            WindowsExcelExporter.saveXlsxToDownloads(context, "BUILDxGST_EWay_Bills", bytes)
                                .onSuccess { name ->
                                    onShowFeedback("Saved Excel ($name) • ${filteredBills.size} E-Way bill(s)")
                                    WindowsExcelExporter.shareXlsxFile(context, "BUILDxGST_EWay_Bills", bytes)
                                }
                                .onFailure { err ->
                                    onShowFeedback("Excel export failed: ${err.message ?: "error"}")
                                }
                        }
                        EwbActionChip(
                            label = "PDF / Print",
                            icon = Icons.Rounded.Description,
                            tint = MaterialTheme.colorScheme.onSurface,
                            bg = Color.White,
                            border = SlateBorder
                        ) {
                            val headers = listOf("EWB No.", "Date", "Party Name", "Vehicle / Mode", "Value (INR)", "Status")
                            val rows = filteredBills.map { v ->
                                val m = EWayBillMeta.decode(v.note)
                                listOf(
                                    v.voucherNumber,
                                    v.dateLabel,
                                    v.partyName,
                                    listOf(m.transportMode, m.vehicleNumber).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "-" },
                                    String.format(Locale.US, "%.2f", v.amount),
                                    v.status
                                )
                            }
                            WindowsExcelExporter.printReport(
                                context = context,
                                title = "E-Way Bills Register",
                                subtitle = "$companyName • ${filteredBills.size} bill(s)",
                                headers = headers,
                                rows = rows,
                                footerNote = "BUILDxGST Rule 138 E-Way Bill Register"
                            ).onSuccess {
                                onShowFeedback("Opened A4 PDF / Print for E-Way Bills")
                            }.onFailure { err ->
                                onShowFeedback("Print failed: ${err.message ?: "Unavailable"}")
                            }
                        }
                    }
                }

                // 2. 4 Status KPI Cards + Bulk JSON Export Card
                item {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val isWide = maxWidth >= 600.dp
                        if (isWide) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                EwbKpiCard(
                                    title = "TOTAL BILLS",
                                    count = "$totalCount",
                                    subtitle = formatInr(totalValue, includeDecimals = false),
                                    countColor = MaterialTheme.colorScheme.onSurface,
                                    subtitleColor = SlateMuted,
                                    borderColor = SlateBorder,
                                    icon = null,
                                    iconTint = SlateMuted,
                                    modifier = Modifier.weight(1f)
                                ) { statusFilter = EwbStatusFilter.ALL }
                                EwbKpiCard(
                                    title = "GENERATED / ACTIVE",
                                    count = "$activeCount",
                                    subtitle = "With 12-Digit Govt EWB No",
                                    countColor = EwbEmerald,
                                    subtitleColor = EwbEmerald,
                                    borderColor = EwbEmeraldBorder,
                                    icon = Icons.Rounded.CheckCircleOutline,
                                    iconTint = EwbEmerald,
                                    modifier = Modifier.weight(1f)
                                ) { statusFilter = EwbStatusFilter.ACTIVE }
                                EwbKpiCard(
                                    title = "DRAFTS / PENDING",
                                    count = "$draftCount",
                                    subtitle = "Ready for NIC Portal Upload",
                                    countColor = EwbAmber,
                                    subtitleColor = EwbAmber,
                                    borderColor = EwbAmberBorder,
                                    icon = Icons.Rounded.Schedule,
                                    iconTint = EwbAmber,
                                    modifier = Modifier.weight(1f)
                                ) { statusFilter = EwbStatusFilter.DRAFT }
                                EwbKpiCard(
                                    title = "CANCELLED",
                                    count = "$cancelledCount",
                                    subtitle = "Rule 138(9) Audit Trail",
                                    countColor = EwbRed,
                                    subtitleColor = EwbRed,
                                    borderColor = EwbRedBorder,
                                    icon = Icons.Rounded.HighlightOff,
                                    iconTint = EwbRed,
                                    modifier = Modifier.weight(1f)
                                ) { statusFilter = EwbStatusFilter.CANCELLED }
                                EwbBulkExportCard(
                                    selectedCount = selectedIds.size,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    exportJsonForBills(allEwbList.filter { it.id in selectedIds })
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    EwbKpiCard(
                                        title = "TOTAL BILLS",
                                        count = "$totalCount",
                                        subtitle = formatInr(totalValue, includeDecimals = false),
                                        countColor = MaterialTheme.colorScheme.onSurface,
                                        subtitleColor = SlateMuted,
                                        borderColor = SlateBorder,
                                        icon = null,
                                        iconTint = SlateMuted,
                                        modifier = Modifier.weight(1f)
                                    ) { statusFilter = EwbStatusFilter.ALL }
                                    EwbKpiCard(
                                        title = "GENERATED / ACTIVE",
                                        count = "$activeCount",
                                        subtitle = "12-Digit Govt EWB No",
                                        countColor = EwbEmerald,
                                        subtitleColor = EwbEmerald,
                                        borderColor = EwbEmeraldBorder,
                                        icon = Icons.Rounded.CheckCircleOutline,
                                        iconTint = EwbEmerald,
                                        modifier = Modifier.weight(1f)
                                    ) { statusFilter = EwbStatusFilter.ACTIVE }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    EwbKpiCard(
                                        title = "DRAFTS / PENDING",
                                        count = "$draftCount",
                                        subtitle = "NIC Portal Upload",
                                        countColor = EwbAmber,
                                        subtitleColor = EwbAmber,
                                        borderColor = EwbAmberBorder,
                                        icon = Icons.Rounded.Schedule,
                                        iconTint = EwbAmber,
                                        modifier = Modifier.weight(1f)
                                    ) { statusFilter = EwbStatusFilter.DRAFT }
                                    EwbKpiCard(
                                        title = "CANCELLED",
                                        count = "$cancelledCount",
                                        subtitle = "Rule 138(9) Audit",
                                        countColor = EwbRed,
                                        subtitleColor = EwbRed,
                                        borderColor = EwbRedBorder,
                                        icon = Icons.Rounded.HighlightOff,
                                        iconTint = EwbRed,
                                        modifier = Modifier.weight(1f)
                                    ) { statusFilter = EwbStatusFilter.CANCELLED }
                                }
                                EwbBulkExportCard(
                                    selectedCount = selectedIds.size,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    exportJsonForBills(allEwbList.filter { it.id in selectedIds })
                                }
                            }
                        }
                    }
                }

                // 3. Search + Status Filter + Refresh Bar
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = SurfaceContainerLow,
                                border = BorderStroke(1.dp, SlateBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = SlateMuted,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Box(
                                        modifier = Modifier.weight(1f),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (searchQuery.isEmpty()) {
                                            Text(
                                                text = "Search by E-Way Bill No, Doc No, Party, or Vehicle No...",
                                                fontSize = 12.sp,
                                                color = SlateMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        BasicTextField(
                                            value = searchQuery,
                                            onValueChange = { searchQuery = it },
                                            singleLine = true,
                                            cursorBrush = SolidColor(Secondary),
                                            textStyle = TextStyle(
                                                fontFamily = InterFontFamily,
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurface
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("eway_bill_search_input")
                                        )
                                    }
                                    if (searchQuery.isNotEmpty()) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Clear search",
                                            tint = SlateMuted,
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clickable { searchQuery = "" }
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    Surface(
                                        onClick = { statusMenuExpanded = true },
                                        shape = RoundedCornerShape(8.dp),
                                        color = SurfaceContainerLow,
                                        border = BorderStroke(1.dp, SlateBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Tune,
                                                    contentDescription = null,
                                                    tint = SlateMuted,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = "Status: ${statusFilter.label}",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.Rounded.ExpandMore,
                                                contentDescription = null,
                                                tint = SlateMuted,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    DropdownMenu(
                                        expanded = statusMenuExpanded,
                                        onDismissRequest = { statusMenuExpanded = false }
                                    ) {
                                        EwbStatusFilter.entries.forEach { option ->
                                            DropdownMenuItem(
                                                text = { Text(option.label, fontSize = 12.sp) },
                                                onClick = {
                                                    statusFilter = option
                                                    statusMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }

                                Surface(
                                    onClick = {
                                        selectedIds = emptySet()
                                        onShowFeedback("E-Way Bills synced with Rule 138 register")
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = SurfaceContainerLow,
                                    border = BorderStroke(1.dp, SlateBorder),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = "Refresh",
                                            tint = SlateMuted,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Empty State OR Select-All + E-Way Bill Cards
                if (filteredBills.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 34.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(SurfaceContainerLow)
                                        .border(1.dp, SlateBorder, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalShipping,
                                        contentDescription = null,
                                        tint = SlateMuted,
                                        modifier = Modifier.size(25.dp)
                                    )
                                }
                                Text(
                                    text = "No E-Way Bills Found",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Generate your first E-Way Bill from a Sale Invoice, Delivery Challan, or create one manually.",
                                    fontSize = 12.sp,
                                    color = SlateMuted,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.widthIn(max = 320.dp)
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    Button(
                                        onClick = { showSourcePickerType = VoucherType.SALE },
                                        shape = RoundedCornerShape(9.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Secondary,
                                            contentColor = Color.White
                                        ),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                                        modifier = Modifier.testTag("eway_empty_select_sale_btn")
                                    ) {
                                        Text(
                                            text = "Select Sale Invoice",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Surface(
                                        onClick = {
                                            draftPrefillSource = null
                                            showCreateSheet = true
                                        },
                                        shape = RoundedCornerShape(9.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, SlateBorder),
                                        modifier = Modifier.testTag("eway_empty_manual_btn")
                                    ) {
                                        Text(
                                            text = "Manual Entry",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    item {
                        val allSelected = filteredBills.isNotEmpty() && filteredBills.all { it.id in selectedIds }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SurfaceContainerLow,
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = allSelected,
                                        onCheckedChange = { checked ->
                                            selectedIds = if (checked) {
                                                selectedIds + filteredBills.map { it.id }
                                            } else {
                                                selectedIds - filteredBills.map { it.id }.toSet()
                                            }
                                        },
                                        colors = CheckboxDefaults.colors(checkedColor = Secondary)
                                    )
                                    Text(
                                        text = "E-WAY BILL NO • PARTY • PART-B VEHICLE",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SlateMuted,
                                    )
                                }
                                Text(
                                    text = "${filteredBills.size} record(s)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlateMuted,
                                    modifier = Modifier.padding(end = 6.dp)
                                )
                            }
                        }
                    }

                    items(filteredBills, key = { it.id }) { ewb ->
                        val meta = remember(ewb.note) { EWayBillMeta.decode(ewb.note) }
                        val checked = ewb.id in selectedIds
                        val ewbHeaders = listOf("Field", "Details")
                        val ewbRows = listOf(
                            listOf("E-Way Bill No", ewb.voucherNumber),
                            listOf("Status", ewb.status),
                            listOf("Generated Date", ewb.dateLabel),
                            listOf("Valid Upto", ewb.timeLabel),
                            listOf("Document Type & No", "${meta.docType} ${meta.docNumber}"),
                            listOf("Consignee / Party", ewb.partyName),
                            listOf("Consignment Value", formatInr(ewb.amount)),
                            listOf("Destination & PIN", "${meta.destinationPlace.ifBlank { "-" }} (PIN ${meta.toPin})"),
                            listOf("Distance", "${meta.distanceKm} km"),
                            listOf("Part-B Mode", meta.transportMode),
                            listOf("Vehicle Number", meta.vehicleNumber.ifBlank { "Vehicle Pending" })
                        )
                        val ewbKpis = listOf(
                            "E-Way Bill #" to ewb.voucherNumber,
                            "Consignment Value" to formatInr(ewb.amount),
                            "Status" to ewb.status,
                            "Valid Upto" to ewb.timeLabel
                        )
                        val safeFile = "EWayBill_${ewb.voucherNumber}"
                        EWayBillCard(
                            voucher = ewb,
                            meta = meta,
                            checked = checked,
                            onToggleChecked = {
                                selectedIds = if (checked) selectedIds - ewb.id else selectedIds + ewb.id
                            },
                            onDownloadPdf = {
                                WindowsExcelExporter.saveWindowsReportPdfToDownloads(
                                    context = context,
                                    fileBaseName = safeFile,
                                    companyName = companyName,
                                    title = "E-Way Bill — ${ewb.voucherNumber}",
                                    subtitle = "${ewb.partyName} • ${meta.docType} ${meta.docNumber}",
                                    periodLabel = ewb.dateLabel,
                                    fyLabel = "",
                                    kpiPairs = ewbKpis,
                                    headers = ewbHeaders,
                                    rows = ewbRows,
                                    footerNote = "Rule 138 CGST E-Way Bill Summary • BUILDxGST"
                                ).onSuccess { onShowFeedback("Saved $it") }
                                    .onFailure { onShowFeedback("PDF export failed: ${it.message}") }
                            },
                            onPrintBill = {
                                WindowsExcelExporter.printWindowsReport(
                                    context = context,
                                    companyName = companyName,
                                    title = "E-Way Bill — ${ewb.voucherNumber}",
                                    subtitle = "${ewb.partyName} • ${meta.docType} ${meta.docNumber}",
                                    periodLabel = ewb.dateLabel,
                                    fyLabel = "",
                                    kpiPairs = ewbKpis,
                                    headers = ewbHeaders,
                                    rows = ewbRows,
                                    footerNote = "Rule 138 CGST E-Way Bill Summary • BUILDxGST"
                                ).onFailure { onShowFeedback("Print failed: ${it.message}") }
                            },
                            onSharePdf = {
                                WindowsExcelExporter.shareWindowsReportPdf(
                                    context = context,
                                    fileBaseName = safeFile,
                                    companyName = companyName,
                                    title = "E-Way Bill — ${ewb.voucherNumber}",
                                    subtitle = "${ewb.partyName} • ${meta.docType} ${meta.docNumber}",
                                    periodLabel = ewb.dateLabel,
                                    fyLabel = "",
                                    kpiPairs = ewbKpis,
                                    headers = ewbHeaders,
                                    rows = ewbRows,
                                    footerNote = "Rule 138 CGST E-Way Bill Summary • BUILDxGST"
                                ).onFailure { onShowFeedback("Share failed: ${it.message}") }
                            },
                            onUpdatePartB = { partBEditTarget = ewb },
                            onActivateDraft = {
                                if (onActivateDraftWithNumber != null) {
                                    activateDraftEwbInput = ""
                                    activateDraftTarget = ewb
                                } else {
                                    onActivateDraft(ewb)
                                }
                            },
                            onCopyNicJson = { exportJsonForBills(listOf(ewb)) },
                            onCancelBill = { onCancelEWayBill(ewb) },
                            onDeleteBill = { deleteCandidate = ewb }
                        )
                    }
                }
            }
        }
    }

    // Source Picker Sheet (From Sale Invoice or From Delivery Challan)
    val pickerType = showSourcePickerType
    if (pickerType != null) {
        val isChallan = pickerType == VoucherType.DELIVERY_CHALLAN
        val sourceDocs = if (isChallan) deliveryChallans else saleInvoices
        ModalBottomSheet(
            onDismissRequest = { showSourcePickerType = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isChallan) "Select Delivery Challan" else "Select Sale Invoice",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Pre-fill Consignee, Doc # and Value for Rule 138 E-Way Bill generation.",
                    fontSize = 12.sp,
                    color = SlateMuted
                )
                if (sourceDocs.isEmpty()) {
                    Text(
                        text = if (isChallan) "No Delivery Challans found." else "No Sale Invoices found.",
                        fontSize = 14.sp,
                        color = SlateMuted,
                        modifier = Modifier.padding(vertical = 18.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        sourceDocs.take(15).forEach { doc ->
                            Surface(
                                onClick = {
                                    draftPrefillSource = doc
                                    showSourcePickerType = null
                                    showCreateSheet = true
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = SurfaceContainerLow,
                                border = BorderStroke(1.dp, SlateBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${doc.voucherNumber} • ${doc.partyName}",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${doc.dateLabel} • ${doc.status}",
                                            fontSize = 12.sp,
                                            color = SlateMuted
                                        )
                                    }
                                    Text(
                                        text = formatInr(doc.amount),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Secondary
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }

    // Draft / New E-Way Bill Dialog
    if (showCreateSheet) {
        DraftEWayBillModal(
            prefillSource = draftPrefillSource,
            parties = parties,
            onDismiss = {
                showCreateSheet = false
                draftPrefillSource = null
            },
            onSave = { party, partyFallback, ewbNo, dateLabel, validUntil, totalVal, isDraft, meta ->
                onSaveEWayBill(party, partyFallback, ewbNo, dateLabel, validUntil, totalVal, isDraft, meta)
                showCreateSheet = false
                draftPrefillSource = null
            }
        )
    }

    // Part-B Vehicle Update Dialog
    val editPartB = partBEditTarget
    if (editPartB != null) {
        val currentMeta = remember(editPartB.id) { EWayBillMeta.decode(editPartB.note) }
        var mode by remember(editPartB.id) { mutableStateOf(currentMeta.transportMode) }
        var vehicle by remember(editPartB.id) { mutableStateOf(currentMeta.vehicleNumber) }
        var transporter by remember(editPartB.id) { mutableStateOf(currentMeta.transporterId) }

        AlertDialog(
            onDismissRequest = { partBEditTarget = null },
            title = {
                Text("Update Part-B Vehicle", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "EWB: ${editPartB.voucherNumber} (${editPartB.partyName})",
                        fontSize = 12.sp,
                        color = SlateMuted
                    )
                    EwbCompactField(
                        label = "Transport Mode (Road / Rail / Air / Ship)",
                        value = mode,
                        placeholder = "Road",
                        onValueChange = { mode = it }
                    )
                    EwbCompactField(
                        label = "Vehicle Number *",
                        value = vehicle,
                        placeholder = "WB-40-AB-1842",
                        onValueChange = { vehicle = it }
                    )
                    EwbCompactField(
                        label = "Transporter ID / Name (Optional)",
                        value = transporter,
                        placeholder = "19AAACB1234F1Z5",
                        onValueChange = { transporter = it }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onUpdatePartB(editPartB, mode, vehicle, transporter)
                        partBEditTarget = null
                    }
                ) {
                    Text("Update Part-B", fontWeight = FontWeight.Bold, color = Secondary)
                }
            },
            dismissButton = {
                TextButton(onClick = { partBEditTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Activate Draft Dialog (require real 12-digit NIC Portal EWB number)
    val draftTarget = activateDraftTarget
    if (draftTarget != null) {
        val cleanDigits = activateDraftEwbInput.filter(Char::isDigit)
        val isValidEwb = cleanDigits.length == 12
        AlertDialog(
            onDismissRequest = { activateDraftTarget = null },
            title = { Text("Enter 12-Digit NIC EWB Number", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter the official 12-digit E-Way Bill number issued on ewaybillgst.gov.in for ${draftTarget.partyName}.",
                        fontSize = 12.sp,
                        color = SlateMuted
                    )
                    OutlinedTextField(
                        value = activateDraftEwbInput,
                        onValueChange = { input ->
                            activateDraftEwbInput = input.filter(Char::isDigit).take(12)
                        },
                        label = { Text("12-Digit NIC EWB No.") },
                        placeholder = { Text("e.g. 141008562931") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = activateDraftEwbInput.isNotEmpty() && !isValidEwb,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("eway_activate_nic_number_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (!isValidEwb) {
                            onShowFeedback("Enter a valid 12-digit NIC E-Way Bill number")
                            return@TextButton
                        }
                        onActivateDraftWithNumber?.invoke(draftTarget, cleanDigits) ?: onActivateDraft(draftTarget)
                        activateDraftTarget = null
                    }
                ) {
                    Text("Activate E-Way Bill", color = EwbEmeraldDark, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { activateDraftTarget = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Delete Confirmation
    val pendingDelete = deleteCandidate
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Delete E-Way Bill?", fontWeight = FontWeight.Bold) },
            text = {
                Text("Remove ${pendingDelete.voucherNumber} (${pendingDelete.partyName}) from the E-Way Bill register?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteEWayBill(pendingDelete)
                        selectedIds = selectedIds - pendingDelete.id
                        deleteCandidate = null
                    }
                ) {
                    Text("Delete", color = Error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun EwbActionChip(
    label: String,
    icon: ImageVector,
    tint: Color,
    bg: Color,
    border: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = tint,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun EwbKpiCard(
    title: String,
    count: String,
    subtitle: String,
    countColor: Color,
    subtitleColor: Color,
    borderColor: Color,
    icon: ImageVector?,
    iconTint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(11.dp),
        color = Color.White,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (icon != null) iconTint else SlateMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Text(
                text = count,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = countColor
            )
            Text(
                text = subtitle,
                fontSize = 10.sp,
                color = subtitleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EwbBulkExportCard(
    selectedCount: Int,
    modifier: Modifier = Modifier,
    onExportClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = Color.White,
        border = BorderStroke(1.dp, SlateBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "BULK JSON EXPORT",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = SlateMuted,
                )
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    tint = SlateMuted,
                    modifier = Modifier.size(14.dp)
                )
            }
            Surface(
                onClick = onExportClick,
                shape = RoundedCornerShape(7.dp),
                color = if (selectedCount > 0) EwbBlueBg else SurfaceContainerLow,
                border = BorderStroke(1.dp, if (selectedCount > 0) Secondary else SlateBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(vertical = 7.dp)
                ) {
                    Text(
                        text = "Export Selected ($selectedCount)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (selectedCount > 0) EwbBlue else SlateMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun EWayBillCard(
    voucher: VoucherEntity,
    meta: EWayBillMeta,
    checked: Boolean,
    onToggleChecked: () -> Unit,
    onDownloadPdf: () -> Unit,
    onPrintBill: () -> Unit,
    onSharePdf: () -> Unit,
    onUpdatePartB: () -> Unit,
    onActivateDraft: () -> Unit,
    onCopyNicJson: () -> Unit,
    onCancelBill: () -> Unit,
    onDeleteBill: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val isCancelled = voucher.status.equals("CANCELLED", ignoreCase = true)
    val isDraft = voucher.status.equals("DRAFT", ignoreCase = true)

    val (statusLabel, statusBg, statusText) = when {
        isCancelled -> Triple("CANCELLED", EwbRedBg, EwbRed)
        isDraft -> Triple("DRAFT", EwbAmberBg, EwbAmberDark)
        else -> Triple("ACTIVE", EwbEmeraldBg, EwbEmeraldDark)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, if (checked) Secondary else SlateBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("eway_card_${voucher.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { onToggleChecked() },
                        colors = CheckboxDefaults.colors(checkedColor = Secondary),
                        modifier = Modifier.size(30.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column {
                        Text(
                            text = voucher.voucherNumber,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDraft) EwbAmberDark else EwbBlue
                        )
                        Text(
                            text = "${voucher.dateLabel} • ${meta.docType} ${meta.docNumber}",
                            fontSize = 12.sp,
                            color = SlateMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(shape = CircleShape, color = statusBg) {
                        Text(
                            text = statusLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = statusText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Box {
                        Surface(
                            onClick = { menuExpanded = true },
                            shape = RoundedCornerShape(7.dp),
                            color = SurfaceContainerLow,
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.size(28.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "E-Way Bill Actions",
                                    tint = SlateMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            if (isDraft) {
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = EwbEmerald, modifier = Modifier.size(17.dp)) },
                                    text = { Text("Generate 12-Digit EWB") },
                                    onClick = {
                                        menuExpanded = false
                                        onActivateDraft()
                                    }
                                )
                            }
                            if (!isCancelled) {
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(17.dp)) },
                                    text = { Text("Update Vehicle (Part-B)") },
                                    onClick = {
                                        menuExpanded = false
                                        onUpdatePartB()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = Secondary, modifier = Modifier.size(17.dp)) },
                                text = { Text("Download PDF") },
                                onClick = {
                                    menuExpanded = false
                                    onDownloadPdf()
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.Print, contentDescription = null, tint = Primary, modifier = Modifier.size(17.dp)) },
                                text = { Text("Print E-Way Bill") },
                                onClick = {
                                    menuExpanded = false
                                    onPrintBill()
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null, tint = Primary, modifier = Modifier.size(17.dp)) },
                                text = { Text("Share PDF") },
                                onClick = {
                                    menuExpanded = false
                                    onSharePdf()
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(17.dp)) },
                                text = { Text("Copy NIC JSON") },
                                onClick = {
                                    menuExpanded = false
                                    onCopyNicJson()
                                }
                            )
                            if (!isCancelled) {
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Rounded.Cancel, contentDescription = null, tint = EwbAmber, modifier = Modifier.size(17.dp)) },
                                    text = { Text("Cancel (Rule 138(9))") },
                                    onClick = {
                                        menuExpanded = false
                                        onCancelBill()
                                    }
                                )
                            }
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = Error, modifier = Modifier.size(17.dp)) },
                                text = { Text("Delete", color = Error) },
                                onClick = {
                                    menuExpanded = false
                                    onDeleteBill()
                                }
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = voucher.partyName,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            if (meta.destinationPlace.isNotBlank()) {
                                append("${meta.destinationPlace} • ")
                            }
                            append("PIN ${meta.toPin} (${meta.distanceKm} km)")
                        },
                        fontSize = 12.sp,
                        color = SlateMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatInr(voucher.amount),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Primary
                    )
                    Text(
                        text = "Valid: ${voucher.timeLabel}",
                        fontSize = 10.sp,
                        color = SlateMuted
                    )
                }
            }

            HorizontalDivider(color = SlateBorder.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Part-B: ${meta.transportMode} • ${meta.vehicleNumber.ifBlank { "Vehicle Pending" }}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = OnSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onDownloadPdf,
                        modifier = Modifier.size(34.dp).testTag("eway_pdf_${voucher.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = "Download E-Way Bill PDF",
                            tint = Secondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onPrintBill,
                        modifier = Modifier.size(34.dp).testTag("eway_print_${voucher.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Print,
                            contentDescription = "Print E-Way Bill",
                            tint = Primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onSharePdf,
                        modifier = Modifier.size(34.dp).testTag("eway_share_${voucher.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share E-Way Bill PDF",
                            tint = Primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (isDraft) {
                        Surface(
                            onClick = onActivateDraft,
                            shape = CircleShape,
                            color = EwbEmeraldBg
                        ) {
                            Text(
                                text = "Generate EWB",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = EwbEmeraldDark,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EwbCompactField(
    label: String,
    value: String,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            color = SlateMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = SurfaceContainerLow,
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 9.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(placeholder, fontSize = 12.sp, color = SlateMuted)
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                    cursorBrush = SolidColor(Secondary),
                    textStyle = TextStyle(
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
