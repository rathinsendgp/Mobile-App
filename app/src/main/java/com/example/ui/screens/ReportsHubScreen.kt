package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Warehouse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PartyType
import com.example.data.VoucherType
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.InterFontFamily
import com.example.util.SpreadsheetImportHelper
import com.example.util.WindowsExcelExporter
import com.example.viewmodel.BuildXUiState
import com.example.viewmodel.formatInr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val RepSurface = Color(0xFFF8FAFC)
private val RepSurfaceLowest = Color(0xFFFFFFFF)
private val RepSurfaceLow = Color(0xFFF8FAFC)
private val RepSurfaceContainer = Color(0xFFF1F5F9)
private val RepSurfaceHigh = Color(0xFFEFF6FF)
private val RepSurfaceHighest = Color(0xFFDBEAFE)
private val RepPrimary = Color(0xFF1E40AF)
private val RepPrimaryFixed = Color(0xFFDBEAFE)
private val RepOnPrimaryFixedVariant = Color(0xFF1E40AF)
private val RepSecondary = Color(0xFF2563EB)
private val RepSecondaryFixed = Color(0xFFDBEAFE)
private val RepSecondaryFixedDim = Color(0xFFBFDBFE)
private val RepOnSecondaryFixedVariant = Color(0xFF1E40AF)
private val RepTertiary = Color(0xFF047857)
private val RepTertiaryFixed = Color(0xFFECFDF5)
private val RepOnTertiaryFixed = Color(0xFF047857)
private val RepErrorContainer = Color(0xFFFFF1F2)
private val RepOnErrorContainer = Color(0xFFBE123C)
private val RepOnSurface = Color(0xFF0F172A)
private val RepOnSurfaceVariant = Color(0xFF475569)
private val RepOutlineVariant = Color(0xFFE2E8F0)

private data class ReportEntrySpec(
    val id: String,
    val name: String,
    val groupId: String,
    val badgeText: String? = null,
    val badgeBg: Color = RepSurfaceHighest,
    val badgeTextColor: Color = RepOnSurface,
    val isActiveStyle: Boolean = false,
    val isBoldTitle: Boolean = false,
    val highlightDownload: Boolean = false,
    val description: String? = null,
    val showLiveDot: Boolean = false
)

private data class ReportGroupSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val iconBg: Color,
    val iconTint: Color,
    val countBadge: String,
    val countBadgeBg: Color,
    val countBadgeText: Color,
    val defaultExpanded: Boolean = false,
    val items: List<ReportEntrySpec>
)

private data class GeneratedReportPreview(
    val title: String,
    val subtitle: String,
    val kpiPairs: List<Pair<String, String>>,
    val headers: List<String>,
    val rows: List<List<String>>
)

