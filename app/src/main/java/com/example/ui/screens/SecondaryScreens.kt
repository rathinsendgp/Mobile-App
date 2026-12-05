package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StockItemEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.ui.components.BuildXTopBar
import com.example.ui.components.BuildXTopBarPill
import com.example.ui.components.lazyColumnScrollbar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.theme.CardStroke
import com.example.ui.theme.IndigoTileBg
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.PayableBg
import com.example.ui.theme.PayableText
import com.example.ui.theme.Primary
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableText
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface
import com.example.ui.theme.SurfaceContainer
import com.example.viewmodel.formatInr

@Composable
private fun SubScreenTopBar(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    onBack: () -> Unit
) {
    BuildXTopBar(
        title = title,
        subtitle = subtitle,
        onBack = onBack,
        trailingContent = if (actionLabel != null && onActionClick != null) {
            {
                BuildXTopBarPill(
                    text = actionLabel,
                    icon = Icons.Rounded.Add,
                    filled = true,
                    onClick = onActionClick
                )
            }
        } else null
    )
}

@Composable
fun VoucherListScreen(
    title: String,
    subtitle: String,
    voucherType: String,
    actionLabel: String,
    vouchers: List<VoucherEntity>,
    onBack: () -> Unit,
    onCreateClick: () -> Unit
) {
    BackHandler(onBack = onBack)
    val filtered = vouchers.filter { it.voucherType == voucherType }
    val total = filtered.sumOf { it.amount }
    val isOutflow = voucherType == VoucherType.PURCHASE || voucherType == VoucherType.PAY_OUT
    val accentBg = if (isOutflow) PayableBg else ReceivableBg
    val accentText = if (isOutflow) PayableText else ReceivableText

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Surface)
    ) {
        SubScreenTopBar(
            title = title,
            subtitle = subtitle,
            actionLabel = actionLabel,
            onActionClick = onCreateClick,
            onBack = onBack
        )

        val listState = rememberLazyListState()
        val bottomNavInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .mouseVerticalDragScroll(listState)
                .lazyColumnScrollbar(listState),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 14.dp,
                bottom = 128.dp + bottomNavInset
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = accentBg,
                    border = BorderStroke(1.dp, SurfaceContainer.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("TOTAL $title".uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = accentText)
                            Text(formatInr(total), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = accentText)
                        }
                        Text("${filtered.size} records", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = accentText)
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardStroke),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("No entries yet", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Tap + $actionLabel to create one", fontSize = 12.sp, color = SlateMuted)
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { voucher ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardStroke),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(voucher.partyName, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${voucher.voucherNumber} • ${voucher.dateLabel}" +
                                        if (voucher.gstPercent > 0) " • GST ${voucher.gstPercent}%" else "",
                                    fontSize = 12.sp,
                                    color = OnSurfaceVariant
                                )
                                if (voucher.note.isNotBlank()) {
                                    Text(voucher.note, fontSize = 12.sp, color = SlateMuted)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(formatInr(voucher.amount), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = accentText)
                                Surface(shape = CircleShape, color = accentBg, modifier = Modifier.padding(top = 4.dp)) {
                                    Text(
                                        text = voucher.status,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = accentText,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StockItemsScreen(
    items: List<StockItemEntity>,
    onBack: () -> Unit,
    onAddClick: () -> Unit
) {
    BackHandler(onBack = onBack)
    val totalValue = items.sumOf { it.quantity * it.salePrice }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Surface)
    ) {
        SubScreenTopBar(
            title = "Stock Items",
            subtitle = "${items.size} Active SKUs • HSN & Units",
            actionLabel = "Add Item",
            onActionClick = onAddClick,
            onBack = onBack
        )

        val listState = rememberLazyListState()
        val bottomNavInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .mouseVerticalDragScroll(listState)
                .lazyColumnScrollbar(listState),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 14.dp,
                bottom = 128.dp + bottomNavInset
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = IndigoTileBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("TOTAL INVENTORY VALUE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Primary)
                            Text(formatInr(totalValue), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Primary)
                        }
                        Icon(Icons.Rounded.Inventory2, contentDescription = null, tint = Primary, modifier = Modifier.size(28.dp))
                    }
                }
            }

            items(items, key = { it.id }) { item ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, CardStroke),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = "HSN: ${item.hsnCode} • GST ${item.gstRate}%",
                                fontSize = 12.sp,
                                color = OnSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(formatInr(item.salePrice), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Primary)
                            Text(
                                text = "${item.quantity} ${item.unit} in stock",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ReceivableText
                            )
                        }
                    }
                }
            }
        }
    }
}
