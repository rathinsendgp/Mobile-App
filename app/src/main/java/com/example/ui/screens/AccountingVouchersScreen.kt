package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BankAccountEntity
import com.example.data.ContraVoucherEntity
import com.example.data.ExpenseEntity
import com.example.data.IncomeEntity
import com.example.data.ManualJournalEntity
import com.example.ui.theme.Error
import com.example.ui.theme.Primary
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface as PageSurface
import com.example.util.WindowsExcelExporter
import java.util.Locale

@Composable
fun AccountingVouchersScreen(
    companyName: String,
    contraVouchers: List<ContraVoucherEntity>,
    manualJournals: List<ManualJournalEntity>,
    expenses: List<ExpenseEntity>,
    incomes: List<IncomeEntity>,
    bankAccounts: List<BankAccountEntity>,
    onSaveContra: (fromAccount: String, toAccount: String, amount: Double, narration: String) -> Unit,
    onDeleteContra: (ContraVoucherEntity) -> Unit,
    onSaveManualJournal: (narration: String, lines: List<Triple<String, String, Pair<Double, Double>>>) -> Unit,
    onDeleteManualJournal: (ManualJournalEntity) -> Unit,
    onSaveExpense: (category: String, amount: Double, paymentMode: String, notes: String) -> Unit,
    onDeleteExpense: (ExpenseEntity) -> Unit,
    onSaveIncome: (category: String, amount: Double, paymentMode: String, notes: String) -> Unit,
    onDeleteIncome: (IncomeEntity) -> Unit,
    onSaveBankAccount: (holder: String, bankName: String, accNo: String, ifsc: String, openingBal: Double) -> Unit,
    onDeleteBankAccount: (BankAccountEntity) -> Unit,
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val tabs = listOf("Contra", "Journal", "Expenses", "Other Income", "Bank Accounts")
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageSurface)
    ) {
        Surface(
            color = Color.White,
            border = BorderStroke(0.5.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Primary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Accounting & Banking", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Primary)
                        Text("$companyName • Contra, Journal, Income, Expense & Bank Sync", fontSize = 12.sp, color = SlateMuted)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tabs.forEachIndexed { idx, title ->
                        FilterChip(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            label = { Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag("acct_tab_$idx")
                        )
                    }
                }
            }
        }

        when (selectedTab) {
            0 -> ContraTab(companyName, contraVouchers, onSaveContra, onDeleteContra, onShowFeedback)
            1 -> ManualJournalTab(companyName, manualJournals, onSaveManualJournal, onDeleteManualJournal, onShowFeedback)
            2 -> ExpenseIncomeTab(
                companyName = companyName,
                label = "Expense",
                itemsList = expenses.map { Triple(it.id, "${it.category} • ${it.paymentMode} • ${it.isoDate}", it.amount to it.voucherNo) },
                onSave = { cat, amt, mode, note -> onSaveExpense(cat, amt, mode, note) },
                onDeleteById = { id -> expenses.firstOrNull { it.id == id }?.let(onDeleteExpense) },
                onShowFeedback = onShowFeedback
            )
            3 -> ExpenseIncomeTab(
                companyName = companyName,
                label = "Other Income",
                itemsList = incomes.map { Triple(it.id, "${it.category} • ${it.paymentMode} • ${it.isoDate}", it.amount to it.voucherNo) },
                onSave = { cat, amt, mode, note -> onSaveIncome(cat, amt, mode, note) },
                onDeleteById = { id -> incomes.firstOrNull { it.id == id }?.let(onDeleteIncome) },
                onShowFeedback = onShowFeedback
            )
            else -> BankAccountsTab(bankAccounts, onSaveBankAccount, onDeleteBankAccount, onShowFeedback)
        }
    }
}

