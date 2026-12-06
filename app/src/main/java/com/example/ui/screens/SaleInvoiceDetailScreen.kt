package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PartyEntity
import com.example.data.SalesDocMode
import com.example.data.StockItemEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherLineItemEntity
import kotlin.math.roundToInt
import com.example.ui.components.BuildXBottomBarContainer
import com.example.ui.components.BuildXTopBar
import com.example.ui.components.BuildXTopBarIconButton
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.AmberBorder
import com.example.ui.theme.AmberSoftBg
import com.example.ui.theme.AmberText
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.BlueSoftBorder
import com.example.ui.theme.CardStroke
import com.example.ui.theme.EmeraldBorderStrong
import com.example.ui.theme.OnSurface
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.PayableBadgeBg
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
import com.example.ui.theme.Tertiary
import com.example.viewmodel.formatInr
import com.example.util.DecimalPlacesUtils
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.round

private data class InvoiceDetailLineItem(
    val index: Int,
    val name: String,
    val variantTag: String,
    val qty: Int,
    val unit: String,
    val taxableRate: Double,
    val discountPercent: Double,
    val gstPercent: Int,
    val gstAmount: Double,
    val lineTotal: Double
)

private data class InvoiceBreakdownData(
    val lines: List<InvoiceDetailLineItem>,
    val freightAmount: Double,
    val taxableSubtotal: Double,
    val totalDiscount: Double,
    val totalGst: Double,
    val roundOff: Double,
    val netTotal: Double
)

private enum class InvoiceDetailStatus { OVERDUE, PARTIAL, PAID }

