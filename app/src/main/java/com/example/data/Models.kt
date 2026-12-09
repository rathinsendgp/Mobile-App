package com.example.data

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object PartyType {
    const val RECEIVABLE = "receivable"
    const val PAYABLE = "payable"
    const val SETTLED = "settled"
}

object TagStyle {
    const val NONE = "none"
    const val NORMAL = "normal"
    const val ACCENT = "accent"
    const val SUCCESS = "success"
    const val DANGER = "danger"
}

object VoucherType {
    const val SALE = "SALE"
    const val ESTIMATE = "ESTIMATE"
    const val PROFORMA_INVOICE = "PROFORMA_INVOICE"
    const val SALE_ORDER = "SALE_ORDER"
    const val DELIVERY_CHALLAN = "DELIVERY_CHALLAN"
    const val CREDIT_NOTE = "CREDIT_NOTE"
    const val E_WAY_BILL = "E_WAY_BILL"
    const val PURCHASE = "PURCHASE"
    const val PURCHASE_ORDER = "PURCHASE_ORDER"
    const val DEBIT_NOTE = "DEBIT_NOTE"
    const val PAY_IN = "PAY_IN"
    const val PAY_OUT = "PAY_OUT"
}

enum class SalesDocMode(
    val voucherType: String,
    val numberPrefix: String,
    val defaultStartNumber: Int,
    val fallbackEditNumber: String,
    val listTitle: String,
    val docSingular: String,
    val docPlural: String,
    val topBarBadge: String,
    val searchPlaceholder: String,
    val emptyTitle: String,
    val emptySubtitle: String,
    val addCtaLabel: String,
    val createTitle: String,
    val editTitle: String,
    val createBadge: String,
    val draftBadge: String,
    val numberFieldLabel: String,
    val dateFieldLabel: String,
    val totalLabel: String,
    val saveButtonLabel: String,
    val editButtonLabel: String,
    val secondaryTagLabel: String,
    val detailTotalHeader: String,
    val detailRightHeader: String,
    val filterTitle: String,
    val filterStatusHeader: String,
    val deleteDialogTitle: String,
    val overdueChipLabel: String,
    val partialChipLabel: String,
    val settledChipLabel: String,
    val overdueBadgeLabel: String,
    val partialBadgeLabel: String,
    val settledBadgeLabel: String,
    val isLedgerNeutral: Boolean,
    val isCreditNote: Boolean,
    val isPurchase: Boolean = false
) {
    SALE(
        voucherType = VoucherType.SALE,
        numberPrefix = "INV-2026-",
        defaultStartNumber = 241,
        fallbackEditNumber = "#INV-26-27-105",
        listTitle = "All Sale Invoices",
        docSingular = "Invoice",
        docPlural = "Invoices",
        topBarBadge = "TAX INVOICE • B2B",
        searchPlaceholder = "Search Invoice #, Party, GSTIN...",
        emptyTitle = "No matching sale invoices",
        emptySubtitle = "Clear filters or tap + Add Sale below to create a GST invoice.",
        addCtaLabel = "+ Add Sale",
        createTitle = "New Sale Voucher",
        editTitle = "Edit Sale Invoice",
        createBadge = "RETAIL & TAX INVOICE",
        draftBadge = "DRAFT",
        numberFieldLabel = "INVOICE NO.",
        dateFieldLabel = "Invoice Date",
        totalLabel = "Total Payable (Incl. GST):",
        saveButtonLabel = "Save Invoice",
        editButtonLabel = "Edit Invoice",
        secondaryTagLabel = "GSTR-1",
        detailTotalHeader = "INVOICE TOTAL",
        detailRightHeader = "BALANCE DUE",
        filterTitle = "Filter Sale Invoices",
        filterStatusHeader = "PAYMENT STATUS",
        deleteDialogTitle = "Delete Invoice?",
        overdueChipLabel = "Overdue",
        partialChipLabel = "Partially Paid",
        settledChipLabel = "Fully Settled",
        overdueBadgeLabel = "OVERDUE",
        partialBadgeLabel = "PARTIAL",
        settledBadgeLabel = "PAID",
        isLedgerNeutral = false,
        isCreditNote = false
    ),
    ESTIMATE(
        voucherType = VoucherType.ESTIMATE,
        numberPrefix = "EST-26-27-",
        defaultStartNumber = 42,
        fallbackEditNumber = "#EST-26-27-042",
        listTitle = "All Estimates",
        docSingular = "Estimate",
        docPlural = "Estimates",
        topBarBadge = "ESTIMATE • QUOTATION",
        searchPlaceholder = "Search Estimate #, Party, GSTIN...",
        emptyTitle = "No matching estimates",
        emptySubtitle = "Clear filters or tap + Add Estimate below to create a quotation.",
        addCtaLabel = "+ Add Estimate",
        createTitle = "New Estimate",
        editTitle = "Edit Estimate",
        createBadge = "QUOTATION • ESTIMATE",
        draftBadge = "QUOTATION",
        numberFieldLabel = "ESTIMATE NO.",
        dateFieldLabel = "Estimate Date",
        totalLabel = "Total Estimate (Incl. GST):",
        saveButtonLabel = "Save Estimate",
        editButtonLabel = "Edit Estimate",
        secondaryTagLabel = "Quote",
        detailTotalHeader = "ESTIMATE TOTAL",
        detailRightHeader = "QUOTE STATUS",
        filterTitle = "Filter Estimates",
        filterStatusHeader = "ESTIMATE STATUS",
        deleteDialogTitle = "Delete Estimate?",
        overdueChipLabel = "Expired",
        partialChipLabel = "Open",
        settledChipLabel = "Converted",
        overdueBadgeLabel = "EXPIRED",
        partialBadgeLabel = "OPEN",
        settledBadgeLabel = "CONVERTED",
        isLedgerNeutral = true,
        isCreditNote = false
    ),
    PROFORMA(
        voucherType = VoucherType.PROFORMA_INVOICE,
        numberPrefix = "PRO-26-27-",
        defaultStartNumber = 42,
        fallbackEditNumber = "#PRO-26-27-042",
        listTitle = "Proforma Invoices",
        docSingular = "Proforma",
        docPlural = "Proformas",
        topBarBadge = "PROFORMA • ADVANCE BILL",
        searchPlaceholder = "Search Proforma #, Party, GSTIN...",
        emptyTitle = "No matching proforma invoices",
        emptySubtitle = "Clear filters or tap + Add Proforma below to create a proforma invoice.",
        addCtaLabel = "+ Add Proforma",
        createTitle = "New Proforma Invoice",
        editTitle = "Edit Proforma Invoice",
        createBadge = "PROFORMA • PRE-INVOICE",
        draftBadge = "PROFORMA",
        numberFieldLabel = "PROFORMA NO.",
        dateFieldLabel = "Proforma Date",
        totalLabel = "Total Proforma (Incl. GST):",
        saveButtonLabel = "Save Proforma",
        editButtonLabel = "Edit Proforma",
        secondaryTagLabel = "Proforma",
        detailTotalHeader = "PROFORMA TOTAL",
        detailRightHeader = "PROFORMA STATUS",
        filterTitle = "Filter Proforma Invoices",
        filterStatusHeader = "PROFORMA STATUS",
        deleteDialogTitle = "Delete Proforma?",
        overdueChipLabel = "Expired",
        partialChipLabel = "Open",
        settledChipLabel = "Converted",
        overdueBadgeLabel = "EXPIRED",
        partialBadgeLabel = "OPEN",
        settledBadgeLabel = "CONVERTED",
        isLedgerNeutral = true,
        isCreditNote = false
    ),
    SALE_ORDER(
        voucherType = VoucherType.SALE_ORDER,
        numberPrefix = "SO-26-27-",
        defaultStartNumber = 42,
        fallbackEditNumber = "#SO-26-27-042",
        listTitle = "All Sale Orders",
        docSingular = "Sale Order",
        docPlural = "Sale Orders",
        topBarBadge = "SALE ORDER • BOOKING",
        searchPlaceholder = "Search Order #, Party, GSTIN...",
        emptyTitle = "No matching sale orders",
        emptySubtitle = "Clear filters or tap + Add Order below to book a customer order.",
        addCtaLabel = "+ Add Order",
        createTitle = "New Sale Order",
        editTitle = "Edit Sale Order",
        createBadge = "SALE ORDER • BOOKING",
        draftBadge = "ORDER",
        numberFieldLabel = "ORDER NO.",
        dateFieldLabel = "Order Date",
        totalLabel = "Total Order (Incl. GST):",
        saveButtonLabel = "Save Order",
        editButtonLabel = "Edit Order",
        secondaryTagLabel = "Order",
        detailTotalHeader = "ORDER TOTAL",
        detailRightHeader = "ORDER STATUS",
        filterTitle = "Filter Sale Orders",
        filterStatusHeader = "ORDER STATUS",
        deleteDialogTitle = "Delete Sale Order?",
        overdueChipLabel = "Overdue",
        partialChipLabel = "Open",
        settledChipLabel = "Converted",
        overdueBadgeLabel = "OVERDUE",
        partialBadgeLabel = "OPEN",
        settledBadgeLabel = "CONVERTED",
        isLedgerNeutral = true,
        isCreditNote = false
    ),
    DELIVERY_CHALLAN(
        voucherType = VoucherType.DELIVERY_CHALLAN,
        numberPrefix = "DC-26-27-",
        defaultStartNumber = 42,
        fallbackEditNumber = "#DC-26-27-042",
        listTitle = "Delivery Challans",
        docSingular = "Challan",
        docPlural = "Challans",
        topBarBadge = "DELIVERY CHALLAN • DISPATCH",
        searchPlaceholder = "Search Challan #, Party, GSTIN...",
        emptyTitle = "No matching delivery challans",
        emptySubtitle = "Clear filters or tap + Add Challan below to log a goods dispatch.",
        addCtaLabel = "+ Add Challan",
        createTitle = "New Delivery Challan",
        editTitle = "Edit Delivery Challan",
        createBadge = "DELIVERY CHALLAN • DISPATCH",
        draftBadge = "CHALLAN",
        numberFieldLabel = "CHALLAN NO.",
        dateFieldLabel = "Challan Date",
        totalLabel = "Total Challan (Incl. GST):",
        saveButtonLabel = "Save Challan",
        editButtonLabel = "Edit Challan",
        secondaryTagLabel = "Challan",
        detailTotalHeader = "CHALLAN TOTAL",
        detailRightHeader = "DISPATCH STATUS",
        filterTitle = "Filter Delivery Challans",
        filterStatusHeader = "CHALLAN STATUS",
        deleteDialogTitle = "Delete Challan?",
        overdueChipLabel = "Cancelled",
        partialChipLabel = "Open",
        settledChipLabel = "Converted",
        overdueBadgeLabel = "CANCELLED",
        partialBadgeLabel = "OPEN",
        settledBadgeLabel = "CONVERTED",
        isLedgerNeutral = true,
        isCreditNote = false
    ),
    CREDIT_NOTE(
        voucherType = VoucherType.CREDIT_NOTE,
        numberPrefix = "CN-26-27-",
        defaultStartNumber = 42,
        fallbackEditNumber = "#CN-26-27-042",
        listTitle = "Sale Return / Credit Notes",
        docSingular = "Credit Note",
        docPlural = "Credit Notes",
        topBarBadge = "CREDIT NOTE • SALE RETURN",
        searchPlaceholder = "Search Credit Note #, Party, GSTIN...",
        emptyTitle = "No matching credit notes",
        emptySubtitle = "Clear filters or tap + Add Credit Note below to record a sale return.",
        addCtaLabel = "+ Add Credit Note",
        createTitle = "New Credit Note",
        editTitle = "Edit Credit Note",
        createBadge = "SALE RETURN • CREDIT NOTE",
        draftBadge = "CREDIT NOTE",
        numberFieldLabel = "CREDIT NOTE NO.",
        dateFieldLabel = "Return Date",
        totalLabel = "Total Credit (Incl. GST):",
        saveButtonLabel = "Save Credit Note",
        editButtonLabel = "Edit Credit Note",
        secondaryTagLabel = "GSTR-1 CR",
        detailTotalHeader = "CREDIT NOTE TOTAL",
        detailRightHeader = "CREDIT STATUS",
        filterTitle = "Filter Credit Notes",
        filterStatusHeader = "CREDIT STATUS",
        deleteDialogTitle = "Delete Credit Note?",
        overdueChipLabel = "Open Credit",
        partialChipLabel = "Partial",
        settledChipLabel = "Settled",
        overdueBadgeLabel = "OPEN CREDIT",
        partialBadgeLabel = "PARTIAL",
        settledBadgeLabel = "SETTLED",
        isLedgerNeutral = false,
        isCreditNote = true
    ),
    PURCHASE(
        voucherType = VoucherType.PURCHASE,
        numberPrefix = "PUR-2026-",
        defaultStartNumber = 109,
        fallbackEditNumber = "#PUR-26-27-109",
        listTitle = "All Purchase Bills",
        docSingular = "Purchase Bill",
        docPlural = "Purchase Bills",
        topBarBadge = "PURCHASE BILL • ITC",
        searchPlaceholder = "Search Bill #, Supplier, GSTIN...",
        emptyTitle = "No matching purchase bills",
        emptySubtitle = "Clear filters or tap + Add Purchase below to record a supplier GST bill.",
        addCtaLabel = "+ Add Purchase",
        createTitle = "New Purchase Bill",
        editTitle = "Edit Purchase Bill",
        createBadge = "PURCHASE BILL • GSTR-2B",
        draftBadge = "DRAFT",
        numberFieldLabel = "BILL NO.",
        dateFieldLabel = "Bill Date",
        totalLabel = "Total Payable (Incl. GST):",
        saveButtonLabel = "Save Purchase Bill",
        editButtonLabel = "Edit Bill",
        secondaryTagLabel = "GSTR-2B",
        detailTotalHeader = "BILL TOTAL",
        detailRightHeader = "BALANCE PAYABLE",
        filterTitle = "Filter Purchase Bills",
        filterStatusHeader = "PAYMENT STATUS",
        deleteDialogTitle = "Delete Purchase Bill?",
        overdueChipLabel = "Overdue",
        partialChipLabel = "Partially Paid",
        settledChipLabel = "Fully Paid",
        overdueBadgeLabel = "OVERDUE",
        partialBadgeLabel = "PARTIAL",
        settledBadgeLabel = "PAID",
        isLedgerNeutral = false,
        isCreditNote = false,
        isPurchase = true
    ),
    PURCHASE_ORDER(
        voucherType = VoucherType.PURCHASE_ORDER,
        numberPrefix = "PO-26-27-",
        defaultStartNumber = 42,
        fallbackEditNumber = "#PO-26-27-042",
        listTitle = "All Purchase Orders",
        docSingular = "Purchase Order",
        docPlural = "Purchase Orders",
        topBarBadge = "PURCHASE ORDER • BOOKING",
        searchPlaceholder = "Search PO #, Supplier, GSTIN...",
        emptyTitle = "No matching purchase orders",
        emptySubtitle = "Clear filters or tap + Add PO below to book a supplier purchase order.",
        addCtaLabel = "+ Add PO",
        createTitle = "New Purchase Order",
        editTitle = "Edit Purchase Order",
        createBadge = "PURCHASE ORDER • SUPPLIER PO",
        draftBadge = "ORDER",
        numberFieldLabel = "PO NUMBER",
        dateFieldLabel = "PO Date",
        totalLabel = "Total PO (Incl. GST):",
        saveButtonLabel = "Save Purchase Order",
        editButtonLabel = "Edit PO",
        secondaryTagLabel = "PO",
        detailTotalHeader = "PO TOTAL",
        detailRightHeader = "ORDER STATUS",
        filterTitle = "Filter Purchase Orders",
        filterStatusHeader = "ORDER STATUS",
        deleteDialogTitle = "Delete Purchase Order?",
        overdueChipLabel = "Overdue",
        partialChipLabel = "Open",
        settledChipLabel = "Converted",
        overdueBadgeLabel = "OVERDUE",
        partialBadgeLabel = "OPEN",
        settledBadgeLabel = "CONVERTED",
        isLedgerNeutral = true,
        isCreditNote = false,
        isPurchase = true
    ),
    DEBIT_NOTE(
        voucherType = VoucherType.DEBIT_NOTE,
        numberPrefix = "DN-26-27-",
        defaultStartNumber = 42,
        fallbackEditNumber = "#DN-26-27-042",
        listTitle = "Purchase Return / Debit Notes",
        docSingular = "Debit Note",
        docPlural = "Debit Notes",
        topBarBadge = "DEBIT NOTE • PURCHASE RETURN",
        searchPlaceholder = "Search Debit Note #, Supplier, GSTIN...",
        emptyTitle = "No matching debit notes",
        emptySubtitle = "Clear filters or tap + Add Debit Note below to record a purchase return.",
        addCtaLabel = "+ Add Debit Note",
        createTitle = "New Debit Note",
        editTitle = "Edit Debit Note",
        createBadge = "PURCHASE RETURN • DEBIT NOTE",
        draftBadge = "DEBIT NOTE",
        numberFieldLabel = "DEBIT NOTE NO.",
        dateFieldLabel = "Return Date",
        totalLabel = "Total Debit (Incl. GST):",
        saveButtonLabel = "Save Debit Note",
        editButtonLabel = "Edit Debit Note",
        secondaryTagLabel = "GSTR-2B DR",
        detailTotalHeader = "DEBIT NOTE TOTAL",
        detailRightHeader = "DEBIT STATUS",
        filterTitle = "Filter Debit Notes",
        filterStatusHeader = "DEBIT STATUS",
        deleteDialogTitle = "Delete Debit Note?",
        overdueChipLabel = "Open Debit",
        partialChipLabel = "Partial",
        settledChipLabel = "Settled",
        overdueBadgeLabel = "OPEN DEBIT",
        partialBadgeLabel = "PARTIAL",
        settledBadgeLabel = "SETTLED",
        isLedgerNeutral = false,
        isCreditNote = true,
        isPurchase = true
    );

    companion object {
        fun fromVoucherType(type: String): SalesDocMode = when (type) {
            VoucherType.ESTIMATE -> ESTIMATE
            VoucherType.PROFORMA_INVOICE -> PROFORMA
            VoucherType.SALE_ORDER -> SALE_ORDER
            VoucherType.DELIVERY_CHALLAN -> DELIVERY_CHALLAN
            VoucherType.CREDIT_NOTE -> CREDIT_NOTE
            VoucherType.PURCHASE -> PURCHASE
            VoucherType.PURCHASE_ORDER -> PURCHASE_ORDER
            VoucherType.DEBIT_NOTE -> DEBIT_NOTE
            else -> SALE
        }
    }
}

