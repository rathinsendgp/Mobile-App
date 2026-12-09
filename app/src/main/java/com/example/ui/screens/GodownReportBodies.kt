package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GodownReportOutput
import com.example.viewmodel.formatIndianLong
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

// Exact HTML design palette shared by all 5 Godown Report pages
internal val GdrBg = Color(0xFFF8FAFC)
internal val GdCard = Color(0xFFFFFFFF)
internal val GdContainer = Color(0xFFF1F5F9)
internal val GdPrimary = Color(0xFF0F172A)
internal val GdTextSecondary = Color(0xFF475569)
internal val GdTextMuted = Color(0xFF94A3B8)
internal val GdrBorder = Color(0xFFE2E8F0)
internal val GdrBorderSubtle = Color(0xFFF1F5F9)
internal val GdSuccess = Color(0xFF047857)
internal val GdSuccessBg = Color(0x1A10B981)
internal val GdSuccessBorder = Color(0x4010B981)
internal val GdInfo = Color(0xFF1D4ED8)
internal val GdInfoBg = Color(0x142563EB)
internal val GdInfoBorder = Color(0x332563EB)
internal val GdError = Color(0xFFDC2626)
internal val GdErrorBg = Color(0x14EF4444)
internal val GdErrorBorder = Color(0x38EF4444)
internal val GdWarning = Color(0xFFB45309)
internal val GdWarningBg = Color(0x1FF59E0B)
internal val GdWarningBorder = Color(0x40F59E0B)

internal fun formatGodownInr(amount: Double): String {
    if (!amount.isFinite()) return "₹0.00"
    val paiseTotal = (abs(amount) * 100.0).roundToLong()
    val rupees = paiseTotal / 100L
    val paise = (paiseTotal % 100L).toInt()
    val intPart = formatIndianLong(rupees)
    val sign = if (amount < -0.004) "-" else ""
    return "${sign}₹$intPart.${paise.toString().padStart(2, '0')}"
}

internal fun formatGodownQty(qty: Double): String {
    if (!qty.isFinite()) return "0"
    val rounded = qty.roundToLong()
    return if (abs(qty - rounded.toDouble()) < 0.005) {
        val sign = if (rounded < 0L) "-" else ""
        "$sign${formatIndianLong(abs(rounded))}"
    } else {
        String.format(Locale.US, "%.2f", qty).trimEnd('0').trimEnd('.')
    }
}

internal fun formatGodownDisplayDate(iso: String): String {
    val clean = iso.trim()
    if (clean.length < 10) return clean.ifBlank { "—" }
    return runCatching {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(clean.substring(0, 10))
        if (parsed != null) SimpleDateFormat("dd MMM yyyy", Locale.US).format(parsed) else clean
    }.getOrDefault(clean)
}

internal fun formatGodownShortRange(startIso: String, endIso: String): String {
    val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val shortFmt = SimpleDateFormat("MMM dd", Locale.US)
    val s = startIso.trim().takeIf { it.length >= 10 }?.let {
        runCatching { inFmt.parse(it.substring(0, 10))?.let { d -> shortFmt.format(d) } }.getOrNull()
    }
    val e = endIso.trim().takeIf { it.length >= 10 }?.let {
        runCatching { inFmt.parse(it.substring(0, 10))?.let { d -> shortFmt.format(d) } }.getOrNull()
    }
    return when {
        s != null && e != null -> "$s - $e"
        s != null -> "From $s"
        e != null -> "Up to $e"
        else -> "All Dates"
    }
}

