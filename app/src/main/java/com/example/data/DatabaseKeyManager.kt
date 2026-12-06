package com.example.data

import android.content.Context
import android.util.Base64
import com.example.sync.SecureTokenStore
import net.zetetic.database.sqlcipher.SQLiteDatabase
import java.io.File
import java.security.SecureRandom

/**
 * Hardware-Keystore-wrapped 256-bit passphrase vault and one-time plaintext -> SQLCipher
 * atomic database migration coordinator.
 */
object DatabaseKeyManager {
    private const val VAULT_PREFS = "buildx_db_vault"
    private const val KEY_DB_PASSPHRASE_ENC = "db_passphrase_gcm_v1"
    private const val KEY_DB_PASSPHRASE_ASCII_V2 = "db_passphrase_ascii_gcm_v2"

    const val LEGACY_PLAINTEXT_DB_NAME = "buildx_gst_db"
    const val ENCRYPTED_DB_NAME = "buildx_gst_db_enc"

    fun getOrCreatePassphrase(context: Context): ByteArray {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(VAULT_PREFS, Context.MODE_PRIVATE)
        val tokenStore = SecureTokenStore(appCtx)

        val existingV2 = prefs.getString(KEY_DB_PASSPHRASE_ASCII_V2, null)
        if (!existingV2.isNullOrBlank()) {
            val asciiKey = tokenStore.decryptString(existingV2)
                ?: throw IllegalStateException("Android Keystore failed to unwrap local database key")
            return asciiKey.toByteArray(Charsets.UTF_8)
        }

        // Preserve backwards compatibility if an encrypted DB was already initialized with the v1 key
        val existingV1 = prefs.getString(KEY_DB_PASSPHRASE_ENC, null)
        if (!existingV1.isNullOrBlank() && appCtx.getDatabasePath(ENCRYPTED_DB_NAME).exists()) {
            val decodedB64 = tokenStore.decryptString(existingV1)
                ?: throw IllegalStateException("Android Keystore failed to unwrap local database key")
            return Base64.decode(decodedB64, Base64.NO_WRAP)
        }

        // Generate 256 bits of cryptographic entropy encoded as 64 ASCII hex chars so that both
        // SupportOpenHelperFactory(ByteArray) and parameterized `ATTACH DATABASE ? AS encrypted KEY ?`
        // pass the exact same UTF-8 passphrase bytes to SQLCipher's PBKDF2 key derivation.
        val rawKey = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val asciiHex = rawKey.joinToString("") { "%02x".format(it) }
        rawKey.fill(0)
        val sealed = tokenStore.encryptString(asciiHex)
        check(sealed.startsWith("GCM:")) {
            "Hardware-backed Keystore encryption unavailable; refusing plaintext database key"
        }
        prefs.edit().putString(KEY_DB_PASSPHRASE_ASCII_V2, sealed).commit()
        return asciiHex.toByteArray(Charsets.UTF_8)
    }

    /**
     * Atomically migrates a legacy unencrypted `buildx_gst_db` into SQLCipher-encrypted
     * `buildx_gst_db_enc` once on upgrade, preserving exact schema `user_version` and all rows,
     * then verifies decryption before deleting the legacy plaintext database and WAL/SHM files.
     */
    fun migratePlaintextDatabaseIfNeeded(context: Context, passphrase: ByteArray) {
        val appCtx = context.applicationContext
        val legacyFile = appCtx.getDatabasePath(LEGACY_PLAINTEXT_DB_NAME)
        val encryptedFile = appCtx.getDatabasePath(ENCRYPTED_DB_NAME)
        if (!legacyFile.exists() || encryptedFile.exists()) return

        encryptedFile.parentFile?.mkdirs()
        val tempEncryptedFile = File(encryptedFile.parentFile, "${ENCRYPTED_DB_NAME}.migrating")
        deleteDatabaseFiles(tempEncryptedFile)

        val asciiPassphrase = String(passphrase, Charsets.UTF_8)
        var plainDb: SQLiteDatabase? = null
        var verifyDb: SQLiteDatabase? = null
        try {
            // CREATE_IF_NECESSARY is mandatory here because SQLite inherits the parent connection's
            // open flags when executing ATTACH DATABASE for a newly created target file.
            plainDb = SQLiteDatabase.openDatabase(
                legacyFile.absolutePath,
                ByteArray(0),
                null,
                SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.CREATE_IF_NECESSARY,
                null
            )
            // Flush any pending WAL frames into the main DB file prior to export.
            runCatching {
                plainDb.rawQuery("PRAGMA wal_checkpoint(FULL);", null).use { it.moveToFirst() }
            }
            var schemaVersion = 0
            plainDb.rawQuery("PRAGMA user_version;", null).use { c ->
                if (c.moveToFirst()) schemaVersion = c.getInt(0)
            }

            // Use bound parameters so the passphrase never appears in SQL text or SQLiteLog output.
            plainDb.execSQL(
                "ATTACH DATABASE ? AS encrypted KEY ?;",
                arrayOf<Any>(tempEncryptedFile.absolutePath, asciiPassphrase)
            )
            plainDb.rawQuery("SELECT sqlcipher_export('encrypted');", null).use { it.moveToFirst() }
            if (schemaVersion > 0) {
                plainDb.execSQL("PRAGMA encrypted.user_version = $schemaVersion;")
            }
            plainDb.execSQL("DETACH DATABASE encrypted;")
            plainDb.close()
            plainDb = null

            if (tempEncryptedFile.exists() && tempEncryptedFile.length() > 0L) {
                // Verify the encrypted file unlocks cleanly with the exact same passphrase ByteArray
                // that SupportOpenHelperFactory will pass to Room.
                verifyDb = SQLiteDatabase.openDatabase(
                    tempEncryptedFile.absolutePath,
                    passphrase.copyOf(),
                    null,
                    SQLiteDatabase.OPEN_READONLY,
                    null
                )
                var verifiedVersion = -1
                verifyDb.rawQuery("PRAGMA user_version;", null).use { c ->
                    if (c.moveToFirst()) verifiedVersion = c.getInt(0)
                }
                verifyDb.close()
                verifyDb = null

                if (verifiedVersion == schemaVersion && tempEncryptedFile.renameTo(encryptedFile)) {
                    deleteDatabaseFiles(legacyFile)
                } else {
                    deleteDatabaseFiles(tempEncryptedFile)
                }
            } else {
                deleteDatabaseFiles(tempEncryptedFile)
            }
        } catch (_: Throwable) {
            runCatching { verifyDb?.close() }
            runCatching { plainDb?.close() }
            deleteDatabaseFiles(tempEncryptedFile)
        }
    }

    private fun deleteDatabaseFiles(dbFile: File) {
        runCatching { dbFile.delete() }
        runCatching { File("${dbFile.path}-wal").delete() }
        runCatching { File("${dbFile.path}-shm").delete() }
        runCatching { File("${dbFile.path}-journal").delete() }
    }
}
