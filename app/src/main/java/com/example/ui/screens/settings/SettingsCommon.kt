package com.example.ui.screens.settings

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AmberBadgeBg
import com.example.ui.theme.AmberBorder
import com.example.ui.theme.AmberIcon
import com.example.ui.theme.AmberSoftBg
import com.example.ui.theme.AmberText
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.BlueSoftBorder
import com.example.ui.theme.CardStroke
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.OnSurface
import com.example.ui.theme.PayableBg
import com.example.ui.theme.PayableSubText
import com.example.ui.theme.Primary
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableSubText
import com.example.ui.theme.ReceivableText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateLight
import com.example.ui.theme.SlateMuted
import org.json.JSONObject

object SettingsCategoryId {
    const val LAN_SYNC = "lan_sync"
    const val GENERAL_TAXES = "general_taxes"
    const val TRANSACTION = "transaction"
    const val PRINT = "print"
    const val TRANSACTION_MESSAGES = "transaction_messages"
    const val PARTY = "party"
    const val ITEM = "item"
    const val SERVICE_REMINDERS = "service_reminders"
    const val ACCOUNTING = "accounting"
}

val SettingsNavy = Color(0xFF153B63)
val SettingsNavyDark = Color(0xFF0F2B4A)
val SettingsCanvas = Color(0xFFF6F7FB)
val SettingsBrandBlue = Color(0xFF0D47A1)
val SettingsWhatsAppGreen = Color(0xFF075E54)
val SettingsWhatsAppChatBg = Color(0xFFEFEAE2)
val SettingsWhatsAppBubble = Color(0xFFDCF8C6)

object SettingsPrefsStore {
    private const val PREF_NAME = "buildx_settings_hub_v1"

    private fun scopedKey(key: String, firmScope: String): String {
        val clean = firmScope.trim()
        return if (clean.isEmpty()) key else "${key}__${clean}"
    }

    fun loadJson(context: Context, key: String, firmScope: String = ""): JSONObject {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val cleanScope = firmScope.trim()
        val raw = prefs.getString(scopedKey(key, cleanScope), null)
            ?: if (cleanScope.isEmpty() || cleanScope == "local_0") prefs.getString(key, null) else null
        return try {
            if (raw.isNullOrBlank()) JSONObject() else JSONObject(raw)
        } catch (_: Exception) {
            JSONObject()
        }
    }

    fun saveJson(context: Context, key: String, payload: JSONObject, firmScope: String = "") {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(scopedKey(key, firmScope), payload.toString())
            .apply()
    }

    fun clearFirmScope(context: Context, firmScope: String) {
        val clean = firmScope.trim()
        if (clean.isEmpty()) return
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val suffix = "__$clean"
        val editor = prefs.edit()
        prefs.all.keys.filter { it.endsWith(suffix) }.forEach { k ->
            editor.remove(k)
        }
        editor.apply()
    }

    fun loadMergedJson(
        context: Context,
        key: String,
        firmSettings: com.example.data.FirmSettingsEntity?,
        extraSubKey: String,
        legacyAltKey: String? = null
    ): JSONObject {
        val firmScope = firmSettings?.firmKey.orEmpty()
        val local = loadJson(context, key, firmScope)
        val extraSub = try {
            val raw = firmSettings?.extraSettingsJson.orEmpty()
            if (raw.startsWith("{")) {
                JSONObject(raw).optJSONObject(extraSubKey)
            } else null
        } catch (_: Exception) {
            null
        }
        val legacy = if (local.length() == 0 && !legacyAltKey.isNullOrBlank()) {
            loadJson(context, legacyAltKey, firmScope)
        } else null
        val merged = JSONObject()
        legacy?.let { src ->
            val keys = src.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                merged.put(k, src.get(k))
            }
        }
        extraSub?.let { src ->
            val keys = src.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                merged.put(k, src.get(k))
            }
        }
        val localKeys = local.keys()
        while (localKeys.hasNext()) {
            val k = localKeys.next()
            merged.put(k, local.get(k))
        }
        return merged
    }

    fun mergeExtraSettingJson(existingExtraJson: String, subKey: String, value: Any): String {
        val obj = try {
            if (existingExtraJson.startsWith("{")) JSONObject(existingExtraJson) else JSONObject()
        } catch (_: Exception) {
            JSONObject()
        }
        obj.put(subKey, value)
        return obj.toString()
    }
}

@Composable
fun SettingsSubTopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    trailingContent: (@Composable () -> Unit)? = null
) {
    Surface(
        color = Color.White,
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("settings_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Settings",
                        tint = OnSurface
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Text(
                        text = title,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = OnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 12.sp,
                        color = SlateLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (trailingContent != null) {
                    trailingContent()
                }
            }
            HorizontalDivider(color = CardStroke, thickness = 1.dp)
        }
    }
}