@Composable
internal fun GodownSummarySectionCard(
    title: String,
    badgeText: String,
    leftLabel: String,
    leftValue: String,
    leftSubtext: String? = null,
    rightLabel: String,
    rightValue: String,
    rightSubtext: String? = null
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = GdCard,
        border = BorderStroke(1.dp, GdrBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("godown_report_summary_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = GdPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(GdInfoBg)
                        .border(1.dp, GdInfoBorder, RoundedCornerShape(999.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = GdInfo,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Left neutral KPI card
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .background(GdrBg)
                        .border(1.dp, GdrBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = leftLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = GdTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = leftValue,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = GdPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!leftSubtext.isNullOrBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = leftSubtext,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = GdSuccess,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Right highlighted success KPI card
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .background(GdSuccessBg)
                        .border(1.dp, GdSuccessBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = rightLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = GdSuccess,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = rightValue,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = GdSuccess,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!rightSubtext.isNullOrBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = rightSubtext,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = GdSuccess,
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
internal fun GodownRegisterSectionHeader(
    title: String,
    countBadge: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = GdPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(GdCard)
                .border(1.dp, GdrBorder, RoundedCornerShape(999.dp))
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(
                text = countBadge,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = GdTextSecondary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
internal fun GodownEmptyStateCard(
    title: String = "No matching records",
    subtitle: String = "Try adjusting your godown, date range, or search filters."
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = GdCard,
        border = BorderStroke(1.dp, GdrBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("godown_report_empty_state")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(GdContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SearchOff,
                    contentDescription = "No records found",
                    tint = GdTextMuted,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = GdPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = GdTextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
internal fun GodownRegisterFooterNote(text: String) {
    Text(
        text = text,
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        color = GdTextMuted,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    )
}

@Composable
private fun GodownPillTag(
    text: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(GdContainer)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text.ifBlank { "Main Godown" },
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = GdTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ==================== 1. GODOWN-WISE STOCK SUMMARY CARD ====================

@Composable
internal fun GodownStockSummaryCard(row: Map<String, String>) {
    val name = row["godownName"].orEmpty().ifBlank { "Godown" }
    val type = row["godownType"].orEmpty().ifBlank { "MAIN" }.replace("_", " ")
    val code = row["godownCode"].orEmpty()
    val skus = row["skuCount"]?.toIntOrNull() ?: 0
    val onHand = row["onHandQty"]?.toDoubleOrNull() ?: 0.0
    val avail = row["availableQty"]?.toDoubleOrNull() ?: 0.0
    val res = row["reservedQty"]?.toDoubleOrNull() ?: 0.0
    val trn = row["inTransitQty"]?.toDoubleOrNull() ?: 0.0
    val dmg = row["damagedQty"]?.toDoubleOrNull() ?: 0.0
    val stockVal = row["stockValue"]?.toDoubleOrNull() ?: 0.0

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = GdCard,
        border = BorderStroke(1.dp, GdrBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Top Row: Godown Name + Type Badge | Code
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = name,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = GdPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(GdInfoBg)
                            .border(1.dp, GdInfoBorder, RoundedCornerShape(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = type,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = GdInfo,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                if (code.isNotBlank()) {
                    Text(
                        text = code,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = GdInfo,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }

            // Middle Row: SKUs / On-Hand / Avail
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MetricLabelValue("SKUs: ", skus.toString(), GdPrimary)
                MetricLabelValue("On-Hand: ", formatGodownQty(onHand), GdPrimary)
                MetricLabelValue("Avail: ", formatGodownQty(avail), GdSuccess)
            }

            HorizontalDivider(thickness = 1.dp, color = GdrBorderSubtle)

            // Bottom Row: Res / Trn / Dmg | Stock Value
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Res: ${formatGodownQty(res)}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = GdTextSecondary
                    )
                    Text(
                        text = "Trn: ${formatGodownQty(trn)}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = GdTextSecondary
                    )
                    Text(
                        text = "Dmg: ${formatGodownQty(dmg)}",
                        fontSize = 11.sp,
                        fontWeight = if (dmg > 0.0001) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (dmg > 0.0001) GdError else GdTextSecondary
                    )
                }
                Text(
                    text = formatGodownInr(stockVal),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = GdSuccess,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

// ==================== 2. GODOWN STOCK DETAILS CARD ====================

@Composable
internal fun GodownStockDetailCard(row: Map<String, String>) {
    val itemName = row["itemName"].orEmpty().ifBlank { "Unnamed Product" }
    val sku = row["sku"].orEmpty().ifBlank { row["itemCode"].orEmpty() }
    val godownCode = row["godownCode"].orEmpty()
    val godownName = row["godownName"].orEmpty().ifBlank { "Main Godown" }
    val onHand = row["onHandQty"]?.toDoubleOrNull() ?: 0.0
    val res = row["reservedQty"]?.toDoubleOrNull() ?: 0.0
    val dmg = row["damagedQty"]?.toDoubleOrNull() ?: 0.0
    val avail = row["availableQty"]?.toDoubleOrNull() ?: 0.0

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = GdCard,
        border = BorderStroke(1.dp, GdrBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = itemName,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = GdPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 16.sp
                    )
                    if (sku.isNotBlank()) {
                        Text(
                            text = sku,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = GdTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (godownCode.isNotBlank()) {
                    Text(
                        text = godownCode,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = GdInfo,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GodownPillTag(
                        text = godownName,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = "OH: ${formatGodownQty(onHand)}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = GdPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "Res: ${formatGodownQty(res)}",
                        fontSize = 11.sp,
                        color = GdTextSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "Dmg: ${formatGodownQty(dmg)}",
                        fontSize = 11.sp,
                        color = if (dmg > 0.0001) GdError else GdTextSecondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Text(
                    text = "Avail: ${formatGodownQty(avail)}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (avail < 0.0) GdError else GdSuccess,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

// ==================== 3. STOCK TRANSFER REGISTER CARD ====================

@Composable
internal fun GodownTransferRegisterCard(row: Map<String, String>) {
    val trfNo = row["transferNumber"].orEmpty().ifBlank { "TRF" }
    val dateLabel = formatGodownDisplayDate(row["transferDate"].orEmpty())
    val status = row["status"].orEmpty().ifBlank { "DRAFT" }
    val productSummary = row["productSummary"].orEmpty().ifBlank { "Stock Transfer" }
    val fromName = row["fromGodownName"].orEmpty().ifBlank { "Source" }
    val toName = row["toGodownName"].orEmpty().ifBlank { "Destination" }
    val totalQty = row["totalQty"]?.toDoubleOrNull() ?: 0.0
    val receivedQty = row["receivedQty"]?.toDoubleOrNull() ?: 0.0

    val normStatus = status.trim().uppercase(Locale.US)
    val (badgeText, badgeFg, badgeBg, badgeBorder) = when (normStatus) {
        "COMPLETED", "RECEIVED" -> StatusStyle(normStatus, GdSuccess, GdSuccessBg, GdSuccessBorder)
        "IN_TRANSIT", "DISPATCHED", "PARTIALLY_RECEIVED", "APPROVED" ->
            StatusStyle(normStatus.replace("_", " "), GdInfo, GdInfoBg, GdInfoBorder)
        "REJECTED", "CANCELLED" -> StatusStyle(normStatus, GdError, GdErrorBg, GdErrorBorder)
        else -> StatusStyle(normStatus.replace("_", " "), GdWarning, GdWarningBg, GdWarningBorder)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = GdCard,
        border = BorderStroke(1.dp, GdrBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = trfNo,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = GdInfo,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "• $dateLabel",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = GdTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(badgeBg)
                        .border(1.dp, badgeBorder, RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeFg,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Text(
                text = productSummary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = GdPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 16.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GodownPillTag(text = fromName, modifier = Modifier.weight(1f, fill = false))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = "to",
                        tint = GdTextMuted,
                        modifier = Modifier.size(12.dp)
                    )
                    GodownPillTag(text = toName, modifier = Modifier.weight(1f, fill = false))
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Trf: ${formatGodownQty(totalQty)}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = GdPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "Rcv: ${formatGodownQty(receivedQty)}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = GdSuccess,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

// ==================== 4 & 5. GODOWN SALES / PURCHASE REGISTER CARD ====================

@Composable
internal fun GodownVoucherLineCard(row: Map<String, String>) {
    val itemName = row["itemName"].orEmpty().ifBlank { "Item" }
    val docNumber = row["docNumber"].orEmpty()
    val godownName = row["godownName"].orEmpty().ifBlank { "Main Godown" }
    val qty = row["quantity"]?.toDoubleOrNull() ?: 0.0
    val taxable = row["taxableAmount"]?.toDoubleOrNull() ?: (row["totalAmount"]?.toDoubleOrNull() ?: 0.0)
    val total = row["totalAmount"]?.toDoubleOrNull() ?: 0.0

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = GdCard,
        border = BorderStroke(1.dp, GdrBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = itemName,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = GdPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 16.sp,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )
                if (docNumber.isNotBlank()) {
                    Text(
                        text = docNumber,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = GdInfo,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GodownPillTag(
                        text = godownName,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        text = "Qty: ${formatGodownQty(qty)}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = GdPrimary,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = "Tax: ${formatGodownInr(taxable)}",
                        fontSize = 11.sp,
                        color = GdTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = formatGodownInr(total),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = GdSuccess,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

// ==================== REPORT METADATA + SUMMARY BUILDER ====================

internal data class GodownReportUiSpec(
    val id: String,
    val headerTitle: String,
    val summaryTitle: String,
    val listTitle: String,
    val searchLabel: String,
    val searchPlaceholder: String,
    val secondaryCodeLabel: String,
    val secondaryCodePlaceholder: String,
    val usesGodownTypeInsteadOfCategory: Boolean = false,
    val usesTransferStatus: Boolean = false,
    val fileSlug: String
)

internal fun resolveGodownReportSpec(reportId: String): GodownReportUiSpec = when (reportId) {
    "godown_stock_summary" -> GodownReportUiSpec(
        id = "godown_stock_summary",
        headerTitle = "Godown-wise Stock Summary",
        summaryTitle = "Stock Summary",
        listTitle = "Godown Breakdown",
        searchLabel = "Search",
        searchPlaceholder = "Search godown or product...",
        secondaryCodeLabel = "Code Search",
        secondaryCodePlaceholder = "e.g. GD-001",
        usesGodownTypeInsteadOfCategory = true,
        fileSlug = "Godown_Stock_Summary"
    )
    "godown_stock_details" -> GodownReportUiSpec(
        id = "godown_stock_details",
        headerTitle = "Godown Stock Details",
        summaryTitle = "Stock Summary",
        listTitle = "Godown Stock List",
        searchLabel = "Product Search",
        searchPlaceholder = "Search product name, SKU...",
        secondaryCodeLabel = "SKU / Code",
        secondaryCodePlaceholder = "e.g. GD-001",
        fileSlug = "Godown_Stock_Details"
    )
    "godown_transfer_register" -> GodownReportUiSpec(
        id = "godown_transfer_register",
        headerTitle = "Stock Transfer Register",
        summaryTitle = "Transfer Summary",
        listTitle = "Transfer Register",
        searchLabel = "Product Search",
        searchPlaceholder = "Search product or transfer...",
        secondaryCodeLabel = "Transfer No.",
        secondaryCodePlaceholder = "e.g. TRF-0002",
        usesTransferStatus = true,
        fileSlug = "Stock_Transfer_Register"
    )
    "godown_sales_report" -> GodownReportUiSpec(
        id = "godown_sales_report",
        headerTitle = "Godown-wise Sales Report",
        summaryTitle = "Sales Summary",
        listTitle = "Detailed Sales Register",
        searchLabel = "Product Search",
        searchPlaceholder = "Search product name...",
        secondaryCodeLabel = "Invoice No. Search",
        secondaryCodePlaceholder = "e.g. INV-001",
        fileSlug = "Godown_Sales_Report"
    )
    "godown_purchase_report" -> GodownReportUiSpec(
        id = "godown_purchase_report",
        headerTitle = "Godown-wise Purchase Report",
        summaryTitle = "Purchase Summary",
        listTitle = "Detailed Purchase Register",
        searchLabel = "Product Search",
        searchPlaceholder = "Search product name...",
        secondaryCodeLabel = "Bill No. Search",
        secondaryCodePlaceholder = "e.g. PB-0001",
        fileSlug = "Godown_Purchase_Report"
    )
    else -> GodownReportUiSpec(
        id = reportId,
        headerTitle = "Godown Report",
        summaryTitle = "Summary",
        listTitle = "Records",
        searchLabel = "Search",
        searchPlaceholder = "Search...",
        secondaryCodeLabel = "Code Search",
        secondaryCodePlaceholder = "Search code...",
        fileSlug = "Godown_Report"
    )
}

@Composable
internal fun GodownReportSummaryBlock(
    reportId: String,
    output: GodownReportOutput
) {
    val count = output.rows.size
    when (reportId) {
        "godown_stock_summary" -> {
            val onHand = output.totals["onHandQty"] ?: 0.0
            val avail = output.totals["availableQty"] ?: 0.0
            val stockVal = output.totals["stockValue"] ?: 0.0
            GodownSummarySectionCard(
                title = "Stock Summary",
                badgeText = if (count == 1) "1 Godown" else "$count Godowns",
                leftLabel = "On-Hand Qty",
                leftValue = "${formatGodownQty(onHand)} PCS",
                leftSubtext = "Avail: ${formatGodownQty(avail)} PCS",
                rightLabel = "Stock Value",
                rightValue = formatGodownInr(stockVal)
            )
        }
        "godown_stock_details" -> {
            val onHand = output.totals["onHandQty"] ?: 0.0
            val avail = output.totals["availableQty"] ?: 0.0
            GodownSummarySectionCard(
                title = "Stock Summary",
                badgeText = if (count == 1) "1 Item" else "$count Items",
                leftLabel = "On-Hand Qty",
                leftValue = "${formatGodownQty(onHand)} PCS",
                rightLabel = "Available Qty",
                rightValue = "${formatGodownQty(avail)} PCS"
            )
        }
        "godown_transfer_register" -> {
            val trfQty = output.totals["transferQty"] ?: 0.0
            val rcvQty = output.totals["receivedQty"] ?: 0.0
            GodownSummarySectionCard(
                title = "Transfer Summary",
                badgeText = if (count == 1) "1 Transfer" else "$count Transfers",
                leftLabel = "Transfer Qty",
                leftValue = "${formatGodownQty(trfQty)} PCS",
                rightLabel = "Received Qty",
                rightValue = "${formatGodownQty(rcvQty)} PCS"
            )
        }
        "godown_sales_report" -> {
            val docCount = (output.totals["docCount"] ?: 0.0).roundToLong().toInt()
            val totalQty = output.totals["totalQty"] ?: 0.0
            val totalAmt = output.totals["totalAmount"] ?: 0.0
            GodownSummarySectionCard(
                title = "Sales Summary",
                badgeText = if (docCount == 1) "1 Invoice" else "$docCount Invoices",
                leftLabel = "Total Quantity",
                leftValue = "${formatGodownQty(totalQty)} PCS",
                rightLabel = "Total Sales Amount",
                rightValue = formatGodownInr(totalAmt)
            )
        }
        "godown_purchase_report" -> {
            val docCount = (output.totals["docCount"] ?: 0.0).roundToLong().toInt()
            val totalQty = output.totals["totalQty"] ?: 0.0
            val totalAmt = output.totals["totalAmount"] ?: 0.0
            GodownSummarySectionCard(
                title = "Purchase Summary",
                badgeText = if (docCount == 1) "1 Bill" else "$docCount Bills",
                leftLabel = "Total Quantity",
                leftValue = "${formatGodownQty(totalQty)} PCS",
                rightLabel = "Total Purchase Amount",
                rightValue = formatGodownInr(totalAmt)
            )
        }
    }
}

internal fun godownListCountBadge(reportId: String, count: Int): String = when (reportId) {
    "godown_stock_summary", "godown_transfer_register" ->
        if (count == 1) "1 Record" else "$count Records"
    else -> if (count == 1) "1 Item" else "$count Items"
}

internal fun godownFooterNote(reportId: String, count: Int): String = when (reportId) {
    "godown_stock_summary" -> "Showing all $count godowns • End of stock summary"
    "godown_stock_details" -> "Showing all $count stock items • End of godown stock list"
    "godown_transfer_register" -> "Showing all $count transfer records • End of register"
    "godown_sales_report" -> "Showing all $count sales line items • End of register"
    "godown_purchase_report" -> "Showing all $count purchase line items • End of register"
    else -> "Showing all $count records • End of report"
}

@Composable
private fun MetricLabelValue(label: String, value: String, valueColor: Color) {
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = GdTextSecondary, fontWeight = FontWeight.Medium)) {
                append(label)
            }
            withStyle(SpanStyle(color = valueColor, fontWeight = FontWeight.Bold)) {
                append(value)
            }
        },
        fontSize = 11.sp,
        maxLines = 1,
        softWrap = false
    )
}

private data class StatusStyle(
    val label: String,
    val fg: Color,
    val bg: Color,
    val border: Color
)
