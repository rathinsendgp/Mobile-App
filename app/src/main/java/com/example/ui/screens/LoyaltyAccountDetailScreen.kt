package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Redeem
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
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
import com.example.data.LoyaltyCustomerAccount
import com.example.data.LoyaltyTransaction
import com.example.ui.components.BuildXBottomBarContainer
import com.example.ui.components.BuildXSectionLabel
import com.example.ui.components.BuildXTopBar
import com.example.ui.components.BuildXTopBarIconButton
import com.example.ui.theme.AmberBadgeBg
import com.example.ui.theme.AmberBorder
import com.example.ui.theme.AmberSoftBg
import com.example.ui.theme.AmberText
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.BlueSoftBorder
import com.example.ui.theme.CardStroke
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.OnSurface
import com.example.ui.theme.PayableAccentRed
import com.example.ui.theme.PayableBadgeBg
import com.example.ui.theme.PayableBg
import com.example.ui.theme.PayableSubText
import com.example.ui.theme.PayableText
import com.example.ui.theme.Primary
import com.example.ui.theme.ReceivableBadgeBg
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableSubText
import com.example.ui.theme.ReceivableText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SkyBadgeBg
import com.example.ui.theme.SkyBadgeBorder
import com.example.ui.theme.SkyBadgeText
import com.example.ui.theme.SlateBg
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateLight
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface as PageSurface
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceContainerHigh
import com.example.viewmodel.formatInr

