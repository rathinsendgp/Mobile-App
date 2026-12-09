package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import com.example.ui.screens.ItemEntryFormLogic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PartyEntity
import com.example.data.PartyGroupEntity
import com.example.data.StockItemEntity
import com.example.ui.theme.Primary
import com.example.ui.theme.ReceivableText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceContainerLow
import com.example.domain.WindowsInvoiceMathEngine
import com.example.viewmodel.formatInr
import java.util.Locale

data class SaleLineItem(
    val id: Long,
    val name: String,
    val hsnCode: String,
    val batch: String,
    val quantity: Int,
    val unit: String,
    val rate: Double,
    val discountPercent: Double,
    val gstPercent: Int,
    val stockItemId: Long = 0L,
    val fractionalQty: Double = quantity.toDouble(),
    val isTaxInclusive: Boolean? = false,
    val mrp: Double = 0.0,
    val godownId: String = "",
    val godownName: String = "",
    val allocationsJson: String = "[]",
    val orderedQty: Double = 0.0,
    val receivedQty: Double = 0.0
) {
    val effectiveQty: Double get() = if (fractionalQty > 0.0) fractionalQty else quantity.toDouble()
    val grossAmount: Double get() = effectiveQty * rate
    val discountAmount: Double get() = grossAmount * (discountPercent / 100.0)
    val taxableValue: Double get() = if (isTaxInclusive == true && gstPercent > 0) {
        ((grossAmount - discountAmount).coerceAtLeast(0.0)) / (1.0 + gstPercent / 100.0)
    } else {
        (grossAmount - discountAmount).coerceAtLeast(0.0)
    }
    val gstAmount: Double get() = if (isTaxInclusive == true && gstPercent > 0) {
        ((grossAmount - discountAmount).coerceAtLeast(0.0)) - taxableValue
    } else {
        taxableValue * (gstPercent / 100.0)
    }
    val lineTotal: Double get() = taxableValue + gstAmount

    fun toWindowsLineInput(stockItems: List<StockItemEntity>): WindowsInvoiceMathEngine.LineInput {
        val matched = when {
            stockItemId > 0L -> stockItems.firstOrNull { it.id == stockItemId }
            else -> stockItems.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
        }
        return WindowsInvoiceMathEngine.LineInput(
            itemId = matched?.id ?: stockItemId,
            serverItemId = matched?.serverId,
            itemName = name.trim(),
            itemCode = matched?.itemCode ?: "",
            hsnCode = hsnCode.trim().ifBlank { matched?.hsnCode ?: "" },
            unit = unit.trim().uppercase(Locale.US).let { if (it == "PC") "PCS" else it }.ifBlank { matched?.unit ?: "PCS" },
            qty = effectiveQty,
            rate = rate,
            mrp = if (mrp > 0.0) mrp else (matched?.mrp ?: 0.0),
            discountPercent = discountPercent,
            gstRate = gstPercent.toDouble(),
            isTaxInclusive = isTaxInclusive ?: matched?.isTaxInclusive ?: false,
            batchNo = batch.trim(),
            godownId = godownId,
            godownName = godownName,
            allocationsJson = allocationsJson,
            orderedQty = orderedQty,
            receivedQty = receivedQty
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditSaleItemBottomSheet(
    editingItem: SaleLineItem?,
    onDismiss: () -> Unit,
    onSave: (SaleLineItem) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(editingItem?.id) { mutableStateOf(editingItem?.name ?: "") }
    var hsn by remember(editingItem?.id) { mutableStateOf(editingItem?.hsnCode ?: "33049193") }
    var batch by remember(editingItem?.id) { mutableStateOf(editingItem?.batch ?: "BX-101") }
    var qtyText by remember(editingItem?.id) { mutableStateOf((editingItem?.quantity ?: 1).toString()) }
    var unit by remember(editingItem?.id) { mutableStateOf(editingItem?.unit ?: "pcs") }
    var rateText by remember(editingItem?.id) {
        mutableStateOf(if (editingItem != null) editingItem.rate.toInt().toString() else "")
    }
    var discText by remember(editingItem?.id) {
        val pct = editingItem?.discountPercent ?: 0.0
        mutableStateOf(
            if (editingItem != null && pct > 0.009) {
                if (pct % 1.0 == 0.0) pct.toInt().toString() else String.format(Locale.US, "%.1f", pct)
            } else {
                ""
            }
        )
    }
    var gstRate by remember(editingItem?.id) { mutableStateOf(editingItem?.gstPercent ?: 18) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        val sheetScrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .mouseVerticalDragScroll(sheetScrollState)
                .verticalScroll(sheetScrollState)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingItem == null) "Add Invoice Item" else "Edit Invoice Item",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = SlateMuted)
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Item / Product Name *") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = hsn,
                    onValueChange = { hsn = it },
                    label = { Text("HSN Code") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = batch,
                    onValueChange = { batch = it },
                    label = { Text("Batch No.") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it },
                    label = { Text("Qty *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = rateText,
                    onValueChange = { rateText = it },
                    label = { Text("Rate (₹) *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = discText,
                    onValueChange = { discText = it },
                    label = { Text("Disc %") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            Text("GST Rate", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0, 5, 12, 18, 28).forEach { r ->
                    FilterChip(
                        selected = gstRate == r,
                        onClick = { gstRate = r },
                        label = { Text("$r%") }
                    )
                }
            }

            val parsedQty = (qtyText.toIntOrNull() ?: 1).coerceAtLeast(1)
            val parsedRate = rateText.toDoubleOrNull() ?: 0.0
            val parsedDisc = (discText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 99.0)

            Button(
                onClick = {
                    onSave(
                        SaleLineItem(
                            id = editingItem?.id ?: System.currentTimeMillis(),
                            name = name.trim(),
                            hsnCode = hsn.trim().ifBlank { "3304" },
                            batch = batch.trim().ifBlank { "BX-101" },
                            quantity = parsedQty,
                            unit = unit.trim().ifBlank { "pcs" },
                            rate = parsedRate,
                            discountPercent = parsedDisc,
                            gstPercent = gstRate
                        )
                    )
                },
                enabled = name.isNotBlank() && parsedRate > 0.0,
                colors = ButtonDefaults.buttonColors(containerColor = Primary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text(
                    text = if (editingItem == null) "Add Item to Invoice" else "Update Item",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickStockPickerBottomSheet(
    stockItems: List<StockItemEntity>,
    isPurchase: Boolean = false,
    onDismiss: () -> Unit,
    onPickStockItem: (StockItemEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pickerQuery by remember { mutableStateOf("") }
    val cleanItems = remember(stockItems, pickerQuery) {
        val deduped = ItemEntryFormLogic.deduplicateCatalogItems(stockItems)
        if (pickerQuery.isBlank()) {
            deduped
        } else {
            ItemEntryFormLogic.searchCatalogItems(
                stockItems = deduped,
                query = pickerQuery
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, tint = Secondary)
                    Column {
                        Text("Quick Pick from Stock", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("${cleanItems.size} items available • Tap SKU to select", fontSize = 12.sp, color = SlateMuted)
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = SlateMuted)
                }
            }

            OutlinedTextField(
                value = pickerQuery,
                onValueChange = { pickerQuery = it },
                placeholder = { Text("Search name, SKU or barcode...", fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp, max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(cleanItems, key = { it.id }) { item ->
                    val displayPrice = ItemEntryFormLogic.relevantDisplayPrice(item, isPurchase)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SurfaceContainerLow,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onPickStockItem(item) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "HSN: ${item.hsnCode} • ${item.gstRate}% GST • ${item.quantity} ${item.unit}",
                                    fontSize = 12.sp,
                                    color = SlateMuted
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = formatInr(displayPrice),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Primary
                                )
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Secondary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Add",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PartyPickerBottomSheet(
    parties: List<PartyEntity>,
    partyGroups: List<PartyGroupEntity> = emptyList(),
    selectedPartyId: Long?,
    selectedPartyGroup: String = com.example.util.ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL,
    onSelectPartyGroup: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onSelectParty: (PartyEntity) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        val sheetScrollState = rememberScrollState()
        var groupMenuExpanded by remember { mutableStateOf(false) }
        val selectableGroups = remember(partyGroups) {
            partyGroups.asSequence()
                .filter { it.isActive && !it.isDeleted && it.name.isNotBlank() }
                .map { it.name.trim() }
                .distinctBy { it.lowercase(Locale.ROOT) }
                .sortedWith(String.CASE_INSENSITIVE_ORDER)
                .toList()
        }
        val normalizedSelectedGroup = if (com.example.util.ItemDisplaySanitizer.isAllPartyGroups(selectedPartyGroup)) {
            com.example.util.ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL
        } else {
            selectedPartyGroup
        }
        LaunchedEffect(selectableGroups, normalizedSelectedGroup) {
            if (!com.example.util.ItemDisplaySanitizer.isAllPartyGroups(normalizedSelectedGroup) &&
                selectableGroups.none { it.equals(normalizedSelectedGroup, ignoreCase = true) }
            ) {
                onSelectPartyGroup(com.example.util.ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL)
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .mouseVerticalDragScroll(sheetScrollState)
                .verticalScroll(sheetScrollState)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Select Customer / Party", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = SlateMuted)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Party Group", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SlateMuted)
                Box {
                    Surface(
                        onClick = { groupMenuExpanded = true },
                        shape = RoundedCornerShape(8.dp),
                        color = SurfaceContainer,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.testTag("purchase_party_group_selector")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(normalizedSelectedGroup, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Icon(Icons.Rounded.ExpandMore, contentDescription = "Select party group", modifier = Modifier.size(16.dp))
                        }
                    }
                    DropdownMenu(expanded = groupMenuExpanded, onDismissRequest = { groupMenuExpanded = false }) {
                        (listOf(com.example.util.ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL) + selectableGroups).forEach { group ->
                            DropdownMenuItem(text = { Text(group) }, onClick = {
                                onSelectPartyGroup(group)
                                groupMenuExpanded = false
                            })
                        }
                    }
                }
            }

            var pickerQuery by remember { mutableStateOf("") }
            OutlinedTextField(
                value = pickerQuery,
                onValueChange = { pickerQuery = it },
                placeholder = { Text("Search party name, phone, address, GSTIN...") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            val filteredParties = remember(parties, pickerQuery, normalizedSelectedGroup) {
                val q = pickerQuery.trim()
                parties.filter { party ->
                    (com.example.util.ItemDisplaySanitizer.isAllPartyGroups(normalizedSelectedGroup) ||
                        party.partyGroup.equals(normalizedSelectedGroup, ignoreCase = true)) &&
                        (q.isEmpty() ||
                        party.name.contains(q, ignoreCase = true) ||
                            party.billingAddress.contains(q, ignoreCase = true) ||
                            party.area.contains(q, ignoreCase = true) ||
                            party.phone.contains(q, ignoreCase = true) ||
                            party.gstin.contains(q, ignoreCase = true))
                }
            }

            filteredParties.forEach { party ->
                val isSelected = party.id == selectedPartyId
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) SurfaceContainer else SurfaceContainerLow,
                    border = BorderStroke(1.dp, if (isSelected) Secondary else SlateBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectParty(party) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = party.name,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val addrText = party.billingAddress.ifBlank { party.area }
                            val subMeta = listOfNotNull(
                                addrText.takeIf { it.isNotBlank() },
                                party.partyGroup.takeIf { it.isNotBlank() },
                                party.gstin.takeIf { it.isNotBlank() }?.let { "GSTIN: $it" }
                            ).joinToString(" • ")
                            if (subMeta.isNotBlank()) {
                                Text(
                                    text = subMeta,
                                    fontSize = 12.sp,
                                    color = SlateMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(
                            text = formatInr(party.balance),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = ReceivableText
                        )
                    }
                }
            }
        }
    }
}
