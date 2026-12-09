package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.BuildXDatabase
import com.example.data.FirmCacheEntity
import com.example.data.OfflineOutboxEntity
import com.example.data.SyncConflictEntity
import com.example.data.SyncCursorEntity
import com.example.data.SyncEntityStatus
import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.sync.HostLanApiClient
import com.example.sync.LanConnectionState
import com.example.sync.LanSyncManager
import com.example.sync.SecureTokenStore
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetSocketAddress
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LanSyncUnitTest {

    @Test
    fun parsePairingInput_handlesBuildxGstQrUriAndManualUrl() {
        val qr = "buildxgst://pair?url=https%3A%2F%2F192.168.1.7%3A38450&fp=AA%3ABB%3ACC&token=tok_12345"
        val parsed = HostLanApiClient.parsePairingInput(qr)
        assertNotNull(parsed)
        assertEquals("https://192.168.1.7:38450", parsed!!.hostUrl)
        assertEquals("AA:BB:CC", parsed.certFingerprint)
        assertEquals("tok_12345", parsed.pairingToken)

        val manual = HostLanApiClient.parsePairingInput("https://192.168.1.25:38450/")
        assertNotNull(manual)
        assertEquals("https://192.168.1.25:38450", manual!!.hostUrl)
        assertEquals("", manual.pairingToken)

        assertNull(HostLanApiClient.parsePairingInput("not-a-valid-url"))
    }

    @Test
    fun roomV4OutboxPersistsRecoverableOperationsAndConflictsPerFirm() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BuildXDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.buildXDao()

            // Verify versioned migration metadata exists (no destructive migration)
            assertEquals(3, BuildXDatabase.MIGRATION_3_4.startVersion)
            assertEquals(4, BuildXDatabase.MIGRATION_3_4.endVersion)

            val op1 = OfflineOutboxEntity(
                operationId = "op_test_1",
                idempotencyKey = "idemp_test_1",
                firmId = "firm_A",
                entityType = "SALES_INVOICE",
                localEntityId = 10L,
                localTempRef = "OFF-SALE-20261201-ABC123",
                operationType = "CREATE",
                baseVersion = 1,
                payloadJson = """{"partyName":"Test Party","grandTotal":1180}""",
                status = SyncEntityStatus.PENDING
            )
            val id1 = dao.insertOutboxOperation(op1)
            assertTrue(id1 > 0L)

            // Simulate interrupted sync crash -> recoverStuckSyncingOperations returns it to PENDING
            dao.markOutboxSyncing(id1)
            assertEquals(0, dao.getPendingOutboxForFirm("firm_A").size)
            dao.recoverStuckSyncingOperations()
            val recovered = dao.getPendingOutboxForFirm("firm_A")
            assertEquals(1, recovered.size)
            assertEquals("op_test_1", recovered.first().operationId)

            // Firm isolation check
            assertEquals(0, dao.getPendingOutboxForFirm("firm_B").size)

            // Host confirmation updates outbox and removes from pending queue
            dao.markOutboxConfirmed(id1, "inv_srv_1", "INV-2026-0001", 42L)
            assertEquals(0, dao.getPendingOutboxForFirm("firm_A").size)

            // Sync cursor persistence per firm
            dao.upsertSyncCursor(SyncCursorEntity(firmId = "firm_A", lastConfirmedCursor = 42L, lastSyncedAt = 1000L))
            assertEquals(42L, dao.getSyncCursor("firm_A")?.lastConfirmedCursor)
            assertNull(dao.getSyncCursor("firm_B"))

            // Explicit conflict persistence
            dao.insertSyncConflict(
                SyncConflictEntity(
                    operationId = "op_conflict_1",
                    firmId = "firm_A",
                    entityType = "SALES_INVOICE",
                    localEntityId = 11L,
                    localTempRef = "OFF-SALE-20261201-XYZ999",
                    errorCode = "CONFLICT_INSUFFICIENT_STOCK",
                    message = "Requested 10, available 2",
                    localPayloadJson = "{}",
                    serverRecordJson = """{"availableStock":2}"""
                )
            )
            val conflicts = dao.getAllOpenConflicts()
            assertEquals(1, conflicts.size)
            assertEquals("CONFLICT_INSUFFICIENT_STOCK", conflicts.first().errorCode)
        } finally {
            db.close()
        }
    }

    @Test
    fun offlineTempRefIsUniqueAndIdentifiable() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BuildXDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val manager = LanSyncManager(context, db)
            val ref1 = manager.generateOfflineTempRef("SALE")
            val ref2 = manager.generateOfflineTempRef("SALE")
            assertTrue(ref1.startsWith("OFF-SALE-"))
            assertTrue(ref2.startsWith("OFF-SALE-"))
            assertNotEquals(ref1, ref2)
        } finally {
            db.close()
        }
    }

    @Test
    fun liveTwoWaySync_pushPullTokenRefreshConcurrentAndCallerCancellationSafe() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, BuildXDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val tokenStore = SecureTokenStore(context)
        tokenStore.clearAllPairing()

        val hostOnline = AtomicBoolean(true)
        val requireFreshToken = AtomicBoolean(true)
        val pullDelayMs = AtomicInteger(0)
        val refreshCount = AtomicInteger(0)
        val pushCount = AtomicInteger(0)
        val pullCount = AtomicInteger(0)

        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.executor = Executors.newCachedThreadPool()

        fun sendJson(ex: com.sun.net.httpserver.HttpExchange, code: Int, body: JSONObject) {
            val bytes = body.toString().toByteArray(Charsets.UTF_8)
            ex.responseHeaders.add("Content-Type", "application/json")
            ex.sendResponseHeaders(code, bytes.size.toLong())
            ex.responseBody.use { it.write(bytes) }
        }

        server.createContext("/api/v1/health") { ex ->
            if (!hostOnline.get()) {
                ex.close()
                return@createContext
            }
            sendJson(ex, 200, JSONObject().put("success", true).put("data", JSONObject().put("status", "ONLINE")))
        }

        server.createContext("/api/v1/auth/refresh") { ex ->
            val count = refreshCount.incrementAndGet()
            val reqBody = ex.requestBody.bufferedReader().readText()
            val reqJson = JSONObject(reqBody)
            if (reqJson.optString("refreshToken") == "refresh_v1") {
                requireFreshToken.set(false)
                sendJson(
                    ex,
                    200,
                    JSONObject().put("success", true).put(
                        "data",
                        JSONObject()
                            .put("accessToken", "access_v2")
                            .put("refreshToken", "refresh_v2")
                            .put("refreshCallNum", count)
                    )
                )
            } else {
                sendJson(
                    ex,
                    401,
                    JSONObject().put("success", false)
                        .put("error", JSONObject().put("code", "TOKEN_REVOKED").put("message", "Reused refresh token"))
                )
            }
        }

        server.createContext("/api/v1/sync/push") { ex ->
            if (!hostOnline.get()) {
                ex.close()
                return@createContext
            }
            val auth = ex.requestHeaders.getFirst("Authorization") ?: ""
            if (requireFreshToken.get() && auth == "Bearer access_v1") {
                sendJson(
                    ex,
                    401,
                    JSONObject().put("success", false)
                        .put("error", JSONObject().put("code", "TOKEN_EXPIRED").put("message", "Access token expired"))
                )
                return@createContext
            }
            pushCount.incrementAndGet()
            val raw = ex.requestBody.bufferedReader().readText()
            val ops = JSONObject(raw).optJSONArray("operations") ?: JSONArray()
            val results = JSONArray()
            for (i in 0 until ops.length()) {
                val op = ops.getJSONObject(i)
                results.put(
                    JSONObject()
                        .put("operationId", op.optString("operationId"))
                        .put("entityType", op.optString("entityType"))
                        .put("entityId", "inv_host_${i + 1}")
                        .put("officialDocNo", "INV-2026-0042")
                        .put("serverSequence", 10L + i)
                        .put("serverVersion", 1)
                        .put("status", "SYNCED")
                )
            }
            sendJson(ex, 200, JSONObject().put("success", true).put("data", JSONObject().put("results", results)))
        }

        server.createContext("/api/v1/sync/pull") { ex ->
            if (!hostOnline.get()) {
                ex.close()
                return@createContext
            }
            val delayVal = pullDelayMs.get()
            if (delayVal > 0) Thread.sleep(delayVal.toLong())
            val auth = ex.requestHeaders.getFirst("Authorization") ?: ""
            if (requireFreshToken.get() && auth == "Bearer access_v1") {
                sendJson(
                    ex,
                    401,
                    JSONObject().put("success", false)
                        .put("error", JSONObject().put("code", "TOKEN_EXPIRED").put("message", "Access token expired"))
                )
                return@createContext
            }
            val callNum = pullCount.incrementAndGet()
            val cursorParam = ex.requestURI.query?.split("&")
                ?.firstOrNull { it.startsWith("cursor=") }
                ?.substringAfter("cursor=")?.toLongOrNull() ?: 0L

            val changes = JSONArray()
            var nextCursor = cursorParam
            if (cursorParam < 5L) {
                changes.put(
                    JSONObject()
                        .put("cursor_seq", 5L)
                        .put("entity_type", "PARTY")
                        .put("entity_id", "party_host_001")
                        .put("action", "CREATE")
                        .put("version", 1)
                        .put("is_deleted", false)
                        .put(
                            "payload",
                            JSONObject()
                                .put("id", "party_host_001")
                                .put("name", "WINDOWS HOST CUSTOMER")
                                .put("phone", "9800012345")
                                .put("type", "CUSTOMER")
                                .put("version", 1)
                        )
                )
                nextCursor = 5L
            }
            sendJson(
                ex,
                200,
                JSONObject()
                    .put("success", true)
                    .put("data", changes)
                    .put(
                        "meta",
                        JSONObject()
                            .put("nextCursor", nextCursor)
                            .put("hasMore", false)
                            .put("pullCallNum", callNum)
                    )
            )
        }

        server.start()
        val hostUrl = "http://127.0.0.1:${server.address.port}"
        val manager = LanSyncManager(context, db, tokenStore)

        try {
            val dao = db.buildXDao()
            dao.upsertFirms(listOf(FirmCacheEntity(firmId = "firm_live", localCompanyId = 0, name = "Live Test Firm")))
            tokenStore.saveSession(
                hostUrl = hostUrl,
                certFingerprint = "",
                accessToken = "access_v1",
                refreshToken = "refresh_v1",
                firmId = "firm_live",
                firmName = "Live Test Firm",
                userName = "Tester",
                userIdentifier = "9734287678"
            )

            // 1. Offline -> Online Recovery + Token Refresh + Android->Host Push + Host->Android Pull
            hostOnline.set(false)
            val tempRef = manager.generateOfflineTempRef("SALE")
            val localVoucherId = dao.insertVoucher(
                VoucherEntity(
                    companyId = 0,
                    partyId = 0L,
                    partyName = "OFFLINE BUYER",
                    voucherType = VoucherType.SALE,
                    voucherNumber = tempRef,
                    amount = 1180.0,
                    remainingBalance = 1180.0,
                    gstPercent = 18,
                    dateLabel = "01 Dec, 26",
                    timeLabel = "06:45 PM",
                    status = "UNPAID",
                    note = "Offline test bill",
                    firmId = "firm_live",
                    localTempRef = tempRef,
                    syncStatus = SyncEntityStatus.PENDING
                )
            )
            dao.insertOutboxOperation(
                OfflineOutboxEntity(
                    operationId = "op_live_sale_1",
                    idempotencyKey = "idemp_live_sale_1",
                    firmId = "firm_live",
                    entityType = "SALES_INVOICE",
                    localEntityId = localVoucherId,
                    localTempRef = tempRef,
                    operationType = "CREATE",
                    baseVersion = 1,
                    payloadJson = """{"partyName":"OFFLINE BUYER","grandTotal":1180,"localTempRef":"$tempRef"}""",
                    status = SyncEntityStatus.PENDING
                )
            )

            // While offline, sync fails gracefully and preserves the outbox item (never loses it)
            val (offlineOk, _) = manager.syncNow("offline_attempt")
            assertFalse(offlineOk)
            assertEquals(1, dao.getPendingOutboxForFirm("firm_live").size)
            assertEquals(LanConnectionState.OFFLINE, manager.uiState.value.connectionState)

            // Bring Host back online -> triggers 401 -> rotates refresh_v1 -> pushes offline sale -> pulls Host party
            hostOnline.set(true)
            val (onlineOk, onlineMsg) = manager.syncNow("online_recovery")
            assertTrue("Expected recovery sync to succeed, got: $onlineMsg", onlineOk)
            assertNull(manager.uiState.value.lastError)
            assertEquals(LanConnectionState.ONLINE, manager.uiState.value.connectionState)
            assertEquals("access_v2", tokenStore.getAccessToken())
            assertEquals("refresh_v2", tokenStore.getRefreshToken())
            assertEquals(1, refreshCount.get())
            assertEquals(0, dao.getPendingOutboxForFirm("firm_live").size)

            // Verify Android local voucher was updated with official Host invoice number
            val updatedVoucher = dao.getVoucherById(localVoucherId)
            assertEquals("INV-2026-0042", updatedVoucher?.officialDocNo)
            assertEquals("INV-2026-0042", updatedVoucher?.voucherNumber)
            assertEquals(SyncEntityStatus.SYNCED, updatedVoucher?.syncStatus)

            // Verify Host -> Android pulled Party is stored in Room
            val pulledParty = dao.getPartyByServerId("firm_live", "party_host_001")
            assertNotNull(pulledParty)
            assertEquals("WINDOWS HOST CUSTOMER", pulledParty?.name)
            assertEquals(5L, dao.getSyncCursor("firm_live")?.lastConfirmedCursor)

            // 2. Repeated & Concurrent Manual + Automatic Sync MUST coalesce cleanly (zero cancellations)
            pullDelayMs.set(150)
            val concurrentResults = (1..5).map { idx ->
                async(Dispatchers.IO) { manager.syncNow("concurrent_$idx") }
            }.awaitAll()
            for ((ok, msg) in concurrentResults) {
                assertTrue("Concurrent sync should succeed without cancellation, got: $msg", ok)
                assertFalse("Must never show cancellation error", msg.contains("cancelled", ignoreCase = true))
            }
            assertNull(manager.uiState.value.lastError)
            assertFalse(manager.uiState.value.isSyncing)

            // 3. Cancelling a caller coroutine mid-sync (e.g. screen navigation / backgrounding)
            // MUST NOT cancel LanSyncManager's persistent syncScope or display "StandaloneCoroutine was cancelled"
            pullDelayMs.set(250)
            var callerCancelled = false
            val callerJob = launch(Dispatchers.IO) {
                try {
                    manager.syncNow("caller_that_gets_cancelled")
                } catch (_: CancellationException) {
                    callerCancelled = true
                }
            }
            delay(40L)
            callerJob.cancel()
            callerJob.join()
            assertTrue("Caller coroutine should observe clean cancellation", callerCancelled)

            // Wait for background persistent syncScope to finish cleanly
            delay(400L)
            assertFalse(manager.uiState.value.isSyncing)
            assertNull("lastError must NEVER be 'StandaloneCoroutine was cancelled'", manager.uiState.value.lastError)
            assertEquals(LanConnectionState.ONLINE, manager.uiState.value.connectionState)
            assertTrue("isSyncSuccess must be true after confirmed clean sync", manager.uiState.value.isSyncSuccess)
            assertEquals(0, dao.observePartiesByCompany(0).first().count { it.syncStatus == SyncEntityStatus.SYNCING })

            // 4. Foreground resume + repeated manual sync must keep isSyncSuccess=true and lastError=null
            manager.onAppForegrounded()
            val (okRepeat, msgRepeat) = manager.syncNow("manual_repeat_after_foreground")
            assertTrue("Repeated manual sync must succeed: $msgRepeat", okRepeat)
            assertNull("No stale error after repeated sync", manager.uiState.value.lastError)
            assertTrue("isSyncSuccess must remain true", manager.uiState.value.isSyncSuccess)
        } finally {
            manager.stop()
            server.stop(0)
            tokenStore.clearAllPairing()
            db.close()
        }
    }
}