@Composable
fun LoyaltyAccountDetailScreen(
    account: LoyaltyCustomerAccount,
    pointValueInr: Double,
    companyName: String = "BLUEBIRD ENTERPRISE",
    autoRedeemMinBill: Double = 500.0,
    onBack: () -> Unit,
    onCreditOrRedeemPoints: (points: Int, isRedeem: Boolean, reason: String) -> Unit,
    onToggleAutoApply: () -> Unit,
    onToggleActive: () -> Unit,
    onShowFeedback: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var showPointsModal by remember { mutableStateOf(false) }
    var startAsRedeem by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showDeactivateDialog by remember { mutableStateOf(false) }

    val worthInr = account.availablePoints * pointValueInr
    val isPremiumTier = account.tier.equals("Gold", ignoreCase = true) ||
        account.tier.equals("Platinum", ignoreCase = true)

    val loyaltyDetailKpis = listOf(
        "Customer" to account.partyName,
        "Account Code" to account.accountCode,
        "Available Points" to "${account.availablePoints} pts (${formatInr(worthInr)})",
        "Tier / Status" to "${account.tier} (${if (account.isActive) "Active" else "Inactive"})"
    )
    val loyaltyDetailHeaders = listOf("Date", "Type", "Invoice / Ref", "Points", "Notes")
    val loyaltyDetailRows = if (account.transactions.isNotEmpty()) {
        account.transactions.map { tx ->
            listOf(
                tx.dateLabel,
                tx.type,
                tx.title.ifBlank { "-" },
                if (tx.pointsDelta >= 0) "+${tx.pointsDelta}" else "${tx.pointsDelta}",
                tx.referenceNote.ifBlank { "-" }
            )
        }
    } else {
        listOf(
            listOf("-", "EARNED TOTAL", account.accountCode, "+${account.earnedPoints}", "Lifetime accrued"),
            listOf("-", "REDEEMED TOTAL", account.accountCode, "-${account.redeemedPoints}", "Lifetime redeemed"),
            listOf("-", "CLOSING BALANCE", account.accountCode, "${account.availablePoints}", "Worth ${formatInr(worthInr)}")
        )
    }

    fun shareLoyaltyCard() {
        com.example.util.WindowsExcelExporter.shareWindowsReportPdf(
            context = context,
            fileBaseName = "Loyalty_${account.accountCode}_${account.partyName}",
            companyName = companyName,
            title = "LOYALTY ACCOUNT STATEMENT",
            subtitle = "${account.partyName} • ${account.accountCode}",
            periodLabel = "Full Ledger",
            fyLabel = "FY 2026-27",
            kpiPairs = loyaltyDetailKpis,
            headers = loyaltyDetailHeaders,
            rows = loyaltyDetailRows,
            footerNote = "1 pt = ${formatInr(pointValueInr)} • Generated by $companyName",
            extraCaption = "Loyalty Statement — ${account.partyName}: ${account.availablePoints} pts (${formatInr(worthInr)})"
        ).onFailure { err ->
            onShowFeedback("PDF share failed: ${err.message ?: "Unavailable"}")
        }
    }

    fun downloadLoyaltyPdf() {
        com.example.util.WindowsExcelExporter.saveWindowsReportPdfToDownloads(
            context = context,
            fileBaseName = "Loyalty_${account.accountCode}_${account.partyName}",
            companyName = companyName,
            title = "LOYALTY ACCOUNT STATEMENT",
            subtitle = "${account.partyName} • ${account.accountCode}",
            periodLabel = "Full Ledger",
            fyLabel = "FY 2026-27",
            kpiPairs = loyaltyDetailKpis,
            headers = loyaltyDetailHeaders,
            rows = loyaltyDetailRows,
            footerNote = "1 pt = ${formatInr(pointValueInr)} • Generated by $companyName"
        ).onSuccess { path ->
            onShowFeedback("Downloaded PDF: $path")
        }.onFailure { err ->
            onShowFeedback("PDF download failed: ${err.message ?: "Unavailable"}")
        }
    }

    fun printLoyaltyPdf() {
        com.example.util.WindowsExcelExporter.printWindowsReport(
            context = context,
            companyName = companyName,
            title = "LOYALTY ACCOUNT STATEMENT",
            subtitle = "${account.partyName} • ${account.accountCode}",
            periodLabel = "Full Ledger",
            fyLabel = "FY 2026-27",
            kpiPairs = loyaltyDetailKpis,
            headers = loyaltyDetailHeaders,
            rows = loyaltyDetailRows,
            footerNote = "1 pt = ${formatInr(pointValueInr)} • Generated by $companyName"
        ).onSuccess {
            onShowFeedback("Opened print preview for ${account.partyName}")
        }.onFailure { err ->
            onShowFeedback("Print failed: ${err.message ?: "Unavailable"}")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageSurface)
    ) {
        // 1. Unified Clean Light Top Bar matching all other BuildX screens
        BuildXTopBar(
            title = "Loyalty Account Ledger",
            subtitle = "Account ${account.accountCode} • $companyName",
            badgeText = "LOYALTY REWARDS",
            onBack = onBack,
            backTestTag = "loyalty_detail_back_btn",
            trailingContent = {
                BuildXTopBarIconButton(
                    icon = Icons.Rounded.Share,
                    contentDescription = "Share customer points PDF",
                    onClick = { shareLoyaltyCard() }
                )
                Box {
                    BuildXTopBarIconButton(
                        icon = Icons.Rounded.MoreVert,
                        contentDescription = "More account options",
                        onClick = { showMoreMenu = true }
                    )
                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Credit Points (+)") },
                            onClick = {
                                showMoreMenu = false
                                startAsRedeem = false
                                showPointsModal = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Redeem Points (-)") },
                            onClick = {
                                showMoreMenu = false
                                startAsRedeem = true
                                showPointsModal = true
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Download Statement PDF") },
                            onClick = {
                                showMoreMenu = false
                                downloadLoyaltyPdf()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Print Statement") },
                            onClick = {
                                showMoreMenu = false
                                printLoyaltyPdf()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Share Statement PDF") },
                            onClick = {
                                showMoreMenu = false
                                shareLoyaltyCard()
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (account.isActive) "Deactivate Loyalty" else "Reactivate Loyalty",
                                    color = if (account.isActive) PayableAccentRed else ReceivableSubText
                                )
                            },
                            onClick = {
                                showMoreMenu = false
                                showDeactivateDialog = true
                            }
                        )
                    }
                }
            }
        )

        // 2. Scrollable Body
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Card 1: Customer Profile Card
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
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (account.isActive) ReceivableBg else PayableBg,
                                    border = BorderStroke(
                                        1.dp,
                                        if (account.isActive) ReceivableBadgeBg else PayableBadgeBg
                                    )
                                ) {
                                    Text(
                                        text = if (account.isActive) "ACTIVE" else "INACTIVE",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (account.isActive) ReceivableText else PayableText,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isPremiumTier) AmberSoftBg else SkyBadgeBg,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isPremiumTier) AmberBorder else SkyBadgeBorder
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MilitaryTech,
                                            contentDescription = null,
                                            tint = if (isPremiumTier) AmberText else SkyBadgeText,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = "${account.tier} Tier",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isPremiumTier) AmberText else SkyBadgeText
                                        )
                                    }
                                }
                            }

                            Text(
                                text = "${account.partyName}${if (account.area.isNotBlank()) " (${account.area})" else ""}",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnSurface,
                            )

                            // Bordered Metadata Grid
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SlateBg,
                                border = BorderStroke(1.dp, CardStroke),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Mobile Contact", fontSize = 12.sp, color = SlateLight)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = account.phone,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = OnSurface
                                            )
                                            Surface(
                                                onClick = {
                                                    runCatching {
                                                        context.startActivity(
                                                            Intent(Intent.ACTION_DIAL, Uri.parse("tel:${account.phone}"))
                                                        )
                                                    }
                                                },
                                                shape = RoundedCornerShape(7.dp),
                                                color = BlueSoftBg,
                                                border = BorderStroke(1.dp, BlueSoftBorder),
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Call,
                                                        contentDescription = "Call customer",
                                                        tint = Secondary,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                            Surface(
                                                onClick = {
                                                    com.example.util.WindowsExcelExporter.shareWindowsReportPdfOnWhatsApp(
                                                        context = context,
                                                        fileBaseName = "Loyalty_${account.accountCode}_${account.partyName}",
                                                        companyName = companyName,
                                                        title = "LOYALTY ACCOUNT STATEMENT",
                                                        subtitle = "${account.partyName} • ${account.accountCode}",
                                                        periodLabel = "Full Ledger",
                                                        fyLabel = "FY 2026-27",
                                                        kpiPairs = loyaltyDetailKpis,
                                                        headers = loyaltyDetailHeaders,
                                                        rows = loyaltyDetailRows,
                                                        footerNote = "1 pt = ${formatInr(pointValueInr)} • Generated by $companyName",
                                                        recipientPhone = account.phone,
                                                        extraCaption = "Loyalty Statement — ${account.partyName}: ${account.availablePoints} pts (${formatInr(worthInr)})"
                                                    ).onFailure {
                                                        onShowFeedback("WhatsApp PDF share unavailable")
                                                    }
                                                },
                                                shape = RoundedCornerShape(7.dp),
                                                color = ReceivableBg,
                                                border = BorderStroke(1.dp, ReceivableBadgeBg),
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Chat,
                                                        contentDescription = "Message on WhatsApp",
                                                        tint = ReceivableSubText,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Customer Group", fontSize = 12.sp, color = SlateLight)
                                        Surface(
                                            shape = RoundedCornerShape(5.dp),
                                            color = Color.White,
                                            border = BorderStroke(1.dp, CardStroke)
                                        ) {
                                            Text(
                                                text = account.partyGroup,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = SlateMuted,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Registered GSTIN", fontSize = 12.sp, color = SlateLight)
                                        Text(
                                            text = account.gstin.ifBlank { "Unregistered (URP)" },
                                            fontSize = 12.sp,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Medium,
                                            color = OnSurface
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Text("Last Transaction", fontSize = 12.sp, color = SlateLight)
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = account.lastBillDate,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = OnSurface
                                            )
                                            Text(
                                                text = account.lastBillRef,
                                                fontSize = 12.sp,
                                                color = SlateLight
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = SurfaceContainer, thickness = 1.dp)

                            // Auto-apply toggle row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(BlueSoftBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Bolt,
                                            contentDescription = null,
                                            tint = Secondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "Auto-apply on checkout",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = OnSurface
                                        )
                                        Text(
                                            text = "Redeems automatically if bill > ₹${autoRedeemMinBill.toInt()}",
                                            fontSize = 12.sp,
                                            color = SlateLight
                                        )
                                    }
                                }
                                Switch(
                                    checked = account.autoApplyCheckout,
                                    onCheckedChange = { onToggleAutoApply() },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = Secondary,
                                        uncheckedThumbColor = Color.White,
                                        uncheckedTrackColor = SurfaceContainerHigh
                                    )
                                )
                            }
                        }
                    }
                }

                // Card 2: Points & Redemption Matrix Card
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
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(BlueSoftBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AccountBalanceWallet,
                                            contentDescription = null,
                                            tint = Secondary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    Text(
                                        text = "AVAILABLE BALANCE",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SlateLight,
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = SkyBadgeBg,
                                    border = BorderStroke(1.dp, SkyBadgeBorder)
                                ) {
                                    Text(
                                        text = "1 pt = ${formatInr(pointValueInr).replace("₹ ", "₹")}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = SkyBadgeText,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "${account.availablePoints}",
                                        fontSize = 28.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = OnSurface,
                                        lineHeight = 32.sp
                                    )
                                    Text(
                                        text = "pts",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SlateLight,
                                        modifier = Modifier.padding(bottom = 3.dp)
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "Redemption Worth",
                                        fontSize = 12.sp,
                                        color = SlateLight
                                    )
                                    Text(
                                        text = formatInr(worthInr).replace("₹ ", "₹"),
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Secondary
                                    )
                                }
                            }

                            // 3-Column Linear Breakdown Strip
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = ReceivableBg,
                                    border = BorderStroke(1.dp, ReceivableBadgeBg),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text("Earned", fontSize = 10.sp, color = ReceivableText, fontWeight = FontWeight.SemiBold)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ArrowUpward,
                                                contentDescription = null,
                                                tint = ReceivableSubText,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = "${account.earnedPoints}",
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = OnSurface
                                            )
                                        }
                                        Text("Accrued", fontSize = 10.sp, color = SlateLight)
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = PayableBg,
                                    border = BorderStroke(1.dp, PayableBadgeBg),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text("Redeemed", fontSize = 10.sp, color = PayableText, fontWeight = FontWeight.SemiBold)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ArrowDownward,
                                                contentDescription = null,
                                                tint = PayableAccentRed,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = "${account.redeemedPoints}",
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = OnSurface
                                            )
                                        }
                                        Text("Utilized", fontSize = 10.sp, color = SlateLight)
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = SlateBg,
                                    border = BorderStroke(1.dp, CardStroke),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text("Expiring", fontSize = 10.sp, color = SlateMuted, fontWeight = FontWeight.SemiBold)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Schedule,
                                                contentDescription = null,
                                                tint = SlateMuted,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = "${account.expiringSoonPoints} pts",
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = OnSurface
                                            )
                                        }
                                        Text("30 Days", fontSize = 10.sp, color = SlateLight)
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Points History & Vouchers Header
                item {
                    BuildXSectionLabel(
                        title = "Points History & Vouchers",
                        dotColor = Secondary,
                        trailingCaption = "${account.transactions.size} Records",
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                if (account.transactions.isEmpty()) {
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
                                    .padding(vertical = 22.dp, horizontal = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Stars,
                                    contentDescription = null,
                                    tint = Secondary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = "No points transactions yet",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurface
                                )
                                Text(
                                    text = "Tap + Add Points below to credit goodwill or invoice reward points.",
                                    fontSize = 12.sp,
                                    color = SlateLight,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(account.transactions, key = { it.id }) { tx ->
                        LoyaltyHistoryItemCard(tx = tx)
                    }
                }

                // 4. Loyalty Activation / Deactivation Card
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            onClick = { showDeactivateDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            color = if (account.isActive) PayableBg else ReceivableBg,
                            border = BorderStroke(
                                1.dp,
                                if (account.isActive) PayableBadgeBg else ReceivableBadgeBg
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .testTag("loyalty_deactivate_btn")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (account.isActive) Icons.Rounded.Cancel else Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = if (account.isActive) PayableAccentRed else ReceivableSubText,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (account.isActive) {
                                        "Deactivate Loyalty for Customer"
                                    } else {
                                        "Reactivate Loyalty for Customer"
                                    },
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (account.isActive) PayableText else ReceivableText
                                )
                            }
                        }
                        Text(
                            text = if (account.isActive) {
                                "Deactivating locks points accrual and checkout discounts for this customer."
                            } else {
                                "Loyalty rewards are currently paused for this customer account."
                            },
                            fontSize = 12.sp,
                            color = SlateLight,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 6.dp, start = 12.dp, end = 12.dp)
                        )
                    }
                }
            }
        }

        // 3. Sticky Bottom Action Bar matching BuildX Clean Light forms & ledgers
        BuildXBottomBarContainer {
            Surface(
                onClick = { shareLoyaltyCard() },
                shape = RoundedCornerShape(10.dp),
                color = Color.White,
                border = BorderStroke(1.dp, CardStroke),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("loyalty_statement_btn")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        tint = SlateMuted,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Statement",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface
                    )
                }
            }

            Button(
                onClick = {
                    startAsRedeem = false
                    showPointsModal = true
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Secondary,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .testTag("loyalty_add_points_btn")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "Add Points",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    if (showPointsModal) {
        CreditCustomPointsDialog(
            customerName = account.partyName,
            availablePoints = account.availablePoints,
            initialIsRedeem = startAsRedeem,
            onDismiss = { showPointsModal = false },
            onConfirm = { pts, isRedeem, reason ->
                onCreditOrRedeemPoints(pts, isRedeem, reason)
                showPointsModal = false
            }
        )
    }

    if (showDeactivateDialog) {
        AlertDialog(
            onDismissRequest = { showDeactivateDialog = false },
            containerColor = Color.White,
            title = {
                Text(
                    text = if (account.isActive) "Deactivate Loyalty?" else "Reactivate Loyalty?",
                    fontWeight = FontWeight.Bold,
                    color = OnSurface
                )
            },
            text = {
                Text(
                    text = if (account.isActive) {
                        "Are you sure you want to deactivate Loyalty Rewards for ${account.partyName}?"
                    } else {
                        "Re-enable Loyalty Rewards accrual and checkout redemptions for ${account.partyName}?"
                    },
                    color = SlateMuted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onToggleActive()
                        showDeactivateDialog = false
                    }
                ) {
                    Text(
                        text = if (account.isActive) "Deactivate" else "Reactivate",
                        color = if (account.isActive) PayableAccentRed else Secondary,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeactivateDialog = false }) {
                    Text("Cancel", color = SlateMuted)
                }
            }
        )
    }
}

