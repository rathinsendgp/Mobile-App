package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OfflineBolt
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.Primary
import com.example.ui.theme.SlateMuted
import com.example.util.BillScanAliasStore
import com.example.util.LearnedAliasEntry
import java.util.Locale

private val RulesEmeraldBg = Color(0xFFECFDF5)
private val RulesEmeraldBorder = Color(0xFFA7F3D0)
private val RulesEmeraldText = Color(0xFF047857)
private val RulesIndigoBg = Color(0xFFEEF2FF)
private val RulesIndigoBorder = Color(0xFFC7D2FE)
private val RulesIndigoText = Color(0xFF4338CA)
private val RulesSurface = Color(0xFFF8FAFC)
private val RulesDivider = Color(0xFFE2E8F0)
private val RulesSlateDark = Color(0xFF0F172A)
private val RulesSlateMid = Color(0xFF475569)
private val RulesRose = Color(0xFFE11D48)

/**
 * 100% Offline Inspector, Reset, and JSON Export/Import manager for Per-Firm & Per-Supplier
 * Learned Bill Scanner Alias Rules (uses zero-permission Android SAF CreateDocument / OpenDocument).
 */
@Composable
fun BillScanRulesManagerDialog(
    firmKey: String,
    onDismiss: () -> Unit,
    onRulesChanged: (Int) -> Unit,
    onShowFeedback: (String) -> Unit
) {
    val context = LocalContext.current
    var reloadTick by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var showResetConfirm by remember { mutableStateOf(false) }

    val bundle = remember(firmKey, reloadTick) {
        BillScanAliasStore.loadBundle(context, firmKey)
    }

    val filteredRules = remember(bundle, searchQuery) {
        val sorted = bundle.aliases.values.sortedWith(
            compareByDescending<LearnedAliasEntry> { it.isSupplierSpecific }
                .thenByDescending { it.hitCount }
                .thenByDescending { it.updatedAt }
        )
        val q = searchQuery.trim().lowercase(Locale.US)
        if (q.isEmpty()) {
            sorted
        } else {
            sorted.filter { entry ->
                entry.rawAlias.lowercase(Locale.US).contains(q) ||
                    entry.stockItemName.lowercase(Locale.US).contains(q) ||
                    entry.supplierName.lowercase(Locale.US).contains(q)
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val json = BillScanAliasStore.exportRulesJson(context, firmKey)
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                } ?: error("Cannot open destination file")
            }.onSuccess {
                onShowFeedback("Exported ${bundle.aliases.size} learned rule(s) to JSON")
            }.onFailure { err ->
                onShowFeedback("Export failed: ${err.message ?: "Unable to save file"}")
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error("Cannot read selected file")
            }.onSuccess { rawJson ->
                val result = BillScanAliasStore.importRulesJson(
                    context = context,
                    firmKey = firmKey,
                    jsonText = rawJson,
                    replaceExisting = false
                )
                if (result.success) {
                    reloadTick++
                    val newCount = BillScanAliasStore.getAliasCount(context, firmKey)
                    onRulesChanged(newCount)
                    onShowFeedback("Imported ${result.importedAliases} alias rule(s) & ${result.importedHints} supplier hint(s)")
                } else {
                    onShowFeedback(result.errorMessage ?: "Import failed")
                }
            }.onFailure { err ->
                onShowFeedback("Import failed: ${err.message ?: "Unable to open file"}")
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 580.dp)
                .fillMaxHeight(0.84f)
                .testTag("bill_scan_rules_manager_dialog")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(RulesSurface)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Learned Bill Alias Rules",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = RulesSlateDark
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OfflineBolt,
                                contentDescription = null,
                                tint = RulesEmeraldText,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "${bundle.aliases.size} alias rule(s) • ${bundle.supplierHints.size} supplier hint(s) • Local Only",
                                fontSize = 11.sp,
                                color = RulesSlateMid
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = RulesSlateMid)
                    }
                }

                HorizontalDivider(color = RulesDivider)

                // Search Bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search bill text, product, or supplier...", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )

                // Rules List
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (filteredRules.isEmpty()) {
                        item(key = "empty_rules") {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = RulesSurface,
                                border = BorderStroke(1.dp, RulesDivider),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = if (bundle.aliases.isEmpty()) "No learned rules yet" else "No matching rules",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = RulesSlateDark
                                    )
                                    Text(
                                        text = "When you correct or link a scanned bill item during review, BuildXGST remembers it locally for this firm & supplier so future bills match faster.",
                                        fontSize = 12.sp,
                                        color = RulesSlateMid
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredRules, key = { it.ruleId }) { rule ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, RulesDivider),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(5.dp),
                                                color = if (rule.isSupplierSpecific) RulesIndigoBg else RulesEmeraldBg,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (rule.isSupplierSpecific) RulesIndigoBorder else RulesEmeraldBorder
                                                )
                                            ) {
                                                Text(
                                                    text = if (rule.isSupplierSpecific) {
                                                        "Party: ${rule.supplierName.ifBlank { rule.supplierKey }}"
                                                    } else {
                                                        "Firm-Wide"
                                                    },
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (rule.isSupplierSpecific) RulesIndigoText else RulesEmeraldText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                )
                                            }
                                            Text(
                                                text = "Used ${rule.hitCount}×",
                                                fontSize = 10.sp,
                                                color = SlateMuted
                                            )
                                        }
                                        Text(
                                            text = "\"${rule.rawAlias}\"  →  ${rule.stockItemName}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = RulesSlateDark,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val extras = buildList {
                                            if (rule.preferredUnit.isNotBlank()) add("Unit: ${rule.preferredUnit}")
                                            if (rule.preferredGstPercent != null) add("GST: ${rule.preferredGstPercent}%")
                                            if (rule.preferredDiscountPercent != null && rule.preferredDiscountPercent > 0.0) {
                                                add("Disc: ${rule.preferredDiscountPercent}%")
                                            }
                                        }
                                        if (extras.isNotEmpty()) {
                                            Text(
                                                text = extras.joinToString(" • "),
                                                fontSize = 10.sp,
                                                color = RulesSlateMid
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            BillScanAliasStore.deleteAlias(context, firmKey, rule.ruleId)
                                            reloadTick++
                                            onRulesChanged(BillScanAliasStore.getAliasCount(context, firmKey))
                                        },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete rule",
                                            tint = RulesRose,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = RulesDivider)

                // Footer Actions: Export JSON | Import JSON | Reset All
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(RulesSurface)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val safeFirm = firmKey.replace(Regex("""[^A-Za-z0-9_-]"""), "_")
                                exportLauncher.launch("buildxgst_alias_rules_$safeFirm.json")
                            },
                            enabled = bundle.aliases.isNotEmpty() || bundle.supplierHints.isNotEmpty(),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("export_alias_rules_btn")
                        ) {
                            Icon(Icons.Rounded.Download, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Export JSON", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Button(
                            onClick = {
                                importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Primary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("import_alias_rules_btn")
                        ) {
                            Icon(Icons.Rounded.Upload, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Import JSON", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (bundle.aliases.isNotEmpty() || bundle.supplierHints.isNotEmpty()) {
                        TextButton(
                            onClick = { showResetConfirm = true },
                            modifier = Modifier
                                .align(Alignment.End)
                                .testTag("reset_all_alias_rules_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = null,
                                tint = RulesRose,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Reset All Firm Rules",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = RulesRose
                            )
                        }
                    }
                }
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = Color.White,
            title = { Text("Reset Learned Rules?", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Text(
                    "This clears all ${bundle.aliases.size} saved alias mapping(s) and ${bundle.supplierHints.size} supplier hint(s) for this firm. Existing inventory products will NOT be affected.",
                    fontSize = 12.sp,
                    color = RulesSlateMid
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirm = false
                        BillScanAliasStore.clearAliases(context, firmKey)
                        reloadTick++
                        onRulesChanged(0)
                        onShowFeedback("Reset all learned bill alias rules for this firm")
                    }
                ) {
                    Text("Reset All", color = RulesRose, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