private val ReportGroupsCatalog: List<ReportGroupSpec> = listOf(
    ReportGroupSpec(
        id = "transaction",
        title = "Transaction Report",
        subtitle = "Sales, registers & ledger balances",
        icon = Icons.Rounded.ReceiptLong,
        iconBg = RepSecondaryFixed,
        iconTint = RepSecondary,
        countBadge = "9 Reports",
        countBadgeBg = RepSecondaryFixed,
        countBadgeText = RepOnSecondaryFixedVariant,
        defaultExpanded = true,
        items = listOf(
            ReportEntrySpec(id = "sales_report", name = "Sales Report", groupId = "transaction"),
            ReportEntrySpec(id = "purchase_report", name = "Purchase", groupId = "transaction"),
            ReportEntrySpec(id = "day_book", name = "Day book", groupId = "transaction"),
            ReportEntrySpec(id = "profit_and_loss", name = "Profit And Loss", groupId = "transaction"),
            ReportEntrySpec(id = "bill_wise_profit", name = "Bill Wise Profit", groupId = "transaction"),
            ReportEntrySpec(id = "cash_flow", name = "Cash Flow Report", groupId = "transaction"),
            ReportEntrySpec(id = "trial_balance", name = "Trial Balance Report", groupId = "transaction"),
            ReportEntrySpec(id = "balance_sheet", name = "Balance Sheet", groupId = "transaction"),
            ReportEntrySpec(id = "audit_trail", name = "Audit Trail Register", groupId = "transaction")
        )
    ),
    ReportGroupSpec(
        id = "party",
        title = "Party Report",
        subtitle = "Customer & vendor statements",
        icon = Icons.Rounded.Group,
        iconBg = RepTertiaryFixed,
        iconTint = RepTertiary,
        countBadge = "5 Reports",
        countBadgeBg = RepSurfaceContainer,
        countBadgeText = RepOnSurfaceVariant,
        defaultExpanded = true,
        items = listOf(
            ReportEntrySpec(id = "party_statement", name = "Party Statement", groupId = "party"),
            ReportEntrySpec(id = "party_wise_pnl", name = "Party wise Profit & Loss", groupId = "party"),
            ReportEntrySpec(id = "party_report_by_item", name = "Party Report By Item", groupId = "party"),
            ReportEntrySpec(id = "sale_purchase_by_party", name = "Sale Purchase By Party", groupId = "party"),
            ReportEntrySpec(id = "sale_purchase_by_group", name = "Sale Purchase By Party Group", groupId = "party")
        )
    ),
    ReportGroupSpec(
        id = "gst",
        title = "GST Reports",
        subtitle = "Government filings & tax returns",
        icon = Icons.Rounded.AccountBalance,
        iconBg = RepPrimaryFixed,
        iconTint = RepPrimary,
        countBadge = "9 Reports",
        countBadgeBg = RepSurfaceContainer,
        countBadgeText = RepOnSurfaceVariant,
        defaultExpanded = true,
        items = listOf(
            ReportEntrySpec(
                id = "gstr_1",
                name = "GSTR 1",
                groupId = "gst",
                badgeText = "Outward",
                isBoldTitle = true,
                highlightDownload = true
            ),
            ReportEntrySpec(
                id = "gstr_2b",
                name = "GSTR 2 / 2B",
                groupId = "gst",
                badgeText = "ITC",
                isBoldTitle = true
            ),
            ReportEntrySpec(
                id = "gstr_3b",
                name = "GSTR 3B",
                groupId = "gst",
                badgeText = "Summary",
                isBoldTitle = true
            ),
            ReportEntrySpec(id = "gstr_9", name = "GSTR 9 (Annual Return)", groupId = "gst"),
            ReportEntrySpec(id = "sale_by_hsn", name = "Sale Summary By HSN", groupId = "gst"),
            ReportEntrySpec(id = "sac_report", name = "SAC Report", groupId = "gst"),
            ReportEntrySpec(id = "gst_reconciliation", name = "GST Reconciliation", groupId = "gst"),
            ReportEntrySpec(id = "gst_rate_report", name = "GST Rate Report", groupId = "gst"),
            ReportEntrySpec(id = "gst_exceptions", name = "GST Exceptions / Audit", groupId = "gst")
        )
    ),
    ReportGroupSpec(
        id = "stock",
        title = "Item / Stock Report",
        subtitle = "Inventory valuation & low stock",
        icon = Icons.Rounded.Inventory2,
        iconBg = RepSurfaceHighest,
        iconTint = RepSecondary,
        countBadge = "10 Reports",
        countBadgeBg = RepSurfaceContainer,
        countBadgeText = RepOnSurfaceVariant,
        defaultExpanded = false,
        items = listOf(
            ReportEntrySpec(id = "stock_summary", name = "Stock Summary", groupId = "stock"),
            ReportEntrySpec(id = "item_report_by_party", name = "Item Report By Party", groupId = "stock"),
            ReportEntrySpec(id = "item_wise_pnl", name = "Item Wise Profit And Loss", groupId = "stock"),
            ReportEntrySpec(id = "item_cat_pnl", name = "Item Category Wise Profit And Loss", groupId = "stock"),
            ReportEntrySpec(
                id = "low_stock_summary",
                name = "Low Stock Summary",
                groupId = "stock",
                badgeText = "Alerts",
                badgeBg = RepErrorContainer,
                badgeTextColor = RepOnErrorContainer
            ),
            ReportEntrySpec(id = "stock_detail", name = "Stock Detail", groupId = "stock"),
            ReportEntrySpec(id = "sale_purchase_by_cat", name = "Sale / Purchase Report By Item Category", groupId = "stock"),
            ReportEntrySpec(id = "stock_summary_by_cat", name = "Stock Summary Report By Item Category", groupId = "stock"),
            ReportEntrySpec(id = "item_wise_discount", name = "Item Wise Discount", groupId = "stock"),
            ReportEntrySpec(id = "expiry_management", name = "Expiry Management", groupId = "stock")
        )
    ),
    ReportGroupSpec(
        id = "bank",
        title = "Bank Statement",
        subtitle = "Reconciliations & passbook sync",
        icon = Icons.Rounded.AccountBalanceWallet,
        iconBg = RepSecondaryFixedDim,
        iconTint = RepPrimary,
        countBadge = "1 Report",
        countBadgeBg = RepSurfaceContainer,
        countBadgeText = RepOnSurfaceVariant,
        defaultExpanded = true,
        items = listOf(
            ReportEntrySpec(
                id = "bank_statement",
                name = "Bank Statement",
                groupId = "bank",
                badgeText = "Active",
                badgeBg = RepTertiaryFixed,
                badgeTextColor = RepOnTertiaryFixed,
                isBoldTitle = true,
                highlightDownload = true,
                showLiveDot = false,
                description = "Bank reconciliations, passbook feed, and payment settlements."
            )
        )
    ),
    ReportGroupSpec(
        id = "godown",
        title = "Godown Report",
        subtitle = "Warehouse stock, transfers, audit & valuation",
        icon = Icons.Rounded.Warehouse,
        iconBg = RepSecondaryFixedDim,
        iconTint = RepPrimary,
        countBadge = "5 Reports",
        countBadgeBg = RepSurfaceContainer,
        countBadgeText = RepOnSurfaceVariant,
        defaultExpanded = false,
        items = listOf(
            ReportEntrySpec(id = "godown_stock_summary", name = "Godown-wise Stock Summary", groupId = "godown"),
            ReportEntrySpec(id = "godown_stock_details", name = "Godown-wise Stock Details", groupId = "godown"),
            ReportEntrySpec(id = "godown_transfer_register", name = "Stock Transfer Register", groupId = "godown"),
            ReportEntrySpec(id = "godown_sales_report", name = "Godown-wise Sales Report", groupId = "godown"),
            ReportEntrySpec(id = "godown_purchase_report", name = "Godown-wise Purchase Report", groupId = "godown")
        )
    )
)

