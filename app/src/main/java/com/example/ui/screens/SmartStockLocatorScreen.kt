package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SmartStockLocatorResult
import com.example.data.StockTransferVoucherHelpers
import com.example.viewmodel.BuildXUiState
import com.example.viewmodel.BuildXViewModel
import kotlinx.coroutines.delay

private val LocBg = Color(0xFFF1F5F9)
private val LocNavy = Color(0xFF123A63)
private val LocSlate = Color(0xFF0F172A)
private val LocBorder = Color(0xFFC9D6E5)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartStockLocatorScreen(
    uiState: BuildXUiState,
    viewModel: BuildXViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    LaunchedEffect(uiState.activeHostFirmId, uiState.activeCompany.id) {
        viewModel.ensureDefaultGodownAndSeed()
    }

    var searchQuery by remember { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var categoryMenuOpen by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var rawLocatorResults by remember { mutableStateOf<List<SmartStockLocatorResult>>(emptyList()) }
    var refreshTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(searchQuery) {
        delay(120)
        debouncedQuery = searchQuery
    }

    val availableCategories = remember(uiState.stockItems, uiState.itemCategories) {
        StockTransferVoucherHelpers.collectAvailableCategories(uiState.stockItems, uiState.itemCategories)
    }

    LaunchedEffect(uiState.godownStock, uiState.stockItems, uiState.itemCategories, refreshTick) {
        isLoading = true
        try {
            rawLocatorResults = viewModel.searchSmartStockLocatorSuspend("", "ALL")
        } finally {
            isLoading = false
        }
    }

    val filteredResults = remember(rawLocatorResults, debouncedQuery, selectedCategory, uiState.itemCategories) {
        StockTransferVoucherHelpers.filterLocatorResults(
            rawLocatorResults,
            debouncedQuery,
            selectedCategory,
            uiState.itemCategories
        )
    }

    fun formatMrp(valMrp: Double): String {
        if (valMrp <= 0.0) return "—"
        return if (valMrp % 1.0 == 0.0) "₹${valMrp.toInt()}" else "₹${"%.2f".format(valMrp)}"
    }

    fun formatQty(valQty: Double): String {
        return if (valQty % 1.0 == 0.0) valQty.toInt().toString() else "%.2f".format(valQty)
    }

    Scaffold(
        containerColor = LocBg,
        topBar = {
            Surface(color = Color.White, shadowElevation = 2.dp) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            IconButton(onClick = onBack, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = LocSlate)
                            }
                            Column {
                                Text("Smart Stock Locator", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = LocSlate)
                                Text(
                                    "Find which Godown has available stock • ${filteredResults.size} product(s)",
                                    fontSize = 10.sp,
                                    color = Color(0xFF64748B)
                                )
                            }
                        }
                        IconButton(onClick = { refreshTick++ }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Rounded.Refresh, "Refresh", tint = LocNavy)
                        }
                    }

                    // Search + Product Category Dropdown side-by-side
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search Name, SKU, Item Code, Barcode", fontSize = 12.sp) },
                                leadingIcon = { Icon(Icons.Rounded.Search, null, modifier = Modifier.size(18.dp)) },
                                trailingIcon = {
                                    if (searchQuery.isNotBlank()) {
                                        IconButton(onClick = {
                                            searchQuery = ""
                                            debouncedQuery = ""
                                        }) {
                                            Icon(Icons.Rounded.Clear, "Clear", modifier = Modifier.size(16.dp))
                                        }
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier.weight(1.35f)
                            )

                            Box(modifier = Modifier.weight(1f)) {
                                ExposedDropdownMenuBox(
                                    expanded = categoryMenuOpen,
                                    onExpandedChange = { categoryMenuOpen = !categoryMenuOpen }
                                ) {
                                    OutlinedTextField(
                                        value = if (selectedCategory == "ALL") "All Categories" else selectedCategory,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Category", fontSize = 10.sp) },
                                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryMenuOpen) },
                                        singleLine = true,
                                        modifier = Modifier
                                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                            .fillMaxWidth()
                                    )
                                    ExposedDropdownMenu(
                                        expanded = categoryMenuOpen,
                                        onDismissRequest = { categoryMenuOpen = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("All Categories (${availableCategories.size})", fontSize = 12.sp) },
                                            onClick = {
                                                selectedCategory = "ALL"
                                                categoryMenuOpen = false
                                            }
                                        )
                                        availableCategories.forEach { cat ->
                                            DropdownMenuItem(
                                                text = { Text(cat, fontSize = 12.sp) },
                                                onClick = {
                                                    selectedCategory = cat
                                                    categoryMenuOpen = false
                                                }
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
    ) { padding ->
        if (isLoading && rawLocatorResults.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = LocNavy)
            }
        } else if (filteredResults.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(shape = RoundedCornerShape(12.dp), color = Color.White, border = BorderStroke(1.dp, LocBorder)) {
                    Text(
                        "No matching products found.",
                        fontSize = 12.sp,
                        color = Color(0xFF64748B),
                        modifier = Modifier.padding(24.dp)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredResults, key = { it.item.id }) { res ->
                    val it = res.item
                    val unitLabel = it.unit.trim().ifBlank { "PCS" }
                    val mrpText = formatMrp(it.mrp)
                    val positiveGodowns = StockTransferVoucherHelpers.filterPositiveLocatorGodowns(res)

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, LocBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Full Unwrapped Product Name + Product Master Attributes
                            Text(
                                text = it.name,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = LocSlate
                            )
                            Text(
                                text = "Brand: ${it.brand.ifBlank { "—" }} • SKU: ${it.itemCode.ifBlank { "—" }} • Code: ${it.itemCode.ifBlank { "—" }} • Unit: $unitLabel • MRP: $mrpText",
                                fontSize = 11.sp,
                                color = Color(0xFF475569)
                            )

                            HorizontalDivider(color = LocBorder)

                            if (positiveGodowns.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFFFF1F2),
                                    border = BorderStroke(1.dp, Color(0xFFFECDD3)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "No Stock Available",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFFBE123C),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            } else {
                                Surface(
                                    color = Color(0xFFF8FAFC),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Text("Godown", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569), modifier = Modifier.weight(1.4f))
                                        Text("Quantity", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569), textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                                        Text("MRP", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF475569), textAlign = TextAlign.End, modifier = Modifier.weight(0.7f))
                                    }
                                }
                                positiveGodowns.forEach { g ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = g.godownName,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = LocNavy,
                                            modifier = Modifier.weight(1.4f)
                                        )
                                        Text(
                                            text = "${formatQty(g.availableQty)} $unitLabel",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF047857),
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = mrpText,
                                            fontSize = 12.sp,
                                            color = LocSlate,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.weight(0.7f)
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
}
