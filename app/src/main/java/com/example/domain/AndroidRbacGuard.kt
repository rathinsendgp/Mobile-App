package com.example.domain

import com.example.data.FirmCacheEntity
import org.json.JSONObject

/**
 * Exact 1:1 Kotlin port of Windows Host RBAC defaults (`hostSqliteBridge.ts:131-138`).
 * Prevents restricted roles (e.g. VIEWER) from queuing mutations offline that would be
 * rejected with HTTP 403 on the Windows Host.
 */
object AndroidRbacGuard {

    private val DEFAULT_ROLE_PERMISSIONS: Map<String, Set<String>> = mapOf(
        "SUPER_ADMIN" to setOf("all", "sync.manage", "users.manage", "sales.create", "sales.view", "sales.delete", "purchases.create", "purchases.view", "parties.view", "parties.manage", "items.view", "items.manage", "payments.create", "payments.view", "reports.view", "settings.manage"),
        "ADMIN" to setOf("all", "sync.manage", "users.manage", "sales.create", "sales.view", "sales.delete", "purchases.create", "purchases.view", "parties.view", "parties.manage", "items.view", "items.manage", "payments.create", "payments.view", "reports.view", "settings.manage"),
        "MANAGER" to setOf("sync.manage", "sales.create", "sales.view", "sales.delete", "purchases.create", "purchases.view", "parties.view", "parties.manage", "items.view", "items.manage", "payments.create", "payments.view", "reports.view"),
        "BILLER" to setOf("sales.create", "sales.view", "parties.view", "items.view", "payments.create", "payments.view"),
        "ACCOUNTANT" to setOf("sales.view", "purchases.view", "parties.view", "items.view", "payments.view", "reports.view"),
        "VIEWER" to setOf("sales.view", "parties.view", "items.view", "reports.view")
    )

    fun resolvePermissions(firm: FirmCacheEntity?, isPaired: Boolean): Map<String, Boolean> {
        if (!isPaired || firm == null) {
            return mapOf("all" to true)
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
        if (!isPaired || firm == null) return true
        val role = firm.role.trim().uppercase()
        if (role == "SUPER_ADMIN" || role == "ADMIN") return true
        val perms = resolvePermissions(firm, true)
        return perms["all"] == true || perms[key] == true
    }

    fun canCreateSale(firm: FirmCacheEntity?, isPaired: Boolean): Boolean =
        hasPermission(firm, isPaired, "sales.create")

    fun canDeleteSale(firm: FirmCacheEntity?, isPaired: Boolean): Boolean =
        hasPermission(firm, isPaired, "sales.delete")

    fun canCreatePurchase(firm: FirmCacheEntity?, isPaired: Boolean): Boolean =
        hasPermission(firm, isPaired, "purchases.create")

    fun canCreatePayment(firm: FirmCacheEntity?, isPaired: Boolean): Boolean =
        hasPermission(firm, isPaired, "payments.create")

    fun canManageParties(firm: FirmCacheEntity?, isPaired: Boolean): Boolean =
        hasPermission(firm, isPaired, "parties.manage") || hasPermission(firm, isPaired, "sales.create")

    fun canManageItems(firm: FirmCacheEntity?, isPaired: Boolean): Boolean =
        hasPermission(firm, isPaired, "items.manage")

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
