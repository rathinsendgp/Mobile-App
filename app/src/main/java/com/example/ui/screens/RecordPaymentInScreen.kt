package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Pending
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PartyEntity
import com.example.data.PartyType
import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.ui.components.BuildXTopBar
import com.example.ui.components.mouseHorizontalDragScroll
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.components.verticalColumnScrollbar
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
import com.example.viewmodel.formatInr
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private val PiPageBg = PageSurface
private val PiFieldBg = Color.White
private val PiDivider = Color(0xFFE2E8F0)
private val PiEmerald = Color(0xFF059669)
private val PiEmeraldSoftBg = Color(0xFFECFDF5)
private val PiEmeraldDark = Color(0xFF047857)
private val PiAmberSoftBg = Color(0xFFFFFBEB)
private val PiAmberBorder = Color(0xFFFDE68A)
private val PiAmberDark = Color(0xFFB45309)
private val PiPurpleSoftBg = Color(0xFFF3E8FF)
private val PiPurpleBorder = Color(0xFFE9D5FF)
private val PiPurpleDark = Color(0xFF581C87)

private val PiCrimson = Color(0xFFE11D48)

private val PaymentModeOptions = listOf(
    "Cash in Hand",
    "Bank Transfer (NEFT/RTGS)",
    "UPI / QR",
    "Cheque"
)

private class PaymentInFormState(
    val isPaymentOut: Boolean,
    existingVoucher: VoucherEntity?,
    initialParty: PartyEntity?,
    allParties: List<PartyEntity>,
    allVouchers: List<VoucherEntity>
) {
    private val defaultParty = existingVoucher?.let { ev ->
        allParties.firstOrNull { it.id == ev.partyId || it.name.equals(ev.partyName, ignoreCase = true) }
    } ?: initialParty

    private val defaultInvoice = if (existingVoucher != null) {
        null
    } else {
        defaultParty?.let { p ->
            findPartyPendingInvoices(p, allVouchers, isPaymentOut).firstOrNull()
        }
    }

    private val initialDue = if (existingVoucher != null) {
        existingVoucher.amount
    } else {
        resolveDueAmount(defaultParty, defaultInvoice, isPaymentOut)
    }

    private fun detectPaymentMode(note: String): String {
        val lower = note.lowercase(Locale.getDefault())
        return when {
            lower.contains("upi") || lower.contains("qr") -> PaymentModeOptions[2]
            lower.contains("neft") || lower.contains("rtgs") || lower.contains("bank") -> PaymentModeOptions[1]
            lower.contains("cheque") -> PaymentModeOptions[3]
            else -> PaymentModeOptions[0]
        }
    }

    var selectedGroup by mutableStateOf("All Groups")
    var selectedParty by mutableStateOf(defaultParty)
    var searchQuery by mutableStateOf("")
    var phoneText by mutableStateOf(defaultParty?.phone?.removePrefix("+91")?.trim() ?: "")
    var voucherNo by mutableStateOf(
        existingVoucher?.voucherNumber ?: nextPaymentVoucherNumber(isPaymentOut, allVouchers)
    )
    var receivedText by mutableStateOf(
        PaymentFormCalculations.initialAmountText(existingVoucher)
    )
    var discountText by mutableStateOf(
        PaymentFormCalculations.initialDiscountText(existingVoucher)
    )
    var dateText by mutableStateOf(
        existingVoucher?.dateLabel?.ifBlank { null }
            ?: SimpleDateFormat("dd MMM, yy", Locale.ENGLISH).format(Date())
    )
    var paymentMode by mutableStateOf(
        existingVoucher?.let { detectPaymentMode(it.note) } ?: PaymentModeOptions[0]
    )
    var linkedInvoice by mutableStateOf(defaultInvoice)
    var remarks by mutableStateOf(existingVoucher?.note ?: "")
    var bankAccountId by mutableStateOf(existingVoucher?.bankAccountId ?: "")
    var referenceNumber by mutableStateOf(existingVoucher?.referenceNumber ?: "")

    fun selectParty(party: PartyEntity, allVouchers: List<VoucherEntity>) {
        selectedParty = party
        phoneText = party.phone.removePrefix("+91").trim()
        val pending = findPartyPendingInvoices(party, allVouchers, isPaymentOut)
        linkedInvoice = pending.firstOrNull()
        // Never auto-fill Paid / Received Amount when selecting a Party (Windows EXE parity)
        receivedText = PaymentFormCalculations.defaultAmountOnSelectionChanged()
        discountText = "0.00"
    }

    fun selectLinkedInvoice(invoice: VoucherEntity?) {
        linkedInvoice = invoice
        // Selecting a Bill/Invoice keeps current manual entry (starts at 0.00, never auto-fills full due)
        discountText = if ((discountText.toDoubleOrNull() ?: 0.0) <= 0.009) "0.00" else discountText
    }

    fun currentOriginalDue(): Double = resolveDueAmount(selectedParty, linkedInvoice, isPaymentOut)

    companion object {
        fun findPartyPendingInvoices(
            party: PartyEntity,
            vouchers: List<VoucherEntity>,
            isPaymentOut: Boolean
        ): List<VoucherEntity> {
            val targetVoucherType = if (isPaymentOut) VoucherType.PURCHASE else VoucherType.SALE
            return vouchers.filter { v ->
                !v.isDeleted &&
                    !v.status.equals("CANCELLED", ignoreCase = true) &&
                    v.voucherType == targetVoucherType &&
                    v.remainingBalance > 0.009 &&
                    (v.partyId == party.id || v.partyName.equals(party.name, ignoreCase = true))
            }
        }

        fun resolveDueAmount(
            party: PartyEntity?,
            invoice: VoucherEntity?,
            isPaymentOut: Boolean
        ): Double = when {
            invoice != null && invoice.remainingBalance > 0.009 -> invoice.remainingBalance
            party != null && party.type == (if (isPaymentOut) PartyType.PAYABLE else PartyType.RECEIVABLE) -> party.balance
            else -> 0.0
        }

        fun nextPaymentVoucherNumber(
            isPaymentOut: Boolean,
            vouchers: List<VoucherEntity>
        ): String {
            val targetType = if (isPaymentOut) VoucherType.PAY_OUT else VoucherType.PAY_IN
            val prefix = if (isPaymentOut) "PAY-" else "REC-"
            val matching = vouchers.filter { it.voucherType == targetType }
            val maxSuffix = matching.mapNotNull { v ->
                if (v.voucherNumber.startsWith(prefix, ignoreCase = true)) {
                    v.voucherNumber.removePrefix(prefix).toIntOrNull()
                } else {
                    null
                }
            }.maxOrNull() ?: 0
            val nextNum = (maxSuffix + 1).coerceAtLeast(matching.size + 1)
            return "$prefix${String.format(Locale.US, "%04d", nextNum)}"
        }
    }
}