object SyncEntityStatus {
    const val SYNCED = "SYNCED"
    const val PENDING = "PENDING"
    const val SYNCING = "SYNCING"
    const val FAILED = "FAILED"
    const val REJECTED = "REJECTED"
    const val CONFLICT = "CONFLICT"
    const val LOCAL_ONLY = "LOCAL_ONLY"
}

@Immutable
@Entity(tableName = "parties")
data class PartyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val companyId: Int = 0,
    val name: String,
    val area: String,
    val partyGroup: String,
    val phone: String = "",
    val gstin: String = "",
    val creditLimit: Double = 50000.0,
    val balance: Double,
    val type: String, // PartyType.RECEIVABLE, PAYABLE, SETTLED
    val lastBillLabel: String,
    val subtitleNote: String = "",
    val subtitleStyle: String = TagStyle.NONE,
    val hasActiveDot: Boolean = false,
    val isVerified: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis(),
    val serverId: String? = null,
    val firmId: String = "",
    val version: Int = 1,
    val syncStatus: String = SyncEntityStatus.SYNCED,
    val isDeleted: Boolean = false,
    val lastSyncedAt: Long = 0L,
    // Room v5 unified parity fields
    val openingBalance: Double = 0.0,
    val openingBalanceType: String = "TO_RECEIVE", // TO_RECEIVE | TO_PAY
    val pan: String = "",
    val email: String = "",
    val whatsappPhone: String = "",
    val contactPerson: String = "",
    val state: String = "West Bengal",
    val stateCode: String = "19",
    val billingAddress: String = "",
    val shippingAddress: String = "",
    val creditPeriodDays: Int = 0,
    val partyRole: String = "CUSTOMER", // CUSTOMER | SUPPLIER | BOTH
    val isActive: Boolean = true,
    // Room v8 Party Group server ID linkage
    val partyGroupId: String? = null
)

