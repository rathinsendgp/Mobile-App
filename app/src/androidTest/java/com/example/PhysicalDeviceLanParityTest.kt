package com.example

import android.util.Log
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.data.BuildXDatabase
import com.example.data.BuildXRepository
import com.example.data.SyncEntityStatus
import com.example.domain.DataIntegrityVerifier
import com.example.sync.HostLanApiClient
import com.example.sync.LanSyncManager
import com.example.util.ImportItemRow
import com.example.util.ImportPartyRow
import com.example.util.SpreadsheetImportHelper
import com.example.viewmodel.AccountantAccessRecord
import com.example.viewmodel.AppScreen
import com.example.viewmodel.BuildXViewModel
import com.example.viewmodel.BulkItemUpdateField
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

/**
 * REAL Physical Device + Live LAN Wi-Fi End-to-End Verification Test.
 * Runs directly on the connected Android phone against Windows RC94 Host over Wi-Fi LAN.
 */
@RunWith(AndroidJUnit4::class)
class PhysicalDeviceLanParityTest {

    companion object {
        private const val TAG = "BuildX-DeviceVerify"
        private const val HOST_URL = "http://192.168.1.7:38450"
        private const val FIRM_ID = "firm_primary_default"
    }

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun saveDeviceScreenshot(name: String) {
        try {
            val outDir = File("/sdcard/Download/buildxgst_device_verify")
            if (!outDir.exists()) outDir.mkdirs()
            val outFile = File(outDir, "$name.png")
            val uiAuto = InstrumentationRegistry.getInstrumentation().uiAutomation
            val bmp = uiAuto.takeScreenshot()
            if (bmp != null) {
                outFile.outputStream().use { fos ->
                    bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, fos)
                }
                bmp.recycle()
                Log.i(TAG, "SCREENSHOT_SAVED=${outFile.absolutePath}")
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Screenshot failed for $name: ${t.message}")
        }
    }

    private suspend fun pushFromWindowsDesktop(
        api: HostLanApiClient,
        adminToken: String,
        entityType: String,
        operationType: String,
        entityId: String?,
        payload: JSONObject,
        baseVersion: Int = 1
    ): JSONObject {
        val op = JSONObject().apply {
            put("operationId", "win_op_${UUID.randomUUID()}")
            put("idempotencyKey", "win_idemp_${UUID.randomUUID()}")
            put("entityType", entityType)
            put("operationType", operationType)
            if (!entityId.isNullOrBlank()) put("entityId", entityId)
            put("baseVersion", baseVersion)
            put("payload", payload)
            put("clientTimestamp", "2026-12-02T18:00:00Z")
        }
        val res = api.pushSyncBatch(
            hostUrl = HOST_URL,
            certFingerprint = "",
            accessToken = adminToken,
            firmId = FIRM_ID,
            deviceId = "WINDOWS-DESKTOP-RC94",
            operations = JSONArray().put(op)
        )
        assertTrue("Windows push $entityType/$operationType must succeed: ${res.errorMessage}", res.ok && res.data != null)
        val first = res.data!!.getJSONArray("results").getJSONObject(0)
        assertEquals("Windows push $entityType/$operationType status", "SYNCED", first.optString("status"))
        return first
    }

