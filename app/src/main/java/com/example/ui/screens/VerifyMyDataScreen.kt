package com.example.ui.screens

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.JournalLineEntity
import com.example.data.JournalVoucherEntity
import com.example.data.PartyEntity
import com.example.data.PartyGroupEntity
import com.example.data.StockItemEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherLineItemEntity
import com.example.domain.DataCheckSeverity
import com.example.domain.DataIntegrityCheckResult
import com.example.domain.DataIntegrityVerifier
import com.example.ui.theme.Error
import com.example.ui.theme.Primary
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface as PageSurface
import com.example.ui.theme.SurfaceContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val PassBg = Color(0xFFECFDF5)
private val PassFg = Color(0xFF047857)
private val WarnBg = Color(0xFFFFFBEB)
private val WarnFg = Color(0xFFB45309)
private val ErrBg = Color(0xFFFEF2F2)
private val ErrFg = Color(0xFFB91C1C)

@Composable
fun VerifyMyDataScreen(
    companyName: String,
    parties: List<PartyEntity>,
    partyGroups: List<PartyGroupEntity>,
    stockItems: List<StockItemEntity>,
    vouchers: List<VoucherEntity>,
    voucherLineItems: List<VoucherLineItemEntity>,
    journalVouchers: List<JournalVoucherEntity>,
    journalLines: List<JournalLineEntity>,
    pendingOutboxCount: Int,
    failedOutboxCount: Int,
    openConflictCount: Int,
    onBack: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var auditRunTick by remember { mutableIntStateOf(0) }
    var expandedCheckId by remember { mutableStateOf<String?>(null) }

    val report = remember(
        auditRunTick,
        parties,
        partyGroups,
        stockItems,
        vouchers,
        voucherLineItems,
        journalVouchers,
        journalLines,
        pendingOutboxCount,
        failedOutboxCount,
        openConflictCount
    ) {
        DataIntegrityVerifier.runAudit(
            parties = parties,
            partyGroups = partyGroups,
            stockItems = stockItems,
            vouchers = vouchers,
            voucherLineItems = voucherLineItems,
            journalVouchers = journalVouchers,
            journalLines = journalLines,
            pendingOutboxCount = pendingOutboxCount,
            failedOutboxCount = failedOutboxCount,
            openConflictCount = openConflictCount
        )
    }

    val timestampLabel = remember(report.generatedAtMs) {
        SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.US).format(Date(report.generatedAtMs))
    }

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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Primary)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Verify My Data",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Primary
                    )
                    Text(
                        text = "$companyName • Read-only integrity audit",
                        fontSize = 11.sp,
                        color = SlateMuted
                    )
                }
                Button(
                    onClick = {
                        auditRunTick++
                        onShowFeedback("Data verification complete: ${report.passedCount} passed, ${report.warningCount} warnings, ${report.errorCount} errors")
                    },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Secondary, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("verify_my_data_rerun_btn")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Re-Verify", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AuditStatPill("Passed", report.passedCount, PassBg, PassFg, Modifier.weight(1f))
                            AuditStatPill("Warnings", report.warningCount, WarnBg, WarnFg, Modifier.weight(1f))
                            AuditStatPill("Errors", report.errorCount, ErrBg, ErrFg, Modifier.weight(1f))
                        }
                        HorizontalDivider(color = SlateBorder)
                        Text(
                            text = "Scanned ${report.checkedParties} parties, ${report.checkedItems} items, ${report.checkedVouchers} vouchers, ${report.checkedJournals} active journals • $timestampLabel",
                            fontSize = 11.sp,
                            color = SlateMuted
                        )
                        Text(
                            text = "Verification is strictly read-only and never modifies or deletes your records.",
                            fontSize = 11.sp,
                            color = SlateMuted,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            items(report.checks, key = { it.id }) { check ->
                AuditCheckCard(
                    check = check,
                    expanded = expandedCheckId == check.id,
                    onToggleExpand = {
                        expandedCheckId = if (expandedCheckId == check.id) null else check.id
                    }
                )
            }
        }
    }
}

@Composable
private fun AuditStatPill(
    label: String,
    count: Int,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = count.toString(), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = fg)
            Text(text = label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = fg)
        }
    }
}

@Composable
private fun AuditCheckCard(
    check: DataIntegrityCheckResult,
    expanded: Boolean,
    onToggleExpand: () -> Unit
) {
    val (bg, fg, icon) = when (check.severity) {
        DataCheckSeverity.PASS -> Triple(PassBg, PassFg, Icons.Rounded.CheckCircle)
        DataCheckSeverity.WARNING -> Triple(WarnBg, WarnFg, Icons.Rounded.WarningAmber)
        DataCheckSeverity.ERROR -> Triple(ErrBg, ErrFg, Icons.Rounded.ErrorOutline)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, if (check.severity == DataCheckSeverity.ERROR) Error.copy(alpha = 0.4f) else SlateBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = check.details.isNotEmpty()) { onToggleExpand() }
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(bg, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(19.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = check.title,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Primary
                    )
                    Text(
                        text = check.summary,
                        fontSize = 11.sp,
                        color = SlateMuted
                    )
                }
                if (check.details.isNotEmpty()) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = SlateMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (expanded && check.details.isNotEmpty()) {
                HorizontalDivider(color = SlateBorder)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceContainer, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    check.details.forEach { detail ->
                        Text(
                            text = "• $detail",
                            fontSize = 11.sp,
                            color = Primary
                        )
                    }
                }
            }
        }
    }
}
