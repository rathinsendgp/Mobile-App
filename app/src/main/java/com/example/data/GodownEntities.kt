package com.example.data

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Immutable
@Entity(
    tableName = "godowns",
    indices = [
        Index(value = ["firmId", "isDeleted", "isActive"], name = "index_godowns_firm"),
        Index(value = ["firmId", "code"], name = "index_godowns_code")
    ]
)
data class GodownEntity(
    @PrimaryKey val id: String,
    val firmId: String,
    val companyId: Int = 0,
    val code: String,
    val name: String,
    val type: String = "MAIN", // MAIN | SECONDARY_HUB | RETAIL_FLOOR | BRANCH
    val address: String = "",
    val contactPerson: String = "",
    val mobile: String = "",
    val isDefault: Boolean = false,
    val isDefaultPurchase: Boolean = false,
    val isDefaultSales: Boolean = false,
    val isActive: Boolean = true,
    val isDeleted: Boolean = false,
    val version: Int = 1,
    val syncStatus: String = SyncEntityStatus.LOCAL_ONLY,
    val localTempRef: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "godown_users",
    indices = [Index(value = ["firmId", "godownId", "userId"], unique = true, name = "index_godown_users_unique")]
)
data class GodownUserEntity(
    @PrimaryKey val id: String,
    val firmId: String,
    val godownId: String,
    val userId: String,
    val canView: Boolean = true,
    val canPurchase: Boolean = true,
    val canSale: Boolean = true,
    val canTransferOut: Boolean = true,
    val canTransferIn: Boolean = true,
    val canAdjust: Boolean = true,
    val canApproveTransfer: Boolean = false,
    val isDeleted: Boolean = false,
    val version: Int = 1,
    val syncStatus: String = SyncEntityStatus.LOCAL_ONLY,
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "product_godown_stock",
    indices = [
        Index(value = ["firmId", "itemId", "godownId"], unique = true, name = "index_pgs_unique"),
        Index(value = ["firmId", "godownId"], name = "index_pgs_godown")
    ]
)
data class ProductGodownStockEntity(
    @PrimaryKey val id: String,
    val firmId: String,
    val companyId: Int = 0,
    val itemId: Long = 0L,
    val serverItemId: String = "",
    val godownId: String,
    val openingQty: Double = 0.0,
    val purchaseInQty: Double = 0.0,
    val purchaseReturnOutQty: Double = 0.0,
    val salesOutQty: Double = 0.0,
    val salesReturnInQty: Double = 0.0,
    val transferInQty: Double = 0.0,
    val transferOutQty: Double = 0.0,
    val adjustmentQty: Double = 0.0,
    val onHandQty: Double = 0.0,
    val reservedQty: Double = 0.0,
    val damagedQty: Double = 0.0,
    val inTransitQty: Double = 0.0,
    val minStockAlert: Double = 0.0,
    val reorderLevel: Double = 0.0,
    val lastReconciledAt: String = "",
    val isDeleted: Boolean = false,
    val version: Int = 1,
    val syncStatus: String = SyncEntityStatus.LOCAL_ONLY,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val availableQty: Double get() = onHandQty - reservedQty
}

@Immutable
@Entity(
    tableName = "stock_transfers",
    indices = [Index(value = ["firmId", "isDeleted", "transferDate"], name = "index_transfers_firm")]
)
data class StockTransferEntity(
    @PrimaryKey val id: String,
    val firmId: String,
    val companyId: Int = 0,
    val transferNumber: String,
    val transferDate: String,
    val fromGodownId: String,
    val toGodownId: String,
    val status: String = "DRAFT", // DRAFT | PENDING_APPROVAL | APPROVED | DISPATCHED | IN_TRANSIT | PARTIALLY_RECEIVED | RECEIVED | COMPLETED | REJECTED | CANCELLED
    val remarks: String = "",
    val rejectionReason: String = "",
    val createdBy: String = "",
    val approvedBy: String = "",
    val approvedAt: String = "",
    val dispatchedBy: String = "",
    val dispatchedAt: String = "",
    val receivedBy: String = "",
    val receivedAt: String = "",
    val completedAt: String = "",
    val cancelledBy: String = "",
    val cancelledAt: String = "",
    val auditTrailJson: String = "[]",
    val financialYear: String = "2026-2027",
    val isDeleted: Boolean = false,
    val version: Int = 1,
    val syncStatus: String = SyncEntityStatus.LOCAL_ONLY,
    val localTempRef: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "stock_transfer_items",
    indices = [Index(value = ["transferId", "serverItemId"], name = "index_sti_transfer")]
)
data class StockTransferItemEntity(
    @PrimaryKey val id: String,
    val transferId: String,
    val firmId: String,
    val itemId: Long = 0L,
    val serverItemId: String = "",
    val itemName: String = "",
    val itemCode: String = "",
    val barcode: String = "",
    val unit: String = "PCS",
    val transferQty: Double = 0.0,
    val dispatchedQty: Double = 0.0,
    val receivedQty: Double = 0.0,
    val damagedQty: Double = 0.0,
    val inTransitQty: Double = 0.0,
    val unitCost: Double = 0.0,
    val batchNumber: String = "",
    val serialNumbersJson: String = "[]",
    val remarks: String = ""
)

