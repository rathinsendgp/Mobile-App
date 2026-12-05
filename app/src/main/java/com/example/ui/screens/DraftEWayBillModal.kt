package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.EWayBillMeta
import com.example.data.PartyEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateMuted
import com.example.viewmodel.formatInr
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val EwbModalHeaderNavy = Color(0xFF0F172A)
private val EwbModalBodyBg = Color(0xFFF8FAFC)
private val EwbModalSectionTitle = Color(0xFF0F172A)
private val EwbModalLabelText = Color(0xFF475569)
private val EwbModalActionBlue = Color(0xFF1D4ED8)
private val EwbModalFieldBorder = Color(0xFFCBD5E1)

private val EwbDocTypeChoices = listOf(
    "INV - Tax Invoice",
    "CHL - Delivery Challan",
    "BIL - Bill of Supply",
    "CNT - Credit Note",
    "OTH - Others"
)

private val EwbSubSupplyChoices = listOf(
    "1 - Supply (Regular Sale)",
    "2 - Import",
    "3 - Export",
    "4 - Job Work",
    "5 - For Own Use",
    "6 - Job Work Returns",
    "7 - Sales Return",
    "8 - Others"
)

private val EwbTransportModeChoices = listOf("Road", "Rail", "Air", "Ship")
private val EwbVehicleTypeChoices = listOf("Regular", "ODC")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DraftEWayBillModal(
    prefillSource: VoucherEntity?,
    parties: List<PartyEntity>,
    onDismiss: () -> Unit,
    onSave: (
        party: PartyEntity?,
        partyNameFallback: String,
        ewbNumber: String,
        dateLabel: String,
        validUntilLabel: String,
        totalValue: Double,
        isDraft: Boolean,
        meta: EWayBillMeta
    ) -> Unit
) {
    val matchedInitialParty = remember(prefillSource?.id, parties) {
        prefillSource?.let { src ->
            parties.firstOrNull {
                (src.partyId > 0L && it.id == src.partyId) ||
                    it.name.equals(src.partyName, ignoreCase = true)
            }
        }
    }

    val defaultDateStr = remember(prefillSource?.dateLabel) {
        prefillSource?.dateLabel?.takeIf { it.isNotBlank() }
            ?: SimpleDateFormat("MM/dd/yyyy", Locale.US).format(Date())
    }

    val initialTaxSplit = remember(prefillSource?.id) {
        val total = prefillSource?.amount ?: 0.0
        if (total <= 0.0) {
            Triple("0", "0", "0")
        } else {
            val gstPct = (prefillSource?.gstPercent ?: 18).coerceAtLeast(0)
            val taxable = total / (1.0 + gstPct / 100.0)
            val totalTax = (total - taxable).coerceAtLeast(0.0)
            val halfTax = totalTax / 2.0
            Triple(
                String.format(Locale.US, "%.2f", taxable),
                String.format(Locale.US, "%.2f", halfTax),
                String.format(Locale.US, "%.2f", halfTax)
            )
        }
    }

    // Section 1: Document & Supply Details
    var docType by remember {
        mutableStateOf(
            when (prefillSource?.voucherType) {
                VoucherType.DELIVERY_CHALLAN -> "CHL - Delivery Challan"
                VoucherType.CREDIT_NOTE -> "CNT - Credit Note"
                else -> "INV - Tax Invoice"
            }
        )
    }
    var docNumber by remember {
        mutableStateOf(
            prefillSource?.voucherNumber?.removePrefix("#")?.ifBlank { "INV-2929" } ?: "INV-2929"
        )
    }
    var docDate by remember { mutableStateOf(defaultDateStr) }
    var subSupplyType by remember {
        mutableStateOf(
            if (prefillSource?.voucherType == VoucherType.CREDIT_NOTE) {
                "7 - Sales Return"
            } else {
                "1 - Supply (Regular Sale)"
            }
        )
    }

    // Section 2: Recipient / Consignee (To) Details
    var selectedParty by remember { mutableStateOf(matchedInitialParty) }
    var recipientTradeName by remember {
        mutableStateOf(matchedInitialParty?.name ?: prefillSource?.partyName ?: "")
    }
    var recipientGstin by remember {
        mutableStateOf(matchedInitialParty?.gstin?.ifBlank { "URP" } ?: "URP")
    }
    var destinationPlace by remember {
        mutableStateOf(matchedInitialParty?.area ?: "")
    }
    var toPinCode by remember { mutableStateOf("700001") }
    var stateCode by remember { mutableStateOf("19") }
    var partyPickerExpanded by remember { mutableStateOf(false) }

    // Section 3: Transporter & Part-B Details
    var transportMode by remember { mutableStateOf("Road") }
    var approxDistanceKm by remember { mutableStateOf("100") }
    var vehicleType by remember { mutableStateOf("Regular") }
    var vehicleRegistrationNo by remember { mutableStateOf("") }
    var transporterNameOrId by remember { mutableStateOf("") }

    // Section 4: Tax Valuation & Totals
    var taxableText by remember { mutableStateOf(initialTaxSplit.first) }
    var cgstText by remember { mutableStateOf(initialTaxSplit.second) }
    var sgstText by remember { mutableStateOf(initialTaxSplit.third) }
    var igstText by remember { mutableStateOf("0") }

    var showDatePicker by remember { mutableStateOf(false) }

    val taxableVal = taxableText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val cgstVal = cgstText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val sgstVal = sgstText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val igstVal = igstText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val totalInvoiceValue = taxableVal + cgstVal + sgstVal + igstVal

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f))
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = EwbModalBodyBg,
                shadowElevation = 12.dp,
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .heightIn(max = 860.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // 1. Dark Navy Header Bar matching screenshot
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(EwbModalHeaderNavy)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalShipping,
                                contentDescription = null,
                                tint = Color(0xFF93C5FD),
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = "Draft / New E-Way Bill",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(32.dp)
                                .clickable(onClick = onDismiss)
                                .testTag("draft_ewb_close_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = Color(0xFF94A3B8),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // 2. Scrollable 4-Card Form Body
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // CARD 1: 1. DOCUMENT & SUPPLY DETAILS
                        EwbFormSectionCard(title = "1. DOCUMENT & SUPPLY DETAILS") {
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                if (maxWidth >= 500.dp) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        EwbDropdownField(
                                            label = "Doc Type",
                                            selectedValue = docType,
                                            options = EwbDocTypeChoices,
                                            onSelect = { docType = it },
                                            modifier = Modifier.weight(1f)
                                        )
                                        EwbFormInputField(
                                            label = "Doc Number",
                                            value = docNumber,
                                            placeholder = "INV-2929",
                                            onValueChange = { docNumber = it },
                                            boldValue = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        EwbDateField(
                                            label = "Doc Date",
                                            value = docDate,
                                            onValueChange = { docDate = it },
                                            onCalendarClick = { showDatePicker = true },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        EwbDropdownField(
                                            label = "Doc Type",
                                            selectedValue = docType,
                                            options = EwbDocTypeChoices,
                                            onSelect = { docType = it },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            EwbFormInputField(
                                                label = "Doc Number",
                                                value = docNumber,
                                                placeholder = "INV-2929",
                                                onValueChange = { docNumber = it },
                                                boldValue = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                            EwbDateField(
                                                label = "Doc Date",
                                                value = docDate,
                                                onValueChange = { docDate = it },
                                                onCalendarClick = { showDatePicker = true },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }

                            EwbDropdownField(
                                label = "Sub-Supply Type",
                                selectedValue = subSupplyType,
                                options = EwbSubSupplyChoices,
                                onSelect = { subSupplyType = it },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        // CARD 2: 2. RECIPIENT / CONSIGNEE (TO) DETAILS
                        EwbFormSectionCard(
                            title = "2. RECIPIENT / CONSIGNEE (TO) DETAILS",
                            headerTrailing = if (parties.isNotEmpty()) {
                                {
                                    Box {
                                        Surface(
                                            onClick = { partyPickerExpanded = true },
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color(0xFFEFF6FF),
                                            border = BorderStroke(1.dp, Color(0xFFBFDBFE))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Text(
                                                    text = "Pick Saved Party",
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = EwbModalActionBlue
                                                )
                                                Icon(
                                                    imageVector = Icons.Rounded.ExpandMore,
                                                    contentDescription = null,
                                                    tint = EwbModalActionBlue,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                        DropdownMenu(
                                            expanded = partyPickerExpanded,
                                            onDismissRequest = { partyPickerExpanded = false }
                                        ) {
                                            parties.forEach { p ->
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = "${p.name} (${p.area})",
                                                            fontSize = 12.sp
                                                        )
                                                    },
                                                    onClick = {
                                                        selectedParty = p
                                                        recipientTradeName = p.name
                                                        recipientGstin = p.gstin.ifBlank { "URP" }
                                                        destinationPlace = p.area
                                                        if (p.gstin.length >= 2 && p.gstin.take(2).all { it.isDigit() }) {
                                                            stateCode = p.gstin.take(2)
                                                        }
                                                        partyPickerExpanded = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            } else null
                        ) {
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                if (maxWidth >= 460.dp) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        EwbFormInputField(
                                            label = "Recipient Trade Name",
                                            value = recipientTradeName,
                                            placeholder = "e.g. Shree Krishna Enterprises",
                                            onValueChange = {
                                                recipientTradeName = it
                                                if (selectedParty != null && !selectedParty!!.name.equals(it, ignoreCase = true)) {
                                                    selectedParty = null
                                                }
                                            },
                                            modifier = Modifier.weight(1.05f)
                                        )
                                        EwbFormInputField(
                                            label = "Recipient GSTIN (or URP)",
                                            value = recipientGstin,
                                            placeholder = "URP",
                                            capitalization = KeyboardCapitalization.Characters,
                                            onValueChange = { recipientGstin = it.uppercase(Locale.getDefault()).take(15) },
                                            modifier = Modifier.weight(0.95f)
                                        )
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        EwbFormInputField(
                                            label = "Recipient Trade Name",
                                            value = recipientTradeName,
                                            placeholder = "e.g. Shree Krishna Enterprises",
                                            onValueChange = {
                                                recipientTradeName = it
                                                if (selectedParty != null && !selectedParty!!.name.equals(it, ignoreCase = true)) {
                                                    selectedParty = null
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        EwbFormInputField(
                                            label = "Recipient GSTIN (or URP)",
                                            value = recipientGstin,
                                            placeholder = "URP",
                                            capitalization = KeyboardCapitalization.Characters,
                                            onValueChange = { recipientGstin = it.uppercase(Locale.getDefault()).take(15) },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }

                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                if (maxWidth >= 460.dp) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        EwbFormInputField(
                                            label = "Destination Place",
                                            value = destinationPlace,
                                            placeholder = "e.g. Kolkata",
                                            onValueChange = { destinationPlace = it },
                                            modifier = Modifier.weight(1f)
                                        )
                                        EwbFormInputField(
                                            label = "To PIN Code (6 digits)",
                                            value = toPinCode,
                                            placeholder = "700001",
                                            keyboardType = KeyboardType.Number,
                                            onValueChange = { raw ->
                                                toPinCode = raw.filter { it.isDigit() }.take(6)
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        EwbFormInputField(
                                            label = "State Code",
                                            value = stateCode,
                                            placeholder = "19",
                                            keyboardType = KeyboardType.Number,
                                            onValueChange = { raw ->
                                                stateCode = raw.filter { it.isDigit() }.take(2)
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        EwbFormInputField(
                                            label = "Destination Place",
                                            value = destinationPlace,
                                            placeholder = "e.g. Kolkata",
                                            onValueChange = { destinationPlace = it },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            EwbFormInputField(
                                                label = "To PIN Code (6 digits)",
                                                value = toPinCode,
                                                placeholder = "700001",
                                                keyboardType = KeyboardType.Number,
                                                onValueChange = { raw ->
                                                    toPinCode = raw.filter { it.isDigit() }.take(6)
                                                },
                                                modifier = Modifier.weight(1.2f)
                                            )
                                            EwbFormInputField(
                                                label = "State Code",
                                                value = stateCode,
                                                placeholder = "19",
                                                keyboardType = KeyboardType.Number,
                                                onValueChange = { raw ->
                                                    stateCode = raw.filter { it.isDigit() }.take(2)
                                                },
                                                modifier = Modifier.weight(0.8f)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // CARD 3: 3. TRANSPORTER & PART-B DETAILS
                        EwbFormSectionCard(title = "3. TRANSPORTER & PART-B DETAILS") {
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                if (maxWidth >= 460.dp) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        EwbDropdownField(
                                            label = "Transport Mode",
                                            selectedValue = transportMode,
                                            options = EwbTransportModeChoices,
                                            onSelect = { transportMode = it },
                                            modifier = Modifier.weight(1f)
                                        )
                                        EwbFormInputField(
                                            label = "Approx Distance (KM)",
                                            value = approxDistanceKm,
                                            placeholder = "100",
                                            keyboardType = KeyboardType.Number,
                                            onValueChange = { raw ->
                                                approxDistanceKm = raw.filter { it.isDigit() }.take(5)
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        EwbDropdownField(
                                            label = "Vehicle Type",
                                            selectedValue = vehicleType,
                                            options = EwbVehicleTypeChoices,
                                            onSelect = { vehicleType = it },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            EwbDropdownField(
                                                label = "Transport Mode",
                                                selectedValue = transportMode,
                                                options = EwbTransportModeChoices,
                                                onSelect = { transportMode = it },
                                                modifier = Modifier.weight(1f)
                                            )
                                            EwbDropdownField(
                                                label = "Vehicle Type",
                                                selectedValue = vehicleType,
                                                options = EwbVehicleTypeChoices,
                                                onSelect = { vehicleType = it },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        EwbFormInputField(
                                            label = "Approx Distance (KM)",
                                            value = approxDistanceKm,
                                            placeholder = "100",
                                            keyboardType = KeyboardType.Number,
                                            onValueChange = { raw ->
                                                approxDistanceKm = raw.filter { it.isDigit() }.take(5)
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }

                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                if (maxWidth >= 460.dp) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        EwbFormInputField(
                                            label = "Vehicle Registration No",
                                            value = vehicleRegistrationNo,
                                            placeholder = "E.G. WB12AB1234",
                                            capitalization = KeyboardCapitalization.Characters,
                                            onValueChange = { vehicleRegistrationNo = it.uppercase(Locale.getDefault()) },
                                            modifier = Modifier.weight(1f)
                                        )
                                        EwbFormInputField(
                                            label = "Transporter Name / ID",
                                            value = transporterNameOrId,
                                            placeholder = "e.g. VRL Logistics",
                                            onValueChange = { transporterNameOrId = it },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        EwbFormInputField(
                                            label = "Vehicle Registration No",
                                            value = vehicleRegistrationNo,
                                            placeholder = "E.G. WB12AB1234",
                                            capitalization = KeyboardCapitalization.Characters,
                                            onValueChange = { vehicleRegistrationNo = it.uppercase(Locale.getDefault()) },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        EwbFormInputField(
                                            label = "Transporter Name / ID",
                                            value = transporterNameOrId,
                                            placeholder = "e.g. VRL Logistics",
                                            onValueChange = { transporterNameOrId = it },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }

                        // CARD 4: 4. TAX VALUATION & TOTALS
                        EwbFormSectionCard(title = "4. TAX VALUATION & TOTALS") {
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                if (maxWidth >= 480.dp) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        EwbFormInputField(
                                            label = "Taxable Value (₹)",
                                            value = taxableText,
                                            placeholder = "0",
                                            keyboardType = KeyboardType.Decimal,
                                            onValueChange = { taxableText = it },
                                            modifier = Modifier.weight(1f)
                                        )
                                        EwbFormInputField(
                                            label = "CGST (₹)",
                                            value = cgstText,
                                            placeholder = "0",
                                            keyboardType = KeyboardType.Decimal,
                                            onValueChange = { cgstText = it },
                                            modifier = Modifier.weight(1f)
                                        )
                                        EwbFormInputField(
                                            label = "SGST (₹)",
                                            value = sgstText,
                                            placeholder = "0",
                                            keyboardType = KeyboardType.Decimal,
                                            onValueChange = { sgstText = it },
                                            modifier = Modifier.weight(1f)
                                        )
                                        EwbFormInputField(
                                            label = "IGST (₹)",
                                            value = igstText,
                                            placeholder = "0",
                                            keyboardType = KeyboardType.Decimal,
                                            onValueChange = { igstText = it },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            EwbFormInputField(
                                                label = "Taxable Value (₹)",
                                                value = taxableText,
                                                placeholder = "0",
                                                keyboardType = KeyboardType.Decimal,
                                                onValueChange = { taxableText = it },
                                                modifier = Modifier.weight(1f)
                                            )
                                            EwbFormInputField(
                                                label = "CGST (₹)",
                                                value = cgstText,
                                                placeholder = "0",
                                                keyboardType = KeyboardType.Decimal,
                                                onValueChange = { cgstText = it },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            EwbFormInputField(
                                                label = "SGST (₹)",
                                                value = sgstText,
                                                placeholder = "0",
                                                keyboardType = KeyboardType.Decimal,
                                                onValueChange = { sgstText = it },
                                                modifier = Modifier.weight(1f)
                                            )
                                            EwbFormInputField(
                                                label = "IGST (₹)",
                                                value = igstText,
                                                placeholder = "0",
                                                keyboardType = KeyboardType.Decimal,
                                                onValueChange = { igstText = it },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(
                                color = SlateBorder.copy(alpha = 0.65f),
                                modifier = Modifier.padding(top = 4.dp)
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Total Invoice / Challan Value:",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EwbModalSectionTitle
                                )
                                Text(
                                    text = formatInr(totalInvoiceValue).replace("₹ ", "₹"),
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EwbModalSectionTitle
                                )
                            }
                        }
                    }

                    // 3. Bottom Action Footer Bar ([Cancel] [Save E-Way Bill])
                    HorizontalDivider(color = SlateBorder)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White)
                            .padding(horizontal = 16.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(7.dp),
                            border = BorderStroke(1.dp, EwbModalFieldBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.White,
                                contentColor = EwbModalSectionTitle
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp),
                            modifier = Modifier.testTag("draft_ewb_cancel_btn")
                        ) {
                            Text(
                                text = "Cancel",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        Button(
                            onClick = {
                                val resolvedDist = (approxDistanceKm.toIntOrNull() ?: 100).coerceAtLeast(1)
                                val resolvedDocNo = docNumber.trim().ifBlank { "INV-2929" }
                                val resolvedPartyFallback = recipientTradeName.trim()
                                    .ifBlank { prefillSource?.partyName ?: "CASH CUSTOMER" }
                                val matchingParty = selectedParty ?: parties.firstOrNull {
                                    it.name.equals(resolvedPartyFallback, ignoreCase = true)
                                }
                                onSave(
                                    matchingParty,
                                    resolvedPartyFallback,
                                    "",
                                    docDate.trim(),
                                    "Pending NIC",
                                    totalInvoiceValue,
                                    true,
                                    EWayBillMeta(
                                        docType = docType,
                                        docNumber = resolvedDocNo,
                                        fromPin = "713201",
                                        toPin = toPinCode.ifBlank { "700001" },
                                        distanceKm = resolvedDist,
                                        transportMode = transportMode,
                                        vehicleNumber = vehicleRegistrationNo.trim().uppercase(Locale.getDefault()),
                                        transporterId = transporterNameOrId.trim(),
                                        subSupplyType = subSupplyType,
                                        recipientGstin = recipientGstin.trim().ifBlank { "URP" }.uppercase(Locale.getDefault()),
                                        destinationPlace = destinationPlace.trim(),
                                        stateCode = stateCode.ifBlank { "19" },
                                        vehicleType = vehicleType,
                                        taxableValue = taxableVal,
                                        cgst = cgstVal,
                                        sgst = sgstVal,
                                        igst = igstVal
                                    )
                                )
                            },
                            shape = RoundedCornerShape(7.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EwbModalActionBlue,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 9.dp),
                            modifier = Modifier.testTag("draft_ewb_save_btn")
                        ) {
                            Text(
                                text = "Save E-Way Bill",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            docDate = SimpleDateFormat("MM/dd/yyyy", Locale.US).format(Date(millis))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("OK", fontWeight = FontWeight.Bold, color = EwbModalActionBlue)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun EwbFormSectionCard(
    title: String,
    headerTrailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = EwbModalSectionTitle,
                    letterSpacing = 0.35.sp
                )
                headerTrailing?.invoke()
            }
            content()
        }
    }
}

@Composable
private fun EwbDropdownField(
    label: String,
    selectedValue: String,
    options: List<String>,
    modifier: Modifier = Modifier,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = EwbModalLabelText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box(modifier = Modifier.fillMaxWidth()) {
            Surface(
                onClick = { expanded = true },
                shape = RoundedCornerShape(7.dp),
                color = Color.White,
                border = BorderStroke(1.dp, EwbModalFieldBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedValue,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Normal,
                        color = EwbModalSectionTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = EwbModalSectionTitle,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = option,
                                fontSize = 12.5.sp,
                                fontWeight = if (option == selectedValue) FontWeight.Bold else FontWeight.Normal
                            )
                        },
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
private fun EwbFormInputField(
    label: String,
    value: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    boldValue: Boolean = false,
    onValueChange: (String) -> Unit
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = EwbModalLabelText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Surface(
            shape = RoundedCornerShape(7.dp),
            color = Color.White,
            border = BorderStroke(1.dp, EwbModalFieldBorder),
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 12.sp,
                        color = SlateMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = keyboardType,
                        capitalization = capitalization
                    ),
                    cursorBrush = SolidColor(EwbModalActionBlue),
                    textStyle = TextStyle(
                        fontFamily = InterFontFamily,
                        fontSize = 12.5.sp,
                        fontWeight = if (boldValue) FontWeight.Bold else FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun EwbDateField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit,
    onCalendarClick: () -> Unit
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = EwbModalLabelText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Surface(
            shape = RoundedCornerShape(7.dp),
            color = Color.White,
            border = BorderStroke(1.dp, EwbModalFieldBorder),
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = "MM/DD/YYYY",
                            fontSize = 12.sp,
                            color = SlateMuted
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = true,
                        cursorBrush = SolidColor(EwbModalActionBlue),
                        textStyle = TextStyle(
                            fontFamily = InterFontFamily,
                            fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = "Pick Doc Date",
                    tint = EwbModalSectionTitle,
                    modifier = Modifier
                        .size(15.dp)
                        .clickable(onClick = onCalendarClick)
                )
            }
        }
    }
}
