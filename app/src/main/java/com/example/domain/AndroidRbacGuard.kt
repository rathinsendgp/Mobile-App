package com.example.domain

import com.example.data.FirmCacheEntity
import org.json.JSONObject

/**
 * Exact 1:1 Kotlin port of Windows Host RBAC defaults (`hostSqliteBridge.ts` + frontend key mappings).
 * Preserves granular `create` / `edit` / `delete` / `view` / `manage` permissions without
 * permissively collapsing distinct controls (e.g. sales.edit vs sales.create or purchases.delete).
 */
object AndroidRbacGuard {

    private val DEFAULT_ROLE_PERMISSIONS: Map<String, Set<String>> = mapOf(
        "SUPER_ADMIN" to setOf(
            "all", "sync.manage", "users.view", "users.manage",
            "sales.create", "sales.view", "sales.edit", "sales.delete",
            "purchases.create", "purchases.view", "purchases.edit", "purchases.delete",
            "parties.view", "parties.create", "parties.edit", "parties.delete", "parties.manage", "party_loyalty_manage",
            "items.view", "items.create", "items.edit", "items.delete", "items.manage",
            "godowns.view", "godowns.manage", "godowns.transfer", "godowns.transfer.approve", "godowns.reconcile", "godowns.reports",
            "payments.create", "payments.view", "payments.edit", "payments.delete",
            "reports.view", "accounting.manage", "settings.manage"
        ),
        "ADMIN" to setOf(
            "all", "sync.manage", "users.view", "users.manage",
            "sales.create", "sales.view", "sales.edit", "sales.delete",
            "purchases.create", "purchases.view", "purchases.edit", "purchases.delete",
            "parties.view", "parties.create", "parties.edit", "parties.delete", "parties.manage", "party_loyalty_manage",
            "items.view", "items.create", "items.edit", "items.delete", "items.manage",
            "godowns.view", "godowns.manage", "godowns.transfer", "godowns.transfer.approve", "godowns.reconcile", "godowns.reports",
            "payments.create", "payments.view", "payments.edit", "payments.delete",
            "reports.view", "accounting.manage", "settings.manage"
        ),
        "MANAGER" to setOf(
            "sync.manage",
            "sales.create", "sales.view", "sales.edit", "sales.delete",
            "purchases.create", "purchases.view", "purchases.edit", "purchases.delete",
            "parties.view", "parties.create", "parties.edit", "parties.delete", "parties.manage", "party_loyalty_manage",
            "items.view", "items.create", "items.edit", "items.delete", "items.manage",
            "godowns.view", "godowns.manage", "godowns.transfer", "godowns.transfer.approve", "godowns.reconcile", "godowns.reports",
            "payments.create", "payments.view", "payments.edit", "payments.delete",
            "reports.view"
        ),
        "BILLER" to setOf(
            "sales.create", "sales.view", "sales.edit",
            "purchases.create", "purchases.view",
            "parties.view", "parties.create", "parties.edit", "parties.manage", "party_loyalty_manage",
            "items.view",
            "payments.create", "payments.view"
        ),
        "ACCOUNTANT" to setOf(
            "sales.view", "purchases.view", "parties.view", "items.view",
            "payments.create", "payments.view", "payments.edit",
            "reports.view", "accounting.manage"
        ),
        "VIEWER" to setOf("sales.view", "purchases.view", "parties.view", "items.view", "payments.view", "reports.view")
    )

    private val PERMISSION_SYNONYMS: Map<String, List<String>> = mapOf(
        "sales.create" to listOf("sales_inv_create"),
        "sales.edit" to listOf("sales_inv_edit"),
        "sales.delete" to listOf("sales_inv_delete"),
        "sales.view" to listOf("sales_inv_view"),
        "purchases.create" to listOf("pur_bill_create"),
        "purchases.edit" to listOf("pur_bill_edit"),
        "purchases.delete" to listOf("pur_bill_delete"),
        "purchases.view" to listOf("pur_bill_view"),
        "payments.create" to listOf("pay_in_create", "pay_out_create"),
        "payments.edit" to listOf("pay_in_edit", "pay_out_edit"),
        "payments.delete" to listOf("pay_in_delete", "pay_out_delete"),
        "payments.view" to listOf("pay_in_view", "pay_out_view"),
        "parties.create" to listOf("party_create", "parties.manage"),
        "parties.edit" to listOf("party_edit", "parties.manage", "party_loyalty_manage"),
        "parties.delete" to listOf("party_delete", "parties.manage"),
        "parties.view" to listOf("party_view"),
        "parties.manage" to listOf("party_create", "party_edit"),
        "items.create" to listOf("item_create", "items.manage", "inventory.manage", "inv_item_add"),
        "items.edit" to listOf("item_edit", "items.manage", "inventory.manage", "inv_item_edit"),
        "items.delete" to listOf("item_delete", "items.manage", "inventory.manage", "inv_item_delete"),
        "items.view" to listOf("item_view", "inv_item_view"),
        "inventory.create" to listOf("items.create", "item_create", "items.manage", "inventory.manage", "inv_item_add"),
        "inventory.edit" to listOf("items.edit", "item_edit", "items.manage", "inventory.manage", "inv_item_edit"),
        "inventory.delete" to listOf("items.delete", "item_delete", "items.manage", "inventory.manage", "inv_item_delete"),
        "inventory.adjust" to listOf("items.edit", "items.manage", "inventory.manage", "inv_adj_entry"),
        "inventory.update" to listOf("inventory.adjust", "items.edit", "items.manage", "inventory.manage"),
        "godowns.view" to listOf("inv_godown_manage", "inv_item_view", "items.view", "inventory.manage"),
        "godowns.manage" to listOf("inv_godown_manage", "i11", "t02", "inventory.manage"),
        "godowns.transfer" to listOf("inv_godown_transfer", "i09", "inventory.manage"),
        "godowns.transfer.approve" to listOf("inv_godown_transfer_approve", "inv_godown_transfer", "inventory.manage"),
        "godowns.reconcile" to listOf("inv_godown_reconcile", "inv_adj_entry", "inventory.adjust", "inventory.manage"),
        "godowns.reports" to listOf("inv_godown_report", "reports.view", "rep_stock_view"),
        "reports.view" to listOf("report_view", "rep_sales_view", "rep_gst_view", "rep_stock_view"),
        "settings.manage" to listOf("settings_general", "settings_tax", "settings_print"),
        "users.manage" to listOf("settings_staff_manage", "users_manage", "staff.manage"),
        "staff.manage" to listOf("users.manage", "settings_staff_manage", "users_manage"),
        "users.view" to listOf("settings_staff_view", "users.manage")
    )

