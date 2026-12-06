package com.example.ui.screens.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CardStroke
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.OnSurface
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableText
import com.example.ui.theme.SlateLight
import com.example.ui.theme.SlateMuted

@Immutable
private data class SettingsCategoryMeta(
    val id: String,
    val title: String,
    val description: String,
    val icon: ImageVector,
    val keywords: String,
    val isPro: Boolean = false
)

private val SETTINGS_CATEGORIES = listOf(
    SettingsCategoryMeta(
        id = SettingsCategoryId.LAN_SYNC,
        title = "Windows Host & LAN Sync",
        description = "QR pairing, offline queue, conflicts & Wi-Fi sync",
        icon = Icons.Rounded.Wifi,
        keywords = "lan wifi sync host windows qr pair offline queue conflict reconnect"
    ),
    SettingsCategoryMeta(
        id = SettingsCategoryId.GENERAL_TAXES,
        title = "General & Taxes",
        description = "Multi-firm, backup, GST rates, HSN & tax regimes",
        icon = Icons.Rounded.Settings,
        keywords = "general tax gst firm backup audit decimal hsn rcm cess composition"
    ),
    SettingsCategoryMeta(
        id = SettingsCategoryId.TRANSACTION,
        title = "Transaction",
        description = "Billing mode, entry form, PDF fields & security rules",
        icon = Icons.Rounded.ReceiptLong,
        keywords = "transaction invoice billing sale rounding fifo eway terms po"
    ),
    SettingsCategoryMeta(
        id = SettingsCategoryId.PRINT,
        title = "Print",
        description = "Laser/thermal layouts, headings, columns & signature",
        icon = Icons.Rounded.Print,
        keywords = "print pdf thermal laser template headings columns signature margin"
    ),
    SettingsCategoryMeta(
        id = SettingsCategoryId.TRANSACTION_MESSAGES,
        title = "Transaction Messages",
        description = "WhatsApp, SMS channels, event triggers & templates",
        icon = Icons.Rounded.Chat,
        keywords = "message whatsapp sms alert trigger template notification upi"
    ),
    SettingsCategoryMeta(
        id = SettingsCategoryId.PARTY,
        title = "Party",
        description = "Grouping, credit freeze, loyalty points & custom fields",
        icon = Icons.Rounded.Groups,
        keywords = "party customer vendor loyalty points credit limit reminder custom field"
    ),
    SettingsCategoryMeta(
        id = SettingsCategoryId.ITEM,
        title = "Item",
        description = "UOM, categories, batch/expiry tracking & serial IMEI",
        icon = Icons.Rounded.Inventory2,
        keywords = "item stock product service batch expiry serial imei mrp category uom"
    ),
    SettingsCategoryMeta(
        id = SettingsCategoryId.SERVICE_REMINDERS,
        title = "Service Reminders",
        description = "Scheduled AMC, warranty expiry & follow-up alerts",
        icon = Icons.Rounded.NotificationsActive,
        keywords = "service reminder amc warranty whatsapp sms followup schedule",
        isPro = true
    ),
    SettingsCategoryMeta(
        id = SettingsCategoryId.ACCOUNTING,
        title = "Accounting",
        description = "FY lock, Sec 269ST cash ceiling, Tally XML & ledger",
        icon = Icons.Rounded.AccountBalance,
        keywords = "accounting ledger financial year lock tally xml excel depreciation fifo 269st",
        isPro = true
    )
)

@Composable
fun SettingsHomeScreen(
    activeCategoryId: String,
    activeCompanyName: String,
    onOpenDrawer: () -> Unit,
    onBackToDashboard: () -> Unit,
    onOpenCategory: (String) -> Unit
) {
    BackHandler { onBackToDashboard() }

    var searchQuery by remember { mutableStateOf("") }

    val filteredCategories = remember(searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            SETTINGS_CATEGORIES
        } else {
            SETTINGS_CATEGORIES.filter { cat ->
                cat.title.lowercase().contains(q) ||
                    cat.description.lowercase().contains(q) ||
                    cat.keywords.contains(q)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SettingsCanvas)
    ) {
        // Header matching code_2cf35ed1.html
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
                        .padding(start = 8.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onOpenDrawer,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("settings_home_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Menu,
                            contentDescription = "Open Menu",
                            tint = OnSurface
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Settings",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = OnSurface
                        )
                        Text(
                            text = "Manage your application preferences",
                            fontFamily = InterFontFamily,
                            fontSize = 12.sp,
                            color = SlateLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = ReceivableBg,
                        border = BorderStroke(1.dp, Color(0xFFA7F3D0))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF10B981))
                            )
                            Text(
                                text = "BUILDxGST",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp,
                                color = ReceivableText
                            )
                        }
                    }
                }

                // Live Search Input
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, CardStroke),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = SlateLight,
                                modifier = Modifier.size(19.dp)
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search settings...",
                                        fontFamily = InterFontFamily,
                                        fontSize = 14.sp,
                                        color = SlateLight
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        fontFamily = InterFontFamily,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = OnSurface
                                    ),
                                    cursorBrush = SolidColor(SettingsNavy),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("settings_search_input")
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        tint = SlateMuted,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = CardStroke, thickness = 1.dp)
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "header_count") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "SETTINGS CATEGORIES",
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = SlateLight
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFFE2E8F0)
                    ) {
                        Text(
                            text = "${filteredCategories.size} Modules • $activeCompanyName",
                            fontFamily = InterFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                            color = SlateMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (filteredCategories.isEmpty()) {
                item(key = "empty_search") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, CardStroke),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFF1F5F9)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SearchOff,
                                    contentDescription = null,
                                    tint = SlateLight,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Text(
                                text = "No matching categories found",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = OnSurface
                            )
                            Text(
                                text = "Try searching for tax, print, WhatsApp, loyalty, batch, or Tally.",
                                fontFamily = InterFontFamily,
                                fontSize = 12.sp,
                                color = SlateLight
                            )
                            TextButton(
                                onClick = { searchQuery = "" },
                                colors = ButtonDefaults.textButtonColors(contentColor = SettingsNavy)
                            ) {
                                Text(
                                    text = "Clear Search",
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            } else {
                items(
                    items = filteredCategories,
                    key = { it.id }
                ) { category ->
                    val isActive = category.id == activeCategoryId
                    SettingsCategoryCard(
                        category = category,
                        isActive = isActive,
                        onClick = { onOpenCategory(category.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsCategoryCard(
    category: SettingsCategoryMeta,
    isActive: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isActive) SettingsNavy else Color.White,
        border = BorderStroke(
            width = if (isActive) 1.5.dp else 1.dp,
            color = if (isActive) SettingsNavy else CardStroke
        ),
        shadowElevation = if (isActive) 3.dp else 0.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("settings_cat_${category.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isActive) Color.White.copy(alpha = 0.16f) else Color(0xFFF1F5F9)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = category.icon,
                    contentDescription = null,
                    tint = if (isActive) Color.White else SettingsNavy,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        text = category.title,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = if (isActive) Color.White else OnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (category.isPro) {
                        SettingsProBadge()
                    }
                }
                Text(
                    text = category.description,
                    fontFamily = InterFontFamily,
                    fontSize = 12.sp,
                    color = if (isActive) Color.White.copy(alpha = 0.80f) else SlateLight,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 16.sp
                )
            }
            Spacer(Modifier.width(2.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Open ${category.title}",
                tint = if (isActive) Color.White.copy(alpha = 0.85f) else SlateLight,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
