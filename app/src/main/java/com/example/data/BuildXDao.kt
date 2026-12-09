package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BuildXDao {
    // ------------------------------------------------------------------------
    // PARTIES
    // ------------------------------------------------------------------------
    @Query("SELECT * FROM parties WHERE isDeleted = 0 ORDER BY id ASC")
    fun observeParties(): Flow<List<PartyEntity>>

    @Query("SELECT * FROM parties WHERE companyId = :companyId AND isDeleted = 0 ORDER BY id ASC")
    fun observePartiesByCompany(companyId: Int): Flow<List<PartyEntity>>

    @Query("SELECT COUNT(*) FROM parties WHERE isDeleted = 0")
    suspend fun countParties(): Int

    @Query("SELECT * FROM parties WHERE id = :id LIMIT 1")
    suspend fun getPartyById(id: Long): PartyEntity?

    @Query("SELECT * FROM parties WHERE serverId = :serverId AND firmId = :firmId LIMIT 1")
    suspend fun getPartyByServerId(firmId: String, serverId: String): PartyEntity?

    @Query("SELECT * FROM parties WHERE LOWER(name) = LOWER(:name) AND companyId = :companyId AND isDeleted = 0 LIMIT 1")
    suspend fun getPartyByName(companyId: Int, name: String): PartyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertParty(party: PartyEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertParties(parties: List<PartyEntity>)

    @Update
    suspend fun updateParty(party: PartyEntity)

    @Delete
    suspend fun deleteParty(party: PartyEntity)

    @Query("UPDATE parties SET isDeleted = 1, syncStatus = :syncStatus, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteParty(id: Long, syncStatus: String = SyncEntityStatus.PENDING, now: Long = System.currentTimeMillis())

    @Query("DELETE FROM parties WHERE companyId = :companyId AND syncStatus = 'SYNCED'")
    suspend fun clearSyncedPartiesForCompany(companyId: Int)

    // ------------------------------------------------------------------------
    // VOUCHERS
    // ------------------------------------------------------------------------
    @Query("SELECT * FROM vouchers WHERE isDeleted = 0 ORDER BY createdAt DESC, id DESC")
    fun observeVouchers(): Flow<List<VoucherEntity>>

    @Query("SELECT * FROM vouchers WHERE companyId = :companyId AND isDeleted = 0 ORDER BY createdAt DESC, id DESC")
    fun observeVouchersByCompany(companyId: Int): Flow<List<VoucherEntity>>

    @Query("SELECT COUNT(*) FROM vouchers WHERE isDeleted = 0")
    suspend fun countVouchers(): Int

    @Query("SELECT COUNT(*) FROM vouchers WHERE voucherType = :type AND isDeleted = 0")
    suspend fun countVouchersByType(type: String): Int

    @Query(
        """
        SELECT COUNT(*) FROM vouchers
        WHERE companyId = :companyId
          AND isDeleted = 0
          AND UPPER(COALESCE(status, 'POSTED')) NOT IN ('CANCELLED', 'VOID', 'DELETED')
          AND (
            (partyId > 0 AND partyId = :partyId)
            OR LOWER(TRIM(partyName)) = LOWER(TRIM(:partyName))
          )
        """
    )
    suspend fun countActiveVouchersForParty(companyId: Int, partyId: Long, partyName: String): Int

    @Query("SELECT * FROM vouchers WHERE id = :id LIMIT 1")
    suspend fun getVoucherById(id: Long): VoucherEntity?

    @Query("SELECT * FROM vouchers WHERE serverId = :serverId AND firmId = :firmId LIMIT 1")
    suspend fun getVoucherByServerId(firmId: String, serverId: String): VoucherEntity?

    @Query("SELECT * FROM vouchers WHERE localTempRef = :tempRef LIMIT 1")
    suspend fun getVoucherByTempRef(tempRef: String): VoucherEntity?

    @Query("SELECT * FROM vouchers WHERE companyId = :companyId AND localTempRef = :tempRef LIMIT 1")
    suspend fun getVoucherByTempRefForCompany(companyId: Int, tempRef: String): VoucherEntity?

    @Query("SELECT * FROM vouchers WHERE (firmId = :firmId OR companyId = :companyId) AND localTempRef = :tempRef LIMIT 1")
    suspend fun getVoucherByTempRefForFirm(firmId: String, companyId: Int, tempRef: String): VoucherEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVoucher(voucher: VoucherEntity): Long

    @Update
    suspend fun updateVoucher(voucher: VoucherEntity)

    @Delete
    suspend fun deleteVoucher(voucher: VoucherEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVouchers(vouchers: List<VoucherEntity>)

    @Query("DELETE FROM vouchers WHERE companyId = :companyId AND syncStatus = 'SYNCED'")
    suspend fun clearSyncedVouchersForCompany(companyId: Int)

    // ------------------------------------------------------------------------
    // STOCK ITEMS
    // ------------------------------------------------------------------------
    @Query("SELECT * FROM stock_items WHERE isDeleted = 0 ORDER BY id ASC")
    fun observeStockItems(): Flow<List<StockItemEntity>>

    @Query("SELECT * FROM stock_items WHERE companyId = :companyId AND isDeleted = 0 ORDER BY id ASC")
    fun observeStockItemsByCompany(companyId: Int): Flow<List<StockItemEntity>>

    @Query("SELECT name FROM stock_items WHERE isDeleted = 0")
    suspend fun getAllStockItemNames(): List<String>

    @Query("SELECT COUNT(*) FROM stock_items WHERE isDeleted = 0")
    suspend fun countStockItems(): Int

    @Query("SELECT * FROM stock_items WHERE id = :id LIMIT 1")
    suspend fun getStockItemById(id: Long): StockItemEntity?

    @Query("SELECT * FROM stock_items WHERE serverId = :serverId AND firmId = :firmId LIMIT 1")
    suspend fun getStockItemByServerId(firmId: String, serverId: String): StockItemEntity?

    @Query("SELECT * FROM stock_items WHERE LOWER(name) = LOWER(:name) AND companyId = :companyId AND isDeleted = 0 LIMIT 1")
    suspend fun getStockItemByName(companyId: Int, name: String): StockItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockItem(item: StockItemEntity): Long

    @Update
    suspend fun updateStockItem(item: StockItemEntity)

    @Delete
    suspend fun deleteStockItem(item: StockItemEntity)

    @Query(
        """
        SELECT COUNT(DISTINCT v.id)
        FROM voucher_line_items vli
        INNER JOIN vouchers v ON v.id = vli.voucherId
        WHERE v.companyId = :companyId
          AND v.voucherType = :voucherType
          AND v.isDeleted = 0
          AND UPPER(v.status) NOT IN ('CANCELLED', 'DELETED')
          AND (vli.itemId = :itemId OR LOWER(TRIM(vli.itemName)) = LOWER(TRIM(:itemName)))
        """
    )
    suspend fun countActiveVouchersForStockItemByType(
        companyId: Int,
        voucherType: String,
        itemId: Long,
        itemName: String
    ): Int

    @Query(
        """
        SELECT COALESCE(SUM(CASE WHEN UPPER(movementType) = 'OUT' THEN -ABS(quantity) ELSE ABS(quantity) END), 0.0)
        FROM stock_movements
        WHERE companyId = :companyId
          AND itemId = :itemId
          AND isDeleted = 0
          AND UPPER(sourceDocumentType) IN ('ADJUSTMENT', 'STOCK_ADJUSTMENT', 'MANUAL_ADJUSTMENT')
        """
    )
    suspend fun getActiveManualAdjustmentNetQty(companyId: Int, itemId: Long): Double

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockItems(items: List<StockItemEntity>)

    @Query("DELETE FROM stock_items WHERE companyId = :companyId AND syncStatus = 'SYNCED'")
    suspend fun clearSyncedStockItemsForCompany(companyId: Int)

    // ------------------------------------------------------------------------
    // FIRMS CACHE
    // ------------------------------------------------------------------------
    @Query("SELECT * FROM firms_cache ORDER BY localCompanyId ASC")
    fun observeCachedFirms(): Flow<List<FirmCacheEntity>>

    @Query("SELECT * FROM firms_cache ORDER BY localCompanyId ASC")
    suspend fun getCachedFirms(): List<FirmCacheEntity>

    @Query("SELECT * FROM firms_cache WHERE firmId = :firmId LIMIT 1")
    suspend fun getFirmById(firmId: String): FirmCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFirms(firms: List<FirmCacheEntity>)

    // ------------------------------------------------------------------------
    // PERSISTENT OFFLINE OUTBOX (Never deleted before Host confirmation)
    // ------------------------------------------------------------------------
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertOutboxOperation(op: OfflineOutboxEntity): Long

    @Query("SELECT * FROM offline_outbox WHERE firmId = :firmId AND status IN ('PENDING', 'FAILED') ORDER BY createdAt ASC, id ASC")
    suspend fun getPendingOutboxForFirm(firmId: String): List<OfflineOutboxEntity>

    @Query("SELECT * FROM offline_outbox WHERE status IN ('PENDING', 'FAILED') ORDER BY createdAt ASC, id ASC")
    suspend fun getAllPendingOutbox(): List<OfflineOutboxEntity>

    @Query("SELECT * FROM offline_outbox ORDER BY createdAt DESC LIMIT 100")
    fun observeRecentOutbox(): Flow<List<OfflineOutboxEntity>>

    @Query("SELECT COUNT(*) FROM offline_outbox WHERE firmId = :firmId AND status IN ('PENDING', 'SYNCING', 'FAILED')")
    fun observePendingCount(firmId: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM offline_outbox WHERE firmId = :firmId AND status IN ('FAILED', 'REJECTED')")
    fun observeFailedCount(firmId: String): Flow<Int>

    @Query("SELECT * FROM offline_outbox WHERE firmId = :firmId AND status IN ('FAILED', 'REJECTED') ORDER BY createdAt ASC, id ASC")
    suspend fun getFailedOrRejectedOutboxForFirm(firmId: String): List<OfflineOutboxEntity>

    @Query("UPDATE offline_outbox SET status = 'PENDING', updatedAt = :now WHERE status = 'SYNCING'")
    suspend fun recoverStuckSyncingOperations(now: Long = System.currentTimeMillis())

    @Query("UPDATE offline_outbox SET status = :status, attemptCount = attemptCount + 1, updatedAt = :now WHERE id = :id")
    suspend fun markOutboxSyncing(id: Long, status: String = SyncEntityStatus.SYNCING, now: Long = System.currentTimeMillis())

    @Query(
        """
        UPDATE offline_outbox
        SET status = 'SYNCED', serverEntityId = :serverEntityId, officialDocNo = :officialDocNo,
            serverSequence = :serverSequence, lastError = NULL, updatedAt = :now
        WHERE id = :id
        """
    )
    suspend fun markOutboxConfirmed(
        id: Long,
        serverEntityId: String?,
        officialDocNo: String?,
        serverSequence: Long?,
        now: Long = System.currentTimeMillis()
    )

    @Query("UPDATE offline_outbox SET status = :status, lastError = :error, updatedAt = :now WHERE id = :id")
    suspend fun markOutboxError(
        id: Long,
        status: String,
        error: String?,
        now: Long = System.currentTimeMillis()
    )

    // ------------------------------------------------------------------------
    // SYNC CURSORS & CONFLICTS
    // ------------------------------------------------------------------------
    @Query("SELECT * FROM sync_cursors WHERE firmId = :firmId LIMIT 1")
    suspend fun getSyncCursor(firmId: String): SyncCursorEntity?

    @Query("SELECT * FROM sync_cursors WHERE firmId = :firmId LIMIT 1")
    fun observeSyncCursor(firmId: String): Flow<SyncCursorEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSyncCursor(cursor: SyncCursorEntity)

    @Query("SELECT * FROM sync_origin_cursors WHERE firmId = :firmId AND targetOrigin = :origin LIMIT 1")
    suspend fun getSyncOriginCursor(firmId: String, origin: String): SyncOriginCursorEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSyncOriginCursor(cursor: SyncOriginCursorEntity)

    @Query("DELETE FROM sync_origin_cursors WHERE firmId = :firmKey")
    suspend fun deleteSyncOriginCursorsForFirm(firmKey: String)

    @Query("DELETE FROM sync_origin_cursors")
    suspend fun clearAllSyncOriginCursors()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSyncConflict(conflict: SyncConflictEntity): Long

    @Query("SELECT * FROM sync_conflicts WHERE firmId = :firmId AND status = 'OPEN' ORDER BY createdAt DESC")
    fun observeOpenConflicts(firmId: String): Flow<List<SyncConflictEntity>>

    @Query("SELECT * FROM sync_conflicts WHERE status = 'OPEN' ORDER BY createdAt DESC")
    suspend fun getAllOpenConflicts(): List<SyncConflictEntity>

    @Query("SELECT * FROM sync_conflicts WHERE firmId = :firmId AND status = 'OPEN' ORDER BY createdAt DESC")
    suspend fun getOpenConflictsForFirm(firmId: String): List<SyncConflictEntity>

    @Query("UPDATE sync_conflicts SET status = :status WHERE id = :id")
    suspend fun updateConflictStatus(id: Long, status: String)

    @Query("DELETE FROM offline_outbox WHERE id = :id")
    suspend fun deleteOutboxOperation(id: Long)

    @Query("UPDATE offline_outbox SET payloadJson = :payloadJson, updatedAt = :now WHERE id = :id")
    suspend fun updateOutboxPayload(id: Long, payloadJson: String, now: Long = System.currentTimeMillis())

    @Query(
        """
        SELECT * FROM offline_outbox
        WHERE firmId = :firmId AND entityType = :entityType AND localEntityId = :localEntityId
          AND operationType = 'CREATE' AND status IN ('PENDING', 'FAILED')
        ORDER BY id DESC LIMIT 1
        """
    )
    suspend fun getPendingCreateOutboxForLocalEntity(
        firmId: String,
        entityType: String,
        localEntityId: Long
    ): OfflineOutboxEntity?

    @Query(
        """
        SELECT * FROM offline_outbox
        WHERE firmId = :firmId AND entityType = :entityType AND localEntityId = :localEntityId
          AND operationType = 'UPDATE' AND status IN ('PENDING', 'FAILED')
        ORDER BY id DESC LIMIT 1
        """
    )
    suspend fun getPendingUpdateOutboxForLocalEntity(
        firmId: String,
        entityType: String,
        localEntityId: Long
    ): OfflineOutboxEntity?

    @Query(
        """
        DELETE FROM offline_outbox
        WHERE firmId = :firmId AND entityType = :entityType AND localEntityId = :localEntityId
          AND status IN ('PENDING', 'FAILED')
        """
    )
    suspend fun deletePendingOutboxForLocalEntity(
        firmId: String,
        entityType: String,
        localEntityId: Long
    )

    // ------------------------------------------------------------------------
    // VOUCHER LINE ITEMS (Room v5)
    // ------------------------------------------------------------------------
    @Query("SELECT * FROM voucher_line_items WHERE companyId = :companyId ORDER BY id ASC")
    fun observeLineItemsByCompany(companyId: Int): Flow<List<VoucherLineItemEntity>>

    @Query("SELECT * FROM voucher_line_items WHERE voucherId = :voucherId ORDER BY id ASC")
    suspend fun getLineItemsForVoucher(voucherId: Long): List<VoucherLineItemEntity>

    @Query("SELECT * FROM voucher_line_items WHERE companyId = :companyId ORDER BY id ASC")
    suspend fun getLineItemsForCompany(companyId: Int): List<VoucherLineItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVoucherLineItems(items: List<VoucherLineItemEntity>)

    @Query("DELETE FROM voucher_line_items WHERE voucherId = :voucherId")
    suspend fun deleteLineItemsForVoucher(voucherId: Long)

    @Query("DELETE FROM voucher_line_items WHERE companyId = :companyId AND voucherId IN (SELECT id FROM vouchers WHERE companyId = :companyId AND syncStatus = 'SYNCED')")
    suspend fun clearSyncedLineItemsForCompany(companyId: Int)

    // ------------------------------------------------------------------------
    // VOUCHER ALLOCATIONS (Room v5)
    // ------------------------------------------------------------------------
    @Query("SELECT * FROM voucher_allocations WHERE companyId = :companyId ORDER BY id ASC")
    fun observeAllocationsByCompany(companyId: Int): Flow<List<VoucherAllocationEntity>>

    @Query("SELECT * FROM voucher_allocations WHERE companyId = :companyId ORDER BY id ASC")
    suspend fun getAllocationsForCompany(companyId: Int): List<VoucherAllocationEntity>

    @Query("SELECT * FROM voucher_allocations WHERE sourceVoucherId = :voucherId ORDER BY id ASC")
    suspend fun getAllocationsForVoucher(voucherId: Long): List<VoucherAllocationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVoucherAllocations(allocations: List<VoucherAllocationEntity>)

    @Query("DELETE FROM voucher_allocations WHERE sourceVoucherId = :voucherId")
    suspend fun deleteAllocationsForVoucher(voucherId: Long)

    @Query("DELETE FROM voucher_allocations WHERE companyId = :companyId")
    suspend fun clearAllocationsForCompany(companyId: Int)

    @Query("DELETE FROM voucher_allocations WHERE companyId = :companyId AND sourceVoucherId IN (SELECT id FROM vouchers WHERE companyId = :companyId AND syncStatus = 'SYNCED')")
    suspend fun clearSyncedAllocationsForCompany(companyId: Int)

    // ------------------------------------------------------------------------
    // STOCK MOVEMENTS (Room v5 + v7 Sync)
    // ------------------------------------------------------------------------
    @Query("SELECT * FROM stock_movements WHERE companyId = :companyId AND isDeleted = 0 ORDER BY createdAt DESC, id DESC")
    fun observeStockMovementsByCompany(companyId: Int): Flow<List<StockMovementEntity>>

    @Query("SELECT * FROM stock_movements WHERE companyId = :companyId AND isDeleted = 0 ORDER BY createdAt ASC, id ASC")
    suspend fun getStockMovementsForCompany(companyId: Int): List<StockMovementEntity>

    @Query("SELECT * FROM stock_movements WHERE id = :id LIMIT 1")
    suspend fun getStockMovementById(id: Long): StockMovementEntity?

    @Query("SELECT * FROM stock_movements WHERE serverId = :serverId AND firmId = :firmId LIMIT 1")
    suspend fun getStockMovementByServerId(firmId: String, serverId: String): StockMovementEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockMovement(movement: StockMovementEntity): Long

    @Update
    suspend fun updateStockMovement(movement: StockMovementEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStockMovements(movements: List<StockMovementEntity>)

    @Query("DELETE FROM stock_movements WHERE companyId = :companyId")
    suspend fun clearStockMovementsForCompany(companyId: Int)

    @Query("DELETE FROM stock_movements WHERE companyId = :companyId AND syncStatus = 'SYNCED'")
    suspend fun clearSyncedStockMovementsForCompany(companyId: Int)

    @Query("DELETE FROM stock_movements WHERE companyId = :companyId AND sourceDocumentId = :voucherId")
    suspend fun deleteStockMovementsForVoucher(companyId: Int, voucherId: Long)

    @Query(
        "UPDATE stock_movements SET sourceDocNumber = :newDocNumber, syncStatus = :syncStatus " +
            "WHERE companyId = :companyId AND sourceDocumentId = :voucherId"
    )
    suspend fun updateStockMovementsSyncForVoucher(
        companyId: Int,
        voucherId: Long,
        newDocNumber: String,
        syncStatus: String
    )

    @Query(
        "UPDATE stock_movements SET sourceDocumentId = :localVoucherId, sourceDocNumber = :docNumber " +
            "WHERE companyId = :companyId AND (LOWER(sourceDocNumber) = LOWER(:serverVoucherId) OR LOWER(sourceDocNumber) = LOWER(:strippedServerId))"
    )
    suspend fun backfillStockMovementsForServerVoucher(
        companyId: Int,
        serverVoucherId: String,
        strippedServerId: String,
        localVoucherId: Long,
        docNumber: String
    )

    @Query(
        "SELECT * FROM stock_movements WHERE companyId = :companyId AND sourceDocumentId = :voucherId " +
            "AND itemId = :itemId AND (serverId IS NULL OR serverId = '') LIMIT 1"
    )
    suspend fun findUnlinkedLocalStockMovement(
        companyId: Int,
        voucherId: Long,
        itemId: Long
    ): StockMovementEntity?

    // ------------------------------------------------------------------------
    // DOUBLE-ENTRY JOURNAL VOUCHERS & LINES (Room v5)
    // ------------------------------------------------------------------------
    @Query("SELECT * FROM journal_vouchers WHERE companyId = :companyId AND isVoided = 0 ORDER BY isoDate DESC, id DESC")
    fun observeJournalVouchersByCompany(companyId: Int): Flow<List<JournalVoucherEntity>>

    @Query("SELECT * FROM journal_lines WHERE companyId = :companyId AND journalVoucherId IN (SELECT id FROM journal_vouchers WHERE companyId = :companyId AND isVoided = 0) ORDER BY id ASC")
    fun observeActiveJournalLinesByCompany(companyId: Int): Flow<List<JournalLineEntity>>

    @Query("SELECT * FROM journal_lines WHERE companyId = :companyId AND journalVoucherId IN (SELECT id FROM journal_vouchers WHERE companyId = :companyId AND isVoided = 0) ORDER BY id ASC")
    suspend fun getActiveJournalLinesForCompany(companyId: Int): List<JournalLineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertJournalVoucher(jv: JournalVoucherEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertJournalLines(lines: List<JournalLineEntity>)

    @Query("UPDATE journal_vouchers SET isVoided = 1 WHERE sourceVoucherId = :voucherId AND companyId = :companyId")
    suspend fun voidJournalForVoucher(companyId: Int, voucherId: Long)

    @Query("DELETE FROM journal_lines WHERE companyId = :companyId")
    suspend fun clearJournalLinesForCompany(companyId: Int)

    @Query("DELETE FROM journal_vouchers WHERE companyId = :companyId")
    suspend fun clearJournalVouchersForCompany(companyId: Int)

    // ------------------------------------------------------------------------
    // FIRM-SCOPED SETTINGS (Room v5)
    // ------------------------------------------------------------------------
    @Query("SELECT * FROM firm_settings WHERE firmKey = :firmKey LIMIT 1")
    suspend fun getFirmSettings(firmKey: String): FirmSettingsEntity?

    @Query("SELECT * FROM firm_settings WHERE firmKey = :firmKey LIMIT 1")
    fun observeFirmSettings(firmKey: String): Flow<FirmSettingsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFirmSettings(settings: FirmSettingsEntity)

    // ------------------------------------------------------------------------
    // CONTROLLED FRESH-START DATA RESET (Removes demo business rows only)
    // ------------------------------------------------------------------------
    @Query("DELETE FROM voucher_line_items")
    suspend fun clearAllVoucherLineItems()

    @Query("DELETE FROM voucher_allocations")
    suspend fun clearAllVoucherAllocations()

    @Query("DELETE FROM stock_movements")
    suspend fun clearAllStockMovements()

    @Query("DELETE FROM journal_lines")
    suspend fun clearAllJournalLines()

    @Query("DELETE FROM journal_vouchers")
    suspend fun clearAllJournalVouchers()

    @Query("DELETE FROM vouchers")
    suspend fun clearAllVouchers()

    @Query("DELETE FROM parties")
    suspend fun clearAllParties()

    @Query("DELETE FROM stock_items")
    suspend fun clearAllStockItems()

    @Query("DELETE FROM firms_cache")
    suspend fun clearAllFirmsCache()

    @Query("DELETE FROM offline_outbox")
    suspend fun clearAllOutbox()

    @Query("DELETE FROM sync_cursors")
    suspend fun clearAllSyncCursors()

    @Query("DELETE FROM sync_conflicts")
    suspend fun clearAllSyncConflicts()

    @Query("DELETE FROM firm_settings")
    suspend fun clearAllFirmSettings()

    // ------------------------------------------------------------------------
    // E-WAY BILLS (Room v7)
    // ------------------------------------------------------------------------
    @Query("SELECT * FROM eway_bills WHERE companyId = :companyId AND isDeleted = 0 ORDER BY docDate DESC, id DESC")
    fun observeEWayBillsByCompany(companyId: Int): Flow<List<EWayBillEntity>>

    @Query("SELECT * FROM eway_bills WHERE id = :id LIMIT 1")
    suspend fun getEWayBillById(id: Long): EWayBillEntity?

    @Query("SELECT * FROM eway_bills WHERE serverId = :serverId AND firmId = :firmId LIMIT 1")
    suspend fun getEWayBillByServerId(firmId: String, serverId: String): EWayBillEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEWayBill(ewb: EWayBillEntity): Long

    @Update
    suspend fun updateEWayBill(ewb: EWayBillEntity)

    @Query("DELETE FROM eway_bills WHERE companyId = :companyId AND syncStatus = 'SYNCED'")
    suspend fun clearSyncedEWayBillsForCompany(companyId: Int)

    @Query("DELETE FROM eway_bills")
    suspend fun clearAllEWayBills()

    // ------------------------------------------------------------------------
    // STAFF MEMBERS (Room v7)
    // ------------------------------------------------------------------------
    @Query("SELECT * FROM staff_members WHERE companyId = :companyId AND isDeleted = 0 ORDER BY name ASC")
    fun observeStaffByCompany(companyId: Int): Flow<List<StaffMemberEntity>>

    @Query("SELECT * FROM staff_members WHERE id = :id LIMIT 1")
    suspend fun getStaffById(id: Long): StaffMemberEntity?

    @Query("SELECT * FROM staff_members WHERE serverId = :serverId AND firmId = :firmId LIMIT 1")
    suspend fun getStaffByServerId(firmId: String, serverId: String): StaffMemberEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStaffMember(staff: StaffMemberEntity): Long

    @Update
    suspend fun updateStaffMember(staff: StaffMemberEntity)

    @Query("DELETE FROM staff_members WHERE companyId = :companyId AND syncStatus = 'SYNCED'")
    suspend fun clearSyncedStaffForCompany(companyId: Int)

    @Query("DELETE FROM staff_members")
    suspend fun clearAllStaffMembers()

    // ------------------------------------------------------------------------
    // SERIAL / IMEI RECORDS (Room v7)
    // ------------------------------------------------------------------------
    @Query("SELECT * FROM serial_imei_records WHERE companyId = :companyId AND isDeleted = 0 ORDER BY id DESC")
    fun observeSerialRecordsByCompany(companyId: Int): Flow<List<SerialImeiEntity>>

    @Query("SELECT * FROM serial_imei_records WHERE id = :id LIMIT 1")
    suspend fun getSerialRecordById(id: Long): SerialImeiEntity?

    @Query("SELECT * FROM serial_imei_records WHERE serverId = :serverId AND firmId = :firmId LIMIT 1")
    suspend fun getSerialRecordByServerId(firmId: String, serverId: String): SerialImeiEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSerialRecord(record: SerialImeiEntity): Long

    @Update
    suspend fun updateSerialRecord(record: SerialImeiEntity)

    @Query("DELETE FROM serial_imei_records WHERE companyId = :companyId AND syncStatus = 'SYNCED'")
    suspend fun clearSyncedSerialRecordsForCompany(companyId: Int)

    @Query("DELETE FROM serial_imei_records")
    suspend fun clearAllSerialRecords()

    // ------------------------------------------------------------------------
    // LOYALTY TRANSACTIONS (Room v7)
    // ------------------------------------------------------------------------
    @Query("SELECT * FROM loyalty_transactions WHERE companyId = :companyId AND isDeleted = 0 ORDER BY isoDate DESC, id DESC")
    fun observeLoyaltyTransactionsByCompany(companyId: Int): Flow<List<LoyaltyTransactionEntity>>

    @Query("SELECT * FROM loyalty_transactions WHERE id = :id LIMIT 1")
    suspend fun getLoyaltyTransactionById(id: Long): LoyaltyTransactionEntity?

    @Query("SELECT * FROM loyalty_transactions WHERE serverId = :serverId AND firmId = :firmId LIMIT 1")
    suspend fun getLoyaltyTransactionByServerId(firmId: String, serverId: String): LoyaltyTransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLoyaltyTransaction(tx: LoyaltyTransactionEntity): Long

    @Update
    suspend fun updateLoyaltyTransaction(tx: LoyaltyTransactionEntity)

    @Query("SELECT * FROM loyalty_transactions WHERE companyId = :companyId AND partyId = :partyId AND isDeleted = 0 ORDER BY isoDate DESC, id DESC")
    suspend fun getLoyaltyTransactionsForParty(companyId: Int, partyId: Long): List<LoyaltyTransactionEntity>

    @Query("SELECT * FROM loyalty_transactions WHERE companyId = :companyId AND LOWER(TRIM(invoiceNo)) = LOWER(TRIM(:invoiceNo)) AND isDeleted = 0")
    suspend fun getLoyaltyTransactionsForInvoice(companyId: Int, invoiceNo: String): List<LoyaltyTransactionEntity>

    @Query("DELETE FROM loyalty_transactions WHERE companyId = :companyId AND syncStatus = 'SYNCED'")
    suspend fun clearSyncedLoyaltyTransactionsForCompany(companyId: Int)

    @Query("DELETE FROM loyalty_transactions")
    suspend fun clearAllLoyaltyTransactions()

    // ------------------------------------------------------------------------
    // PARTY GROUPS (Room v8)
    // ------------------------------------------------------------------------
    @Query("SELECT * FROM party_groups WHERE companyId = :companyId AND isDeleted = 0 AND isActive = 1 ORDER BY name COLLATE NOCASE ASC")
    fun observePartyGroupsByCompany(companyId: Int): Flow<List<PartyGroupEntity>>

    @Query("SELECT * FROM party_groups WHERE companyId = :companyId AND isDeleted = 0 AND isActive = 1 ORDER BY name COLLATE NOCASE ASC")
    suspend fun getPartyGroupsForCompany(companyId: Int): List<PartyGroupEntity>

    @Query("SELECT * FROM party_groups WHERE id = :id LIMIT 1")
    suspend fun getPartyGroupById(id: Long): PartyGroupEntity?

    @Query("SELECT * FROM party_groups WHERE serverId = :serverId AND firmId = :firmId LIMIT 1")
    suspend fun getPartyGroupByServerId(firmId: String, serverId: String): PartyGroupEntity?

    @Query("SELECT * FROM party_groups WHERE companyId = :companyId AND normalizedName = :normalizedName LIMIT 1")
    suspend fun getPartyGroupByNormalizedName(companyId: Int, normalizedName: String): PartyGroupEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPartyGroup(group: PartyGroupEntity): Long

    @Update
    suspend fun updatePartyGroup(group: PartyGroupEntity)

    @Query("UPDATE parties SET partyGroup = :newName, partyGroupId = COALESCE(:groupServerId, partyGroupId) WHERE companyId = :companyId AND isDeleted = 0 AND (LOWER(TRIM(partyGroup)) = LOWER(TRIM(:oldName)) OR (:groupServerId IS NOT NULL AND partyGroupId = :groupServerId))")
    suspend fun renamePartyGroupInParties(companyId: Int, oldName: String, newName: String, groupServerId: String?)

    @Query("SELECT COUNT(*) FROM parties WHERE companyId = :companyId AND isDeleted = 0 AND (LOWER(TRIM(partyGroup)) = LOWER(TRIM(:groupName)) OR (:groupServerId IS NOT NULL AND partyGroupId = :groupServerId))")
    suspend fun countPartiesInGroup(companyId: Int, groupName: String, groupServerId: String?): Int

    @Query("DELETE FROM party_groups WHERE companyId = :companyId AND syncStatus = 'SYNCED'")
    suspend fun clearSyncedPartyGroupsForCompany(companyId: Int)

    @Query("DELETE FROM party_groups")
    suspend fun clearAllPartyGroups()

    // ------------------------------------------------------------------------
    // CONTRA VOUCHERS (Room v9 - REG-002)
    // ------------------------------------------------------------------------
    @Query("SELECT * FROM contra_vouchers WHERE companyId = :companyId AND isDeleted = 0 ORDER BY isoDate DESC, id DESC")
    fun observeContraVouchersByCompany(companyId: Int): Flow<List<ContraVoucherEntity>>

    @Query("SELECT * FROM contra_vouchers WHERE id = :id LIMIT 1")
    suspend fun getContraVoucherById(id: Long): ContraVoucherEntity?

    @Query("SELECT * FROM contra_vouchers WHERE serverId = :serverId AND firmId = :firmId LIMIT 1")
    suspend fun getContraVoucherByServerId(firmId: String, serverId: String): ContraVoucherEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContraVoucher(v: ContraVoucherEntity): Long

    @Update
    suspend fun updateContraVoucher(v: ContraVoucherEntity)

    @Query("DELETE FROM contra_vouchers WHERE companyId = :companyId AND syncStatus = 'SYNCED'")
    suspend fun clearSyncedContraVouchersForCompany(companyId: Int)

    @Query("DELETE FROM contra_vouchers")
    suspend fun clearAllContraVouchers()

    // ------------------------------------------------------------------------
    // MANUAL JOURNAL VOUCHERS (Room v9 - REG-002)
    // ------------------------------------------------------------------------
    @Query("SELECT * FROM manual_journal_vouchers WHERE companyId = :companyId AND isDeleted = 0 ORDER BY isoDate DESC, id DESC")
    fun observeManualJournalsByCompany(companyId: Int): Flow<List<ManualJournalEntity>>

    @Query("SELECT * FROM manual_journal_vouchers WHERE id = :id LIMIT 1")
    suspend fun getManualJournalById(id: Long): ManualJournalEntity?

    @Query("SELECT * FROM manual_journal_vouchers WHERE serverId = :serverId AND firmId = :firmId LIMIT 1")
    suspend fun getManualJournalByServerId(firmId: String, serverId: String): ManualJournalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertManualJournal(j: ManualJournalEntity): Long

    @Update
    suspend fun updateManualJournal(j: ManualJournalEntity)

    @Query("DELETE FROM manual_journal_vouchers WHERE companyId = :companyId AND syncStatus = 'SYNCED'")
    suspend fun clearSyncedManualJournalsForCompany(companyId: Int)

    @Query("DELETE FROM manual_journal_vouchers")
    suspend fun clearAllManualJournals()

    // ------------------------------------------------------------------------
    // DEDICATED EXPENSES (Room v9 - REG-003)
    // ------------------------------------------------------------------------
    @Query("SELECT * FROM expenses WHERE companyId = :companyId AND isDeleted = 0 ORDER BY isoDate DESC, id DESC")
    fun observeExpensesByCompany(companyId: Int): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE id = :id LIMIT 1")
    suspend fun getExpenseById(id: Long): ExpenseEntity?

    @Query("SELECT * FROM expenses WHERE serverId = :serverId AND firmId = :firmId LIMIT 1")
    suspend fun getExpenseByServerId(firmId: String, serverId: String): ExpenseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(e: ExpenseEntity): Long

    @Update
    suspend fun updateExpense(e: ExpenseEntity)

    @Query("DELETE FROM expenses WHERE companyId = :companyId AND syncStatus = 'SYNCED'")
    suspend fun clearSyncedExpensesForCompany(companyId: Int)

    @Query("DELETE FROM expenses")
    suspend fun clearAllExpenses()

    // ------------------------------------------------------------------------
    // DEDICATED OTHER INCOMES (Room v9 - REG-003)
    // ------------------------------------------------------------------------
    @Query("SELECT * FROM incomes WHERE companyId = :companyId AND isDeleted = 0 ORDER BY isoDate DESC, id DESC")
    fun observeIncomesByCompany(companyId: Int): Flow<List<IncomeEntity>>

    @Query("SELECT * FROM incomes WHERE id = :id LIMIT 1")
    suspend fun getIncomeById(id: Long): IncomeEntity?

    @Query("SELECT * FROM incomes WHERE serverId = :serverId AND firmId = :firmId LIMIT 1")
    suspend fun getIncomeByServerId(firmId: String, serverId: String): IncomeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIncome(i: IncomeEntity): Long

    @Update
    suspend fun updateIncome(i: IncomeEntity)

    @Query("DELETE FROM incomes WHERE companyId = :companyId AND syncStatus = 'SYNCED'")
    suspend fun clearSyncedIncomesForCompany(companyId: Int)

    @Query("DELETE FROM incomes")
    suspend fun clearAllIncomes()

    // ------------------------------------------------------------------------
    // BANK ACCOUNTS (Room v9 - REG-004)
    // ------------------------------------------------------------------------
    @Query("SELECT * FROM bank_accounts WHERE companyId = :companyId AND isDeleted = 0 ORDER BY isPrimary DESC, bankName COLLATE NOCASE ASC")
    fun observeBankAccountsByCompany(companyId: Int): Flow<List<BankAccountEntity>>

    @Query("SELECT * FROM bank_accounts WHERE id = :id LIMIT 1")
    suspend fun getBankAccountById(id: Long): BankAccountEntity?

    @Query("SELECT * FROM bank_accounts WHERE serverId = :serverId AND firmId = :firmId LIMIT 1")
    suspend fun getBankAccountByServerId(firmId: String, serverId: String): BankAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBankAccount(b: BankAccountEntity): Long

    @Update
    suspend fun updateBankAccount(b: BankAccountEntity)

    @Query("UPDATE bank_accounts SET isPrimary = 0 WHERE companyId = :companyId AND id != :keepId")
    suspend fun clearOtherPrimaryBanks(companyId: Int, keepId: Long)

    @Query("DELETE FROM bank_accounts WHERE companyId = :companyId AND syncStatus = 'SYNCED'")
    suspend fun clearSyncedBankAccountsForCompany(companyId: Int)

    @Query("DELETE FROM bank_accounts")
    suspend fun clearAllBankAccounts()

    // ------------------------------------------------------------------------
    // MULTI-FIRM ISOLATION & SAFE SECONDARY FIRM PURGE
    // ------------------------------------------------------------------------
    @Query("DELETE FROM parties WHERE companyId = :companyId")
    suspend fun deletePartiesForCompany(companyId: Int)

    @Query("DELETE FROM party_groups WHERE companyId = :companyId")
    suspend fun deletePartyGroupsForCompany(companyId: Int)

    @Query("DELETE FROM voucher_line_items WHERE companyId = :companyId OR voucherId IN (SELECT id FROM vouchers WHERE companyId = :companyId)")
    suspend fun deleteLineItemsForCompany(companyId: Int)

    @Query("DELETE FROM voucher_allocations WHERE companyId = :companyId OR sourceVoucherId IN (SELECT id FROM vouchers WHERE companyId = :companyId)")
    suspend fun deleteAllocationsForCompany(companyId: Int)

    @Query("DELETE FROM vouchers WHERE companyId = :companyId")
    suspend fun deleteVouchersForCompany(companyId: Int)

    @Query("DELETE FROM stock_items WHERE companyId = :companyId")
    suspend fun deleteStockItemsForCompany(companyId: Int)

    @Query("DELETE FROM stock_movements WHERE companyId = :companyId")
    suspend fun deleteStockMovementsForCompany(companyId: Int)

    @Query("DELETE FROM journal_lines WHERE companyId = :companyId OR journalVoucherId IN (SELECT id FROM journal_vouchers WHERE companyId = :companyId)")
    suspend fun deleteJournalLinesForCompany(companyId: Int)

    @Query("DELETE FROM journal_vouchers WHERE companyId = :companyId")
    suspend fun deleteJournalVouchersForCompany(companyId: Int)

    @Query("DELETE FROM eway_bills WHERE companyId = :companyId")
    suspend fun deleteEWayBillsForCompany(companyId: Int)

    @Query("DELETE FROM staff_members WHERE companyId = :companyId")
    suspend fun deleteStaffMembersForCompany(companyId: Int)

    @Query("DELETE FROM serial_imei_records WHERE companyId = :companyId")
    suspend fun deleteSerialRecordsForCompany(companyId: Int)

    @Query("DELETE FROM loyalty_transactions WHERE companyId = :companyId")
    suspend fun deleteLoyaltyTransactionsForCompany(companyId: Int)

    @Query("DELETE FROM contra_vouchers WHERE companyId = :companyId")
    suspend fun deleteContraVouchersForCompany(companyId: Int)

    @Query("DELETE FROM manual_journal_vouchers WHERE companyId = :companyId")
    suspend fun deleteManualJournalsForCompany(companyId: Int)

    @Query("DELETE FROM expenses WHERE companyId = :companyId")
    suspend fun deleteExpensesForCompany(companyId: Int)

    @Query("DELETE FROM incomes WHERE companyId = :companyId")
    suspend fun deleteIncomesForCompany(companyId: Int)

    @Query("DELETE FROM bank_accounts WHERE companyId = :companyId")
    suspend fun deleteBankAccountsForCompany(companyId: Int)

    @Query("DELETE FROM firm_settings WHERE companyId = :companyId OR firmKey = :firmKey")
    suspend fun deleteFirmSettingsForCompany(companyId: Int, firmKey: String)

    @Query("DELETE FROM firms_cache WHERE localCompanyId = :companyId OR firmId = :firmKey")
    suspend fun deleteFirmCacheForCompany(companyId: Int, firmKey: String)

    @Query("DELETE FROM offline_outbox WHERE firmId = :firmKey")
    suspend fun deleteOutboxForFirm(firmKey: String)

    @Query("DELETE FROM sync_cursors WHERE firmId = :firmKey")
    suspend fun deleteSyncCursorForFirm(firmKey: String)

    @Query("DELETE FROM sync_conflicts WHERE firmId = :firmKey")
    suspend fun deleteSyncConflictsForFirm(firmKey: String)

    // ==================== CENTRALIZED SETTINGS ENTRIES & AUDIT HISTORY ====================

    @Query("SELECT * FROM settings_entries WHERE firmId = :firmKey OR scope = 'GLOBAL' OR scope = 'DEVICE'")
    suspend fun getSettingsEntriesForContext(firmKey: String): List<SettingEntryEntity>

    @Query("SELECT * FROM settings_entries WHERE firmId = :firmKey OR scope = 'GLOBAL'")
    fun observeSettingsEntriesForFirm(firmKey: String): kotlinx.coroutines.flow.Flow<List<SettingEntryEntity>>

    @Query("SELECT * FROM settings_entries WHERE settingId = :settingId AND scope = :scope AND scopeKey = :scopeKey LIMIT 1")
    suspend fun getSettingEntry(settingId: String, scope: String, scopeKey: String): SettingEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettingEntry(entry: SettingEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettingEntries(entries: List<SettingEntryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSettingAuditHistory(entry: SettingAuditHistoryEntity)

    @Query("SELECT * FROM settings_audit_history WHERE firmId = :firmKey ORDER BY createdAt DESC LIMIT :limit")
    suspend fun getSettingAuditHistory(firmKey: String, limit: Int = 100): List<SettingAuditHistoryEntity>

    @Query("DELETE FROM settings_entries WHERE firmId = :firmKey AND scope != 'DEVICE'")
    suspend fun deleteSettingsEntriesForFirm(firmKey: String)

    @Query("DELETE FROM settings_audit_history WHERE firmId = :firmKey")
    suspend fun deleteSettingsAuditForFirm(firmKey: String)

    @Transaction
    suspend fun deleteAllDataForCompany(companyId: Int, firmKey: String) {
        val cleanKey = firmKey.trim().ifBlank { "local_$companyId" }
        deleteLineItemsForCompany(companyId)
        deleteAllocationsForCompany(companyId)
        deleteVouchersForCompany(companyId)
        deletePartiesForCompany(companyId)
        deletePartyGroupsForCompany(companyId)
        deleteStockMovementsForCompany(companyId)
        deleteStockItemsForCompany(companyId)
        deleteJournalLinesForCompany(companyId)
        deleteJournalVouchersForCompany(companyId)
        deleteEWayBillsForCompany(companyId)
        deleteStaffMembersForCompany(companyId)
        deleteSerialRecordsForCompany(companyId)
        deleteLoyaltyTransactionsForCompany(companyId)
        deleteContraVouchersForCompany(companyId)
        deleteManualJournalsForCompany(companyId)
        deleteExpensesForCompany(companyId)
        deleteIncomesForCompany(companyId)
        deleteBankAccountsForCompany(companyId)
        deleteFirmSettingsForCompany(companyId, cleanKey)
        deleteFirmCacheForCompany(companyId, cleanKey)
        deleteOutboxForFirm(cleanKey)
        deleteSyncCursorForFirm(cleanKey)
        deleteSyncOriginCursorsForFirm(cleanKey)
        deleteSyncConflictsForFirm(cleanKey)
        deleteSettingsEntriesForFirm(cleanKey)
        deleteSettingsAuditForFirm(cleanKey)
    }

    @Query(
        """
        SELECT COALESCE(MAX(cid), 0) FROM (
            SELECT MAX(companyId) AS cid FROM parties
            UNION ALL SELECT MAX(companyId) FROM vouchers
            UNION ALL SELECT MAX(companyId) FROM stock_items
            UNION ALL SELECT MAX(companyId) FROM firm_settings
            UNION ALL SELECT MAX(localCompanyId) FROM firms_cache
            UNION ALL SELECT MAX(companyId) FROM party_groups
            UNION ALL SELECT MAX(companyId) FROM bank_accounts
            UNION ALL SELECT MAX(companyId) FROM staff_members
            UNION ALL SELECT MAX(companyId) FROM expenses
            UNION ALL SELECT MAX(companyId) FROM incomes
            UNION ALL SELECT MAX(companyId) FROM contra_vouchers
            UNION ALL SELECT MAX(companyId) FROM manual_journal_vouchers
        )
        """
    )
    suspend fun getMaxUsedCompanyId(): Int
}
