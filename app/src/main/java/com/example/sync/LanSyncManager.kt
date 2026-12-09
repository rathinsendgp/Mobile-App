package com.example.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import androidx.room.withTransaction
import com.example.data.BankAccountEntity
import com.example.data.BuildXDatabase
import com.example.data.ContraVoucherEntity
import com.example.data.EWayBillEntity
import com.example.data.ExpenseEntity
import com.example.data.FirmCacheEntity
import com.example.data.FirmSettingsEntity
import com.example.data.GodownEntity
import com.example.data.GodownUserEntity
import com.example.data.IncomeEntity
import com.example.data.LoyaltyTransactionEntity
import com.example.data.ManualJournalEntity
import com.example.data.OfflineOutboxEntity
import com.example.data.PartyEntity
import com.example.data.PartyGroupEntity
import com.example.data.PartyType
import com.example.data.ProductGodownStockEntity
import com.example.data.SerialImeiEntity
import com.example.data.SettingEntryEntity
import com.example.data.StaffMemberEntity
import com.example.data.StockAdjustmentRecordEntity
import com.example.data.StockItemEntity
import com.example.data.StockMovementEntity
import com.example.data.StockReconciliationEntity
import com.example.data.StockReservationEntity
import com.example.data.StockTransferEntity
import com.example.data.StockTransferItemEntity
import com.example.data.SyncConflictEntity
import com.example.data.SyncCursorEntity
import com.example.data.SyncEntityStatus
import com.example.data.SyncOriginCursorEntity
import com.example.data.TagStyle
import com.example.data.VoucherAllocationEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherLineItemEntity
import com.example.data.VoucherType
import com.example.domain.AndroidRbacGuard
import com.example.domain.DateAndSeriesUtils
import com.example.domain.PartyOutstandingEngine
import com.example.domain.WindowsDoubleEntryEngine
import com.example.domain.WindowsInvoiceMathEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.WebSocket
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.pow

enum class LanConnectionState {
    UNPAIRED,
    ONLINE,
    OFFLINE,
    RECONNECTING,
    AUTH_EXPIRED,
    REVOKED
}

data class LanSyncUiState(
    val isPaired: Boolean = false,
    val connectionState: LanConnectionState = LanConnectionState.UNPAIRED,
    val hostUrl: String = "",
    val certFingerprint: String = "",
    val activeFirmId: String = "",
    val activeFirmName: String = "",
    val userName: String = "",
    val deviceUuid: String = "",
    val isSyncing: Boolean = false,
    val wsConnected: Boolean = false,
    val lastSyncedAt: Long = 0L,
    val pendingCount: Int = 0,
    val failedCount: Int = 0,
    val conflictCount: Int = 0,
    val lastError: String? = null,
    val lastSyncSummary: String? = null,
    val failedOperations: List<OfflineOutboxEntity> = emptyList(),
    val openConflicts: List<SyncConflictEntity> = emptyList()
) {
    /** Cached stock must always show an Offline/Stale indicator when Host is unreachable. */
    val isStockStale: Boolean get() = isPaired && connectionState != LanConnectionState.ONLINE
    val isSyncSuccess: Boolean get() = isPaired && connectionState == LanConnectionState.ONLINE && !isSyncing && lastSyncedAt > 0L && lastError.isNullOrBlank() && failedCount == 0 && conflictCount == 0
}

/**
 * Coordinates Android LAN connectivity, automatic reconnection with exponential backoff,
 * WebSocket realtime triggers, Mobile -> Windows outbox push, Windows -> Mobile CDC pull,
 * and explicit conflict tracking.
 */
