package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.util.WindowsExcelExporter
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PartyEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherType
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
import com.example.domain.TransactionDatePeriod
import com.example.domain.TransactionPeriodKind
import com.example.viewmodel.formatInr
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val PiListEmerald = Color(0xFF059669)
private val PiListEmeraldBg = Color(0xFFECFDF5)
private val PiListEmeraldDark = Color(0xFF047857)
private val PiListCrimson = Color(0xFFE11D48)
private val PiListCrimsonBg = Color(0xFFFFF1F2)
private val PiListCrimsonDark = Color(0xFFBE123C)
private val PiListBlue = Color(0xFF2563EB)
private val PiListBlueBg = Color(0xFFEFF6FF)
private val PiListAmber = Color(0xFFD97706)
private val PiListAmberBg = Color(0xFFFFFBEB)
private val PiListAmberDark = Color(0xFFB45309)
private val PiListDarkChip = Color(0xFF1E40AF)

private enum class PaymentInStatusFilter(val label: String) {
    ALL("All"),
    USED("Used"),
    UNUSED("Unused")
}

@Composable
fun PaymentInListScreen(
    vouchers: List<VoucherEntity>,
    parties: List<PartyEntity>,
    availableGroups: List<String>,
    isPaymentOut: Boolean = false,
    companyProfile: com.example.viewmodel.CompanyProfile? = null,
    primaryBank: com.example.data.BankAccountEntity? = null,
    firmSettings: com.example.data.FirmSettingsEntity? = null,
    referenceDate: Date = Date(),
    timeZone: TimeZone = TimeZone.getDefault(),
    onBack: () -> Unit,
    onAddPaymentInClick: () -> Unit,
    onEditPaymentInClick: (VoucherEntity, PartyEntity?) -> Unit,
    onDeletePaymentInClick: (VoucherEntity) -> Unit,
    onOpenPartyLedger: (Long) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    val accentColor = if (isPaymentOut) PiListCrimson else PiListEmerald
    val accentBg = if (isPaymentOut) PiListCrimsonBg else PiListEmeraldBg
    val accentDark = if (isPaymentOut) PiListCrimsonDark else PiListEmeraldDark

    val periodOptions = remember(referenceDate, timeZone) {
        TransactionDatePeriod.paymentListOptions(referenceDate, timeZone)
    }
    var selectedPeriodKind by remember { mutableStateOf(TransactionPeriodKind.ALL_TIME) }
    val selectedPeriodObj = remember(periodOptions, selectedPeriodKind) {
        periodOptions.firstOrNull { it.kind == selectedPeriodKind } ?: periodOptions.last()
    }
    var selectedGroup by remember { mutableStateOf("All Party Groups") }
    var selectedPartyFilter by remember { mutableStateOf("All Parties") }
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(PaymentInStatusFilter.ALL) }
    var deleteCandidate by remember { mutableStateOf<VoucherEntity?>(null) }

    val targetVoucherType = if (isPaymentOut) VoucherType.PAY_OUT else VoucherType.PAY_IN
    val allPayInVouchers = remember(vouchers, targetVoucherType) {
        vouchers
            .asSequence()
            .filter {
                it.voucherType == targetVoucherType &&
                    !it.isDeleted &&
                    (!isPaymentOut || !it.note.trim().startsWith("[EXPENSE]", ignoreCase = true))
            }
            .distinctBy { it.id }
            .toList()
    }

    val partyLookup = remember(parties) {
        parties.associateBy { it.id }
    }
    val partyByNameLookup = remember(parties) {
        parties.associateBy { it.name.lowercase(Locale.getDefault()) }
    }

    fun resolveParty(v: VoucherEntity): PartyEntity? {
        return (if (v.partyId > 0L) partyLookup[v.partyId] else null)
            ?: partyByNameLookup[v.partyName.lowercase(Locale.getDefault())]
    }

    fun isUnusedReceipt(v: VoucherEntity): Boolean {
        return v.remainingBalance > 0.01 || v.status.equals("ADVANCE", ignoreCase = true)
    }

    fun extractDiscountAmount(note: String): Double {
        val marker = "Disc ₹"
        val idx = note.indexOf(marker)
        if (idx < 0) return 0.0
        val tail = note.substring(idx + marker.length)
        val numPart = tail.takeWhile { it.isDigit() || it == '.' }
        return numPart.toDoubleOrNull() ?: 0.0
    }

    fun extractPaymentModeLabel(note: String): String {
        val lower = note.lowercase(Locale.getDefault())
        return when {
            lower.contains("upi") || lower.contains("qr") || lower.contains("gpay") -> "UPI / QR"
            lower.contains("neft") || lower.contains("rtgs") || lower.contains("bank") -> "BANK"
            lower.contains("cheque") -> "CHEQUE"
            lower.contains("card") || lower.contains("pos") -> "CARD"
            else -> "CASH"
        }
    }

    // Apply period, group, party, search filters before status count tabs
    val baseFiltered = remember(allPayInVouchers, parties, selectedPeriodObj, selectedGroup, selectedPartyFilter, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        allPayInVouchers.filter { v ->
            if (!selectedPeriodObj.matchesVoucher(v)) return@filter false
            val p = resolveParty(v)
            val groupMatch = selectedGroup == "All Party Groups" ||
                (p?.partyGroup?.equals(selectedGroup, ignoreCase = true) == true)
            val partyMatch = selectedPartyFilter == "All Parties" ||
                v.partyName.equals(selectedPartyFilter, ignoreCase = true)
            val searchMatch = q.isEmpty() ||
                v.partyName.lowercase(Locale.getDefault()).contains(q) ||
                v.voucherNumber.lowercase(Locale.getDefault()).contains(q) ||
                (p?.phone?.lowercase(Locale.getDefault())?.contains(q) == true) ||
                (p?.partyGroup?.lowercase(Locale.getDefault())?.contains(q) == true) ||
                v.note.lowercase(Locale.getDefault()).contains(q)
            groupMatch && partyMatch && searchMatch
        }
    }

    val usedCount = remember(baseFiltered) { baseFiltered.count { !isUnusedReceipt(it) } }
    val unusedCount = remember(baseFiltered) { baseFiltered.count { isUnusedReceipt(it) } }

    val displayedReceipts = remember(baseFiltered, statusFilter) {
        when (statusFilter) {
            PaymentInStatusFilter.ALL -> baseFiltered
            PaymentInStatusFilter.USED -> baseFiltered.filter { !isUnusedReceipt(it) }
            PaymentInStatusFilter.UNUSED -> baseFiltered.filter { isUnusedReceipt(it) }
        }
    }

    val totalReceivedAll = remember(baseFiltered) { baseFiltered.sumOf { it.amount } }
    val totalDiscountAll = remember(baseFiltered) { baseFiltered.sumOf { extractDiscountAmount(it.note) } }
    val settledReceiptsCount = remember(baseFiltered) { baseFiltered.count { !isUnusedReceipt(it) } }
    val totalUnadjustedAdvance = remember(baseFiltered) {
        baseFiltered.sumOf { v ->
            when {
                v.remainingBalance > 0.01 -> v.remainingBalance
                v.status.equals("ADVANCE", ignoreCase = true) -> v.amount
                else -> 0.0
            }
        }
    }
    val filteredReceivedTotal = remember(displayedReceipts) { displayedReceipts.sumOf { it.amount } }

    val groupOptions = remember(availableGroups) {
        com.example.util.ItemDisplaySanitizer.normalizePartyGroupOptions(availableGroups)
    }
    val partyOptions = remember(parties, allPayInVouchers) {
        val names = (parties.map { it.name } + allPayInVouchers.map { it.partyName })
            .distinct()
            .sorted()
        listOf("All Parties") + names
    }

    val listState = rememberLazyListState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageSurface)
    ) {
        BuildXTopBar(
            title = if (isPaymentOut) "Payment-Out" else "Payment-In",
            subtitle = if (isPaymentOut) "All Supplier Payment Vouchers" else "All Party Payment Receipts",
            badgeText = if (isPaymentOut) "PAY-OUT" else "PAY-IN",
            onBack = onBack,
            backTestTag = if (isPaymentOut) "payment_out_list_back_btn" else "payment_in_list_back_btn",
            trailingContent = {
                Surface(
                    shape = CircleShape,
                    color = accentBg,
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f))
                ) {
                    Text(
                        text = "${baseFiltered.size} Total",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = accentDark,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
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
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
                    .mouseVerticalDragScroll(listState)
                    .lazyColumnScrollbar(listState)
                    .testTag(if (isPaymentOut) "payment_out_list_lazy" else "payment_in_list_lazy"),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. Top 4 Summary KPI Cards (2x2 on phone, 4-col on wide screens)
                item {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val isWide = maxWidth >= 560.dp
                        if (isWide) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PaymentKpiCard(
                                    title = if (isPaymentOut) "TOTAL PAID (OUTFLOW)" else "TOTAL RECEIVED (INFLOW)",
                                    value = formatInr(totalReceivedAll),
                                    subtitle = if (isPaymentOut) "${baseFiltered.size} Payment Vouchers" else "${baseFiltered.size} Payment Receipts",
                                    valueColor = accentColor,
                                    subtitleColor = accentColor,
                                    icon = Icons.Rounded.CheckCircleOutline,
                                    iconBg = accentBg,
                                    iconTint = accentColor,
                                    modifier = Modifier.weight(1f)
                                )
                                PaymentKpiCard(
                                    title = if (isPaymentOut) "DISCOUNT RECEIVED" else "DISCOUNT GIVEN",
                                    value = formatInr(totalDiscountAll),
                                    subtitle = "Cash/Settlement Discounts",
                                    valueColor = PiListBlue,
                                    subtitleColor = SlateMuted,
                                    icon = Icons.Rounded.Percent,
                                    iconBg = PiListBlueBg,
                                    iconTint = PiListBlue,
                                    modifier = Modifier.weight(1f)
                                )
                                PaymentKpiCard(
                                    title = if (isPaymentOut) "SETTLED BILLS" else "SETTLED INVOICES",
                                    value = if (isPaymentOut) "$settledReceiptsCount Vouchers" else "$settledReceiptsCount Receipts",
                                    subtitle = if (isPaymentOut) "Applied to Bills" else "Applied to Invoices",
                                    valueColor = MaterialTheme.colorScheme.onSurface,
                                    subtitleColor = SlateMuted,
                                    icon = Icons.Rounded.Description,
                                    iconBg = SurfaceContainer,
                                    iconTint = SlateMuted,
                                    modifier = Modifier.weight(1f)
                                )
                                PaymentKpiCard(
                                    title = "UNADJUSTED / ADVANCE",
                                    value = formatInr(totalUnadjustedAdvance),
                                    subtitle = "${formatInr(totalUnadjustedAdvance)} Advance Balance",
                                    valueColor = PiListAmber,
                                    subtitleColor = SlateMuted,
                                    icon = Icons.Rounded.Schedule,
                                    iconBg = PiListAmberBg,
                                    iconTint = PiListAmber,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PaymentKpiCard(
                                        title = if (isPaymentOut) "TOTAL PAID" else "TOTAL RECEIVED",
                                        value = formatInr(totalReceivedAll),
                                        subtitle = if (isPaymentOut) "${baseFiltered.size} Payment Vouchers" else "${baseFiltered.size} Payment Receipts",
                                        valueColor = accentColor,
                                        subtitleColor = accentColor,
                                        icon = Icons.Rounded.CheckCircleOutline,
                                        iconBg = accentBg,
                                        iconTint = accentColor,
                                        modifier = Modifier.weight(1f)
                                    )
                                    PaymentKpiCard(
                                        title = if (isPaymentOut) "DISCOUNT RECEIVED" else "DISCOUNT GIVEN",
                                        value = formatInr(totalDiscountAll),
                                        subtitle = "Settlement Discounts",
                                        valueColor = PiListBlue,
                                        subtitleColor = SlateMuted,
                                        icon = Icons.Rounded.Percent,
                                        iconBg = PiListBlueBg,
                                        iconTint = PiListBlue,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PaymentKpiCard(
                                        title = if (isPaymentOut) "SETTLED BILLS" else "SETTLED INVOICES",
                                        value = if (isPaymentOut) "$settledReceiptsCount Vouchers" else "$settledReceiptsCount Receipts",
                                        subtitle = if (isPaymentOut) "Applied to Bills" else "Applied to Invoices",
                                        valueColor = MaterialTheme.colorScheme.onSurface,
                                        subtitleColor = SlateMuted,
                                        icon = Icons.Rounded.Description,
                                        iconBg = SurfaceContainer,
                                        iconTint = SlateMuted,
                                        modifier = Modifier.weight(1f)
                                    )
                                    PaymentKpiCard(
                                        title = "UNADJUSTED / ADV.",
                                        value = formatInr(totalUnadjustedAdvance),
                                        subtitle = "Advance Balance",
                                        valueColor = PiListAmber,
                                        subtitleColor = SlateMuted,
                                        icon = Icons.Rounded.Schedule,
                                        iconBg = PiListAmberBg,
                                        iconTint = PiListAmber,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Filter Bar (Period, Date Range, Party Group, Party) + Search + Used/Unused Chips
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
                            // Horizontal filter pills matching "FILTER BY: This Month | Date Range | Party Groups | Parties"
                            val filterScroll = rememberScrollState()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .mouseHorizontalDragScroll(filterScroll)
                                    .horizontalScroll(filterScroll),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "FILTER BY:",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateMuted,
                                )
                                CompactFilterDropdown(
                                    label = selectedPeriodObj.label,
                                    options = periodOptions.map { it.label },
                                    onSelect = { chosenLabel ->
                                        periodOptions.firstOrNull { it.label == chosenLabel }?.let {
                                            selectedPeriodKind = it.kind
                                        }
                                    }
                                )
                                Surface(
                                    shape = RoundedCornerShape(7.dp),
                                    color = SurfaceContainerLow,
                                    border = BorderStroke(1.dp, SlateBorder)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CalendarMonth,
                                            contentDescription = null,
                                            tint = SlateMuted,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        val rangeText = if (selectedPeriodObj.startIso == null || selectedPeriodObj.endIso == null) {
                                            "All Dates"
                                        } else {
                                            "${selectedPeriodObj.startIso} – ${selectedPeriodObj.endIso}"
                                        }
                                        Text(
                                            text = rangeText,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                CompactFilterDropdown(
                                    label = selectedGroup,
                                    options = groupOptions,
                                    onSelect = { selectedGroup = it }
                                )
                                CompactFilterDropdown(
                                    label = selectedPartyFilter,
                                    options = partyOptions,
                                    onSelect = { selectedPartyFilter = it }
                                )
                            }

                            // Search Box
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
                                                text = if (isPaymentOut) {
                                                    "Search by supplier name, voucher no, phone..."
                                                } else {
                                                    "Search by party name, ref number, phone..."
                                                },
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
                                                .testTag(if (isPaymentOut) "payment_out_list_search" else "payment_in_list_search")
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

                            // Status Tabs: All (N) | Used (N) | Unused (N)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusSegmentChip(
                                    label = "All (${baseFiltered.size})",
                                    selected = statusFilter == PaymentInStatusFilter.ALL,
                                    selectedBg = PiListDarkChip,
                                    selectedText = Color.White,
                                    onClick = { statusFilter = PaymentInStatusFilter.ALL }
                                )
                                StatusSegmentChip(
                                    label = "Used ($usedCount)",
                                    selected = statusFilter == PaymentInStatusFilter.USED,
                                    selectedBg = PiListEmeraldBg,
                                    selectedText = PiListEmeraldDark,
                                    onClick = { statusFilter = PaymentInStatusFilter.USED }
                                )
                                StatusSegmentChip(
                                    label = "Unused ($unusedCount)",
                                    selected = statusFilter == PaymentInStatusFilter.UNUSED,
                                    selectedBg = PiListAmberBg,
                                    selectedText = PiListAmberDark,
                                    onClick = { statusFilter = PaymentInStatusFilter.UNUSED }
                                )
                            }
                        }
                    }
                }

                // 3. Payment-In Records List
                if (displayedReceipts.isEmpty()) {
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
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (isPaymentOut) "No payment-out vouchers found" else "No payment-in receipts found",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isPaymentOut) {
                                        "Clear filters or tap + Add Payment-Out below to record a supplier payment."
                                    } else {
                                        "Clear filters or tap + Add Payment-In below to record a customer receipt."
                                    },
                                    fontSize = 12.sp,
                                    color = SlateMuted
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = displayedReceipts,
                        key = { it.id },
                        contentType = { "payment_record_card" }
                    ) { receipt ->
                        val matchedParty = resolveParty(receipt)
                        val isUnused = isUnusedReceipt(receipt)
                        val modeLabel = extractPaymentModeLabel(receipt.note)
                        PaymentInRecordCard(
                            voucher = receipt,
                            party = matchedParty,
                            isUnused = isUnused,
                            paymentModeLabel = modeLabel,
                            isPaymentOut = isPaymentOut,
                            companyProfile = companyProfile,
                            primaryBank = primaryBank,
                            firmSettings = firmSettings,
                            onShowFeedback = onShowFeedback,
                            onEditClick = { onEditPaymentInClick(receipt, matchedParty) },
                            onViewPartyLedger = {
                                if (matchedParty != null) {
                                    onOpenPartyLedger(matchedParty.id)
                                } else {
                                    onShowFeedback("Party ledger not linked for ${receipt.partyName}")
                                }
                            },
                            onDeleteClick = { deleteCandidate = receipt }
                        )
                    }
                }

                // 4. Footer Summary
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isPaymentOut) {
                                "Showing ${displayedReceipts.size} of ${allPayInVouchers.size} payment-out records"
                            } else {
                                "Showing ${displayedReceipts.size} of ${allPayInVouchers.size} payment-in records"
                            },
                            fontSize = 12.sp,
                            color = SlateMuted
                        )
                        Text(
                            text = if (isPaymentOut) {
                                "Total Paid: ${formatInr(filteredReceivedTotal)}"
                            } else {
                                "Total Received: ${formatInr(filteredReceivedTotal)}"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }

        // Bottom Sticky Bar: Excel Export + Add Payment-In / Payment-Out
        Surface(
            color = Color.White,
            border = BorderStroke(0.5.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = {
                            val label = if (isPaymentOut) "Payment-Out" else "Payment-In"
                            val bytes = WindowsExcelExporter.buildVoucherRegisterXlsx(
                                registerTitle = "$label Register",
                                vouchers = displayedReceipts
                            )
                            val base = if (isPaymentOut) "BUILDxGST_Payment_Out" else "BUILDxGST_Payment_In"
                            WindowsExcelExporter.saveXlsxToDownloads(context, base, bytes)
                                .onSuccess { name ->
                                    onShowFeedback("Saved Excel ($name) • ${displayedReceipts.size} $label records")
                                    WindowsExcelExporter.shareXlsxFile(context, base, bytes)
                                }
                                .onFailure { err ->
                                    onShowFeedback("Excel export failed: ${err.message ?: "error"}")
                                }
                        },
                        shape = RoundedCornerShape(9.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .weight(0.85f)
                            .height(42.dp)
                            .testTag(if (isPaymentOut) "payment_out_excel_export_btn" else "payment_in_excel_export_btn")
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Excel Export",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Button(
                        onClick = onAddPaymentInClick,
                        shape = RoundedCornerShape(9.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1.35f)
                            .height(42.dp)
                            .testTag(if (isPaymentOut) "add_payment_out_cta_btn" else "add_payment_in_cta_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (isPaymentOut) "+ Add Payment-Out" else "+ Add Payment-In",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    val pendingDelete = deleteCandidate
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = {
                Text(
                    text = if (isPaymentOut) "Delete Payment Voucher?" else "Delete Payment Receipt?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    "Remove ${pendingDelete.voucherNumber} (${formatInr(pendingDelete.amount)}) for ${pendingDelete.partyName}? Party balance will be updated."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePaymentInClick(pendingDelete)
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
private fun PaymentKpiCard(
    title: String,
    value: String,
    subtitle: String,
    valueColor: Color,
    subtitleColor: Color,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        shape = shape,
        color = Color.White,
        border = BorderStroke(1.dp, SlateBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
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
                    color = SlateMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            Text(
                text = value,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = subtitleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactFilterDropdown(
    label: String,
    options: List<String>,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(7.dp),
            color = SurfaceContainerLow,
            border = BorderStroke(1.dp, SlateBorder)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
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
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option, fontSize = 12.sp) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun StatusSegmentChip(
    label: String,
    selected: Boolean,
    selectedBg: Color,
    selectedText: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(7.dp),
        color = if (selected) selectedBg else SurfaceContainerLow,
        border = BorderStroke(1.dp, if (selected) selectedBg else SlateBorder)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) selectedText else OnSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun PaymentInRecordCard(
    voucher: VoucherEntity,
    party: PartyEntity?,
    isUnused: Boolean,
    paymentModeLabel: String,
    isPaymentOut: Boolean = false,
    companyProfile: com.example.viewmodel.CompanyProfile? = null,
    primaryBank: com.example.data.BankAccountEntity? = null,
    firmSettings: com.example.data.FirmSettingsEntity? = null,
    onShowFeedback: (String) -> Unit = {},
    onEditClick: () -> Unit,
    onViewPartyLedger: () -> Unit,
    onDeleteClick: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val cardContext = androidx.compose.ui.platform.LocalContext.current
    val resolvedCompanyName = companyProfile?.name?.takeIf { it.isNotBlank() } ?: "BUILDxGST"
    val resolvedCompanyGstin = companyProfile?.gstin.orEmpty()
    val paymentPdfMeta = remember(companyProfile, party) {
        val addr = listOfNotNull(
            companyProfile?.fullAddress?.takeIf { it.isNotBlank() },
            companyProfile?.city?.takeIf { it.isNotBlank() },
            companyProfile?.pincode?.takeIf { it.isNotBlank() }
        ).joinToString(", ")
        com.example.util.InvoicePdfPrinter.InvoicePartyMeta(
            companyAddress = addr,
            companyPhone = companyProfile?.phone.orEmpty(),
            companyEmail = companyProfile?.email.orEmpty(),
            companyPan = companyProfile?.pan.orEmpty(),
            companyState = companyProfile?.state.orEmpty(),
            partyAddress = party?.billingAddress?.ifBlank { party.area }.orEmpty(),
            partyPhone = party?.phone.orEmpty(),
            partyState = party?.state.orEmpty(),
            logoUri = companyProfile?.logoUri.orEmpty(),
            signatureUri = companyProfile?.signatureUri.orEmpty()
        )
    }
    val shape = RoundedCornerShape(12.dp)
    val amountAccent = if (isPaymentOut) PiListCrimson else PiListEmerald

    Surface(
        onClick = onEditClick,
        shape = shape,
        color = Color.White,
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(if (isPaymentOut) "payment_out_card_${voucher.id}" else "payment_in_card_${voucher.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Row 1: Date + Ref No + Status Pill + Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = voucher.voucherNumber,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = PiListBlue
                    )
                    Text("•", fontSize = 12.sp, color = SlateMuted)
                    Text(
                        text = voucher.dateLabel,
                        fontSize = 12.sp,
                        color = OnSurfaceVariant
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isUnused) PiListAmberBg else PiListEmeraldBg,
                        border = BorderStroke(
                            1.dp,
                            if (isUnused) PiListAmber.copy(alpha = 0.3f) else PiListEmerald.copy(alpha = 0.25f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (isUnused) PiListAmber else PiListEmerald)
                            )
                            Text(
                                text = if (isUnused) "Unused" else "Used",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isUnused) PiListAmberDark else PiListEmeraldDark
                            )
                        }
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
                                    contentDescription = "Receipt Actions",
                                    tint = SlateMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(17.dp)) },
                                text = { Text("Record / Edit Payment") },
                                onClick = {
                                    menuExpanded = false
                                    onEditClick()
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(17.dp)) },
                                text = { Text("View Party Ledger") },
                                onClick = {
                                    menuExpanded = false
                                    onViewPartyLedger()
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(17.dp)) },
                                text = { Text(if (isPaymentOut) "Download Voucher PDF" else "Download Receipt PDF") },
                                onClick = {
                                    menuExpanded = false
                                    com.example.util.InvoicePdfPrinter.savePdfToDownloads(
                                        context = cardContext,
                                        companyName = resolvedCompanyName,
                                        companyGstin = resolvedCompanyGstin,
                                        docTitle = if (isPaymentOut) "PAYMENT VOUCHER" else "PAYMENT RECEIPT",
                                        voucher = voucher,
                                        lineItems = emptyList(),
                                        primaryBank = primaryBank,
                                        meta = paymentPdfMeta,
                                        printSettings = null,
                                        firmSettings = firmSettings
                                    ).onSuccess { path ->
                                        onShowFeedback("Saved PDF: $path")
                                    }.onFailure { err ->
                                        onShowFeedback("PDF download failed: ${err.message ?: "error"}")
                                    }
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(17.dp)) },
                                text = { Text(if (isPaymentOut) "Print Payment Voucher" else "Print Receipt") },
                                onClick = {
                                    menuExpanded = false
                                    com.example.util.InvoicePdfPrinter.printVoucher(
                                        context = cardContext,
                                        companyName = resolvedCompanyName,
                                        companyGstin = resolvedCompanyGstin,
                                        docTitle = if (isPaymentOut) "PAYMENT VOUCHER" else "PAYMENT RECEIPT",
                                        voucher = voucher,
                                        lineItems = emptyList(),
                                        primaryBank = primaryBank,
                                        meta = paymentPdfMeta,
                                        printSettings = null,
                                        firmSettings = firmSettings
                                    ).onFailure { err ->
                                        onShowFeedback("Print failed: ${err.message ?: "error"}")
                                    }
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(17.dp)) },
                                text = { Text(if (isPaymentOut) "Share Voucher PDF" else "Share Receipt PDF") },
                                onClick = {
                                    menuExpanded = false
                                    com.example.util.InvoicePdfPrinter.shareVoucherPdf(
                                        context = cardContext,
                                        companyName = resolvedCompanyName,
                                        companyGstin = resolvedCompanyGstin,
                                        docTitle = if (isPaymentOut) "PAYMENT VOUCHER" else "PAYMENT RECEIPT",
                                        voucher = voucher,
                                        lineItems = emptyList(),
                                        primaryBank = primaryBank,
                                        meta = paymentPdfMeta,
                                        printSettings = null,
                                        firmSettings = firmSettings
                                    ).onFailure { err ->
                                        onShowFeedback("Share failed: ${err.message ?: "error"}")
                                    }
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null, tint = PiListEmerald, modifier = Modifier.size(17.dp)) },
                                text = { Text("WhatsApp PDF") },
                                onClick = {
                                    menuExpanded = false
                                    val phone = party?.whatsappPhone?.takeIf { it.isNotBlank() } ?: party?.phone.orEmpty()
                                    com.example.util.InvoicePdfPrinter.shareVoucherOnWhatsApp(
                                        context = cardContext,
                                        companyName = resolvedCompanyName,
                                        companyGstin = resolvedCompanyGstin,
                                        docTitle = if (isPaymentOut) "PAYMENT VOUCHER" else "PAYMENT RECEIPT",
                                        voucher = voucher,
                                        lineItems = emptyList(),
                                        recipientPhone = phone,
                                        primaryBank = primaryBank,
                                        meta = paymentPdfMeta,
                                        printSettings = null,
                                        firmSettings = firmSettings
                                    ).onFailure { err ->
                                        onShowFeedback("WhatsApp share failed: ${err.message ?: "error"}")
                                    }
                                }
                            )
                            DropdownMenuItem(
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = Error, modifier = Modifier.size(17.dp)) },
                                text = { Text(if (isPaymentOut) "Delete Voucher" else "Delete Receipt", color = Error) },
                                onClick = {
                                    menuExpanded = false
                                    onDeleteClick()
                                }
                            )
                        }
                    }
                }
            }

            // Row 2: Party Name + Group Badge + Phone/Note
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = voucher.partyName,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    val groupTag = party?.partyGroup?.takeIf { it.isNotBlank() }
                    if (groupTag != null) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = PiListBlueBg.copy(alpha = 0.65f),
                            border = BorderStroke(0.8.dp, PiListBlue.copy(alpha = 0.2f))
                        ) {
                            Text(
                                text = groupTag.uppercase(Locale.getDefault()),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = PiListBlue,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                val phoneOrSub = party?.phone?.takeIf { it.isNotBlank() }
                    ?: voucher.note.takeIf { it.isNotBlank() }
                    ?: voucher.timeLabel
                Text(
                    text = phoneOrSub,
                    fontSize = 12.sp,
                    color = SlateMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider(color = SlateBorder.copy(alpha = 0.6f))

            // Row 3: Payment Type + Total Amount + Received
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(PiListBlue)
                    )
                    Text(
                        text = paymentModeLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Tot: ${formatInr(voucher.amount)}",
                        fontSize = 12.sp,
                        color = OnSurfaceVariant
                    )
                    Text(
                        text = if (isPaymentOut) "Paid: ${formatInr(voucher.amount)}" else "Rec: ${formatInr(voucher.amount)}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = amountAccent
                    )
                }
            }

            // Row 4: Direct PDF / Print / Share / Delete + WhatsApp PDF action strip (matching All Sale Invoices)
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = SurfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val docTitleLabel = if (isPaymentOut) "PAYMENT VOUCHER" else "PAYMENT RECEIPT"
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = "Download PDF",
                            tint = PiListBlue,
                            modifier = Modifier
                                .size(17.dp)
                                .clickable {
                                    com.example.util.InvoicePdfPrinter.savePdfToDownloads(
                                        context = cardContext,
                                        companyName = resolvedCompanyName,
                                        companyGstin = resolvedCompanyGstin,
                                        docTitle = docTitleLabel,
                                        voucher = voucher,
                                        lineItems = emptyList(),
                                        primaryBank = primaryBank,
                                        meta = paymentPdfMeta,
                                        printSettings = null,
                                        firmSettings = firmSettings
                                    ).onSuccess { path ->
                                        onShowFeedback("Downloaded PDF: $path")
                                    }.onFailure { err ->
                                        onShowFeedback("PDF download failed: ${err.message ?: "error"}")
                                    }
                                }
                                .testTag(if (isPaymentOut) "payment_out_pdf_${voucher.id}" else "payment_in_pdf_${voucher.id}")
                        )
                        Icon(
                            imageVector = Icons.Rounded.Print,
                            contentDescription = "Print",
                            tint = SlateMuted,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable {
                                    com.example.util.InvoicePdfPrinter.printVoucher(
                                        context = cardContext,
                                        companyName = resolvedCompanyName,
                                        companyGstin = resolvedCompanyGstin,
                                        docTitle = docTitleLabel,
                                        voucher = voucher,
                                        lineItems = emptyList(),
                                        primaryBank = primaryBank,
                                        meta = paymentPdfMeta,
                                        printSettings = null,
                                        firmSettings = firmSettings
                                    ).onFailure { err ->
                                        onShowFeedback("Print failed: ${err.message ?: "error"}")
                                    }
                                }
                                .testTag(if (isPaymentOut) "payment_out_print_${voucher.id}" else "payment_in_print_${voucher.id}")
                        )
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share PDF",
                            tint = SlateMuted,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable {
                                    com.example.util.InvoicePdfPrinter.shareVoucherPdf(
                                        context = cardContext,
                                        companyName = resolvedCompanyName,
                                        companyGstin = resolvedCompanyGstin,
                                        docTitle = docTitleLabel,
                                        voucher = voucher,
                                        lineItems = emptyList(),
                                        primaryBank = primaryBank,
                                        meta = paymentPdfMeta,
                                        printSettings = null,
                                        firmSettings = firmSettings
                                    ).onFailure { err ->
                                        onShowFeedback("Share failed: ${err.message ?: "error"}")
                                    }
                                }
                                .testTag(if (isPaymentOut) "payment_out_share_${voucher.id}" else "payment_in_share_${voucher.id}")
                        )
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete",
                            tint = Error,
                            modifier = Modifier
                                .size(17.dp)
                                .clickable(onClick = onDeleteClick)
                                .testTag(if (isPaymentOut) "payment_out_delete_${voucher.id}" else "payment_in_delete_${voucher.id}")
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = PiListEmerald,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                val phone = party?.whatsappPhone?.takeIf { it.isNotBlank() } ?: party?.phone.orEmpty()
                                com.example.util.InvoicePdfPrinter.shareVoucherOnWhatsApp(
                                    context = cardContext,
                                    companyName = resolvedCompanyName,
                                    companyGstin = resolvedCompanyGstin,
                                    docTitle = docTitleLabel,
                                    voucher = voucher,
                                    lineItems = emptyList(),
                                    recipientPhone = phone,
                                    primaryBank = primaryBank,
                                    meta = paymentPdfMeta,
                                    printSettings = null,
                                    firmSettings = firmSettings
                                ).onFailure { err ->
                                    onShowFeedback("WhatsApp share failed: ${err.message ?: "error"}")
                                }
                            }
                            .testTag(if (isPaymentOut) "payment_out_whatsapp_${voucher.id}" else "payment_in_whatsapp_${voucher.id}")
                    ) {
                        Text(
                            text = "WhatsApp PDF",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}