@Immutable
@Entity(tableName = "vouchers")
data class VoucherEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val companyId: Int = 0,
    val partyId: Long = 0,
    val partyName: String,
    val voucherType: String, // VoucherType.SALE, PURCHASE, PAY_IN, PAY_OUT, CREDIT_NOTE, DEBIT_NOTE, etc.
    val voucherNumber: String,
    val amount: Double,
    val remainingBalance: Double = 0.0,
    val gstPercent: Int = 18,
    val dateLabel: String,
    val timeLabel: String = "04:30 PM",
    val status: String,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val serverId: String? = null,
    val firmId: String = "",
    val localTempRef: String? = null,
    val officialDocNo: String? = null,
    val version: Int = 1,
    val syncStatus: String = SyncEntityStatus.SYNCED,
    val isDeleted: Boolean = false,
    val lastSyncedAt: Long = 0L,
    val payloadJson: String = "",
    // Room v5 unified parity fields
    val isoDate: String = "",
    val dueDate: String = "",
    val partyGstin: String = "",
    val placeOfSupply: String = "",
    val isInterState: Boolean = false,
    val taxableValue: Double = 0.0,
    val cgst: Double = 0.0,
    val sgst: Double = 0.0,
    val igst: Double = 0.0,
    val cessAmount: Double = 0.0,
    val discountAmount: Double = 0.0,
    val extraDiscPct: Double = 0.0,
    val extraDiscAmt: Double = 0.0,
    val discountType: String = "PRE_TAX", // PRE_TAX | POST_TAX
    val additionalCharges: Double = 0.0,
    val loyaltyDiscount: Double = 0.0,
    val roundOff: Double = 0.0,
    val paidAmount: Double = 0.0,
    val paymentMode: String = "CASH",
    val bankAccountId: String = "",
    val linkedDocNo: String = "",
    val supplierInvoiceNo: String = "",
    val supplierInvoiceDate: String = "",
    val isRcm: Boolean = false,
    val isBillOfSupply: Boolean = false,
    // Room v10 parity field
    val referenceNumber: String = "",
    // Room v12 parity fields (Loyalty & Creator attribution)
    val loyaltyPointsEarned: Int = 0,
    val loyaltyPointsRedeemed: Int = 0,
    val createdByUserId: String = "",
    val createdByName: String = "",
    // Room v15 Multi-Godown parity field
    val godownId: String = ""
)