@Composable
fun SettingsUnifiedFooterBar(
    hasUnsavedChanges: Boolean,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    subtitle: String = "Auto-sync with cloud ledger",
    cancelTestTag: String = "settings_cancel_btn",
    saveTestTag: String = "settings_save_changes_btn"
) {
    val footerDivider = Color(0xFFE2E8F0)
    val statusAmber = Color(0xFFF59E0B)
    val statusEmerald = Color(0xFF10B981)
    val titleColor = Color(0xFF1E293B)
    val subtitleColor = Color(0xFF64748B)
    val cancelBorder = Color(0xFFCBD5E1)
    val cancelText = Color(0xFF334155)
    val primaryNavy = Color(0xFF1E3A8A)

    Surface(
        color = Color.White,
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            HorizontalDivider(color = footerDivider, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (hasUnsavedChanges) statusAmber else statusEmerald)
                    )
                    Column {
                        Text(
                            text = if (hasUnsavedChanges) "Unsaved changes" else "All changes saved",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = titleColor,
                            lineHeight = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            fontFamily = InterFontFamily,
                            fontSize = 10.sp,
                            color = subtitleColor,
                            lineHeight = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, cancelBorder),
                        modifier = Modifier
                            .testTag(cancelTestTag)
                            .clickable(onClick = onCancel)
                    ) {
                        Text(
                            text = "Cancel",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = cancelText,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = primaryNavy,
                        shadowElevation = 1.dp,
                        modifier = Modifier
                            .testTag(saveTestTag)
                            .clickable(onClick = onSave)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Save Changes",
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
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
fun SettingsStickySaveBar(
    onCancel: () -> Unit,
    onSave: () -> Unit,
    saveLabel: String = "Save Settings",
    cancelLabel: String = "Cancel",
    saveEnabled: Boolean = true,
    readOnlyHint: String? = null
) {
    Surface(
        color = Color.White,
        shadowElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            HorizontalDivider(color = CardStroke, thickness = 1.dp)
            if (readOnlyHint != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(AmberSoftBg)
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = AmberIcon,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = readOnlyHint,
                        fontFamily = InterFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AmberText
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, CardStroke),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("settings_cancel_button")
                ) {
                    Text(
                        text = cancelLabel,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = SlateMuted
                    )
                }
                Button(
                    onClick = onSave,
                    enabled = saveEnabled,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SettingsNavy,
                        contentColor = Color.White,
                        disabledContainerColor = Color(0xFFCBD5E1),
                        disabledContentColor = Color(0xFF64748B)
                    ),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                        .testTag("settings_save_button")
                ) {
                    if (!saveEnabled) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = saveLabel,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsCard(
    modifier: Modifier = Modifier,
    containerColor: Color = Color.White,
    borderColor: Color = CardStroke,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 0.5.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

@Composable
fun SettingsCardHeader(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    iconTint: Color = SettingsNavy,
    iconBg: Color = BlueSoftBg,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = OnSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = SlateLight,
                    lineHeight = 16.sp
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

@Composable
fun SettingsPillBadge(
    text: String,
    bgColor: Color = BlueSoftBg,
    textColor: Color = Primary,
    borderColor: Color? = null
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        border = borderColor?.let { BorderStroke(1.dp, it) }
    ) {
        Text(
            text = text,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            color = textColor,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun SettingsFirmContextPill(
    companyName: String,
    gstin: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = BlueSoftBg,
        border = BorderStroke(1.dp, BlueSoftBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(SettingsNavy),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Business,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = companyName,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = OnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (gstin.isNotBlank()) "GSTIN: $gstin" else "Active Billing Firm",
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = SlateMuted
                )
            }
            SettingsPillBadge(
                text = "ACTIVE",
                bgColor = ReceivableBg,
                textColor = ReceivableText
            )
        }
    }
}

@Composable
fun SettingsSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    badgeText: String? = null,
    badgeBg: Color = BlueSoftBg,
    badgeColor: Color = Primary
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = title,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = if (enabled) OnSurface else SlateLight
                )
                if (!badgeText.isNullOrBlank()) {
                    SettingsPillBadge(
                        text = badgeText,
                        bgColor = badgeBg,
                        textColor = badgeColor
                    )
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = SlateLight,
                    lineHeight = 16.sp
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = SettingsNavy,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color(0xFFCBD5E1),
                uncheckedBorderColor = Color.Transparent
            )
        )
    }
}

@Composable
fun SettingsCheckboxRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    checkedBadge: String? = null,
    uncheckedBadge: String? = null,
    highlightErrorTint: Boolean = false
) {
    val bgColor = when {
        highlightErrorTint && checked -> PayableBg
        checked -> Color(0xFFF8FAFC)
        else -> Color.Transparent
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            colors = CheckboxDefaults.colors(
                checkedColor = if (highlightErrorTint) PayableSubText else SettingsNavy,
                uncheckedColor = SlateLight
            )
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = if (enabled) OnSurface else SlateLight
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = SlateLight,
                    lineHeight = 16.sp
                )
            }
        }
        val statusLabel = if (checked) checkedBadge else uncheckedBadge
        if (!statusLabel.isNullOrBlank()) {
            SettingsPillBadge(
                text = statusLabel,
                bgColor = if (checked) ReceivableBg else Color(0xFFF1F5F9),
                textColor = if (checked) ReceivableText else SlateLight
            )
        }
    }
}

