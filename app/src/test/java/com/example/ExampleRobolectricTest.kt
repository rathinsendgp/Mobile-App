package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import com.example.data.PartyEntity
import com.example.data.PartyType
import com.example.data.StockItemEntity
import com.example.data.TagStyle
import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.ui.screens.AllPartiesScreen
import com.example.ui.screens.CreateSaleScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.PartyDetailsScreen
import com.example.ui.theme.BuildXGstTheme
import com.example.viewmodel.BuildXUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleParties(): List<PartyEntity> = (1..11).map { i ->
        PartyEntity(
            id = i.toLong(),
            name = if (i == 1) "CITY TRADERS" else if (i == 11) "SHREE PACKAGING" else "PARTY $i",
            area = "Benachity",
            partyGroup = "Regular Buyer",
            phone = "+91 98321 00234",
            gstin = "19AABCC4567D1Z8",
            creditLimit = 50000.0,
            balance = if (i == 11) 12450.0 else 5000.0 + i,
            type = if (i == 11) PartyType.PAYABLE else PartyType.RECEIVABLE,
            lastBillLabel = "Benachity • 16 Oct, 2026",
            subtitleNote = if (i == 11) "Due in 3 days" else "",
            subtitleStyle = if (i == 11) TagStyle.DANGER else TagStyle.NONE
        )
    }

    private fun sampleVouchers(): List<VoucherEntity> = listOf(
        VoucherEntity(id = 1, companyId = 0, partyId = 1, partyName = "CITY TRADERS", voucherType = VoucherType.SALE, voucherNumber = "#INV-26-27-104", amount = 8931.0, remainingBalance = 8931.0, gstPercent = 18, dateLabel = "16 Oct, 26", timeLabel = "04:30 PM", status = "OVERDUE", note = "Due: 23 Oct, 2026"),
        VoucherEntity(id = 2, companyId = 0, partyId = 1, partyName = "CITY TRADERS", voucherType = VoucherType.PAY_IN, voucherNumber = "#PI-26-27-482", amount = 12500.0, remainingBalance = 0.0, gstPercent = 0, dateLabel = "05 Oct, 26", timeLabel = "11:15 AM", status = "SETTLED", note = "UPI / Bank Transfer"),
        VoucherEntity(id = 3, companyId = 0, partyId = 1, partyName = "CITY TRADERS", voucherType = VoucherType.SALE, voucherNumber = "#INV-26-27-089", amount = 12500.0, remainingBalance = 0.0, gstPercent = 18, dateLabel = "28 Sept, 26", timeLabel = "02:45 PM", status = "PAID", note = "Cleared via #PI-482"),
        VoucherEntity(id = 4, companyId = 0, partyId = 1, partyName = "CITY TRADERS", voucherType = VoucherType.PAY_IN, voucherNumber = "#PI-26-27-312", amount = 7400.0, remainingBalance = 0.0, gstPercent = 0, dateLabel = "14 Sept, 26", timeLabel = "06:10 PM", status = "SETTLED", note = "Cheque #409122"),
        VoucherEntity(id = 5, companyId = 0, partyId = 11, partyName = "SHREE PACKAGING", voucherType = VoucherType.PURCHASE, voucherNumber = "#PUR-26-27-088", amount = 12450.0, remainingBalance = 12450.0, gstPercent = 18, dateLabel = "15 Oct, 26", timeLabel = "03:20 PM", status = "OVERDUE", note = "Due in 3 days")
    )

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("BuildX GST", appName)
    }

    @Test
    fun `all parties screen scrolls down to bottom item`() {
        val sample = sampleParties()
        val state = BuildXUiState(parties = sample, filteredParties = sample)
        composeTestRule.setContent {
            BuildXGstTheme {
                AllPartiesScreen(
                    uiState = state,
                    onBack = {},
                    onSearchChange = {},
                    onSelectFilter = {},
                    onSelectGroup = {},
                    onPartyClick = {},
                    onAddPartyClick = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("all_parties_list")
            .performScrollToNode(hasText("SHREE PACKAGING"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("SHREE PACKAGING").assertIsDisplayed()
    }

    @Test
    fun `party details screen scrolls down to fourth transaction`() {
        val parties = sampleParties()
        val vouchers = sampleVouchers().filter { it.partyName == "CITY TRADERS" }
        composeTestRule.setContent {
            BuildXGstTheme {
                PartyDetailsScreen(
                    party = parties.first(),
                    vouchers = vouchers,
                    onBack = {},
                    onEditParty = {},
                    onSaleTransactionClick = {},
                    onPaymentTransactionClick = {},
                    onTakePayment = {},
                    onAddSale = {},
                    onMarkSettled = {},
                    onShowFeedback = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("party_details_list")
            .performScrollToNode(hasText("#PI-26-27-312"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("#PI-26-27-312").assertIsDisplayed()
    }

    @Test
    fun `create sale screen scrolls down to save invoice button`() {
        val parties = sampleParties()
        val stock = listOf(StockItemEntity(id = 1, companyId = 0, name = "Serum", hsnCode = "3304", unit = "PCS", quantity = 10, salePrice = 450.0, gstRate = 18))
        composeTestRule.setContent {
            BuildXGstTheme {
                CreateSaleScreen(
                    existingVoucher = null,
                    initialParty = parties.first(),
                    allParties = parties,
                    stockItems = stock,
                    onBack = {},
                    onAddNewParty = {},
                    onEditParty = {},
                    onSaveInvoice = { _, _, _, _, _, _, _, _, _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("create_sale_scroll").performTouchInput { swipeUp() }
        composeTestRule.onNodeWithTag("save_sale_invoice_btn").performScrollTo()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("save_sale_invoice_btn").assertIsDisplayed()
    }

    @Test
    fun `dashboard screen scrolls down to recent transactions`() {
        val state = BuildXUiState(parties = sampleParties(), vouchers = sampleVouchers())
        composeTestRule.setContent {
            BuildXGstTheme {
                DashboardScreen(
                    uiState = state,
                    onOpenDrawer = {},
                    onToggleSearch = {},
                    onSearchQueryChange = {},
                    onNotificationsClick = {},
                    onShareClick = {},
                    onProfileClick = {},
                    onOpenParties = {},
                    onNavigateScreen = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("dashboard_list")
            .performScrollToNode(hasText("SHREE PACKAGING"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("SHREE PACKAGING").assertIsDisplayed()
    }
}
