package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GodownDao {
    // 1. Godowns
    @Query("SELECT * FROM godowns WHERE firmId = :firmId AND isDeleted = 0 ORDER BY isDefault DESC, code ASC, name ASC")
    fun observeGodownsForFirm(firmId: String): Flow<List<GodownEntity>>

    @Query("SELECT * FROM godowns WHERE firmId = :firmId AND isDeleted = 0 ORDER BY isDefault DESC, code ASC, name ASC")
    suspend fun getGodownsForFirm(firmId: String): List<GodownEntity>

    @Query("SELECT * FROM godowns WHERE id = :id AND firmId = :firmId AND isDeleted = 0 LIMIT 1")
    suspend fun getGodownById(id: String, firmId: String): GodownEntity?

    @Query("SELECT * FROM godowns WHERE firmId = :firmId AND code = :code AND isDeleted = 0 LIMIT 1")
    suspend fun getGodownByCode(firmId: String, code: String): GodownEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGodown(godown: GodownEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGodowns(godowns: List<GodownEntity>)

    @Query("UPDATE godowns SET isDefault = 0 WHERE firmId = :firmId AND id != :keepId")
    suspend fun clearDefaultGodownExcept(firmId: String, keepId: String)

    @Query("UPDATE godowns SET isDefaultPurchase = 0 WHERE firmId = :firmId AND id != :keepId")
    suspend fun clearDefaultPurchaseExcept(firmId: String, keepId: String)

    @Query("UPDATE godowns SET isDefaultSales = 0 WHERE firmId = :firmId AND id != :keepId")
    suspend fun clearDefaultSalesExcept(firmId: String, keepId: String)

    @Query("UPDATE godowns SET isActive = :active, version = version + 1, updatedAt = :updatedAt, syncStatus = :syncStatus WHERE id = :id AND firmId = :firmId")
    suspend fun setGodownActive(id: String, firmId: String, active: Boolean, updatedAt: Long, syncStatus: String)

    @Query("UPDATE godowns SET isDeleted = 1, version = version + 1, updatedAt = :updatedAt, syncStatus = :syncStatus WHERE id = :id AND firmId = :firmId")
    suspend fun softDeleteGodown(id: String, firmId: String, updatedAt: Long, syncStatus: String)

    // 2. Godown User Access
    @Query("SELECT * FROM godown_users WHERE firmId = :firmId AND isDeleted = 0")
    fun observeGodownUsers(firmId: String): Flow<List<GodownUserEntity>>

    @Query("SELECT * FROM godown_users WHERE firmId = :firmId AND isDeleted = 0")
    suspend fun getGodownUsersForFirm(firmId: String): List<GodownUserEntity>

    @Query("SELECT * FROM godown_users WHERE firmId = :firmId AND godownId = :godownId AND isDeleted = 0")
    suspend fun getGodownUsersByGodown(firmId: String, godownId: String): List<GodownUserEntity>

    @Query("SELECT * FROM godown_users WHERE firmId = :firmId AND godownId = :godownId AND userId = :userId AND isDeleted = 0 LIMIT 1")
    suspend fun getGodownUserAccess(firmId: String, godownId: String, userId: String): GodownUserEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGodownUser(entry: GodownUserEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGodownUsers(entries: List<GodownUserEntity>)

    // 3. Product-Godown Stock
    @Query("SELECT * FROM product_godown_stock WHERE firmId = :firmId AND isDeleted = 0")
    fun observeGodownStockForFirm(firmId: String): Flow<List<ProductGodownStockEntity>>

    @Query("SELECT * FROM product_godown_stock WHERE firmId = :firmId AND isDeleted = 0")
    suspend fun getGodownStockForFirm(firmId: String): List<ProductGodownStockEntity>

    @Query("SELECT * FROM product_godown_stock WHERE firmId = :firmId AND (itemId = :itemId OR (:serverItemId != '' AND serverItemId = :serverItemId)) AND isDeleted = 0")
    suspend fun getGodownStockForItem(firmId: String, itemId: Long, serverItemId: String): List<ProductGodownStockEntity>

    @Query("SELECT * FROM product_godown_stock WHERE firmId = :firmId AND godownId = :godownId AND (itemId = :itemId OR (:serverItemId != '' AND serverItemId = :serverItemId)) AND isDeleted = 0 LIMIT 1")
    suspend fun getBalanceRow(firmId: String, godownId: String, itemId: Long, serverItemId: String): ProductGodownStockEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGodownStock(row: ProductGodownStockEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGodownStockList(rows: List<ProductGodownStockEntity>)

    @Query("SELECT COALESCE(SUM(onHandQty), 0.0) FROM product_godown_stock WHERE firmId = :firmId AND itemId = :itemId AND isDeleted = 0")
    suspend fun getConsolidatedOnHandForItem(firmId: String, itemId: Long): Double

    @Query("SELECT COUNT(*) FROM product_godown_stock WHERE firmId = :firmId AND godownId = :godownId AND isDeleted = 0 AND (ABS(onHandQty) > 0.0001 OR ABS(reservedQty) > 0.0001 OR ABS(damagedQty) > 0.0001 OR ABS(inTransitQty) > 0.0001)")
    suspend fun countNonZeroStockInGodown(firmId: String, godownId: String): Int

    // 4. Stock Transfers
    @Query("SELECT * FROM stock_transfers WHERE firmId = :firmId AND isDeleted = 0 ORDER BY createdAt DESC")
    fun observeTransfersForFirm(firmId: String): Flow<List<StockTransferEntity>>

    @Query("SELECT * FROM stock_transfers WHERE firmId = :firmId AND isDeleted = 0 ORDER BY createdAt DESC")
    suspend fun getTransfersForFirm(firmId: String): List<StockTransferEntity>

    @Query("SELECT * FROM stock_transfers WHERE id = :id AND firmId = :firmId AND isDeleted = 0 LIMIT 1")
    suspend fun getTransferById(id: String, firmId: String): StockTransferEntity?

    @Query("SELECT * FROM stock_transfer_items WHERE transferId = :transferId")
    suspend fun getTransferItems(transferId: String): List<StockTransferItemEntity>

    @Query("SELECT * FROM stock_transfer_items WHERE firmId = :firmId")
    fun observeAllTransferItemsForFirm(firmId: String): Flow<List<StockTransferItemEntity>>

    @Query("SELECT * FROM stock_transfer_items WHERE firmId = :firmId")
    suspend fun getAllTransferItemsForFirm(firmId: String): List<StockTransferItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransfer(transfer: StockTransferEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransferItems(items: List<StockTransferItemEntity>)

    @Query("DELETE FROM stock_transfer_items WHERE transferId = :transferId")
    suspend fun deleteTransferItems(transferId: String)

    // 5. Reservations, Adjustments, Reconciliations & Batches
    @Query("SELECT * FROM stock_reservations WHERE firmId = :firmId AND isDeleted = 0 ORDER BY createdAt DESC")
    fun observeReservationsForFirm(firmId: String): Flow<List<StockReservationEntity>>

    @Query("SELECT * FROM stock_reservations WHERE firmId = :firmId AND isDeleted = 0 ORDER BY createdAt DESC")
    suspend fun getReservationsForFirm(firmId: String): List<StockReservationEntity>

    @Query("SELECT * FROM stock_reservations WHERE id = :id AND firmId = :firmId AND isDeleted = 0 LIMIT 1")
    suspend fun getReservationById(id: String, firmId: String): StockReservationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReservation(entry: StockReservationEntity)

    @Query("SELECT * FROM stock_adjustments WHERE firmId = :firmId AND isDeleted = 0 ORDER BY createdAt DESC")
    fun observeAdjustmentsForFirm(firmId: String): Flow<List<StockAdjustmentRecordEntity>>

    @Query("SELECT * FROM stock_adjustments WHERE firmId = :firmId AND isDeleted = 0 ORDER BY createdAt DESC")
    suspend fun getAdjustmentsForFirm(firmId: String): List<StockAdjustmentRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdjustment(entry: StockAdjustmentRecordEntity)

    @Query("SELECT * FROM stock_reconciliations WHERE firmId = :firmId AND isDeleted = 0 ORDER BY createdAt DESC")
    fun observeReconciliationsForFirm(firmId: String): Flow<List<StockReconciliationEntity>>

    @Query("SELECT * FROM stock_reconciliations WHERE firmId = :firmId AND isDeleted = 0 ORDER BY createdAt DESC")
    suspend fun getReconciliationsForFirm(firmId: String): List<StockReconciliationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReconciliation(entry: StockReconciliationEntity)

    @Query("SELECT * FROM stock_batches WHERE firmId = :firmId AND isDeleted = 0")
    fun observeBatchesForFirm(firmId: String): Flow<List<StockBatchEntity>>

    @Query("SELECT * FROM stock_batches WHERE firmId = :firmId AND isDeleted = 0")
    suspend fun getBatchesForFirm(firmId: String): List<StockBatchEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBatch(entry: StockBatchEntity)

    // Reference check counts for safe deletion
    @Query("SELECT COUNT(*) FROM stock_movements WHERE firmId = :firmId AND godownId = :godownId AND isDeleted = 0")
    suspend fun countMovementsForGodown(firmId: String, godownId: String): Int

    @Query("SELECT COUNT(*) FROM stock_transfers WHERE firmId = :firmId AND (fromGodownId = :godownId OR toGodownId = :godownId) AND isDeleted = 0")
    suspend fun countTransfersForGodown(firmId: String, godownId: String): Int

    @Query("SELECT COUNT(*) FROM stock_transfers WHERE firmId = :firmId AND (fromGodownId = :godownId OR toGodownId = :godownId) AND isDeleted = 0 AND UPPER(status) NOT IN ('COMPLETED', 'CANCELLED', 'REJECTED')")
    suspend fun countPendingTransfersForGodown(firmId: String, godownId: String): Int

    @Query("SELECT COUNT(*) FROM product_godown_stock WHERE firmId = :firmId AND godownId = :godownId AND isDeleted = 0 AND (ABS(reservedQty) > 0.0001 OR ABS(inTransitQty) > 0.0001)")
    suspend fun countPendingStockForGodown(firmId: String, godownId: String): Int

    @Query("SELECT COUNT(*) FROM vouchers WHERE firmId = :firmId AND godownId = :godownId AND isDeleted = 0")
    suspend fun countVouchersForGodown(firmId: String, godownId: String): Int

    @Query("SELECT COUNT(*) FROM stock_movements WHERE firmId = :firmId AND sourceDocumentType = :docType AND sourceDocumentId = :docId AND transactionType = :txType AND isDeleted = 0")
    suspend fun countSpecificTransferMovement(firmId: String, docType: String, docId: Long, txType: String): Int

    @Query("SELECT * FROM stock_items WHERE firmId = :firmId AND isDeleted = 0 ORDER BY name ASC")
    suspend fun getStockItemsForFirm(firmId: String): List<StockItemEntity>

    @Query("SELECT * FROM stock_items WHERE companyId = :companyId AND isDeleted = 0 ORDER BY name ASC")
    suspend fun getStockItemsForCompany(companyId: Int): List<StockItemEntity>

    @Query("SELECT * FROM vouchers WHERE firmId = :firmId AND isDeleted = 0")
    suspend fun getVouchersForFirm(firmId: String): List<VoucherEntity>

    @Query("SELECT * FROM voucher_line_items WHERE firmId = :firmId")
    suspend fun getVoucherLineItemsForFirm(firmId: String): List<VoucherLineItemEntity>

    @Query("SELECT * FROM stock_movements WHERE firmId = :firmId AND isDeleted = 0 ORDER BY createdAt DESC")
    suspend fun getStockMovementsForFirm(firmId: String): List<StockMovementEntity>
}
