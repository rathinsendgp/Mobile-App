package com.example

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToKey
import com.example.data.PartyEntity
import com.example.data.PartyType
import com.example.data.SalesDocMode
import com.example.data.StockItemEntity
import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.domain.DateAndSeriesUtils
import com.example.ui.components.shouldShowSyncBadge
import com.example.ui.screens.ItemMasterScreen
import com.example.ui.screens.NewSaleVoucherScreen
import com.example.ui.screens.PartyDetailsScreen
import com.example.ui.screens.RecordPaymentInScreen
import com.example.ui.theme.BuildXGstTheme
import com.example.util.WhatsAppShareHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class UiAuditAndWhatsAppFixesTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun syncBadgeVisibilityHidesLocalOnlyWhenStandaloneOffline() {
        assertFalse(shouldShowSyncBadge("LOCAL_ONLY", isLanPaired = false))
        assertFalse(shouldShowSyncBadge("", isLanPaired = false))
        assertTrue(shouldShowSyncBadge("LOCAL_ONLY", isLanPaired = true))
        assertTrue(shouldShowSyncBadge("PENDING", isLanPaired = false))
        assertTrue(shouldShowSyncBadge("FAILED", isLanPaired = false))
        assertTrue(shouldShowSyncBadge("CONFLICT", isLanPaired = false))
        assertTrue(shouldShowSyncBadge("SYNCED", isLanPaired = false))
    }

    @Test
    fun itemMasterHidesLocalOnlyAndBlankSkuPlaceholderWhenOffline() {
        val items = listOf(
            StockItemEntity(
                id = 1L,
                name = "LOUIS NEEM F/W 50ML @69",
                hsnCode = "3304",
                unit = "PCS",
                quantity = 0,
                itemCode = "—",
                salePrice = 69.0,
                gstRate = 18,
                stockQuantity = 0.0,
                syncStatus = "LOCAL_ONLY"
            ),
            StockItemEntity(
                id = 2L,
                name = "Pending Sync Item",
                hsnCode = "3304",
                unit = "PCS",
                quantity = 10,
                itemCode = "SKU-202",
                salePrice = 145.0,
                gstRate = 12,
                stockQuantity = 10.0,
                syncStatus = "PENDING"
            )
        )

        composeTestRule.setContent {
            BuildXGstTheme {
                ItemMasterScreen(
                    items = items,
                    isLanPaired = false,
                    onBack = {},
                    onItemClick = {},
                    onAddItemClick = {},
                    onAddServiceClick = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("LOUIS NEEM F/W 50ML @69").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("LOCAL ONLY").assertCountEquals(0)
        composeTestRule.onAllNodesWithText("— • ", substring = true).assertCountEquals(0)
        // Genuine non-LOCAL_ONLY sync status stays visible even when unpaired
        composeTestRule.onNodeWithText("PENDING").assertIsDisplayed()
    }

    @Test
    fun purchaseEntryScreenRendersCompactSupplierInvoiceFields() {
        val supplier = PartyEntity(
            id = 10L,
            name = "MAA DURGA STORE",
            area = "Kolkata",
            partyGroup = "Suppliers",
            phone = "9830222119",
            balance = 0.0,
            type = PartyType.PAYABLE,
            lastBillLabel = "06 Dec, 26"
        )

        composeTestRule.setContent {
            BuildXGstTheme {
                NewSaleVoucherScreen(
                    isPurchase = true,
                    docMode = SalesDocMode.PURCHASE,
                    activeCompanyName = "BLUEBIRD ENTERPRISE",
                    initialParty = supplier,
                    allParties = listOf(supplier),
                    stockItems = emptyList(),
                    onBack = {},
                    onShowFeedback = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("purchase_supplier_inv_no_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("purchase_supplier_inv_date_input").assertIsDisplayed()
    }

    @Test
    fun paymentOutRemovesDirectPartyListAndDisplaysSelectedPartyInSearchBox() {
        val preselected = PartyEntity(
            id = 5L,
            name = "APOLLO HEALTHCARE PHARM",
            area = "Kolkata",
            partyGroup = "Suppliers",
            phone = "9876543210",
            balance = 2400.0,
            type = PartyType.PAYABLE,
            lastBillLabel = "06 Dec, 26"
        )

        composeTestRule.setContent {
            BuildXGstTheme {
                RecordPaymentInScreen(
                    isPaymentOut = true,
                    initialParty = preselected,
                    allParties = listOf(preselected),
                    allVouchers = emptyList(),
                    availableGroups = listOf("All Groups", "Suppliers"),
                    onBack = {},
                    onShowFeedback = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onAllNodesWithText("Direct Party List").assertCountEquals(0)
        composeTestRule.onNodeWithTag("party_search_results_panel").assertDoesNotExist()
        composeTestRule.onNodeWithText("APOLLO HEALTHCARE PHARM").assertIsDisplayed()
    }

    @Test
    fun partyDetailsRemovesDuplicateCardMenuAndResolvesBillNumberAndPhone() {
        val party = PartyEntity(
            id = 7L,
            name = "MAA DURGA STORE",
            area = "Kolkata",
            partyGroup = "Suppliers",
            phone = "9830222119",
            whatsappPhone = "+91 98302 22119",
            balance = 1319.0,
            type = PartyType.PAYABLE,
            lastBillLabel = "06 Dec, 26"
        )
        assertEquals(
            "919830222119",
            WhatsAppShareHelper.normalizePhoneForWhatsAppDigits(WhatsAppShareHelper.resolvePartyPhone(party))
        )

        val purchaseDoc = VoucherEntity(
            id = 42L,
            partyId = 7L,
            partyName = "MAA DURGA STORE",
            voucherType = VoucherType.PURCHASE,
            voucherNumber = "TMP-999",
            officialDocNo = "PB-0002",
            amount = 1330.0,
            remainingBalance = 1319.0,
            dateLabel = "06 Dec, 26",
            timeLabel = "11:10 PM",
            status = "PARTIAL"
        )
        val expectedDocNo = DateAndSeriesUtils.resolveDisplayDocNo(purchaseDoc)
        assertEquals("PB-0002", expectedDocNo)

        composeTestRule.setContent {
            BuildXGstTheme {
                PartyDetailsScreen(
                    party = party,
                    vouchers = listOf(purchaseDoc),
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

        composeTestRule.onNodeWithTag("party_details_list").performScrollToKey(42L)
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("PB-0002").assertIsDisplayed()
        composeTestRule.onNodeWithTag("party_tx_whatsapp_42").assertIsDisplayed()
        // Only TopBar More Options exists (1 total), NOT per-card duplicate MoreVert menus
        composeTestRule.onAllNodesWithContentDescription("More Options").assertCountEquals(1)
    }
}
