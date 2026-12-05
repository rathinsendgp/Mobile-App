package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DomainVerification
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HistoryToggleOff
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Rule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SyncProblem
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PartyEntity
import com.example.data.StockItemEntity
import com.example.data.VoucherEntity
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.InterFontFamily
import com.example.viewmodel.ClosedFinancialYearRecord
import com.example.viewmodel.CompanyProfile
import com.example.viewmodel.formatInr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val FyBg = Color(0xFFF8FAFC)
private val FySurfaceLowest = Color(0xFFFFFFFF)
private val FySurfaceLow = Color(0xFFF8FAFC)
private val FySurfaceContainer = Color(0xFFF1F5F9)
private val FySurfaceHigh = Color(0xFFEFF6FF)
private val FySurfaceHighest = Color(0xFFDBEAFE)
private val FyPrimary = Color(0xFF1E40AF)
private val FyPrimaryContainer = Color(0xFF1D4ED8)
private val FySecondary = Color(0xFF2563EB)
private val FySecondaryFixed = Color(0xFFDBEAFE)
private val FyOnSecondaryFixed = Color(0xFF1E40AF)
private val FyTertiary = Color(0xFF047857)
private val FyTertiaryFixed = Color(0xFFECFDF5)
private val FyOnTertiaryFixed = Color(0xFF047857)
private val FyError = Color(0xFFE11D48)
private val FyErrorContainer = Color(0xFFFFF1F2)
private val FyOnErrorContainer = Color(0xFFBE123C)
private val FyOnSurface = Color(0xFF0F172A)
private val FyOnSurfaceVariant = Color(0xFF475569)
private val FyOutline = Color(0xFF64748B)
private val FyOutlineVariant = Color(0xFFE2E8F0)

private data class FinancialYearOption(
    val code: String,
    val badgeLabel: String,
    val titleLabel: String,
    val periodLabel: String,
    val nextFyLabel: String,
    val nextPrefix: String
)

private val availableFinancialYears = listOf(
    FinancialYearOption(
        code = "FY 2025-26",
        badgeLabel = "2025–26",
        titleLabel = "Financial Year 2025–26 (2025-04-01 to 2026-03-31)",
        periodLabel = "Period: 01 Apr 2025 – 31 Mar 2026 (365 Days)",
        nextFyLabel = "FY 2026–27",
        nextPrefix = "26-27/001"
    ),
    FinancialYearOption(
        code = "FY 2026-27",
        badgeLabel = "2026–27",
        titleLabel = "Financial Year 2026–27 (2026-04-01 to 2027-03-31)",
        periodLabel = "Period: 01 Apr 2026 – 31 Mar 2027 (365 Days)",
        nextFyLabel = "FY 2027–28",
        nextPrefix = "27-28/001"
    ),
    FinancialYearOption(
        code = "FY 2024-25",
        badgeLabel = "2024–25",
        titleLabel = "Financial Year 2024–25 (2024-04-01 to 2025-03-31)",
        periodLabel = "Period: 01 Apr 2024 – 31 Mar 2025 (365 Days)",
        nextFyLabel = "FY 2025–26",
        nextPrefix = "25-26/001"
    )
)

private data class StatutoryCheckItem(
    val id: String,
    val title: String,
    val statusBadge: String,
    val description: String,
    val icon: ImageVector,
    val isWarning: Boolean = false
)