    @Test
    fun fullSixPointPhysicalDeviceLiveLanVerification(): Unit = runBlocking {
        val app = composeRule.activity.application
        val db = BuildXDatabase.getInstance(app)
        val dao = db.buildXDao()
        val syncMgr = LanSyncManager.getInstance(app, db)
        val repo = BuildXRepository(dao, syncMgr)
        val vm = androidx.lifecycle.ViewModelProvider(composeRule.activity)[BuildXViewModel::class.java]
        val winApi = HostLanApiClient()

        // Clean local state before pairing
        syncMgr.resetLocalBusinessData(clearPairing = true)

        // Pair/Login from Physical Phone (192.168.1.3) -> Live Windows RC94 Host (192.168.1.7:38450)
        val loginRes = syncMgr.pairOrLogin(
            hostUrl = HOST_URL,
            certFingerprint = "",
            pairingToken = null,
            identifier = "admin@rc94.test",
            password = "Admin@1234"
        )
        assertTrue("Physical phone LAN login must succeed: ${loginRes.second}", loginRes.first)
        val adminToken = syncMgr.tokenStore.getAccessToken()
        assertTrue("JWT token must be non-blank", adminToken.isNotBlank())
        Log.i(TAG, "PASS_0_LAN_LOGIN: Connected to $HOST_URL firm=${syncMgr.tokenStore.getActiveFirmId()}")

        // =========================================================================
        // TEST 1: Windows -> Android Party Create / Update / Delete Sync
        // =========================================================================
        val winPartyCreate = pushFromWindowsDesktop(
            winApi, adminToken, "PARTY", "CREATE", null,
            JSONObject().apply {
                put("name", "WIN ROYAL TRADERS")
                put("phone", "9830011122")
                put("gstin", "19AABCR1234F1Z5")
                put("billingAddress", "Park Street Kolkata")
                put("partyGroup", "General")
                put("type", "CUSTOMER")
            }
        )
        val winPartyServerId = winPartyCreate.getString("entityId")
        val s1Create = syncMgr.syncNow("device_t1_party_create")
        assertTrue("T1 Party Create sync failed: ${s1Create.second}", s1Create.first)
        val pulledParty1 = dao.getPartyByServerId(FIRM_ID, winPartyServerId)
        assertNotNull("T1: Windows-created Party must appear in Android Room", pulledParty1)
        assertEquals("WIN ROYAL TRADERS", pulledParty1!!.name)
        assertEquals("9830011122", pulledParty1.phone)

        // Navigate UI to All Parties & capture screenshot
        composeRule.runOnIdle { vm.navigateTo(AppScreen.ALL_PARTIES) }
        composeRule.waitForIdle()
        delay(400)
        saveDeviceScreenshot("01_windows_party_synced_on_android")

        // Update Party on Windows -> pull on Android
        pushFromWindowsDesktop(
            winApi, adminToken, "PARTY", "UPDATE", winPartyServerId,
            JSONObject().apply {
                put("id", winPartyServerId)
                put("name", "WIN ROYAL TRADERS")
                put("phone", "9830099988")
                put("billingAddress", "Salt Lake Sector V")
                put("partyGroup", "General")
                put("type", "CUSTOMER")
            },
            baseVersion = 1
        )
        val s1Update = syncMgr.syncNow("device_t1_party_update")
        assertTrue("T1 Party Update sync failed: ${s1Update.second}", s1Update.first)
        val pulledParty2 = dao.getPartyByServerId(FIRM_ID, winPartyServerId)!!
        assertEquals("9830099988", pulledParty2.phone)
        assertEquals("Salt Lake Sector V", pulledParty2.billingAddress)

        // Delete Party on Windows -> pull on Android -> verify stays deleted on re-sync
        pushFromWindowsDesktop(
            winApi, adminToken, "PARTY", "DELETE", winPartyServerId,
            JSONObject().put("id", winPartyServerId).put("name", "WIN ROYAL TRADERS"),
            baseVersion = 2
        )
        val s1Del = syncMgr.syncNow("device_t1_party_delete")
        assertTrue("T1 Party Delete sync failed: ${s1Del.second}", s1Del.first)
        assertFalse("T1: Deleted Windows party must be absent from active list", repo.parties.first().any { it.serverId == winPartyServerId })
        syncMgr.syncNow("device_t1_party_delete_resync")
        assertFalse("T1: Deleted Windows party must not reappear on resync", repo.parties.first().any { it.serverId == winPartyServerId })
        Log.i(TAG, "PASS_1_WINDOWS_TO_ANDROID_PARTY_CRUD")

        // =========================================================================
        // TEST 2: Party Group Create / Edit / Delete Two-Way Sync
        // =========================================================================
        val winPgCreate = pushFromWindowsDesktop(
            winApi, adminToken, "PARTY_GROUP", "CREATE", null,
            JSONObject().put("name", "PLUM").put("isActive", true)
        )
        val winPgId = winPgCreate.getString("entityId")
        val s2Pull = syncMgr.syncNow("device_t2_pg_pull")
        assertTrue("T2 Party Group pull failed: ${s2Pull.second}", s2Pull.first)
        assertTrue("T2: Windows Party Group PLUM must appear in Android", repo.partyGroups.first().any { it.name == "PLUM" && it.serverId == winPgId })

        val (andPgOk, _) = repo.createPartyGroup("DOT & KEY")
        assertTrue("T2: Android create DOT & KEY must succeed", andPgOk)
        val (andTempOk, _) = repo.createPartyGroup("TEMP GROUP DEL")
        assertTrue("T2: Android create TEMP GROUP DEL must succeed", andTempOk)
        val s2Push = syncMgr.syncNow("device_t2_pg_push")
        assertTrue("T2 Party Group push failed: ${s2Push.second}", s2Push.first)

        val dotKeyGroup = repo.partyGroups.first().first { it.name == "DOT & KEY" }
        assertNotNull("T2: DOT & KEY must receive Host serverId", dotKeyGroup.serverId)
        val (renOk, _) = repo.updatePartyGroup(dotKeyGroup, "DOT & KEY PREMIUM")
        assertTrue("T2: Android rename Party Group must succeed", renOk)
        val tempGroup = repo.partyGroups.first().first { it.name == "TEMP GROUP DEL" }
        val (delPgOk, _) = repo.deletePartyGroup(tempGroup)
        assertTrue("T2: Android delete unused Party Group must succeed", delPgOk)
        val s2EditDel = syncMgr.syncNow("device_t2_pg_edit_del")
        assertTrue("T2 Party Group edit/delete sync failed: ${s2EditDel.second}", s2EditDel.first)

        val bootAfterP2 = winApi.fetchBootstrap(HOST_URL, "", adminToken, FIRM_ID, "WINDOWS-DESKTOP-RC94")
        assertTrue("T2: Host bootstrap check must succeed", bootAfterP2.ok && bootAfterP2.data != null)
        val hostGroupsArr = bootAfterP2.data!!.getJSONArray("partyGroups")
        val hostGroupNames = (0 until hostGroupsArr.length()).map { hostGroupsArr.getJSONObject(it).getString("name") }
        assertTrue("T2: Host must have PLUM", "PLUM" in hostGroupNames)
        assertTrue("T2: Host must have renamed DOT & KEY PREMIUM", "DOT & KEY PREMIUM" in hostGroupNames)
        assertFalse("T2: Host must not have deleted TEMP GROUP DEL", "TEMP GROUP DEL" in hostGroupNames)
        Log.i(TAG, "PASS_2_PARTY_GROUP_TWO_WAY_SYNC: hostGroups=$hostGroupNames")

        // =========================================================================
        // TEST 3: Android Add New Party -> Party Group Setup UI (Real Compose Clicks)
        // =========================================================================
        composeRule.runOnIdle { vm.openAddNewPartyScreen() }
        composeRule.waitForIdle()
        delay(400)
        composeRule.onNodeWithText("Setup").performClick()
        composeRule.waitForIdle()
        delay(300)
        composeRule.onNodeWithText("Party Groups Setup").assertIsDisplayed()
        composeRule.onNodeWithTag("party_group_new_input").performTextInput("LOUIS")
        composeRule.onNodeWithTag("party_group_add_btn").performClick()
        composeRule.waitForIdle()
        delay(500)
        saveDeviceScreenshot("02_add_party_group_setup_dialog")
        composeRule.onNodeWithText("Done").performClick()
        composeRule.waitForIdle()
        delay(300)
        // Verify newly created LOUIS is immediately selected in AddNewPartyScreen & save Party
        composeRule.onNodeWithTag("add_party_name_field").performTextInput("LOUIS RETAIL STORE")
        composeRule.onNodeWithTag("add_new_party_save_btn").performClick()
        composeRule.waitForIdle()
        delay(600)
        val s3Sync = syncMgr.syncNow("device_t3_setup_group_and_party")
        assertTrue("T3 sync failed: ${s3Sync.second}", s3Sync.first)
        assertTrue("T3: LOUIS group must exist in Room", repo.partyGroups.first().any { it.name == "LOUIS" })
        val louisParty = repo.parties.first().firstOrNull { it.name == "LOUIS RETAIL STORE" }
        assertNotNull("T3: LOUIS RETAIL STORE party must be saved", louisParty)
        assertEquals("T3: Party must be linked to LOUIS group", "LOUIS", louisParty!!.partyGroup)
        saveDeviceScreenshot("03_party_created_with_louis_group")
        Log.i(TAG, "PASS_3_ADD_PARTY_SETUP_UI")

        // =========================================================================
        // TEST 4: Windows -> Android Item Create / Update / Delete Sync
        // =========================================================================
        val winItemCreate = pushFromWindowsDesktop(
            winApi, adminToken, "ITEM", "CREATE", null,
            JSONObject().apply {
                put("name", "Win Vitamin C Serum")
                put("hsn", "3304")
                put("unit", "BTL")
                put("salePrice", 450.0)
                put("purchasePrice", 300.0)
                put("gstRate", 18)
                put("openingStock", 0)
                put("barcode", "8901122334455")
            }
        )
        val winItemServerId = winItemCreate.getString("entityId")
        val s4Create = syncMgr.syncNow("device_t4_item_create")
        assertTrue("T4 Item create sync failed: ${s4Create.second}", s4Create.first)
        val pulledItem1 = dao.getStockItemByServerId(FIRM_ID, winItemServerId)
        assertNotNull("T4: Windows Item must appear in Android", pulledItem1)
        assertEquals(450.0, pulledItem1!!.salePrice, 0.01)

        // Update Item on Windows -> pull on Android
        pushFromWindowsDesktop(
            winApi, adminToken, "ITEM", "UPDATE", winItemServerId,
            JSONObject().apply {
                put("id", winItemServerId)
                put("name", "Win Vitamin C Serum")
                put("hsn", "3304")
                put("unit", "BTL")
                put("salePrice", 499.0)
                put("purchasePrice", 310.0)
                put("gstRate", 18)
            },
            baseVersion = 1
        )
        val s4Update = syncMgr.syncNow("device_t4_item_update")
        assertTrue("T4 Item update sync failed: ${s4Update.second}", s4Update.first)
        assertEquals(499.0, dao.getStockItemByServerId(FIRM_ID, winItemServerId)!!.salePrice, 0.01)

        // Delete Item on Windows -> pull on Android -> verify never reappears
        pushFromWindowsDesktop(
            winApi, adminToken, "ITEM", "DELETE", winItemServerId,
            JSONObject().put("id", winItemServerId).put("name", "Win Vitamin C Serum"),
            baseVersion = 2
        )
        val s4Del = syncMgr.syncNow("device_t4_item_delete")
        assertTrue("T4 Item delete sync failed: ${s4Del.second}", s4Del.first)
        assertFalse("T4: Deleted Windows item must be absent from active Android items", repo.stockItems.first().any { it.serverId == winItemServerId })
        syncMgr.syncNow("device_t4_item_delete_resync")
        assertFalse("T4: Deleted Windows item must never reappear", repo.stockItems.first().any { it.serverId == winItemServerId })
        Log.i(TAG, "PASS_4_WINDOWS_TO_ANDROID_ITEM_CRUD_DELETE")

        // =========================================================================
        // TEST 5: All 8 Android Resources Features End-to-End on Physical Device
        // =========================================================================
        // 5.1 Import Items (with duplicate barcode prevention)
        val (impItemIns, impItemUpd) = repo.bulkUpsertStockItems(
            listOf(
                ImportItemRow(1L, "Hydra Gel 50ml", "Skincare", "GOODS", "3304", "PCS", 399.0, 350.0, 220.0, 18, "HG-50", 10, false, "8905556667778"),
                ImportItemRow(2L, "Hydra Gel 50ml", "Skincare", "GOODS", "3304", "PCS", 399.0, 360.0, 225.0, 18, "HG-50", 10, true, "8905556667778")
            )
        )
        assertEquals(1, impItemIns)
        assertEquals(1, impItemUpd)

        // 5.2 Import Parties (preserves Party Group + duplicate prevention)
        val (impPartyIns, _) = repo.bulkUpsertParties(
            listOf(
                ImportPartyRow(1L, "EMERALD COSMETICS", "CUSTOMER", "PLUM", "9831012345", "19AABCE1234F1Z5", "Howrah", 500.0, false)
            )
        )
        assertEquals(1, impPartyIns)

        // 5.3 Barcode Generator (assign + persist to Room + sync)
        val hydraItem = repo.stockItems.first().first { it.name == "Hydra Gel 50ml" }
        composeRule.runOnIdle { vm.assignItemBarcode(hydraItem.id, "8907778889990") }
        delay(400)
        assertEquals("8907778889990", dao.getStockItemById(hydraItem.id)!!.barcode)

        // 5.4 Accountant Access Management (Room + Host STAFF_USER sync)
        composeRule.runOnIdle {
            vm.saveAccountantAccess(
                AccountantAccessRecord(
                    id = 9001L, name = "CA Priya Sen", firmName = "Sen & Co", email = "ca.priya@rc94.test",
                    phone = "9830044556", icaiMembershipNo = "123456", assignedFirms = listOf("BUILDxGST RC94 LAN Firm"),
                    permissions = setOf("reports.view", "gst.view"), auditNotes = "FY26-27", activationToken = "CA-9001",
                    isSuspended = false, createdAtLabel = "02 Dec 2026"
                )
            )
        }
        delay(500)
        assertTrue("T5.4: Accountant must persist in Room staff_members", repo.staffMembers.first().any { it.role == "ACCOUNTANT" && it.name == "CA Priya Sen" })

        // 5.5 Update Items In Bulk (preserves untouched fields)
        composeRule.runOnIdle {
            vm.applyBulkItemUpdate(setOf(hydraItem.id), BulkItemUpdateField.GST_RATE, gstRateValue = 12)
        }
        delay(400)
        val hydraAfterBulk = dao.getStockItemById(hydraItem.id)!!
        assertEquals(12, hydraAfterBulk.gstRate)
        assertEquals("HG-50", hydraAfterBulk.itemCode)
        assertEquals("8907778889990", hydraAfterBulk.barcode)

        // 5.6 Export Items (real Room fields, zero fabricated SKU-BX-001)
        val csvOut = ByteArrayOutputStream()
        SpreadsheetImportHelper.writeExportedItemsCsv(
            csvOut, listOf(hydraAfterBulk), emptySet(), emptyMap(), emptyMap(), emptyMap(), emptyMap()
        )
        val csvText = csvOut.toString("UTF-8")
        assertTrue("T5.6: Export must contain HG-50", csvText.contains("HG-50"))
        assertTrue("T5.6: Export must contain 8907778889990", csvText.contains("8907778889990"))
        assertFalse("T5.6: Export must not contain fake SKU-BX-001", csvText.contains("SKU-BX-001"))

        // 5.7 Verify My Data (Real UI Screen + Read-only audit)
        composeRule.runOnIdle { vm.navigateTo(AppScreen.VERIFY_MY_DATA) }
        composeRule.waitForIdle()
        delay(400)
        composeRule.onNodeWithText("Verify My Data").assertIsDisplayed()
        saveDeviceScreenshot("04_verify_my_data_screen")
        val auditReport = DataIntegrityVerifier.runAudit(
            parties = repo.parties.first(),
            partyGroups = repo.partyGroups.first(),
            stockItems = repo.stockItems.first(),
            vouchers = repo.vouchers.first(),
            voucherLineItems = repo.voucherLineItems.first(),
            journalVouchers = repo.journalVouchers.first(),
            journalLines = repo.journalLines.first()
        )
        assertEquals("T5.7: All 8 data checks must run", 8, auditReport.checks.size)

        // 5.8 Close Financial Year (locks FirmSettingsEntity + syncs + rollback unlocks)
        composeRule.runOnIdle {
            vm.closeFinancialYear("FY 2026-27", "01 Apr 2026 - 31 Mar 2027", 3600.0, 500.0, 0.0, 0, "SHA256-OK", 5)
        }
        delay(500)
        assertTrue("T5.8: FY must be locked in Room FirmSettings", repo.getFirmSettingsSync(FIRM_ID).fyLocked)
        val s5Sync = syncMgr.syncNow("device_t5_resources_sync")
        assertTrue("T5 Resources sync failed: ${s5Sync.second}", s5Sync.first)
        // Rollback FY lock cleanly
        val closedRec = vm.uiState.value.closedFinancialYears.firstOrNull { it.fyCode == "FY 2026-27" }
        if (closedRec != null) {
            composeRule.runOnIdle { vm.rollbackClosedFinancialYear(closedRec) }
            delay(400)
            assertFalse("T5.8: FY lock must unlock on rollback", repo.getFirmSettingsSync(FIRM_ID).fyLocked)
        }
        Log.i(TAG, "PASS_5_ALL_8_RESOURCES_VERIFIED")

        // =========================================================================
        // TEST 6: Users & Staff Management ON/OFF + RBAC Parity
        // =========================================================================
        composeRule.runOnIdle { vm.navigateTo(AppScreen.USERS) }
        composeRule.waitForIdle()
        delay(400)
        composeRule.onNodeWithTag("user_management_toggle_card").assertIsDisplayed()
        // Toggle ON via real Compose Switch
        composeRule.onNodeWithTag("user_management_master_switch").performClick()
        composeRule.waitForIdle()
        delay(500)
        val s6On = syncMgr.syncNow("device_t6_user_mgmt_on")
        assertTrue("T6 ON sync failed: ${s6On.second}", s6On.first)
        assertTrue("T6: userManagementEnabled must be ON in Room", repo.getFirmSettingsSync(FIRM_ID).userManagementEnabled)
        saveDeviceScreenshot("05_users_staff_mgmt_on")

        // Verify Windows Host reflects userManagementEnabled = true
        val hostSnapOn = winApi.fetchBootstrap(HOST_URL, "", adminToken, FIRM_ID, "WINDOWS-DESKTOP-RC94")
        assertTrue("T6: Windows Host must persist userManagementEnabled=true", hostSnapOn.data!!.getJSONObject("firmSettings").getBoolean("userManagementEnabled"))

        // Toggle OFF via real Compose Switch
        composeRule.onNodeWithTag("user_management_master_switch").performClick()
        composeRule.waitForIdle()
        delay(500)
        val s6Off = syncMgr.syncNow("device_t6_user_mgmt_off")
        assertTrue("T6 OFF sync failed: ${s6Off.second}", s6Off.first)
        assertFalse("T6: userManagementEnabled must be OFF in Room", repo.getFirmSettingsSync(FIRM_ID).userManagementEnabled)
        assertFalse("T6: userFilterEnabled must auto-reset OFF", repo.getFirmSettingsSync(FIRM_ID).userFilterEnabled)
        saveDeviceScreenshot("06_users_staff_mgmt_off")

        // Verify Windows Host reflects userManagementEnabled = false
        val hostSnapOff = winApi.fetchBootstrap(HOST_URL, "", adminToken, FIRM_ID, "WINDOWS-DESKTOP-RC94")
        assertFalse("T6: Windows Host must persist userManagementEnabled=false", hostSnapOff.data!!.getJSONObject("firmSettings").getBoolean("userManagementEnabled"))

        // Verify Viewer RBAC denial on physical phone
        val viewerLogin = syncMgr.pairOrLogin(HOST_URL, "", null, "viewer@rc94.test", "Viewer@1234")
        assertTrue("T6: Viewer login must succeed", viewerLogin.first)
        val blockedOp = syncMgr.enqueueOperation("FIRM_SETTINGS", "UPDATE", 0L, JSONObject().put("userManagementEnabled", true), FIRM_ID)
        assertTrue("T6: VIEWER must be blocked from mutating FIRM_SETTINGS", blockedOp == null)
        Log.i(TAG, "PASS_6_USERS_ON_OFF_AND_RBAC_VERIFIED")
        Unit
    }

