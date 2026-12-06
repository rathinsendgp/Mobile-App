package com.example.ui.screens.reports

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.InterFontFamily
import com.example.util.ItemDisplaySanitizer

internal val ITEM_STOCK_PERIOD_PRESETS: List<String>
    get() = listOf(
        "This Month",
        "Today",
        "Last Month",
        "This Quarter",
        currentFyLabel(),
        "All Time",
        "Custom Range"
    )

internal enum class ItemStockKpiTone {
    SLATE,
    AMBER,
    EMERALD,
    ROSE,
    SKY,
    INDIGO
}

@Immutable
internal data class ItemStockKpiTile(
    val label: String,
    val value: String,
    val tone: ItemStockKpiTone = ItemStockKpiTone.SLATE,
    val sublabel: String? = null
)

internal const val ALL_PRODUCTS_LABEL: String = "All Products"

internal fun buildReportProductOptions(
    stockItems: List<com.example.data.StockItemEntity>,
    itemCategories: Map<Long, String> = emptyMap()
): List<ReportPickerOption> {
    val seen = LinkedHashMap<String, ReportPickerOption>()
    stockItems
        .asSequence()
        .filter { !it.isDeleted && it.name.isNotBlank() }
        .sortedBy { it.name.lowercase(java.util.Locale.ROOT) }
        .forEach { item ->
            val cleanName = item.name.trim()
            val cleanCat = item.category.trim().takeIf { it.isNotBlank() }
                ?: itemCategories[item.id]?.trim()?.takeIf { it.isNotBlank() }
                ?: "General"
            seen.putIfAbsent(
                cleanName.lowercase(java.util.Locale.ROOT),
                ReportPickerOption(name = cleanName, badge = cleanCat)
            )
        }
    return seen.values.toList()
}

@Immutable
internal data class ItemStockFilterSection(
    val key: String,
    val label: String,
    val options: List<String>,
    val selected: String,
    val defaultValue: String = options.firstOrNull().orEmpty(),
    val horizontalScroll: Boolean = false,
    val useDropdown: Boolean = false
)

@Immutable
internal data class ItemStockFilterResult(
    val searchQuery: String,
    val periodPreset: String,
    val customStartIso: String,
    val customEndIso: String,
    val category: String,
    val extras: Map<String, String>,
    val selectedProduct: String = ALL_PRODUCTS_LABEL
)

internal fun normalizeItemStockPreset(preset: String): String = when {
    preset.equals("This FY", ignoreCase = true) ||
        preset.equals("Full Financial Year", ignoreCase = true) ||
        preset.equals("Full Year", ignoreCase = true) -> currentFyLabel()
    preset.equals("All Dates", ignoreCase = true) ||
        preset.equals("All Time", ignoreCase = true) ||
        preset.equals("All", ignoreCase = true) -> "All Time"
    preset.equals("Custom", ignoreCase = true) -> "Custom Range"
    else -> preset
}

internal fun formatItemStockHeaderPeriodPill(
    preset: String,
    customStartIso: String = "",
    customEndIso: String = ""
): String {
    val norm = normalizeItemStockPreset(preset)
    return if (norm == "Custom Range") {
        formatIsoCompactRange(customStartIso, customEndIso)
    } else {
        norm
    }
}

internal fun formatItemStockPeriodBarText(
    preset: String,
    customStartIso: String = "",
    customEndIso: String = ""
): String {
    val norm = normalizeItemStockPreset(preset)
    val sub = ReportFilterState(
        periodPreset = norm,
        customStartIso = customStartIso,
        customEndIso = customEndIso
    ).dateRangeSubtitle(isAsOfDate = false)
    return "$norm • $sub"
}

internal fun matchesItemStockDate(
    dateLabel: String,
    preset: String,
    customStartIso: String = "",
    customEndIso: String = ""
): Boolean = matchesPeriod(
    dateLabel = dateLabel,
    preset = normalizeItemStockPreset(preset),
    customStartIso = customStartIso,
    customEndIso = customEndIso
)

