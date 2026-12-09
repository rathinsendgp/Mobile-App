# Security Summary

**Reviewed Files**: 36  
**Issues Resolved**: 17 (All 8 pre-release hardening tasks implemented and build-verified)

### Issues Resolved
| Area | File | Line | What Was Happening | Impact | Status | How It Was Fixed |
|---|---|---|---|---|---|---|
| Plaintext Queued Staff Password | `app/src/main/java/com/example/data/BuildXRepository.kt`, `app/src/main/java/com/example/sync/LanSyncManager.kt` | 4308, 1068, 1203 | New staff passwords were stored as plaintext JSON inside Room's `offline_outbox` and copied into `sync_conflicts` on conflict. | Critical | Fixed | Encrypted queued passwords using Android Keystore AES-256-GCM (`password_enc`), decrypting only on a transient outbound copy immediately before TLS transmission, and scrubbing credential keys from `sync_conflicts`. |
| Unencrypted Room SQLite Database at Rest | `app/src/main/java/com/example/data/DatabaseKeyManager.kt`, `app/src/main/java/com/example/data/BuildXDatabase.kt`, `app/build.gradle.kts` | 1–132, 749–775 | Local Room database `buildx_gst_db` was stored in plaintext SQLite on device storage. | Critical | Fixed | Integrated `net.zetetic:sqlcipher-android:4.6.1`, generated a random 256-bit passphrase wrapped by Android Keystore in `buildx_db_vault`, migrated legacy `buildx_gst_db` atomically via `sqlcipher_export('encrypted')` into `buildx_gst_db_enc` (deleting legacy plaintext files), and opened Room via `SupportOpenHelperFactory` (preserving JVM fallback for Robolectric unit tests). |
| Missing Offline Cryptographic Licensing & Clock Rollback Protection | `app/src/main/java/com/example/domain/OfflineLicenseGuard.kt`, `app/src/main/java/com/example/viewmodel/BuildXViewModel.kt`, `app/src/main/java/com/example/ui/screens/StaffManagementScreen.kt`, `app/src/main/java/com/example/data/BuildXRepository.kt` | 1–302, 4264 | PRO modules were UI-only badges, `seatLimit = 25` was hardcoded, and there was no cryptographic offline license verification, device binding, or clock rollback detection. | Critical | Fixed | Implemented native ECDSA P-256 (`SHA256withECDSA`) offline license verification bound to a 24-hex device fingerprint, Keystore-sealed monotonic clock high-water mark (`elapsedRealtime` + wall clock), release APK signing cert check, dynamic `maxSeats` enforced in UI and repository, and PRO feature gates (`ACCOUNTING`, `SERVICE_REMINDERS`), backed by `BuildConfig.VENDOR_LICENSE_PUBKEY_B64` / `RELEASE_SIGNING_CERT_SHA256` with non-lockout Evaluation Mode when unconfigured. |
| Plaintext Backup Archives | `app/src/main/java/com/example/util/LocalBackupManager.kt`, `app/src/main/java/com/example/ui/screens/settings/SettingsGeneralTaxesScreen.kt` | 30–240, 2115–2255 | Exported firm backups were written as readable plaintext `.json` files in shared storage. | High | Fixed | Added passphrase-protected `.bxgbak` encryption (`BXBK1` binary format with PBKDF2-HMAC-SHA256 at 210,000 iterations + AES-256-GCM + AAD), passphrase export/restore dialogs in Settings, and automatic decryption + SHA-256 integrity + firm-scope verification on restore. |
| Optional TLS Pin on Non-Loopback LAN Connections | `app/src/main/java/com/example/sync/HostLanApiClient.kt` | 185–250 | HTTPS and WSS LAN requests could execute without a valid 64-hex SHA-256 certificate pin if host fingerprint was blank or malformed. | High | Fixed | Enforced mandatory 64-hex SHA-256 certificate pin validation (`isValidSha256Pin()`) for all non-loopback `https://` and `wss://` requests, failing closed with `MISSING_TLS_PIN`. |
| Loopback Cleartext Exception in Release Network Config | `app/src/main/res/xml/network_security_config.xml`, `app/src/debug/res/xml/network_security_config.xml` | 1–16 | Loopback cleartext exception (`127.0.0.1`/`localhost`) was present in the main release manifest config. | Medium | Fixed | Restricted `src/main/res/xml/network_security_config.xml` to global `cleartextTrafficPermitted="false"` and moved loopback cleartext rules strictly to `src/debug/res/xml/network_security_config.xml`. |
| Missing Screenshot / Screen-Capture Protection in Release | `app/src/main/java/com/example/MainActivity.kt` | 140–148 | Financial invoices, GST filings, and tax data could be captured in screenshots or task-switcher previews in release builds. | Medium | Fixed | Enabled `WindowManager.LayoutParams.FLAG_SECURE` in `MainActivity.onCreate()` whenever `!BuildConfig.DEBUG`. |
| Release APK Minification & Resource Shrinking | `app/build.gradle.kts`, `app/proguard-rules.pro` | 45–50, 15–55 | `isMinifyEnabled` was `false` and SQLCipher keep rules were missing. | High | Fixed | Enabled `isMinifyEnabled = true` and `isShrinkResources = true` in `buildTypes.release` and added Room, SQLCipher, OkHttp, ZXing, and release `Log.v/d/i` stripping ProGuard rules. |
| Unencrypted TLS Pin & Host URL Storage | `app/src/main/java/com/example/sync/SecureTokenStore.kt` | 43–44, 67–68 | `host_url` and `cert_fp` were stored in plaintext SharedPreferences. | High | Fixed | Encrypted `host_url` and `cert_fp` with Android Keystore AES-256-GCM on save with seamless legacy migration on read. |
| Missing Access Control on Bulk Exports | `app/src/main/java/com/example/viewmodel/BuildXViewModel.kt` | 1436, 1474, 1494 | Bulk export actions did not check user permissions. | High | Fixed | Enforced `settings.manage` on full backup export and `reports.view` on Tally XML and Master CSV exports. |
| Arbitrary File Path Read on Invoice Images | `app/src/main/java/com/example/util/InvoicePdfPrinter.kt` | 168 | `loadBitmapFromUriOrBase64()` opened arbitrary filesystem paths without boundary checks. | High | Fixed | Canonicalized paths and restricted file reads strictly to app-owned `filesDir`, `cacheDir`, and `externalFilesDir`. |
| Spreadsheet Formula Injection | `app/src/main/java/com/example/util/LocalBackupManager.kt`, `app/src/main/java/com/example/util/SpreadsheetImportHelper.kt` | 347, 791, 866 | Exported CSV/XLSX cells starting with `=`, `+`, `-`, or `@` were written verbatim. | Medium | Fixed | Added leading single-quote neutralization for non-numeric formula-triggering cells across CSV and XLSX exports. |
| Unsigned & Unbounded Backup Restore | `app/src/main/java/com/example/util/LocalBackupManager.kt`, `app/src/main/java/com/example/ui/screens/settings/SettingsGeneralTaxesScreen.kt` | 133–165, 279 | Restoring a backup had no size cap, integrity check, or active-firm match check. | High | Fixed | Added a 5 MB read cap, constant-time SHA-256 checksum verification, and strict active `firmKey` matching on restore. |
| Plaintext Accountant Activation Tokens | `app/src/main/java/com/example/viewmodel/BuildXViewModel.kt` | 2730, 2758 | Accountant activation tokens were stored in plaintext SharedPreferences. | Medium | Fixed | Encrypted `activationToken` via Keystore AES-256-GCM before saving and decrypted transparently on load. |
| Verbose Release Logging & Raw Error Leakage | `app/src/main/java/com/example/sync/LanSyncManager.kt`, `app/src/main/java/com/example/sync/HostLanApiClient.kt` | 157–167, 154–160 | Sync paths, firm IDs, roles, and raw network exception details were logged/surfaced in release builds. | Medium | Fixed | Gated logcat helpers behind `BuildConfig.DEBUG` and mapped transport exceptions to generic user-safe messages. |
| Sensitive Vaults & DB Excluded from Cloud Backup | `app/src/main/res/xml/backup_rules.xml`, `app/src/main/res/xml/data_extraction_rules.xml` | 1–20 | Vault SharedPreferences and encrypted DB files needed explicit exclusion from Android backup/transfer. | Medium | Fixed | Excluded `buildx_db_vault.xml`, `buildx_lic_vault.xml`, `buildx_settings_hub_v1.xml`, and `buildx_gst_db_enc*` from both cloud backup and device transfer. |
| Secrets Gradle BuildConfig Placeholders | `.env.example` | 1–6 | Vendor public key and release signing cert fingerprint needed safe BuildConfig injection without hardcoding. | Medium | Fixed | Declared `VENDOR_LICENSE_PUBKEY_B64=UNCONFIGURED` and `RELEASE_SIGNING_CERT_SHA256=UNCONFIGURED` in `.env.example` so builders configure them in the AI Studio Secrets panel. |