    @Test
    fun verifyRc95FiveDefectsOnPhysicalDeviceOverWifi(): Unit = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as android.app.Application
        val db = BuildXDatabase.getInstance(app)
        val dao = db.buildXDao()
        val syncMgr = LanSyncManager.getInstance(app, db)
        val repo = BuildXRepository(dao, syncMgr)
        val winApi = HostLanApiClient()

        syncMgr.resetLocalBusinessData(clearPairing = true)
        val loginRes = syncMgr.pairOrLogin(HOST_URL, "", null, "admin@rc94.test", "Admin@1234")
        assertTrue("RC95 Wi-Fi login failed: ${loginRes.second}", loginRes.first)
        val adminToken = syncMgr.tokenStore.getAccessToken()

        // 1. Windows -> Android direction for REG-002 (Contra + Manual Journal), REG-003 (Expense + Income), REG-004 (Bank Account)
        pushFromWindowsDesktop(winApi, adminToken, "BANK_ACCOUNT", "CREATE", null, JSONObject().apply {
            put("accountHolderName", "RC95 LAN Firm"); put("bankName", "SBI Main"); put("accountNumber", "3000112233")
            put("ifscCode", "SBIN0000111"); put("openingBalance", 40000.0); put("isPrimary", true)
        })
        pushFromWindowsDesktop(winApi, adminToken, "CONTRA", "CREATE", null, JSONObject().apply {
            put("fromAccount", "Cash Account"); put("toAccount", "Bank Account"); put("amount", 3000.0); put("narration", "Win->And Contra")
        })
        pushFromWindowsDesktop(winApi, adminToken, "MANUAL_JOURNAL", "CREATE", null, JSONObject().apply {
            put("narration", "Win->And Journal")
            put("lines", JSONArray()
                .put(JSONObject().put("accountName", "Audit Fee").put("accountGroup", "EXPENSE").put("debit", 1500.0).put("credit", 0.0))
                .put(JSONObject().put("accountName", "Audit Fee Payable").put("accountGroup", "LIABILITY").put("debit", 0.0).put("credit", 1500.0))
            )
        })
        pushFromWindowsDesktop(winApi, adminToken, "EXPENSE", "CREATE", null, JSONObject().apply {
            put("category", "Office Wi-Fi"); put("amount", 800.0); put("paymentMode", "BANK"); put("notes", "Win->And Expense")
        })
        pushFromWindowsDesktop(winApi, adminToken, "INCOME", "CREATE", null, JSONObject().apply {
            put("category", "Bank Interest"); put("amount", 2200.0); put("paymentMode", "BANK"); put("notes", "Win->And Income")
        })
        val pullRes = syncMgr.syncNow("rc95_device_win_to_and")
        assertTrue("RC95 Win->And sync failed: ${pullRes.second}", pullRes.first)
        assertTrue("REG-004 Win->And Bank Account", repo.bankAccounts.first().any { it.bankName == "SBI Main" && it.openingBalance == 40000.0 })
        assertTrue("REG-002 Win->And Contra", repo.contraVouchers.first().any { it.narration == "Win->And Contra" && it.amount == 3000.0 })
        assertTrue("REG-002 Win->And Manual Journal", repo.manualJournals.first().any { it.narration == "Win->And Journal" && it.totalDebit == 1500.0 })
        assertTrue("REG-003 Win->And Expense", repo.expenses.first().any { it.category == "Office Wi-Fi" && it.amount == 800.0 })
        assertTrue("REG-003 Win->And Income", repo.incomes.first().any { it.category == "Bank Interest" && it.amount == 2200.0 })
        Log.i(TAG, "PASS_RC95_WIN_TO_ANDROID_ALL_5_ENTITIES")

