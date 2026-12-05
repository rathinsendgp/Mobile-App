package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.example.data.BankAccountEntity
import com.example.data.ContraVoucherEntity
import com.example.data.EWayBillMeta
import com.example.data.ExpenseEntity
import com.example.data.PartyEntity
import com.example.data.PartyType
import com.example.data.VoucherEntity
import com.example.data.VoucherType
import com.example.ui.screens.AccountingVouchersScreen
import com.example.ui.screens.EWayBillsScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.PartyDetailsScreen
import com.example.ui.screens.PaymentInListScreen
import com.example.ui.screens.ReportPnLScreen
import com.example.ui.theme.BuildXGstTheme
import com.example.viewmodel.BuildXUiState
import com.example.viewmodel.CompanyProfile
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class AllScreensPdfPrintShareTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleCompany() = CompanyProfile(
        id = 1,
        name = "BLUEBIRD ENTERPRISE",
        email = "accounts@bluebird.in",
        phone = "9734287678",
        gstin = "19GFRTGDHY12FRSZI",
        pan = "GFRTGDHY12",
        fullAddress = "5/15, VIDYASAGAR PALLY, BENACHITY",
        city = "Durgapur",
        pincode = "713213",
        state = "West Bengal (19)"
    )

    private fun sampleParty() = PartyEntity(
        id = 10L,
        name = "NEW MAA JOGAT GOURI",
        area = "Desai Market, Durgapur",
        partyGroup = "BENACHITY",
        phone = "9830011223",
        gstin = "19AABCM1234F1Z2",
        balance = 1043.0,
        type = PartyType.RECEIVABLE,
        lastBillLabel = "04 Dec, 2026"
    )

    private fun sampleSaleVoucher() = VoucherEntity(
        id = 101L,
        companyId = 1,
        partyId = 10L,
        partyName = "NEW MAA JOGAT GOURI",
        partyGstin = "19AABCM1234F1Z2",
        voucherType = VoucherType.SALE,
        voucherNumber = "INV-001",
        dateLabel = "04 Dec, 2026",
        timeLabel = "17:29",
        amount = 1043.0,
        paidAmount = 0.0,
        remainingBalance = 1043.0,
        status = "UNPAID",
        taxableValue = 883.90,
        cgst = 79.55,
        sgst = 79.55,
        igst = 0.0
    )

    @Test
    fun partyDetailsLedgerCardsRenderDirectPdfPrintShareDeleteIcons() {
        val sale = sampleSaleVoucher()
        composeTestRule.setContent {
            BuildXGstTheme {
                PartyDetailsScreen(
                    party = sampleParty(),
                    vouchers = listOf(sale),
                    companyProfile = sampleCompany(),
                    onBack = {},
                    onEditParty = {},
                    onSaleTransactionClick = {},
                    onPaymentTransactionClick = {},
                    onTakePayment = {},
                    onAddSale = {},
                    onMarkSettled = {},
                    onDeleteVoucher = {},
                    onShowFeedback = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("party_tx_pdf_${sale.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("party_tx_print_${sale.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("party_tx_share_${sale.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("party_tx_delete_${sale.id}").assertIsDisplayed()
    }

    @Test
    fun paymentInCardsRenderDirectPdfPrintShareDeleteAndWhatsAppIcons() {
        val payIn = VoucherEntity(
            id = 201L,
            companyId = 1,
            partyId = 10L,
            partyName = "NEW MAA JOGAT GOURI",
            voucherType = VoucherType.PAY_IN,
            voucherNumber = "PI-001",
            dateLabel = "04 Dec, 2026",
            timeLabel = "10:15",
            amount = 500.0,
            paidAmount = 500.0,
            remainingBalance = 0.0,
            status = "PAID"
        )
        composeTestRule.setContent {
            BuildXGstTheme {
                PaymentInListScreen(
                    vouchers = listOf(payIn),
                    parties = listOf(sampleParty()),
                    availableGroups = listOf("BENACHITY"),
                    isPaymentOut = false,
                    companyProfile = sampleCompany(),
                    onBack = {},
                    onAddPaymentInClick = {},
                    onEditPaymentInClick = { _, _ -> },
                    onDeletePaymentInClick = {},
                    onOpenPartyLedger = {},
                    onShowFeedback = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("payment_in_pdf_${payIn.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("payment_in_print_${payIn.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("payment_in_share_${payIn.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("payment_in_delete_${payIn.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("payment_in_whatsapp_${payIn.id}").assertIsDisplayed()
    }

    @Test
    fun paymentOutCardsRenderDirectPdfPrintShareDeleteAndWhatsAppIcons() {
        val payOut = VoucherEntity(
            id = 202L,
            companyId = 1,
            partyId = 10L,
            partyName = "OJB HERBALS PVT LTD",
            voucherType = VoucherType.PAY_OUT,
            voucherNumber = "PO-001",
            dateLabel = "04 Dec, 2026",
            timeLabel = "11:30",
            amount = 2500.0,
            paidAmount = 2500.0,
            remainingBalance = 0.0,
            status = "PAID"
        )
        composeTestRule.setContent {
            BuildXGstTheme {
                PaymentInListScreen(
                    vouchers = listOf(payOut),
                    parties = listOf(sampleParty()),
                    availableGroups = listOf("BENACHITY"),
                    isPaymentOut = true,
                    companyProfile = sampleCompany(),
                    onBack = {},
                    onAddPaymentInClick = {},
                    onEditPaymentInClick = { _, _ -> },
                    onDeletePaymentInClick = {},
                    onOpenPartyLedger = {},
                    onShowFeedback = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("payment_out_pdf_${payOut.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("payment_out_print_${payOut.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("payment_out_share_${payOut.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("payment_out_delete_${payOut.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("payment_out_whatsapp_${payOut.id}").assertIsDisplayed()
    }

    @Test
    fun expensesCardsRenderDirectPdfPrintShareIcons() {
        val expense = ExpenseEntity(
            id = 301L,
            companyId = 1,
            voucherNo = "EXP-001",
            isoDate = "2026-12-04",
            category = "Office Rent",
            amount = 4500.0,
            paymentMode = "BANK",
            notes = "Dec rent"
        )
        composeTestRule.setContent {
            BuildXGstTheme {
                ExpensesScreen(
                    vouchers = emptyList(),
                    dedicatedExpenses = listOf(expense),
                    canEdit = true,
                    companyProfile = sampleCompany(),
                    onShowFeedback = {},
                    onBack = {},
                    onSaveExpense = { _, _, _, _, _ -> },
                    onDeleteExpense = {}
                )
            }
        }

        // Dedicated ExpenseEntity maps to negative voucher id (-301L) in ExpensesScreen
        composeTestRule.onNodeWithTag("expense_pdf_${-expense.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("expense_print_${-expense.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("expense_share_${-expense.id}").assertIsDisplayed()
    }

    @Test
    fun accountingVouchersContraCardRendersDirectPdfPrintShareDeleteIcons() {
        val contra = ContraVoucherEntity(
            id = 401L,
            companyId = 1,
            voucherNo = "CON-001",
            isoDate = "2026-12-04",
            fromAccount = "Cash Account",
            toAccount = "SBI Current",
            amount = 15000.0,
            narration = "Cash deposit"
        )
        composeTestRule.setContent {
            BuildXGstTheme {
                AccountingVouchersScreen(
                    companyName = "BLUEBIRD ENTERPRISE",
                    contraVouchers = listOf(contra),
                    manualJournals = emptyList(),
                    expenses = emptyList(),
                    incomes = emptyList(),
                    bankAccounts = listOf(
                        BankAccountEntity(id = 1L, companyId = 1, bankName = "SBI", accountNumber = "896532658952")
                    ),
                    onSaveContra = { _, _, _, _ -> },
                    onDeleteContra = {},
                    onSaveManualJournal = { _, _ -> },
                    onDeleteManualJournal = {},
                    onSaveExpense = { _, _, _, _ -> },
                    onDeleteExpense = {},
                    onSaveIncome = { _, _, _, _ -> },
                    onDeleteIncome = {},
                    onSaveBankAccount = { _, _, _, _, _ -> },
                    onDeleteBankAccount = {},
                    onBack = {},
                    onShowFeedback = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("contra_pdf_${contra.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("contra_print_${contra.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("contra_share_${contra.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("contra_delete_${contra.id}").assertIsDisplayed()
    }

    @Test
    fun eWayBillCardsRenderDirectPdfPrintShareIcons() {
        val ewb = VoucherEntity(
            id = 501L,
            companyId = 1,
            partyId = 10L,
            partyName = "NEW MAA JOGAT GOURI",
            voucherType = VoucherType.E_WAY_BILL,
            voucherNumber = "341298765432",
            dateLabel = "04 Dec, 2026",
            timeLabel = "05 Dec, 2026 23:59",
            amount = 65000.0,
            status = "ACTIVE",
            note = EWayBillMeta(
                docType = "Tax Invoice",
                docNumber = "INV-001",
                transportMode = "Road",
                vehicleNumber = "WB40AB1234",
                toPin = "713213",
                destinationPlace = "Durgapur",
                distanceKm = 45
            ).encode()
        )
        composeTestRule.setContent {
            BuildXGstTheme {
                EWayBillsScreen(
                    companyName = "BLUEBIRD ENTERPRISE",
                    vouchers = listOf(ewb),
                    parties = listOf(sampleParty()),
                    onBack = {},
                    onSaveEWayBill = { _, _, _, _, _, _, _, _ -> },
                    onUpdatePartB = { _, _, _, _ -> },
                    onActivateDraft = {},
                    onCancelEWayBill = {},
                    onDeleteEWayBill = {},
                    onShowFeedback = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("eway_pdf_${ewb.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("eway_print_${ewb.id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("eway_share_${ewb.id}").assertIsDisplayed()
    }

    @Test
    fun reportPnLScreenRendersRealPdfWhatsAppPrintAndExcelButtons() {
        composeTestRule.setContent {
            BuildXGstTheme {
                ReportPnLScreen(
                    uiState = BuildXUiState(
                        activeCompany = sampleCompany(),
                        vouchers = listOf(sampleSaleVoucher())
                    ),
                    onBack = {},
                    onShowFeedback = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("pnl_pdf_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pnl_whatsapp_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pnl_print_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pnl_excel_button").assertIsDisplayed()
    }
}
