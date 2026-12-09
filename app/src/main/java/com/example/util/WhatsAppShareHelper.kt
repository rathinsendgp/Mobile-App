package com.example.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.PartyEntity
import java.io.File

data class WhatsAppLaunchResult(
    val launchedDirectToNumber: Boolean,
    val usedWhatsAppApp: Boolean,
    val normalizedNumber: String? = null
)

/**
 * 100% Free, 100% Local Offline WhatsApp / WhatsApp Business PDF Attachment Launcher.
 * Zero paid APIs, zero cloud calls, zero AI, zero extra Android permissions.
 *
 * Uses Android's standard ACTION_SEND + FileProvider + ClipData + explicit URI grant
 * and WhatsApp's recipient JID extra ("<country><number>@s.whatsapp.net") to open
 * directly into the party's WhatsApp chat with the generated PDF bill/receipt attached.
 */
object WhatsAppShareHelper {

    private val WHATSAPP_PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")

    /**
     * Resolves the best available WhatsApp/mobile number for a party:
     * prefers explicit [PartyEntity.whatsappPhone], then [PartyEntity.phone], then [fallbackPhone].
     */
    fun resolvePartyPhone(party: PartyEntity?, fallbackPhone: String = ""): String {
        val wa = party?.whatsappPhone?.trim().orEmpty()
        if (wa.isNotBlank()) return wa
        val primary = party?.phone?.trim().orEmpty()
        if (primary.isNotBlank()) return primary
        return fallbackPhone.trim()
    }

    /**
     * Normalizes any Indian or international phone string into clean digits for WhatsApp's JID
     * (e.g., "98765-43210" -> "919876543210", "09876543210" -> "919876543210",
     * "+91 98765 43210" -> "919876543210", "00919876543210" -> "919876543210",
     * "+880 1711-000000" -> "8801711000000").
     * Returns null when the input does not contain a valid 10..15 digit phone number.
     */
    fun normalizePhoneForWhatsAppDigits(
        rawPhone: String?,
        defaultCountryCode: String = "91"
    ): String? {
        if (rawPhone.isNullOrBlank()) return null
        // If multiple numbers are separated by comma or slash (e.g., "9876543210 / 9123456789"), take the first
        val primaryChunk = rawPhone.split(',', '/', ';', '\n').firstOrNull()?.trim().orEmpty()
        var digits = primaryChunk.filter { it.isDigit() }
        if (digits.isEmpty()) return null

        // Strip international dialing prefix "00" (e.g. 0091...)
        if (digits.startsWith("00") && digits.length > 10) {
            digits = digits.drop(2)
        }
        // Strip leading trunk zeros (e.g. 09876543210 -> 9876543210)
        while (digits.startsWith("0") && digits.length > 10) {
            digits = digits.drop(1)
        }

        // Standard 10-digit local mobile -> attach default country code (India 91)
        if (digits.length == 10 && !digits.startsWith("0")) {
            return "$defaultCountryCode$digits"
        }

        // Already includes country code (11..15 digits, E.164 standard)
        if (digits.length in 11..15 && !digits.startsWith("0")) {
            return digits
        }

        return null
    }

    /**
     * Formats the normalized digits as WhatsApp's recipient JID ("91XXXXXXXXXX@s.whatsapp.net").
     */
    fun buildWhatsAppJid(rawPhone: String?, defaultCountryCode: String = "91"): String? {
        val digits = normalizePhoneForWhatsAppDigits(rawPhone, defaultCountryCode) ?: return null
        return "$digits@s.whatsapp.net"
    }

    /**
     * Detects an installed WhatsApp or WhatsApp Business package that supports PDF sharing.
     */
    fun findInstalledWhatsAppPackage(context: Context): String? {
        val pm = context.packageManager
        for (pkg in WHATSAPP_PACKAGES) {
            val installed = runCatching { pm.getPackageInfo(pkg, 0) }.isSuccess
            if (installed) return pkg
        }
        return null
    }

    /**
     * Launches WhatsApp (or WhatsApp Business) directly to [recipientPhone]'s chat with [pdfFile]
     * attached and [caption] prefilled. Falls back gracefully to WhatsApp's contact picker if no
     * valid mobile number is saved, or Android's share chooser if WhatsApp is not installed.
     */
    fun sharePdfFileOnWhatsApp(
        context: Context,
        pdfFile: File,
        recipientPhone: String = "",
        caption: String = "",
        chooserTitle: String = "Share PDF via WhatsApp"
    ): Result<WhatsAppLaunchResult> = runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val targetPkg = findInstalledWhatsAppPackage(context)
        val normalizedDigits = normalizePhoneForWhatsAppDigits(recipientPhone)
        val jid = normalizedDigits?.let { "$it@s.whatsapp.net" }

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            if (caption.isNotBlank()) {
                putExtra(Intent.EXTRA_TEXT, caption)
            }
            clipData = ClipData.newRawUri(pdfFile.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            if (targetPkg != null) {
                setPackage(targetPkg)
                if (jid != null) {
                    putExtra("jid", jid)
                }
            }
        }

        if (targetPkg != null) {
            runCatching {
                context.grantUriPermission(targetPkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
                context.startActivity(sendIntent)
                return@runCatching WhatsAppLaunchResult(
                    launchedDirectToNumber = jid != null,
                    usedWhatsAppApp = true,
                    normalizedNumber = normalizedDigits
                )
            } catch (_: Exception) {
                // Retry once without jid in case a particular WhatsApp build rejects direct JID extras
                if (jid != null) {
                    val fallbackWa = Intent(sendIntent).apply {
                        removeExtra("jid")
                    }
                    val retried = runCatching { context.startActivity(fallbackWa) }.isSuccess
                    if (retried) {
                        return@runCatching WhatsAppLaunchResult(
                            launchedDirectToNumber = false,
                            usedWhatsAppApp = true,
                            normalizedNumber = normalizedDigits
                        )
                    }
                }
            }
        }

        // Graceful fallback to standard Android PDF share sheet when WhatsApp is not installed
        val chooserBase = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            if (caption.isNotBlank()) {
                putExtra(Intent.EXTRA_TEXT, caption)
            }
            clipData = ClipData.newRawUri(pdfFile.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(chooserBase, chooserTitle)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        )
        WhatsAppLaunchResult(
            launchedDirectToNumber = false,
            usedWhatsAppApp = false,
            normalizedNumber = normalizedDigits
        )
    }
}