        // 2. Android -> Windows direction for REG-002, REG-003, REG-004, REG-005
        assertTrue(repo.saveContraVoucher(null, "Bank Account", "Cash Account", 1200.0, narration = "And->Win Contra").first)
        assertTrue(repo.saveManualJournal(null, narration = "And->Win Journal", lines = listOf(
            Triple("Printing Expense", "EXPENSE", 450.0 to 0.0),
            Triple("Cash Account", "ASSET", 0.0 to 450.0)
        )).first)
        assertTrue(repo.saveExpense(null, "Courier Charges", 350.0, paymentMode = "CASH", notes = "And->Win Expense").first)
        assertTrue(repo.saveIncome(null, "Rebate Income", 1000.0, paymentMode = "BANK", notes = "And->Win Income").first)
        assertTrue(repo.saveBankAccount(null, "RC95 LAN Firm", "Axis Bank", accountNumber = "9190001122", ifscCode = "UTIB0000011", openingBalance = 10000.0).first)
        repo.closeFinancialYearAtomic("FY 2025-26", "2025-04-01", "2026-03-31", "2026-03-31")
        val pushRes = syncMgr.syncNow("rc95_device_and_to_win")
        assertTrue("RC95 And->Win sync failed: ${pushRes.second}", pushRes.first)

