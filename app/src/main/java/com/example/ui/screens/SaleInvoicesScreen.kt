package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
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
import com.example.data.PartyEntity
import com.example.data.SalesDocMode
import com.example.data.VoucherEntity
import com.example.data.VoucherLineItemEntity
import com.example.data.VoucherType
import com.example.viewmodel.CompanyProfile
import com.example.ui.components.BuildXBottomBarContainer
import com.example.ui.components.BuildXSearchBar
import com.example.ui.components.BuildXTopBar
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.BlueSoftBorder
import com.example.ui.theme.CardStroke
import com.example.ui.theme.OnSurface
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.PayableBg
import com.example.ui.theme.PayableSubText
import com.example.ui.theme.PayableText
import com.example.ui.theme.Primary
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableSubText
import com.example.ui.theme.ReceivableText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateBg
import com.example.ui.theme.SlateLight
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface
import com.example.ui.theme.SurfaceContainer
import com.example.viewmodel.formatInr
import com.example.util.InvoicePdfPrinter
import com.example.util.WindowsExcelExporter
import java.util.Locale
import kotlin.math.ceil

private enum class SaleInvoiceBucket { OVERDUE, PARTIAL, SETTLED }

private data class SaleInvoiceDisplayItem(
    val voucher: VoucherEntity,
    val party: PartyEntity?,
    val groupLabel: String,
    val gstin: String,
    val bucket: SaleInvoiceBucket,
    val receivedAmount: Double,
    val dueAmount: Double,
    val metaTag: String,
    val footerMeta: String
)

