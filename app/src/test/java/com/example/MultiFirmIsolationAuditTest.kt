package com.example

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.*
import com.example.domain.AndroidRbacGuard
import com.example.ui.screens.settings.SettingsPrefsStore
import com.example.viewmodel.AccountantAccessRecord
import com.example.viewmodel.BuildXViewModel
import com.example.viewmodel.PartyFilter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MultiFirmIsolationAuditTest {

    private lateinit var app: Application
    private lateinit var db: BuildXDatabase
    private lateinit var dao: BuildXDao
    private lateinit var repo: BuildXRepository

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("buildx_business_profiles", Context.MODE_PRIVATE).edit().clear().commit()
        app.getSharedPreferences("buildx_settings_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        app.getSharedPreferences("buildx_bill_scan_aliases", Context.MODE_PRIVATE).edit().clear().commit()
        db = Room.inMemoryDatabaseBuilder(app, BuildXDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.buildXDao()
        repo = BuildXRepository(dao = dao, syncManager = null, database = db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `firm deletion purges all Room tables and never reuses deleted companyId`() = runBlocking {
        // Seed Firm A (companyId = 0) and Firm B (companyId = 1)
        repo.setActiveCompanyId(0)
        val partyAId = dao.insertParty(
            PartyEntity(
                companyId = 0,
                name = "Firm A Customer",
                area = "Kolkata",
                partyGroup = "General",
                balance = 500.0,
                type = PartyType.RECEIVABLE,
                lastBillLabel = "Today"
            )
        )
        repo.setActiveCompanyId(1)
        val partyBId = dao.insertParty(
            PartyEntity(
                companyId = 1,
                name = "Firm B Customer",
                area = "Howrah",
                partyGroup = "General",
                balance = 1200.0,
                type = PartyType.RECEIVABLE,
                lastBillLabel = "Today"
            )
        )
        dao.insertStockItem(
            StockItemEntity(companyId = 1, name = "Firm B Item", hsnCode = "1001", unit = "PCS", quantity = 10, salePrice = 100.0, gstRate = 18)
        )
        val voucherBId = dao.insertVoucher(
            VoucherEntity(
                companyId = 1,
                partyId = partyBId,
                partyName = "Firm B Customer",
                voucherType = VoucherType.SALE,
                voucherNumber = "INV-B-001",
                amount = 1200.0,
                remainingBalance = 1200.0,
                dateLabel = "06 Dec 2026",
                timeLabel = "10:00 AM",
                isoDate = "2026-12-06",
                status = "UNPAID"
            )
        )
        dao.insertVoucherLineItems(
            listOf(
                VoucherLineItemEntity(
                    companyId = 1,
                    voucherId = voucherBId,
                    itemId = 1L,
                    itemName = "Firm B Item",
                    hsnCode = "1001",
                    unit = "PCS",
                    qty = 1.0,
                    rate = 1200.0,
                    taxableAmount = 1200.0,
                    gstRate = 0.0,
                    cgst = 0.0,
                    sgst = 0.0,
                    igst = 0.0,
                    totalAmount = 1200.0
                )
            )
        )
        dao.upsertFirmSettings(FirmSettingsEntity(firmKey = "local_1", companyId = 1, salePrefix = "FB-"))

        assertEquals(1, repo.getMaxUsedCompanyId())
        assertEquals(1, dao.observePartiesByCompany(1).first().size)
        assertNotNull(dao.getFirmSettings("local_1"))

        // Purge Firm B (companyId = 1, firmKey = local_1)
        repo.deleteAllDataForCompany(1, "local_1")

        // Verify Firm B is completely wiped while Firm A remains intact
        assertTrue(dao.observePartiesByCompany(1).first().isEmpty())
        assertTrue(dao.observeStockItemsByCompany(1).first().isEmpty())
        assertTrue(dao.observeVouchersByCompany(1).first().isEmpty())
        assertTrue(dao.observeLineItemsByCompany(1).first().isEmpty())
        assertNull(dao.getFirmSettings("local_1"))

        val firmAParties = dao.observePartiesByCompany(0).first()
        assertEquals(1, firmAParties.size)
        assertEquals(partyAId, firmAParties.first().id)
    }

    @Test
    fun `repository rejects cross-firm mutations on entity updates and deletes`() = runBlocking {
        // Create entities under Firm A (companyId = 0)
        repo.setActiveCompanyId(0)
        val groupA = PartyGroupEntity(
            id = dao.insertPartyGroup(PartyGroupEntity(companyId = 0, name = "Wholesale A")),
            companyId = 0,
            name = "Wholesale A"
        )
        val partyAId = dao.insertParty(
            PartyEntity(
                companyId = 0,
                name = "Alpha Traders",
                area = "Kolkata",
                partyGroup = "General",
                balance = 0.0,
                type = PartyType.RECEIVABLE,
                lastBillLabel = "Today"
            )
        )
        val partyA = dao.getPartyById(partyAId)!!
        val bankA = BankAccountEntity(
            id = dao.insertBankAccount(BankAccountEntity(companyId = 0, bankName = "HDFC A", accountNumber = "1111")),
            companyId = 0,
            bankName = "HDFC A",
            accountNumber = "1111"
        )
        val expA = ExpenseEntity(
            id = dao.insertExpense(
                ExpenseEntity(
                    companyId = 0,
                    voucherNo = "EXP-A-1",
                    isoDate = "2026-12-06",
                    category = "Rent",
                    amount = 500.0,
                    paymentMode = "CASH"
                )
            ),
            companyId = 0,
            voucherNo = "EXP-A-1",
            isoDate = "2026-12-06",
            category = "Rent",
            amount = 500.0,
            paymentMode = "CASH"
        )

        // Switch active company to Firm B (companyId = 1)
        repo.setActiveCompanyId(1)

        // Attempt to mutate or delete Firm A's entities while Firm B is active
        val (updOk, updMsg) = repo.updatePartyGroup(groupA, "Hijacked Group", isActive = true)
        assertFalse(updOk)
        assertTrue(updMsg.contains("Cross-firm"))

        val (delOk, delMsg) = repo.deletePartyGroup(groupA)
        assertFalse(delOk)
        assertTrue(delMsg.contains("Cross-firm"))

        repo.updatePartyDetails(
            existing = partyA,
            name = "Hijacked Party",
            partyGroup = "General",
            type = PartyType.RECEIVABLE,
            phone = "",
            gstin = "",
            pan = "",
            email = "",
            area = "",
            billingAddress = "",
            shippingAddress = "",
            state = "West Bengal (19)",
            openingBalance = 0.0,
            creditLimit = 0.0,
            creditPeriodDays = 0,
            note = ""
        )
        repo.deleteParty(partyA)
        repo.deleteBankAccount(bankA)
        repo.deleteExpense(expA)

        // Confirm Firm A's entities are untouched
        assertEquals("Wholesale A", dao.getPartyGroupById(groupA.id)?.name)
        assertEquals("Alpha Traders", dao.getPartyById(partyA.id)?.name)
        assertEquals("HDFC A", dao.getBankAccountById(bankA.id)?.bankName)
        assertNotNull(dao.getExpenseById(expA.id))
    }

    @Test
    fun `SettingsPrefsStore isolates non-primary firms and clears deleted firm scope`() {
        // Save settings in primary firm (local_0) and unscoped legacy key
        val primaryJson = JSONObject().put("thermalPaperSize", "58mm")
        SettingsPrefsStore.saveJson(app, "print_layout_settings", primaryJson, "local_0")

        // Secondary firm (local_1) must NOT inherit local_0's unscoped fallback
        val firm1Loaded = SettingsPrefsStore.loadJson(app, "print_layout_settings", "local_1")
        assertEquals("", firm1Loaded.optString("thermalPaperSize", ""))

        // Save distinct value for local_1
        SettingsPrefsStore.saveJson(
            app,
            "print_layout_settings",
            JSONObject().put("thermalPaperSize", "80mm"),
            "local_1"
        )
        assertEquals("80mm", SettingsPrefsStore.loadJson(app, "print_layout_settings", "local_1").optString("thermalPaperSize"))
        assertEquals("58mm", SettingsPrefsStore.loadJson(app, "print_layout_settings", "local_0").optString("thermalPaperSize"))

        // Clear local_1 scope on firm deletion
        SettingsPrefsStore.clearFirmScope(app, "local_1")
        assertEquals("", SettingsPrefsStore.loadJson(app, "print_layout_settings", "local_1").optString("thermalPaperSize", ""))
        assertEquals("58mm", SettingsPrefsStore.loadJson(app, "print_layout_settings", "local_0").optString("thermalPaperSize"))
    }

    @Test
    fun `AndroidRbacGuard fails closed when paired with null firm and maps inventory synonyms`() {
        // Paired with null firm must fail closed (false)
        assertFalse(AndroidRbacGuard.hasPermission(firm = null, isPaired = true, key = "sales.create"))
        assertTrue(AndroidRbacGuard.resolvePermissions(firm = null, isPaired = true).isEmpty())

        // Unpaired standalone mode remains full local admin
        assertTrue(AndroidRbacGuard.hasPermission(firm = null, isPaired = false, key = "sales.create"))

        // MANAGER role must pass inventory.create / inventory.edit / inventory.adjust / inventory.delete synonyms, but not staff.manage
        val managerFirm = FirmCacheEntity(
            firmId = "firm-uuid-1",
            name = "Manager Firm",
            role = "MANAGER",
            localCompanyId = 100
        )
        assertTrue(AndroidRbacGuard.hasPermission(managerFirm, isPaired = true, "inventory.create"))
        assertTrue(AndroidRbacGuard.hasPermission(managerFirm, isPaired = true, "inventory.edit"))
        assertTrue(AndroidRbacGuard.hasPermission(managerFirm, isPaired = true, "inventory.adjust"))
        assertTrue(AndroidRbacGuard.hasPermission(managerFirm, isPaired = true, "inventory.update"))
        assertTrue(AndroidRbacGuard.hasPermission(managerFirm, isPaired = true, "inventory.delete"))
        assertFalse(AndroidRbacGuard.hasPermission(managerFirm, isPaired = true, "staff.manage"))

        // BILLER role has items.view only, so inventory.create / edit / delete must fail
        val billerFirm = managerFirm.copy(role = "BILLER")
        assertFalse(AndroidRbacGuard.hasPermission(billerFirm, isPaired = true, "inventory.create"))
        assertFalse(AndroidRbacGuard.hasPermission(billerFirm, isPaired = true, "inventory.edit"))
        assertFalse(AndroidRbacGuard.hasPermission(billerFirm, isPaired = true, "inventory.delete"))

        // ADMIN role must pass staff.manage -> users.manage
        val adminFirm = managerFirm.copy(role = "ADMIN")
        assertTrue(AndroidRbacGuard.hasPermission(adminFirm, isPaired = true, "staff.manage"))
        assertTrue(AndroidRbacGuard.hasPermission(adminFirm, isPaired = true, "inventory.delete"))
    }

    @Test
    fun `ViewModel isolates firm preferences, protects primary firm, and never reuses deleted companyId`() {
        CleanResetCoordinator.markOneTimeCleanWipeDone(app)
        val vm = BuildXViewModel(app)

        // Primary firm (index 0, id 0) cannot be deleted
        vm.addCompanyProfile("Secondary Firm B", "19AAACB2222B1Z5", "9876543210")
        val stateAfterAddB = vm.snapshotControlsForTest()
        assertEquals(2, stateAfterAddB.companies.size)
        val activeCompanyB = stateAfterAddB.companies[stateAfterAddB.companyIndex]
        val firmBId = activeCompanyB.id
        assertTrue(firmBId >= 1)
        // Secondary firm should NOT inherit primary firm's email
        assertEquals("", activeCompanyB.email)

        // Trying to delete primary firm (index 0) while on Firm B (index 1) must be blocked
        vm.deleteCompanyByIndex(0)
        assertEquals(2, vm.snapshotControlsForTest().companies.size)

        // Set loyalty and accountant access in Firm B
        vm.syncLoyaltyFromSettings(enabled = false, accrualPercent = 5.5, pointValueInr = 25.0)
        vm.saveAccountantAccess(
            AccountantAccessRecord(
                id = 901L,
                name = "CA Firm B",
                firmName = "B Associates",
                email = "ca@firmb.in",
                phone = "9000011111",
                icaiMembershipNo = "123456",
                assignedFirms = listOf("Secondary Firm B"),
                permissions = setOf("reports.view"),
                auditNotes = "",
                activationToken = "TOK-B",
                isSuspended = false,
                createdAtLabel = "Today"
            )
        )
        val stateOnFirmBAfterSave = vm.snapshotControlsForTest()
        assertEquals(false, stateOnFirmBAfterSave.loyaltyEngineEnabled)
        assertEquals(1, stateOnFirmBAfterSave.accountants.size)

        // Switch back to Primary Firm A (index 0) and verify Firm B's settings did not leak into Firm A
        vm.updatePartySearch("StaleSearchQuery")
        vm.selectPartyFilter(PartyFilter.RECEIVABLE)
        vm.switchCompanyByIndex(0)

        val stateOnFirmA = vm.snapshotControlsForTest()
        assertEquals(0, stateOnFirmA.companies[stateOnFirmA.companyIndex].id)
        assertEquals("", stateOnFirmA.partySearchQuery)
        assertEquals(PartyFilter.ALL, stateOnFirmA.partyFilter)
        assertEquals(true, stateOnFirmA.loyaltyEngineEnabled)
        assertTrue(stateOnFirmA.accountants.isEmpty())

        // Delete Secondary Firm B (index 1) while on Primary Firm A (index 0)
        vm.deleteCompanyByIndex(1)
        assertEquals(1, vm.snapshotControlsForTest().companies.size)

        // Create a third firm (Firm C) and verify it gets a strictly higher ID than deleted Firm B
        vm.addCompanyProfile("Third Firm C", "19AAACC3333C1Z5", "9123456780")
        val stateAfterAddC = vm.snapshotControlsForTest()
        val firmCId = stateAfterAddC.companies[stateAfterAddC.companyIndex].id
        assertTrue("Expected firmCId ($firmCId) > deleted firmBId ($firmBId)", firmCId > firmBId)
        assertTrue(stateAfterAddC.accountants.isEmpty())
        assertEquals(true, stateAfterAddC.loyaltyEngineEnabled)
    }
}
