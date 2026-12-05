package com.example

import com.example.data.BuildXDao
import com.example.data.BuildXRepository
import com.example.data.PartyEntity
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy
import kotlinx.coroutines.runBlocking

/**
 * Verifies Android Party Deletion Protection and active voucher status consistency
 * matching Windows `setPartyMasterDeleted` rules:
 * 1. Active Sale Invoice / Purchase Bill / Payment blocks Party deletion.
 * 2. Non-zero outstanding balance blocks Party deletion.
 * 3. Deleted/cancelled vouchers + zero balance ALLOW Party deletion.
 */
class Phase14PartySaleConsistencyTest {

    private fun stubDao(activeVoucherCount: Int): BuildXDao {
        return Proxy.newProxyInstance(
            BuildXDao::class.java.classLoader,
            arrayOf(BuildXDao::class.java)
        ) { _, method, _ ->
            when (method.name) {
                "countActiveVouchersForParty" -> activeVoucherCount
                else -> 0
            }
        } as BuildXDao
    }

    private fun devAgency(balance: Double): PartyEntity = PartyEntity(
        id = 101L,
        companyId = 1,
        name = "DEV AGENCY (PLUM)",
        phone = "9832104567",
        area = "West Bengal",
        partyGroup = "PLUM",
        type = "BOTH",
        balance = balance,
        lastBillLabel = "2026-12-03"
    )

    @Test
    fun testActiveSaleInvoiceBlocksPartyDeletion() = runBlocking {
        val repo = BuildXRepository(stubDao(activeVoucherCount = 1))
        val reason = repo.checkPartyDeletionProtection(devAgency(balance = 118.0))
        assertNotNull("Party with active INV-001 (₹118) must be blocked", reason)
        assertTrue(reason!!.contains("DELETION BLOCKED"))
        assertTrue(reason.contains("1 active financial transaction"))
        assertTrue(reason.contains("118.00"))
    }

    @Test
    fun testOutstandingBalanceAloneBlocksPartyDeletion() = runBlocking {
        val repo = BuildXRepository(stubDao(activeVoucherCount = 0))
        val reason = repo.checkPartyDeletionProtection(devAgency(balance = 118.0))
        assertNotNull("Party with non-zero outstanding balance must be blocked", reason)
        assertTrue(reason!!.contains("DELETION BLOCKED"))
        assertTrue(reason.contains("118.00"))
    }

    @Test
    fun testZeroActiveVouchersAndZeroBalanceAllowsPartyDeletion() = runBlocking {
        val repo = BuildXRepository(stubDao(activeVoucherCount = 0))
        val reason = repo.checkPartyDeletionProtection(devAgency(balance = 0.0))
        assertNull("Party with 0 active transactions (after INV-001 cancelled/deleted) and ₹0.00 balance must be deletable", reason)
    }
}