@Composable
internal fun LoyaltyHistoryItemCard(
    tx: LoyaltyTransaction,
    showCustomerName: Boolean = false
) {
    val isRedeem = tx.pointsDelta < 0
    val isBonus = tx.type == "BONUS"

    val iconBg = when {
        isRedeem -> PayableBg
        isBonus -> BlueSoftBg
        else -> ReceivableBg
    }
    val iconTint = when {
        isRedeem -> PayableAccentRed
        isBonus -> Secondary
        else -> ReceivableSubText
    }
    val iconVector = when {
        isRedeem -> Icons.Rounded.Redeem
        isBonus -> Icons.Rounded.CardGiftcard
        else -> Icons.Rounded.ReceiptLong
    }
    val badgeBg = when {
        isRedeem -> PayableBg
        isBonus -> BlueSoftBg
        else -> ReceivableBg
    }
    val badgeBorder = when {
        isRedeem -> PayableBadgeBg
        isBonus -> BlueSoftBorder
        else -> ReceivableBadgeBg
    }
    val badgeText = when {
        isRedeem -> PayableText
        isBonus -> Primary
        else -> ReceivableText
    }
    val statusColor = when {
        isRedeem -> PayableAccentRed
        isBonus -> Secondary
        else -> ReceivableSubText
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
                .padding(11.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = iconVector,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = tx.title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = badgeBg,
                            border = BorderStroke(1.dp, badgeBorder)
                        ) {
                            val prefix = if (tx.pointsDelta > 0) "+" else ""
                            Text(
                                text = "$prefix${tx.pointsDelta} pt",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = badgeText,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (showCustomerName) {
                        Text(
                            text = tx.partyName,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = tx.referenceNote,
                        fontSize = 12.sp,
                        color = SlateMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = tx.dateLabel,
                        fontSize = 12.sp,
                        color = SlateLight
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "Bal: ${tx.balanceAfter} pt",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = OnSurface
                )
                Text(
                    text = tx.statusLabel,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = statusColor
                )
            }
        }
    }
}

@Composable
internal fun CreditCustomPointsDialog(
    customerName: String,
    availablePoints: Int,
    initialIsRedeem: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (points: Int, isRedeem: Boolean, reason: String) -> Unit
) {
    var isRedeem by remember { mutableStateOf(initialIsRedeem) }
    var pointsText by remember { mutableStateOf("") }
    var reasonText by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .imePadding()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                border = BorderStroke(1.dp, CardStroke),
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isRedeem) "Redeem Loyalty Points" else "Credit Custom Points",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = OnSurface
                            )
                            Text(
                                text = "$customerName • Bal: $availablePoints pts",
                                fontSize = 12.sp,
                                color = SlateLight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(8.dp),
                            color = SlateBg,
                            border = BorderStroke(1.dp, CardStroke),
                            modifier = Modifier.size(32.dp)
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

                    // Mode Toggle: Credit (+) | Redeem (-)
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = SlateBg,
                        border = BorderStroke(1.dp, CardStroke),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                onClick = {
                                    isRedeem = false
                                    errorMessage = null
                                },
                                shape = RoundedCornerShape(7.dp),
                                color = if (!isRedeem) Secondary else Color.Transparent,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                ) {
                                    Text(
                                        text = "Credit (+)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (!isRedeem) Color.White else SlateMuted
                                    )
                                }
                            }
                            Surface(
                                onClick = {
                                    isRedeem = true
                                    errorMessage = null
                                },
                                shape = RoundedCornerShape(7.dp),
                                color = if (isRedeem) PayableAccentRed else Color.Transparent,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                ) {
                                    Text(
                                        text = "Redeem (-)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isRedeem) Color.White else SlateMuted
                                    )
                                }
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (isRedeem) "POINTS TO REDEEM" else "POINTS TO CREDIT",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = SlateLight,
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SlateBg,
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                    if (pointsText.isEmpty()) {
                                        Text("e.g. 5", fontSize = 14.sp, color = SlateLight)
                                    }
                                    BasicTextField(
                                        value = pointsText,
                                        onValueChange = { raw ->
                                            pointsText = raw.filter { it.isDigit() }.take(6)
                                            errorMessage = null
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        cursorBrush = SolidColor(Secondary),
                                        textStyle = TextStyle(
                                            fontFamily = InterFontFamily,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = OnSurface
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Text(
                                    text = "pts",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlateLight
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "REASON / REFERENCE",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = SlateLight,
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SlateBg,
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (reasonText.isEmpty()) {
                                    Text(
                                        text = if (isRedeem) "e.g. Invoice checkout discount" else "e.g. Goodwill gesture / Festival incentive",
                                        fontSize = 12.sp,
                                        color = SlateLight,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = reasonText,
                                    onValueChange = { reasonText = it },
                                    singleLine = true,
                                    cursorBrush = SolidColor(Secondary),
                                    textStyle = TextStyle(
                                        fontFamily = InterFontFamily,
                                        fontSize = 14.sp,
                                        color = OnSurface
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    if (errorMessage != null) {
                        Text(
                            text = errorMessage!!,
                            fontSize = 12.sp,
                            color = PayableAccentRed,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, CardStroke),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Cancel",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnSurface
                                )
                            }
                        }
                        Button(
                            onClick = {
                                val pts = pointsText.toIntOrNull() ?: 0
                                if (pts <= 0) {
                                    errorMessage = "Please enter a valid points value."
                                } else if (isRedeem && pts > availablePoints) {
                                    errorMessage = "Exceeds available balance ($availablePoints pts)."
                                } else {
                                    onConfirm(pts, isRedeem, reasonText)
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isRedeem) PayableAccentRed else Secondary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                        ) {
                            Text(
                                text = if (isRedeem) "Confirm Redeem" else "Confirm Credit",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
