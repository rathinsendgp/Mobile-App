package com.example.sync

import android.content.Context
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore AES-256-GCM encrypted store for JWT tokens,
 * Host URL, TLS certificate pin, and persistent Android Device UUID.
 */
class SecureTokenStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getOrCreateDeviceUuid(): String {
        val existing = prefs.getString(KEY_DEVICE_UUID, null)
        if (!existing.isNullOrBlank()) return existing
        val created = "DEV-AND-${UUID.randomUUID().toString().replace("-", "").take(12).uppercase()}"
        prefs.edit().putString(KEY_DEVICE_UUID, created).apply()
        return created
    }

    fun getDeviceName(): String {
        val saved = prefs.getString(KEY_DEVICE_NAME, null)
        if (!saved.isNullOrBlank()) return saved
        val model = "${Build.MANUFACTURER ?: "Android"} ${Build.MODEL ?: "Device"}".trim()
        return model.ifBlank { "Android Counter Device" }
    }

    fun setDeviceName(name: String) {
        prefs.edit().putString(KEY_DEVICE_NAME, name.trim()).apply()
    }

    fun getHostUrl(): String = readProtectedString(KEY_HOST_URL)
    fun getCloudUrl(): String = readProtectedString(KEY_CLOUD_URL)
    fun setCloudUrl(cloudUrl: String) {
        val editor = prefs.edit()
        writeProtectedString(KEY_CLOUD_URL, cloudUrl.trim().trimEnd('/'), editor)
        editor.apply()
    }
    fun getCertFingerprint(): String = readProtectedString(KEY_CERT_FP)
    fun getActiveFirmId(): String = prefs.getString(KEY_FIRM_ID, "") ?: ""
    fun getActiveFirmName(): String = prefs.getString(KEY_FIRM_NAME, "") ?: ""
    fun getUserName(): String = prefs.getString(KEY_USER_NAME, "") ?: ""
    fun getUserIdentifier(): String = prefs.getString(KEY_USER_IDENTIFIER, "") ?: ""

    /** Encrypts arbitrary sensitive strings (e.g., queued credentials, activation tokens) with Keystore AES-256-GCM. */
    fun encryptString(plain: String): String {
        if (plain.isEmpty()) return ""
        return encrypt(plain)
    }

    /** Decrypts a `GCM:`-prefixed string produced by [encryptString]; returns null on failure or tampering. */
    fun decryptString(stored: String?): String? = decrypt(stored)

    fun getAccessToken(): String = readToken(KEY_ACCESS_TOKEN)
    fun getRefreshToken(): String = readToken(KEY_REFRESH_TOKEN)

    fun isPairedAndAuthenticated(): Boolean =
        (getHostUrl().isNotBlank() || getCloudUrl().isNotBlank()) && getAccessToken().isNotBlank() && getActiveFirmId().isNotBlank()

    fun saveSession(
        hostUrl: String,
        certFingerprint: String,
        accessToken: String,
        refreshToken: String,
        firmId: String,
        firmName: String,
        userName: String,
        userIdentifier: String
    ) {
        val editor = prefs.edit()
            .putString(KEY_FIRM_ID, firmId.trim())
            .putString(KEY_FIRM_NAME, firmName.trim())
            .putString(KEY_USER_NAME, userName.trim())
            .putString(KEY_USER_IDENTIFIER, userIdentifier.trim())
        writeProtectedString(KEY_HOST_URL, hostUrl.trim().trimEnd('/'), editor)
        writeProtectedString(KEY_CERT_FP, certFingerprint.trim(), editor)
        writeToken(KEY_ACCESS_TOKEN, accessToken, editor)
        writeToken(KEY_REFRESH_TOKEN, refreshToken, editor)
        editor.apply()
    }

    fun updateTokens(accessToken: String, refreshToken: String? = null) {
        val editor = prefs.edit()
        writeToken(KEY_ACCESS_TOKEN, accessToken, editor)
        if (!refreshToken.isNullOrBlank()) {
            writeToken(KEY_REFRESH_TOKEN, refreshToken, editor)
        }
        editor.apply()
    }

    fun updateActiveFirm(firmId: String, firmName: String) {
        prefs.edit()
            .putString(KEY_FIRM_ID, firmId.trim())
            .putString(KEY_FIRM_NAME, firmName.trim())
            .apply()
    }

    fun clearAuthTokensOnly() {
        clearRobolectricMemoryTokens()
        prefs.edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .apply()
    }

    fun clearAllPairing() {
        clearRobolectricMemoryTokens()
        prefs.edit()
            .remove(KEY_HOST_URL)
            .remove(KEY_CERT_FP)
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_FIRM_ID)
            .remove(KEY_FIRM_NAME)
            .remove(KEY_USER_NAME)
            .remove(KEY_USER_IDENTIFIER)
            .apply()
    }

    private fun isRobolectricRuntime(): Boolean =
        Build.FINGERPRINT.equals("robolectric", ignoreCase = true)

    private fun robolectricMap(): MutableMap<String, String> = synchronized(robolectricStoreLock) {
        robolectricMemoryStore.getOrPut(appContext) { mutableMapOf() }
    }

    private fun clearRobolectricMemoryTokens() {
        if (!isRobolectricRuntime()) return
        synchronized(robolectricStoreLock) {
            robolectricMemoryStore[appContext]?.clear()
        }
    }

    private fun writeToken(
        key: String,
        plain: String,
        editor: android.content.SharedPreferences.Editor
    ) {
        if (plain.isEmpty()) {
            editor.remove(key)
            if (isRobolectricRuntime()) robolectricMap().remove(key)
            return
        }
        val encrypted = encrypt(plain)
        if (encrypted.startsWith("GCM:")) {
            editor.putString(key, encrypted)
            if (isRobolectricRuntime()) robolectricMap().remove(key)
        } else if (isRobolectricRuntime()) {
            // Robolectric JVM lacks AndroidKeyStore: keep tokens strictly in-memory for tests, never on disk
            robolectricMap()[key] = plain
            editor.remove(key)
        } else {
            // Fail closed on real Android devices: never persist plaintext tokens
            editor.remove(key)
        }
    }

    private fun writeProtectedString(
        key: String,
        plain: String,
        editor: android.content.SharedPreferences.Editor
    ) {
        if (plain.isEmpty()) {
            editor.remove(key)
            if (isRobolectricRuntime()) robolectricMap().remove(key)
            return
        }
        val encrypted = encrypt(plain)
        if (encrypted.startsWith("GCM:")) {
            editor.putString(key, encrypted)
            if (isRobolectricRuntime()) robolectricMap().remove(key)
        } else if (isRobolectricRuntime()) {
            robolectricMap()[key] = plain
            editor.remove(key)
        } else {
            editor.remove(key)
        }
    }

    private fun readProtectedString(key: String): String {
        val stored = prefs.getString(key, null)
        if (!stored.isNullOrEmpty()) {
            if (stored.startsWith("GCM:")) {
                return decrypt(stored).orEmpty()
            }
            // Legacy pre-hardening plaintext migration: return value cleanly
            return stored
        }
        if (isRobolectricRuntime()) {
            return synchronized(robolectricStoreLock) {
                robolectricMemoryStore[appContext]?.get(key).orEmpty()
            }
        }
        return ""
    }

    private fun readToken(key: String): String {
        val stored = prefs.getString(key, null)
        val decrypted = decrypt(stored)
        if (!decrypted.isNullOrEmpty()) return decrypted
        if (isRobolectricRuntime()) {
            return synchronized(robolectricStoreLock) {
                robolectricMemoryStore[appContext]?.get(key).orEmpty()
            }
        }
        return ""
    }

    private fun getOrCreateKey(): SecretKey? {
        return try {
            val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing
            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGen.init(spec)
            keyGen.generateKey()
        } catch (_: Throwable) {
            null
        }
    }

    private fun encrypt(plain: String): String {
        if (plain.isEmpty()) return ""
        val key = getOrCreateKey() ?: return ""
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(1 + iv.size + encrypted.size)
            combined[0] = iv.size.toByte()
            System.arraycopy(iv, 0, combined, 1, iv.size)
            System.arraycopy(encrypted, 0, combined, 1 + iv.size, encrypted.size)
            "GCM:" + Base64.encodeToString(combined, Base64.NO_WRAP)
        } catch (_: Throwable) {
            ""
        }
    }

    private fun decrypt(stored: String?): String? {
        if (stored.isNullOrEmpty()) return null
        if (!stored.startsWith("GCM:")) return null
        val key = getOrCreateKey() ?: return null
        return try {
            val combined = Base64.decode(stored.removePrefix("GCM:"), Base64.NO_WRAP)
            if (combined.size < 2) return null
            val ivLen = combined[0].toInt() and 0xFF
            if (ivLen <= 0 || 1 + ivLen >= combined.size) return null
            val iv = combined.copyOfRange(1, 1 + ivLen)
            val ciphertext = combined.copyOfRange(1 + ivLen, combined.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (_: Throwable) {
            null
        }
    }

    companion object {
        private const val PREFS_NAME = "buildx_secure_lan_store_v1"
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val KEY_ALIAS = "buildxgst_lan_token_aes256"

        private val robolectricStoreLock = Any()
        private val robolectricMemoryStore = java.util.WeakHashMap<Context, MutableMap<String, String>>()

        private const val KEY_DEVICE_UUID = "device_uuid"
        private const val KEY_DEVICE_NAME = "device_name"
        private const val KEY_HOST_URL = "host_url"
        private const val KEY_CLOUD_URL = "cloud_url"
        private const val KEY_CERT_FP = "cert_fp"
        private const val KEY_ACCESS_TOKEN = "access_token_enc"
        private const val KEY_REFRESH_TOKEN = "refresh_token_enc"
        private const val KEY_FIRM_ID = "firm_id"
        private const val KEY_FIRM_NAME = "firm_name"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_USER_IDENTIFIER = "user_identifier"
    }
}
