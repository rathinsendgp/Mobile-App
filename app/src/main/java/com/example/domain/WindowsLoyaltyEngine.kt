package com.example.domain

import com.example.data.FirmSettingsEntity
import com.example.data.LoyaltyTransactionEntity
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Exact 1:1 Kotlin port of Windows EXE Loyalty Engine:
 * - `loyaltyService.ts`
 * - `partySettingsService.ts`
 * - `sqliteInvoiceRepository.ts` (post-tax redemption, earn, reversal, proportional Credit Note reversal)
 */
object WindowsLoyaltyEngine {

    const val TIER_PLATINUM_MIN_POINTS = 1000
    const val TIER_GOLD_MIN_POINTS = 500

    data class LoyaltyConfig(
        val enabled: Boolean = false,
        val earningRateAmount: Double = 100.0,
        val pointValueRupees: Double = 1.0,
        val minBillThreshold: Double = 500.0,
        val maxRedemptionCapPct: Double = 25.0,
        val calcBasis: String = "Grand Total" // "Grand Total" | "Taxable Subtotal"
    )

    data class CheckoutLoyaltyResult(
        val eligible: Boolean,
        val availablePoints: Int,
        val maxRedeemablePoints: Int,
        val maxRedeemableRupees: Double,
        val redeemedPoints: Int,
        val loyaltyDiscount: Double,
        val netPayableBeforeRoundOff: Double,
        val pointsEarned: Int,
        val pointValueRupees: Double
    )

    data class PartyLoyaltySummary(
        val earnedPoints: Int,
        val redeemedPoints: Int,
        val availablePoints: Int,
        val tier: String
    )

    fun parseConfig(
        settings: FirmSettingsEntity?,
        fallbackEnabled: Boolean = false,
        fallbackAccrualPercent: Double = 1.0,
        fallbackPointValueRupees: Double = 1.0
    ): LoyaltyConfig {
        if (settings == null) {
            val derivedEarn = if (fallbackAccrualPercent > 0.0 && fallbackPointValueRupees > 0.0) {
                WindowsInvoiceMathEngine.roundMoney((100.0 * fallbackPointValueRupees) / fallbackAccrualPercent).coerceAtLeast(1.0)
            } else 100.0
            return LoyaltyConfig(
                enabled = fallbackEnabled,
                earningRateAmount = derivedEarn,
                pointValueRupees = fallbackPointValueRupees.takeIf { it.isFinite() && it > 0.0 } ?: 1.0
            )
        }
        var partyObj: JSONObject? = null
        if (settings.extraSettingsJson.trim().startsWith("{")) {
            try {
                val extra = JSONObject(settings.extraSettingsJson)
                partyObj = extra.optJSONObject("partySettings")
            } catch (_: Exception) {
            }
        }

        val enabled = when {
            partyObj?.has("enableLoyalty") == true -> partyObj.optBoolean("enableLoyalty", fallbackEnabled)
            partyObj?.has("loyaltyEnabled") == true -> partyObj.optBoolean("loyaltyEnabled", fallbackEnabled)
            else -> fallbackEnabled
        }

        val pointValue = when {
            partyObj?.has("pointValueRupees") == true -> partyObj.optDouble("pointValueRupees", fallbackPointValueRupees)
            partyObj?.has("pointCashValue") == true -> partyObj.optString("pointCashValue", "").toDoubleOrNull()
                ?: partyObj.optDouble("pointCashValue", fallbackPointValueRupees)
            else -> fallbackPointValueRupees
        }.let { if (it.isFinite() && it > 0.0) it else 1.0 }

        val derivedEarnRate = if (fallbackAccrualPercent > 0.0 && pointValue > 0.0) {
            WindowsInvoiceMathEngine.roundMoney((100.0 * pointValue) / fallbackAccrualPercent).coerceAtLeast(1.0)
        } else 100.0

        val earnRate = when {
            partyObj?.has("earningRateAmount") == true -> partyObj.optDouble("earningRateAmount", derivedEarnRate)
            partyObj?.has("earnRupeesPerPoint") == true -> partyObj.optString("earnRupeesPerPoint", "").toDoubleOrNull()
                ?: partyObj.optDouble("earnRupeesPerPoint", derivedEarnRate)
            else -> derivedEarnRate
        }.let { if (it.isFinite() && it > 0.0) it else 100.0 }

        val minBill = when {
            partyObj?.has("minBillThreshold") == true -> partyObj.optString("minBillThreshold", "").toDoubleOrNull()
                ?: partyObj.optDouble("minBillThreshold", 500.0)
            else -> 500.0
        }.let { if (it.isFinite() && it >= 0.0) it else 0.0 }

        val maxCap = when {
            partyObj?.has("maxRedemptionCap") == true -> partyObj.optDouble("maxRedemptionCap", 25.0)
            partyObj?.has("maxRedemptionCapPct") == true -> partyObj.optString("maxRedemptionCapPct", "").toDoubleOrNull()
                ?: partyObj.optDouble("maxRedemptionCapPct", 25.0)
            else -> 25.0
        }.let { if (it.isFinite()) it.coerceIn(0.0, 100.0) else 25.0 }

        val basis = partyObj?.optString("calcBasis", "")?.trim()?.ifBlank { "Grand Total" } ?: "Grand Total"

        return LoyaltyConfig(
            enabled = enabled,
            earningRateAmount = earnRate,
            pointValueRupees = pointValue,
            minBillThreshold = minBill,
            maxRedemptionCapPct = maxCap,
            calcBasis = basis
        )
    }