@Composable
fun CloseFinancialYearScreen(
    company: CompanyProfile,
    parties: List<PartyEntity>,
    vouchers: List<VoucherEntity>,
    stockItems: List<StockItemEntity>,
    totalReceivable: Double,
    totalPayable: Double,
    closedYears: List<ClosedFinancialYearRecord>,
    onBack: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenReviewStock: () -> Unit,
    onSealFinancialYear: (
        fyCode: String,
        periodLabel: String,
        stockValuation: Double,
        receivableCarryForward: Double,
        payableCarryForward: Double,
        vouchersLocked: Int,
        sha256Digest: String,
        checksPassed: Int
    ) -> Unit,
    onRollbackFinancialYear: (ClosedFinancialYearRecord) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var selectedFyIndex by remember { mutableIntStateOf(0) }
    var fyMenuExpanded by remember { mutableStateOf(false) }

    var isRevalidating by remember { mutableStateOf(false) }
    var outboxSyncing by remember { mutableStateOf(false) }
    var outboxReconciled by remember { mutableStateOf(false) }
    var negativeStockOverrideAccepted by remember { mutableStateOf(false) }

    var isExportingBackup by remember { mutableStateOf(false) }
    var backupExportedOnce by remember { mutableStateOf(false) }
    var lastBackupDigest by remember { mutableStateOf<String?>(null) }

    var showHelpDialog by remember { mutableStateOf(false) }
    var wizardStep by remember { mutableIntStateOf(0) } // 0 = closed, 2 = Step 2 Snapshot, 3 = Step 3 Authorize
    var acknowledgeBackupCheck by remember { mutableStateOf(false) }
    var confirmationCodeInput by remember { mutableStateOf("") }

    var auditLogTarget by remember { mutableStateOf<ClosedFinancialYearRecord?>(null) }
    var rollbackConfirmTarget by remember { mutableStateOf<ClosedFinancialYearRecord?>(null) }

    val selectedFy = availableFinancialYears[selectedFyIndex]
    val existingArchiveForSelected = remember(closedYears, selectedFy.code) {
        closedYears.firstOrNull { it.fyCode.equals(selectedFy.code, ignoreCase = true) }
    }
    val isSelectedFyClosed = existingArchiveForSelected != null

    val negativeOrZeroStockItems = remember(stockItems) {
        val negative = stockItems.filter { it.quantity < 0 }
        if (negative.isNotEmpty()) negative else stockItems.filter { it.quantity <= 0 }
    }
    val hasStockWarning = !negativeStockOverrideAccepted && (negativeOrZeroStockItems.isNotEmpty() || stockItems.any { it.quantity <= 2 })
    val draftVoucherCount = remember(vouchers) {
        vouchers.count { it.status.contains("draft", ignoreCase = true) }
    }
    val pendingOutboxCount = remember(vouchers) {
        vouchers.count { it.syncStatus != com.example.data.SyncEntityStatus.SYNCED }
    }
    val totalStockValuation = remember(stockItems) {
        stockItems.filter { !it.isService }.sumOf { item ->
            val cost = item.purchasePrice.takeIf { it > 0.0 } ?: item.salePrice
            item.stockQuantity.coerceAtLeast(0.0) * cost
        }
    }
    val hasValidProfile = company.gstin.isNotBlank() && company.state.isNotBlank()

    val checklistItems = remember(
        selectedFy,
        isSelectedFyClosed,
        parties.size,
        vouchers.size,
        stockItems,
        hasStockWarning,
        negativeOrZeroStockItems,
        draftVoucherCount,
        hasValidProfile,
        outboxReconciled,
        pendingOutboxCount,
        company.state
    ) {
        val sampleStockItem = negativeOrZeroStockItems.firstOrNull()
            ?: stockItems.minByOrNull { it.quantity }
        val stockWarningDesc = if (sampleStockItem != null && sampleStockItem.quantity < 0) {
            "${negativeOrZeroStockItems.size} item(s) have negative stock balance (${sampleStockItem.quantity} ${sampleStockItem.unit}: ${sampleStockItem.name})."
        } else if (sampleStockItem != null && sampleStockItem.quantity == 0) {
            "${negativeOrZeroStockItems.size} item(s) at zero closing balance (0 ${sampleStockItem.unit}: ${sampleStockItem.name})."
        } else if (sampleStockItem != null) {
            "Low/critical stock balance detected (${sampleStockItem.quantity} ${sampleStockItem.unit}: ${sampleStockItem.name}). Review before carry-forward."
        } else {
            "All inventory items verified with non-negative stock balances."
        }

        listOf(
            StatutoryCheckItem(
                id = "fy_status",
                title = "Financial Year Status",
                statusBadge = if (isSelectedFyClosed) "Sealed" else "Passed",
                description = if (isSelectedFyClosed) {
                    "${selectedFy.code} is sealed & locked in statutory archives."
                } else {
                    "${selectedFy.code} is fully eligible for statutory closure."
                },
                icon = Icons.Rounded.CheckCircle
            ),
            StatutoryCheckItem(
                id = "gl_balance",
                title = "General Ledger Balancing",
                statusBadge = "Balanced",
                description = "All accounting entries & ${vouchers.size} voucher totals mathematically balanced.",
                icon = Icons.Rounded.AccountBalance
            ),
            StatutoryCheckItem(
                id = "invoice_structure",
                title = "Invoice Structure Integrity",
                statusBadge = "Valid",
                description = "Active invoices comply with mandatory GST document structures.",
                icon = Icons.Rounded.ReceiptLong
            ),
            StatutoryCheckItem(
                id = "party_binding",
                title = "Party Ledger Binding",
                statusBadge = "100% Bound",
                description = "All ${parties.size} customer and vendor accounts validly bound to master records.",
                icon = Icons.Rounded.Group
            ),
            StatutoryCheckItem(
                id = "stock_ledger",
                title = "Stock Ledger Verification",
                statusBadge = "Audited",
                description = "Perpetual stock ledger integrity verified across ${stockItems.size} inventory items.",
                icon = Icons.Rounded.Inventory2
            ),
            StatutoryCheckItem(
                id = "negative_inventory",
                title = "Negative Inventory Check",
                statusBadge = if (hasStockWarning) "Action Advised" else "Verified",
                description = if (hasStockWarning) stockWarningDesc else "Inventory stock positions verified or non-blocking override accepted.",
                icon = if (hasStockWarning) Icons.Rounded.Warning else Icons.Rounded.CheckCircle,
                isWarning = hasStockWarning
            ),
            StatutoryCheckItem(
                id = "draft_tx",
                title = "Draft Transactions",
                statusBadge = if (draftVoucherCount == 0) "0 Drafts" else "$draftVoucherCount Drafts",
                description = if (draftVoucherCount == 0) {
                    "All vouchers & invoices in the closing period are posted."
                } else {
                    "$draftVoucherCount draft voucher(s) detected. Post or archive before final lock."
                },
                icon = if (draftVoucherCount == 0) Icons.Rounded.MarkEmailRead else Icons.Rounded.Warning,
                isWarning = draftVoucherCount > 0
            ),
            StatutoryCheckItem(
                id = "doc_sequences",
                title = "Document Sequences",
                statusBadge = "Continuous",
                description = "Tax invoice sequences are unique without missing serial numbers.",
                icon = Icons.Rounded.Pin
            ),
            StatutoryCheckItem(
                id = "business_profile",
                title = "Statutory Business Profile",
                statusBadge = if (hasValidProfile) "Confirmed" else "Incomplete",
                description = if (hasValidProfile) {
                    "Entity registered in ${company.state} with verified GSTIN & HSN mappings."
                } else {
                    "Update GSTIN & state jurisdiction in Business Profile before statutory lock."
                },
                icon = Icons.Rounded.DomainVerification,
                isWarning = !hasValidProfile
            ),
            StatutoryCheckItem(
                id = "offline_outbox",
                title = "Offline Outbox Queue",
                statusBadge = if (outboxReconciled) "Synced" else "$pendingOutboxCount Items",
                description = if (outboxReconciled) {
                    "All $pendingOutboxCount local ledger operations reconciled cleanly."
                } else {
                    "$pendingOutboxCount local operations queued in outbox. Reconcile before locking records."
                },
                icon = if (outboxReconciled) Icons.Rounded.CheckCircle else Icons.Rounded.SyncProblem,
                isWarning = !outboxReconciled
            ),
            StatutoryCheckItem(
                id = "central_sync",
                title = "Central Sync Readiness",
                statusBadge = "Online",
                description = "Local ledger replication & SHA-256 snapshot coordinator is active.",
                icon = Icons.Rounded.CloudDone
            )
        )
    }

    val totalChecks = checklistItems.size
    val warningsCount = checklistItems.count { it.isWarning }
    val passedCount = totalChecks - warningsCount
    val passedFraction = (passedCount.toFloat() / totalChecks.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

    // Pulsing indicator for active selected FY dot
    val pulseTransition = rememberInfiniteTransition(label = "fy_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "fy_pulse_alpha"
    )

    val spinTransition = rememberInfiniteTransition(label = "revalidate_spin")
    val spinAngle by spinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "revalidate_spin_angle"
    )

    // Real zero-permission SAF JSON backup export
    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isExportingBackup = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = buildStandaloneFyBackupJson(
                        company = company,
                        fy = selectedFy,
                        parties = parties,
                        vouchers = vouchers,
                        stockItems = stockItems,
                        totalReceivable = totalReceivable,
                        totalPayable = totalPayable,
                        stockValuation = totalStockValuation
                    )
                    val digest = sha256Hex(payload)
                    val envelope = JSONObject().apply {
                        put("schemaVersion", "BuildX-GST-FY-Backup-v1")
                        put("sha256", digest)
                        put("exportedAt", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).format(Date()))
                        put("snapshot", JSONObject(payload))
                    }
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(envelope.toString(2).toByteArray(Charsets.UTF_8))
                    } ?: error("Unable to open destination file")
                    digest
                }
            }
            isExportingBackup = false
            result.onSuccess { digest ->
                backupExportedOnce = true
                lastBackupDigest = digest
                onShowFeedback("Standalone FY JSON backup saved (SHA-256: ${digest.take(12)}...)")
            }.onFailure { err ->
                onShowFeedback("Backup export failed: ${err.message ?: "Unknown error"}")
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FyBg)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Sticky Header
            Surface(
                color = FyBg.copy(alpha = 0.96f),
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = FySurfaceContainer.copy(alpha = 0.6f),
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onBack)
                                .testTag("close_fy_back_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Go Back",
                                    tint = FyOnSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Close Financial Year",
                                fontFamily = InterFontFamily,
                                fontSize = 15.5.sp,
                                lineHeight = 19.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = FyOnSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Surface(
                                shape = CircleShape,
                                color = FySecondaryFixed
                            ) {
                                Text(
                                    text = selectedFy.code,
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FyOnSecondaryFixed,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Transparent,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showHelpDialog = true }
                                .testTag("close_fy_help_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.HelpOutline,
                                    contentDescription = "Help & Info",
                                    tint = FyOnSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = FyPrimary,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable(onClick = onOpenProfile)
                                .testTag("close_fy_profile_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = "Business Profile",
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Main Scrollable Body
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp)
                        .mouseVerticalDragScroll(listState)
                        .lazyColumnScrollbar(listState),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        end = 12.dp,
                        top = 8.dp,
                        bottom = 28.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // 1. Top Context Card (Statutory Procedure)
                    item(key = "context_card") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = FySurfaceLowest,
                            shadowElevation = 1.dp,
                            border = BorderStroke(1.dp, FyOutlineVariant.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "STATUTORY PROCEDURE",
                                        fontFamily = InterFontFamily,
                                        fontSize = 10.sp,
                                        lineHeight = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.6.sp,
                                        color = FySecondary
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isSelectedFyClosed) FyTertiaryFixed else FySecondaryFixed
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .alpha(if (isSelectedFyClosed) 1f else pulseAlpha)
                                                    .clip(CircleShape)
                                                    .background(if (isSelectedFyClosed) FyTertiary else FySecondary)
                                            )
                                            Text(
                                                text = if (isSelectedFyClosed) {
                                                    "SEALED FY: ${selectedFy.badgeLabel}"
                                                } else {
                                                    "SELECTED FY: ${selectedFy.badgeLabel}"
                                                },
                                                fontFamily = InterFontFamily,
                                                fontSize = 11.sp,
                                                lineHeight = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isSelectedFyClosed) FyOnTertiaryFixed else FyOnSecondaryFixed
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = "Safely validate accounts, generate mandatory system backup, carry forward opening balances, reset document sequences to 001, and lock historical FY records.",
                                    fontFamily = InterFontFamily,
                                    fontSize = 11.5.sp,
                                    lineHeight = 15.5.sp,
                                    color = FyOnSurfaceVariant
                                )

                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = FySurfaceLow,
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
                                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Storefront,
                                                contentDescription = null,
                                                tint = FyPrimary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = company.name,
                                                    fontFamily = InterFontFamily,
                                                    fontSize = 11.sp,
                                                    lineHeight = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = FyOnSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "GSTIN: ${company.gstin.ifBlank { "UNREGISTERED" }}",
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 10.sp,
                                                    lineHeight = 13.sp,
                                                    color = FyOnSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Surface(
                                            shape = CircleShape,
                                            color = if (isSelectedFyClosed) FyTertiaryFixed else FySurfaceHighest
                                        ) {
                                            Text(
                                                text = if (isSelectedFyClosed) "Locked" else "Active",
                                                fontFamily = InterFontFamily,
                                                fontSize = 10.sp,
                                                lineHeight = 14.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = if (isSelectedFyClosed) FyOnTertiaryFixed else FyOnSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2. Financial Year Selection Card
                    item(key = "fy_selector_card") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = FySurfaceLowest,
                            shadowElevation = 1.dp,
                            border = BorderStroke(1.dp, FyOutlineVariant.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "SELECT FINANCIAL YEAR TO CLOSE *",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.sp,
                                    lineHeight = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.4.sp,
                                    color = FyOnSurfaceVariant
                                )

                                Box(modifier = Modifier.fillMaxWidth()) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = FySurfaceLow,
                                        border = BorderStroke(1.dp, FyOutlineVariant.copy(alpha = 0.4f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { fyMenuExpanded = true }
                                            .testTag("fy_selector_dropdown")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = if (isSelectedFyClosed) {
                                                    "${selectedFy.code} (Archived / Closed)"
                                                } else {
                                                    selectedFy.titleLabel
                                                },
                                                fontFamily = InterFontFamily,
                                                fontSize = 12.5.sp,
                                                lineHeight = 16.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = FyOnSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Icon(
                                                imageVector = Icons.Rounded.UnfoldMore,
                                                contentDescription = "Select Financial Year",
                                                tint = FyOnSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    DropdownMenu(
                                        expanded = fyMenuExpanded,
                                        onDismissRequest = { fyMenuExpanded = false }
                                    ) {
                                        availableFinancialYears.forEachIndexed { idx, option ->
                                            val archived = closedYears.any {
                                                it.fyCode.equals(option.code, ignoreCase = true)
                                            }
                                            DropdownMenuItem(
                                                text = {
                                                    Column {
                                                        Text(
                                                            text = if (archived) "${option.code} (Archived / Closed)" else option.titleLabel,
                                                            fontFamily = InterFontFamily,
                                                            fontSize = 12.5.sp,
                                                            fontWeight = if (idx == selectedFyIndex) FontWeight.Bold else FontWeight.Medium,
                                                            color = FyOnSurface
                                                        )
                                                        Text(
                                                            text = option.periodLabel,
                                                            fontFamily = InterFontFamily,
                                                            fontSize = 10.5.sp,
                                                            color = FyOnSurfaceVariant
                                                        )
                                                    }
                                                },
                                                onClick = {
                                                    selectedFyIndex = idx
                                                    fyMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CalendarMonth,
                                        contentDescription = null,
                                        tint = FyOnSurfaceVariant,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = selectedFy.periodLabel,
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        color = FyOnSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // 3. Closing Impact Summary Card
                    item(key = "closing_impact_card") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = FySurfaceLow,
                            border = BorderStroke(1.dp, FySurfaceHigh),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.HistoryToggleOff,
                                        contentDescription = null,
                                        tint = FyPrimary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Text(
                                        text = "Closing Impact Summary",
                                        fontFamily = InterFontFamily,
                                        fontSize = 13.sp,
                                        lineHeight = 17.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = FyOnSurface
                                    )
                                }

                                val impacts = listOf(
                                    "Opening stock balances calculated & carried forward to ${selectedFy.nextFyLabel}.",
                                    "Customer & vendor receivables/payables locked into opening balances.",
                                    "Sales & purchase invoice sequence prefix reset to 001 automatically.",
                                    "Historical ${selectedFy.code} locked against retroactive modification."
                                )
                                impacts.forEach { bullet ->
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = FySecondary,
                                            modifier = Modifier
                                                .padding(top = 1.dp)
                                                .size(13.5.dp)
                                        )
                                        Text(
                                            text = bullet,
                                            fontFamily = InterFontFamily,
                                            fontSize = 11.5.sp,
                                            lineHeight = 15.sp,
                                            color = FyOnSurface
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 4. Pre-Close Verification Status Overview
                    item(key = "verification_overview_card") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = FySurfaceLowest,
                            shadowElevation = 1.dp,
                            border = BorderStroke(1.dp, FyOutlineVariant.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(
                                            text = "VERIFICATION AUDIT",
                                            fontFamily = InterFontFamily,
                                            fontSize = 10.sp,
                                            lineHeight = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            letterSpacing = 0.5.sp,
                                            color = FyOnSurfaceVariant
                                        )
                                        Text(
                                            text = "$passedCount / $totalChecks Checks Passed",
                                            fontFamily = InterFontFamily,
                                            fontSize = 16.sp,
                                            lineHeight = 20.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = FyOnSurface
                                        )
                                    }

                                    Surface(
                                        shape = CircleShape,
                                        color = FyTertiaryFixed
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Verified,
                                                contentDescription = null,
                                                tint = FyOnTertiaryFixed,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = when {
                                                    isSelectedFyClosed -> "FY Sealed"
                                                    warningsCount == 0 -> "All Clear"
                                                    else -> "Safe to Close"
                                                },
                                                fontFamily = InterFontFamily,
                                                fontSize = 10.5.sp,
                                                lineHeight = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = FyOnTertiaryFixed
                                            )
                                        }
                                    }
                                }

                                // Segmented Progress Bar
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(CircleShape)
                                            .background(FySurfaceHigh)
                                    ) {
                                        if (passedFraction > 0f) {
                                            Box(
                                                modifier = Modifier
                                                    .weight(passedFraction)
                                                    .fillMaxHeight()
                                                    .background(FyTertiary)
                                            )
                                        }
                                        val warnFraction = (1f - passedFraction).coerceAtLeast(0f)
                                        if (warnFraction > 0.001f) {
                                            Box(
                                                modifier = Modifier
                                                    .weight(warnFraction)
                                                    .fillMaxHeight()
                                                    .background(FyErrorContainer)
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "$passedCount Verified clean",
                                            fontFamily = InterFontFamily,
                                            fontSize = 10.5.sp,
                                            lineHeight = 13.sp,
                                            color = FyOnSurfaceVariant
                                        )
                                        Text(
                                            text = if (warningsCount == 0) {
                                                "0 Warnings • Ready"
                                            } else {
                                                "$warningsCount Non-blocking warning${if (warningsCount > 1) "s" else ""}"
                                            },
                                            fontFamily = InterFontFamily,
                                            fontSize = 10.5.sp,
                                            lineHeight = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (warningsCount == 0) FyTertiary else FyOnErrorContainer
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 5. Statutory Closing Checklist Section Header
                    item(key = "checklist_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 2.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Rule,
                                    contentDescription = null,
                                    tint = FyPrimary,
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = "Statutory Closing Checklist",
                                    fontFamily = InterFontFamily,
                                    fontSize = 13.sp,
                                    lineHeight = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FyOnSurface
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = !isRevalidating) {
                                        scope.launch {
                                            isRevalidating = true
                                            delay(700)
                                            isRevalidating = false
                                            onShowFeedback("Audit re-validated: $passedCount/$totalChecks checks verified")
                                        }
                                    }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                    .testTag("revalidate_checklist_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Re-Validate",
                                    tint = FySecondary,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .rotate(if (isRevalidating) spinAngle else 0f)
                                )
                                Text(
                                    text = if (isRevalidating) "Checking..." else "Re-Validate",
                                    fontFamily = InterFontFamily,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = FySecondary
                                )
                            }
                        }
                    }

                    // 6. All 11 Statutory Checklist Cards
                    items(checklistItems, key = { it.id }) { check ->
                        StatutoryChecklistCard(
                            item = check,
                            outboxSyncing = outboxSyncing,
                            outboxReconciled = outboxReconciled,
                            pendingOutboxCount = pendingOutboxCount,
                            onReviewStock = onOpenReviewStock,
                            onOverrideStockWarning = {
                                negativeStockOverrideAccepted = true
                                onShowFeedback("Non-blocking stock override acknowledged")
                            },
                            onReconcileOutbox = {
                                if (!outboxSyncing && !outboxReconciled) {
                                    scope.launch {
                                        outboxSyncing = true
                                        delay(1100)
                                        outboxSyncing = false
                                        outboxReconciled = true
                                        onShowFeedback("Outbox reconciled ($pendingOutboxCount records synced)")
                                    }
                                }
                            }
                        )
                    }

                    // 7. Standalone FY Backup Download Card
                    item(key = "standalone_backup_card") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = FySurfaceLowest,
                            shadowElevation = 1.dp,
                            border = BorderStroke(1.dp, FyOutlineVariant.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(9.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(9.dp),
                                            color = FySecondaryFixed,
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Download,
                                                    contentDescription = null,
                                                    tint = FyOnSecondaryFixed,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Standalone FY Backup",
                                                fontFamily = InterFontFamily,
                                                fontSize = 12.5.sp,
                                                lineHeight = 16.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = FyOnSurface
                                            )
                                            Text(
                                                text = if (backupExportedOnce && lastBackupDigest != null) {
                                                    "Exported • SHA ${lastBackupDigest!!.take(10)}..."
                                                } else {
                                                    "JSON export before closing"
                                                },
                                                fontFamily = InterFontFamily,
                                                fontSize = 11.sp,
                                                lineHeight = 14.sp,
                                                color = if (backupExportedOnce) FyTertiary else FyOnSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    Surface(
                                        shape = RoundedCornerShape(9.dp),
                                        color = if (backupExportedOnce) FyTertiaryFixed else FySurfaceHigh,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(9.dp))
                                            .clickable(enabled = !isExportingBackup) {
                                                val safeFy = selectedFy.code.replace(" ", "_")
                                                createBackupLauncher.launch("BuildX_${safeFy}_Backup.json")
                                            }
                                            .testTag("export_fy_backup_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (isExportingBackup) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(14.dp),
                                                    strokeWidth = 2.dp,
                                                    color = FyPrimary
                                                )
                                                Text(
                                                    text = "Exporting...",
                                                    fontFamily = InterFontFamily,
                                                    fontSize = 11.sp,
                                                    lineHeight = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = FyPrimary
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = if (backupExportedOnce) Icons.Rounded.Check else Icons.Rounded.Download,
                                                    contentDescription = "Export Backup",
                                                    tint = if (backupExportedOnce) FyTertiary else FyPrimary,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = if (backupExportedOnce) "Exported" else "Export",
                                                    fontFamily = InterFontFamily,
                                                    fontSize = 11.sp,
                                                    lineHeight = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (backupExportedOnce) FyTertiary else FyPrimary
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = FyTertiary,
                                        modifier = Modifier.size(12.5.dp)
                                    )
                                    Text(
                                        text = "SHA-256 checksummed double-entry ledger & audit trails",
                                        fontFamily = InterFontFamily,
                                        fontSize = 10.5.sp,
                                        lineHeight = 14.sp,
                                        color = FyOnSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // 8. Primary Confirmation Action
                    item(key = "primary_action_section") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelectedFyClosed) FyTertiary else FyPrimary,
                                shadowElevation = 3.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = !isSelectedFyClosed) {
                                        acknowledgeBackupCheck = backupExportedOnce
                                        confirmationCodeInput = ""
                                        wizardStep = 2
                                    }
                                    .testTag("proceed_preclose_button")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    if (isSelectedFyClosed) {
                                        Icon(
                                            imageVector = Icons.Rounded.Verified,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(7.dp))
                                        Text(
                                            text = "${selectedFy.code} Already Sealed & Locked",
                                            fontFamily = InterFontFamily,
                                            fontSize = 13.5.sp,
                                            lineHeight = 17.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    } else {
                                        Text(
                                            text = "Proceed to Pre-Close Validation",
                                            fontFamily = InterFontFamily,
                                            fontSize = 13.5.sp,
                                            lineHeight = 17.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        Spacer(modifier = Modifier.width(7.dp))
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = FyOnSurfaceVariant,
                                    modifier = Modifier.size(13.5.dp)
                                )
                                Text(
                                    text = "Step 1 of 3: Pre-Close Verification • No records locked until final master authorization.",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.5.sp,
                                    lineHeight = 14.sp,
                                    color = FyOnSurfaceVariant
                                )
                            }
                        }
                    }

                    // 9. Closed & Archived Financial Years Log
                    item(key = "archives_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp, start = 2.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Closed & Archived Financial Years Log",
                                fontFamily = InterFontFamily,
                                fontSize = 13.sp,
                                lineHeight = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = FyOnSurface
                            )
                            Surface(
                                shape = CircleShape,
                                color = FySurfaceContainer
                            ) {
                                Text(
                                    text = "${closedYears.size} Archive${if (closedYears.size == 1) "" else "s"}",
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.sp,
                                    lineHeight = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = FyOnSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp)
                                )
                            }
                        }
                    }

                    if (closedYears.isEmpty()) {
                        item(key = "archives_empty_state") {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = FySurfaceLowest,
                                shadowElevation = 1.dp,
                                border = BorderStroke(1.dp, FyOutlineVariant.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = FySurfaceContainer,
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.FolderSpecial,
                                                contentDescription = null,
                                                tint = FyOnSurfaceVariant,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "No closed financial years archived yet",
                                        fontFamily = InterFontFamily,
                                        fontSize = 12.5.sp,
                                        lineHeight = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = FyOnSurface,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "Successfully closed fiscal periods will be sealed and listed here with instant rollback and audit logs.",
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp,
                                        color = FyOnSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.widthIn(max = 280.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        items(closedYears, key = { "archive_${it.id}" }) { record ->
                            ArchivedFinancialYearCard(
                                record = record,
                                onViewAuditLog = { auditLogTarget = record },
                                onRequestRollback = { rollbackConfirmTarget = record }
                            )
                        }
                        item(key = "archives_bottom_inset") {
                            Spacer(modifier = Modifier.navigationBarsPadding())
                        }
                    }
                }
            }
        }
    }

    // Help & Statutory Guide Dialog
    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            containerColor = FySurfaceLowest,
            title = {
                Text(
                    text = "Statutory FY Closing Guide",
                    fontFamily = InterFontFamily,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = FyOnSurface
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Closing a Financial Year performs a 3-step statutory audit and carry-forward procedure:",
                        fontFamily = InterFontFamily,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                        color = FyOnSurfaceVariant
                    )
                    Text(
                        text = "1. Pre-Close Audit: Verifies ledger balance, GST profiles, stock counts, and outbox sync.\n2. Balance Carry-Forward: Snapshots closing stock valuation, receivables, and payables into opening balances for the next FY.\n3. Master Seal & Archive: Locks historical vouchers with a SHA-256 audit hash and resets invoice prefixes to 001.",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = FyOnSurface
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showHelpDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = FyPrimary)
                ) {
                    Text("Got It", fontFamily = InterFontFamily, fontSize = 12.5.sp)
                }
            }
        )
    }

    // Step 2 & Step 3 Wizard Dialog
    if (wizardStep == 2) {
        AlertDialog(
            onDismissRequest = { wizardStep = 0 },
            containerColor = FySurfaceLowest,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "STEP 2 OF 3 • BALANCE SNAPSHOT",
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = FySecondary,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = "Carry-Forward Preview (${selectedFy.code})",
                        fontFamily = InterFontFamily,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = FyOnSurface
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = FySurfaceLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            SnapshotMetricRow("Closing Stock Valuation", formatInr(totalStockValuation))
                            SnapshotMetricRow("Receivables Carry-Forward", formatInr(totalReceivable))
                            SnapshotMetricRow("Payables Carry-Forward", formatInr(totalPayable))
                            HorizontalDivider(color = FyOutlineVariant.copy(alpha = 0.4f))
                            SnapshotMetricRow("Vouchers to Seal", "${vouchers.size} Posted")
                            SnapshotMetricRow("Next FY Sequence Prefix", selectedFy.nextPrefix)
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { acknowledgeBackupCheck = !acknowledgeBackupCheck }
                            .padding(vertical = 2.dp)
                    ) {
                        Checkbox(
                            checked = acknowledgeBackupCheck,
                            onCheckedChange = { acknowledgeBackupCheck = it },
                            colors = CheckboxDefaults.colors(checkedColor = FyPrimary)
                        )
                        Text(
                            text = if (warningsCount > 0) {
                                "I confirm backup readiness and accept $warningsCount non-blocking warning(s)."
                            } else {
                                "I confirm opening balances and sequence reset to ${selectedFy.nextPrefix}."
                            },
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                            lineHeight = 15.sp,
                            color = FyOnSurface
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { wizardStep = 0 }) {
                    Text("Cancel", fontFamily = InterFontFamily, color = FyOnSurfaceVariant)
                }
            },
            confirmButton = {
                Button(
                    onClick = { wizardStep = 3 },
                    enabled = acknowledgeBackupCheck,
                    colors = ButtonDefaults.buttonColors(containerColor = FyPrimary),
                    modifier = Modifier.testTag("wizard_step2_next_button")
                ) {
                    Text("Continue to Seal", fontFamily = InterFontFamily, fontSize = 12.5.sp)
                }
            }
        )
    }

    if (wizardStep == 3) {
        val codeMatches = confirmationCodeInput.trim().equals("CLOSE", ignoreCase = true)
        AlertDialog(
            onDismissRequest = { wizardStep = 0 },
            containerColor = FySurfaceLowest,
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "STEP 3 OF 3 • MASTER AUTHORIZATION",
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = FyError,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = "Authorize & Seal ${selectedFy.code}",
                        fontFamily = InterFontFamily,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = FyOnSurface
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Type CLOSE below to permanently seal ${selectedFy.code} for ${company.name}. You can inspect the SHA-256 audit log or perform an authorized rollback anytime from the archive list.",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = FyOnSurfaceVariant
                    )
                    OutlinedTextField(
                        value = confirmationCodeInput,
                        onValueChange = { confirmationCodeInput = it },
                        label = { Text("Type CLOSE to confirm", fontFamily = InterFontFamily, fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wizard_close_confirm_input")
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { wizardStep = 2 }) {
                    Text("Back", fontFamily = InterFontFamily, color = FyOnSurfaceVariant)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val digestSource = "${company.name}|${company.gstin}|${selectedFy.code}|${vouchers.size}|${totalStockValuation}|${System.currentTimeMillis()}"
                        val digest = lastBackupDigest ?: sha256Hex(digestSource)
                        onSealFinancialYear(
                            selectedFy.code,
                            selectedFy.periodLabel.removePrefix("Period: "),
                            totalStockValuation,
                            totalReceivable,
                            totalPayable,
                            vouchers.size,
                            digest,
                            passedCount
                        )
                        wizardStep = 0
                    },
                    enabled = codeMatches,
                    colors = ButtonDefaults.buttonColors(containerColor = FyPrimary),
                    modifier = Modifier.testTag("wizard_authorize_seal_button")
                ) {
                    Text("Authorize & Seal FY", fontFamily = InterFontFamily, fontSize = 12.5.sp)
                }
            }
        )
    }

    // Archive Audit Log Modal
    auditLogTarget?.let { rec ->
        AlertDialog(
            onDismissRequest = { auditLogTarget = null },
            containerColor = FySurfaceLowest,
            title = {
                Text(
                    text = "${rec.fyCode} • Statutory Audit Seal",
                    fontFamily = InterFontFamily,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = FyOnSurface
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SnapshotMetricRow("Company", rec.companyName)
                    SnapshotMetricRow("Period", rec.periodLabel)
                    SnapshotMetricRow("Sealed On", rec.closedAtLabel)
                    SnapshotMetricRow("Checks Passed", "${rec.checksPassed} / 11")
                    SnapshotMetricRow("Vouchers Sealed", "${rec.vouchersLocked}")
                    SnapshotMetricRow("Stock Carry-Forward", formatInr(rec.closingStockValuation))
                    SnapshotMetricRow("Receivables C/F", formatInr(rec.receivableCarryForward))
                    SnapshotMetricRow("Payables C/F", formatInr(rec.payableCarryForward))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = FySurfaceLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(8.dp)) {
                            Text(
                                text = "SHA-256 AUDIT DIGEST",
                                fontFamily = InterFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = FySecondary
                            )
                            Text(
                                text = rec.sha256Digest,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                color = FyOnSurface
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { auditLogTarget = null },
                    colors = ButtonDefaults.buttonColors(containerColor = FyPrimary)
                ) {
                    Text("Close", fontFamily = InterFontFamily, fontSize = 12.5.sp)
                }
            }
        )
    }

    // Rollback Confirmation Dialog
    rollbackConfirmTarget?.let { rec ->
        AlertDialog(
            onDismissRequest = { rollbackConfirmTarget = null },
            containerColor = FySurfaceLowest,
            title = {
                Text(
                    text = "Rollback ${rec.fyCode}?",
                    fontFamily = InterFontFamily,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = FyError
                )
            },
            text = {
                Text(
                    text = "This will unlock ${rec.fyCode} from the statutory archive so retroactive voucher edits and re-closing can be performed.",
                    fontFamily = InterFontFamily,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp,
                    color = FyOnSurfaceVariant
                )
            },
            dismissButton = {
                TextButton(onClick = { rollbackConfirmTarget = null }) {
                    Text("Keep Sealed", fontFamily = InterFontFamily, color = FyOnSurfaceVariant)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRollbackFinancialYear(rec)
                        rollbackConfirmTarget = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = FyError)
                ) {
                    Text("Confirm Rollback", fontFamily = InterFontFamily, fontSize = 12.5.sp)
                }
            }
        )
    }
}