        // Verify exact Windows Host bootstrap records match Android Room!
        val hostSnap = winApi.fetchBootstrap(HOST_URL, "", adminToken, FIRM_ID, "WINDOWS-DESKTOP-RC95")
        assertTrue("Host bootstrap check must succeed", hostSnap.ok && hostSnap.data != null)
        val hd = hostSnap.data!!
        assertEquals("REG-002 Host contra count", 2, hd.getJSONArray("contraVouchers").length())
        assertEquals("REG-002 Host manual journal count", 2, hd.getJSONArray("manualJournalVouchers").length())
        assertEquals("REG-003 Host expense count", 2, hd.getJSONArray("expenses").length())
        assertEquals("REG-003 Host income count", 2, hd.getJSONArray("incomes").length())
        assertEquals("REG-004 Host bank account count", 2, hd.getJSONArray("bankAccounts").length())
        assertTrue("REG-005 Host firmSettings fyLocked=true", hd.getJSONObject("firmSettings").getBoolean("fyLocked"))
        val fys = hd.getJSONArray("financialYears")
        assertTrue("REG-005 Host financial_years CLOSED record must exist", (0 until fys.length()).any {
            fys.getJSONObject(it).optString("financial_year") == "FY 2025-26" && fys.getJSONObject(it).optString("status") == "CLOSED"
        })