@Composable
fun RecordPaymentInScreen(
    isPaymentOut: Boolean = false,
    existingVoucher: VoucherEntity? = null,
    initialParty: PartyEntity?,
    allParties: List<PartyEntity>,
    allVouchers: List<VoucherEntity>,
    availableGroups: List<String>,
    bankAccounts: List<com.example.data.BankAccountEntity> = emptyList(),
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit,
    onSavePaymentWithDetails: ((
        party: PartyEntity?,
        voucherNumber: String,
        dateLabel: String,
        receivedAmount: Double,
        discountAmount: Double,
        paymentMode: String,
        linkedInvoice: VoucherEntity?,
        remarks: String,
        bankAccountId: String,
        referenceNumber: String
    ) -> Unit)? = null,
    onSavePaymentIn: (
        party: PartyEntity?,
        voucherNumber: String,
        dateLabel: String,
        receivedAmount: Double,
        discountAmount: Double,
        paymentMode: String,
        linkedInvoice: VoucherEntity?,
        remarks: String
    ) -> Unit = { _, _, _, _, _, _, _, _ -> }
) {
    BackHandler(onBack = onBack)

    val isEditMode = existingVoucher != null
    val scrollState = rememberScrollState()
    val form = remember(initialParty?.id, isPaymentOut, existingVoucher?.id) {
        PaymentInFormState(
            isPaymentOut = isPaymentOut,
            existingVoucher = existingVoucher,
            initialParty = initialParty,
            allParties = allParties,
            allVouchers = allVouchers
        )
    }

    val filteredParties = remember(allParties, form.selectedGroup, form.searchQuery) {
        val q = form.searchQuery.trim().lowercase(Locale.getDefault())
        allParties.filter { p ->
            val groupMatch = form.selectedGroup == "All Groups" || p.partyGroup == form.selectedGroup
            val queryMatch = q.isEmpty() ||
                p.name.lowercase(Locale.getDefault()).contains(q) ||
                p.area.lowercase(Locale.getDefault()).contains(q) ||
                p.partyGroup.lowercase(Locale.getDefault()).contains(q) ||
                p.phone.lowercase(Locale.getDefault()).contains(q) ||
                p.gstin.lowercase(Locale.getDefault()).contains(q)
            groupMatch && queryMatch
        }
    }

    val partyPendingInvoices = remember(form.selectedParty?.id, allVouchers, isPaymentOut) {
        val target = form.selectedParty
        if (target != null) {
            PaymentInFormState.findPartyPendingInvoices(target, allVouchers, isPaymentOut)
        } else {
            emptyList()
        }
    }

    val settlement = PaymentFormCalculations.computeSettlementSummary(
        eligibleDue = form.currentOriginalDue(),
        paidText = form.receivedText,
        discountText = form.discountText
    )
    val originalDue = settlement.eligibleDue
    val receivedVal = settlement.paidAmount
    val discountVal = settlement.discountAmount
    val totalSettled = settlement.totalSettled
    val remainingBalance = settlement.remainingBalance

    fun handleSave() {
        val chosenParty = form.selectedParty
        val validationError = PaymentFormCalculations.validateBeforeSave(
            hasParty = chosenParty != null,
            isPaymentOut = isPaymentOut,
            summary = settlement
        )
        if (validationError != null) {
            onShowFeedback(validationError)
            return
        }
        val safeParty = chosenParty ?: return
        val resolvedNo = form.voucherNo.trim().ifBlank { if (isPaymentOut) "PMT-0001" else "REC-0001" }
        if (onSavePaymentWithDetails != null) {
            onSavePaymentWithDetails(
                safeParty,
                resolvedNo,
                form.dateText.trim(),
                receivedVal,
                discountVal,
                form.paymentMode,
                form.linkedInvoice,
                form.remarks,
                form.bankAccountId,
                form.referenceNumber.trim()
            )
        } else {
            onSavePaymentIn(
                safeParty,
                resolvedNo,
                form.dateText.trim(),
                receivedVal,
                discountVal,
                form.paymentMode,
                form.linkedInvoice,
                form.remarks
            )
        }
    }

    val paymentTopBarTitle = when {
        isEditMode && isPaymentOut -> "Record Payment-Out"
        isEditMode -> "Record Payment-In"
        isPaymentOut -> "New Payment-Out"
        else -> "New Payment-In"
    }
    val paymentTopBarSubtitle = when {
        isEditMode && isPaymentOut -> "Edit supplier payment voucher"
        isEditMode -> "Edit party payment receipt"
        isPaymentOut -> "Create new supplier payment voucher"
        else -> "Create new customer payment receipt"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PiPageBg)
            .imePadding()
    ) {
        // Unified Deep Navy Top Bar
        BuildXTopBar(
            title = paymentTopBarTitle,
            subtitle = paymentTopBarSubtitle,
            badgeText = if (isPaymentOut) "PAY-OUT" else "PAY-IN",
            onBack = onBack,
            backIcon = Icons.Rounded.Close,
            backContentDescription = "Close",
            backTestTag = "payment_in_close_btn"
        )

        // Scrollable Body
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .mouseVerticalDragScroll(scrollState)
                .verticalColumnScrollbar(scrollState)
                .verticalScroll(scrollState)
                .testTag("record_payment_in_scroll"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 540.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Card 1: CUSTOMER / SUPPLIER SELECTION
                PaymentInPartyCard(
                    form = form,
                    isPaymentOut = isPaymentOut,
                    availableGroups = availableGroups,
                    filteredParties = filteredParties,
                    currentDue = originalDue,
                    onSelectParty = { party -> form.selectParty(party, allVouchers) }
                )

                // Card 2: VOUCHER REFERENCE & DATE
                PaymentInContactCard(form = form)

                // Card 3: PAYMENT & FINANCIALS with Live Auto-Calculation
                PaymentInFinancialsCard(
                    form = form,
                    isPaymentOut = isPaymentOut,
                    originalDue = originalDue,
                    receivedVal = receivedVal,
                    discountVal = discountVal,
                    totalSettled = totalSettled,
                    remainingBalance = remainingBalance
                )

                // Card 4: SETTLEMENT & ALLOCATION
                PaymentInSettlementCard(
                    form = form,
                    isPaymentOut = isPaymentOut,
                    pendingInvoices = partyPendingInvoices,
                    bankAccounts = bankAccounts
                )

                // Card 5: NOTES & REMARKS
                PaymentInNotesCard(form = form)

                Spacer(modifier = Modifier.height(4.dp))
            }
        }

        // Fixed Bottom Action Bar ("Cancel" + "Save Payment Receipt / Voucher")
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
                        .widthIn(max = 540.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onBack,
                        shape = RoundedCornerShape(9.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .weight(0.7f)
                            .height(42.dp)
                            .testTag("payment_in_cancel_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Cancel",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Button(
                        onClick = { handleSave() },
                        shape = RoundedCornerShape(9.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isPaymentOut) PiCrimson else PiEmerald,
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(42.dp)
                            .testTag("payment_in_save_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                isEditMode && isPaymentOut -> "Update Payment Voucher"
                                isEditMode -> "Update Payment Receipt"
                                isPaymentOut -> "Save Payment Voucher"
                                else -> "Save Payment Receipt"
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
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
private fun PaymentInHeaderCard(
    isPaymentOut: Boolean,
    isEditMode: Boolean,
    onClose: () -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White)
            .border(1.dp, SlateBorder, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isPaymentOut) PiCrimson else PiEmerald),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isPaymentOut) "PO" else "PI",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            Column {
                Text(
                    text = when {
                        isEditMode && isPaymentOut -> "Record Payment-Out"
                        isEditMode -> "Record Payment-In"
                        isPaymentOut -> "New Payment-Out"
                        else -> "New Payment-In"
                    },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = when {
                        isEditMode && isPaymentOut -> "Edit payment voucher details"
                        isEditMode -> "Edit party payment receipt"
                        isPaymentOut -> "Create new payment to party"
                        else -> "Create new receipt from party"
                    },
                    fontSize = 12.sp,
                    color = OnSurfaceVariant
                )
            }
        }

        Surface(
            onClick = onClose,
            shape = RoundedCornerShape(10.dp),
            color = Color.White,
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier
                .size(38.dp)
                .testTag("payment_in_close_btn")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close Payment-In",
                    tint = OnSurfaceVariant,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
    }
}

@Composable
private fun PaymentInPartyCard(
    form: PaymentInFormState,
    isPaymentOut: Boolean,
    availableGroups: List<String>,
    filteredParties: List<PartyEntity>,
    currentDue: Double,
    onSelectParty: (PartyEntity) -> Unit
) {
    PiSectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (isPaymentOut) "SUPPLIER / PARTY SELECTION" else "CUSTOMER / PARTY SELECTION",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = " *",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Error
                )
            }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = SurfaceContainer
            ) {
                Text(
                    text = "Current Due: ${formatInr(currentDue)}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Secondary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        val groupOptions = remember(availableGroups) {
            if (availableGroups.isEmpty()) listOf("All Groups") else availableGroups
        }
        val groupLabel = if (form.selectedGroup == "All Groups") {
            "All Groups (${filteredParties.size})"
        } else {
            form.selectedGroup
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PiDropdownField(
                label = "Filter by Group",
                selectedDisplay = groupLabel,
                options = groupOptions,
                onSelect = { form.selectedGroup = it },
                modifier = Modifier.weight(0.95f)
            )

            val partyDisplay = form.selectedParty?.let { "${it.name} (${it.area})" }
                ?: if (isPaymentOut) "-- Select Supplier --" else "-- Select Customer --"
            PiPartyDropdownField(
                label = "Direct Party List",
                selectedDisplay = partyDisplay,
                parties = filteredParties,
                onSelect = onSelectParty,
                modifier = Modifier.weight(1.2f)
            )
        }

        // Instant Search Box
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = PiFieldBg,
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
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
                    modifier = Modifier.size(18.dp)
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (form.searchQuery.isEmpty()) {
                        Text(
                            text = if (isPaymentOut) "Type supplier name, group, mobile, or GSTIN..." else "Type customer name, group, mobile, or GSTIN...",
                            fontSize = 12.sp,
                            color = SlateMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = form.searchQuery,
                        onValueChange = { form.searchQuery = it },
                        singleLine = true,
                        cursorBrush = SolidColor(Secondary),
                        textStyle = TextStyle(
                            fontFamily = InterFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("payment_in_party_search")
                    )
                }
                if (form.searchQuery.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear search",
                        tint = SlateMuted,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { form.searchQuery = "" }
                    )
                }
            }
        }

        if (form.searchQuery.isNotBlank() && filteredParties.isNotEmpty()) {
            val chipScroll = rememberScrollState()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .mouseHorizontalDragScroll(chipScroll)
                    .horizontalScroll(chipScroll),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                filteredParties.take(6).forEach { candidate ->
                    val isSelected = candidate.id == form.selectedParty?.id
                    Surface(
                        onClick = {
                            onSelectParty(candidate)
                            form.searchQuery = ""
                        },
                        shape = CircleShape,
                        color = if (isSelected) Secondary else SurfaceContainerLow,
                        border = BorderStroke(1.dp, if (isSelected) Secondary else SlateBorder)
                    ) {
                        Text(
                            text = "${candidate.name} • ${formatInr(candidate.balance, includeDecimals = false)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentInContactCard(form: PaymentInFormState) {
    PiSectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PiTextField(
                label = "Ref. No. / Voucher #",
                value = form.voucherNo,
                placeholder = "REC-0002",
                borderColor = Secondary,
                valueColor = Primary,
                boldValue = true,
                testTag = "payment_in_voucher_no",
                onValueChange = { form.voucherNo = it },
                modifier = Modifier.weight(1f)
            )
            PiTextField(
                label = "Date",
                value = form.dateText,
                placeholder = "dd MMM, yy",
                trailingIcon = Icons.Rounded.CalendarMonth,
                onValueChange = { form.dateText = it },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PaymentInFinancialsCard(
    form: PaymentInFormState,
    isPaymentOut: Boolean,
    originalDue: Double,
    receivedVal: Double,
    discountVal: Double,
    totalSettled: Double,
    remainingBalance: Double
) {
    PiSectionCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "PAYMENT & FINANCIALS",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.4.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = " *",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Error
                )
            }
            Text(
                text = "Live Calculation",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = OnSurfaceVariant
            )
        }

        // Row 1: Received / Paid Amount + Cash / Disc
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PiTextField(
                label = if (isPaymentOut) "Paid Amount (₹) *" else "Received Amount (₹) *",
                value = form.receivedText,
                placeholder = "0.00",
                keyboardType = KeyboardType.Decimal,
                boldValue = true,
                testTag = "payment_in_amount_field",
                onValueChange = { raw ->
                    form.receivedText = PaymentFormCalculations.sanitizeCurrencyInput(form.receivedText, raw)
                },
                modifier = Modifier.weight(1.1f)
            )
            PiTextField(
                label = "Cash / Disc (₹)",
                value = form.discountText,
                placeholder = "0.00",
                keyboardType = KeyboardType.Decimal,
                boldValue = true,
                testTag = "payment_in_discount_field",
                onValueChange = { raw ->
                    form.discountText = PaymentFormCalculations.sanitizeCurrencyInput(form.discountText, raw)
                },
                modifier = Modifier.weight(0.9f)
            )
        }

        // Quick-Fill Chips (Full Due, Half (50%), 2% Disc, Settle Diff, Clear)
        val quickScroll = rememberScrollState()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .mouseHorizontalDragScroll(quickScroll)
                .horizontalScroll(quickScroll),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PiQuickChip("Full Due") {
                val (amt, disc) = PaymentFormCalculations.applyFullDue(originalDue)
                form.receivedText = amt
                form.discountText = disc
            }
            PiQuickChip("Half (50%)") {
                val (amt, disc) = PaymentFormCalculations.applyHalfDue(originalDue)
                form.receivedText = amt
                form.discountText = disc
            }
            PiQuickChip("2% Disc") {
                val (amt, disc) = PaymentFormCalculations.applyTwoPercentDiscount(originalDue)
                form.receivedText = amt
                form.discountText = disc
            }
            PiQuickChip("Settle Diff") {
                form.discountText = PaymentFormCalculations.applySettleDiff(originalDue, receivedVal)
            }
            PiQuickChip("Clear") {
                val (amt, disc) = PaymentFormCalculations.applyClear()
                form.receivedText = amt
                form.discountText = disc
            }
        }

        // Live Settlement Breakdown Panel
        val breakdownShape = RoundedCornerShape(9.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(breakdownShape)
                .background(SurfaceContainerLow)
                .border(1.dp, SlateBorder, breakdownShape)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isPaymentOut) "Original Bill Due:" else "Original Invoice Due:",
                    fontSize = 12.sp,
                    color = OnSurfaceVariant
                )
                Text(
                    text = formatInr(originalDue),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            HorizontalDivider(color = PiDivider)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPaymentOut) "Paid Amount" else "Received Amount",
                        fontSize = 11.sp,
                        color = OnSurfaceVariant
                    )
                    Text(
                        text = formatInr(receivedVal),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = "Settlement Discount",
                        fontSize = 11.sp,
                        color = OnSurfaceVariant
                    )
                    Text(
                        text = formatInr(discountVal),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = PiAmberDark
                    )
                }
            }

            HorizontalDivider(color = PiDivider)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isPaymentOut) "Total Settled (Paid + Disc):" else "Total Settled (Rec + Disc):",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = formatInr(totalSettled),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Primary
                )
            }

            HorizontalDivider(color = PiDivider)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Balance Status:",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                BalanceStatusPill(remainingBalance = remainingBalance)
            }
        }
    }
}