@Immutable
@Entity(tableName = "stock_items")
data class StockItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val companyId: Int = 0,
    val name: String,
    val hsnCode: String,
    val unit: String,
    val quantity: Int,
    val salePrice: Double,
    val gstRate: Int = 18,
    val serverId: String? = null,
    val firmId: String = "",
    val itemCode: String = "",
    val purchasePrice: Double = 0.0,
    val version: Int = 1,
    val syncStatus: String = SyncEntityStatus.SYNCED,
    val isDeleted: Boolean = false,
    val lastSyncedAt: Long = 0L,
    // Room v5 unified parity fields
    val stockQuantity: Double = quantity.toDouble(),
    val openingStock: Double = quantity.toDouble(),
    val mrp: Double = 0.0,
    val wholesalePrice: Double = 0.0,
    val barcode: String = "",
    val category: String = "",
    val minStockAlert: Double = 0.0,
    val isTaxInclusive: Boolean = false,
    val trackInventory: Boolean = true,
    val isActive: Boolean = true,
    val isService: Boolean = false,
    // Room v10 parity field (maps to Windows customField1 / Brand)
    val brand: String = ""
)

@Immutable
@Entity(tableName = "firms_cache")
data class FirmCacheEntity(
    @PrimaryKey val firmId: String,
    val localCompanyId: Int,
    val name: String,
    val gstin: String = "",
    val phone: String = "",
    val state: String = "West Bengal",
    val role: String = "VIEWER",
    val updatedAt: Long = System.currentTimeMillis(),
    // Room v5 unified parity fields
    val permissionsJson: String = "{}",
    val address: String = "",
    val pan: String = "",
    val stateCode: String = "19",
    val financialYearStart: String = "2026-04-01"
)

