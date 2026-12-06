package com.example.ui.screens.reports

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PartyEntity
import com.example.data.VoucherEntity
import com.example.ui.theme.InterFontFamily
import com.example.viewmodel.formatIndianLong
import java.io.OutputStream
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

// Shared Palette matching the 8 BuildX GST HTML Report Templates
internal val TxBg = Color(0xFFF8FAFC)
internal val TxCard = Color(0xFFFFFFFF)
internal val TxSurfaceSoft = Color(0xFFF8FAFC)
internal val TxSurfaceMuted = Color(0xFFF1F5F9)
internal val TxBorder = Color(0xFFE2E8F0)
internal val TxBorderStrong = Color(0xFFCBD5E1)
internal val TxInk = Color(0xFF0F172A)
internal val TxInkSub = Color(0xFF334155)
internal val TxMuted = Color(0xFF64748B)
internal val TxMutedLight = Color(0xFF94A3B8)

internal val TxSkyBg = Color(0xFFEFF6FF)
internal val TxSkySoft = Color(0xFFDBEAFE)
internal val TxSkyBorder = Color(0xFFBFDBFE)
internal val TxSkyBorderStrong = Color(0xFF93C5FD)
internal val TxSky = Color(0xFF2563EB)
internal val TxSkyDark = Color(0xFF1E40AF)

internal val TxEmeraldBg = Color(0xFFECFDF5)
internal val TxEmeraldSoft = Color(0xFFD1FAE5)
internal val TxEmeraldBorder = Color(0xFFA7F3D0)
internal val TxEmeraldBorderStrong = Color(0xFF6EE7B7)
internal val TxEmerald = Color(0xFF059669)
internal val TxEmeraldDark = Color(0xFF047857)
internal val TxEmeraldAccent = Color(0xFF34D399)

internal val TxRoseBg = Color(0xFFFFF1F2)
internal val TxRoseSoft = Color(0xFFFFE4E6)
internal val TxRoseBorder = Color(0xFFFECDD3)
internal val TxRose = Color(0xFFE11D48)
internal val TxRoseDark = Color(0xFFBE123C)

internal val TxAmberBg = Color(0xFFFFFBEB)
internal val TxAmberSoft = Color(0xFFFEF3C7)
internal val TxAmberBorder = Color(0xFFFDE68A)
internal val TxAmber = Color(0xFFD97706)
internal val TxAmberDark = Color(0xFFB45309)

internal val TxTealBg = Color(0xFFF0FDFA)
internal val TxTealSoft = Color(0xFFCCFBF1)
internal val TxTealBorder = Color(0xFF99F6E4)
internal val TxTealDark = Color(0xFF0F766E)

internal val TxIndigoBg = Color(0xFFEEF2FF)
internal val TxIndigoBorder = Color(0xFFC7D2FE)
internal val TxIndigoDark = Color(0xFF4338CA)

enum class TransactionReportType(
    val id: String,
    val title: String,
    val badgeText: String,
    val fileSlug: String,
    val isAsOfDate: Boolean = false
) {
    SALES("sales_report", "Sales Report", "TRANSACTION REPORT", "Sales_Report"),
    PURCHASE("purchase_report", "Purchase Report", "TRANSACTION REPORT", "Purchase_Report"),
    DAY_BOOK("day_book", "Day Book", "TRANSACTION REPORT", "Day_Book"),
    PROFIT_AND_LOSS("profit_and_loss", "Profit & Loss", "TRANSACTION REPORT", "Profit_And_Loss"),
    BILL_WISE_PROFIT("bill_wise_profit", "Bill Wise Profit", "TRANSACTION REPORT", "Bill_Wise_Profit"),
    CASH_FLOW("cash_flow", "Cash Flow Report", "TRANSACTION REPORT", "Cash_Flow_Report"),
    TRIAL_BALANCE("trial_balance", "Trial Balance", "TRANSACTION REPORT", "Trial_Balance"),
    BALANCE_SHEET("balance_sheet", "Balance Sheet", "FINANCIAL REPORT", "Balance_Sheet", isAsOfDate = true),
    PARTY_STATEMENT("party_statement", "Party Statement (Ledger)", "PARTY REPORT", "Party_Statement"),
    PARTY_WISE_PNL("party_wise_pnl", "Party Wise Profit & Loss", "PARTY REPORT", "Party_Wise_PnL"),
    PARTY_REPORT_BY_ITEM("party_report_by_item", "Party Report By Item", "PARTY REPORT", "Party_Report_By_Item"),
    SALE_PURCHASE_BY_PARTY("sale_purchase_by_party", "Sale Purchase By Party", "PARTY REPORT", "Sale_Purchase_By_Party"),
    SALE_PURCHASE_BY_GROUP("sale_purchase_by_group", "Sale Purchase By Party Group", "PARTY REPORT", "Sale_Purchase_By_Group");

    companion object {
        fun fromId(id: String): TransactionReportType =
            entries.firstOrNull { it.id == id } ?: SALES
    }
}

internal fun defaultCustomStartIso(): String {
    val cal = java.util.Calendar.getInstance().apply { set(java.util.Calendar.DAY_OF_MONTH, 1) }
    return java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
}

internal fun defaultCustomEndIso(): String {
    val cal = java.util.Calendar.getInstance()
    return java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
}

internal fun formatIsoShortDisplay(iso: String): String {
    val clean = iso.trim()
    if (clean.length < 10) return clean.ifBlank { "Select" }
    return runCatching {
        val parsed = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(clean.substring(0, 10))
        if (parsed != null) java.text.SimpleDateFormat("dd MMM yyyy", Locale.US).format(parsed) else clean
    }.getOrDefault(clean)
}

internal fun formatIsoCompactRange(startIso: String, endIso: String): String {
    val s = startIso.ifBlank { defaultCustomStartIso() }
    val e = endIso.ifBlank { defaultCustomEndIso() }
    val shortFmt = java.text.SimpleDateFormat("MMM dd", Locale.US)
    val inFmt = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val sLabel = runCatching { inFmt.parse(s)?.let { shortFmt.format(it) } }.getOrNull() ?: s
    val eLabel = runCatching { inFmt.parse(e)?.let { shortFmt.format(it) } }.getOrNull() ?: e
    return "$sLabel - $eLabel"
}

internal fun isoToUtcMillis(iso: String): Long? {
    val clean = iso.trim()
    if (clean.length < 10) return null
    return runCatching {
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = java.util.TimeZone.getTimeZone("UTC")
        }
        fmt.parse(clean.substring(0, 10))?.time
    }.getOrNull()
}

internal fun utcMillisToIso(millis: Long): String {
    val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = java.util.TimeZone.getTimeZone("UTC")
    }
    return fmt.format(java.util.Date(millis))
}