@Composable
fun SettingsDropdownSelector(
    label: String,
    selectedValue: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    var expanded by remember { mutableStateOf(false) }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            color = SlateMuted
        )
        Box(modifier = Modifier.fillMaxWidth()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (enabled) Color(0xFFF8FAFC) else Color(0xFFF1F5F9),
                border = BorderStroke(1.dp, CardStroke),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clickable(enabled = enabled) { expanded = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = selectedValue,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        color = if (enabled) OnSurface else SlateLight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Select $label",
                        tint = SlateMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.background(Color.White)
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = option,
                                fontFamily = InterFontFamily,
                                fontSize = 14.sp,
                                fontWeight = if (option == selectedValue) FontWeight.Bold else FontWeight.Normal,
                                color = if (option == selectedValue) SettingsNavy else OnSurface
                            )
                        },
                        onClick = {
                            onSelect(option)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    prefixText: String? = null,
    suffixText: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    minLines: Int = 1,
    enabled: Boolean = true
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = SlateMuted
            )
        }
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (enabled) Color(0xFFF8FAFC) else Color(0xFFF1F5F9),
            border = BorderStroke(1.dp, CardStroke),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = if (singleLine) 12.dp else 10.dp),
                verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top
            ) {
                if (!prefixText.isNullOrBlank()) {
                    Text(
                        text = prefixText,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = SlateMuted,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                    if (value.isEmpty() && placeholder.isNotEmpty()) {
                        Text(
                            text = placeholder,
                            fontFamily = InterFontFamily,
                            fontSize = 14.sp,
                            color = SlateLight
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        enabled = enabled,
                        singleLine = singleLine,
                        minLines = minLines,
                        textStyle = TextStyle(
                            fontFamily = InterFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (enabled) OnSurface else SlateLight
                        ),
                        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                        cursorBrush = SolidColor(SettingsNavy),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (!suffixText.isNullOrBlank()) {
                    Text(
                        text = suffixText,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = SlateMuted,
                        modifier = Modifier.padding(start = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsStepperRow(
    title: String,
    subtitle: String? = null,
    value: Int,
    range: IntRange,
    unitSuffix: String = "",
    onValueChange: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = OnSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = SlateLight
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFF1F5F9),
                border = BorderStroke(1.dp, CardStroke),
                modifier = Modifier
                    .size(40.dp)
                    .clickable(enabled = value > range.first) {
                        onValueChange((value - 1).coerceIn(range))
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Decrease $title",
                        tint = if (value > range.first) OnSurface else SlateLight,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.White,
                border = BorderStroke(1.dp, CardStroke),
                modifier = Modifier.widthIn(min = 66.dp)
            ) {
                Text(
                    text = if (unitSuffix.isNotEmpty()) "$value $unitSuffix" else value.toString(),
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = SettingsNavy,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFF1F5F9),
                border = BorderStroke(1.dp, CardStroke),
                modifier = Modifier
                    .size(40.dp)
                    .clickable(enabled = value < range.last) {
                        onValueChange((value + 1).coerceIn(range))
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Increase $title",
                        tint = if (value < range.last) OnSurface else SlateLight,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsInfoBanner(
    icon: ImageVector,
    title: String,
    body: String,
    bgColor: Color = BlueSoftBg,
    borderColor: Color = BlueSoftBorder,
    accentColor: Color = Secondary
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(18.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = accentColor
                )
                Text(
                    text = body,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = SlateMuted,
                    lineHeight = 16.sp
                )
            }
        }
    }
}

@Composable
fun SettingsSegmentedControl(
    options: List<String>,
    selectedOption: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFF1F5F9),
        border = BorderStroke(1.dp, CardStroke),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { option ->
                val isSelected = option == selectedOption
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (isSelected) SettingsNavy else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clickable { onSelect(option) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = option,
                            fontFamily = InterFontFamily,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 12.sp,
                            color = if (isSelected) Color.White else SlateMuted,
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
fun SettingsProBadge() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(AmberBadgeBg)
            .border(1.dp, AmberBorder, RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Lock,
            contentDescription = "PRO feature",
            tint = AmberIcon,
            modifier = Modifier.size(11.dp)
        )
        Text(
            text = "PRO",
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 10.sp,
            color = AmberText
        )
    }
}