@Immutable
@Entity(
    tableName = "voucher_line_items",
    indices = [
        Index(value = ["voucherId"], name = "index_vli_voucherId"),
        Index(value = ["companyId"], name = "index_vli_companyId")
    ]
)
data class VoucherLineItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val voucherId: Long,
    val companyId: Int = 0,
    val firmId: String = "",
    val itemId: Long = 0L,
    val serverItemId: String? = null,
    val itemName: String,
    val itemCode: String = "",
    val hsnCode: String = "",
    val unit: String = "PCS",
    val qty: Double = 1.0,
    val freeQty: Double = 0.0,
    val rate: Double = 0.0,
    val mrp: Double = 0.0,
    val discountPercent: Double = 0.0,
    val discountAmount: Double = 0.0,
    val taxableAmount: Double = 0.0,
    val gstRate: Double = 0.0,
    val cessRate: Double = 0.0,
    val cgst: Double = 0.0,
    val sgst: Double = 0.0,
    val igst: Double = 0.0,
    val cessAmount: Double = 0.0,
    val totalAmount: Double = 0.0,
    val isTaxInclusive: Boolean = false,
    val batchNo: String = "",
    val expDate: String = "",
    val serialNumbersJson: String = "[]",
    // Room v15 Multi-Godown parity fields
    val godownId: String = "",
    val godownName: String = "",
    val allocationsJson: String = "[]",
    val orderedQty: Double = 0.0,
    val receivedQty: Double = 0.0
)

@Immutable
@Entity(
    tableName = "voucher_allocations",
    indices = [Index(value = ["sourceVoucherId"], name = "index_valloc_source")]
)
data class VoucherAllocationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val companyId: Int = 0,
    val firmId: String = "",
    val sourceVoucherId: Long,
    val sourceType: String, // PAYMENT_IN | PAYMENT_OUT | CREDIT_NOTE | DEBIT_NOTE
    val targetDocNumber: String,
    val targetServerId: String? = null,
    val allocatedAmount: Double = 0.0,
    val allocatedDate: String = ""
)

@Immutable
@Entity(
    tableName = "stock_movements",
    indices = [Index(value = ["companyId", "createdAt"], name = "index_stock_mov_company")]
)
data class StockMovementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val companyId: Int = 0,
    val firmId: String = "",
    val itemId: Long = 0L,
    val serverItemId: String? = null,
    val itemName: String,
    val movementType: String, // IN | OUT
    val quantity: Double,
    val unitRate: Double = 0.0,
    val sourceDocumentType: String, // SALE_INVOICE | PURCHASE_BILL | SALE_RETURN | PURCHASE_RETURN | ADJUSTMENT | OPENING
    val sourceDocumentId: Long = 0L,
    val sourceDocNumber: String = "",
    val batchNumber: String = "",
    val balanceAfter: Double = 0.0,
    val remarks: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    // Room v7 unified parity fields
    val serverId: String? = null,
    val syncStatus: String = SyncEntityStatus.LOCAL_ONLY,
    val isoDate: String = "",
    val isDeleted: Boolean = false,
    // Room v15 Multi-Godown parity fields
    val godownId: String = "",
    val toGodownId: String = "",
    val transactionType: String = "",
    val userId: String = "",
    val godownBalanceAfter: Double = 0.0
)

@Immutable
@Entity(
    tableName = "journal_vouchers",
    indices = [Index(value = ["companyId", "isoDate"], name = "index_jv_company")]
)
data class JournalVoucherEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val companyId: Int = 0,
    val firmId: String = "",
    val voucherNo: String,
    val isoDate: String,
    val sourceDocType: String, // SALE | PURCHASE | PAYMENT_IN | PAYMENT_OUT | CREDIT_NOTE | DEBIT_NOTE | MANUAL
    val sourceVoucherId: Long = 0L,
    val sourceDocNo: String = "",
    val narration: String = "",
    val totalDebit: Double = 0.0,
    val totalCredit: Double = 0.0,
    val isVoided: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "journal_lines",
    indices = [
        Index(value = ["journalVoucherId"], name = "index_jl_jv"),
        Index(value = ["companyId"], name = "index_jl_company")
    ]
)
data class JournalLineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val journalVoucherId: Long,
    val companyId: Int = 0,
    val firmId: String = "",
    val accountName: String,
    val accountGroup: String, // ASSET | LIABILITY | INCOME | EXPENSE | EQUITY
    val debit: Double = 0.0,
    val credit: Double = 0.0
)