    fun resolvePermissions(firm: FirmCacheEntity?, isPaired: Boolean): Map<String, Boolean> {
        if (!isPaired) {
            return mapOf("all" to true)
        }
        if (firm == null) {
            return emptyMap()
        }
        val role = firm.role.trim().uppercase()
        val result = mutableMapOf<String, Boolean>()
        DEFAULT_ROLE_PERMISSIONS[role].orEmpty().forEach { result[it] = true }
        try {
            if (firm.permissionsJson.trim().startsWith("{")) {
                val obj = JSONObject(firm.permissionsJson)
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    result[k] = obj.optBoolean(k, result[k] ?: false)
                }
            }
        } catch (_: Exception) {
        }
        return result
    }

    fun hasPermission(firm: FirmCacheEntity?, isPaired: Boolean, key: String): Boolean {
        if (!isPaired) return true
        if (firm == null) return false
        val role = firm.role.trim().uppercase()
        if (role == "SUPER_ADMIN" || role == "ADMIN") return true
        val perms = resolvePermissions(firm, true)
        if (perms["all"] == true) return true
        if (perms.containsKey(key)) return perms[key] == true
        val aliases = PERMISSION_SYNONYMS[key].orEmpty()
        for (alias in aliases) {
            if (perms.containsKey(alias)) return perms[alias] == true
        }
        return false
    }

    fun canCreateSale(firm: FirmCacheEntity?, isPaired: Boolean): Boolean =
        hasPermission(firm, isPaired, "sales.create")

    fun canEditSale(firm: FirmCacheEntity?, isPaired: Boolean): Boolean =
        hasPermission(firm, isPaired, "sales.edit")

    fun canDeleteSale(firm: FirmCacheEntity?, isPaired: Boolean): Boolean =
        hasPermission(firm, isPaired, "sales.delete")

    fun canCreatePurchase(firm: FirmCacheEntity?, isPaired: Boolean): Boolean =
        hasPermission(firm, isPaired, "purchases.create")

    fun canDeletePurchase(firm: FirmCacheEntity?, isPaired: Boolean): Boolean =
        hasPermission(firm, isPaired, "purchases.delete")

    fun canCreatePayment(firm: FirmCacheEntity?, isPaired: Boolean): Boolean =
        hasPermission(firm, isPaired, "payments.create")

    fun canDeletePayment(firm: FirmCacheEntity?, isPaired: Boolean): Boolean =
        hasPermission(firm, isPaired, "payments.delete")

    fun canManageParties(firm: FirmCacheEntity?, isPaired: Boolean): Boolean =
        hasPermission(firm, isPaired, "parties.manage") ||
            hasPermission(firm, isPaired, "parties.create") ||
            hasPermission(firm, isPaired, "parties.edit")

    fun canDeleteParties(firm: FirmCacheEntity?, isPaired: Boolean): Boolean =
        hasPermission(firm, isPaired, "parties.delete")

    fun canManageItems(firm: FirmCacheEntity?, isPaired: Boolean): Boolean =
        hasPermission(firm, isPaired, "items.manage") ||
            hasPermission(firm, isPaired, "items.create") ||
            hasPermission(firm, isPaired, "items.edit")

    fun canViewReports(firm: FirmCacheEntity?, isPaired: Boolean): Boolean =
        hasPermission(firm, isPaired, "reports.view")

    fun isReadOnly(firm: FirmCacheEntity?, isPaired: Boolean): Boolean {
        if (!isPaired || firm == null) return false
        return !canCreateSale(firm, true) &&
            !canCreatePurchase(firm, true) &&
            !canCreatePayment(firm, true) &&
            !canManageItems(firm, true) &&
            !canManageParties(firm, true)
    }
}
