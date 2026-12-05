package com.example.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.OfflineOutboxEntity
import com.example.data.SyncConflictEntity
import com.example.sync.HostLanApiClient
import com.example.sync.LanConnectionState
import com.example.sync.LanSyncUiState
import com.example.ui.theme.AmberBadgeBg
import com.example.ui.theme.AmberBorder
import com.example.ui.theme.AmberSoftBg
import com.example.ui.theme.AmberText
import com.example.ui.theme.CardStroke
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.OnSurface
import com.example.ui.theme.PayableBg
import com.example.ui.theme.PayableSubText
import com.example.ui.theme.Primary
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableText
import com.example.ui.theme.SlateLight
import com.example.ui.theme.SlateMuted
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SettingsLanSyncScreen(
    lanState: LanSyncUiState,
    activeRole: String = "ADMIN",
    onBack: () -> Unit,
    onPairOrLogin: (
        hostUrl: String,
        certFingerprint: String,
        pairingToken: String?,
        identifier: String,
        password: String,
        onComplete: (Boolean, String) -> Unit
    ) -> Unit,
    onLogout: () -> Unit,
    onSyncNow: () -> Unit,
    onResolveConflictKeepServer: (SyncConflictEntity) -> Unit,
    onResolveConflictRetry: (SyncConflictEntity) -> Unit,
    onDiscardFailedOp: ((OfflineOutboxEntity) -> Unit)? = null,
    onResetLocalData: ((Boolean) -> Unit)? = null,
    onShowFeedback: (String) -> Unit
) {
    BackHandler { onBack() }

    var pairingInput by remember { mutableStateOf("") }
    var hostUrl by remember(lanState.hostUrl) { mutableStateOf(lanState.hostUrl) }
    var certFingerprint by remember(lanState.certFingerprint) { mutableStateOf(lanState.certFingerprint) }
    var pairingToken by remember { mutableStateOf("") }
    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isConnecting by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }

    val qrScannerLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val scanned = result.contents?.trim()
        if (!scanned.isNullOrBlank()) {
            pairingInput = scanned
            val parsed = HostLanApiClient.parsePairingInput(scanned)
            if (parsed != null) {
                hostUrl = parsed.hostUrl
                certFingerprint = parsed.certFingerprint
                pairingToken = parsed.pairingToken.orEmpty()
                onShowFeedback("QR scanned for ${parsed.hostUrl}. Enter credentials to connect.")
            } else {
                onShowFeedback("Scanned QR is not a valid BUILDxGST pairing code.")
            }
        }
    }

    val statusColor = when (lanState.connectionState) {
        LanConnectionState.ONLINE -> Color(0xFF059669)
        LanConnectionState.RECONNECTING -> Color(0xFFD97706)
        LanConnectionState.OFFLINE -> Color(0xFFDC2626)
        LanConnectionState.AUTH_EXPIRED, LanConnectionState.REVOKED -> Color(0xFF991B1B)
        LanConnectionState.UNPAIRED -> SlateMuted
    }
    val statusBg = when (lanState.connectionState) {
        LanConnectionState.ONLINE -> ReceivableBg
        LanConnectionState.RECONNECTING -> AmberSoftBg
        LanConnectionState.OFFLINE, LanConnectionState.AUTH_EXPIRED, LanConnectionState.REVOKED -> PayableBg
        LanConnectionState.UNPAIRED -> Color(0xFFF1F5F9)
    }

    val lastSyncedLabel = remember(lanState.lastSyncedAt) {
        if (lanState.lastSyncedAt <= 0L) "Never synced"
        else SimpleDateFormat("dd MMM, hh:mm:ss a", Locale.ENGLISH).format(Date(lanState.lastSyncedAt))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SettingsCanvas)
            .navigationBarsPadding()
    ) {
        SettingsSubTopBar(
            title = "Windows Host & LAN Sync",
            subtitle = "Windows Desktop Host • v${com.example.BuildConfig.VERSION_NAME}",
            onBack = onBack,
            trailingContent = {
                if (lanState.isPaired) {
                    OutlinedButton(
                        onClick = onSyncNow,
                        enabled = !lanState.isSyncing,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        if (lanState.isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Sync", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Live Status Card
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, CardStroke),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                Icon(
                                    imageVector = when (lanState.connectionState) {
                                        LanConnectionState.ONLINE -> Icons.Rounded.Wifi
                                        LanConnectionState.OFFLINE, LanConnectionState.RECONNECTING -> Icons.Rounded.CloudOff
                                        else -> Icons.Rounded.LinkOff
                                    },
                                    contentDescription = null,
                                    tint = statusColor,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column {
                                    Text(
                                        text = if (lanState.isPaired) lanState.activeFirmName.ifBlank { "Paired Firm" } else "Not Paired",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = OnSurface
                                    )
                                    Text(
                                        text = if (lanState.isPaired) "${lanState.hostUrl} • Role: $activeRole" else "Pair via QR or Host IP below",
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.5.sp,
                                        color = SlateLight
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = statusBg,
                                border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(statusColor)
                                    )
                                    Text(
                                        text = lanState.connectionState.name,
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.5.sp,
                                        color = statusColor
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = CardStroke)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            LanMetricTile(label = "Pending", value = lanState.pendingCount.toString(), accent = Primary)
                            LanMetricTile(label = "Failed", value = lanState.failedCount.toString(), accent = if (lanState.failedCount > 0) PayableSubText else SlateMuted)
                            LanMetricTile(label = "Conflicts", value = lanState.conflictCount.toString(), accent = if (lanState.conflictCount > 0) AmberText else SlateMuted)
                            LanMetricTile(label = "Realtime", value = if (lanState.wsConnected) "LIVE" else "POLL", accent = if (lanState.wsConnected) ReceivableText else SlateMuted)
                        }

                        Text(
                            text = "Last confirmed sync: $lastSyncedLabel",
                            fontFamily = InterFontFamily,
                            fontSize = 11.5.sp,
                            color = SlateMuted
                        )

                        if (lanState.isStockStale) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = AmberSoftBg,
                                border = BorderStroke(1.dp, AmberBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = AmberText, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "Offline / Stale Stock: Displayed quantities are cached. Host will revalidate stock before accepting offline sales.",
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.5.sp,
                                        color = AmberText
                                    )
                                }
                            }
                        }

                        if (lanState.isSyncSuccess) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ReceivableBg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ReceivableText, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "SYNC SUCCESS${lanState.lastSyncSummary?.let { " • $it" } ?: ""}",
                                        fontFamily = InterFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.5.sp,
                                        color = ReceivableText
                                    )
                                }
                            }
                        }

                        val displayError = lanState.lastError
                            ?.takeIf { it.isNotBlank() && !it.contains("was cancelled", ignoreCase = true) }
                        if (displayError != null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = PayableBg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = PayableSubText, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = displayError,
                                        fontFamily = InterFontFamily,
                                        fontSize = 11.5.sp,
                                        color = PayableSubText
                                    )
                                }
                            }
                        }

                        if (lanState.isPaired) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onSyncNow,
                                    enabled = !lanState.isSyncing,
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = Primary)
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (lanState.isSyncing) "Syncing..." else "Retry Sync Now")
                                }
                                OutlinedButton(
                                    onClick = onLogout,
                                    modifier = Modifier.weight(0.8f)
                                ) {
                                    Text("Disconnect", color = PayableSubText)
                                }
                            }
                        }
                    }
                }
            }

            // 2. Pair / Connect Form
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, CardStroke),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (lanState.isPaired) "Re-Pair or Switch Windows Host" else "Pair with Windows Host PC",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = OnSurface
                            )
                            OutlinedButton(
                                onClick = {
                                    val opts = ScanOptions().apply {
                                        setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                                        setPrompt("Scan QR code from Windows Settings -> LAN Access")
                                        setBeepEnabled(false)
                                        setOrientationLocked(false)
                                    }
                                    qrScannerLauncher.launch(opts)
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Scan QR", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }

                        OutlinedTextField(
                            value = pairingInput,
                            onValueChange = { raw ->
                                pairingInput = raw
                                val parsed = HostLanApiClient.parsePairingInput(raw)
                                if (parsed != null) {
                                    hostUrl = parsed.hostUrl
                                    if (parsed.certFingerprint.isNotBlank()) certFingerprint = parsed.certFingerprint
                                    if (!parsed.pairingToken.isNullOrBlank()) pairingToken = parsed.pairingToken
                                }
                            },
                            label = { Text("Paste Pairing URI (optional)") },
                            placeholder = { Text("buildxgst://pair?url=https://192.168.1.7:38450&fp=...&token=...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = hostUrl,
                            onValueChange = { hostUrl = it },
                            label = { Text("Windows Host URL") },
                            placeholder = { Text("https://192.168.1.7:38450") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = certFingerprint,
                            onValueChange = { certFingerprint = it },
                            label = { Text("TLS Certificate SHA-256 Pin (from Host QR/Settings)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = identifier,
                            onValueChange = { identifier = it },
                            label = { Text("Staff Phone or Email") },
                            placeholder = { Text("e.g. 9876543210 or owner@business.in") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Password") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = {
                                if (hostUrl.isBlank() || identifier.isBlank() || password.isBlank()) {
                                    onShowFeedback("Host URL, phone/email, and password are required.")
                                    return@Button
                                }
                                isConnecting = true
                                onPairOrLogin(
                                    hostUrl.trim(),
                                    certFingerprint.trim(),
                                    pairingToken.trim().ifBlank { null },
                                    identifier.trim(),
                                    password
                                ) { ok, _ ->
                                    isConnecting = false
                                    if (ok) {
                                        password = ""
                                        pairingToken = ""
                                    }
                                }
                            },
                            enabled = !isConnecting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Primary)
                        ) {
                            if (isConnecting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(
                                text = if (pairingToken.isNotBlank()) "Pair & Sign In to Host" else "Sign In to Windows Host",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 3. Open Sync Conflicts (Explicit Resolution)
            if (lanState.openConflicts.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, AmberBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Sync Conflicts Requiring Action (${lanState.openConflicts.size})",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = AmberText
                            )
                            lanState.openConflicts.forEach { conflict ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = AmberBadgeBg.copy(alpha = 0.55f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "${conflict.entityType} • ${conflict.errorCode}",
                                            fontFamily = InterFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.5.sp,
                                            color = OnSurface
                                        )
                                        Text(
                                            text = conflict.message,
                                            fontFamily = InterFontFamily,
                                            fontSize = 12.sp,
                                            color = SlateMuted
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = { onResolveConflictKeepServer(conflict) },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Text("Accept Host Record", fontSize = 11.5.sp)
                                            }
                                            if (conflict.errorCode == "VERSION_CONFLICT") {
                                                Button(
                                                    onClick = { onResolveConflictRetry(conflict) },
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = Primary)
                                                ) {
                                                    Text("Retry Over Latest", fontSize = 11.5.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Failed Operations Details
            if (lanState.failedOperations.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardStroke),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Failed Operations (${lanState.failedOperations.size})",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = PayableSubText
                            )
                            lanState.failedOperations.forEach { op ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(PayableBg.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "${op.entityType} (${op.operationType}) ${op.localTempRef ?: "#${op.localEntityId}"}",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                        color = OnSurface
                                    )
                                    Text(
                                        text = op.lastError ?: "Awaiting retry",
                                        fontSize = 11.5.sp,
                                        color = PayableSubText
                                    )
                                    Text(
                                        text = "Attempts: ${op.attemptCount} • Preserved safely in local outbox",
                                        fontSize = 10.5.sp,
                                        color = SlateMuted
                                    )
                                    if (onDiscardFailedOp != null) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(
                                                onClick = { onDiscardFailedOp(op) },
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                                            ) {
                                                Text("Discard & Reconcile", fontSize = 11.sp, color = PayableSubText)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Controlled Fresh Local Data Reset Card
            if (onResetLocalData != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardStroke),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Local Business Data Reset",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.5.sp,
                                color = OnSurface
                            )
                            Text(
                                text = "Clears all locally cached parties, items, vouchers, journals, and outbox entries on this phone without modifying the Windows Host.",
                                fontFamily = InterFontFamily,
                                fontSize = 11.5.sp,
                                color = SlateMuted
                            )
                            OutlinedButton(
                                onClick = { showResetDialog = true },
                                border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Reset Local Business Cache", color = Color(0xFFDC2626), fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                            }
                        }
                    }
                }
            }

            // 6. Security & Device Info Footer
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, CardStroke),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ReceivableText, modifier = Modifier.size(20.dp))
                        Column {
                            Text(
                                text = "Device ID: ${lanState.deviceUuid.take(18)}",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                color = OnSurface
                            )
                            Text(
                                text = "Tokens encrypted via Android Keystore (AES-256-GCM). Official GST invoice numbers are always allocated by the Windows Host.",
                                fontFamily = InterFontFamily,
                                fontSize = 11.sp,
                                color = SlateLight
                            )
                        }
                    }
                }
            }
        }
    }

    if (showResetDialog && onResetLocalData != null) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset Local Business Data?", fontWeight = FontWeight.Bold) },
            text = {
                Text("This removes all local parties, items, invoices, journals, and pending outbox items on this Android device. If paired, next sync will re-pull clean authoritative data from the Windows Host.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDialog = false
                        onResetLocalData(false)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                ) {
                    Text("Clear Local Data")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun LanMetricTile(label: String, value: String, accent: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 16.sp,
            color = accent
        )
        Text(
            text = label,
            fontFamily = InterFontFamily,
            fontSize = 10.5.sp,
            color = SlateLight
        )
    }
}