class LanSyncManager(
    context: Context,
    private val database: BuildXDatabase,
    val tokenStore: SecureTokenStore = SecureTokenStore(context),
    val apiClient: HostLanApiClient = HostLanApiClient()
) {
    companion object {
        private const val TAG = "BuildX-LanSync"

        @Volatile
        private var INSTANCE: LanSyncManager? = null

        fun getInstance(context: Context, database: BuildXDatabase): LanSyncManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: LanSyncManager(context.applicationContext, database).also { INSTANCE = it }
            }
        }
    }

    private val appContext = context.applicationContext
    private val dao = database.buildXDao()
    private val godownDao = database.godownDao()

    /** Lifecycle scope for connectivity monitoring, health polling, and WS reconnect timers. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Independent persistent scope dedicated exclusively to HTTP push/pull + Room transactions.
     * Cancelling reconnect timers, health loops, or UI/ViewModel coroutines can NEVER cancel an in-flight sync.
     */
    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val syncMutex = Mutex()
    private val syncCoordinatorMutex = Mutex()
    private val tokenRefreshMutex = Mutex()
    private val started = AtomicBoolean(false)
    private val wsGeneration = AtomicLong(0L)
    private val wsLock = Any()

    @Volatile
    private var activeSyncDeferred: Deferred<Pair<Boolean, String>>? = null

    @Volatile
    private var resyncRequested = false

    private fun logI(msg: String) {
        if (!com.example.BuildConfig.DEBUG) return
        try { Log.i(TAG, msg) } catch (_: Throwable) {}
    }

    private fun logW(msg: String) {
        if (!com.example.BuildConfig.DEBUG) return
        try { Log.w(TAG, msg) } catch (_: Throwable) {}
    }

    private fun logE(msg: String, t: Throwable? = null) {
        if (!com.example.BuildConfig.DEBUG) return
        try { Log.e(TAG, msg, t) } catch (_: Throwable) {}
    }

    private fun redactSensitivePayloadJson(rawJson: String): String {
        return try {
            val obj = JSONObject(rawJson)
            obj.remove("password")
            obj.remove("password_enc")
            obj.toString()
        } catch (_: Exception) {
            rawJson
        }
    }

    private val _uiState = MutableStateFlow(
        LanSyncUiState(
            isPaired = tokenStore.isPairedAndAuthenticated(),
            connectionState = if (tokenStore.isPairedAndAuthenticated()) LanConnectionState.RECONNECTING else LanConnectionState.UNPAIRED,
            hostUrl = tokenStore.getHostUrl(),
            certFingerprint = tokenStore.getCertFingerprint(),
            activeFirmId = tokenStore.getActiveFirmId(),
            activeFirmName = tokenStore.getActiveFirmName(),
            userName = tokenStore.getUserName(),
            deviceUuid = tokenStore.getOrCreateDeviceUuid()
        )
    )
    val uiState: StateFlow<LanSyncUiState> = _uiState.asStateFlow()

    @Volatile
    private var activeWebSocket: WebSocket? = null
    private var reconnectJob: Job? = null
    private var healthLoopJob: Job? = null
    private var reconnectAttempt = 0
    private var networkCallbackRegistered = false

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            if (tokenStore.isPairedAndAuthenticated()) {
                logI("stage=NETWORK_AVAILABLE triggering reconnect & sync")
                reconnectAttempt = 0
                scope.launch {
                    checkHostAndSync("network_available")
                    if (!_uiState.value.wsConnected) connectWebSocket()
                }
            }
        }

        override fun onLost(network: Network) {
            if (tokenStore.isPairedAndAuthenticated()) {
                val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                val activeNet = cm?.activeNetwork
                val stillHasNetwork = activeNet != null &&
                    cm.getNetworkCapabilities(activeNet)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
                if (stillHasNetwork) {
                    logI("stage=NETWORK_LOST_FALLBACK activeNetworkStillAvailable=true verifying host")
                    scope.launch {
                        checkHostAndSync("network_lost_verify")
                        if (!_uiState.value.wsConnected) connectWebSocket()
                    }
                    return
                }
                logW("stage=NETWORK_LOST Wi-Fi/LAN disconnected")
                closeWebSocket()
                _uiState.update {
                    it.copy(
                        connectionState = LanConnectionState.OFFLINE,
                        wsConnected = false,
                        lastError = "Wi-Fi / LAN disconnected. Offline operations remain queued safely."
                    )
                }
            }
        }
    }

    fun start() {
        if (!started.compareAndSet(false, true)) {
            onAppForegrounded()
            return
        }
        logI("stage=MANAGER_START")
        scope.launch {
            // Crash/restart recovery: revert any operations interrupted mid-sync back to PENDING
            dao.recoverStuckSyncingOperations()
            refreshQueueMetrics()
            if (tokenStore.isPairedAndAuthenticated()) {
                registerNetworkMonitor()
                startHealthLoop()
                checkHostAndSync("app_start")
                connectWebSocket()
            }
        }
    }

    /**
     * Called when the Android Activity returns to the foreground so stalled sockets or queued
     * offline mutations synchronize promptly without cancelling any already-running sync.
     */
    fun onAppForegrounded() {
        if (!tokenStore.isPairedAndAuthenticated()) return
        if (_uiState.value.connectionState == LanConnectionState.REVOKED) return
        logI("stage=APP_FOREGROUNDED wsConnected=${_uiState.value.wsConnected}")
        scope.launch {
            registerNetworkMonitor()
            if (healthLoopJob?.isActive != true) {
                startHealthLoop()
            }
            if (activeWebSocket == null && !_uiState.value.wsConnected) {
                connectWebSocket()
            }
            triggerBackgroundSync("app_foreground")
        }
    }

    fun stop() {
        logI("stage=MANAGER_STOP")
        started.set(false)
        healthLoopJob?.cancel()
        healthLoopJob = null
        reconnectJob?.cancel()
        reconnectJob = null
        activeSyncDeferred?.cancel()
        activeSyncDeferred = null
        scope.coroutineContext.cancelChildren()
        syncScope.coroutineContext.cancelChildren()
        closeWebSocket()
        unregisterNetworkMonitor()
    }

    private fun registerNetworkMonitor() {
        if (networkCallbackRegistered) return
        try {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(req, networkCallback)
            networkCallbackRegistered = true
        } catch (_: Exception) {
        }
    }

    private fun unregisterNetworkMonitor() {
        if (!networkCallbackRegistered) return
        try {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            cm.unregisterNetworkCallback(networkCallback)
            networkCallbackRegistered = false
        } catch (_: Exception) {
        }
    }

    /**
     * Pairs (via QR token) or logs in (via manual Host URL) using real credentials.
     * Immediately pulls authoritative firm snapshot from Windows Host upon confirmation.
     */
    suspend fun pairOrLogin(
        hostUrl: String,
        certFingerprint: String,
        pairingToken: String?,
        identifier: String,
        password: String
    ): Pair<Boolean, String> {
        val cleanUrl = hostUrl.trim().trimEnd('/')
        val deviceId = tokenStore.getOrCreateDeviceUuid()
        val deviceName = tokenStore.getDeviceName()
        _uiState.update { it.copy(lastError = null) }

        val result = if (!pairingToken.isNullOrBlank()) {
            apiClient.pairAndLogin(cleanUrl, certFingerprint, pairingToken, identifier, password, deviceId, deviceName)
        } else {
            apiClient.login(cleanUrl, certFingerprint, identifier, password, deviceId, deviceName)
        }

        if (!result.ok || result.data == null) {
            val err = result.errorMessage ?: "Authentication failed"
            _uiState.update { it.copy(lastError = err) }
            return false to err
        }

        val data = result.data
        val accessToken = data.optString("accessToken")
        val refreshToken = data.optString("refreshToken")
        val userObj = data.optJSONObject("user")
        val userName = userObj?.optString("name")?.ifBlank { identifier } ?: identifier
        val firmsArr = data.optJSONArray("firms") ?: JSONArray()
        if (firmsArr.length() == 0) {
            val err = "No active firms are assigned to this account on the Windows Host."
            _uiState.update { it.copy(lastError = err) }
            return false to err
        }
        val pairedFirmId = data.optString("pairedFirmId").ifBlank {
            firmsArr.getJSONObject(0).optString("id")
        }.ifBlank {
            val err = "Windows Host returned an invalid firm identifier."
            _uiState.update { it.copy(lastError = err) }
            return false to err
        }

        val existingCachedById = dao.observeCachedFirms().first().associateBy { it.firmId }
        val usedCompanyIds = existingCachedById.values.map { it.localCompanyId }.toMutableSet()
        var maxUsedCid = maxOf(dao.getMaxUsedCompanyId(), usedCompanyIds.maxOrNull() ?: -1)

        val cachedFirms = mutableListOf<FirmCacheEntity>()
        var pairedFirmName = "My Business"
        for (i in 0 until firmsArr.length()) {
            val f = firmsArr.getJSONObject(i)
            val fid = f.optString("id")
            val rawName = f.optString("name", "").trim()
            val fname = if (rawName.isNotBlank() && rawName != "firm_primary_default") rawName else "My Business"
            if (fid == pairedFirmId) pairedFirmName = fname
            val permsObj = f.optJSONObject("permissions")
            val stateStr = f.optString("state", "West Bengal")
            val gstinStr = f.optString("gstin", "")
            val resolvedLocalCid = existingCachedById[fid]?.localCompanyId ?: run {
                val candidate = if (i !in usedCompanyIds) {
                    val existingLocalParties = dao.observePartiesByCompany(i).first()
                    val existingLocalVouchers = dao.observeVouchersByCompany(i).first()
                    val hasForeignLocalData = existingLocalParties.any { it.firmId.isNotBlank() && it.firmId != fid } ||
                        existingLocalVouchers.any { it.firmId.isNotBlank() && it.firmId != fid }
                    if (!hasForeignLocalData) i else ++maxUsedCid
                } else {
                    ++maxUsedCid
                }
                usedCompanyIds.add(candidate)
                if (candidate > maxUsedCid) maxUsedCid = candidate
                candidate
            }
            cachedFirms.add(
                FirmCacheEntity(
                    firmId = fid,
                    localCompanyId = resolvedLocalCid,
                    name = fname,
                    gstin = gstinStr,
                    phone = f.optString("phone", ""),
                    state = stateStr,
                    role = f.optString("role", "VIEWER"),
                    permissionsJson = permsObj?.toString() ?: "{}",
                    address = f.optString("address", ""),
                    pan = f.optString("pan", ""),
                    stateCode = f.optString("state_code", WindowsInvoiceMathEngine.extractStateCode(gstinStr) ?: WindowsInvoiceMathEngine.extractStateCode(stateStr) ?: "19"),
                    financialYearStart = f.optString("financial_year_start", "2026-04-01")
                )
            )
        }
        if (cachedFirms.isNotEmpty()) {
            dao.clearAllFirmsCache()
            dao.upsertFirms(cachedFirms)
        }

        tokenStore.saveSession(
            hostUrl = cleanUrl,
            certFingerprint = certFingerprint,
            accessToken = accessToken,
            refreshToken = refreshToken,
            firmId = pairedFirmId,
            firmName = pairedFirmName,
            userName = userName,
            userIdentifier = identifier
        )

        _uiState.update {
            it.copy(
                isPaired = true,
                connectionState = LanConnectionState.ONLINE,
                hostUrl = cleanUrl,
                certFingerprint = certFingerprint,
                activeFirmId = pairedFirmId,
                activeFirmName = pairedFirmName,
                userName = userName,
                lastError = null
            )
        }

        registerNetworkMonitor()
        startHealthLoop()
        withContext(syncScope.coroutineContext) {
            syncMutex.withLock {
                hydrateBootstrap(pairedFirmId)
            }
        }
        connectWebSocket()
        refreshQueueMetrics()

        return true to "Connected to $pairedFirmName on Windows Host."
    }

    suspend fun logoutAndDisconnect() {
        val hostUrl = tokenStore.getHostUrl()
        val certFp = tokenStore.getCertFingerprint()
        val access = tokenStore.getAccessToken()
        val refresh = tokenStore.getRefreshToken()
        val deviceId = tokenStore.getOrCreateDeviceUuid()
        val activeFirmId = tokenStore.getActiveFirmId().ifBlank { null }

        if (hostUrl.isNotBlank() && refresh.isNotBlank()) {
            apiClient.logout(hostUrl, certFp, access, refresh, deviceId, firmId = activeFirmId)
        }

        stop()
        // Purge cached Windows Host synced data & firms_cache on logout so restricted roles (VIEWER/BILLER)
        // never fail-open to full offline ADMIN access over cached Host records after disconnecting.
        val cachedFirms = runCatching { dao.observeCachedFirms().first() }.getOrDefault(emptyList())
        database.withTransaction {
            for (firm in cachedFirms) {
                val cid = firm.localCompanyId
                dao.clearSyncedLineItemsForCompany(cid)
                dao.clearSyncedAllocationsForCompany(cid)
                dao.clearSyncedVouchersForCompany(cid)
                dao.clearSyncedPartiesForCompany(cid)
                dao.clearSyncedPartyGroupsForCompany(cid)
                dao.clearSyncedStockMovementsForCompany(cid)
                dao.clearSyncedStockItemsForCompany(cid)
                dao.clearSyncedEWayBillsForCompany(cid)
                dao.clearSyncedStaffForCompany(cid)
                dao.clearSyncedSerialRecordsForCompany(cid)
                dao.clearSyncedLoyaltyTransactionsForCompany(cid)
                dao.clearSyncedContraVouchersForCompany(cid)
                dao.clearSyncedManualJournalsForCompany(cid)
                dao.clearSyncedExpensesForCompany(cid)
                dao.clearSyncedIncomesForCompany(cid)
                dao.clearSyncedBankAccountsForCompany(cid)
                godownDao.clearGodownUsersForFirm(firm.firmId)
                godownDao.clearGodownStockForFirm(firm.firmId)
                godownDao.clearTransferItemsForFirm(firm.firmId)
                godownDao.clearTransfersForFirm(firm.firmId)
                godownDao.clearReservationsForFirm(firm.firmId)
                godownDao.clearAdjustmentsForFirm(firm.firmId)
                godownDao.clearReconciliationsForFirm(firm.firmId)
                godownDao.clearBatchesForFirm(firm.firmId)
                godownDao.clearGodownsForFirm(firm.firmId)
                dao.deleteSyncCursorForFirm(firm.firmId)
                dao.deleteSyncConflictsForFirm(firm.firmId)
            }
            godownDao.clearAllGodownUsers()
            dao.clearAllFirmsCache()
        }
        tokenStore.clearAllPairing()
        _uiState.update {
            LanSyncUiState(
                isPaired = false,
                connectionState = LanConnectionState.UNPAIRED,
                deviceUuid = deviceId
            )
        }
    }

    /**
     * Switches the active Host firm when the user selects another firm in the company switcher.
     * Updates SecureTokenStore, clears cached per-firm godown_users permissions, reconnects the
     * WebSocket to the new firm channel, and hydrates/syncs the new firm's isolated Room cache
     * so mutations NEVER leak into the previous firm.
     */
    suspend fun switchActiveFirm(firmId: String) {
        if (!tokenStore.isPairedAndAuthenticated() || firmId.isBlank()) return
        val prevFirmId = tokenStore.getActiveFirmId()
        if (prevFirmId == firmId) return
        val firmRow = dao.getFirmById(firmId) ?: return
        logI("stage=FIRM_SWITCH from=$prevFirmId to=$firmId")
        if (prevFirmId.isNotBlank()) {
            database.withTransaction {
                godownDao.clearGodownUsersForFirm(prevFirmId)
            }
        }
        tokenStore.updateActiveFirm(firmRow.firmId, firmRow.name)
        _uiState.update {
            it.copy(
                activeFirmId = firmRow.firmId,
                activeFirmName = firmRow.name,
                lastError = null
            )
        }
        connectWebSocket()
        val existingCursor = dao.getSyncCursor(firmRow.firmId)
        if (existingCursor == null || existingCursor.lastBootstrapAt <= 0L) {
            withContext(syncScope.coroutineContext) {
                syncMutex.withLock {
                    hydrateBootstrap(firmRow.firmId)
                }
            }
        } else {
            triggerBackgroundSync("firm_switch")
        }
        refreshQueueMetrics()
    }

    /**
     * Controlled fresh-start business data reset: removes all cached business records, outbox items,
     * cursors, conflicts, stock movements, godown tables, and journals cleanly without touching Room schemas or migrations.
     */
    suspend fun resetLocalBusinessData(clearPairing: Boolean = false) {
        logI("stage=RESET_LOCAL_DATA clearPairing=$clearPairing")
        if (clearPairing) {
            logoutAndDisconnect()
        }
        database.withTransaction {
            dao.clearAllVoucherLineItems()
            dao.clearAllVoucherAllocations()
            dao.clearAllStockMovements()
            dao.clearAllJournalLines()
            dao.clearAllJournalVouchers()
            dao.clearAllVouchers()
            dao.clearAllParties()
            dao.clearAllPartyGroups()
            dao.clearAllStockItems()
            dao.clearAllOutbox()
            dao.clearAllSyncCursors()
            dao.clearAllSyncConflicts()
            dao.clearAllEWayBills()
            dao.clearAllStaffMembers()
            dao.clearAllSerialRecords()
            dao.clearAllLoyaltyTransactions()
            dao.clearAllContraVouchers()
            dao.clearAllManualJournals()
            dao.clearAllExpenses()
            dao.clearAllIncomes()
            dao.clearAllBankAccounts()
            godownDao.clearAllGodownUsers()
            godownDao.clearAllGodownStock()
            godownDao.clearAllTransferItems()
            godownDao.clearAllTransfers()
            godownDao.clearAllReservations()
            godownDao.clearAllAdjustments()
            godownDao.clearAllReconciliations()
            godownDao.clearAllBatches()
            godownDao.clearAllGodowns()
            if (clearPairing) {
                dao.clearAllFirmsCache()
                dao.clearAllFirmSettings()
            }
        }
        refreshQueueMetrics()
    }

    /**
     * Enqueues a durable offline/online operation into Room's persistent outbox and triggers
     * immediate push if the Host is currently reachable.
     * NEVER deletes pending operations before Host confirmation.
     */
    private fun withCreatorAttribution(payload: JSONObject): JSONObject {
        val enriched = JSONObject(payload.toString())
        val userName = tokenStore.getUserName().trim().ifBlank { "Admin" }
        val userId = tokenStore.getUserIdentifier().trim().ifBlank { userName }
        if (enriched.optString("createdByUserId").isBlank()) {
            enriched.put("createdByUserId", userId)
        }
        if (enriched.optString("createdByName").isBlank()) {
            enriched.put("createdByName", userName)
        }
        if (enriched.optString("created_by").isBlank()) {
            enriched.put("created_by", enriched.optString("createdByName", userName))
        }
        return enriched
    }

    suspend fun enqueueOperation(
        entityType: String,
        operationType: String,
        localEntityId: Long,
        payload: JSONObject,
        serverEntityId: String? = null,
        localTempRef: String? = null,
        baseVersion: Int = 1,
        firmIdOverride: String? = null
    ): OfflineOutboxEntity? {
        val firmId = firmIdOverride?.ifBlank { null } ?: tokenStore.getActiveFirmId()
        if (firmId.isBlank()) return null

        val activeFirm = dao.getFirmById(firmId)
        if (activeFirm != null && !hasOutboxPermission(activeFirm, entityType, operationType)) {
            logW("stage=RBAC_DENIED role=${activeFirm.role} entityType=$entityType op=$operationType firm=$firmId")
            _uiState.update { it.copy(lastError = "Your ${activeFirm.role} role cannot modify or sync $entityType.") }
            return null
        }

        val opId = "op_and_${UUID.randomUUID()}"
        val idempKey = "idemp_and_${entityType.lowercase()}_${localTempRef ?: localEntityId}_${UUID.randomUUID().toString().take(8)}"
        val enrichedPayload = withCreatorAttribution(payload)
        val op = OfflineOutboxEntity(
            operationId = opId,
            idempotencyKey = idempKey,
            firmId = firmId,
            entityType = entityType.uppercase(),
            localEntityId = localEntityId,
            serverEntityId = serverEntityId,
            localTempRef = localTempRef,
            operationType = operationType.uppercase(),
            baseVersion = baseVersion,
            payloadJson = enrichedPayload.toString(),
            status = SyncEntityStatus.PENDING,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        dao.insertOutboxOperation(op)
        refreshQueueMetrics()

        if (tokenStore.isPairedAndAuthenticated()) {
            triggerBackgroundSync("outbox_enqueued_${entityType.lowercase()}")
        }
        return op
    }

    /**
     * Purges any unsynced PENDING/FAILED outbox operations for a local entity that was deleted
     * offline before ever reaching the Windows Host (prevents zombie resurrection on reconnect).
     */
    suspend fun cancelPendingOutboxForLocalEntity(
        entityType: String,
        localEntityId: Long,
        firmIdOverride: String? = null
    ) {
        val firmId = firmIdOverride?.ifBlank { null } ?: tokenStore.getActiveFirmId()
        if (firmId.isBlank() || localEntityId <= 0L) return
        dao.deletePendingOutboxForLocalEntity(firmId, entityType.uppercase(), localEntityId)
        refreshQueueMetrics()
    }

    /**
     * Updates an existing unsynced PENDING/FAILED CREATE outbox payload in place when an offline
     * entity is edited before sync (prevents dropped edits and duplicate Host records).
     * Returns true if an existing pending CREATE was updated; false if none existed.
     */
    suspend fun updatePendingCreatePayload(
        entityType: String,
        localEntityId: Long,
        payload: JSONObject,
        firmIdOverride: String? = null
    ): Boolean {
        val firmId = firmIdOverride?.ifBlank { null } ?: tokenStore.getActiveFirmId()
        if (firmId.isBlank() || localEntityId <= 0L) return false
        val existing = dao.getPendingCreateOutboxForLocalEntity(firmId, entityType.uppercase(), localEntityId)
            ?: return false
        dao.updateOutboxPayload(existing.id, withCreatorAttribution(payload).toString())
        refreshQueueMetrics()
        if (tokenStore.isPairedAndAuthenticated()) {
            triggerBackgroundSync("outbox_updated_${entityType.lowercase()}")
        }
        return true
    }

    /**
     * Coalesces rapid consecutive UPDATEs for an already-synced entity while offline so only
     * the latest payload is pushed on reconnect (reduces stale conflict waves).
     */
    suspend fun upsertPendingUpdatePayload(
        entityType: String,
        localEntityId: Long,
        payload: JSONObject,
        serverEntityId: String?,
        baseVersion: Int = 1,
        firmIdOverride: String? = null
    ): OfflineOutboxEntity? {
        val firmId = firmIdOverride?.ifBlank { null } ?: tokenStore.getActiveFirmId()
        if (firmId.isBlank()) return null
        val enriched = withCreatorAttribution(payload)
        if (localEntityId > 0L) {
            val existingUpdate = dao.getPendingUpdateOutboxForLocalEntity(firmId, entityType.uppercase(), localEntityId)
            if (existingUpdate != null) {
                dao.updateOutboxPayload(existingUpdate.id, enriched.toString())
                refreshQueueMetrics()
                if (tokenStore.isPairedAndAuthenticated()) {
                    triggerBackgroundSync("outbox_update_coalesced_${entityType.lowercase()}")
                }
                return existingUpdate
            }
        }
        return enqueueOperation(
            entityType = entityType,
            operationType = "UPDATE",
            localEntityId = localEntityId,
            payload = enriched,
            serverEntityId = serverEntityId,
            baseVersion = baseVersion,
            firmIdOverride = firmId
        )
    }

    private fun hasOutboxPermission(
        activeFirm: FirmCacheEntity,
        entityType: String,
        operationType: String
    ): Boolean {
        val typeUpper = entityType.uppercase()
        val opUpper = operationType.uppercase()
        return when (typeUpper) {
            "PARTY_GROUP", "PARTY" ->
                if (opUpper == "DELETE") AndroidRbacGuard.hasPermission(activeFirm, true, "parties.manage")
                else AndroidRbacGuard.canManageParties(activeFirm, true)
            "ITEM", "STOCK_ADJUSTMENT", "SERIAL_IMEI" ->
                AndroidRbacGuard.canManageItems(activeFirm, true)
            "SALES_INVOICE", "CREDIT_NOTE", "E_WAY_BILL" ->
                if (opUpper == "DELETE") AndroidRbacGuard.canDeleteSale(activeFirm, true)
                else AndroidRbacGuard.canCreateSale(activeFirm, true)
            "PRE_BILLING_DOC" ->
                if (opUpper == "DELETE") AndroidRbacGuard.canDeleteSale(activeFirm, true) || AndroidRbacGuard.canCreatePurchase(activeFirm, true)
                else AndroidRbacGuard.canCreateSale(activeFirm, true) || AndroidRbacGuard.canCreatePurchase(activeFirm, true)
            "PURCHASE_BILL", "DEBIT_NOTE" ->
                AndroidRbacGuard.canCreatePurchase(activeFirm, true)
            "PAYMENT_IN", "PAYMENT_OUT", "EXPENSE", "INCOME", "LOYALTY_TRANSACTION" ->
                AndroidRbacGuard.canCreatePayment(activeFirm, true)
            "CONTRA", "MANUAL_JOURNAL" ->
                AndroidRbacGuard.hasPermission(activeFirm, true, "accounting.manage") ||
                    AndroidRbacGuard.canCreatePurchase(activeFirm, true)
            "BANK_ACCOUNT", "FIRM_SETTINGS", "SETTING_ENTRY", "FIRM_PROFILE", "FINANCIAL_YEAR_CLOSE" ->
                AndroidRbacGuard.hasPermission(activeFirm, true, "settings.manage")
            "STAFF_USER" ->
                AndroidRbacGuard.hasPermission(activeFirm, true, "users.manage")
            else -> !AndroidRbacGuard.isReadOnly(activeFirm, true)
        }
    }

    /**
     * Generates a clearly identifiable temporary offline reference for offline Sales/Purchases/Payments.
     * Official sequential GST invoice numbers are allocated exclusively by the Windows Host on sync.
     */
    fun generateOfflineTempRef(prefix: String): String {
        val day = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
        val suffix = UUID.randomUUID().toString().replace("-", "").take(6).uppercase()
        return "OFF-$prefix-$day-$suffix"
    }

    /**
     * Fires a background sync on the independent syncScope without tying it to reconnect/health/UI jobs.
     */
    fun triggerBackgroundSync(reason: String = "background") {
        if (!tokenStore.isPairedAndAuthenticated()) return
        syncScope.launch {
            try {
                syncNow(reason)
            } catch (ce: CancellationException) {
                logW("stage=BG_SYNC_CANCELLED reason=$reason msg=${ce.message}")
            } catch (e: Exception) {
                logW("stage=BG_SYNC_ERROR reason=$reason msg=${e.message}")
            }
        }
    }

    private fun startHealthLoop() {
        healthLoopJob?.cancel()
        healthLoopJob = scope.launch {
            while (isActive) {
                delay(15_000L)
                if (!tokenStore.isPairedAndAuthenticated()) continue
                val res = apiClient.checkHealth(tokenStore.getHostUrl(), tokenStore.getCertFingerprint())
                if (res.ok) {
                    val wasOffline = _uiState.value.connectionState != LanConnectionState.ONLINE
                    if (wasOffline && _uiState.value.connectionState != LanConnectionState.REVOKED) {
                        logI("stage=HEALTH_RECOVERED Host reachable again")
                        reconnectAttempt = 0
                        _uiState.update { it.copy(connectionState = LanConnectionState.ONLINE, lastError = null) }
                        if (!_uiState.value.wsConnected) connectWebSocket()
                        triggerBackgroundSync("health_recovered")
                    } else if (_uiState.value.connectionState == LanConnectionState.ONLINE) {
                        // Ensure WebSocket stays connected and recover any missed CDC events or pending outbox
                        if (!_uiState.value.wsConnected) connectWebSocket()
                        val firmId = tokenStore.getActiveFirmId()
                        val accessToken = tokenStore.getAccessToken()
                        if (firmId.isNotBlank() && accessToken.isNotBlank()) {
                            val hasPendingOutbox = try {
                                dao.getPendingOutboxForFirm(firmId).isNotEmpty()
                            } catch (_: Exception) {
                                false
                            }
                            if (hasPendingOutbox) {
                                triggerBackgroundSync("periodic_outbox_retry")
                            } else {
                                val (probeUrl, probeFp) = resolveActiveSyncEndpoint(
                                    tokenStore.getHostUrl(),
                                    tokenStore.getCertFingerprint()
                                )
                                val cursorRes = apiClient.getSyncCursor(
                                    hostUrl = probeUrl,
                                    certFingerprint = probeFp,
                                    accessToken = accessToken,
                                    firmId = firmId,
                                    deviceId = tokenStore.getOrCreateDeviceUuid()
                                )
                                if (cursorRes.ok) {
                                    val serverCursor = cursorRes.data?.optLong("latestCursor", 0L)
                                        ?: cursorRes.data?.optLong("currentServerCursor", 0L)
                                        ?: cursorRes.data?.optLong("cursor", 0L)
                                        ?: 0L
                                    val activeOrigin = originKey(probeFp)
                                    val localCursor = getCursorForOrigin(firmId, activeOrigin)?.lastConfirmedCursor ?: 0L
                                    if (serverCursor > localCursor) {
                                        logI("stage=CURSOR_DRIFT_DETECTED origin=$activeOrigin local=$localCursor server=$serverCursor -> auto-sync")
                                        triggerBackgroundSync("periodic_cursor_reconcile")
                                    }
                                }
                            }
                        }
                    }
                } else if (_uiState.value.connectionState != LanConnectionState.REVOKED) {
                    _uiState.update {
                        it.copy(
                            connectionState = LanConnectionState.OFFLINE,
                            wsConnected = false,
                            lastError = "Windows Host PC unreachable. Working offline safely."
                        )
                    }
                }
            }
        }
    }

    private suspend fun checkHostAndSync(reason: String = "health_check") {
        val hostUrl = tokenStore.getHostUrl()
        if (hostUrl.isBlank()) return
        val health = apiClient.checkHealth(hostUrl, tokenStore.getCertFingerprint())
        if (health.ok) {
            _uiState.update { it.copy(connectionState = LanConnectionState.ONLINE, lastError = null) }
            triggerBackgroundSync(reason)
        } else {
            _uiState.update {
                it.copy(
                    connectionState = LanConnectionState.OFFLINE,
                    lastError = "Windows Host PC unreachable. Working offline safely."
                )
            }
        }
    }

    private fun connectWebSocket(): Unit = synchronized(wsLock) {
        if (!tokenStore.isPairedAndAuthenticated()) return@synchronized
        if (activeWebSocket != null && _uiState.value.wsConnected) return@synchronized
        closeWebSocketLocked()

        val gen = wsGeneration.incrementAndGet()
        val hostUrl = tokenStore.getHostUrl()
        val certFp = tokenStore.getCertFingerprint()
        val token = tokenStore.getAccessToken()
        val firmId = tokenStore.getActiveFirmId()
        val deviceId = tokenStore.getOrCreateDeviceUuid()

        logI("stage=WS_CONNECT gen=$gen firm=$firmId")
        activeWebSocket = apiClient.openRealtimeWebSocket(
            hostUrl = hostUrl,
            certFingerprint = certFp,
            accessToken = token,
            firmId = firmId,
            deviceId = deviceId,
            onSyncAvailable = {
                if (wsGeneration.get() != gen) return@openRealtimeWebSocket
                triggerBackgroundSync("ws_sync_available")
            },
            onDeviceRevoked = { reason ->
                if (wsGeneration.get() != gen) return@openRealtimeWebSocket
                scope.launch {
                    tokenStore.clearAuthTokensOnly()
                    _uiState.update {
                        it.copy(
                            connectionState = LanConnectionState.REVOKED,
                            wsConnected = false,
                            lastError = reason
                        )
                    }
                }
            },
            onAuthFailed = {
                if (wsGeneration.get() != gen) return@openRealtimeWebSocket
                scope.launch {
                    if (tryRefreshTokens(token)) {
                        connectWebSocket()
                    } else if (!tokenStore.isPairedAndAuthenticated()) {
                        // tryRefreshTokens already updated state to REVOKED / AUTH_EXPIRED
                    } else {
                        _uiState.update {
                            it.copy(
                                connectionState = LanConnectionState.OFFLINE,
                                wsConnected = false,
                                lastError = "Host unreachable while refreshing session. Queued changes remain safe."
                            )
                        }
                        scheduleReconnect()
                    }
                }
            },
            onConnectionChanged = { connected ->
                // Ignore stale onClosed/onFailure callbacks from an intentionally replaced/closed socket
                if (wsGeneration.get() != gen) {
                    logI("stage=WS_STALE_EVENT_IGNORED gen=$gen current=${wsGeneration.get()} connected=$connected")
                    return@openRealtimeWebSocket
                }
                _uiState.update { current ->
                    current.copy(
                        wsConnected = connected,
                        connectionState = when {
                            current.connectionState == LanConnectionState.REVOKED -> LanConnectionState.REVOKED
                            connected -> LanConnectionState.ONLINE
                            current.isPaired -> LanConnectionState.RECONNECTING
                            else -> LanConnectionState.UNPAIRED
                        },
                        lastError = if (connected && current.connectionState != LanConnectionState.REVOKED) null else current.lastError
                    )
                }
                if (connected) {
                    reconnectAttempt = 0
                    reconnectJob?.cancel()
                    reconnectJob = null
                    // Immediately catch up any CDC events missed while disconnected
                    triggerBackgroundSync("ws_subscribed_catchup")
                } else {
                    scheduleReconnect()
                }
            }
        )
    }

    private fun closeWebSocket() = synchronized(wsLock) {
        closeWebSocketLocked()
    }

    private fun closeWebSocketLocked() {
        // Advance generation FIRST so async onClosed/onFailure on the closing socket is ignored
        wsGeneration.incrementAndGet()
        val old = activeWebSocket
        activeWebSocket = null
        try {
            old?.close(1000, "Client closing")
            old?.cancel()
        } catch (_: Exception) {
        }
    }

    private fun scheduleReconnect() {
        if (!tokenStore.isPairedAndAuthenticated()) return
        if (_uiState.value.connectionState == LanConnectionState.REVOKED ||
            _uiState.value.connectionState == LanConnectionState.AUTH_EXPIRED
        ) return

        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            reconnectAttempt += 1
            val backoffMs = min(30_000L, (1000.0 * 2.0.pow(min(reconnectAttempt, 5))).toLong())
            logI("stage=RECONNECT_BACKOFF attempt=$reconnectAttempt delayMs=$backoffMs")
            delay(backoffMs)
            if (isActive && tokenStore.isPairedAndAuthenticated()) {
                val health = apiClient.checkHealth(tokenStore.getHostUrl(), tokenStore.getCertFingerprint())
                if (health.ok) {
                    logI("stage=RECONNECT_HOST_OK reconnecting WS & triggering sync")
                    connectWebSocket()
                    // Launch sync on independent syncScope so reconnectJob cancellation can NEVER cancel sync!
                    triggerBackgroundSync("ws_reconnected")
                } else {
                    _uiState.update { it.copy(connectionState = LanConnectionState.OFFLINE) }
                    scheduleReconnect()
                }
            }
        }
    }

    /**
     * Serialized token refresh: prevents concurrent HTTP 401 + WS auth failures from double-rotating
     * the refresh token (which would trigger Host token-family reuse revocation).
     */
    private suspend fun tryRefreshTokens(failedAccessToken: String = ""): Boolean = tokenRefreshMutex.withLock {
        val currentAccess = tokenStore.getAccessToken()
        if (failedAccessToken.isNotBlank() && currentAccess.isNotBlank() && currentAccess != failedAccessToken) {
            logI("stage=TOKEN_REFRESH_SKIPPED already refreshed by concurrent caller")
            return@withLock true
        }
        val refresh = tokenStore.getRefreshToken()
        if (refresh.isBlank()) return@withLock false
        logI("stage=TOKEN_REFRESH_START")
        val res = apiClient.refreshTokens(
            tokenStore.getHostUrl(),
            tokenStore.getCertFingerprint(),
            refresh,
            tokenStore.getOrCreateDeviceUuid(),
            firmId = tokenStore.getActiveFirmId().ifBlank { null }
        )
        if (res.ok && res.data != null) {
            val newAccess = res.data.optString("accessToken")
            val newRefresh = res.data.optString("refreshToken")
            if (newAccess.isNotBlank()) {
                tokenStore.updateTokens(newAccess, newRefresh.ifBlank { null })
                logI("stage=TOKEN_REFRESH_OK")
                return@withLock true
            }
        }
        logW("stage=TOKEN_REFRESH_FAILED status=${res.statusCode} code=${res.errorCode}")
        if (res.errorCode == "TOKEN_REVOKED" || res.errorCode == "DEVICE_REVOKED") {
            tokenStore.clearAuthTokensOnly()
            _uiState.update {
                it.copy(
                    connectionState = LanConnectionState.REVOKED,
                    lastError = res.errorMessage ?: "Session or device revoked."
                )
            }
        } else if (res.errorCode == "INVALID_REFRESH_TOKEN" || res.statusCode == 401) {
            tokenStore.clearAuthTokensOnly()
            _uiState.update {
                it.copy(
                    connectionState = LanConnectionState.AUTH_EXPIRED,
                    wsConnected = false,
                    lastError = "Session expired. Please sign in again."
                )
            }
        }
        return@withLock false
    }

    /**
     * Full two-way sync executed on the persistent non-cancellable syncScope so UI navigation,
     * reconnect timers, or concurrent background syncs NEVER cancel an in-flight sync.
     *
     * 1. Push all PENDING / FAILED outbox entries to Host (updating only Host-confirmed entries).
     * 2. Pull incremental CDC deltas after lastConfirmedCursor and update Room transactionally.
     */
    suspend fun syncNow(reason: String = "manual"): Pair<Boolean, String> {
        val deferred = syncCoordinatorMutex.withLock {
            val current = activeSyncDeferred
            if (current != null && current.isActive) {
                logI("stage=SYNC_COALESCED reason=$reason (joining active sync and queuing follow-up pass)")
                resyncRequested = true
                current
            } else {
                resyncRequested = false
                syncScope.async {
                    runCoalescedSyncLoop(reason)
                }.also { activeSyncDeferred = it }
            }
        }
        return deferred.await()
    }

    private suspend fun runCoalescedSyncLoop(initialReason: String): Pair<Boolean, String> {
        var currentReason = initialReason
        var lastResult: Pair<Boolean, String> = false to "Not paired to a Windows Host."
        var passes = 0
        try {
            while (passes < 5) {
                passes++
                lastResult = executeSyncLocked(currentReason)
                val needsFollowUp = syncCoordinatorMutex.withLock {
                    if (resyncRequested && lastResult.first) {
                        resyncRequested = false
                        true
                    } else {
                        resyncRequested = false
                        false
                    }
                }
                if (!needsFollowUp) break
                currentReason = "coalesced_followup"
            }
            return lastResult
        } finally {
            syncCoordinatorMutex.withLock {
                activeSyncDeferred = null
            }
        }
    }

    private fun isCancellationThrowable(t: Throwable?): Boolean {
        var cur: Throwable? = t
        var depth = 0
        while (cur != null && depth < 6) {
            if (cur is CancellationException) return true
            val msg = cur.message.orEmpty()
            if (msg.contains("StandaloneCoroutine was cancelled", ignoreCase = true) ||
                msg.contains("DeferredCoroutine was cancelled", ignoreCase = true) ||
                msg.contains("Job was cancelled", ignoreCase = true)
            ) return true
            cur = cur.cause
            depth++
        }
        return false
    }

    private fun originKey(certFp: String): String =
        if (certFp.equals("SYSTEM_CA", ignoreCase = true)) "CLOUD" else "LAN"

    private suspend fun getCursorForOrigin(firmId: String, origin: String): SyncOriginCursorEntity? {
        val scoped = dao.getSyncOriginCursor(firmId, origin)
        if (scoped != null) return scoped
        if (origin == "LAN") {
            val legacy = dao.getSyncCursor(firmId) ?: return null
            return SyncOriginCursorEntity(
                firmId = firmId,
                targetOrigin = "LAN",
                lastConfirmedCursor = legacy.lastConfirmedCursor,
                lastSyncedAt = legacy.lastSyncedAt,
                lastBootstrapAt = legacy.lastBootstrapAt
            )
        }
        return null
    }

    private suspend fun saveCursorForOrigin(
        firmId: String,
        origin: String,
        cursor: Long,
        syncedAt: Long,
        bootstrapAt: Long
    ) {
        dao.upsertSyncOriginCursor(
            SyncOriginCursorEntity(
                firmId = firmId,
                targetOrigin = origin,
                lastConfirmedCursor = cursor,
                lastSyncedAt = syncedAt,
                lastBootstrapAt = bootstrapAt
            )
        )
        if (origin == "LAN") {
            dao.upsertSyncCursor(
                SyncCursorEntity(
                    firmId = firmId,
                    lastConfirmedCursor = cursor,
                    lastSyncedAt = syncedAt,
                    lastBootstrapAt = bootstrapAt
                )
            )
        }
    }

    private suspend fun resolveActiveSyncEndpoint(
        lanUrl: String,
        lanCertFp: String
    ): Pair<String, String> {
        val cleanLan = lanUrl.trim().trimEnd('/')
        val cleanCloud = tokenStore.getCloudUrl().trim().trimEnd('/')
        if (cleanLan.isNotBlank()) {
            val h = apiClient.checkHealth(cleanLan, lanCertFp)
            if (h.ok) return cleanLan to lanCertFp
        }
        if (cleanCloud.isNotBlank()) {
            val hc = apiClient.checkHealth(cleanCloud, "SYSTEM_CA")
            if (hc.ok) {
                logI("LAN unreachable; failing over cleanly to Cloud API ($cleanCloud)")
                return cleanCloud to "SYSTEM_CA"
            }
        }
        return if (cleanLan.isNotBlank()) cleanLan to lanCertFp else cleanCloud to "SYSTEM_CA"
    }

    private suspend fun executeSyncLocked(reason: String): Pair<Boolean, String> = syncMutex.withLock {
        if (!tokenStore.isPairedAndAuthenticated()) {
            return false to "Not paired to a Windows Host."
        }
        val firmId = tokenStore.getActiveFirmId()
        val (hostUrl, certFp) = resolveActiveSyncEndpoint(
            tokenStore.getHostUrl(),
            tokenStore.getCertFingerprint()
        )
        val deviceId = tokenStore.getOrCreateDeviceUuid()

        var stage = "INIT"
        logI("stage=START reason=$reason firm=$firmId")
        _uiState.update { it.copy(isSyncing = true, lastError = null) }

        try {
            var accessToken = tokenStore.getAccessToken()
            var pushedCount = 0
            var pulledCount = 0
            var needsAuthoritativeReconcile = false

            // STEP 1: Push Pending Outbox Operations in dependency waves across the active firm AND any inactive paired firms
            stage = "PUSH_LOAD_OUTBOX"
            val otherPendingFirmIds = dao.getAllPendingOutbox()
                .map { it.firmId.trim() }
                .distinct()
                .filter { it.isNotBlank() && it != firmId && !it.startsWith("local_") }
            val firmsToPush = listOf(firmId) + otherPendingFirmIds
            val prereqTypes = setOf("FIRM_SETTINGS", "SETTING_ENTRY", "STAFF_USER", "PARTY_GROUP", "BANK_ACCOUNT", "GODOWN", "GODOWN_USER")
            val masterTypes = setOf("FIRM_SETTINGS", "SETTING_ENTRY", "STAFF_USER", "PARTY_GROUP", "BANK_ACCOUNT", "GODOWN", "GODOWN_USER", "PARTY", "ITEM")

            for (pushFirmId in firmsToPush) {
                val allPending = dao.getPendingOutboxForFirm(pushFirmId)
                if (allPending.isNotEmpty()) {
                    val prereqOps = allPending.filter { it.entityType in prereqTypes }
                    val masterOps = allPending.filter { it.entityType == "PARTY" || it.entityType == "ITEM" }
                    val financialOps = allPending.filter { it.entityType !in masterTypes }
                    val waves = listOfNotNull(
                        prereqOps.takeIf { it.isNotEmpty() },
                        masterOps.takeIf { it.isNotEmpty() },
                        financialOps.takeIf { it.isNotEmpty() }
                    )

                    for (wave in waves) {
                        logI("stage=PUSH_BATCH count=${wave.size} firm=$pushFirmId")
                        val opsArray = JSONArray()
                        for (op in wave) {
                            dao.markOutboxSyncing(op.id)
                            val resolvedPayload = resolveOfflineReferencesInPayload(pushFirmId, JSONObject(op.payloadJson))
                            if (resolvedPayload.toString() != op.payloadJson) {
                                dao.updateOutboxPayload(op.id, resolvedPayload.toString())
                            }
                            // Decrypt sensitive credentials only on a transient outbound copy for TLS transmission
                            val outboundPayload = JSONObject(resolvedPayload.toString())
                            if (op.entityType == "STAFF_USER" && outboundPayload.has("password_enc")) {
                                val encPwd = outboundPayload.optString("password_enc", "")
                                outboundPayload.remove("password_enc")
                                val plainPwd = tokenStore.decryptString(encPwd)
                                if (!plainPwd.isNullOrBlank()) {
                                    outboundPayload.put("password", plainPwd)
                                }
                            }
                            val resolvedServerId = op.serverEntityId?.ifBlank { null } ?: when (op.entityType) {
                                "PARTY_GROUP" -> dao.getPartyGroupById(op.localEntityId)?.serverId
                                "PARTY" -> dao.getPartyById(op.localEntityId)?.serverId
                                "ITEM" -> dao.getStockItemById(op.localEntityId)?.serverId
                                "FIRM_SETTINGS" -> pushFirmId
                                "STOCK_ADJUSTMENT" -> dao.getStockMovementById(op.localEntityId)?.serverId
                                "E_WAY_BILL" -> dao.getEWayBillById(op.localEntityId)?.serverId
                                "STAFF_USER" -> dao.getStaffById(op.localEntityId)?.serverId
                                "SERIAL_IMEI" -> dao.getSerialRecordById(op.localEntityId)?.serverId
                                "LOYALTY_TRANSACTION" -> dao.getLoyaltyTransactionById(op.localEntityId)?.serverId
                                "CONTRA" -> dao.getContraVoucherById(op.localEntityId)?.serverId
                                "MANUAL_JOURNAL" -> dao.getManualJournalById(op.localEntityId)?.serverId
                                "EXPENSE" -> dao.getExpenseById(op.localEntityId)?.serverId
                                "INCOME" -> dao.getIncomeById(op.localEntityId)?.serverId
                                "BANK_ACCOUNT" -> dao.getBankAccountById(op.localEntityId)?.serverId
                                "FINANCIAL_YEAR_CLOSE" -> op.serverEntityId
                                else -> dao.getVoucherById(op.localEntityId)?.serverId
                            }
                            opsArray.put(
                                JSONObject().apply {
                                    put("operationId", op.operationId)
                                    put("idempotencyKey", op.idempotencyKey)
                                    put("clientMutationId", op.idempotencyKey)
                                    put("entityType", op.entityType)
                                    put("operationType", op.operationType)
                                    if (!resolvedServerId.isNullOrBlank()) put("entityId", resolvedServerId)
                                    if (!op.localTempRef.isNullOrBlank()) put("localTempRef", op.localTempRef)
                                    put("baseVersion", op.baseVersion)
                                    put("payload", outboundPayload)
                                    put("clientTimestamp", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date(op.createdAt)))
                                }
                            )
                        }

                        val waveSeed = "$pushFirmId|" + wave.map { it.idempotencyKey }.sorted().joinToString("|")
                        val waveIdempotencyKey = java.util.UUID.nameUUIDFromBytes(waveSeed.toByteArray(Charsets.UTF_8)).toString()
                        stage = "PUSH_HTTP"
                        var pushRes = apiClient.pushSyncBatch(
                            hostUrl,
                            certFp,
                            accessToken,
                            pushFirmId,
                            deviceId,
                            opsArray,
                            idempotencyKey = waveIdempotencyKey
                        )
                        if (pushRes.statusCode == 401 && tryRefreshTokens(accessToken)) {
                            accessToken = tokenStore.getAccessToken()
                            pushRes = apiClient.pushSyncBatch(
                                hostUrl,
                                certFp,
                                accessToken,
                                pushFirmId,
                                deviceId,
                                opsArray,
                                idempotencyKey = waveIdempotencyKey
                            )
                        }

                        if (pushRes.statusCode == 403 && pushRes.errorCode == "DEVICE_REVOKED") {
                            for (op in wave) dao.markOutboxError(op.id, SyncEntityStatus.PENDING, "Device revoked")
                            tokenStore.clearAuthTokensOnly()
                            _uiState.update {
                                it.copy(
                                    isSyncing = false,
                                    connectionState = LanConnectionState.REVOKED,
                                    lastError = pushRes.errorMessage ?: "Device revoked by Host administrator."
                                )
                            }
                            return false to "Device revoked"
                        }

                        if (!pushRes.ok || pushRes.data == null) {
                            val errMsg = pushRes.errorMessage ?: "Host unreachable during push"
                            val isPermanentClientReject = pushRes.statusCode in 400..499 &&
                                pushRes.statusCode !in setOf(401, 408, 429)
                            if (isPermanentClientReject) {
                                database.withTransaction {
                                    for (op in wave) {
                                        dao.markOutboxError(op.id, SyncEntityStatus.REJECTED, errMsg)
                                        markLocalEntitySyncState(op, SyncEntityStatus.REJECTED)
                                        rollbackRejectedOperation(op, pushFirmId)
                                        if (op.entityType !in masterTypes && pushFirmId == firmId) {
                                            needsAuthoritativeReconcile = true
                                        }
                                    }
                                }
                                if (needsAuthoritativeReconcile) {
                                    stage = "RECONCILE_AFTER_REJECT"
                                    hydrateBootstrap(firmId)
                                }
                            } else {
                                for (op in wave) {
                                    dao.markOutboxError(op.id, SyncEntityStatus.FAILED, errMsg)
                                    markLocalEntitySyncState(op, if (pushRes.statusCode == 0) SyncEntityStatus.PENDING else SyncEntityStatus.FAILED)
                                }
                            }
                            _uiState.update {
                                it.copy(
                                    isSyncing = false,
                                    connectionState = if (pushRes.statusCode == 0) LanConnectionState.OFFLINE else it.connectionState,
                                    lastError = errMsg
                                )
                            }
                            refreshQueueMetrics()
                            return false to errMsg
                        }

                        stage = "PUSH_APPLY_CONFIRMATIONS"
                        val resultsArr = pushRes.data.optJSONArray("results") ?: JSONArray()
                        val byOpId = wave.associateBy { it.operationId }

                        val godownSyncTypes = setOf(
                            "GODOWN",
                            "GODOWN_USER",
                            "STOCK_TRANSFER",
                            "STOCK_RESERVATION",
                            "STOCK_ADJUSTMENT",
                            "STOCK_RECONCILIATION"
                        )
                        for (i in 0 until resultsArr.length()) {
                            val r = resultsArr.getJSONObject(i)
                            val opId = r.optString("operationId")
                            val localOp = byOpId[opId] ?: continue
                            val status = r.optString("status").uppercase()
                            val serverId = r.optString("entityId").ifBlank { null }
                            val officialNo = r.optString("officialDocNo").ifBlank { null }
                            val serverSeq = if (r.has("serverSequence") && !r.isNull("serverSequence")) r.optLong("serverSequence") else null
                            val serverVer = r.optInt("serverVersion", localOp.baseVersion + 1)

                            when (status) {
                                "SYNCED", "DUPLICATE" -> {
                                    database.withTransaction {
                                        dao.markOutboxConfirmed(localOp.id, serverId, officialNo, serverSeq)
                                        applyPushConfirmationToCache(localOp, serverId, officialNo, serverVer)
                                    }
                                    if ((localOp.entityType !in masterTypes || localOp.entityType in godownSyncTypes) && pushFirmId == firmId) {
                                        needsAuthoritativeReconcile = true
                                    }
                                    pushedCount++
                                }
                                "CONFLICT" -> {
                                    val errCode = r.optString("errorCode", "CONFLICT")
                                    val msg = r.optString("message", "Conflict detected by Host")
                                    val srvRec = r.optJSONObject("serverRecord")?.toString() ?: "{}"
                                    database.withTransaction {
                                        dao.markOutboxError(localOp.id, SyncEntityStatus.CONFLICT, msg)
                                        markLocalEntitySyncState(localOp, SyncEntityStatus.CONFLICT)
                                        dao.insertSyncConflict(
                                            SyncConflictEntity(
                                                operationId = localOp.operationId,
                                                firmId = pushFirmId,
                                                entityType = localOp.entityType,
                                                localEntityId = localOp.localEntityId,
                                                serverEntityId = serverId,
                                                localTempRef = localOp.localTempRef,
                                                errorCode = errCode,
                                                message = msg,
                                                localPayloadJson = redactSensitivePayloadJson(localOp.payloadJson),
                                                serverRecordJson = srvRec,
                                                status = "OPEN"
                                            )
                                        )
                                    }
                                }
                                "REJECTED", "ERROR", "VALIDATION_ERROR", "FORBIDDEN", "INVALID" -> {
                                    val errCode = r.optString("errorCode", status)
                                    val msg = r.optString("message", "Host permanently rejected operation ($status)")
                                    val srvRec = r.optJSONObject("serverRecord")?.toString() ?: "{}"
                                    database.withTransaction {
                                        dao.markOutboxError(localOp.id, SyncEntityStatus.REJECTED, msg)
                                        markLocalEntitySyncState(localOp, SyncEntityStatus.REJECTED)
                                        rollbackRejectedOperation(localOp, pushFirmId)
                                        if (localOp.entityType in godownSyncTypes) {
                                            dao.insertSyncConflict(
                                                SyncConflictEntity(
                                                    operationId = localOp.operationId,
                                                    firmId = pushFirmId,
                                                    entityType = localOp.entityType,
                                                    localEntityId = localOp.localEntityId,
                                                    serverEntityId = serverId ?: localOp.serverEntityId,
                                                    localTempRef = localOp.localTempRef,
                                                    errorCode = errCode,
                                                    message = msg,
                                                    localPayloadJson = redactSensitivePayloadJson(localOp.payloadJson),
                                                    serverRecordJson = srvRec,
                                                    status = "OPEN"
                                                )
                                            )
                                        }
                                    }
                                    if ((localOp.entityType !in masterTypes || localOp.entityType in godownSyncTypes) && pushFirmId == firmId) {
                                        needsAuthoritativeReconcile = true
                                    }
                                }
                                else -> {
                                    val retryable = r.optBoolean("retryable", true)
                                    val targetOutboxStatus = if (retryable) SyncEntityStatus.FAILED else SyncEntityStatus.REJECTED
                                    val msg = r.optString("message", "Host rejected operation ($status)")
                                    database.withTransaction {
                                        dao.markOutboxError(localOp.id, targetOutboxStatus, msg)
                                        markLocalEntitySyncState(localOp, targetOutboxStatus)
                                        if (!retryable) {
                                            rollbackRejectedOperation(localOp, pushFirmId)
                                        }
                                    }
                                    if (!retryable && localOp.entityType !in masterTypes && pushFirmId == firmId) {
                                        needsAuthoritativeReconcile = true
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // STEP 2: Pull Incremental CDC Changes (Origin-Scoped: LAN vs CLOUD)
            stage = "PULL_LOAD_CURSOR"
            val activeOrigin = originKey(certFp)
            val existingCursor = getCursorForOrigin(firmId, activeOrigin)
            var currentCursor = existingCursor?.lastConfirmedCursor ?: 0L
            var hasMore = true
            var safetyPages = 0

            while (hasMore && safetyPages < 20) {
                safetyPages++
                stage = "PULL_HTTP_PAGE_$safetyPages"
                var pullRes = apiClient.pullSyncChanges(hostUrl, certFp, accessToken, firmId, deviceId, currentCursor, 100)
                if (pullRes.statusCode == 401 && tryRefreshTokens(accessToken)) {
                    accessToken = tokenStore.getAccessToken()
                    pullRes = apiClient.pullSyncChanges(hostUrl, certFp, accessToken, firmId, deviceId, currentCursor, 100)
                }

                if (pullRes.statusCode == 403 && pullRes.errorCode == "DEVICE_REVOKED") {
                    tokenStore.clearAuthTokensOnly()
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            connectionState = LanConnectionState.REVOKED,
                            lastError = pullRes.errorMessage ?: "Device revoked by Host administrator."
                        )
                    }
                    return false to "Device revoked"
                }

                if (!pullRes.ok) {
                    val pullErr = pullRes.errorMessage ?: "Failed to pull changes (HTTP ${pullRes.statusCode})"
                    logW("stage=$stage pull failed status=${pullRes.statusCode} err=$pullErr")
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            connectionState = if (pullRes.statusCode == 0) LanConnectionState.OFFLINE else it.connectionState,
                            lastError = pullErr
                        )
                    }
                    refreshQueueMetrics()
                    return false to pullErr
                }

                stage = "PULL_APPLY_PAGE_$safetyPages"
                val changes = pullRes.dataArray ?: JSONArray()
                val nextCursor = pullRes.meta?.optLong("nextCursor", currentCursor) ?: currentCursor
                hasMore = pullRes.meta?.optBoolean("hasMore", false) ?: false

                if (changes.length() > 0) {
                    val localCompanyId = dao.getFirmById(firmId)?.localCompanyId ?: 0
                    database.withTransaction {
                        for (i in 0 until changes.length()) {
                            val ch = changes.getJSONObject(i)
                            val chFirmId = ch.optString("firm_id", "").trim()
                            if (chFirmId.isNotBlank() && chFirmId != firmId) {
                                logW("Skipping cross-firm CDC change: expected=$firmId got=$chFirmId")
                                continue
                            }
                            val chType = ch.optString("entity_type").uppercase()
                            if (chType in setOf(
                                    "SALES_INVOICE",
                                    "PURCHASE_BILL",
                                    "CREDIT_NOTE",
                                    "DEBIT_NOTE",
                                    "PAYMENT_IN",
                                    "PAYMENT_OUT",
                                    "STOCK_ADJUSTMENT",
                                    "STOCK_MOVEMENT",
                                    "GODOWN",
                                    "GODOWN_USER",
                                    "GODOWN_STOCK",
                                    "STOCK_TRANSFER",
                                    "STOCK_RESERVATION",
                                    "STOCK_RECONCILIATION"
                                )
                            ) {
                                needsAuthoritativeReconcile = true
                            }
                            applyServerChangeToRoom(firmId, localCompanyId, ch)
                            pulledCount++
                        }
                        saveCursorForOrigin(
                            firmId = firmId,
                            origin = activeOrigin,
                            cursor = nextCursor,
                            syncedAt = System.currentTimeMillis(),
                            bootstrapAt = existingCursor?.lastBootstrapAt ?: 0L
                        )
                    }
                    currentCursor = nextCursor
                } else {
                    saveCursorForOrigin(
                        firmId = firmId,
                        origin = activeOrigin,
                        cursor = currentCursor,
                        syncedAt = System.currentTimeMillis(),
                        bootstrapAt = existingCursor?.lastBootstrapAt ?: 0L
                    )
                    hasMore = false
                }
            }

            // STEP 3: Post-Financial Authoritative Reconciliation
            // Because locked Windows Host `sync/pull` omits nested `items[]` & dependent stock/balance
            // deltas, reconcile via `sync/bootstrap` whenever financial vouchers changed.
            if (needsAuthoritativeReconcile) {
                stage = "RECONCILE_BOOTSTRAP"
                hydrateBootstrap(firmId, minCursor = currentCursor)
            }

            stage = "COMPLETE"
            val now = System.currentTimeMillis()
            val summary = "Synced ($pushedCount pushed, $pulledCount pulled)"
            _uiState.update {
                it.copy(
                    isPaired = true,
                    isSyncing = false,
                    connectionState = LanConnectionState.ONLINE,
                    lastSyncedAt = now,
                    lastError = null,
                    lastSyncSummary = summary
                )
            }
            refreshQueueMetrics()
            logI("stage=COMPLETE reason=$reason pushed=$pushedCount pulled=$pulledCount cursor=$currentCursor")
            return true to summary
        } catch (ce: CancellationException) {
            // NEVER swallow CancellationException or surface "StandaloneCoroutine was cancelled" as a sync error
            logW("stage=CANCELLED at=$stage reason=$reason cause=${ce.message}")
            withContext(NonCancellable) {
                dao.recoverStuckSyncingOperations()
                _uiState.update { it.copy(isSyncing = false) }
                refreshQueueMetrics()
            }
            throw ce
        } catch (e: Exception) {
            if (isCancellationThrowable(e)) {
                logW("stage=WRAPPED_CANCELLED at=$stage reason=$reason cause=${e.message}")
                withContext(NonCancellable) {
                    dao.recoverStuckSyncingOperations()
                    _uiState.update { it.copy(isSyncing = false) }
                    refreshQueueMetrics()
                }
                throw CancellationException(e.message ?: "Sync cancelled", e)
            }
            val err = e.message ?: "Sync failed at $stage"
            logE("stage=ERROR at=$stage reason=$reason msg=$err", e)
            withContext(NonCancellable) {
                dao.recoverStuckSyncingOperations()
                _uiState.update { it.copy(isSyncing = false, lastError = err) }
                refreshQueueMetrics()
            }
            return false to err
        } finally {
            withContext(NonCancellable) {
                _uiState.update { it.copy(isSyncing = false) }
            }
        }
    }

    /**
     * Resolves any offline local Party/Item IDs in a queued financial payload to their newly
     * confirmed Windows Host serverIds before pushing the dependent voucher.
     */
    private suspend fun resolveOfflineReferencesInPayload(firmId: String, payload: JSONObject): JSONObject {
        val copy = JSONObject(payload.toString())
        val localPartyGroupId = copy.optLong("_localPartyGroupId", 0L)
        if (localPartyGroupId > 0L && copy.optString("partyGroupId").isBlank()) {
            val resolvedGroup = dao.getPartyGroupById(localPartyGroupId)?.serverId
            if (!resolvedGroup.isNullOrBlank()) {
                copy.put("partyGroupId", resolvedGroup)
            }
        }
        copy.remove("_localPartyGroupId")

        val localPartyId = copy.optLong("_localPartyId", 0L)
        if (localPartyId > 0L && copy.optString("partyId").isBlank()) {
            val resolvedParty = dao.getPartyById(localPartyId)?.serverId
            if (!resolvedParty.isNullOrBlank()) {
                copy.put("partyId", resolvedParty)
            }
        }
        copy.remove("_localPartyId")

        val rootLocalItemId = copy.optLong("_localItemId", 0L)
        if (rootLocalItemId > 0L && copy.optString("itemId").isBlank()) {
            val resolvedRootItem = dao.getStockItemById(rootLocalItemId)?.serverId
            if (!resolvedRootItem.isNullOrBlank()) {
                copy.put("itemId", resolvedRootItem)
            }
        }
        copy.remove("_localItemId")

        val itemsArr = copy.optJSONArray("items")
        if (itemsArr != null) {
            for (i in 0 until itemsArr.length()) {
                val line = itemsArr.optJSONObject(i) ?: continue
                val localItemId = line.optLong("_localItemId", 0L)
                if (localItemId > 0L && line.optString("itemId").isBlank()) {
                    val resolvedItem = dao.getStockItemById(localItemId)?.serverId
                    if (!resolvedItem.isNullOrBlank()) {
                        line.put("itemId", resolvedItem)
                    }
                }
                line.remove("_localItemId")
            }
        }
        return copy
    }

    private suspend fun markLocalEntitySyncState(op: OfflineOutboxEntity, targetStatus: String) {
        val now = System.currentTimeMillis()
        val restoreRejectedDelete = (op.operationType == "DELETE" || op.operationType == "CANCEL") &&
            (targetStatus == SyncEntityStatus.FAILED || targetStatus == SyncEntityStatus.REJECTED || targetStatus == SyncEntityStatus.CONFLICT)
        when (op.entityType) {
            "PARTY_GROUP" -> {
                val existing = dao.getPartyGroupById(op.localEntityId)
                if (existing != null) dao.updatePartyGroup(
                    existing.copy(
                        isDeleted = if (restoreRejectedDelete) false else existing.isDeleted,
                        isActive = if (restoreRejectedDelete) true else existing.isActive,
                        syncStatus = targetStatus,
                        updatedAt = now
                    )
                )
            }
            "PARTY" -> {
                val existing = dao.getPartyById(op.localEntityId)
                if (existing != null) dao.updateParty(
                    existing.copy(
                        isDeleted = if (restoreRejectedDelete) false else existing.isDeleted,
                        isActive = if (restoreRejectedDelete) true else existing.isActive,
                        syncStatus = targetStatus,
                        updatedAt = now
                    )
                )
            }
            "ITEM" -> {
                val existing = dao.getStockItemById(op.localEntityId)
                if (existing != null) dao.updateStockItem(
                    existing.copy(
                        isDeleted = if (restoreRejectedDelete) false else existing.isDeleted,
                        isActive = if (restoreRejectedDelete) true else existing.isActive,
                        syncStatus = targetStatus
                    )
                )
            }
            "FIRM_SETTINGS" -> {
                val existing = dao.getFirmSettings(op.firmId)
                if (existing != null) dao.upsertFirmSettings(existing.copy(syncStatus = targetStatus, updatedAt = now))
            }
            "STOCK_ADJUSTMENT" -> {
                val existing = dao.getStockMovementById(op.localEntityId)
                if (existing != null) dao.updateStockMovement(existing.copy(syncStatus = targetStatus))
                val adjId = op.serverEntityId?.takeIf { it.isNotBlank() }
                if (adjId != null) {
                    godownDao.updateAdjustmentSyncStatus(adjId, op.firmId, targetStatus, 0, now)
                }
            }
            "GODOWN" -> {
                val gid = op.serverEntityId?.takeIf { it.isNotBlank() }
                if (gid != null) {
                    godownDao.updateGodownSyncStatus(gid, op.firmId, targetStatus, 0, now)
                }
            }
            "GODOWN_USER" -> {
                val guid = op.serverEntityId?.takeIf { it.isNotBlank() }
                if (guid != null) {
                    godownDao.updateGodownUserSyncStatus(guid, op.firmId, targetStatus, 0, now)
                }
            }
            "STOCK_TRANSFER" -> {
                val tid = op.serverEntityId?.takeIf { it.isNotBlank() }
                if (tid != null) {
                    godownDao.updateTransferSyncStatus(tid, op.firmId, targetStatus, 0, now)
                }
            }
            "STOCK_RESERVATION" -> {
                val rid = op.serverEntityId?.takeIf { it.isNotBlank() }
                if (rid != null) {
                    godownDao.updateReservationSyncStatus(rid, op.firmId, targetStatus, 0, now)
                }
            }
            "STOCK_RECONCILIATION" -> {
                val recId = op.serverEntityId?.takeIf { it.isNotBlank() }
                if (recId != null) {
                    godownDao.updateReconciliationSyncStatus(recId, op.firmId, targetStatus, 0, now)
                }
            }
            "E_WAY_BILL" -> {
                val existing = dao.getEWayBillById(op.localEntityId)
                if (existing != null) dao.updateEWayBill(
                    existing.copy(
                        isDeleted = if (restoreRejectedDelete && op.operationType == "DELETE") false else existing.isDeleted,
                        status = if (restoreRejectedDelete && op.operationType == "CANCEL") "ACTIVE" else existing.status,
                        syncStatus = targetStatus,
                        updatedAt = now
                    )
                )
            }
            "STAFF_USER" -> {
                val existing = dao.getStaffById(op.localEntityId)
                if (existing != null) dao.updateStaffMember(existing.copy(syncStatus = targetStatus, updatedAt = now))
            }
            "SERIAL_IMEI" -> {
                val existing = dao.getSerialRecordById(op.localEntityId)
                if (existing != null) dao.updateSerialRecord(existing.copy(syncStatus = targetStatus, updatedAt = now))
            }
            "LOYALTY_TRANSACTION" -> {
                val existing = dao.getLoyaltyTransactionById(op.localEntityId)
                if (existing != null) dao.updateLoyaltyTransaction(existing.copy(syncStatus = targetStatus, updatedAt = now))
            }
            "CONTRA" -> {
                val existing = dao.getContraVoucherById(op.localEntityId)
                if (existing != null) dao.updateContraVoucher(existing.copy(syncStatus = targetStatus, updatedAt = now))
            }
            "MANUAL_JOURNAL" -> {
                val existing = dao.getManualJournalById(op.localEntityId)
                if (existing != null) dao.updateManualJournal(existing.copy(syncStatus = targetStatus, updatedAt = now))
            }
            "EXPENSE" -> {
                val existing = dao.getExpenseById(op.localEntityId)
                if (existing != null) dao.updateExpense(existing.copy(syncStatus = targetStatus, updatedAt = now))
            }
            "INCOME" -> {
                val existing = dao.getIncomeById(op.localEntityId)
                if (existing != null) dao.updateIncome(existing.copy(syncStatus = targetStatus, updatedAt = now))
            }
            "BANK_ACCOUNT" -> {
                val existing = dao.getBankAccountById(op.localEntityId)
                if (existing != null) dao.updateBankAccount(existing.copy(syncStatus = targetStatus, updatedAt = now))
            }
            "FINANCIAL_YEAR_CLOSE" -> {
                val existing = dao.getFirmSettings(op.firmId)
                if (existing != null) dao.upsertFirmSettings(existing.copy(syncStatus = targetStatus, updatedAt = now))
            }
            else -> {
                val opCompanyId = dao.getFirmById(op.firmId)?.localCompanyId ?: -1
                val existing = dao.getVoucherById(op.localEntityId)?.takeIf { it.firmId == op.firmId || it.companyId == opCompanyId }
                    ?: op.localTempRef?.let { dao.getVoucherByTempRefForFirm(op.firmId, opCompanyId, it) }
                if (existing != null) {
                    val restoredStatus = if (restoreRejectedDelete && existing.status.equals("CANCELLED", ignoreCase = true)) {
                        if (existing.paidAmount > 0.009) "PARTIAL" else "POSTED"
                    } else existing.status
                    dao.updateVoucher(
                        existing.copy(
                            isDeleted = if (restoreRejectedDelete) false else existing.isDeleted,
                            status = restoredStatus,
                            syncStatus = targetStatus
                        )
                    )
                }
            }
        }
    }

    /**
     * Reverts optimistic un-synced local mutations (stock movements, vouchers, allocations)
     * when the Windows Host permanently rejects an offline CREATE operation.
     */
    private suspend fun rollbackRejectedOperation(op: OfflineOutboxEntity, firmId: String) {
        if (op.operationType != "CREATE" || op.localEntityId <= 0L) return
        val cid = dao.getFirmById(firmId)?.localCompanyId ?: return
        when (op.entityType.uppercase()) {
            "SALES_INVOICE", "PURCHASE_BILL", "CREDIT_NOTE", "DEBIT_NOTE", "PAYMENT_IN", "PAYMENT_OUT" -> {
                val localV = dao.getVoucherById(op.localEntityId) ?: return
                if (localV.serverId.isNullOrBlank()) {
                    val lines = dao.getLineItemsForVoucher(localV.id)
                    val stockDir = when (localV.voucherType) {
                        VoucherType.SALE, VoucherType.DEBIT_NOTE -> 1.0
                        VoucherType.PURCHASE, VoucherType.CREDIT_NOTE -> -1.0
                        else -> 0.0
                    }
                    if (stockDir != 0.0) {
                        for (li in lines) {
                            val item = dao.getStockItemById(li.itemId) ?: continue
                            if (!item.isService && item.trackInventory) {
                                val nextQty = item.stockQuantity + (li.qty * stockDir)
                                dao.updateStockItem(item.copy(stockQuantity = nextQty, quantity = kotlin.math.round(nextQty).toInt()))
                            }
                        }
                    }
                    dao.deleteAllocationsForVoucher(localV.id)
                    dao.deleteLineItemsForVoucher(localV.id)
                    dao.deleteVoucher(localV)
                    PartyOutstandingEngine.reconcileCompanyPartiesInDb(dao, cid)
                }
            }
            "STOCK_ADJUSTMENT" -> {
                val mov = dao.getStockMovementById(op.localEntityId) ?: return
                if (mov.serverId.isNullOrBlank()) {
                    val item = dao.getStockItemById(mov.itemId)
                    if (item != null && !item.isService) {
                        val reverseDelta = if (mov.movementType.equals("IN", ignoreCase = true)) -mov.quantity else mov.quantity
                        val nextQty = (item.stockQuantity + reverseDelta).coerceAtLeast(0.0)
                        dao.updateStockItem(item.copy(stockQuantity = nextQty, quantity = kotlin.math.round(nextQty).toInt()))
                    }
                    dao.updateStockMovement(mov.copy(isDeleted = true, syncStatus = SyncEntityStatus.REJECTED))
                }
            }
        }
    }

    private suspend fun hydrateBootstrap(firmId: String, minCursor: Long = 0L) {
        val (hostUrl, certFp) = resolveActiveSyncEndpoint(
            tokenStore.getHostUrl(),
            tokenStore.getCertFingerprint()
        )
        val activeOrigin = originKey(certFp)
        val deviceId = tokenStore.getOrCreateDeviceUuid()
        var accessToken = tokenStore.getAccessToken()
        var res = apiClient.fetchBootstrap(hostUrl, certFp, accessToken, firmId, deviceId)
        if (res.statusCode == 401 && tryRefreshTokens(accessToken)) {
            accessToken = tokenStore.getAccessToken()
            res = apiClient.fetchBootstrap(hostUrl, certFp, accessToken, firmId, deviceId)
        }
        if (res.statusCode == 403 && res.errorCode == "DEVICE_REVOKED") {
            tokenStore.clearAuthTokensOnly()
            _uiState.update {
                it.copy(
                    connectionState = LanConnectionState.REVOKED,
                    wsConnected = false,
                    lastError = res.errorMessage ?: "Device revoked by Host administrator."
                )
            }
            return
        }
        if (!res.ok || res.data == null) {
            logW("stage=BOOTSTRAP_FAILED firm=$firmId status=${res.statusCode} err=${res.errorMessage}")
            return
        }
        val snap = res.data
        val firmJsonCheck = snap.optJSONObject("firm")
        val returnedFirmId = firmJsonCheck?.optString("id", "")?.trim().orEmpty()
        if (returnedFirmId.isNotBlank() && returnedFirmId != firmId) {
            logW("stage=BOOTSTRAP_REJECTED firmId mismatch: requested=$firmId returned=$returnedFirmId")
            return
        }
        val existingFirm = dao.getFirmById(firmId)
        val localCompanyId = existingFirm?.localCompanyId ?: 0
        val cursor = maxOf(minCursor, snap.optLong("currentCursor", 0L))
        val now = System.currentTimeMillis()

        database.withTransaction {
            // Update firm profile metadata from Host bootstrap
            val firmJson = snap.optJSONObject("firm")
            if (firmJson != null && existingFirm != null) {
                upsertFirmProfileFromHostJson(firmId, localCompanyId, firmJson, now)
            }

            // Hydrate per-firm settings from Host bootstrap
            val settingsJson = snap.optJSONObject("firmSettings")
            if (settingsJson != null) {
                upsertFirmSettingsFromHostJson(firmId, localCompanyId, settingsJson, now)
            }

            val isInitialBootstrap = (getCursorForOrigin(firmId, activeOrigin)?.lastBootstrapAt ?: 0L) <= 0L
            dao.clearSyncedLineItemsForCompany(localCompanyId)
            dao.clearSyncedAllocationsForCompany(localCompanyId)
            dao.clearSyncedPartyGroupsForCompany(localCompanyId)
            if (isInitialBootstrap) {
                dao.clearSyncedPartiesForCompany(localCompanyId)
                dao.clearSyncedStockItemsForCompany(localCompanyId)
            }
            dao.clearSyncedVouchersForCompany(localCompanyId)
            dao.clearSyncedStockMovementsForCompany(localCompanyId)
            dao.clearSyncedEWayBillsForCompany(localCompanyId)
            dao.clearSyncedStaffForCompany(localCompanyId)
            dao.clearSyncedSerialRecordsForCompany(localCompanyId)
            dao.clearSyncedLoyaltyTransactionsForCompany(localCompanyId)
            dao.clearSyncedContraVouchersForCompany(localCompanyId)
            dao.clearSyncedManualJournalsForCompany(localCompanyId)
            dao.clearSyncedExpensesForCompany(localCompanyId)
            dao.clearSyncedIncomesForCompany(localCompanyId)
            dao.clearSyncedBankAccountsForCompany(localCompanyId)

            val partyGroups = snap.optJSONArray("partyGroups") ?: JSONArray()
            for (i in 0 until partyGroups.length()) {
                upsertPartyGroupFromHostJson(firmId, localCompanyId, partyGroups.getJSONObject(i), now)
            }

            val parties = snap.optJSONArray("parties") ?: JSONArray()
            val hostActivePartyIds = HashSet<String>(parties.length())
            for (i in 0 until parties.length()) {
                val pj = parties.getJSONObject(i)
                val pid = pj.optString("id").trim()
                if (pid.isNotBlank()) hostActivePartyIds.add(pid)
                upsertPartyFromHostJson(firmId, localCompanyId, pj, now)
            }
            if (!isInitialBootstrap) {
                val localParties = dao.observePartiesByCompany(localCompanyId).first()
                for (lp in localParties) {
                    val sid = lp.serverId?.trim().orEmpty()
                    if (sid.isNotBlank() && lp.syncStatus == SyncEntityStatus.SYNCED && !lp.isDeleted && sid !in hostActivePartyIds) {
                        dao.updateParty(lp.copy(isDeleted = true, isActive = false, lastSyncedAt = now, updatedAt = now))
                    }
                }
            }

            val items = snap.optJSONArray("items") ?: JSONArray()
            val hostActiveItemIds = HashSet<String>(items.length())
            for (i in 0 until items.length()) {
                val ij = items.getJSONObject(i)
                val iid = ij.optString("id").trim()
                if (iid.isNotBlank()) hostActiveItemIds.add(iid)
                upsertItemFromHostJson(firmId, localCompanyId, ij, now)
            }
            if (!isInitialBootstrap) {
                val localItems = dao.observeStockItemsByCompany(localCompanyId).first()
                for (li in localItems) {
                    val sid = li.serverId?.trim().orEmpty()
                    if (sid.isNotBlank() && li.syncStatus == SyncEntityStatus.SYNCED && !li.isDeleted && sid !in hostActiveItemIds) {
                        dao.updateStockItem(li.copy(isDeleted = true, isActive = false, lastSyncedAt = now))
                    }
                }
            }

            val sales = snap.optJSONArray("salesInvoices") ?: JSONArray()
            for (i in 0 until sales.length()) {
                upsertVoucherFromHostJson(firmId, localCompanyId, VoucherType.SALE, sales.getJSONObject(i), now)
            }

            val purchases = snap.optJSONArray("purchaseBills") ?: JSONArray()
            for (i in 0 until purchases.length()) {
                upsertVoucherFromHostJson(firmId, localCompanyId, VoucherType.PURCHASE, purchases.getJSONObject(i), now)
            }

            val payments = snap.optJSONArray("payments") ?: JSONArray()
            for (i in 0 until payments.length()) {
                val p = payments.getJSONObject(i)
                val rawType = p.optString("type").uppercase()
                val vType = if (rawType == "PAYMENT_OUT" || rawType == "PAYMENT") VoucherType.PAY_OUT else VoucherType.PAY_IN
                upsertVoucherFromHostJson(firmId, localCompanyId, vType, p, now)
            }

            val creditNotes = snap.optJSONArray("creditNotes") ?: JSONArray()
            for (i in 0 until creditNotes.length()) {
                upsertVoucherFromHostJson(firmId, localCompanyId, VoucherType.CREDIT_NOTE, creditNotes.getJSONObject(i), now)
            }

            val debitNotes = snap.optJSONArray("debitNotes") ?: JSONArray()
            for (i in 0 until debitNotes.length()) {
                upsertVoucherFromHostJson(firmId, localCompanyId, VoucherType.DEBIT_NOTE, debitNotes.getJSONObject(i), now)
            }

            val preBilling = snap.optJSONArray("preBillingDocs") ?: JSONArray()
            for (i in 0 until preBilling.length()) {
                val pb = preBilling.getJSONObject(i)
                val pbType = resolvePreBillingVoucherType(pb)
                upsertPreBillingFromHostJson(firmId, localCompanyId, pbType, pb, now)
            }

            val movements = snap.optJSONArray("stockMovements") ?: JSONArray()
            for (i in 0 until movements.length()) {
                upsertStockMovementFromHostJson(firmId, localCompanyId, movements.getJSONObject(i), now)
            }

            val ewayBills = snap.optJSONArray("ewayBills") ?: JSONArray()
            for (i in 0 until ewayBills.length()) {
                upsertEWayBillFromHostJson(firmId, localCompanyId, ewayBills.getJSONObject(i), now)
            }

            val staffUsers = snap.optJSONArray("staffUsers") ?: JSONArray()
            for (i in 0 until staffUsers.length()) {
                upsertStaffFromHostJson(firmId, localCompanyId, staffUsers.getJSONObject(i), now)
            }

            val serials = snap.optJSONArray("serialImeiRecords") ?: JSONArray()
            for (i in 0 until serials.length()) {
                upsertSerialFromHostJson(firmId, localCompanyId, serials.getJSONObject(i), now)
            }

            val loyalty = snap.optJSONArray("loyaltyTransactions") ?: JSONArray()
            for (i in 0 until loyalty.length()) {
                upsertLoyaltyFromHostJson(firmId, localCompanyId, loyalty.getJSONObject(i), now)
            }

            val banks = snap.optJSONArray("bankAccounts") ?: JSONArray()
            for (i in 0 until banks.length()) {
                upsertBankAccountFromHostJson(firmId, localCompanyId, banks.getJSONObject(i), now)
            }

            val contras = snap.optJSONArray("contraVouchers") ?: JSONArray()
            for (i in 0 until contras.length()) {
                upsertContraFromHostJson(firmId, localCompanyId, contras.getJSONObject(i), now)
            }

            val manualJournals = snap.optJSONArray("manualJournalVouchers") ?: JSONArray()
            for (i in 0 until manualJournals.length()) {
                upsertManualJournalFromHostJson(firmId, localCompanyId, manualJournals.getJSONObject(i), now)
            }

            val expensesArr = snap.optJSONArray("expenses") ?: JSONArray()
            for (i in 0 until expensesArr.length()) {
                upsertExpenseFromHostJson(firmId, localCompanyId, expensesArr.getJSONObject(i), now)
            }

            val incomesArr = snap.optJSONArray("incomes") ?: JSONArray()
            for (i in 0 until incomesArr.length()) {
                upsertIncomeFromHostJson(firmId, localCompanyId, incomesArr.getJSONObject(i), now)
            }

            val godownsArr = snap.optJSONArray("godowns") ?: JSONArray()
            for (i in 0 until godownsArr.length()) {
                upsertGodownFromHostJson(firmId, localCompanyId, godownsArr.getJSONObject(i), now)
            }

            if (snap.has("godownUsers")) {
                godownDao.clearGodownUsersForFirm(firmId)
                val godownUsersArr = snap.optJSONArray("godownUsers") ?: JSONArray()
                for (i in 0 until godownUsersArr.length()) {
                    upsertGodownUserFromHostJson(firmId, godownUsersArr.getJSONObject(i), now)
                }
            }

            val godownStockArr = snap.optJSONArray("godownStock") ?: JSONArray()
            for (i in 0 until godownStockArr.length()) {
                upsertGodownStockFromHostJson(firmId, localCompanyId, godownStockArr.getJSONObject(i), now)
            }

            val transfersArr = snap.optJSONArray("stockTransfers") ?: JSONArray()
            for (i in 0 until transfersArr.length()) {
                upsertTransferFromHostJson(firmId, localCompanyId, transfersArr.getJSONObject(i), now)
            }

            val reservationsArr = snap.optJSONArray("stockReservations") ?: JSONArray()
            for (i in 0 until reservationsArr.length()) {
                upsertReservationFromHostJson(firmId, localCompanyId, reservationsArr.getJSONObject(i), now)
            }

            val adjustmentsArr = snap.optJSONArray("stockAdjustments") ?: JSONArray()
            for (i in 0 until adjustmentsArr.length()) {
                upsertGodownAdjustmentFromHostJson(firmId, localCompanyId, adjustmentsArr.getJSONObject(i), now)
            }

            val recsArr = snap.optJSONArray("stockReconciliations") ?: JSONArray()
            for (i in 0 until recsArr.length()) {
                upsertReconciliationFromHostJson(firmId, localCompanyId, recsArr.getJSONObject(i), now)
            }

            // Rebuild balanced double-entry journals and reconcile live party balances from authoritative vouchers
            val allFirmVouchers = dao.observeVouchersByCompany(localCompanyId).first()
            WindowsDoubleEntryEngine.rebuildJournalsForCompany(dao, localCompanyId, firmId, allFirmVouchers)
            PartyOutstandingEngine.reconcileCompanyPartiesInDb(dao, localCompanyId)

            saveCursorForOrigin(
                firmId = firmId,
                origin = activeOrigin,
                cursor = cursor,
                syncedAt = now,
                bootstrapAt = now
            )
        }

        _uiState.update {
            it.copy(
                isPaired = true,
                connectionState = LanConnectionState.ONLINE,
                lastSyncedAt = now,
                lastError = null,
                lastSyncSummary = "Bootstrap synced"
            )
        }
    }

    private suspend fun applyPushConfirmationToCache(
        op: OfflineOutboxEntity,
        serverId: String?,
        officialDocNo: String?,
        serverVersion: Int
    ) {
        val now = System.currentTimeMillis()
        val isDeleteOp = op.operationType == "DELETE" || op.operationType == "CANCEL"
        when (op.entityType) {
            "PARTY_GROUP" -> {
                val existing = dao.getPartyGroupById(op.localEntityId)
                if (existing != null) {
                    dao.updatePartyGroup(
                        existing.copy(
                            serverId = serverId ?: existing.serverId,
                            version = serverVersion,
                            isDeleted = isDeleteOp || existing.isDeleted,
                            isActive = if (isDeleteOp) false else existing.isActive,
                            syncStatus = SyncEntityStatus.SYNCED,
                            updatedAt = now
                        )
                    )
                }
            }
            "PARTY" -> {
                val existing = dao.getPartyById(op.localEntityId)
                if (existing != null) {
                    dao.updateParty(
                        existing.copy(
                            serverId = serverId ?: existing.serverId,
                            version = serverVersion,
                            isDeleted = isDeleteOp || existing.isDeleted,
                            syncStatus = SyncEntityStatus.SYNCED,
                            lastSyncedAt = now
                        )
                    )
                }
            }
            "ITEM" -> {
                val existing = dao.getStockItemById(op.localEntityId)
                if (existing != null) {
                    dao.updateStockItem(
                        existing.copy(
                            serverId = serverId ?: existing.serverId,
                            version = serverVersion,
                            isDeleted = isDeleteOp || existing.isDeleted,
                            syncStatus = SyncEntityStatus.SYNCED,
                            lastSyncedAt = now
                        )
                    )
                }
            }
            "FIRM_SETTINGS" -> {
                val existing = dao.getFirmSettings(op.firmId)
                if (existing != null) {
                    dao.upsertFirmSettings(existing.copy(syncStatus = SyncEntityStatus.SYNCED, updatedAt = now))
                }
            }
            "STOCK_ADJUSTMENT" -> {
                val existing = dao.getStockMovementById(op.localEntityId)
                if (existing != null) {
                    dao.updateStockMovement(
                        existing.copy(
                            serverId = serverId ?: existing.serverId,
                            syncStatus = SyncEntityStatus.SYNCED
                        )
                    )
                }
                val adjId = op.serverEntityId?.takeIf { it.isNotBlank() }
                if (adjId != null) {
                    godownDao.updateAdjustmentSyncStatus(adjId, op.firmId, SyncEntityStatus.SYNCED, serverVersion, now)
                }
            }
            "GODOWN" -> {
                val gid = op.serverEntityId?.takeIf { it.isNotBlank() } ?: serverId
                if (!gid.isNullOrBlank()) {
                    godownDao.updateGodownSyncStatus(gid, op.firmId, SyncEntityStatus.SYNCED, serverVersion, now)
                }
            }
            "GODOWN_USER" -> {
                val guid = op.serverEntityId?.takeIf { it.isNotBlank() } ?: serverId
                if (!guid.isNullOrBlank()) {
                    godownDao.updateGodownUserSyncStatus(guid, op.firmId, SyncEntityStatus.SYNCED, serverVersion, now)
                }
            }
            "STOCK_TRANSFER" -> {
                val tid = op.serverEntityId?.takeIf { it.isNotBlank() } ?: serverId
                if (!tid.isNullOrBlank()) {
                    godownDao.updateTransferSyncStatus(tid, op.firmId, SyncEntityStatus.SYNCED, serverVersion, now)
                }
            }
            "STOCK_RESERVATION" -> {
                val rid = op.serverEntityId?.takeIf { it.isNotBlank() } ?: serverId
                if (!rid.isNullOrBlank()) {
                    godownDao.updateReservationSyncStatus(rid, op.firmId, SyncEntityStatus.SYNCED, serverVersion, now)
                }
            }
            "STOCK_RECONCILIATION" -> {
                val recId = op.serverEntityId?.takeIf { it.isNotBlank() } ?: serverId
                if (!recId.isNullOrBlank()) {
                    godownDao.updateReconciliationSyncStatus(recId, op.firmId, SyncEntityStatus.SYNCED, serverVersion, now)
                }
            }
            "E_WAY_BILL" -> {
                val existing = dao.getEWayBillById(op.localEntityId)
                if (existing != null) {
                    dao.updateEWayBill(
                        existing.copy(
                            serverId = serverId ?: existing.serverId,
                            version = serverVersion,
                            isDeleted = op.operationType == "DELETE" || existing.isDeleted,
                            syncStatus = SyncEntityStatus.SYNCED,
                            updatedAt = now
                        )
                    )
                }
            }
            "STAFF_USER" -> {
                val existing = dao.getStaffById(op.localEntityId)
                if (existing != null) {
                    dao.updateStaffMember(
                        existing.copy(
                            serverId = serverId ?: existing.serverId,
                            isDeleted = isDeleteOp || existing.isDeleted,
                            syncStatus = SyncEntityStatus.SYNCED,
                            updatedAt = now
                        )
                    )
                }
            }
            "SERIAL_IMEI" -> {
                val existing = dao.getSerialRecordById(op.localEntityId)
                if (existing != null) {
                    dao.updateSerialRecord(
                        existing.copy(
                            serverId = serverId ?: existing.serverId,
                            version = serverVersion,
                            isDeleted = isDeleteOp || existing.isDeleted,
                            syncStatus = SyncEntityStatus.SYNCED,
                            updatedAt = now
                        )
                    )
                }
            }
            "LOYALTY_TRANSACTION" -> {
                val existing = dao.getLoyaltyTransactionById(op.localEntityId)
                if (existing != null) {
                    dao.updateLoyaltyTransaction(
                        existing.copy(
                            serverId = serverId ?: existing.serverId,
                            version = serverVersion,
                            isDeleted = isDeleteOp || existing.isDeleted,
                            syncStatus = SyncEntityStatus.SYNCED,
                            updatedAt = now
                        )
                    )
                }
            }
            "CONTRA" -> {
                val existing = dao.getContraVoucherById(op.localEntityId)
                if (existing != null) {
                    dao.updateContraVoucher(
                        existing.copy(
                            serverId = serverId ?: existing.serverId,
                            voucherNo = officialDocNo ?: existing.voucherNo,
                            version = serverVersion,
                            isDeleted = isDeleteOp || existing.isDeleted,
                            syncStatus = SyncEntityStatus.SYNCED,
                            updatedAt = now
                        )
                    )
                }
            }
            "MANUAL_JOURNAL" -> {
                val existing = dao.getManualJournalById(op.localEntityId)
                if (existing != null) {
                    dao.updateManualJournal(
                        existing.copy(
                            serverId = serverId ?: existing.serverId,
                            voucherNo = officialDocNo ?: existing.voucherNo,
                            version = serverVersion,
                            isDeleted = isDeleteOp || existing.isDeleted,
                            syncStatus = SyncEntityStatus.SYNCED,
                            updatedAt = now
                        )
                    )
                }
            }
            "EXPENSE" -> {
                val existing = dao.getExpenseById(op.localEntityId)
                if (existing != null) {
                    dao.updateExpense(
                        existing.copy(
                            serverId = serverId ?: existing.serverId,
                            voucherNo = officialDocNo ?: existing.voucherNo,
                            version = serverVersion,
                            isDeleted = isDeleteOp || existing.isDeleted,
                            syncStatus = SyncEntityStatus.SYNCED,
                            updatedAt = now
                        )
                    )
                }
            }
            "INCOME" -> {
                val existing = dao.getIncomeById(op.localEntityId)
                if (existing != null) {
                    dao.updateIncome(
                        existing.copy(
                            serverId = serverId ?: existing.serverId,
                            voucherNo = officialDocNo ?: existing.voucherNo,
                            version = serverVersion,
                            isDeleted = isDeleteOp || existing.isDeleted,
                            syncStatus = SyncEntityStatus.SYNCED,
                            updatedAt = now
                        )
                    )
                }
            }
            "BANK_ACCOUNT" -> {
                val existing = dao.getBankAccountById(op.localEntityId)
                if (existing != null) {
                    dao.updateBankAccount(
                        existing.copy(
                            serverId = serverId ?: existing.serverId,
                            version = serverVersion,
                            isDeleted = isDeleteOp || existing.isDeleted,
                            isActive = if (isDeleteOp) false else existing.isActive,
                            syncStatus = SyncEntityStatus.SYNCED,
                            updatedAt = now
                        )
                    )
                }
            }
            "FINANCIAL_YEAR_CLOSE" -> {
                val existing = dao.getFirmSettings(op.firmId)
                if (existing != null) {
                    dao.upsertFirmSettings(
                        existing.copy(
                            fyLocked = !isDeleteOp,
                            syncStatus = SyncEntityStatus.SYNCED,
                            updatedAt = now
                        )
                    )
                }
            }
            "SALES_INVOICE", "PURCHASE_BILL", "PAYMENT_IN", "PAYMENT_OUT", "CREDIT_NOTE", "DEBIT_NOTE", "PRE_BILLING_DOC" -> {
                val opCompanyId = dao.getFirmById(op.firmId)?.localCompanyId ?: -1
                val existing = dao.getVoucherById(op.localEntityId)?.takeIf { it.firmId == op.firmId || it.companyId == opCompanyId }
                    ?: op.localTempRef?.let { dao.getVoucherByTempRefForFirm(op.firmId, opCompanyId, it) }
                if (existing != null) {
                    val resolvedDocNo = officialDocNo?.ifBlank { null }
                        ?: existing.officialDocNo?.ifBlank { null }
                        ?: existing.voucherNumber
                    dao.updateVoucher(
                        existing.copy(
                            serverId = serverId ?: existing.serverId,
                            officialDocNo = officialDocNo ?: existing.officialDocNo,
                            voucherNumber = officialDocNo ?: existing.voucherNumber,
                            version = serverVersion,
                            isDeleted = isDeleteOp || existing.isDeleted,
                            syncStatus = SyncEntityStatus.SYNCED,
                            lastSyncedAt = now
                        )
                    )
                    if (isDeleteOp) {
                        dao.deleteStockMovementsForVoucher(existing.companyId, existing.id)
                    } else {
                        dao.updateStockMovementsSyncForVoucher(
                            companyId = existing.companyId,
                            voucherId = existing.id,
                            newDocNumber = resolvedDocNo,
                            syncStatus = SyncEntityStatus.SYNCED
                        )
                    }
                }
            }
        }
    }

    internal suspend fun applyServerChangeToRoom(firmId: String, localCompanyId: Int, change: JSONObject) {
        val entityType = change.optString("entity_type").uppercase()
        val entityId = change.optString("entity_id")
        val action = change.optString("action").uppercase()
        val changeDeviceId = change.optString("device_id")
        val isOwnCreateEcho = action == "CREATE" && changeDeviceId.isNotBlank() && changeDeviceId == tokenStore.getOrCreateDeviceUuid()
        val isDeleted = change.optBoolean("is_deleted", false) || action == "DELETE" || action == "CANCEL"
        val payload = change.optJSONObject("payload") ?: JSONObject()
        val now = System.currentTimeMillis()

        if (!payload.has("id") && entityId.isNotBlank()) payload.put("id", entityId)

        when (entityType) {
            "PARTY_GROUP" -> {
                if (isDeleted) {
                    val existing = dao.getPartyGroupByServerId(firmId, entityId)
                    if (existing != null) {
                        dao.updatePartyGroup(existing.copy(isDeleted = true, isActive = false, syncStatus = SyncEntityStatus.SYNCED, updatedAt = now))
                    }
                } else if (!isOwnCreateEcho || dao.getPartyGroupByServerId(firmId, entityId) == null) {
                    upsertPartyGroupFromHostJson(firmId, localCompanyId, payload, now)
                }
            }
            "PARTY" -> {
                if (isDeleted) {
                    val existing = dao.getPartyByServerId(firmId, entityId)
                    if (existing != null) dao.updateParty(existing.copy(isDeleted = true, isActive = false, syncStatus = SyncEntityStatus.SYNCED, lastSyncedAt = now))
                } else if (!isOwnCreateEcho || dao.getPartyByServerId(firmId, entityId) == null) {
                    upsertPartyFromHostJson(firmId, localCompanyId, payload, now)
                }
            }
            "ITEM" -> {
                if (isDeleted) {
                    val existing = dao.getStockItemByServerId(firmId, entityId)
                    if (existing != null) dao.updateStockItem(existing.copy(isDeleted = true, isActive = false, syncStatus = SyncEntityStatus.SYNCED, lastSyncedAt = now))
                } else if (!isOwnCreateEcho || dao.getStockItemByServerId(firmId, entityId) == null) {
                    upsertItemFromHostJson(firmId, localCompanyId, payload, now)
                }
            }
            "FIRM_SETTINGS" -> upsertFirmSettingsFromHostJson(firmId, localCompanyId, payload, now)
            "SETTING_ENTRY" -> {
                val settingId = payload.optString("settingId", payload.optString("setting_id", ""))
                val scope = payload.optString("scope", "FIRM")
                val scopeKey = payload.optString("scopeKey", payload.optString("scope_key", firmId))
                if (settingId.isNotBlank() && !com.example.domain.SettingsRegistry.isDeviceLocalOnly(settingId)) {
                    val valueJson = when (val rawV = payload.opt("value")) {
                        is JSONObject -> rawV.toString()
                        is org.json.JSONArray -> rawV.toString()
                        is String -> JSONObject.quote(rawV)
                        null, JSONObject.NULL -> "null"
                        else -> rawV.toString()
                    }
                    dao.upsertSettingEntry(
                        SettingEntryEntity(
                            settingId = settingId,
                            settingKey = payload.optString("settingKey", settingId),
                            category = payload.optString("category", "GENERAL"),
                            scope = scope,
                            scopeKey = scopeKey,
                            firmId = if (scope == "GLOBAL") "" else firmId,
                            financialYear = payload.optString("financialYear", ""),
                            userId = payload.optString("userId", ""),
                            valueJson = valueJson,
                            dataType = payload.optString("dataType", "string"),
                            version = payload.optInt("version", 1),
                            schemaVersion = payload.optInt("schemaVersion", 1),
                            syncPolicy = "SYNC_BIDIRECTIONAL",
                            syncStatus = SyncEntityStatus.SYNCED,
                            updatedByUserId = payload.optString("updatedByUserId", ""),
                            updatedByDeviceId = payload.optString("updatedByDeviceId", ""),
                            changeId = payload.optString("changeId", ""),
                            updatedAt = now
                        )
                    )
                    // Project ALL synced SETTING_ENTRY updates into FirmSettingsEntity + extraSettingsJson + SettingsPrefsStore
                    val curEntity = dao.getFirmSettings(firmId) ?: FirmSettingsEntity(firmKey = firmId, companyId = localCompanyId)
                    val curExtra = try {
                        if (curEntity.extraSettingsJson.startsWith("{")) JSONObject(curEntity.extraSettingsJson) else JSONObject()
                    } catch (_: Exception) { JSONObject() }
                    fun mergedSub(key: String, keyField: String, valAny: Any?): JSONObject {
                        val sub = JSONObject(curExtra.optJSONObject(key)?.toString() ?: "{}")
                        if (valAny != null) sub.put(keyField, valAny)
                        return sub
                    }
                    val rawVal = payload.opt("value")
                    val proj = JSONObject()
                    when (settingId) {
                        "SET_FIRM_MULTI_ENABLED" -> proj.put("taxSettings", mergedSub("taxSettings", "multiFirmEnabled", payload.optBoolean("value", true)))
                        "SET_GEN_DECIMAL_PLACES" -> proj.put("taxSettings", mergedSub("taxSettings", "decimalPlaces", payload.optInt("value", 2).toString()))
                        "SET_GEN_CURRENCY" -> proj.put("taxSettings", mergedSub("taxSettings", "currency", payload.optString("value", "INR (₹)")))
                        "SET_GEN_PARTY_GSTIN_FIELD" -> proj.put("taxSettings", mergedSub("taxSettings", "partyGstinFieldEnabled", payload.optBoolean("value", true)))
                        "SET_GEN_PARTY_GSTIN_REQ" -> proj.put("partyGstinMandatory", payload.optBoolean("value", false))
                        "SET_GEN_STOP_NEG_STOCK" -> proj.put("stopSaleOnNegativeStock", payload.optBoolean("value", false))
                        "SET_GEN_BLOCK_NEW_ITEMS" -> proj.put("taxSettings", mergedSub("taxSettings", "blockNewItems", payload.optBoolean("value", false)))
                        "SET_GEN_BLOCK_NEW_PARTIES" -> proj.put("taxSettings", mergedSub("taxSettings", "blockNewParties", payload.optBoolean("value", false)))
                        "SET_GEN_ESTIMATE_ENABLE" -> proj.put("taxSettings", mergedSub("taxSettings", "enableEstimates", payload.optBoolean("value", true)))
                        "SET_GEN_PROFORMA_ENABLE" -> proj.put("taxSettings", mergedSub("taxSettings", "enableProforma", payload.optBoolean("value", true)))
                        "SET_GEN_CHALLAN_ENABLE" -> proj.put("taxSettings", mergedSub("taxSettings", "enableDeliveryChallan", payload.optBoolean("value", true)))
                        "SET_GEN_CHALLAN_PRINT_AMT" -> proj.put("taxSettings", mergedSub("taxSettings", "printAmountOnChallan", payload.optBoolean("value", false)))
                        "SET_GEN_SALE_ORDER_ENABLE" -> proj.put("taxSettings", mergedSub("taxSettings", "enableSaleOrder", payload.optBoolean("value", true)))
                        "SET_GEN_PURCH_ORDER_ENABLE" -> proj.put("taxSettings", mergedSub("taxSettings", "enablePurchaseOrder", payload.optBoolean("value", true)))
                        "SET_GEN_GODOWN_ENABLED" -> proj.put("taxSettings", mergedSub("taxSettings", "godownManagementEnabled", payload.optBoolean("value", false)))
                        "SET_GEN_GODOWN_TRANSFER" -> proj.put("taxSettings", mergedSub("taxSettings", "godownTransferEnabled", payload.optBoolean("value", false)))
                        "SET_GEN_GODOWN_DEFAULTS" -> (rawVal as? JSONObject)?.let { proj.put("taxSettings", mergedSub("taxSettings", "godownDefaults", it)) }
                        "SET_TAX_ENABLE_GST" -> proj.put("enableGstBilling", payload.optBoolean("value", true))
                        "SET_TAX_HSN_ENFORCE" -> proj.put("taxSettings", mergedSub("taxSettings", "hsnEnforcement", payload.optBoolean("value", true)))
                        "SET_TAX_POS_AUTO" -> proj.put("enablePosDetermination", payload.optBoolean("value", true))
                        "SET_TAX_RCM_ENABLE" -> proj.put("taxSettings", mergedSub("taxSettings", "enableRcm", payload.optBoolean("value", false)))
                        "SET_TAX_CESS_ENABLE" -> proj.put("taxSettings", mergedSub("taxSettings", "enableCess", payload.optBoolean("value", false)))
                        "SET_TAX_DEFAULT_CESS" -> proj.put("taxSettings", mergedSub("taxSettings", "defaultCessRate", payload.optDouble("value", 0.0)))
                        "SET_TAX_COMPOSITION" -> proj.put("compositionScheme", payload.optBoolean("value", false))
                        "SET_TAX_COMP_RATE" -> proj.put("taxSettings", mergedSub("taxSettings", "compositionRate", payload.optDouble("value", 1.0).toString()))
                        "SET_TAX_COMP_BIZ_TYPE" -> proj.put("taxSettings", mergedSub("taxSettings", "compositionBusinessType", payload.optString("value", "Trader")))
                        "SET_TAX_BUSINESS_STATE" -> proj.put("taxSettings", mergedSub("taxSettings", "businessState", payload.optString("value", "West Bengal (19)")))
                        "SET_TAX_DEFAULT_SLAB" -> proj.put("taxSettings", mergedSub("taxSettings", "defaultTaxSlab", payload.optString("value", "18%")))
                        "SET_TAX_MASTER_SLABS" -> (rawVal as? org.json.JSONArray)?.let { proj.put("taxSettings", mergedSub("taxSettings", "masterTaxRatesFull", it)) }
                        "SET_TAX_CUSTOM_SLABS" -> (rawVal as? org.json.JSONArray)?.let { proj.put("taxSettings", mergedSub("taxSettings", "customSlabs", it)) }
                        "SET_TAX_CLASSIFICATIONS" -> (rawVal as? org.json.JSONArray)?.let { proj.put("taxSettings", mergedSub("taxSettings", "gstClassifications", it)) }
                        "SET_TXN_DOC_CONFIGS" -> (rawVal as? JSONObject)?.let { proj.put("docConfigs", it) }
                        "SET_TXN_TAX_INCLUSIVE" -> proj.put("defaultTaxInclusive", payload.optBoolean("value", false))
                        "SET_TXN_ROUND_OFF_ON" -> proj.put("enableAutoRoundOff", payload.optBoolean("value", true))
                        "SET_TXN_ROUND_OFF_METHOD" -> proj.put("roundOffMethod", payload.optString("value", "Nearest"))
                        "SET_TXN_ROUND_OFF_STEP" -> proj.put("roundOffStep", payload.optInt("value", 1))
                        "SET_TXN_HEADER_FLAGS" -> (rawVal as? JSONObject)?.let {
                            val base = JSONObject(curExtra.optJSONObject("transactionSettings")?.toString() ?: "{}")
                            it.keys().forEach { k -> base.put(k, it.opt(k)) }
                            proj.put("transactionSettings", base)
                        }
                        "SET_TXN_ITEM_FLAGS" -> (rawVal as? JSONObject)?.let {
                            val base = JSONObject(curExtra.optJSONObject("transactionSettings")?.toString() ?: "{}")
                            base.put("itemFlags", it)
                            proj.put("transactionSettings", base)
                        }
                        "SET_ITEM_MODULE_CONFIG" -> (rawVal as? JSONObject)?.let { proj.put("itemSettings", it) }
                        "SET_PARTY_CONFIG" -> (rawVal as? JSONObject)?.let { proj.put("partySettings", it) }
                        "SET_LOYALTY_CONFIG" -> (rawVal as? JSONObject)?.let { l ->
                            val base = JSONObject(curExtra.optJSONObject("partySettings")?.toString() ?: "{}")
                            if (l.has("enableLoyalty")) base.put("loyaltyEnabled", l.optBoolean("enableLoyalty", true))
                            if (l.has("earningRateAmount")) base.put("earnRupeesPerPoint", l.optDouble("earningRateAmount", 100.0).toInt().toString())
                            if (l.has("pointValueRupees")) base.put("pointCashValue", l.optDouble("pointValueRupees", 1.0).toString())
                            if (l.has("minBillThreshold")) base.put("minBillThreshold", l.optDouble("minBillThreshold", 0.0).toString())
                            if (l.has("maxRedemptionCap")) base.put("maxRedemptionCapPct", l.optDouble("maxRedemptionCap", 100.0).toString())
                            if (l.has("calcBasis")) base.put("calcBasis", l.optString("calcBasis", "Taxable Subtotal"))
                            proj.put("partySettings", base)
                        }
                        "SET_PRINT_BRANDING_CONFIG" -> (rawVal as? JSONObject)?.let { proj.put("printSettings", it) }
                        "SET_PRINT_COLUMNS_FY" -> (rawVal as? JSONObject)?.let {
                            val base = JSONObject(curExtra.optJSONObject("printSettings")?.toString() ?: "{}")
                            base.put("columnCustomization", it)
                            proj.put("printSettings", base)
                        }
                        "SET_ACC_FY_LOCK" -> proj.put("fyLocked", payload.optBoolean("value", false))
                        "SET_ACC_FY_LOCK_DATE" -> proj.put("fyLockDate", payload.optString("value", ""))
                        "SET_ACC_ACTIVE_FY" -> proj.put("financialYearLabel", payload.optString("value", "2026-27"))
                        "SET_ACC_DOUBLE_ENTRY" -> proj.put("enableDoubleEntryPosting", payload.optBoolean("value", true))
                        "SET_ACC_CASH_CEILING" -> proj.put("cashCeilingEnforced", payload.optBoolean("value", true))
                        "SET_ACC_CASH_LIMIT" -> proj.put("cashCeilingLimit", payload.optDouble("value", 200000.0))
                        "SET_ACC_STOCK_VALUATION" -> proj.put("stockValuationMethod", payload.optString("value", "FIFO"))
                        "SET_ACC_EXPORT_CONFIG" -> (rawVal as? JSONObject)?.let {
                            val base = JSONObject(curExtra.optJSONObject("accountingSettings")?.toString() ?: "{}")
                            it.keys().forEach { k -> base.put(k, it.opt(k)) }
                            proj.put("accountingSettings", base)
                        }
                        "SET_CASH_OPENING" -> (rawVal as? JSONObject)?.let { proj.put("cashAccountSettings", it) }
                        "SET_RBAC_USER_MGMT" -> proj.put("userManagementEnabled", payload.optBoolean("value", false))
                        "SET_RBAC_USER_FILTER" -> proj.put("userFilterEnabled", payload.optBoolean("value", false))
                        "SET_MSG_TXN_CONFIG" -> (rawVal as? JSONObject)?.let { proj.put("txnMessages", it) }
                        "SET_REM_SERVICE_CONFIG" -> (rawVal as? JSONObject)?.let { proj.put("serviceReminders", it) }
                    }
                    if (proj.length() > 0) {
                        upsertFirmSettingsFromHostJson(firmId, localCompanyId, proj, now)
                    }
                }
            }
            "FIRM_PROFILE" -> upsertFirmProfileFromHostJson(firmId, localCompanyId, payload, now)
            "STOCK_ADJUSTMENT" -> {
                upsertStockMovementFromHostJson(firmId, localCompanyId, payload, now, isDeleted)
                if (payload.has("adjustmentType") || payload.has("adjustment_type")) {
                    upsertGodownAdjustmentFromHostJson(firmId, localCompanyId, payload, now)
                }
            }
            "STOCK_MOVEMENT" -> upsertStockMovementFromHostJson(firmId, localCompanyId, payload, now, isDeleted)
            "PRE_BILLING_DOC", "ESTIMATE", "PROFORMA_INVOICE", "SALE_ORDER", "DELIVERY_CHALLAN", "PURCHASE_ORDER" -> {
                val pbType = if (entityType == "PRE_BILLING_DOC") resolvePreBillingVoucherType(payload) else entityType
                upsertPreBillingFromHostJson(firmId, localCompanyId, pbType, payload, now, isDeleted)
            }
            "E_WAY_BILL", "EWAY_BILL" -> upsertEWayBillFromHostJson(firmId, localCompanyId, payload, now, isDeleted)
            "STAFF_USER", "USER" -> upsertStaffFromHostJson(firmId, localCompanyId, payload, now, isDeleted)
            "SERIAL_IMEI" -> upsertSerialFromHostJson(firmId, localCompanyId, payload, now, isDeleted)
            "LOYALTY_TRANSACTION", "LOYALTY" -> upsertLoyaltyFromHostJson(firmId, localCompanyId, payload, now, isDeleted)
            "CONTRA" -> upsertContraFromHostJson(firmId, localCompanyId, payload, now, isDeleted)
            "MANUAL_JOURNAL" -> upsertManualJournalFromHostJson(firmId, localCompanyId, payload, now, isDeleted)
            "EXPENSE" -> upsertExpenseFromHostJson(firmId, localCompanyId, payload, now, isDeleted)
            "INCOME" -> upsertIncomeFromHostJson(firmId, localCompanyId, payload, now, isDeleted)
            "BANK_ACCOUNT" -> upsertBankAccountFromHostJson(firmId, localCompanyId, payload, now, isDeleted)
            "FINANCIAL_YEAR_CLOSE" -> {
                val cur = dao.getFirmSettings(firmId) ?: FirmSettingsEntity(firmKey = firmId, companyId = localCompanyId)
                val fyStatus = payload.optString("status", if (isDeleted) "OPEN" else "CLOSED").uppercase()
                dao.upsertFirmSettings(
                    cur.copy(
                        fyLocked = fyStatus == "CLOSED" && !isDeleted,
                        fyLockDate = if (fyStatus == "CLOSED" && !isDeleted) payload.optString("end_date", cur.fyLockDate) else "",
                        financialYearLabel = payload.optString("financial_year", cur.financialYearLabel).ifBlank { cur.financialYearLabel },
                        syncStatus = SyncEntityStatus.SYNCED,
                        updatedAt = now
                    )
                )
            }
            "SALES_INVOICE" -> upsertVoucherFromHostJson(firmId, localCompanyId, VoucherType.SALE, payload, now, isDeleted)
            "PURCHASE_BILL" -> upsertVoucherFromHostJson(firmId, localCompanyId, VoucherType.PURCHASE, payload, now, isDeleted)
            "PAYMENT_IN" -> upsertVoucherFromHostJson(firmId, localCompanyId, VoucherType.PAY_IN, payload, now, isDeleted)
            "PAYMENT_OUT" -> upsertVoucherFromHostJson(firmId, localCompanyId, VoucherType.PAY_OUT, payload, now, isDeleted)
            "CREDIT_NOTE" -> upsertVoucherFromHostJson(firmId, localCompanyId, VoucherType.CREDIT_NOTE, payload, now, isDeleted)
            "DEBIT_NOTE" -> upsertVoucherFromHostJson(firmId, localCompanyId, VoucherType.DEBIT_NOTE, payload, now, isDeleted)
            "GODOWN" -> upsertGodownFromHostJson(firmId, localCompanyId, payload, now, isDeleted)
            "GODOWN_USER" -> upsertGodownUserFromHostJson(firmId, payload, now, isDeleted)
            "GODOWN_STOCK" -> upsertGodownStockFromHostJson(firmId, localCompanyId, payload, now, isDeleted)
            "STOCK_TRANSFER" -> upsertTransferFromHostJson(firmId, localCompanyId, payload, now, isDeleted)
            "STOCK_RESERVATION" -> upsertReservationFromHostJson(firmId, localCompanyId, payload, now, isDeleted)
            "STOCK_RECONCILIATION" -> upsertReconciliationFromHostJson(firmId, localCompanyId, payload, now, isDeleted)
        }
        if (entityType in setOf(
                "PARTY",
                "SALES_INVOICE",
                "PURCHASE_BILL",
                "PAYMENT_IN",
                "PAYMENT_OUT",
                "CREDIT_NOTE",
                "DEBIT_NOTE"
            )
        ) {
            PartyOutstandingEngine.reconcileCompanyPartiesInDb(dao, localCompanyId)
        }
    }

    private suspend fun upsertGodownFromHostJson(
        firmId: String,
        localCompanyId: Int,
        g: JSONObject,
        now: Long,
        isDeleted: Boolean = false
    ) {
        val id = g.optString("id").ifBlank { return }
        val effDeleted = isDeleted || g.optBoolean("isDeleted", g.optInt("is_deleted", 0) == 1)
        val existing = godownDao.getGodownById(id, firmId)
        val entity = GodownEntity(
            id = id,
            firmId = firmId,
            companyId = localCompanyId,
            code = g.optString("code", existing?.code ?: "GD-001"),
            name = g.optString("name", existing?.name ?: "Godown"),
            type = g.optString("type", existing?.type ?: "MAIN").uppercase(),
            address = g.optString("address", existing?.address ?: ""),
            contactPerson = g.optString("contactPerson", g.optString("contact_person", existing?.contactPerson ?: "")),
            mobile = g.optString("mobile", existing?.mobile ?: ""),
            isDefault = g.optBoolean("isDefault", g.optInt("is_default", 0) == 1),
            isDefaultPurchase = g.optBoolean("isDefaultPurchase", g.optInt("is_default_purchase", 0) == 1),
            isDefaultSales = g.optBoolean("isDefaultSales", g.optInt("is_default_sales", 0) == 1),
            isActive = !effDeleted && g.optBoolean("isActive", g.optInt("is_active", 1) == 1),
            isDeleted = effDeleted,
            version = g.optInt("version", 1),
            syncStatus = SyncEntityStatus.SYNCED,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        godownDao.upsertGodown(entity)
    }

    private fun readBoolFlagFailClosed(obj: JSONObject, vararg keys: String): Boolean {
        for (k in keys) {
            if (!obj.has(k) || obj.isNull(k)) continue
            val raw = obj.opt(k)
            return when (raw) {
                is Boolean -> raw
                is Number -> raw.toInt() != 0
                is String -> raw.equals("true", ignoreCase = true) || raw == "1"
                else -> false
            }
        }
        return false
    }

    private suspend fun upsertGodownUserFromHostJson(
        firmId: String,
        u: JSONObject,
        now: Long,
        isDeleted: Boolean = false
    ) {
        val godownId = u.optString("godownId", u.optString("godown_id", "")).ifBlank { return }
        val userId = u.optString("userId", u.optString("user_id", "")).ifBlank { return }
        val id = u.optString("id").ifBlank { "gu_${firmId}_${godownId}_${userId}" }
        val effDeleted = isDeleted || u.optBoolean("isDeleted", u.optInt("is_deleted", 0) == 1)
        val canManage = readBoolFlagFailClosed(u, "canManage", "can_manage")
        val canTransfer = readBoolFlagFailClosed(u, "canTransfer", "can_transfer")
        godownDao.upsertGodownUser(
            GodownUserEntity(
                id = id,
                firmId = firmId,
                godownId = godownId,
                userId = userId,
                canView = readBoolFlagFailClosed(u, "canView", "can_view") || canManage,
                canPurchase = readBoolFlagFailClosed(u, "canPurchase", "can_purchase") || canManage,
                canSale = readBoolFlagFailClosed(u, "canSale", "can_sale", "canSell", "can_sell") || canManage,
                canTransferOut = readBoolFlagFailClosed(u, "canTransferOut", "can_transfer_out") || canTransfer || canManage,
                canTransferIn = readBoolFlagFailClosed(u, "canTransferIn", "can_transfer_in") || canTransfer || canManage,
                canAdjust = readBoolFlagFailClosed(u, "canAdjust", "can_adjust") || canManage,
                canApproveTransfer = readBoolFlagFailClosed(u, "canApproveTransfer", "can_approve_transfer") || canManage,
                isDeleted = effDeleted,
                version = u.optInt("version", 1),
                syncStatus = SyncEntityStatus.SYNCED,
                updatedAt = now
            )
        )
    }

    private suspend fun upsertGodownStockFromHostJson(
        firmId: String,
        localCompanyId: Int,
        s: JSONObject,
        now: Long,
        isDeleted: Boolean = false
    ) {
        val godownId = s.optString("godownId", s.optString("godown_id", "")).ifBlank { return }
        val srvItemId = s.optString("itemId", s.optString("item_id", "")).ifBlank { return }
        val localItem = dao.getStockItemByServerId(firmId, srvItemId)
        val id = s.optString("id").ifBlank { "${firmId}__${srvItemId}__${godownId}" }
        godownDao.upsertGodownStock(
            ProductGodownStockEntity(
                id = id,
                firmId = firmId,
                companyId = localCompanyId,
                itemId = localItem?.id ?: 0L,
                serverItemId = srvItemId,
                godownId = godownId,
                openingQty = s.optDouble("openingQty", s.optDouble("opening_qty", 0.0)),
                purchaseInQty = s.optDouble("purchaseInQty", s.optDouble("purchase_in_qty", 0.0)),
                purchaseReturnOutQty = s.optDouble("purchaseReturnOutQty", s.optDouble("purchase_return_out_qty", 0.0)),
                salesOutQty = s.optDouble("salesOutQty", s.optDouble("sales_out_qty", 0.0)),
                salesReturnInQty = s.optDouble("salesReturnInQty", s.optDouble("sales_return_in_qty", 0.0)),
                transferInQty = s.optDouble("transferInQty", s.optDouble("transfer_in_qty", 0.0)),
                transferOutQty = s.optDouble("transferOutQty", s.optDouble("transfer_out_qty", 0.0)),
                adjustmentQty = s.optDouble("adjustmentQty", s.optDouble("adjustment_qty", 0.0)),
                onHandQty = s.optDouble("onHandQty", s.optDouble("on_hand_qty", 0.0)),
                reservedQty = s.optDouble("reservedQty", s.optDouble("reserved_qty", 0.0)),
                damagedQty = s.optDouble("damagedQty", s.optDouble("damaged_qty", 0.0)),
                inTransitQty = s.optDouble("inTransitQty", s.optDouble("in_transit_qty", 0.0)),
                minStockAlert = s.optDouble("minStockAlert", s.optDouble("min_stock_alert", 0.0)),
                reorderLevel = s.optDouble("reorderLevel", s.optDouble("reorder_level", 0.0)),
                lastReconciledAt = s.optString("lastReconciledAt", s.optString("last_reconciled_at", "")),
                isDeleted = isDeleted,
                version = s.optInt("version", 1),
                syncStatus = SyncEntityStatus.SYNCED,
                updatedAt = now
            )
        )
    }

    private suspend fun upsertTransferFromHostJson(
        firmId: String,
        localCompanyId: Int,
        t: JSONObject,
        now: Long,
        isDeleted: Boolean = false
    ) {
        val id = t.optString("id").ifBlank { return }
        val existing = godownDao.getTransferById(id, firmId)
        val effDeleted = isDeleted || t.optBoolean("isDeleted", t.optInt("is_deleted", 0) == 1)
        val auditStr = t.optJSONArray("auditTrail")?.toString()
            ?: t.optString("auditTrailJson", t.optString("audit_trail_json", "[]"))
        godownDao.upsertTransfer(
            StockTransferEntity(
                id = id,
                firmId = firmId,
                companyId = localCompanyId,
                transferNumber = t.optString("transferNumber", t.optString("transfer_number", existing?.transferNumber ?: "TRF-0001")),
                transferDate = t.optString("transferDate", t.optString("transfer_date", existing?.transferDate ?: "")),
                fromGodownId = t.optString("fromGodownId", t.optString("from_godown_id", existing?.fromGodownId ?: "")),
                toGodownId = t.optString("toGodownId", t.optString("to_godown_id", existing?.toGodownId ?: "")),
                status = t.optString("status", existing?.status ?: "DRAFT").uppercase(),
                remarks = t.optString("remarks", ""),
                rejectionReason = t.optString("rejectionReason", t.optString("rejection_reason", "")),
                createdBy = t.optString("createdBy", t.optString("created_by", "")),
                approvedBy = t.optString("approvedBy", t.optString("approved_by", "")),
                approvedAt = t.optString("approvedAt", t.optString("approved_at", "")),
                dispatchedBy = t.optString("dispatchedBy", t.optString("dispatched_by", "")),
                dispatchedAt = t.optString("dispatchedAt", t.optString("dispatched_at", "")),
                receivedBy = t.optString("receivedBy", t.optString("received_by", "")),
                receivedAt = t.optString("receivedAt", t.optString("received_at", "")),
                completedAt = t.optString("completedAt", t.optString("completed_at", "")),
                cancelledBy = t.optString("cancelledBy", t.optString("cancelled_by", "")),
                cancelledAt = t.optString("cancelledAt", t.optString("cancelled_at", "")),
                auditTrailJson = auditStr,
                financialYear = t.optString("financialYear", "2026-2027"),
                isDeleted = effDeleted,
                version = t.optInt("version", 1),
                syncStatus = SyncEntityStatus.SYNCED,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
        )
        val lines = t.optJSONArray("items")
        if (lines != null) {
            godownDao.deleteTransferItems(id)
            val savedLines = mutableListOf<StockTransferItemEntity>()
            for (i in 0 until lines.length()) {
                val li = lines.optJSONObject(i) ?: continue
                val srvItemId = li.optString("itemId", li.optString("item_id", ""))
                val localItem = srvItemId.takeIf { it.isNotBlank() }?.let { dao.getStockItemByServerId(firmId, it) }
                val serialsStr = li.optJSONArray("serialNumbers")?.toString()
                    ?: li.optJSONArray("serial_numbers")?.toString()
                    ?: li.optString("serialNumbersJson", li.optString("serial_numbers_json", "[]")).ifBlank { "[]" }
                savedLines.add(
                    StockTransferItemEntity(
                        id = li.optString("id").ifBlank { "${id}_line_${i + 1}" },
                        transferId = id,
                        firmId = firmId,
                        itemId = localItem?.id ?: 0L,
                        serverItemId = srvItemId,
                        itemName = li.optString("itemName", li.optString("item_name", localItem?.name ?: "")),
                        itemCode = li.optString("itemCode", li.optString("item_code", localItem?.itemCode ?: "")),
                        barcode = li.optString("barcode", localItem?.barcode ?: ""),
                        unit = li.optString("unit", localItem?.unit ?: "PCS"),
                        transferQty = li.optDouble("transferQty", li.optDouble("transfer_qty", 0.0)),
                        dispatchedQty = li.optDouble("dispatchedQty", li.optDouble("dispatched_qty", 0.0)),
                        receivedQty = li.optDouble("receivedQty", li.optDouble("received_qty", 0.0)),
                        damagedQty = li.optDouble("damagedQty", li.optDouble("damaged_qty", 0.0)),
                        inTransitQty = li.optDouble("inTransitQty", li.optDouble("in_transit_qty", 0.0)),
                        unitCost = li.optDouble("unitCost", li.optDouble("unit_cost", 0.0)),
                        batchNumber = li.optString("batchNumber", li.optString("batch_number", "")),
                        serialNumbersJson = serialsStr,
                        remarks = li.optString("remarks", "")
                    )
                )
            }
            if (savedLines.isNotEmpty()) godownDao.upsertTransferItems(savedLines)
        }
    }

    private suspend fun upsertReservationFromHostJson(
        firmId: String,
        localCompanyId: Int,
        r: JSONObject,
        now: Long,
        isDeleted: Boolean = false
    ) {
        val id = r.optString("id").ifBlank { return }
        val srvItemId = r.optString("itemId", r.optString("item_id", ""))
        val localItem = srvItemId.takeIf { it.isNotBlank() }?.let { dao.getStockItemByServerId(firmId, it) }
        godownDao.upsertReservation(
            StockReservationEntity(
                id = id,
                firmId = firmId,
                companyId = localCompanyId,
                itemId = localItem?.id ?: 0L,
                serverItemId = srvItemId,
                godownId = r.optString("godownId", r.optString("godown_id", "")),
                referenceType = r.optString("referenceType", r.optString("reference_type", "MANUAL")),
                referenceId = r.optString("referenceId", r.optString("reference_id", "")),
                referenceNumber = r.optString("referenceNumber", r.optString("reference_number", "")),
                qty = r.optDouble("qty", 0.0),
                fulfilledQty = r.optDouble("fulfilledQty", r.optDouble("fulfilled_qty", 0.0)),
                status = r.optString("status", "ACTIVE").uppercase(),
                expiresAt = r.optString("expiresAt", ""),
                remarks = r.optString("remarks", ""),
                createdBy = r.optString("createdBy", ""),
                isDeleted = isDeleted || r.optBoolean("isDeleted", r.optInt("is_deleted", 0) == 1),
                version = r.optInt("version", 1),
                syncStatus = SyncEntityStatus.SYNCED,
                updatedAt = now
            )
        )
    }

    private suspend fun upsertGodownAdjustmentFromHostJson(
        firmId: String,
        localCompanyId: Int,
        a: JSONObject,
        now: Long
    ) {
        val id = a.optString("id").ifBlank { return }
        val srvItemId = a.optString("itemId", a.optString("item_id", ""))
        val localItem = srvItemId.takeIf { it.isNotBlank() }?.let { dao.getStockItemByServerId(firmId, it) }
        godownDao.upsertAdjustment(
            StockAdjustmentRecordEntity(
                id = id,
                firmId = firmId,
                companyId = localCompanyId,
                itemId = localItem?.id ?: 0L,
                serverItemId = srvItemId,
                godownId = a.optString("godownId", a.optString("godown_id", "")),
                adjustmentType = a.optString("adjustmentType", a.optString("adjustment_type", "INCREASE")),
                quantity = a.optDouble("quantity", 0.0),
                unitCost = a.optDouble("unitCost", a.optDouble("unit_cost", 0.0)),
                reason = a.optString("reason", ""),
                remarks = a.optString("remarks", ""),
                batchNumber = a.optString("batchNumber", a.optString("batch_number", "")),
                adjustmentDate = a.optString("adjustmentDate", a.optString("adjustment_date", "")),
                createdBy = a.optString("createdBy", a.optString("created_by", "")),
                isDeleted = a.optInt("is_deleted", 0) == 1,
                version = a.optInt("version", 1),
                syncStatus = SyncEntityStatus.SYNCED,
                updatedAt = now
            )
        )
    }

    private suspend fun upsertReconciliationFromHostJson(
        firmId: String,
        localCompanyId: Int,
        r: JSONObject,
        now: Long,
        isDeleted: Boolean = false
    ) {
        val id = r.optString("id").ifBlank { return }
        godownDao.upsertReconciliation(
            StockReconciliationEntity(
                id = id,
                firmId = firmId,
                companyId = localCompanyId,
                godownId = r.optString("godownId", r.optString("godown_id", "")),
                reconciliationNumber = r.optString("reconciliationNumber", r.optString("reconciliation_number", "REC-0001")),
                reconciliationDate = r.optString("reconciliationDate", r.optString("reconciliation_date", "")),
                status = r.optString("status", "POSTED"),
                itemsJson = r.optString("itemsJson", r.optString("items_json", "[]")),
                totalVarianceQty = r.optDouble("totalVarianceQty", r.optDouble("total_variance_qty", 0.0)),
                totalVarianceValue = r.optDouble("totalVarianceValue", r.optDouble("total_variance_value", 0.0)),
                remarks = r.optString("remarks", ""),
                createdBy = r.optString("createdBy", r.optString("created_by", "")),
                isDeleted = isDeleted || r.optBoolean("isDeleted", r.optInt("is_deleted", 0) == 1),
                version = r.optInt("version", 1),
                syncStatus = SyncEntityStatus.SYNCED,
                updatedAt = now
            )
        )
    }

    private fun resolvePreBillingVoucherType(pb: JSONObject): String {
        val raw = pb.optString("doc_type", pb.optString("docType", "ESTIMATE")).uppercase()
        return when (raw) {
            "PROFORMA_INVOICE" -> VoucherType.PROFORMA_INVOICE
            "SALE_ORDER" -> VoucherType.SALE_ORDER
            "DELIVERY_CHALLAN" -> VoucherType.DELIVERY_CHALLAN
            "PURCHASE_ORDER" -> VoucherType.PURCHASE_ORDER
            else -> VoucherType.ESTIMATE
        }
    }

    private suspend fun upsertFirmProfileFromHostJson(firmId: String, localCompanyId: Int, f: JSONObject, now: Long) {
        val existingFirm = dao.getFirmById(firmId) ?: return
        val gstinStr = f.optString("gstin", "").trim().ifBlank { existingFirm.gstin }
        val stateStr = f.optString("state", "").trim().ifBlank { existingFirm.state }
        val emailStr = f.optString("email", "").trim()
        val panStr = f.optString("pan", "").trim().ifBlank { existingFirm.pan }
        val cityStr = f.optString("city", "").trim()
        val pincodeStr = f.optString("pincode", "").trim()
        val bizTypeStr = f.optString("businessType", f.optString("business_type", "")).trim()
        val bizCatStr = f.optString("businessCategory", f.optString("business_category", "")).trim()
        val addrStr = f.optString("address", f.optString("fullAddress", "")).trim().ifBlank { existingFirm.address }
        val phoneStr = f.optString("phone", "").trim().ifBlank { existingFirm.phone }
        dao.upsertFirms(
            listOf(
                existingFirm.copy(
                    name = f.optString("name", existingFirm.name).trim().ifBlank { existingFirm.name },
                    gstin = gstinStr,
                    phone = phoneStr,
                    state = stateStr,
                    address = addrStr,
                    pan = panStr,
                    stateCode = f.optString("state_code", f.optString("stateCode", "")).trim()
                        .ifBlank { WindowsInvoiceMathEngine.extractStateCode(gstinStr) ?: existingFirm.stateCode },
                    financialYearStart = f.optString("financial_year_start", existingFirm.financialYearStart),
                    updatedAt = now
                )
            )
        )
        if (emailStr.isNotBlank() || panStr.isNotBlank() || cityStr.isNotBlank() ||
            pincodeStr.isNotBlank() || bizTypeStr.isNotBlank() || bizCatStr.isNotBlank()
        ) {
            val curSettings = dao.getFirmSettings(firmId) ?: FirmSettingsEntity(firmKey = firmId, companyId = localCompanyId)
            val exObj = runCatching {
                if (curSettings.extraSettingsJson.startsWith("{")) JSONObject(curSettings.extraSettingsJson) else JSONObject()
            }.getOrElse { JSONObject() }
            var changed = false
            fun putIfChanged(key: String, value: String) {
                if (value.isNotBlank() && exObj.optString(key) != value) {
                    exObj.put(key, value)
                    changed = true
                }
            }
            putIfChanged("firmEmail", emailStr)
            putIfChanged("firmPan", panStr)
            putIfChanged("firmCity", cityStr)
            putIfChanged("firmPincode", pincodeStr)
            putIfChanged("firmBusinessType", bizTypeStr)
            putIfChanged("firmBusinessCategory", bizCatStr)
            if (changed) {
                dao.upsertFirmSettings(curSettings.copy(extraSettingsJson = exObj.toString(), updatedAt = now))
            }
        }
    }

    internal suspend fun upsertFirmSettingsFromHostJson(firmId: String, localCompanyId: Int, s: JSONObject, now: Long) {
        val existing = dao.getFirmSettings(firmId) ?: FirmSettingsEntity(firmKey = firmId, companyId = localCompanyId)
        val stopNeg = when {
            s.has("stopSaleOnNegativeStock") -> s.optBoolean("stopSaleOnNegativeStock", existing.stopSaleOnNegativeStock)
            s.has("stopSaleOnNegStock") -> s.optBoolean("stopSaleOnNegStock", existing.stopSaleOnNegativeStock)
            else -> existing.stopSaleOnNegativeStock
        }
        val incomingDocConfigsObj = s.optJSONObject("docConfigs")
        val mergedDocConfigsJson = if (incomingDocConfigsObj != null) {
            incomingDocConfigsObj.toString()
        } else {
            s.optString("docConfigsJson", existing.docConfigsJson).ifBlank { existing.docConfigsJson }
        }
        val extraObj = try {
            if (existing.extraSettingsJson.startsWith("{")) JSONObject(existing.extraSettingsJson) else JSONObject()
        } catch (_: Exception) {
            JSONObject()
        }
        if (s.has("stockValuationMethod")) extraObj.put("stockValuationMethod", s.optString("stockValuationMethod", "FIFO"))
        fun mergeSubSetting(subKey: String, prefsKey: String?, incoming: JSONObject?): JSONObject? {
            if (incoming == null) return extraObj.optJSONObject(subKey)
            val isExplicitClear = incoming.optBoolean("_cleared", false)
            if (isExplicitClear) {
                extraObj.remove(subKey)
                if (!prefsKey.isNullOrBlank()) {
                    com.example.ui.screens.settings.SettingsPrefsStore.saveJson(appContext, prefsKey, JSONObject(), firmId)
                }
                return null
            }
            val curLocal = if (!prefsKey.isNullOrBlank()) {
                com.example.ui.screens.settings.SettingsPrefsStore.loadJson(appContext, prefsKey, firmId)
            } else JSONObject()
            val curExtraSub = extraObj.optJSONObject(subKey) ?: JSONObject()
            if (incoming.length() == 0) {
                // Missing/empty server sub-object must NEVER overwrite existing populated local or Room settings
                val preserved = JSONObject()
                curExtraSub.keys().forEach { k -> preserved.put(k, curExtraSub.get(k)) }
                curLocal.keys().forEach { k -> if (!preserved.has(k)) preserved.put(k, curLocal.get(k)) }
                if (preserved.length() > 0) {
                    extraObj.put(subKey, preserved)
                    if (!prefsKey.isNullOrBlank() && curLocal.length() == 0) {
                        com.example.ui.screens.settings.SettingsPrefsStore.saveJson(appContext, prefsKey, preserved, firmId)
                    }
                }
                return if (preserved.length() > 0) preserved else null
            }
            val merged = JSONObject()
            curLocal.keys().forEach { k -> merged.put(k, curLocal.get(k)) }
            curExtraSub.keys().forEach { k -> merged.put(k, curExtraSub.get(k)) }
            incoming.keys().forEach { k ->
                if (k != "_cleared") merged.put(k, incoming.get(k))
            }
            extraObj.put(subKey, merged)
            if (!prefsKey.isNullOrBlank()) {
                com.example.ui.screens.settings.SettingsPrefsStore.saveJson(appContext, prefsKey, merged, firmId)
            }
            return merged
        }

        mergeSubSetting("printSettings", "print_settings", s.optJSONObject("printSettings"))
        val mergedTaxObj = mergeSubSetting("taxSettings", "general_taxes_settings", s.optJSONObject("taxSettings"))
        mergedTaxObj?.optJSONArray("masterTaxRatesFull")?.let { fullArr ->
            val ratePayload = JSONObject().put("rates", fullArr.toString())
            com.example.ui.screens.settings.SettingsPrefsStore.saveJson(
                appContext,
                "master_tax_rates",
                ratePayload,
                firmId
            )
        }
        mergeSubSetting("transactionSettings", "transaction_settings", s.optJSONObject("transactionSettings"))
        val mergedAccObj = mergeSubSetting("accountingSettings", "accounting_settings", s.optJSONObject("accountingSettings"))
        mergeSubSetting("cashAccountSettings", null, s.optJSONObject("cashAccountSettings"))
        mergeSubSetting("partySettings", "party_settings", s.optJSONObject("partySettings"))
        mergeSubSetting("txnMessages", "transaction_messages_settings", s.optJSONObject("txnMessages"))
        mergeSubSetting("serviceReminders", "service_reminders_settings", s.optJSONObject("serviceReminders"))
        s.optJSONArray("itemGroups")?.let {
            if (it.length() > 0 || !extraObj.has("itemGroups")) extraObj.put("itemGroups", it)
        }
        mergeSubSetting("itemSettings", "item_settings", s.optJSONObject("itemSettings"))

        val taxObj = mergedTaxObj ?: extraObj.optJSONObject("taxSettings")
        val resolvedPosDet = when {
            s.has("enablePosDetermination") -> s.optBoolean("enablePosDetermination", existing.enablePosDetermination)
            taxObj != null && taxObj.has("autoInterIntraState") -> taxObj.optBoolean("autoInterIntraState", existing.enablePosDetermination)
            else -> existing.enablePosDetermination
        }
        val accObj = mergedAccObj ?: extraObj.optJSONObject("accountingSettings")
        val resolvedDoubleEntry = when {
            s.has("enableDoubleEntryPosting") -> s.optBoolean("enableDoubleEntryPosting", existing.enableDoubleEntryPosting)
            accObj != null && accObj.has("strictDoubleEntry") -> accObj.optBoolean("strictDoubleEntry", existing.enableDoubleEntryPosting)
            else -> existing.enableDoubleEntryPosting
        }

        val updated = existing.copy(
            companyId = localCompanyId,
            enableGstBilling = s.optBoolean("enableGstBilling", existing.enableGstBilling),
            compositionScheme = s.optBoolean("compositionScheme", existing.compositionScheme),
            enablePosDetermination = resolvedPosDet,
            enableDoubleEntryPosting = resolvedDoubleEntry,
            stopSaleOnNegativeStock = stopNeg,
            partyGstinMandatory = s.optBoolean("partyGstinMandatory", existing.partyGstinMandatory),
            taxInclusiveDefault = s.optBoolean("defaultTaxInclusive", s.optBoolean("taxInclusiveDefault", existing.taxInclusiveDefault)),
            roundOffEnabled = s.optBoolean("enableAutoRoundOff", s.optBoolean("roundOffEnabled", existing.roundOffEnabled)),
            roundOffMethod = com.example.domain.SettingsRegistry.normalizeRoundOffMethod(
                s.optString("roundOffMethod", existing.roundOffMethod).ifBlank { existing.roundOffMethod }
            ),
            roundOffStep = s.optInt("roundOffStep", existing.roundOffStep).coerceAtLeast(1),
            cashCeilingEnforced = s.optBoolean("cashCeilingEnforced", s.optBoolean("enableCashCeilingAlert", existing.cashCeilingEnforced)),
            cashCeilingLimit = s.optDouble("cashCeilingLimit", existing.cashCeilingLimit),
            fyLocked = s.optBoolean("fyLocked", s.optBoolean("enableFyLock", existing.fyLocked)),
            fyLockDate = s.optString("fyLockDate", existing.fyLockDate),
            financialYearLabel = s.optString("financialYearLabel", existing.financialYearLabel).ifBlank { existing.financialYearLabel },
            userManagementEnabled = s.optBoolean("userManagementEnabled", existing.userManagementEnabled),
            userFilterEnabled = if (s.optBoolean("userManagementEnabled", existing.userManagementEnabled)) {
                s.optBoolean("userFilterEnabled", existing.userFilterEnabled)
            } else {
                false
            },
            salePrefix = s.optString("salePrefix", existing.salePrefix).ifBlank { existing.salePrefix },
            purchasePrefix = s.optString("purchasePrefix", existing.purchasePrefix).ifBlank { existing.purchasePrefix },
            creditNotePrefix = s.optString("creditNotePrefix", existing.creditNotePrefix).ifBlank { existing.creditNotePrefix },
            debitNotePrefix = s.optString("debitNotePrefix", existing.debitNotePrefix).ifBlank { existing.debitNotePrefix },
            paymentInPrefix = s.optString("paymentInPrefix", existing.paymentInPrefix).ifBlank { existing.paymentInPrefix },
            paymentOutPrefix = s.optString("paymentOutPrefix", existing.paymentOutPrefix).ifBlank { existing.paymentOutPrefix },
            estimatePrefix = s.optString("estimatePrefix", existing.estimatePrefix).ifBlank { existing.estimatePrefix },
            proformaPrefix = s.optString("proformaPrefix", existing.proformaPrefix).ifBlank { existing.proformaPrefix },
            saleOrderPrefix = s.optString("saleOrderPrefix", existing.saleOrderPrefix).ifBlank { existing.saleOrderPrefix },
            deliveryChallanPrefix = s.optString("deliveryChallanPrefix", existing.deliveryChallanPrefix).ifBlank { existing.deliveryChallanPrefix },
            purchaseOrderPrefix = s.optString("purchaseOrderPrefix", existing.purchaseOrderPrefix).ifBlank { existing.purchaseOrderPrefix },
            docConfigsJson = mergedDocConfigsJson,
            extraSettingsJson = extraObj.toString(),
            syncStatus = SyncEntityStatus.SYNCED,
            updatedAt = now
        )
        dao.upsertFirmSettings(updated)
    }

    private suspend fun upsertPreBillingFromHostJson(
        firmId: String,
        localCompanyId: Int,
        voucherType: String,
        pb: JSONObject,
        now: Long,
        isDeleted: Boolean = false
    ) {
        val adapted = JSONObject(pb.toString())
        if (!adapted.has("docNumber")) adapted.put("docNumber", pb.optString("doc_no", pb.optString("docNo", "")))
        if (!adapted.has("date")) adapted.put("date", pb.optString("doc_date", pb.optString("docDate", "")))
        if (!adapted.has("partyName")) adapted.put("partyName", pb.optString("party_name", "Party"))
        if (!adapted.has("grandTotal")) adapted.put("grandTotal", pb.optDouble("grand_total", pb.optDouble("grandTotal", 0.0)))
        if (!adapted.has("taxableValue")) adapted.put("taxableValue", pb.optDouble("taxable_amount", 0.0))
        if (!adapted.has("items") && pb.has("items_json")) {
            try {
                adapted.put("items", JSONArray(pb.optString("items_json", "[]")))
            } catch (_: Exception) {}
        }
        upsertVoucherFromHostJson(firmId, localCompanyId, voucherType, adapted, now, isDeleted)
    }

    private fun JSONObject.optClean(vararg keys: String): String {
        for (k in keys) {
            if (!has(k) || isNull(k)) continue
            val v = optString(k, "").trim()
            if (v.isNotEmpty() && !v.equals("null", ignoreCase = true)) return v
        }
        return ""
    }

    private suspend fun upsertStockMovementFromHostJson(
        firmId: String,
        localCompanyId: Int,
        sm: JSONObject,
        now: Long,
        isDeleted: Boolean = false
    ) {
        val serverId = sm.optClean("id").ifBlank { return }
        val srvItemId = sm.optClean("item_id", "itemId").ifBlank { null }
        val itemName = sm.optClean("item_name", "itemName").ifBlank { "Item" }
        val localItem = srvItemId?.let { dao.getStockItemByServerId(firmId, it) }
            ?: dao.getStockItemByName(localCompanyId, itemName)
        val rawMovType = sm.optClean("movement_type", "movementType").ifBlank { "IN" }.uppercase()
        val movDir = if (rawMovType.contains("OUT")) "OUT" else "IN"
        val detailsObj = try {
            val rawDet = sm.optString("details_json", "")
            if (rawDet.trim().startsWith("{")) JSONObject(rawDet) else null
        } catch (_: Exception) { null }
        val cleanDocType = sm.optClean("source_document_type").ifBlank { "ADJUSTMENT" }
        val reason = sm.optClean("reason").ifBlank { detailsObj?.optClean("reason") ?: "" }.ifBlank {
            cleanDocType
        }
        val isoDate = DateAndSeriesUtils.toIsoDate(sm.optClean("date"))
        val rawSourceDocId = sm.optClean("source_document_id", "sourceDocumentId")
        val strippedSourceDocId = com.example.util.ItemDisplaySanitizer.stripUuidPrefix(rawSourceDocId)
        val matchedVoucher = if (rawSourceDocId.isNotBlank()) {
            dao.getVoucherByServerId(firmId, rawSourceDocId)
                ?: (if (strippedSourceDocId != rawSourceDocId) dao.getVoucherByServerId(firmId, strippedSourceDocId) else null)
        } else null
        val existing = dao.getStockMovementByServerId(firmId, serverId)
            ?: if (matchedVoucher != null && (localItem?.id ?: 0L) > 0L) {
                dao.findUnlinkedLocalStockMovement(localCompanyId, matchedVoucher.id, localItem!!.id)
            } else null

        val explicitDocNo = sm.optClean(
            "source_doc_number",
            "doc_no",
            "docNo",
            "voucher_number",
            "voucherNo",
            "bill_no",
            "billNo",
            "bill_number",
            "billNumber",
            "invoice_no",
            "invoiceNo",
            "invoice_number",
            "invoiceNumber",
            "ref_no",
            "refNo"
        ).ifBlank {
            detailsObj?.optClean(
                "source_doc_number",
                "doc_no",
                "docNo",
                "voucher_number",
                "voucherNo",
                "bill_no",
                "billNo",
                "bill_number",
                "billNumber",
                "invoice_no",
                "invoiceNo",
                "invoice_number",
                "invoiceNumber",
                "ref_no",
                "refNo"
            ).orEmpty()
        }
        val cleanSourceDoc = explicitDocNo
            .ifBlank { matchedVoucher?.let { DateAndSeriesUtils.resolveDisplayDocNo(it) }.orEmpty() }
            .ifBlank { com.example.util.ItemDisplaySanitizer.extractDocNumberFromText(reason).orEmpty() }
            .ifBlank { rawSourceDocId }

        val entity = StockMovementEntity(
            id = existing?.id ?: 0L,
            companyId = localCompanyId,
            firmId = firmId,
            itemId = localItem?.id ?: existing?.itemId ?: 0L,
            serverItemId = srvItemId,
            itemName = localItem?.name ?: itemName,
            movementType = movDir,
            quantity = abs(sm.optDouble("quantity", 0.0)),
            unitRate = sm.optDouble("unit_rate", sm.optDouble("unitRate", 0.0)),
            sourceDocumentType = cleanDocType,
            sourceDocumentId = matchedVoucher?.id ?: existing?.sourceDocumentId ?: 0L,
            sourceDocNumber = cleanSourceDoc,
            batchNumber = sm.optClean("batch_number"),
            balanceAfter = sm.optDouble("balance_after", sm.optDouble("newStock", 0.0)),
            remarks = reason,
            createdAt = existing?.createdAt ?: now,
            serverId = serverId,
            syncStatus = SyncEntityStatus.SYNCED,
            isoDate = isoDate,
            isDeleted = isDeleted
        )
        if (existing != null) dao.updateStockMovement(entity) else dao.insertStockMovement(entity)
        if (localItem != null && sm.has("newStock")) {
            val ns = sm.optDouble("newStock", localItem.stockQuantity)
            dao.updateStockItem(localItem.copy(stockQuantity = ns, quantity = kotlin.math.round(ns).toInt(), syncStatus = SyncEntityStatus.SYNCED, lastSyncedAt = now))
        }
    }

    private suspend fun upsertEWayBillFromHostJson(
        firmId: String,
        localCompanyId: Int,
        e: JSONObject,
        now: Long,
        isDeleted: Boolean = false
    ) {
        val serverId = e.optString("id").ifBlank { return }
        val partyName = e.optString("party_name", e.optString("partyName", "Customer"))
        val srvPartyId = e.optString("party_id", e.optString("partyId", "")).ifBlank { null }
        val localParty = srvPartyId?.let { dao.getPartyByServerId(firmId, it) }
            ?: dao.getPartyByName(localCompanyId, partyName)
        val existing = dao.getEWayBillByServerId(firmId, serverId)
        val entity = EWayBillEntity(
            id = existing?.id ?: 0L,
            companyId = localCompanyId,
            firmId = firmId,
            serverId = serverId,
            ewayBillNo = e.optString("eway_bill_no", e.optString("ewayBillNo", existing?.ewayBillNo ?: "")),
            ewayBillDate = e.optString("eway_bill_date", e.optString("ewayBillDate", "")),
            validUntil = e.optString("valid_until", e.optString("validUntil", "")),
            docType = e.optString("doc_type", e.optString("docType", "INV")),
            docNo = e.optString("doc_no", e.optString("docNo", "")),
            docDate = DateAndSeriesUtils.toIsoDate(e.optString("doc_date", e.optString("docDate", ""))),
            partyId = localParty?.id ?: existing?.partyId ?: 0L,
            partyName = partyName,
            partyGstin = e.optString("party_gstin", e.optString("partyGstin", "URP")),
            fromPincode = e.optString("from_pincode", e.optString("fromPincode", "")),
            toPincode = e.optString("to_pincode", e.optString("toPincode", "")),
            placeOfDelivery = e.optString("place_of_delivery", e.optString("placeOfDelivery", "")),
            transportMode = when (e.optString("transport_mode", e.optString("transportMode", "1"))) {
                "2", "Rail" -> "Rail"
                "3", "Air" -> "Air"
                "4", "Ship" -> "Ship"
                else -> "Road"
            },
            vehicleNo = e.optString("vehicle_no", e.optString("vehicleNo", "")),
            transporterId = e.optString("transporter_id", e.optString("transporterId", "")),
            transporterName = e.optString("transporter_name", e.optString("transporterName", "")),
            distanceKm = e.optDouble("approx_distance_km", e.optDouble("distanceKm", 0.0)).toInt(),
            taxableValue = e.optDouble("taxable_value", e.optDouble("taxableValue", 0.0)),
            cgstValue = e.optDouble("cgst_value", e.optDouble("cgstValue", 0.0)),
            sgstValue = e.optDouble("sgst_value", e.optDouble("sgstValue", 0.0)),
            igstValue = e.optDouble("igst_value", e.optDouble("igstValue", 0.0)),
            totalValue = e.optDouble("total_value", e.optDouble("totalValue", 0.0)),
            status = if (isDeleted) "CANCELLED" else e.optString("status", "DRAFT").uppercase(),
            sourceVoucherId = existing?.sourceVoucherId ?: 0L,
            version = e.optInt("version", 1),
            syncStatus = SyncEntityStatus.SYNCED,
            isDeleted = isDeleted,
            updatedAt = now
        )
        if (existing != null) dao.updateEWayBill(entity) else dao.insertEWayBill(entity)
    }

    private suspend fun upsertStaffFromHostJson(
        firmId: String,
        localCompanyId: Int,
        u: JSONObject,
        now: Long,
        isDeleted: Boolean = false
    ) {
        val serverId = u.optString("id").ifBlank { return }
        val existing = dao.getStaffByServerId(firmId, serverId)
        val permsStr = when (val rawP = u.opt("permissions")) {
            is JSONObject -> rawP.toString()
            is String -> if (rawP.trim().startsWith("{")) rawP else "{}"
            else -> existing?.permissionsJson ?: "{}"
        }
        val entity = StaffMemberEntity(
            id = existing?.id ?: 0L,
            companyId = localCompanyId,
            firmId = firmId,
            serverId = serverId,
            name = u.optString("name", existing?.name ?: "Staff"),
            phone = u.optString("phone", existing?.phone ?: ""),
            email = u.optString("email", existing?.email ?: ""),
            role = u.optString("role", existing?.role ?: "BILLER").uppercase(),
            status = if (isDeleted) "INACTIVE" else u.optString("status", existing?.status ?: "ACTIVE").uppercase(),
            permissionsJson = permsStr,
            syncStatus = SyncEntityStatus.SYNCED,
            isDeleted = isDeleted,
            updatedAt = now
        )
        if (existing != null) dao.updateStaffMember(entity) else dao.insertStaffMember(entity)
    }

    private suspend fun upsertSerialFromHostJson(
        firmId: String,
        localCompanyId: Int,
        s: JSONObject,
        now: Long,
        isDeleted: Boolean = false
    ) {
        val serverId = s.optString("id").ifBlank { return }
        val srvItemId = s.optString("item_id", s.optString("itemId", "")).ifBlank { null }
        val itemName = s.optString("item_name", s.optString("itemName", "Item"))
        val localItem = srvItemId?.let { dao.getStockItemByServerId(firmId, it) }
            ?: dao.getStockItemByName(localCompanyId, itemName)
        val existing = dao.getSerialRecordByServerId(firmId, serverId)
        val entity = SerialImeiEntity(
            id = existing?.id ?: 0L,
            companyId = localCompanyId,
            firmId = firmId,
            serverId = serverId,
            itemId = localItem?.id ?: existing?.itemId ?: 0L,
            serverItemId = srvItemId,
            itemName = localItem?.name ?: itemName,
            serialNumber = s.optString("serial_number", s.optString("serialNumber", existing?.serialNumber ?: "")),
            imei1 = s.optString("imei_1", s.optString("imei1", "")),
            imei2 = s.optString("imei_2", s.optString("imei2", "")),
            status = s.optString("status", existing?.status ?: "IN_STOCK").uppercase(),
            purchaseBillNo = s.optString("purchase_bill_number", s.optString("purchaseBillNumber", "")),
            supplierName = s.optString("supplier_name", s.optString("supplierName", "")),
            saleInvoiceNo = s.optString("sale_invoice_number", s.optString("saleInvoiceNumber", "")),
            customerName = s.optString("customer_name", s.optString("customerName", "")),
            warrantyMonths = s.optInt("warranty_period_months", s.optInt("warrantyPeriodMonths", 12)),
            warrantyExpiryDate = s.optString("warranty_expiry_date", s.optString("warrantyExpiryDate", "")),
            notes = s.optString("notes", ""),
            version = s.optInt("version", 1),
            syncStatus = SyncEntityStatus.SYNCED,
            isDeleted = isDeleted,
            updatedAt = now
        )
        if (existing != null) dao.updateSerialRecord(entity) else dao.insertSerialRecord(entity)
    }

    private suspend fun upsertLoyaltyFromHostJson(
        firmId: String,
        localCompanyId: Int,
        l: JSONObject,
        now: Long,
        isDeleted: Boolean = false
    ) {
        val serverId = l.optString("id").ifBlank { return }
        val partyName = l.optString("party_name", l.optString("partyName", "Customer"))
        val srvPartyId = l.optString("party_id", l.optString("partyId", "")).ifBlank { null }
        val localParty = srvPartyId?.let { dao.getPartyByServerId(firmId, it) }
            ?: dao.getPartyByName(localCompanyId, partyName)
        val existing = dao.getLoyaltyTransactionByServerId(firmId, serverId)
        val entity = LoyaltyTransactionEntity(
            id = existing?.id ?: 0L,
            companyId = localCompanyId,
            firmId = firmId,
            serverId = serverId,
            partyId = localParty?.id ?: existing?.partyId ?: 0L,
            partyName = partyName,
            invoiceNo = l.optString("invoice_no", l.optString("invoiceNo", "")),
            type = l.optString("type", existing?.type ?: "EARN").uppercase(),
            points = l.optDouble("points", 0.0),
            monetaryValue = l.optDouble("monetary_value", l.optDouble("monetaryValue", 0.0)),
            balanceAfter = l.optDouble("new_balance", l.optDouble("newBalance", 0.0)),
            isoDate = DateAndSeriesUtils.toIsoDate(l.optString("date", "")),
            notes = l.optString("notes", ""),
            version = l.optInt("version", 1),
            syncStatus = SyncEntityStatus.SYNCED,
            isDeleted = isDeleted,
            updatedAt = now
        )
        if (existing != null) dao.updateLoyaltyTransaction(entity) else dao.insertLoyaltyTransaction(entity)
    }

    private suspend fun upsertContraFromHostJson(
        firmId: String,
        localCompanyId: Int,
        c: JSONObject,
        now: Long,
        isDeleted: Boolean = false
    ) {
        val serverId = c.optString("id").ifBlank { return }
        val existing = dao.getContraVoucherByServerId(firmId, serverId)
        val entity = ContraVoucherEntity(
            id = existing?.id ?: 0L,
            companyId = localCompanyId,
            firmId = firmId,
            serverId = serverId,
            localTempRef = c.optString("local_temp_ref", existing?.localTempRef ?: "").ifBlank { null },
            voucherNo = c.optString("voucher_no", c.optString("voucherNo", existing?.voucherNo ?: serverId)),
            isoDate = DateAndSeriesUtils.toIsoDate(c.optString("date", existing?.isoDate ?: "")),
            fromAccount = c.optString("from_account", c.optString("fromAccount", existing?.fromAccount ?: "Cash Account")),
            toAccount = c.optString("to_account", c.optString("toAccount", existing?.toAccount ?: "Bank Account")),
            amount = c.optDouble("amount", existing?.amount ?: 0.0),
            narration = c.optString("narration", existing?.narration ?: ""),
            version = c.optInt("version", 1),
            syncStatus = SyncEntityStatus.SYNCED,
            isDeleted = isDeleted || c.optInt("is_deleted", 0) != 0,
            updatedAt = now
        )
        if (existing != null) dao.updateContraVoucher(entity) else dao.insertContraVoucher(entity)
    }

    private suspend fun upsertManualJournalFromHostJson(
        firmId: String,
        localCompanyId: Int,
        mj: JSONObject,
        now: Long,
        isDeleted: Boolean = false
    ) {
        val serverId = mj.optString("id").ifBlank { return }
        val existing = dao.getManualJournalByServerId(firmId, serverId)
        val rawLines = when (val l = mj.opt("lines_json") ?: mj.opt("lines")) {
            is JSONArray -> l.toString()
            is String -> if (l.trim().startsWith("[")) l else "[]"
            else -> existing?.linesJson ?: "[]"
        }
        val entity = ManualJournalEntity(
            id = existing?.id ?: 0L,
            companyId = localCompanyId,
            firmId = firmId,
            serverId = serverId,
            localTempRef = mj.optString("local_temp_ref", existing?.localTempRef ?: "").ifBlank { null },
            voucherNo = mj.optString("voucher_no", mj.optString("voucherNo", existing?.voucherNo ?: serverId)),
            isoDate = DateAndSeriesUtils.toIsoDate(mj.optString("date", existing?.isoDate ?: "")),
            narration = mj.optString("narration", existing?.narration ?: ""),
            linesJson = rawLines,
            totalDebit = mj.optDouble("total_debit", mj.optDouble("totalDebit", existing?.totalDebit ?: 0.0)),
            totalCredit = mj.optDouble("total_credit", mj.optDouble("totalCredit", existing?.totalCredit ?: 0.0)),
            version = mj.optInt("version", 1),
            syncStatus = SyncEntityStatus.SYNCED,
            isDeleted = isDeleted || mj.optInt("is_deleted", 0) != 0,
            updatedAt = now
        )
        if (existing != null) dao.updateManualJournal(entity) else dao.insertManualJournal(entity)
    }

    private suspend fun upsertExpenseFromHostJson(
        firmId: String,
        localCompanyId: Int,
        e: JSONObject,
        now: Long,
        isDeleted: Boolean = false
    ) {
        val serverId = e.optString("id").ifBlank { return }
        val existing = dao.getExpenseByServerId(firmId, serverId)
        val entity = ExpenseEntity(
            id = existing?.id ?: 0L,
            companyId = localCompanyId,
            firmId = firmId,
            serverId = serverId,
            localTempRef = e.optString("local_temp_ref", existing?.localTempRef ?: "").ifBlank { null },
            voucherNo = e.optString("voucher_no", e.optString("voucherNo", existing?.voucherNo ?: serverId)),
            isoDate = DateAndSeriesUtils.toIsoDate(e.optString("date", existing?.isoDate ?: "")),
            category = e.optString("category", existing?.category ?: "General Expense"),
            partyName = e.optString("party_name", e.optString("partyName", existing?.partyName ?: "")),
            amount = e.optDouble("amount", existing?.amount ?: 0.0),
            gstRate = e.optDouble("gst_rate", e.optDouble("gstRate", existing?.gstRate ?: 0.0)),
            gstAmount = e.optDouble("gst_amount", e.optDouble("gstAmount", existing?.gstAmount ?: 0.0)),
            paymentMode = e.optString("payment_mode", e.optString("paymentMode", existing?.paymentMode ?: "CASH")).uppercase(),
            bankAccountId = e.optString("bank_account_id", e.optString("bankAccountId", existing?.bankAccountId ?: "")),
            notes = e.optString("notes", existing?.notes ?: ""),
            version = e.optInt("version", 1),
            syncStatus = SyncEntityStatus.SYNCED,
            isDeleted = isDeleted || e.optInt("is_deleted", 0) != 0,
            updatedAt = now
        )
        if (existing != null) dao.updateExpense(entity) else dao.insertExpense(entity)
    }

    private suspend fun upsertIncomeFromHostJson(
        firmId: String,
        localCompanyId: Int,
        inc: JSONObject,
        now: Long,
        isDeleted: Boolean = false
    ) {
        val serverId = inc.optString("id").ifBlank { return }
        val existing = dao.getIncomeByServerId(firmId, serverId)
        val entity = IncomeEntity(
            id = existing?.id ?: 0L,
            companyId = localCompanyId,
            firmId = firmId,
            serverId = serverId,
            localTempRef = inc.optString("local_temp_ref", existing?.localTempRef ?: "").ifBlank { null },
            voucherNo = inc.optString("voucher_no", inc.optString("voucherNo", existing?.voucherNo ?: serverId)),
            isoDate = DateAndSeriesUtils.toIsoDate(inc.optString("date", existing?.isoDate ?: "")),
            category = inc.optString("category", existing?.category ?: "Other Income"),
            partyName = inc.optString("party_name", inc.optString("partyName", existing?.partyName ?: "")),
            amount = inc.optDouble("amount", existing?.amount ?: 0.0),
            gstRate = inc.optDouble("gst_rate", inc.optDouble("gstRate", existing?.gstRate ?: 0.0)),
            gstAmount = inc.optDouble("gst_amount", inc.optDouble("gstAmount", existing?.gstAmount ?: 0.0)),
            paymentMode = inc.optString("payment_mode", inc.optString("paymentMode", existing?.paymentMode ?: "CASH")).uppercase(),
            bankAccountId = inc.optString("bank_account_id", inc.optString("bankAccountId", existing?.bankAccountId ?: "")),
            notes = inc.optString("notes", existing?.notes ?: ""),
            version = inc.optInt("version", 1),
            syncStatus = SyncEntityStatus.SYNCED,
            isDeleted = isDeleted || inc.optInt("is_deleted", 0) != 0,
            updatedAt = now
        )
        if (existing != null) dao.updateIncome(entity) else dao.insertIncome(entity)
    }

    private suspend fun upsertBankAccountFromHostJson(
        firmId: String,
        localCompanyId: Int,
        b: JSONObject,
        now: Long,
        isDeleted: Boolean = false
    ) {
        val serverId = b.optString("id").ifBlank { return }
        val existing = dao.getBankAccountByServerId(firmId, serverId)
        val isDelFlag = isDeleted || b.optInt("is_deleted", 0) != 0
        val entity = BankAccountEntity(
            id = existing?.id ?: 0L,
            companyId = localCompanyId,
            firmId = firmId,
            serverId = serverId,
            accountHolderName = b.optString("account_holder_name", b.optString("accountHolderName", existing?.accountHolderName ?: "")),
            bankName = b.optString("bank_name", b.optString("bankName", existing?.bankName ?: "")),
            accountType = b.optString("account_type", b.optString("accountType", existing?.accountType ?: "Current Account")),
            accountNumber = b.optString("account_number", b.optString("accountNumber", existing?.accountNumber ?: "")),
            ifscCode = b.optString("ifsc_code", b.optString("ifscCode", existing?.ifscCode ?: "")),
            branchName = b.optString("branch_name", b.optString("branchName", existing?.branchName ?: "")),
            openingBalance = b.optDouble("opening_balance", b.optDouble("openingBalance", existing?.openingBalance ?: 0.0)),
            asOfDate = b.optString("as_of_date", b.optString("asOfDate", existing?.asOfDate ?: "")),
            upiId = b.optString("upi_id", b.optString("upiId", existing?.upiId ?: "")),
            isPrimary = b.optInt("is_primary", if (b.optBoolean("isPrimary", existing?.isPrimary ?: false)) 1 else 0) != 0,
            isActive = !isDelFlag && b.optInt("is_active", if (b.optBoolean("isActive", true)) 1 else 0) != 0,
            version = b.optInt("version", 1),
            syncStatus = SyncEntityStatus.SYNCED,
            isDeleted = isDelFlag,
            updatedAt = now
        )
        if (existing != null) dao.updateBankAccount(entity) else dao.insertBankAccount(entity)
    }

    private suspend fun upsertPartyGroupFromHostJson(firmId: String, localCompanyId: Int, g: JSONObject, now: Long) {
        val serverId = g.optString("id").trim().ifBlank { return }
        val cleanName = g.optString("name", "").trim().replace(Regex("\\s+"), " ")
        if (cleanName.isBlank()) return
        val normalized = g.optString("normalized_name", g.optString("normalizedName", cleanName.lowercase())).trim().lowercase()
        val isDeletedFlag = g.optInt("is_deleted", if (g.optBoolean("isDeleted", false)) 1 else 0) != 0
        val isActiveFlag = !isDeletedFlag && g.optInt("is_active", if (g.optBoolean("isActive", true)) 1 else 0) != 0
        val existing = dao.getPartyGroupByServerId(firmId, serverId)
            ?: dao.getPartyGroupByNormalizedName(localCompanyId, normalized)
        val oldName = existing?.name
        val entity = PartyGroupEntity(
            id = existing?.id ?: 0L,
            companyId = localCompanyId,
            firmId = firmId,
            serverId = serverId,
            name = cleanName,
            normalizedName = normalized,
            isActive = isActiveFlag,
            isDeleted = isDeletedFlag,
            version = g.optInt("version", (existing?.version ?: 0) + 1),
            syncStatus = SyncEntityStatus.SYNCED,
            updatedAt = now
        )
        if (existing != null) dao.updatePartyGroup(entity) else dao.insertPartyGroup(entity)
        if (!oldName.isNullOrBlank() && !oldName.equals(cleanName, ignoreCase = false) && !isDeletedFlag) {
            dao.renamePartyGroupInParties(localCompanyId, oldName, cleanName, serverId)
        }
    }

    private suspend fun upsertPartyFromHostJson(firmId: String, localCompanyId: Int, p: JSONObject, now: Long) {
        val serverId = p.optString("id").ifBlank { return }
        val name = p.optString("name", "Party").trim()
        val rawBal = p.optDouble("current_balance", p.optDouble("currentBalance", 0.0))
        val balTypeRaw = p.optString("balance_type", p.optString("balanceType", "")).uppercase()
        val partyType = when {
            abs(rawBal) < 0.009 -> PartyType.SETTLED
            balTypeRaw == "TO_PAY" || rawBal < 0 -> PartyType.PAYABLE
            else -> PartyType.RECEIVABLE
        }
        val gstinStr = p.optString("gstin", "")
        val stateStr = p.optString("state", "West Bengal").ifBlank { "West Bengal" }
        val stateCodeStr = p.optString("state_code", p.optString("stateCode", "")).ifBlank {
            WindowsInvoiceMathEngine.extractStateCode(gstinStr)
                ?: WindowsInvoiceMathEngine.extractStateCode(stateStr) ?: "19"
        }
        val billAddr = p.optString("billing_address", p.optString("billingAddress", "")).trim()
        val areaOnly = p.optString("area", p.optString("city", "")).trim()
        val rawGroupId = p.optString("party_group_id", p.optString("partyGroupId", "")).trim().ifBlank { null }
        val rawGroupName = p.optString("category", p.optString("partyGroup", p.optString("party_group", ""))).trim()
        val matchedGroup = rawGroupId?.let { dao.getPartyGroupByServerId(firmId, it) }
            ?: rawGroupName.takeIf { it.isNotBlank() }?.let { dao.getPartyGroupByNormalizedName(localCompanyId, it.lowercase()) }
        val resolvedGroupName = matchedGroup?.name ?: rawGroupName.ifBlank { "General" }
        val resolvedGroupId = rawGroupId ?: matchedGroup?.serverId
        val existing = dao.getPartyByServerId(firmId, serverId) ?: dao.getPartyByName(localCompanyId, name)
        val entity = PartyEntity(
            id = existing?.id ?: 0L,
            companyId = localCompanyId,
            name = name,
            area = areaOnly.ifBlank { existing?.area ?: "" },
            partyGroup = resolvedGroupName,
            partyGroupId = resolvedGroupId ?: existing?.partyGroupId,
            phone = p.optString("phone", ""),
            gstin = gstinStr,
            creditLimit = p.optDouble("credit_limit", p.optDouble("creditLimit", 0.0)),
            balance = abs(rawBal),
            type = partyType,
            lastBillLabel = "${billAddr.ifBlank { "Synced" }} • Host",
            subtitleNote = if (partyType == PartyType.SETTLED) "Settled" else "",
            subtitleStyle = if (partyType == PartyType.PAYABLE) TagStyle.DANGER else TagStyle.NORMAL,
            hasActiveDot = partyType == PartyType.RECEIVABLE,
            isVerified = partyType == PartyType.SETTLED,
            updatedAt = now,
            serverId = serverId,
            firmId = firmId,
            version = p.optInt("version", 1),
            syncStatus = SyncEntityStatus.SYNCED,
            isDeleted = false,
            lastSyncedAt = now,
            openingBalance = abs(p.optDouble("opening_balance", p.optDouble("openingBalance", existing?.openingBalance ?: 0.0))),
            openingBalanceType = p.optString("opening_balance_type", p.optString("openingBalanceType", existing?.openingBalanceType ?: "TO_RECEIVE")).uppercase(),
            pan = p.optString("pan", existing?.pan ?: ""),
            email = p.optString("email", existing?.email ?: ""),
            whatsappPhone = p.optString("whatsapp_phone", p.optString("whatsappPhone", existing?.whatsappPhone ?: "")),
            contactPerson = p.optString("contact_person", p.optString("contactPerson", existing?.contactPerson ?: "")),
            state = stateStr,
            stateCode = stateCodeStr,
            billingAddress = billAddr,
            shippingAddress = p.optString("shipping_address", p.optString("shippingAddress", existing?.shippingAddress ?: "")),
            creditPeriodDays = p.optInt("credit_period_days", p.optInt("creditPeriodDays", existing?.creditPeriodDays ?: 0)),
            partyRole = p.optString("type", existing?.partyRole ?: "CUSTOMER").uppercase(),
            isActive = p.optInt("is_active", if (p.optBoolean("isActive", true)) 1 else 0) != 0
        )
        if (existing != null) dao.updateParty(entity) else dao.insertParty(entity)
    }

    private suspend fun upsertItemFromHostJson(firmId: String, localCompanyId: Int, it: JSONObject, now: Long) {
        val serverId = it.optString("id").ifBlank { return }
        val name = it.optString("name", "Item").trim()
        val existing = dao.getStockItemByServerId(firmId, serverId) ?: dao.getStockItemByName(localCompanyId, name)

        // Windows SQLite stores unit, taxRate/gstRate, and isTaxInclusive inside JSON column `payload`
        val metaObj = try {
            val rawMeta = it.opt("payload")
            when (rawMeta) {
                is JSONObject -> rawMeta
                is String -> if (rawMeta.trim().startsWith("{")) JSONObject(rawMeta) else JSONObject()
                else -> JSONObject()
            }
        } catch (_: Exception) {
            JSONObject()
        }

        val stockDouble = it.optDouble("current_stock", it.optDouble("currentStock", existing?.stockQuantity ?: 0.0))
        val openDouble = it.optDouble("opening_stock", it.optDouble("openingStock", stockDouble))
        val resolvedUnit = it.optString("unit", "").ifBlank { metaObj.optString("unit", existing?.unit ?: "PCS") }.ifBlank { "PCS" }
        val resolvedGst = when {
            it.has("gstRate") && !it.isNull("gstRate") -> it.optInt("gstRate", 18)
            it.has("taxRate") && !it.isNull("taxRate") -> it.optInt("taxRate", 18)
            metaObj.has("gstRate") -> metaObj.optInt("gstRate", 18)
            metaObj.has("taxRate") -> metaObj.optInt("taxRate", 18)
            else -> existing?.gstRate ?: 18
        }
        val resolvedTaxInc = when {
            it.has("isTaxInclusive") -> it.optBoolean("isTaxInclusive", false)
            metaObj.has("isTaxInclusive") -> metaObj.optBoolean("isTaxInclusive", false)
            metaObj.has("taxInclusive") -> metaObj.optBoolean("taxInclusive", false)
            else -> existing?.isTaxInclusive ?: false
        }
        val trackInv = it.optInt("track_inventory", if (it.optBoolean("trackInventory", true)) 1 else 0) != 0

        val entity = StockItemEntity(
            id = existing?.id ?: 0L,
            companyId = localCompanyId,
            name = name,
            hsnCode = it.optString("hsn_sac_code", it.optString("hsn", metaObj.optString("hsn", existing?.hsnCode ?: ""))),
            unit = resolvedUnit,
            quantity = stockDouble.toInt(),
            salePrice = it.optDouble("sale_price", it.optDouble("salePrice", existing?.salePrice ?: 0.0)),
            gstRate = resolvedGst,
            serverId = serverId,
            firmId = firmId,
            itemCode = com.example.util.ItemDisplaySanitizer.sanitizeDisplaySku(
                rawCode = it.optString("item_code", it.optString("sku", existing?.itemCode ?: "")),
                serverId = serverId
            ).orEmpty(),
            purchasePrice = it.optDouble("purchase_price", it.optDouble("purchasePrice", existing?.purchasePrice ?: 0.0)),
            version = it.optInt("version", 1),
            syncStatus = SyncEntityStatus.SYNCED,
            isDeleted = false,
            lastSyncedAt = now,
            stockQuantity = stockDouble,
            openingStock = openDouble,
            mrp = it.optDouble("mrp", metaObj.optDouble("mrp", existing?.mrp ?: 0.0)),
            wholesalePrice = it.optDouble("wholesale_price", it.optDouble("wholesalePrice", existing?.wholesalePrice ?: 0.0)),
            barcode = it.optString("barcode", existing?.barcode ?: ""),
            category = it.optString("category_name", it.optString("category", metaObj.optString("category", existing?.category ?: ""))),
            minStockAlert = it.optDouble("min_stock_alert", it.optDouble("minStockAlert", existing?.minStockAlert ?: 0.0)),
            isTaxInclusive = resolvedTaxInc,
            trackInventory = trackInv,
            isActive = it.optInt("is_active", if (it.optBoolean("isActive", true)) 1 else 0) != 0,
            isService = !trackInv,
            brand = it.optString(
                "brand",
                it.optString(
                    "customField1",
                    metaObj.optString("brand", metaObj.optString("customField1", existing?.brand ?: ""))
                )
            )
        )
        if (existing != null) dao.updateStockItem(entity) else dao.insertStockItem(entity)
    }

    private suspend fun upsertVoucherFromHostJson(
        firmId: String,
        localCompanyId: Int,
        voucherType: String,
        v: JSONObject,
        now: Long,
        isDeleted: Boolean = false
    ) {
        val serverId = v.optString("id").ifBlank { return }
        val tempRef = v.optString("local_temp_ref", v.optString("localTempRef", "")).ifBlank { null }
        val existing = dao.getVoucherByServerId(firmId, serverId)
            ?: tempRef?.let { dao.getVoucherByTempRefForFirm(firmId, localCompanyId, it) }

        val docNo = v.optString("officialDocNo")
            .ifBlank { v.optString("invoiceNo") }
            .ifBlank { v.optString("invoice_number") }
            .ifBlank { v.optString("billNo") }
            .ifBlank { v.optString("billNumber") }
            .ifBlank { v.optString("bill_number") }
            .ifBlank { v.optString("cnNumber") }
            .ifBlank { v.optString("dnNumber") }
            .ifBlank { v.optString("docNumber") }
            .ifBlank { v.optString("refNo") }
            .ifBlank { v.optString("voucher_number") }
            .ifBlank { v.optString("credit_note_number") }
            .ifBlank { v.optString("debit_note_number") }
            .ifBlank { existing?.voucherNumber ?: serverId }

        val partyName = v.optString("partyName")
            .ifBlank { v.optString("supplierName") }
            .ifBlank { v.optString("party_name") }
            .ifBlank { existing?.partyName ?: "Party" }

        // Resolve real local PartyEntity.id (never leave partyId = 0L when party exists)
        val serverPartyId = v.optString("partyId", v.optString("party_id", "")).trim().ifBlank { null }
        val resolvedParty = serverPartyId?.let { dao.getPartyByServerId(firmId, it) }
            ?: dao.getPartyByName(localCompanyId, partyName.trim())
        val localPartyId = resolvedParty?.id ?: existing?.partyId ?: 0L

        val total = when {
            v.has("grandTotal") && !v.isNull("grandTotal") -> v.optDouble("grandTotal", 0.0)
            v.has("total_amount") && !v.isNull("total_amount") -> v.optDouble("total_amount", 0.0)
            v.has("totalAmount") && !v.isNull("totalAmount") -> v.optDouble("totalAmount", 0.0)
            v.has("receivedAmount") && !v.isNull("receivedAmount") && voucherType == VoucherType.PAY_IN -> v.optDouble("receivedAmount", 0.0)
            v.has("paidAmount") && !v.isNull("paidAmount") && voucherType == VoucherType.PAY_OUT -> v.optDouble("paidAmount", 0.0)
            v.has("amount") && !v.isNull("amount") -> v.optDouble("amount", 0.0)
            else -> existing?.amount ?: 0.0
        }
        val paidAmt = when {
            voucherType == VoucherType.PAY_IN -> v.optDouble("receivedAmount", total)
            voucherType == VoucherType.PAY_OUT -> v.optDouble("paidAmount", total)
            v.has("paidAmount") && !v.isNull("paidAmount") -> v.optDouble("paidAmount", 0.0)
            v.has("paid_amount") && !v.isNull("paid_amount") -> v.optDouble("paid_amount", 0.0)
            else -> existing?.paidAmount ?: 0.0
        }
        val due = when {
            voucherType == VoucherType.PAY_IN || voucherType == VoucherType.PAY_OUT ->
                v.optDouble("unallocatedAmount", v.optDouble("unallocated_amount", 0.0))
            v.has("pendingAmount") && !v.isNull("pendingAmount") -> v.optDouble("pendingAmount", 0.0)
            v.has("balance_due") && !v.isNull("balance_due") -> v.optDouble("balance_due", 0.0)
            v.has("balanceDue") && !v.isNull("balanceDue") -> v.optDouble("balanceDue", 0.0)
            v.has("dueAmount") && !v.isNull("dueAmount") -> v.optDouble("dueAmount", 0.0)
            else -> (total - paidAmt).coerceAtLeast(0.0)
        }
        val rawDocStatus = v.optString("docStatus")
            .ifBlank { v.optString("status") }
            .trim()
            .uppercase(java.util.Locale.US)
        val jsonDeleted = v.optBoolean("isDeleted", false) ||
            v.optBoolean("is_deleted", false) ||
            v.optInt("is_deleted", 0) == 1 ||
            rawDocStatus in setOf("CANCELLED", "VOID", "DELETED")
        val effectiveDeleted = isDeleted || jsonDeleted
        val status = if (effectiveDeleted) "CANCELLED" else {
            v.optString("paymentStatus")
                .ifBlank { v.optString("payment_status") }
                .ifBlank { v.optString("status") }
                .ifBlank { "POSTED" }
        }

        val taxableVal = v.optDouble("taxableValue", v.optDouble("taxable_value", v.optDouble("subtotal", 0.0)))
        val cgstVal = v.optDouble("cgst", v.optDouble("cgst_amount", 0.0))
        val sgstVal = v.optDouble("sgst", v.optDouble("sgst_amount", 0.0))
        val igstVal = v.optDouble("igst", v.optDouble("igst_amount", 0.0))
        val cessVal = v.optDouble("cessAmount", v.optDouble("cess_amount", 0.0))
        val discVal = v.optDouble("discountAmount", v.optDouble("discount_amount", 0.0))
        val extraDiscPct = v.optDouble("extraDiscPct", 0.0)
        val extraDiscAmt = v.optDouble("extraDiscAmt", 0.0)
        val roundOffVal = v.optDouble("roundOff", v.optDouble("round_off", 0.0))
        val loyaltyDisc = v.optDouble("loyaltyDiscountAmount", 0.0)
        val addCharges = v.optDouble("additionalChargeAmount", 0.0)

        // Compute real effective GST rate instead of hardcoding 18%
        val itemsArr = v.optJSONArray("items")
        val derivedGstPct = when {
            voucherType == VoucherType.PAY_IN || voucherType == VoucherType.PAY_OUT -> 0
            itemsArr != null && itemsArr.length() > 0 ->
                itemsArr.optJSONObject(0)?.optDouble("taxRate", itemsArr.optJSONObject(0)?.optDouble("gstRate", 0.0) ?: 0.0)?.toInt() ?: 0
            taxableVal > 0.01 && (cgstVal + sgstVal + igstVal) > 0.0 ->
                kotlin.math.round(((cgstVal + sgstVal + igstVal) / taxableVal) * 100.0).toInt()
            else -> existing?.gstPercent ?: 0
        }

        val rawDate = v.optString("date", "")
        val isoDate = DateAndSeriesUtils.toIsoDate(rawDate.ifBlank { existing?.isoDate ?: existing?.dateLabel })
        val displayDate = DateAndSeriesUtils.formatDisplayDate(isoDate)
        val payMode = v.optString("paymentMode")
            .ifBlank { v.optString("payment_mode") }
            .ifBlank { if (voucherType == VoucherType.PAY_IN || voucherType == VoucherType.PAY_OUT) v.optString("paymentType") else "" }
            .ifBlank { existing?.paymentMode ?: "CASH" }
        val linkedNo = v.optString("linkedInvoiceNo")
            .ifBlank { v.optString("originalInvoiceNo") }
            .ifBlank { v.optString("originalBillNo") }
            .ifBlank { v.optString("originalRefNo") }
            .ifBlank { existing?.linkedDocNo ?: "" }

        val entity = VoucherEntity(
            id = existing?.id ?: 0L,
            companyId = localCompanyId,
            partyId = localPartyId,
            partyName = partyName,
            voucherType = voucherType,
            voucherNumber = docNo,
            amount = total,
            remainingBalance = if (effectiveDeleted) 0.0 else due,
            gstPercent = derivedGstPct,
            dateLabel = displayDate,
            timeLabel = v.optString("time", existing?.timeLabel ?: DateAndSeriesUtils.nowTimeLabel()).ifBlank { DateAndSeriesUtils.nowTimeLabel() },
            status = status,
            note = v.optString("notes", v.optString("remarks", v.optString("reason", existing?.note ?: ""))),
            createdAt = existing?.createdAt ?: now,
            serverId = serverId,
            firmId = firmId,
            localTempRef = tempRef,
            officialDocNo = docNo,
            version = v.optInt("version", 1),
            syncStatus = SyncEntityStatus.SYNCED,
            isDeleted = effectiveDeleted,
            lastSyncedAt = now,
            payloadJson = v.toString(),
            isoDate = isoDate,
            dueDate = v.optString("dueDate", v.optString("due_date", existing?.dueDate ?: "")),
            partyGstin = v.optString("partyGstin", v.optString("supplierGstin", resolvedParty?.gstin ?: existing?.partyGstin ?: "")),
            placeOfSupply = v.optString("placeOfSupply", v.optString("place_of_supply", existing?.placeOfSupply ?: "")),
            isInterState = v.optBoolean("isInterState", igstVal > 0.0),
            taxableValue = taxableVal,
            cgst = cgstVal,
            sgst = sgstVal,
            igst = igstVal,
            cessAmount = cessVal,
            discountAmount = discVal,
            extraDiscPct = extraDiscPct,
            extraDiscAmt = extraDiscAmt,
            discountType = v.optString("billDiscountType", existing?.discountType ?: "PRE_TAX").ifBlank { "PRE_TAX" },
            additionalCharges = addCharges,
            loyaltyDiscount = loyaltyDisc,
            roundOff = roundOffVal,
            paidAmount = paidAmt,
            paymentMode = payMode,
            bankAccountId = v.optString("bankAccountId", v.optString("bank_account_id", existing?.bankAccountId ?: "")),
            linkedDocNo = linkedNo,
            supplierInvoiceNo = v.optString("supplierInvoiceNo", existing?.supplierInvoiceNo ?: ""),
            supplierInvoiceDate = v.optString("supplierInvoiceDate", existing?.supplierInvoiceDate ?: ""),
            isRcm = v.optBoolean("isRcm", existing?.isRcm ?: false),
            isBillOfSupply = v.optBoolean("isBillOfSupply", existing?.isBillOfSupply ?: false),
            referenceNumber = v.optString(
                "referenceNumber",
                v.optString("reference_number", v.optString("referenceNo", existing?.referenceNumber ?: ""))
            ),
            loyaltyPointsEarned = v.optInt("loyaltyPointsEarned", v.optInt("loyalty_points_earned", existing?.loyaltyPointsEarned ?: 0)),
            loyaltyPointsRedeemed = v.optInt("loyaltyPointsRedeemed", v.optInt("loyalty_points_redeemed", existing?.loyaltyPointsRedeemed ?: 0)),
            createdByUserId = v.optString("createdByUserId", v.optString("created_by_user_id", existing?.createdByUserId ?: "")),
            createdByName = v.optString("createdByName", v.optString("created_by", existing?.createdByName ?: "Admin")),
            godownId = v.optString("godownId", v.optString("godown_id", existing?.godownId ?: ""))
        )
        val savedVoucherId = if (existing != null) {
            dao.updateVoucher(entity)
            existing.id
        } else {
            dao.insertVoucher(entity)
        }
        if (docNo.isNotBlank() && !docNo.equals(serverId, ignoreCase = true)) {
            dao.backfillStockMovementsForServerVoucher(
                companyId = localCompanyId,
                serverVoucherId = serverId,
                strippedServerId = com.example.util.ItemDisplaySanitizer.stripUuidPrefix(serverId),
                localVoucherId = savedVoucherId,
                docNumber = docNo
            )
        }

        // Persist real nested line items from Host DTO
        if (itemsArr != null && itemsArr.length() > 0) {
            dao.deleteLineItemsForVoucher(savedVoucherId)
            val lineEntities = mutableListOf<VoucherLineItemEntity>()
            for (i in 0 until itemsArr.length()) {
                val itJson = itemsArr.optJSONObject(i) ?: continue
                val srvItemId = itJson.optString("itemId", itJson.optString("item_id", "")).ifBlank { null }
                val itemName = itJson.optString("name", itJson.optString("itemName", "Item")).trim()
                val localItem = srvItemId?.let { dao.getStockItemByServerId(firmId, it) }
                    ?: dao.getStockItemByName(localCompanyId, itemName)
                val qty = itJson.optDouble("qty", itJson.optDouble("quantity", 1.0))
                val rate = itJson.optDouble("rate", itJson.optDouble("unit_price", 0.0))
                val lineTaxable = itJson.optDouble("taxableAmount", itJson.optDouble("taxable_amount", qty * rate))
                val lCgst = itJson.optDouble("cgst", 0.0)
                val lSgst = itJson.optDouble("sgst", 0.0)
                val lIgst = itJson.optDouble("igst", 0.0)
                val lTotal = itJson.optDouble("totalAmount", itJson.optDouble("total_amount", lineTaxable + lCgst + lSgst + lIgst))
                lineEntities.add(
                    VoucherLineItemEntity(
                        voucherId = savedVoucherId,
                        companyId = localCompanyId,
                        firmId = firmId,
                        itemId = localItem?.id ?: 0L,
                        serverItemId = srvItemId,
                        itemName = itemName,
                        itemCode = com.example.util.ItemDisplaySanitizer.sanitizeDisplaySku(
                            rawCode = itJson.optString("code", localItem?.itemCode ?: ""),
                            serverId = srvItemId
                        ).orEmpty(),
                        hsnCode = itJson.optString("hsn", itJson.optString("hsnCode", localItem?.hsnCode ?: "")),
                        unit = itJson.optString("unit", localItem?.unit ?: "PCS").ifBlank { "PCS" },
                        qty = qty,
                        freeQty = itJson.optDouble("freeQty", 0.0),
                        rate = rate,
                        mrp = itJson.optDouble("mrp", localItem?.mrp ?: 0.0),
                        discountPercent = itJson.optDouble("discountPercent", 0.0),
                        discountAmount = itJson.optDouble("discountAmount", 0.0),
                        taxableAmount = lineTaxable,
                        gstRate = itJson.optDouble("taxRate", itJson.optDouble("gstRate", 0.0)),
                        cessRate = itJson.optDouble("cessRate", 0.0),
                        cgst = lCgst,
                        sgst = lSgst,
                        igst = lIgst,
                        cessAmount = itJson.optDouble("cessAmount", 0.0),
                        totalAmount = lTotal,
                        isTaxInclusive = itJson.optBoolean("isTaxInclusive", false),
                        batchNo = itJson.optString("batch", ""),
                        expDate = itJson.optString("expDate", ""),
                        serialNumbersJson = itJson.optJSONArray("selectedSerials")?.toString() ?: "[]",
                        godownId = itJson.optString("godownId", itJson.optString("godown_id", entity.godownId)),
                        godownName = itJson.optString("godownName", itJson.optString("godown_name", "")),
                        allocationsJson = itJson.optJSONArray("allocations")?.toString() ?: "[]",
                        orderedQty = itJson.optDouble("orderedQty", itJson.optDouble("ordered_qty", qty)),
                        receivedQty = itJson.optDouble("receivedQty", itJson.optDouble("received_qty", qty))
                    )
                )
            }
            if (lineEntities.isNotEmpty()) {
                dao.insertVoucherLineItems(lineEntities)
            }
        }

        // Persist nested allocations (for Payments, Credit Notes, Debit Notes)
        val allocArr = v.optJSONArray("allocations")
        if (allocArr != null && allocArr.length() > 0) {
            dao.deleteAllocationsForVoucher(savedVoucherId)
            val allocEntities = mutableListOf<VoucherAllocationEntity>()
            for (i in 0 until allocArr.length()) {
                val a = allocArr.optJSONObject(i) ?: continue
                allocEntities.add(
                    VoucherAllocationEntity(
                        companyId = localCompanyId,
                        firmId = firmId,
                        sourceVoucherId = savedVoucherId,
                        sourceType = voucherType,
                        targetDocNumber = a.optString("documentNumber", a.optString("document_number", "")),
                        targetServerId = a.optString("documentId", a.optString("document_id", "")).ifBlank { null },
                        allocatedAmount = a.optDouble("allocatedAmount", a.optDouble("allocated_amount", 0.0)),
                        allocatedDate = a.optString("allocatedDate", a.optString("allocated_date", isoDate))
                    )
                )
            }
            if (allocEntities.isNotEmpty()) {
                dao.insertVoucherAllocations(allocEntities)
            }
        }
    }

    suspend fun resolveConflictKeepServer(conflict: SyncConflictEntity) {
        dao.updateConflictStatus(conflict.id, "RESOLVED_SERVER")
        val targetFirmId = conflict.firmId.ifBlank { tokenStore.getActiveFirmId() }
        val upperType = conflict.entityType.uppercase()
        if (targetFirmId.isNotBlank()) {
            when (upperType) {
                "PARTY", "ITEM" -> {
                    if (conflict.serverRecordJson.startsWith("{")) {
                        try {
                            val localCompanyId = dao.getFirmById(targetFirmId)?.localCompanyId ?: 0
                            val rec = JSONObject(conflict.serverRecordJson)
                            val now = System.currentTimeMillis()
                            if (upperType == "PARTY") upsertPartyFromHostJson(targetFirmId, localCompanyId, rec, now)
                            else upsertItemFromHostJson(targetFirmId, localCompanyId, rec, now)
                        } catch (_: Exception) {
                        }
                    }
                }
                else -> {
                    // For rejected/conflicted offline financial vouchers (e.g. insufficient stock),
                    // remove the unaccepted local voucher and reconcile authoritative balances & stock from Host!
                    if (conflict.localEntityId > 0L) {
                        val localV = dao.getVoucherById(conflict.localEntityId)
                        if (localV != null && localV.syncStatus != SyncEntityStatus.SYNCED) {
                            dao.deleteLineItemsForVoucher(localV.id)
                            dao.deleteVoucher(localV)
                        }
                    }
                    if (tokenStore.isPairedAndAuthenticated()) {
                        hydrateBootstrap(targetFirmId)
                    }
                }
            }
        }
        refreshQueueMetrics()
    }

    suspend fun resolveConflictRetry(conflict: SyncConflictEntity) {
        dao.updateConflictStatus(conflict.id, "RESOLVED_RETRY")
        val latestVer = try {
            JSONObject(conflict.serverRecordJson).optInt("version", 1)
        } catch (_: Exception) {
            1
        }
        enqueueOperation(
            entityType = conflict.entityType,
            operationType = if (conflict.serverEntityId.isNullOrBlank()) "CREATE" else "UPDATE",
            localEntityId = conflict.localEntityId,
            payload = JSONObject(conflict.localPayloadJson),
            serverEntityId = conflict.serverEntityId,
            localTempRef = conflict.localTempRef,
            baseVersion = latestVer,
            firmIdOverride = conflict.firmId
        )
        refreshQueueMetrics()
        syncNow("conflict_retry")
    }

    /** Safely discards a permanently failed/rejected outbox entry and reconciles local cache if needed. */
    suspend fun discardFailedOperation(op: OfflineOutboxEntity) {
        dao.deleteOutboxOperation(op.id)
        if (op.entityType != "PARTY" && op.entityType != "ITEM" && op.localEntityId > 0L) {
            rollbackRejectedOperation(op, op.firmId)
            val localV = dao.getVoucherById(op.localEntityId)
            if (localV != null && localV.syncStatus != SyncEntityStatus.SYNCED) {
                dao.deleteAllocationsForVoucher(localV.id)
                dao.deleteLineItemsForVoucher(localV.id)
                dao.deleteVoucher(localV)
                PartyOutstandingEngine.reconcileCompanyPartiesInDb(dao, localV.companyId)
            }
        }
        if (tokenStore.isPairedAndAuthenticated() && op.firmId.isNotBlank()) {
            hydrateBootstrap(op.firmId)
        }
        refreshQueueMetrics()
    }

    suspend fun refreshQueueMetrics() {
        val firmId = tokenStore.getActiveFirmId()
        val pending = if (firmId.isNotBlank()) {
            val activePending = dao.getPendingOutboxForFirm(firmId)
            val allPairedPending = dao.getAllPendingOutbox().filter { !it.firmId.startsWith("local_") }
            (activePending + allPairedPending).distinctBy { it.id }
        } else emptyList()
        val failed = if (firmId.isNotBlank()) dao.getFailedOrRejectedOutboxForFirm(firmId) else emptyList()
        val conflicts = if (firmId.isNotBlank()) {
            val activeConflicts = dao.getOpenConflictsForFirm(firmId)
            val allPairedConflicts = dao.getAllOpenConflicts().filter { !it.firmId.startsWith("local_") }
            (activeConflicts + allPairedConflicts).distinctBy { it.id }
        } else emptyList()
        val cursor = if (firmId.isNotBlank()) dao.getSyncCursor(firmId) else null

        _uiState.update {
            it.copy(
                pendingCount = pending.size,
                failedCount = failed.size,
                conflictCount = conflicts.size,
                failedOperations = failed,
                openConflicts = conflicts,
                lastSyncedAt = cursor?.lastSyncedAt ?: it.lastSyncedAt
            )
        }
    }
}
