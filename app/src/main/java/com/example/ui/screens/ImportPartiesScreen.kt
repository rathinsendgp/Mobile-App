package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PartyEntity
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.AmberBorder
import com.example.ui.theme.AmberIcon
import com.example.ui.theme.AmberSoftBg
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.BlueSoftBorder
import com.example.ui.theme.CardStroke
import com.example.ui.theme.Error
import com.example.ui.theme.OnSurface
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.PayableBadgeBg
import com.example.ui.theme.PayableBg
import com.example.ui.theme.PayableText
import com.example.ui.theme.Primary
import com.example.ui.theme.PrimaryContainer
import com.example.ui.theme.ReceivableBadgeBg
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableDot
import com.example.ui.theme.ReceivableSubText
import com.example.ui.theme.ReceivableText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateLight
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface as PageSurface
import com.example.ui.theme.SurfaceContainer
import com.example.util.ImportPartyRow
import com.example.util.SpreadsheetImportHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val BrandPrimary = Color(0xFF1E40AF)
private val HeroLightBg = Color(0xFFEFF6FF)
private val HeroLightBorder = Color(0xFFBFDBFE)
private val HeroBluePillBg = Color(0xFFDBEAFE)
private val HeroBluePillText = Color(0xFF1E40AF)
private val AccentBlueLight = Color(0xFFDBEAFE)