/**
 * Exact Sales-Report-style header for all 10 Item & Stock Report screens:
 * - Row 1: rounded square Back button + bold Title + muted "Company • Active FY"
 * - Row 2 (TxSurfaceSoft): left "Period: ..." pill + right 4 compact 38.dp icon-only buttons (PDF, Excel, Share, Print)
 */
@Composable
internal fun ItemStockReportHeader(
    title: String,
    companyName: String,
    periodLabel: String,
    onBack: () -> Unit,
    onExportPdf: () -> Unit,
    onExportExcel: () -> Unit,
    onShare: () -> Unit,
    onPrint: () -> Unit,
    fyLabel: String = currentFyLabel()
) {
    Surface(
        color = TxCard.copy(alpha = 0.96f),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = TxSurfaceSoft,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onBack)
                            .testTag("item_stock_report_back_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to Reports",
                                tint = TxInkSub,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = title,
                            fontFamily = InterFontFamily,
                            fontSize = 18.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${companyName.ifBlank { "My Business" }} • $fyLabel",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Normal,
                            color = TxMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TxSurfaceSoft)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = TxCard,
                    border = BorderStroke(1.dp, TxBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Period:",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TxMuted
                        )
                        Text(
                            text = periodLabel,
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TxInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = TxRoseBg,
                        border = BorderStroke(1.dp, TxRoseBorder),
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onExportPdf)
                            .testTag("item_stock_export_pdf")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = "Export PDF",
                                tint = TxRoseDark,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = TxEmeraldBg,
                        border = BorderStroke(1.dp, TxEmeraldBorder),
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onExportExcel)
                            .testTag("item_stock_export_excel")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.TableView,
                                contentDescription = "Export Excel",
                                tint = TxEmeraldDark,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = TxEmeraldBg,
                        border = BorderStroke(1.dp, TxEmeraldBorder),
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onShare)
                            .testTag("item_stock_share_report")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share Report",
                                tint = TxEmeraldDark,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = TxCard,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onPrint)
                            .testTag("item_stock_print_report")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Print,
                                contentDescription = "Print Report",
                                tint = TxInkSub,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = TxBorder, thickness = 1.dp)
        }
    }
}

/**
 * Exact Sales-Report-style single Date + Filters bar.
 */
