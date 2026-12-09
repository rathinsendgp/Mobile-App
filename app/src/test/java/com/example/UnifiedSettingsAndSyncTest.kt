package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.BuildXDatabase
import com.example.data.BuildXRepository
import com.example.data.FirmCacheEntity
import com.example.data.FirmSettingsEntity
import com.example.data.SettingEntryEntity
import com.example.data.SyncCursorEntity
import com.example.data.SyncEntityStatus
import com.example.data.SyncOriginCursorEntity
import com.example.domain.SettingsRegistry
import com.example.domain.WindowsInvoiceMathEngine
import com.example.sync.HostLanApiClient
import com.example.sync.LanSyncManager
import com.example.sync.SecureTokenStore
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UnifiedSettingsAndSyncTest {

    private lateinit var ctx: Context
    private lateinit var db: BuildXDatabase

    @Before
    fun setUp() {
        ctx = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(ctx, BuildXDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun registry_parityDefaultsAndDeviceScopeIsolation() {
        assertEquals(0.0, SettingsRegistry.DEFAULT_LOYALTY_MIN_BILL_THRESHOLD, 0.001)
        assertEquals(100.0, SettingsRegistry.DEFAULT_LOYALTY_MAX_REDEMPTION_CAP_PCT, 0.001)
        assertEquals("Taxable Subtotal", SettingsRegistry.DEFAULT_LOYALTY_CALC_BASIS)
        assertEquals(30, SettingsRegistry.DEFAULT_PAYMENT_TERMS_DAYS)
        assertTrue(SettingsRegistry.isDeviceLocalOnly("SET_FIRM_ACTIVE_ID"))
        assertTrue(SettingsRegistry.isDeviceLocalOnly("SET_GEN_SCREEN_SCALE"))
        assertTrue(SettingsRegistry.isDeviceLocalOnly("SET_DEV_PRINTER_HARDWARE"))
        assertFalse(SettingsRegistry.isDeviceLocalOnly("SET_TAX_RCM_ENABLE"))
    }

    @Test
    fun roundOff_normalizationAndMathParity_upwardCeilingDownwardFloor() {
        assertEquals("Ceiling", SettingsRegistry.normalizeRoundOffMethod("Upward"))
        assertEquals("Floor", SettingsRegistry.normalizeRoundOffMethod("Downward"))
        assertEquals("Nearest", SettingsRegistry.normalizeRoundOffMethod("Nearest"))
        assertEquals(1, SettingsRegistry.normalizeRoundOffStep("0.50"))
        assertEquals(5, SettingsRegistry.normalizeRoundOffStep("5"))
        assertEquals(10, SettingsRegistry.normalizeRoundOffStep("10"))
        assertEquals(10, SettingsRegistry.normalizeRoundOffStep("100"))

        val (gUp, _) = WindowsInvoiceMathEngine.calculateRoundOff(101.20, enabled = true, method = "Upward", step = 1)
        val (gCeil, _) = WindowsInvoiceMathEngine.calculateRoundOff(101.20, enabled = true, method = "Ceiling", step = 1)
        assertEquals(102.0, gUp, 0.001)
        assertEquals(gCeil, gUp, 0.001)

        val (gDown, _) = WindowsInvoiceMathEngine.calculateRoundOff(101.90, enabled = true, method = "Downward", step = 1)
        val (gFloor, _) = WindowsInvoiceMathEngine.calculateRoundOff(101.90, enabled = true, method = "Floor", step = 1)
        assertEquals(101.0, gDown, 0.001)
        assertEquals(gFloor, gDown, 0.001)
    }

    @Test
    fun roomV13_settingsEntriesDaoAndFirmIsolation() = runBlocking {
        val dao = db.buildXDao()
        dao.upsertSettingEntry(
            SettingEntryEntity(
                settingId = "SET_TAX_RCM_ENABLE",
                settingKey = "tax.enableRcm",
                category = "TAX_GST",
                scope = "FIRM",
                scopeKey = "firm_1",
                firmId = "firm_1",
                valueJson = "true",
                dataType = "boolean",
                version = 3,
                syncStatus = SyncEntityStatus.SYNCED
            )
        )
        dao.upsertSettingEntry(
            SettingEntryEntity(
                settingId = "SET_TAX_RCM_ENABLE",
                settingKey = "tax.enableRcm",
                category = "TAX_GST",
                scope = "FIRM",
                scopeKey = "firm_2",
                firmId = "firm_2",
                valueJson = "false",
                dataType = "boolean",
                version = 1,
                syncStatus = SyncEntityStatus.LOCAL_ONLY
            )
        )

        val f1 = dao.getSettingEntry("SET_TAX_RCM_ENABLE", "FIRM", "firm_1")
        val f2 = dao.getSettingEntry("SET_TAX_RCM_ENABLE", "FIRM", "firm_2")
        assertNotNull(f1)
        assertEquals("true", f1?.valueJson)
        assertEquals(3, f1?.version)
        assertEquals("false", f2?.valueJson)

        dao.deleteSettingsEntriesForFirm("firm_1")
        assertEquals(null, dao.getSettingEntry("SET_TAX_RCM_ENABLE", "FIRM", "firm_1"))
        assertNotNull(dao.getSettingEntry("SET_TAX_RCM_ENABLE", "FIRM", "firm_2"))
    }

    @Test
    fun migration12To13_preservesExistingFirmSettingsAndBackfills() {
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(ctx)
                .name(null)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(12) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE firm_settings (
                                firmKey TEXT PRIMARY KEY NOT NULL,
                                companyId INTEGER NOT NULL DEFAULT 0,
                                enableGstBilling INTEGER NOT NULL DEFAULT 1,
                                compositionScheme INTEGER NOT NULL DEFAULT 0,
                                enablePosDetermination INTEGER NOT NULL DEFAULT 1,
                                taxInclusiveDefault INTEGER NOT NULL DEFAULT 0,
                                roundOffEnabled INTEGER NOT NULL DEFAULT 1,
                                roundOffMethod TEXT NOT NULL DEFAULT 'Nearest',
                                roundOffStep INTEGER NOT NULL DEFAULT 1,
                                stopSaleOnNegativeStock INTEGER NOT NULL DEFAULT 0,
                                partyGstinMandatory INTEGER NOT NULL DEFAULT 0,
                                cashCeilingEnforced INTEGER NOT NULL DEFAULT 0,
                                fyLocked INTEGER NOT NULL DEFAULT 0,
                                fyLockDate TEXT NOT NULL DEFAULT '',
                                financialYearLabel TEXT NOT NULL DEFAULT '2026-27',
                                salePrefix TEXT NOT NULL DEFAULT 'INV-',
                                purchasePrefix TEXT NOT NULL DEFAULT 'PB-',
                                creditNotePrefix TEXT NOT NULL DEFAULT 'CN-',
                                debitNotePrefix TEXT NOT NULL DEFAULT 'DN-',
                                paymentInPrefix TEXT NOT NULL DEFAULT 'REC-',
                                paymentOutPrefix TEXT NOT NULL DEFAULT 'PMT-',
                                enableDoubleEntryPosting INTEGER NOT NULL DEFAULT 1,
                                updatedAt INTEGER NOT NULL DEFAULT 0,
                                estimatePrefix TEXT NOT NULL DEFAULT 'EST-',
                                proformaPrefix TEXT NOT NULL DEFAULT 'PI-',
                                saleOrderPrefix TEXT NOT NULL DEFAULT 'SO-',
                                deliveryChallanPrefix TEXT NOT NULL DEFAULT 'DC-',
                                purchaseOrderPrefix TEXT NOT NULL DEFAULT 'PO-',
                                cashCeilingLimit REAL NOT NULL DEFAULT 200000.0,
                                userManagementEnabled INTEGER NOT NULL DEFAULT 0,
                                userFilterEnabled INTEGER NOT NULL DEFAULT 0,
                                syncStatus TEXT NOT NULL DEFAULT 'LOCAL_ONLY',
                                docConfigsJson TEXT NOT NULL DEFAULT '',
                                extraSettingsJson TEXT NOT NULL DEFAULT ''
                            )
                            """.trimIndent()
                        )
                        db.execSQL("INSERT INTO firm_settings (firmKey, financialYearLabel, roundOffMethod) VALUES ('firm_mig', '2026-27', 'Ceiling')")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        val rawDb = helper.writableDatabase
        BuildXDatabase.MIGRATION_12_13.migrate(rawDb)
        val c = rawDb.query("SELECT valueJson FROM settings_entries WHERE settingId = 'SET_TXN_ROUND_OFF_METHOD' AND firmId = 'firm_mig'")
        assertTrue(c.moveToFirst())
        assertEquals("\"Ceiling\"", c.getString(0))
        c.close()
        rawDb.close()
    }

    @Test
    fun securityTransport_lanRequiresPinWhileCleartextBlocked() = runBlocking {
        val client = HostLanApiClient()
        val clearRes = client.checkHealth("http://192.168.1.10:38450", "A".repeat(64))
        assertEquals("INSECURE_TRANSPORT", clearRes.errorCode)

        val unpinnedLan = client.checkHealth("https://192.168.1.10:38450", "")
        assertEquals("MISSING_TLS_PIN", unpinnedLan.errorCode)
    }

    @Test
    fun migration13To14_preservesSyncCursorsAsLanAndIsolatesCloudOrigin() = runBlocking {
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(ctx)
                .name(null)
                .callback(object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(13) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE sync_cursors (
                                firmId TEXT PRIMARY KEY NOT NULL,
                                lastConfirmedCursor INTEGER NOT NULL DEFAULT 0,
                                lastSyncedAt INTEGER NOT NULL DEFAULT 0,
                                lastBootstrapAt INTEGER NOT NULL DEFAULT 0
                            )
                            """.trimIndent()
                        )
                        db.execSQL("INSERT INTO sync_cursors (firmId, lastConfirmedCursor, lastSyncedAt, lastBootstrapAt) VALUES ('firm_cur', 250, 1000, 900)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        val rawDb = helper.writableDatabase
        BuildXDatabase.MIGRATION_13_14.migrate(rawDb)
        val c = rawDb.query("SELECT targetOrigin, lastConfirmedCursor FROM sync_origin_cursors WHERE firmId = 'firm_cur'")
        assertTrue(c.moveToFirst())
        assertEquals("LAN", c.getString(0))
        assertEquals(250L, c.getLong(1))
        c.close()
        rawDb.close()

        val dao = db.buildXDao()
        dao.upsertSyncOriginCursor(SyncOriginCursorEntity("firm_cur", "LAN", 250L, 1000L, 900L))
        dao.upsertSyncOriginCursor(SyncOriginCursorEntity("firm_cur", "CLOUD", 12L, 1005L, 950L))
        assertEquals(250L, dao.getSyncOriginCursor("firm_cur", "LAN")?.lastConfirmedCursor)
        assertEquals(12L, dao.getSyncOriginCursor("firm_cur", "CLOUD")?.lastConfirmedCursor)
    }

    @Test
    fun repository_saveFirmSettingsEnqueuesGranularSettingEntries() = runBlocking {
        val dao = db.buildXDao()
        val tokenStore = SecureTokenStore(ctx)
        tokenStore.saveSession(
            hostUrl = "https://192.168.1.50:38450",
            certFingerprint = "A".repeat(64),
            accessToken = "tok",
            refreshToken = "rtok",
            firmId = "firm_1",
            firmName = "Test Firm",
            userName = "Admin",
            userIdentifier = "9999999991"
        )
        dao.upsertFirms(
            listOf(
                FirmCacheEntity(
                    firmId = "firm_1",
                    name = "Test",
                    localCompanyId = 1,
                    role = "SUPER_ADMIN",
                    permissionsJson = """{"all":true}""",
                    updatedAt = 1L
                )
            )
        )
        val mgr = LanSyncManager(ctx, db, tokenStore)
        val repo = BuildXRepository(dao, mgr, db)
        repo.setActiveCompanyId(1)

        repo.saveFirmSettings(
            FirmSettingsEntity(
                firmKey = "firm_1",
                companyId = 1,
                enableGstBilling = false,
                roundOffMethod = "Upward",
                roundOffStep = 5,
                extraSettingsJson = """{"taxSettings":{"enableRcm":true}}"""
            )
        )

        val pending = dao.getPendingOutboxForFirm("firm_1")
        assertTrue(pending.any { it.entityType == "FIRM_SETTINGS" })
        assertTrue(pending.any { it.entityType == "SETTING_ENTRY" && it.serverEntityId?.startsWith("SET_TXN_ROUND_OFF_METHOD") == true })
        assertTrue(pending.any { it.entityType == "SETTING_ENTRY" && it.serverEntityId?.startsWith("SET_TAX_ENABLE_GST") == true })
    }

    @Test
    fun settingsBootstrap_neverOverwritesValidSettingsPrefsWithEmptyObject_unlessExplicitlyCleared() = runBlocking {
        val dao = db.buildXDao()
        val tokenStore = SecureTokenStore(ctx)
        dao.upsertFirms(
            listOf(
                FirmCacheEntity(
                    firmId = "firm_set",
                    name = "Settings Firm",
                    localCompanyId = 1,
                    role = "SUPER_ADMIN",
                    permissionsJson = """{"all":true}""",
                    updatedAt = 1L
                )
            )
        )
        val mgr = LanSyncManager(ctx, db, tokenStore)

        // 1. Incremental SETTING_ENTRY updates SETTING + Room + SettingsPrefsStore
        mgr.applyServerChangeToRoom(
            "firm_set",
            1,
            org.json.JSONObject(
                """{"entity_type":"SETTING_ENTRY","entity_id":"SET_GEN_DECIMAL_PLACES:FIRM:firm_set","payload":{"settingId":"SET_GEN_DECIMAL_PLACES","settingKey":"general.decimalPlaces","scope":"FIRM","scopeKey":"firm_set","value":3,"version":1}}"""
            )
        )
        mgr.applyServerChangeToRoom(
            "firm_set",
            1,
            org.json.JSONObject(
                """{"entity_type":"SETTING_ENTRY","entity_id":"SET_TAX_RCM_ENABLE:FIRM:firm_set","payload":{"settingId":"SET_TAX_RCM_ENABLE","settingKey":"tax.enableRcm","scope":"FIRM","scopeKey":"firm_set","value":true,"version":1}}"""
            )
        )

        val prefsAfterEntry = com.example.ui.screens.settings.SettingsPrefsStore.loadJson(ctx, "general_taxes_settings", "firm_set")
        assertEquals("3", prefsAfterEntry.optString("decimalPlaces"))
        assertTrue(prefsAfterEntry.optBoolean("enableRcm"))

        // 2. Subsequent bootstrap with empty taxSettings={} (no _cleared flag) must NOT clobber valid prefs!
        mgr.upsertFirmSettingsFromHostJson(
            "firm_set",
            1,
            org.json.JSONObject("""{"firmId":"firm_set","taxSettings":{},"partySettings":{}}"""),
            System.currentTimeMillis()
        )
        val prefsAfterEmptyBootstrap = com.example.ui.screens.settings.SettingsPrefsStore.loadJson(ctx, "general_taxes_settings", "firm_set")
        assertEquals("3", prefsAfterEmptyBootstrap.optString("decimalPlaces"))
        assertTrue(prefsAfterEmptyBootstrap.optBoolean("enableRcm"))

        // 3. Explicit _cleared=true intentionally clears the category
        mgr.upsertFirmSettingsFromHostJson(
            "firm_set",
            1,
            org.json.JSONObject("""{"firmId":"firm_set","taxSettings":{"_cleared":true}}"""),
            System.currentTimeMillis()
        )
        val prefsAfterExplicitClear = com.example.ui.screens.settings.SettingsPrefsStore.loadJson(ctx, "general_taxes_settings", "firm_set")
        assertEquals(0, prefsAfterExplicitClear.length())
    }
}
