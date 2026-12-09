package com.example.util

import android.content.Context
import com.example.ui.screens.settings.PREF_KEY_GENERAL_TAXES
import com.example.ui.screens.settings.SettingsPrefsStore
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * Decimal Places utility — parity with Windows EXE "Amount Decimal Places" setting.
 *
 * Reads the user-selected decimal precision (0–4) from SharedPreferences and provides
 * formatting functions for amount fields throughout the app.
 *
 * The setting is stored in SettingsGeneralTaxesScreen under key "decimalPlaces"
 * inside PREF_KEY_GENERAL_TAXES, scoped by firmKey.
 *
 * Display formatting only — never changes actual calculation or stored precision.
 */
object DecimalPlacesUtils {

    private const val KEY_DECIMAL_PLACES = "decimalPlaces"
    private const val DEFAULT_DECIMAL_PLACES = 2

    /**
     * Reads the saved decimal places setting (0–4). Returns 2 (default) if unset or invalid.
     */
    fun getDecimalPlaces(
        context: Context,
        firmKey: String = "local_0",
        firmSettings: com.example.data.FirmSettingsEntity? = null
    ): Int {
        val json = if (firmSettings != null) {
            SettingsPrefsStore.loadMergedJson(context, PREF_KEY_GENERAL_TAXES, firmSettings, "taxSettings")
        } else {
            SettingsPrefsStore.loadJson(context, PREF_KEY_GENERAL_TAXES, firmKey)
        }
        val raw = json.optString(KEY_DECIMAL_PLACES, "")
        return parseDecimalPlaces(raw)
    }

    /** Parses the stored setting string (e.g. "2 (Standard .00)") into an Int (0–4). */
    fun parseDecimalPlaces(raw: String): Int {
        if (raw.isBlank()) return DEFAULT_DECIMAL_PLACES
        // Handle formats: "2 (Standard .00)", "0 (No decimals)", "3 (e.g. .000)", or plain "2"
        val firstToken = raw.trim().substringBefore(" ").trim()
        return firstToken.toIntOrNull()?.coerceIn(0, 4) ?: DEFAULT_DECIMAL_PLACES
    }

    /**
     * Formats a monetary amount using the saved decimal places setting.
     * Uses Indian Rupee comma grouping (same as formatInr).
     */
    fun formatAmount(context: Context, amount: Double, firmKey: String = "local_0", includeDecimals: Boolean = true): String {
        val dp = getDecimalPlaces(context, firmKey)
        return formatAmountRaw(amount, dp, includeDecimals)
    }

    /**
     * Formats a monetary amount with a specific decimal places count.
     * Uses Indian Rupee comma grouping.
     */
    fun formatAmountRaw(amount: Double, decimalPlaces: Int, includeDecimals: Boolean = true): String {
        if (!amount.isFinite()) {
            return if (includeDecimals) "₹ 0.${"0".repeat(decimalPlaces.coerceAtLeast(0))}" else "₹ 0"
        }
        val negative = amount < 0.0
        val absAmount = abs(amount)
        val scale = 10.0.pow(decimalPlaces.coerceAtLeast(0).toDouble())
        val totalUnits = (absAmount * scale).roundToLong()
        val units = totalUnits / scale.toLong()
        val remainder = totalUnits % scale.toLong()
        val formattedInt = formatIndianLong(units)
        val sb = StringBuilder(formattedInt.length + 8 + decimalPlaces)
        if (negative) sb.append("-₹ ") else sb.append("₹ ")
        sb.append(formattedInt)
        if (includeDecimals && decimalPlaces > 0) {
            sb.append('.')
            val remStr = remainder.toString().padStart(decimalPlaces.coerceAtLeast(0), '0')
            sb.append(remStr.take(decimalPlaces.coerceAtLeast(0)))
        }
        return sb.toString()
    }

    /**
     * Formats a plain number (no currency symbol) with the saved decimal places.
     * Useful for rates, percentages, quantities where currency symbol is not wanted.
     */
    fun formatNumber(context: Context, value: Double, firmKey: String = "local_0"): String {
        val dp = getDecimalPlaces(context, firmKey)
        return formatNumberRaw(value, dp)
    }

    fun formatNumberRaw(value: Double, decimalPlaces: Int): String {
        if (!value.isFinite()) return "0.${"0".repeat(decimalPlaces.coerceAtLeast(0))}"
        val scale = 10.0.pow(decimalPlaces.coerceAtLeast(0).toDouble())
        val rounded = (value * scale).roundToLong() / scale.toDouble()
        return String.format(Locale.US, "%." + decimalPlaces.coerceAtLeast(0) + "f", rounded)
    }

    /** Indian long formatting with comma grouping (lakhs/crores), e.g., 1043 -> "1,043", 1234567 -> "12,34,567". */
    internal fun formatIndianLong(value: Long): String {
        if (value == 0L) return "0"
        val negative = value < 0L
        val absStr = (if (negative) -value else value).toString()
        if (absStr.length <= 3) return if (negative) "-$absStr" else absStr
        val lastThree = absStr.takeLast(3)
        val remaining = absStr.dropLast(3)
        val sb = StringBuilder()
        var i = remaining.length
        while (i > 0) {
            val start = (i - 2).coerceAtLeast(0)
            if (sb.isNotEmpty()) sb.insert(0, ',')
            sb.insert(0, remaining.substring(start, i))
            i = start
        }
        sb.append(',').append(lastThree)
        return if (negative) "-$sb" else sb.toString()
    }
}