@Immutable
@Entity(tableName = "firm_settings")
data class FirmSettingsEntity(
    @PrimaryKey val firmKey: String,
    val companyId: Int = 0,
    val enableGstBilling: Boolean = true,
    val compositionScheme: Boolean = false,
    val enablePosDetermination: Boolean = true,
    val taxInclusiveDefault: Boolean = false,
    val roundOffEnabled: Boolean = true,
    val roundOffMethod: String = "Nearest", // Nearest | Ceiling | Floor
    val roundOffStep: Int = 1, // 1 | 5 | 10
    val stopSaleOnNegativeStock: Boolean = false,
    val partyGstinMandatory: Boolean = false,
    val cashCeilingEnforced: Boolean = false,
    val fyLocked: Boolean = false,
    val fyLockDate: String = "",
    val financialYearLabel: String = "2026-27",
    val salePrefix: String = "INV-",
    val purchasePrefix: String = "PB-",
    val creditNotePrefix: String = "CN-",
    val debitNotePrefix: String = "DN-",
    val paymentInPrefix: String = "REC-",
    val paymentOutPrefix: String = "PMT-",
    val enableDoubleEntryPosting: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis(),
    // Room v7 unified parity fields
    val estimatePrefix: String = "EST-",
    val proformaPrefix: String = "PI-",
    val saleOrderPrefix: String = "SO-",
    val deliveryChallanPrefix: String = "DC-",
    val purchaseOrderPrefix: String = "PO-",
    val cashCeilingLimit: Double = 200000.0,
    val userManagementEnabled: Boolean = false,
    val userFilterEnabled: Boolean = false,
    val syncStatus: String = SyncEntityStatus.LOCAL_ONLY,
    // Room v10 Document Architecture & Prefix Mapping JSON (prefix, startingNumber, nextNumber, digits for all 11 doc types)
    val docConfigsJson: String = "",
    // Room v11 unified synced settings JSON (printSettings, taxSettings, partySettings, itemSettings, stockValuationMethod)
    val extraSettingsJson: String = ""
)

