package com.example.ui.screens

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.FirmSettingsEntity
import com.example.data.StockItemEntity
import com.example.ui.screens.settings.SettingsPrefsStore
import com.example.ui.screens.settings.loadMasterTaxRates
import kotlin.math.roundToInt
import com.example.ui.components.BuildXBottomBarContainer
import com.example.ui.components.BuildXTopBar
import com.example.ui.components.mouseVerticalDragScroll
import com.example.ui.components.verticalColumnScrollbar
import com.example.ui.theme.BlueSoftBg
import com.example.ui.theme.BlueSoftBorder
import com.example.ui.theme.CardStroke
import com.example.ui.theme.OnSurface
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.Primary
import com.example.ui.theme.ReceivableBg
import com.example.ui.theme.ReceivableSubText
import com.example.ui.theme.Secondary
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateLight
import com.example.ui.theme.SlateMuted
import com.example.ui.theme.Surface as PageSurface
import java.util.Locale

private val AddItemPageBg = PageSurface
private val AddItemBrandBlue = Secondary
private val AddItemDarkSave = Primary
private val AddItemEmeraldCheck = Color(0xFF6EE7B7)
private val AddItemEmeraldBorder = Color(0xFFA7F3D0)
private val AddItemRedStar = Color(0xFFDC2626)

private val GoodsUnitOptions = listOf(
    "PCS (Pieces)" to "PCS",
    "BOX (Boxes)" to "BOX",
    "KGS (Kilograms)" to "KGS",
    "MTR (Meters)" to "MTR",
    "JAR (Jars)" to "JAR",
    "ROLL (Rolls)" to "ROLL"
)

private val ServiceUnitOptions = listOf(
    "HRS (Hours)" to "HRS",
    "DAYS (Days)" to "DAYS",
    "NOS (Numbers)" to "NOS",
    "MON (Months)" to "MON",
    "SRV (Service)" to "SRV"
)

private val GstRateOptions = listOf(
    "0% - Nil / Exempted" to 0,
    "5% - 5% (Reduced Rate)" to 5,
    "12% - 12% (Standard)" to 12,
    "18% - 18% (Standard GST Rate)" to 18,
    "28% - 28% (Luxury / Higher Rate)" to 28
)

private val TaxTypeOptions = listOf(
    "With GST (Inclusive)",
    "Without GST (Exclusive)"
)

private val TrackingOptions = listOf(
    "No Tracking (Standard Quantity)",
    "Serial Number Tracking",
    "Batch & Expiry Date Tracking"
)

private val BillingFreqOptions = listOf(
    "One-Time",
    "Monthly Recurring",
    "Quarterly",
    "Annually"
)