@Composable
private fun BalanceStatusPill(remainingBalance: Double) {
    when {
        abs(remainingBalance) < 0.01 -> {
            Surface(
                shape = CircleShape,
                color = PiEmeraldSoftBg
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = PiEmeraldDark,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Fully Settled",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = PiEmeraldDark
                    )
                }
            }
        }
        remainingBalance > 0.0 -> {
            Surface(
                shape = CircleShape,
                color = PiAmberSoftBg,
                border = BorderStroke(1.dp, PiAmberBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Pending,
                        contentDescription = null,
                        tint = PiAmberDark,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Partial Due: ${formatInr(remainingBalance)}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = PiAmberDark
                    )
                }
            }
        }
        else -> {
            Surface(
                shape = CircleShape,
                color = PiPurpleSoftBg,
                border = BorderStroke(1.dp, PiPurpleBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Payments,
                        contentDescription = null,
                        tint = PiPurpleDark,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Advance: ${formatInr(abs(remainingBalance))}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = PiPurpleDark
                    )
                }
            }
        }
    }
}

@Composable
private fun PaymentInSettlementCard(
    form: PaymentInFormState,
    isPaymentOut: Boolean,
    pendingInvoices: List<VoucherEntity>,
    bankAccounts: List<com.example.data.BankAccountEntity> = emptyList()
) {
    PiSectionCard {
        Text(
            text = "SETTLEMENT & ALLOCATION",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PiDropdownField(
                label = "Payment Mode",
                selectedDisplay = form.paymentMode,
                options = PaymentModeOptions,
                onSelect = { form.paymentMode = it },
                modifier = Modifier.weight(0.95f)
            )
            PiInvoiceDropdownField(
                label = if (isPaymentOut) "Link to Purchase Bill" else "Link to Sale Invoice",
                selectedInvoice = form.linkedInvoice,
                pendingInvoices = pendingInvoices,
                onSelect = { form.selectLinkedInvoice(it) },
                modifier = Modifier.weight(1.2f)
            )
        }
        val activeBanks = remember(bankAccounts) { bankAccounts.filter { !it.isDeleted && it.isActive } }
        val isNonCash = !form.paymentMode.contains("Cash", ignoreCase = true)
        if (isNonCash && activeBanks.isNotEmpty()) {
            val bankLabels = remember(activeBanks) {
                listOf("Default Bank Account") + activeBanks.map { b ->
                    val acctTail = b.accountNumber.takeLast(4).ifBlank { "A/C" }
                    "${b.bankName} (••$acctTail)"
                }
            }
            val selectedBankLabel = remember(form.bankAccountId, activeBanks) {
                val match = activeBanks.firstOrNull {
                    (it.serverId != null && it.serverId == form.bankAccountId) ||
                        it.id.toString() == form.bankAccountId
                }
                if (match != null) "${match.bankName} (••${match.accountNumber.takeLast(4).ifBlank { "A/C" }})"
                else "Default Bank Account"
            }
            PiDropdownField(
                label = "Cash / Bank Account",
                selectedDisplay = selectedBankLabel,
                options = bankLabels,
                onSelect = { chosen ->
                    val idx = bankLabels.indexOf(chosen) - 1
                    form.bankAccountId = if (idx in activeBanks.indices) {
                        activeBanks[idx].serverId?.ifBlank { null } ?: activeBanks[idx].id.toString()
                    } else {
                        ""
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
        PiTextField(
            label = "Reference / Transaction Number",
            value = form.referenceNumber,
            placeholder = "UTR / Cheque / UPI Ref No. (Optional)",
            testTag = "payment_reference_number_field",
            onValueChange = { form.referenceNumber = it }
        )
    }
}

@Composable
private fun PaymentInNotesCard(form: PaymentInFormState) {
    PiSectionCard {
        Text(
            text = "NOTES & REMARKS",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
        PiTextField(
            label = "",
            value = form.remarks,
            placeholder = "Optional payment reference or remarks",
            testTag = "payment_in_remarks_field",
            onValueChange = { form.remarks = it }
        )
    }
}

@Composable
private fun PiSectionCard(content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White)
            .border(1.dp, SlateBorder, shape)
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        content()
    }
}

@Composable
private fun PiQuickChip(label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = SurfaceContainerLow,
        border = BorderStroke(1.dp, SlateBorder)
    ) {
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = Primary,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun PiTextField(
    label: String,
    value: String,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    borderColor: Color = SlateBorder,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    boldValue: Boolean = false,
    trailingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    testTag: String? = null,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (label.isNotEmpty()) {
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = OnSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = PiFieldBg,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            fontSize = 12.sp,
                            color = SlateMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val base = Modifier.fillMaxWidth()
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                        cursorBrush = SolidColor(Secondary),
                        textStyle = TextStyle(
                            fontFamily = InterFontFamily,
                            fontSize = 13.sp,
                            fontWeight = if (boldValue) FontWeight.Bold else FontWeight.Medium,
                            color = valueColor,
                            textAlign = TextAlign.Start
                        ),
                        modifier = if (testTag != null) base.testTag(testTag) else base
                    )
                }
                if (trailingIcon != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = trailingIcon,
                        contentDescription = null,
                        tint = SlateMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun PiDropdownField(
    label: String,
    selectedDisplay: String,
    options: List<String>,
    modifier: Modifier = Modifier,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = OnSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box {
            Surface(
                onClick = { expanded = true },
                shape = RoundedCornerShape(8.dp),
                color = PiFieldBg,
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedDisplay,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = SlateMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option, fontSize = 13.sp) },
                        onClick = {
                            onSelect(option)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PiPartyDropdownField(
    label: String,
    selectedDisplay: String,
    parties: List<PartyEntity>,
    modifier: Modifier = Modifier,
    onSelect: (PartyEntity) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = OnSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box {
            Surface(
                onClick = { expanded = true },
                shape = RoundedCornerShape(8.dp),
                color = PiFieldBg,
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedDisplay,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = SlateMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                parties.forEach { party ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "${party.name} (${party.area})",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        },
                        onClick = {
                            onSelect(party)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PiInvoiceDropdownField(
    label: String,
    selectedInvoice: VoucherEntity?,
    pendingInvoices: List<VoucherEntity>,
    modifier: Modifier = Modifier,
    onSelect: (VoucherEntity?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val displayLabel = selectedInvoice?.let {
        "${it.voucherNumber} (${formatInr(it.remainingBalance)} Due)"
    } ?: "-- None (Advance Payment) --"

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = OnSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box {
            Surface(
                onClick = { expanded = true },
                shape = RoundedCornerShape(8.dp),
                color = PiFieldBg,
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = displayLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = SlateMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                pendingInvoices.forEach { inv ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "${inv.voucherNumber} (${formatInr(inv.remainingBalance)} Due)",
                                fontSize = 12.sp
                            )
                        },
                        onClick = {
                            onSelect(inv)
                            expanded = false
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text("-- None (Advance Payment) --", fontSize = 12.sp) },
                    onClick = {
                        onSelect(null)
                        expanded = false
                    }
                )
            }
        }
    }
}