@Immutable
@Entity(
    tableName = "eway_bills",
    indices = [Index(value = ["companyId", "docDate"], name = "index_ewb_company")]
)
data class EWayBillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val companyId: Int = 0,
    val firmId: String = "",
    val serverId: String? = null,
    val ewayBillNo: String = "",
    val ewayBillDate: String = "",
    val validUntil: String = "",
    val docType: String = "INV",
    val docNo: String = "",
    val docDate: String = "",
    val partyId: Long = 0L,
    val partyName: String = "",
    val partyGstin: String = "URP",
    val fromPincode: String = "",
    val toPincode: String = "",
    val placeOfDelivery: String = "",
    val transportMode: String = "Road",
    val vehicleNo: String = "",
    val transporterId: String = "",
    val transporterName: String = "",
    val distanceKm: Int = 0,
    val taxableValue: Double = 0.0,
    val cgstValue: Double = 0.0,
    val sgstValue: Double = 0.0,
    val igstValue: Double = 0.0,
    val totalValue: Double = 0.0,
    val status: String = "DRAFT", // DRAFT | GENERATED | CANCELLED | EXPIRED
    val sourceVoucherId: Long = 0L,
    val version: Int = 1,
    val syncStatus: String = SyncEntityStatus.LOCAL_ONLY,
    val isDeleted: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "staff_members",
    indices = [Index(value = ["companyId"], name = "index_staff_company")]
)
data class StaffMemberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val companyId: Int = 0,
    val firmId: String = "",
    val serverId: String? = null,
    val name: String,
    val phone: String = "",
    val email: String = "",
    val role: String = "BILLER", // SUPER_ADMIN | ADMIN | MANAGER | BILLER | ACCOUNTANT | VIEWER
    val status: String = "ACTIVE", // ACTIVE | INVITED | INACTIVE
    val permissionsJson: String = "{}",
    val syncStatus: String = SyncEntityStatus.LOCAL_ONLY,
    val isDeleted: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "serial_imei_records",
    indices = [Index(value = ["companyId", "itemId"], name = "index_serial_company_item")]
)
data class SerialImeiEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val companyId: Int = 0,
    val firmId: String = "",
    val serverId: String? = null,
    val itemId: Long = 0L,
    val serverItemId: String? = null,
    val itemName: String = "",
    val serialNumber: String,
    val imei1: String = "",
    val imei2: String = "",
    val status: String = "IN_STOCK", // IN_STOCK | SOLD_OUT | UNDER_REPAIR | DAMAGED | RETURNED_DEFECTIVE
    val purchaseBillNo: String = "",
    val supplierName: String = "",
    val saleInvoiceNo: String = "",
    val customerName: String = "",
    val warrantyMonths: Int = 12,
    val warrantyExpiryDate: String = "",
    val notes: String = "",
    val version: Int = 1,
    val syncStatus: String = SyncEntityStatus.LOCAL_ONLY,
    val isDeleted: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "loyalty_transactions",
    indices = [Index(value = ["companyId", "partyId"], name = "index_loyalty_company_party")]
)
data class LoyaltyTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val companyId: Int = 0,
    val firmId: String = "",
    val serverId: String? = null,
    val partyId: Long = 0L,
    val partyName: String = "",
    val invoiceNo: String = "",
    val type: String = "EARN", // EARN | REDEEM | ADJUST
    val points: Double = 0.0,
    val monetaryValue: Double = 0.0,
    val balanceAfter: Double = 0.0,
    val isoDate: String = "",
    val notes: String = "",
    val version: Int = 1,
    val syncStatus: String = SyncEntityStatus.LOCAL_ONLY,
    val isDeleted: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "party_groups",
    indices = [
        Index(value = ["companyId", "normalizedName"], name = "index_pg_company_norm")
    ]
)
data class PartyGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val companyId: Int = 0,
    val firmId: String = "",
    val serverId: String? = null,
    val name: String = "",
    val normalizedName: String = "",
    val isActive: Boolean = true,
    val isDeleted: Boolean = false,
    val version: Int = 1,
    val syncStatus: String = SyncEntityStatus.LOCAL_ONLY,
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "contra_vouchers",
    indices = [Index(value = ["companyId", "isoDate"], name = "index_contra_company_date")]
)
data class ContraVoucherEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val companyId: Int = 0,
    val firmId: String = "",
    val serverId: String? = null,
    val localTempRef: String? = null,
    val voucherNo: String = "",
    val isoDate: String = "",
    val fromAccount: String = "Cash Account",
    val toAccount: String = "Bank Account",
    val amount: Double = 0.0,
    val narration: String = "",
    val version: Int = 1,
    val syncStatus: String = SyncEntityStatus.LOCAL_ONLY,
    val isDeleted: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "manual_journal_vouchers",
    indices = [Index(value = ["companyId", "isoDate"], name = "index_mjournal_company_date")]
)
data class ManualJournalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val companyId: Int = 0,
    val firmId: String = "",
    val serverId: String? = null,
    val localTempRef: String? = null,
    val voucherNo: String = "",
    val isoDate: String = "",
    val narration: String = "",
    val linesJson: String = "[]",
    val totalDebit: Double = 0.0,
    val totalCredit: Double = 0.0,
    val version: Int = 1,
    val syncStatus: String = SyncEntityStatus.LOCAL_ONLY,
    val isDeleted: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "expenses",
    indices = [Index(value = ["companyId", "isoDate"], name = "index_expenses_company_date")]
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val companyId: Int = 0,
    val firmId: String = "",
    val serverId: String? = null,
    val localTempRef: String? = null,
    val voucherNo: String = "",
    val isoDate: String = "",
    val category: String = "General Expense",
    val partyName: String = "",
    val amount: Double = 0.0,
    val gstRate: Double = 0.0,
    val gstAmount: Double = 0.0,
    val paymentMode: String = "CASH",
    val bankAccountId: String = "",
    val notes: String = "",
    val version: Int = 1,
    val syncStatus: String = SyncEntityStatus.LOCAL_ONLY,
    val isDeleted: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "incomes",
    indices = [Index(value = ["companyId", "isoDate"], name = "index_incomes_company_date")]
)
data class IncomeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val companyId: Int = 0,
    val firmId: String = "",
    val serverId: String? = null,
    val localTempRef: String? = null,
    val voucherNo: String = "",
    val isoDate: String = "",
    val category: String = "Other Income",
    val partyName: String = "",
    val amount: Double = 0.0,
    val gstRate: Double = 0.0,
    val gstAmount: Double = 0.0,
    val paymentMode: String = "CASH",
    val bankAccountId: String = "",
    val notes: String = "",
    val version: Int = 1,
    val syncStatus: String = SyncEntityStatus.LOCAL_ONLY,
    val isDeleted: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "bank_accounts",
    indices = [Index(value = ["companyId"], name = "index_bank_accounts_company")]
)
data class BankAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val companyId: Int = 0,
    val firmId: String = "",
    val serverId: String? = null,
    val accountHolderName: String = "",
    val bankName: String = "",
    val accountType: String = "Current Account",
    val accountNumber: String = "",
    val ifscCode: String = "",
    val branchName: String = "",
    val openingBalance: Double = 0.0,
    val asOfDate: String = "",
    val upiId: String = "",
    val isPrimary: Boolean = false,
    val isActive: Boolean = true,
    val version: Int = 1,
    val syncStatus: String = SyncEntityStatus.LOCAL_ONLY,
    val isDeleted: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "offline_outbox",
    indices = [
        Index(value = ["operationId"], unique = true, name = "index_offline_outbox_opId"),
        Index(value = ["idempotencyKey"], unique = true, name = "index_offline_outbox_idemp"),
        Index(value = ["firmId", "status"], name = "index_offline_outbox_firm_status")
    ]
)
data class OfflineOutboxEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val operationId: String,
    val idempotencyKey: String,
    val firmId: String,
    val entityType: String,
    val localEntityId: Long = 0L,
    val serverEntityId: String? = null,
    val localTempRef: String? = null,
    val operationType: String, // CREATE, UPDATE, DELETE, CANCEL
    val baseVersion: Int = 1,
    val payloadJson: String,
    val status: String = SyncEntityStatus.PENDING, // PENDING, SYNCING, SYNCED, FAILED, CONFLICT
    val attemptCount: Int = 0,
    val lastError: String? = null,
    val officialDocNo: String? = null,
    val serverSequence: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(tableName = "sync_cursors")
data class SyncCursorEntity(
    @PrimaryKey val firmId: String,
    val lastConfirmedCursor: Long = 0L,
    val lastSyncedAt: Long = 0L,
    val lastBootstrapAt: Long = 0L
)

@Immutable
@Entity(
    tableName = "sync_origin_cursors",
    primaryKeys = ["firmId", "targetOrigin"]
)
data class SyncOriginCursorEntity(
    val firmId: String,
    val targetOrigin: String = "LAN", // "LAN" or "CLOUD"
    val lastConfirmedCursor: Long = 0L,
    val lastSyncedAt: Long = 0L,
    val lastBootstrapAt: Long = 0L
)

@Immutable
@Entity(tableName = "sync_conflicts")
data class SyncConflictEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val operationId: String,
    val firmId: String,
    val entityType: String,
    val localEntityId: Long = 0L,
    val serverEntityId: String? = null,
    val localTempRef: String? = null,
    val errorCode: String,
    val message: String,
    val localPayloadJson: String,
    val serverRecordJson: String = "{}",
    val status: String = "OPEN", // OPEN, RESOLVED_SERVER, RESOLVED_RETRY
    val createdAt: Long = System.currentTimeMillis()
)