@Immutable
@Entity(
    tableName = "stock_reservations",
    indices = [Index(value = ["firmId", "godownId", "status"], name = "index_reservations_firm")]
)
data class StockReservationEntity(
    @PrimaryKey val id: String,
    val firmId: String,
    val companyId: Int = 0,
    val itemId: Long = 0L,
    val serverItemId: String = "",
    val godownId: String,
    val referenceType: String = "MANUAL",
    val referenceId: String = "",
    val referenceNumber: String = "",
    val qty: Double = 0.0,
    val fulfilledQty: Double = 0.0,
    val status: String = "ACTIVE", // ACTIVE | FULFILLED | RELEASED | CANCELLED
    val expiresAt: String = "",
    val remarks: String = "",
    val createdBy: String = "",
    val isDeleted: Boolean = false,
    val version: Int = 1,
    val syncStatus: String = SyncEntityStatus.LOCAL_ONLY,
    val localTempRef: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "stock_adjustments",
    indices = [Index(value = ["firmId", "godownId", "adjustmentDate"], name = "index_stock_adj_firm")]
)
data class StockAdjustmentRecordEntity(
    @PrimaryKey val id: String,
    val firmId: String,
    val companyId: Int = 0,
    val itemId: Long = 0L,
    val serverItemId: String = "",
    val godownId: String,
    val adjustmentType: String, // INCREASE | DECREASE | DAMAGED | DAMAGE_WRITE_OFF | DAMAGE_RECOVER | OPENING_IMPORT | RECONCILIATION
    val quantity: Double = 0.0,
    val unitCost: Double = 0.0,
    val reason: String = "",
    val remarks: String = "",
    val batchNumber: String = "",
    val referenceId: String = "",
    val adjustmentDate: String = "",
    val createdBy: String = "",
    val isDeleted: Boolean = false,
    val version: Int = 1,
    val syncStatus: String = SyncEntityStatus.LOCAL_ONLY,
    val localTempRef: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "stock_reconciliations",
    indices = [Index(value = ["firmId", "godownId", "reconciliationDate"], name = "index_reconcil_firm")]
)
data class StockReconciliationEntity(
    @PrimaryKey val id: String,
    val firmId: String,
    val companyId: Int = 0,
    val godownId: String,
    val reconciliationNumber: String,
    val reconciliationDate: String,
    val status: String = "POSTED",
    val itemsJson: String = "[]",
    val totalVarianceQty: Double = 0.0,
    val totalVarianceValue: Double = 0.0,
    val remarks: String = "",
    val createdBy: String = "",
    val isDeleted: Boolean = false,
    val version: Int = 1,
    val syncStatus: String = SyncEntityStatus.LOCAL_ONLY,
    val localTempRef: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "stock_batches",
    indices = [Index(value = ["firmId", "godownId", "batchNumber"], name = "index_stock_batches_firm")]
)
data class StockBatchEntity(
    @PrimaryKey val id: String,
    val firmId: String,
    val companyId: Int = 0,
    val itemId: Long = 0L,
    val serverItemId: String = "",
    val godownId: String,
    val batchNumber: String = "",
    val mfgDate: String = "",
    val expDate: String = "",
    val qty: Double = 0.0,
    val unitCost: Double = 0.0,
    val purchaseBillId: String = "",
    val isDeleted: Boolean = false,
    val version: Int = 1,
    val updatedAt: Long = System.currentTimeMillis()
)

@Immutable
data class GodownAllocationEntry(
    val godownId: String,
    val godownName: String = "",
    val godownCode: String = "",
    val qty: Double = 0.0,
    val orderedQty: Double = 0.0,
    val receivedQty: Double = 0.0
)

@Immutable
data class SmartLocatorGodownRow(
    val godownId: String,
    val godownCode: String,
    val godownName: String,
    val godownType: String,
    val onHandQty: Double,
    val reservedQty: Double,
    val availableQty: Double,
    val damagedQty: Double,
    val inTransitQty: Double,
    val minStockAlert: Double,
    val reorderLevel: Double
)

@Immutable
data class SmartStockLocatorResult(
    val item: StockItemEntity,
    val totalOnHand: Double,
    val totalReserved: Double,
    val totalAvailable: Double,
    val totalDamaged: Double,
    val totalInTransit: Double,
    val godownBreakdown: List<SmartLocatorGodownRow>
)