private val DedicatedTransactionReportIds = setOf(
    "sales_report",
    "purchase_report",
    "day_book",
    "profit_and_loss",
    "bill_wise_profit",
    "cash_flow",
    "trial_balance",
    "balance_sheet",
    "party_statement",
    "party_wise_pnl",
    "party_report_by_item",
    "sale_purchase_by_party",
    "sale_purchase_by_group",
    "gstr_1",
    "gstr_2b",
    "gstr_3b",
    "gstr_9",
    "sale_by_hsn",
    "sac_report",
    "gst_reconciliation",
    "gst_rate_report",
    "gst_exceptions",
    "stock_summary",
    "item_report_by_party",
    "item_wise_pnl",
    "item_cat_pnl",
    "low_stock_summary",
    "stock_detail",
    "sale_purchase_by_cat",
    "stock_summary_by_cat",
    "item_wise_discount",
    "expiry_management",
    "bank_statement"
)

@Composable
fun ReportsHubScreen(
    uiState: BuildXUiState,
    activeTransactionReportId: String = "sales_report",
    onBack: () -> Unit,
    onOpenTransactionReport: (String) -> Unit,
    onOpenGodownReport: (String) -> Unit = {},
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val bottomNavInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    var searchQuery by remember { mutableStateOf("") }
    var expandedGroupId by remember {
        mutableStateOf<String?>(ReportGroupsCatalog.firstOrNull()?.id)
    }

    var activePreviewReport by remember { mutableStateOf<ReportEntrySpec?>(null) }
    var pendingExportReport by remember { mutableStateOf<ReportEntrySpec?>(null) }

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val report = pendingExportReport
        pendingExportReport = null
        if (uri == null || report == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val generated = buildLiveReportPreview(report, uiState)
                    val csv = buildCsvFromPreview(generated)
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csv.toByteArray(Charsets.UTF_8))
                    } ?: error("Cannot write destination file")
                }
            }
            result.onSuccess {
                onShowFeedback("${report.name} exported as CSV")
            }.onFailure { err ->
                onShowFeedback("Export failed: ${err.message ?: "Unknown error"}")
            }
        }
    }

    fun triggerReportExport(entry: ReportEntrySpec) {
        pendingExportReport = entry
        val cleanName = entry.name
            .replace(Regex("[^A-Za-z0-9]+"), "_")
            .trim('_')
        csvExportLauncher.launch("BuildX_${cleanName}_${com.example.ui.screens.reports.currentFyFileSlug()}.csv")
    }

    val normalizedQuery = searchQuery.trim().lowercase(Locale.getDefault())
    val visibleCatalog = remember(uiState.godownManagementEnabled) {
        if (uiState.godownManagementEnabled) ReportGroupsCatalog
        else ReportGroupsCatalog.filter { it.id != "godown" }
    }
    val filteredGroups = remember(normalizedQuery, visibleCatalog) {
        if (normalizedQuery.isEmpty()) {
            visibleCatalog
        } else {
            visibleCatalog.mapNotNull { group ->
                val matchingItems = group.items.filter { item ->
                    item.name.lowercase(Locale.getDefault()).contains(normalizedQuery) ||
                        (item.badgeText?.lowercase(Locale.getDefault())?.contains(normalizedQuery) == true) ||
                        (item.description?.lowercase(Locale.getDefault())?.contains(normalizedQuery) == true) ||
                        group.title.lowercase(Locale.getDefault()).contains(normalizedQuery)
                }
                if (matchingItems.isNotEmpty()) {
                    group.copy(items = matchingItems)
                } else {
                    null
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RepSurface)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Sticky Header
            Surface(
                color = RepSurface.copy(alpha = 0.96f),
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.Transparent,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onBack)
                            .testTag("reports_hub_back_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Go back",
                                tint = RepOnSurface,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Reports",
                            fontFamily = InterFontFamily,
                            fontSize = 18.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = RepOnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = uiState.activeCompany.name.uppercase(Locale.getDefault()),
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = RepOnSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Main Content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp)
                        .mouseVerticalDragScroll(listState)
                        .lazyColumnScrollbar(listState),
                    contentPadding = PaddingValues(
                        start = 14.dp,
                        end = 14.dp,
                        top = 10.dp,
                        bottom = 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Search Input Bar
                    item(key = "reports_search_bar") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = RepSurfaceLowest,
                            shadowElevation = 1.dp,
                            border = BorderStroke(1.dp, RepOutlineVariant.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = RepOnSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "Search reports, registers, or statements...",
                                            fontFamily = InterFontFamily,
                                            fontSize = 14.sp,
                                            lineHeight = 18.sp,
                                            color = RepOnSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        singleLine = true,
                                        textStyle = TextStyle(
                                            fontFamily = InterFontFamily,
                                            fontSize = 14.sp,
                                            lineHeight = 18.sp,
                                            color = RepOnSurface
                                        ),
                                        cursorBrush = SolidColor(RepSecondary),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("reports_search_input")
                                    )
                                }
                                if (searchQuery.isNotEmpty()) {
                                    Surface(
                                        shape = CircleShape,
                                        color = RepSurfaceContainer,
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .clickable { searchQuery = "" }
                                            .testTag("reports_clear_search_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Clear search",
                                                tint = RepOnSurfaceVariant,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (filteredGroups.isEmpty()) {
                        // Empty State for Live Search
                        item(key = "no_results_state") {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = RepSurfaceLowest,
                                border = BorderStroke(1.dp, RepOutlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = RepSurfaceHigh,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.SearchOff,
                                                contentDescription = null,
                                                tint = RepOnSurfaceVariant,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "No matching reports found",
                                        fontFamily = InterFontFamily,
                                        fontSize = 14.sp,
                                        lineHeight = 18.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = RepOnSurface
                                    )
                                    Text(
                                        text = "Check your spelling or browse report groups above.",
                                        fontFamily = InterFontFamily,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        color = RepOnSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.widthIn(max = 260.dp)
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = RepSecondary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { searchQuery = "" }
                                            .testTag("reports_reset_search_button")
                                    ) {
                                        Text(
                                            text = "Reset Search",
                                            fontFamily = InterFontFamily,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        items(filteredGroups, key = { it.id }) { group ->
                            val isExpanded = if (normalizedQuery.isNotEmpty()) {
                                true
                            } else {
                                expandedGroupId == group.id
                            }
                            ReportAccordionGroupCard(
                                group = group,
                                expanded = isExpanded,
                                activeTransactionReportId = activeTransactionReportId,
                                onToggle = {
                                    expandedGroupId = if (expandedGroupId == group.id) null else group.id
                                },
                                onSelectReport = { entry ->
                                    if (entry.groupId == "godown") {
                                        onOpenGodownReport(entry.id)
                                    } else if (entry.id in DedicatedTransactionReportIds) {
                                        onOpenTransactionReport(entry.id)
                                    } else {
                                        activePreviewReport = entry
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Live Report Preview Modal for all 33 reports (Profit & Loss opens dedicated screen)
    activePreviewReport?.let { entry ->
        val preview = remember(entry, uiState) {
            buildLiveReportPreview(entry, uiState)
        }
        AlertDialog(
            onDismissRequest = { activePreviewReport = null },
            containerColor = RepSurfaceLowest,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = preview.title,
                        fontFamily = InterFontFamily,
                        fontSize = 16.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = RepOnSurface
                    )
                    Text(
                        text = preview.subtitle,
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = RepOnSurfaceVariant
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Summary KPI strip
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = RepSurfaceLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            preview.kpiPairs.forEach { (k, v) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = k,
                                        fontFamily = InterFontFamily,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        color = RepOnSurfaceVariant
                                    )
                                    Text(
                                        text = v,
                                        fontFamily = InterFontFamily,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = RepOnSurface
                                    )
                                }
                            }
                        }
                    }

                    // Preview Table Rows (up to 6 live rows)
                    if (preview.rows.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = RepSurfaceLowest,
                            border = BorderStroke(1.dp, RepOutlineVariant.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = preview.headers.firstOrNull().orEmpty(),
                                        fontFamily = InterFontFamily,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = RepSecondary
                                    )
                                    Text(
                                        text = preview.headers.lastOrNull().orEmpty(),
                                        fontFamily = InterFontFamily,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = RepSecondary
                                    )
                                }
                                HorizontalDivider(color = RepOutlineVariant.copy(alpha = 0.35f))
                                preview.rows.take(6).forEachIndexed { idx, row ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 5.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = row.firstOrNull().orEmpty(),
                                                fontFamily = InterFontFamily,
                                                fontSize = 12.sp,
                                                lineHeight = 16.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = RepOnSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (row.size > 2) {
                                                Text(
                                                    text = row[1],
                                                    fontFamily = InterFontFamily,
                                                    fontSize = 10.sp,
                                                    lineHeight = 14.sp,
                                                    color = RepOnSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = row.lastOrNull().orEmpty(),
                                            fontFamily = InterFontFamily,
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = RepOnSurface
                                        )
                                    }
                                    if (idx < preview.rows.take(6).lastIndex) {
                                        HorizontalDivider(color = RepOutlineVariant.copy(alpha = 0.2f))
                                    }
                                }
                                if (preview.rows.size > 6) {
                                    Text(
                                        text = "+ ${preview.rows.size - 6} more record(s) included in CSV export",
                                        fontFamily = InterFontFamily,
                                        fontSize = 10.sp,
                                        color = RepOnSurfaceVariant,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { activePreviewReport = null }) {
                        Text("Close", fontFamily = InterFontFamily, color = RepOnSurfaceVariant)
                    }
                    TextButton(
                        onClick = {
                            WindowsExcelExporter.printReport(
                                context = context,
                                title = preview.title,
                                subtitle = "${uiState.activeCompany.name} • ${preview.subtitle}",
                                headers = preview.headers,
                                rows = preview.rows,
                                footerNote = "BUILDxGST Report • ${uiState.activeCompany.name}"
                            ).onSuccess {
                                onShowFeedback("Opened A4 PDF / Print for ${preview.title}")
                            }.onFailure { err ->
                                onShowFeedback("Print failed: ${err.message ?: "Unavailable"}")
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Print,
                            contentDescription = null,
                            tint = RepPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("PDF / Print", fontFamily = InterFontFamily, color = RepPrimary)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleanName = entry.name.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_')
                        val bytes = WindowsExcelExporter.buildXlsxBytes(
                            sheetTitle = preview.title,
                            headers = preview.headers,
                            rows = preview.rows
                        )
                        val baseName = "BUILDxGST_${cleanName}_${com.example.ui.screens.reports.currentFyFileSlug()}"
                        activePreviewReport = null
                        WindowsExcelExporter.saveXlsxToDownloads(context, baseName, bytes)
                            .onSuccess { saved ->
                                onShowFeedback("Saved Excel ($saved) to Downloads")
                                WindowsExcelExporter.shareXlsxFile(context, baseName, bytes)
                            }
                            .onFailure {
                                triggerReportExport(entry)
                            }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RepSecondary),
                    modifier = Modifier.testTag("report_preview_export_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Export Excel", fontFamily = InterFontFamily, fontSize = 12.sp)
                }
            }
        )
    }
}

@Composable
private fun ReportAccordionGroupCard(
    group: ReportGroupSpec,
    expanded: Boolean,
    activeTransactionReportId: String,
    onToggle: () -> Unit,
    onSelectReport: (ReportEntrySpec) -> Unit
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "report_group_chevron"
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = RepSurfaceLowest,
        shadowElevation = 1.dp,
        border = BorderStroke(1.dp, RepOutlineVariant.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Accordion Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 14.dp, vertical = 13.dp)
                    .testTag("report_group_${group.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = group.iconBg,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = group.icon,
                                contentDescription = null,
                                tint = group.iconTint,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = group.title,
                            fontFamily = InterFontFamily,
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = RepOnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = group.subtitle,
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = RepOnSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = group.countBadgeBg
                    ) {
                        Text(
                            text = group.countBadge,
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = group.countBadgeText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp)
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Collapse" else "Expand",
                        tint = RepOnSurfaceVariant,
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            // Accordion Content
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(200)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(150))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    group.items.forEach { rawEntry ->
                        val isSelectedTx = (group.id == "transaction" || group.id == "party" || group.id == "gst") && rawEntry.id == activeTransactionReportId
                        val entry = if (isSelectedTx) {
                            rawEntry.copy(
                                badgeText = "Active",
                                badgeBg = RepPrimaryFixed,
                                badgeTextColor = RepOnPrimaryFixedVariant,
                                isActiveStyle = true,
                                isBoldTitle = true,
                                highlightDownload = true
                            )
                        } else {
                            rawEntry
                        }
                        ReportEntryRow(
                            entry = entry,
                            onClick = { onSelectReport(entry) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportEntryRow(
    entry: ReportEntrySpec,
    onClick: () -> Unit
) {
    val bgColor = if (entry.isActiveStyle) RepSurfaceHigh.copy(alpha = 0.65f) else RepSurfaceLow

    Surface(
        shape = RoundedCornerShape(11.dp),
        color = bgColor,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .clickable(onClick = onClick)
            .testTag("report_item_${entry.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (entry.isActiveStyle) {
                        Surface(
                            shape = CircleShape,
                            color = RepSecondary,
                            modifier = Modifier.size(22.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    } else if (entry.showLiveDot) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(RepSecondary)
                        )
                    }

                    Text(
                        text = entry.name,
                        fontFamily = InterFontFamily,
                        fontSize = if (entry.isActiveStyle || entry.showLiveDot) 12.5.sp else 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = if (entry.isBoldTitle) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (entry.isActiveStyle) RepPrimary else RepOnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    if (entry.badgeText != null) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = entry.badgeBg
                        ) {
                            Text(
                                text = entry.badgeText,
                                fontFamily = InterFontFamily,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                fontWeight = if (entry.isActiveStyle || entry.badgeBg != RepSurfaceHighest) {
                                    FontWeight.SemiBold
                                } else {
                                    FontWeight.Normal
                                },
                                color = entry.badgeTextColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = RepOnSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }

            if (entry.description != null) {
                Text(
                    text = entry.description,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = RepOnSurfaceVariant,
                    modifier = Modifier.padding(start = 15.dp)
                )
            }
        }
    }
}

private fun buildLiveReportPreview(
    entry: ReportEntrySpec,
    uiState: BuildXUiState
): GeneratedReportPreview {
    val activeFy = com.example.ui.screens.reports.resolveActiveFyLabel(uiState.activeFirmSettings)
    if (entry.id == "audit_trail") {
        val allVouchers = uiState.vouchers.sortedByDescending { it.createdAt }
        val activeCount = allVouchers.count { com.example.ui.screens.reports.isValidReportVoucher(it) }
        val cancelledOrVoid = allVouchers.count {
            val st = it.status.trim().uppercase(Locale.US)
            st == "CANCELLED" || st == "VOID" || it.isDeleted
        }
        val syncedCount = allVouchers.count { it.syncStatus.equals("SYNCED", ignoreCase = true) }
        val auditRows = allVouchers.map { v ->
            val docNo = (v.officialDocNo?.takeIf { it.isNotBlank() } ?: v.voucherNumber).ifBlank { "VCH-${v.id}" }
            val stateTag = when {
                v.isDeleted -> "DELETED"
                else -> v.status.ifBlank { "POSTED" }.uppercase(Locale.US)
            }
            listOf(
                "$docNo • ${v.voucherType}",
                "${v.dateLabel.ifBlank { v.isoDate }} • $stateTag • ${v.syncStatus}",
                "${v.partyName} (${formatInr(v.amount)})"
            )
        }
        return GeneratedReportPreview(
            title = "Audit Trail Register",
            subtitle = "${uiState.activeCompany.name} • $activeFy • Rule 11(g) Activity Log",
            kpiPairs = listOf(
                "Total Entries Logged" to "${allVouchers.size}",
                "Active Posted Vouchers" to "$activeCount",
                "Cancelled / Deleted" to "$cancelledOrVoid",
                "Host Synced" to "$syncedCount"
            ),
            headers = listOf("Voucher & Type", "Date, Status & Sync", "Party & Amount"),
            rows = auditRows
        )
    }

    val validVouchers = uiState.vouchers.filter { com.example.ui.screens.reports.isValidReportVoucher(it) }
    val activeParties = uiState.parties.filter { !it.isDeleted }
    val activeItems = uiState.stockItems.filter { !it.isDeleted && it.isActive && !it.isService }
    val sales = validVouchers.filter { it.voucherType == VoucherType.SALE }
    val purchases = validVouchers.filter { it.voucherType == VoucherType.PURCHASE }
    val payIns = validVouchers.filter { it.voucherType == VoucherType.PAY_IN }
    val payOuts = validVouchers.filter { it.voucherType == VoucherType.PAY_OUT }
    val totalSales = sales.sumOf { it.amount }
    val totalPurchases = purchases.sumOf { it.amount }
    val totalStockVal = activeItems.sumOf {
        val unitCost = if (it.purchasePrice > 0.0) it.purchasePrice else it.salePrice
        it.stockQuantity.coerceAtLeast(0.0) * unitCost
    }

    return when (entry.groupId) {
        "transaction" -> when (entry.id) {
            "purchase_report" -> GeneratedReportPreview(
                title = entry.name,
                subtitle = "${uiState.activeCompany.name} • $activeFy",
                kpiPairs = listOf(
                    "Purchase Bills" to "${purchases.size}",
                    "Total Purchase Value" to formatInr(totalPurchases),
                    "Input GST Estimate" to formatInr(purchases.sumOf {
                        val stored = it.cgst + it.sgst + it.igst + it.cessAmount
                        if (stored > 0.0) stored else if (it.gstPercent > 0) it.amount * it.gstPercent / (100.0 + it.gstPercent) else 0.0
                    })
                ),
                headers = listOf("Supplier & Bill", "Date", "Amount"),
                rows = purchases.map { listOf(it.partyName, "${it.voucherNumber} • ${it.dateLabel}", formatInr(it.amount)) }
            )
            "cash_flow" -> GeneratedReportPreview(
                title = entry.name,
                subtitle = "${uiState.activeCompany.name} • Inflow vs Outflow",
                kpiPairs = listOf(
                    "Cash Inflow (Pay-In)" to formatInr(payIns.sumOf { it.amount }),
                    "Cash Outflow (Pay-Out)" to formatInr(payOuts.sumOf { it.amount }),
                    "Net Cash Movement" to formatInr(payIns.sumOf { it.amount } - payOuts.sumOf { it.amount })
                ),
                headers = listOf("Counterparty", "Type & Date", "Amount"),
                rows = (payIns + payOuts).map {
                    listOf(it.partyName, "${it.voucherType} • ${it.dateLabel}", formatInr(it.amount))
                }
            )
            "balance_sheet", "trial_balance" -> GeneratedReportPreview(
                title = entry.name,
                subtitle = "${uiState.activeCompany.name} • Statutory Statement",
                kpiPairs = listOf(
                    "Closing Stock Asset" to formatInr(totalStockVal),
                    "Sundry Debtors (Receivable)" to formatInr(uiState.totalReceivable),
                    "Sundry Creditors (Payable)" to formatInr(uiState.totalPayable)
                ),
                headers = listOf("Ledger Head", "Classification", "Balance"),
                rows = listOf(
                    listOf("Inventory / Stock-in-Hand", "Current Asset", formatInr(totalStockVal)),
                    listOf("Sundry Debtors", "${uiState.receivablePartiesCount} Parties", formatInr(uiState.totalReceivable)),
                    listOf("Sundry Creditors", "${uiState.payablePartiesCount} Suppliers", formatInr(uiState.totalPayable)),
                    listOf("Gross Sales Revenue", "${sales.size} Invoices", formatInr(totalSales)),
                    listOf("Total Purchases", "${purchases.size} Bills", formatInr(totalPurchases))
                )
            )
            else -> GeneratedReportPreview(
                title = entry.name,
                subtitle = "${uiState.activeCompany.name} • ${validVouchers.size} Vouchers",
                kpiPairs = listOf(
                    "Gross Sales" to formatInr(totalSales),
                    "Gross Purchases" to formatInr(totalPurchases),
                    "Net Margin Est." to formatInr(totalSales - totalPurchases)
                ),
                headers = listOf("Party & Voucher", "Date & Status", "Amount"),
                rows = (if (entry.id == "sales_report" || entry.id == "bill_wise_profit") sales else validVouchers).map {
                    listOf(it.partyName, "${it.voucherNumber} • ${it.dateLabel}", formatInr(it.amount))
                }
            )
        }

        "party" -> GeneratedReportPreview(
            title = entry.name,
            subtitle = "${uiState.activeCompany.name} • ${activeParties.size} Registered Parties",
            kpiPairs = listOf(
                "Total Receivable" to formatInr(uiState.totalReceivable),
                "Total Payable" to formatInr(uiState.totalPayable),
                "Settled Accounts" to "${uiState.settledPartiesCount}"
            ),
            headers = listOf("Party Name", "Group & Type", "Balance"),
            rows = activeParties.map { p ->
                val suffix = when (p.type) {
                    PartyType.RECEIVABLE -> " Dr"
                    PartyType.PAYABLE -> " Cr"
                    else -> ""
                }
                listOf(p.name, "${p.partyGroup} • ${p.area}", "${formatInr(p.balance)}$suffix")
            }
        )

        "gst" -> {
            val outwardTax = sales.sumOf {
                val stored = it.cgst + it.sgst + it.igst + it.cessAmount
                if (stored > 0.0) stored else if (it.gstPercent > 0) it.amount * it.gstPercent / (100.0 + it.gstPercent) else 0.0
            }
            val inputItc = purchases.sumOf {
                val stored = it.cgst + it.sgst + it.igst + it.cessAmount
                if (stored > 0.0) stored else if (it.gstPercent > 0) it.amount * it.gstPercent / (100.0 + it.gstPercent) else 0.0
            }
            val hsnRows = activeItems
                .groupBy { it.hsnCode.ifBlank { "UNMAPPED" } }
                .map { (hsn, list) ->
                    val valSum = list.sumOf { it.stockQuantity.coerceAtLeast(0.0) * it.salePrice }
                    val rate = list.firstOrNull()?.gstRate ?: 0
                    listOf("HSN $hsn", "${list.size} item(s) • $rate% GST", formatInr(valSum))
                }
            GeneratedReportPreview(
                title = entry.name,
                subtitle = "GSTIN: ${uiState.activeCompany.gstin.ifBlank { "UNREGISTERED" }} • ${uiState.activeCompany.state}",
                kpiPairs = listOf(
                    "Outward Tax (GSTR-1)" to formatInr(outwardTax),
                    "Eligible ITC (GSTR-2B)" to formatInr(inputItc),
                    "Net GST Liability" to formatInr((outwardTax - inputItc).coerceAtLeast(0.0))
                ),
                headers = listOf(if (entry.id == "sale_by_hsn") "HSN Code" else "Invoice / Tax Head", "GST Rate", "Taxable / Value"),
                rows = if (entry.id == "sale_by_hsn" || entry.id == "gst_rate_report") {
                    hsnRows
                } else {
                    sales.map { v ->
                        val stored = v.cgst + v.sgst + v.igst + v.cessAmount
                        val tax = if (stored > 0.0) stored else if (v.gstPercent > 0) v.amount * v.gstPercent / (100.0 + v.gstPercent) else 0.0
                        listOf(v.partyName, "${v.voucherNumber} • GST ${v.gstPercent}%", formatInr(tax))
                    }
                }
            )
        }

        "stock" -> {
            val lowStock = uiState.stockItems.filter { item ->
                val alert = uiState.itemLowStockAlerts[item.id] ?: 10
                item.quantity <= alert
            }
            val displayItems = if (entry.id == "low_stock_summary") lowStock else uiState.stockItems
            GeneratedReportPreview(
                title = entry.name,
                subtitle = "${uiState.activeCompany.name} • ${uiState.stockItems.size} Master SKUs",
                kpiPairs = listOf(
                    "Total Stock Valuation" to formatInr(totalStockVal),
                    "Low Stock Alerts" to "${lowStock.size} Item(s)",
                    "Total Units in Stock" to "${uiState.stockItems.sumOf { it.quantity.coerceAtLeast(0) }}"
                ),
                headers = listOf("Item Name", "Category & HSN", "Stock / Value"),
                rows = displayItems.map { item ->
                    val cat = uiState.itemCategories[item.id]
                        ?: SpreadsheetImportHelper.inferBrandFromName(item.name)
                    val disc = uiState.itemDiscounts[item.id] ?: 0.0
                    val valueCol = if (entry.id == "item_wise_discount") {
                        "${disc.toInt()}% Off"
                    } else {
                        "${item.quantity} ${item.unit} • ${formatInr(item.quantity.coerceAtLeast(0) * item.salePrice, includeDecimals = false)}"
                    }
                    listOf(item.name, "$cat • HSN ${item.hsnCode}", valueCol)
                }
            )
        }

        else -> {
            val banks = uiState.activeCompany.bankAccounts
            val bankTx = (payIns + payOuts).ifEmpty { uiState.vouchers }
            GeneratedReportPreview(
                title = entry.name,
                subtitle = "${uiState.activeCompany.name} • ${banks.size} Linked Bank Account(s)",
                kpiPairs = listOf(
                    "Primary Bank" to (banks.firstOrNull()?.bankName?.ifBlank { "State Bank of India" } ?: "Not Linked"),
                    "Account No." to (banks.firstOrNull()?.accountNumber ?: "—"),
                    "Settled Receipts" to formatInr(payIns.sumOf { it.amount })
                ),
                headers = listOf("Counterparty", "Voucher & Mode", "Amount"),
                rows = bankTx.map { v ->
                    listOf(v.partyName, "${v.voucherType} • ${v.dateLabel}", formatInr(v.amount))
                }
            )
        }
    }
}

private fun buildCsvFromPreview(preview: GeneratedReportPreview): String {
    val sb = StringBuilder()
    sb.appendLine(preview.title)
    sb.appendLine(preview.subtitle)
    sb.appendLine()
    preview.kpiPairs.forEach { (k, v) ->
        sb.appendLine("${escapeCsv(k)},${escapeCsv(v)}")
    }
    sb.appendLine()
    sb.appendLine(preview.headers.joinToString(",") { escapeCsv(it) })
    preview.rows.forEach { row ->
        sb.appendLine(row.joinToString(",") { escapeCsv(it) })
    }
    return sb.toString()
}

private fun escapeCsv(value: String): String {
    val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n')
    val escaped = value.replace("\"", "\"\"")
    return if (needsQuotes) "\"$escaped\"" else escaped
}
