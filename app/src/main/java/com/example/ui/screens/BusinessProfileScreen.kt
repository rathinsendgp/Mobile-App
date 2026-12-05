package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.components.BuildXBottomBarContainer
import com.example.ui.components.BuildXTopBar
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.BlueSoftBorder
import com.example.ui.theme.CardStroke
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.OnSurface
import com.example.ui.theme.PayableAccentRed
import com.example.ui.theme.PayableBg
import com.example.ui.theme.Primary
import com.example.ui.theme.ReceivableBadgeBg
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableSubText
import com.example.ui.theme.ReceivableText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateLight
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface as PageSurface
import com.example.ui.theme.SurfaceContainer
import com.example.viewmodel.BankAccountProfile
import com.example.viewmodel.CompanyProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val NavyActionColor = Color(0xFF0F2B46)

private val BusinessTypes = listOf(
    "Distributor",
    "Retailer",
    "Wholesaler",
    "Manufacturer",
    "Service Provider",
    "Trader"
)

private val BusinessCategories = listOf(
    "General Store",
    "Cosmetics & Beauty",
    "FMCG & Grocery",
    "Electronics & Mobiles",
    "Hardware & Sanitary",
    "Pharmacy & Medical",
    "Apparel & Textiles",
    "Other"
)

private val IndianGstStates = listOf(
    "West Bengal (19)",
    "Maharashtra (27)",
    "Delhi (07)",
    "Karnataka (29)",
    "Tamil Nadu (33)",
    "Gujarat (24)",
    "Uttar Pradesh (09)",
    "Rajasthan (08)",
    "Bihar (10)",
    "Jharkhand (20)",
    "Odisha (21)",
    "Assam (18)",
    "Telangana (36)",
    "Andhra Pradesh (37)",
    "Kerala (32)",
    "Punjab (03)",
    "Haryana (06)",
    "Madhya Pradesh (23)"
)

