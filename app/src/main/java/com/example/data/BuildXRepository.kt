package com.example.data

import androidx.room.withTransaction
import com.example.domain.DateAndSeriesUtils
import com.example.domain.PartyOutstandingEngine
import com.example.domain.WindowsDoubleEntryEngine
import com.example.domain.WindowsInvoiceMathEngine
import com.example.sync.LanSyncManager
import com.example.util.ImportItemRow
import com.example.util.ImportPartyRow
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalCoroutinesApi::class)
class BuildXRepository(
    private val dao: BuildXDao,
    private var syncManager: LanSyncManager? = null,
    private val database: BuildXDatabase? = null
) {

    private suspend fun <T> runInTransaction(block: suspend () -> T): T {
        val db = database
        return if (db != null) db.withTransaction { block() } else block()
    }

    private fun requireFiniteNonNegative(value: Double, fieldName: String): Double {
        if (!value.isFinite()) throw IllegalArgumentException("Invalid numeric value for $fieldName")
        return abs(value)
    }

    private fun requireFinite(value: Double, fieldName: String): Double {
        if (!value.isFinite()) throw IllegalArgumentException("Invalid numeric value for $fieldName")
        return value
    }

    private fun validateAndResolveDate(dateLabel: String, fallbackLabel: String): Pair<String, String> {
        val cleanInput = dateLabel.trim()
        if (cleanInput.isNotEmpty() && DateAndSeriesUtils.toIsoDateOrNull(cleanInput) == null) {
            throw IllegalArgumentException("Invalid date format: '$cleanInput'")
        }
        val resolvedLabel = cleanInput.ifBlank { fallbackLabel }
        return resolvedLabel to DateAndSeriesUtils.toIsoDate(resolvedLabel)
    }

    fun attachSyncManager(manager: LanSyncManager) {
        syncManager = manager
    }

    private fun isPaired(): Boolean = syncManager?.tokenStore?.isPairedAndAuthenticated() == true

    private fun activeFirmId(): String = syncManager?.tokenStore?.getActiveFirmId() ?: ""

    private fun activeFirmKey(companyId: Int = activeCompanyIdFlow.value): String =
        activeFirmId().ifBlank { "local_$companyId" }

    private val activeCompanyIdFlow = MutableStateFlow(0)
    @Volatile private var localCompanyGstin: String = ""
    @Volatile private var localCompanyState: String = ""

    fun setActiveCompanyId(companyId: Int) {
        activeCompanyIdFlow.value = companyId
    }

    fun setLocalCompanyTaxIdentity(gstin: String, state: String) {
        localCompanyGstin = gstin.trim()
        localCompanyState = state.trim()
    }

    fun currentCompanyId(): Int = activeCompanyIdFlow.value

    val parties: Flow<List<PartyEntity>> = activeCompanyIdFlow.flatMapLatest { cid ->
        dao.observePartiesByCompany(cid)
    }
    val partyGroups: Flow<List<PartyGroupEntity>> = activeCompanyIdFlow.flatMapLatest { cid ->
        dao.observePartyGroupsByCompany(cid)
    }
    val vouchers: Flow<List<VoucherEntity>> = activeCompanyIdFlow.flatMapLatest { cid ->
        dao.observeVouchersByCompany(cid)
    }
    val stockItems: Flow<List<StockItemEntity>> = activeCompanyIdFlow.flatMapLatest { cid ->
        dao.observeStockItemsByCompany(cid)
    }
    val voucherLineItems: Flow<List<VoucherLineItemEntity>> = activeCompanyIdFlow.flatMapLatest { cid ->
        dao.observeLineItemsByCompany(cid)
    }
    val voucherAllocations: Flow<List<VoucherAllocationEntity>> = activeCompanyIdFlow.flatMapLatest { cid ->
        dao.observeAllocationsByCompany(cid)
    }
    val stockMovements: Flow<List<StockMovementEntity>> = activeCompanyIdFlow.flatMapLatest { cid ->
        dao.observeStockMovementsByCompany(cid)
    }

    suspend fun reconcileCompanyPartyBalances(companyId: Int = activeCompanyIdFlow.value) {
        PartyOutstandingEngine.reconcileCompanyPartiesInDb(dao, companyId)
    }
    val journalVouchers: Flow<List<JournalVoucherEntity>> = activeCompanyIdFlow.flatMapLatest { cid ->
        dao.observeJournalVouchersByCompany(cid)
    }
    val journalLines: Flow<List<JournalLineEntity>> = activeCompanyIdFlow.flatMapLatest { cid ->
        dao.observeActiveJournalLinesByCompany(cid)
    }
    val ewayBills: Flow<List<EWayBillEntity>> = activeCompanyIdFlow.flatMapLatest { cid ->
        dao.observeEWayBillsByCompany(cid)
    }
    val staffMembers: Flow<List<StaffMemberEntity>> = activeCompanyIdFlow.flatMapLatest { cid ->
        dao.observeStaffByCompany(cid)
    }
    val serialRecords: Flow<List<SerialImeiEntity>> = activeCompanyIdFlow.flatMapLatest { cid ->
        dao.observeSerialRecordsByCompany(cid)
    }
    val loyaltyTransactions: Flow<List<LoyaltyTransactionEntity>> = activeCompanyIdFlow.flatMapLatest { cid ->
        dao.observeLoyaltyTransactionsByCompany(cid)
    }
    val contraVouchers: Flow<List<ContraVoucherEntity>> = activeCompanyIdFlow.flatMapLatest { cid ->
        dao.observeContraVouchersByCompany(cid)
    }
    val manualJournals: Flow<List<ManualJournalEntity>> = activeCompanyIdFlow.flatMapLatest { cid ->
        dao.observeManualJournalsByCompany(cid)
    }
    val expenses: Flow<List<ExpenseEntity>> = activeCompanyIdFlow.flatMapLatest { cid ->
        dao.observeExpensesByCompany(cid)
    }
    val incomes: Flow<List<IncomeEntity>> = activeCompanyIdFlow.flatMapLatest { cid ->
        dao.observeIncomesByCompany(cid)
    }
    val bankAccounts: Flow<List<BankAccountEntity>> = activeCompanyIdFlow.flatMapLatest { cid ->
        dao.observeBankAccountsByCompany(cid)
    }

    fun observeFirmSettings(firmKey: String): Flow<FirmSettingsEntity?> = dao.observeFirmSettings(firmKey)

    suspend fun getFirmSettingsSync(firmKey: String = activeFirmKey()): FirmSettingsEntity {
        return dao.getFirmSettings(firmKey) ?: FirmSettingsEntity(firmKey = firmKey)
    }

    suspend fun saveFirmSettings(settings: FirmSettingsEntity) {
        val paired = isPaired()
        val toSave = settings.copy(
            syncStatus = if (paired) SyncEntityStatus.PENDING else SyncEntityStatus.LOCAL_ONLY,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertFirmSettings(toSave)
        if (paired) {
            val payload = JSONObject().apply {
                put("stopSaleOnNegativeStock", toSave.stopSaleOnNegativeStock)
                put("partyGstinMandatory", toSave.partyGstinMandatory)
                put("enableGstBilling", toSave.enableGstBilling)
                put("compositionScheme", toSave.compositionScheme)
                put("enablePosDetermination", toSave.enablePosDetermination)
                put("defaultTaxInclusive", toSave.taxInclusiveDefault)
                put("enableAutoRoundOff", toSave.roundOffEnabled)
                put("roundOffMethod", toSave.roundOffMethod)
                put("roundOffStep", toSave.roundOffStep)
                put("cashCeilingEnforced", toSave.cashCeilingEnforced)
                put("cashCeilingLimit", toSave.cashCeilingLimit)
                put("fyLocked", toSave.fyLocked)
                put("fyLockDate", toSave.fyLockDate)
                if (toSave.extraSettingsJson.startsWith("{")) {
                    try {
                        val ex = JSONObject(toSave.extraSettingsJson)
                        if (ex.has("stockValuationMethod")) put("stockValuationMethod", ex.optString("stockValuationMethod", "FIFO"))
                        ex.optJSONObject("printSettings")?.let { put("printSettings", it) }
                        ex.optJSONObject("taxSettings")?.let { put("taxSettings", it) }
                        ex.optJSONObject("transactionSettings")?.let { put("transactionSettings", it) }
                        ex.optJSONObject("accountingSettings")?.let { put("accountingSettings", it) }
                        ex.optJSONObject("partySettings")?.let { put("partySettings", it) }
                        ex.optJSONObject("itemSettings")?.let { put("itemSettings", it) }
                        ex.optJSONObject("txnMessages")?.let { put("txnMessages", it) }
                        ex.optJSONObject("serviceReminders")?.let { put("serviceReminders", it) }
                        ex.optJSONArray("itemGroups")?.let { put("itemGroups", it) }
                    } catch (_: Exception) {}
                }
                put("userManagementEnabled", toSave.userManagementEnabled)
                put("userFilterEnabled", toSave.userFilterEnabled)
                put("salePrefix", toSave.salePrefix)
                put("purchasePrefix", toSave.purchasePrefix)
                put("creditNotePrefix", toSave.creditNotePrefix)
                put("debitNotePrefix", toSave.debitNotePrefix)
                put("paymentInPrefix", toSave.paymentInPrefix)
                put("paymentOutPrefix", toSave.paymentOutPrefix)
                put("estimatePrefix", toSave.estimatePrefix)
                put("proformaPrefix", toSave.proformaPrefix)
                put("saleOrderPrefix", toSave.saleOrderPrefix)
                put("deliveryChallanPrefix", toSave.deliveryChallanPrefix)
                put("purchaseOrderPrefix", toSave.purchaseOrderPrefix)
                if (toSave.docConfigsJson.isNotBlank()) {
                    try {
                        put("docConfigs", JSONObject(toSave.docConfigsJson))
                    } catch (_: Exception) {
                        put("docConfigsJson", toSave.docConfigsJson)
                    }
                }
            }
            syncManager?.enqueueOperation(
                entityType = "FIRM_SETTINGS",
                operationType = "UPDATE",
                localEntityId = 0L,
                payload = payload,
                serverEntityId = activeFirmId()
            )
        }
    }

    suspend fun getLineItemsForVoucher(voucherId: Long): List<VoucherLineItemEntity> =
        dao.getLineItemsForVoucher(voucherId)

    suspend fun getCachedFirm(firmId: String): FirmCacheEntity? =
        if (firmId.isBlank()) null else dao.getFirmById(firmId)

    suspend fun getCachedFirms(): List<FirmCacheEntity> = dao.getCachedFirms()

    /**
     * Clean fresh-start policy: NEVER seed hardcoded demo parties, vouchers, or stock items.
     * Both standalone and paired modes start completely clean with zero synthetic business data.
     */
    suspend fun ensureSeeded() {
        // Intentionally a no-op so fresh installations and controlled resets remain 100% clean.
    }

    suspend fun rebuildJournalsForActiveCompany() {
        val cid = activeCompanyIdFlow.value
        val firmId = activeFirmId()
        val list = dao.observeVouchersByCompany(cid).first()
        WindowsDoubleEntryEngine.rebuildJournalsForCompany(dao, cid, firmId, list)
    }

    private suspend fun postJournalForVoucher(voucher: VoucherEntity) {
        val cid = voucher.companyId
        val firmId = voucher.firmId
        dao.voidJournalForVoucher(cid, voucher.id)
        val built = WindowsDoubleEntryEngine.buildJournalForVoucher(voucher, cid, firmId) ?: return
        val jvId = dao.insertJournalVoucher(built.first)
        dao.insertJournalLines(built.second.map { it.copy(journalVoucherId = jvId) })
    }

    // ------------------------------------------------------------------------
    // PARTY GROUPS
    // ------------------------------------------------------------------------

    suspend fun createPartyGroup(name: String): Pair<Boolean, String> {
        val cleanName = name.trim().replace(Regex("\\s+"), " ")
        if (cleanName.isBlank()) return false to "Party group name is required."
        val normalized = cleanName.lowercase(Locale.US)
        val cid = activeCompanyIdFlow.value
        val firmId = activeFirmId()
        val existing = dao.getPartyGroupByNormalizedName(cid, normalized)
        if (existing != null && !existing.isDeleted) {
            return false to "Party group \"${existing.name}\" already exists."
        }
        val now = System.currentTimeMillis()
        val localId = if (existing != null) {
            dao.updatePartyGroup(
                existing.copy(
                    name = cleanName,
                    normalizedName = normalized,
                    isActive = true,
                    isDeleted = false,
                    syncStatus = if (isPaired()) SyncEntityStatus.PENDING else SyncEntityStatus.LOCAL_ONLY,
                    updatedAt = now
                )
            )
            existing.id
        } else {
            dao.insertPartyGroup(
                PartyGroupEntity(
                    companyId = cid,
                    firmId = firmId,
                    name = cleanName,
                    normalizedName = normalized,
                    isActive = true,
                    isDeleted = false,
                    syncStatus = if (isPaired()) SyncEntityStatus.PENDING else SyncEntityStatus.LOCAL_ONLY,
                    updatedAt = now
                )
            )
        }
        if (isPaired()) {
            val payload = JSONObject().apply {
                if (!existing?.serverId.isNullOrBlank()) put("id", existing?.serverId)
                put("name", cleanName)
                put("isActive", true)
            }
            syncManager?.enqueueOperation(
                entityType = "PARTY_GROUP",
                operationType = if (existing?.serverId.isNullOrBlank()) "CREATE" else "UPDATE",
                localEntityId = localId,
                payload = payload,
                serverEntityId = existing?.serverId,
                baseVersion = existing?.version ?: 1
            )
        }
        return true to "Party group \"$cleanName\" created"
    }

    suspend fun updatePartyGroup(group: PartyGroupEntity, newName: String, isActive: Boolean = true): Pair<Boolean, String> {
        val cleanName = newName.trim().replace(Regex("\\s+"), " ")
        if (cleanName.isBlank()) return false to "Party group name is required."
        val normalized = cleanName.lowercase(Locale.US)
        val cid = activeCompanyIdFlow.value
        val collision = dao.getPartyGroupByNormalizedName(cid, normalized)
        if (collision != null && !collision.isDeleted && collision.id != group.id) {
            return false to "Party group \"${collision.name}\" already exists."
        }
        val now = System.currentTimeMillis()
        val oldName = group.name
        dao.updatePartyGroup(
            group.copy(
                name = cleanName,
                normalizedName = normalized,
                isActive = isActive,
                syncStatus = if (isPaired()) SyncEntityStatus.PENDING else group.syncStatus,
                updatedAt = now
            )
        )
        if (!oldName.equals(cleanName, ignoreCase = false)) {
            dao.renamePartyGroupInParties(cid, oldName, cleanName, group.serverId)
        }
        if (isPaired()) {
            val payload = JSONObject().apply {
                if (!group.serverId.isNullOrBlank()) put("id", group.serverId)
                put("name", cleanName)
                put("isActive", isActive)
            }
            if (group.serverId.isNullOrBlank()) {
                val updatedPending = syncManager?.updatePendingCreatePayload("PARTY_GROUP", group.id, payload, group.firmId) ?: false
                if (!updatedPending) {
                    syncManager?.enqueueOperation(
                        entityType = "PARTY_GROUP",
                        operationType = "CREATE",
                        localEntityId = group.id,
                        payload = payload,
                        firmIdOverride = group.firmId
                    )
                }
            } else {
                syncManager?.upsertPendingUpdatePayload(
                    entityType = "PARTY_GROUP",
                    localEntityId = group.id,
                    payload = payload,
                    serverEntityId = group.serverId,
                    baseVersion = group.version,
                    firmIdOverride = group.firmId
                )
            }
        }
        return true to "Party group updated to \"$cleanName\""
    }

    suspend fun deletePartyGroup(group: PartyGroupEntity): Pair<Boolean, String> {
        val cid = activeCompanyIdFlow.value
        val inUseCount = dao.countPartiesInGroup(cid, group.name, group.serverId)
        if (inUseCount > 0) {
            return false to "Cannot delete \"${group.name}\" — assigned to $inUseCount active ${if (inUseCount == 1) "party" else "parties"}."
        }
        val now = System.currentTimeMillis()
        if (isPaired() && !group.serverId.isNullOrBlank()) {
            dao.updatePartyGroup(
                group.copy(
                    isDeleted = true,
                    isActive = false,
                    syncStatus = SyncEntityStatus.PENDING,
                    updatedAt = now
                )
            )
            val payload = JSONObject().apply {
                put("id", group.serverId)
                put("name", group.name)
            }
            syncManager?.enqueueOperation(
                entityType = "PARTY_GROUP",
                operationType = "DELETE",
                localEntityId = group.id,
                payload = payload,
                serverEntityId = group.serverId,
                baseVersion = group.version
            )
        } else {
            if (isPaired()) {
                syncManager?.cancelPendingOutboxForLocalEntity("PARTY_GROUP", group.id, group.firmId)
            }
            dao.updatePartyGroup(group.copy(isDeleted = true, isActive = false, updatedAt = now))
        }
        return true to "Party group \"${group.name}\" deleted"
    }

    // ------------------------------------------------------------------------
    // PARTIES
    // ------------------------------------------------------------------------

    suspend fun addParty(
        name: String,
        area: String,
        partyGroup: String,
        phone: String,
        balance: Double,
        type: String,
        note: String,
        gstin: String = "",
        creditLimit: Double = 50000.0,
        pan: String = "",
        email: String = "",
        whatsappPhone: String = "",
        contactPerson: String = "",
        state: String = "",
        stateCode: String = "",
        billingAddress: String = "",
        shippingAddress: String = "",
        creditPeriodDays: Int = 30,
        partyRole: String = ""
    ): Long {
        val cleanBalance = if (type == PartyType.SETTLED) 0.0 else WindowsInvoiceMathEngine.roundMoney(abs(balance))
        val resolvedType = when {
            cleanBalance <= 0.009 -> PartyType.SETTLED
            else -> type
        }
        val today = todayLabel()
        val noteStyle = when {
            note.isBlank() -> TagStyle.NONE
            resolvedType == PartyType.PAYABLE -> TagStyle.DANGER
            resolvedType == PartyType.SETTLED -> TagStyle.SUCCESS
            else -> TagStyle.NORMAL
        }
        val firmId = activeFirmId()
        val partyName = name.trim().uppercase(Locale.getDefault())
        val resolvedBilling = billingAddress.trim().ifBlank { area.trim() }
        val partyArea = area.trim().ifBlank { resolvedBilling }
        val resolvedGroup = partyGroup.trim().ifEmpty { "General" }
        val cleanPhone = phone.trim()
        val cleanGstin = gstin.trim().uppercase(Locale.getDefault())
        val resolvedStateCode = stateCode.trim().ifBlank {
            WindowsInvoiceMathEngine.extractStateCode(cleanGstin)
                ?: WindowsInvoiceMathEngine.extractStateCode(state)
                ?: ""
        }
        val cleanCreditLimit = creditLimit.coerceAtLeast(0.0)
        val openingType = if (resolvedType == PartyType.PAYABLE) "TO_PAY" else "TO_RECEIVE"
        val resolvedRole = partyRole.trim().uppercase(Locale.US).ifBlank {
            if (resolvedType == PartyType.PAYABLE) "SUPPLIER" else "CUSTOMER"
        }
        val cleanPan = pan.trim().uppercase(Locale.US).ifBlank {
            if (cleanGstin.length == 15) cleanGstin.substring(2, 12) else ""
        }

        val matchedGroup = dao.getPartyGroupByNormalizedName(activeCompanyIdFlow.value, resolvedGroup.lowercase(Locale.US))
        val localId = dao.insertParty(
            PartyEntity(
                companyId = activeCompanyIdFlow.value,
                name = partyName,
                area = partyArea,
                partyGroup = matchedGroup?.name ?: resolvedGroup,
                partyGroupId = matchedGroup?.serverId,
                phone = cleanPhone,
                gstin = cleanGstin,
                creditLimit = cleanCreditLimit,
                balance = cleanBalance,
                type = resolvedType,
                lastBillLabel = if (partyArea.isNotBlank()) "$partyArea • $today" else today,
                subtitleNote = note.trim(),
                subtitleStyle = noteStyle,
                hasActiveDot = resolvedType == PartyType.RECEIVABLE,
                isVerified = cleanGstin.length == 15 || resolvedType == PartyType.SETTLED,
                firmId = firmId,
                syncStatus = if (isPaired()) SyncEntityStatus.PENDING else SyncEntityStatus.LOCAL_ONLY,
                openingBalance = cleanBalance,
                openingBalanceType = openingType,
                pan = cleanPan,
                email = email.trim(),
                whatsappPhone = whatsappPhone.trim(),
                contactPerson = contactPerson.trim(),
                state = state.trim(),
                stateCode = resolvedStateCode,
                billingAddress = resolvedBilling,
                shippingAddress = shippingAddress.trim(),
                creditPeriodDays = creditPeriodDays.coerceAtLeast(0),
                partyRole = resolvedRole,
                isActive = true
            )
        )
        if (isPaired()) {
            val payload = JSONObject().apply {
                put("name", partyName)
                put("phone", cleanPhone)
                put("gstin", cleanGstin)
                put("pan", cleanPan)
                put("email", email.trim())
                put("whatsappPhone", whatsappPhone.trim())
                put("contactPerson", contactPerson.trim())
                put("state", state.trim())
                put("stateCode", resolvedStateCode)
                put("billingAddress", resolvedBilling)
                put("shippingAddress", shippingAddress.trim())
                put("partyGroup", matchedGroup?.name ?: resolvedGroup)
                if (!matchedGroup?.serverId.isNullOrBlank()) put("partyGroupId", matchedGroup?.serverId)
                else if (matchedGroup != null) put("_localPartyGroupId", matchedGroup.id)
                put("type", resolvedRole)
                put("creditLimit", cleanCreditLimit)
                put("creditPeriodDays", creditPeriodDays.coerceAtLeast(0))
                put("openingBalance", cleanBalance)
                put("openingBalanceType", openingType)
            }
            syncManager?.enqueueOperation(
                entityType = "PARTY",
                operationType = "CREATE",
                localEntityId = localId,
                payload = payload
            )
        }
        return localId
    }

    suspend fun updatePartyDetails(
        existing: PartyEntity,
        name: String,
        area: String,
        partyGroup: String,
        phone: String,
        gstin: String,
        creditLimit: Double,
        note: String,
        balance: Double = existing.balance,
        type: String = existing.type,
        openingBalance: Double? = null,
        openingBalanceType: String? = null,
        pan: String = existing.pan,
        email: String = existing.email,
        whatsappPhone: String = existing.whatsappPhone,
        contactPerson: String = existing.contactPerson,
        state: String = existing.state,
        stateCode: String = existing.stateCode,
        billingAddress: String = existing.billingAddress,
        shippingAddress: String = existing.shippingAddress,
        creditPeriodDays: Int = existing.creditPeriodDays,
        partyRole: String = existing.partyRole
    ) {
        val updatedName = name.trim().uppercase(Locale.getDefault())
        val updatedBilling = billingAddress.trim().ifBlank { area.trim().ifBlank { existing.billingAddress } }
        val updatedArea = area.trim().ifEmpty { updatedBilling.ifEmpty { existing.area } }
        val updatedGroup = partyGroup.trim().ifEmpty { existing.partyGroup }
        val updatedPhone = phone.trim()
        val updatedGstin = gstin.trim().uppercase(Locale.getDefault())
        val updatedCredit = creditLimit.coerceAtLeast(0.0)
        val resolvedStateCode = stateCode.trim().ifBlank {
            WindowsInvoiceMathEngine.extractStateCode(updatedGstin)
                ?: WindowsInvoiceMathEngine.extractStateCode(state)
                ?: existing.stateCode
        }
        val cleanPan = pan.trim().uppercase(Locale.US).ifBlank {
            if (updatedGstin.length == 15) updatedGstin.substring(2, 12) else existing.pan
        }

        // Preserve independent openingBalance vs running balance.
        // Only adjust current balance by delta in openingBalance when openingBalance is explicitly edited.
        val resolvedOpeningAmt = WindowsInvoiceMathEngine.roundMoney(abs(openingBalance ?: existing.openingBalance))
        val resolvedOpeningType = openingBalanceType?.trim()?.uppercase(Locale.US)?.ifBlank { existing.openingBalanceType }
            ?: existing.openingBalanceType

        val (finalBalance, finalType) = if (openingBalance != null || openingBalanceType != null) {
            val oldOpenSigned = if (existing.openingBalanceType.equals("TO_PAY", true)) -existing.openingBalance else existing.openingBalance
            val newOpenSigned = if (resolvedOpeningType.equals("TO_PAY", true)) -resolvedOpeningAmt else resolvedOpeningAmt
            val curSigned = when (existing.type) {
                PartyType.RECEIVABLE -> existing.balance
                PartyType.PAYABLE -> -existing.balance
                else -> 0.0
            }
            val newSigned = WindowsInvoiceMathEngine.roundMoney(curSigned + (newOpenSigned - oldOpenSigned))
            when {
                newSigned > 0.009 -> newSigned to PartyType.RECEIVABLE
                newSigned < -0.009 -> abs(newSigned) to PartyType.PAYABLE
                else -> 0.0 to PartyType.SETTLED
            }
        } else {
            val cleanBalance = if (type == PartyType.SETTLED) 0.0 else WindowsInvoiceMathEngine.roundMoney(abs(balance))
            val resolvedType = if (cleanBalance <= 0.009) PartyType.SETTLED else type
            cleanBalance to resolvedType
        }

        val resolvedRole = partyRole.trim().uppercase(Locale.US).ifBlank {
            if (finalType == PartyType.PAYABLE) "SUPPLIER" else "CUSTOMER"
        }

        val matchedGroup = dao.getPartyGroupByNormalizedName(activeCompanyIdFlow.value, updatedGroup.lowercase(Locale.US))
        dao.updateParty(
            existing.copy(
                name = updatedName,
                area = updatedArea,
                partyGroup = matchedGroup?.name ?: updatedGroup,
                partyGroupId = matchedGroup?.serverId ?: if (updatedGroup.equals(existing.partyGroup, true)) existing.partyGroupId else null,
                phone = updatedPhone,
                gstin = updatedGstin,
                creditLimit = updatedCredit,
                balance = finalBalance,
                type = finalType,
                hasActiveDot = finalType == PartyType.RECEIVABLE,
                isVerified = updatedGstin.length == 15 || finalType == PartyType.SETTLED,
                subtitleNote = note.trim(),
                updatedAt = System.currentTimeMillis(),
                syncStatus = if (isPaired()) SyncEntityStatus.PENDING else existing.syncStatus,
                openingBalance = resolvedOpeningAmt,
                openingBalanceType = resolvedOpeningType,
                pan = cleanPan,
                email = email.trim(),
                whatsappPhone = whatsappPhone.trim(),
                contactPerson = contactPerson.trim(),
                state = state.trim(),
                stateCode = resolvedStateCode,
                billingAddress = updatedBilling,
                shippingAddress = shippingAddress.trim(),
                creditPeriodDays = creditPeriodDays.coerceAtLeast(0),
                partyRole = resolvedRole
            )
        )
        if (isPaired()) {
            val payload = JSONObject().apply {
                if (!existing.serverId.isNullOrBlank()) put("id", existing.serverId)
                put("name", updatedName)
                put("phone", updatedPhone)
                put("gstin", updatedGstin)
                put("pan", cleanPan)
                put("email", email.trim())
                put("whatsappPhone", whatsappPhone.trim())
                put("contactPerson", contactPerson.trim())
                put("state", state.trim())
                put("stateCode", resolvedStateCode)
                put("billingAddress", updatedBilling)
                put("shippingAddress", shippingAddress.trim())
                put("partyGroup", matchedGroup?.name ?: updatedGroup)
                if (!matchedGroup?.serverId.isNullOrBlank()) put("partyGroupId", matchedGroup?.serverId)
                else if (matchedGroup != null) put("_localPartyGroupId", matchedGroup.id)
                put("type", resolvedRole)
                put("creditLimit", updatedCredit)
                put("creditPeriodDays", creditPeriodDays.coerceAtLeast(0))
                put("openingBalance", resolvedOpeningAmt)
                put("openingBalanceType", resolvedOpeningType)
            }
            if (existing.serverId.isNullOrBlank()) {
                val updatedPending = syncManager?.updatePendingCreatePayload("PARTY", existing.id, payload, existing.firmId) ?: false
                if (!updatedPending) {
                    syncManager?.enqueueOperation(
                        entityType = "PARTY",
                        operationType = "CREATE",
                        localEntityId = existing.id,
                        payload = payload,
                        firmIdOverride = existing.firmId
                    )
                }
            } else {
                syncManager?.upsertPendingUpdatePayload(
                    entityType = "PARTY",
                    localEntityId = existing.id,
                    payload = payload,
                    serverEntityId = existing.serverId,
                    baseVersion = existing.version,
                    firmIdOverride = existing.firmId
                )
            }
        }
    }

    suspend fun setPartyActiveStatus(party: PartyEntity, isActive: Boolean) {
        val paired = isPaired()
        val updated = party.copy(
            isActive = isActive,
            syncStatus = if (paired) SyncEntityStatus.PENDING else party.syncStatus,
            updatedAt = System.currentTimeMillis()
        )
        dao.updateParty(updated)
        if (paired) {
            val payload = JSONObject().apply {
                if (!party.serverId.isNullOrBlank()) put("id", party.serverId)
                put("name", party.name)
                put("phone", party.phone)
                put("gstin", party.gstin)
                put("state", party.state)
                put("isActive", isActive)
                put("status", if (isActive) "ACTIVE" else "INACTIVE")
            }
            syncManager?.enqueueOperation(
                entityType = "PARTY",
                operationType = "UPDATE",
                localEntityId = party.id,
                payload = payload,
                serverEntityId = party.serverId,
                baseVersion = party.version
            )
        }
    }

    /**
     * Checks whether a Party can be safely deleted, matching Windows `setPartyMasterDeleted`:
     * Blocks deletion ONLY when genuine active (non-deleted, non-cancelled) vouchers OR a
     * non-zero outstanding balance exist. Deleted/cancelled historical records do NOT block.
     */
    suspend fun checkPartyDeletionProtection(party: PartyEntity): String? {
        val activeVouchers = dao.countActiveVouchersForParty(
            companyId = party.companyId,
            partyId = party.id,
            partyName = party.name
        )
        val absBal = kotlin.math.abs(party.balance)
        val hasOutstanding = absBal > 0.009
        if (activeVouchers > 0 || hasOutstanding) {
            val reasons = mutableListOf<String>()
            if (activeVouchers > 0) reasons.add("$activeVouchers active financial transaction(s)")
            if (hasOutstanding) reasons.add("outstanding balance of ₹${String.format(java.util.Locale.US, "%.2f", absBal)}")
            return "DELETION BLOCKED: Cannot delete party \"${party.name}\" because it has ${reasons.joinToString(" and ")}. You can mark the party as INACTIVE instead."
        }
        return null
    }

    /**
     * Deletes a party if no active financial dependencies remain.
     * Returns null on success, or a human-readable blocking error message if deletion is blocked.
     */
    suspend fun deleteParty(party: PartyEntity): String? {
        val blockReason = checkPartyDeletionProtection(party)
        if (blockReason != null) {
            return blockReason
        }
        if (isPaired() && !party.serverId.isNullOrBlank()) {
            dao.softDeleteParty(party.id, SyncEntityStatus.PENDING)
            val payload = JSONObject().apply {
                put("id", party.serverId)
                put("name", party.name)
            }
            syncManager?.enqueueOperation(
                entityType = "PARTY",
                operationType = "DELETE",
                localEntityId = party.id,
                payload = payload,
                serverEntityId = party.serverId,
                baseVersion = party.version
            )
        } else {
            if (isPaired()) {
                syncManager?.cancelPendingOutboxForLocalEntity("PARTY", party.id, party.firmId)
            }
            dao.deleteParty(party)
        }
        return null
    }

    // ------------------------------------------------------------------------
    // FINANCIAL VOUCHERS & LINE ITEMS
    // ------------------------------------------------------------------------

    private suspend fun buildHostItemsArray(
        computedLines: List<WindowsInvoiceMathEngine.ComputedLine>
    ): JSONArray {
        val arr = JSONArray()
        for (line in computedLines) {
            val stock = if (line.input.itemId > 0L) dao.getStockItemById(line.input.itemId) else null
            val resolvedServerItemId = line.input.serverItemId?.ifBlank { null } ?: stock?.serverId ?: ""
            arr.put(JSONObject().apply {
                put("itemId", resolvedServerItemId)
                if (line.input.itemId > 0L) put("_localItemId", line.input.itemId)
                put("name", line.input.itemName)
                put("code", line.input.itemCode.ifBlank { stock?.itemCode ?: "" })
                put("hsn", line.input.hsnCode)
                put("qty", line.input.qty)
                put("freeQty", line.input.freeQty)
                put("rate", line.input.rate)
                put("unit", line.input.unit.ifBlank { "PCS" })
                put("mrp", line.input.mrp)
                put("taxRate", line.effectiveGstRate)
                put("discountPercent", line.input.discountPercent)
                put("discountAmount", WindowsInvoiceMathEngine.roundMoney(line.lineDiscountAmount + line.extraDiscountShare))
                put("taxableAmount", line.taxableAmount)
                put("cgst", line.cgst)
                put("sgst", line.sgst)
                put("igst", line.igst)
                put("cessAmount", line.cessAmount)
                put("totalAmount", line.totalAmount)
                put("isTaxInclusive", line.isTaxInclusive)
                if (line.input.batchNo.isNotBlank()) put("batch", line.input.batchNo)
                if (line.input.expDate.isNotBlank()) put("expDate", line.input.expDate)
            })
        }
        return arr
    }

    private suspend fun persistLineItemsAndApplyStock(
        voucherId: Long,
        voucherType: String,
        voucherNumber: String,
        isoDate: String,
        companyId: Int,
        firmId: String,
        computedLines: List<WindowsInvoiceMathEngine.ComputedLine>,
        applyStock: Boolean,
        stopOnNegativeStock: Boolean
    ) {
        if (applyStock && stopOnNegativeStock && (voucherType == VoucherType.SALE || voucherType == VoucherType.DEBIT_NOTE)) {
            for (line in computedLines) {
                val stock = if (line.input.itemId > 0L) dao.getStockItemById(line.input.itemId)
                else dao.getStockItemByName(companyId, line.input.itemName)
                if (stock != null && stock.trackInventory && !stock.isService) {
                    val required = line.input.qty + line.input.freeQty
                    if (stock.stockQuantity + 1e-6 < required) {
                        throw IllegalStateException(
                            "Insufficient stock for ${stock.name} (Available: ${stock.stockQuantity}, Required: $required)"
                        )
                    }
                }
            }
        }

        dao.deleteLineItemsForVoucher(voucherId)
        val entities = computedLines.map { line ->
            val stock = if (line.input.itemId > 0L) dao.getStockItemById(line.input.itemId)
            else dao.getStockItemByName(companyId, line.input.itemName)
            VoucherLineItemEntity(
                voucherId = voucherId,
                companyId = companyId,
                firmId = firmId,
                itemId = stock?.id ?: line.input.itemId,
                serverItemId = line.input.serverItemId ?: stock?.serverId,
                itemName = line.input.itemName,
                itemCode = line.input.itemCode.ifBlank { stock?.itemCode ?: "" },
                hsnCode = line.input.hsnCode.ifBlank { stock?.hsnCode ?: "" },
                unit = line.input.unit.ifBlank { stock?.unit ?: "PCS" },
                qty = line.input.qty,
                freeQty = line.input.freeQty,
                rate = line.input.rate,
                mrp = line.input.mrp,
                discountPercent = line.input.discountPercent,
                discountAmount = WindowsInvoiceMathEngine.roundMoney(line.lineDiscountAmount + line.extraDiscountShare),
                taxableAmount = line.taxableAmount,
                gstRate = line.effectiveGstRate,
                cessRate = line.input.cessRate,
                cgst = line.cgst,
                sgst = line.sgst,
                igst = line.igst,
                cessAmount = line.cessAmount,
                totalAmount = line.totalAmount,
                isTaxInclusive = line.isTaxInclusive,
                batchNo = line.input.batchNo,
                expDate = line.input.expDate,
                serialNumbersJson = line.input.serialNumbersJson
            )
        }
        if (entities.isNotEmpty()) {
            dao.insertVoucherLineItems(entities)
        }

        if (!applyStock) return
        val direction = when (voucherType) {
            VoucherType.SALE, VoucherType.DEBIT_NOTE -> -1.0
            VoucherType.PURCHASE, VoucherType.CREDIT_NOTE -> 1.0
            else -> 0.0
        }
        if (direction == 0.0) return

        val movementType = when (voucherType) {
            VoucherType.SALE -> "SALE"
            VoucherType.PURCHASE -> "PURCHASE"
            VoucherType.CREDIT_NOTE -> "SALES_RETURN"
            VoucherType.DEBIT_NOTE -> "PURCHASE_RETURN"
            else -> "ADJUSTMENT"
        }

        for (line in computedLines) {
            val stock = if (line.input.itemId > 0L) dao.getStockItemById(line.input.itemId)
            else dao.getStockItemByName(companyId, line.input.itemName)
            if (stock != null && stock.trackInventory && !stock.isService) {
                val delta = direction * (line.input.qty + line.input.freeQty)
                val rawUpdated = stock.stockQuantity + delta
                val updatedStock = if (stopOnNegativeStock) rawUpdated.coerceAtLeast(0.0) else rawUpdated
                dao.updateStockItem(
                    stock.copy(
                        stockQuantity = updatedStock,
                        quantity = updatedStock.roundToInt()
                    )
                )
                dao.insertStockMovement(
                    StockMovementEntity(
                        companyId = companyId,
                        firmId = firmId,
                        itemId = stock.id,
                        serverItemId = stock.serverId,
                        itemName = stock.name,
                        movementType = if (delta >= 0.0) "IN" else "OUT",
                        quantity = abs(delta),
                        unitRate = line.input.rate,
                        sourceDocumentType = movementType,
                        sourceDocumentId = voucherId,
                        sourceDocNumber = voucherNumber,
                        balanceAfter = updatedStock,
                        remarks = "$movementType $voucherNumber ($isoDate)"
                    )
                )
            }
        }
    }

    private suspend fun reverseStockForVoucher(voucher: VoucherEntity) {
        val existingLines = dao.getLineItemsForVoucher(voucher.id)
        if (existingLines.isEmpty()) return
        val reverseDir = when (voucher.voucherType) {
            VoucherType.SALE, VoucherType.DEBIT_NOTE -> 1.0
            VoucherType.PURCHASE, VoucherType.CREDIT_NOTE -> -1.0
            else -> 0.0
        }
        if (reverseDir == 0.0) return
        val iso = DateAndSeriesUtils.todayIsoDate()
        for (line in existingLines) {
            val stock = if (line.itemId > 0L) dao.getStockItemById(line.itemId)
            else dao.getStockItemByName(voucher.companyId, line.itemName)
            if (stock != null && stock.trackInventory && !stock.isService) {
                val delta = reverseDir * (line.qty + line.freeQty)
                val updatedStock = stock.stockQuantity + delta
                dao.updateStockItem(
                    stock.copy(
                        stockQuantity = updatedStock,
                        quantity = updatedStock.roundToInt()
                    )
                )
                dao.insertStockMovement(
                    StockMovementEntity(
                        companyId = voucher.companyId,
                        firmId = voucher.firmId,
                        itemId = stock.id,
                        serverItemId = stock.serverId,
                        itemName = stock.name,
                        movementType = if (delta >= 0.0) "IN" else "OUT",
                        quantity = abs(delta),
                        unitRate = line.rate,
                        sourceDocumentType = "REVERSAL",
                        sourceDocumentId = voucher.id,
                        sourceDocNumber = voucher.voucherNumber,
                        balanceAfter = updatedStock,
                        remarks = "Reversed ${voucher.voucherType} ${voucher.voucherNumber} ($iso)"
                    )
                )
            }
        }
    }

    private suspend fun resolveInterState(
        party: PartyEntity?,
        placeOfSupply: String,
        settings: FirmSettingsEntity
    ): Boolean {
        val firm = getCachedFirm(activeFirmId())
        val supState = firm?.stateCode?.ifBlank { firm.state.ifBlank { firm.address } }?.ifBlank { localCompanyState } ?: localCompanyState
        val supGstin = firm?.gstin?.ifBlank { localCompanyGstin } ?: localCompanyGstin
        return WindowsInvoiceMathEngine.determineIsInterState(
            supplierState = supState,
            supplierGstin = supGstin,
            placeOfSupply = placeOfSupply.ifBlank { party?.stateCode?.ifBlank { party.state } ?: "" },
            partyGstin = party?.gstin ?: "",
            enablePosDetermination = settings.enablePosDetermination
        )
    }

    suspend fun recordVoucher(
        party: PartyEntity?,
        partyNameFallback: String,
        voucherType: String,
        amount: Double,
        gstPercent: Int,
        note: String
    ) {
        when (voucherType) {
            VoucherType.SALE -> saveSaleInvoice(
                existingVoucher = null,
                party = party,
                invoiceNumber = "",
                dateLabel = todayLabel(),
                timeLabel = nowTimeLabel(),
                totalAmount = amount,
                receivedAmount = 0.0,
                gstPercent = gstPercent,
                paymentType = "CREDIT",
                notes = note,
                partyNameFallback = partyNameFallback
            )
            VoucherType.PURCHASE -> savePurchaseVoucher(
                party = party,
                billNumber = "",
                dateLabel = todayLabel(),
                timeLabel = nowTimeLabel(),
                totalAmount = amount,
                paidAmount = 0.0,
                gstPercent = gstPercent,
                paymentType = "CREDIT",
                notes = note,
                existingVoucher = null,
                partyNameFallback = partyNameFallback
            )
            VoucherType.PAY_IN -> recordPaymentIn(
                existingVoucher = null,
                party = party,
                partyNameFallback = partyNameFallback,
                voucherNumber = "",
                dateLabel = todayLabel(),
                receivedAmount = amount,
                discountAmount = 0.0,
                paymentMode = "UPI",
                linkedInvoice = null,
                remarks = note
            )
            else -> recordPaymentOut(
                existingVoucher = null,
                party = party,
                partyNameFallback = partyNameFallback,
                voucherNumber = "",
                dateLabel = todayLabel(),
                paidAmount = amount,
                discountAmount = 0.0,
                paymentMode = "NEFT",
                linkedBill = null,
                remarks = note
            )
        }
    }

    suspend fun saveSaleInvoice(
        existingVoucher: VoucherEntity?,
        party: PartyEntity?,
        invoiceNumber: String,
        dateLabel: String,
        timeLabel: String,
        totalAmount: Double,
        receivedAmount: Double,
        gstPercent: Int,
        paymentType: String,
        notes: String,
        lineItems: List<WindowsInvoiceMathEngine.LineInput> = emptyList(),
        extraDiscPct: Double = 0.0,
        extraDiscAmt: Double = 0.0,
        discountType: String = "PRE_TAX",
        additionalCharges: Double = 0.0,
        loyaltyDiscount: Double = 0.0,
        placeOfSupply: String = "",
        isRcm: Boolean = false,
        partyNameFallback: String = ""
    ) {
        requireFiniteNonNegative(totalAmount, "totalAmount")
        requireFiniteNonNegative(receivedAmount, "receivedAmount")
        requireFinite(extraDiscPct, "extraDiscPct")
        requireFinite(extraDiscAmt, "extraDiscAmt")
        requireFinite(additionalCharges, "additionalCharges")
        requireFinite(loyaltyDiscount, "loyaltyDiscount")

        val settings = getFirmSettingsSync()
        val cid = party?.companyId ?: activeCompanyIdFlow.value
        val firmId = activeFirmId()
        val (resolvedDateLabel, resolvedIso) = validateAndResolveDate(dateLabel, existingVoucher?.dateLabel ?: todayLabel())
        val resolvedTime = timeLabel.ifBlank { existingVoucher?.timeLabel ?: nowTimeLabel() }
        val isInterState = resolveInterState(party, placeOfSupply, settings)

        val computed = if (lineItems.isNotEmpty()) {
            WindowsInvoiceMathEngine.calculateInvoiceTotals(
                lines = lineItems,
                config = WindowsInvoiceMathEngine.InvoiceMathConfig(
                    isTaxActive = settings.enableGstBilling,
                    isComposition = settings.compositionScheme,
                    isRcm = isRcm,
                    isPurchase = false,
                    isInterState = isInterState,
                    taxInclusiveDefault = settings.taxInclusiveDefault,
                    extraDiscPct = extraDiscPct,
                    extraDiscAmt = extraDiscAmt,
                    discountType = discountType,
                    additionalCharges = additionalCharges,
                    loyaltyDiscount = loyaltyDiscount,
                    roundOffEnabled = settings.roundOffEnabled,
                    roundOffMethod = settings.roundOffMethod,
                    roundOffStep = settings.roundOffStep
                )
            )
        } else null

        val cleanTotal = computed?.payableToParty ?: WindowsInvoiceMathEngine.roundMoney(abs(totalAmount))
        val cleanReceived = WindowsInvoiceMathEngine.roundMoney(receivedAmount.coerceIn(0.0, cleanTotal))
        val remaining = WindowsInvoiceMathEngine.roundMoney((cleanTotal - cleanReceived).coerceAtLeast(0.0))
        val effectiveGstRate = computed?.dominantGstRate ?: if (settings.enableGstBilling && !settings.compositionScheme) gstPercent else 0
        val taxableVal = computed?.taxableValue ?: WindowsInvoiceMathEngine.roundMoney(
            if (effectiveGstRate > 0) cleanTotal / (1.0 + effectiveGstRate / 100.0) else cleanTotal
        )
        val totalGstVal = computed?.totalGst ?: WindowsInvoiceMathEngine.roundMoney((cleanTotal - taxableVal).coerceAtLeast(0.0))
        val halfIntraGst = kotlin.math.floor((totalGstVal / 2.0) * 100.0 + 1e-9) / 100.0
        val cgstVal = computed?.cgst ?: if (isInterState) 0.0 else halfIntraGst
        val sgstVal = computed?.sgst ?: if (isInterState) 0.0 else WindowsInvoiceMathEngine.roundMoney((totalGstVal - halfIntraGst).coerceAtLeast(0.0))
        val igstVal = computed?.igst ?: if (isInterState) totalGstVal else 0.0
        val cessVal = computed?.cessAmount ?: 0.0
        val discTotal = computed?.totalDiscount ?: 0.0
        val roundOffVal = computed?.roundOff ?: 0.0
        val isBillOfSupply = computed?.isBillOfSupply ?: (settings.compositionScheme || !settings.enableGstBilling)

        val status = when {
            remaining <= 0.009 -> "PAID"
            cleanReceived > 0.0 -> "PARTIAL"
            else -> "UNPAID"
        }
        val cleanPayMode = paymentType.ifBlank { if (cleanReceived > 0.0) "CASH" else "CREDIT" }
        val summaryNote = notes.trim().ifBlank {
            if (remaining <= 0.009) "Cleared via $cleanPayMode" else "$cleanPayMode • Credit"
        }
        val resolvedPartyName = party?.name ?: partyNameFallback.trim().uppercase(Locale.getDefault()).ifBlank { "CASH CUSTOMER" }

        runInTransaction {
            val guardExistingVouchers = dao.observeVouchersByCompany(cid).first()
            val guardRes = com.example.domain.WindowsAccountingGuard.validateVoucherWrite(
                voucherType = VoucherType.SALE,
                isoDate = resolvedIso,
                amount = cleanTotal,
                paymentMode = cleanPayMode,
                candidateDocNo = invoiceNumber.trim(),
                settings = settings,
                existingVouchers = guardExistingVouchers,
                editingVoucher = existingVoucher,
                isPaired = isPaired()
            )
            if (!guardRes.allowed) {
                throw IllegalStateException(guardRes.message ?: "Blocked by accounting guard (${guardRes.errorCode})")
            }

            if (existingVoucher != null) {
                if (isPaired() && !existingVoucher.serverId.isNullOrBlank()) {
                    throw IllegalStateException("Synced posted sales invoices are immutable on Windows Host. Issue a Credit Note or cancel & recreate.")
                }
                // Pre-validate negative stock BEFORE mutating any rows so failed edits never leave partial stock reversals
                if (computed != null && settings.stopSaleOnNegativeStock) {
                    val prevLines = dao.getLineItemsForVoucher(existingVoucher.id)
                    for (line in computed.lines) {
                        val stock = if (line.input.itemId > 0L) dao.getStockItemById(line.input.itemId)
                        else dao.getStockItemByName(cid, line.input.itemName)
                        if (stock != null && stock.trackInventory && !stock.isService) {
                            val prevQty = prevLines
                                .filter { (line.input.itemId > 0L && it.itemId == line.input.itemId) || it.itemName.equals(line.input.itemName, ignoreCase = true) }
                                .sumOf { it.qty + it.freeQty }
                            val effectiveAvailable = stock.stockQuantity + prevQty
                            val required = line.input.qty + line.input.freeQty
                            if (effectiveAvailable + 1e-6 < required) {
                                throw IllegalStateException(
                                    "Insufficient stock for '${stock.name}': available ${"%.2f".format(effectiveAvailable)} ${stock.unit}, required ${"%.2f".format(required)} ${stock.unit}."
                                )
                            }
                        }
                    }
                }
                if (computed != null) {
                    reverseStockForVoucher(existingVoucher)
                }
                val updated = existingVoucher.copy(
                    partyId = party?.id ?: existingVoucher.partyId,
                    partyName = resolvedPartyName,
                    voucherNumber = invoiceNumber.trim().ifBlank { existingVoucher.voucherNumber },
                    amount = cleanTotal,
                    remainingBalance = remaining,
                    gstPercent = effectiveGstRate,
                    dateLabel = resolvedDateLabel,
                    timeLabel = resolvedTime,
                    status = status,
                    note = summaryNote,
                    isoDate = resolvedIso,
                    partyGstin = party?.gstin ?: existingVoucher.partyGstin,
                    placeOfSupply = placeOfSupply.ifBlank { existingVoucher.placeOfSupply },
                    isInterState = isInterState,
                    taxableValue = taxableVal,
                    cgst = cgstVal,
                    sgst = sgstVal,
                    igst = igstVal,
                    cessAmount = cessVal,
                    discountAmount = discTotal,
                    extraDiscPct = extraDiscPct,
                    extraDiscAmt = extraDiscAmt,
                    discountType = discountType,
                    additionalCharges = additionalCharges,
                    loyaltyDiscount = loyaltyDiscount,
                    roundOff = roundOffVal,
                    paidAmount = cleanReceived,
                    paymentMode = cleanPayMode,
                    isRcm = isRcm,
                    isBillOfSupply = isBillOfSupply,
                    syncStatus = if (isPaired()) SyncEntityStatus.PENDING else existingVoucher.syncStatus
                )
                dao.updateVoucher(updated)
                if (computed != null) {
                    persistLineItemsAndApplyStock(
                        voucherId = updated.id,
                        voucherType = VoucherType.SALE,
                        voucherNumber = updated.voucherNumber,
                        isoDate = resolvedIso,
                        companyId = cid,
                        firmId = firmId,
                        computedLines = computed.lines,
                        applyStock = true,
                        stopOnNegativeStock = settings.stopSaleOnNegativeStock
                    )
                }
                postJournalForVoucher(updated)
                PartyOutstandingEngine.reconcileCompanyPartiesInDb(dao, cid)
                if (isPaired()) {
                    val payload = JSONObject().apply {
                        put("invoiceNo", existingVoucher.officialDocNo ?: updated.voucherNumber)
                        put("partyId", party?.serverId ?: "")
                        if (party != null) put("_localPartyId", party.id)
                        put("partyName", resolvedPartyName)
                        put("date", resolvedIso)
                        put("placeOfSupply", placeOfSupply.ifBlank { party?.state ?: "" })
                        put("isInterState", isInterState)
                        put("isRcm", isRcm)
                        put("isBillOfSupply", isBillOfSupply)
                        put("taxableValue", taxableVal)
                        put("cgst", cgstVal)
                        put("sgst", sgstVal)
                        put("igst", igstVal)
                        put("cessAmount", cessVal)
                        put("discountAmount", discTotal)
                        put("extraDiscPct", extraDiscPct)
                        put("extraDiscAmt", extraDiscAmt)
                        put("discountType", discountType)
                        put("billDiscountType", discountType)
                        put("additionalCharges", additionalCharges)
                        put("additionalChargeAmount", additionalCharges)
                        put("loyaltyDiscount", loyaltyDiscount)
                        put("loyaltyDiscountAmount", loyaltyDiscount)
                        put("roundOff", roundOffVal)
                        put("grandTotal", cleanTotal)
                        put("paidAmount", cleanReceived)
                        put("gstRate", effectiveGstRate)
                        put("paymentMode", cleanPayMode)
                        put("notes", summaryNote)
                        if (!existingVoucher.localTempRef.isNullOrBlank()) put("localTempRef", existingVoucher.localTempRef)
                        if (computed != null) put("items", buildHostItemsArray(computed.lines))
                    }
                    val updatedPending = syncManager?.updatePendingCreatePayload("SALES_INVOICE", updated.id, payload) ?: false
                    if (!updatedPending) {
                        syncManager?.enqueueOperation(
                            entityType = "SALES_INVOICE",
                            operationType = "CREATE",
                            localEntityId = updated.id,
                            payload = payload,
                            localTempRef = existingVoucher.localTempRef
                        )
                    }
                }
            } else {
                // Check stock BEFORE inserting voucher when stopSaleOnNegativeStock is enabled
                if (computed != null && settings.stopSaleOnNegativeStock) {
                    for (line in computed.lines) {
                        val stock = if (line.input.itemId > 0L) dao.getStockItemById(line.input.itemId)
                        else dao.getStockItemByName(cid, line.input.itemName)
                        if (stock != null && stock.trackInventory && !stock.isService) {
                            val required = line.input.qty + line.input.freeQty
                            if (stock.stockQuantity + 1e-6 < required) {
                                throw IllegalStateException(
                                    "Insufficient stock for ${stock.name} (Available: ${stock.stockQuantity}, Required: $required)"
                                )
                            }
                        }
                    }
                }

                val paired = isPaired()
                val existingVouchers = guardExistingVouchers
                val tempRef = if (paired) syncManager?.generateOfflineTempRef("SALE") else null
                val hostSeriesHint = DateAndSeriesUtils.hostBaseSeriesHint(VoucherType.SALE, settings, existingVouchers)
                val displayDocNo = tempRef ?: invoiceNumber.trim().ifBlank {
                    DateAndSeriesUtils.nextLocalSequentialNumber(VoucherType.SALE, settings, existingVouchers)
                }
                val voucherToInsert = VoucherEntity(
                    companyId = cid,
                    partyId = party?.id ?: 0L,
                    partyName = resolvedPartyName,
                    voucherType = VoucherType.SALE,
                    voucherNumber = displayDocNo,
                    amount = cleanTotal,
                    remainingBalance = remaining,
                    gstPercent = effectiveGstRate,
                    dateLabel = resolvedDateLabel,
                    timeLabel = resolvedTime,
                    status = status,
                    note = summaryNote,
                    firmId = firmId,
                    localTempRef = tempRef,
                    syncStatus = if (paired) SyncEntityStatus.PENDING else SyncEntityStatus.LOCAL_ONLY,
                    isoDate = resolvedIso,
                    partyGstin = party?.gstin ?: "",
                    placeOfSupply = placeOfSupply.ifBlank { party?.state ?: "" },
                    isInterState = isInterState,
                    taxableValue = taxableVal,
                    cgst = cgstVal,
                    sgst = sgstVal,
                    igst = igstVal,
                    cessAmount = cessVal,
                    discountAmount = discTotal,
                    extraDiscPct = extraDiscPct,
                    extraDiscAmt = extraDiscAmt,
                    discountType = discountType,
                    additionalCharges = additionalCharges,
                    loyaltyDiscount = loyaltyDiscount,
                    roundOff = roundOffVal,
                    paidAmount = cleanReceived,
                    paymentMode = cleanPayMode,
                    isRcm = isRcm,
                    isBillOfSupply = isBillOfSupply
                )
                val localVoucherId = dao.insertVoucher(voucherToInsert)
                val savedVoucher = voucherToInsert.copy(id = localVoucherId)

                if (computed != null) {
                    persistLineItemsAndApplyStock(
                        voucherId = localVoucherId,
                        voucherType = VoucherType.SALE,
                        voucherNumber = displayDocNo,
                        isoDate = resolvedIso,
                        companyId = cid,
                        firmId = firmId,
                        computedLines = computed.lines,
                        applyStock = true,
                        stopOnNegativeStock = false // Already validated above
                    )
                }
                postJournalForVoucher(savedVoucher)

                if (paired) {
                    val payload = JSONObject().apply {
                        put("invoiceNo", hostSeriesHint)
                        put("partyId", party?.serverId ?: "")
                        if (party != null) put("_localPartyId", party.id)
                        put("partyName", resolvedPartyName)
                        put("date", resolvedIso)
                        put("placeOfSupply", placeOfSupply.ifBlank { party?.state ?: "" })
                        put("isInterState", isInterState)
                        put("isRcm", isRcm)
                        put("isBillOfSupply", isBillOfSupply)
                        put("taxableValue", taxableVal)
                        put("cgst", cgstVal)
                        put("sgst", sgstVal)
                        put("igst", igstVal)
                        put("cessAmount", cessVal)
                        put("discountAmount", discTotal)
                        put("extraDiscPct", extraDiscPct)
                        put("extraDiscAmt", extraDiscAmt)
                        put("discountType", discountType)
                        put("billDiscountType", discountType)
                        put("additionalCharges", additionalCharges)
                        put("additionalChargeAmount", additionalCharges)
                        put("loyaltyDiscount", loyaltyDiscount)
                        put("loyaltyDiscountAmount", loyaltyDiscount)
                        put("roundOff", roundOffVal)
                        put("grandTotal", cleanTotal)
                        put("paidAmount", cleanReceived)
                        put("gstRate", effectiveGstRate)
                        put("paymentMode", cleanPayMode)
                        put("notes", summaryNote)
                        if (!tempRef.isNullOrBlank()) put("localTempRef", tempRef)
                        if (computed != null) put("items", buildHostItemsArray(computed.lines))
                    }
                    syncManager?.enqueueOperation(
                        entityType = "SALES_INVOICE",
                        operationType = "CREATE",
                        localEntityId = localVoucherId,
                        payload = payload,
                        localTempRef = tempRef
                    )
                }
                PartyOutstandingEngine.reconcileCompanyPartiesInDb(dao, cid)
            }
        }
    }

    suspend fun saveEstimate(
        existingVoucher: VoucherEntity?,
        party: PartyEntity?,
        estimateNumber: String,
        dateLabel: String,
        timeLabel: String,
        totalAmount: Double,
        gstPercent: Int,
        notes: String
    ) {
        saveSalesDoc(
            mode = SalesDocMode.ESTIMATE,
            existingVoucher = existingVoucher,
            party = party,
            docNumber = estimateNumber,
            dateLabel = dateLabel,
            timeLabel = timeLabel,
            totalAmount = totalAmount,
            receivedAmount = 0.0,
            gstPercent = gstPercent,
            paymentType = "",
            notes = notes
        )
    }

    suspend fun saveSalesDoc(
        mode: SalesDocMode,
        existingVoucher: VoucherEntity?,
        party: PartyEntity?,
        docNumber: String,
        dateLabel: String,
        timeLabel: String,
        totalAmount: Double,
        receivedAmount: Double,
        gstPercent: Int,
        paymentType: String,
        notes: String,
        lineItems: List<WindowsInvoiceMathEngine.LineInput> = emptyList(),
        extraDiscPct: Double = 0.0,
        extraDiscAmt: Double = 0.0,
        discountType: String = "PRE_TAX",
        additionalCharges: Double = 0.0,
        loyaltyDiscount: Double = 0.0,
        placeOfSupply: String = "",
        isRcm: Boolean = false,
        linkedDocNo: String = "",
        supplierInvoiceNo: String = "",
        supplierInvoiceDate: String = ""
    ) {
        val supInvMatch = if (supplierInvoiceNo.isBlank()) {
            Regex("""Sup Inv:\s*([^(\n•]+?)\s*\(([^)\n•]+)\)""").find(notes)
        } else null
        val resolvedSupInvNo = supplierInvoiceNo.ifBlank { supInvMatch?.groupValues?.getOrNull(1)?.trim().orEmpty() }
        val resolvedSupInvDate = supplierInvoiceDate.ifBlank { supInvMatch?.groupValues?.getOrNull(2)?.trim().orEmpty() }
        if (mode == SalesDocMode.SALE) {
            saveSaleInvoice(
                existingVoucher = existingVoucher,
                party = party,
                invoiceNumber = docNumber,
                dateLabel = dateLabel,
                timeLabel = timeLabel,
                totalAmount = totalAmount,
                receivedAmount = receivedAmount,
                gstPercent = gstPercent,
                paymentType = paymentType,
                notes = notes,
                lineItems = lineItems,
                extraDiscPct = extraDiscPct,
                extraDiscAmt = extraDiscAmt,
                discountType = discountType,
                additionalCharges = additionalCharges,
                loyaltyDiscount = loyaltyDiscount,
                placeOfSupply = placeOfSupply,
                isRcm = isRcm
            )
            return
        }
        if (mode == SalesDocMode.PURCHASE) {
            savePurchaseVoucher(
                party = party,
                billNumber = docNumber,
                dateLabel = dateLabel,
                timeLabel = timeLabel,
                totalAmount = totalAmount,
                paidAmount = receivedAmount,
                gstPercent = gstPercent,
                paymentType = paymentType,
                notes = notes,
                existingVoucher = existingVoucher,
                lineItems = lineItems,
                extraDiscPct = extraDiscPct,
                extraDiscAmt = extraDiscAmt,
                discountType = discountType,
                additionalCharges = additionalCharges,
                placeOfSupply = placeOfSupply,
                isRcm = isRcm,
                supplierInvoiceNo = resolvedSupInvNo,
                supplierInvoiceDate = resolvedSupInvDate
            )
            return
        }

        requireFiniteNonNegative(totalAmount, "totalAmount")
        requireFiniteNonNegative(receivedAmount, "receivedAmount")
        requireFinite(extraDiscPct, "extraDiscPct")
        requireFinite(extraDiscAmt, "extraDiscAmt")
        requireFinite(additionalCharges, "additionalCharges")
        requireFinite(loyaltyDiscount, "loyaltyDiscount")

        val settings = getFirmSettingsSync()
        val cid = party?.companyId ?: activeCompanyIdFlow.value
        val firmId = activeFirmId()
        val (resolvedDateLabel, resolvedIso) = validateAndResolveDate(dateLabel, existingVoucher?.dateLabel ?: todayLabel())
        val resolvedTime = timeLabel.ifBlank { existingVoucher?.timeLabel ?: nowTimeLabel() }
        val isInterState = resolveInterState(party, placeOfSupply, settings)

        val computed = if (lineItems.isNotEmpty()) {
            WindowsInvoiceMathEngine.calculateInvoiceTotals(
                lines = lineItems,
                config = WindowsInvoiceMathEngine.InvoiceMathConfig(
                    isTaxActive = settings.enableGstBilling,
                    isComposition = settings.compositionScheme,
                    isRcm = isRcm,
                    isPurchase = mode.isPurchase,
                    isInterState = isInterState,
                    taxInclusiveDefault = settings.taxInclusiveDefault,
                    extraDiscPct = extraDiscPct,
                    extraDiscAmt = extraDiscAmt,
                    discountType = discountType,
                    additionalCharges = additionalCharges,
                    loyaltyDiscount = loyaltyDiscount,
                    roundOffEnabled = settings.roundOffEnabled,
                    roundOffMethod = settings.roundOffMethod,
                    roundOffStep = settings.roundOffStep
                )
            )
        } else null

        val cleanTotal = computed?.payableToParty ?: WindowsInvoiceMathEngine.roundMoney(abs(totalAmount))
        val effectiveGstRate = computed?.dominantGstRate ?: if (settings.enableGstBilling && !settings.compositionScheme) gstPercent else 0
        val taxableVal = computed?.taxableValue ?: WindowsInvoiceMathEngine.roundMoney(
            if (effectiveGstRate > 0) cleanTotal / (1.0 + effectiveGstRate / 100.0) else cleanTotal
        )
        val totalGstVal = computed?.totalGst ?: WindowsInvoiceMathEngine.roundMoney((cleanTotal - taxableVal).coerceAtLeast(0.0))
        val halfIntraGst = kotlin.math.floor((totalGstVal / 2.0) * 100.0 + 1e-9) / 100.0
        val cgstVal = computed?.cgst ?: if (isInterState) 0.0 else halfIntraGst
        val sgstVal = computed?.sgst ?: if (isInterState) 0.0 else WindowsInvoiceMathEngine.roundMoney((totalGstVal - halfIntraGst).coerceAtLeast(0.0))
        val igstVal = computed?.igst ?: if (isInterState) totalGstVal else 0.0
        val cessVal = computed?.cessAmount ?: 0.0
        val roundOffVal = computed?.roundOff ?: 0.0

        if (mode.isCreditNote) {
            val isDebitNote = mode.isPurchase
            val cleanRefunded = WindowsInvoiceMathEngine.roundMoney(receivedAmount.coerceIn(0.0, cleanTotal))
            val remainingCredit = WindowsInvoiceMathEngine.roundMoney((cleanTotal - cleanRefunded).coerceAtLeast(0.0))
            val status = when {
                remainingCredit <= 0.009 -> "SETTLED"
                cleanRefunded > 0.0 -> "PARTIAL"
                else -> "OPEN"
            }
            val defaultNote = if (remainingCredit <= 0.009) {
                "Refunded via ${paymentType.ifBlank { "Cash" }}"
            } else if (isDebitNote) {
                "Debit adjusted against Supplier A/c"
            } else {
                "Credit adjusted against Party A/c"
            }
            val summaryNote = notes.trim().ifBlank { defaultNote }
            val resolvedPartyName = party?.name ?: if (isDebitNote) "CASH SUPPLIER" else "CASH CUSTOMER"
            val cleanPayMode = paymentType.ifBlank { if (cleanRefunded > 0.0) "CASH" else "CREDIT" }

            runInTransaction {
                val guardExistingVouchers = dao.observeVouchersByCompany(cid).first()
                val guardRes = com.example.domain.WindowsAccountingGuard.validateVoucherWrite(
                    voucherType = mode.voucherType,
                    isoDate = resolvedIso,
                    amount = cleanTotal,
                    paymentMode = cleanPayMode,
                    candidateDocNo = docNumber.trim(),
                    settings = settings,
                    existingVouchers = guardExistingVouchers,
                    editingVoucher = existingVoucher,
                    isPaired = isPaired()
                )
                if (!guardRes.allowed) {
                    throw IllegalStateException(guardRes.message ?: "Blocked by accounting guard (${guardRes.errorCode})")
                }

                if (existingVoucher != null) {
                    val paired = isPaired()
                    if (computed != null && settings.stopSaleOnNegativeStock) {
                        val prevLines = dao.getLineItemsForVoucher(existingVoucher.id)
                        for (line in computed.lines) {
                            val stock = if (line.input.itemId > 0L) dao.getStockItemById(line.input.itemId)
                            else dao.getStockItemByName(cid, line.input.itemName)
                            if (stock != null && stock.trackInventory && !stock.isService) {
                                val prevQty = prevLines
                                    .filter { (line.input.itemId > 0L && it.itemId == line.input.itemId) || it.itemName.equals(line.input.itemName, ignoreCase = true) }
                                    .sumOf { it.qty + it.freeQty }
                                val newQty = line.input.qty + line.input.freeQty
                                val effectiveAfter = if (isDebitNote) {
                                    stock.stockQuantity + prevQty - newQty
                                } else {
                                    stock.stockQuantity - prevQty + newQty
                                }
                                if (effectiveAfter < -1e-6) {
                                    throw IllegalStateException(
                                        "Insufficient stock for ${stock.name} to apply this change (Projected: ${"%.2f".format(effectiveAfter)} ${stock.unit})."
                                    )
                                }
                            }
                        }
                    }
                    if (computed != null) reverseStockForVoucher(existingVoucher)
                val updated = existingVoucher.copy(
                    partyId = party?.id ?: existingVoucher.partyId,
                    partyName = resolvedPartyName,
                    voucherType = mode.voucherType,
                    voucherNumber = docNumber.trim().ifBlank { existingVoucher.voucherNumber },
                    amount = cleanTotal,
                    remainingBalance = remainingCredit,
                    gstPercent = effectiveGstRate,
                    dateLabel = resolvedDateLabel,
                    timeLabel = resolvedTime,
                    status = status,
                    note = summaryNote,
                    isoDate = resolvedIso,
                    partyGstin = party?.gstin ?: existingVoucher.partyGstin,
                    placeOfSupply = placeOfSupply.ifBlank { existingVoucher.placeOfSupply },
                    isInterState = isInterState,
                    taxableValue = taxableVal,
                    cgst = cgstVal,
                    sgst = sgstVal,
                    igst = igstVal,
                    cessAmount = cessVal,
                    roundOff = roundOffVal,
                    paidAmount = cleanRefunded,
                    paymentMode = cleanPayMode,
                    linkedDocNo = linkedDocNo.ifBlank { existingVoucher.linkedDocNo },
                    syncStatus = if (paired) SyncEntityStatus.PENDING else existingVoucher.syncStatus
                )
                dao.updateVoucher(updated)
                if (computed != null) {
                    persistLineItemsAndApplyStock(
                        voucherId = updated.id,
                        voucherType = mode.voucherType,
                        voucherNumber = updated.voucherNumber,
                        isoDate = resolvedIso,
                        companyId = cid,
                        firmId = firmId,
                        computedLines = computed.lines,
                        applyStock = true,
                        stopOnNegativeStock = settings.stopSaleOnNegativeStock
                    )
                }
                postJournalForVoucher(updated)
                PartyOutstandingEngine.reconcileCompanyPartiesInDb(dao, cid)
                if (paired) {
                    val entityType = if (isDebitNote) "DEBIT_NOTE" else "CREDIT_NOTE"
                    val payload = JSONObject().apply {
                        if (!existingVoucher.serverId.isNullOrBlank()) put("id", existingVoucher.serverId)
                        put("refNo", existingVoucher.officialDocNo ?: updated.voucherNumber)
                        put("partyId", party?.serverId ?: "")
                        if (party != null) put("_localPartyId", party.id)
                        put("partyName", resolvedPartyName)
                        put("date", resolvedIso)
                        put("isInterState", isInterState)
                        put("taxableValue", taxableVal)
                        put("cgst", cgstVal)
                        put("sgst", sgstVal)
                        put("igst", igstVal)
                        put("cessAmount", cessVal)
                        put("roundOff", roundOffVal)
                        put("grandTotal", cleanTotal)
                        put("gstRate", effectiveGstRate)
                        put("paidAmount", cleanRefunded)
                        put("paymentMode", cleanPayMode)
                        put("notes", summaryNote)
                        put("reason", summaryNote)
                        if (updated.linkedDocNo.isNotBlank()) {
                            if (isDebitNote) put("originalBillNo", updated.linkedDocNo)
                            else put("originalInvoiceNo", updated.linkedDocNo)
                        }
                        if (computed != null) put("items", buildHostItemsArray(computed.lines))
                    }
                    if (existingVoucher.serverId.isNullOrBlank()) {
                        val updatedPending = syncManager?.updatePendingCreatePayload(entityType, updated.id, payload, firmId) ?: false
                        if (!updatedPending) {
                            syncManager?.enqueueOperation(entityType, "CREATE", updated.id, payload, localTempRef = existingVoucher.localTempRef, firmIdOverride = firmId)
                        }
                    } else {
                        syncManager?.upsertPendingUpdatePayload(entityType, updated.id, payload, serverEntityId = existingVoucher.serverId, baseVersion = existingVoucher.version, firmIdOverride = firmId)
                    }
                }
            } else {
                if (isDebitNote && computed != null && settings.stopSaleOnNegativeStock) {
                    for (line in computed.lines) {
                        val stock = if (line.input.itemId > 0L) dao.getStockItemById(line.input.itemId)
                        else dao.getStockItemByName(cid, line.input.itemName)
                        if (stock != null && stock.trackInventory && !stock.isService) {
                            val required = line.input.qty + line.input.freeQty
                            if (stock.stockQuantity + 1e-6 < required) {
                                throw IllegalStateException(
                                    "Insufficient stock for ${stock.name} (Available: ${stock.stockQuantity}, Required: $required)"
                                )
                            }
                        }
                    }
                }
                val paired = isPaired()
                val existingVouchers = dao.observeVouchersByCompany(cid).first()
                val tempRef = if (paired) syncManager?.generateOfflineTempRef(if (isDebitNote) "DN" else "CN") else null
                val hostHint = DateAndSeriesUtils.hostBaseSeriesHint(mode.voucherType, settings, existingVouchers)
                val displayDocNo = tempRef ?: docNumber.trim().ifBlank {
                    DateAndSeriesUtils.nextLocalSequentialNumber(mode.voucherType, settings, existingVouchers)
                }
                val toInsert = VoucherEntity(
                    companyId = cid,
                    partyId = party?.id ?: 0L,
                    partyName = resolvedPartyName,
                    voucherType = mode.voucherType,
                    voucherNumber = displayDocNo,
                    amount = cleanTotal,
                    remainingBalance = remainingCredit,
                    gstPercent = effectiveGstRate,
                    dateLabel = resolvedDateLabel,
                    timeLabel = resolvedTime,
                    status = status,
                    note = summaryNote,
                    firmId = firmId,
                    localTempRef = tempRef,
                    syncStatus = if (paired) SyncEntityStatus.PENDING else SyncEntityStatus.LOCAL_ONLY,
                    isoDate = resolvedIso,
                    partyGstin = party?.gstin ?: "",
                    placeOfSupply = placeOfSupply.ifBlank { party?.state ?: "" },
                    isInterState = isInterState,
                    taxableValue = taxableVal,
                    cgst = cgstVal,
                    sgst = sgstVal,
                    igst = igstVal,
                    cessAmount = cessVal,
                    roundOff = roundOffVal,
                    paidAmount = cleanRefunded,
                    paymentMode = cleanPayMode,
                    linkedDocNo = linkedDocNo
                )
                val localVoucherId = dao.insertVoucher(toInsert)
                val saved = toInsert.copy(id = localVoucherId)
                if (computed != null) {
                    persistLineItemsAndApplyStock(
                        voucherId = localVoucherId,
                        voucherType = mode.voucherType,
                        voucherNumber = displayDocNo,
                        isoDate = resolvedIso,
                        companyId = cid,
                        firmId = firmId,
                        computedLines = computed.lines,
                        applyStock = true,
                        stopOnNegativeStock = settings.stopSaleOnNegativeStock
                    )
                }
                postJournalForVoucher(saved)
                // Windows-parity Return Allocation knock-off: reduce linked original invoice/bill remainingBalance locally
                if (linkedDocNo.isNotBlank()) {
                    val targetType = if (isDebitNote) VoucherType.PURCHASE else VoucherType.SALE
                    val originalDoc = dao.observeVouchersByCompany(cid).first()
                        .firstOrNull { v ->
                            !v.isDeleted &&
                                v.voucherType == targetType &&
                                (v.voucherNumber.equals(linkedDocNo, ignoreCase = true) ||
                                    (v.officialDocNo != null && v.officialDocNo.equals(linkedDocNo, ignoreCase = true)))
                        }
                    if (originalDoc != null && originalDoc.remainingBalance > 0.009) {
                        val unallocated = applyPaymentAllocation(
                            sourceVoucherId = localVoucherId,
                            sourceType = if (isDebitNote) "DEBIT_NOTE" else "CREDIT_NOTE",
                            paymentDocNo = displayDocNo,
                            isoDate = resolvedIso,
                            companyId = cid,
                            firmId = firmId,
                            totalSettled = cleanTotal,
                            target = originalDoc,
                            partyId = party?.id ?: originalDoc.partyId,
                            partyName = resolvedPartyName
                        )
                        val finalNoteStatus = when {
                            unallocated <= 0.009 -> "SETTLED"
                            unallocated < cleanTotal -> "PARTIAL"
                            else -> status
                        }
                        dao.updateVoucher(saved.copy(remainingBalance = unallocated, status = finalNoteStatus))
                    }
                }
                if (paired) {
                    val payload = JSONObject().apply {
                        put("voucherNo", hostHint)
                        put("refNo", hostHint)
                        put("partyId", party?.serverId ?: "")
                        if (party != null) put("_localPartyId", party.id)
                        put("partyName", resolvedPartyName)
                        put("date", resolvedIso)
                        put("isInterState", isInterState)
                        put("taxableValue", taxableVal)
                        put("cgst", cgstVal)
                        put("sgst", sgstVal)
                        put("igst", igstVal)
                        put("cessAmount", cessVal)
                        put("roundOff", roundOffVal)
                        put("grandTotal", cleanTotal)
                        put("gstRate", effectiveGstRate)
                        put("notes", summaryNote)
                        put("reason", summaryNote)
                        if (linkedDocNo.isNotBlank()) {
                            if (isDebitNote) put("originalBillNo", linkedDocNo)
                            else put("originalInvoiceNo", linkedDocNo)
                        }
                        if (!tempRef.isNullOrBlank()) put("localTempRef", tempRef)
                        if (computed != null) put("items", buildHostItemsArray(computed.lines))
                    }
                    syncManager?.enqueueOperation(
                        entityType = if (isDebitNote) "DEBIT_NOTE" else "CREDIT_NOTE",
                        operationType = "CREATE",
                        localEntityId = localVoucherId,
                        payload = payload,
                        localTempRef = tempRef
                    )
                }
                PartyOutstandingEngine.reconcileCompanyPartiesInDb(dao, cid)
            }
            }
            return
        }

        // Pre-billing documents (Estimate, Proforma, Sale Order, Delivery Challan, Purchase Order)
        val defaultNote = when (mode) {
            SalesDocMode.ESTIMATE -> "Valid for 15 Days • Quote"
            SalesDocMode.PROFORMA -> "Advance Proforma • Pre-Invoice"
            SalesDocMode.SALE_ORDER -> "Customer Order • Pending Dispatch"
            SalesDocMode.DELIVERY_CHALLAN -> "Goods Dispatched • Pending Bill"
            SalesDocMode.PURCHASE_ORDER -> "Supplier Order • Pending Delivery"
            else -> notes
        }
        val summaryNote = notes.trim().ifBlank { defaultNote }
        val resolvedPartyName = party?.name ?: if (mode.isPurchase) "CASH SUPPLIER" else "CASH CUSTOMER"
        val paired = isPaired()

        runInTransaction {
            val preBillingGuardVouchers = dao.observeVouchersByCompany(cid).first()
            val preGuardRes = com.example.domain.WindowsAccountingGuard.validateVoucherWrite(
                voucherType = mode.voucherType,
                isoDate = resolvedIso,
                amount = 0.0,
                paymentMode = "CREDIT",
                candidateDocNo = docNumber.trim(),
                settings = settings,
                existingVouchers = preBillingGuardVouchers,
                editingVoucher = existingVoucher,
                isPaired = paired
            )
            if (!preGuardRes.allowed) {
                throw IllegalStateException(preGuardRes.message ?: "Blocked by accounting guard (${preGuardRes.errorCode})")
            }
        if (existingVoucher != null) {
            val updated = existingVoucher.copy(
                partyId = party?.id ?: existingVoucher.partyId,
                partyName = resolvedPartyName,
                voucherType = mode.voucherType,
                voucherNumber = docNumber.trim().ifBlank { existingVoucher.voucherNumber },
                amount = cleanTotal,
                remainingBalance = 0.0,
                gstPercent = effectiveGstRate,
                dateLabel = resolvedDateLabel,
                timeLabel = resolvedTime,
                status = existingVoucher.status.ifBlank { "OPEN" },
                note = summaryNote,
                isoDate = resolvedIso,
                taxableValue = taxableVal,
                cgst = cgstVal,
                sgst = sgstVal,
                igst = igstVal,
                cessAmount = cessVal,
                roundOff = roundOffVal,
                isInterState = isInterState,
                syncStatus = if (paired) SyncEntityStatus.PENDING else existingVoucher.syncStatus
            )
            dao.updateVoucher(updated)
            if (computed != null) {
                persistLineItemsAndApplyStock(
                    voucherId = updated.id,
                    voucherType = mode.voucherType,
                    voucherNumber = updated.voucherNumber,
                    isoDate = resolvedIso,
                    companyId = cid,
                    firmId = firmId,
                    computedLines = computed.lines,
                    applyStock = false,
                    stopOnNegativeStock = false
                )
            }
            if (paired) {
                val payload = JSONObject().apply {
                    if (!existingVoucher.serverId.isNullOrBlank()) put("id", existingVoucher.serverId)
                    put("docType", mode.voucherType)
                    put("docNo", existingVoucher.officialDocNo ?: updated.voucherNumber)
                    put("partyId", party?.serverId ?: "")
                    if (party != null) put("_localPartyId", party.id)
                    put("partyName", resolvedPartyName)
                    put("partyGstin", party?.gstin ?: "")
                    put("placeOfSupply", placeOfSupply.ifBlank { party?.state ?: "" })
                    put("date", resolvedIso)
                    put("status", updated.status)
                    put("taxableAmount", taxableVal)
                    put("cgst", cgstVal)
                    put("sgst", sgstVal)
                    put("igst", igstVal)
                    put("cess", cessVal)
                    put("roundOff", roundOffVal)
                    put("grandTotal", cleanTotal)
                    put("notes", summaryNote)
                    if (computed != null) put("items", buildHostItemsArray(computed.lines))
                }
                if (existingVoucher.serverId.isNullOrBlank()) {
                    val updatedPending = syncManager?.updatePendingCreatePayload("PRE_BILLING_DOC", updated.id, payload, firmId) ?: false
                    if (!updatedPending) {
                        syncManager?.enqueueOperation("PRE_BILLING_DOC", "CREATE", updated.id, payload, localTempRef = existingVoucher.localTempRef, firmIdOverride = firmId)
                    }
                } else {
                    syncManager?.upsertPendingUpdatePayload("PRE_BILLING_DOC", updated.id, payload, serverEntityId = existingVoucher.serverId, baseVersion = existingVoucher.version, firmIdOverride = firmId)
                }
            }
        } else {
            val existingVouchers = dao.observeVouchersByCompany(cid).first()
            val tempRef = if (paired) syncManager?.generateOfflineTempRef(mode.voucherType.take(3)) else null
            val hostHint = DateAndSeriesUtils.hostBaseSeriesHint(mode.voucherType, settings, existingVouchers)
            val generatedNo = tempRef ?: docNumber.trim().ifBlank {
                DateAndSeriesUtils.nextLocalSequentialNumber(mode.voucherType, settings, existingVouchers)
            }
            val localId = dao.insertVoucher(
                VoucherEntity(
                    companyId = cid,
                    partyId = party?.id ?: 0L,
                    partyName = resolvedPartyName,
                    voucherType = mode.voucherType,
                    voucherNumber = generatedNo,
                    amount = cleanTotal,
                    remainingBalance = 0.0,
                    gstPercent = effectiveGstRate,
                    dateLabel = resolvedDateLabel,
                    timeLabel = resolvedTime,
                    status = "OPEN",
                    note = summaryNote,
                    firmId = firmId,
                    localTempRef = tempRef,
                    syncStatus = if (paired) SyncEntityStatus.PENDING else SyncEntityStatus.LOCAL_ONLY,
                    isoDate = resolvedIso,
                    taxableValue = taxableVal,
                    cgst = cgstVal,
                    sgst = sgstVal,
                    igst = igstVal,
                    cessAmount = cessVal,
                    roundOff = roundOffVal,
                    isInterState = isInterState
                )
            )
            if (computed != null) {
                persistLineItemsAndApplyStock(
                    voucherId = localId,
                    voucherType = mode.voucherType,
                    voucherNumber = generatedNo,
                    isoDate = resolvedIso,
                    companyId = cid,
                    firmId = firmId,
                    computedLines = computed.lines,
                    applyStock = false,
                    stopOnNegativeStock = false
                )
            }
            if (paired) {
                val payload = JSONObject().apply {
                    put("docType", mode.voucherType)
                    put("docNo", hostHint)
                    put("partyId", party?.serverId ?: "")
                    if (party != null) put("_localPartyId", party.id)
                    put("partyName", resolvedPartyName)
                    put("partyGstin", party?.gstin ?: "")
                    put("placeOfSupply", placeOfSupply.ifBlank { party?.state ?: "" })
                    put("date", resolvedIso)
                    put("status", "OPEN")
                    put("taxableAmount", taxableVal)
                    put("cgst", cgstVal)
                    put("sgst", sgstVal)
                    put("igst", igstVal)
                    put("cess", cessVal)
                    put("roundOff", roundOffVal)
                    put("grandTotal", cleanTotal)
                    put("notes", summaryNote)
                    if (!tempRef.isNullOrBlank()) put("localTempRef", tempRef)
                    if (computed != null) put("items", buildHostItemsArray(computed.lines))
                }
                syncManager?.enqueueOperation("PRE_BILLING_DOC", "CREATE", localId, payload, localTempRef = tempRef)
            }
        }
        }
    }

    suspend fun saveEWayBill(
        party: PartyEntity?,
        partyNameFallback: String,
        ewbNumber: String,
        dateLabel: String,
        validUntilLabel: String,
        totalValue: Double,
        isDraft: Boolean,
        meta: EWayBillMeta
    ): String {
        val cleanOfficialNo = ewbNumber.trim()
        val effectiveDraft = isDraft || cleanOfficialNo.isBlank()
        val resolvedEwbNo = if (effectiveDraft) {
            cleanOfficialNo.ifBlank { "DRAFT-EWB-${System.currentTimeMillis() % 100000}" }
        } else {
            cleanOfficialNo
        }
        val resolvedStatus = if (effectiveDraft) "DRAFT" else "GENERATED"
        val resolvedPartyName = party?.name ?: partyNameFallback.trim().ifBlank { "CASH CUSTOMER" }
        val resolvedDate = dateLabel.ifBlank { todayLabel() }
        val isoDate = DateAndSeriesUtils.toIsoDate(resolvedDate)
        val resolvedValidUntil = if (effectiveDraft) "Pending NIC Portal" else validUntilLabel.ifBlank { resolvedDate }
        val cid = party?.companyId ?: activeCompanyIdFlow.value
        val firmId = activeFirmId()
        val settings = getFirmSettingsSync(activeFirmKey(cid))
        if (settings.fyLocked && settings.fyLockDate.isNotBlank()) {
            val lockIso = DateAndSeriesUtils.toIsoDate(settings.fyLockDate)
            if (lockIso.matches(Regex("""\d{4}-\d{2}-\d{2}""")) && isoDate <= lockIso) {
                throw IllegalStateException("Financial Year is locked up to $lockIso. Cannot create E-Way Bill in locked period.")
            }
        }
        val paired = isPaired()

        val ewbId = dao.insertEWayBill(
            EWayBillEntity(
                companyId = cid,
                firmId = firmId,
                ewayBillNo = if (effectiveDraft) "" else cleanOfficialNo,
                ewayBillDate = isoDate,
                validUntil = resolvedValidUntil,
                docType = meta.docType.take(3).uppercase(Locale.US).ifBlank { "INV" },
                docNo = meta.docNumber.ifBlank { resolvedEwbNo },
                docDate = isoDate,
                partyId = party?.id ?: 0L,
                partyName = resolvedPartyName,
                partyGstin = meta.recipientGstin.ifBlank { party?.gstin ?: "URP" },
                fromPincode = meta.fromPin,
                toPincode = meta.toPin,
                placeOfDelivery = meta.destinationPlace,
                transportMode = meta.transportMode.ifBlank { "Road" },
                vehicleNo = meta.vehicleNumber.trim().uppercase(Locale.US),
                transporterId = meta.transporterId.trim().uppercase(Locale.US),
                distanceKm = meta.distanceKm,
                taxableValue = meta.taxableValue,
                cgstValue = meta.cgst,
                sgstValue = meta.sgst,
                igstValue = meta.igst,
                totalValue = abs(totalValue),
                status = resolvedStatus,
                syncStatus = if (paired) SyncEntityStatus.PENDING else SyncEntityStatus.LOCAL_ONLY
            )
        )

        dao.insertVoucher(
            VoucherEntity(
                companyId = cid,
                partyId = party?.id ?: 0L,
                partyName = resolvedPartyName,
                voucherType = VoucherType.E_WAY_BILL,
                voucherNumber = resolvedEwbNo,
                amount = abs(totalValue),
                remainingBalance = 0.0,
                gstPercent = 18,
                dateLabel = resolvedDate,
                timeLabel = resolvedValidUntil,
                status = if (effectiveDraft) "DRAFT" else "ACTIVE",
                note = meta.encode(),
                firmId = firmId,
                syncStatus = if (paired) SyncEntityStatus.PENDING else SyncEntityStatus.LOCAL_ONLY,
                isoDate = isoDate
            )
        )

        if (paired) {
            val payload = JSONObject().apply {
                put("ewayBillNo", if (effectiveDraft) "" else cleanOfficialNo)
                put("ewayBillDate", isoDate)
                put("validUntil", resolvedValidUntil)
                put("docType", meta.docType.take(3).uppercase(Locale.US).ifBlank { "INV" })
                put("docNo", meta.docNumber.ifBlank { resolvedEwbNo })
                put("docDate", isoDate)
                put("partyId", party?.serverId ?: "")
                if (party != null) put("_localPartyId", party.id)
                put("partyName", resolvedPartyName)
                put("partyGstin", meta.recipientGstin.ifBlank { party?.gstin ?: "URP" })
                put("fromPincode", meta.fromPin)
                put("toPincode", meta.toPin)
                put("placeOfDelivery", meta.destinationPlace)
                put("transportMode", when (meta.transportMode.lowercase(Locale.US)) {
                    "rail" -> "2"
                    "air" -> "3"
                    "ship" -> "4"
                    else -> "1"
                })
                put("vehicleNo", meta.vehicleNumber.trim().uppercase(Locale.US))
                put("transporterId", meta.transporterId.trim().uppercase(Locale.US))
                put("approxDistanceKm", meta.distanceKm)
                put("taxableValue", meta.taxableValue)
                put("cgstValue", meta.cgst)
                put("sgstValue", meta.sgst)
                put("igstValue", meta.igst)
                put("totalValue", abs(totalValue))
                put("status", resolvedStatus)
            }
            syncManager?.enqueueOperation("E_WAY_BILL", "CREATE", ewbId, payload, firmIdOverride = firmId)
        }
        return resolvedEwbNo
    }

    suspend fun updateEWayBillPartB(
        voucher: VoucherEntity,
        transportMode: String,
        vehicleNumber: String,
        transporterId: String
    ) {
        val currentMeta = EWayBillMeta.decode(voucher.note)
        val cleanVeh = vehicleNumber.trim().uppercase(Locale.getDefault())
        val cleanTrans = transporterId.trim().uppercase(Locale.getDefault())
        val updatedMeta = currentMeta.copy(
            transportMode = transportMode.ifBlank { "Road" },
            vehicleNumber = cleanVeh,
            transporterId = cleanTrans
        )
        if (voucher.id > 0L) {
            dao.updateVoucher(voucher.copy(note = updatedMeta.encode()))
        }
        val matchingEwb = if (voucher.id < 0L) {
            dao.getEWayBillById(-voucher.id)
        } else {
            dao.observeEWayBillsByCompany(voucher.companyId).first()
                .firstOrNull { !it.isDeleted && (it.docNo == currentMeta.docNumber || it.ewayBillNo == voucher.voucherNumber) }
        }
        if (matchingEwb != null) {
            val paired = isPaired()
            val updatedEwb = matchingEwb.copy(
                transportMode = transportMode.ifBlank { "Road" },
                vehicleNo = cleanVeh,
                transporterId = cleanTrans,
                syncStatus = if (paired) SyncEntityStatus.PENDING else matchingEwb.syncStatus,
                updatedAt = System.currentTimeMillis()
            )
            dao.updateEWayBill(updatedEwb)
            if (paired) {
                val payload = JSONObject().apply {
                    if (!matchingEwb.serverId.isNullOrBlank()) put("id", matchingEwb.serverId)
                    put("ewayBillNo", updatedEwb.ewayBillNo)
                    put("docNo", updatedEwb.docNo)
                    put("docDate", updatedEwb.docDate)
                    put("partyName", updatedEwb.partyName)
                    put("partyGstin", updatedEwb.partyGstin)
                    put("vehicleNo", cleanVeh)
                    put("transporterId", cleanTrans)
                    put("approxDistanceKm", updatedEwb.distanceKm)
                    put("totalValue", updatedEwb.totalValue)
                    put("status", updatedEwb.status)
                }
                if (matchingEwb.serverId.isNullOrBlank()) {
                    syncManager?.updatePendingCreatePayload("E_WAY_BILL", matchingEwb.id, payload, matchingEwb.firmId)
                } else {
                    syncManager?.upsertPendingUpdatePayload("E_WAY_BILL", matchingEwb.id, payload, serverEntityId = matchingEwb.serverId, baseVersion = matchingEwb.version, firmIdOverride = matchingEwb.firmId)
                }
            }
        }
    }

    suspend fun activateDraftEWayBill(voucher: VoucherEntity, officialEwbNumber: String = ""): String {
        val cleanNo = officialEwbNumber.trim()
        if (cleanNo.isBlank()) {
            throw IllegalArgumentException("Enter the official 12-digit NIC E-Way Bill number to mark as Generated.")
        }
        if (voucher.id > 0L) {
            dao.updateVoucher(
                voucher.copy(
                    voucherNumber = cleanNo,
                    status = "ACTIVE",
                    timeLabel = "Valid 1 Day"
                )
            )
        }
        val currentMeta = EWayBillMeta.decode(voucher.note)
        val matchingEwb = if (voucher.id < 0L) {
            dao.getEWayBillById(-voucher.id)
        } else {
            val allEwbs = dao.observeEWayBillsByCompany(voucher.companyId).first()
            allEwbs.firstOrNull {
                !it.isDeleted &&
                    ((it.ewayBillNo.isNotBlank() && it.ewayBillNo == voucher.voucherNumber) ||
                        (currentMeta.docNumber.isNotBlank() && it.docNo == currentMeta.docNumber))
            } ?: allEwbs.firstOrNull { !it.isDeleted && it.status == "DRAFT" && currentMeta.docNumber.isBlank() }
        }
        if (matchingEwb != null) {
            val paired = isPaired()
            val updatedEwb = matchingEwb.copy(
                ewayBillNo = cleanNo,
                status = "GENERATED",
                syncStatus = if (paired) SyncEntityStatus.PENDING else matchingEwb.syncStatus,
                updatedAt = System.currentTimeMillis()
            )
            dao.updateEWayBill(updatedEwb)
            if (paired) {
                val payload = JSONObject().apply {
                    if (!matchingEwb.serverId.isNullOrBlank()) put("id", matchingEwb.serverId)
                    put("ewayBillNo", cleanNo)
                    put("docNo", updatedEwb.docNo)
                    put("docDate", updatedEwb.docDate)
                    put("partyName", updatedEwb.partyName)
                    put("partyGstin", updatedEwb.partyGstin)
                    put("vehicleNo", updatedEwb.vehicleNo)
                    put("approxDistanceKm", updatedEwb.distanceKm)
                    put("totalValue", updatedEwb.totalValue)
                    put("status", "GENERATED")
                }
                if (matchingEwb.serverId.isNullOrBlank()) {
                    syncManager?.updatePendingCreatePayload("E_WAY_BILL", matchingEwb.id, payload, matchingEwb.firmId)
                } else {
                    syncManager?.upsertPendingUpdatePayload("E_WAY_BILL", matchingEwb.id, payload, serverEntityId = matchingEwb.serverId, baseVersion = matchingEwb.version, firmIdOverride = matchingEwb.firmId)
                }
            }
        }
        return cleanNo
    }

    suspend fun cancelEWayBill(voucher: VoucherEntity, cancelReason: String = "Cancelled by user") {
        if (voucher.id > 0L) {
            dao.updateVoucher(
                voucher.copy(
                    status = "CANCELLED",
                    timeLabel = "Cancelled"
                )
            )
        }
        val currentMeta = EWayBillMeta.decode(voucher.note)
        val matchingEwb = if (voucher.id < 0L) {
            dao.getEWayBillById(-voucher.id)
        } else {
            dao.observeEWayBillsByCompany(voucher.companyId).first()
                .firstOrNull { !it.isDeleted && (it.ewayBillNo == voucher.voucherNumber || it.docNo == currentMeta.docNumber) }
        }
        if (matchingEwb != null) {
            val paired = isPaired()
            val updatedEwb = matchingEwb.copy(
                status = "CANCELLED",
                syncStatus = if (paired) SyncEntityStatus.PENDING else matchingEwb.syncStatus,
                updatedAt = System.currentTimeMillis()
            )
            dao.updateEWayBill(updatedEwb)
            if (paired) {
                if (!matchingEwb.serverId.isNullOrBlank()) {
                    val payload = JSONObject().apply {
                        put("id", matchingEwb.serverId)
                        put("cancelReason", cancelReason)
                    }
                    syncManager?.enqueueOperation("E_WAY_BILL", "CANCEL", matchingEwb.id, payload, serverEntityId = matchingEwb.serverId, baseVersion = matchingEwb.version, firmIdOverride = matchingEwb.firmId)
                } else {
                    val payload = JSONObject().apply {
                        put("ewayBillNo", updatedEwb.ewayBillNo)
                        put("ewayBillDate", updatedEwb.ewayBillDate)
                        put("validUntil", updatedEwb.validUntil)
                        put("docType", updatedEwb.docType)
                        put("docNo", updatedEwb.docNo)
                        put("docDate", updatedEwb.docDate)
                        put("partyName", updatedEwb.partyName)
                        put("partyGstin", updatedEwb.partyGstin)
                        put("fromPincode", updatedEwb.fromPincode)
                        put("toPincode", updatedEwb.toPincode)
                        put("placeOfDelivery", updatedEwb.placeOfDelivery)
                        put("vehicleNo", updatedEwb.vehicleNo)
                        put("transporterId", updatedEwb.transporterId)
                        put("approxDistanceKm", updatedEwb.distanceKm)
                        put("taxableValue", updatedEwb.taxableValue)
                        put("cgstValue", updatedEwb.cgstValue)
                        put("sgstValue", updatedEwb.sgstValue)
                        put("igstValue", updatedEwb.igstValue)
                        put("totalValue", updatedEwb.totalValue)
                        put("status", "CANCELLED")
                        put("cancelReason", cancelReason)
                    }
                    syncManager?.updatePendingCreatePayload("E_WAY_BILL", matchingEwb.id, payload, matchingEwb.firmId)
                }
            }
        }
    }

    suspend fun convertEstimateToSaleInvoice(
        estimate: VoucherEntity,
        party: PartyEntity?
    ): String = convertSalesDocToSaleInvoice(estimate, party)

    suspend fun convertSalesDocToSaleInvoice(
        sourceDoc: VoucherEntity,
        party: PartyEntity?
    ): String = runInTransaction {
        val freshSource = dao.getVoucherById(sourceDoc.id) ?: sourceDoc
        if (freshSource.isDeleted || freshSource.status.equals("CONVERTED", ignoreCase = true)) {
            throw IllegalStateException("Document ${freshSource.voucherNumber} has already been converted or deleted.")
        }
        val isPurchaseOrder = freshSource.voucherType == VoucherType.PURCHASE_ORDER
        val today = todayLabel()
        val nowTime = nowTimeLabel()
        val storedLines = dao.getLineItemsForVoucher(freshSource.id).map { line ->
            WindowsInvoiceMathEngine.LineInput(
                itemId = line.itemId,
                serverItemId = line.serverItemId,
                itemName = line.itemName,
                itemCode = line.itemCode,
                hsnCode = line.hsnCode,
                unit = line.unit,
                qty = line.qty,
                freeQty = line.freeQty,
                rate = line.rate,
                mrp = line.mrp,
                discountPercent = line.discountPercent,
                discountAmount = line.discountAmount,
                gstRate = line.gstRate,
                cessRate = line.cessRate,
                isTaxInclusive = line.isTaxInclusive,
                batchNo = line.batchNo,
                expDate = line.expDate
            )
        }
        val targetType = if (isPurchaseOrder) VoucherType.PURCHASE else VoucherType.SALE
        val beforeIds = dao.observeVouchersByCompany(freshSource.companyId).first().map { it.id }.toSet()
        if (isPurchaseOrder) {
            savePurchaseVoucher(
                party = party,
                billNumber = "",
                dateLabel = today,
                timeLabel = nowTime,
                totalAmount = freshSource.amount,
                paidAmount = 0.0,
                gstPercent = freshSource.gstPercent,
                paymentType = "CREDIT",
                notes = "Converted from ${freshSource.voucherNumber}",
                existingVoucher = null,
                lineItems = storedLines,
                partyNameFallback = freshSource.partyName
            )
        } else {
            saveSaleInvoice(
                existingVoucher = null,
                party = party,
                invoiceNumber = "",
                dateLabel = today,
                timeLabel = nowTime,
                totalAmount = freshSource.amount,
                receivedAmount = 0.0,
                gstPercent = freshSource.gstPercent,
                paymentType = "CREDIT",
                notes = "Converted from ${freshSource.voucherNumber}",
                lineItems = storedLines,
                partyNameFallback = freshSource.partyName
            )
        }
        val latest = dao.observeVouchersByCompany(freshSource.companyId).first()
            .filter { it.voucherType == targetType && it.id !in beforeIds }
            .maxByOrNull { it.id }
        val newDocNo = latest?.voucherNumber ?: "CONVERTED"
        val paired = isPaired()
        val updatedSource = freshSource.copy(
            status = "CONVERTED",
            note = "Converted to $newDocNo",
            syncStatus = if (paired) SyncEntityStatus.PENDING else freshSource.syncStatus
        )
        dao.updateVoucher(updatedSource)
        if (paired) {
            val preBillingType = when (freshSource.voucherType) {
                VoucherType.ESTIMATE -> "ESTIMATE"
                VoucherType.PROFORMA_INVOICE -> "PROFORMA_INVOICE"
                VoucherType.SALE_ORDER -> "SALE_ORDER"
                VoucherType.DELIVERY_CHALLAN -> "DELIVERY_CHALLAN"
                VoucherType.PURCHASE_ORDER -> "PURCHASE_ORDER"
                else -> "ESTIMATE"
            }
            val payload = JSONObject().apply {
                put("docType", preBillingType)
                put("docNumber", freshSource.officialDocNo?.ifBlank { null } ?: freshSource.voucherNumber)
                put("date", freshSource.isoDate.ifBlank { DateAndSeriesUtils.toIsoDate(freshSource.dateLabel) })
                put("partyName", freshSource.partyName)
                put("grandTotal", freshSource.amount)
                put("status", "CONVERTED")
                put("notes", updatedSource.note)
                if (!freshSource.serverId.isNullOrBlank()) put("id", freshSource.serverId)
            }
            syncManager?.enqueueOperation(
                entityType = "PRE_BILLING_DOC",
                operationType = "UPDATE",
                localEntityId = freshSource.id,
                payload = payload,
                serverEntityId = freshSource.serverId
            )
        }
        newDocNo
    }

    suspend fun settleCreditNote(creditNote: VoucherEntity) = runInTransaction {
        val fresh = dao.getVoucherById(creditNote.id) ?: return@runInTransaction
        if (fresh.voucherType != VoucherType.CREDIT_NOTE && fresh.voucherType != VoucherType.DEBIT_NOTE) return@runInTransaction
        if (fresh.isDeleted ||
            fresh.status.equals("SETTLED", ignoreCase = true) ||
            fresh.status.equals("CANCELLED", ignoreCase = true)
        ) {
            return@runInTransaction
        }
        val paired = isPaired()
        val pendingAmt = WindowsInvoiceMathEngine.roundMoney(
            (if (fresh.remainingBalance > 0.009) fresh.remainingBalance else (fresh.amount - fresh.paidAmount))
                .coerceAtLeast(0.0)
        )
        val unallocated = if (pendingAmt > 0.009) {
            applyPaymentAllocation(
                sourceVoucherId = fresh.id,
                sourceType = if (fresh.voucherType == VoucherType.DEBIT_NOTE) "DEBIT_NOTE" else "CREDIT_NOTE",
                paymentDocNo = fresh.officialDocNo ?: fresh.voucherNumber,
                isoDate = fresh.isoDate.ifBlank { DateAndSeriesUtils.todayIsoDate() },
                companyId = fresh.companyId,
                firmId = fresh.firmId.ifBlank { activeFirmId() },
                totalSettled = pendingAmt,
                target = null,
                partyId = fresh.partyId,
                partyName = fresh.partyName
            )
        } else 0.0

        val settled = fresh.copy(
            status = "SETTLED",
            paidAmount = fresh.amount,
            remainingBalance = 0.0,
            note = if (unallocated < pendingAmt - 0.009) "Adjusted & Settled ✓" else "Settled ✓",
            syncStatus = if (paired) SyncEntityStatus.PENDING else fresh.syncStatus
        )
        dao.updateVoucher(settled)
        postJournalForVoucher(settled)
        PartyOutstandingEngine.reconcileCompanyPartiesInDb(dao, fresh.companyId)
        if (paired && !fresh.serverId.isNullOrBlank()) {
            val entityType = if (fresh.voucherType == VoucherType.DEBIT_NOTE) "DEBIT_NOTE" else "CREDIT_NOTE"
            val payload = JSONObject().apply {
                put("id", fresh.serverId)
                put("refNo", fresh.officialDocNo ?: fresh.voucherNumber)
                put("partyName", fresh.partyName)
                put("date", fresh.isoDate.ifBlank { DateAndSeriesUtils.todayIsoDate() })
                put("taxableValue", fresh.taxableValue)
                put("cgst", fresh.cgst)
                put("sgst", fresh.sgst)
                put("igst", fresh.igst)
                put("grandTotal", fresh.amount)
                put("status", "SETTLED")
                put("reason", settled.note)
            }
            syncManager?.enqueueOperation(entityType, "UPDATE", settled.id, payload, serverEntityId = fresh.serverId, baseVersion = fresh.version)
        }
    }

    suspend fun savePurchaseVoucher(
        party: PartyEntity?,
        billNumber: String,
        dateLabel: String,
        timeLabel: String,
        totalAmount: Double,
        paidAmount: Double,
        gstPercent: Int,
        paymentType: String,
        notes: String,
        existingVoucher: VoucherEntity? = null,
        lineItems: List<WindowsInvoiceMathEngine.LineInput> = emptyList(),
        extraDiscPct: Double = 0.0,
        extraDiscAmt: Double = 0.0,
        discountType: String = "PRE_TAX",
        additionalCharges: Double = 0.0,
        placeOfSupply: String = "",
        isRcm: Boolean = false,
        supplierInvoiceNo: String = "",
        supplierInvoiceDate: String = "",
        partyNameFallback: String = ""
    ) {
        requireFiniteNonNegative(totalAmount, "totalAmount")
        requireFiniteNonNegative(paidAmount, "paidAmount")
        requireFinite(extraDiscPct, "extraDiscPct")
        requireFinite(extraDiscAmt, "extraDiscAmt")
        requireFinite(additionalCharges, "additionalCharges")

        val settings = getFirmSettingsSync()
        val cid = party?.companyId ?: activeCompanyIdFlow.value
        val firmId = activeFirmId()
        val (resolvedDateLabel, resolvedIso) = validateAndResolveDate(dateLabel, existingVoucher?.dateLabel ?: todayLabel())
        val resolvedTime = timeLabel.ifBlank { existingVoucher?.timeLabel ?: nowTimeLabel() }
        val isInterState = resolveInterState(party, placeOfSupply, settings)

        val computed = if (lineItems.isNotEmpty()) {
            WindowsInvoiceMathEngine.calculateInvoiceTotals(
                lines = lineItems,
                config = WindowsInvoiceMathEngine.InvoiceMathConfig(
                    isTaxActive = settings.enableGstBilling,
                    isComposition = false,
                    isRcm = isRcm,
                    isPurchase = true,
                    isInterState = isInterState,
                    taxInclusiveDefault = false,
                    extraDiscPct = extraDiscPct,
                    extraDiscAmt = extraDiscAmt,
                    discountType = discountType,
                    additionalCharges = additionalCharges,
                    roundOffEnabled = settings.roundOffEnabled,
                    roundOffMethod = settings.roundOffMethod,
                    roundOffStep = settings.roundOffStep
                )
            )
        } else null

        val cleanTotal = computed?.payableToParty ?: WindowsInvoiceMathEngine.roundMoney(abs(totalAmount))
        val cleanPaid = WindowsInvoiceMathEngine.roundMoney(paidAmount.coerceIn(0.0, cleanTotal))
        val remaining = WindowsInvoiceMathEngine.roundMoney((cleanTotal - cleanPaid).coerceAtLeast(0.0))
        val effectiveGstRate = computed?.dominantGstRate ?: if (settings.enableGstBilling) gstPercent else 0
        val taxableVal = computed?.taxableValue ?: WindowsInvoiceMathEngine.roundMoney(
            if (effectiveGstRate > 0) cleanTotal / (1.0 + effectiveGstRate / 100.0) else cleanTotal
        )
        val totalGstVal = computed?.totalGst ?: WindowsInvoiceMathEngine.roundMoney((cleanTotal - taxableVal).coerceAtLeast(0.0))
        val halfIntraGst = kotlin.math.floor((totalGstVal / 2.0) * 100.0 + 1e-9) / 100.0
        val cgstVal = computed?.cgst ?: if (isInterState) 0.0 else halfIntraGst
        val sgstVal = computed?.sgst ?: if (isInterState) 0.0 else WindowsInvoiceMathEngine.roundMoney((totalGstVal - halfIntraGst).coerceAtLeast(0.0))
        val igstVal = computed?.igst ?: if (isInterState) totalGstVal else 0.0
        val cessVal = computed?.cessAmount ?: 0.0
        val discTotal = computed?.totalDiscount ?: 0.0
        val roundOffVal = computed?.roundOff ?: 0.0

        val status = when {
            remaining <= 0.009 -> "PAID"
            cleanPaid > 0.0 -> "PARTIAL"
            else -> "UNPAID"
        }
        val cleanPayMode = paymentType.ifBlank { if (cleanPaid > 0.0) "CASH" else "CREDIT" }
        val summaryNote = notes.trim().ifBlank {
            if (remaining <= 0.009) "Paid via $cleanPayMode" else "$cleanPayMode • Credit"
        }
        val resolvedSupplier = party?.name ?: partyNameFallback.trim().uppercase(Locale.getDefault()).ifBlank { "CASH SUPPLIER" }

        runInTransaction {
        val guardExistingVouchers = dao.observeVouchersByCompany(cid).first()
        val guardRes = com.example.domain.WindowsAccountingGuard.validateVoucherWrite(
            voucherType = VoucherType.PURCHASE,
            isoDate = resolvedIso,
            amount = cleanTotal,
            paymentMode = cleanPayMode,
            candidateDocNo = billNumber.trim(),
            settings = settings,
            existingVouchers = guardExistingVouchers,
            editingVoucher = existingVoucher,
            isPaired = isPaired()
        )
        if (!guardRes.allowed) {
            throw IllegalStateException(guardRes.message ?: "Blocked by accounting guard (${guardRes.errorCode})")
        }

        if (existingVoucher != null) {
            if (computed != null && settings.stopSaleOnNegativeStock) {
                val prevLines = dao.getLineItemsForVoucher(existingVoucher.id)
                for (line in computed.lines) {
                    val stock = if (line.input.itemId > 0L) dao.getStockItemById(line.input.itemId)
                    else dao.getStockItemByName(cid, line.input.itemName)
                    if (stock != null && stock.trackInventory && !stock.isService) {
                        val prevQty = prevLines
                            .filter { (line.input.itemId > 0L && it.itemId == line.input.itemId) || it.itemName.equals(line.input.itemName, ignoreCase = true) }
                            .sumOf { it.qty + it.freeQty }
                        val newQty = line.input.qty + line.input.freeQty
                        val effectiveAfter = stock.stockQuantity - prevQty + newQty
                        if (effectiveAfter < -1e-6) {
                            throw IllegalStateException(
                                "Cannot reduce purchase quantity for ${stock.name}: stock would drop to ${"%.2f".format(effectiveAfter)} ${stock.unit}."
                            )
                        }
                    }
                }
            }
            if (computed != null) reverseStockForVoucher(existingVoucher)
            val updated = existingVoucher.copy(
                partyId = party?.id ?: existingVoucher.partyId,
                partyName = resolvedSupplier,
                voucherType = VoucherType.PURCHASE,
                voucherNumber = billNumber.trim().ifBlank { existingVoucher.voucherNumber },
                amount = cleanTotal,
                remainingBalance = remaining,
                gstPercent = effectiveGstRate,
                dateLabel = resolvedDateLabel,
                timeLabel = resolvedTime,
                status = status,
                note = summaryNote,
                isoDate = resolvedIso,
                partyGstin = party?.gstin ?: existingVoucher.partyGstin,
                placeOfSupply = placeOfSupply.ifBlank { existingVoucher.placeOfSupply },
                isInterState = isInterState,
                taxableValue = taxableVal,
                cgst = cgstVal,
                sgst = sgstVal,
                igst = igstVal,
                cessAmount = cessVal,
                discountAmount = discTotal,
                extraDiscPct = extraDiscPct,
                extraDiscAmt = extraDiscAmt,
                discountType = discountType,
                additionalCharges = additionalCharges,
                roundOff = roundOffVal,
                paidAmount = cleanPaid,
                paymentMode = cleanPayMode,
                supplierInvoiceNo = supplierInvoiceNo.ifBlank { existingVoucher.supplierInvoiceNo },
                supplierInvoiceDate = supplierInvoiceDate.ifBlank { existingVoucher.supplierInvoiceDate },
                isRcm = isRcm,
                syncStatus = if (isPaired()) SyncEntityStatus.PENDING else existingVoucher.syncStatus
            )
            dao.updateVoucher(updated)
            if (computed != null) {
                persistLineItemsAndApplyStock(
                    voucherId = updated.id,
                    voucherType = VoucherType.PURCHASE,
                    voucherNumber = updated.voucherNumber,
                    isoDate = resolvedIso,
                    companyId = cid,
                    firmId = firmId,
                    computedLines = computed.lines,
                    applyStock = true,
                    stopOnNegativeStock = settings.stopSaleOnNegativeStock
                )
            }
            postJournalForVoucher(updated)
            PartyOutstandingEngine.reconcileCompanyPartiesInDb(dao, cid)
            if (isPaired()) {
                val payload = JSONObject().apply {
                    if (!existingVoucher.serverId.isNullOrBlank()) put("id", existingVoucher.serverId)
                    put("billNo", existingVoucher.officialDocNo ?: updated.voucherNumber)
                    put("partyId", party?.serverId ?: "")
                    if (party != null) put("_localPartyId", party.id)
                    put("partyName", resolvedSupplier)
                    put("supplierName", resolvedSupplier)
                    put("date", resolvedIso)
                    put("isInterState", isInterState)
                    put("isRcm", isRcm)
                    put("taxableValue", taxableVal)
                    put("cgst", cgstVal)
                    put("sgst", sgstVal)
                    put("igst", igstVal)
                    put("cessAmount", cessVal)
                    put("discountAmount", discTotal)
                    put("roundOff", roundOffVal)
                    put("grandTotal", cleanTotal)
                    put("paidAmount", cleanPaid)
                    put("gstRate", effectiveGstRate)
                    put("paymentMode", cleanPayMode)
                    put("supplierInvoiceNo", updated.supplierInvoiceNo)
                    put("supplierInvoiceDate", updated.supplierInvoiceDate)
                    put("placeOfSupply", placeOfSupply.ifBlank { party?.state ?: "" })
                    put("extraDiscPct", extraDiscPct)
                    put("extraDiscAmt", extraDiscAmt)
                    put("additionalCharges", additionalCharges)
                    put("additionalChargeAmount", additionalCharges)
                    put("notes", summaryNote)
                    put("remarks", summaryNote)
                    if (computed != null) put("items", buildHostItemsArray(computed.lines))
                }
                if (existingVoucher.serverId.isNullOrBlank()) {
                    val updatedPending = syncManager?.updatePendingCreatePayload("PURCHASE_BILL", updated.id, payload, firmId) ?: false
                    if (!updatedPending) {
                        syncManager?.enqueueOperation(
                            entityType = "PURCHASE_BILL",
                            operationType = "CREATE",
                            localEntityId = updated.id,
                            payload = payload,
                            localTempRef = existingVoucher.localTempRef,
                            firmIdOverride = firmId
                        )
                    }
                } else {
                    syncManager?.upsertPendingUpdatePayload(
                        entityType = "PURCHASE_BILL",
                        localEntityId = updated.id,
                        payload = payload,
                        serverEntityId = existingVoucher.serverId,
                        baseVersion = existingVoucher.version,
                        firmIdOverride = firmId
                    )
                }
            }
        } else {
            val paired = isPaired()
            val existingVouchers = dao.observeVouchersByCompany(cid).first()
            val tempRef = if (paired) syncManager?.generateOfflineTempRef("PUR") else null
            val hostHint = DateAndSeriesUtils.hostBaseSeriesHint(VoucherType.PURCHASE, settings, existingVouchers)
            val displayBillNo = tempRef ?: billNumber.trim().ifBlank {
                DateAndSeriesUtils.nextLocalSequentialNumber(VoucherType.PURCHASE, settings, existingVouchers)
            }
            val toInsert = VoucherEntity(
                companyId = cid,
                partyId = party?.id ?: 0L,
                partyName = resolvedSupplier,
                voucherType = VoucherType.PURCHASE,
                voucherNumber = displayBillNo,
                amount = cleanTotal,
                remainingBalance = remaining,
                gstPercent = effectiveGstRate,
                dateLabel = resolvedDateLabel,
                timeLabel = resolvedTime,
                status = status,
                note = summaryNote,
                firmId = firmId,
                localTempRef = tempRef,
                syncStatus = if (paired) SyncEntityStatus.PENDING else SyncEntityStatus.LOCAL_ONLY,
                isoDate = resolvedIso,
                partyGstin = party?.gstin ?: "",
                placeOfSupply = placeOfSupply.ifBlank { party?.state ?: "" },
                isInterState = isInterState,
                taxableValue = taxableVal,
                cgst = cgstVal,
                sgst = sgstVal,
                igst = igstVal,
                cessAmount = cessVal,
                discountAmount = discTotal,
                extraDiscPct = extraDiscPct,
                extraDiscAmt = extraDiscAmt,
                discountType = discountType,
                additionalCharges = additionalCharges,
                roundOff = roundOffVal,
                paidAmount = cleanPaid,
                paymentMode = cleanPayMode,
                supplierInvoiceNo = supplierInvoiceNo,
                supplierInvoiceDate = supplierInvoiceDate,
                isRcm = isRcm
            )
            val localVoucherId = dao.insertVoucher(toInsert)
            val saved = toInsert.copy(id = localVoucherId)
            if (computed != null) {
                persistLineItemsAndApplyStock(
                    voucherId = localVoucherId,
                    voucherType = VoucherType.PURCHASE,
                    voucherNumber = displayBillNo,
                    isoDate = resolvedIso,
                    companyId = cid,
                    firmId = firmId,
                    computedLines = computed.lines,
                    applyStock = true,
                    stopOnNegativeStock = false
                )
            }
            postJournalForVoucher(saved)
            if (paired) {
                val payload = JSONObject().apply {
                    put("billNo", hostHint)
                    put("partyId", party?.serverId ?: "")
                    if (party != null) put("_localPartyId", party.id)
                    put("partyName", resolvedSupplier)
                    put("supplierName", resolvedSupplier)
                    put("date", resolvedIso)
                    put("isInterState", isInterState)
                    put("isRcm", isRcm)
                    put("taxableValue", taxableVal)
                    put("cgst", cgstVal)
                    put("sgst", sgstVal)
                    put("igst", igstVal)
                    put("cessAmount", cessVal)
                    put("discountAmount", discTotal)
                    put("roundOff", roundOffVal)
                    put("grandTotal", cleanTotal)
                    put("paidAmount", cleanPaid)
                    put("gstRate", effectiveGstRate)
                    put("paymentMode", cleanPayMode)
                    put("supplierInvoiceNo", supplierInvoiceNo)
                    put("supplierInvoiceDate", supplierInvoiceDate)
                    put("placeOfSupply", placeOfSupply.ifBlank { party?.state ?: "" })
                    put("extraDiscPct", extraDiscPct)
                    put("extraDiscAmt", extraDiscAmt)
                    put("additionalCharges", additionalCharges)
                    put("additionalChargeAmount", additionalCharges)
                    put("notes", summaryNote)
                    put("remarks", summaryNote)
                    if (!tempRef.isNullOrBlank()) put("localTempRef", tempRef)
                    if (computed != null) put("items", buildHostItemsArray(computed.lines))
                }
                syncManager?.enqueueOperation(
                    entityType = "PURCHASE_BILL",
                    operationType = "CREATE",
                    localEntityId = localVoucherId,
                    payload = payload,
                    localTempRef = tempRef
                )
            }
            PartyOutstandingEngine.reconcileCompanyPartiesInDb(dao, cid)
        }
        }
    }

    private suspend fun restoreVoucherAllocations(voucher: VoucherEntity) {
        val allocations = dao.getAllocationsForVoucher(voucher.id)
        if (allocations.isEmpty()) return
        val companyVouchers = dao.observeVouchersByCompany(voucher.companyId).first()
        for (alloc in allocations) {
            val target = companyVouchers.firstOrNull { v ->
                (!alloc.targetServerId.isNullOrBlank() && v.serverId == alloc.targetServerId) ||
                    v.voucherNumber.equals(alloc.targetDocNumber, ignoreCase = true) ||
                    v.officialDocNo.equals(alloc.targetDocNumber, ignoreCase = true)
            }
            if (target != null && alloc.allocatedAmount > 0.009) {
                val restoredRemaining = WindowsInvoiceMathEngine.roundMoney(
                    (target.remainingBalance + alloc.allocatedAmount).coerceAtMost(target.amount)
                )
                val restoredPaid = WindowsInvoiceMathEngine.roundMoney(
                    (target.amount - restoredRemaining).coerceAtLeast(0.0)
                )
                val restoredStatus = when {
                    restoredRemaining <= 0.009 -> "PAID"
                    restoredPaid > 0.009 -> "PARTIAL"
                    else -> "UNPAID"
                }
                dao.updateVoucher(
                    target.copy(
                        remainingBalance = restoredRemaining,
                        paidAmount = restoredPaid,
                        status = restoredStatus
                    )
                )
            }
        }
        dao.deleteAllocationsForVoucher(voucher.id)
    }

    /**
     * Windows-parity Bill-by-Bill FIFO Settlement:
     * Allocates payment to the explicitly selected priority invoice/bill first, and if excess
     * remains (or no single bill was pinned), knocks off remaining open invoices/bills for the
     * same party in FIFO oldest-first order (matching Windows sqliteInvoiceRepository.ts).
     */
    private suspend fun applyPaymentAllocation(
        sourceVoucherId: Long,
        sourceType: String,
        paymentDocNo: String,
        isoDate: String,
        companyId: Int,
        firmId: String,
        totalSettled: Double,
        target: VoucherEntity?,
        partyId: Long = 0L,
        partyName: String = ""
    ): Double {
        if (totalSettled <= 0.009) return 0.0
        val freshTarget = target?.let { dao.getVoucherById(it.id) ?: it }
        val targetVoucherType = when (sourceType) {
            "PAYMENT_IN", "CREDIT_NOTE" -> VoucherType.SALE
            "PAYMENT_OUT", "DEBIT_NOTE" -> VoucherType.PURCHASE
            else -> freshTarget?.voucherType ?: return totalSettled
        }

        val candidates = mutableListOf<VoucherEntity>()
        if (freshTarget != null && freshTarget.remainingBalance > 0.009 && !freshTarget.isDeleted) {
            candidates.add(freshTarget)
        }

        val partyIdRef = freshTarget?.partyId?.takeIf { it > 0L } ?: partyId
        val partyNameRef = freshTarget?.partyName?.ifBlank { partyName } ?: partyName
        if (partyIdRef > 0L || partyNameRef.isNotBlank()) {
            val allOpen = dao.observeVouchersByCompany(companyId).first()
                .filter { v ->
                    !v.isDeleted &&
                        !PartyOutstandingEngine.isCancelledOrDeleted(v) &&
                        v.voucherType == targetVoucherType &&
                        PartyOutstandingEngine.effectiveBillRemaining(v) > 0.009 &&
                        v.id != freshTarget?.id &&
                        ((partyIdRef > 0L && v.partyId == partyIdRef) ||
                            (partyNameRef.isNotBlank() && v.partyName.trim().equals(partyNameRef.trim(), ignoreCase = true)))
                }
                .sortedWith(compareBy<VoucherEntity> { it.isoDate.ifBlank { "9999-99-99" } }.thenBy { it.createdAt })
            candidates.addAll(allOpen)
        }

        if (candidates.isEmpty()) return WindowsInvoiceMathEngine.roundMoney(totalSettled)

        var remainingToAllocate = totalSettled
        val allocations = mutableListOf<VoucherAllocationEntity>()

        for (bill in candidates) {
            if (remainingToAllocate <= 0.009) break
            val billDue = PartyOutstandingEngine.effectiveBillRemaining(bill)
            val allocated = WindowsInvoiceMathEngine.roundMoney(minOf(remainingToAllocate, billDue))
            if (allocated <= 0.009) continue

            allocations.add(
                VoucherAllocationEntity(
                    companyId = companyId,
                    firmId = firmId,
                    sourceVoucherId = sourceVoucherId,
                    sourceType = sourceType,
                    targetDocNumber = bill.officialDocNo?.ifBlank { null } ?: bill.voucherNumber,
                    targetServerId = bill.serverId,
                    allocatedAmount = allocated,
                    allocatedDate = isoDate
                )
            )
            val newRemaining = WindowsInvoiceMathEngine.roundMoney((billDue - allocated).coerceAtLeast(0.0))
            val newStatus = if (newRemaining <= 0.009) "PAID" else "PARTIAL"
            val newNote = if (newRemaining <= 0.009) "Cleared via $paymentDocNo" else "Partial via $paymentDocNo"
            dao.updateVoucher(
                bill.copy(
                    remainingBalance = newRemaining,
                    paidAmount = WindowsInvoiceMathEngine.roundMoney((bill.amount - newRemaining).coerceAtLeast(0.0)),
                    status = newStatus,
                    note = newNote
                )
            )
            remainingToAllocate = WindowsInvoiceMathEngine.roundMoney((remainingToAllocate - allocated).coerceAtLeast(0.0))
        }

        if (allocations.isNotEmpty()) {
            dao.insertVoucherAllocations(allocations)
        }
        return remainingToAllocate
    }

    /**
     * Deletes or cancels a voucher safely and enqueues sync to Windows RC92 Host.
     *
     * @return null on success, or an explanatory error message if blocked.
     */
    suspend fun deleteVoucher(
        voucher: VoucherEntity,
        linkedParty: PartyEntity?
    ): String? = runInTransaction {
        val paired = isPaired()
        // Handle synthetic negative-ID E-Way Bills projected directly from `eway_bills` table
        if (voucher.voucherType == VoucherType.E_WAY_BILL && voucher.id < 0L) {
            val matchingEwb = dao.getEWayBillById(-voucher.id) ?: return@runInTransaction null
            val settings = getFirmSettingsSync(activeFirmKey(matchingEwb.companyId))
            val ewbIso = DateAndSeriesUtils.toIsoDate(matchingEwb.ewayBillDate.ifBlank { matchingEwb.docDate })
            if (settings.fyLocked && settings.fyLockDate.isNotBlank()) {
                val lockIso = DateAndSeriesUtils.toIsoDate(settings.fyLockDate)
                if (lockIso.matches(Regex("""\d{4}-\d{2}-\d{2}""")) && ewbIso.matches(Regex("""\d{4}-\d{2}-\d{2}""")) && ewbIso <= lockIso) {
                    return@runInTransaction "Financial Year is locked up to $lockIso. Cannot delete locked period E-Way Bills."
                }
            }
            dao.updateEWayBill(
                matchingEwb.copy(
                    isDeleted = true,
                    status = "CANCELLED",
                    syncStatus = if (paired) SyncEntityStatus.PENDING else matchingEwb.syncStatus,
                    updatedAt = System.currentTimeMillis()
                )
            )
            if (paired) {
                if (matchingEwb.serverId.isNullOrBlank()) {
                    syncManager?.cancelPendingOutboxForLocalEntity("E_WAY_BILL", matchingEwb.id, matchingEwb.firmId)
                } else {
                    val payload = JSONObject().put("id", matchingEwb.serverId)
                    syncManager?.enqueueOperation(
                        entityType = "E_WAY_BILL",
                        operationType = "DELETE",
                        localEntityId = matchingEwb.id,
                        payload = payload,
                        serverEntityId = matchingEwb.serverId,
                        baseVersion = matchingEwb.version,
                        firmIdOverride = matchingEwb.firmId
                    )
                }
            }
            return@runInTransaction null
        }

        // Idempotency guard: never double-reverse stock or balance on repeated deletion requests
        val freshVoucher = dao.getVoucherById(voucher.id) ?: return@runInTransaction null
        if (freshVoucher.isDeleted ||
            freshVoucher.status.equals("CANCELLED", ignoreCase = true) ||
            freshVoucher.status.equals("DELETED", ignoreCase = true)
        ) {
            return@runInTransaction null
        }

        val settings = getFirmSettingsSync(activeFirmKey(freshVoucher.companyId))
        val txIso = DateAndSeriesUtils.toIsoDate(freshVoucher.isoDate.ifBlank { freshVoucher.dateLabel })
        if (settings.fyLocked && settings.fyLockDate.isNotBlank()) {
            val lockIso = DateAndSeriesUtils.toIsoDate(settings.fyLockDate)
            if (lockIso.matches(Regex("""\d{4}-\d{2}-\d{2}""")) &&
                txIso.matches(Regex("""\d{4}-\d{2}-\d{2}""")) &&
                txIso <= lockIso
            ) {
                return@runInTransaction "Financial Year is locked up to $lockIso. Cannot delete locked period vouchers."
            }
        }

        val isSyncedOnHost = paired && !freshVoucher.serverId.isNullOrBlank()

        if (freshVoucher.voucherType == VoucherType.E_WAY_BILL) {
            val meta = EWayBillMeta.decode(freshVoucher.note)
            val matchingEwb = dao.observeEWayBillsByCompany(freshVoucher.companyId).first()
                .firstOrNull {
                    !it.isDeleted &&
                        ((it.ewayBillNo.isNotBlank() && it.ewayBillNo == freshVoucher.voucherNumber) ||
                            (meta.docNumber.isNotBlank() && it.docNo == meta.docNumber))
                }
            if (matchingEwb != null) {
                dao.updateEWayBill(
                    matchingEwb.copy(
                        isDeleted = true,
                        status = "CANCELLED",
                        syncStatus = if (paired) SyncEntityStatus.PENDING else matchingEwb.syncStatus,
                        updatedAt = System.currentTimeMillis()
                    )
                )
                if (paired) {
                    if (matchingEwb.serverId.isNullOrBlank()) {
                        syncManager?.cancelPendingOutboxForLocalEntity("E_WAY_BILL", matchingEwb.id, matchingEwb.firmId)
                    } else {
                        val payload = JSONObject().put("id", matchingEwb.serverId)
                        syncManager?.enqueueOperation(
                            entityType = "E_WAY_BILL",
                            operationType = "DELETE",
                            localEntityId = matchingEwb.id,
                            payload = payload,
                            serverEntityId = matchingEwb.serverId,
                            baseVersion = matchingEwb.version,
                            firmIdOverride = matchingEwb.firmId
                        )
                    }
                }
            }
            dao.deleteVoucher(freshVoucher)
            return@runInTransaction null
        }

        val outboxType = when (freshVoucher.voucherType) {
            VoucherType.SALE -> "SALES_INVOICE"
            VoucherType.PURCHASE -> "PURCHASE_BILL"
            VoucherType.PAY_IN -> "PAYMENT_IN"
            VoucherType.PAY_OUT -> "PAYMENT_OUT"
            VoucherType.CREDIT_NOTE -> "CREDIT_NOTE"
            VoucherType.DEBIT_NOTE -> "DEBIT_NOTE"
            VoucherType.ESTIMATE,
            VoucherType.PROFORMA_INVOICE,
            VoucherType.SALE_ORDER,
            VoucherType.DELIVERY_CHALLAN,
            VoucherType.PURCHASE_ORDER -> "PRE_BILLING_DOC"
            else -> null
        }

        reverseStockForVoucher(freshVoucher)
        dao.voidJournalForVoucher(freshVoucher.companyId, freshVoucher.id)

        // Restore linked invoice/bill remainingBalance & status when deleting payment or return allocations
        if (freshVoucher.voucherType == VoucherType.PAY_IN ||
            freshVoucher.voucherType == VoucherType.PAY_OUT ||
            freshVoucher.voucherType == VoucherType.CREDIT_NOTE ||
            freshVoucher.voucherType == VoucherType.DEBIT_NOTE
        ) {
            restoreVoucherAllocations(freshVoucher)
        }

        if (isSyncedOnHost && outboxType != null) {
            dao.updateVoucher(
                freshVoucher.copy(
                    status = "CANCELLED",
                    remainingBalance = 0.0,
                    isDeleted = true,
                    syncStatus = SyncEntityStatus.PENDING
                )
            )
            val payload = JSONObject().apply {
                put("id", freshVoucher.serverId)
                put("docNo", freshVoucher.officialDocNo ?: freshVoucher.voucherNumber)
                put("invoiceNo", freshVoucher.officialDocNo ?: freshVoucher.voucherNumber)
            }
            val opType = if (outboxType == "SALES_INVOICE") "CANCEL" else "DELETE"
            syncManager?.enqueueOperation(
                entityType = outboxType,
                operationType = opType,
                localEntityId = freshVoucher.id,
                payload = payload,
                serverEntityId = freshVoucher.serverId,
                baseVersion = freshVoucher.version
            )
        } else {
            if (paired && outboxType != null) {
                syncManager?.cancelPendingOutboxForLocalEntity(outboxType, freshVoucher.id, freshVoucher.firmId)
            }
            dao.deleteLineItemsForVoucher(freshVoucher.id)
            dao.deleteAllocationsForVoucher(freshVoucher.id)
            dao.deleteVoucher(freshVoucher)
        }

        // Reset party balance to opening balance if this deletion removed its last financial voucher,
        // then run authoritative company-wide reconciliation so balances match exact live vouchers.
        val resolvedParty = linkedParty
            ?: (if (freshVoucher.partyId > 0L) dao.getPartyById(freshVoucher.partyId) else null)
            ?: dao.getPartyByName(freshVoucher.companyId, freshVoucher.partyName.trim())
        if (resolvedParty != null) {
            val remainingActive = dao.observeVouchersByCompany(freshVoucher.companyId).first().any { v ->
                PartyOutstandingEngine.isActiveFinancialVoucher(v) &&
                    ((v.partyId > 0L && v.partyId == resolvedParty.id) ||
                        v.partyName.trim().equals(resolvedParty.name.trim(), ignoreCase = true))
            }
            if (!remainingActive) {
                val openAmt = WindowsInvoiceMathEngine.roundMoney(abs(resolvedParty.openingBalance))
                val openType = when {
                    openAmt <= 0.009 -> PartyType.SETTLED
                    resolvedParty.openingBalanceType.equals("TO_PAY", ignoreCase = true) -> PartyType.PAYABLE
                    else -> PartyType.RECEIVABLE
                }
                dao.updateParty(
                    resolvedParty.copy(
                        balance = if (openType == PartyType.SETTLED) 0.0 else openAmt,
                        type = openType,
                        subtitleNote = if (openType == PartyType.SETTLED) "Settled" else resolvedParty.subtitleNote,
                        subtitleStyle = if (openType == PartyType.SETTLED) TagStyle.SUCCESS else resolvedParty.subtitleStyle,
                        hasActiveDot = openType == PartyType.RECEIVABLE,
                        isVerified = openType == PartyType.SETTLED || resolvedParty.gstin.length == 15,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
        }
        PartyOutstandingEngine.reconcileCompanyPartiesInDb(dao, freshVoucher.companyId)
        null
    }

    private suspend fun adjustPartyBalance(
        party: PartyEntity,
        deltaSigned: Double,
        dateLabel: String
    ) {
        val fresh = dao.getPartyById(party.id) ?: party
        val currentSigned = when (fresh.type) {
            PartyType.RECEIVABLE -> fresh.balance
            PartyType.PAYABLE -> -fresh.balance
            else -> 0.0
        }
        val newSigned = WindowsInvoiceMathEngine.roundMoney(currentSigned + deltaSigned)
        val (newType, newBalance) = when {
            newSigned > 0.009 -> PartyType.RECEIVABLE to newSigned
            newSigned < -0.009 -> PartyType.PAYABLE to abs(newSigned)
            else -> PartyType.SETTLED to 0.0
        }
        dao.updateParty(
            fresh.copy(
                balance = newBalance,
                type = newType,
                lastBillLabel = if (fresh.area.isNotBlank()) "${fresh.area} • ${dateLabel.ifBlank { todayLabel() }}" else dateLabel.ifBlank { todayLabel() },
                subtitleNote = if (newType == PartyType.SETTLED) "All dues cleared" else fresh.subtitleNote,
                subtitleStyle = if (newType == PartyType.SETTLED) TagStyle.SUCCESS else fresh.subtitleStyle,
                isVerified = newType == PartyType.SETTLED || fresh.gstin.length == 15,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun recordPaymentIn(
        existingVoucher: VoucherEntity? = null,
        party: PartyEntity?,
        partyNameFallback: String,
        voucherNumber: String,
        dateLabel: String,
        receivedAmount: Double,
        discountAmount: Double,
        paymentMode: String,
        linkedInvoice: VoucherEntity?,
        remarks: String,
        bankAccountId: String = "",
        referenceNumber: String = ""
    ) {
        requireFiniteNonNegative(receivedAmount, "receivedAmount")
        requireFiniteNonNegative(discountAmount, "discountAmount")
        val cleanReceived = WindowsInvoiceMathEngine.roundMoney(abs(receivedAmount))
        val cleanDiscount = WindowsInvoiceMathEngine.roundMoney(abs(discountAmount))
        val totalSettled = WindowsInvoiceMathEngine.roundMoney(cleanReceived + cleanDiscount)
        if (totalSettled <= 0.009) return

        val settings = getFirmSettingsSync()
        val cid = party?.companyId ?: activeCompanyIdFlow.value
        val firmId = activeFirmId()
        val (resolvedDate, resolvedIso) = validateAndResolveDate(dateLabel, existingVoucher?.dateLabel ?: todayLabel())
        val nowTime = existingVoucher?.timeLabel ?: nowTimeLabel()
        val cleanMode = paymentMode.ifBlank { "CASH" }

        runInTransaction {
        val existingVouchers = dao.observeVouchersByCompany(cid).first()
        val resolvedVoucherNo = voucherNumber.trim().ifBlank {
            existingVoucher?.voucherNumber ?: DateAndSeriesUtils.nextLocalSequentialNumber(VoucherType.PAY_IN, settings, existingVouchers)
        }
        val guardRes = com.example.domain.WindowsAccountingGuard.validateVoucherWrite(
            voucherType = VoucherType.PAY_IN,
            isoDate = resolvedIso,
            amount = totalSettled,
            paymentMode = cleanMode,
            candidateDocNo = resolvedVoucherNo,
            settings = settings,
            existingVouchers = existingVouchers,
            editingVoucher = existingVoucher,
            isPaired = isPaired()
        )
        if (!guardRes.allowed) {
            throw IllegalStateException(guardRes.message ?: "Blocked by accounting guard (${guardRes.errorCode})")
        }

        val referenceDue = when {
            linkedInvoice != null -> linkedInvoice.remainingBalance
            party != null && party.type == PartyType.RECEIVABLE -> party.balance
            else -> 0.0
        }
        val excessUnused = WindowsInvoiceMathEngine.roundMoney((totalSettled - referenceDue).coerceAtLeast(0.0))
        val receiptStatus = when {
            existingVoucher != null -> existingVoucher.status
            referenceDue <= 0.009 -> "ADVANCE"
            totalSettled >= referenceDue - 0.009 -> "SETTLED"
            else -> "PARTIAL"
        }

        val combinedNote = buildString {
            append(cleanMode)
            if (cleanDiscount > 0.009) {
                append(" • Disc ₹${String.format(Locale.US, "%.2f", cleanDiscount)}")
            }
            if (linkedInvoice != null) {
                append(" • Against ${linkedInvoice.voucherNumber}")
            }
            if (remarks.isNotBlank() && !remarks.trim().startsWith(cleanMode)) {
                append(" • ${remarks.trim()}")
            }
        }

        if (existingVoucher != null) {
            val paired = isPaired()
            val deltaSettled = totalSettled - (existingVoucher.amount + existingVoucher.discountAmount)
            val updated = existingVoucher.copy(
                partyId = party?.id ?: existingVoucher.partyId,
                partyName = party?.name ?: partyNameFallback.trim().ifBlank { existingVoucher.partyName },
                voucherNumber = resolvedVoucherNo,
                amount = cleanReceived,
                discountAmount = cleanDiscount,
                paidAmount = cleanReceived,
                remainingBalance = if (referenceDue > 0.009) excessUnused else existingVoucher.remainingBalance,
                dateLabel = resolvedDate,
                isoDate = resolvedIso,
                paymentMode = cleanMode,
                bankAccountId = bankAccountId.ifBlank { existingVoucher.bankAccountId },
                referenceNumber = referenceNumber.trim().ifBlank { existingVoucher.referenceNumber },
                linkedDocNo = linkedInvoice?.voucherNumber ?: existingVoucher.linkedDocNo,
                status = receiptStatus,
                note = combinedNote,
                syncStatus = if (paired) SyncEntityStatus.PENDING else existingVoucher.syncStatus
            )
            dao.updateVoucher(updated)
            postJournalForVoucher(updated)
            restoreVoucherAllocations(existingVoucher)
            val effectiveTarget = linkedInvoice ?: existingVouchers.firstOrNull {
                updated.linkedDocNo.isNotBlank() &&
                    (it.voucherNumber.equals(updated.linkedDocNo, true) || it.officialDocNo.equals(updated.linkedDocNo, true))
            }
            val unallocated = applyPaymentAllocation(
                sourceVoucherId = updated.id,
                sourceType = "PAYMENT_IN",
                paymentDocNo = updated.officialDocNo ?: updated.voucherNumber,
                isoDate = resolvedIso,
                companyId = cid,
                firmId = firmId,
                totalSettled = totalSettled,
                target = effectiveTarget,
                partyId = updated.partyId,
                partyName = updated.partyName
            )
            val finalStatus = when {
                unallocated >= totalSettled - 0.009 && unallocated > 0.009 -> "ADVANCE"
                unallocated > 0.009 -> "PARTIAL"
                else -> "SETTLED"
            }
            dao.updateVoucher(updated.copy(remainingBalance = unallocated, status = finalStatus))
            PartyOutstandingEngine.reconcileCompanyPartiesInDb(dao, cid)
            if (paired) {
                val payload = JSONObject().apply {
                    if (!existingVoucher.serverId.isNullOrBlank()) put("id", existingVoucher.serverId)
                    put("voucherNo", existingVoucher.officialDocNo ?: updated.voucherNumber)
                    put("partyId", party?.serverId ?: "")
                    if (party != null) put("_localPartyId", party.id)
                    put("partyName", updated.partyName)
                    put("date", resolvedIso)
                    put("amount", totalSettled)
                    put("receivedAmount", cleanReceived)
                    put("discountAmount", cleanDiscount)
                    put("paymentMode", cleanMode)
                    if (updated.bankAccountId.isNotBlank()) put("bankAccountId", updated.bankAccountId)
                    if (updated.referenceNumber.isNotBlank()) put("referenceNumber", updated.referenceNumber)
                    if (effectiveTarget != null) {
                        put("linkedInvoiceNo", effectiveTarget.officialDocNo ?: effectiveTarget.voucherNumber)
                        if (!effectiveTarget.serverId.isNullOrBlank()) {
                            put("linkedInvoiceId", effectiveTarget.serverId)
                        }
                    } else if (updated.linkedDocNo.isNotBlank()) {
                        put("linkedInvoiceNo", updated.linkedDocNo)
                    }
                    put("notes", combinedNote)
                }
                if (existingVoucher.serverId.isNullOrBlank()) {
                    val updatedPending = syncManager?.updatePendingCreatePayload("PAYMENT_IN", updated.id, payload, firmId) ?: false
                    if (!updatedPending) {
                        syncManager?.enqueueOperation("PAYMENT_IN", "CREATE", updated.id, payload, localTempRef = existingVoucher.localTempRef, firmIdOverride = firmId)
                    }
                } else {
                    syncManager?.upsertPendingUpdatePayload("PAYMENT_IN", updated.id, payload, serverEntityId = existingVoucher.serverId, baseVersion = existingVoucher.version, firmIdOverride = firmId)
                }
            }
            return@runInTransaction
        }

        val paired = isPaired()
        val tempRef = if (paired) syncManager?.generateOfflineTempRef("PAYIN") else null
        val hostHint = DateAndSeriesUtils.hostBaseSeriesHint(VoucherType.PAY_IN, settings, existingVouchers)
        val displayPayInNo = tempRef ?: resolvedVoucherNo
        val resolvedPartyName = party?.name ?: partyNameFallback.trim().uppercase(Locale.getDefault())
        val toInsert = VoucherEntity(
            companyId = cid,
            partyId = party?.id ?: 0L,
            partyName = resolvedPartyName,
            voucherType = VoucherType.PAY_IN,
            voucherNumber = displayPayInNo,
            amount = cleanReceived,
            remainingBalance = excessUnused,
            gstPercent = 0,
            dateLabel = resolvedDate,
            timeLabel = nowTime,
            status = receiptStatus,
            note = combinedNote,
            firmId = firmId,
            localTempRef = tempRef,
            syncStatus = if (paired) SyncEntityStatus.PENDING else SyncEntityStatus.LOCAL_ONLY,
            isoDate = resolvedIso,
            discountAmount = cleanDiscount,
            paidAmount = cleanReceived,
            paymentMode = cleanMode,
            bankAccountId = bankAccountId,
            referenceNumber = referenceNumber.trim(),
            linkedDocNo = linkedInvoice?.officialDocNo ?: linkedInvoice?.voucherNumber ?: ""
        )
        val localVoucherId = dao.insertVoucher(toInsert)
        postJournalForVoucher(toInsert.copy(id = localVoucherId))
        val unallocated = applyPaymentAllocation(
            sourceVoucherId = localVoucherId,
            sourceType = "PAYMENT_IN",
            paymentDocNo = displayPayInNo,
            isoDate = resolvedIso,
            companyId = cid,
            firmId = firmId,
            totalSettled = totalSettled,
            target = linkedInvoice,
            partyId = party?.id ?: 0L,
            partyName = resolvedPartyName
        )
        val finalPayInStatus = when {
            unallocated >= totalSettled - 0.009 && unallocated > 0.009 -> "ADVANCE"
            unallocated > 0.009 -> "PARTIAL"
            else -> "SETTLED"
        }
        dao.updateVoucher(toInsert.copy(id = localVoucherId, remainingBalance = unallocated, status = finalPayInStatus))

        if (paired) {
            val payload = JSONObject().apply {
                put("voucherNo", hostHint)
                put("partyId", party?.serverId ?: "")
                if (party != null) put("_localPartyId", party.id)
                put("partyName", resolvedPartyName)
                put("date", resolvedIso)
                // Windows RC91 Host expects `amount` = gross settled (cash + discount) and computes received = amount - discountAmount
                put("amount", totalSettled)
                put("receivedAmount", cleanReceived)
                put("discountAmount", cleanDiscount)
                put("paymentMode", cleanMode)
                if (bankAccountId.isNotBlank()) put("bankAccountId", bankAccountId)
                if (referenceNumber.isNotBlank()) put("referenceNumber", referenceNumber.trim())
                if (linkedInvoice != null) {
                    put("linkedInvoiceNo", linkedInvoice.officialDocNo ?: linkedInvoice.voucherNumber)
                    if (!linkedInvoice.serverId.isNullOrBlank()) {
                        put("linkedInvoiceId", linkedInvoice.serverId)
                    }
                }
                put("notes", combinedNote)
                if (!tempRef.isNullOrBlank()) put("localTempRef", tempRef)
            }
            syncManager?.enqueueOperation(
                entityType = "PAYMENT_IN",
                operationType = "CREATE",
                localEntityId = localVoucherId,
                payload = payload,
                localTempRef = tempRef
            )
        }

        PartyOutstandingEngine.reconcileCompanyPartiesInDb(dao, cid)
        }
    }

    suspend fun recordPaymentOut(
        existingVoucher: VoucherEntity? = null,
        party: PartyEntity?,
        partyNameFallback: String,
        voucherNumber: String,
        dateLabel: String,
        paidAmount: Double,
        discountAmount: Double,
        paymentMode: String,
        linkedBill: VoucherEntity?,
        remarks: String,
        bankAccountId: String = "",
        referenceNumber: String = ""
    ) {
        requireFiniteNonNegative(paidAmount, "paidAmount")
        requireFiniteNonNegative(discountAmount, "discountAmount")
        val cleanPaid = WindowsInvoiceMathEngine.roundMoney(abs(paidAmount))
        val cleanDiscount = WindowsInvoiceMathEngine.roundMoney(abs(discountAmount))
        val totalSettled = WindowsInvoiceMathEngine.roundMoney(cleanPaid + cleanDiscount)
        if (totalSettled <= 0.009) return

        val settings = getFirmSettingsSync()
        val cid = party?.companyId ?: activeCompanyIdFlow.value
        val firmId = activeFirmId()
        val (resolvedDate, resolvedIso) = validateAndResolveDate(dateLabel, existingVoucher?.dateLabel ?: todayLabel())
        val nowTime = existingVoucher?.timeLabel ?: nowTimeLabel()
        val cleanMode = paymentMode.ifBlank { "CASH" }

        runInTransaction {
        val existingVouchers = dao.observeVouchersByCompany(cid).first()
        val resolvedVoucherNo = voucherNumber.trim().ifBlank {
            existingVoucher?.voucherNumber ?: DateAndSeriesUtils.nextLocalSequentialNumber(VoucherType.PAY_OUT, settings, existingVouchers)
        }
        val guardRes = com.example.domain.WindowsAccountingGuard.validateVoucherWrite(
            voucherType = VoucherType.PAY_OUT,
            isoDate = resolvedIso,
            amount = totalSettled,
            paymentMode = cleanMode,
            candidateDocNo = resolvedVoucherNo,
            settings = settings,
            existingVouchers = existingVouchers,
            editingVoucher = existingVoucher,
            isPaired = isPaired()
        )
        if (!guardRes.allowed) {
            throw IllegalStateException(guardRes.message ?: "Blocked by accounting guard (${guardRes.errorCode})")
        }

        val referenceDue = when {
            linkedBill != null -> linkedBill.remainingBalance
            party != null && party.type == PartyType.PAYABLE -> party.balance
            else -> 0.0
        }
        val excessUnused = WindowsInvoiceMathEngine.roundMoney((totalSettled - referenceDue).coerceAtLeast(0.0))
        val voucherStatus = when {
            existingVoucher != null -> existingVoucher.status
            remarks.trim().startsWith("[EXPENSE]", ignoreCase = true) -> "PAID"
            referenceDue <= 0.009 -> "ADVANCE"
            totalSettled >= referenceDue - 0.009 -> "PAID"
            else -> "PARTIAL"
        }

        val combinedNote = if (remarks.trim().startsWith("[EXPENSE]", ignoreCase = true)) {
            remarks.trim()
        } else {
            buildString {
                append(cleanMode)
                if (cleanDiscount > 0.009) {
                    append(" • Disc ₹${String.format(Locale.US, "%.2f", cleanDiscount)}")
                }
                if (linkedBill != null) {
                    append(" • Against ${linkedBill.voucherNumber}")
                }
                if (remarks.isNotBlank() && !remarks.trim().startsWith(cleanMode)) {
                    append(" • ${remarks.trim()}")
                }
            }
        }

        if (existingVoucher != null) {
            val paired = isPaired()
            val deltaSettled = totalSettled - (existingVoucher.amount + existingVoucher.discountAmount)
            val updated = existingVoucher.copy(
                partyId = party?.id ?: existingVoucher.partyId,
                partyName = party?.name ?: partyNameFallback.trim().ifBlank { existingVoucher.partyName },
                voucherNumber = resolvedVoucherNo,
                amount = cleanPaid,
                discountAmount = cleanDiscount,
                paidAmount = cleanPaid,
                remainingBalance = if (referenceDue > 0.009) excessUnused else existingVoucher.remainingBalance,
                dateLabel = resolvedDate,
                isoDate = resolvedIso,
                paymentMode = cleanMode,
                bankAccountId = bankAccountId.ifBlank { existingVoucher.bankAccountId },
                referenceNumber = referenceNumber.trim().ifBlank { existingVoucher.referenceNumber },
            linkedDocNo = linkedBill?.voucherNumber ?: existingVoucher.linkedDocNo,
            status = voucherStatus,
            note = combinedNote,
            syncStatus = if (paired) SyncEntityStatus.PENDING else existingVoucher.syncStatus
        )
        dao.updateVoucher(updated)
        postJournalForVoucher(updated)
        restoreVoucherAllocations(existingVoucher)
        val effectiveTarget = linkedBill ?: existingVouchers.firstOrNull {
            updated.linkedDocNo.isNotBlank() &&
                (it.voucherNumber.equals(updated.linkedDocNo, true) || it.officialDocNo.equals(updated.linkedDocNo, true))
        }
        val isExpense = remarks.trim().startsWith("[EXPENSE]", ignoreCase = true)
        if (!isExpense) {
            val unallocated = applyPaymentAllocation(
                sourceVoucherId = updated.id,
                sourceType = "PAYMENT_OUT",
                paymentDocNo = updated.officialDocNo ?: updated.voucherNumber,
                isoDate = resolvedIso,
                companyId = cid,
                firmId = firmId,
                totalSettled = totalSettled,
                target = effectiveTarget,
                partyId = updated.partyId,
                partyName = updated.partyName
            )
            val finalStatus = when {
                unallocated >= totalSettled - 0.009 && unallocated > 0.009 -> "ADVANCE"
                unallocated > 0.009 -> "PARTIAL"
                else -> "PAID"
            }
            dao.updateVoucher(updated.copy(remainingBalance = unallocated, status = finalStatus))
            PartyOutstandingEngine.reconcileCompanyPartiesInDb(dao, cid)
        }
            if (paired) {
                val payload = JSONObject().apply {
                    if (!existingVoucher.serverId.isNullOrBlank()) put("id", existingVoucher.serverId)
                    put("voucherNo", existingVoucher.officialDocNo ?: updated.voucherNumber)
                    put("partyId", party?.serverId ?: "")
                    if (party != null) put("_localPartyId", party.id)
                    put("partyName", updated.partyName)
                    put("date", resolvedIso)
                    put("amount", totalSettled)
                    put("paidAmount", cleanPaid)
                    put("discountAmount", cleanDiscount)
                    put("paymentMode", cleanMode)
                    if (updated.bankAccountId.isNotBlank()) put("bankAccountId", updated.bankAccountId)
                    if (updated.referenceNumber.isNotBlank()) put("referenceNumber", updated.referenceNumber)
                    if (effectiveTarget != null) {
                        put("linkedBillNo", effectiveTarget.officialDocNo ?: effectiveTarget.voucherNumber)
                        if (!effectiveTarget.serverId.isNullOrBlank()) {
                            put("linkedBillId", effectiveTarget.serverId)
                        }
                    } else if (updated.linkedDocNo.isNotBlank()) {
                        put("linkedBillNo", updated.linkedDocNo)
                    }
                    put("notes", combinedNote)
                }
                if (existingVoucher.serverId.isNullOrBlank()) {
                    val updatedPending = syncManager?.updatePendingCreatePayload("PAYMENT_OUT", updated.id, payload, firmId) ?: false
                    if (!updatedPending) {
                        syncManager?.enqueueOperation("PAYMENT_OUT", "CREATE", updated.id, payload, localTempRef = existingVoucher.localTempRef, firmIdOverride = firmId)
                    }
                } else {
                    syncManager?.upsertPendingUpdatePayload("PAYMENT_OUT", updated.id, payload, serverEntityId = existingVoucher.serverId, baseVersion = existingVoucher.version, firmIdOverride = firmId)
                }
            }
            return@runInTransaction
        }

        val paired = isPaired()
        val tempRef = if (paired) syncManager?.generateOfflineTempRef("PAYOUT") else null
        val hostHint = DateAndSeriesUtils.hostBaseSeriesHint(VoucherType.PAY_OUT, settings, existingVouchers)
        val displayPayOutNo = tempRef ?: resolvedVoucherNo
        val resolvedPartyName = party?.name ?: partyNameFallback.trim().uppercase(Locale.getDefault())
        val toInsert = VoucherEntity(
            companyId = cid,
            partyId = party?.id ?: 0L,
            partyName = resolvedPartyName,
            voucherType = VoucherType.PAY_OUT,
            voucherNumber = displayPayOutNo,
            amount = cleanPaid,
            remainingBalance = excessUnused,
            gstPercent = 0,
            dateLabel = resolvedDate,
            timeLabel = nowTime,
            status = voucherStatus,
            note = combinedNote,
            firmId = firmId,
            localTempRef = tempRef,
            syncStatus = if (paired) SyncEntityStatus.PENDING else SyncEntityStatus.LOCAL_ONLY,
            isoDate = resolvedIso,
            discountAmount = cleanDiscount,
            paidAmount = cleanPaid,
            paymentMode = cleanMode,
            bankAccountId = bankAccountId,
            referenceNumber = referenceNumber.trim(),
            linkedDocNo = linkedBill?.officialDocNo ?: linkedBill?.voucherNumber ?: ""
        )
        val localVoucherId = dao.insertVoucher(toInsert)
        postJournalForVoucher(toInsert.copy(id = localVoucherId))
        val isExpenseVoucher = remarks.trim().startsWith("[EXPENSE]", ignoreCase = true)
        if (!isExpenseVoucher) {
            val unallocated = applyPaymentAllocation(
                sourceVoucherId = localVoucherId,
                sourceType = "PAYMENT_OUT",
                paymentDocNo = displayPayOutNo,
                isoDate = resolvedIso,
                companyId = cid,
                firmId = firmId,
                totalSettled = totalSettled,
                target = linkedBill,
                partyId = party?.id ?: 0L,
                partyName = resolvedPartyName
            )
            val finalPayOutStatus = when {
                unallocated >= totalSettled - 0.009 && unallocated > 0.009 -> "ADVANCE"
                unallocated > 0.009 -> "PARTIAL"
                else -> "PAID"
            }
            dao.updateVoucher(toInsert.copy(id = localVoucherId, remainingBalance = unallocated, status = finalPayOutStatus))
        }

        if (paired) {
            val payload = JSONObject().apply {
                put("voucherNo", hostHint)
                put("partyId", party?.serverId ?: "")
                if (party != null) put("_localPartyId", party.id)
                put("partyName", resolvedPartyName)
                put("date", resolvedIso)
                // Windows RC91 Host expects `amount` = gross settled (cash + discount) and computes paid = amount - discountAmount
                put("amount", totalSettled)
                put("paidAmount", cleanPaid)
                put("discountAmount", cleanDiscount)
                put("paymentMode", cleanMode)
                if (bankAccountId.isNotBlank()) put("bankAccountId", bankAccountId)
                if (referenceNumber.isNotBlank()) put("referenceNumber", referenceNumber.trim())
                if (linkedBill != null) {
                    put("linkedBillNo", linkedBill.officialDocNo ?: linkedBill.voucherNumber)
                    if (!linkedBill.serverId.isNullOrBlank()) {
                        put("linkedBillId", linkedBill.serverId)
                    }
                }
                put("notes", combinedNote)
                if (!tempRef.isNullOrBlank()) put("localTempRef", tempRef)
            }
            syncManager?.enqueueOperation(
                entityType = "PAYMENT_OUT",
                operationType = "CREATE",
                localEntityId = localVoucherId,
                payload = payload,
                localTempRef = tempRef
            )
        }

        if (!isExpenseVoucher) {
            PartyOutstandingEngine.reconcileCompanyPartiesInDb(dao, cid)
        }
        }
    }

    /**
     * Records a business expense natively as a Windows-compatible `PAYMENT_OUT` voucher
     * (matching Windows `App.tsx:1644`), posting directly to Operating Expenses in double-entry journals.
     */
    suspend fun recordExpense(
        category: String,
        amount: Double,
        dateLabel: String = todayLabel(),
        paymentMode: String = "CASH",
        notes: String = "",
        bankAccountId: String = "",
        partyName: String = "",
        gstRate: Double = 0.0
    ): Pair<Boolean, String> {
        return saveExpense(
            existing = null,
            category = category,
            amount = amount,
            isoDate = DateAndSeriesUtils.toIsoDate(dateLabel),
            paymentMode = paymentMode,
            bankAccountId = bankAccountId,
            partyName = partyName,
            gstRate = gstRate,
            notes = notes
        )
    }

    suspend fun settleParty(party: PartyEntity) {
        if (party.balance <= 0.0) return
        val settings = getFirmSettingsSync()
        val mode = if (settings.cashCeilingEnforced && party.balance >= settings.cashCeilingLimit) {
            "Bank Transfer (NEFT)"
        } else {
            "CASH"
        }
        if (party.type == PartyType.PAYABLE) {
            recordPaymentOut(
                party = party,
                partyNameFallback = party.name,
                voucherNumber = "",
                dateLabel = todayLabel(),
                paidAmount = party.balance,
                discountAmount = 0.0,
                paymentMode = mode,
                linkedBill = null,
                remarks = "Full balance settled"
            )
        } else {
            recordPaymentIn(
                party = party,
                partyNameFallback = party.name,
                voucherNumber = "",
                dateLabel = todayLabel(),
                receivedAmount = party.balance,
                discountAmount = 0.0,
                paymentMode = mode,
                linkedInvoice = null,
                remarks = "Full balance settled"
            )
        }
    }

    // ------------------------------------------------------------------------
    // STOCK ITEMS & INVENTORY
    // ------------------------------------------------------------------------

    suspend fun addStockItem(
        name: String,
        hsnCode: String,
        unit: String,
        quantity: Int,
        salePrice: Double,
        gstRate: Int,
        stockQuantity: Double? = null,
        itemCode: String = "",
        purchasePrice: Double = 0.0,
        mrp: Double = 0.0,
        wholesalePrice: Double = 0.0,
        barcode: String = "",
        category: String = "General",
        minStockAlert: Double = 5.0,
        isTaxInclusive: Boolean = false,
        trackInventory: Boolean = true,
        isService: Boolean = false,
        brand: String = ""
    ): Long {
        val paired = isPaired()
        val cid = activeCompanyIdFlow.value
        val firmId = activeFirmId()
        val cleanName = name.trim()
        val cleanHsn = hsnCode.trim()
        val cleanUnit = unit.trim().ifEmpty { if (isService) "SRV" else "PCS" }
        val resolvedStock = (stockQuantity ?: quantity.toDouble()).coerceAtLeast(0.0)
        val cleanPrice = WindowsInvoiceMathEngine.roundMoney(salePrice.coerceAtLeast(0.0))
        val cleanPurchase = WindowsInvoiceMathEngine.roundMoney(purchasePrice.coerceAtLeast(0.0))
        val cleanMrp = WindowsInvoiceMathEngine.roundMoney(mrp.coerceAtLeast(0.0))
        val cleanWholesale = WindowsInvoiceMathEngine.roundMoney(wholesalePrice.coerceAtLeast(0.0))

        val localId = dao.insertStockItem(
            StockItemEntity(
                companyId = cid,
                name = cleanName,
                hsnCode = cleanHsn,
                unit = cleanUnit,
                quantity = resolvedStock.roundToInt(),
                salePrice = cleanPrice,
                gstRate = gstRate,
                firmId = firmId,
                syncStatus = if (paired) SyncEntityStatus.PENDING else SyncEntityStatus.LOCAL_ONLY,
                itemCode = itemCode.trim(),
                purchasePrice = cleanPurchase,
                stockQuantity = resolvedStock,
                openingStock = resolvedStock,
                mrp = cleanMrp,
                wholesalePrice = cleanWholesale,
                barcode = barcode.trim(),
                category = category.trim().ifEmpty { "General" },
                minStockAlert = minStockAlert.coerceAtLeast(0.0),
                isTaxInclusive = isTaxInclusive,
                trackInventory = trackInventory && !isService,
                isActive = true,
                isService = isService,
                brand = brand.trim()
            )
        )
        if (resolvedStock > 0.0 && trackInventory && !isService) {
            dao.insertStockMovement(
                StockMovementEntity(
                    companyId = cid,
                    firmId = firmId,
                    itemId = localId,
                    itemName = cleanName,
                    movementType = "IN",
                    quantity = resolvedStock,
                    unitRate = if (cleanPurchase > 0.0) cleanPurchase else cleanPrice,
                    sourceDocumentType = "OPENING",
                    sourceDocNumber = "OPENING",
                    balanceAfter = resolvedStock,
                    remarks = "Opening stock (${DateAndSeriesUtils.todayIsoDate()})"
                )
            )
        }
        if (paired) {
            val payload = JSONObject().apply {
                put("name", cleanName)
                put("itemCode", itemCode.trim())
                put("code", itemCode.trim())
                put("hsnCode", cleanHsn)
                put("unit", cleanUnit)
                put("openingStock", resolvedStock)
                put("currentStock", resolvedStock)
                put("salePrice", cleanPrice)
                put("purchasePrice", cleanPurchase)
                put("mrp", cleanMrp)
                put("wholesalePrice", cleanWholesale)
                put("barcode", barcode.trim())
                put("category", category.trim().ifEmpty { "General" })
                if (brand.isNotBlank()) {
                    put("brand", brand.trim())
                    put("customField1", brand.trim())
                }
                put("minStock", minStockAlert.coerceAtLeast(0.0))
                put("gstRate", gstRate)
                put("isTaxInclusive", isTaxInclusive)
                put("trackInventory", trackInventory && !isService)
                put("type", if (isService) "SERVICE" else "PRODUCT")
            }
            syncManager?.enqueueOperation(
                entityType = "ITEM",
                operationType = "CREATE",
                localEntityId = localId,
                payload = payload
            )
        }
        return localId
    }

    suspend fun adjustStockQuantity(
        item: StockItemEntity,
        deltaQty: Int,
        deltaDouble: Double? = null,
        reason: String = "Manual Stock Adjustment",
        unitRateOverride: Double? = null,
        batchNumber: String = "",
        isoDateOverride: String = ""
    ): Int {
        val rawDelta = deltaDouble ?: deltaQty.toDouble()
        if (!rawDelta.isFinite()) throw IllegalArgumentException("Invalid stock adjustment quantity")
        if (abs(rawDelta) < 1e-6) return item.quantity
        val firmId = item.firmId.ifBlank { activeFirmId() }
        val settings = getFirmSettingsSync(activeFirmKey(item.companyId))
        val resolvedIso = isoDateOverride.ifBlank { DateAndSeriesUtils.todayIsoDate() }
        if (settings.fyLocked && settings.fyLockDate.isNotBlank()) {
            val lockIso = DateAndSeriesUtils.toIsoDate(settings.fyLockDate)
            if (lockIso.matches(Regex("""\d{4}-\d{2}-\d{2}""")) && resolvedIso <= lockIso) {
                throw IllegalStateException("Financial Year is locked up to $lockIso. Cannot adjust stock in locked period.")
            }
        }
        val rawUpdated = item.stockQuantity + rawDelta
        if (rawDelta < 0.0 && rawUpdated < -1e-6 && settings.stopSaleOnNegativeStock) {
            throw IllegalStateException(
                "Insufficient stock for ${item.name} (Available: ${item.stockQuantity}, Reduction: ${abs(rawDelta)})"
            )
        }
        val updatedStock = rawUpdated.coerceAtLeast(0.0)
        val effectiveDelta = updatedStock - item.stockQuantity
        if (abs(effectiveDelta) < 1e-6) return item.quantity
        val updatedInt = updatedStock.roundToInt()
        val paired = isPaired()
        val resolvedRate = unitRateOverride ?: if (item.purchasePrice > 0.0) item.purchasePrice else item.salePrice
        val cleanReason = reason.ifBlank { "Manual Stock Adjustment" }

        dao.updateStockItem(
            item.copy(
                quantity = updatedInt,
                stockQuantity = updatedStock,
                syncStatus = if (paired) SyncEntityStatus.PENDING else item.syncStatus
            )
        )
        val movId = dao.insertStockMovement(
            StockMovementEntity(
                companyId = item.companyId,
                firmId = firmId,
                itemId = item.id,
                serverItemId = item.serverId,
                itemName = item.name,
                movementType = if (effectiveDelta >= 0.0) "IN" else "OUT",
                quantity = abs(effectiveDelta),
                unitRate = resolvedRate,
                sourceDocumentType = "ADJUSTMENT",
                sourceDocNumber = "ADJ",
                batchNumber = batchNumber,
                balanceAfter = updatedStock,
                remarks = cleanReason,
                syncStatus = if (paired) SyncEntityStatus.PENDING else SyncEntityStatus.LOCAL_ONLY,
                isoDate = resolvedIso
            )
        )
        if (paired) {
            val payload = JSONObject().apply {
                put("itemId", item.serverId ?: "")
                put("_localItemId", item.id)
                put("itemName", item.name)
                put("adjustmentType", if (effectiveDelta >= 0.0) "INCREASE" else "DECREASE")
                put("quantity", abs(effectiveDelta))
                put("unitRate", resolvedRate)
                put("reason", cleanReason)
                put("date", resolvedIso)
                if (batchNumber.isNotBlank()) put("batchNumber", batchNumber)
            }
            syncManager?.enqueueOperation(
                entityType = "STOCK_ADJUSTMENT",
                operationType = "CREATE",
                localEntityId = movId,
                payload = payload,
                firmIdOverride = firmId
            )
        }
        return updatedInt
    }

    suspend fun updateStockItemDetails(
        existing: StockItemEntity,
        name: String,
        hsnCode: String,
        unit: String,
        salePrice: Double,
        gstRate: Int,
        itemCode: String = existing.itemCode,
        purchasePrice: Double = existing.purchasePrice,
        mrp: Double = existing.mrp,
        wholesalePrice: Double = existing.wholesalePrice,
        barcode: String = existing.barcode,
        category: String = existing.category,
        minStockAlert: Double = existing.minStockAlert,
        isTaxInclusive: Boolean = existing.isTaxInclusive,
        isService: Boolean = existing.isService,
        brand: String = existing.brand
    ) {
        val paired = isPaired()
        val updatedName = name.trim().ifBlank { existing.name }
        val updatedHsn = hsnCode.trim().ifBlank { existing.hsnCode }
        val updatedUnit = unit.trim().ifBlank { existing.unit }
        val updatedPrice = WindowsInvoiceMathEngine.roundMoney(salePrice.coerceAtLeast(0.0))
        val updatedPurchase = WindowsInvoiceMathEngine.roundMoney(purchasePrice.coerceAtLeast(0.0))
        val updatedMrp = WindowsInvoiceMathEngine.roundMoney(mrp.coerceAtLeast(0.0))
        val updatedWholesale = WindowsInvoiceMathEngine.roundMoney(wholesalePrice.coerceAtLeast(0.0))
        dao.updateStockItem(
            existing.copy(
                name = updatedName,
                hsnCode = updatedHsn,
                unit = updatedUnit,
                salePrice = updatedPrice,
                gstRate = gstRate,
                itemCode = itemCode.trim(),
                purchasePrice = updatedPurchase,
                mrp = updatedMrp,
                wholesalePrice = updatedWholesale,
                barcode = barcode.trim(),
                category = category.trim().ifBlank { existing.category },
                minStockAlert = minStockAlert.coerceAtLeast(0.0),
                isTaxInclusive = isTaxInclusive,
                isService = isService,
                trackInventory = !isService,
                brand = brand.trim(),
                syncStatus = if (paired) SyncEntityStatus.PENDING else existing.syncStatus
            )
        )
        if (paired) {
            val payload = JSONObject().apply {
                if (!existing.serverId.isNullOrBlank()) put("id", existing.serverId)
                put("name", updatedName)
                put("itemCode", itemCode.trim())
                put("code", itemCode.trim())
                put("hsnCode", updatedHsn)
                put("unit", updatedUnit)
                put("currentStock", existing.stockQuantity)
                put("salePrice", updatedPrice)
                put("purchasePrice", updatedPurchase)
                put("mrp", updatedMrp)
                put("wholesalePrice", updatedWholesale)
                put("barcode", barcode.trim())
                put("category", category.trim().ifBlank { existing.category })
                put("brand", brand.trim())
                put("customField1", brand.trim())
                put("minStock", minStockAlert.coerceAtLeast(0.0))
                put("gstRate", gstRate)
                put("isTaxInclusive", isTaxInclusive)
                put("type", if (isService) "SERVICE" else "PRODUCT")
            }
            if (existing.serverId.isNullOrBlank()) {
                val updatedPending = syncManager?.updatePendingCreatePayload("ITEM", existing.id, payload, existing.firmId) ?: false
                if (!updatedPending) {
                    syncManager?.enqueueOperation(
                        entityType = "ITEM",
                        operationType = "CREATE",
                        localEntityId = existing.id,
                        payload = payload,
                        firmIdOverride = existing.firmId
                    )
                }
            } else {
                syncManager?.upsertPendingUpdatePayload(
                    entityType = "ITEM",
                    localEntityId = existing.id,
                    payload = payload,
                    serverEntityId = existing.serverId,
                    baseVersion = existing.version,
                    firmIdOverride = existing.firmId
                )
            }
        }
    }

    /**
     * Item Deletion Protection — 100% parity with Windows EXE `checkItemDeletionProtection`.
     * Blocks deletion ONLY when ACTIVE (non-deleted, non-cancelled) transactions or non-zero stock remain.
     * Deleted/cancelled Purchase Bills, Sales Invoices, Returns, and their reversed stock movements do NOT block deletion.
     */
    suspend fun checkStockItemDeletionProtection(item: StockItemEntity): Pair<Boolean, String?> {
        val fresh = dao.getStockItemById(item.id) ?: item
        val cid = fresh.companyId
        val reasons = mutableListOf<String>()

        val activeSales = dao.countActiveVouchersForStockItemByType(cid, VoucherType.SALE, fresh.id, fresh.name)
        if (activeSales > 0) reasons.add("Linked to $activeSales active sales invoice record(s)")

        val activePurchases = dao.countActiveVouchersForStockItemByType(cid, VoucherType.PURCHASE, fresh.id, fresh.name)
        if (activePurchases > 0) reasons.add("Linked to $activePurchases active purchase bill record(s)")

        val activeCreditNotes = dao.countActiveVouchersForStockItemByType(cid, VoucherType.CREDIT_NOTE, fresh.id, fresh.name)
        if (activeCreditNotes > 0) reasons.add("Linked to $activeCreditNotes active sales return (credit note) record(s)")

        val activeDebitNotes = dao.countActiveVouchersForStockItemByType(cid, VoucherType.DEBIT_NOTE, fresh.id, fresh.name)
        if (activeDebitNotes > 0) reasons.add("Linked to $activeDebitNotes active purchase return (debit note) record(s)")

        val netAdj = dao.getActiveManualAdjustmentNetQty(cid, fresh.id)
        if (abs(netAdj) > 0.0001) {
            reasons.add("Has active stock adjustment balance ($netAdj)")
        }

        if (abs(fresh.stockQuantity - fresh.openingStock) > 0.0001) {
            reasons.add("Current stock balance is ${fresh.stockQuantity}")
        }

        return if (reasons.isEmpty()) {
            true to null
        } else {
            false to "Cannot delete \"${fresh.name}\": Protected by active records (${reasons.joinToString(", ")})."
        }
    }

    suspend fun deleteStockItem(item: StockItemEntity): String? {
        val (canDelete, blockReason) = checkStockItemDeletionProtection(item)
        if (!canDelete) return blockReason

        if (isPaired() && !item.serverId.isNullOrBlank()) {
            dao.updateStockItem(
                item.copy(
                    isDeleted = true,
                    isActive = false,
                    syncStatus = SyncEntityStatus.PENDING
                )
            )
            val payload = JSONObject().apply {
                put("id", item.serverId)
                put("name", item.name)
            }
            syncManager?.enqueueOperation(
                entityType = "ITEM",
                operationType = "DELETE",
                localEntityId = item.id,
                payload = payload,
                serverEntityId = item.serverId,
                baseVersion = item.version
            )
        } else {
            if (isPaired()) {
                syncManager?.cancelPendingOutboxForLocalEntity("ITEM", item.id, item.firmId)
            }
            dao.updateStockItem(
                item.copy(
                    isDeleted = true,
                    isActive = false
                )
            )
        }
        return null
    }

    suspend fun bulkUpdateStockItems(items: List<StockItemEntity>) {
        val paired = isPaired()
        items.forEach { item ->
            val updated = if (paired) item.copy(syncStatus = SyncEntityStatus.PENDING) else item
            dao.updateStockItem(updated)
            if (paired) {
                val payload = JSONObject().apply {
                    if (!updated.serverId.isNullOrBlank()) put("id", updated.serverId)
                    put("name", updated.name)
                    put("itemCode", updated.itemCode)
                    put("code", updated.itemCode)
                    put("hsnCode", updated.hsnCode)
                    put("unit", updated.unit)
                    put("currentStock", updated.stockQuantity)
                    put("salePrice", updated.salePrice)
                    put("purchasePrice", updated.purchasePrice)
                    put("mrp", updated.mrp)
                    put("barcode", updated.barcode)
                    put("category", updated.category)
                    put("minStockAlert", updated.minStockAlert)
                    put("isActive", updated.isActive)
                    put("gstRate", updated.gstRate)
                    put("isTaxInclusive", updated.isTaxInclusive)
                    put("type", if (updated.isService) "SERVICE" else "PRODUCT")
                }
                if (updated.serverId.isNullOrBlank()) {
                    syncManager?.updatePendingCreatePayload("ITEM", updated.id, payload)
                } else {
                    syncManager?.enqueueOperation(
                        entityType = "ITEM",
                        operationType = "UPDATE",
                        localEntityId = updated.id,
                        payload = payload,
                        serverEntityId = updated.serverId,
                        baseVersion = updated.version
                    )
                }
            }
        }
    }

    suspend fun bulkDeleteStockItems(items: List<StockItemEntity>): Pair<Int, List<String>> {
        var deleted = 0
        val blocked = mutableListOf<String>()
        items.forEach { item ->
            val err = deleteStockItem(item)
            if (err == null) deleted++ else blocked.add(err)
        }
        return deleted to blocked
    }

    suspend fun bulkUpsertStockItems(rows: List<ImportItemRow>): Pair<Int, Int> {
        val activeCid = activeCompanyIdFlow.value
        val existing = dao.observeStockItemsByCompany(activeCid).first()
        val byName = existing.associateBy { it.name.trim().lowercase(Locale.getDefault()) }.toMutableMap()
        val byBarcode = existing.filter { it.barcode.isNotBlank() }
            .associateBy { it.barcode.trim().lowercase(Locale.getDefault()) }.toMutableMap()
        val byCode = existing.filter { it.itemCode.isNotBlank() }
            .associateBy { it.itemCode.trim().lowercase(Locale.getDefault()) }.toMutableMap()
        var inserted = 0
        var updated = 0

        rows.forEach { row ->
            val trimmedName = row.name.trim()
            if (trimmedName.isEmpty()) return@forEach
            val nameKey = trimmedName.lowercase(Locale.getDefault())
            val barcodeKey = row.barcode.trim().lowercase(Locale.getDefault())
            val skuKey = row.sku.trim().lowercase(Locale.getDefault())
            val match = byName[nameKey]
                ?: barcodeKey.takeIf { it.isNotBlank() }?.let { byBarcode[it] }
                ?: skuKey.takeIf { it.isNotBlank() }?.let { byCode[it] }
            val isServiceRow = row.itemType.equals("SERVICE", ignoreCase = true)
            if (match != null) {
                updateStockItemDetails(
                    existing = match,
                    name = trimmedName,
                    hsnCode = row.hsnCode.trim().ifBlank { match.hsnCode },
                    unit = row.unit.trim().ifBlank { match.unit },
                    salePrice = row.salePrice.coerceAtLeast(0.0),
                    gstRate = row.gstRate,
                    itemCode = row.sku.trim().ifBlank { match.itemCode },
                    purchasePrice = if (row.purchasePrice > 0.0) row.purchasePrice else match.purchasePrice,
                    mrp = if (row.mrp > 0.0) row.mrp else match.mrp,
                    barcode = row.barcode.trim().ifBlank { match.barcode },
                    category = row.category.trim().ifBlank { match.category },
                    isService = isServiceRow
                )
                updated++
            } else {
                val newId = addStockItem(
                    name = trimmedName,
                    hsnCode = row.hsnCode.trim(),
                    unit = row.unit.trim().ifBlank { if (isServiceRow) "SRV" else "PCS" },
                    quantity = if (isServiceRow) 0 else row.openingStock.coerceAtLeast(0),
                    salePrice = row.salePrice.coerceAtLeast(0.0),
                    gstRate = row.gstRate,
                    itemCode = row.sku.trim(),
                    purchasePrice = row.purchasePrice.coerceAtLeast(0.0),
                    mrp = row.mrp.coerceAtLeast(0.0),
                    barcode = row.barcode.trim(),
                    category = row.category.trim().ifBlank { "General" },
                    trackInventory = !isServiceRow,
                    isService = isServiceRow
                )
                dao.getStockItemById(newId)?.let { created ->
                    byName[nameKey] = created
                    if (barcodeKey.isNotBlank()) byBarcode[barcodeKey] = created
                    if (skuKey.isNotBlank()) byCode[skuKey] = created
                }
                inserted++
            }
        }
        return inserted to updated
    }

    suspend fun bulkUpsertParties(rows: List<ImportPartyRow>): Pair<Int, Int> {
        val activeCid = activeCompanyIdFlow.value
        val existing = dao.observePartiesByCompany(activeCid).first().toMutableList()
        var inserted = 0
        var updated = 0

        fun normPhone(raw: String): String {
            val digits = raw.filter { it.isDigit() }
            return if (digits.length > 10) digits.takeLast(10) else digits
        }

        rows.forEach { row ->
            val trimmedName = row.name.trim()
            if (trimmedName.isEmpty()) return@forEach
            val rowPhone = normPhone(row.phone)
            val rowGstin = row.gstin.trim().uppercase(Locale.getDefault())
            val resolvedGroup = row.category.trim().ifBlank {
                if (row.partyType.equals("SUPPLIER", ignoreCase = true)) "Suppliers" else "General"
            }
            if (!resolvedGroup.equals("General", ignoreCase = true)) {
                val existingGroup = dao.getPartyGroupByNormalizedName(activeCid, resolvedGroup.lowercase(Locale.US))
                if (existingGroup == null || existingGroup.isDeleted) {
                    createPartyGroup(resolvedGroup)
                }
            }

            val matchIndex = existing.indexOfFirst { p ->
                p.name.trim().equals(trimmedName, ignoreCase = true) ||
                    (rowPhone.isNotBlank() && normPhone(p.phone) == rowPhone) ||
                    (rowGstin.isNotBlank() && p.gstin.trim().equals(rowGstin, ignoreCase = true))
            }

            if (matchIndex >= 0) {
                val match = existing[matchIndex]
                updatePartyDetails(
                    existing = match,
                    name = match.name,
                    area = row.address.trim().ifBlank { match.area },
                    partyGroup = resolvedGroup,
                    phone = row.phone.trim().ifBlank { match.phone },
                    gstin = rowGstin.ifBlank { match.gstin },
                    creditLimit = match.creditLimit,
                    note = match.subtitleNote
                )
                updated++
            } else {
                val resolvedType = when {
                    row.openingBalance <= 0.009 -> PartyType.SETTLED
                    row.partyType.equals("SUPPLIER", ignoreCase = true) -> PartyType.PAYABLE
                    else -> PartyType.RECEIVABLE
                }
                val newId = addParty(
                    name = trimmedName,
                    area = row.address.trim(),
                    partyGroup = resolvedGroup,
                    phone = row.phone.trim(),
                    balance = row.openingBalance.coerceAtLeast(0.0),
                    type = resolvedType,
                    note = if (row.partyType.equals("SUPPLIER", ignoreCase = true)) "Supplier • Import" else "Customer • Import",
                    gstin = rowGstin,
                    partyRole = if (row.partyType.equals("SUPPLIER", ignoreCase = true)) "SUPPLIER" else "CUSTOMER"
                )
                dao.getPartyById(newId)?.let { existing.add(it) }
                inserted++
            }
        }
        return inserted to updated
    }

    // ------------------------------------------------------------------------
    // STAFF MEMBERS, SERIAL / IMEI & LOYALTY LEDGER (Room v7 + Host Sync)
    // ------------------------------------------------------------------------

    suspend fun saveStaffMember(
        existing: StaffMemberEntity? = null,
        name: String,
        phone: String,
        email: String,
        role: String,
        status: String = "ACTIVE",
        permissionsJson: String = "{}",
        password: String = ""
    ): Long {
        val paired = isPaired()
        val cid = activeCompanyIdFlow.value
        val firmId = activeFirmId()
        val cleanName = name.trim()
        val cleanPhone = phone.trim()
        val cleanEmail = email.trim().lowercase(Locale.US)
        val cleanRole = role.trim().uppercase(Locale.US).ifBlank { "BILLER" }
        val cleanStatus = status.trim().uppercase(Locale.US).ifBlank { "ACTIVE" }
        val now = System.currentTimeMillis()

        val savedId = if (existing != null) {
            val updated = existing.copy(
                name = cleanName.ifBlank { existing.name },
                phone = cleanPhone.ifBlank { existing.phone },
                email = cleanEmail,
                role = cleanRole,
                status = cleanStatus,
                permissionsJson = permissionsJson.ifBlank { existing.permissionsJson },
                syncStatus = if (paired) SyncEntityStatus.PENDING else existing.syncStatus,
                updatedAt = now
            )
            dao.updateStaffMember(updated)
            existing.id
        } else {
            dao.insertStaffMember(
                StaffMemberEntity(
                    companyId = cid,
                    firmId = firmId,
                    name = cleanName,
                    phone = cleanPhone,
                    email = cleanEmail,
                    role = cleanRole,
                    status = cleanStatus,
                    permissionsJson = permissionsJson.ifBlank { "{}" },
                    syncStatus = if (paired) SyncEntityStatus.PENDING else SyncEntityStatus.LOCAL_ONLY,
                    updatedAt = now
                )
            )
        }

        if (paired) {
            val payload = JSONObject().apply {
                if (existing != null && !existing.serverId.isNullOrBlank()) put("id", existing.serverId)
                put("name", cleanName)
                put("phone", cleanPhone)
                put("email", cleanEmail)
                put("role", cleanRole)
                put("status", cleanStatus)
                if (password.isNotBlank()) {
                    val encPassword = syncManager?.tokenStore?.encryptString(password).orEmpty()
                    if (encPassword.startsWith("GCM:")) {
                        put("password_enc", encPassword)
                    }
                }
                try {
                    put("permissions", JSONObject(permissionsJson.ifBlank { "{}" }))
                } catch (_: Exception) {}
            }
            if (existing == null || existing.serverId.isNullOrBlank()) {
                val updatedPending = if (existing != null) {
                    syncManager?.updatePendingCreatePayload("STAFF_USER", savedId, payload) ?: false
                } else false
                if (!updatedPending) {
                    syncManager?.enqueueOperation("STAFF_USER", "CREATE", savedId, payload)
                }
            } else {
                syncManager?.enqueueOperation("STAFF_USER", "UPDATE", savedId, payload, serverEntityId = existing.serverId)
            }
        }
        return savedId
    }

    suspend fun deleteStaffMember(staff: StaffMemberEntity) {
        if (isPaired() && !staff.serverId.isNullOrBlank()) {
            dao.updateStaffMember(staff.copy(isDeleted = true, status = "INACTIVE", syncStatus = SyncEntityStatus.PENDING, updatedAt = System.currentTimeMillis()))
            val payload = JSONObject().apply { put("id", staff.serverId) }
            syncManager?.enqueueOperation("STAFF_USER", "DELETE", staff.id, payload, serverEntityId = staff.serverId)
        } else {
            if (isPaired()) syncManager?.cancelPendingOutboxForLocalEntity("STAFF_USER", staff.id, staff.firmId)
            dao.updateStaffMember(staff.copy(isDeleted = true, status = "INACTIVE", updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun saveSerialRecord(
        item: StockItemEntity,
        serialNumber: String,
        imei1: String = "",
        imei2: String = "",
        status: String = "IN_STOCK",
        warrantyMonths: Int = 12,
        warrantyExpiryDate: String = "",
        notes: String = ""
    ): Long {
        val paired = isPaired()
        val cleanSn = serialNumber.trim()
        val now = System.currentTimeMillis()
        val localId = dao.insertSerialRecord(
            SerialImeiEntity(
                companyId = item.companyId,
                firmId = item.firmId.ifBlank { activeFirmId() },
                itemId = item.id,
                serverItemId = item.serverId,
                itemName = item.name,
                serialNumber = cleanSn,
                imei1 = imei1.trim(),
                imei2 = imei2.trim(),
                status = status.uppercase(Locale.US).ifBlank { "IN_STOCK" },
                warrantyMonths = warrantyMonths,
                warrantyExpiryDate = warrantyExpiryDate.trim(),
                notes = notes.trim(),
                syncStatus = if (paired) SyncEntityStatus.PENDING else SyncEntityStatus.LOCAL_ONLY,
                updatedAt = now
            )
        )
        if (paired) {
            val payload = JSONObject().apply {
                put("itemId", item.serverId ?: "")
                put("_localItemId", item.id)
                put("serialNumber", cleanSn)
                if (imei1.isNotBlank()) put("imei1", imei1.trim())
                if (imei2.isNotBlank()) put("imei2", imei2.trim())
                put("status", status.uppercase(Locale.US).ifBlank { "IN_STOCK" })
                put("warrantyPeriodMonths", warrantyMonths)
                if (warrantyExpiryDate.isNotBlank()) put("warrantyExpiryDate", warrantyExpiryDate.trim())
                if (notes.isNotBlank()) put("notes", notes.trim())
            }
            syncManager?.enqueueOperation("SERIAL_IMEI", "CREATE", localId, payload)
        }
        return localId
    }

    suspend fun updateSerialStatus(record: SerialImeiEntity, newStatus: String, saleInvoiceNo: String = "", customerName: String = "") {
        val paired = isPaired()
        val updated = record.copy(
            status = newStatus.uppercase(Locale.US),
            saleInvoiceNo = saleInvoiceNo.ifBlank { record.saleInvoiceNo },
            customerName = customerName.ifBlank { record.customerName },
            syncStatus = if (paired) SyncEntityStatus.PENDING else record.syncStatus,
            updatedAt = System.currentTimeMillis()
        )
        dao.updateSerialRecord(updated)
        if (paired) {
            val payload = JSONObject().apply {
                if (!record.serverId.isNullOrBlank()) put("id", record.serverId)
                put("itemId", record.serverItemId ?: "")
                put("_localItemId", record.itemId)
                put("serialNumber", record.serialNumber)
                put("status", updated.status)
                if (updated.saleInvoiceNo.isNotBlank()) put("saleInvoiceNumber", updated.saleInvoiceNo)
                if (updated.customerName.isNotBlank()) put("customerName", updated.customerName)
            }
            if (record.serverId.isNullOrBlank()) {
                syncManager?.updatePendingCreatePayload("SERIAL_IMEI", record.id, payload)
            } else {
                syncManager?.enqueueOperation("SERIAL_IMEI", "UPDATE", record.id, payload, serverEntityId = record.serverId, baseVersion = record.version)
            }
        }
    }

    suspend fun deleteSerialRecord(record: SerialImeiEntity) {
        if (isPaired() && !record.serverId.isNullOrBlank()) {
            dao.updateSerialRecord(record.copy(isDeleted = true, syncStatus = SyncEntityStatus.PENDING, updatedAt = System.currentTimeMillis()))
            val payload = JSONObject().apply { put("id", record.serverId) }
            syncManager?.enqueueOperation("SERIAL_IMEI", "DELETE", record.id, payload, serverEntityId = record.serverId, baseVersion = record.version)
        } else {
            if (isPaired()) syncManager?.cancelPendingOutboxForLocalEntity("SERIAL_IMEI", record.id, record.firmId)
            dao.updateSerialRecord(record.copy(isDeleted = true, updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun recordLoyaltyTransaction(
        party: PartyEntity,
        type: String,
        points: Double,
        monetaryValue: Double = points,
        newBalance: Double = 0.0,
        invoiceNo: String = "",
        notes: String = ""
    ): Long {
        val paired = isPaired()
        val isoDate = DateAndSeriesUtils.todayIsoDate()
        val cleanType = type.trim().uppercase(Locale.US).ifBlank { "EARN" }
        val localId = dao.insertLoyaltyTransaction(
            LoyaltyTransactionEntity(
                companyId = party.companyId,
                firmId = party.firmId.ifBlank { activeFirmId() },
                partyId = party.id,
                partyName = party.name,
                invoiceNo = invoiceNo.trim(),
                type = cleanType,
                points = points,
                monetaryValue = monetaryValue,
                balanceAfter = newBalance,
                isoDate = isoDate,
                notes = notes.trim(),
                syncStatus = if (paired) SyncEntityStatus.PENDING else SyncEntityStatus.LOCAL_ONLY
            )
        )
        if (paired) {
            val payload = JSONObject().apply {
                put("partyId", party.serverId ?: "")
                put("_localPartyId", party.id)
                put("partyName", party.name)
                put("type", cleanType)
                put("points", points)
                put("monetaryValue", monetaryValue)
                put("newBalance", newBalance)
                put("date", isoDate)
                if (invoiceNo.isNotBlank()) put("invoiceNo", invoiceNo.trim())
                if (notes.isNotBlank()) put("notes", notes.trim())
            }
            syncManager?.enqueueOperation("LOYALTY_TRANSACTION", "CREATE", localId, payload)
        }
        return localId
    }

    // ------------------------------------------------------------------------
    // RC95 / v1.6.0 PARITY: CONTRA, MANUAL JOURNAL, EXPENSE, INCOME, BANK, FY CLOSE
    // ------------------------------------------------------------------------

    private suspend fun checkFyLockedForDate(companyId: Int, isoDate: String): String? {
        val settings = getFirmSettingsSync(activeFirmKey(companyId))
        if (settings.fyLocked && settings.fyLockDate.isNotBlank()) {
            val lockIso = DateAndSeriesUtils.toIsoDate(settings.fyLockDate)
            val txIso = DateAndSeriesUtils.toIsoDate(isoDate)
            if (lockIso.matches(Regex("""\d{4}-\d{2}-\d{2}""")) &&
                txIso.matches(Regex("""\d{4}-\d{2}-\d{2}""")) &&
                txIso <= lockIso
            ) {
                return "Financial Year is locked up to $lockIso. Cannot create, modify, or delete locked period entries."
            }
        }
        return null
    }

    suspend fun saveContraVoucher(
        existing: ContraVoucherEntity? = null,
        fromAccount: String,
        toAccount: String,
        amount: Double,
        isoDate: String = DateAndSeriesUtils.todayIsoDate(),
        narration: String = ""
    ): Pair<Boolean, String> {
        val cleanFrom = fromAccount.trim()
        val cleanTo = toAccount.trim()
        val cleanAmt = WindowsInvoiceMathEngine.roundMoney(amount)
        if (cleanFrom.isBlank() || cleanTo.isBlank() || cleanFrom.equals(cleanTo, ignoreCase = true)) {
            return false to "Contra requires distinct source and destination accounts."
        }
        if (cleanAmt <= 0.0) return false to "Contra amount must be greater than 0."
        val paired = isPaired()
        val cid = activeCompanyIdFlow.value
        val firmId = activeFirmId()
        val resolvedIso = DateAndSeriesUtils.toIsoDate(isoDate)
        checkFyLockedForDate(cid, resolvedIso)?.let { return false to it }
        val tempRef = existing?.localTempRef ?: syncManager?.generateOfflineTempRef("CTR")
        val docNo = existing?.voucherNo?.ifBlank { null } ?: tempRef ?: "CTR-${System.currentTimeMillis() % 100000}"
        val now = System.currentTimeMillis()
        val savedId = if (existing != null) {
            dao.updateContraVoucher(
                existing.copy(
                    fromAccount = cleanFrom, toAccount = cleanTo, amount = cleanAmt,
                    isoDate = resolvedIso, narration = narration.trim(),
                    syncStatus = if (paired) SyncEntityStatus.PENDING else existing.syncStatus, updatedAt = now
                )
            )
            existing.id
        } else {
            dao.insertContraVoucher(
                ContraVoucherEntity(
                    companyId = cid, firmId = firmId, localTempRef = tempRef, voucherNo = docNo,
                    isoDate = resolvedIso, fromAccount = cleanFrom,
                    toAccount = cleanTo, amount = cleanAmt, narration = narration.trim(),
                    syncStatus = if (paired) SyncEntityStatus.PENDING else SyncEntityStatus.LOCAL_ONLY, updatedAt = now
                )
            )
        }
        rebuildJournalsForActiveCompany()
        if (paired) {
            val payload = JSONObject().apply {
                if (!existing?.serverId.isNullOrBlank()) put("id", existing?.serverId)
                put("voucherNo", docNo)
                put("date", resolvedIso)
                put("fromAccount", cleanFrom)
                put("toAccount", cleanTo)
                put("amount", cleanAmt)
                put("narration", narration.trim())
            }
            if (existing?.serverId.isNullOrBlank()) {
                val updatedPending = if (existing != null) {
                    syncManager?.updatePendingCreatePayload("CONTRA", savedId, payload, firmId) ?: false
                } else false
                if (!updatedPending) {
                    syncManager?.enqueueOperation("CONTRA", "CREATE", savedId, payload, localTempRef = tempRef, firmIdOverride = firmId)
                }
            } else {
                syncManager?.upsertPendingUpdatePayload(
                    entityType = "CONTRA",
                    localEntityId = savedId,
                    payload = payload,
                    serverEntityId = existing?.serverId,
                    baseVersion = existing?.version ?: 1,
                    firmIdOverride = firmId
                )
            }
        }
        return true to "Contra $docNo saved"
    }

    suspend fun deleteContraVoucher(contra: ContraVoucherEntity) {
        checkFyLockedForDate(contra.companyId, contra.isoDate)?.let { throw IllegalStateException(it) }
        val now = System.currentTimeMillis()
        if (isPaired() && !contra.serverId.isNullOrBlank()) {
            dao.updateContraVoucher(contra.copy(isDeleted = true, syncStatus = SyncEntityStatus.PENDING, updatedAt = now))
            syncManager?.enqueueOperation("CONTRA", "DELETE", contra.id, JSONObject().put("id", contra.serverId), serverEntityId = contra.serverId, baseVersion = contra.version, firmIdOverride = contra.firmId)
        } else {
            if (isPaired()) syncManager?.cancelPendingOutboxForLocalEntity("CONTRA", contra.id, contra.firmId)
            dao.updateContraVoucher(contra.copy(isDeleted = true, updatedAt = now))
        }
        rebuildJournalsForActiveCompany()
    }

    suspend fun saveManualJournal(
        existing: ManualJournalEntity? = null,
        isoDate: String = DateAndSeriesUtils.todayIsoDate(),
        narration: String,
        lines: List<Triple<String, String, Pair<Double, Double>>> // (accountName, accountGroup, (debit, credit))
    ): Pair<Boolean, String> {
        val validLines = lines.filter { it.first.isNotBlank() && (it.third.first > 0.004 || it.third.second > 0.004) }
        if (validLines.size < 2) return false to "Manual journal requires at least 2 lines."
        val totalDr = WindowsInvoiceMathEngine.roundMoney(validLines.sumOf { it.third.first.coerceAtLeast(0.0) })
        val totalCr = WindowsInvoiceMathEngine.roundMoney(validLines.sumOf { it.third.second.coerceAtLeast(0.0) })
        if (totalDr <= 0.0 || abs(totalDr - totalCr) > 0.01) {
            return false to "Journal must be balanced (Debit $totalDr != Credit $totalCr)."
        }
        val linesArr = JSONArray()
        validLines.forEach { (acc, grp, drcr) ->
            linesArr.put(JSONObject().apply {
                put("accountName", acc.trim())
                put("accountGroup", grp.trim().uppercase(Locale.US).ifBlank { "ASSET" })
                put("debit", WindowsInvoiceMathEngine.roundMoney(drcr.first.coerceAtLeast(0.0)))
                put("credit", WindowsInvoiceMathEngine.roundMoney(drcr.second.coerceAtLeast(0.0)))
            })
        }
        val paired = isPaired()
        val cid = activeCompanyIdFlow.value
        val firmId = activeFirmId()
        val resolvedIso = DateAndSeriesUtils.toIsoDate(isoDate)
        checkFyLockedForDate(cid, resolvedIso)?.let { return false to it }
        val tempRef = existing?.localTempRef ?: syncManager?.generateOfflineTempRef("JV")
        val docNo = existing?.voucherNo?.ifBlank { null } ?: tempRef ?: "JV-${System.currentTimeMillis() % 100000}"
        val now = System.currentTimeMillis()
        val savedId = if (existing != null) {
            dao.updateManualJournal(
                existing.copy(
                    isoDate = resolvedIso, narration = narration.trim(),
                    linesJson = linesArr.toString(), totalDebit = totalDr, totalCredit = totalCr,
                    syncStatus = if (paired) SyncEntityStatus.PENDING else existing.syncStatus, updatedAt = now
                )
            )
            existing.id
        } else {
            dao.insertManualJournal(
                ManualJournalEntity(
                    companyId = cid, firmId = firmId, localTempRef = tempRef, voucherNo = docNo,
                    isoDate = resolvedIso, narration = narration.trim(),
                    linesJson = linesArr.toString(), totalDebit = totalDr, totalCredit = totalCr,
                    syncStatus = if (paired) SyncEntityStatus.PENDING else SyncEntityStatus.LOCAL_ONLY, updatedAt = now
                )
            )
        }
        rebuildJournalsForActiveCompany()
        if (paired) {
            val payload = JSONObject().apply {
                if (!existing?.serverId.isNullOrBlank()) put("id", existing?.serverId)
                put("voucherNo", docNo)
                put("date", resolvedIso)
                put("narration", narration.trim())
                put("lines", linesArr)
            }
            if (existing?.serverId.isNullOrBlank()) {
                val updatedPending = if (existing != null) {
                    syncManager?.updatePendingCreatePayload("MANUAL_JOURNAL", savedId, payload, firmId) ?: false
                } else false
                if (!updatedPending) {
                    syncManager?.enqueueOperation("MANUAL_JOURNAL", "CREATE", savedId, payload, localTempRef = tempRef, firmIdOverride = firmId)
                }
            } else {
                syncManager?.upsertPendingUpdatePayload(
                    entityType = "MANUAL_JOURNAL",
                    localEntityId = savedId,
                    payload = payload,
                    serverEntityId = existing?.serverId,
                    baseVersion = existing?.version ?: 1,
                    firmIdOverride = firmId
                )
            }
        }
        return true to "Journal $docNo saved"
    }

    suspend fun deleteManualJournal(mj: ManualJournalEntity) {
        checkFyLockedForDate(mj.companyId, mj.isoDate)?.let { throw IllegalStateException(it) }
        val now = System.currentTimeMillis()
        if (isPaired() && !mj.serverId.isNullOrBlank()) {
            dao.updateManualJournal(mj.copy(isDeleted = true, syncStatus = SyncEntityStatus.PENDING, updatedAt = now))
            syncManager?.enqueueOperation("MANUAL_JOURNAL", "DELETE", mj.id, JSONObject().put("id", mj.serverId), serverEntityId = mj.serverId, baseVersion = mj.version, firmIdOverride = mj.firmId)
        } else {
            if (isPaired()) syncManager?.cancelPendingOutboxForLocalEntity("MANUAL_JOURNAL", mj.id, mj.firmId)
            dao.updateManualJournal(mj.copy(isDeleted = true, updatedAt = now))
        }
        rebuildJournalsForActiveCompany()
    }

    suspend fun saveExpense(
        existing: ExpenseEntity? = null,
        category: String,
        amount: Double,
        isoDate: String = DateAndSeriesUtils.todayIsoDate(),
        paymentMode: String = "CASH",
        bankAccountId: String = "",
        partyName: String = "",
        gstRate: Double = 0.0,
        notes: String = ""
    ): Pair<Boolean, String> {
        if (!amount.isFinite() || !gstRate.isFinite()) return false to "Invalid numeric amount."
        val cleanCat = category.trim().ifBlank { "General Expense" }
        val cleanAmt = WindowsInvoiceMathEngine.roundMoney(amount)
        if (cleanAmt <= 0.0) return false to "Expense amount must be greater than 0."
        val cleanGstRate = gstRate.coerceIn(0.0, 28.0)
        val gstAmt = if (cleanGstRate > 0.0) WindowsInvoiceMathEngine.roundMoney(cleanAmt - (cleanAmt / (1.0 + cleanGstRate / 100.0))) else 0.0
        val paired = isPaired()
        val cid = activeCompanyIdFlow.value
        val firmId = activeFirmId()
        val resolvedIso = DateAndSeriesUtils.toIsoDate(isoDate)
        checkFyLockedForDate(cid, resolvedIso)?.let { return false to it }
        val cleanMode = paymentMode.trim().uppercase(Locale.US).ifBlank { "CASH" }
        val tempRef = existing?.localTempRef ?: syncManager?.generateOfflineTempRef("EXP")
        val docNo = existing?.voucherNo?.ifBlank { null } ?: tempRef ?: "EXP-${System.currentTimeMillis() % 100000}"
        val now = System.currentTimeMillis()
        val savedId = if (existing != null) {
            dao.updateExpense(
                existing.copy(
                    category = cleanCat, partyName = partyName.trim(), amount = cleanAmt,
                    gstRate = cleanGstRate, gstAmount = gstAmt, isoDate = resolvedIso,
                    paymentMode = cleanMode,
                    bankAccountId = bankAccountId.trim(), notes = notes.trim(),
                    syncStatus = if (paired) SyncEntityStatus.PENDING else existing.syncStatus, updatedAt = now
                )
            )
            existing.id
        } else {
            dao.insertExpense(
                ExpenseEntity(
                    companyId = cid, firmId = firmId, localTempRef = tempRef, voucherNo = docNo,
                    isoDate = resolvedIso, category = cleanCat,
                    partyName = partyName.trim(), amount = cleanAmt, gstRate = cleanGstRate,
                    gstAmount = gstAmt, paymentMode = cleanMode,
                    bankAccountId = bankAccountId.trim(), notes = notes.trim(),
                    syncStatus = if (paired) SyncEntityStatus.PENDING else SyncEntityStatus.LOCAL_ONLY, updatedAt = now
                )
            )
        }
        rebuildJournalsForActiveCompany()
        if (paired) {
            val payload = JSONObject().apply {
                if (!existing?.serverId.isNullOrBlank()) put("id", existing?.serverId)
                put("voucherNo", docNo)
                put("date", resolvedIso)
                put("category", cleanCat)
                put("partyName", partyName.trim())
                put("amount", cleanAmt)
                put("gstRate", cleanGstRate)
                put("gstAmount", gstAmt)
                put("paymentMode", cleanMode)
                put("bankAccountId", bankAccountId.trim())
                put("notes", notes.trim())
            }
            if (existing?.serverId.isNullOrBlank()) {
                val updatedPending = if (existing != null) {
                    syncManager?.updatePendingCreatePayload("EXPENSE", savedId, payload, firmId) ?: false
                } else false
                if (!updatedPending) {
                    syncManager?.enqueueOperation("EXPENSE", "CREATE", savedId, payload, localTempRef = tempRef, firmIdOverride = firmId)
                }
            } else {
                syncManager?.upsertPendingUpdatePayload(
                    entityType = "EXPENSE",
                    localEntityId = savedId,
                    payload = payload,
                    serverEntityId = existing?.serverId,
                    baseVersion = existing?.version ?: 1,
                    firmIdOverride = firmId
                )
            }
        }
        return true to "Expense $cleanCat saved"
    }

    suspend fun deleteExpense(expense: ExpenseEntity) {
        checkFyLockedForDate(expense.companyId, expense.isoDate)?.let { throw IllegalStateException(it) }
        val now = System.currentTimeMillis()
        if (isPaired() && !expense.serverId.isNullOrBlank()) {
            dao.updateExpense(expense.copy(isDeleted = true, syncStatus = SyncEntityStatus.PENDING, updatedAt = now))
            syncManager?.enqueueOperation("EXPENSE", "DELETE", expense.id, JSONObject().put("id", expense.serverId), serverEntityId = expense.serverId, baseVersion = expense.version, firmIdOverride = expense.firmId)
        } else {
            if (isPaired()) syncManager?.cancelPendingOutboxForLocalEntity("EXPENSE", expense.id, expense.firmId)
            dao.updateExpense(expense.copy(isDeleted = true, updatedAt = now))
        }
        rebuildJournalsForActiveCompany()
    }

    suspend fun saveIncome(
        existing: IncomeEntity? = null,
        category: String,
        amount: Double,
        isoDate: String = DateAndSeriesUtils.todayIsoDate(),
        paymentMode: String = "CASH",
        bankAccountId: String = "",
        partyName: String = "",
        gstRate: Double = 0.0,
        notes: String = ""
    ): Pair<Boolean, String> {
        if (!amount.isFinite() || !gstRate.isFinite()) return false to "Invalid numeric amount."
        val cleanCat = category.trim().ifBlank { "Other Income" }
        val cleanAmt = WindowsInvoiceMathEngine.roundMoney(amount)
        if (cleanAmt <= 0.0) return false to "Income amount must be greater than 0."
        val cleanGstRate = gstRate.coerceIn(0.0, 28.0)
        val gstAmt = if (cleanGstRate > 0.0) WindowsInvoiceMathEngine.roundMoney(cleanAmt - (cleanAmt / (1.0 + cleanGstRate / 100.0))) else 0.0
        val paired = isPaired()
        val cid = activeCompanyIdFlow.value
        val firmId = activeFirmId()
        val resolvedIso = DateAndSeriesUtils.toIsoDate(isoDate)
        checkFyLockedForDate(cid, resolvedIso)?.let { return false to it }
        val cleanMode = paymentMode.trim().uppercase(Locale.US).ifBlank { "CASH" }
        val tempRef = existing?.localTempRef ?: syncManager?.generateOfflineTempRef("INC")
        val docNo = existing?.voucherNo?.ifBlank { null } ?: tempRef ?: "INC-${System.currentTimeMillis() % 100000}"
        val now = System.currentTimeMillis()
        val savedId = if (existing != null) {
            dao.updateIncome(
                existing.copy(
                    category = cleanCat, partyName = partyName.trim(), amount = cleanAmt,
                    gstRate = cleanGstRate, gstAmount = gstAmt, isoDate = resolvedIso,
                    paymentMode = cleanMode,
                    bankAccountId = bankAccountId.trim(), notes = notes.trim(),
                    syncStatus = if (paired) SyncEntityStatus.PENDING else existing.syncStatus, updatedAt = now
                )
            )
            existing.id
        } else {
            dao.insertIncome(
                IncomeEntity(
                    companyId = cid, firmId = firmId, localTempRef = tempRef, voucherNo = docNo,
                    isoDate = resolvedIso, category = cleanCat,
                    partyName = partyName.trim(), amount = cleanAmt, gstRate = cleanGstRate,
                    gstAmount = gstAmt, paymentMode = cleanMode,
                    bankAccountId = bankAccountId.trim(), notes = notes.trim(),
                    syncStatus = if (paired) SyncEntityStatus.PENDING else SyncEntityStatus.LOCAL_ONLY, updatedAt = now
                )
            )
        }
        rebuildJournalsForActiveCompany()
        if (paired) {
            val payload = JSONObject().apply {
                if (!existing?.serverId.isNullOrBlank()) put("id", existing?.serverId)
                put("voucherNo", docNo)
                put("date", resolvedIso)
                put("category", cleanCat)
                put("partyName", partyName.trim())
                put("amount", cleanAmt)
                put("gstRate", cleanGstRate)
                put("gstAmount", gstAmt)
                put("paymentMode", cleanMode)
                put("bankAccountId", bankAccountId.trim())
                put("notes", notes.trim())
            }
            if (existing?.serverId.isNullOrBlank()) {
                val updatedPending = if (existing != null) {
                    syncManager?.updatePendingCreatePayload("INCOME", savedId, payload, firmId) ?: false
                } else false
                if (!updatedPending) {
                    syncManager?.enqueueOperation("INCOME", "CREATE", savedId, payload, localTempRef = tempRef, firmIdOverride = firmId)
                }
            } else {
                syncManager?.upsertPendingUpdatePayload(
                    entityType = "INCOME",
                    localEntityId = savedId,
                    payload = payload,
                    serverEntityId = existing?.serverId,
                    baseVersion = existing?.version ?: 1,
                    firmIdOverride = firmId
                )
            }
        }
        return true to "Income $cleanCat saved"
    }

    suspend fun deleteIncome(income: IncomeEntity) {
        checkFyLockedForDate(income.companyId, income.isoDate)?.let { throw IllegalStateException(it) }
        val now = System.currentTimeMillis()
        if (isPaired() && !income.serverId.isNullOrBlank()) {
            dao.updateIncome(income.copy(isDeleted = true, syncStatus = SyncEntityStatus.PENDING, updatedAt = now))
            syncManager?.enqueueOperation("INCOME", "DELETE", income.id, JSONObject().put("id", income.serverId), serverEntityId = income.serverId, baseVersion = income.version, firmIdOverride = income.firmId)
        } else {
            if (isPaired()) syncManager?.cancelPendingOutboxForLocalEntity("INCOME", income.id, income.firmId)
            dao.updateIncome(income.copy(isDeleted = true, updatedAt = now))
        }
        rebuildJournalsForActiveCompany()
    }

    suspend fun saveBankAccount(
        existing: BankAccountEntity? = null,
        accountHolderName: String,
        bankName: String,
        accountType: String = "Current Account",
        accountNumber: String = "",
        ifscCode: String = "",
        branchName: String = "",
        openingBalance: Double = 0.0,
        asOfDate: String = DateAndSeriesUtils.todayIsoDate(),
        upiId: String = "",
        isPrimary: Boolean = false
    ): Pair<Boolean, String> {
        val cleanBank = bankName.trim()
        val cleanHolder = accountHolderName.trim().ifBlank { cleanBank }
        if (cleanBank.isBlank() && cleanHolder.isBlank()) return false to "Bank name or account holder name is required."
        val paired = isPaired()
        val cid = activeCompanyIdFlow.value
        val firmId = activeFirmId()
        val now = System.currentTimeMillis()
        val savedId = if (existing != null) {
            dao.updateBankAccount(
                existing.copy(
                    accountHolderName = cleanHolder, bankName = cleanBank.ifBlank { cleanHolder },
                    accountType = accountType.trim().ifBlank { "Current Account" },
                    accountNumber = accountNumber.trim(), ifscCode = ifscCode.trim().uppercase(Locale.US),
                    branchName = branchName.trim(), openingBalance = WindowsInvoiceMathEngine.roundMoney(openingBalance),
                    asOfDate = asOfDate.trim(), upiId = upiId.trim(), isPrimary = isPrimary,
                    syncStatus = if (paired) SyncEntityStatus.PENDING else existing.syncStatus, updatedAt = now
                )
            )
            existing.id
        } else {
            dao.insertBankAccount(
                BankAccountEntity(
                    companyId = cid, firmId = firmId, accountHolderName = cleanHolder,
                    bankName = cleanBank.ifBlank { cleanHolder },
                    accountType = accountType.trim().ifBlank { "Current Account" },
                    accountNumber = accountNumber.trim(), ifscCode = ifscCode.trim().uppercase(Locale.US),
                    branchName = branchName.trim(), openingBalance = WindowsInvoiceMathEngine.roundMoney(openingBalance),
                    asOfDate = asOfDate.trim(), upiId = upiId.trim(), isPrimary = isPrimary,
                    isActive = true, syncStatus = if (paired) SyncEntityStatus.PENDING else SyncEntityStatus.LOCAL_ONLY,
                    updatedAt = now
                )
            )
        }
        if (isPrimary) dao.clearOtherPrimaryBanks(cid, savedId)
        if (paired) {
            val payload = JSONObject().apply {
                if (!existing?.serverId.isNullOrBlank()) put("id", existing?.serverId)
                put("accountHolderName", cleanHolder)
                put("bankName", cleanBank.ifBlank { cleanHolder })
                put("accountType", accountType.trim().ifBlank { "Current Account" })
                put("accountNumber", accountNumber.trim())
                put("ifscCode", ifscCode.trim().uppercase(Locale.US))
                put("branchName", branchName.trim())
                put("openingBalance", WindowsInvoiceMathEngine.roundMoney(openingBalance))
                put("asOfDate", asOfDate.trim())
                put("upiId", upiId.trim())
                put("isPrimary", isPrimary)
            }
            if (existing?.serverId.isNullOrBlank()) {
                val updatedPending = if (existing != null) {
                    syncManager?.updatePendingCreatePayload("BANK_ACCOUNT", savedId, payload, firmId) ?: false
                } else false
                if (!updatedPending) {
                    syncManager?.enqueueOperation("BANK_ACCOUNT", "CREATE", savedId, payload, firmIdOverride = firmId)
                }
            } else {
                syncManager?.upsertPendingUpdatePayload(
                    entityType = "BANK_ACCOUNT",
                    localEntityId = savedId,
                    payload = payload,
                    serverEntityId = existing?.serverId,
                    baseVersion = existing?.version ?: 1,
                    firmIdOverride = firmId
                )
            }
        }
        return true to "Bank account ${cleanBank.ifBlank { cleanHolder }} saved"
    }

    suspend fun saveFirmProfile(
        name: String,
        gstin: String,
        phone: String,
        email: String,
        address: String,
        state: String,
        pan: String = "",
        city: String = "",
        pincode: String = "",
        businessType: String = "",
        businessCategory: String = ""
    ) {
        val firmId = activeFirmId()
        val cid = activeCompanyIdFlow.value
        val firmKey = activeFirmKey(cid)
        val now = System.currentTimeMillis()
        val existingFirm = dao.getFirmById(firmId)
        val cleanName = name.trim().ifBlank { existingFirm?.name ?: "My Business" }
        val cleanGstin = gstin.trim().uppercase(Locale.US)
        val stateCode = WindowsInvoiceMathEngine.extractStateCode(cleanGstin) ?: existingFirm?.stateCode.orEmpty()
        val resolvedPan = pan.trim().uppercase(Locale.US)
            .ifBlank { if (cleanGstin.length >= 12) cleanGstin.substring(2, 12) else existingFirm?.pan.orEmpty() }
        if (existingFirm != null) {
            dao.upsertFirms(
                listOf(
                    existingFirm.copy(
                        name = cleanName,
                        gstin = cleanGstin,
                        phone = phone.trim(),
                        state = state.trim(),
                        address = address.trim(),
                        pan = resolvedPan,
                        stateCode = stateCode,
                        updatedAt = now
                    )
                )
            )
        }
        // Persist extended Business Profile fields in FirmSettingsEntity.extraSettingsJson (firm-isolated, zero-migration)
        val curSettings = dao.getFirmSettings(firmKey) ?: FirmSettingsEntity(firmKey = firmKey, companyId = cid)
        val exObj = runCatching {
            if (curSettings.extraSettingsJson.startsWith("{")) JSONObject(curSettings.extraSettingsJson) else JSONObject()
        }.getOrElse { JSONObject() }
        if (email.trim().isNotBlank()) exObj.put("firmEmail", email.trim())
        if (resolvedPan.isNotBlank()) exObj.put("firmPan", resolvedPan)
        if (city.trim().isNotBlank()) exObj.put("firmCity", city.trim())
        if (pincode.trim().isNotBlank()) exObj.put("firmPincode", pincode.trim())
        if (businessType.trim().isNotBlank()) exObj.put("firmBusinessType", businessType.trim())
        if (businessCategory.trim().isNotBlank()) exObj.put("firmBusinessCategory", businessCategory.trim())
        dao.upsertFirmSettings(curSettings.copy(extraSettingsJson = exObj.toString(), updatedAt = now))

        if (isPaired()) {
            val payload = JSONObject().apply {
                put("id", firmId)
                put("name", cleanName)
                put("gstin", cleanGstin)
                put("phone", phone.trim())
                put("email", email.trim())
                put("address", address.trim())
                put("fullAddress", address.trim())
                put("state", state.trim())
                put("stateCode", stateCode)
                put("pan", resolvedPan)
                put("city", city.trim())
                put("pincode", pincode.trim())
                put("businessType", businessType.trim())
                put("businessCategory", businessCategory.trim())
            }
            syncManager?.upsertPendingUpdatePayload(
                entityType = "FIRM_PROFILE",
                localEntityId = cid.toLong(),
                payload = payload,
                serverEntityId = firmId,
                baseVersion = 1,
                firmIdOverride = firmId
            )
        }
    }

    suspend fun deleteBankAccount(bank: BankAccountEntity) {
        val now = System.currentTimeMillis()
        if (isPaired() && !bank.serverId.isNullOrBlank()) {
            dao.updateBankAccount(bank.copy(isDeleted = true, isActive = false, syncStatus = SyncEntityStatus.PENDING, updatedAt = now))
            syncManager?.enqueueOperation("BANK_ACCOUNT", "DELETE", bank.id, JSONObject().put("id", bank.serverId), serverEntityId = bank.serverId, baseVersion = bank.version, firmIdOverride = bank.firmId)
        } else {
            if (isPaired()) syncManager?.cancelPendingOutboxForLocalEntity("BANK_ACCOUNT", bank.id, bank.firmId)
            dao.updateBankAccount(bank.copy(isDeleted = true, isActive = false, updatedAt = now))
        }
    }

    suspend fun closeFinancialYearAtomic(
        fyCode: String,
        startDate: String = "",
        endDate: String = "",
        lockDate: String = "",
        closingStockValuation: Double = 0.0,
        receivableCarryForward: Double = 0.0,
        payableCarryForward: Double = 0.0,
        vouchersLocked: Int = 0,
        sha256Digest: String = ""
    ) {
        val firmKey = activeFirmKey()
        val firmId = activeFirmId()
        val current = getFirmSettingsSync(firmKey)
        val paired = isPaired()
        val fyYearMatch = Regex("""(20\d{2})""").find(fyCode)?.groupValues?.getOrNull(1)?.toIntOrNull()
        val derivedStart = startDate.ifBlank {
            if (fyYearMatch != null) "$fyYearMatch-04-01" else "2026-04-01"
        }
        val derivedEnd = endDate.ifBlank {
            if (fyYearMatch != null) "${fyYearMatch + 1}-03-31" else "2027-03-31"
        }
        val effectiveLockDate = lockDate.ifBlank { derivedEnd }
        dao.upsertFirmSettings(
            current.copy(
                fyLocked = true,
                fyLockDate = effectiveLockDate,
                financialYearLabel = fyCode,
                syncStatus = if (paired) SyncEntityStatus.PENDING else SyncEntityStatus.LOCAL_ONLY,
                updatedAt = System.currentTimeMillis()
            )
        )
        if (paired) {
            val payload = JSONObject().apply {
                put("financialYear", fyCode)
                put("startDate", derivedStart)
                put("endDate", derivedEnd)
                put("lockDate", effectiveLockDate)
                put("closingStockValuation", closingStockValuation)
                put("receivableCarryForward", receivableCarryForward)
                put("payableCarryForward", payableCarryForward)
                put("vouchersLocked", vouchersLocked)
                put("sha256Digest", sha256Digest)
            }
            syncManager?.enqueueOperation(
                entityType = "FINANCIAL_YEAR_CLOSE",
                operationType = "CREATE",
                localEntityId = 0L,
                payload = payload,
                serverEntityId = firmId,
                firmIdOverride = firmId
            )
        }
    }

    suspend fun rollbackFinancialYearAtomic(fyCode: String) {
        val firmKey = activeFirmKey()
        val current = getFirmSettingsSync(firmKey)
        val paired = isPaired()
        dao.upsertFirmSettings(
            current.copy(
                fyLocked = false,
                fyLockDate = "",
                syncStatus = if (paired) SyncEntityStatus.PENDING else SyncEntityStatus.LOCAL_ONLY,
                updatedAt = System.currentTimeMillis()
            )
        )
        if (paired) {
            val payload = JSONObject().apply {
                put("financialYear", fyCode)
                put("action", "ROLLBACK")
            }
            syncManager?.enqueueOperation(
                entityType = "FINANCIAL_YEAR_CLOSE",
                operationType = "DELETE",
                localEntityId = 0L,
                payload = payload,
                serverEntityId = activeFirmId()
            )
        }
    }

    private fun todayLabel(): String = DateAndSeriesUtils.todayDisplayDate()

    private fun nowTimeLabel(): String = DateAndSeriesUtils.nowTimeLabel()
}