@Stable
private class AddItemFormState(
    initialIsService: Boolean,
    editingItem: StockItemEntity?,
    defaultUom: String = "PCS",
    defaultGstRate: Int = 18,
    defaultTaxInclusive: Boolean = false,
    extraCategories: List<String> = emptyList()
) {
    var isService by mutableStateOf(
        editingItem?.isService ?: editingItem?.unit?.equals("SRV", ignoreCase = true) ?: initialIsService
    )
    var name by mutableStateOf(editingItem?.name ?: "")
    var category by mutableStateOf(editingItem?.category?.ifBlank { "GENERAL" } ?: "GENERAL")
    var primaryUnitCode by mutableStateOf(
        editingItem?.unit?.ifBlank { if (isService) "SRV" else defaultUom } ?: if (isService) "SRV" else defaultUom
    )
    var hsnSacCode by mutableStateOf(
        editingItem?.hsnCode ?: ""
    )
    var gstRate by mutableStateOf(editingItem?.gstRate ?: defaultGstRate)

    // Sales & Pricing
    var mrpValue by mutableStateOf(
        editingItem?.mrp?.takeIf { it > 0.0 }?.let { String.format(Locale.US, "%.2f", it) }
            ?: editingItem?.let { String.format(Locale.US, "%.2f", it.salePrice) } ?: "0.00"
    )
    var salePrice by mutableStateOf(
        editingItem?.let { String.format(Locale.US, "%.2f", it.salePrice) } ?: "0.00"
    )
    var saleTaxType by mutableStateOf(
        if (editingItem != null) {
            if (editingItem.isTaxInclusive) "With GST (Inclusive)" else "Without GST (Exclusive)"
        } else {
            if (defaultTaxInclusive) "With GST (Inclusive)" else "Without GST (Exclusive)"
        }
    )
    var wholesalePrice by mutableStateOf(
        editingItem?.wholesalePrice?.takeIf { it > 0.0 }?.let { String.format(Locale.US, "%.2f", it) } ?: "0.00"
    )
    var saleDiscount by mutableStateOf("")

    // Purchase & Inventory
    var purchasePrice by mutableStateOf(
        editingItem?.purchasePrice?.takeIf { it > 0.0 }?.let { String.format(Locale.US, "%.2f", it) } ?: "0.00"
    )
    var purchaseTaxType by mutableStateOf("Without GST (Exclusive)")
    var openingStock by mutableStateOf(
        editingItem?.stockQuantity?.let { sq ->
            if (sq % 1.0 == 0.0) sq.toInt().toString() else sq.toString()
        } ?: "0"
    )
    var lowStockAlert by mutableStateOf(
        editingItem?.minStockAlert?.let { ma ->
            if (ma % 1.0 == 0.0) ma.toInt().toString() else ma.toString()
        } ?: "5"
    )
    var itemCodeSku by mutableStateOf(
        com.example.util.ItemDisplaySanitizer.sanitizeDisplaySku(
            editingItem?.itemCode,
            editingItem?.serverId
        ).orEmpty()
    )
    var barcodeEan by mutableStateOf(editingItem?.barcode ?: "")
    var brandName by mutableStateOf(editingItem?.brand ?: "")
    var itemStatus by mutableStateOf("ACTIVE (Available in Billing)")
    var trackingMode by mutableStateOf(TrackingOptions.first())

    // Service specific
    var scopeDescription by mutableStateOf("")
    var billingFrequency by mutableStateOf(BillingFreqOptions.first())

    val categories = mutableStateListOf<String>().apply {
        addAll(
            (listOf("GENERAL", "HARDWARE", "FMCG", "APPAREL", "ELECTRONICS", "CONSULTANCY", "SERVICES") +
                extraCategories.map { it.trim().uppercase(Locale.US) }.filter { it.isNotBlank() })
                .distinct()
        )
    }

    fun switchClassification(service: Boolean) {
        isService = service
        if (service) {
            if (primaryUnitCode == "PCS") primaryUnitCode = "SRV"
        } else {
            if (primaryUnitCode == "HRS" || primaryUnitCode == "SRV") primaryUnitCode = "PCS"
        }
    }

    fun computedStockValue(): String {
        val qty = openingStock.toDoubleOrNull() ?: 0.0
        val unitRate = (purchasePrice.toDoubleOrNull()?.takeIf { it > 0.0 })
            ?: (salePrice.toDoubleOrNull() ?: 0.0)
        return String.format(Locale.US, "%.2f", qty * unitRate)
    }
}