### Safeguards Verified
| Area | File | How It's Protected |
|---|---|---|
| Encryption at Rest | `app/src/main/java/com/example/data/BuildXDatabase.kt`, `DatabaseKeyManager.kt` | SQLCipher 4.6.1 encrypts `buildx_gst_db_enc` with a Hardware Keystore-wrapped 256-bit key; legacy plaintext databases are atomically migrated and deleted. |
| Transport Security | `app/src/main/res/xml/network_security_config.xml`, `app/src/main/java/com/example/sync/HostLanApiClient.kt` | Release builds block all cleartext traffic globally; non-loopback HTTPS/WSS LAN connections require a valid 64-hex SHA-256 certificate pin (`MISSING_TLS_PIN` fail-closed). |
| Offline License & Anti-Rollback | `app/src/main/java/com/example/domain/OfflineLicenseGuard.kt` | Verifies ECDSA P-256 signatures, binds 24-hex Device ID, detects clock rollback via Keystore-sealed monotonic clock HWM, checks release APK signing cert, and enforces seat limits & PRO gates. |
| Encrypted Backups | `app/src/main/java/com/example/util/LocalBackupManager.kt` | User-passphrase PBKDF2-HMAC-SHA256 (210,000 iterations) + AES-256-GCM `.bxgbak` archives with SHA-256 integrity and active firm scoping. |
| Release Packaging & Screen Privacy | `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/src/main/java/com/example/MainActivity.kt` | `isMinifyEnabled = true`, `isShrinkResources = true`, `FLAG_SECURE` on release windows, and `android:allowBackup="false"`. |