@Immutable
data class ReportFilterState(
    val periodPreset: String = "This Month",
    val customStartIso: String = "",
    val customEndIso: String = "",
    val searchQuery: String = "",
    val partyGroup: String = com.example.util.ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL,
    val partyName: String = "All Parties",
    val paymentMode: String = "All Modes",
    val paymentStatus: String = "All Status",
    val txType: String = "All Types",
    val flowType: String = "All Flows",
    val valuationMethod: String = "FIFO (Standard)",
    val sortBy: String = "Name (A to Z)"
) {
    fun dateRangeSubtitle(isAsOfDate: Boolean): String {
        val cal = java.util.Calendar.getInstance()
        val isoFmt = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val shortFmt = java.text.SimpleDateFormat("MMM dd", Locale.US)
        val fullFmt = java.text.SimpleDateFormat("MMM dd, yyyy", Locale.US)
        val year = cal.get(java.util.Calendar.YEAR)
        val month = cal.get(java.util.Calendar.MONTH) // 0-based
        val fyStart = if (month >= 3) year else year - 1
        val fyEnd = fyStart + 1
        return if (isAsOfDate) {
            when (periodPreset) {
                "Custom Range" -> customEndIso.ifBlank { defaultCustomEndIso() }
                "Today" -> isoFmt.format(cal.time)
                "Last Month" -> {
                    val c = (cal.clone() as java.util.Calendar).apply {
                        add(java.util.Calendar.MONTH, -1)
                        set(java.util.Calendar.DAY_OF_MONTH, getActualMaximum(java.util.Calendar.DAY_OF_MONTH))
                    }
                    isoFmt.format(c.time)
                }
                "This Quarter" -> {
                    val qEndMonth = ((month / 3) * 3) + 2
                    val c = (cal.clone() as java.util.Calendar).apply {
                        set(java.util.Calendar.MONTH, qEndMonth)
                        set(java.util.Calendar.DAY_OF_MONTH, getActualMaximum(java.util.Calendar.DAY_OF_MONTH))
                    }
                    isoFmt.format(c.time)
                }
                "Full Financial Year" -> "$fyEnd-03-31"
                "All Time" -> isoFmt.format(cal.time)
                else -> when {
                    periodPreset.startsWith("FY ", ignoreCase = true) -> {
                        val parsedStart = parseFyStartYear(periodPreset) ?: fyStart
                        "${parsedStart + 1}-03-31"
                    }
                    else -> {
                        val c = (cal.clone() as java.util.Calendar).apply {
                            set(java.util.Calendar.DAY_OF_MONTH, getActualMaximum(java.util.Calendar.DAY_OF_MONTH))
                        }
                        isoFmt.format(c.time)
                    }
                }
            }
        } else {
            when (periodPreset) {
                "Custom Range" -> formatIsoCompactRange(customStartIso, customEndIso)
                "Today" -> fullFmt.format(cal.time)
                "Last Month" -> {
                    val c1 = (cal.clone() as java.util.Calendar).apply {
                        add(java.util.Calendar.MONTH, -1)
                        set(java.util.Calendar.DAY_OF_MONTH, 1)
                    }
                    val c2 = (c1.clone() as java.util.Calendar).apply {
                        set(java.util.Calendar.DAY_OF_MONTH, getActualMaximum(java.util.Calendar.DAY_OF_MONTH))
                    }
                    "${shortFmt.format(c1.time)} - ${shortFmt.format(c2.time)}"
                }
                "This Quarter" -> {
                    val qStartMonth = (month / 3) * 3
                    val c1 = (cal.clone() as java.util.Calendar).apply {
                        set(java.util.Calendar.MONTH, qStartMonth)
                        set(java.util.Calendar.DAY_OF_MONTH, 1)
                    }
                    val c2 = (cal.clone() as java.util.Calendar).apply {
                        set(java.util.Calendar.MONTH, qStartMonth + 2)
                        set(java.util.Calendar.DAY_OF_MONTH, getActualMaximum(java.util.Calendar.DAY_OF_MONTH))
                    }
                    "${shortFmt.format(c1.time)} - ${shortFmt.format(c2.time)}"
                }
                "Full Financial Year" -> "Apr 01, $fyStart - Mar 31, $fyEnd"
                "All Time" -> "All Recorded Dates"
                else -> when {
                    periodPreset.startsWith("FY ", ignoreCase = true) -> {
                        val parsedStart = parseFyStartYear(periodPreset) ?: fyStart
                        "Apr 01, $parsedStart - Mar 31, ${parsedStart + 1}"
                    }
                    else -> {
                        val c1 = (cal.clone() as java.util.Calendar).apply { set(java.util.Calendar.DAY_OF_MONTH, 1) }
                        val c2 = (cal.clone() as java.util.Calendar).apply {
                            set(java.util.Calendar.DAY_OF_MONTH, getActualMaximum(java.util.Calendar.DAY_OF_MONTH))
                        }
                        "${shortFmt.format(c1.time)} - ${shortFmt.format(c2.time)}"
                    }
                }
            }
        }
    }

    fun activeFilterCount(): Int {
        var c = 0
        if (periodPreset != "This Month") c++
        if (searchQuery.isNotBlank()) c++
        if (!com.example.util.ItemDisplaySanitizer.isAllPartyGroups(partyGroup)) c++
        if (partyName != "All Parties") c++
        if (paymentMode != "All Modes") c++
        if (paymentStatus != "All Status") c++
        if (txType != "All Types") c++
        if (flowType != "All Flows") c++
        if (valuationMethod != "FIFO (Standard)") c++
        if (sortBy != "Name (A to Z)") c++
        return c
    }
}

internal fun currentIndianFyStartYear(): Int {
    val cal = java.util.Calendar.getInstance()
    val year = cal.get(java.util.Calendar.YEAR)
    val month = cal.get(java.util.Calendar.MONTH)
    return if (month >= java.util.Calendar.APRIL) year else year - 1
}

internal fun parseFyStartYear(label: String): Int? {
    val m = Regex("(\\d{4})").find(label) ?: return null
    return m.groupValues[1].toIntOrNull()
}

internal fun currentFyLabel(fyStartYear: Int = currentIndianFyStartYear()): String {
    val endShort = (fyStartYear + 1) % 100
    return String.format(Locale.US, "FY %04d-%02d", fyStartYear, endShort)
}

internal fun currentFyFileSlug(fyStartYear: Int = currentIndianFyStartYear()): String {
    val startShort = fyStartYear % 100
    val endShort = (fyStartYear + 1) % 100
    return String.format(Locale.US, "FY%02d%02d", startShort, endShort)
}

internal fun resolveActiveFyLabel(firmSettings: com.example.data.FirmSettingsEntity? = null): String {
    val raw = firmSettings?.financialYearLabel?.trim().orEmpty()
    if (raw.isNotBlank()) {
        return if (raw.startsWith("FY", ignoreCase = true)) raw else "FY $raw"
    }
    return currentFyLabel()
}

internal fun isValidReportVoucher(v: VoucherEntity): Boolean {
    if (v.isDeleted) return false
    val st = v.status.trim().uppercase(Locale.US)
    return st != "CANCELLED" && st != "VOID" && st != "DELETED" && st != "DRAFT"
}

internal fun roundReportMoney(value: Double): Double {
    if (!value.isFinite()) return 0.0
    return kotlin.math.round(value * 100.0) / 100.0
}

internal fun recentIndianFyOptions(
    firmSettings: com.example.data.FirmSettingsEntity? = null,
    count: Int = 3
): List<String> {
    val active = resolveActiveFyLabel(firmSettings)
    val baseStart = parseFyStartYear(active) ?: currentIndianFyStartYear()
    return (0 until count).map { offset -> currentFyLabel(baseStart - offset) }
}

internal fun recentMonthPeriodLabels(
    count: Int = 3,
    fullMonthName: Boolean = false
): List<String> {
    val fmt = java.text.SimpleDateFormat(if (fullMonthName) "MMMM yyyy" else "MMM yyyy", Locale.US)
    val cal = java.util.Calendar.getInstance()
    return (0 until count).map { offset ->
        val c = (cal.clone() as java.util.Calendar).apply { add(java.util.Calendar.MONTH, -offset) }
        fmt.format(c.time)
    }
}