@Immutable
data class EWayBillMeta(
    val docType: String = "INV - Tax Invoice",
    val docNumber: String = "",
    val fromPin: String = "713201",
    val toPin: String = "700001",
    val distanceKm: Int = 100,
    val transportMode: String = "Road",
    val vehicleNumber: String = "",
    val transporterId: String = "",
    val subSupplyType: String = "1 - Supply (Regular Sale)",
    val recipientGstin: String = "URP",
    val destinationPlace: String = "",
    val stateCode: String = "19",
    val vehicleType: String = "Regular",
    val taxableValue: Double = 0.0,
    val cgst: Double = 0.0,
    val sgst: Double = 0.0,
    val igst: Double = 0.0
) {
    fun encode(): String = listOf(
        docType.replace("|", " "),
        docNumber.replace("|", " "),
        fromPin.replace("|", ""),
        toPin.replace("|", ""),
        distanceKm.toString(),
        transportMode.replace("|", " "),
        vehicleNumber.replace("|", " "),
        transporterId.replace("|", " "),
        subSupplyType.replace("|", " "),
        recipientGstin.replace("|", " "),
        destinationPlace.replace("|", " "),
        stateCode.replace("|", ""),
        vehicleType.replace("|", " "),
        taxableValue.toString(),
        cgst.toString(),
        sgst.toString(),
        igst.toString()
    ).joinToString("|")

    companion object {
        fun decode(raw: String): EWayBillMeta {
            val parts = raw.split("|")
            return EWayBillMeta(
                docType = parts.getOrNull(0)?.ifBlank { "INV - Tax Invoice" } ?: "INV - Tax Invoice",
                docNumber = parts.getOrNull(1) ?: "",
                fromPin = parts.getOrNull(2)?.ifBlank { "713201" } ?: "713201",
                toPin = parts.getOrNull(3)?.ifBlank { "700001" } ?: "700001",
                distanceKm = parts.getOrNull(4)?.toIntOrNull() ?: 100,
                transportMode = parts.getOrNull(5)?.ifBlank { "Road" } ?: "Road",
                vehicleNumber = parts.getOrNull(6) ?: "",
                transporterId = parts.getOrNull(7) ?: "",
                subSupplyType = parts.getOrNull(8)?.ifBlank { "1 - Supply (Regular Sale)" } ?: "1 - Supply (Regular Sale)",
                recipientGstin = parts.getOrNull(9)?.ifBlank { "URP" } ?: "URP",
                destinationPlace = parts.getOrNull(10) ?: "",
                stateCode = parts.getOrNull(11)?.ifBlank { "19" } ?: "19",
                vehicleType = parts.getOrNull(12)?.ifBlank { "Regular" } ?: "Regular",
                taxableValue = parts.getOrNull(13)?.toDoubleOrNull() ?: 0.0,
                cgst = parts.getOrNull(14)?.toDoubleOrNull() ?: 0.0,
                sgst = parts.getOrNull(15)?.toDoubleOrNull() ?: 0.0,
                igst = parts.getOrNull(16)?.toDoubleOrNull() ?: 0.0
            )
        }
    }
}

@Immutable
data class LoyaltyTransaction(
    val id: Long,
    val partyId: Long,
    val partyName: String,
    val type: String, // "ACCRUAL", "REDEMPTION", "BONUS", "MANUAL_CREDIT"
    val title: String,
    val pointsDelta: Int,
    val balanceAfter: Int,
    val referenceNote: String,
    val dateLabel: String,
    val statusLabel: String
)

@Immutable
data class LoyaltyCustomerAccount(
    val partyId: Long,
    val partyName: String,
    val area: String,
    val partyGroup: String,
    val phone: String,
    val gstin: String,
    val accountCode: String,
    val tier: String,
    val isActive: Boolean = true,
    val autoApplyCheckout: Boolean = true,
    val earnedPoints: Int = 0,
    val redeemedPoints: Int = 0,
    val expiringSoonPoints: Int = 0,
    val lastBillDate: String = "2026-11-28",
    val lastBillRef: String = "Inv #INV-26-27-104",
    val transactions: List<LoyaltyTransaction> = emptyList()
) {
    val availablePoints: Int get() = (earnedPoints - redeemedPoints).coerceAtLeast(0)
}

@Immutable
@Entity(
    tableName = "settings_entries",
    indices = [
        Index(value = ["settingId", "scope", "scopeKey"], unique = true, name = "index_settings_entries_unique"),
        Index(value = ["firmId", "scope", "category"], name = "index_settings_entries_firm_scope")
    ]
)
data class SettingEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val settingId: String,
    val settingKey: String,
    val category: String,
    val scope: String, // GLOBAL | FIRM | FINANCIAL_YEAR | USER | DEVICE
    val scopeKey: String, // e.g. "global", "<firmKey>", "<firmKey>:<fy>", "<firmKey>:<userId>", "<deviceUuid>"
    val firmId: String = "",
    val financialYear: String = "",
    val userId: String = "",
    val deviceId: String = "",
    val valueJson: String,
    val dataType: String = "string",
    val version: Int = 1,
    val schemaVersion: Int = 1,
    val syncPolicy: String = "SYNC_BIDIRECTIONAL",
    val syncStatus: String = SyncEntityStatus.LOCAL_ONLY,
    val updatedByUserId: String = "",
    val updatedByDeviceId: String = "",
    val changeId: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "settings_audit_history",
    indices = [
        Index(value = ["firmId", "settingId", "createdAt"], name = "index_settings_audit_firm")
    ]
)
data class SettingAuditHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val serverHistoryId: String? = null,
    val settingId: String,
    val scope: String,
    val scopeKey: String,
    val firmId: String = "",
    val previousValueJson: String? = null,
    val newValueJson: String,
    val previousVersion: Int? = null,
    val newVersion: Int = 1,
    val resolutionStatus: String = "APPLIED",
    val conflictPolicy: String = "REJECT_ON_STALE_REVISION",
    val changedByUserId: String = "",
    val changedByDeviceId: String = "",
    val changeId: String = "",
    val reason: String = "",
    val createdAt: Long = System.currentTimeMillis()
)



