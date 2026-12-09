package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.viewmodel.BuildXUiState
import com.example.viewmodel.BuildXViewModel
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.round

private val TrBg = Color(0xFFF8F9FF)
private val TrNavy = Color(0xFF00288E)
private val TrSecondary = Color(0xFF0051D5)
private val TrTeal = Color(0xFF003C36)
private val TrOnSurface = Color(0xFF0B1C30)
private val TrOnSurfaceVar = Color(0xFF444653)
private val TrSurfaceLow = Color(0xFFEFF4FF)
private val TrSurfaceChip = Color(0xFFE5EEFF)
private val TrBorder = Color(0xFFC4C5D5)
private val TrError = Color(0xFFBA1A1A)
private val TrErrorContainer = Color(0xFFFFDAD6)
private val TrOnErrorContainer = Color(0xFF93000A)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GodownTransferScreen(
    uiState: BuildXUiState,
    viewModel: BuildXViewModel,
    onBack: () -> Unit
) {
    val statuses = listOf("ALL", "DRAFT", "PENDING_APPROVAL", "APPROVED", "COMPLETED", "REJECTED")
    var statusFilter by remember { mutableStateOf("ALL") }
    var showCreateVoucher by remember { mutableStateOf(false) }
    var rejectTargetTransferId by remember { mutableStateOf<String?>(null) }
    var rejectReasonInput by remember { mutableStateOf("") }

    val canApproveTransfer = remember(uiState.activeHostFirmId, uiState.activeCompany.id, uiState.godownUsers) {
        viewModel.hasPermission("godowns.transfer.approve")
    }
    val canTransfer = remember(uiState.activeHostFirmId, uiState.activeCompany.id, uiState.godownUsers, canApproveTransfer) {
        canApproveTransfer || viewModel.hasPermission("godowns.transfer")
    }

    BackHandler {
        if (showCreateVoucher) showCreateVoucher = false else onBack()
    }

    if (showCreateVoucher) {
        CreateTransferFullPage(
            uiState = uiState,
            canApproveTransfer = canApproveTransfer,
            onClose = { showCreateVoucher = false },
            onSave = { fromId, toId, transferDate, lines, remarks, approveNow, onDone ->
                val allowImmediateApprove = approveNow && canApproveTransfer
                val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                val itemMap = uiState.stockItems.associateBy { it.id }
                val transferLines = lines.mapNotNull { dl ->
                    val item = itemMap[dl.itemId] ?: return@mapNotNull null
                    val qty = dl.qtyInput.trim().toDoubleOrNull() ?: return@mapNotNull null
                    StockTransferItemEntity(
                        id = "",
                        transferId = "",
                        firmId = "",
                        itemId = item.id,
                        serverItemId = item.serverId.orEmpty(),
                        itemName = item.name,
                        itemCode = item.itemCode,
                        barcode = item.barcode,
                        unit = item.unit.ifBlank { "PCS" },
                        transferQty = qty,
                        unitCost = item.purchasePrice
                    )
                }
                viewModel.saveStockTransferDraft(
                    fromId,
                    toId,
                    transferLines,
                    transferDate.ifBlank { today },
                    remarks,
                    submitForApproval = !allowImmediateApprove,
                    approveImmediately = allowImmediateApprove
                ) {
                    onDone()
                    if (it.isSuccess) showCreateVoucher = false
                }
            }
        )
        return
    }

    val godownMap = remember(uiState.godowns) { uiState.godowns.associateBy { it.id } }
    val filtered = remember(uiState.stockTransfers, statusFilter) {
        if (statusFilter == "ALL") uiState.stockTransfers
        else uiState.stockTransfers.filter { it.status == statusFilter }
    }

    Scaffold(
        containerColor = TrBg,
        topBar = {
            Surface(color = Color.White, shadowElevation = 2.dp) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            IconButton(onClick = onBack, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                            }
                            Column {
                                Text("Inter-Godown Stock Transfers", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                                Text("Draft, Approved & Completed", fontSize = 10.sp, color = Color(0xFF64748B))
                            }
                        }
                        IconButton(onClick = { viewModel.refreshGodownTransfers() }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Refresh, "Refresh", tint = TrNavy)
                        }
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(statuses) { st ->
                            FilterChip(
                                selected = statusFilter == st,
                                onClick = { statusFilter = st },
                                label = { Text(st, fontSize = 10.sp) }
                            )
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            if (canTransfer) {
                ExtendedFloatingActionButton(
                    onClick = { showCreateVoucher = true },
                    containerColor = TrNavy,
                    contentColor = Color.White,
                    icon = { Icon(Icons.Rounded.Add, "New Stock Transfer") },
                    text = { Text("New Stock Transfer", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                )
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, TrBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                            Text(
                                "No Stock Transfers in status \"$statusFilter\".",
                                fontSize = 12.sp,
                                color = Color(0xFF64748B)
                            )
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { tr ->
                    val lines = uiState.stockTransferItems.filter { it.transferId == tr.id }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, TrBorder)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${tr.transferNumber} • ${tr.transferDate}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = TrNavy)
                                Surface(color = Color(0xFFDBEAFE), shape = RoundedCornerShape(6.dp)) {
                                    Text(tr.status, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TrNavy, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                }
                            }
                            Text(
                                "${godownMap[tr.fromGodownId]?.name ?: tr.fromGodownId} -> ${godownMap[tr.toGodownId]?.name ?: tr.toGodownId}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                            lines.forEach { li ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(li.itemName, fontSize = 11.sp, modifier = Modifier.weight(1f))
                                    Text(
                                        "Req ${"%.1f".format(li.transferQty)} • Rec ${"%.1f".format(li.receivedQty)} • Dmg ${"%.1f".format(li.damagedQty)}",
                                        fontSize = 11.sp,
                                        color = Color(0xFF475569)
                                    )
                                }
                            }
                            val showApproveAction = canApproveTransfer && (tr.status == "DRAFT" || tr.status == "PENDING_APPROVAL")
                            val showRejectAction = canApproveTransfer && (tr.status == "DRAFT" || tr.status == "PENDING_APPROVAL")
                            val showCompleteAction = canTransfer && tr.status in listOf("APPROVED", "DISPATCHED", "IN_TRANSIT", "PARTIALLY_RECEIVED", "RECEIVED")
                            if (showApproveAction || showRejectAction || showCompleteAction) {
                                HorizontalDivider(color = TrBorder)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (showApproveAction) {
                                        Button(
                                            onClick = { viewModel.executeStockTransferAction(tr.id, "APPROVE") },
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669))
                                        ) { Text("Approve", fontSize = 11.sp) }
                                    }
                                    if (showRejectAction) {
                                        OutlinedButton(
                                            onClick = {
                                                rejectTargetTransferId = tr.id
                                                rejectReasonInput = ""
                                            },
                                            border = BorderStroke(1.dp, TrError),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = TrError)
                                        ) { Text("Reject", fontSize = 11.sp) }
                                    }
                                    if (showCompleteAction) {
                                        Button(
                                            onClick = { viewModel.executeStockTransferAction(tr.id, "COMPLETE") },
                                            colors = ButtonDefaults.buttonColors(containerColor = TrNavy)
                                        ) { Text("Mark Completed", fontSize = 11.sp) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val pendingRejectId = rejectTargetTransferId
    if (pendingRejectId != null && canApproveTransfer) {
        AlertDialog(
            onDismissRequest = { rejectTargetTransferId = null },
            title = { Text("Reject Stock Transfer", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = rejectReasonInput,
                    onValueChange = { rejectReasonInput = it },
                    label = { Text("Rejection Reason") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.executeStockTransferAction(pendingRejectId, "REJECT", reason = rejectReasonInput.trim())
                        rejectTargetTransferId = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TrError)
                ) { Text("Reject") }
            },
            dismissButton = {
                TextButton(onClick = { rejectTargetTransferId = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateTransferFullPage(
    uiState: BuildXUiState,
    canApproveTransfer: Boolean,
    onClose: () -> Unit,
    onSave: (String, String, String, List<TransferVoucherDraftLine>, String, Boolean, () -> Unit) -> Unit
) {
    val activeGodowns = remember(uiState.godowns) { uiState.godowns.filter { it.isActive && !it.isDeleted } }
    var fromId by remember(activeGodowns) { mutableStateOf(activeGodowns.firstOrNull()?.id.orEmpty()) }
    var toId by remember(activeGodowns) { mutableStateOf(activeGodowns.getOrNull(1)?.id ?: activeGodowns.firstOrNull()?.id.orEmpty()) }
    var srcMenuOpen by remember { mutableStateOf(false) }
    var dstMenuOpen by remember { mutableStateOf(false) }

    var transferDate by remember { mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())) }
    var remarks by remember { mutableStateOf("") }

    var selectedCategory by remember { mutableStateOf("ALL") }
    var catMenuOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }
    var showSuggestions by remember { mutableStateOf(true) }

    var selectedProduct by remember(uiState.stockItems) {
        mutableStateOf(
            uiState.stockItems.firstOrNull { !it.isDeleted && it.isActive && !it.isService }
        )
    }
    var qtyInput by remember { mutableStateOf("1") }
    var unitMenuOpen by remember { mutableStateOf(false) }
    var selectedUnitOverride by remember { mutableStateOf("") }

    var addedLines by remember { mutableStateOf<List<TransferVoucherDraftLine>>(emptyList()) }
    var voucherNotice by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    val qtyFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    var pendingQtyFocus by remember { mutableStateOf(false) }
    LaunchedEffect(pendingQtyFocus) {
        if (pendingQtyFocus) {
            delay(50)
            runCatching {
                qtyFocusRequester.requestFocus()
                keyboardController?.show()
            }
            pendingQtyFocus = false
        }
    }

    LaunchedEffect(searchQuery) {
        delay(100)
        debouncedQuery = searchQuery
    }

    val voucherNoPreview = remember(uiState.stockTransfers.size) {
        "TRF-${(uiState.stockTransfers.size + 1).toString().padStart(4, '0')}"
    }
    val godownMap = remember(activeGodowns) { activeGodowns.associateBy { it.id } }
    val itemsById = remember(uiState.stockItems) { uiState.stockItems.associateBy { it.id } }
    val availableCategories = remember(uiState.stockItems, uiState.itemCategories) {
        StockTransferVoucherHelpers.collectAvailableCategories(uiState.stockItems, uiState.itemCategories)
    }
    val sourceAvailMap = remember(uiState.stockItems, uiState.godownStock, fromId) {
        StockTransferVoucherHelpers.buildSourceAvailMap(uiState.stockItems, uiState.godownStock, fromId)
    }
    val matchedProducts = remember(uiState.stockItems, debouncedQuery, selectedCategory, uiState.itemCategories) {
        StockTransferVoucherHelpers.filterTransferProducts(uiState.stockItems, debouncedQuery, selectedCategory, uiState.itemCategories)
    }
    val validation = remember(fromId, toId, addedLines, uiState.godownStock, itemsById, sourceAvailMap) {
        StockTransferVoucherHelpers.validateTransferVoucher(fromId, toId, addedLines, uiState.godownStock, itemsById, sourceAvailMap)
    }

    val barcodeLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val code = result.contents?.trim().orEmpty()
        if (code.isBlank()) return@rememberLauncherForActivityResult
        val activeGoods = uiState.stockItems.filter { !it.isDeleted && it.isActive && !it.isService }
        val exactMatch = activeGoods.firstOrNull {
            it.barcode.equals(code, ignoreCase = true) ||
                it.itemCode.equals(code, ignoreCase = true) ||
                it.name.equals(code, ignoreCase = true)
        }
        if (exactMatch != null) {
            selectedProduct = exactMatch
            searchQuery = exactMatch.name
            selectedUnitOverride = exactMatch.unit.ifBlank { "PCS" }
            val avail = sourceAvailMap[exactMatch.id] ?: 0.0
            qtyInput = if (avail > 0.0 && avail < 1.0) avail.toString() else "1"
            showSuggestions = false
            voucherNotice = "Scanned: ${exactMatch.name} (${exactMatch.barcode.ifBlank { exactMatch.itemCode }})"
            pendingQtyFocus = true
        } else {
            searchQuery = code
            showSuggestions = true
            voucherNotice = "Scanned code '$code' — showing matching products."
        }
    }

    fun launchBarcodeScanner() {
        runCatching {
            val opts = ScanOptions().apply {
                setDesiredBarcodeFormats(ScanOptions.ALL_CODE_TYPES)
                setPrompt("Scan product Barcode or QR code")
                setBeepEnabled(true)
                setOrientationLocked(false)
            }
            barcodeLauncher.launch(opts)
        }.onFailure { err ->
            voucherNotice = "Scanner unavailable: ${err.message ?: "check camera permission"}"
        }
    }

    fun formatQtyClean(q: Double): String {
        val rounded = round(q * 1000.0) / 1000.0
        return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else "%.2f".format(rounded)
    }

    fun adjustQtyBy(delta: Int) {
        val avail = selectedProduct?.let { sourceAvailMap[it.id] ?: 0.0 } ?: 0.0
        val current = qtyInput.trim().toDoubleOrNull() ?: 1.0
        val upperBound = if (avail > 0.0) avail else 999999.0
        val next = (current + delta).coerceIn(1.0, upperBound)
        qtyInput = formatQtyClean(next)
    }

    fun handleAddSelectedProduct() {
        val prod = selectedProduct
        if (prod == null) {
            voucherNotice = "Search and select a product first."
            return
        }
        val avail = sourceAvailMap[prod.id] ?: 0.0
        val entered = qtyInput.trim().toDoubleOrNull()
        if (entered == null || !entered.isFinite() || entered <= 0.0) {
            voucherNotice = "Enter a transfer quantity greater than 0."
            return
        }
        if (avail <= 0.0001) {
            voucherNotice = "No available stock for '${prod.name}' in selected Source Godown."
            return
        }
        val existingIdx = addedLines.indexOfFirst { it.itemId == prod.id }
        if (existingIdx >= 0) {
            val existingQty = addedLines[existingIdx].qtyInput.trim().toDoubleOrNull() ?: 0.0
            val merged = round((existingQty + entered) * 1000.0) / 1000.0
            if (merged > avail + 0.0001) {
                voucherNotice = "Total exceeds available stock (${formatQtyClean(avail)} ${prod.unit.ifBlank { "PCS" }})."
                return
            }
            val next = addedLines.toMutableList()
            next[existingIdx] = next[existingIdx].copy(qtyInput = formatQtyClean(merged))
            addedLines = next
            voucherNotice = "Updated '${prod.name}' quantity to ${formatQtyClean(merged)}."
        } else {
            if (entered > avail + 0.0001) {
                voucherNotice = "Insufficient stock in Source Godown (${formatQtyClean(avail)} available)."
                return
            }
            addedLines = addedLines + TransferVoucherDraftLine(prod.id, formatQtyClean(entered))
            voucherNotice = null
        }
        // Reset only the product-entry form after successful addition; preserve addedLines
        searchQuery = ""
        debouncedQuery = ""
        selectedProduct = null
        selectedUnitOverride = ""
        qtyInput = "1"
        showSuggestions = false
        keyboardController?.hide()
    }

    val currentAvail = selectedProduct?.let { sourceAvailMap[it.id] ?: 0.0 } ?: 0.0
    val currentUnit = selectedUnitOverride.ifBlank { selectedProduct?.unit?.ifBlank { "PCS" } ?: "PCS" }
    val totalQty = addedLines.sumOf { it.qtyInput.trim().toDoubleOrNull() ?: 0.0 }

    Scaffold(
        containerColor = TrBg,
        topBar = {
            Surface(color = Color.White, shadowElevation = 1.dp) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = TrSurfaceLow,
                                border = BorderStroke(1.dp, TrBorder.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onClose)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.ChevronLeft, "Back", tint = TrOnSurface, modifier = Modifier.size(18.dp))
                                }
                            }
                            Column {
                                Text(
                                    "New Stock Transfer Voucher",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TrOnSurface,
                                    lineHeight = 16.sp
                                )
                                Text(
                                    "Item Entry & Source Stock Validation",
                                    fontSize = 10.5.sp,
                                    color = TrOnSurfaceVar,
                                    lineHeight = 14.sp
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = TrSurfaceLow,
                            border = BorderStroke(1.dp, TrBorder.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.LocalShipping, null, tint = TrSecondary, modifier = Modifier.size(14.dp))
                                Text(voucherNoPreview, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TrSecondary)
                            }
                        }
                    }
                    HorizontalDivider(color = TrBorder.copy(alpha = 0.4f))
                }
            }
        },
        bottomBar = {
            Surface(color = Color.White, shadowElevation = 4.dp) {
                Column {
                    HorizontalDivider(color = TrBorder.copy(alpha = 0.25f))
                    Row(
                        modifier = Modifier
                            .navigationBarsPadding()
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (isSaving) return@OutlinedButton
                                if (!validation.valid) {
                                    voucherNotice = validation.error
                                } else {
                                    isSaving = true
                                    onSave(fromId, toId, transferDate, addedLines, remarks, false) { isSaving = false }
                                }
                            },
                            enabled = validation.valid && !isSaving,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, if (validation.valid && !isSaving) TrNavy else TrBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                        ) {
                            Text(
                                if (isSaving) "Saving..." else "Save Draft",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (validation.valid && !isSaving) TrNavy else TrOnSurfaceVar
                            )
                        }
                        if (canApproveTransfer) {
                            Button(
                                onClick = {
                                    if (isSaving) return@Button
                                    if (!validation.valid) {
                                        voucherNotice = validation.error
                                    } else {
                                        isSaving = true
                                        onSave(fromId, toId, transferDate, addedLines, remarks, true) { isSaving = false }
                                    }
                                },
                                enabled = validation.valid && !isSaving,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = TrNavy, contentColor = Color.White),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                            ) {
                                Icon(Icons.Rounded.Check, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isSaving) "Saving..." else "Save & Approve", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            voucherNotice?.let { msg ->
                item {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFFEF3C7),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Info, null, tint = Color(0xFFB45309), modifier = Modifier.size(16.dp))
                            Text(msg, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = Color(0xFF92400E), modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            // CARD 1: Source & Destination Godowns + Swap + Date & Notes
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    shadowElevation = 1.dp,
                    border = BorderStroke(1.dp, TrBorder.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Source Godown Selector
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Rounded.Warehouse, null, tint = TrSecondary, modifier = Modifier.size(14.dp))
                                    Text("Source Godown *", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TrOnSurface)
                                }
                                Box {
                                    val srcG = godownMap[fromId]
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = TrSurfaceLow,
                                        border = BorderStroke(1.dp, TrBorder.copy(alpha = 0.35f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(36.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { srcMenuOpen = true }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = srcG?.let { "${it.name} (${it.code})" } ?: "Select",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = TrOnSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                .weight(1f)
                                                .focusRequester(qtyFocusRequester)
                                            )
                                            Icon(Icons.Rounded.ExpandMore, null, tint = TrOnSurfaceVar, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    DropdownMenu(expanded = srcMenuOpen, onDismissRequest = { srcMenuOpen = false }) {
                                        activeGodowns.forEach { g ->
                                            DropdownMenuItem(
                                                text = { Text("${g.name} (${g.code})", fontSize = 12.sp, fontWeight = FontWeight.Medium) },
                                                onClick = {
                                                    fromId = g.id
                                                    srcMenuOpen = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            // Swap Button
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.Transparent,
                                modifier = Modifier
                                    .width(30.dp)
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        val tmp = fromId
                                        fromId = toId
                                        toId = tmp
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.SwapHoriz, "Swap Godowns", tint = TrSecondary, modifier = Modifier.size(18.dp))
                                }
                            }

                            // Destination Godown Selector
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Rounded.Warehouse, null, tint = TrSecondary, modifier = Modifier.size(14.dp))
                                    Text("Destination Godown *", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TrOnSurface)
                                }
                                Box {
                                    val dstG = godownMap[toId]
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = TrSurfaceLow,
                                        border = BorderStroke(1.dp, TrBorder.copy(alpha = 0.35f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(36.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { dstMenuOpen = true }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = dstG?.let { "${it.name} (${it.code})" } ?: "Select",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = TrOnSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                .weight(1f)
                                                .focusRequester(qtyFocusRequester)
                                            )
                                            Icon(Icons.Rounded.ExpandMore, null, tint = TrOnSurfaceVar, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    DropdownMenu(expanded = dstMenuOpen, onDismissRequest = { dstMenuOpen = false }) {
                                        activeGodowns.forEach { g ->
                                            DropdownMenuItem(
                                                text = { Text("${g.name} (${g.code})", fontSize = 12.sp, fontWeight = FontWeight.Medium) },
                                                onClick = {
                                                    toId = g.id
                                                    dstMenuOpen = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (fromId.isNotBlank() && fromId == toId) {
                            Surface(color = TrErrorContainer, shape = RoundedCornerShape(8.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Rounded.Warning, null, tint = TrOnErrorContainer, modifier = Modifier.size(14.dp))
                                    Text(
                                        "Source and Destination godown cannot be the same.",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = TrOnErrorContainer
                                    )
                                }
                            }
                        }

                        // Date & Notes Row
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Rounded.CalendarToday, null, tint = TrSecondary, modifier = Modifier.size(14.dp))
                                    Text("Transfer Date *", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TrOnSurface)
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, TrBorder.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(36.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 10.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        BasicTextField(
                                            value = transferDate,
                                            onValueChange = { transferDate = it },
                                            singleLine = true,
                                            textStyle = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TrOnSurface),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Rounded.Description, null, tint = TrSecondary, modifier = Modifier.size(14.dp))
                                    Text("Transfer Notes / Vehicle Ref", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TrOnSurface)
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, TrBorder.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(36.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 10.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        BasicTextField(
                                            value = remarks,
                                            onValueChange = { remarks = it },
                                            singleLine = true,
                                            textStyle = TextStyle(fontSize = 12.sp, color = TrOnSurface),
                                            decorationBox = { inner ->
                                                if (remarks.isEmpty()) {
                                                    Text("Vehicle no, challan ref...", fontSize = 12.sp, color = TrOnSurfaceVar.copy(alpha = 0.6f))
                                                }
                                                inner()
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // CARD 2: Add Items to Transfer
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    shadowElevation = 1.dp,
                    border = BorderStroke(1.dp, TrBorder.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Inventory2, null, tint = TrNavy, modifier = Modifier.size(18.dp))
                            Text("Add Items to Transfer", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TrOnSurface)
                        }

                        // Product Category Dropdown + Scan Button
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Product Category", fontSize = 11.sp, fontWeight = FontWeight.Medium, color = TrOnSurfaceVar)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = TrSurfaceLow,
                                        border = BorderStroke(1.dp, TrBorder.copy(alpha = 0.35f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(36.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { catMenuOpen = true }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Rounded.Category, null, tint = TrSecondary, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = if (selectedCategory == "ALL") "All Categories" else selectedCategory,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = TrOnSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                .weight(1f)
                                                .focusRequester(qtyFocusRequester)
                                            )
                                            Icon(Icons.Rounded.ExpandMore, null, tint = TrOnSurfaceVar, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    DropdownMenu(expanded = catMenuOpen, onDismissRequest = { catMenuOpen = false }) {
                                        DropdownMenuItem(
                                            text = { Text("All Categories", fontSize = 12.sp) },
                                            onClick = {
                                                selectedCategory = "ALL"
                                                catMenuOpen = false
                                                showSuggestions = true
                                            }
                                        )
                                        availableCategories.forEach { cat ->
                                            DropdownMenuItem(
                                                text = { Text(cat, fontSize = 12.sp) },
                                                onClick = {
                                                    selectedCategory = cat
                                                    catMenuOpen = false
                                                    showSuggestions = true
                                                }
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = TrSurfaceLow,
                                    border = BorderStroke(1.dp, TrBorder.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .height(36.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { launchBarcodeScanner() }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(Icons.Rounded.QrCodeScanner, "Scan", tint = TrSecondary, modifier = Modifier.size(16.dp))
                                        Text("Scan", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TrSecondary)
                                    }
                                }
                            }
                        }

                        // Item Name / SKU + HSN Badge + Inline Scan Button
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.Inventory, null, tint = TrNavy, modifier = Modifier.size(16.dp))
                                    Text("Item Name / SKU *", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TrOnSurface)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    val hsnVal = selectedProduct?.hsnCode?.trim().orEmpty()
                                    if (hsnVal.isNotEmpty()) {
                                        Surface(shape = RoundedCornerShape(6.dp), color = TrSurfaceLow) {
                                            Text(
                                                "HSN: $hsnVal",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = TrOnSurfaceVar,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = TrSurfaceLow,
                                        border = BorderStroke(1.dp, TrBorder.copy(alpha = 0.4f)),
                                        modifier = Modifier
                                            .height(24.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { launchBarcodeScanner() }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(Icons.Rounded.QrCodeScanner, "Scan Barcode", tint = TrSecondary, modifier = Modifier.size(13.dp))
                                            Text("Scan", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TrSecondary)
                                        }
                                    }
                                }
                            }

                            // Search Box
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = TrSurfaceLow,
                                border = BorderStroke(1.dp, if (showSuggestions) TrSecondary.copy(alpha = 0.6f) else Color.Transparent),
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
                                    Icon(Icons.Rounded.Search, null, tint = TrOnSurfaceVar, modifier = Modifier.size(16.dp))
                                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                        BasicTextField(
                                            value = searchQuery,
                                            onValueChange = { q ->
                                                searchQuery = q
                                                showSuggestions = true
                                            },
                                            singleLine = true,
                                            textStyle = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TrOnSurface),
                                            decorationBox = { inner ->
                                                if (searchQuery.isEmpty()) {
                                                    Text("Type or scan item name / SKU / Barcode...", fontSize = 12.sp, color = TrOnSurfaceVar.copy(alpha = 0.6f))
                                                }
                                                inner()
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { showSuggestions = true }
                                        )
                                    }
                                    if (searchQuery.isNotEmpty()) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            "Clear search",
                                            tint = TrOnSurfaceVar,
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clickable {
                                                    searchQuery = ""
                                                    debouncedQuery = ""
                                                    showSuggestions = true
                                                }
                                        )
                                    }
                                }
                            }

                            // Inline Scrollable Suggestions Box (100+ Products supported cleanly)
                            if (showSuggestions) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, TrBorder.copy(alpha = 0.45f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 220.dp)
                                ) {
                                    if (matchedProducts.isEmpty()) {
                                        Text(
                                            "No matching products found",
                                            fontSize = 12.sp,
                                            color = TrOnSurfaceVar,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp)
                                        )
                                    } else {
                                        LazyColumn(modifier = Modifier.fillMaxWidth()) {
                                            item {
                                                Surface(color = TrSurfaceLow) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            "Showing all ${matchedProducts.size} products",
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = TrOnSurfaceVar
                                                        )
                                                        Text(
                                                            if (selectedCategory == "ALL") "All Categories" else selectedCategory,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = TrTeal
                                                        )
                                                    }
                                                }
                                                HorizontalDivider(color = TrBorder.copy(alpha = 0.25f))
                                            }
                                            items(matchedProducts, key = { it.id }) { prod ->
                                                val pAvail = sourceAvailMap[prod.id] ?: 0.0
                                                val pUnit = prod.unit.ifBlank { "PCS" }
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable {
                                                            selectedProduct = prod
                                                            searchQuery = prod.name
                                                            selectedUnitOverride = pUnit
                                                            qtyInput = if (pAvail > 0.0 && pAvail < 1.0) pAvail.toString() else "1"
                                                            showSuggestions = false
                                                            pendingQtyFocus = true
                                                        }
                                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                                        Text(
                                                            prod.name,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = TrOnSurface
                                                        )
                                                        val metaLine = listOfNotNull(
                                                            prod.brand.takeIf { it.isNotBlank() }?.let { "Brand: $it" },
                                                            prod.itemCode.takeIf { it.isNotBlank() },
                                                            prod.barcode.takeIf { it.isNotBlank() }
                                                        ).joinToString(" · ")
                                                        if (metaLine.isNotEmpty()) {
                                                            Text(metaLine, fontSize = 11.sp, color = TrOnSurfaceVar)
                                                        }
                                                    }
                                                    Surface(color = TrSurfaceChip, shape = RoundedCornerShape(6.dp)) {
                                                        Text(
                                                            "${formatQtyClean(pAvail)} $pUnit",
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = if (pAvail > 0.0) TrNavy else TrError,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                        )
                                                    }
                                                }
                                                HorizontalDivider(color = TrBorder.copy(alpha = 0.2f))
                                            }
                                        }
                                    }
                                }
                            }

                            // Selected Product Master Chips (Stock + Real Brand + Real SKU)
                            selectedProduct?.let { prod ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(color = TrSurfaceLow, shape = RoundedCornerShape(6.dp)) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .background(if (currentAvail > 0.0) TrTeal else TrError, CircleShape)
                                            )
                                            Text(
                                                "In Stock: ${formatQtyClean(currentAvail)} $currentUnit",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = TrOnSurface
                                            )
                                        }
                                    }
                                    if (prod.brand.isNotBlank()) {
                                        Surface(color = TrSurfaceLow, shape = RoundedCornerShape(6.dp)) {
                                            Text(
                                                "Brand: ${prod.brand}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = TrOnSurfaceVar,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    if (prod.itemCode.isNotBlank()) {
                                        Surface(color = TrSurfaceLow, shape = RoundedCornerShape(6.dp)) {
                                            Text(
                                                "SKU: ${prod.itemCode}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = TrOnSurfaceVar,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Transfer Quantity (+/-) & Unit Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Transfer Quantity *", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TrOnSurface)
                                    Text("Step: 1", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = TrSecondary)
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = TrSurfaceLow,
                                    border = BorderStroke(1.dp, TrBorder.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color.White,
                                            shadowElevation = 1.dp,
                                            modifier = Modifier
                                                .size(32.dp, 28.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable { adjustQtyBy(-1) }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Rounded.Remove, "Decrease", tint = TrOnSurface, modifier = Modifier.size(14.dp))
                                            }
                                        }
                                        BasicTextField(
                                            value = qtyInput,
                                            onValueChange = { v -> qtyInput = v },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            textStyle = TextStyle(
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = TrOnSurface,
                                                textAlign = TextAlign.Center
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .focusRequester(qtyFocusRequester)
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color.White,
                                            shadowElevation = 1.dp,
                                            modifier = Modifier
                                                .size(32.dp, 28.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable { adjustQtyBy(1) }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Rounded.Add, "Increase", tint = TrOnSurface, modifier = Modifier.size(14.dp))
                                            }
                                        }
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .border(0.dp, Color.Transparent)
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Rounded.Layers, null, tint = TrNavy, modifier = Modifier.size(14.dp))
                                        Text("Unit", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TrOnSurface)
                                    }
                                    Box {
                                        val unitOptions = remember(currentUnit) {
                                            listOf(currentUnit, "PCS", "BOX", "BTL", "UNT").distinct()
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = TrSurfaceLow,
                                            border = BorderStroke(1.dp, TrBorder.copy(alpha = 0.35f)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(36.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { unitMenuOpen = true }
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(horizontal = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(currentUnit, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TrOnSurface)
                                                Icon(Icons.Rounded.ExpandMore, null, tint = TrOnSurfaceVar, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                        DropdownMenu(expanded = unitMenuOpen, onDismissRequest = { unitMenuOpen = false }) {
                                            unitOptions.forEach { u ->
                                                DropdownMenuItem(
                                                    text = { Text(u, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                                                    onClick = {
                                                        selectedUnitOverride = u
                                                        unitMenuOpen = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Available in Source Godown + Add to Transfer Pill
                        HorizontalDivider(color = TrBorder.copy(alpha = 0.25f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            ) {
                                Icon(Icons.Rounded.Inventory2, null, tint = TrNavy, modifier = Modifier.size(16.dp))
                                Text(
                                    "Available: ",
                                    fontSize = 11.sp,
                                    color = TrOnSurfaceVar
                                )
                                Text(
                                    "${formatQtyClean(currentAvail)} $currentUnit",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (currentAvail > 0.0) TrTeal else TrError
                                )
                            }
                            Button(
                                onClick = { handleAddSelectedProduct() },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(containerColor = TrSecondary, contentColor = Color.White),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add to Transfer", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // CARD 3 HEADER: Transfer Items List
            item {
                Surface(
                    shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, TrBorder.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Layers, null, tint = TrNavy, modifier = Modifier.size(18.dp))
                            Text("Transfer Items (${addedLines.size})", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TrOnSurface)
                        }
                        if (addedLines.isEmpty()) {
                            Surface(color = TrSurfaceLow, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    "No products added yet. Select a product above and tap Add to Transfer.",
                                    fontSize = 12.sp,
                                    color = TrOnSurfaceVar,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Virtualized Transfer Items List Rows (supports 100+ items cleanly)
            itemsIndexed(addedLines, key = { _, l -> l.itemId }) { idx, line ->
                val item = itemsById[line.itemId]
                val unitLabel = item?.unit?.ifBlank { "PCS" } ?: "PCS"
                val brand = item?.brand?.trim().orEmpty().ifBlank { "—" }
                val skuCode = item?.itemCode?.trim().orEmpty().ifBlank { "—" }
                val lineErr = validation.lineErrors[line.itemId]

                Surface(
                    color = Color.White,
                    border = BorderStroke(1.dp, if (lineErr != null) TrError else TrBorder.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = TrSurfaceLow,
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("${idx + 1}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TrOnSurface)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        item?.name ?: line.itemId.toString(),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TrOnSurface,
                                        lineHeight = 16.sp
                                    )
                                    Text(
                                        "Brand: $brand  |  SKU: $skuCode",
                                        fontSize = 11.sp,
                                        color = TrOnSurfaceVar
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(color = TrSurfaceLow, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        "Qty: ${line.qtyInput} $unitLabel",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = TrTeal,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { addedLines = addedLines.filterNot { it.itemId == line.itemId } },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, "Remove item", tint = TrError, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                        if (lineErr != null) {
                            Text(
                                lineErr,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = TrError,
                                modifier = Modifier.padding(top = 4.dp, start = 34.dp)
                            )
                        }
                    }
                }
            }

            // CARD 4: Summary Metrics Card
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = TrSurfaceLow,
                    border = BorderStroke(1.dp, TrBorder.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.Inventory2, null, tint = TrNavy, modifier = Modifier.size(18.dp))
                            Column {
                                Text("Total Products", fontSize = 11.sp, color = TrOnSurfaceVar)
                                Text("${addedLines.size}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TrOnSurface)
                            }
                        }
                        VerticalDivider(
                            color = TrBorder.copy(alpha = 0.5f),
                            modifier = Modifier
                                .height(36.dp)
                                .padding(horizontal = 12.dp)
                        )
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, null, tint = TrSecondary, modifier = Modifier.size(18.dp))
                            Column {
                                Text("Total Transfer Quantity", fontSize = 11.sp, color = TrOnSurfaceVar)
                                Text(
                                    "${formatQtyClean(totalQty)} ${if (addedLines.size == 1) itemsById[addedLines.first().itemId]?.unit?.ifBlank { "PCS" } ?: "PCS" else "QTY"}",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TrTeal
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