internal fun resolveGstPeriodIsoRange(
    fyLabel: String,
    periodLabel: String
): Pair<String, String>? {
    val fyStartYear = parseFyStartYear(fyLabel) ?: currentIndianFyStartYear()
    val fyEndYear = fyStartYear + 1
    val clean = periodLabel.trim()
    val lower = clean.lowercase(Locale.US)
    val explicitYear = Regex("""\b(20\d{2})\b""").find(clean)?.groupValues?.getOrNull(1)?.toIntOrNull()
    return when {
        lower.contains("all time") || lower.contains("all dates") -> null
        lower.contains("full year") || lower.contains("full financial year") ||
            lower == "full fy" || lower.contains("annual") ->
            "$fyStartYear-04-01" to "$fyEndYear-03-31"
        lower.startsWith("h1") || lower.contains("apr–sep") || lower.contains("apr-sep") -> {
            val y = explicitYear ?: fyStartYear
            "$y-04-01" to "$y-09-30"
        }
        lower.startsWith("h2") || lower.contains("oct–mar") || lower.contains("oct-mar") -> {
            val y = explicitYear ?: fyStartYear
            "$y-10-01" to "${y + 1}-03-31"
        }
        lower.startsWith("q1") || lower.contains("apr–jun") || lower.contains("apr-jun") -> {
            val y = explicitYear ?: fyStartYear
            "$y-04-01" to "$y-06-30"
        }
        lower.startsWith("q2") || lower.contains("jul–sep") || lower.contains("jul-sep") -> {
            val y = explicitYear ?: fyStartYear
            "$y-07-01" to "$y-09-30"
        }
        lower.startsWith("q3") || lower.contains("oct–dec") || lower.contains("oct-dec") -> {
            val y = explicitYear ?: fyStartYear
            "$y-10-01" to "$y-12-31"
        }
        lower.startsWith("q4") || lower.contains("jan–mar") || lower.contains("jan-mar") -> {
            val y = explicitYear ?: fyEndYear
            "$y-01-01" to "$y-03-31"
        }
        else -> {
            val monthNumber = when {
                lower.contains("jan") -> 1
                lower.contains("feb") -> 2
                lower.contains("mar") -> 3
                lower.contains("apr") -> 4
                lower.contains("may") -> 5
                lower.contains("jun") -> 6
                lower.contains("jul") -> 7
                lower.contains("aug") -> 8
                lower.contains("sep") -> 9
                lower.contains("oct") -> 10
                lower.contains("nov") -> 11
                lower.contains("dec") -> 12
                else -> null
            }
            if (monthNumber != null) {
                val y = explicitYear ?: if (monthNumber >= 4) fyStartYear else fyEndYear
                val cal = java.util.GregorianCalendar(y, monthNumber - 1, 1)
                val lastDay = cal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
                val mm = monthNumber.toString().padStart(2, '0')
                val dd = lastDay.toString().padStart(2, '0')
                "$y-$mm-01" to "$y-$mm-$dd"
            } else {
                "$fyStartYear-04-01" to "$fyEndYear-03-31"
            }
        }
    }
}

internal fun matchesGstReturnPeriod(v: VoucherEntity, range: Pair<String, String>?): Boolean {
    if (range == null) return true
    val iso = com.example.domain.DateAndSeriesUtils.toIsoDateOrNull(v.isoDate)
        ?: com.example.domain.DateAndSeriesUtils.toIsoDateOrNull(v.dateLabel)
        ?: return false
    return iso >= range.first && iso <= range.second
}

internal fun formatIsoRangeWithDays(range: Pair<String, String>?): Pair<String, String> {
    if (range == null) return "All Recorded Dates" to "All Dates"
    val startMs = isoToUtcMillis(range.first)
    val endMs = isoToUtcMillis(range.second)
    val days = if (startMs != null && endMs != null && endMs >= startMs) {
        (((endMs - startMs) / 86_400_000L) + 1L).toInt()
    } else 0
    val daysLabel = if (days > 0) "$days Days" else ""
    return "${range.first} to ${range.second}" to daysLabel
}

internal fun formatPortalDateDdMmYyyy(isoDate: String, dateLabel: String): String {
    val iso = com.example.domain.DateAndSeriesUtils.toIsoDateOrNull(isoDate)
        ?: com.example.domain.DateAndSeriesUtils.toIsoDateOrNull(dateLabel)
    if (iso != null && iso.length >= 10) {
        return "${iso.substring(8, 10)}-${iso.substring(5, 7)}-${iso.substring(0, 4)}"
    }
    return dateLabel
}

internal fun computePortalReturnPeriodMmYyyy(range: Pair<String, String>?, fyLabel: String): String {
    val endIso = range?.second
    if (endIso != null && endIso.length >= 7) {
        return "${endIso.substring(5, 7)}${endIso.substring(0, 4)}"
    }
    val fyStart = parseFyStartYear(fyLabel) ?: currentIndianFyStartYear()
    return "03${fyStart + 1}"
}

internal fun formatDecimalQty(qty: Double): String {
    if (!qty.isFinite()) return "0"
    val rounded = kotlin.math.round(qty * 100.0) / 100.0
    return if (abs(rounded - rounded.toLong().toDouble()) < 0.005) {
        "${rounded.toLong()}"
    } else {
        String.format(Locale.US, "%.2f", rounded).trimEnd('0').trimEnd('.')
    }
}

internal fun resolvePeriodIsoRange(
    preset: String,
    customStartIso: String = "",
    customEndIso: String = ""
): Pair<String, String>? {
    if (preset.equals("All Time", ignoreCase = true) || preset.equals("All Dates", ignoreCase = true)) {
        return null
    }
    val cal = java.util.Calendar.getInstance()
    val isoFmt = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val todayIso = isoFmt.format(cal.time)
    val year = cal.get(java.util.Calendar.YEAR)
    val month = cal.get(java.util.Calendar.MONTH)
    val fyStart = if (month >= java.util.Calendar.APRIL) year else year - 1
    if (preset.equals("Custom Range", ignoreCase = true) || preset.equals("Custom", ignoreCase = true)) {
        val rawStart = customStartIso.ifBlank { defaultCustomStartIso() }
        val rawEnd = customEndIso.ifBlank { defaultCustomEndIso() }
        return if (rawStart <= rawEnd) rawStart to rawEnd else rawEnd to rawStart
    }
    return when {
        preset.equals("Today", ignoreCase = true) -> todayIso to todayIso
        preset.equals("This Month", ignoreCase = true) -> {
            val start = (cal.clone() as java.util.Calendar).apply { set(java.util.Calendar.DAY_OF_MONTH, 1) }
            val end = (cal.clone() as java.util.Calendar).apply {
                set(java.util.Calendar.DAY_OF_MONTH, getActualMaximum(java.util.Calendar.DAY_OF_MONTH))
            }
            isoFmt.format(start.time) to isoFmt.format(end.time)
        }
        preset.equals("Last Month", ignoreCase = true) -> {
            val start = (cal.clone() as java.util.Calendar).apply {
                add(java.util.Calendar.MONTH, -1)
                set(java.util.Calendar.DAY_OF_MONTH, 1)
            }
            val end = (start.clone() as java.util.Calendar).apply {
                set(java.util.Calendar.DAY_OF_MONTH, getActualMaximum(java.util.Calendar.DAY_OF_MONTH))
            }
            isoFmt.format(start.time) to isoFmt.format(end.time)
        }
        preset.equals("This Quarter", ignoreCase = true) -> {
            val qStartMonth = (month / 3) * 3
            val start = (cal.clone() as java.util.Calendar).apply {
                set(java.util.Calendar.MONTH, qStartMonth)
                set(java.util.Calendar.DAY_OF_MONTH, 1)
            }
            val end = (cal.clone() as java.util.Calendar).apply {
                set(java.util.Calendar.MONTH, qStartMonth + 2)
                set(java.util.Calendar.DAY_OF_MONTH, getActualMaximum(java.util.Calendar.DAY_OF_MONTH))
            }
            isoFmt.format(start.time) to isoFmt.format(end.time)
        }
        preset.equals("Full Financial Year", ignoreCase = true) ||
            preset.equals("Full Year", ignoreCase = true) ||
            preset.equals("Full FY", ignoreCase = true) ||
            preset.equals("This FY", ignoreCase = true) -> {
            "$fyStart-04-01" to "${fyStart + 1}-03-31"
        }
        preset.startsWith("FY ", ignoreCase = true) -> {
            val parsedStart = parseFyStartYear(preset) ?: fyStart
            "$parsedStart-04-01" to "${parsedStart + 1}-03-31"
        }
        else -> null
    }
}