private val SalePeriodOptions = listOf(
    "This Month • Nov 01–30",
    "Previous Month • Oct 01–31",
    "Current Quarter • Q3 FY 26-27",
    "Entire FY 2026-27"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaleInvoicesScreen(
    companyName: String,
    vouchers: List<VoucherEntity>,
    parties: List<PartyEntity>,
    availableGroups: List<String>,
    isEstimateMode: Boolean = false,
    docMode: SalesDocMode = if (isEstimateMode) SalesDocMode.ESTIMATE else SalesDocMode.SALE,
    companyProfile: CompanyProfile? = null,
    voucherLineItems: List<VoucherLineItemEntity> = emptyList(),
    primaryBank: BankAccountEntity? = null,
    onBack: () -> Unit,
    onAddSaleClick: () -> Unit,
    onEditInvoiceClick: (VoucherEntity) -> Unit,
    onDeleteInvoiceClick: (VoucherEntity) -> Unit = {},
    onConvertEstimateClick: (VoucherEntity) -> Unit = {},
    onSettleCreditNoteClick: (VoucherEntity) -> Unit = {},
    onRecordPaymentClick: (Long?) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    var searchQuery by remember { mutableStateOf("") }
    var selectedStatusTab by remember(docMode) { mutableStateOf("all") } // all, overdue, partial, settled
    var selectedPeriod by remember { mutableStateOf(SalePeriodOptions.first()) }
    var selectedGroup by remember { mutableStateOf("All Groups") }
    var periodMenuExpanded by remember { mutableStateOf(false) }
    var groupMenuExpanded by remember { mutableStateOf(false) }
    var pageSizeMenuExpanded by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var viewingReceiptItem by remember { mutableStateOf<SaleInvoiceDisplayItem?>(null) }
    var deletingInvoiceItem by remember { mutableStateOf<SaleInvoiceDisplayItem?>(null) }

    var currentPage by remember { mutableIntStateOf(1) }
    var pageSize by remember { mutableIntStateOf(20) }
    var jumpPageInput by remember { mutableStateOf("1") }

    // Map Room Sales / Estimate / Proforma / Order / Challan / Credit Note vouchers + party metadata
    val allSaleItems = remember(vouchers, parties, docMode) {
        val partyById = parties.associateBy { it.id }
        val partyByName = parties.associateBy { it.name.uppercase(Locale.getDefault()) }

        vouchers
            .filter { v ->
                val st = v.status.uppercase(Locale.getDefault())
                v.voucherType == docMode.voucherType &&
                    !v.isDeleted &&
                    st != "CANCELLED" && st != "VOID" && st != "DELETED"
            }
            .sortedByDescending { it.id }
            .mapIndexed { idx, v ->
                val party = partyById[v.partyId] ?: partyByName[v.partyName.uppercase(Locale.getDefault())]
                val upperStatus = v.status.uppercase(Locale.getDefault())
                val bucket = when {
                    docMode.isLedgerNeutral -> when (upperStatus) {
                        "CONVERTED", "COMPLETED", "INVOICED" -> SaleInvoiceBucket.SETTLED
                        "EXPIRED", "OVERDUE", "CANCELLED" -> SaleInvoiceBucket.OVERDUE
                        else -> SaleInvoiceBucket.PARTIAL
                    }
                    docMode.isCreditNote -> when {
                        upperStatus == "SETTLED" || upperStatus == "PAID" || upperStatus == "REFUNDED" ->
                            SaleInvoiceBucket.SETTLED
                        upperStatus == "PARTIAL" || (v.remainingBalance > 0.009 && v.remainingBalance < v.amount) ->
                            SaleInvoiceBucket.PARTIAL
                        else -> SaleInvoiceBucket.OVERDUE
                    }
                    else -> when {
                        upperStatus == "PAID" || upperStatus == "SETTLED" || v.remainingBalance <= 0.009 && upperStatus != "UNPAID" && upperStatus != "OVERDUE" ->
                            SaleInvoiceBucket.SETTLED
                        upperStatus == "PARTIAL" || (v.remainingBalance > 0.0 && v.remainingBalance < v.amount) ->
                            SaleInvoiceBucket.PARTIAL
                        else -> SaleInvoiceBucket.OVERDUE
                    }
                }
                val due = if (docMode.isLedgerNeutral) {
                    0.0
                } else {
                    when (bucket) {
                        SaleInvoiceBucket.SETTLED -> 0.0
                        else -> if (v.remainingBalance > 0.0) v.remainingBalance else v.amount
                    }
                }
                val received = (v.amount - due).coerceAtLeast(0.0)
                val group = party?.partyGroup?.takeIf { it.isNotBlank() } ?: ""
                val gstin = party?.gstin?.takeIf { it.isNotBlank() } ?: v.partyGstin
                val metaTag = when {
                    docMode == SalesDocMode.ESTIMATE -> when (bucket) {
                        SaleInvoiceBucket.OVERDUE -> "Validity Ended"
                        SaleInvoiceBucket.PARTIAL -> "Valid 15 Days"
                        SaleInvoiceBucket.SETTLED -> "Invoiced ✓"
                    }
                    docMode == SalesDocMode.PROFORMA -> when (bucket) {
                        SaleInvoiceBucket.OVERDUE -> "Validity Ended"
                        SaleInvoiceBucket.PARTIAL -> "Proforma Open"
                        SaleInvoiceBucket.SETTLED -> "Invoiced ✓"
                    }
                    docMode == SalesDocMode.SALE_ORDER -> when (bucket) {
                        SaleInvoiceBucket.OVERDUE -> "Dispatch Late"
                        SaleInvoiceBucket.PARTIAL -> "Order Open"
                        SaleInvoiceBucket.SETTLED -> "Invoiced ✓"
                    }
                    docMode == SalesDocMode.DELIVERY_CHALLAN -> when (bucket) {
                        SaleInvoiceBucket.OVERDUE -> "Cancelled"
                        SaleInvoiceBucket.PARTIAL -> "Dispatched"
                        SaleInvoiceBucket.SETTLED -> "Invoiced ✓"
                    }
                    docMode.isCreditNote -> when (bucket) {
                        SaleInvoiceBucket.OVERDUE -> if (docMode.isPurchase) "Debit ${compactRupee(due)}" else "Credit ${compactRupee(due)}"
                        SaleInvoiceBucket.PARTIAL -> "Refd ${compactRupee(received)}"
                        SaleInvoiceBucket.SETTLED -> "Settled ✓"
                    }
                    docMode == SalesDocMode.PURCHASE_ORDER -> when (bucket) {
                        SaleInvoiceBucket.OVERDUE -> "Delivery Late"
                        SaleInvoiceBucket.PARTIAL -> "PO Open"
                        SaleInvoiceBucket.SETTLED -> "Billed ✓"
                    }
                    docMode.isPurchase -> when (bucket) {
                        SaleInvoiceBucket.OVERDUE -> "Due Payable"
                        SaleInvoiceBucket.PARTIAL -> "Paid ${compactRupee(received)}"
                        SaleInvoiceBucket.SETTLED -> "Paid ✓"
                    }
                    else -> when (bucket) {
                        SaleInvoiceBucket.OVERDUE -> "Unpaid"
                        SaleInvoiceBucket.PARTIAL -> "Recvd ${compactRupee(received)}"
                        SaleInvoiceBucket.SETTLED -> "Settled ✓"
                    }
                }
                val footerMeta = v.note.trim()
                SaleInvoiceDisplayItem(
                    voucher = v,
                    party = party,
                    groupLabel = group,
                    gstin = gstin,
                    bucket = bucket,
                    receivedAmount = received,
                    dueAmount = due,
                    metaTag = metaTag,
                    footerMeta = footerMeta
                )
            }
    }

    val totalCount = allSaleItems.size
    val overdueCount = remember(allSaleItems) { allSaleItems.count { it.bucket == SaleInvoiceBucket.OVERDUE } }
    val partialCount = remember(allSaleItems) { allSaleItems.count { it.bucket == SaleInvoiceBucket.PARTIAL } }
    val settledCount = remember(allSaleItems) { allSaleItems.count { it.bucket == SaleInvoiceBucket.SETTLED } }

    val activeFilterCount = remember(selectedPeriod, selectedGroup, selectedStatusTab) {
        var count = 1 // Period active
        if (selectedGroup != "All Groups") count++
        if (selectedStatusTab != "all") count++
        count
    }

    val filteredItems = remember(allSaleItems, searchQuery, selectedStatusTab, selectedGroup) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        allSaleItems.filter { item ->
            val statusOk = when (selectedStatusTab) {
                "overdue" -> item.bucket == SaleInvoiceBucket.OVERDUE
                "partial" -> item.bucket == SaleInvoiceBucket.PARTIAL
                "settled" -> item.bucket == SaleInvoiceBucket.SETTLED
                else -> true
            }
            if (!statusOk) return@filter false

            val groupOk = selectedGroup == "All Groups" ||
                item.groupLabel.equals(selectedGroup, ignoreCase = true)
            if (!groupOk) return@filter false

            if (q.isEmpty()) return@filter true
            item.voucher.voucherNumber.lowercase(Locale.getDefault()).contains(q) ||
                item.voucher.partyName.lowercase(Locale.getDefault()).contains(q) ||
                item.gstin.lowercase(Locale.getDefault()).contains(q) ||
                item.groupLabel.lowercase(Locale.getDefault()).contains(q)
        }
    }

    val totalPages = remember(filteredItems.size, pageSize) {
        ceil(filteredItems.size.coerceAtLeast(1).toDouble() / pageSize.toDouble()).toInt().coerceAtLeast(1)
    }
    val safePage = currentPage.coerceIn(1, totalPages)
    val startIndex = (safePage - 1) * pageSize
    val endIndex = (startIndex + pageSize).coerceAtMost(filteredItems.size)
    val pageItems = remember(filteredItems, safePage, pageSize) {
        if (filteredItems.isEmpty()) emptyList() else filteredItems.subList(startIndex, endIndex)
    }

    fun shareText(subject: String, body: String, fallbackMsg: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        val launched = runCatching {
            context.startActivity(Intent.createChooser(intent, subject))
        }.isSuccess
        if (!launched) {
            onShowFeedback(fallbackMsg)
        }
    }

    val listState = rememberLazyListState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Surface)
    ) {
        // Unified Clean Light Accounting Top Bar matching code_a9675cbc.html
        BuildXTopBar(
            title = docMode.listTitle,
            badgeText = "$totalCount Total",
            companyName = companyName,
            fiscalYear = "FY 2026-27",
            onBack = onBack,
            backTestTag = if (docMode == SalesDocMode.SALE) "sale_invoices_back_button" else "${docMode.name.lowercase(Locale.US)}_back_button",
            trailingContent = {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, CardStroke),
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .clickable { showFilterSheet = true }
                        .testTag("sale_invoices_filter_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Open invoice filters",
                            tint = Secondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Filters",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = OnSurface
                        )
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(Primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$activeFilterCount",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .mouseVerticalDragScroll(listState)
                .lazyColumnScrollbar(listState),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = 10.dp,
                bottom = 20.dp
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (docMode.isPurchase) {
                item(key = "purchase_kpi_summary") {
                    val totalPurchaseAmt = remember(allSaleItems) { allSaleItems.sumOf { it.voucher.amount } }
                    val totalPaidAmt = remember(allSaleItems) { allSaleItems.sumOf { it.receivedAmount } }
                    val totalPayableAmt = remember(allSaleItems) { allSaleItems.sumOf { it.dueAmount } }
                    val isPoMode = docMode.isLedgerNeutral
                    val isDebitMode = docMode.isCreditNote
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, CardStroke),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = when {
                                        isDebitMode -> "TOTAL DEBIT"
                                        isPoMode -> "TOTAL PO VALUE"
                                        else -> "TOTAL PURCHASE"
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateLight,
                                    maxLines = 1
                                )
                                Text(
                                    text = formatInr(totalPurchaseAmt, includeDecimals = false),
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isPoMode || isDebitMode) BlueSoftBg else ReceivableBg,
                            border = BorderStroke(
                                1.dp,
                                if (isPoMode || isDebitMode) BlueSoftBorder else ReceivableSubText.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = when {
                                        isDebitMode -> "OPEN DEBIT"
                                        isPoMode -> "OPEN ORDERS"
                                        else -> "PAID"
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPoMode || isDebitMode) Primary else ReceivableSubText,
                                    maxLines = 1
                                )
                                Text(
                                    text = when {
                                        isDebitMode -> formatInr(totalPayableAmt, includeDecimals = false)
                                        isPoMode -> "$partialCount Open"
                                        else -> formatInr(totalPaidAmt, includeDecimals = false)
                                    },
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPoMode || isDebitMode) Primary else ReceivableText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isPoMode || isDebitMode) ReceivableBg else PayableBg,
                            border = BorderStroke(
                                1.dp,
                                if (isPoMode || isDebitMode) ReceivableSubText.copy(alpha = 0.25f) else PayableSubText.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = when {
                                        isDebitMode -> "SETTLED"
                                        isPoMode -> "CONVERTED"
                                        else -> "PAYABLE"
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPoMode || isDebitMode) ReceivableSubText else PayableSubText,
                                    maxLines = 1
                                )
                                Text(
                                    text = when {
                                        isDebitMode -> "$settledCount Settled"
                                        isPoMode -> "$settledCount Billed"
                                        else -> formatInr(totalPayableAmt, includeDecimals = false)
                                    },
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isPoMode || isDebitMode) ReceivableText else PayableText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Controls: 2-Col Quick Dropdowns + Search + Status Filter Chips
            item(key = "sale_controls") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Quick Dropdown Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, CardStroke),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { periodMenuExpanded = true }
                                    .testTag("sale_period_dropdown")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CalendarMonth,
                                            contentDescription = null,
                                            tint = SlateMuted,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = selectedPeriod,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = OnSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = SlateLight,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = periodMenuExpanded,
                                onDismissRequest = { periodMenuExpanded = false },
                                containerColor = Color.White
                            ) {
                                SalePeriodOptions.forEach { periodOpt ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = periodOpt,
                                                fontSize = 12.sp,
                                                fontWeight = if (periodOpt == selectedPeriod) FontWeight.Bold else FontWeight.Medium,
                                                color = if (periodOpt == selectedPeriod) Secondary else OnSurface
                                            )
                                        },
                                        onClick = {
                                            selectedPeriod = periodOpt
                                            periodMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            val groupCount = (availableGroups.size - 1).coerceAtLeast(1)
                            val groupDisplay = if (selectedGroup == "All Groups") {
                                "All Groups ($groupCount)"
                            } else {
                                selectedGroup
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, CardStroke),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { groupMenuExpanded = true }
                                    .testTag("sale_group_dropdown")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Category,
                                            contentDescription = null,
                                            tint = SlateMuted,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = groupDisplay,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = OnSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = SlateLight,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = groupMenuExpanded,
                                onDismissRequest = { groupMenuExpanded = false },
                                containerColor = Color.White
                            ) {
                                availableGroups.forEach { groupOpt ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = groupOpt,
                                                fontSize = 12.sp,
                                                fontWeight = if (groupOpt == selectedGroup) FontWeight.Bold else FontWeight.Medium,
                                                color = if (groupOpt == selectedGroup) Secondary else OnSurface
                                            )
                                        },
                                        onClick = {
                                            selectedGroup = groupOpt
                                            currentPage = 1
                                            groupMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Search Bar
                    BuildXSearchBar(
                        query = searchQuery,
                        placeholder = docMode.searchPlaceholder,
                        onQueryChange = {
                            searchQuery = it
                            currentPage = 1
                        },
                        testTag = "sale_invoices_search_input"
                    )

                    // Horizontal Status Filter Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SaleStatusChip(
                            label = "All ($totalCount)",
                            selected = selectedStatusTab == "all",
                            unselectedBg = Color.White,
                            unselectedText = OnSurfaceVariant,
                            unselectedBorder = CardStroke,
                            testTag = "sale_tab_all",
                            onClick = {
                                selectedStatusTab = "all"
                                currentPage = 1
                            }
                        )
                        if (docMode.isLedgerNeutral) {
                            SaleStatusChip(
                                label = "${docMode.partialChipLabel} ($partialCount)",
                                selected = selectedStatusTab == "partial",
                                unselectedBg = BlueSoftBg,
                                unselectedText = Primary,
                                unselectedBorder = BlueSoftBorder,
                                testTag = "sale_tab_partial",
                                onClick = {
                                    selectedStatusTab = "partial"
                                    currentPage = 1
                                }
                            )
                            SaleStatusChip(
                                label = "${docMode.settledChipLabel} ($settledCount)",
                                selected = selectedStatusTab == "settled",
                                unselectedBg = ReceivableBg,
                                unselectedText = ReceivableText,
                                unselectedBorder = ReceivableSubText.copy(alpha = 0.25f),
                                testTag = "sale_tab_settled",
                                onClick = {
                                    selectedStatusTab = "settled"
                                    currentPage = 1
                                }
                            )
                            SaleStatusChip(
                                label = "${docMode.overdueChipLabel} ($overdueCount)",
                                selected = selectedStatusTab == "overdue",
                                unselectedBg = PayableBg,
                                unselectedText = PayableText,
                                unselectedBorder = PayableSubText.copy(alpha = 0.25f),
                                testTag = "sale_tab_overdue",
                                onClick = {
                                    selectedStatusTab = "overdue"
                                    currentPage = 1
                                }
                            )
                        } else {
                            SaleStatusChip(
                                label = "${docMode.overdueChipLabel} ($overdueCount)",
                                selected = selectedStatusTab == "overdue",
                                unselectedBg = if (docMode.isCreditNote) BlueSoftBg else PayableBg,
                                unselectedText = if (docMode.isCreditNote) Primary else PayableText,
                                unselectedBorder = if (docMode.isCreditNote) BlueSoftBorder else PayableSubText.copy(alpha = 0.25f),
                                testTag = "sale_tab_overdue",
                                onClick = {
                                    selectedStatusTab = "overdue"
                                    currentPage = 1
                                }
                            )
                            SaleStatusChip(
                                label = "${docMode.partialChipLabel} ($partialCount)",
                                selected = selectedStatusTab == "partial",
                                unselectedBg = SurfaceContainer,
                                unselectedText = OnSurfaceVariant,
                                unselectedBorder = CardStroke,
                                testTag = "sale_tab_partial",
                                onClick = {
                                    selectedStatusTab = "partial"
                                    currentPage = 1
                                }
                            )
                            SaleStatusChip(
                                label = "${docMode.settledChipLabel} ($settledCount)",
                                selected = selectedStatusTab == "settled",
                                unselectedBg = ReceivableBg,
                                unselectedText = ReceivableText,
                                unselectedBorder = ReceivableSubText.copy(alpha = 0.25f),
                                testTag = "sale_tab_settled",
                                onClick = {
                                    selectedStatusTab = "settled"
                                    currentPage = 1
                                }
                            )
                        }
                    }
                }
            }

            // High-Density Document Cards
            if (pageItems.isEmpty()) {
                item(key = "sale_empty") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardStroke),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 28.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = docMode.emptyTitle,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnSurface
                            )
                            Text(
                                text = docMode.emptySubtitle,
                                fontSize = 12.sp,
                                color = SlateLight,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(pageItems, key = { it.voucher.id }) { item ->
                    val itemLines = remember(voucherLineItems, item.voucher.id) {
                        voucherLineItems.filter { it.voucherId == item.voucher.id }
                    }
                    val pdfMeta = remember(companyProfile, item.party) {
                        val addrParts = listOfNotNull(
                            companyProfile?.fullAddress?.takeIf { it.isNotBlank() },
                            companyProfile?.city?.takeIf { it.isNotBlank() },
                            companyProfile?.pincode?.takeIf { it.isNotBlank() }
                        )
                        InvoicePdfPrinter.InvoicePartyMeta(
                            companyAddress = addrParts.joinToString(", "),
                            companyPhone = companyProfile?.phone.orEmpty(),
                            companyEmail = companyProfile?.email.orEmpty(),
                            companyPan = companyProfile?.gstin?.takeIf { it.length >= 12 }?.substring(2, 12).orEmpty(),
                            companyState = companyProfile?.state.orEmpty(),
                            partyAddress = item.party?.billingAddress?.ifBlank { item.party.area }.orEmpty(),
                            partyPhone = item.party?.phone.orEmpty(),
                            partyState = item.party?.state.orEmpty()
                        )
                    }
                    val resolvedCompanyGstin = companyProfile?.gstin.orEmpty()
                    HighDensitySaleInvoiceCard(
                        item = item,
                        docMode = docMode,
                        onCardClick = { onEditInvoiceClick(item.voucher) },
                        onDownloadPdfClick = {
                            InvoicePdfPrinter.savePdfToDownloads(
                                context = context,
                                companyName = companyName,
                                companyGstin = resolvedCompanyGstin,
                                docTitle = docMode.docSingular.uppercase(Locale.US),
                                voucher = item.voucher,
                                lineItems = itemLines,
                                primaryBank = primaryBank,
                                meta = pdfMeta
                            ).onSuccess { fileName ->
                                onShowFeedback("Downloaded PDF: $fileName")
                            }.onFailure { err ->
                                onShowFeedback("PDF download failed: ${err.message ?: "Unavailable"}")
                            }
                        },
                        onPrintClick = {
                            InvoicePdfPrinter.printVoucher(
                                context = context,
                                companyName = companyName,
                                companyGstin = resolvedCompanyGstin,
                                docTitle = docMode.docSingular.uppercase(Locale.US),
                                voucher = item.voucher,
                                lineItems = itemLines,
                                primaryBank = primaryBank,
                                meta = pdfMeta
                            ).onSuccess {
                                onShowFeedback("Opened print preview for ${docMode.docSingular} ${item.voucher.voucherNumber}")
                            }.onFailure { err ->
                                onShowFeedback("Print failed: ${err.message ?: "Unavailable"}")
                            }
                        },
                        onShareClick = {
                            InvoicePdfPrinter.shareVoucherPdf(
                                context = context,
                                companyName = companyName,
                                companyGstin = resolvedCompanyGstin,
                                docTitle = docMode.docSingular.uppercase(Locale.US),
                                voucher = item.voucher,
                                lineItems = itemLines,
                                primaryBank = primaryBank,
                                meta = pdfMeta
                            ).onFailure {
                                shareText(
                                    subject = "${docMode.docSingular} ${item.voucher.voucherNumber}",
                                    body = "$companyName — ${docMode.docSingular} ${item.voucher.voucherNumber}\nParty: ${item.voucher.partyName}\nDate: ${item.voucher.dateLabel}\nTotal: ${formatInr(item.voucher.amount)}\nStatus: ${item.voucher.status}",
                                    fallbackMsg = "${docMode.docSingular} ${item.voucher.voucherNumber} ready to share"
                                )
                            }
                        },
                        onDeleteClick = {
                            deletingInvoiceItem = item
                        },
                        onSendReminder = {
                            when {
                                docMode.isLedgerNeutral -> onConvertEstimateClick(item.voucher)
                                docMode.isCreditNote -> onSettleCreditNoteClick(item.voucher)
                                docMode.isPurchase -> onRecordPaymentClick(item.party?.id)
                                else -> shareText(
                                    subject = "Payment Reminder — ${item.voucher.voucherNumber}",
                                    body = "Dear ${item.voucher.partyName},\nGentle reminder for Invoice ${item.voucher.voucherNumber} dated ${item.voucher.dateLabel}.\nPending Due: ${formatInr(item.dueAmount)}.\n— $companyName",
                                    fallbackMsg = "Payment reminder prepared for ${item.voucher.partyName}"
                                )
                            }
                        },
                        onRecordPayment = {
                            when {
                                docMode.isLedgerNeutral -> onConvertEstimateClick(item.voucher)
                                docMode.isCreditNote -> onSettleCreditNoteClick(item.voucher)
                                else -> onRecordPaymentClick(item.party?.id)
                            }
                        },
                        onViewReceipt = {
                            if (docMode != SalesDocMode.SALE && docMode != SalesDocMode.PURCHASE) {
                                onEditInvoiceClick(item.voucher)
                            } else {
                                viewingReceiptItem = item
                            }
                        }
                    )
                }
            }

            // High-Capacity Pagination Card (matching code_a9675cbc.html)
            item(key = "sale_pagination") {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, CardStroke),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Top Row: Showing X-Y of Z + Page Size
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val unitNoun = docMode.docPlural
                            val showingText = if (filteredItems.isEmpty()) {
                                "Showing 0 of 0 $unitNoun"
                            } else {
                                "Showing ${startIndex + 1}–$endIndex of ${filteredItems.size} $unitNoun"
                            }
                            Text(
                                text = showingText,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = SlateMuted
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = "Show:",
                                    fontSize = 11.sp,
                                    color = SlateLight
                                )
                                Box {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = SurfaceContainer,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { pageSizeMenuExpanded = true }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = "$pageSize",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = OnSurface
                                            )
                                            Icon(
                                                imageVector = Icons.Rounded.ExpandMore,
                                                contentDescription = null,
                                                tint = SlateMuted,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                    DropdownMenu(
                                        expanded = pageSizeMenuExpanded,
                                        onDismissRequest = { pageSizeMenuExpanded = false },
                                        containerColor = Color.White
                                    ) {
                                        listOf(10, 20, 50, 100).forEach { sizeOpt ->
                                            DropdownMenuItem(
                                                text = { Text("$sizeOpt per page", fontSize = 12.sp) },
                                                onClick = {
                                                    pageSize = sizeOpt
                                                    currentPage = 1
                                                    jumpPageInput = "1"
                                                    pageSizeMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Page Number Navigation Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val canPrev = safePage > 1
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = if (canPrev) BlueSoftBg else SurfaceContainer,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .clickable(enabled = canPrev) {
                                        currentPage = (safePage - 1).coerceAtLeast(1)
                                        jumpPageInput = "$currentPage"
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                        contentDescription = "Previous page",
                                        tint = if (canPrev) Primary else SlateLight,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Prev",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (canPrev) Primary else SlateLight
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val visiblePages = (1..totalPages.coerceAtMost(4)).toList()
                                visiblePages.forEach { pg ->
                                    val isCur = pg == safePage
                                    Surface(
                                        shape = RoundedCornerShape(7.dp),
                                        color = if (isCur) Primary else SurfaceContainer,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(7.dp))
                                            .clickable {
                                                currentPage = pg
                                                jumpPageInput = "$pg"
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "$pg",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isCur) Color.White else OnSurface
                                            )
                                        }
                                    }
                                }
                            }

                            val canNext = safePage < totalPages
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = if (canNext) BlueSoftBg else SurfaceContainer,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .clickable(enabled = canNext) {
                                        currentPage = (safePage + 1).coerceAtMost(totalPages)
                                        jumpPageInput = "$currentPage"
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Next",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (canNext) Primary else SlateLight
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = "Next page",
                                        tint = if (canNext) Primary else SlateLight,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        // Jump to Page Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Jump to page:",
                                fontSize = 11.sp,
                                color = SlateLight
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = SurfaceContainer,
                                modifier = Modifier
                                    .width(44.dp)
                                    .height(26.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    BasicTextField(
                                        value = jumpPageInput,
                                        onValueChange = { raw -> jumpPageInput = raw.filter { it.isDigit() }.take(3) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        textStyle = TextStyle(
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = OnSurface,
                                            textAlign = TextAlign.Center
                                        ),
                                        cursorBrush = SolidColor(Secondary),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = SurfaceContainer,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        val target = jumpPageInput.toIntOrNull()?.coerceIn(1, totalPages) ?: 1
                                        currentPage = target
                                        jumpPageInput = "$target"
                                    }
                            ) {
                                Text(
                                    text = "Go",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Fixed Bottom Action Dock: PDF / ZIP Export + Add Sale / Estimate
        BuildXBottomBarContainer {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = BlueSoftBg,
                border = BorderStroke(1.dp, BlueSoftBorder),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable {
                        val docTitle = "${docMode.listTitle} Register"
                        val docNoun = docMode.docPlural.lowercase(Locale.getDefault())
                        val xlsxBytes = WindowsExcelExporter.buildVoucherRegisterXlsx(
                            registerTitle = docTitle,
                            vouchers = filteredItems.map { it.voucher }
                        )
                        val baseName = "BUILDxGST_${docMode.name}_Register"
                        WindowsExcelExporter.saveXlsxToDownloads(context, baseName, xlsxBytes)
                            .onSuccess { savedName ->
                                onShowFeedback("Saved Excel ($savedName) • ${filteredItems.size} $docNoun")
                                WindowsExcelExporter.shareXlsxFile(context, baseName, xlsxBytes)
                            }
                            .onFailure { err ->
                                onShowFeedback("Excel export failed: ${err.message ?: "error"}")
                            }
                    }
                    .testTag("sale_invoices_export_button")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        tint = Primary,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Excel / PDF Export",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Primary
                    )
                }
            }

            Button(
                onClick = onAddSaleClick,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Primary,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("sale_invoices_add_sale_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddCircleOutline,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = docMode.addCtaLabel,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    // Filter Invoices Bottom Sheet
    if (showFilterSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = sheetState,
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
            dragHandle = null
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = docMode.filterTitle,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface
                    )
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(SurfaceContainer)
                            .clickable { showFilterSheet = false },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = SlateMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                HorizontalDivider(color = SurfaceContainer)
                Text(
                    text = docMode.filterStatusHeader,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = SlateLight
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val sheetStatuses = if (docMode.isLedgerNeutral) {
                        listOf(
                            "all" to "All",
                            "partial" to docMode.partialChipLabel,
                            "settled" to docMode.settledChipLabel,
                            "overdue" to docMode.overdueChipLabel
                        )
                    } else {
                        listOf(
                            "all" to "All",
                            "overdue" to docMode.overdueChipLabel,
                            "partial" to docMode.partialChipLabel,
                            "settled" to docMode.settledChipLabel
                        )
                    }
                    sheetStatuses.forEach { (key, label) ->
                        val selected = selectedStatusTab == key
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) Primary else SlateBg,
                            border = BorderStroke(1.dp, if (selected) Primary else CardStroke),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    selectedStatusTab = key
                                    currentPage = 1
                                }
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else SlateMuted,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            selectedStatusTab = "all"
                            selectedGroup = "All Groups"
                            selectedPeriod = SalePeriodOptions.first()
                            searchQuery = ""
                            currentPage = 1
                            showFilterSheet = false
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CardStroke),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                    ) {
                        Text("Reset", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = OnSurfaceVariant)
                    }
                    Button(
                        onClick = { showFilterSheet = false },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Secondary),
                        modifier = Modifier
                            .weight(2f)
                            .height(42.dp)
                    ) {
                        Text("Apply Filters", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    // View Receipt Dialog for Settled Invoices
    viewingReceiptItem?.let { rec ->
        AlertDialog(
            onDismissRequest = { viewingReceiptItem = null },
            containerColor = Color.White,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ReceiptLong,
                        contentDescription = null,
                        tint = ReceivableSubText,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Receipt ${rec.voucher.voucherNumber}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(rec.voucher.partyName, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = OnSurface)
                    Text(
                        text = "${rec.voucher.dateLabel} • GST ${rec.voucher.gstPercent}% • ${rec.groupLabel}",
                        fontSize = 11.5.sp,
                        color = SlateLight
                    )
                    HorizontalDivider(color = SurfaceContainer)
                    Text("${docMode.docSingular} Total: ${formatInr(rec.voucher.amount)}", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = OnSurface)
                    Text("Payment Status: PAID (${rec.footerMeta})", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ReceivableText)
                    Text("GSTIN: ${rec.gstin}", fontSize = 11.5.sp, color = SlateMuted)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onEditInvoiceClick(rec.voucher)
                        viewingReceiptItem = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Secondary)
                ) {
                    Text("Open ${docMode.docSingular}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewingReceiptItem = null }) {
                    Text("Close", color = SlateMuted)
                }
            }
        )
    }

    // Delete Invoice Confirmation Dialog
    deletingInvoiceItem?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingInvoiceItem = null },
            containerColor = Color.White,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = PayableSubText,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = docMode.deleteDialogTitle,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Are you sure you want to permanently delete ${target.voucher.voucherNumber}?",
                        fontSize = 12.5.sp,
                        color = OnSurfaceVariant
                    )
                    Text(
                        text = "${target.voucher.partyName} • ${formatInr(target.voucher.amount)}",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteInvoiceClick(target.voucher)
                        deletingInvoiceItem = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PayableSubText,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("confirm_delete_invoice_button")
                ) {
                    Text("Delete", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingInvoiceItem = null }) {
                    Text("Cancel", color = SlateMuted)
                }
            }
        )
    }
}