@Composable
fun AddItemServiceScreen(
    initialIsService: Boolean = false,
    editingItem: StockItemEntity? = null,
    firmSettings: FirmSettingsEntity = FirmSettingsEntity("local_0"),
    onClose: () -> Unit,
    onShowFeedback: (String) -> Unit,
    onSaveItemExtended: ((
        existing: StockItemEntity?,
        name: String,
        hsnCode: String,
        unit: String,
        openingQtyInt: Int,
        openingStockDouble: Double,
        salePrice: Double,
        gstRate: Int,
        itemCode: String,
        purchasePrice: Double,
        mrp: Double,
        wholesalePrice: Double,
        barcode: String,
        category: String,
        minStockAlert: Double,
        isTaxInclusive: Boolean,
        isService: Boolean,
        brand: String
    ) -> Unit)? = null,
    onSaveItem: (
        existing: StockItemEntity?,
        name: String,
        hsnCode: String,
        unit: String,
        openingQty: Int,
        salePrice: Double,
        gstRate: Int
    ) -> Unit = { _, _, _, _, _, _, _ -> }
) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val itemPrefs = remember(firmSettings.firmKey, firmSettings.updatedAt) {
        SettingsPrefsStore.loadMergedJson(context, "item_settings", firmSettings, "itemSettings")
    }
    val generalPrefs = remember(firmSettings.firmKey, firmSettings.updatedAt) {
        SettingsPrefsStore.loadMergedJson(context, "general_taxes_settings", firmSettings, "taxSettings")
    }
    val defaultUom = remember(itemPrefs) {
        itemPrefs.optString("defaultUom", "PCS").trim().ifBlank { "PCS" }.uppercase(Locale.US)
    }
    val activeMasterRates = remember(firmSettings.firmKey, firmSettings.updatedAt) {
        loadMasterTaxRates(context, firmSettings.firmKey, firmSettings)
            .filter { it.isActive }
            .map { rate -> "${rate.rate.roundToInt()}% - ${rate.name}" to rate.rate.roundToInt() }
            .distinctBy { it.second }
            .ifEmpty { GstRateOptions }
    }
    val defaultGstRate = remember(generalPrefs, activeMasterRates) {
        val raw = generalPrefs.optString("defaultTaxSlab", "18")
        val parsed = Regex("\\d+").find(raw)?.value?.toIntOrNull()
        parsed ?: activeMasterRates.firstOrNull { it.second == 18 }?.second ?: activeMasterRates.first().second
    }
    val hsnEnforcement = remember(generalPrefs) {
        when {
            generalPrefs.has("hsnEnforcement") -> generalPrefs.optBoolean("hsnEnforcement", false)
            generalPrefs.has("showHsnColumn") -> generalPrefs.optBoolean("showHsnColumn", false)
            else -> false
        }
    }
    val sellingType = remember(itemPrefs) {
        itemPrefs.optString("sellingType", "BOTH").trim().uppercase(Locale.US)
    }
    val isServiceOnlyMode = sellingType == "SERVICE_ONLY" || sellingType == "SERVICES ONLY"
    val isProductOnlyMode = sellingType == "PRODUCT_ONLY" || sellingType == "PRODUCTS ONLY"
    val resolvedInitialIsService = remember(initialIsService, isServiceOnlyMode, isProductOnlyMode, editingItem?.id) {
        when {
            editingItem != null -> initialIsService
            isServiceOnlyMode -> true
            isProductOnlyMode -> false
            else -> initialIsService
        }
    }
    val extraCategories = remember(itemPrefs) {
        val arr = itemPrefs.optJSONArray("categories")
        buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val v = arr.optString(i).trim()
                    if (v.isNotBlank()) add(v)
                }
            }
        }
    }
    val mrpEnabled = itemPrefs.optBoolean("mrpEnabled", true)
    val mrpLabel = itemPrefs.optString("mrpLabel", "MRP").ifBlank { "MRP" }
    val purchasePriceEnabled = itemPrefs.optBoolean("purchasePriceEnabled", true)
    val purchasePriceLabel = itemPrefs.optString("purchasePriceLabel", "Purchase Price").ifBlank { "Purchase Price" }
    val itemDiscountEnabled = itemPrefs.optBoolean("itemDiscountEnabled", true)
    val serialImeiEnabled = itemPrefs.optBoolean("serialImeiEnabled", true)
    val serialImeiLabel = itemPrefs.optString("serialImeiLabel", "Serial / IMEI No.").ifBlank { "Serial / IMEI No." }

    val form = remember(resolvedInitialIsService, editingItem?.id, firmSettings.firmKey, firmSettings.updatedAt) {
        AddItemFormState(
            initialIsService = resolvedInitialIsService,
            editingItem = editingItem,
            defaultUom = defaultUom,
            defaultGstRate = defaultGstRate,
            defaultTaxInclusive = firmSettings.taxInclusiveDefault,
            extraCategories = extraCategories
        )
    }
    var showAddCategoryDialog by remember { mutableStateOf(false) }

    val isEdit = editingItem != null
    val headerTitle = when {
        isEdit && form.isService -> "Edit Service (SAC)"
        isEdit -> "Edit Item / Goods"
        form.isService -> "Add New Service (SAC)"
        else -> "Add New Item / Goods"
    }
    val headerBadge = if (form.isService) "SERVICE (SAC)" else "PHYSICAL GOODS"
    val headerSubtitle = if (form.isService) {
        "Configure service description, SAC classification, tax rates, pricing & scope of work"
    } else {
        "Configure goods details, inventory tracking, tax rules & categories"
    }
    val saveButtonText = when {
        isEdit && form.isService -> "Update Service"
        isEdit -> "Update Item"
        form.isService -> "Save Service"
        else -> "Save Item"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AddItemPageBg)
            .imePadding()
    ) {
        // Unified Deep Navy Top Header
        BuildXTopBar(
            title = headerTitle,
            subtitle = headerSubtitle,
            badgeText = headerBadge,
            onBack = onClose,
            backIcon = Icons.Rounded.Close,
            backContentDescription = "Close",
            backTestTag = "add_item_close_button"
        )

        // Scrollable Form Body
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .mouseVerticalDragScroll(scrollState)
                .verticalColumnScrollbar(scrollState)
                .verticalScroll(scrollState)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Item Classification Pill Switch Card (respect sellingType setting)
            if (editingItem != null || (!isServiceOnlyMode && !isProductOnlyMode)) {
                ItemClassificationCard(
                    isService = form.isService,
                    onSelect = { form.switchClassification(it) }
                )
            }

            if (form.isService) {
                ServiceFormSections(
                    form = form,
                    gstRateOptions = activeMasterRates,
                    onAddCategoryClick = { showAddCategoryDialog = true },
                    onManageCategoriesClick = { showAddCategoryDialog = true }
                )
            } else {
                GoodsFormSections(
                    form = form,
                    gstRateOptions = activeMasterRates,
                    mrpEnabled = mrpEnabled,
                    mrpLabel = mrpLabel,
                    purchasePriceEnabled = purchasePriceEnabled,
                    purchasePriceLabel = purchasePriceLabel,
                    itemDiscountEnabled = itemDiscountEnabled,
                    serialImeiEnabled = serialImeiEnabled,
                    serialImeiLabel = serialImeiLabel,
                    onAddCategoryClick = { showAddCategoryDialog = true },
                    onManageCategoriesClick = { showAddCategoryDialog = true }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }

        // Unified Sticky Bottom Footer (Cancel | Save Item)
        BuildXBottomBarContainer {
            OutlinedButton(
                onClick = onClose,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CardStroke),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.White,
                    contentColor = OnSurfaceVariant
                ),
                contentPadding = PaddingValues(vertical = 12.dp),
                modifier = Modifier
                    .weight(0.42f)
                    .height(48.dp)
                    .testTag("add_item_cancel_button")
            ) {
                Text("Cancel", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }

            Button(
                onClick = {
                    if (form.name.isBlank()) {
                        onShowFeedback(if (form.isService) "Please enter a Service Name" else "Please enter an Item Name")
                        return@Button
                    }
                    if (firmSettings.enableGstBilling && hsnEnforcement && form.hsnSacCode.trim().isBlank()) {
                        onShowFeedback(
                            if (form.isService) "SAC Code is mandatory when HSN/SAC Enforcement is enabled"
                            else "HSN Code is mandatory when HSN/SAC Enforcement is enabled"
                        )
                        return@Button
                    }
                    val resolvedPrice = form.salePrice.toDoubleOrNull() ?: 0.0
                    val resolvedUnit = if (form.isService) form.primaryUnitCode.ifBlank { "SRV" } else form.primaryUnitCode.ifBlank { "PCS" }
                    val resolvedStockDouble = if (form.isService) 0.0 else (form.openingStock.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                    val resolvedQty = resolvedStockDouble.toInt()
                    val resolvedHsn = form.hsnSacCode.trim()
                    val resolvedPurchase = (form.purchasePrice.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                    val resolvedMrp = (form.mrpValue.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                    val resolvedWholesale = (form.wholesalePrice.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                    val resolvedAlert = (form.lowStockAlert.toDoubleOrNull() ?: 5.0).coerceAtLeast(0.0)
                    val taxInclusive = form.saleTaxType.contains("Inclusive", ignoreCase = true)
                    if (onSaveItemExtended != null) {
                        onSaveItemExtended(
                            editingItem,
                            form.name.trim(),
                            resolvedHsn,
                            resolvedUnit,
                            resolvedQty,
                            resolvedStockDouble,
                            resolvedPrice,
                            form.gstRate,
                            form.itemCodeSku.trim(),
                            resolvedPurchase,
                            resolvedMrp,
                            resolvedWholesale,
                            form.barcodeEan.trim(),
                            form.category.trim().ifBlank { "GENERAL" },
                            resolvedAlert,
                            taxInclusive,
                            form.isService,
                            form.brandName.trim()
                        )
                    } else {
                        onSaveItem(
                            editingItem,
                            form.name.trim(),
                            resolvedHsn,
                            resolvedUnit,
                            resolvedQty,
                            resolvedPrice,
                            form.gstRate
                        )
                    }
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AddItemDarkSave,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(vertical = 12.dp),
                modifier = Modifier
                    .weight(0.58f)
                    .height(48.dp)
                    .testTag("add_item_save_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = AddItemEmeraldCheck,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(saveButtonText, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showAddCategoryDialog) {
        AddCategoryDialog(
            onDismiss = { showAddCategoryDialog = false },
            onAdd = { newCat ->
                val clean = newCat.trim().uppercase(Locale.getDefault())
                if (clean.isNotBlank()) {
                    if (!form.categories.contains(clean)) {
                        form.categories.add(0, clean)
                    }
                    form.category = clean
                }
                showAddCategoryDialog = false
            }
        )
    }
}

@Composable
private fun ItemClassificationCard(
    isService: Boolean,
    onSelect: (Boolean) -> Unit
) {
    FormSectionCard {
        RequiredFieldLabel(text = "ITEM CLASSIFICATION", uppercase = true)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ClassificationOptionTile(
                title = "Goods",
                subtitle = "Physical Stock Item",
                selected = !isService,
                onClick = { onSelect(false) },
                testTag = "classification_goods_option",
                modifier = Modifier.weight(1f)
            )
            ClassificationOptionTile(
                title = "Service",
                subtitle = "SAC / Non-inventory",
                selected = isService,
                onClick = { onSelect(true) },
                testTag = "classification_service_option",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ClassificationOptionTile(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) BlueSoftBg.copy(alpha = 0.55f) else Color.White,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) AddItemBrandBlue else SlateBorder
        ),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .then(
                        Modifier.background(Color.White)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White,
                    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) AddItemBrandBlue else SlateLight),
                    modifier = Modifier.size(16.dp)
                ) {
                    if (selected) {
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(AddItemBrandBlue)
                            )
                        }
                    }
                }
            }
            Column {
                Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OnSurface)
                Text(subtitle, fontSize = 10.sp, color = SlateMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun GoodsFormSections(
    form: AddItemFormState,
    gstRateOptions: List<Pair<String, Int>> = GstRateOptions,
    mrpEnabled: Boolean = true,
    mrpLabel: String = "MRP",
    purchasePriceEnabled: Boolean = true,
    purchasePriceLabel: String = "Purchase Price",
    itemDiscountEnabled: Boolean = true,
    serialImeiEnabled: Boolean = true,
    serialImeiLabel: String = "Serial / IMEI No.",
    onAddCategoryClick: () -> Unit,
    onManageCategoriesClick: () -> Unit
) {
    // 1. Basic Information Card
    FormSectionCard {
        CardHeaderRow(
            title = "BASIC INFORMATION",
            badgeText = "MASTER LINKED",
            badgeBg = ReceivableBg,
            badgeTextColor = ReceivableSubText,
            badgeBorder = AddItemEmeraldBorder
        )

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            RequiredFieldLabel("Item Name")
            CompactTextInput(
                value = form.name,
                placeholder = "e.g. Cotton T-Shirt / Product Name",
                onValueChange = { form.name = it },
                testTag = "add_item_name_input"
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier.weight(0.58f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Category / Group", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.clickable(onClick = onManageCategoriesClick)
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, tint = AddItemBrandBlue, modifier = Modifier.size(11.dp))
                        Text("Manage", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = AddItemBrandBlue)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CompactDropdownField(
                        selectedLabel = form.category,
                        options = form.categories.toList(),
                        onSelect = { form.category = it },
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable(onClick = onAddCategoryClick)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("+", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = SlateMuted)
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.weight(0.42f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text("Primary Unit", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                val unitLabel = GoodsUnitOptions.firstOrNull { it.second == form.primaryUnitCode }?.first
                    ?: "${form.primaryUnitCode} (Pieces)"
                CompactDropdownField(
                    selectedLabel = unitLabel,
                    options = GoodsUnitOptions.map { it.first },
                    onSelect = { chosen ->
                        form.primaryUnitCode = GoodsUnitOptions.firstOrNull { it.first == chosen }?.second ?: "PCS"
                    }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("HSN / SAC Code", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                CompactTextInput(
                    value = form.hsnSacCode,
                    placeholder = "e.g. 33049930",
                    monospace = true,
                    onValueChange = { form.hsnSacCode = it },
                    testTag = "add_item_hsn_input"
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("GST Tax Rate (%)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                val gstLabel = gstRateOptions.firstOrNull { it.second == form.gstRate }?.first ?: "${form.gstRate}% - GST"
                CompactDropdownField(
                    selectedLabel = gstLabel,
                    options = gstRateOptions.map { it.first },
                    onSelect = { chosen ->
                        form.gstRate = gstRateOptions.firstOrNull { it.first == chosen }?.second ?: 18
                    }
                )
            }
        }

        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Brand / Manufacturer", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
            CompactTextInput(
                value = form.brandName,
                placeholder = "e.g. Samsung, Havells, Asian Paints (Optional)",
                onValueChange = { form.brandName = it },
                testTag = "add_item_brand_input"
            )
        }
    }

    // 2. Sales & Pricing Structure Card
    FormSectionCard {
        CardHeaderRow(
            title = "SALES & PRICING STRUCTURE",
            badgeText = "Customer Outward Pricing",
            badgeBg = BlueSoftBg,
            badgeTextColor = Color(0xFF1D4ED8),
            badgeBorder = BlueSoftBorder,
            pillShape = true
        )

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (mrpEnabled) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("$mrpLabel (₹)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                    CompactTextInput(
                        value = form.mrpValue,
                        placeholder = "0.00",
                        numeric = true,
                        alignEnd = true,
                        monospace = true,
                        onValueChange = { form.mrpValue = it }
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                RequiredFieldLabel("Sale Price (₹)")
                CompactTextInput(
                    value = form.salePrice,
                    placeholder = "0.00",
                    numeric = true,
                    alignEnd = true,
                    monospace = true,
                    onValueChange = { form.salePrice = it },
                    testTag = "add_item_sale_price_input"
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Sale Tax Type", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
            CompactDropdownField(
                selectedLabel = form.saleTaxType,
                options = TaxTypeOptions,
                onSelect = { form.saleTaxType = it }
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Wholesale Price (₹)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                CompactTextInput(
                    value = form.wholesalePrice,
                    placeholder = "0.00",
                    numeric = true,
                    alignEnd = true,
                    monospace = true,
                    onValueChange = { form.wholesalePrice = it }
                )
            }
            if (itemDiscountEnabled) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Sale Disc (%)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                    CompactTextInput(
                        value = form.saleDiscount,
                        placeholder = "",
                        numeric = true,
                        alignEnd = true,
                        monospace = true,
                        onValueChange = { form.saleDiscount = it }
                    )
                }
            }
        }
    }

    // 3. Purchase & Inventory Tracking Card
    FormSectionCard {
        CardHeaderRow(
            title = "PURCHASE & INVENTORY TRACKING",
            badgeText = "Vendor Inward Pricing",
            badgeBg = ReceivableBg,
            badgeTextColor = ReceivableSubText,
            badgeBorder = AddItemEmeraldBorder,
            pillShape = true
        )

        if (purchasePriceEnabled) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("$purchasePriceLabel (₹)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                    CompactTextInput(
                        value = form.purchasePrice,
                        placeholder = "0.00",
                        numeric = true,
                        alignEnd = true,
                        monospace = true,
                        onValueChange = { form.purchasePrice = it }
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Purchase Tax Type", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                    CompactDropdownField(
                        selectedLabel = form.purchaseTaxType,
                        options = TaxTypeOptions,
                        onSelect = { form.purchaseTaxType = it }
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Opening Stock", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155), maxLines = 1)
                CompactTextInput(
                    value = form.openingStock,
                    placeholder = "0",
                    numeric = true,
                    centerText = true,
                    monospace = true,
                    onValueChange = { form.openingStock = it.filter { ch -> ch.isDigit() } },
                    testTag = "add_item_opening_stock_input"
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Stock Value (₹)", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155), maxLines = 1)
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = Color(0xFFF1F5F9),
                    border = BorderStroke(1.dp, SlateBorder.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                        Text(
                            text = form.computedStockValue(),
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            color = SlateMuted,
                            maxLines = 1
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Low Stock Alert", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155), maxLines = 1)
                CompactTextInput(
                    value = form.lowStockAlert,
                    placeholder = "10",
                    numeric = true,
                    centerText = true,
                    monospace = true,
                    onValueChange = { form.lowStockAlert = it.filter { ch -> ch.isDigit() } }
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Item Code / SKU", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                CompactTextInput(
                    value = form.itemCodeSku,
                    placeholder = "ITEM-SKU-01",
                    monospace = true,
                    onValueChange = { form.itemCodeSku = it }
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Barcode / EAN", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                CompactTextInput(
                    value = form.barcodeEan,
                    placeholder = "8901234567890",
                    monospace = true,
                    onValueChange = { form.barcodeEan = it }
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Item Status", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
            CompactDropdownField(
                selectedLabel = form.itemStatus,
                options = listOf("ACTIVE (Available in Billing)", "INACTIVE (Hidden)"),
                onSelect = { form.itemStatus = it }
            )
        }
    }

    // 4. Batch Tracking & Specifications Card
    if (serialImeiEnabled) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = BlueSoftBg.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, BlueSoftBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(13.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                CardHeaderRow(
                    title = "BATCH TRACKING & SPECIFICATIONS",
                    badgeText = "ACTIVE IN SETTINGS",
                    badgeBg = Color(0xFFDBEAFE),
                    badgeTextColor = Color(0xFF1D4ED8),
                    badgeBorder = BlueSoftBorder
                )
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(serialImeiLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                    CompactDropdownField(
                        selectedLabel = form.trackingMode,
                        options = TrackingOptions,
                        onSelect = { form.trackingMode = it }
                    )
                }
                val helperCaption = when (form.trackingMode) {
                    TrackingOptions[1] -> "Unique Serial or IMEI number will be captured per unit during sale & purchase."
                    TrackingOptions[2] -> "Manufacturing batch code & expiry date alerts enabled for every stock movement."
                    else -> "Standard quantity-based product. Unit-level tracking not required."
                }
                Text(
                    text = "• $helperCaption",
                    fontSize = 12.sp,
                    color = SlateMuted,
                    lineHeight = 16.sp
                )
            }
        }
    }
}

@Composable
private fun ServiceFormSections(
    form: AddItemFormState,
    gstRateOptions: List<Pair<String, Int>> = GstRateOptions,
    onAddCategoryClick: () -> Unit,
    onManageCategoriesClick: () -> Unit
) {
    // 1. Service Details Card
    FormSectionCard {
        CardHeaderRow(
            title = "SERVICE DETAILS",
            badgeText = "MASTER LINKED",
            badgeBg = ReceivableBg,
            badgeTextColor = ReceivableSubText,
            badgeBorder = AddItemEmeraldBorder
        )

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            RequiredFieldLabel("Service Name")
            CompactTextInput(
                value = form.name,
                placeholder = "e.g. Website Maintenance & Consulting Service",
                onValueChange = { form.name = it },
                testTag = "add_service_name_input"
            )
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(0.58f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Category / Group", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.clickable(onClick = onManageCategoriesClick)
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null, tint = AddItemBrandBlue, modifier = Modifier.size(11.dp))
                        Text("Manage", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = AddItemBrandBlue)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CompactDropdownField(
                        selectedLabel = form.category,
                        options = form.categories.toList(),
                        onSelect = { form.category = it },
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .clickable(onClick = onAddCategoryClick)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("+", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = SlateMuted)
                        }
                    }
                }
            }
            Column(modifier = Modifier.weight(0.42f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Billing Unit", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                val unitLabel = ServiceUnitOptions.firstOrNull { it.second == form.primaryUnitCode }?.first ?: "HRS (Hours)"
                CompactDropdownField(
                    selectedLabel = unitLabel,
                    options = ServiceUnitOptions.map { it.first },
                    onSelect = { chosen ->
                        form.primaryUnitCode = ServiceUnitOptions.firstOrNull { it.first == chosen }?.second ?: "HRS"
                    }
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("SAC Code", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                CompactTextInput(
                    value = form.hsnSacCode,
                    placeholder = "998314",
                    monospace = true,
                    onValueChange = { form.hsnSacCode = it }
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("GST Tax Rate (%)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                val gstLabel = gstRateOptions.firstOrNull { it.second == form.gstRate }?.first ?: "${form.gstRate}% - GST"
                CompactDropdownField(
                    selectedLabel = gstLabel,
                    options = gstRateOptions.map { it.first },
                    onSelect = { chosen ->
                        form.gstRate = gstRateOptions.firstOrNull { it.first == chosen }?.second ?: 18
                    }
                )
            }
        }

        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Brand / Manufacturer", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
            CompactTextInput(
                value = form.brandName,
                placeholder = "e.g. Samsung, Havells, Asian Paints (Optional)",
                onValueChange = { form.brandName = it },
                testTag = "add_item_brand_input"
            )
        }
    }

    // 2. Service Billing & Pricing Card
    FormSectionCard {
        CardHeaderRow(
            title = "SERVICE BILLING & PRICING",
            badgeText = "Customer Outward Pricing",
            badgeBg = BlueSoftBg,
            badgeTextColor = Color(0xFF1D4ED8),
            badgeBorder = BlueSoftBorder,
            pillShape = true
        )
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            RequiredFieldLabel("Rate / Base Price (₹)")
            CompactTextInput(
                value = form.salePrice,
                placeholder = "0.00",
                numeric = true,
                alignEnd = true,
                monospace = true,
                onValueChange = { form.salePrice = it }
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Sale Tax Type", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                CompactDropdownField(
                    selectedLabel = form.saleTaxType,
                    options = TaxTypeOptions,
                    onSelect = { form.saleTaxType = it }
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Default Discount (%)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                CompactTextInput(
                    value = form.saleDiscount,
                    placeholder = "",
                    numeric = true,
                    alignEnd = true,
                    monospace = true,
                    onValueChange = { form.saleDiscount = it }
                )
            }
        }
    }

    // 3. Subcontract / Outsource Cost Card
    FormSectionCard {
        CardHeaderRow(
            title = "SUBCONTRACT / OUTSOURCE COST",
            badgeText = "Vendor Inward Pricing",
            badgeBg = ReceivableBg,
            badgeTextColor = ReceivableSubText,
            badgeBorder = AddItemEmeraldBorder,
            pillShape = true
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Purchase Price (₹)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                CompactTextInput(
                    value = form.purchasePrice,
                    placeholder = "0.00",
                    numeric = true,
                    alignEnd = true,
                    monospace = true,
                    onValueChange = { form.purchasePrice = it }
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Purchase Tax Type", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                CompactDropdownField(
                    selectedLabel = form.purchaseTaxType,
                    options = TaxTypeOptions,
                    onSelect = { form.purchaseTaxType = it }
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Service Code / ID", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                CompactTextInput(
                    value = form.itemCodeSku,
                    placeholder = "SRV-9138",
                    monospace = true,
                    onValueChange = { form.itemCodeSku = it }
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Status", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                CompactDropdownField(
                    selectedLabel = form.itemStatus,
                    options = listOf("ACTIVE (Show in Billing)", "INACTIVE (Hide in Billing)"),
                    onSelect = { form.itemStatus = it }
                )
            }
        }
    }

    // 4. Service Scope & Billing Terms Card
    FormSectionCard {
        Text("SERVICE SCOPE & BILLING TERMS", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OnSurface)
        HorizontalDivider(color = Color(0xFFF1F5F9))
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Scope of Work / Description", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
            CompactTextInput(
                value = form.scopeDescription,
                placeholder = "e.g. Monthly maintenance including updates & support",
                singleLine = false,
                onValueChange = { form.scopeDescription = it }
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Billing Frequency", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
            CompactDropdownField(
                selectedLabel = form.billingFrequency,
                options = BillingFreqOptions,
                onSelect = { form.billingFrequency = it }
            )
        }
    }
}

@Composable
private fun FormSectionCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun CardHeaderRow(
    title: String,
    badgeText: String,
    badgeBg: Color,
    badgeTextColor: Color,
    badgeBorder: Color,
    pillShape: Boolean = false
) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Primary,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = if (pillShape) CircleShape else RoundedCornerShape(6.dp),
                color = badgeBg,
                border = BorderStroke(1.dp, badgeBorder)
            ) {
                Text(
                    text = badgeText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = badgeTextColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        HorizontalDivider(color = CardStroke.copy(alpha = 0.7f))
    }
}

@Composable
private fun RequiredFieldLabel(text: String, uppercase: Boolean = false) {
    Text(
        text = buildAnnotatedString {
            append(text)
            append(" ")
            withStyle(SpanStyle(color = AddItemRedStar, fontWeight = FontWeight.Bold)) {
                append("*")
            }
        },
        fontSize = if (uppercase) 11.sp else 12.sp,
        fontWeight = FontWeight.Bold,
        color = if (uppercase) Primary else OnSurfaceVariant,
    )
}

@Composable
private fun CompactTextInput(
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit,
    numeric: Boolean = false,
    alignEnd: Boolean = false,
    centerText: Boolean = false,
    monospace: Boolean = false,
    singleLine: Boolean = true,
    testTag: String? = null
) {
    val alignment = when {
        centerText -> TextAlign.Center
        alignEnd -> TextAlign.End
        else -> TextAlign.Start
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.White,
        border = BorderStroke(1.dp, CardStroke),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (singleLine) Modifier.height(44.dp) else Modifier.height(74.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = if (singleLine) 0.dp else 10.dp),
            contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    fontSize = 14.sp,
                    color = SlateLight,
                    textAlign = alignment,
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = if (singleLine) 1 else 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = value,
                onValueChange = { next ->
                    val filtered = if (numeric) next.filter { ch -> ch.isDigit() || ch == '.' } else next
                    onValueChange(filtered)
                },
                singleLine = singleLine,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text
                ),
                textStyle = TextStyle(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
                    color = OnSurface,
                    textAlign = alignment
                ),
                cursorBrush = SolidColor(AddItemBrandBlue),
                modifier = Modifier
                    .fillMaxWidth()
                    .let { base -> if (testTag != null) base.testTag(testTag) else base }
            )
        }
    }
}

@Composable
private fun CompactDropdownField(
    selectedLabel: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color.White,
            border = BorderStroke(1.dp, CardStroke),
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable { expanded = true }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = selectedLabel,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = OnSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = SlateMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = Color.White
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option,
                            fontSize = 14.sp,
                            fontWeight = if (option == selectedLabel) FontWeight.Bold else FontWeight.Medium,
                            color = if (option == selectedLabel) AddItemBrandBlue else OnSurface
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

@Composable
private fun AddCategoryDialog(
    onDismiss: () -> Unit,
    onAdd: (String) -> Unit
) {
    var categoryName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Category / Group", fontSize = 16.sp, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = categoryName,
                onValueChange = { categoryName = it },
                label = { Text("Category Name") },
                placeholder = { Text("e.g. SKINCARE / HAIRCARE") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { if (categoryName.isNotBlank()) onAdd(categoryName) },
                colors = ButtonDefaults.buttonColors(containerColor = AddItemBrandBlue)
            ) {
                Text("Add")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