@Composable
private fun ContraTab(
    companyName: String,
    list: List<ContraVoucherEntity>,
    onSave: (String, String, Double, String) -> Unit,
    onDelete: (ContraVoucherEntity) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var fromAcc by remember { mutableStateOf("Cash Account") }
    var toAcc by remember { mutableStateOf("Bank Account") }
    var amtText by remember { mutableStateOf("") }
    var narration by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(shape = RoundedCornerShape(12.dp), color = Color.White, border = BorderStroke(1.dp, SlateBorder)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("New Contra Transfer (Cash ↔ Bank)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Primary)
                    OutlinedTextField(value = fromAcc, onValueChange = { fromAcc = it }, label = { Text("From Account") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = toAcc, onValueChange = { toAcc = it }, label = { Text("To Account") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = amtText, onValueChange = { amtText = it }, label = { Text("Amount (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth().testTag("contra_amount_input"))
                    OutlinedTextField(value = narration, onValueChange = { narration = it }, label = { Text("Narration") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            val amt = amtText.toDoubleOrNull() ?: 0.0
                            if (amt <= 0.0 || fromAcc.trim().equals(toAcc.trim(), true)) {
                                onShowFeedback("Enter amount > 0 and distinct From/To accounts")
                            } else {
                                onSave(fromAcc, toAcc, amt, narration)
                                amtText = ""
                                narration = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Secondary),
                        modifier = Modifier.fillMaxWidth().testTag("contra_save_btn")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Contra Voucher")
                    }
                }
            }
        }
        items(list, key = { it.id }) { c ->
            val headers = listOf("Voucher #", "Date", "From Account", "To Account", "Amount (₹)", "Narration")
            val rows = listOf(listOf(c.voucherNo, c.isoDate, c.fromAccount, c.toAccount, String.format(Locale.US, "%.2f", c.amount), c.narration.ifBlank { "-" }))
            val kpis = listOf("Voucher" to c.voucherNo, "Transfer Amount" to "₹${String.format(Locale.US, "%.2f", c.amount)}")
            val safeFile = "Contra_${c.voucherNo}"
            Surface(shape = RoundedCornerShape(10.dp), color = Color.White, border = BorderStroke(1.dp, SlateBorder)) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text("${c.voucherNo} • ₹${String.format(Locale.US, "%.2f", c.amount)}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Primary)
                        Text("${c.fromAccount} → ${c.toAccount} • ${c.isoDate}", fontSize = 12.sp, color = SlateMuted)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                WindowsExcelExporter.saveWindowsReportPdfToDownloads(
                                    context = context, fileBaseName = safeFile, companyName = companyName,
                                    title = "Contra Voucher — ${c.voucherNo}", subtitle = "${c.fromAccount} → ${c.toAccount}",
                                    periodLabel = c.isoDate, fyLabel = "", kpiPairs = kpis, headers = headers, rows = rows,
                                    footerNote = "Generated by BUILDxGST Accounting"
                                ).onSuccess { onShowFeedback("Saved $it") }
                                    .onFailure { onShowFeedback("PDF export failed: ${it.message}") }
                            },
                            modifier = Modifier.size(36.dp).testTag("contra_pdf_${c.id}")
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Download Contra PDF", tint = Secondary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = {
                                WindowsExcelExporter.printWindowsReport(
                                    context = context, companyName = companyName,
                                    title = "Contra Voucher — ${c.voucherNo}", subtitle = "${c.fromAccount} → ${c.toAccount}",
                                    periodLabel = c.isoDate, fyLabel = "", kpiPairs = kpis, headers = headers, rows = rows,
                                    footerNote = "Generated by BUILDxGST Accounting"
                                ).onFailure { onShowFeedback("Print failed: ${it.message}") }
                            },
                            modifier = Modifier.size(36.dp).testTag("contra_print_${c.id}")
                        ) {
                            Icon(Icons.Rounded.Print, contentDescription = "Print Contra Voucher", tint = Primary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = {
                                WindowsExcelExporter.shareWindowsReportPdf(
                                    context = context, fileBaseName = safeFile, companyName = companyName,
                                    title = "Contra Voucher — ${c.voucherNo}", subtitle = "${c.fromAccount} → ${c.toAccount}",
                                    periodLabel = c.isoDate, fyLabel = "", kpiPairs = kpis, headers = headers, rows = rows,
                                    footerNote = "Generated by BUILDxGST Accounting"
                                ).onFailure { onShowFeedback("Share failed: ${it.message}") }
                            },
                            modifier = Modifier.size(36.dp).testTag("contra_share_${c.id}")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share Contra PDF", tint = Primary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = { onDelete(c) },
                            modifier = Modifier.size(36.dp).testTag("contra_delete_${c.id}")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = Error, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualJournalTab(
    companyName: String,
    list: List<ManualJournalEntity>,
    onSave: (String, List<Triple<String, String, Pair<Double, Double>>>) -> Unit,
    onDelete: (ManualJournalEntity) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var debitAcc by remember { mutableStateOf("Office Expense") }
    var creditAcc by remember { mutableStateOf("Cash Account") }
    var amtText by remember { mutableStateOf("") }
    var narration by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(shape = RoundedCornerShape(12.dp), color = Color.White, border = BorderStroke(1.dp, SlateBorder)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("New Balanced Manual Journal (Dr = Cr)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Primary)
                    OutlinedTextField(value = debitAcc, onValueChange = { debitAcc = it }, label = { Text("Debit Account (Dr)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = creditAcc, onValueChange = { creditAcc = it }, label = { Text("Credit Account (Cr)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = amtText, onValueChange = { amtText = it }, label = { Text("Balanced Amount (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth().testTag("journal_amount_input"))
                    OutlinedTextField(value = narration, onValueChange = { narration = it }, label = { Text("Narration") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            val amt = amtText.toDoubleOrNull() ?: 0.0
                            if (amt <= 0.0 || debitAcc.isBlank() || creditAcc.isBlank()) {
                                onShowFeedback("Enter valid Debit/Credit accounts and amount > 0")
                            } else {
                                onSave(
                                    narration.ifBlank { "Journal: $debitAcc / $creditAcc" },
                                    listOf(
                                        Triple(debitAcc.trim(), "EXPENSE", amt to 0.0),
                                        Triple(creditAcc.trim(), "ASSET", 0.0 to amt)
                                    )
                                )
                                amtText = ""
                                narration = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Secondary),
                        modifier = Modifier.fillMaxWidth().testTag("journal_save_btn")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Post Balanced Journal")
                    }
                }
            }
        }
        items(list, key = { it.id }) { mj ->
            val headers = listOf("Voucher #", "Date", "Narration", "Total Debit (₹)", "Total Credit (₹)")
            val rows = listOf(listOf(mj.voucherNo, mj.isoDate, mj.narration.ifBlank { "-" }, String.format(Locale.US, "%.2f", mj.totalDebit), String.format(Locale.US, "%.2f", mj.totalCredit)))
            val kpis = listOf("Journal Voucher" to mj.voucherNo, "Balanced Dr/Cr" to "₹${String.format(Locale.US, "%.2f", mj.totalDebit)}")
            val safeFile = "Journal_${mj.voucherNo}"
            Surface(shape = RoundedCornerShape(10.dp), color = Color.White, border = BorderStroke(1.dp, SlateBorder)) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text("${mj.voucherNo} • Dr/Cr ₹${String.format(Locale.US, "%.2f", mj.totalDebit)}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Primary)
                        Text("${mj.narration} • ${mj.isoDate}", fontSize = 12.sp, color = SlateMuted)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                WindowsExcelExporter.saveWindowsReportPdfToDownloads(
                                    context = context, fileBaseName = safeFile, companyName = companyName,
                                    title = "Manual Journal — ${mj.voucherNo}", subtitle = mj.narration,
                                    periodLabel = mj.isoDate, fyLabel = "", kpiPairs = kpis, headers = headers, rows = rows,
                                    footerNote = "Generated by BUILDxGST Double-Entry Journal"
                                ).onSuccess { onShowFeedback("Saved $it") }
                                    .onFailure { onShowFeedback("PDF export failed: ${it.message}") }
                            },
                            modifier = Modifier.size(36.dp).testTag("journal_pdf_${mj.id}")
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Download Journal PDF", tint = Secondary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = {
                                WindowsExcelExporter.printWindowsReport(
                                    context = context, companyName = companyName,
                                    title = "Manual Journal — ${mj.voucherNo}", subtitle = mj.narration,
                                    periodLabel = mj.isoDate, fyLabel = "", kpiPairs = kpis, headers = headers, rows = rows,
                                    footerNote = "Generated by BUILDxGST Double-Entry Journal"
                                ).onFailure { onShowFeedback("Print failed: ${it.message}") }
                            },
                            modifier = Modifier.size(36.dp).testTag("journal_print_${mj.id}")
                        ) {
                            Icon(Icons.Rounded.Print, contentDescription = "Print Journal Voucher", tint = Primary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = {
                                WindowsExcelExporter.shareWindowsReportPdf(
                                    context = context, fileBaseName = safeFile, companyName = companyName,
                                    title = "Manual Journal — ${mj.voucherNo}", subtitle = mj.narration,
                                    periodLabel = mj.isoDate, fyLabel = "", kpiPairs = kpis, headers = headers, rows = rows,
                                    footerNote = "Generated by BUILDxGST Double-Entry Journal"
                                ).onFailure { onShowFeedback("Share failed: ${it.message}") }
                            },
                            modifier = Modifier.size(36.dp).testTag("journal_share_${mj.id}")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share Journal PDF", tint = Primary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = { onDelete(mj) },
                            modifier = Modifier.size(36.dp).testTag("journal_delete_${mj.id}")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = Error, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpenseIncomeTab(
    companyName: String,
    label: String,
    itemsList: List<Triple<Long, String, Pair<Double, String>>>,
    onSave: (String, Double, String, String) -> Unit,
    onDeleteById: (Long) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var category by remember { mutableStateOf(if (label == "Expense") "Office Rent" else "Commission Received") }
    var amtText by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("CASH") }
    var notes by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(shape = RoundedCornerShape(12.dp), color = Color.White, border = BorderStroke(1.dp, SlateBorder)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Record $label", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Primary)
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = amtText, onValueChange = { amtText = it }, label = { Text("Amount (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = mode, onValueChange = { mode = it }, label = { Text("Payment Mode (CASH / BANK / UPI)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            val amt = amtText.toDoubleOrNull() ?: 0.0
                            if (amt <= 0.0 || category.isBlank()) {
                                onShowFeedback("Enter valid category and amount > 0")
                            } else {
                                onSave(category, amt, mode, notes)
                                amtText = ""
                                notes = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Secondary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save $label")
                    }
                }
            }
        }
        items(itemsList, key = { it.first }) { (id, title, amtDoc) ->
            val headers = listOf("Voucher #", "Type", "Category & Mode", "Amount (₹)")
            val rows = listOf(listOf(amtDoc.second, label, title, String.format(Locale.US, "%.2f", amtDoc.first)))
            val kpis = listOf("Voucher" to amtDoc.second, "$label Amount" to "₹${String.format(Locale.US, "%.2f", amtDoc.first)}")
            val safeFile = "${label.replace(" ", "_")}_${amtDoc.second}"
            Surface(shape = RoundedCornerShape(10.dp), color = Color.White, border = BorderStroke(1.dp, SlateBorder)) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text("${amtDoc.second} • ₹${String.format(Locale.US, "%.2f", amtDoc.first)}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Primary)
                        Text(title, fontSize = 12.sp, color = SlateMuted)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                WindowsExcelExporter.saveWindowsReportPdfToDownloads(
                                    context = context, fileBaseName = safeFile, companyName = companyName,
                                    title = "$label Voucher — ${amtDoc.second}", subtitle = title,
                                    periodLabel = "", fyLabel = "", kpiPairs = kpis, headers = headers, rows = rows,
                                    footerNote = "Generated by BUILDxGST Accounting"
                                ).onSuccess { onShowFeedback("Saved $it") }
                                    .onFailure { onShowFeedback("PDF export failed: ${it.message}") }
                            },
                            modifier = Modifier.size(36.dp).testTag("acct_exp_inc_pdf_$id")
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = "Download $label PDF", tint = Secondary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = {
                                WindowsExcelExporter.printWindowsReport(
                                    context = context, companyName = companyName,
                                    title = "$label Voucher — ${amtDoc.second}", subtitle = title,
                                    periodLabel = "", fyLabel = "", kpiPairs = kpis, headers = headers, rows = rows,
                                    footerNote = "Generated by BUILDxGST Accounting"
                                ).onFailure { onShowFeedback("Print failed: ${it.message}") }
                            },
                            modifier = Modifier.size(36.dp).testTag("acct_exp_inc_print_$id")
                        ) {
                            Icon(Icons.Rounded.Print, contentDescription = "Print $label Voucher", tint = Primary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = {
                                WindowsExcelExporter.shareWindowsReportPdf(
                                    context = context, fileBaseName = safeFile, companyName = companyName,
                                    title = "$label Voucher — ${amtDoc.second}", subtitle = title,
                                    periodLabel = "", fyLabel = "", kpiPairs = kpis, headers = headers, rows = rows,
                                    footerNote = "Generated by BUILDxGST Accounting"
                                ).onFailure { onShowFeedback("Share failed: ${it.message}") }
                            },
                            modifier = Modifier.size(36.dp).testTag("acct_exp_inc_share_$id")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share $label PDF", tint = Primary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(
                            onClick = { onDeleteById(id) },
                            modifier = Modifier.size(36.dp).testTag("acct_exp_inc_delete_$id")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = Error, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BankAccountsTab(
    list: List<BankAccountEntity>,
    onSave: (String, String, String, String, Double) -> Unit,
    onDelete: (BankAccountEntity) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    var holder by remember { mutableStateOf("") }
    var bankName by remember { mutableStateOf("") }
    var accNo by remember { mutableStateOf("") }
    var ifsc by remember { mutableStateOf("") }
    var openBalText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().navigationBarsPadding(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(shape = RoundedCornerShape(12.dp), color = Color.White, border = BorderStroke(1.dp, SlateBorder)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Add / Sync Bank Account", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Primary)
                    OutlinedTextField(value = bankName, onValueChange = { bankName = it }, label = { Text("Bank Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = holder, onValueChange = { holder = it }, label = { Text("Account Holder Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = accNo, onValueChange = { accNo = it }, label = { Text("Account Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = ifsc, onValueChange = { ifsc = it }, label = { Text("IFSC Code") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = openBalText, onValueChange = { openBalText = it }, label = { Text("Opening Balance (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = {
                            if (bankName.isBlank() && holder.isBlank()) {
                                onShowFeedback("Enter Bank Name or Holder Name")
                            } else {
                                onSave(holder.ifBlank { bankName }, bankName.ifBlank { holder }, accNo, ifsc, openBalText.toDoubleOrNull() ?: 0.0)
                                holder = ""; bankName = ""; accNo = ""; ifsc = ""; openBalText = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Secondary),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Bank Account")
                    }
                }
            }
        }
        items(list, key = { it.id }) { b ->
            Surface(shape = RoundedCornerShape(10.dp), color = Color.White, border = BorderStroke(1.dp, SlateBorder)) {
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${b.bankName} • ₹${String.format(Locale.US, "%.2f", b.openingBalance)}", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Primary)
                        Text("${b.accountHolderName} • ${b.accountNumber} (${b.ifscCode})", fontSize = 12.sp, color = SlateMuted)
                    }
                    IconButton(onClick = { onDelete(b) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = Error)
                    }
                }
            }
        }
    }
}