@Composable
fun ImportPartiesScreen(
    companyName: String,
    existingParties: List<PartyEntity>,
    onBack: () -> Unit,
    onCommitImport: (List<ImportPartyRow>) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedFileName by remember { mutableStateOf<String?>(null) }
    var parsedRows by remember { mutableStateOf<List<ImportPartyRow>>(emptyList()) }

    val openSpreadsheetLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val resolvedName = withContext(Dispatchers.IO) {
                    SpreadsheetImportHelper.resolveDisplayName(context.contentResolver, uri)
                }
                val parsed = withContext(Dispatchers.IO) {
                    SpreadsheetImportHelper.parsePartiesFromUri(
                        contentResolver = context.contentResolver,
                        uri = uri,
                        fileName = resolvedName,
                        existingParties = existingParties
                    )
                }
                if (parsed.isEmpty()) {
                    onShowFeedback("No valid party rows found in $resolvedName")
                } else {
                    selectedFileName = resolvedName
                    parsedRows = parsed
                    onShowFeedback("Loaded ${parsed.size} party record(s) from $resolvedName")
                }
            }
        }
    }

    val saveXlsxTemplateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            SpreadsheetImportHelper.writePartiesXlsxTemplate(out)
                        }
                        true
                    } catch (_: Exception) {
                        false
                    }
                }
                onShowFeedback(
                    if (ok) "Party Excel template (.xlsx) saved"
                    else "Could not save Excel template"
                )
            }
        }
    }

    val saveCsvTemplateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            SpreadsheetImportHelper.writePartiesCsvTemplate(out)
                        }
                        true
                    } catch (_: Exception) {
                        false
                    }
                }
                onShowFeedback(
                    if (ok) "Party CSV template saved"
                    else "Could not save CSV template"
                )
            }
        }
    }

    fun launchFilePicker() {
        openSpreadsheetLauncher.launch(
            arrayOf(
                "text/csv",
                "text/comma-separated-values",
                "text/plain",
                "application/vnd.ms-excel",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                "*/*"
            )
        )
    }

    val listState = rememberLazyListState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageSurface)
    ) {
        // Sticky Mobile Header
        Surface(
            color = Color.White,
            shadowElevation = 1.dp,
            border = BorderStroke(0.5.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = onBack,
                    shape = RoundedCornerShape(9.dp),
                    color = SurfaceContainer,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("import_parties_back_btn")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Go Back",
                            tint = OnSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = "Import Parties",
                        fontSize = 14.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface
                    )
                    Text(
                        text = companyName.uppercase(Locale.getDefault()),
                        fontSize = 10.5.sp,
                        lineHeight = 13.sp,
                        color = SlateLight,
                        letterSpacing = 0.5.sp
                    )
                }
            }
        }

        // Scrollable Content
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxSize()
                    .mouseVerticalDragScroll(listState)
                    .lazyColumnScrollbar(listState)
                    .testTag("import_parties_list"),
                contentPadding = PaddingValues(
                    start = 14.dp,
                    end = 14.dp,
                    top = 12.dp,
                    bottom = 20.dp
                ),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                // 1. Clean Light Hero Card
                item(key = "hero_card") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = HeroLightBg,
                        border = BorderStroke(1.dp, HeroLightBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "Import Parties from Excel",
                                    fontSize = 15.sp,
                                    lineHeight = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurface
                                )
                                Text(
                                    text = "Upload customers and suppliers matched by Name, Phone, or GSTIN.",
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    color = SlateMuted
                                )
                            }

                            Surface(
                                onClick = {
                                    saveXlsxTemplateLauncher.launch("BuildX_Party_Master_Template.xlsx")
                                },
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, HeroLightBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(40.dp)
                                    .testTag("import_parties_hero_download_btn")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = null,
                                        tint = BrandPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Download Excel Template",
                                        fontSize = 12.5.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = BrandPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Upload Dropzone Card
                item(key = "upload_card") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardStroke),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Upload Party Master Excel File (.xlsx, .csv)",
                                    fontSize = 13.sp,
                                    lineHeight = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurface,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(SpanStyle(color = SlateLight)) {
                                            append("Ensure your spreadsheet matches the required column headers. Existing parties are matched by ")
                                        }
                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = OnSurfaceVariant)) {
                                            append("Party Name")
                                        }
                                        withStyle(SpanStyle(color = SlateLight)) { append(", ") }
                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = OnSurfaceVariant)) {
                                            append("Phone")
                                        }
                                        withStyle(SpanStyle(color = SlateLight)) { append(", or ") }
                                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = OnSurfaceVariant)) {
                                            append("GSTIN")
                                        }
                                        withStyle(SpanStyle(color = SlateLight)) { append(".") }
                                    },
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    textAlign = TextAlign.Center
                                )

                                Surface(
                                    onClick = { launchFilePicker() },
                                    shape = RoundedCornerShape(9.dp),
                                    color = BrandPrimary,
                                    shadowElevation = 1.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(42.dp)
                                        .testTag("import_parties_select_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Upload,
                                            contentDescription = null,
                                            tint = AccentBlueLight,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Select Excel Spreadsheet",
                                            fontSize = 12.5.sp,
                                            lineHeight = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }

                                Text(
                                    text = "Tap to browse spreadsheets from device storage or Drive",
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    color = SlateLight,
                                    textAlign = TextAlign.Center
                                )

                                // Loaded File Indicator (if picked)
                                selectedFileName?.let { fileName ->
                                    Surface(
                                        shape = RoundedCornerShape(9.dp),
                                        color = ReceivableBg,
                                        border = BorderStroke(1.dp, ReceivableBadgeBg),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.CheckCircle,
                                                    contentDescription = null,
                                                    tint = ReceivableSubText,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = "$fileName (${parsedRows.size} rows)",
                                                    fontSize = 11.5.sp,
                                                    lineHeight = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = ReceivableText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Clear selected file",
                                                tint = SlateMuted,
                                                modifier = Modifier
                                                    .size(17.dp)
                                                    .clickable {
                                                        selectedFileName = null
                                                        parsedRows = emptyList()
                                                    }
                                            )
                                        }
                                    }
                                }

                                // Format Compatibility Badges
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FormatBadge(".XLSX")
                                    Spacer(modifier = Modifier.width(6.dp))
                                    FormatBadge(".CSV")
                                }
                            }
                        }
                    }
                }

                // 2b. Live Parsed Party Preview (appears when a spreadsheet is uploaded)
                if (parsedRows.isNotEmpty()) {
                    item(key = "parsed_preview_header") {
                        val newCount = parsedRows.count { !it.isUpdate }
                        val updateCount = parsedRows.count { it.isUpdate }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Preview Parties (${parsedRows.size})",
                                fontSize = 12.5.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnSurface
                            )
                            Text(
                                text = "$newCount New • $updateCount Match Update",
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Primary
                            )
                        }
                    }

                    items(parsedRows, key = { it.rowId }) { row ->
                        ImportPartyPreviewCard(
                            row = row,
                            onRemove = {
                                parsedRows = parsedRows.filterNot { it.rowId == row.rowId }
                                if (parsedRows.isEmpty()) selectedFileName = null
                            }
                        )
                    }
                }

                // 3. Specifications & Safe Rules Card
                item(key = "specs_card") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardStroke),
                        shadowElevation = 0.5.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(13.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(ReceivableBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VerifiedUser,
                                        contentDescription = null,
                                        tint = ReceivableSubText,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                                Text(
                                    text = "SPREADSHEET SPECIFICATIONS & SAFE RULES",
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurface,
                                    letterSpacing = 0.3.sp
                                )
                            }

                            PartySpecRuleCard(
                                title = "1. Mandatory Columns",
                                badgeText = "Required",
                                badgeBg = PayableBg,
                                badgeBorder = PayableBadgeBg,
                                badgeTextColor = PayableText,
                                body = buildAnnotatedString {
                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = OnSurface)) {
                                        append("Party_Name")
                                    }
                                    append(" is the primary key. All existing records are compared case-insensitively.")
                                }
                            )

                            PartySpecRuleCard(
                                title = "2. Types & Categories",
                                badgeText = "Field Map",
                                badgeBg = BlueSoftBg,
                                badgeBorder = BlueSoftBorder,
                                badgeTextColor = PrimaryContainer,
                                body = buildAnnotatedString {
                                    append("Party_Type supports ")
                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = OnSurface)) { append("CUSTOMER") }
                                    append(", ")
                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = OnSurface)) { append("SUPPLIER") }
                                    append(", ")
                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = OnSurface)) { append("BOTH") }
                                    append(". Category can be Retailers, Wholesalers, Distributors, etc.")
                                }
                            )

                            PartySpecRuleCard(
                                title = "3. Ledger Safety",
                                badgeText = "Protected",
                                badgeBg = ReceivableBg,
                                badgeBorder = ReceivableBadgeBg,
                                badgeTextColor = ReceivableText,
                                body = buildAnnotatedString {
                                    append("Existing sales, invoices, and vouchers are ")
                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = OnSurface)) {
                                        append("never overwritten or deleted")
                                    }
                                    append(" during party synchronization.")
                                }
                            )
                        }
                    }
                }

                // 4. Template Download Card
                item(key = "template_card") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardStroke),
                        shadowElevation = 0.5.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(13.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(AmberSoftBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = AmberIcon,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Need standard header templates?",
                                    fontSize = 12.5.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurface
                                )
                                Text(
                                    text = "Download our pre-formatted template with sample GSTINs, state codes, and party classifications.",
                                    fontSize = 11.5.sp,
                                    lineHeight = 15.5.sp,
                                    color = SlateMuted
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 2.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    PartyTemplateButton(
                                        label = "Excel (.xlsx)",
                                        iconTint = ReceivableSubText,
                                        testTag = "import_parties_dl_xlsx",
                                        onClick = {
                                            saveXlsxTemplateLauncher.launch("BuildX_Party_Master_Template.xlsx")
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    PartyTemplateButton(
                                        label = "CSV Template",
                                        iconTint = Secondary,
                                        testTag = "import_parties_dl_csv",
                                        onClick = {
                                            saveCsvTemplateLauncher.launch("BuildX_Party_Master_Template.csv")
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sticky Bottom Action Dock: Cancel + Select & Proceed / Commit Import
        Surface(
            color = Color.White,
            shadowElevation = 6.dp,
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onBack,
                        shape = RoundedCornerShape(10.dp),
                        color = SurfaceContainer,
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .weight(0.35f)
                            .height(42.dp)
                            .testTag("import_parties_cancel_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Cancel",
                                fontSize = 12.5.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        onClick = {
                            if (parsedRows.isEmpty()) {
                                launchFilePicker()
                            } else {
                                onCommitImport(parsedRows)
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = BrandPrimary,
                        shadowElevation = 1.dp,
                        modifier = Modifier
                            .weight(0.65f)
                            .height(42.dp)
                            .testTag("import_parties_proceed_btn")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = ReceivableDot,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (parsedRows.isEmpty()) {
                                    "Select & Proceed"
                                } else {
                                    "Import ${parsedRows.size} Parties"
                                },
                                fontSize = 12.5.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FormatBadge(text: String) {
    Surface(
        shape = RoundedCornerShape(5.dp),
        color = SurfaceContainer,
        border = BorderStroke(1.dp, SlateBorder)
    ) {
        Text(
            text = text,
            fontSize = 10.5.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.Bold,
            color = SlateMuted,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun PartySpecRuleCard(
    title: String,
    badgeText: String,
    badgeBg: Color,
    badgeBorder: Color,
    badgeTextColor: Color,
    body: androidx.compose.ui.text.AnnotatedString
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = SlateBg,
        border = BorderStroke(1.dp, SlateBorder.copy(alpha = 0.85f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontSize = 12.5.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = OnSurface
                )
                Surface(
                    shape = RoundedCornerShape(5.dp),
                    color = badgeBg,
                    border = BorderStroke(1.dp, badgeBorder)
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeTextColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = body,
                fontSize = 11.5.sp,
                lineHeight = 15.5.sp,
                color = SlateMuted
            )
        }
    }
}

@Composable
private fun PartyTemplateButton(
    label: String,
    iconTint: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = Color.White,
        border = BorderStroke(1.dp, SlateBorder),
        modifier = modifier
            .height(36.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Bold,
                color = OnSurface
            )
        }
    }
}

@Composable
private fun ImportPartyPreviewCard(
    row: ImportPartyRow,
    onRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = row.name,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (row.isUpdate) BlueSoftBg else ReceivableBg,
                        border = BorderStroke(1.dp, if (row.isUpdate) BlueSoftBorder else ReceivableBadgeBg)
                    ) {
                        Text(
                            text = if (row.isUpdate) "UPDATE" else "NEW",
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (row.isUpdate) PrimaryContainer else ReceivableText,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                        )
                    }
                }
                Text(
                    text = buildString {
                        append("${row.partyType} • ${row.category}")
                        if (row.phone.isNotBlank()) append(" • ${row.phone}")
                    },
                    fontSize = 10.5.sp,
                    lineHeight = 13.sp,
                    color = SlateMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = row.address,
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    color = SlateLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Remove party row",
                    tint = Error.copy(alpha = 0.8f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