internal fun isBeforePeriodStart(
    dateLabel: String,
    preset: String,
    customStartIso: String = "",
    customEndIso: String = ""
): Boolean {
    val range = resolvePeriodIsoRange(preset, customStartIso, customEndIso) ?: return false
    if (dateLabel.isBlank()) return false
    val iso = com.example.domain.DateAndSeriesUtils.toIsoDate(dateLabel)
    return iso.length >= 10 && iso < range.first
}

internal fun isOnOrBeforePeriodEnd(
    dateLabel: String,
    preset: String,
    customStartIso: String = "",
    customEndIso: String = ""
): Boolean {
    val range = resolvePeriodIsoRange(preset, customStartIso, customEndIso) ?: return true
    if (dateLabel.isBlank()) return false
    val iso = com.example.domain.DateAndSeriesUtils.toIsoDate(dateLabel)
    return iso.length >= 10 && iso <= range.second
}

@Immutable
data class ReportExportPayload(
    val title: String,
    val subtitle: String,
    val companyName: String,
    val fyLabel: String = currentFyLabel(),
    val periodLabel: String,
    val kpiPairs: List<Pair<String, String>>,
    val headers: List<String>,
    val rows: List<List<String>>,
    val footerNote: String = "Generated by BuildX GST"
)

internal fun formatInrExact(amount: Double, showSign: Boolean = false): String {
    if (!amount.isFinite()) return "₹0.00"
    val totalPaise = (abs(amount) * 100.0).roundToLong()
    val rupees = totalPaise / 100L
    val paise = (totalPaise % 100L).toInt()
    val formattedInt = formatIndianLong(rupees)
    val sb = StringBuilder(formattedInt.length + 7)
    when {
        amount < -0.004 -> sb.append("-₹")
        showSign && amount > 0.004 -> sb.append("+₹")
        else -> sb.append('₹')
    }
    sb.append(formattedInt).append('.')
    if (paise < 10) sb.append('0')
    sb.append(paise)
    return sb.toString()
}

internal fun formatInrWhole(amount: Double): String {
    if (!amount.isFinite()) return "₹0"
    val rounded = abs(amount).roundToLong()
    val formattedInt = formatIndianLong(rounded)
    return if (amount < -0.5) "-₹$formattedInt" else "₹$formattedInt"
}

internal fun formatInrCompactMetric(amount: Double): String {
    if (!amount.isFinite()) return "₹0"
    val absVal = abs(amount)
    val prefix = if (amount < -0.004) "-₹" else "₹"
    return when {
        absVal >= 10_000_000.0 -> String.format(Locale.US, "%s%.2fCr", prefix, absVal / 10_000_000.0)
        absVal >= 100_000.0 -> String.format(Locale.US, "%s%.2fL", prefix, absVal / 100_000.0)
        else -> formatInrWhole(amount)
    }
}

internal fun extractPaymentMode(note: String, status: String): String {
    val raw = "$note $status".lowercase(Locale.getDefault())
    return when {
        raw.contains("upi") -> "UPI"
        raw.contains("neft") || raw.contains("rtgs") || raw.contains("bank") || raw.contains("imps") -> "Bank / UPI"
        raw.contains("cheque") || raw.contains("chq") -> "Cheque"
        raw.contains("cash") -> "Cash"
        raw.contains("credit") || raw.contains("unpaid") || raw.contains("overdue") -> "Credit"
        else -> "Cash"
    }
}

internal fun isBankMode(mode: String): Boolean {
    val m = mode.lowercase(Locale.getDefault())
    return m.contains("bank") || m.contains("upi") || m.contains("cheque") || m.contains("neft") || m.contains("rtgs") || m.contains("imps")
}

internal fun resolveVoucherStatus(voucher: VoucherEntity): String {
    val st = voucher.status.uppercase(Locale.getDefault()).trim()
    if (voucher.isDeleted || st == "DELETED") return "Deleted"
    if (st == "CANCELLED") return "Cancelled"
    if (st == "VOID") return "Void"
    if (st == "DRAFT") return "Draft"
    val isExplicitPaid = st == "PAID" ||
        st == "SETTLED" ||
        st == "FULLY SETTLED" ||
        (st.contains("PAID") && !st.contains("UNPAID") && !st.contains("PARTIAL"))
    return when {
        voucher.remainingBalance <= 0.01 -> "Paid"
        isExplicitPaid && voucher.remainingBalance <= 0.01 -> "Paid"
        voucher.remainingBalance < voucher.amount - 0.01 || st.contains("PARTIAL") -> "Partial"
        st.contains("OVERDUE") -> "Overdue"
        else -> "Unpaid"
    }
}

internal fun matchPartyForVoucher(voucher: VoucherEntity, parties: List<PartyEntity>): PartyEntity? {
    return parties.firstOrNull { p ->
        (voucher.partyId > 0L && p.id == voucher.partyId) ||
            p.name.equals(voucher.partyName, ignoreCase = true)
    }
}

internal fun matchesPeriod(
    dateLabel: String,
    preset: String,
    customStartIso: String = "",
    customEndIso: String = ""
): Boolean {
    val range = resolvePeriodIsoRange(preset, customStartIso, customEndIso) ?: return true
    if (dateLabel.isBlank()) return false
    val lower = dateLabel.lowercase(Locale.getDefault())
    if (preset.equals("Today", ignoreCase = true) && lower.contains("today")) return true
    val iso = com.example.domain.DateAndSeriesUtils.toIsoDate(dateLabel)
    return iso.length >= 10 && iso >= range.first && iso <= range.second
}

internal fun matchesPeriod(dateLabel: String, filter: ReportFilterState): Boolean =
    matchesPeriod(dateLabel, filter.periodPreset, filter.customStartIso, filter.customEndIso)

