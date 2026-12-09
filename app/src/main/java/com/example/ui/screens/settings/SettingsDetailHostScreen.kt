package com.example.ui.screens.settings

import androidx.compose.runtime.Composable
import com.example.data.FirmSettingsEntity
import com.example.data.OfflineOutboxEntity
import com.example.data.SyncConflictEntity
import com.example.sync.LanSyncUiState
import com.example.viewmodel.BuildXUiState

@Composable
fun SettingsDetailHostScreen(
    uiState: BuildXUiState,
    lanSyncState: LanSyncUiState,
    onBackToSettingsHome: () -> Unit,
    onSwitchCompanyByIndex: (Int) -> Unit,
    onOpenAddFirmProfile: () -> Unit,
    onOpenBusinessProfile: () -> Unit,
    onOpenUsersScreen: () -> Unit,
    onOpenLoyaltyDashboard: () -> Unit,
    onSyncLoyaltyEngine: (enabled: Boolean, accrualPct: Double, pointValueInr: Double) -> Unit,
    onToggleUserManagement: ((Boolean) -> Unit)? = null,
    onUpdateFirmSettings: ((FirmSettingsEntity) -> Unit)? = null,
    onPairOrLoginLan: (String, String, String?, String, String, (Boolean, String) -> Unit) -> Unit,
    onLogoutLan: () -> Unit,
    onSyncLanNow: () -> Unit,
    onResolveLanConflictKeepServer: (SyncConflictEntity) -> Unit,
    onResolveLanConflictRetry: (SyncConflictEntity) -> Unit,
    onDiscardFailedLanOp: ((OfflineOutboxEntity) -> Unit)? = null,
    onResetLocalData: ((Boolean) -> Unit)? = null,
    onExportBackupJson: (() -> Unit)? = null,
    onExportEncryptedBackup: ((String) -> Unit)? = null,
    onRestoreBackupJson: ((String) -> Unit)? = null,
    onRestoreEncryptedBackup: ((ByteArray, String) -> Unit)? = null,
    onExportTallyXml: ((String, String, String) -> Unit)? = null,
    onExportMasterExcel: ((String, String, String) -> Unit)? = null,
    onDeleteCompany: ((Int) -> Unit)? = null,
    onShowFeedback: (String) -> Unit
) {
    when (uiState.activeSettingsCategoryId) {
        SettingsCategoryId.LAN_SYNC -> SettingsLanSyncScreen(
            lanState = lanSyncState,
            activeRole = uiState.activeFirmRole,
            onBack = onBackToSettingsHome,
            onPairOrLogin = onPairOrLoginLan,
            onLogout = onLogoutLan,
            onSyncNow = onSyncLanNow,
            onResolveConflictKeepServer = onResolveLanConflictKeepServer,
            onResolveConflictRetry = onResolveLanConflictRetry,
            onDiscardFailedOp = onDiscardFailedLanOp,
            onResetLocalData = onResetLocalData,
            onShowFeedback = onShowFeedback
        )

        SettingsCategoryId.GENERAL_TAXES -> SettingsGeneralTaxesScreen(
            activeCompany = uiState.activeCompany,
            companies = uiState.companies,
            firmSettings = uiState.activeFirmSettings,
            godowns = uiState.godowns,
            onUpdateFirmSettings = onUpdateFirmSettings,
            onBack = onBackToSettingsHome,
            onSwitchCompany = onSwitchCompanyByIndex,
            onOpenAddFirmProfile = onOpenAddFirmProfile,
            onOpenBusinessProfile = onOpenBusinessProfile,
            onOpenUsersScreen = onOpenUsersScreen,
            canToggleUserManagement = uiState.activeFirmRole.equals("OWNER", ignoreCase = true) ||
                uiState.activeFirmRole.equals("SUPER_ADMIN", ignoreCase = true) ||
                uiState.activeFirmRole.equals("ADMIN", ignoreCase = true),
            onToggleUserManagement = onToggleUserManagement,
            onExportBackupJson = onExportBackupJson,
            onExportEncryptedBackup = onExportEncryptedBackup,
            onSyncLanNow = onSyncLanNow,
            onRestoreBackupJson = onRestoreBackupJson,
            onRestoreEncryptedBackup = onRestoreEncryptedBackup,
            onDeleteCompany = onDeleteCompany,
            onShowFeedback = onShowFeedback
        )

        SettingsCategoryId.TRANSACTION -> SettingsTransactionScreen(
            companyName = uiState.activeCompany.name,
            gstin = uiState.activeCompany.gstin,
            firmSettings = uiState.activeFirmSettings,
            existingVouchers = uiState.vouchers,
            onUpdateFirmSettings = onUpdateFirmSettings,
            onBack = onBackToSettingsHome,
            onShowFeedback = onShowFeedback
        )

        SettingsCategoryId.PRINT -> SettingsPrintScreen(
            companyName = uiState.activeCompany.name,
            gstin = uiState.activeCompany.gstin,
            firmSettings = uiState.activeFirmSettings,
            companyProfile = uiState.activeCompany,
            primaryBank = uiState.bankAccounts.firstOrNull { it.isPrimary } ?: uiState.bankAccounts.firstOrNull(),
            vouchers = uiState.vouchers,
            voucherLineItems = uiState.voucherLineItems,
            parties = uiState.parties,
            stockItems = uiState.stockItems,
            onUpdateFirmSettings = onUpdateFirmSettings,
            onBack = onBackToSettingsHome,
            onShowFeedback = onShowFeedback
        )

        SettingsCategoryId.TRANSACTION_MESSAGES -> SettingsTransactionMessagesScreen(
            companyName = uiState.activeCompany.name,
            firmSettings = uiState.activeFirmSettings,
            onUpdateFirmSettings = onUpdateFirmSettings,
            onBack = onBackToSettingsHome,
            onShowFeedback = onShowFeedback
        )

        SettingsCategoryId.PARTY -> SettingsPartyScreen(
            companyName = uiState.activeCompany.name,
            gstin = uiState.activeCompany.gstin,
            totalPartiesCount = uiState.parties.size,
            initialLoyaltyEnabled = uiState.loyaltyEngineEnabled,
            initialLoyaltyAccrualPct = uiState.loyaltyAccrualPercent,
            initialLoyaltyPointValue = uiState.loyaltyPointValueInr,
            firmSettings = uiState.activeFirmSettings,
            onUpdateFirmSettings = onUpdateFirmSettings,
            onBack = onBackToSettingsHome,
            onOpenLoyaltyDashboard = onOpenLoyaltyDashboard,
            onSyncLoyaltyEngine = onSyncLoyaltyEngine,
            onShowFeedback = onShowFeedback
        )

        SettingsCategoryId.ITEM -> SettingsItemScreen(
            companyName = uiState.activeCompany.name,
            gstin = uiState.activeCompany.gstin,
            totalItemsCount = uiState.stockItems.size,
            firmSettings = uiState.activeFirmSettings,
            onUpdateFirmSettings = onUpdateFirmSettings,
            onBack = onBackToSettingsHome,
            onShowFeedback = onShowFeedback
        )

        SettingsCategoryId.SERVICE_REMINDERS -> SettingsServiceRemindersScreen(
            companyName = uiState.activeCompany.name,
            firmSettings = uiState.activeFirmSettings,
            onUpdateFirmSettings = onUpdateFirmSettings,
            onBack = onBackToSettingsHome,
            onShowFeedback = onShowFeedback
        )

        SettingsCategoryId.ACCOUNTING -> SettingsAccountingScreen(
            companyName = uiState.activeCompany.name,
            gstin = uiState.activeCompany.gstin,
            firmSettings = uiState.activeFirmSettings,
            onUpdateFirmSettings = onUpdateFirmSettings,
            onExportTallyXml = onExportTallyXml,
            onExportMasterExcel = onExportMasterExcel,
            onBack = onBackToSettingsHome,
            onShowFeedback = onShowFeedback
        )

        else -> SettingsGeneralTaxesScreen(
            activeCompany = uiState.activeCompany,
            companies = uiState.companies,
            firmSettings = uiState.activeFirmSettings,
            onUpdateFirmSettings = onUpdateFirmSettings,
            onBack = onBackToSettingsHome,
            onSwitchCompany = onSwitchCompanyByIndex,
            onOpenAddFirmProfile = onOpenAddFirmProfile,
            onOpenBusinessProfile = onOpenBusinessProfile,
            onOpenUsersScreen = onOpenUsersScreen,
            canToggleUserManagement = uiState.activeFirmRole.equals("OWNER", ignoreCase = true) ||
                uiState.activeFirmRole.equals("SUPER_ADMIN", ignoreCase = true) ||
                uiState.activeFirmRole.equals("ADMIN", ignoreCase = true),
            onToggleUserManagement = onToggleUserManagement,
            onExportBackupJson = onExportBackupJson,
            onExportEncryptedBackup = onExportEncryptedBackup,
            onSyncLanNow = onSyncLanNow,
            onRestoreBackupJson = onRestoreBackupJson,
            onRestoreEncryptedBackup = onRestoreEncryptedBackup,
            onDeleteCompany = onDeleteCompany,
            onShowFeedback = onShowFeedback
        )
    }
}