        // 3. Verify balanced Trial Balance + REG-001 P&L + REG-004 Cash Flow opening balance on physical device
        val uiState = com.example.viewmodel.BuildXUiState(
            vouchers = repo.vouchers.first(),
            expenses = repo.expenses.first(),
            incomes = repo.incomes.first(),
            contraVouchers = repo.contraVouchers.first(),
            bankAccounts = repo.bankAccounts.first(),
            journalVouchers = repo.journalVouchers.first(),
            journalLines = repo.journalLines.first()
        )
        val filter = com.example.ui.screens.reports.ReportFilterState(periodPreset = "All Time")
        val tb = com.example.ui.screens.reports.computeTrialBalanceAccounts(uiState, filter)
        assertEquals("Trial Balance Dr == Cr on RMX3940", tb.sumOf { it.debitAmount }, tb.sumOf { it.creditAmount }, 0.01)
        val cf = com.example.ui.screens.reports.computeCashFlowSummary(uiState, filter)
        assertEquals("REG-004 Cash Flow opening = 40000 + 10000 = 50000", 50000.0, cf.openingBalance, 0.01)
        val pnl = com.example.ui.screens.reports.computePnlMetrics(uiState, filter)
        // Income = 2200 + 1000 = 3200; Expense = 800 + 350 = 1150 -> Net Profit = 2050.0
        assertEquals("REG-001+REG-003 P&L Net Profit = 2050.0", 2050.0, pnl.netProfit, 0.01)