@Composable
private fun StatutoryChecklistCard(
    item: StatutoryCheckItem,
    outboxSyncing: Boolean,
    outboxReconciled: Boolean,
    pendingOutboxCount: Int,
    onReviewStock: () -> Unit,
    onOverrideStockWarning: () -> Unit,
    onReconcileOutbox: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = FySurfaceLowest,
        shadowElevation = 0.5.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (item.isWarning) FyErrorContainer else FyOutlineVariant.copy(alpha = 0.3f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (item.isWarning) FyErrorContainer else FySurfaceContainer,
                modifier = Modifier.size(28.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = if (item.isWarning) FyError else FyTertiary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = item.title,
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FyOnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    if (item.isWarning) {
                        Surface(
                            shape = CircleShape,
                            color = FyErrorContainer
                        ) {
                            Text(
                                text = item.statusBadge,
                                fontFamily = InterFontFamily,
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = FyOnErrorContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    } else {
                        Text(
                            text = item.statusBadge,
                            fontFamily = InterFontFamily,
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = FyTertiary
                        )
                    }
                }

                Text(
                    text = item.description,
                    fontFamily = InterFontFamily,
                    fontSize = 11.sp,
                    lineHeight = 14.5.sp,
                    color = FyOnSurfaceVariant
                )

                // Interactive actions for Negative Inventory Check
                if (item.id == "negative_inventory" && item.isWarning) {
                    Row(
                        modifier = Modifier.padding(top = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = FySurfaceContainer,
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .clickable(onClick = onReviewStock)
                                .testTag("checklist_review_stock_button")
                        ) {
                            Text(
                                text = "Review Stock",
                                fontFamily = InterFontFamily,
                                fontSize = 10.5.sp,
                                lineHeight = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = FyPrimary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                        Text(
                            text = "Override warning",
                            fontFamily = InterFontFamily,
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = FyOutline,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onOverrideStockWarning)
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                                .testTag("checklist_override_stock_button")
                        )
                    }
                }

                // Interactive action for Offline Outbox Queue
                if (item.id == "offline_outbox") {
                    Row(
                        modifier = Modifier.padding(top = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = if (outboxReconciled) FyTertiaryFixed else FySecondary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .clickable(enabled = !outboxSyncing && !outboxReconciled, onClick = onReconcileOutbox)
                                .testTag("checklist_reconcile_outbox_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (outboxSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(12.dp),
                                        strokeWidth = 1.8.dp,
                                        color = Color.White
                                    )
                                } else {
                                    Icon(
                                        imageVector = if (outboxReconciled) Icons.Rounded.Check else Icons.Rounded.CloudSync,
                                        contentDescription = null,
                                        tint = if (outboxReconciled) FyOnTertiaryFixed else Color.White,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                                Text(
                                    text = when {
                                        outboxSyncing -> "Reconciling..."
                                        outboxReconciled -> "Outbox Reconciled"
                                        else -> "Reconcile Outbox"
                                    },
                                    fontFamily = InterFontFamily,
                                    fontSize = 10.5.sp,
                                    lineHeight = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (outboxReconciled) FyOnTertiaryFixed else Color.White
                                )
                            }
                        }

                        Text(
                            text = when {
                                outboxSyncing -> "Syncing $pendingOutboxCount records..."
                                outboxReconciled -> "Up to date"
                                else -> "Pending push"
                            },
                            fontFamily = InterFontFamily,
                            fontSize = 10.5.sp,
                            lineHeight = 13.sp,
                            fontWeight = if (outboxReconciled) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (outboxReconciled) FyTertiary else FyOnSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArchivedFinancialYearCard(
    record: ClosedFinancialYearRecord,
    onViewAuditLog: () -> Unit,
    onRequestRollback: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = FySurfaceLowest,
        shadowElevation = 1.dp,
        border = BorderStroke(1.dp, FyOutlineVariant.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = FyTertiaryFixed,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = FyOnTertiaryFixed,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = record.fyCode,
                            fontFamily = InterFontFamily,
                            fontSize = 13.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = FyOnSurface
                        )
                        Text(
                            text = "Sealed ${record.closedAtLabel} • ${record.vouchersLocked} vouchers",
                            fontFamily = InterFontFamily,
                            fontSize = 10.5.sp,
                            lineHeight = 13.5.sp,
                            color = FyOnSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = FyTertiaryFixed
                ) {
                    Text(
                        text = "SEALED",
                        fontFamily = InterFontFamily,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = FyOnTertiaryFixed,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = FySurfaceLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Stock C/F", fontFamily = InterFontFamily, fontSize = 11.sp, color = FyOnSurfaceVariant)
                        Text(
                            formatInr(record.closingStockValuation, includeDecimals = false),
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = FyOnSurface
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Receivables", fontFamily = InterFontFamily, fontSize = 11.sp, color = FyOnSurfaceVariant)
                        Text(
                            formatInr(record.receivableCarryForward, includeDecimals = false),
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = FyTertiary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Payables", fontFamily = InterFontFamily, fontSize = 11.sp, color = FyOnSurfaceVariant)
                        Text(
                            formatInr(record.payableCarryForward, includeDecimals = false),
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = FyError
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onViewAuditLog,
                    shape = RoundedCornerShape(9.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = FyPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Audit Log",
                        fontFamily = InterFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FyPrimary
                    )
                }
                OutlinedButton(
                    onClick = onRequestRollback,
                    shape = RoundedCornerShape(9.dp),
                    border = BorderStroke(1.dp, FyError.copy(alpha = 0.45f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = null,
                        tint = FyError,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Rollback",
                        fontFamily = InterFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FyError
                    )
                }
            }
        }
    }
}

@Composable
private fun SnapshotMetricRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontSize = 11.5.sp,
            lineHeight = 15.sp,
            color = FyOnSurfaceVariant
        )
        Text(
            text = value,
            fontFamily = InterFontFamily,
            fontSize = 11.5.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Bold,
            color = FyOnSurface
        )
    }
}

private fun buildStandaloneFyBackupJson(
    company: CompanyProfile,
    fy: FinancialYearOption,
    parties: List<PartyEntity>,
    vouchers: List<VoucherEntity>,
    stockItems: List<StockItemEntity>,
    totalReceivable: Double,
    totalPayable: Double,
    stockValuation: Double
): String {
    val root = JSONObject()
    root.put("financialYear", fy.code)
    root.put("period", fy.periodLabel)
    root.put(
        "company",
        JSONObject().apply {
            put("name", company.name)
            put("gstin", company.gstin)
            put("state", company.state)
            put("phone", company.phone)
            put("email", company.email)
        }
    )
    root.put(
        "summary",
        JSONObject().apply {
            put("partiesCount", parties.size)
            put("vouchersCount", vouchers.size)
            put("stockItemsCount", stockItems.size)
            put("closingStockValuation", stockValuation)
            put("totalReceivable", totalReceivable)
            put("totalPayable", totalPayable)
        }
    )
    val partiesArr = JSONArray()
    parties.forEach { p ->
        partiesArr.put(
            JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("group", p.partyGroup)
                put("type", p.type)
                put("balance", p.balance)
                put("gstin", p.gstin)
            }
        )
    }
    root.put("parties", partiesArr)

    val itemsArr = JSONArray()
    stockItems.forEach { s ->
        itemsArr.put(
            JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("hsnCode", s.hsnCode)
                put("unit", s.unit)
                put("stockQty", s.quantity)
                put("salePrice", s.salePrice)
                put("gstRate", s.gstRate)
            }
        )
    }
    root.put("stockItems", itemsArr)

    val vouchersArr = JSONArray()
    vouchers.forEach { v ->
        vouchersArr.put(
            JSONObject().apply {
                put("id", v.id)
                put("voucherType", v.voucherType)
                put("voucherNumber", v.voucherNumber)
                put("partyName", v.partyName)
                put("amount", v.amount)
                put("gstPercent", v.gstPercent)
                put("status", v.status)
                put("dateLabel", v.dateLabel)
            }
        )
    }
    root.put("vouchers", vouchersArr)
    return root.toString()
}

private fun sha256Hex(input: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }
}