internal fun buildCsvPayload(payload: ReportExportPayload): String {
    fun esc(cell: String): String {
        val clean = cell.replace("\"", "\"\"").replace("\n", " ")
        return if (clean.contains(",") || clean.contains("\"")) "\"$clean\"" else clean
    }
    val sb = StringBuilder()
    sb.appendLine("${esc(payload.companyName)},${esc(payload.title)},${esc(payload.periodLabel)},${esc(payload.fyLabel)}")
    sb.appendLine()
    payload.kpiPairs.forEach { (k, v) ->
        sb.appendLine("${esc(k)},${esc(v)}")
    }
    sb.appendLine()
    if (payload.headers.isNotEmpty()) {
        sb.appendLine(payload.headers.joinToString(",") { esc(it) })
    }
    payload.rows.forEach { row ->
        sb.appendLine(row.joinToString(",") { esc(it) })
    }
    sb.appendLine()
    sb.appendLine(esc(payload.footerNote))
    return sb.toString()
}

internal fun buildShareText(payload: ReportExportPayload): String {
    val sb = StringBuilder()
    sb.appendLine("*${payload.companyName}* — ${payload.title}")
    sb.appendLine("${payload.periodLabel} | ${payload.fyLabel}")
    sb.appendLine("--------------------------------")
    payload.kpiPairs.forEach { (k, v) ->
        sb.appendLine("$k: $v")
    }
    if (payload.rows.isNotEmpty()) {
        sb.appendLine("--------------------------------")
        payload.rows.take(8).forEach { r ->
            sb.appendLine("• ${r.joinToString(" | ")}")
        }
        if (payload.rows.size > 8) {
            sb.appendLine("... +${payload.rows.size - 8} more entries")
        }
    }
    sb.appendLine("Generated via BuildX GST")
    return sb.toString()
}

internal fun writeXlsxReportToStream(outputStream: OutputStream, payload: ReportExportPayload) {
    val bytes = com.example.util.WindowsExcelExporter.buildWindowsReportXlsxBytes(
        companyName = payload.companyName,
        title = payload.title,
        subtitle = payload.subtitle,
        periodLabel = payload.periodLabel,
        fyLabel = payload.fyLabel,
        kpiPairs = payload.kpiPairs,
        headers = payload.headers,
        rows = payload.rows,
        footerNote = payload.footerNote
    )
    outputStream.write(bytes)
}

internal fun printReportPayload(
    context: android.content.Context,
    payload: ReportExportPayload,
    onFeedback: (String) -> Unit
) {
    com.example.util.WindowsExcelExporter.printWindowsReport(
        context = context,
        companyName = payload.companyName,
        title = payload.title,
        subtitle = payload.subtitle,
        periodLabel = payload.periodLabel,
        fyLabel = payload.fyLabel,
        kpiPairs = payload.kpiPairs,
        headers = payload.headers,
        rows = payload.rows,
        footerNote = payload.footerNote
    ).onSuccess {
        onFeedback("Opened print preview for ${payload.title}")
    }.onFailure { err ->
        onFeedback("Print failed: ${err.message ?: "Print service unavailable"}")
    }
}

internal fun writePdfReportToStream(outputStream: OutputStream, payload: ReportExportPayload) {
    com.example.util.WindowsExcelExporter.writeWindowsReportPdfToStream(
        output = outputStream,
        companyName = payload.companyName,
        title = payload.title,
        subtitle = payload.subtitle,
        periodLabel = payload.periodLabel,
        fyLabel = payload.fyLabel,
        kpiPairs = payload.kpiPairs,
        headers = payload.headers,
        rows = payload.rows,
        footerNote = payload.footerNote
    )
}

internal fun shareReportPdfPayload(
    context: android.content.Context,
    fileBaseName: String,
    payload: ReportExportPayload,
    onFeedback: (String) -> Unit
) {
    com.example.util.WindowsExcelExporter.shareWindowsReportPdf(
        context = context,
        fileBaseName = fileBaseName,
        companyName = payload.companyName,
        title = payload.title,
        subtitle = payload.subtitle,
        periodLabel = payload.periodLabel,
        fyLabel = payload.fyLabel,
        kpiPairs = payload.kpiPairs,
        headers = payload.headers,
        rows = payload.rows,
        footerNote = payload.footerNote,
        extraCaption = buildShareText(payload)
    ).onFailure { err ->
        onFeedback("PDF share failed: ${err.message ?: "No share app available"}")
    }
}

@Composable
internal fun TransactionReportHeader(
    reportType: TransactionReportType,
    companyName: String,
    periodPreset: String,
    periodSubtitle: String,
    onBack: () -> Unit,
    onExportPdf: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onPrint: () -> Unit,
    onExportExcel: () -> Unit
) {
    Surface(
        color = TxCard.copy(alpha = 0.96f),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
            // Row 1: Back + Title + Clean Company Subtitle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = TxSurfaceSoft,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onBack)
                            .testTag("tx_report_back_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to Reports",
                                tint = TxInkSub,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = reportType.title,
                            fontFamily = InterFontFamily,
                            fontSize = 18.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = TxInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$companyName • ${currentFyLabel()}",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Normal,
                            color = TxMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(color = TxSurfaceMuted, thickness = 1.dp)

            // Row 2: Period Label + 4 Comfortable Export Action Buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(TxSurfaceSoft)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = TxCard,
                    border = BorderStroke(1.dp, TxBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (reportType.isAsOfDate) "As of:" else "Period:",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TxMuted
                        )
                        Text(
                            text = if (reportType.isAsOfDate) periodSubtitle else periodPreset,
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TxInk
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // PDF
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = TxRoseBg,
                        border = BorderStroke(1.dp, TxRoseBorder),
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onExportPdf)
                            .testTag("tx_report_export_pdf")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.PictureAsPdf,
                                contentDescription = "Export PDF",
                                tint = TxRoseDark,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    // Excel / CSV
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = TxEmeraldBg,
                        border = BorderStroke(1.dp, TxEmeraldBorder),
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onExportExcel)
                            .testTag("tx_report_export_excel")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.TableView,
                                contentDescription = "Export Excel CSV",
                                tint = TxEmeraldDark,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    // Share
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = TxEmeraldBg,
                        border = BorderStroke(1.dp, TxEmeraldBorder),
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onShareWhatsApp)
                            .testTag("tx_report_share_whatsapp")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = "Share Report",
                                tint = TxEmeraldDark,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    // Print
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = TxCard,
                        border = BorderStroke(1.dp, TxBorder),
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onPrint)
                            .testTag("tx_report_print")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Print,
                                contentDescription = "Print Report",
                                tint = TxInkSub,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = TxBorder, thickness = 1.dp)
        }
    }
}