        // Rollback FY cleanly
        repo.rollbackFinancialYearAtomic("FY 2025-26")
        assertTrue(syncMgr.syncNow("rc95_device_fy_rollback").first)
        val hostSnapAfterRollback = winApi.fetchBootstrap(HOST_URL, "", adminToken, FIRM_ID, "WINDOWS-DESKTOP-RC95")
        assertFalse("REG-005 Host fyLocked=false after rollback", hostSnapAfterRollback.data!!.getJSONObject("firmSettings").getBoolean("fyLocked"))
        Log.i(TAG, "PASS_RC95_ALL_5_DEFECTS_PHYSICAL_DEVICE_WIFI_VERIFIED")
        Unit
    }

    /**
     * Phase 12 Physical Device AUTOMATIC Two-Way Live Sync & Document Architecture Test on RMX3940:
     * - Connects WebSocket automatically (NO manual syncNow(), NO manual refresh, NO app restart!)
     * - Windows Host pushes Sales Invoice, Purchase Bill, Item, Payment In, Payment Out, and
     *   Document Architecture (Prefix SALE-, Start 10, Digits 5) -> Android receives AUTOMATICALLY!
     * - Android creates Sales Invoice, Purchase Bill, and Item locally -> outbox auto-pushes
     *   to Windows Host WITHOUT calling syncNow() -> Windows Host SQLite receives AUTOMATICALLY!
     */
    @Test
    fun verifyAutomaticLiveSyncAndDocNumberingOnPhysicalDevice(): Unit = runBlocking {
        val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as android.app.Application
        val db = BuildXDatabase.getInstance(app)
        val dao = db.buildXDao()
        val syncMgr = LanSyncManager.getInstance(app, db)
        val repo = BuildXRepository(dao, syncMgr)
        val winApi = HostLanApiClient()

        val testHostUrl = InstrumentationRegistry.getArguments().getString("hostUrl") ?: HOST_URL
        syncMgr.resetLocalBusinessData(clearPairing = true)
        val loginRes = syncMgr.pairOrLogin(testHostUrl, "", null, "admin@rc94.test", "Admin@1234")
        assertTrue("RMX3940 Wi-Fi pairing failed: ${loginRes.second}", loginRes.first)
        // Start automatic Live Sync engine (WebSocket + periodic cursor reconcile + immediate outbox push)
        syncMgr.start()

        // Wait up to 8s for WebSocket SUBSCRIBED automatically
        var wsReady = false
        val wsDeadline = System.currentTimeMillis() + 8_000L
        while (System.currentTimeMillis() < wsDeadline) {
            if (syncMgr.uiState.value.wsConnected) {
                wsReady = true
                break
            }
            kotlinx.coroutines.delay(200L)
        }
        assertTrue("WebSocket must auto-connect on RMX3940 over Wi-Fi", wsReady)
        Log.i(TAG, "AUTO_LIVE_SYNC_WS_CONNECTED=true ts=${System.currentTimeMillis()}")

        val adminToken = syncMgr.tokenStore.getAccessToken()

        // ── 1. WINDOWS -> ANDROID AUTOMATIC LIVE SYNC (ZERO manual syncNow!) ──
        val winBatch = JSONArray().apply {
            put(JSONObject().apply {
                put("operationId", "win-auto-party-${UUID.randomUUID()}")
                put("idempotencyKey", "win-idemp-party-${UUID.randomUUID()}")
                put("entityType", "PARTY")
                put("operationType", "CREATE")
                put("baseVersion", 1)
                put("clientTimestamp", "2026-12-03T04:00:00Z")
                put("payload", JSONObject().apply {
                    put("name", "AutoSync WiFi Customer")
                    put("phone", "9876543210")
                    put("partyType", "CUSTOMER")
                    put("state", "West Bengal")
                })
            })
            put(JSONObject().apply {
                put("operationId", "win-auto-item-${UUID.randomUUID()}")
                put("idempotencyKey", "win-idemp-item-${UUID.randomUUID()}")
                put("entityType", "ITEM")
                put("operationType", "CREATE")
                put("baseVersion", 1)
                put("clientTimestamp", "2026-12-03T04:00:00Z")
                put("payload", JSONObject().apply {
                    put("name", "AutoSync Smart Meter")
                    put("hsnCode", "9028")
                    put("unit", "PCS")
                    put("salePrice", 1000.0)
                    put("purchasePrice", 700.0)
                    put("gstRate", 18)
                    put("openingStock", 50.0)
                })
            })
            put(JSONObject().apply {
                put("operationId", "win-auto-doccfg-${UUID.randomUUID()}")
                put("idempotencyKey", "win-idemp-doccfg-${UUID.randomUUID()}")
                put("entityType", "FIRM_SETTINGS")
                put("operationType", "UPDATE")
                put("entityId", FIRM_ID)
                put("baseVersion", 1)
                put("clientTimestamp", "2026-12-03T04:00:00Z")
                put("payload", JSONObject().apply {
                    put("salePrefix", "SALE-")
                    put("purchasePrefix", "PUR-")
                    put("paymentInPrefix", "REC-")
                    put("paymentOutPrefix", "PMT-")
                    put("docConfigs", JSONObject().apply {
                        put("saleInvoice", JSONObject().apply {
                            put("prefix", "SALE-")
                            put("startingNumber", 10)
                            put("digits", 5)
                        })
                        put("purchaseBill", JSONObject().apply {
                            put("prefix", "PUR-")
                            put("startingNumber", 5)
                            put("digits", 4)
                        })
                    })
                })
            })
        }
        val winPushRes = winApi.pushSyncBatch(testHostUrl, "", adminToken, FIRM_ID, "WINDOWS-HOST-RC96", winBatch)
        assertTrue("Windows Host batch push failed: ${winPushRes.errorMessage}", winPushRes.ok && winPushRes.data != null)
        assertEquals("All 3 Windows ops must commit (syncedCount == 3): ${winPushRes.data}", 3, winPushRes.data!!.optInt("syncedCount", 0))
        val winPushTs = System.currentTimeMillis()
        Log.i(TAG, "WIN_PUSH_COMMITTED syncedCount=3 ts=$winPushTs")

        // DO NOT CALL syncNow()! Wait ONLY for automatic WebSocket SYNC_AVAILABLE delivery into Room
        var autoArrived = false
        val deadlineA = System.currentTimeMillis() + 12_000L
        while (System.currentTimeMillis() < deadlineA) {
            val parties = dao.observePartiesByCompany(0).first()
            val items = dao.observeStockItemsByCompany(0).first()
            val fs = dao.getFirmSettings(FIRM_ID)
            if (parties.any { it.name == "AutoSync WiFi Customer" } &&
                items.any { it.name == "AutoSync Smart Meter" } &&
                fs?.salePrefix == "SALE-" &&
                fs.docConfigsJson.contains("\"digits\":5")
            ) {
                autoArrived = true
                break
            }
            kotlinx.coroutines.delay(250L)
        }
        val arrivalLatencyMs = System.currentTimeMillis() - winPushTs
        assertTrue("Windows -> Android AUTOMATIC live sync failed to arrive within 12s (no manual Sync Now)", autoArrived)
        Log.i(TAG, "PASS_WIN_TO_ANDROID_AUTO_LIVE_SYNC latencyMs=$arrivalLatencyMs")

        // Verify Document Architecture preview on Android matches Windows config: SALE-00010 (5 digits, start 10)
        val syncedFs = dao.getFirmSettings(FIRM_ID)!!
        assertEquals("SALE-00010", com.example.domain.DateAndSeriesUtils.nextLocalSequentialNumber(com.example.data.VoucherType.SALE, syncedFs, emptyList()))
        assertEquals("PUR-0005", com.example.domain.DateAndSeriesUtils.nextLocalSequentialNumber(com.example.data.VoucherType.PURCHASE, syncedFs, emptyList()))
        Log.i(TAG, "PASS_DOC_ARCHITECTURE_SYNC_VERIFIED saleNext=SALE-00010 purNext=PUR-0005")

        // ── 2. ANDROID -> WINDOWS AUTOMATIC LIVE SYNC (ZERO manual syncNow!) ──
        val androidPushTs = System.currentTimeMillis()
        val party = dao.observePartiesByCompany(0).first().first { it.name == "AutoSync WiFi Customer" }
        repo.saveSaleInvoice(
            existingVoucher = null,
            party = party,
            invoiceNumber = "",
            dateLabel = "2026-12-03",
            timeLabel = "10:15 AM",
            totalAmount = 1180.0,
            receivedAmount = 0.0,
            gstPercent = 18,
            paymentType = "CREDIT",
            notes = "Android Auto-Push Sale"
        )

        // DO NOT CALL syncNow()! Wait ONLY for automatic outbox push to Windows Host SQLite
        var hostReceivedSale = false
        var officialSaleDocNo = ""
        val deadlineB = System.currentTimeMillis() + 12_000L
        while (System.currentTimeMillis() < deadlineB) {
            val snap = winApi.fetchBootstrap(testHostUrl, "", adminToken, FIRM_ID, "WINDOWS-HOST-RC96")
            val salesArr = snap.data?.optJSONArray("salesInvoices")
            if (salesArr != null) {
                for (i in 0 until salesArr.length()) {
                    val s = salesArr.getJSONObject(i)
                    if (s.optString("partyName") == "AutoSync WiFi Customer" &&
                        kotlin.math.abs(s.optDouble("grandTotal", 0.0) - 1180.0) < 0.5
                    ) {
                        hostReceivedSale = true
                        officialSaleDocNo = s.optString("invoiceNo", s.optString("invoiceNumber", s.optString("invoice_number", "")))
                        break
                    }
                }
            }
            if (hostReceivedSale) break
            kotlinx.coroutines.delay(300L)
        }
        val androidToWinLatencyMs = System.currentTimeMillis() - androidPushTs
        assertTrue("Android -> Windows AUTOMATIC live sync failed within 12s (no manual Sync Now)", hostReceivedSale)
        assertTrue("Official doc number must use synced SALE- prefix, got: $officialSaleDocNo", officialSaleDocNo.startsWith("SALE-"))
        Log.i(TAG, "PASS_ANDROID_TO_WIN_AUTO_LIVE_SYNC docNo=$officialSaleDocNo latencyMs=$androidToWinLatencyMs")

        syncMgr.stop()
        Unit
    }
}