---

## PoC Verification

### 1. SQLCipher Database Encryption & Atomic Plaintext Migration
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | `BuildXDatabase.getInstance()` loads `libsqlcipher.so` and retrieves Keystore-wrapped 256-bit key via `DatabaseKeyManager.getOrCreateDatabasePassphrase()` | Key never stored in plaintext |
| 2 | If legacy `buildx_gst_db` exists while `buildx_gst_db_enc` does not, `migratePlaintextDatabaseIfNeeded()` exports schema/data + `PRAGMA user_version` into `buildx_gst_db_enc` and deletes legacy plaintext files | Zero data loss; plaintext removed |
| 3 | Room opens `buildx_gst_db_enc` via `SupportOpenHelperFactory(passphrase)` and wipes key bytes after init | **Handled Safely** |

### 2. Encrypted `.bxgbak` Backup Export & Tamper-Checked Restore
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | User enters passphrase in `SettingsGeneralTaxesScreen` Export Dialog -> `LocalBackupManager.exportFirmBackupJson(..., passphrase)` | Derives 256-bit AES key via PBKDF2-HMAC-SHA256 (210,000 iters) + random 16-byte salt + 12-byte IV |
| 2 | Writes `BXBK1` binary ciphertext to `Downloads/BUILDxGST_Backups/*.bxgbak` | Plaintext business data never touches shared storage |
| 3 | On restore, wrong passphrase or modified byte causes AES-256-GCM authentication tag failure (`AEADBadTagException`) before JSON parsing | **Handled Safely** |

### 3. Offline Cryptographic License, Clock Rollback & Seat Enforcement
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | `OfflineLicenseGuard.activateOfflineLicense()` verifies `SHA256withECDSA` signature against `BuildConfig.VENDOR_LICENSE_PUBKEY_B64` and compares `deviceFp` against `computeDeviceFingerprint()` | Forged or copied license from another device is rejected |
| 2 | On launch/action, `checkAndAdvanceClockHighWaterMark()` compares wall clock and `SystemClock.elapsedRealtime()` against Keystore-sealed HWM | Turning system clock backward >10 min flags `Tampered` |
| 3 | `BuildXRepository.saveStaffMember()` enforces active staff count `< maxSeats` from `OfflineLicenseGuard.getEffectiveMaxSeats()` | Seat limit cannot be bypassed in UI or repository — **Handled Safely** |

### 4. Mandatory SHA-256 TLS Certificate Pinning on Non-Loopback LAN
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | `HostLanApiClient.request()` or `openWebSocket()` inspects host URL for non-loopback target | Checks `isValidSha256Pin(pinnedCertSha256)` (must be 64 hex chars) |
| 2 | Missing or malformed pin aborts before opening socket and returns `MISSING_TLS_PIN` | Unpinned MITM fallback prevented — **Handled Safely** |
