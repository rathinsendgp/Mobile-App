package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.ui.components.BuildXTopBar
import com.example.ui.components.SyncStatusBadge
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.Primary
import com.example.ui.theme.Surface as PageSurface
import java.util.Locale

@Composable
fun ExpensesScreen(
    vouchers: List<VoucherEntity>,
    dedicatedExpenses: List<com.example.data.ExpenseEntity> = emptyList(),
    canEdit: Boolean = true,
    onBack: () -> Unit,
    onSaveExpense: (existing: VoucherEntity?, category: String, amount: Double, mode: String, notes: String) -> Unit,
    onDeleteExpense: (VoucherEntity) -> Unit
) {
    BackHandler(onBack = onBack)

    var searchQuery by remember { mutableStateOf("") }
    var selectedModeFilter by remember { mutableStateOf("ALL") }
    var editingExpense by remember { mutableStateOf<VoucherEntity?>(null) }
    var showAddEditDialog by remember { mutableStateOf(false) }
    var deletingExpense by remember { mutableStateOf<VoucherEntity?>(null) }

    val expenseVouchers = remember(vouchers, dedicatedExpenses) {
        val legacy = vouchers.filter {
            !it.isDeleted &&
                !it.status.equals("CANCELLED", ignoreCase = true) &&
                it.voucherType == VoucherType.PAY_OUT &&
                (it.note.startsWith("[EXPENSE]", ignoreCase = true) ||
                    it.partyName.startsWith("EXPENSE:", ignoreCase = true))
        }
        val dedicatedAsDisplay = dedicatedExpenses
            .filter { !it.isDeleted }
            .map { exp ->
                VoucherEntity(
                    id = -exp.id, // negative ID distinguishes dedicated ExpenseEntity rows
                    companyId = exp.companyId,
                    partyName = "EXPENSE: ${exp.category}",
                    voucherType = VoucherType.PAY_OUT,
                    voucherNumber = exp.voucherNo,
                    officialDocNo = exp.voucherNo,
                    amount = exp.amount,
                    dateLabel = exp.isoDate,
                    isoDate = exp.isoDate,
                    status = "PAID",
                    note = "[EXPENSE] ${exp.category}${if (exp.notes.isNotBlank()) " — ${exp.notes}" else ""}",
                    paymentMode = exp.paymentMode,
                    serverId = exp.serverId,
                    syncStatus = exp.syncStatus
                )
            }
        (dedicatedAsDisplay + legacy).sortedByDescending { it.isoDate.ifBlank { it.dateLabel } }
    }

    val filteredExpenses = remember(expenseVouchers, searchQuery, selectedModeFilter) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        expenseVouchers.filter { v ->
            val modeOk = selectedModeFilter == "ALL" || v.paymentMode.equals(selectedModeFilter, ignoreCase = true)
            if (!modeOk) return@filter false
            if (q.isEmpty()) return@filter true
            v.partyName.lowercase(Locale.getDefault()).contains(q) ||
                v.note.lowercase(Locale.getDefault()).contains(q) ||
                (v.officialDocNo ?: v.voucherNumber).lowercase(Locale.getDefault()).contains(q)
        }
    }

    val totalExpenseAmount = remember(filteredExpenses) { filteredExpenses.sumOf { it.amount } }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PageSurface)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            BuildXTopBar(
                title = "Business Expenses",
                subtitle = "Operating Expenses & Petty Cash",
                badgeText = "${expenseVouchers.size} ENTRIES",
                onBack = onBack
            )

            // Summary + Filter Header
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "TOTAL EXPENSES",
                                fontFamily = InterFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF64748B)
                            )
                            Text(
                                text = "₹${String.format(Locale.US, "%,.2f", totalExpenseAmount)}",
                                fontFamily = InterFontFamily,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )
                        }
                        if (canEdit) {
                            Button(
                                onClick = {
                                    editingExpense = null
                                    showAddEditDialog = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Primary),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Expense", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Search category, note or voucher no...", fontSize = 13.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("ALL", "CASH", "UPI", "BANK").forEach { mode ->
                            FilterChip(
                                selected = selectedModeFilter == mode,
                                onClick = { selectedModeFilter = mode },
                                label = { Text(mode, fontSize = 11.sp, fontFamily = InterFontFamily) }
                            )
                        }
                    }
                }
            }

            if (filteredExpenses.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(44.dp))
                        Text("No expenses recorded yet", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold, color = Color(0xFF475569))
                        Text("Tap + Add Expense to record rent, utilities, fuel or staff costs.", fontFamily = InterFontFamily, fontSize = 12.sp, color = Color(0xFF64748B))
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredExpenses, key = { it.id }) { exp ->
                        val cleanCategory = exp.partyName
                            .removePrefix("EXPENSE:")
                            .removePrefix("Expense:")
                            .trim()
                            .ifBlank { "General Expense" }
                        val cleanNote = exp.note
                            .removePrefix("[EXPENSE]")
                            .trim()

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = cleanCategory,
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = Color(0xFF0F172A)
                                        )
                                        SyncStatusBadge(exp.syncStatus)
                                    }
                                    Text(
                                        text = "${exp.officialDocNo ?: exp.voucherNumber} • ${exp.dateLabel} • ${exp.paymentMode.ifBlank { "CASH" }}",
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.sp,
                                        color = Color(0xFF64748B)
                                    )
                                    if (cleanNote.isNotBlank()) {
                                        Text(
                                            text = cleanNote,
                                            fontFamily = InterFontFamily,
                                            fontSize = 12.sp,
                                            color = Color(0xFF475569)
                                        )
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "₹${String.format(Locale.US, "%,.2f", exp.amount)}",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = Color(0xFFB91C1C)
                                    )
                                    if (canEdit) {
                                        Row {
                                            IconButton(
                                                onClick = {
                                                    editingExpense = exp
                                                    showAddEditDialog = true
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = Color(0xFF475569), modifier = Modifier.size(16.dp))
                                            }
                                            IconButton(
                                                onClick = { deletingExpense = exp },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = Color(0xFFDC2626), modifier = Modifier.size(16.dp))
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
    }

    if (showAddEditDialog) {
        val current = editingExpense
        var category by remember(current) {
            mutableStateOf(
                current?.partyName?.removePrefix("EXPENSE:")?.removePrefix("Expense:")?.trim()?.ifBlank { "Office Expense" }
                    ?: "Office Expense"
            )
        }
        var amountText by remember(current) {
            mutableStateOf(if (current != null) String.format(Locale.US, "%.2f", current.amount) else "")
        }
        var mode by remember(current) { mutableStateOf(current?.paymentMode?.ifBlank { "CASH" } ?: "CASH") }
        var notes by remember(current) {
            mutableStateOf(current?.note?.removePrefix("[EXPENSE]")?.trim() ?: "")
        }
        var errorText by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showAddEditDialog = false },
            title = {
                Text(
                    if (current == null) "Record Business Expense" else "Edit Business Expense",
                    fontWeight = FontWeight.Bold,
                    fontFamily = InterFontFamily
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it; errorText = null },
                        label = { Text("Category (e.g. Rent, Electricity, Fuel)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it; errorText = null },
                        label = { Text("Amount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("CASH", "UPI", "BANK").forEach { m ->
                            FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m) })
                        }
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes / Bill Ref (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (errorText != null) {
                        Text(errorText!!, color = Color(0xFFDC2626), fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = amountText.trim().toDoubleOrNull() ?: 0.0
                        if (category.trim().isEmpty()) {
                            errorText = "Enter an expense category."
                            return@Button
                        }
                        if (amt <= 0.0) {
                            errorText = "Enter an amount greater than 0."
                            return@Button
                        }
                        onSaveExpense(current, category.trim(), amt, mode, notes.trim())
                        showAddEditDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Primary)
                ) {
                    Text(if (current == null) "Save Expense" else "Update Expense")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddEditDialog = false }) { Text("Cancel") }
            }
        )
    }

    deletingExpense?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingExpense = null },
            title = { Text("Delete Expense?", fontWeight = FontWeight.Bold) },
            text = { Text("Delete ${target.officialDocNo ?: target.voucherNumber} (₹${String.format(Locale.US, "%,.2f", target.amount)})? This reverses its accounting journal and syncs the deletion.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteExpense(target)
                        deletingExpense = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingExpense = null }) { Text("Cancel") }
            }
        )
    }
}