@Composable
fun SaleInvoiceDetailScreen(
    companyName: String,
    voucher: VoucherEntity,
    party: PartyEntity?,
    stockItems: List<StockItemEntity>,
    voucherLineItems: List<VoucherLineItemEntity> = emptyList(),
    companyProfile: com.example.viewmodel.CompanyProfile? = null,
    primaryBank: com.example.data.BankAccountEntity? = null,
    firmSettings: com.example.data.FirmSettingsEntity? = null,
    isEstimateMode: Boolean = false,
    docMode: SalesDocMode = if (isEstimateMode) SalesDocMode.ESTIMATE else SalesDocMode.SALE,
    onBack: () -> Unit,
    onEditInvoice: (VoucherEntity) -> Unit,
    onConvertToInvoice: (VoucherEntity) -> Unit = {},
    onSettleCreditNote: (VoucherEntity) -> Unit = {},
    onRecordPayment: (Long?) -> Unit,
    onOpenPartyLedger: (Long) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    var reminderSent by remember { mutableStateOf(false) }
    var moreMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(reminderSent) {
        if (reminderSent) {
            delay(3000L)
            reminderSent = false
        }
    }

    val upperStatus = voucher.status.uppercase(Locale.getDefault())
    val detailStatus = remember(voucher.status, voucher.remainingBalance, voucher.amount, docMode) {
        when {
            docMode.isLedgerNeutral -> when (upperStatus) {
                "CONVERTED", "COMPLETED", "INVOICED" -> InvoiceDetailStatus.PAID
                "EXPIRED", "OVERDUE", "CANCELLED" -> InvoiceDetailStatus.OVERDUE
                else -> InvoiceDetailStatus.PARTIAL
            }
            docMode.isCreditNote -> when {
                upperStatus == "SETTLED" || upperStatus == "PAID" || upperStatus == "REFUNDED" ->
                    InvoiceDetailStatus.PAID
                upperStatus == "PARTIAL" || (voucher.remainingBalance > 0.009 && voucher.remainingBalance < voucher.amount) ->
                    InvoiceDetailStatus.PARTIAL
                else -> InvoiceDetailStatus.OVERDUE
            }
            else -> when {
                upperStatus == "PAID" || upperStatus == "SETTLED" ||
                    (voucher.remainingBalance <= 0.009 && upperStatus != "UNPAID" && upperStatus != "OVERDUE") ->
                    InvoiceDetailStatus.PAID
                upperStatus == "PARTIAL" || (voucher.remainingBalance > 0.009 && voucher.remainingBalance < voucher.amount) ->
                    InvoiceDetailStatus.PARTIAL
                else -> InvoiceDetailStatus.OVERDUE
            }
        }
    }

    val dueAmount = remember(detailStatus, voucher.remainingBalance, voucher.amount, docMode) {
        when {
            docMode.isLedgerNeutral -> 0.0
            detailStatus == InvoiceDetailStatus.PAID -> 0.0
            else -> if (voucher.remainingBalance > 0.0) voucher.remainingBalance else voucher.amount
        }
    }
    val receivedAmount = (voucher.amount - dueAmount).coerceAtLeast(0.0)

    val partyName = party?.name?.takeIf { it.isNotBlank() } ?: voucher.partyName
    val partyGroup = party?.partyGroup?.takeIf { it.isNotBlank() } ?: "GENERAL"
    val gstin = party?.gstin?.takeIf { it.isNotBlank() } ?: voucher.partyGstin
    val partyPhone = party?.phone?.filter { it.isDigit() || it == '+' }?.takeIf { it.length >= 10 } ?: ""
    val invoiceTypeTag = when {
        docMode.isPurchase && (docMode.isLedgerNeutral || docMode.isCreditNote) -> docMode.topBarBadge
        docMode.isPurchase && gstin.isNotBlank() -> "PURCHASE BILL • B2B"
        docMode.isPurchase -> "PURCHASE BILL • ITC"
        voucher.isBillOfSupply -> "BILL OF SUPPLY"
        docMode != SalesDocMode.SALE -> docMode.topBarBadge
        gstin.isNotBlank() -> "TAX INVOICE • B2B"
        else -> "TAX INVOICE • B2C"
    }
    val issuedShort = remember(voucher.dateLabel) { shortenDateLabel(voucher.dateLabel) }
    val dueShort = remember(voucher.dateLabel, voucher.dueDate) {
        if (voucher.dueDate.isNotBlank()) shortenDateLabel(voucher.dueDate) else deriveDueDateShort(voucher.dateLabel)
    }

    val filteredVoucherLines = remember(voucherLineItems, voucher.id) {
        voucherLineItems.filter { it.voucherId == voucher.id }
    }
    val resolvedCompanyGstin = companyProfile?.gstin.orEmpty()
    val pdfMeta = remember(companyProfile, party) {
        val addrParts = listOfNotNull(
            companyProfile?.fullAddress?.takeIf { it.isNotBlank() },
            companyProfile?.city?.takeIf { it.isNotBlank() },
            companyProfile?.pincode?.takeIf { it.isNotBlank() }
        )
        com.example.util.InvoicePdfPrinter.InvoicePartyMeta(
            companyAddress = addrParts.joinToString(", "),
            companyPhone = companyProfile?.phone.orEmpty(),
            companyEmail = companyProfile?.email.orEmpty(),
            companyPan = companyProfile?.gstin?.takeIf { it.length >= 12 }?.substring(2, 12).orEmpty(),
            companyState = companyProfile?.state.orEmpty(),
            partyAddress = party?.billingAddress?.ifBlank { party.area }.orEmpty(),
            partyPhone = party?.phone.orEmpty(),
            partyState = party?.state.orEmpty(),
            logoUri = companyProfile?.logoUri.orEmpty(),
            signatureUri = companyProfile?.signatureUri.orEmpty(),
            partyPrevBalance = party?.balance
        )
    }
    var showRealPdfPreview by remember { mutableStateOf(false) }

    val breakdown = remember(voucher.id, voucher.amount, voucher.taxableValue, voucher.cgst, voucher.sgst, voucher.igst, voucherLineItems) {
        buildInvoiceBreakdown(voucher = voucher, voucherLineItems = voucherLineItems)
    }

    fun shareInvoiceText(subject: String, body: String, fallbackMsg: String) {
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
        // Unified Clean Light Accounting Top Bar matching code_09efb7e7.html
        BuildXTopBar(
            title = voucher.voucherNumber,
            badgeText = invoiceTypeTag,
            companyName = companyName,
            onBack = onBack,
            backTestTag = "sale_invoice_detail_back_button",
            trailingContent = {
                BuildXTopBarIconButton(
                    icon = Icons.Rounded.PictureAsPdf,
                    contentDescription = "Download PDF",
                    iconTint = PayableSubText,
                    onClick = {
                        val res = com.example.util.InvoicePdfPrinter.savePdfToDownloads(
                            context = context,
                            companyName = companyName,
                            companyGstin = resolvedCompanyGstin,
                            docTitle = docMode.docSingular,
                            voucher = voucher,
                            lineItems = filteredVoucherLines,
                            primaryBank = primaryBank,
                            meta = pdfMeta,
                            printSettings = null,
                            firmSettings = firmSettings,
                            stockItems = stockItems
                        )
                        onShowFeedback(
                            res.fold(
                                onSuccess = { file -> "Saved PDF to Downloads: $file" },
                                onFailure = { err -> "PDF export failed: ${err.message ?: "error"}" }
                            )
                        )
                    },
                    testTag = "invoice_detail_download_pdf"
                )
                BuildXTopBarIconButton(
                    icon = Icons.Rounded.Share,
                    contentDescription = "Share ${docMode.docSingular} PDF",
                    onClick = {
                        val res = com.example.util.InvoicePdfPrinter.shareVoucherPdf(
                            context = context,
                            companyName = companyName,
                            companyGstin = resolvedCompanyGstin,
                            docTitle = docMode.docSingular,
                            voucher = voucher,
                            lineItems = filteredVoucherLines,
                            primaryBank = primaryBank,
                            meta = pdfMeta,
                            printSettings = null,
                            firmSettings = firmSettings,
                            stockItems = stockItems
                        )
                        res.onFailure {
                            shareInvoiceText(
                                subject = "${docMode.docSingular} ${voucher.voucherNumber} — $partyName",
                                body = "$companyName\n${docMode.docSingular}: ${voucher.voucherNumber}\nParty: $partyName (GSTIN: $gstin)\nDate: ${voucher.dateLabel}\nTotal: ${formatInr(voucher.amount)}",
                                fallbackMsg = "${docMode.docSingular} ${voucher.voucherNumber} ready to share"
                            )
                        }
                    },
                    testTag = "invoice_detail_share_button"
                )
                BuildXTopBarIconButton(
                    icon = Icons.Rounded.Print,
                    contentDescription = "Print ${docMode.docSingular}",
                    onClick = {
                        val res = com.example.util.InvoicePdfPrinter.printVoucher(
                            context = context,
                            companyName = companyName,
                            companyGstin = resolvedCompanyGstin,
                            docTitle = docMode.docSingular,
                            voucher = voucher,
                            lineItems = filteredVoucherLines,
                            primaryBank = primaryBank,
                            meta = pdfMeta,
                            printSettings = null,
                            firmSettings = firmSettings,
                            stockItems = stockItems
                        )
                        res.onFailure { err ->
                            onShowFeedback("Print failed: ${err.message ?: "error"}")
                        }
                    },
                    testTag = "invoice_detail_print_button"
                )
                Box {
                    BuildXTopBarIconButton(
                        icon = Icons.Rounded.MoreVert,
                        contentDescription = "More options",
                        onClick = { moreMenuExpanded = true },
                        testTag = "invoice_detail_more_button"
                    )
                    DropdownMenu(
                        expanded = moreMenuExpanded,
                        onDismissRequest = { moreMenuExpanded = false },
                        containerColor = Color.White
                    ) {
                        if ((docMode == SalesDocMode.SALE || docMode == SalesDocMode.PURCHASE) && dueAmount > 0.009) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (docMode.isPurchase) "Record Payment-Out" else "Record Payment",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Payments,
                                        contentDescription = null,
                                        tint = Secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    moreMenuExpanded = false
                                    onRecordPayment(party?.id)
                                }
                            )
                        }
                        if (docMode.isLedgerNeutral && detailStatus != InvoiceDetailStatus.PAID) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (docMode.isPurchase) "Convert to Purchase Bill" else "Convert to Sale Invoice",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = ReceivableSubText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    moreMenuExpanded = false
                                    onConvertToInvoice(voucher)
                                }
                            )
                        }
                        if (docMode.isCreditNote && detailStatus != InvoiceDetailStatus.PAID) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (docMode.isPurchase) "Settle Debit Note" else "Settle Credit Note",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = ReceivableSubText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    moreMenuExpanded = false
                                    onSettleCreditNote(voucher)
                                }
                            )
                        }
                        if (party != null) {
                            DropdownMenuItem(
                                text = { Text("View Party Ledger", fontSize = 14.sp, fontWeight = FontWeight.Medium) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Person,
                                        contentDescription = null,
                                        tint = Primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    moreMenuExpanded = false
                                    onOpenPartyLedger(party.id)
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Copy ${docMode.docSingular} #", fontSize = 14.sp, fontWeight = FontWeight.Medium) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = null,
                                    tint = SlateMuted,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                moreMenuExpanded = false
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(ClipData.newPlainText("Document Number", voucher.voucherNumber))
                                onShowFeedback("Copied ${voucher.voucherNumber}")
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(docMode.editButtonLabel, fontSize = 14.sp, fontWeight = FontWeight.Medium) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = null,
                                    tint = Primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onClick = {
                                moreMenuExpanded = false
                                if (docMode == SalesDocMode.SALE && !voucher.serverId.isNullOrBlank() && !voucher.status.equals("DRAFT", ignoreCase = true)) {
                                    onShowFeedback("Synced posted Sales Invoices are locked for GST compliance. Issue a Credit Note instead.")
                                } else {
                                    onEditInvoice(voucher)
                                }
                            }
                        )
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
                start = 14.dp,
                end = 14.dp,
                top = 10.dp,
                bottom = 20.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Compact Document Meta & Status Card
            item(key = "invoice_meta_card") {
                InvoiceMetaStatusCard(
                    invoiceNumber = voucher.voucherNumber,
                    status = detailStatus,
                    issuedShort = issuedShort,
                    dueShort = dueShort,
                    docMode = docMode
                )
            }

            // 2. Compact Party Card & Quick Actions (Call / WhatsApp / Remind)
            item(key = "party_quick_card") {
                InvoicePartyActionCard(
                    partyName = partyName,
                    partyGroup = partyGroup,
                    gstin = gstin,
                    reminderSent = reminderSent,
                    actionLabel = if (docMode.isPurchase) "Follow Up" else "Remind",
                    onPartyClick = {
                        if (party != null) {
                            onOpenPartyLedger(party.id)
                        }
                    },
                    onCallClick = {
                        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$partyPhone"))
                        val launched = runCatching { context.startActivity(dialIntent) }.isSuccess
                        if (!launched) {
                            onShowFeedback("Phone: $partyPhone")
                        }
                    },
                    onWhatsAppClick = {
                        val preferredWhatsapp = party?.whatsappPhone?.takeIf { it.isNotBlank() } ?: partyPhone
                        val res = com.example.util.InvoicePdfPrinter.shareVoucherOnWhatsApp(
                            context = context,
                            companyName = companyName,
                            companyGstin = resolvedCompanyGstin,
                            docTitle = docMode.docSingular,
                            voucher = voucher,
                            lineItems = filteredVoucherLines,
                            recipientPhone = preferredWhatsapp,
                            primaryBank = primaryBank,
                            meta = pdfMeta,
                            printSettings = null,
                            firmSettings = firmSettings,
                            stockItems = stockItems
                        )
                        res.onFailure {
                            shareInvoiceText(
                                subject = "${docMode.docSingular} ${voucher.voucherNumber}",
                                body = "Hello $partyName, ${docMode.docSingular} ${voucher.voucherNumber} total ${formatInr(voucher.amount)}.",
                                fallbackMsg = "WhatsApp PDF share ready for $partyName"
                            )
                        }
                    },
                    onRemindClick = {
                        reminderSent = true
                        val preferredWhatsapp = party?.whatsappPhone?.takeIf { it.isNotBlank() } ?: partyPhone
                        com.example.util.InvoicePdfPrinter.shareVoucherOnWhatsApp(
                            context = context,
                            companyName = companyName,
                            companyGstin = resolvedCompanyGstin,
                            docTitle = docMode.docSingular,
                            voucher = voucher,
                            lineItems = filteredVoucherLines,
                            recipientPhone = preferredWhatsapp,
                            primaryBank = primaryBank,
                            meta = pdfMeta,
                            printSettings = null,
                            firmSettings = firmSettings,
                            stockItems = stockItems
                        ).onFailure {
                            com.example.util.InvoicePdfPrinter.shareVoucherPdf(
                                context = context,
                                companyName = companyName,
                                companyGstin = resolvedCompanyGstin,
                                docTitle = docMode.docSingular,
                                voucher = voucher,
                                lineItems = filteredVoucherLines,
                                primaryBank = primaryBank,
                                meta = pdfMeta,
                                printSettings = null,
                                firmSettings = firmSettings,
                                stockItems = stockItems
                            ).onFailure { err ->
                                onShowFeedback("Reminder PDF failed: ${err.message ?: "Unavailable"}")
                            }
                        }
                    }
                )
            }

            // 3. Ultra-Compact Financial Quick Row
            item(key = "financial_quick_row") {
                InvoiceFinancialQuickRow(
                    invoiceTotal = voucher.amount,
                    itemCount = breakdown.lines.size,
                    balanceDue = dueAmount,
                    receivedAmount = receivedAmount,
                    isSettled = detailStatus == InvoiceDetailStatus.PAID,
                    docMode = docMode,
                    isExpired = detailStatus == InvoiceDetailStatus.OVERDUE
                )
            }

            // 4. Ultra High-Density Product List (Tactile Ledger Strip Cards)
            itemsIndexed(breakdown.lines, key = { _, line -> "${line.index}_${line.name}" }) { _, line ->
                InvoiceProductLedgerCard(line = line, firmKey = firmSettings?.firmKey ?: "local_0")
            }

            // Freight Line Ultra-Compact Card
            if (breakdown.freightAmount > 0.009) {
                item(key = "freight_line_card") {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardStroke),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 11.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalShipping,
                                    contentDescription = null,
                                    tint = Primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Delivery & Express Freight",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "(Tax incl.)",
                                    fontSize = 12.sp,
                                    color = SlateLight,
                                    maxLines = 1
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = formatInr(breakdown.freightAmount),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnSurface
                            )
                        }
                    }
                }
            }

            // 6. Compact Tax Summary & Totals Ledger Card
            item(key = "tax_summary_card") {
                InvoiceTaxSummaryCard(
                    breakdown = breakdown,
                    gstPercent = voucher.gstPercent.coerceAtLeast(0),
                    isInterstate = voucher.isInterState || voucher.igst > 0.0,
                    firmKey = firmSettings?.firmKey ?: "local_0"
                )
            }
        }

        // Fixed Bottom Floating Action Bar (Payment In / Convert to Sale / Settle Credit | Edit)
        BuildXBottomBarContainer {
            when {
                docMode.isLedgerNeutral -> {
                    val isConverted = detailStatus == InvoiceDetailStatus.PAID
                    OutlinedButton(
                        onClick = {
                            if (!isConverted) {
                                onConvertToInvoice(voucher)
                            } else {
                                onShowFeedback(
                                    "${voucher.voucherNumber} is already converted to ${if (docMode.isPurchase) "Purchase Bill" else "Sale Invoice"}"
                                )
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, EmeraldBorderStrong),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = ReceivableBg,
                            contentColor = ReceivableSubText
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("estimate_detail_convert_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = ReceivableSubText,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                isConverted -> "Converted ✓"
                                docMode.isPurchase -> "Convert to Bill"
                                else -> "Convert to Sale"
                            },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                docMode.isCreditNote -> {
                    val isSettled = detailStatus == InvoiceDetailStatus.PAID
                    OutlinedButton(
                        onClick = {
                            if (!isSettled) {
                                onSettleCreditNote(voucher)
                            } else {
                                onShowFeedback("${voucher.voucherNumber} is already settled")
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, EmeraldBorderStrong),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = ReceivableBg,
                            contentColor = ReceivableSubText
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("credit_note_detail_settle_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = ReceivableSubText,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isSettled) "Settled ✓" else if (docMode.isPurchase) "Settle Debit" else "Settle Credit",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                else -> {
                    val isPurchaseDoc = docMode.isPurchase
                    OutlinedButton(
                        onClick = {
                            onRecordPayment(party?.id ?: voucher.partyId.takeIf { it > 0L })
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, if (isPurchaseDoc) PayableBadgeBg else EmeraldBorderStrong),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (isPurchaseDoc) PayableBg else ReceivableBg,
                            contentColor = if (isPurchaseDoc) PayableSubText else ReceivableSubText
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag(if (isPurchaseDoc) "purchase_detail_payment_out_button" else "invoice_detail_payment_in_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Payments,
                            contentDescription = null,
                            tint = if (isPurchaseDoc) PayableSubText else ReceivableSubText,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isPurchaseDoc) "Payment Out" else "Payment In",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Button(
                onClick = {
                    if (docMode == SalesDocMode.SALE && !voucher.serverId.isNullOrBlank() && !voucher.status.equals("DRAFT", ignoreCase = true)) {
                        onShowFeedback("Synced posted Sales Invoices are locked for GST compliance. Issue a Credit Note instead.")
                    } else {
                        onEditInvoice(voucher)
                    }
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Primary,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("invoice_detail_edit_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = docMode.editButtonLabel,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun InvoiceMetaStatusCard(
    invoiceNumber: String,
    status: InvoiceDetailStatus,
    issuedShort: String,
    dueShort: String,
    docMode: SalesDocMode = SalesDocMode.SALE
) {
    val badgeBg = when (status) {
        InvoiceDetailStatus.OVERDUE -> if (docMode.isCreditNote) BlueSoftBg else PayableBg
        InvoiceDetailStatus.PARTIAL -> if (docMode.isLedgerNeutral) BlueSoftBg else AmberSoftBg
        InvoiceDetailStatus.PAID -> ReceivableBg
    }
    val badgeBorder = when (status) {
        InvoiceDetailStatus.OVERDUE -> if (docMode.isCreditNote) BlueSoftBorder else PayableBadgeBg
        InvoiceDetailStatus.PARTIAL -> if (docMode.isLedgerNeutral) BlueSoftBorder else AmberBorder
        InvoiceDetailStatus.PAID -> EmeraldBorderStrong
    }
    val badgeTextColor = when (status) {
        InvoiceDetailStatus.OVERDUE -> if (docMode.isCreditNote) Primary else PayableText
        InvoiceDetailStatus.PARTIAL -> if (docMode.isLedgerNeutral) Primary else AmberText
        InvoiceDetailStatus.PAID -> ReceivableText
    }
    val badgeLabel = when {
        docMode.isLedgerNeutral -> when (status) {
            InvoiceDetailStatus.OVERDUE -> "${docMode.overdueBadgeLabel} ($dueShort)"
            InvoiceDetailStatus.PARTIAL -> "OPEN ${docMode.docSingular.uppercase(Locale.getDefault())}"
            InvoiceDetailStatus.PAID -> "CONVERTED"
        }
        docMode.isCreditNote -> when (status) {
            InvoiceDetailStatus.OVERDUE -> if (docMode.isPurchase) "OPEN DEBIT" else "OPEN CREDIT"
            InvoiceDetailStatus.PARTIAL -> "PARTIAL REFUND"
            InvoiceDetailStatus.PAID -> "SETTLED"
        }
        else -> when (status) {
            InvoiceDetailStatus.OVERDUE -> "OVERDUE ($dueShort)"
            InvoiceDetailStatus.PARTIAL -> "PARTIAL PAID"
            InvoiceDetailStatus.PAID -> "FULLY PAID"
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = invoiceNumber,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = OnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeBg,
                    border = BorderStroke(1.dp, badgeBorder)
                ) {
                    Text(
                        text = badgeLabel,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeTextColor,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = SlateLight, fontWeight = FontWeight.Normal)) {
                            append("Issued: ")
                        }
                        withStyle(SpanStyle(color = OnSurface, fontWeight = FontWeight.Bold)) {
                            append(issuedShort)
                        }
                    },
                    fontSize = 10.sp,
                    maxLines = 1
                )
                Text(text = "•", fontSize = 10.sp, color = SlateLight)
                Text(
                    text = buildAnnotatedString {
                        val dueColor = if (status == InvoiceDetailStatus.OVERDUE && !docMode.isCreditNote) PayableSubText else SlateMuted
                        withStyle(SpanStyle(color = dueColor, fontWeight = FontWeight.Normal)) {
                            append(if (docMode.isLedgerNeutral) "Valid: " else "Due: ")
                        }
                        withStyle(SpanStyle(color = dueColor, fontWeight = FontWeight.Bold)) {
                            append(dueShort)
                        }
                    },
                    fontSize = 10.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun InvoicePartyActionCard(
    partyName: String,
    partyGroup: String,
    gstin: String,
    reminderSent: Boolean,
    actionLabel: String = "Remind",
    onPartyClick: () -> Unit,
    onCallClick: () -> Unit,
    onWhatsAppClick: () -> Unit,
    onRemindClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onPartyClick)
                    .testTag("invoice_detail_party_info")
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = BlueSoftBg,
                    border = BorderStroke(1.dp, BlueSoftBorder),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Storefront,
                            contentDescription = null,
                            tint = Primary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = partyName,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = SurfaceContainer
                        ) {
                            Text(
                                text = partyGroup.uppercase(Locale.getDefault()),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = "GSTIN: $gstin",
                        fontSize = 10.sp,
                        color = SlateLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SlateBg,
                    border = BorderStroke(1.dp, CardStroke),
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onCallClick)
                        .testTag("invoice_detail_call_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = "Call party",
                            tint = Secondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SlateBg,
                    border = BorderStroke(1.dp, CardStroke),
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onWhatsAppClick)
                        .testTag("invoice_detail_whatsapp_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Chat,
                            contentDescription = "WhatsApp party",
                            tint = Tertiary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (reminderSent) ReceivableBg else BlueSoftBg,
                    border = BorderStroke(1.dp, if (reminderSent) EmeraldBorderStrong else BlueSoftBorder),
                    modifier = Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onRemindClick)
                        .testTag("invoice_detail_remind_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (reminderSent) Icons.Rounded.Check else Icons.Rounded.NotificationsActive,
                            contentDescription = "Send invoice reminder",
                            tint = if (reminderSent) ReceivableText else Primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (reminderSent) "Sent!" else actionLabel,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (reminderSent) ReceivableText else Primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InvoiceFinancialQuickRow(
    invoiceTotal: Double,
    itemCount: Int,
    balanceDue: Double,
    receivedAmount: Double,
    isSettled: Boolean,
    docMode: SalesDocMode = SalesDocMode.SALE,
    isExpired: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color.White,
            border = BorderStroke(1.dp, CardStroke),
            modifier = Modifier.weight(1f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 11.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = docMode.detailTotalHeader,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SlateLight,
                    )
                    Text(
                        text = formatInr(invoiceTotal),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface,
                        maxLines = 1
                    )
                }
                Text(
                    text = "$itemCount items",
                    fontSize = 10.sp,
                    color = SlateLight,
                    maxLines = 1
                )
            }
        }

        val rightBg = when {
            docMode.isLedgerNeutral && isSettled -> ReceivableBg
            docMode.isLedgerNeutral && isExpired -> PayableBg
            docMode.isLedgerNeutral -> BlueSoftBg
            docMode.isCreditNote && isSettled -> ReceivableBg
            docMode.isCreditNote -> BlueSoftBg
            isSettled -> ReceivableBg
            else -> PayableBg
        }
        val rightBorder = when {
            docMode.isLedgerNeutral && isSettled -> EmeraldBorderStrong
            docMode.isLedgerNeutral && isExpired -> PayableBadgeBg
            docMode.isLedgerNeutral -> BlueSoftBorder
            docMode.isCreditNote && isSettled -> EmeraldBorderStrong
            docMode.isCreditNote -> BlueSoftBorder
            isSettled -> EmeraldBorderStrong
            else -> PayableBadgeBg
        }
        val rightLabelColor = when {
            docMode.isLedgerNeutral && isSettled -> ReceivableSubText
            docMode.isLedgerNeutral && isExpired -> PayableSubText
            docMode.isLedgerNeutral -> Primary
            docMode.isCreditNote && isSettled -> ReceivableSubText
            docMode.isCreditNote -> Primary
            isSettled -> ReceivableSubText
            else -> PayableSubText
        }
        val rightAmountColor = when {
            docMode.isLedgerNeutral && isSettled -> ReceivableText
            docMode.isLedgerNeutral && isExpired -> PayableText
            docMode.isLedgerNeutral -> Primary
            docMode.isCreditNote && isSettled -> ReceivableText
            docMode.isCreditNote -> Primary
            isSettled -> ReceivableText
            else -> PayableText
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = rightBg,
            border = BorderStroke(1.dp, rightBorder),
            modifier = Modifier.weight(1f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 11.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = when {
                            docMode == SalesDocMode.PURCHASE && isSettled -> "SETTLEMENT"
                            docMode != SalesDocMode.SALE -> docMode.detailRightHeader
                            isSettled -> "SETTLEMENT"
                            else -> "BALANCE DUE"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = rightLabelColor,
                    )
                    Text(
                        text = when {
                            docMode.isLedgerNeutral && isSettled -> "Converted ✓"
                            docMode.isLedgerNeutral && isExpired -> docMode.overdueChipLabel
                            docMode.isLedgerNeutral -> "Open ${docMode.docSingular}"
                            else -> formatInr(balanceDue)
                        },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = rightAmountColor,
                        maxLines = 1
                    )
                }
                Text(
                    text = when {
                        docMode.isLedgerNeutral && isSettled -> if (docMode.isPurchase) "Billed" else "Invoiced"
                        docMode.isLedgerNeutral -> "No Due"
                        docMode.isCreditNote && isSettled -> "Settled ✓"
                        docMode.isCreditNote -> "${formatShortRupee(receivedAmount)} refd."
                        isSettled -> "Paid ✓"
                        docMode.isPurchase -> "${formatShortRupee(receivedAmount)} paid."
                        else -> "${formatShortRupee(receivedAmount)} rec."
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = rightLabelColor,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun InvoiceProductLedgerCard(
    line: InvoiceDetailLineItem,
    firmKey: String = "local_0"
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("invoice_detail_item_${line.index}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "#${line.index}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlateLight
                    )
                    Text(
                        text = line.name,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (line.variantTag.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = SurfaceContainer
                        ) {
                            Text(
                                text = line.variantTag,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                                color = OnSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = formatInr(line.lineTotal),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = OnSurface
                )
            }

            Surface(
                shape = RoundedCornerShape(6.dp),
                color = SlateBg,
                border = BorderStroke(1.dp, CardStroke.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = SlateLight)) { append("QTY: ") }
                            withStyle(SpanStyle(color = OnSurface, fontWeight = FontWeight.Bold)) {
                                append("${line.qty} ${line.unit}")
                            }
                            withStyle(SpanStyle(color = SlateLight)) {
                                val ctx = LocalContext.current
                                val dp = DecimalPlacesUtils.getDecimalPlaces(ctx, firmKey)
                                append(" • RATE: ₹${DecimalPlacesUtils.formatAmountRaw(line.taxableRate, dp)}")
                                append(" • DISC: ${com.example.util.InvoicePdfPrinter.formatDiscPct(line.discountPercent)}")
                            }
                        },
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "GST ${line.gstPercent}%: ₹${DecimalPlacesUtils.formatAmountRaw(line.gstAmount, DecimalPlacesUtils.getDecimalPlaces(LocalContext.current, firmKey))}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Primary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun InvoiceTaxSummaryCard(
    breakdown: InvoiceBreakdownData,
    gstPercent: Int,
    isInterstate: Boolean,
    firmKey: String = "local_0"
) {
    val halfGst = gstPercent / 2.0
    val halfGstText = if (halfGst % 1.0 == 0.0) "${halfGst.toInt()}.0%" else String.format(Locale.US, "%.1f%%", halfGst)
    val igstAmount = if (isInterstate) breakdown.totalGst else 0.0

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
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tax Summary",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = OnSurface
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = SlateBg,
                    border = BorderStroke(1.dp, CardStroke)
                ) {
                    Text(
                        text = "Interstate IGST: ${formatInr(igstAmount)}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = OnSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            HorizontalDivider(color = CardStroke, thickness = 1.dp)

            TaxSummaryRow(
                label = "Subtotal (Taxable Value)",
                value = formatInr(breakdown.taxableSubtotal)
            )
            TaxSummaryRow(
                label = "Discount",
                value = "- ${formatInr(breakdown.totalDiscount)}",
                valueColor = Tertiary
            )
            TaxSummaryRow(
                label = if (isInterstate) "IGST ($gstPercent.0%)" else "CGST ($halfGstText) + SGST ($halfGstText)",
                value = formatInr(breakdown.totalGst)
            )
            TaxSummaryRow(
                label = "Freight Charges",
                value = formatInr(breakdown.freightAmount)
            )
            val roundSign = if (breakdown.roundOff >= 0.0) "+" else "-"
            val ctx = LocalContext.current
            val dp = DecimalPlacesUtils.getDecimalPlaces(ctx, firmKey)
            TaxSummaryRow(
                label = "Round Off",
                value = "${roundSign}₹ ${DecimalPlacesUtils.formatAmountRaw(abs(breakdown.roundOff), dp)}"
            )

            HorizontalDivider(color = CardStroke, thickness = 1.dp)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Net Total Payable",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = OnSurface
                )
                Text(
                    text = formatInr(breakdown.netTotal),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Primary
                )
            }
        }
    }
}

@Composable
private fun TaxSummaryRow(
    label: String,
    value: String,
    valueColor: Color = OnSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = OnSurfaceVariant
        )
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}

private fun buildInvoiceBreakdown(
    voucher: VoucherEntity,
    voucherLineItems: List<VoucherLineItemEntity>
): InvoiceBreakdownData {
    val total = voucher.amount.coerceAtLeast(0.0)
    val gstPct = voucher.gstPercent.coerceAtLeast(0)
    val matchingLines = voucherLineItems.filter { it.voucherId == voucher.id }

    if (matchingLines.isNotEmpty()) {
        val detailLines = matchingLines.mapIndexed { idx, row ->
            val lineGst = round2(row.cgst + row.sgst + row.igst + row.cessAmount)
            val displayRate = if (row.qty > 0.0) round2(row.taxableAmount / row.qty) else row.rate
            InvoiceDetailLineItem(
                index = idx + 1,
                name = row.itemName,
                variantTag = row.hsnCode.ifBlank { row.unit.uppercase(Locale.US) },
                qty = row.qty.roundToInt().coerceAtLeast(1),
                unit = row.unit.uppercase(Locale.US).ifBlank { "PCS" },
                taxableRate = displayRate,
                discountPercent = row.discountPercent,
                gstPercent = row.gstRate.roundToInt(),
                gstAmount = lineGst,
                lineTotal = row.totalAmount
            )
        }
        val taxableSubtotal = if (voucher.taxableValue > 0.0) round2(voucher.taxableValue) else round2(matchingLines.sumOf { it.taxableAmount })
        val totalGst = if (voucher.cgst + voucher.sgst + voucher.igst > 0.0) {
            round2(voucher.cgst + voucher.sgst + voucher.igst + voucher.cessAmount)
        } else {
            round2(detailLines.sumOf { it.gstAmount })
        }
        val totalDisc = if (voucher.discountAmount > 0.0) round2(voucher.discountAmount) else round2(matchingLines.sumOf { it.discountAmount })
        val charges = round2(voucher.additionalCharges)
        val roundOff = if (abs(voucher.roundOff) > 0.0) round2(voucher.roundOff) else round2(total - (taxableSubtotal + totalGst + charges - voucher.loyaltyDiscount))

        return InvoiceBreakdownData(
            lines = detailLines,
            freightAmount = charges,
            taxableSubtotal = taxableSubtotal,
            totalDiscount = totalDisc,
            totalGst = totalGst,
            roundOff = roundOff,
            netTotal = total
        )
    }

    // Honest single-row summary when a header-only voucher has no line items
    val taxable = if (voucher.taxableValue > 0.0) {
        round2(voucher.taxableValue)
    } else if (gstPct > 0) {
        round2(total / (1.0 + gstPct / 100.0))
    } else {
        round2(total)
    }
    val gstVal = if (voucher.cgst + voucher.sgst + voucher.igst > 0.0) {
        round2(voucher.cgst + voucher.sgst + voucher.igst + voucher.cessAmount)
    } else {
        round2((total - taxable).coerceAtLeast(0.0))
    }
    val summaryLine = if (total > 0.0) {
        listOf(
            InvoiceDetailLineItem(
                index = 1,
                name = "${voucher.voucherType} Summary (${voucher.officialDocNo ?: voucher.voucherNumber})",
                variantTag = "SUMMARY",
                qty = 1,
                unit = "NOS",
                taxableRate = taxable,
                discountPercent = 0.0,
                gstPercent = gstPct,
                gstAmount = gstVal,
                lineTotal = total
            )
        )
    } else emptyList()

    return InvoiceBreakdownData(
        lines = summaryLine,
        freightAmount = round2(voucher.additionalCharges),
        taxableSubtotal = taxable,
        totalDiscount = round2(voucher.discountAmount),
        totalGst = gstVal,
        roundOff = round2(voucher.roundOff),
        netTotal = total
    )
}

private fun extractVariantTag(name: String): String {
    val regex = Regex("""\b\d+\s?(ml|g|gm|kg|l|pcs)\b""", RegexOption.IGNORE_CASE)
    return regex.find(name)?.value?.replace(" ", "") ?: ""
}

private fun shortenDateLabel(dateLabel: String): String {
    val cleaned = dateLabel.trim()
    val parts = cleaned.replace(",", "").split(" ").filter { it.isNotBlank() }
    return if (parts.size >= 2) "${parts[0]} ${parts[1]}" else cleaned.ifBlank { "16 Oct" }
}

private fun deriveDueDateShort(dateLabel: String): String {
    val parts = dateLabel.trim().replace(",", "").split(" ").filter { it.isNotBlank() }
    val day = parts.firstOrNull()?.toIntOrNull()
    val month = parts.getOrNull(1)
    return if (day != null && month != null) {
        val dueDay = ((day + 6) % 28) + 1
        "$dueDay $month"
    } else {
        "23 Oct"
    }
}

private fun formatShortRupee(amount: Double): String {
    return if (amount <= 0.009) "₹ 0" else "₹ ${round(amount).toLong()}"
}

private fun round2(value: Double): Double = round(value * 100.0) / 100.0
