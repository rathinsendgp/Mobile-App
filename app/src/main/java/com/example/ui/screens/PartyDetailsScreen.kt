package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContactPage
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ManageSearch
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SouthWest
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.BankAccountEntity
import com.example.data.FirmSettingsEntity
import com.example.data.PartyEntity
import com.example.data.PartyType
import com.example.data.StockItemEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherLineItemEntity
import com.example.data.VoucherType
import com.example.ui.components.BuildXTopBar
import com.example.ui.components.BuildXTopBarIconButton
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.Error
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.Outline
import com.example.ui.theme.PayableBadgeBg
import com.example.ui.theme.PayableBg
import com.example.ui.theme.PayableSubText
import com.example.ui.theme.PayableText
import com.example.ui.theme.Primary
import com.example.ui.theme.ReceivableBadgeBg
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableDot
import com.example.ui.theme.ReceivableSubText
import com.example.ui.theme.ReceivableText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.Surface
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceContainerHigh
import com.example.ui.theme.SurfaceContainerLow
import com.example.util.InvoicePdfPrinter
import com.example.util.WindowsExcelExporter
import com.example.util.WindowsPrintCatalog
import com.example.util.WindowsPrintSettings
import com.example.viewmodel.CompanyProfile
import com.example.viewmodel.formatInr
import java.util.Locale