    /**
     * Windows Walk-In Guard:
     * Walk-in / Cash / Counter customers without a real saved Party cannot earn or redeem points.
     */
    fun isWalkInParty(partyId: Long?, partyName: String?): Boolean {
        if (partyId == null || partyId <= 0L) return true
        val norm = partyName.orEmpty().trim().lowercase(Locale.US)
        return norm.isEmpty() ||
            norm == "cash" ||
            norm == "cash customer" ||
            norm == "cash customer (counter)" ||
            norm == "walk-in" ||
            norm == "walk-in customer" ||
            norm == "walkin"
    }

    fun computeTier(availablePoints: Int): String = when {
        availablePoints >= TIER_PLATINUM_MIN_POINTS -> "Platinum"
        availablePoints >= TIER_GOLD_MIN_POINTS -> "Gold"
        else -> "Silver"
    }

    /**
     * Post-tax loyalty redemption + earn computation matching Windows `loyaltyService.ts`:
     * - Redemption never alters GST or taxable values (applied post-tax against grossBillTotal).
     * - Enforces minBillThreshold and maxRedemptionCapPct before redemption and earning.
     */
    fun calculateLoyaltyCheckout(
        grossBillTotal: Double,
        taxableSubtotal: Double,
        availablePoints: Int,
        requestedRedeemPoints: Int,
        isCustomerEligible: Boolean,
        config: LoyaltyConfig
    ): CheckoutLoyaltyResult {
        val cleanGross = max(0.0, if (grossBillTotal.isFinite()) WindowsInvoiceMathEngine.roundMoney(grossBillTotal) else 0.0)
        val cleanTaxable = max(0.0, if (taxableSubtotal.isFinite()) WindowsInvoiceMathEngine.roundMoney(taxableSubtotal) else 0.0)
        val cleanAvail = max(0, availablePoints)
        val cleanPointVal = if (config.pointValueRupees > 0.0 && config.pointValueRupees.isFinite()) config.pointValueRupees else 1.0

        if (!config.enabled || !isCustomerEligible || cleanGross <= 0.0) {
            return CheckoutLoyaltyResult(
                eligible = isCustomerEligible && config.enabled,
                availablePoints = cleanAvail,
                maxRedeemablePoints = 0,
                maxRedeemableRupees = 0.0,
                redeemedPoints = 0,
                loyaltyDiscount = 0.0,
                netPayableBeforeRoundOff = cleanGross,
                pointsEarned = 0,
                pointValueRupees = cleanPointVal
            )
        }

        val meetsThreshold = cleanGross >= config.minBillThreshold
        val maxRupeesByCap = WindowsInvoiceMathEngine.roundMoney((cleanGross * config.maxRedemptionCapPct.coerceIn(0.0, 100.0)) / 100.0)
        val cappedRupees = min(cleanGross, maxRupeesByCap)
        val maxPtsByCap = if (meetsThreshold && cappedRupees > 0.0) {
            floor((cappedRupees + 1e-9) / cleanPointVal).toInt().coerceAtLeast(0)
        } else 0
        val maxRedeemablePoints = min(cleanAvail, maxPtsByCap)
        val effectiveRedeemPts = min(max(0, requestedRedeemPoints), maxRedeemablePoints)
        val discount = if (effectiveRedeemPts > 0) {
            min(cappedRupees, WindowsInvoiceMathEngine.roundMoney(effectiveRedeemPts * cleanPointVal))
        } else 0.0

        val netBeforeRound = max(0.0, WindowsInvoiceMathEngine.roundMoney(cleanGross - discount))
        val earnBase = if (config.calcBasis.contains("Taxable", ignoreCase = true)) cleanTaxable else netBeforeRound
        val earned = if (meetsThreshold && earnBase >= config.minBillThreshold && config.earningRateAmount > 0.0) {
            floor((earnBase + 1e-9) / config.earningRateAmount).toInt().coerceAtLeast(0)
        } else 0

        return CheckoutLoyaltyResult(
            eligible = true,
            availablePoints = cleanAvail,
            maxRedeemablePoints = maxRedeemablePoints,
            maxRedeemableRupees = cappedRupees,
            redeemedPoints = effectiveRedeemPts,
            loyaltyDiscount = discount,
            netPayableBeforeRoundOff = netBeforeRound,
            pointsEarned = earned,
            pointValueRupees = cleanPointVal
        )
    }