@Composable
private fun SaleStatusChip(
    label: String,
    selected: Boolean,
    unselectedBg: Color,
    unselectedText: Color,
    unselectedBorder: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = if (selected) Primary else unselectedBg,
        border = if (selected) null else BorderStroke(1.dp, unselectedBorder),
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
            color = if (selected) Color.White else unselectedText,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun HighDensitySaleInvoiceCard(
    item: SaleInvoiceDisplayItem,
    docMode: SalesDocMode = SalesDocMode.SALE,
    onCardClick: () -> Unit,
    onDownloadPdfClick: () -> Unit,
    onPrintClick: () -> Unit,
    onShareClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onSendReminder: () -> Unit,
    onRecordPayment: () -> Unit,
    onViewReceipt: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onCardClick)
            .testTag("sale_invoice_card_${item.voucher.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Row 1: Party Name (clean, without extra GSTIN/tag clutter) | Status Badge + Meta
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.voucher.partyName,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = OnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    when (item.bucket) {
                        SaleInvoiceBucket.OVERDUE -> {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = if (docMode.isCreditNote) BlueSoftBg else PayableBg
                            ) {
                                Text(
                                    text = docMode.overdueBadgeLabel,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (docMode.isCreditNote) Primary else PayableText,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = item.metaTag,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (docMode.isCreditNote) Primary else PayableSubText
                            )
                        }

                        SaleInvoiceBucket.PARTIAL -> {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = if (docMode.isLedgerNeutral) BlueSoftBg else SurfaceContainer
                            ) {
                                Text(
                                    text = docMode.partialBadgeLabel,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (docMode.isLedgerNeutral) Primary else OnSurface,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = item.metaTag,
                                fontSize = 10.sp,
                                color = SlateMuted
                            )
                        }

                        SaleInvoiceBucket.SETTLED -> {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = ReceivableBg
                            ) {
                                Text(
                                    text = docMode.settledBadgeLabel,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ReceivableText,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = docMode.settledBadgeLabel,
                                tint = ReceivableSubText,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            // Row 2: Document # • Date • Tag | Total & Status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = item.voucher.voucherNumber,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = OnSurface,
                        maxLines = 1
                    )
                    Text("•", fontSize = 11.sp, color = SlateLight)
                    Text(
                        text = item.voucher.dateLabel,
                        fontSize = 11.sp,
                        color = SlateMuted,
                        maxLines = 1
                    )
                    if ((docMode != SalesDocMode.SALE && docMode != SalesDocMode.PURCHASE) || item.voucher.gstPercent > 0) {
                        Text("•", fontSize = 11.sp, color = SlateLight)
                        Text(
                            text = docMode.secondaryTagLabel,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Secondary,
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        text = "Tot: ${formatInr(item.voucher.amount, includeDecimals = false)}",
                        fontSize = 11.sp,
                        color = SlateLight
                    )
                    when {
                        docMode.isLedgerNeutral -> when (item.bucket) {
                            SaleInvoiceBucket.OVERDUE -> Text(
                                text = docMode.overdueChipLabel,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = PayableSubText
                            )
                            SaleInvoiceBucket.PARTIAL -> Text(
                                text = "Open ${docMode.docSingular}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Primary
                            )
                            SaleInvoiceBucket.SETTLED -> Text(
                                text = if (docMode.isPurchase) "Billed ✓" else "Invoiced ✓",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = ReceivableText
                            )
                        }
                        docMode.isCreditNote -> {
                            val notePrefix = if (docMode.isPurchase) "DR" else "CR"
                            when (item.bucket) {
                                SaleInvoiceBucket.OVERDUE -> Text(
                                    text = "$notePrefix: ${formatInr(item.dueAmount, includeDecimals = false)}",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Primary
                                )
                                SaleInvoiceBucket.PARTIAL -> Text(
                                    text = "$notePrefix: ${formatInr(item.dueAmount, includeDecimals = false)}",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurface
                                )
                                SaleInvoiceBucket.SETTLED -> Text(
                                    text = "Settled ✓",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ReceivableText
                                )
                            }
                        }
                        else -> when (item.bucket) {
                            SaleInvoiceBucket.OVERDUE -> Text(
                                text = "DUE: ${formatInr(item.dueAmount, includeDecimals = false)}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = PayableSubText
                            )
                            SaleInvoiceBucket.PARTIAL -> Text(
                                text = "BAL: ${formatInr(item.dueAmount, includeDecimals = false)}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnSurface
                            )
                            SaleInvoiceBucket.SETTLED -> Text(
                                text = "Settled ✓",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = ReceivableText
                            )
                        }
                    }
                }
            }

            // Row 3: Compact Action Strip (Print / Share / Delete / Note + Contextual Action Pill)
            Surface(
                shape = RoundedCornerShape(7.dp),
                color = SlateBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = "Download ${docMode.docSingular} PDF",
                            tint = Primary,
                            modifier = Modifier
                                .size(17.dp)
                                .clickable(onClick = onDownloadPdfClick)
                                .testTag("sale_invoice_pdf_${item.voucher.id}")
                        )
                        Icon(
                            imageVector = Icons.Rounded.Print,
                            contentDescription = "Print ${docMode.docSingular}",
                            tint = SlateMuted,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable(onClick = onPrintClick)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share ${docMode.docSingular}",
                            tint = SlateMuted,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable(onClick = onShareClick)
                        )
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete ${docMode.docSingular}",
                            tint = PayableSubText,
                            modifier = Modifier
                                .size(17.dp)
                                .clickable(onClick = onDeleteClick)
                                .testTag("sale_invoice_delete_${item.voucher.id}")
                        )
                        if (item.footerMeta.isNotBlank()) {
                            Text(
                                text = item.footerMeta,
                                fontSize = 10.sp,
                                color = if (item.bucket == SaleInvoiceBucket.SETTLED) ReceivableText else SlateLight,
                                fontWeight = if (item.bucket == SaleInvoiceBucket.SETTLED) FontWeight.Medium else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    when (item.bucket) {
                        SaleInvoiceBucket.OVERDUE -> Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (docMode == SalesDocMode.SALE || docMode == SalesDocMode.PURCHASE) PayableSubText else Secondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onSendReminder)
                        ) {
                            Text(
                                text = when {
                                    docMode.isLedgerNeutral && docMode.isPurchase -> "Convert to Bill"
                                    docMode.isLedgerNeutral -> "Convert to Sale"
                                    docMode.isCreditNote -> if (docMode.isPurchase) "Settle Debit" else "Settle Credit"
                                    docMode.isPurchase -> "Pay Bill"
                                    else -> "Send Reminder"
                                },
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        SaleInvoiceBucket.PARTIAL -> Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Secondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onRecordPayment)
                        ) {
                            Text(
                                text = when {
                                    docMode.isLedgerNeutral && docMode.isPurchase -> "Convert to Bill"
                                    docMode.isLedgerNeutral -> "Convert to Sale"
                                    docMode.isCreditNote -> if (docMode.isPurchase) "Settle Debit" else "Settle Credit"
                                    docMode.isPurchase -> "Pay Balance"
                                    else -> "Record Payment"
                                },
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        SaleInvoiceBucket.SETTLED -> Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = SurfaceContainer,
                            border = BorderStroke(1.dp, CardStroke),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onViewReceipt)
                        ) {
                            Text(
                                text = when {
                                    docMode.isLedgerNeutral -> "View ${docMode.docSingular}"
                                    docMode.isCreditNote -> "View Note"
                                    else -> "View Receipt"
                                },
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = OnSurface,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun compactRupee(amount: Double): String {
    return if (amount >= 1000.0) {
        String.format(Locale.US, "₹%.1fk", amount / 1000.0)
    } else {
        formatInr(amount, includeDecimals = false).replace("₹ ", "₹")
    }
}
