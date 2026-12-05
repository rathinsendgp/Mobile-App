package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.data.LoyaltyCustomerAccount
import com.example.data.PartyEntity
import com.example.data.PartyType
import com.example.data.SalesDocMode
import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.domain.DateAndSeriesUtils
import com.example.ui.screens.LoyaltyPointsScreen
import com.example.ui.screens.PaymentInListScreen
import com.example.ui.screens.SaleInvoicesScreen
import com.example.ui.screens.StaffManagementScreen
import com.example.ui.theme.BuildXGstTheme
import com.example.viewmodel.StaffMember
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TransactionListContinuousScrollTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun buildParties(): List<PartyEntity> = listOf(
        PartyEntity(
            id = 1L,
            name = "BENGAL SUPPLIERS",
            area = "Durgapur",
            partyGroup = "Wholesale",
            phone = "9832100001",
            gstin = "19AABCB1234F1Z5",
            balance = 25000.0,
            type = PartyType.PAYABLE,
            lastBillLabel = "15 Nov, 26"
        ),
        PartyEntity(
            id = 2L,
            name = "CITY RETAILERS",
            area = "Kolkata",
            partyGroup = "Retail",
            phone = "9832100002",
            gstin = "19AACCC5678G1Z2",
            balance = 15000.0,
            type = PartyType.RECEIVABLE,
            lastBillLabel = "15 Nov, 26"
        )
    )

    private fun buildVouchers(
        count: Int,
        voucherType: String,
        prefix: String
    ): List<VoucherEntity> = (1..count).map { idx ->
        val isWholesale = idx % 2 == 1
        val partyId = if (isWholesale) 1L else 2L
        val partyName = if (isWholesale) "BENGAL SUPPLIERS" else "CITY RETAILERS"
        val (status, remaining) = when (idx % 3) {
            0 -> "PAID" to 0.0
            1 -> "PARTIAL" to 400.0
            else -> "OVERDUE" to 1000.0
        }
        VoucherEntity(
            id = idx.toLong(),
            companyId = 0,
            partyId = partyId,
            partyName = partyName,
            voucherType = voucherType,
            voucherNumber = "#$prefix-${idx.toString().padStart(4, '0')}",
            amount = 1000.0,
            remainingBalance = remaining,
            gstPercent = 18,
            dateLabel = DateAndSeriesUtils.todayDisplayDate(),
            isoDate = DateAndSeriesUtils.todayIsoDate(),
            timeLabel = "11:00 AM",
            status = status,
            note = "Record #$idx"
        )
    }

    @Test
    fun purchaseBills_over100Records_scrollsContinuouslyWithoutPaginationControls() {
        val parties = buildParties()
        val bills = buildVouchers(125, VoucherType.PURCHASE, "PB")

        composeTestRule.setContent {
            BuildXGstTheme {
                SaleInvoicesScreen(
                    docMode = SalesDocMode.PURCHASE,
                    companyName = "BLUEBIRD ENTERPRISE",
                    vouchers = bills,
                    parties = parties,
                    availableGroups = listOf("All Groups", "Wholesale", "Retail"),
                    onBack = {},
                    onAddSaleClick = {},
                    onEditInvoiceClick = {},
                    onRecordPaymentClick = {},
                    onShowFeedback = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Verify all pagination controls are completely removed
        composeTestRule.onAllNodesWithText("Jump to page:", substring = true).assertCountEquals(0)
        composeTestRule.onAllNodesWithText("Showing ", substring = true).assertCountEquals(0)
        composeTestRule.onAllNodesWithText("Show:").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("Prev").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("Next").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("Go").assertCountEquals(0)
        composeTestRule.onNodeWithContentDescription("Previous page").assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription("Next page").assertDoesNotExist()

        // Verify total count badge and newest record at top
        composeTestRule.onNodeWithText("125 Total").assertIsDisplayed()
        composeTestRule.onNodeWithText("#PB-0125").assertIsDisplayed()

        // Scroll past old page limits (20/50/100) to middle and oldest records
        composeTestRule.onNodeWithTag("sale_invoices_list")
            .performScrollToNode(hasText("#PB-0060"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("#PB-0060").assertIsDisplayed()

        composeTestRule.onNodeWithTag("sale_invoices_list")
            .performScrollToNode(hasText("#PB-0001"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("#PB-0001").assertIsDisplayed()
    }

    @Test
    fun purchaseBills_searchStatusAndGroupFiltersWorkAcrossOver100Records() {
        val parties = buildParties()
        val bills = buildVouchers(120, VoucherType.PURCHASE, "PB")

        composeTestRule.setContent {
            BuildXGstTheme {
                SaleInvoicesScreen(
                    docMode = SalesDocMode.PURCHASE,
                    companyName = "BLUEBIRD ENTERPRISE",
                    vouchers = bills,
                    parties = parties,
                    availableGroups = listOf("All Groups", "Wholesale", "Retail"),
                    onBack = {},
                    onAddSaleClick = {},
                    onEditInvoiceClick = {},
                    onRecordPaymentClick = {},
                    onShowFeedback = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Filter by Overdue status chip (idx % 3 == 2 -> 40 bills)
        composeTestRule.onNodeWithTag("sale_tab_overdue").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("#PB-0119").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("#PB-0120").assertCountEquals(0)

        // Filter by Partially Paid chip (idx % 3 == 1 -> 40 bills)
        composeTestRule.onNodeWithTag("sale_tab_partial").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("#PB-0118").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("#PB-0119").assertCountEquals(0)

        // Filter by Fully Paid chip (idx % 3 == 0 -> 40 bills)
        composeTestRule.onNodeWithTag("sale_tab_settled").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("#PB-0120").assertIsDisplayed()

        // Switch back to All and filter by Party Group ("Wholesale" -> odd indices)
        composeTestRule.onNodeWithTag("sale_tab_all").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("sale_group_dropdown").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Wholesale").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("#PB-0119").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("#PB-0120").assertCountEquals(0)

        // Search for an old record (#PB-0005) that would previously be buried on page 6
        composeTestRule.onNodeWithTag("sale_invoices_search_input").performTextInput("PB-0005")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("#PB-0005").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("#PB-0119").assertCountEquals(0)
    }

    @Test
    fun purchaseBills_liveSyncUpdatesListOrderAndPreventsDuplicates() {
        val parties = buildParties()
        var vouchersState by mutableStateOf(buildVouchers(110, VoucherType.PURCHASE, "PB"))

        composeTestRule.setContent {
            BuildXGstTheme {
                SaleInvoicesScreen(
                    docMode = SalesDocMode.PURCHASE,
                    companyName = "BLUEBIRD ENTERPRISE",
                    vouchers = vouchersState,
                    parties = parties,
                    availableGroups = listOf("All Groups", "Wholesale", "Retail"),
                    onBack = {},
                    onAddSaleClick = {},
                    onEditInvoiceClick = {},
                    onRecordPaymentClick = {},
                    onShowFeedback = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("110 Total").assertIsDisplayed()
        composeTestRule.onNodeWithText("#PB-0110").assertIsDisplayed()

        // Simulate Live Sync pushing a new transaction + a duplicate-ID row
        val liveSyncedNew = VoucherEntity(
            id = 111L,
            companyId = 0,
            partyId = 1L,
            partyName = "BENGAL SUPPLIERS",
            voucherType = VoucherType.PURCHASE,
            voucherNumber = "#PB-LIVE-0111",
            amount = 4500.0,
            remainingBalance = 4500.0,
            gstPercent = 18,
            dateLabel = DateAndSeriesUtils.todayDisplayDate(),
            isoDate = DateAndSeriesUtils.todayIsoDate(),
            timeLabel = "12:15 PM",
            status = "OVERDUE",
            note = "Synced from Windows Host"
        )
        vouchersState = vouchersState + liveSyncedNew + liveSyncedNew

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("111 Total").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("#PB-LIVE-0111").assertCountEquals(1)
        composeTestRule.onNodeWithText("#PB-LIVE-0111").assertIsDisplayed()
    }

    @Test
    fun salesInvoicesAndOtherTransactionModes_scrollPast100RecordsWithoutPagination() {
        val parties = buildParties()
        val modes = listOf(
            SalesDocMode.SALE to "INV",
            SalesDocMode.SALE_ORDER to "SO",
            SalesDocMode.PURCHASE_ORDER to "PO",
            SalesDocMode.CREDIT_NOTE to "CN",
            SalesDocMode.DEBIT_NOTE to "DN"
        )

        var activeMode by mutableStateOf(modes.first().first)
        var activeVouchers by mutableStateOf(buildVouchers(105, modes.first().first.voucherType, modes.first().second))

        composeTestRule.setContent {
            BuildXGstTheme {
                SaleInvoicesScreen(
                    docMode = activeMode,
                    companyName = "BLUEBIRD ENTERPRISE",
                    vouchers = activeVouchers,
                    parties = parties,
                    availableGroups = listOf("All Groups", "Wholesale", "Retail"),
                    onBack = {},
                    onAddSaleClick = {},
                    onEditInvoiceClick = {},
                    onRecordPaymentClick = {},
                    onShowFeedback = {}
                )
            }
        }

        modes.forEach { (mode, prefix) ->
            activeMode = mode
            activeVouchers = buildVouchers(105, mode.voucherType, prefix)
            composeTestRule.waitForIdle()

            composeTestRule.onAllNodesWithText("Jump to page:", substring = true).assertCountEquals(0)
            composeTestRule.onAllNodesWithText("Prev").assertCountEquals(0)
            composeTestRule.onAllNodesWithText("Next").assertCountEquals(0)
            composeTestRule.onNodeWithText("105 Total").assertIsDisplayed()

            composeTestRule.onNodeWithTag("sale_invoices_list")
                .performScrollToNode(hasText("#$prefix-0001"))
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithText("#$prefix-0001").assertIsDisplayed()
        }
    }

    @Test
    fun paymentInAndPaymentOutLists_scrollContinuouslyPast100Records() {
        val parties = buildParties()
        val payInVouchers = buildVouchers(110, VoucherType.PAY_IN, "PI")

        composeTestRule.setContent {
            BuildXGstTheme {
                PaymentInListScreen(
                    vouchers = payInVouchers,
                    parties = parties,
                    availableGroups = listOf("All Groups", "Wholesale", "Retail"),
                    isPaymentOut = false,
                    onBack = {},
                    onAddPaymentInClick = {},
                    onEditPaymentInClick = { _, _ -> },
                    onDeletePaymentInClick = {},
                    onOpenPartyLedger = {},
                    onShowFeedback = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodesWithText("Jump to page:", substring = true).assertCountEquals(0)
        composeTestRule.onNodeWithTag("payment_in_list_lazy")
            .performScrollToNode(hasText("#PI-0110"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("#PI-0110").assertIsDisplayed()
    }

    @Test
    fun loyaltyAndStaffScreens_haveNoPaginationControls() {
        val accounts = (1..28).map { i ->
            LoyaltyCustomerAccount(
                partyId = i.toLong(),
                partyName = "LOYALTY CUSTOMER $i",
                area = "Kolkata",
                partyGroup = "Retail",
                phone = "9800000${i.toString().padStart(3, '0')}",
                gstin = "",
                accountCode = "LYL-${i.toString().padStart(3, '0')}",
                tier = "Gold",
                isActive = true,
                earnedPoints = 100 + i,
                redeemedPoints = 10,
                transactions = emptyList()
            )
        }

        var showStaff by mutableStateOf(false)
        val staff = (1..15).map { i ->
            StaffMember(
                id = i.toLong(),
                name = "STAFF OPERATOR $i",
                emailOrOrg = "staff$i@buildx.in",
                empCode = "EMP-${i.toString().padStart(3, '0')}",
                role = "Billing Ops",
                phone = "9830000${i.toString().padStart(3, '0')}",
                accessScope = "Branch",
                branch = "Main Branch",
                authSummary = "Active",
                statusBadge = "Active"
            )
        }

        composeTestRule.setContent {
            BuildXGstTheme {
                if (!showStaff) {
                    LoyaltyPointsScreen(
                        accounts = accounts,
                        engineEnabled = true,
                        accrualPercent = 1.0,
                        pointValueInr = 1.0,
                        onBack = {},
                        onOpenCustomerDetail = {},
                        onCreditOrRedeemPoints = { _, _, _, _ -> },
                        onTogglePartyActive = {},
                        onToggleGlobalEngine = {},
                        onUpdateSettings = { _, _ -> },
                        onShowFeedback = {}
                    )
                } else {
                    StaffManagementScreen(
                        companyName = "BLUEBIRD ENTERPRISE",
                        staffMembers = staff,
                        onBack = {},
                        onOpenProfile = {},
                        onOpenAddStaffWizard = {},
                        onOpenEditStaffWizard = {},
                        onSaveStaff = {},
                        onToggleSuspend = {},
                        onDeleteStaff = {},
                        onShowFeedback = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodesWithText("Per Page:", substring = true).assertCountEquals(0)
        composeTestRule.onNodeWithContentDescription("Previous Page").assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription("Next Page").assertDoesNotExist()

        showStaff = true
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodesWithText("Page 1 of", substring = true).assertCountEquals(0)
        composeTestRule.onNodeWithContentDescription("Previous Page").assertDoesNotExist()
        composeTestRule.onNodeWithContentDescription("Next Page").assertDoesNotExist()
    }
}