@Composable
fun BusinessProfileScreen(
    company: CompanyProfile,
    isNewFirm: Boolean = false,
    onBack: () -> Unit,
    onSaveProfile: (CompanyProfile) -> Unit,
    onUpdateBankAccounts: (List<BankAccountProfile>, String?) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val listState = rememberLazyListState()

    var name by remember(company.id, isNewFirm, company.name) { mutableStateOf(company.name) }
    var phone by remember(company.id, isNewFirm, company.phone) { mutableStateOf(company.phone) }
    var gstin by remember(company.id, isNewFirm, company.gstin) { mutableStateOf(company.gstin) }
    var email by remember(company.id, isNewFirm, company.email) { mutableStateOf(company.email) }
    var businessType by remember(company.id, isNewFirm, company.businessType) { mutableStateOf(company.businessType) }
    var businessCategory by remember(company.id, isNewFirm, company.businessCategory) { mutableStateOf(company.businessCategory) }
    var fullAddress by remember(company.id, isNewFirm, company.fullAddress) { mutableStateOf(company.fullAddress) }
    var city by remember(company.id, isNewFirm, company.city) { mutableStateOf(company.city) }
    var pincode by remember(company.id, isNewFirm, company.pincode) { mutableStateOf(company.pincode) }
    var state by remember(company.id, isNewFirm, company.state) { mutableStateOf(company.state) }
    var logoUri by remember(company.id, isNewFirm) { mutableStateOf(company.logoUri) }
    var signatureUri by remember(company.id, isNewFirm) { mutableStateOf(company.signatureUri) }
    var bankAccounts by remember(company.id, isNewFirm, company.bankAccounts) {
        mutableStateOf(company.bankAccounts)
    }

    var nameError by remember { mutableStateOf<String?>(null) }
    var phoneError by remember { mutableStateOf<String?>(null) }

    var showBankDialog by remember { mutableStateOf(false) }
    var editingBankTarget by remember { mutableStateOf<BankAccountProfile?>(null) }
    var deleteBankTarget by remember { mutableStateOf<BankAccountProfile?>(null) }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { pickedUri ->
        if (pickedUri != null) {
            val fileKey = if (isNewFirm) "business_logo_new_${System.currentTimeMillis()}" else "business_logo_${company.id}"
            val savedPath = copyPickedImageToInternalStorage(context, pickedUri, fileKey)
            if (savedPath != null) {
                logoUri = savedPath
                onShowFeedback("Business logo updated")
            } else {
                onShowFeedback("Unable to read selected image")
            }
        }
    }

    val signaturePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { pickedUri ->
        if (pickedUri != null) {
            val fileKey = if (isNewFirm) "business_signature_new_${System.currentTimeMillis()}" else "business_signature_${company.id}"
            val savedPath = copyPickedImageToInternalStorage(context, pickedUri, fileKey)
            if (savedPath != null) {
                signatureUri = savedPath
                onShowFeedback("Authorized signature updated")
            } else {
                onShowFeedback("Unable to read selected signature image")
            }
        }
    }

    fun submitSaveProfile() {
        val cleanName = name.trim()
        val cleanPhone = phone.trim()
        if (cleanName.isEmpty()) {
            nameError = "Business / Company Name is required"
            onShowFeedback("Please enter Business / Company Name")
            return
        }
        if (cleanPhone.length < 10) {
            phoneError = "Enter a valid 10-digit phone number"
            onShowFeedback("Please enter a valid Phone Number")
            return
        }
        onSaveProfile(
            company.copy(
                name = cleanName,
                phone = cleanPhone,
                gstin = gstin.trim().uppercase(Locale.getDefault()),
                email = email.trim(),
                businessType = businessType,
                businessCategory = businessCategory,
                fullAddress = fullAddress.trim(),
                city = city.trim(),
                pincode = pincode.trim(),
                state = state,
                logoUri = logoUri,
                signatureUri = signatureUri,
                bankAccounts = bankAccounts
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageSurface)
            .imePadding()
    ) {
        BuildXTopBar(
            title = if (isNewFirm) "Add New Firm" else "Business Profile",
            subtitle = "${name.ifBlank { if (isNewFirm) "New Legal Entity" else company.name }} • $state",
            badgeText = if (isNewFirm) "NEW FIRM" else "COMPANY & BANK",
            onBack = onBack,
            backTestTag = "business_profile_back_btn"
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
                    .mouseVerticalDragScroll(listState)
                    .lazyColumnScrollbar(listState)
                    .testTag("business_profile_list"),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // 1. BUSINESS IDENTITY & MEDIA
                item {
                    ProfileSectionCard(
                        title = "BUSINESS IDENTITY & MEDIA",
                        icon = Icons.Rounded.Image
                    ) {
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val isWide = maxWidth >= 520.dp
                            if (isWide) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    MediaUploadBox(
                                        title = "BUSINESS LOGO",
                                        placeholder = "No Logo",
                                        buttonLabel = "Upload Logo",
                                        helperText = "PNG, JPG or WebP (Appears on Bills)",
                                        imagePath = logoUri,
                                        icon = Icons.Rounded.Image,
                                        onUploadClick = {
                                            logoPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        onClearClick = { logoUri = null },
                                        testTag = "upload_logo_btn",
                                        modifier = Modifier.weight(1f)
                                    )
                                    MediaUploadBox(
                                        title = "AUTHORIZED SIGNATURE",
                                        placeholder = "No Signature",
                                        buttonLabel = "Upload Signature",
                                        helperText = "Transparent PNG recommended",
                                        imagePath = signatureUri,
                                        icon = Icons.Rounded.Draw,
                                        onUploadClick = {
                                            signaturePicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        onClearClick = { signatureUri = null },
                                        testTag = "upload_signature_btn",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    MediaUploadBox(
                                        title = "BUSINESS LOGO",
                                        placeholder = "No Logo",
                                        buttonLabel = "Upload Logo",
                                        helperText = "PNG, JPG or WebP (Appears on Bills)",
                                        imagePath = logoUri,
                                        icon = Icons.Rounded.Image,
                                        onUploadClick = {
                                            logoPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        onClearClick = { logoUri = null },
                                        testTag = "upload_logo_btn",
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    MediaUploadBox(
                                        title = "AUTHORIZED SIGNATURE",
                                        placeholder = "No Signature",
                                        buttonLabel = "Upload Signature",
                                        helperText = "Transparent PNG recommended",
                                        imagePath = signatureUri,
                                        icon = Icons.Rounded.Draw,
                                        onUploadClick = {
                                            signaturePicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        onClearClick = { signatureUri = null },
                                        testTag = "upload_signature_btn",
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. BUSINESS & TAX DETAILS
                item {
                    ProfileSectionCard(
                        title = "BUSINESS & TAX DETAILS",
                        icon = Icons.Rounded.Business
                    ) {
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val isWide = maxWidth >= 460.dp
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (isWide) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        ProfileTextField(
                                            label = "Business / Company Name *",
                                            value = name,
                                            onValueChange = {
                                                name = it
                                                nameError = null
                                            },
                                            placeholder = "e.g. BLUEBIRD ENTERPRISE",
                                            errorText = nameError,
                                            testTag = "profile_name_input",
                                            modifier = Modifier.weight(1f)
                                        )
                                        ProfileTextField(
                                            label = "Phone Number *",
                                            value = phone,
                                            onValueChange = { raw ->
                                                phone = raw.filter { it.isDigit() || it == '+' }.take(13)
                                                phoneError = null
                                            },
                                            placeholder = "10-digit mobile",
                                            leadingIcon = Icons.Rounded.Call,
                                            keyboardType = KeyboardType.Phone,
                                            errorText = phoneError,
                                            testTag = "profile_phone_input",
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        ProfileTextField(
                                            label = "GSTIN Number",
                                            value = gstin,
                                            onValueChange = { gstin = it.uppercase(Locale.getDefault()).take(15) },
                                            placeholder = "15-digit GSTIN",
                                            leadingIcon = Icons.Rounded.VerifiedUser,
                                            testTag = "profile_gstin_input",
                                            modifier = Modifier.weight(1f)
                                        )
                                        ProfileTextField(
                                            label = "Email ID",
                                            value = email,
                                            onValueChange = { email = it },
                                            placeholder = "business@email.com",
                                            leadingIcon = Icons.Rounded.Email,
                                            keyboardType = KeyboardType.Email,
                                            testTag = "profile_email_input",
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        ProfileDropdownField(
                                            label = "Business Type",
                                            selected = businessType,
                                            options = BusinessTypes,
                                            onSelected = { businessType = it },
                                            modifier = Modifier.weight(1f)
                                        )
                                        ProfileDropdownField(
                                            label = "Business Category",
                                            selected = businessCategory,
                                            options = BusinessCategories,
                                            onSelected = { businessCategory = it },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                } else {
                                    ProfileTextField(
                                        label = "Business / Company Name *",
                                        value = name,
                                        onValueChange = {
                                            name = it
                                            nameError = null
                                        },
                                        placeholder = "e.g. BLUEBIRD ENTERPRISE",
                                        errorText = nameError,
                                        testTag = "profile_name_input",
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    ProfileTextField(
                                        label = "Phone Number *",
                                        value = phone,
                                        onValueChange = { raw ->
                                            phone = raw.filter { it.isDigit() || it == '+' }.take(13)
                                            phoneError = null
                                        },
                                        placeholder = "10-digit mobile",
                                        leadingIcon = Icons.Rounded.Call,
                                        keyboardType = KeyboardType.Phone,
                                        errorText = phoneError,
                                        testTag = "profile_phone_input",
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    ProfileTextField(
                                        label = "GSTIN Number",
                                        value = gstin,
                                        onValueChange = { gstin = it.uppercase(Locale.getDefault()).take(15) },
                                        placeholder = "15-digit GSTIN",
                                        leadingIcon = Icons.Rounded.VerifiedUser,
                                        testTag = "profile_gstin_input",
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    ProfileTextField(
                                        label = "Email ID",
                                        value = email,
                                        onValueChange = { email = it },
                                        placeholder = "business@email.com",
                                        leadingIcon = Icons.Rounded.Email,
                                        keyboardType = KeyboardType.Email,
                                        testTag = "profile_email_input",
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        ProfileDropdownField(
                                            label = "Business Type",
                                            selected = businessType,
                                            options = BusinessTypes,
                                            onSelected = { businessType = it },
                                            modifier = Modifier.weight(1f)
                                        )
                                        ProfileDropdownField(
                                            label = "Business Category",
                                            selected = businessCategory,
                                            options = BusinessCategories,
                                            onSelected = { businessCategory = it },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. REGISTERED BUSINESS ADDRESS
                item {
                    ProfileSectionCard(
                        title = "REGISTERED BUSINESS ADDRESS",
                        icon = Icons.Rounded.LocationOn
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ProfileTextField(
                                label = "Full Business Address",
                                value = fullAddress,
                                onValueChange = { fullAddress = it },
                                placeholder = "Street, Area, Landmark",
                                singleLine = false,
                                testTag = "profile_address_input",
                                modifier = Modifier.fillMaxWidth()
                            )

                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                val isWide = maxWidth >= 460.dp
                                if (isWide) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        ProfileTextField(
                                            label = "City / Town",
                                            value = city,
                                            onValueChange = { city = it },
                                            placeholder = "City",
                                            modifier = Modifier.weight(1f)
                                        )
                                        ProfileTextField(
                                            label = "Pincode",
                                            value = pincode,
                                            onValueChange = { raw -> pincode = raw.filter { it.isDigit() }.take(6) },
                                            placeholder = "6-digit PIN",
                                            keyboardType = KeyboardType.Number,
                                            modifier = Modifier.weight(0.85f)
                                        )
                                        ProfileDropdownField(
                                            label = "State",
                                            selected = state,
                                            options = IndianGstStates,
                                            onSelected = { state = it },
                                            modifier = Modifier.weight(1.15f)
                                        )
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            ProfileTextField(
                                                label = "City / Town",
                                                value = city,
                                                onValueChange = { city = it },
                                                placeholder = "City",
                                                modifier = Modifier.weight(1f)
                                            )
                                            ProfileTextField(
                                                label = "Pincode",
                                                value = pincode,
                                                onValueChange = { raw -> pincode = raw.filter { it.isDigit() }.take(6) },
                                                placeholder = "6-digit PIN",
                                                keyboardType = KeyboardType.Number,
                                                modifier = Modifier.weight(0.9f)
                                            )
                                        }
                                        ProfileDropdownField(
                                            label = "State",
                                            selected = state,
                                            options = IndianGstStates,
                                            onSelected = { state = it },
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. BANK ACCOUNTS SECTION
                item {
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
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                val isWide = maxWidth >= 500.dp
                                if (isWide) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        BankSectionTitleRow(
                                            count = bankAccounts.size,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        BankSectionHeaderActions(
                                            onAddBank = {
                                                editingBankTarget = null
                                                showBankDialog = true
                                            }
                                        )
                                    }
                                } else {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        BankSectionTitleRow(count = bankAccounts.size)
                                        BankSectionHeaderActions(
                                            onAddBank = {
                                                editingBankTarget = null
                                                showBankDialog = true
                                            }
                                        )
                                    }
                                }
                            }

                            if (bankAccounts.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = SlateBg,
                                    border = BorderStroke(1.dp, CardStroke),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(18.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "No Bank Accounts Linked",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = OnSurface
                                        )
                                        Text(
                                            text = "Add a bank account to display IFSC & UPI QR details on Sale Invoices.",
                                            fontSize = 11.5.sp,
                                            color = SlateLight,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            } else {
                                bankAccounts.forEach { bank ->
                                    BankAccountItemCard(
                                        bank = bank,
                                        onEdit = {
                                            editingBankTarget = bank
                                            showBankDialog = true
                                        },
                                        onDelete = { deleteBankTarget = bank },
                                        onSetPrimary = {
                                            val updated = bankAccounts.map {
                                                it.copy(isPrimary = it.id == bank.id)
                                            }
                                            bankAccounts = updated
                                            onUpdateBankAccounts(updated, "${bank.accountHolderName} set as primary bank")
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sticky Bottom Action Bar (Cancel | Save Profile Details)
        BuildXBottomBarContainer {
            Surface(
                onClick = onBack,
                shape = RoundedCornerShape(10.dp),
                color = Color.White,
                border = BorderStroke(1.dp, CardStroke),
                modifier = Modifier
                    .weight(0.9f)
                    .height(44.dp)
                    .testTag("profile_cancel_btn")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "Cancel",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface
                    )
                }
            }

            Button(
                onClick = { submitSaveProfile() },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NavyActionColor,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(vertical = 10.dp),
                modifier = Modifier
                    .weight(1.4f)
                    .height(44.dp)
                    .testTag("profile_save_btn")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Save,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isNewFirm) "Save New Firm" else "Save Profile Details",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showBankDialog) {
        BankAccountEditorDialog(
            initial = editingBankTarget,
            defaultHolderName = name.ifBlank { company.name },
            hasExistingAccounts = bankAccounts.isNotEmpty(),
            onDismiss = {
                showBankDialog = false
                editingBankTarget = null
            },
            onConfirm = { saved ->
                val rawList = if (editingBankTarget == null) {
                    bankAccounts + saved
                } else {
                    bankAccounts.map { if (it.id == saved.id) saved else it }
                }
                val normalized = if (saved.isPrimary) {
                    rawList.map { it.copy(isPrimary = it.id == saved.id) }
                } else if (rawList.none { it.isPrimary } && rawList.isNotEmpty()) {
                    rawList.mapIndexed { index, item -> item.copy(isPrimary = index == 0) }
                } else {
                    rawList
                }
                bankAccounts = normalized
                onUpdateBankAccounts(
                    normalized,
                    if (editingBankTarget == null) "Bank account added" else "Bank account updated"
                )
                showBankDialog = false
                editingBankTarget = null
            }
        )
    }

    val deleteTarget = deleteBankTarget
    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteBankTarget = null },
            containerColor = Color.White,
            title = {
                Text("Remove Bank Account?", fontWeight = FontWeight.Bold, color = OnSurface)
            },
            text = {
                Text(
                    text = "Remove ${deleteTarget.accountHolderName} (A/C ${deleteTarget.accountNumber}) from Business Profile?",
                    color = SlateMuted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val remaining = bankAccounts.filterNot { it.id == deleteTarget.id }
                        val normalized = if (remaining.isNotEmpty() && remaining.none { it.isPrimary }) {
                            remaining.mapIndexed { index, item -> item.copy(isPrimary = index == 0) }
                        } else {
                            remaining
                        }
                        bankAccounts = normalized
                        onUpdateBankAccounts(normalized, "Bank account removed")
                        deleteBankTarget = null
                    }
                ) {
                    Text("Remove", color = PayableAccentRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteBankTarget = null }) {
                    Text("Cancel", color = SlateMuted)
                }
            }
        )
    }
}

@Composable
private fun ProfileSectionCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = SlateMuted,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = title,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = OnSurface,
                    letterSpacing = 0.4.sp
                )
            }
            HorizontalDivider(color = SurfaceContainer, thickness = 1.dp)
            content()
        }
    }
}

@Composable
private fun MediaUploadBox(
    title: String,
    placeholder: String,
    buttonLabel: String,
    helperText: String,
    imagePath: String?,
    icon: ImageVector,
    onUploadClick: () -> Unit,
    onClearClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, imagePath) {
        value = if (imagePath.isNullOrBlank()) null else {
            withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(imagePath)
                    if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
                }.getOrNull()
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        border = BorderStroke(1.dp, BlueSoftBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = SlateMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = title,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = SlateMuted,
                        letterSpacing = 0.3.sp
                    )
                }
                if (bitmap != null) {
                    Text(
                        text = "Remove",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PayableAccentRed,
                        modifier = Modifier.clickable(onClick = onClearClick)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SlateBg,
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.size(width = 78.dp, height = 60.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        val bmp = bitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = title,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(4.dp)
                            )
                        } else {
                            Text(
                                text = placeholder,
                                fontSize = 10.5.sp,
                                color = SlateLight,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        onClick = onUploadClick,
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardStroke),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(34.dp)
                            .testTag(testTag)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FileUpload,
                                contentDescription = null,
                                tint = OnSurface,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = buttonLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = OnSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = helperText,
                        fontSize = 10.5.sp,
                        color = SlateLight,
                        lineHeight = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    errorText: String? = null,
    testTag: String? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = SlateMuted,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = SlateMuted
            )
        }
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color.White,
            border = BorderStroke(1.dp, if (errorText != null) PayableAccentRed else SlateBorder),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (singleLine) Modifier.height(40.dp) else Modifier.heightIn(min = 56.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = if (singleLine) 0.dp else 9.dp),
                contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 12.5.sp,
                        color = SlateLight,
                        maxLines = if (singleLine) 1 else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = singleLine,
                    keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                    cursorBrush = SolidColor(Secondary),
                    textStyle = TextStyle(
                        fontFamily = InterFontFamily,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = OnSurface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
                )
            }
        }
        if (errorText != null) {
            Text(
                text = errorText,
                fontSize = 10.5.sp,
                color = PayableAccentRed
            )
        }
    }
}

@Composable
private fun ProfileDropdownField(
    label: String,
    selected: String,
    options: List<String>,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = SlateMuted
        )
        Box {
            Surface(
                onClick = { expanded = true },
                shape = RoundedCornerShape(8.dp),
                color = Color.White,
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selected,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = OnSurface,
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
                options.forEach { opt ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = opt,
                                fontSize = 13.sp,
                                fontWeight = if (opt == selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (opt == selected) Secondary else OnSurface
                            )
                        },
                        onClick = {
                            onSelected(opt)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun BankSectionTitleRow(
    count: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(BlueSoftBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.AccountBalance,
                contentDescription = null,
                tint = NavyActionColor,
                modifier = Modifier.size(18.dp)
            )
        }
        Column {
            Text(
                text = "BANK ACCOUNTS ($count)",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = OnSurface,
                letterSpacing = 0.3.sp
            )
            Text(
                text = "Add and manage multiple bank accounts linked to Cash & Bank.",
                fontSize = 11.sp,
                color = SlateLight,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BankSectionHeaderActions(
    onAddBank: () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = ReceivableBg,
            border = BorderStroke(1.dp, ReceivableBadgeBg)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircleOutline,
                    contentDescription = null,
                    tint = ReceivableSubText,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "Real-time Sync",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ReceivableText
                )
            }
        }

        Surface(
            onClick = onAddBank,
            shape = RoundedCornerShape(8.dp),
            color = NavyActionColor,
            modifier = Modifier.testTag("add_bank_account_btn")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Add Bank Account",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BankAccountItemCard(
    bank: BankAccountProfile,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSetPrimary: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = bank.accountHolderName,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = SlateBg,
                        border = BorderStroke(1.dp, CardStroke)
                    ) {
                        Text(
                            text = bank.accountType,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = SlateMuted,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        onClick = onEdit,
                        shape = RoundedCornerShape(7.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardStroke)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit bank account",
                                tint = OnSurface,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Edit",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = OnSurface
                            )
                        }
                    }

                    Surface(
                        onClick = onDelete,
                        shape = RoundedCornerShape(7.dp),
                        color = SlateBg,
                        border = BorderStroke(1.dp, CardStroke),
                        modifier = Modifier.size(28.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete bank account",
                                tint = SlateMuted,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            if (bank.isPrimary) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = NavyActionColor
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Primary Account (On Invoices & Default Statement)",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            } else {
                Surface(
                    onClick = onSetPrimary,
                    shape = RoundedCornerShape(6.dp),
                    color = BlueSoftBg,
                    border = BorderStroke(1.dp, BlueSoftBorder)
                ) {
                    Text(
                        text = "Set as Primary Account",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Secondary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = SlateBg,
                border = BorderStroke(1.dp, CardStroke),
                modifier = Modifier.fillMaxWidth()
            ) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (bank.bankName.isNotBlank()) {
                        BankMetaToken(label = "Bank", value = bank.bankName)
                    }
                    BankMetaToken(label = "A/C", value = bank.accountNumber)
                    if (bank.ifscCode.isNotBlank()) {
                        BankMetaToken(label = "IFSC", value = bank.ifscCode)
                    }
                    if (bank.branchName.isNotBlank()) {
                        BankMetaToken(label = "Branch", value = bank.branchName)
                    }
                    if (bank.upiId.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCode2,
                                contentDescription = null,
                                tint = SlateMuted,
                                modifier = Modifier.size(13.dp)
                            )
                            BankMetaToken(label = "UPI", value = bank.upiId)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BankMetaToken(label: String, value: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = "$label:",
            fontSize = 11.sp,
            color = SlateLight
        )
        Text(
            text = value,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = OnSurface,
            fontFamily = FontFamily.Monospace
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BankAccountEditorDialog(
    initial: BankAccountProfile?,
    defaultHolderName: String,
    hasExistingAccounts: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (BankAccountProfile) -> Unit
) {
    val todayFormatted = remember {
        SimpleDateFormat("MM/dd/yyyy", Locale.US).format(Date())
    }
    var displayName by remember { mutableStateOf(initial?.accountHolderName ?: "") }
    var bankName by remember { mutableStateOf(initial?.bankName ?: "") }
    var accountNumber by remember { mutableStateOf(initial?.accountNumber ?: "") }
    var ifscCode by remember { mutableStateOf(initial?.ifscCode ?: "") }
    var branchName by remember { mutableStateOf(initial?.branchName ?: "") }
    var accountType by remember { mutableStateOf(initial?.accountType ?: "Current Account") }
    var openingBalanceText by remember {
        mutableStateOf(
            if (initial == null || initial.openingBalance == 0.0) "0"
            else if (initial.openingBalance % 1.0 == 0.0) initial.openingBalance.toLong().toString()
            else initial.openingBalance.toString()
        )
    }
    var asOfDate by remember { mutableStateOf(initial?.asOfDate?.ifBlank { todayFormatted } ?: todayFormatted) }
    var upiId by remember { mutableStateOf(initial?.upiId ?: "") }
    var printUpiQrOnInvoices by remember { mutableStateOf(initial?.printUpiQrOnInvoices ?: true) }
    var showDatePicker by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .imePadding()
                .padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                border = BorderStroke(1.dp, CardStroke),
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    // Header matching screenshot: Bank Icon + Add New Bank Account + Close X
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalance,
                                contentDescription = null,
                                tint = NavyActionColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (initial == null) "Add New Bank Account" else "Edit Bank Account",
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = NavyActionColor
                            )
                        }
                        Surface(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(8.dp),
                            color = SlateBg,
                            border = BorderStroke(1.dp, CardStroke),
                            modifier = Modifier.size(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close",
                                    tint = SlateMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = SurfaceContainer, thickness = 1.dp)

                    // Row 1: Account Display Name
                    ProfileTextField(
                        label = "Account Display Name",
                        value = displayName,
                        onValueChange = { displayName = it },
                        placeholder = "e.g. HDFC Main Current",
                        testTag = "bank_display_name_input"
                    )

                    // Row 2: Bank Name * | Account Number *
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ProfileTextField(
                            label = "Bank Name *",
                            value = bankName,
                            onValueChange = { bankName = it; errorMsg = null },
                            placeholder = "e.g. HDFC Bank Ltd",
                            testTag = "bank_name_input",
                            modifier = Modifier.weight(1f)
                        )
                        ProfileTextField(
                            label = "Account Number *",
                            value = accountNumber,
                            onValueChange = { accountNumber = it.filter { ch -> ch.isDigit() }; errorMsg = null },
                            placeholder = "e.g. 50200012345678",
                            keyboardType = KeyboardType.Number,
                            testTag = "bank_account_number_input",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Row 3: IFSC Code | Branch Name
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ProfileTextField(
                            label = "IFSC Code",
                            value = ifscCode,
                            onValueChange = { ifscCode = it.uppercase(Locale.getDefault()).take(11) },
                            placeholder = "E.G. HDFC0001234",
                            testTag = "bank_ifsc_input",
                            modifier = Modifier.weight(1f)
                        )
                        ProfileTextField(
                            label = "Branch Name",
                            value = branchName,
                            onValueChange = { branchName = it },
                            placeholder = "e.g. Sector 5, Salt Lake",
                            testTag = "bank_branch_input",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Row 4: Account Type | Opening Balance (₹)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ProfileDropdownField(
                            label = "Account Type",
                            selected = accountType,
                            options = listOf(
                                "Current Account",
                                "Savings Account",
                                "Overdraft / OD Account",
                                "Cash Credit / CC Account"
                            ),
                            onSelected = { accountType = it },
                            modifier = Modifier.weight(1f)
                        )
                        ProfileTextField(
                            label = "Opening Balance (₹)",
                            value = openingBalanceText,
                            onValueChange = { raw ->
                                val filtered = raw.filter { it.isDigit() || it == '.' }
                                if (filtered.count { it == '.' } <= 1) {
                                    openingBalanceText = filtered
                                }
                            },
                            placeholder = "0",
                            keyboardType = KeyboardType.Decimal,
                            testTag = "bank_opening_balance_input",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Row 5: As of Date | UPI ID (For Invoice QR)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "As of Date",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = SlateMuted
                            )
                            Surface(
                                onClick = { showDatePicker = true },
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, SlateBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp)
                                    .testTag("bank_as_of_date_btn")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = asOfDate,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = OnSurface,
                                        maxLines = 1
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarMonth,
                                        contentDescription = "Select Date",
                                        tint = SlateMuted,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }

                        ProfileTextField(
                            label = "UPI ID (For Invoice QR)",
                            value = upiId,
                            onValueChange = { upiId = it },
                            placeholder = "e.g. business@hdfcbank",
                            testTag = "bank_upi_input",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (errorMsg != null) {
                        Text(errorMsg!!, fontSize = 11.5.sp, color = PayableAccentRed)
                    }

                    HorizontalDivider(color = SurfaceContainer, thickness = 1.dp)

                    // Footer: Print UPI QR Code checkbox + Cancel / Add Account buttons
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val isWideFooter = maxWidth >= 430.dp
                        if (isWideFooter) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { printUpiQrOnInvoices = !printUpiQrOnInvoices }
                                ) {
                                    Checkbox(
                                        checked = printUpiQrOnInvoices,
                                        onCheckedChange = { printUpiQrOnInvoices = it },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = Secondary,
                                            checkmarkColor = Color.White
                                        )
                                    )
                                    Text(
                                        text = "Print UPI QR Code on Invoices for this Account",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = OnSurface,
                                        lineHeight = 14.sp
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        onClick = onDismiss,
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, CardStroke),
                                        modifier = Modifier.height(38.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 14.dp)
                                        ) {
                                            Text("Cancel", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = OnSurface)
                                        }
                                    }
                                    Button(
                                        onClick = {
                                            if (bankName.isBlank() || accountNumber.isBlank()) {
                                                errorMsg = "Please enter Bank Name and Account Number."
                                                return@Button
                                            }
                                            val resolvedHolder = displayName.trim()
                                                .ifBlank { bankName.trim() }
                                                .ifBlank { defaultHolderName }
                                            onConfirm(
                                                BankAccountProfile(
                                                    id = initial?.id ?: System.currentTimeMillis(),
                                                    accountHolderName = resolvedHolder,
                                                    bankName = bankName.trim(),
                                                    accountType = accountType,
                                                    accountNumber = accountNumber.trim(),
                                                    ifscCode = ifscCode.trim().uppercase(Locale.getDefault()),
                                                    branchName = branchName.trim(),
                                                    openingBalance = openingBalanceText.toDoubleOrNull() ?: 0.0,
                                                    asOfDate = asOfDate,
                                                    upiId = upiId.trim(),
                                                    printUpiQrOnInvoices = printUpiQrOnInvoices,
                                                    isPrimary = initial?.isPrimary ?: !hasExistingAccounts
                                                )
                                            )
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = NavyActionColor,
                                            contentColor = Color.White
                                        ),
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        modifier = Modifier
                                            .height(38.dp)
                                            .testTag("bank_submit_btn")
                                    ) {
                                        Text(
                                            text = if (initial == null) "Add Account" else "Save Changes",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { printUpiQrOnInvoices = !printUpiQrOnInvoices }
                                ) {
                                    Checkbox(
                                        checked = printUpiQrOnInvoices,
                                        onCheckedChange = { printUpiQrOnInvoices = it },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = Secondary,
                                            checkmarkColor = Color.White
                                        )
                                    )
                                    Text(
                                        text = "Print UPI QR Code on Invoices for this Account",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = OnSurface
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Surface(
                                        onClick = onDismiss,
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, CardStroke),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("Cancel", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = OnSurface)
                                        }
                                    }
                                    Button(
                                        onClick = {
                                            if (bankName.isBlank() || accountNumber.isBlank()) {
                                                errorMsg = "Please enter Bank Name and Account Number."
                                                return@Button
                                            }
                                            val resolvedHolder = displayName.trim()
                                                .ifBlank { bankName.trim() }
                                                .ifBlank { defaultHolderName }
                                            onConfirm(
                                                BankAccountProfile(
                                                    id = initial?.id ?: System.currentTimeMillis(),
                                                    accountHolderName = resolvedHolder,
                                                    bankName = bankName.trim(),
                                                    accountType = accountType,
                                                    accountNumber = accountNumber.trim(),
                                                    ifscCode = ifscCode.trim().uppercase(Locale.getDefault()),
                                                    branchName = branchName.trim(),
                                                    openingBalance = openingBalanceText.toDoubleOrNull() ?: 0.0,
                                                    asOfDate = asOfDate,
                                                    upiId = upiId.trim(),
                                                    printUpiQrOnInvoices = printUpiQrOnInvoices,
                                                    isPrimary = initial?.isPrimary ?: !hasExistingAccounts
                                                )
                                            )
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = NavyActionColor,
                                            contentColor = Color.White
                                        ),
                                        modifier = Modifier
                                            .weight(1.2f)
                                            .height(40.dp)
                                            .testTag("bank_submit_btn")
                                    ) {
                                        Text(
                                            text = if (initial == null) "Add Account" else "Save Changes",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            asOfDate = SimpleDateFormat("MM/dd/yyyy", Locale.US).format(Date(millis))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("OK", fontWeight = FontWeight.Bold, color = Secondary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel", color = SlateMuted)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

private fun copyPickedImageToInternalStorage(
    context: Context,
    sourceUri: Uri,
    prefix: String
): String? = runCatching {
    val destFile = File(context.filesDir, "${prefix}_${System.currentTimeMillis()}.png")
    context.contentResolver.openInputStream(sourceUri)?.use { input ->
        FileOutputStream(destFile).use { output ->
            input.copyTo(output)
        }
    }
    if (destFile.exists() && destFile.length() > 0L) destFile.absolutePath else null
}.getOrNull()