    /**
     * Proportional Credit Note reversal matching Windows `sqliteInvoiceRepository.ts`:
     * `reversePoints = min(customerAvailablePoints, floor(origEarned * clamp(returnTotal / max(1, origGrandTotal), 0, 1)))`
     */
    fun calculateCreditNoteProportionalReversal(
        origGrandTotal: Double,
        origEarnedPoints: Int,
        returnGrandTotal: Double,
        partyAvailablePoints: Int
    ): Int {
        if (origEarnedPoints <= 0 || returnGrandTotal <= 0.0 || partyAvailablePoints <= 0) return 0
        val base = max(1.0, if (origGrandTotal.isFinite()) origGrandTotal else 1.0)
        val ratio = (returnGrandTotal / base).coerceIn(0.0, 1.0)
        val target = floor((origEarnedPoints * ratio) + 1e-9).toInt().coerceAtLeast(0)
        return min(partyAvailablePoints.coerceAtLeast(0), target)
    }

    fun summarizePartyLedger(txs: List<LoyaltyTransactionEntity>): PartyLoyaltySummary {
        var earned = 0
        var redeemed = 0
        txs.filter { !it.isDeleted }
            .sortedWith(compareBy<LoyaltyTransactionEntity> { it.isoDate }.thenBy { it.updatedAt }.thenBy { it.id })
            .forEach { tx ->
                val pts = abs(tx.points.toInt())
                if (pts <= 0) return@forEach
                when (tx.type.trim().uppercase(Locale.US)) {
                    "EARN", "EARNED", "CREDIT", "MANUAL_CREDIT", "ADJUST_ADD" -> earned += pts
                    "REDEEM", "REDEEMED", "REDEMPTION", "ADJUST_DEDUCT" -> redeemed += pts
                    "REVERSE_EARN" -> earned = (earned - pts).coerceAtLeast(0)
                    "REVERSE_REDEEM" -> redeemed = (redeemed - pts).coerceAtLeast(0)
                }
            }
        val available = (earned - redeemed).coerceAtLeast(0)
        return PartyLoyaltySummary(
            earnedPoints = earned,
            redeemedPoints = redeemed,
            availablePoints = available,
            tier = computeTier(available)
        )
    }
}