@Composable
internal fun TransactionFilterBar(
    reportType: TransactionReportType,
    filterState: ReportFilterState,
    onOpenFilterSheet: () -> Unit,
    onOpenColumnsSheet: (() -> Unit)? = null
) {
    val activeCount = filterState.activeFilterCount()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = TxCard,
            border = BorderStroke(1.dp, TxBorder),
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onOpenFilterSheet)
                .testTag("tx_report_date_range_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = TxSky,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (reportType.isAsOfDate) {
                        "As of Date • ${filterState.dateRangeSubtitle(true)}"
                    } else {
                        "${filterState.periodPreset} • ${filterState.dateRangeSubtitle(false)}"
                    },
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = TxInkSub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (onOpenColumnsSheet != null) {
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = TxCard,
                border = BorderStroke(1.dp, TxBorder),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenColumnsSheet)
                    .testTag("tx_report_columns_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TableView,
                        contentDescription = "Custom Columns",
                        tint = TxInkSub,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Cols",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = TxInkSub
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (activeCount > 0) TxSkyBg else TxCard,
            border = BorderStroke(1.dp, if (activeCount > 0) TxSkyBorderStrong else TxBorder),
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onOpenFilterSheet)
                .testTag("tx_report_filters_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Open Filters",
                    tint = if (activeCount > 0) TxSkyDark else TxInkSub,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Filters",
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (activeCount > 0) TxSkyDark else TxInkSub
                )
                if (activeCount > 0) {
                    Surface(
                        shape = CircleShape,
                        color = TxSky,
                        modifier = Modifier.size(18.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = activeCount.toString(),
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Immutable
internal data class ReportPickerOption(
    val name: String,
    val badge: String = ""
)

@Composable
internal fun ReportFilterDropdownField(
    label: String,
    options: List<String>,
    selectedOption: String,
    defaultOption: String,
    onSelect: (String) -> Unit,
    testTagPrefix: String,
    countUnit: String = "items"
) {
    var expanded by remember { mutableStateOf(false) }
    val isActive = !selectedOption.equals(defaultOption, ignoreCase = true)
    val realCount = remember(options, defaultOption) {
        options.count { !it.equals(defaultOption, ignoreCase = true) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterLabel(label)
            if (realCount > 0) {
                Text(
                    text = "$realCount $countUnit",
                    fontFamily = InterFontFamily,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    color = TxMutedLight
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (isActive || expanded) TxSkyBg else TxSurfaceSoft,
            border = BorderStroke(1.dp, if (isActive || expanded) TxSky else TxBorder),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable { expanded = !expanded }
                .testTag("${testTagPrefix}_dropdown_trigger")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = selectedOption.ifBlank { defaultOption },
                    fontFamily = InterFontFamily,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isActive) TxSkyDark else TxInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse $label" else "Expand $label",
                    tint = if (isActive || expanded) TxSkyDark else TxMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (expanded) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = TxCard,
                border = BorderStroke(1.dp, TxSkyBorder),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${testTagPrefix}_dropdown_list")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    options.forEachIndexed { index, opt ->
                        val isSelected = selectedOption.equals(opt, ignoreCase = true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (isSelected) TxSkyBg else TxCard)
                                .clickable {
                                    onSelect(opt)
                                    expanded = false
                                }
                                .padding(horizontal = 12.dp, vertical = 11.dp)
                                .testTag("${testTagPrefix}_option_$index"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = opt,
                                fontFamily = InterFontFamily,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isSelected) TxSkyDark else TxInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = TxSky,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                        if (index < options.lastIndex) {
                            HorizontalDivider(
                                thickness = 0.75.dp,
                                color = TxBorder.copy(alpha = 0.65f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ReportSearchableEntityPicker(
    label: String,
    placeholder: String,
    allOptionLabel: String,
    options: List<ReportPickerOption>,
    selectedOption: String,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSelectOption: (String) -> Unit,
    testTagPrefix: String,
    showBadge: Boolean = true,
    emptyUnit: String = "items"
) {
    var listExpanded by remember { mutableStateOf(false) }
    val hasSelectedEntity = !selectedOption.equals(allOptionLabel, ignoreCase = true) && selectedOption.isNotBlank()
    val inputValue = if (hasSelectedEntity && searchQuery.isEmpty()) selectedOption else searchQuery
    val activeFilterText = if (hasSelectedEntity && searchQuery.isEmpty()) "" else searchQuery.trim()

    val filteredOptions = remember(options, activeFilterText) {
        if (activeFilterText.isEmpty()) {
            options
        } else {
            options.filter { opt ->
                opt.name.contains(activeFilterText, ignoreCase = true) ||
                    opt.badge.contains(activeFilterText, ignoreCase = true)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterLabel(label)
            if (hasSelectedEntity) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = TxSkyBg,
                    border = BorderStroke(1.dp, TxSkyBorder)
                ) {
                    Text(
                        text = "Selected",
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TxSkyDark,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            } else if (options.isNotEmpty()) {
                Text(
                    text = "${options.size} $emptyUnit",
                    fontFamily = InterFontFamily,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    color = TxMutedLight
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (hasSelectedEntity) TxSkyBg else TxSurfaceSoft,
            border = BorderStroke(1.dp, if (listExpanded || hasSelectedEntity) TxSky else TxBorder),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = if (hasSelectedEntity || listExpanded) TxSkyDark else TxMuted,
                    modifier = Modifier.size(18.dp)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 10.dp)
                ) {
                    if (inputValue.isEmpty()) {
                        Text(
                            text = placeholder,
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TxMutedLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = inputValue,
                        onValueChange = { typed ->
                            if (hasSelectedEntity) {
                                onSelectOption(allOptionLabel)
                            }
                            onSearchQueryChange(typed)
                            if (options.isNotEmpty()) {
                                listExpanded = true
                            }
                        },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = InterFontFamily,
                            fontSize = 13.sp,
                            fontWeight = if (hasSelectedEntity) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (hasSelectedEntity) TxSkyDark else TxInk
                        ),
                        cursorBrush = SolidColor(TxSky),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("${testTagPrefix}_search_input")
                    )
                }
                if (inputValue.isNotEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .clickable {
                                onSelectOption(allOptionLabel)
                                onSearchQueryChange("")
                            }
                            .testTag("${testTagPrefix}_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear selection",
                            tint = TxMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                if (options.isNotEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable { listExpanded = !listExpanded }
                            .testTag("${testTagPrefix}_toggle_list")
                    ) {
                        Icon(
                            imageVector = if (listExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = if (listExpanded) "Hide list" else "Show list",
                            tint = if (listExpanded || hasSelectedEntity) TxSkyDark else TxMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        if (listExpanded && options.isNotEmpty()) {
            val showAllRow = activeFilterText.isEmpty() ||
                allOptionLabel.contains(activeFilterText, ignoreCase = true)
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = TxCard,
                border = BorderStroke(1.dp, TxSkyBorder),
                shadowElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${testTagPrefix}_vertical_list")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 230.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (showAllRow) {
                        val allSelected = !hasSelectedEntity
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (allSelected) TxSkyBg else TxCard)
                                .clickable {
                                    onSelectOption(allOptionLabel)
                                    onSearchQueryChange("")
                                    listExpanded = false
                                }
                                .padding(horizontal = 12.dp, vertical = 11.dp)
                                .testTag("${testTagPrefix}_option_all"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = allOptionLabel,
                                fontFamily = InterFontFamily,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                fontWeight = if (allSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (allSelected) TxSkyDark else TxInkSub
                            )
                            if (allSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = TxSky,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                        if (filteredOptions.isNotEmpty()) {
                            HorizontalDivider(
                                thickness = 0.75.dp,
                                color = TxBorder.copy(alpha = 0.7f)
                            )
                        }
                    }

                    if (filteredOptions.isEmpty() && activeFilterText.isNotEmpty()) {
                        Text(
                            text = "No exact name match — tap Apply Filters to search \"$activeFilterText\"",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = TxMuted,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                        )
                    } else {
                        filteredOptions.forEachIndexed { index, opt ->
                            val isSelected = selectedOption.equals(opt.name, ignoreCase = true)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isSelected) TxSkyBg else TxCard)
                                    .clickable {
                                        onSelectOption(opt.name)
                                        onSearchQueryChange("")
                                        listExpanded = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 11.dp)
                                    .testTag("${testTagPrefix}_item_$index"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = opt.name,
                                    fontFamily = InterFontFamily,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) TxSkyDark else TxInk,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (showBadge && opt.badge.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (isSelected) TxCard else TxSurfaceMuted,
                                        border = BorderStroke(0.75.dp, if (isSelected) TxSkyBorder else TxBorder)
                                    ) {
                                        Text(
                                            text = opt.badge,
                                            fontFamily = InterFontFamily,
                                            fontSize = 10.sp,
                                            lineHeight = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = if (isSelected) TxSkyDark else TxMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = TxSky,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                            if (index < filteredOptions.lastIndex) {
                                HorizontalDivider(
                                    thickness = 0.75.dp,
                                    color = TxBorder.copy(alpha = 0.65f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun ReportFilterBottomSheet(
    reportType: TransactionReportType,
    initialState: ReportFilterState,
    availableGroups: List<String>,
    availableParties: List<String>,
    partyGroupByName: Map<String, String> = emptyMap(),
    onDismiss: () -> Unit,
    onApply: (ReportFilterState) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draft by remember(initialState) { mutableStateOf(initialState) }

    val periodOptions = listOf("This Month", "Today", "Last Month", "This Quarter", currentFyLabel(), "All Time", "Custom Range")
    val paymentModes = listOf("All Modes", "Cash", "Bank / UPI", "Credit", "Cheque")
    val paymentStatuses = listOf("All Status", "Paid", "Partial", "Unpaid", "Overdue")
    val txTypes = listOf("All Types", "SALE", "PURCHASE", "PAYMENT-IN", "PAYMENT-OUT")
    val flowTypes = listOf("All Flows", "Inflow Only", "Outflow Only")
    val valuationMethods = listOf("FIFO (Standard)", "Weighted Average", "LIFO")
    val normalizedGroups = remember(availableGroups) {
        com.example.util.ItemDisplaySanitizer.normalizePartyGroupOptions(availableGroups)
    }
    val partyPickerOptions = remember(availableParties, partyGroupByName, draft.partyGroup) {
        val allNames = availableParties.filterNot { it.equals("All Parties", ignoreCase = true) }
        val filtered = if (com.example.util.ItemDisplaySanitizer.isAllPartyGroups(draft.partyGroup)) {
            allNames
        } else {
            allNames.filter { name ->
                partyGroupByName[name]?.equals(draft.partyGroup, ignoreCase = true) == true
            }
        }
        filtered.map { name ->
            ReportPickerOption(
                name = name,
                badge = partyGroupByName[name].orEmpty()
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = TxCard,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Filter ${reportType.title}",
                        fontFamily = InterFontFamily,
                        fontSize = 16.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = TxInk
                    )
                    Text(
                        text = "Refine date range, parties, and ledger scope",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = TxMuted
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = TxSurfaceMuted,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDismiss)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close filters",
                            tint = TxInkSub,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Party Group Dropdown — positioned directly above the Search & Select Party list
            ReportFilterDropdownField(
                label = "PARTY GROUP",
                options = normalizedGroups,
                selectedOption = draft.partyGroup,
                defaultOption = com.example.util.ItemDisplaySanitizer.ALL_PARTY_GROUPS_LABEL,
                onSelect = { grp ->
                    val shouldResetParty = draft.partyName != "All Parties" &&
                        !com.example.util.ItemDisplaySanitizer.isAllPartyGroups(grp) &&
                        partyGroupByName[draft.partyName]?.equals(grp, ignoreCase = true) != true
                    draft = draft.copy(
                        partyGroup = grp,
                        partyName = if (shouldResetParty) "All Parties" else draft.partyName
                    )
                },
                testTagPrefix = "tx_filter_party_group",
                countUnit = "groups"
            )

            // Search & Select Party (vertical top-to-bottom list attached to search bar)
            ReportSearchableEntityPicker(
                label = if (reportType == TransactionReportType.PARTY_STATEMENT) {
                    "SEARCH & SELECT PARTY / COUNTERPART"
                } else {
                    "SEARCH & SELECT PARTY"
                },
                placeholder = "Search party name, invoice #, GSTIN...",
                allOptionLabel = "All Parties",
                options = partyPickerOptions,
                selectedOption = draft.partyName,
                searchQuery = draft.searchQuery,
                onSearchQueryChange = { q -> draft = draft.copy(searchQuery = q) },
                onSelectOption = { pName -> draft = draft.copy(partyName = pName) },
                testTagPrefix = "tx_filter_party",
                showBadge = com.example.util.ItemDisplaySanitizer.isAllPartyGroups(draft.partyGroup),
                emptyUnit = "parties"
            )

            // Period Presets + Custom Date Range Picker
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterLabel(if (reportType.isAsOfDate) "AS OF DATE PRESET" else "PERIOD PRESET")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    periodOptions.forEach { preset ->
                        FilterSelectChip(
                            label = preset,
                            selected = draft.periodPreset == preset,
                            onClick = {
                                draft = if (preset == "Custom Range") {
                                    draft.copy(
                                        periodPreset = preset,
                                        customStartIso = draft.customStartIso.ifBlank { defaultCustomStartIso() },
                                        customEndIso = draft.customEndIso.ifBlank { defaultCustomEndIso() }
                                    )
                                } else {
                                    draft.copy(periodPreset = preset)
                                }
                            }
                        )
                    }
                }
                CustomDateRangePickerRow(
                    startIso = draft.customStartIso.ifBlank { defaultCustomStartIso() },
                    endIso = draft.customEndIso.ifBlank { defaultCustomEndIso() },
                    isActive = draft.periodPreset == "Custom Range",
                    isAsOfDate = reportType.isAsOfDate,
                    onDatesSelected = { start, end ->
                        draft = draft.copy(
                            periodPreset = "Custom Range",
                            customStartIso = start,
                            customEndIso = end
                        )
                    }
                )
            }

            // Report-specific filters
            when (reportType) {
                TransactionReportType.SALES, TransactionReportType.PURCHASE, TransactionReportType.BILL_WISE_PROFIT -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterLabel("PAYMENT STATUS")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            paymentStatuses.forEach { st ->
                                FilterSelectChip(
                                    label = st,
                                    selected = draft.paymentStatus == st,
                                    onClick = { draft = draft.copy(paymentStatus = st) }
                                )
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterLabel("PAYMENT MODE")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            paymentModes.forEach { mode ->
                                FilterSelectChip(
                                    label = mode,
                                    selected = draft.paymentMode == mode,
                                    onClick = { draft = draft.copy(paymentMode = mode) }
                                )
                            }
                        }
                    }
                }

                TransactionReportType.DAY_BOOK -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterLabel("TRANSACTION TYPE")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            txTypes.forEach { t ->
                                FilterSelectChip(
                                    label = t,
                                    selected = draft.txType == t,
                                    onClick = { draft = draft.copy(txType = t) }
                                )
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterLabel("PAYMENT MODE")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            paymentModes.forEach { mode ->
                                FilterSelectChip(
                                    label = mode,
                                    selected = draft.paymentMode == mode,
                                    onClick = { draft = draft.copy(paymentMode = mode) }
                                )
                            }
                        }
                    }
                }

                TransactionReportType.CASH_FLOW -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterLabel("FLOW DIRECTION")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            flowTypes.forEach { f ->
                                FilterSelectChip(
                                    label = f,
                                    selected = draft.flowType == f,
                                    onClick = { draft = draft.copy(flowType = f) }
                                )
                            }
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterLabel("PAYMENT MODE")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            listOf("All Modes", "Cash", "Bank / UPI").forEach { mode ->
                                FilterSelectChip(
                                    label = mode,
                                    selected = draft.paymentMode == mode,
                                    onClick = { draft = draft.copy(paymentMode = mode) }
                                )
                            }
                        }
                    }
                }

                TransactionReportType.PROFIT_AND_LOSS, TransactionReportType.BALANCE_SHEET -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterLabel("STOCK VALUATION METHOD")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            valuationMethods.forEach { m ->
                                FilterSelectChip(
                                    label = m,
                                    selected = draft.valuationMethod == m,
                                    onClick = { draft = draft.copy(valuationMethod = m) }
                                )
                            }
                        }
                    }
                }

                TransactionReportType.TRIAL_BALANCE -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterLabel("ACCOUNT GROUP")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            listOf("All Types", "REVENUE", "EXPENSE", "LIABILITY", "ASSET").forEach { g ->
                                FilterSelectChip(
                                    label = g,
                                    selected = draft.txType == g,
                                    onClick = { draft = draft.copy(txType = g) }
                                )
                            }
                        }
                    }
                }

                TransactionReportType.SALE_PURCHASE_BY_GROUP -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterLabel("GROUP SORTING")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            listOf("Name (A to Z)", "Highest Turnover", "Lowest Turnover").forEach { s ->
                                FilterSelectChip(
                                    label = s,
                                    selected = draft.sortBy == s,
                                    onClick = { draft = draft.copy(sortBy = s) }
                                )
                            }
                        }
                    }
                }

                TransactionReportType.PARTY_STATEMENT,
                TransactionReportType.PARTY_WISE_PNL,
                TransactionReportType.PARTY_REPORT_BY_ITEM,
                TransactionReportType.SALE_PURCHASE_BY_PARTY -> Unit
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val reset = ReportFilterState()
                        draft = reset
                        onApply(reset)
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, TxBorderStrong),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("tx_filter_reset_button")
                ) {
                    Text(
                        text = "Reset All",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TxInkSub
                    )
                }
                Button(
                    onClick = { onApply(draft) },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TxSky),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(44.dp)
                        .testTag("tx_filter_apply_button")
                ) {
                    Text(
                        text = "Apply Filters",
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterLabel(text: String) {
    Text(
        text = text,
        fontFamily = InterFontFamily,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = TxMuted
    )
}

@Composable
private fun FilterSelectChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) TxSkySoft else TxSurfaceSoft,
        border = BorderStroke(1.dp, if (selected) TxSky else TxBorder),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) TxSkyDark else TxInkSub,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
        )
    }
}

@Composable
internal fun ReportSummarySectionCard(
    title: String,
    trailingBadge: String? = null,
    trailingBadgeBg: Color = TxSurfaceMuted,
    trailingBadgeText: Color = TxInkSub,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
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
                    fontFamily = InterFontFamily,
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TxInk
                )
                if (trailingBadge != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = trailingBadgeBg
                    ) {
                        Text(
                            text = trailingBadge,
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = trailingBadgeText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            content()
        }
    }
}

@Composable
internal fun ReportKpiCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    sublabel: String? = null,
    bgColor: Color = TxSurfaceSoft,
    borderColor: Color = TxBorder,
    labelColor: Color = TxMuted,
    valueColor: Color = TxInk,
    sublabelColor: Color = TxMuted
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Medium,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            fontFamily = InterFontFamily,
            fontSize = 14.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (sublabel != null) {
            Text(
                text = sublabel,
                fontFamily = InterFontFamily,
                fontSize = 10.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.Medium,
                color = sublabelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun ReportRegisterSectionTitle(
    title: String,
    rightCaption: String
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
            fontFamily = InterFontFamily,
            fontSize = 14.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Bold,
            color = TxInk
        )
        Text(
            text = rightCaption,
            fontFamily = InterFontFamily,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Medium,
            color = TxMuted
        )
    }
}

@Composable
internal fun ReportPillTag(
    text: String,
    bgColor: Color,
    textColor: Color,
    borderColor: Color? = null
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bgColor,
        border = borderColor?.let { BorderStroke(1.dp, it) }
    ) {
        Text(
            text = text,
            fontFamily = InterFontFamily,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
        )
    }
}

@Composable
internal fun ReportMetricBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = TxInk,
    bgColor: Color = TxSurfaceSoft
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontSize = 10.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium,
            color = TxMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            fontFamily = InterFontFamily,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CustomDateRangePickerRow(
    startIso: String,
    endIso: String,
    isActive: Boolean,
    isAsOfDate: Boolean = false,
    onDatesSelected: (startIso: String, endIso: String) -> Unit
) {
    var pickingField by remember { mutableStateOf<String?>(null) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!isAsOfDate) {
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = if (isActive) TxSkyBg else TxSurfaceSoft,
                border = BorderStroke(1.dp, if (isActive) TxSkyBorderStrong else TxBorder),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .clickable { pickingField = "FROM" }
                    .testTag("filter_custom_from_date")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = "From Date",
                        tint = if (isActive) TxSkyDark else TxMuted,
                        modifier = Modifier.size(15.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "FROM DATE",
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isActive) TxSkyDark else TxMuted
                        )
                        Text(
                            text = formatIsoShortDisplay(startIso),
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = TxInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(9.dp),
            color = if (isActive) TxSkyBg else TxSurfaceSoft,
            border = BorderStroke(1.dp, if (isActive) TxSkyBorderStrong else TxBorder),
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(9.dp))
                .clickable { pickingField = "TO" }
                .testTag("filter_custom_to_date")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = if (isAsOfDate) "As Of Date" else "To Date",
                    tint = if (isActive) TxSkyDark else TxMuted,
                    modifier = Modifier.size(15.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isAsOfDate) "AS OF DATE" else "TO DATE",
                        fontFamily = InterFontFamily,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isActive) TxSkyDark else TxMuted
                    )
                    Text(
                        text = formatIsoShortDisplay(endIso),
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TxInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    if (pickingField != null) {
        val currentIso = if (pickingField == "FROM") startIso else endIso
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = isoToUtcMillis(currentIso) ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { pickingField = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val picked = pickerState.selectedDateMillis?.let { utcMillisToIso(it) } ?: currentIso
                        if (pickingField == "FROM") {
                            val normalizedEnd = if (endIso.isNotBlank() && picked > endIso) picked else endIso
                            onDatesSelected(picked, normalizedEnd)
                        } else {
                            val normalizedStart = if (startIso.isNotBlank() && picked < startIso) picked else startIso
                            onDatesSelected(normalizedStart, picked)
                        }
                        pickingField = null
                    }
                ) {
                    Text("Apply", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pickingField = null }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
internal fun ReportEmptyCard(
    title: String,
    subtitle: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = TxCard,
        border = BorderStroke(1.dp, TxBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                fontFamily = InterFontFamily,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.SemiBold,
                color = TxInk
            )
            Text(
                text = subtitle,
                fontFamily = InterFontFamily,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = TxMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
internal fun ReportEndFooter(text: String) {
    Text(
        text = text,
        fontFamily = InterFontFamily,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = TxMutedLight,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    )
}
