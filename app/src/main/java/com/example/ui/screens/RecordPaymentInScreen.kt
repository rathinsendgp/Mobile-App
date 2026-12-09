package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.semantics.semantics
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
import com.example.domain.DateAndSeriesUtils
import com.example.domain.PartyOutstandingEngine
import com.example.ui.components.BuildXTopBar
import com.example.ui.components.VerticalPartySearchSection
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
    "Bank Transfer (NEFT)",
    "Cash in Hand",
    "UPI / QR",
    "Cheque"
)

class PaymentInFormState(
    val isPaymentOut: Boolean,
    existingVoucher: VoucherEntity?,
    initialParty: PartyEntity?,
    allParties: List<PartyEntity>,
    allVouchers: List<VoucherEntity>,
    configuredPrefix: String? = null
) {
    private val defaultParty = existingVoucher?.let { ev ->
        allParties.firstOrNull { it.id == ev.partyId || it.name.equals(ev.partyName, ignoreCase = true) }
    } ?: initialParty

    // Default to null = Auto Bill-by-Bill FIFO (clears Bill 1 oldest first, then Bill 2, etc.)
    private val defaultInvoice: VoucherEntity? = null

    private fun detectPaymentMode(note: String): String {
        val lower = note.lowercase(Locale.getDefault())
        return when {
            lower.contains("cash") -> PaymentModeOptions[1]
            lower.contains("upi") || lower.contains("qr") -> PaymentModeOptions[2]
            lower.contains("cheque") -> PaymentModeOptions[3]
            lower.contains("neft") || lower.contains("rtgs") || lower.contains("bank") -> PaymentModeOptions[0]
            else -> PaymentModeOptions[0]
        }
    }

    private fun extractEditableRemarks(note: String?): String {
        val raw = note?.trim().orEmpty()
        if (raw.isEmpty()) return ""
        val parts = raw.split("•").map { it.trim() }.filter { it.isNotEmpty() }
        val filtered = parts.filterIndexed { index, part ->
            val isMode = index == 0 && (
                PaymentModeOptions.any { it.equals(part, ignoreCase = true) } ||
                    part.equals("CASH", ignoreCase = true) ||
                    part.equals("BANK", ignoreCase = true) ||
                    part.equals("UPI", ignoreCase = true)
                )
            val isDisc = part.startsWith("Disc ₹", ignoreCase = true)
            val isAgainst = part.startsWith("Against ", ignoreCase = true)
            !isMode && !isDisc && !isAgainst
        }
        return filtered.joinToString(" • ")
    }

    var selectedGroup by mutableStateOf(com.example.util.ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL)
    var selectedParty by mutableStateOf(defaultParty)
    var searchQuery by mutableStateOf(defaultParty?.name.orEmpty())
    var phoneText by mutableStateOf(defaultParty?.phone?.removePrefix("+91")?.trim() ?: "")
    var voucherNo by mutableStateOf(
        existingVoucher?.let { DateAndSeriesUtils.resolveDisplayDocNo(it) }
            ?: nextPaymentVoucherNumber(isPaymentOut, allVouchers, configuredPrefix)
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
    var remarks by mutableStateOf(extractEditableRemarks(existingVoucher?.note))
    var bankAccountId by mutableStateOf(existingVoucher?.bankAccountId ?: "")
    var referenceNumber by mutableStateOf(existingVoucher?.referenceNumber ?: "")

    fun selectParty(party: PartyEntity, allVouchers: List<VoucherEntity>) {
        selectedParty = party
        searchQuery = party.name
        phoneText = party.phone.removePrefix("+91").trim()
        // Default to Auto Bill-by-Bill FIFO (clears Bill 1 -> Bill 2 -> ...)
        linkedInvoice = null
        // Never auto-fill Paid / Received Amount when selecting a Party (Windows EXE parity)
        receivedText = PaymentFormCalculations.defaultAmountOnSelectionChanged()
        discountText = "0.00"
    }

    fun clearPartySelection() {
        selectedParty = null
        searchQuery = ""
        phoneText = ""
        linkedInvoice = null
        receivedText = PaymentFormCalculations.defaultAmountOnSelectionChanged()
        discountText = "0.00"
    }

    fun selectLinkedInvoice(invoice: VoucherEntity?) {
        linkedInvoice = invoice
        // Selecting a Bill/Invoice keeps current manual entry (starts at 0.00, never auto-fills full due)
        discountText = if ((discountText.toDoubleOrNull() ?: 0.0) <= 0.009) "0.00" else discountText
    }

    fun currentOriginalDue(pendingInvoices: List<VoucherEntity>): Double =
        PaymentFormCalculations.resolveEligibleDue(selectedParty, pendingInvoices, isPaymentOut)

    companion object {
        fun findPartyPendingInvoices(
            party: PartyEntity,
            vouchers: List<VoucherEntity>,
            isPaymentOut: Boolean
        ): List<VoucherEntity> =
            PartyOutstandingEngine.findPartyPendingBillsFifo(
                party = party,
                vouchers = vouchers,
                isPaymentOut = isPaymentOut
            )

        fun resolveDueAmount(
            party: PartyEntity?,
            invoice: VoucherEntity?,
            isPaymentOut: Boolean
        ): Double = when {
            invoice != null && PartyOutstandingEngine.effectiveBillRemaining(invoice) > 0.009 ->
                PartyOutstandingEngine.effectiveBillRemaining(invoice)
            party != null && party.type == (if (isPaymentOut) PartyType.PAYABLE else PartyType.RECEIVABLE) -> party.balance
            else -> 0.0
        }

        fun nextPaymentVoucherNumber(
            isPaymentOut: Boolean,
            vouchers: List<VoucherEntity>,
            prefixOverride: String? = null
        ): String {
            val targetType = if (isPaymentOut) VoucherType.PAY_OUT else VoucherType.PAY_IN
            val defaultPrefix = if (isPaymentOut) "PMT-" else "REC-"
            val prefix = prefixOverride?.trim()?.ifBlank { defaultPrefix } ?: defaultPrefix
            val matching = vouchers.filter { !it.isDeleted && it.voucherType == targetType }
            val maxSuffix = matching.mapNotNull { v ->
                val raw = (v.officialDocNo?.ifBlank { null } ?: v.voucherNumber).trim()
                if (raw.startsWith(prefix, ignoreCase = true)) {
                    raw.substring(prefix.length).toIntOrNull()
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
    firmSettings: com.example.data.FirmSettingsEntity = com.example.data.FirmSettingsEntity(firmKey = "local_0"),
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

    val context = androidx.compose.ui.platform.LocalContext.current
    val txnPrefs = remember(firmSettings.firmKey, firmSettings.updatedAt) {
        com.example.ui.screens.settings.SettingsPrefsStore.loadMergedJson(
            context,
            "transaction_settings",
            firmSettings,
            "transactionSettings"
        )
    }
    val discountDuringPayments = remember(txnPrefs) { txnPrefs.optBoolean("discountDuringPayments", true) }
    val fifoPaymentLinking = remember(txnPrefs) { txnPrefs.optBoolean("fifoPaymentLinking", true) }

    val isEditMode = existingVoucher != null
    val scrollState = rememberScrollState()
    val configuredPrefix = if (isPaymentOut) firmSettings.paymentOutPrefix else firmSettings.paymentInPrefix
    val form = remember(initialParty?.id, isPaymentOut, existingVoucher?.id, configuredPrefix) {
        PaymentInFormState(
            isPaymentOut = isPaymentOut,
            existingVoucher = existingVoucher,
            initialParty = initialParty,
            allParties = allParties,
            allVouchers = allVouchers,
            configuredPrefix = configuredPrefix
        )
    }

    val filteredParties = remember(allParties, form.selectedGroup, form.searchQuery) {
        val q = form.searchQuery.trim().lowercase(Locale.getDefault())
        allParties.filter { p ->
            val groupMatch = com.example.util.ItemDisplaySanitizer.isAllPartyGroups(form.selectedGroup) ||
                p.partyGroup.equals(form.selectedGroup, ignoreCase = true)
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
        eligibleDue = form.currentOriginalDue(partyPendingInvoices),
        paidText = form.receivedText,
        discountText = form.discountText
    )
    val originalDue = settlement.eligibleDue
    val receivedVal = settlement.paidAmount
    val discountVal = settlement.discountAmount
    val totalSettled = settlement.totalSettled
    val remainingBalance = settlement.remainingBalance
    val fifoPreview = remember(partyPendingInvoices, form.linkedInvoice, totalSettled) {
        PaymentFormCalculations.computeFifoAllocationPreview(
            pendingBills = partyPendingInvoices,
            pinnedBill = form.linkedInvoice,
            totalSettled = totalSettled
        )
    }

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

                // Card 3: PAYMENT & FINANCIALS with Live Auto-Calculation & Bill-by-Bill FIFO Preview
                PaymentInFinancialsCard(
                    form = form,
                    isPaymentOut = isPaymentOut,
                    showDiscountField = discountDuringPayments || (isEditMode && discountVal > 0.009),
                    originalDue = originalDue,
                    receivedVal = receivedVal,
                    discountVal = discountVal,
                    totalSettled = totalSettled,
                    remainingBalance = remainingBalance,
                    pendingInvoices = partyPendingInvoices,
                    fifoPreview = if (fifoPaymentLinking) fifoPreview else null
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
                                fontSize = 12.sp,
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
                            fontSize = 14.sp,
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
                    fontSize = 14.sp,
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
                    fontSize = 16.sp,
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
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Secondary,
                    modifier = Modifier
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                        .testTag("payment_current_due_badge")
                )
            }
        }

        val groupOptions = remember(availableGroups) {
            com.example.util.ItemDisplaySanitizer.normalizePartyGroupOptions(availableGroups)
        }
        val groupLabel = if (com.example.util.ItemDisplaySanitizer.isAllPartyGroups(form.selectedGroup)) {
            com.example.util.ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL
        } else {
            form.selectedGroup
        }

        PiDropdownField(
            label = "Filter by Group",
            selectedDisplay = groupLabel,
            options = groupOptions,
            onSelect = { form.selectedGroup = it },
            testTag = "payment_party_group_dropdown",
            modifier = Modifier.fillMaxWidth()
        )

        // Reusable Vertical Party Search (shows selected party directly in search box; zero separate party dropdown)
        VerticalPartySearchSection(
            searchQuery = form.searchQuery,
            onSearchQueryChange = { newQuery ->
                form.searchQuery = newQuery
                if (newQuery.isBlank()) {
                    form.clearPartySelection()
                }
            },
            filteredParties = filteredParties,
            selectedPartyId = form.selectedParty?.id,
            selectedPartyName = form.selectedParty?.name.orEmpty(),
            selectedGroup = form.selectedGroup,
            placeholder = if (isPaymentOut) {
                "Type supplier name, group, mobile, or GSTIN..."
            } else {
                "Type customer name, group, mobile, or GSTIN..."
            },
            onSelectParty = onSelectParty,
            onClearSearch = { form.clearPartySelection() },
            searchFieldTestTag = "payment_in_party_search",
            resultsListTestTag = "party_search_results_list"
        )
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
    showDiscountField: Boolean = true,
    originalDue: Double,
    receivedVal: Double,
    discountVal: Double,
    totalSettled: Double,
    remainingBalance: Double,
    pendingInvoices: List<VoucherEntity> = emptyList(),
    fifoPreview: PaymentFifoPreview? = null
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
                text = if (pendingInvoices.size > 1) {
                    "Auto FIFO (${pendingInvoices.size} Bills)"
                } else {
                    "Live Calculation"
                },
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (pendingInvoices.size > 1) Primary else OnSurfaceVariant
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
            if (showDiscountField) {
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
        }

        // Quick Fill Chips for Bill 1 / All Bills
        if (originalDue > 0.009) {
            val firstBill = pendingInvoices.firstOrNull()
            val firstBillDue = firstBill?.let { PartyOutstandingEngine.effectiveBillRemaining(it) } ?: 0.0
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (pendingInvoices.size > 1 && firstBillDue > 0.009) {
                    PiQuickAmountChip(
                        label = "Bill 1 (${formatInr(firstBillDue)})",
                        testTag = "payment_quick_bill1_btn",
                        onClick = {
                            val (amt, disc) = PaymentFormCalculations.applyFullDue(firstBillDue)
                            form.receivedText = amt
                            form.discountText = disc
                        }
                    )
                }
                PiQuickAmountChip(
                    label = if (pendingInvoices.size > 1) {
                        "All Due (${formatInr(originalDue)})"
                    } else {
                        "Full Due (${formatInr(originalDue)})"
                    },
                    testTag = "payment_quick_full_due_btn",
                    onClick = {
                        val (amt, disc) = PaymentFormCalculations.applyFullDue(originalDue)
                        form.receivedText = amt
                        form.discountText = disc
                    }
                )
                PiQuickAmountChip(
                    label = "Clear",
                    testTag = "payment_quick_clear_btn",
                    onClick = {
                        val (amt, disc) = PaymentFormCalculations.applyClear()
                        form.receivedText = amt
                        form.discountText = disc
                    }
                )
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
                    text = when {
                        pendingInvoices.size > 1 -> "Total Pending (${pendingInvoices.size} Bills):"
                        isPaymentOut -> "Original Bill Due:"
                        else -> "Original Invoice Due:"
                    },
                    fontSize = 12.sp,
                    color = OnSurfaceVariant
                )
                Text(
                    text = formatInr(originalDue),
                    fontSize = 14.sp,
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
                        fontSize = 12.sp,
                        color = OnSurfaceVariant
                    )
                    Text(
                        text = formatInr(receivedVal),
                        fontSize = 14.sp,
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
                        fontSize = 12.sp,
                        color = OnSurfaceVariant
                    )
                    Text(
                        text = formatInr(discountVal),
                        fontSize = 14.sp,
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
                    fontSize = 14.sp,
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

        // Live Bill-by-Bill FIFO Clearing Preview (Bill 1 clears first, then Bill 2...)
        if (fifoPreview != null && fifoPreview.rows.isNotEmpty()) {
            FifoBillAllocationPreviewCard(
                preview = fifoPreview,
                hasPinnedBill = form.linkedInvoice != null
            )
        }
    }
}

@Composable
private fun PiQuickAmountChip(
    label: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = SurfaceContainer,
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier.testTag(testTag)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = Primary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun FifoBillAllocationPreviewCard(
    preview: PaymentFifoPreview,
    hasPinnedBill: Boolean
) {
    val cardShape = RoundedCornerShape(9.dp)
    val visibleRows = preview.rows.take(5)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(Color(0xFFF8FAFC))
            .border(1.dp, SlateBorder, cardShape)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("payment_fifo_preview_card"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (hasPinnedBill) "BILL CLEARING ORDER (SELECTED → FIFO)" else "BILL-BY-BILL CLEARING (BILL 1 → BILL 2)",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = Primary
            )
            if (preview.totalAllocated > 0.009) {
                Text(
                    text = "${preview.clearedBillsCount} Cleared",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = PiEmeraldDark
                )
            }
        }

        visibleRows.forEachIndexed { idx, row ->
            val (badgeBg, badgeTextColor, badgeLabel) = when (row.stage) {
                BillAllocationStage.CLEARED -> Triple(PiEmeraldSoftBg, PiEmeraldDark, "CLEARED")
                BillAllocationStage.PARTIAL -> Triple(PiAmberSoftBg, PiAmberDark, "PARTIAL")
                BillAllocationStage.UNTOUCHED -> Triple(SurfaceContainer, OnSurfaceVariant, "PENDING")
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color.White)
                    .border(1.dp, PiDivider, RoundedCornerShape(7.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .semantics(mergeDescendants = true) {}
                    .testTag("payment_fifo_row_${idx + 1}"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = if (row.stage == BillAllocationStage.CLEARED) PiEmeraldSoftBg else SurfaceContainer
                    ) {
                        Text(
                            text = "Bill ${idx + 1}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (row.stage == BillAllocationStage.CLEARED) PiEmeraldDark else Primary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = row.billNumber,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (row.billDateLabel.isNotBlank()) {
                                "${row.billDateLabel} • Due ${formatInr(row.originalDue)}"
                            } else {
                                "Due ${formatInr(row.originalDue)}"
                            },
                            fontSize = 11.sp,
                            color = OnSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    Surface(
                        shape = CircleShape,
                        color = badgeBg
                    ) {
                        Text(
                            text = badgeLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeTextColor,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    val detailText = when (row.stage) {
                        BillAllocationStage.CLEARED -> "Paid ${formatInr(row.allocatedAmount)}"
                        BillAllocationStage.PARTIAL -> "Paid ${formatInr(row.allocatedAmount)} • Left ${formatInr(row.postRemainingDue)}"
                        BillAllocationStage.UNTOUCHED -> "Left ${formatInr(row.originalDue)}"
                    }
                    Text(
                        text = detailText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = when (row.stage) {
                            BillAllocationStage.CLEARED -> PiEmeraldDark
                            BillAllocationStage.PARTIAL -> PiAmberDark
                            BillAllocationStage.UNTOUCHED -> OnSurfaceVariant
                        }
                    )
                }
            }
        }

        if (preview.rows.size > visibleRows.size) {
            Text(
                text = "+ ${preview.rows.size - visibleRows.size} more pending bills in queue",
                fontSize = 11.sp,
                color = OnSurfaceVariant
            )
        }
        if (preview.unallocatedAdvance > 0.009) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(7.dp))
                    .background(PiPurpleSoftBg)
                    .border(1.dp, PiPurpleBorder, RoundedCornerShape(7.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Excess After Clearing All Bills (Advance):",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PiPurpleDark
                )
                Text(
                    text = formatInr(preview.unallocatedAdvance),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = PiPurpleDark
                )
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
                        fontSize = 12.sp,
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
                        fontSize = 12.sp,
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
                        fontSize = 12.sp,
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
                label = if (isPaymentOut) "Allocation (Purchase Bills)" else "Allocation (Sale Invoices)",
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
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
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
                fontSize = 12.sp,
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
                            fontSize = 14.sp,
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
    testTag: String? = null,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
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
                    .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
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
                        text = { Text(option, fontSize = 14.sp) },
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
private fun PiInvoiceDropdownField(
    label: String,
    selectedInvoice: VoucherEntity?,
    pendingInvoices: List<VoucherEntity>,
    modifier: Modifier = Modifier,
    onSelect: (VoucherEntity?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val displayLabel = selectedInvoice?.let {
        val rem = PartyOutstandingEngine.effectiveBillRemaining(it)
        "${DateAndSeriesUtils.resolveDisplayDocNo(it)} (${formatInr(rem)} Due)"
    } ?: when {
        pendingInvoices.size > 1 -> "Auto FIFO (Bill 1 → Bill ${pendingInvoices.size})"
        pendingInvoices.size == 1 -> "Auto FIFO (${DateAndSeriesUtils.resolveDisplayDocNo(pendingInvoices.first())})"
        else -> "-- Advance / On-Account --"
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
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
                    .testTag("payment_bill_allocation_dropdown")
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
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (pendingInvoices.isNotEmpty()) {
                                "Auto Bill-by-Bill (Bill 1 → Bill ${pendingInvoices.size})"
                            } else {
                                "-- Advance / On-Account --"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    onClick = {
                        onSelect(null)
                        expanded = false
                    }
                )
                pendingInvoices.forEachIndexed { idx, inv ->
                    val rem = PartyOutstandingEngine.effectiveBillRemaining(inv)
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Bill ${idx + 1}: ${DateAndSeriesUtils.resolveDisplayDocNo(inv)} • ${inv.dateLabel} (${formatInr(rem)} Due)",
                                fontSize = 12.sp
                            )
                        },
                        onClick = {
                            onSelect(inv)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}