@Composable
fun PartyDetailsScreen(
    party: PartyEntity,
    vouchers: List<VoucherEntity>,
    companyProfile: CompanyProfile? = null,
    primaryBank: BankAccountEntity? = null,
    firmSettings: FirmSettingsEntity? = null,
    voucherLineItems: List<VoucherLineItemEntity> = emptyList(),
    stockItems: List<StockItemEntity> = emptyList(),
    onBack: () -> Unit,
    onEditParty: () -> Unit,
    onSaleTransactionClick: (VoucherEntity) -> Unit,
    onPaymentTransactionClick: (VoucherEntity) -> Unit,
    onEWayBillClick: () -> Unit = {},
    onTakePayment: (PartyEntity) -> Unit,
    onAddSale: (PartyEntity) -> Unit,
    onMarkSettled: (PartyEntity) -> Unit,
    onDeleteParty: ((PartyEntity) -> Unit)? = null,
    onDeleteVoucher: ((VoucherEntity) -> Unit)? = null,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedTypeFilter by remember { mutableStateOf("ALL") }
    var filterMenuExpanded by remember { mutableStateOf(false) }
    var deletingVoucher by remember { mutableStateOf<VoucherEntity?>(null) }

    val lineItemsByVoucherId = remember(voucherLineItems) { voucherLineItems.groupBy { it.voucherId } }
    val resolvedCompanyName = companyProfile?.name?.takeIf { it.isNotBlank() } ?: "BUILDxGST Enterprise"
    val resolvedCompanyGstin = companyProfile?.gstin.orEmpty()
    val partyPdfMeta = remember(companyProfile, party) {
        val companyAddr = listOfNotNull(
            companyProfile?.fullAddress?.takeIf { it.isNotBlank() },
            companyProfile?.city?.takeIf { it.isNotBlank() },
            companyProfile?.pincode?.takeIf { it.isNotBlank() }
        ).joinToString(", ")
        InvoicePdfPrinter.InvoicePartyMeta(
            companyAddress = companyAddr,
            companyPhone = companyProfile?.phone.orEmpty(),
            companyEmail = companyProfile?.email.orEmpty(),
            companyPan = companyProfile?.pan.orEmpty(),
            companyState = companyProfile?.state.orEmpty(),
            partyAddress = party.billingAddress.ifBlank { party.area },
            partyPhone = party.phone,
            partyState = party.state,
            logoUri = companyProfile?.logoUri.orEmpty(),
            signatureUri = companyProfile?.signatureUri.orEmpty()
        )
    }

    fun buildWindowsStatementDoc(): com.example.util.reports.PartyStatementReportDoc {
        val fakeState = com.example.viewmodel.BuildXUiState(
            activeCompany = companyProfile ?: CompanyProfile(
                id = 0,
                name = resolvedCompanyName,
                email = "",
                phone = ""
            ),
            parties = listOf(party),
            vouchers = vouchers
        )
        return com.example.util.reports.PartyReportPdfBuilder.buildPartyStatementDoc(
            uiState = fakeState,
            filter = com.example.ui.screens.reports.ReportFilterState(
                periodPreset = "All Time",
                partyName = party.name
            )
        )
    }
    var headerMenuExpanded by remember { mutableStateOf(false) }

    val filteredVouchers = remember(vouchers, searchQuery, selectedTypeFilter) {
        val q = searchQuery.trim()
        vouchers.filter { v ->
            val matchesType = selectedTypeFilter == "ALL" || v.voucherType == selectedTypeFilter
            val matchesQuery = q.isEmpty() ||
                v.voucherNumber.contains(q, ignoreCase = true) ||
                v.note.contains(q, ignoreCase = true) ||
                v.status.contains(q, ignoreCase = true) ||
                v.voucherType.contains(q, ignoreCase = true)
            matchesType && matchesQuery
        }
    }

    fun shareText(subject: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, subject))
        }.onFailure {
            onShowFeedback(subject)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Surface)
            .imePadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Unified Deep Navy Top Bar
            BuildXTopBar(
                title = "Party Details",
                subtitle = if (party.type == PartyType.PAYABLE) "Supplier Ledger" else "Customer Ledger",
                onBack = onBack,
                backTestTag = "party_details_back_button",
                trailingContent = {
                    BuildXTopBarIconButton(
                        icon = Icons.Rounded.Edit,
                        contentDescription = "Edit Party Details",
                        onClick = onEditParty,
                        testTag = "party_details_edit_button"
                    )
                    Box {
                        BuildXTopBarIconButton(
                            icon = Icons.Rounded.MoreVert,
                            contentDescription = "More Options",
                            onClick = { headerMenuExpanded = true }
                        )
                        var showDeletePartyConfirm by remember { mutableStateOf(false) }
                        if (showDeletePartyConfirm && onDeleteParty != null) {
                            AlertDialog(
                                onDismissRequest = { showDeletePartyConfirm = false },
                                title = { Text("Delete Party?", fontWeight = FontWeight.Bold) },
                                text = { Text("Delete ${party.name}? If this party has linked vouchers on the Windows Host, deletion will be safely blocked.") },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            showDeletePartyConfirm = false
                                            onDeleteParty(party)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                                    ) { Text("Delete") }
                                },
                                dismissButton = {
                                    TextButton(onClick = { showDeletePartyConfirm = false }) { Text("Cancel") }
                                }
                            )
                        }
                        DropdownMenu(
                            expanded = headerMenuExpanded,
                            onDismissRequest = { headerMenuExpanded = false }
                        ) {
                                if (party.balance > 0.0) {
                                    DropdownMenuItem(
                                        text = { Text("Mark as Settled") },
                                        onClick = {
                                            headerMenuExpanded = false
                                            onMarkSettled(party)
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Download Ledger PDF") },
                                    onClick = {
                                        headerMenuExpanded = false
                                        val doc = buildWindowsStatementDoc()
                                        com.example.util.reports.TransactionReportPdfEngine.saveDocumentToDownloads(
                                            context = context,
                                            document = doc
                                        ).onSuccess { path ->
                                            onShowFeedback("Downloaded Party Statement PDF: $path")
                                        }.onFailure { err ->
                                            onShowFeedback("Ledger PDF failed: ${err.message ?: "Unavailable"}")
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Print Ledger Statement") },
                                    onClick = {
                                        headerMenuExpanded = false
                                        val doc = buildWindowsStatementDoc()
                                        com.example.util.reports.TransactionReportPdfEngine.printDocument(
                                            context = context,
                                            document = doc
                                        ).onSuccess {
                                            onShowFeedback("Opened print preview for ${party.name} statement")
                                        }.onFailure { err ->
                                            onShowFeedback("Print failed: ${err.message ?: "Unavailable"}")
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("WhatsApp Ledger PDF") },
                                    onClick = {
                                        headerMenuExpanded = false
                                        val doc = buildWindowsStatementDoc()
                                        val phone = com.example.util.WhatsAppShareHelper.resolvePartyPhone(party)
                                        com.example.util.reports.TransactionReportPdfEngine.shareDocumentPdfOnWhatsApp(
                                            context = context,
                                            document = doc,
                                            recipientPhone = phone,
                                            extraCaption = "Party Statement — ${party.name}\nCurrent Balance: ${formatInr(party.balance)}\n— $resolvedCompanyName"
                                        ).onFailure { err ->
                                            onShowFeedback("WhatsApp ledger share failed: ${err.message ?: "Unavailable"}")
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Share Ledger PDF") },
                                    onClick = {
                                        headerMenuExpanded = false
                                        val doc = buildWindowsStatementDoc()
                                        com.example.util.reports.TransactionReportPdfEngine.shareDocumentPdf(
                                            context = context,
                                            document = doc,
                                            extraCaption = "Party Statement — ${party.name}\nCurrent Balance: ${formatInr(party.balance)}\n— $resolvedCompanyName"
                                        ).onFailure { err ->
                                            onShowFeedback("Ledger share failed: ${err.message ?: "Unavailable"}")
                                        }
                                    }
                                )
                                if (onDeleteParty != null) {
                                    DropdownMenuItem(
                                        text = { Text("Delete Party", color = Color(0xFFDC2626)) },
                                        onClick = {
                                            headerMenuExpanded = false
                                            showDeletePartyConfirm = true
                                        }
                                    )
                                }
                            }
                        }
                    }
            )

            // Scrollable Body
            val listState = rememberLazyListState()
            val bottomNavInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .mouseVerticalDragScroll(listState)
                    .lazyColumnScrollbar(listState)
                    .testTag("party_details_list"),
                horizontalAlignment = Alignment.CenterHorizontally,
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = 148.dp + bottomNavInset
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                    // Party Profile & Balance Card
                    item {
                        PartySummaryCard(
                            party = party,
                            onPhoneClick = { phone ->
                                val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                                runCatching { context.startActivity(dialIntent) }
                                    .onFailure { onShowFeedback("Call $phone") }
                            },
                            onSendReminder = {
                                val msg = "Payment Reminder from $resolvedCompanyName:\nHi ${party.name}, your current pending balance is ${formatInr(party.balance)}. Please find your statement PDF attached."
                                val doc = buildWindowsStatementDoc()
                                val phone = com.example.util.WhatsAppShareHelper.resolvePartyPhone(party)
                                com.example.util.reports.TransactionReportPdfEngine.shareDocumentPdfOnWhatsApp(
                                    context = context,
                                    document = doc,
                                    recipientPhone = phone,
                                    extraCaption = msg
                                ).onFailure {
                                    shareText("Payment Reminder - ${party.name}", msg)
                                }
                            },
                            onAskPartyDetails = {
                                val msg = "Hi ${party.name}, please share your updated GSTIN, billing address, and contact number for GST invoicing."
                                shareText("Request Party Details", msg)
                                onShowFeedback("Details request ready to send to ${party.name}")
                            }
                        )
                    }

                    // Search + Filter Row
                    item {
                        Row(
                            modifier = Modifier
                                .widthIn(max = 600.dp)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, SlateBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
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
                                        tint = Secondary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Box(modifier = Modifier.weight(1f)) {
                                        if (searchQuery.isEmpty()) {
                                            Text(
                                                text = "Search Transactions...",
                                                fontSize = 14.sp,
                                                color = Outline
                                            )
                                        }
                                        BasicTextField(
                                            value = searchQuery,
                                            onValueChange = { searchQuery = it },
                                            singleLine = true,
                                            cursorBrush = SolidColor(Secondary),
                                            textStyle = TextStyle(
                                                fontFamily = InterFontFamily,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("party_tx_search_input")
                                        )
                                    }
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(
                                            onClick = { searchQuery = "" },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Clear",
                                                tint = Outline,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Box {
                                Surface(
                                    onClick = { filterMenuExpanded = true },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selectedTypeFilter == "ALL") Color.White else SurfaceContainerLow,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selectedTypeFilter == "ALL") SlateBorder else Secondary
                                    ),
                                    modifier = Modifier
                                        .size(44.dp)
                                        .testTag("party_tx_filter_button")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Tune,
                                            contentDescription = "Filter Transactions",
                                            tint = Secondary,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = filterMenuExpanded,
                                    onDismissRequest = { filterMenuExpanded = false }
                                ) {
                                    listOf(
                                        "ALL" to "All Transactions",
                                        VoucherType.SALE to "Sale Invoices",
                                        VoucherType.ESTIMATE to "Estimates",
                                        VoucherType.PAY_IN to "Payment-In",
                                        VoucherType.PURCHASE to "Purchase Bills",
                                        VoucherType.PAY_OUT to "Payment-Out"
                                    ).forEach { (key, label) ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = label,
                                                    fontWeight = if (selectedTypeFilter == key) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (selectedTypeFilter == key) Secondary else MaterialTheme.colorScheme.onSurface
                                                )
                                            },
                                            onClick = {
                                                selectedTypeFilter = key
                                                filterMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Count & Financial Year Row
                    item {
                        Row(
                            modifier = Modifier
                                .widthIn(max = 600.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${filteredVouchers.size} Recorded Transactions",
                                fontSize = 12.sp,
                                color = OnSurfaceVariant
                            )
                            Text(
                                text = "FY 2026-27",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Secondary
                            )
                        }
                    }

                    // Transaction Ledger List or Empty State
                    if (filteredVouchers.isEmpty()) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp, horizontal = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                        .background(SurfaceContainerHigh),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ManageSearch,
                                        contentDescription = null,
                                        tint = Primary,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Text(
                                    text = "No Transactions Found",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (searchQuery.isNotBlank() || selectedTypeFilter != "ALL") {
                                        "No invoices or payments match your current search query."
                                    } else {
                                        "Tap Take Payment or Add Sale below to record a transaction for ${party.name}."
                                    },
                                    fontSize = 12.sp,
                                    color = OnSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    } else {
                        items(filteredVouchers, key = { it.id }) { tx ->
                            val txLines = lineItemsByVoucherId[tx.id].orEmpty()
                            val txTitle = WindowsPrintCatalog.resolveDocSpec(tx.voucherType, tx.isBillOfSupply).defaultTitle
                            TransactionLedgerCard(
                                voucher = tx,
                                canDelete = onDeleteVoucher != null,
                                onCardClick = {
                                    when (tx.voucherType) {
                                        VoucherType.SALE,
                                        VoucherType.ESTIMATE,
                                        VoucherType.PROFORMA_INVOICE,
                                        VoucherType.SALE_ORDER,
                                        VoucherType.DELIVERY_CHALLAN,
                                        VoucherType.CREDIT_NOTE,
                                        VoucherType.PURCHASE,
                                        VoucherType.PURCHASE_ORDER,
                                        VoucherType.DEBIT_NOTE -> onSaleTransactionClick(tx)
                                        VoucherType.PAY_IN, VoucherType.PAY_OUT -> onPaymentTransactionClick(tx)
                                        VoucherType.E_WAY_BILL -> onEWayBillClick()
                                        else -> onPaymentTransactionClick(tx)
                                    }
                                },
                                onDownloadPdf = {
                                    InvoicePdfPrinter.savePdfToDownloads(
                                        context = context,
                                        companyName = resolvedCompanyName,
                                        companyGstin = resolvedCompanyGstin,
                                        docTitle = txTitle,
                                        voucher = tx,
                                        lineItems = txLines,
                                        primaryBank = primaryBank,
                                        meta = partyPdfMeta,
                                        printSettings = null,
                                        firmSettings = firmSettings,
                                        stockItems = stockItems
                                    ).onSuccess { fileName ->
                                        onShowFeedback("Downloaded PDF: $fileName")
                                    }.onFailure { err ->
                                        onShowFeedback("PDF download failed: ${err.message ?: "Unavailable"}")
                                    }
                                },
                                onPrint = {
                                    InvoicePdfPrinter.printVoucher(
                                        context = context,
                                        companyName = resolvedCompanyName,
                                        companyGstin = resolvedCompanyGstin,
                                        docTitle = txTitle,
                                        voucher = tx,
                                        lineItems = txLines,
                                        primaryBank = primaryBank,
                                        meta = partyPdfMeta,
                                        printSettings = null,
                                        firmSettings = firmSettings,
                                        stockItems = stockItems
                                    ).onSuccess {
                                        val displayNo = com.example.domain.DateAndSeriesUtils.resolveDisplayDocNo(tx)
                                        onShowFeedback("Opened print preview for $displayNo")
                                    }.onFailure { err ->
                                        onShowFeedback("Print failed: ${err.message ?: "Unavailable"}")
                                    }
                                },
                                onShare = {
                                    InvoicePdfPrinter.shareVoucherPdf(
                                        context = context,
                                        companyName = resolvedCompanyName,
                                        companyGstin = resolvedCompanyGstin,
                                        docTitle = txTitle,
                                        voucher = tx,
                                        lineItems = txLines,
                                        primaryBank = primaryBank,
                                        meta = partyPdfMeta,
                                        printSettings = null,
                                        firmSettings = firmSettings,
                                        stockItems = stockItems
                                    ).onFailure { err ->
                                        onShowFeedback("PDF share failed: ${err.message ?: "Unavailable"}")
                                    }
                                },
                                onWhatsAppPdf = {
                                    val phone = com.example.util.WhatsAppShareHelper.resolvePartyPhone(party)
                                    InvoicePdfPrinter.shareVoucherOnWhatsApp(
                                        context = context,
                                        companyName = resolvedCompanyName,
                                        companyGstin = resolvedCompanyGstin,
                                        docTitle = txTitle,
                                        voucher = tx,
                                        lineItems = txLines,
                                        recipientPhone = phone,
                                        primaryBank = primaryBank,
                                        meta = partyPdfMeta,
                                        printSettings = null,
                                        firmSettings = firmSettings,
                                        stockItems = stockItems
                                    ).onFailure { err ->
                                        onShowFeedback("WhatsApp share failed: ${err.message ?: "Unavailable"}")
                                    }
                                },
                                onDelete = { deletingVoucher = tx }
                            )
                        }
                    }
            }
        }

        deletingVoucher?.let { target ->
            val targetDocNo = com.example.domain.DateAndSeriesUtils.resolveDisplayDocNo(target)
            AlertDialog(
                onDismissRequest = { deletingVoucher = null },
                containerColor = Color.White,
                title = { Text("Delete $targetDocNo?", fontWeight = FontWeight.Bold) },
                text = { Text("Permanently delete $targetDocNo (${formatInr(target.amount)}) for ${party.name}?") },
                confirmButton = {
                    Button(
                        onClick = {
                            deletingVoucher = null
                            onDeleteVoucher?.invoke(target)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                    ) { Text("Delete") }
                },
                dismissButton = {
                    TextButton(onClick = { deletingVoucher = null }) { Text("Cancel") }
                }
            )
        }

        // Fixed Bottom Dual Action Bar (Take Payment + Add Sale) matching HTML
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = 0.94f),
                            Color.White
                        )
                    )
                )
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.White,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, SurfaceContainerLow),
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onTakePayment(party) },
                        colors = ButtonDefaults.buttonColors(containerColor = Secondary),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("party_details_take_payment_btn")
                    ) {
                        Icon(
                            imageVector = if (party.type == PartyType.PAYABLE) Icons.Rounded.NorthEast else Icons.Rounded.SouthWest,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (party.type == PartyType.PAYABLE) "Make Payment" else "Take Payment",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Button(
                        onClick = { onAddSale(party) },
                        colors = ButtonDefaults.buttonColors(containerColor = Error),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .testTag("party_details_add_sale_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddShoppingCart,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (party.type == PartyType.PAYABLE) "Add Purchase" else "Add Sale",
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PartySummaryCard(
    party: PartyEntity,
    onPhoneClick: (String) -> Unit,
    onSendReminder: () -> Unit,
    onAskPartyDetails: () -> Unit
) {
    val (dotColor, pillBg, pillBorder, pillIcon, pillLabel, pillTextColor) = when (party.type) {
        PartyType.PAYABLE -> PartySummaryStyle(
            dot = PayableSubText,
            pillBg = PayableBg,
            pillBorder = PayableBadgeBg,
            icon = Icons.Rounded.NorthEast,
            label = "Payable:",
            textColor = PayableText
        )
        PartyType.SETTLED -> PartySummaryStyle(
            dot = Outline,
            pillBg = SurfaceContainer,
            pillBorder = SurfaceContainerHigh,
            icon = Icons.Rounded.SouthWest,
            label = "Settled:",
            textColor = OnSurfaceVariant
        )
        else -> PartySummaryStyle(
            dot = ReceivableDot,
            pillBg = ReceivableBg,
            pillBorder = ReceivableBadgeBg.copy(alpha = 0.7f),
            icon = Icons.Rounded.SouthWest,
            label = "Receivable:",
            textColor = ReceivableText
        )
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                // Left column: Name, GSTIN, Phone
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Text(
                            text = party.name,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "GSTIN:",
                            fontSize = 12.sp,
                            color = OnSurfaceVariant
                        )
                        Text(
                            text = party.gstin.ifBlank { "UNREGISTERED" },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    val phoneDisplay = party.phone.ifBlank { "+91 98321 00234" }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onPhoneClick(phoneDisplay) }
                            .padding(vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = "Call party",
                            tint = Secondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = phoneDisplay,
                            fontSize = 12.sp,
                            color = OnSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Right column: Receivable Pill, Credit Limit, Group Chip
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = pillBg,
                        border = BorderStroke(1.dp, pillBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = pillIcon,
                                contentDescription = null,
                                tint = pillTextColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = pillLabel,
                                fontSize = 10.sp,
                                color = pillTextColor
                            )
                            Text(
                                text = formatInr(party.balance),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = pillTextColor
                            )
                        }
                    }

                    Text(
                        text = "Credit Limit: ${formatInr(party.creditLimit, includeDecimals = false)}",
                        fontSize = 12.sp,
                        color = OnSurfaceVariant
                    )

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = SurfaceContainer
                    ) {
                        Text(
                            text = party.partyGroup,
                            fontSize = 10.sp,
                            color = OnSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = SurfaceContainerLow)

            // 2-Column Action Buttons: Send Reminder & Ask Party Details
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    onClick = onSendReminder,
                    shape = RoundedCornerShape(10.dp),
                    color = SurfaceContainerLow,
                    border = BorderStroke(1.dp, SurfaceContainer.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("party_send_reminder_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = Secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Send Reminder",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    onClick = onAskPartyDetails,
                    shape = RoundedCornerShape(10.dp),
                    color = SurfaceContainerLow,
                    border = BorderStroke(1.dp, SurfaceContainer.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("party_ask_details_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContactPage,
                            contentDescription = null,
                            tint = Secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Ask Party Details",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionLedgerCard(
    voucher: VoucherEntity,
    canDelete: Boolean,
    onCardClick: () -> Unit,
    onDownloadPdf: () -> Unit,
    onPrint: () -> Unit,
    onShare: () -> Unit,
    onWhatsAppPdf: () -> Unit,
    onDelete: () -> Unit
) {
    val displayDocNo = com.example.domain.DateAndSeriesUtils.resolveDisplayDocNo(voucher)
    val isPaymentIn = voucher.voucherType == VoucherType.PAY_IN
    val isPaymentOut = voucher.voucherType == VoucherType.PAY_OUT
    val isOverdueOrUnpaid = voucher.status.equals("OVERDUE", ignoreCase = true) ||
        voucher.status.equals("UNPAID", ignoreCase = true)

    val typeTitle = when (voucher.voucherType) {
        VoucherType.SALE -> "Sale"
        VoucherType.ESTIMATE -> "Estimate"
        VoucherType.PROFORMA_INVOICE -> "Proforma Invoice"
        VoucherType.SALE_ORDER -> "Sale Order"
        VoucherType.DELIVERY_CHALLAN -> "Delivery Challan"
        VoucherType.CREDIT_NOTE -> "Credit Note"
        VoucherType.E_WAY_BILL -> "E-Way Bill"
        VoucherType.PURCHASE -> "Purchase"
        VoucherType.PURCHASE_ORDER -> "Purchase Order"
        VoucherType.DEBIT_NOTE -> "Debit Note"
        VoucherType.PAY_IN -> "Payment-In"
        VoucherType.PAY_OUT -> "Payment-Out"
        else -> "Payment-Out"
    }

    val (iconTileBg, iconTint, iconVector) = when {
        isPaymentIn -> Triple(ReceivableBg, ReceivableSubText, Icons.Rounded.SouthWest)
        isPaymentOut -> Triple(PayableBg, PayableSubText, Icons.Rounded.NorthEast)
        isOverdueOrUnpaid -> Triple(PayableBg, PayableSubText, Icons.Rounded.Receipt)
        else -> Triple(SurfaceContainer, Primary, Icons.Rounded.Receipt)
    }

    val (statusBg, statusBorder, statusText) = if (isOverdueOrUnpaid) {
        Triple(PayableBg, PayableBadgeBg, PayableSubText)
    } else {
        Triple(ReceivableBg, ReceivableBadgeBg, ReceivableSubText)
    }

    val secondaryMetricLabel = if (isPaymentIn || isPaymentOut) "Unused" else "Balance"
    val secondaryMetricColor = when {
        isPaymentIn || isPaymentOut -> OnSurfaceVariant
        voucher.remainingBalance > 0.0 -> PayableSubText
        else -> ReceivableSubText
    }
    val secondaryLabelColor = if (!isPaymentIn && !isPaymentOut && voucher.remainingBalance > 0.0) {
        PayableSubText
    } else {
        Outline
    }

    Surface(
        onClick = onCardClick,
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxWidth()
            .testTag("party_tx_card_${voucher.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(iconTileBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = iconVector,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = typeTitle,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = statusBg,
                                border = BorderStroke(1.dp, statusBorder)
                            ) {
                                Text(
                                    text = voucher.status.uppercase(),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = statusText,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (voucher.note.isNotBlank()) {
                            Text(
                                text = voucher.note,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = OnSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 3.dp)
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = displayDocNo,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = "${voucher.dateLabel} • ${voucher.timeLabel}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Outline,
                        maxLines = 1,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }

            HorizontalDivider(color = SlateBorder.copy(alpha = 0.6f))

            // Metrics Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Total",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = OnSurfaceVariant
                    )
                    Text(
                        text = formatInr(voucher.amount),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Column {
                    Text(
                        text = secondaryMetricLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = secondaryLabelColor
                    )
                    Text(
                        text = formatInr(voucher.remainingBalance),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = secondaryMetricColor
                    )
                }
            }

            // Action Strip: Download PDF / Print / Share / Delete + Direct WhatsApp PDF pill (no duplicate 3-dot menu)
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = "Download PDF",
                            tint = Primary,
                            modifier = Modifier
                                .size(17.dp)
                                .clickable(onClick = onDownloadPdf)
                                .testTag("party_tx_pdf_${voucher.id}")
                        )
                        Icon(
                            imageVector = Icons.Rounded.Print,
                            contentDescription = "Print",
                            tint = Outline,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable(onClick = onPrint)
                                .testTag("party_tx_print_${voucher.id}")
                        )
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share PDF",
                            tint = Outline,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable(onClick = onShare)
                                .testTag("party_tx_share_${voucher.id}")
                        )
                        if (canDelete) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete",
                                tint = PayableSubText,
                                modifier = Modifier
                                    .size(17.dp)
                                    .clickable(onClick = onDelete)
                                    .testTag("party_tx_delete_${voucher.id}")
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFF059669),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onWhatsAppPdf)
                            .testTag("party_tx_whatsapp_${voucher.id}")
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

private data class PartySummaryStyle(
    val dot: Color,
    val pillBg: Color,
    val pillBorder: Color,
    val icon: ImageVector,
    val label: String,
    val textColor: Color
)
