package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SyncEntityStatus
import com.example.ui.theme.InterFontFamily

/**
 * Returns true only when a sync badge conveys actionable state:
 * - Always shown for SYNCED, PENDING, SYNCING, FAILED, or CONFLICT.
 * - Shown for LOCAL_ONLY only when LAN sync is actively paired with a desktop host
 *   (in standalone offline phone mode every record is local, so stamping "LOCAL ONLY" on
 *   every row is redundant noise).
 */
fun shouldShowSyncBadge(syncStatus: String, isLanPaired: Boolean): Boolean {
    return when (syncStatus.uppercase()) {
        SyncEntityStatus.SYNCED,
        SyncEntityStatus.PENDING,
        SyncEntityStatus.SYNCING,
        SyncEntityStatus.FAILED,
        SyncEntityStatus.CONFLICT -> true
        else -> isLanPaired
    }
}

/**
 * Compact sync state pill for Party, Item, and Voucher cards.
 */
@Composable
fun SyncStatusBadge(
    syncStatus: String,
    modifier: Modifier = Modifier,
    isLanPaired: Boolean = false
) {
    if (!shouldShowSyncBadge(syncStatus, isLanPaired)) return

    val (label, bg, fg, border) = when (syncStatus.uppercase()) {
        SyncEntityStatus.SYNCED -> Quad("SYNCED", Color(0xFFECFDF5), Color(0xFF047857), Color(0xFFA7F3D0))
        SyncEntityStatus.PENDING, SyncEntityStatus.SYNCING -> Quad("PENDING", Color(0xFFFFFBEB), Color(0xFFB45309), Color(0xFFFDE68A))
        SyncEntityStatus.FAILED -> Quad("FAILED", Color(0xFFFEF2F2), Color(0xFFB91C1C), Color(0xFFFECACA))
        SyncEntityStatus.CONFLICT -> Quad("CONFLICT", Color(0xFFFFF1F2), Color(0xFFBE123C), Color(0xFFFDA4AF))
        else -> Quad("LOCAL ONLY", Color(0xFFF1F5F9), Color(0xFF475569), Color(0xFFCBD5E1))
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = bg,
        border = BorderStroke(0.75.dp, border)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            color = fg,
            fontFamily = InterFontFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

private data class Quad(val label: String, val bg: Color, val fg: Color, val border: Color)
