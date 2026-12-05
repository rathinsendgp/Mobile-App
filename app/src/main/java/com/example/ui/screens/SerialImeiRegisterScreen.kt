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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.BuildXSearchBar
import com.example.ui.components.BuildXTopBar
import com.example.ui.components.BuildXTopBarPill
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.AmberBadgeBg
import com.example.ui.theme.AmberBorder
import com.example.ui.theme.AmberIcon
import com.example.ui.theme.AmberSoftBg
import com.example.ui.theme.AmberText
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.BlueSoftBorder
import com.example.ui.theme.CardStroke
import com.example.ui.theme.OnSurface
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.Primary
import com.example.ui.theme.ReceivableBadgeBg
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableDot
import com.example.ui.theme.ReceivableSubText
import com.example.ui.theme.ReceivableText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateBg
import com.example.ui.theme.SlateLight
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface
import com.example.ui.theme.SurfaceContainer
import com.example.viewmodel.SerialImeiRecord
import java.util.Locale

@Composable
fun SerialImeiRegisterScreen(
    companyName: String,
    serialRecords: List<SerialImeiRecord>,
    onBack: () -> Unit,
    onAddToSaleBill: () -> Unit,
    onAddSerialRecord: (
        itemName: String,
        serialNumber: String,
        identifierType: String,
        variantSku: String,
        status: String,
        rackOrLocation: String,
        purchaseBill: String,
        warrantyExpiry: String
    ) -> Unit,
    onUpdateSerialStatus: ((Long, String) -> Unit)? = null,
    onDeleteSerialRecord: ((Long) -> Unit)? = null,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var searchQuery by remember { mutableStateOf("") }
    var selectedStatus by remember { mutableStateOf("All") }
    var selectedProduct by remember { mutableStateOf("All Products") }
    var statusMenuExpanded by remember { mutableStateOf(false) }
    var productMenuExpanded by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var inspectRecord by remember { mutableStateOf<SerialImeiRecord?>(null) }

    val totalCount = serialRecords.size
    val inStockCount = remember(serialRecords) {
        serialRecords.count { isInStockStatus(it.status) }
    }
    val soldOutCount = remember(serialRecords) {
        serialRecords.count { isSoldOutStatus(it.status) }
    }
    val warrantyCount = remember(serialRecords) {
        serialRecords.count { it.hasActiveWarranty }
    }

    val productOptions = remember(serialRecords) {
        listOf("All Products") + serialRecords.map { it.itemName }.distinct().sorted()
    }

    val filteredRecords = remember(serialRecords, searchQuery, selectedStatus, selectedProduct) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        serialRecords.filter { rec ->
            val statusMatch = when (selectedStatus) {
                "IN STOCK" -> isInStockStatus(rec.status)
                "SOLD OUT" -> isSoldOutStatus(rec.status)
                "RMA CLAIMED" -> isRmaStatus(rec.status)
                "WARRANTY" -> rec.hasActiveWarranty
                else -> true
            }
            if (!statusMatch) return@filter false

            val productMatch = selectedProduct == "All Products" || rec.itemName == selectedProduct
            if (!productMatch) return@filter false

            if (q.isEmpty()) return@filter true
            rec.serialNumber.lowercase(Locale.getDefault()).contains(q) ||
                rec.itemName.lowercase(Locale.getDefault()).contains(q) ||
                rec.variantSku.lowercase(Locale.getDefault()).contains(q) ||
                rec.purchaseBill.lowercase(Locale.getDefault()).contains(q) ||
                rec.saleInvoice.lowercase(Locale.getDefault()).contains(q) ||
                rec.partyOrLocation.lowercase(Locale.getDefault()).contains(q)
        }
    }

    fun exportExcelCsv() {
        val csv = buildString {
            appendLine("$companyName — Serial / IMEI Register")
            appendLine("Type,Serial/IMEI,Product,SKU,Status,Location,Inward,Outward,Warranty")
            filteredRecords.forEach { rec ->
                appendLine(
                    "${rec.identifierType},${rec.serialNumber},\"${rec.itemName}\",${rec.variantSku},${rec.status},${rec.partyOrLocation},${rec.purchaseBill},${rec.saleInvoice},${rec.warrantyExpiry}"
                )
            }
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Serial & IMEI Register — $companyName")
            putExtra(Intent.EXTRA_TEXT, csv)
        }
        val launched = runCatching {
            context.startActivity(Intent.createChooser(intent, "Export Serial / IMEI Register"))
        }.isSuccess
        if (!launched) {
            onShowFeedback("Excel export prepared (${filteredRecords.size} units)")
        }
    }

    val listState = rememberLazyListState()
    val bottomNavInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Surface)
    ) {
        // Unified Clean Light Accounting Top Bar matching code_a1a81fba.html
        BuildXTopBar(
            title = "Serial / IMEI Register",
            companyName = companyName,
            fiscalYear = "FY 2026-27",
            onBack = onBack,
            backTestTag = "serial_register_back_button",
            trailingContent = {
                BuildXTopBarPill(
                    text = "Add Serial / IMEI",
                    icon = Icons.Rounded.Add,
                    filled = true,
                    onClick = { showAddDialog = true },
                    testTag = "serial_register_add_button"
                )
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
                start = 14.dp,
                end = 14.dp,
                top = 12.dp,
                bottom = 24.dp
            ),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            // 2x2 Summary KPI Grid with colored bottom accent strip
            item(key = "serial_kpi_grid") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SerialKpiCard(
                            title = "TOTAL REGISTERED",
                            count = totalCount,
                            caption = "Total tracked items",
                            icon = Icons.Rounded.Inventory2,
                            titleColor = SlateLight,
                            countColor = OnSurface,
                            unitColor = SlateLight,
                            iconBg = SurfaceContainer,
                            iconTint = SlateMuted,
                            accentBarColor = Color(0xFFCBD5E1),
                            isSelected = selectedStatus == "All",
                            onClick = { selectedStatus = "All" },
                            testTag = "serial_kpi_total",
                            modifier = Modifier.weight(1f)
                        )
                        SerialKpiCard(
                            title = "IN STOCK",
                            count = inStockCount,
                            caption = "Ready for sale",
                            icon = Icons.Rounded.CheckCircleOutline,
                            titleColor = ReceivableText,
                            countColor = ReceivableSubText,
                            unitColor = ReceivableText,
                            iconBg = ReceivableBg,
                            iconTint = ReceivableSubText,
                            accentBarColor = ReceivableDot,
                            isSelected = selectedStatus == "IN STOCK",
                            onClick = { selectedStatus = "IN STOCK" },
                            testTag = "serial_kpi_instock",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SerialKpiCard(
                            title = "SOLD OUT",
                            count = soldOutCount,
                            caption = "Billed to customers",
                            icon = Icons.Rounded.LocalOffer,
                            titleColor = Primary,
                            countColor = Primary,
                            unitColor = SlateLight,
                            iconBg = BlueSoftBg,
                            iconTint = Secondary,
                            accentBarColor = Secondary,
                            isSelected = selectedStatus == "SOLD OUT",
                            onClick = { selectedStatus = "SOLD OUT" },
                            testTag = "serial_kpi_sold",
                            modifier = Modifier.weight(1f)
                        )
                        SerialKpiCard(
                            title = "WARRANTY",
                            count = warrantyCount,
                            caption = "Active brand cover",
                            icon = Icons.Rounded.VerifiedUser,
                            titleColor = AmberText,
                            countColor = AmberIcon,
                            unitColor = SlateLight,
                            iconBg = AmberSoftBg,
                            iconTint = AmberIcon,
                            accentBarColor = Color(0xFFF59E0B),
                            isSelected = selectedStatus == "WARRANTY",
                            onClick = { selectedStatus = "WARRANTY" },
                            testTag = "serial_kpi_warranty",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Search Bar with Barcode Scanner Button + Filter/Export Toolbar Row
            item(key = "serial_search_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BuildXSearchBar(
                            query = searchQuery,
                            placeholder = "Scan or type IMEI / Serial / SKU...",
                            onQueryChange = { searchQuery = it },
                            modifier = Modifier.weight(1f),
                            testTag = "serial_search_input"
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, CardStroke),
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onShowFeedback("Ready for barcode / IMEI scanner input")
                                }
                                .testTag("serial_scan_barcode_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCodeScanner,
                                    contentDescription = "Scan Barcode",
                                    tint = Secondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Status Filter Dropdown
                        Box {
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = BlueSoftBg,
                                border = BorderStroke(1.dp, BlueSoftBorder),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable { statusMenuExpanded = true }
                                    .testTag("serial_status_filter_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Status: $selectedStatus",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Primary
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = Secondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = statusMenuExpanded,
                                onDismissRequest = { statusMenuExpanded = false },
                                containerColor = Color.White
                            ) {
                                listOf("All", "IN STOCK", "SOLD OUT", "RMA CLAIMED", "WARRANTY").forEach { statusOpt ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = statusOpt,
                                                fontSize = 12.sp,
                                                fontWeight = if (statusOpt == selectedStatus) FontWeight.Bold else FontWeight.Medium,
                                                color = if (statusOpt == selectedStatus) Secondary else OnSurface
                                            )
                                        },
                                        onClick = {
                                            selectedStatus = statusOpt
                                            statusMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        // All Products Dropdown
                        Box {
                            val prodActive = selectedProduct != "All Products"
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = if (prodActive) BlueSoftBg else Color.White,
                                border = BorderStroke(1.dp, if (prodActive) BlueSoftBorder else CardStroke),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable { productMenuExpanded = true }
                                    .testTag("serial_product_filter_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = if (prodActive) selectedProduct.take(18) else "All Products",
                                        fontSize = 11.5.sp,
                                        fontWeight = if (prodActive) FontWeight.Bold else FontWeight.Medium,
                                        color = if (prodActive) Primary else OnSurfaceVariant,
                                        maxLines = 1
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = if (prodActive) Secondary else SlateLight,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = productMenuExpanded,
                                onDismissRequest = { productMenuExpanded = false },
                                containerColor = Color.White
                            ) {
                                productOptions.forEach { prod ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = prod,
                                                fontSize = 12.sp,
                                                fontWeight = if (prod == selectedProduct) FontWeight.Bold else FontWeight.Medium,
                                                color = if (prod == selectedProduct) Secondary else OnSurface
                                            )
                                        },
                                        onClick = {
                                            selectedProduct = prod
                                            productMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        // Print Pill
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, CardStroke),
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .clickable {
                                    onShowFeedback("Print sheet prepared for ${filteredRecords.size} serial units")
                                }
                                .testTag("serial_print_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Print,
                                    contentDescription = "Print",
                                    tint = SlateMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Print",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = OnSurfaceVariant
                                )
                            }
                        }

                        // Excel Pill
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, ReceivableBadgeBg),
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .clickable { exportExcelCsv() }
                                .testTag("serial_excel_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = "Export Excel",
                                    tint = ReceivableSubText,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Excel",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ReceivableText
                                )
                            }
                        }
                    }
                }
            }

            // Section Header: ACTIVE SERIAL UNITS | Sorted by: Recent
            item(key = "serial_list_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ACTIVE SERIAL UNITS",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurfaceVariant,
                        letterSpacing = 0.6.sp
                    )
                    Text(
                        text = "Sorted by: Recent",
                        fontSize = 11.sp,
                        color = SlateLight
                    )
                }
            }

            if (filteredRecords.isEmpty()) {
                item(key = "serial_empty") {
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
                                text = "No serial or IMEI units found",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnSurface
                            )
                            Text(
                                text = "Clear filters or tap + Add Serial / IMEI to register a new unit.",
                                fontSize = 12.sp,
                                color = SlateLight
                            )
                        }
                    }
                }
            } else {
                items(filteredRecords, key = { it.id }) { record ->
                    SerialImeiUnitCard(
                        record = record,
                        onCopySerial = {
                            clipboard.setText(AnnotatedString(record.serialNumber))
                            onShowFeedback("Copied ${record.identifierType}: ${record.serialNumber}")
                        },
                        onPrintLabel = {
                            onShowFeedback(
                                if (isSoldOutStatus(record.status)) {
                                    "Tax Warranty slip ready for ${record.serialNumber}"
                                } else {
                                    "Barcode label queued for ${record.serialNumber}"
                                }
                            )
                        },
                        onAddToSaleBill = onAddToSaleBill,
                        onInspectUnit = { inspectRecord = record }
                    )
                }
            }
        }
    }

    // Add Serial / IMEI Dialog
    if (showAddDialog) {
        AddSerialImeiDialog(
            onDismiss = { showAddDialog = false },
            onSave = { itemName, serial, idType, variantSku, status, rack, bill, warranty ->
                onAddSerialRecord(itemName, serial, idType, variantSku, status, rack, bill, warranty)
                showAddDialog = false
            }
        )
    }

    // Invoice / RMA Detail Inspection Dialog
    inspectRecord?.let { rec ->
        val isRma = isRmaStatus(rec.status)
        AlertDialog(
            onDismissRequest = { inspectRecord = null },
            containerColor = Color.White,
            title = {
                Text(
                    text = if (isRma) "RMA Ticket ${rec.saleInvoice}" else "Invoice ${rec.saleInvoice}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = OnSurface
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        text = rec.itemName,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface
                    )
                    Text(
                        text = "${rec.identifierType}: ${rec.serialNumber}",
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        color = Primary
                    )
                    HorizontalDivider(color = SurfaceContainer)
                    Text(
                        text = if (isRma) "Return Invoice: ${rec.purchaseBill} (${rec.purchaseMeta})" else "Inward: ${rec.purchaseBill} (${rec.purchaseMeta})",
                        fontSize = 12.sp,
                        color = OnSurfaceVariant
                    )
                    Text(
                        text = if (isRma) "Current Hub: ${rec.saleMeta}" else "Billed To: ${rec.saleMeta}",
                        fontSize = 12.sp,
                        color = OnSurfaceVariant
                    )
                    if (rec.warrantyExpiry.isNotBlank()) {
                        Text(
                            text = "${rec.warrantyTitle}: ${rec.warrantyExpiry} (${rec.warrantyBadge})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ReceivableText
                        )
                    }
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (onUpdateSerialStatus != null) {
                        val nextStatus = if (isSoldOutStatus(rec.status)) "IN STOCK" else "SOLD OUT"
                        TextButton(
                            onClick = {
                                onUpdateSerialStatus(rec.id, nextStatus)
                                inspectRecord = null
                            }
                        ) {
                            Text(
                                text = if (isSoldOutStatus(rec.status)) "Mark In Stock" else "Mark Sold",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Primary
                            )
                        }
                    }
                    if (onDeleteSerialRecord != null) {
                        TextButton(
                            onClick = {
                                onDeleteSerialRecord(rec.id)
                                inspectRecord = null
                            }
                        ) {
                            Text(
                                text = "Delete",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFFBE123C)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onShowFeedback(
                            if (isRma) "RMA ${rec.saleInvoice} is currently at Authorized Service Hub"
                            else "Invoice ${rec.saleInvoice} verified"
                        )
                        inspectRecord = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Secondary)
                ) {
                    Text("Done", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun SerialKpiCard(
    title: String,
    count: Int,
    caption: String,
    icon: ImageVector,
    titleColor: Color,
    countColor: Color,
    unitColor: Color,
    iconBg: Color,
    iconTint: Color,
    accentBarColor: Color,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, if (isSelected) accentBarColor else CardStroke),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 11.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = titleColor,
                        letterSpacing = 0.4.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(iconBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "$count",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = countColor
                    )
                    Text(
                        text = "Units",
                        fontSize = 10.sp,
                        color = unitColor,
                        modifier = Modifier.padding(bottom = 1.dp)
                    )
                }
                Text(
                    text = caption,
                    fontSize = 10.sp,
                    color = SlateLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(accentBarColor)
            )
        }
    }
}

@Composable
private fun SerialImeiUnitCard(
    record: SerialImeiRecord,
    onCopySerial: () -> Unit,
    onPrintLabel: () -> Unit,
    onAddToSaleBill: () -> Unit,
    onInspectUnit: () -> Unit
) {
    val inStock = isInStockStatus(record.status)
    val soldOut = isSoldOutStatus(record.status)
    val rmaClaimed = isRmaStatus(record.status)

    val statusLabel = when {
        inStock -> "IN STOCK"
        soldOut -> "SOLD OUT"
        else -> "RMA CLAIMED"
    }
    val statusBg = when {
        inStock -> ReceivableBg
        soldOut -> BlueSoftBg
        else -> AmberSoftBg
    }
    val statusBorder = when {
        inStock -> ReceivableBadgeBg
        soldOut -> BlueSoftBorder
        else -> AmberBorder
    }
    val statusTextColor = when {
        inStock -> ReceivableText
        soldOut -> Primary
        else -> AmberText
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("serial_unit_card_${record.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Card Header Strip: IMEI/SN + Monospace Number + Copy Icon | Status Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SlateBg)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = record.identifierType,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlateLight
                    )
                    Text(
                        text = record.serialNumber,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = OnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy ${record.identifierType}",
                        tint = SlateLight,
                        modifier = Modifier
                            .size(15.dp)
                            .clickable(onClick = onCopySerial)
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = statusBg,
                    border = BorderStroke(1.dp, statusBorder)
                ) {
                    Text(
                        text = statusLabel,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusTextColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            HorizontalDivider(color = SurfaceContainer, thickness = 1.dp)

            // Card Body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                // Product Title + Variant/SKU + Location/Rack Pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = record.itemName,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnSurface,
                            lineHeight = 17.sp
                        )
                        Text(
                            text = record.variantSku,
                            fontSize = 11.sp,
                            color = SlateLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (record.partyOrLocation.isNotBlank() && !soldOut) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = if (rmaClaimed) AmberBadgeBg else SurfaceContainer
                        ) {
                            Text(
                                text = record.partyOrLocation,
                                fontSize = 10.sp,
                                fontWeight = if (rmaClaimed) FontWeight.Bold else FontWeight.Medium,
                                fontFamily = if (rmaClaimed) FontFamily.Default else FontFamily.Monospace,
                                color = if (rmaClaimed) AmberText else SlateMuted,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = SurfaceContainer, thickness = 1.dp)

                // 2-Column Inward / Outward Grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (rmaClaimed) "CUSTOMER RETURN" else "PURCHASE / INWARD",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlateLight,
                            letterSpacing = 0.2.sp
                        )
                        Text(
                            text = record.purchaseBill,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = record.purchaseMeta,
                            fontSize = 10.5.sp,
                            color = SlateLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (rmaClaimed) "RMA TICKET" else "SALES / OUTWARD",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SlateLight,
                            letterSpacing = 0.2.sp
                        )
                        if (inStock) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(ReceivableDot)
                                )
                                Text(
                                    text = "Unbilled (Godown)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ReceivableSubText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "Available to allocate",
                                fontSize = 10.5.sp,
                                color = SlateLight
                            )
                        } else {
                            Text(
                                text = record.saleInvoice,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (rmaClaimed) AmberText else Primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = record.saleMeta,
                                fontSize = 10.5.sp,
                                color = SlateMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Warranty Banner (for IN STOCK & SOLD OUT)
                if (record.warrantyExpiry.isNotBlank() && !rmaClaimed) {
                    val isEmeraldBanner = soldOut
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isEmeraldBanner) ReceivableBg else AmberSoftBg,
                        border = BorderStroke(1.dp, if (isEmeraldBanner) ReceivableBadgeBg else AmberBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 9.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (isEmeraldBanner) Icons.Rounded.Check else Icons.Rounded.VerifiedUser,
                                    contentDescription = null,
                                    tint = if (isEmeraldBanner) ReceivableSubText else AmberIcon,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(
                                            SpanStyle(
                                                color = if (isEmeraldBanner) ReceivableText else AmberText
                                            )
                                        ) {
                                            append("${record.warrantyTitle}: ")
                                        }
                                        withStyle(
                                            SpanStyle(
                                                fontWeight = FontWeight.Bold,
                                                color = if (isEmeraldBanner) ReceivableText else AmberText
                                            )
                                        ) {
                                            append(record.warrantyExpiry)
                                        }
                                    },
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = record.warrantyBadge,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isEmeraldBanner) ReceivableText else AmberText
                            )
                        }
                    }
                }

                HorizontalDivider(color = SurfaceContainer, thickness = 1.dp)

                // Footer Contextual Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when {
                        inStock -> {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = SlateBg,
                                border = BorderStroke(1.dp, CardStroke),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onPrintLabel)
                            ) {
                                Text(
                                    text = "Print Label",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = OnSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Secondary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onAddToSaleBill)
                                    .testTag("serial_add_to_sale_${record.id}")
                            ) {
                                Text(
                                    text = "+ Add to Sale Bill",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                )
                            }
                        }

                        soldOut -> {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = SlateBg,
                                border = BorderStroke(1.dp, CardStroke),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onPrintLabel)
                            ) {
                                Text(
                                    text = "Print Tax Warranty",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = OnSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = BlueSoftBg,
                                border = BorderStroke(1.dp, BlueSoftBorder),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onInspectUnit)
                            ) {
                                val invShort = record.saleInvoice.substringAfterLast("-").ifBlank { "104" }
                                Text(
                                    text = "View Invoice #$invShort",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Primary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        else -> {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = AmberSoftBg,
                                border = BorderStroke(1.dp, AmberBorder),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onInspectUnit)
                            ) {
                                Text(
                                    text = "Track RMA Status",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AmberText,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddSerialImeiDialog(
    onDismiss: () -> Unit,
    onSave: (
        itemName: String,
        serialNumber: String,
        identifierType: String,
        variantSku: String,
        status: String,
        rackOrLocation: String,
        purchaseBill: String,
        warrantyExpiry: String
    ) -> Unit
) {
    var identifierType by remember { mutableStateOf("IMEI") }
    var serialNumber by remember { mutableStateOf("") }
    var itemName by remember { mutableStateOf("") }
    var variantSku by remember { mutableStateOf("") }
    var rackOrLocation by remember { mutableStateOf("Rack: A-14") }
    var purchaseBill by remember { mutableStateOf("") }
    var warrantyExpiry by remember { mutableStateOf("30 Oct 2027") }
    var status by remember { mutableStateOf("IN STOCK") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        title = {
            Text(
                text = "Register Serial / IMEI",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = OnSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("IMEI", "SN").forEach { typeOpt ->
                        val selected = identifierType == typeOpt
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) BlueSoftBg else SlateBg,
                            border = BorderStroke(1.dp, if (selected) Secondary else CardStroke),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { identifierType = typeOpt }
                        ) {
                            Text(
                                text = typeOpt,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Primary else SlateMuted,
                                modifier = Modifier.padding(vertical = 7.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = serialNumber,
                    onValueChange = { serialNumber = it },
                    label = { Text("Serial / IMEI Number", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = itemName,
                    onValueChange = { itemName = it },
                    label = { Text("Product Name", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = variantSku,
                    onValueChange = { variantSku = it },
                    label = { Text("Variant & SKU (optional)", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rackOrLocation,
                        onValueChange = { rackOrLocation = it },
                        label = { Text("Rack / Hub", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = warrantyExpiry,
                        onValueChange = { warrantyExpiry = it },
                        label = { Text("Warranty Till", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("IN STOCK", "SOLD OUT", "RMA CLAIMED").forEach { st ->
                        val selected = status == st
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (selected) Secondary else SlateBg,
                            border = BorderStroke(1.dp, if (selected) Secondary else CardStroke),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { status = st }
                        ) {
                            Text(
                                text = if (st == "RMA CLAIMED") "RMA" else st,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else SlateMuted,
                                modifier = Modifier.padding(vertical = 7.dp),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (serialNumber.isNotBlank() && itemName.isNotBlank()) {
                        onSave(
                            itemName.trim(),
                            serialNumber.trim(),
                            identifierType,
                            variantSku.trim().ifBlank { "Standard • SKU: BX-SN-NEW" },
                            status,
                            rackOrLocation.trim().ifBlank { "Rack: A-14" },
                            purchaseBill.trim(),
                            warrantyExpiry.trim()
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Secondary)
            ) {
                Text("Register Unit", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = SlateMuted)
            }
        }
    )
}

private fun isInStockStatus(status: String): Boolean {
    val upper = status.uppercase(Locale.getDefault())
    return upper == "IN STOCK" || upper == "AVAILABLE"
}

private fun isSoldOutStatus(status: String): Boolean {
    val upper = status.uppercase(Locale.getDefault())
    return upper == "SOLD OUT" || upper == "SOLD"
}

private fun isRmaStatus(status: String): Boolean {
    val upper = status.uppercase(Locale.getDefault())
    return upper.contains("RMA")
}