@Composable
internal fun ItemStockFilterBar(
    periodText: String,
    activeFilterCount: Int,
    onOpenFilters: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onOpenFilters)
                .testTag("item_stock_date_range_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = TxSky,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = periodText,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = TxInkSub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (activeFilterCount > 0) TxSkyBg else TxCard,
            border = BorderStroke(1.dp, if (activeFilterCount > 0) TxSkyBorderStrong else TxBorder),
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onOpenFilters)
                .testTag("item_stock_filters_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Open Filters",
                    tint = if (activeFilterCount > 0) TxSkyDark else TxInkSub,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Filters",
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (activeFilterCount > 0) TxSkyDark else TxInkSub
                )
                if (activeFilterCount > 0) {
                    Surface(
                        shape = CircleShape,
                        color = TxSky,
                        modifier = Modifier.size(18.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = activeFilterCount.toString(),
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Exact Sales-Report-style Grand Total Summary card:
 * Title on left, soft-blue count badge on right, and 4 compact color-tinted KPI tiles in ONE single row.
 */
@Composable
internal fun ItemStockSummaryCard(
    title: String,
    badgeText: String,
    tiles: List<ItemStockKpiTile>,
    badgeBg: Color = TxSkyBg,
    badgeTextColor: Color = TxSkyDark
) {
    ReportSummarySectionCard(
        title = title,
        trailingBadge = badgeText,
        trailingBadgeBg = badgeBg,
        trailingBadgeText = badgeTextColor
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            tiles.forEach { tile ->
                val (bg, border, labelColor, valueColor) = when (tile.tone) {
                    ItemStockKpiTone.SLATE -> QuadColor(TxSurfaceSoft, TxBorder, TxMuted, TxInk)
                    ItemStockKpiTone.AMBER -> QuadColor(TxAmberBg, TxAmberBorder, TxAmberDark, TxAmberDark)
                    ItemStockKpiTone.EMERALD -> QuadColor(TxEmeraldBg, TxEmeraldBorder, TxEmeraldDark, TxEmeraldDark)
                    ItemStockKpiTone.ROSE -> QuadColor(TxRoseBg, TxRoseBorder, TxRoseDark, TxRoseDark)
                    ItemStockKpiTone.SKY -> QuadColor(TxSkyBg, TxSkyBorder, TxSkyDark, TxSkyDark)
                    ItemStockKpiTone.INDIGO -> QuadColor(TxIndigoBg, TxIndigoBorder, TxIndigoDark, TxIndigoDark)
                }
                ReportKpiCell(
                    label = tile.label,
                    value = tile.value,
                    modifier = Modifier.weight(1f),
                    sublabel = tile.sublabel,
                    bgColor = bg,
                    borderColor = border,
                    labelColor = labelColor,
                    valueColor = valueColor,
                    sublabelColor = labelColor
                )
            }
        }
    }
}

private data class QuadColor(
    val bg: Color,
    val border: Color,
    val label: Color,
    val value: Color
)

/**
 * Exact Sales-Report-style Filter ModalBottomSheet for all 10 Item & Stock Reports:
 * - Search bar
 * - PERIOD PRESET + Custom Date Range Picker (FROM DATE & TO DATE)
 * - ITEM CATEGORY (All Categories + real categories)
 * - Report-specific extra filter sections (Stock Status, Party, Expiry Window, Sort, etc.)
 * - Reset All + Apply Filters buttons
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ItemStockFilterBottomSheet(
    reportTitle: String,
    subtitle: String = "Refine date range, categories, and item scope",
    showSearch: Boolean = true,
    searchPlaceholder: String = "Search product name, SKU, HSN, or category...",
    initialSearch: String = "",
    initialPeriodPreset: String = "This Month",
    defaultPeriodPreset: String = "This Month",
    initialCustomStartIso: String = "",
    initialCustomEndIso: String = "",
    showCategoryFilter: Boolean = true,
    availableCategories: List<String> = listOf(ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL),
    initialCategory: String = ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL,
    availableProducts: List<ReportPickerOption> = emptyList(),
    initialSelectedProduct: String = ALL_PRODUCTS_LABEL,
    separateProductSelection: Boolean = false,
    extraSections: List<ItemStockFilterSection> = emptyList(),
    onDismiss: () -> Unit,
    onApply: (ItemStockFilterResult) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val matchedInitialProduct = remember(initialSearch, initialSelectedProduct, availableProducts, separateProductSelection) {
        when {
            !initialSelectedProduct.equals(ALL_PRODUCTS_LABEL, ignoreCase = true) &&
                !initialSelectedProduct.equals("All Items", ignoreCase = true) &&
                initialSelectedProduct.isNotBlank() -> initialSelectedProduct
            !separateProductSelection && initialSearch.isNotBlank() -> {
                availableProducts.firstOrNull {
                    it.name.equals(initialSearch.trim(), ignoreCase = true)
                }?.name ?: ALL_PRODUCTS_LABEL
            }
            else -> ALL_PRODUCTS_LABEL
        }
    }
    var draftSelectedProduct by remember(matchedInitialProduct) { mutableStateOf(matchedInitialProduct) }
    var draftSearch by remember(initialSearch, matchedInitialProduct, separateProductSelection) {
        mutableStateOf(
            if (!separateProductSelection && !matchedInitialProduct.equals(ALL_PRODUCTS_LABEL, ignoreCase = true)) {
                ""
            } else {
                initialSearch
            }
        )
    }
    var draftPeriod by remember(initialPeriodPreset) { mutableStateOf(normalizeItemStockPreset(initialPeriodPreset)) }
    var draftStartIso by remember(initialCustomStartIso) { mutableStateOf(initialCustomStartIso) }
    var draftEndIso by remember(initialCustomEndIso) { mutableStateOf(initialCustomEndIso) }
    var draftCategory by remember(initialCategory) { mutableStateOf(initialCategory) }
    var draftExtras by remember(extraSections) {
        mutableStateOf(extraSections.associate { it.key to it.selected })
    }

    val normalizedCategories = remember(availableCategories) {
        ItemDisplaySanitizer.normalizeItemCategoryOptions(availableCategories)
    }
    val productOptionsForCategory = remember(availableProducts, draftCategory) {
        if (ItemDisplaySanitizer.isAllItemCategories(draftCategory)) {
            availableProducts
        } else {
            availableProducts.filter { it.badge.equals(draftCategory, ignoreCase = true) }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = TxCard,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Filter $reportTitle",
                        fontFamily = InterFontFamily,
                        fontSize = 16.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxInk
                    )
                    Text(
                        text = subtitle,
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = TxMuted
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = TxSurfaceMuted,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close filters",
                            tint = TxInkSub,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Item Category Dropdown — directly above Search & Select Product
            if (showCategoryFilter) {
                ReportFilterDropdownField(
                    label = "ITEM CATEGORY",
                    options = normalizedCategories,
                    selectedOption = draftCategory,
                    defaultOption = ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL,
                    onSelect = { cat ->
                        val shouldResetProduct = !draftSelectedProduct.equals(ALL_PRODUCTS_LABEL, ignoreCase = true) &&
                            !ItemDisplaySanitizer.isAllItemCategories(cat) &&
                            availableProducts.firstOrNull {
                                it.name.equals(draftSelectedProduct, ignoreCase = true)
                            }?.badge?.equals(cat, ignoreCase = true) != true
                        draftCategory = cat
                        if (shouldResetProduct) {
                            draftSelectedProduct = ALL_PRODUCTS_LABEL
                        }
                    },
                    testTagPrefix = "item_stock_filter_category",
                    countUnit = "categories"
                )
            }

            // Search & Select Product (vertical top-to-bottom list attached to search bar)
            if (showSearch) {
                ReportSearchableEntityPicker(
                    label = "SEARCH & SELECT PRODUCT",
                    placeholder = searchPlaceholder,
                    allOptionLabel = ALL_PRODUCTS_LABEL,
                    options = productOptionsForCategory,
                    selectedOption = draftSelectedProduct,
                    searchQuery = draftSearch,
                    onSearchQueryChange = { draftSearch = it },
                    onSelectOption = { draftSelectedProduct = it },
                    testTagPrefix = "item_stock_filter_product",
                    showBadge = ItemDisplaySanitizer.isAllItemCategories(draftCategory),
                    emptyUnit = "products"
                )
            }

            // Period Preset + Custom Date Range
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ItemStockFilterLabel("PERIOD PRESET")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    ITEM_STOCK_PERIOD_PRESETS.forEach { preset ->
                        ItemStockFilterChip(
                            label = preset,
                            selected = draftPeriod == preset,
                            onClick = {
                                draftPeriod = preset
                                if (preset == "Custom Range") {
                                    if (draftStartIso.isBlank()) draftStartIso = defaultCustomStartIso()
                                    if (draftEndIso.isBlank()) draftEndIso = defaultCustomEndIso()
                                }
                            }
                        )
                    }
                }
                CustomDateRangePickerRow(
                    startIso = draftStartIso.ifBlank { defaultCustomStartIso() },
                    endIso = draftEndIso.ifBlank { defaultCustomEndIso() },
                    isActive = draftPeriod == "Custom Range",
                    isAsOfDate = false,
                    onDatesSelected = { start, end ->
                        draftPeriod = "Custom Range"
                        draftStartIso = start
                        draftEndIso = end
                    }
                )
            }

            // Extra report-specific sections
            extraSections.forEach { section ->
                if (section.options.isNotEmpty()) {
                    val currentVal = draftExtras[section.key] ?: section.selected
                    if (section.useDropdown) {
                        ReportFilterDropdownField(
                            label = section.label,
                            options = section.options,
                            selectedOption = currentVal,
                            defaultOption = section.defaultValue,
                            onSelect = { opt ->
                                draftExtras = draftExtras + (section.key to opt)
                            },
                            testTagPrefix = "item_stock_filter_${section.key}",
                            countUnit = "options"
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ItemStockFilterLabel(section.label)
                            if (section.horizontalScroll) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    section.options.forEach { opt ->
                                        ItemStockFilterChip(
                                            label = opt,
                                            selected = currentVal.equals(opt, ignoreCase = true),
                                            onClick = {
                                                draftExtras = draftExtras + (section.key to opt)
                                            }
                                        )
                                    }
                                }
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    section.options.forEach { opt ->
                                        ItemStockFilterChip(
                                            label = opt,
                                            selected = currentVal.equals(opt, ignoreCase = true),
                                            onClick = {
                                                draftExtras = draftExtras + (section.key to opt)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val resetPeriod = normalizeItemStockPreset(defaultPeriodPreset)
                        val resetExtras = extraSections.associate { it.key to it.defaultValue }
                        draftSelectedProduct = ALL_PRODUCTS_LABEL
                        draftSearch = ""
                        draftPeriod = resetPeriod
                        draftStartIso = ""
                        draftEndIso = ""
                        draftCategory = ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL
                        draftExtras = resetExtras
                        onApply(
                            ItemStockFilterResult(
                                searchQuery = "",
                                periodPreset = resetPeriod,
                                customStartIso = "",
                                customEndIso = "",
                                category = ItemDisplaySanitizer.ALL_ITEM_CATEGORIES_LABEL,
                                extras = resetExtras,
                                selectedProduct = ALL_PRODUCTS_LABEL
                            )
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, TxBorderStrong),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("item_stock_filter_reset_button")
                ) {
                    Text(
                        text = "Reset All",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TxInkSub
                    )
                }

                Button(
                    onClick = {
                        val hasPickedProduct = !draftSelectedProduct.equals(ALL_PRODUCTS_LABEL, ignoreCase = true) &&
                            draftSelectedProduct.isNotBlank()
                        val resolvedSearch = when {
                            separateProductSelection -> if (hasPickedProduct) "" else draftSearch.trim()
                            hasPickedProduct -> draftSelectedProduct
                            else -> draftSearch.trim()
                        }
                        onApply(
                            ItemStockFilterResult(
                                searchQuery = resolvedSearch,
                                periodPreset = draftPeriod,
                                customStartIso = if (draftPeriod == "Custom Range") {
                                    draftStartIso.ifBlank { defaultCustomStartIso() }
                                } else {
                                    ""
                                },
                                customEndIso = if (draftPeriod == "Custom Range") {
                                    draftEndIso.ifBlank { defaultCustomEndIso() }
                                } else {
                                    ""
                                },
                                category = draftCategory,
                                extras = draftExtras,
                                selectedProduct = if (hasPickedProduct) draftSelectedProduct else ALL_PRODUCTS_LABEL
                            )
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TxSky),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(44.dp)
                        .testTag("item_stock_filter_apply_button")
                ) {
                    Text(
                        text = "Apply Filters",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun ItemStockFilterLabel(text: String) {
    Text(
        text = text,
        fontFamily = InterFontFamily,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = TxMuted
    )
}

@Composable
private fun ItemStockFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) TxSkySoft else TxSurfaceSoft,
        border = BorderStroke(1.dp, if (selected) TxSky else TxBorder),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) TxSkyDark else TxInkSub,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
        )
    }
}
