package com.example.sync

import android.net.Uri
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

data class ParsedPairingInfo(
    val hostUrl: String,
    val certFingerprint: String = "",
    val pairingToken: String = "",
    val firmId: String = "",
    val firmName: String = "",
    val hostName: String = ""
)

data class ApiCallResult(
    val ok: Boolean,
    val statusCode: Int,
    val data: JSONObject? = null,
    val dataArray: JSONArray? = null,
    val meta: JSONObject? = null,
    val errorCode: String? = null,
    val errorMessage: String? = null
)

/**
 * Authenticated HTTP + WebSocket client for communicating with the BUILDxGST Windows Host EXE
 * over Local Wi-Fi / LAN.
 *
 * Supports strict SHA-256 X.509 certificate pinning for self-signed Host HTTPS/WSS transport.
 */
class HostLanApiClient {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    companion object {
        fun parsePairingInput(rawInput: String): ParsedPairingInfo? {
            val clean = rawInput.trim()
            if (clean.isBlank()) return null
            return try {
                if (clean.startsWith("buildxgst://", ignoreCase = true)) {
                    val uri = Uri.parse(clean)
                    val url = uri.getQueryParameter("url")?.trim()?.trimEnd('/') ?: return null
                    ParsedPairingInfo(
                        hostUrl = url,
                        certFingerprint = uri.getQueryParameter("fp")?.trim() ?: "",
                        pairingToken = uri.getQueryParameter("token")?.trim() ?: "",
                        firmId = uri.getQueryParameter("firmId")?.trim() ?: "",
                        firmName = uri.getQueryParameter("firmName")?.trim() ?: "",
                        hostName = uri.getQueryParameter("host")?.trim() ?: ""
                    )
                } else if (clean.startsWith("{")) {
                    val obj = JSONObject(clean)
                    val url = obj.optString("url").trim().trimEnd('/')
                    if (url.isBlank()) return null
                    ParsedPairingInfo(
                        hostUrl = url,
                        certFingerprint = obj.optString("fp").trim(),
                        pairingToken = obj.optString("token").trim(),
                        firmId = obj.optString("firmId").trim(),
                        firmName = obj.optString("firmName").trim(),
                        hostName = obj.optString("hostName").trim()
                    )
                } else if (clean.startsWith("http://", ignoreCase = true) || clean.startsWith("https://", ignoreCase = true)) {
                    val uri = Uri.parse(clean)
                    val host = uri.host ?: return null
                    if (host.isBlank()) return null
                    ParsedPairingInfo(hostUrl = clean.trimEnd('/'))
                } else {
                    null
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    fun parsePairingInput(rawInput: String): ParsedPairingInfo? = Companion.parsePairingInput(rawInput)

    private val cachedBaseClients = ConcurrentHashMap<String, OkHttpClient>()

    private fun getBaseClient(certFingerprint: String): OkHttpClient {
        val rawClean = certFingerprint.replace(":", "").trim().uppercase()
        val normalizedKey = if (rawClean == "SYSTEM_CA") "" else rawClean
        return cachedBaseClients.getOrPut(normalizedKey) {
            val dispatcher = okhttp3.Dispatcher().apply {
                maxRequests = 64
                maxRequestsPerHost = 32
            }
            val builder = OkHttpClient.Builder()
                .dispatcher(dispatcher)
                .connectTimeout(10L, TimeUnit.SECONDS)
                .readTimeout(15L, TimeUnit.SECONDS)
                .writeTimeout(15L, TimeUnit.SECONDS)
                .pingInterval(25L, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)

            if (normalizedKey.isNotBlank()) {
                val pinningTrustManager = object : X509TrustManager {
                    override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
                    override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {
                        val leaf = chain?.firstOrNull()
                            ?: throw CertificateException("No TLS certificate presented by LAN Host")
                        leaf.checkValidity()
                        val digest = MessageDigest.getInstance("SHA-256").digest(leaf.encoded)
                        val actualFp = digest.joinToString("") { "%02X".format(it) }
                        if (!actualFp.equals(normalizedKey, ignoreCase = true)) {
                            throw CertificateException(
                                "LAN Host TLS certificate fingerprint mismatch! Expected ${normalizedKey.take(12)}..., got ${actualFp.take(12)}..."
                            )
                        }
                    }
                    override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
                }
                val sslContext = SSLContext.getInstance("TLS").apply {
                    init(null, arrayOf<TrustManager>(pinningTrustManager), SecureRandom())
                }
                builder.sslSocketFactory(sslContext.socketFactory, pinningTrustManager)
                builder.hostnameVerifier { _, _ -> true } // Verified strictly by SHA-256 leaf pin above
            }

            builder.build()
        }
    }

    private fun buildClient(certFingerprint: String, timeoutSec: Long = 10L): OkHttpClient {
        val base = getBaseClient(certFingerprint)
        return base.newBuilder()
            .connectTimeout(timeoutSec, TimeUnit.SECONDS)
            .readTimeout(timeoutSec, TimeUnit.SECONDS)
            .writeTimeout(timeoutSec, TimeUnit.SECONDS)
            .callTimeout(timeoutSec + 5L, TimeUnit.SECONDS)
            .build()
    }

    private fun logInfo(msg: String) {
        if (!com.example.BuildConfig.DEBUG) return
        try { Log.i("BuildX-LanApi", msg) } catch (_: Throwable) {}
    }

    private fun logWarn(msg: String) {
        if (!com.example.BuildConfig.DEBUG) return
        try { Log.w("BuildX-LanApi", msg) } catch (_: Throwable) {}
    }

    private fun isLoopbackUrl(rawUrl: String): Boolean {
        return try {
            val host = java.net.URI(rawUrl.trim()).host?.lowercase().orEmpty()
            host == "127.0.0.1" || host == "localhost" || host == "::1" || host == "[::1]"
        } catch (_: Exception) {
            false
        }
    }

    private fun isPublicCloudHttpsUrl(rawUrl: String): Boolean {
        return try {
            val uri = java.net.URI(rawUrl.trim())
            if (!uri.scheme.equals("https", ignoreCase = true)) return false
            val host = uri.host?.lowercase().orEmpty()
            if (host.isBlank() || host == "localhost" || host.endsWith(".local")) return false
            val isPrivateIp = host.startsWith("192.168.") || host.startsWith("10.") ||
                Regex("^172\\.(1[6-9]|2\\d|3[01])\\.").containsMatchIn(host) ||
                Regex("^\\d+\\.\\d+\\.\\d+\\.\\d+$").matches(host)
            !isPrivateIp
        } catch (_: Exception) {
            false
        }
    }

    private fun isValidSha256Pin(rawFingerprint: String): Boolean {
        val clean = rawFingerprint.replace(":", "").trim()
        return clean.length == 64 && clean.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
    }

    private suspend fun executeJson(
        hostUrl: String,
        path: String,
        method: String,
        certFingerprint: String,
        accessToken: String? = null,
        firmId: String? = null,
        deviceId: String? = null,
        body: JSONObject? = null,
        timeoutSec: Long = 10L,
        idempotencyKey: String? = null
    ): ApiCallResult = withContext(Dispatchers.IO) {
        try {
            val fullUrl = "${hostUrl.trimEnd('/')}$path"
            val loopback = isLoopbackUrl(fullUrl)
            if (fullUrl.startsWith("http://", ignoreCase = true) && !loopback) {
                return@withContext ApiCallResult(
                    ok = false,
                    statusCode = 0,
                    errorCode = "INSECURE_TRANSPORT",
                    errorMessage = "Cleartext HTTP is blocked for non-loopback hosts. Use HTTPS with SHA-256 pinning."
                )
            }
            val allowSystemCaCloud = certFingerprint.equals("SYSTEM_CA", ignoreCase = true) && isPublicCloudHttpsUrl(fullUrl)
            if (!loopback && !allowSystemCaCloud && !isValidSha256Pin(certFingerprint)) {
                return@withContext ApiCallResult(
                    ok = false,
                    statusCode = 0,
                    errorCode = "MISSING_TLS_PIN",
                    errorMessage = "A valid 64-character SHA-256 Host certificate pin is required. Scan the Windows Host QR code."
                )
            }
            val client = buildClient(certFingerprint, timeoutSec)
            val reqBuilder = Request.Builder()
                .url(fullUrl)
                .header("Accept", "application/json")
                .header("X-Client-Platform", "ANDROID")
                .header("X-App-Version", "1.10.0-print-parity")

            if (!accessToken.isNullOrBlank()) {
                reqBuilder.header("Authorization", "Bearer $accessToken")
            }
            if (!firmId.isNullOrBlank()) {
                reqBuilder.header("X-Firm-Id", firmId)
            }
            if (!deviceId.isNullOrBlank()) {
                reqBuilder.header("X-Device-ID", deviceId)
            }
            if (!idempotencyKey.isNullOrBlank()) {
                reqBuilder.header("X-Idempotency-Key", idempotencyKey)
            }

            when (method.uppercase()) {
                "POST" -> reqBuilder.post((body?.toString() ?: "{}").toRequestBody(jsonMediaType))
                "PUT" -> reqBuilder.put((body?.toString() ?: "{}").toRequestBody(jsonMediaType))
                "PATCH" -> reqBuilder.patch((body?.toString() ?: "{}").toRequestBody(jsonMediaType))
                "DELETE" -> reqBuilder.delete()
                else -> reqBuilder.get()
            }

            client.newCall(reqBuilder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = try {
                    if (raw.isNotBlank()) JSONObject(raw) else JSONObject()
                } catch (_: Exception) {
                    JSONObject()
                }
                val errObj = json.optJSONObject("error")
                val dataObj = json.optJSONObject("data")
                val dataArr = json.optJSONArray("data")
                val errCode = errObj?.optString("code")?.ifBlank { null }
                logInfo("HTTP $method $path -> ${resp.code}${if (errCode != null) " ($errCode)" else ""}")
                ApiCallResult(
                    ok = resp.isSuccessful && json.optBoolean("success", resp.isSuccessful),
                    statusCode = resp.code,
                    data = dataObj,
                    dataArray = dataArr,
                    meta = json.optJSONObject("meta"),
                    errorCode = errCode,
                    errorMessage = errObj?.optString("message")?.ifBlank { null }
                        ?: if (!resp.isSuccessful) "Host returned HTTP ${resp.code}" else null
                )
            }
        } catch (ce: CancellationException) {
            // NEVER swallow coroutine cancellation as a network/sync error
            logWarn("HTTP $method $path cancelled: ${ce.message ?: "CancellationException"}")
            throw ce
        } catch (e: Exception) {
            if (isCancellationThrowable(e)) {
                logWarn("HTTP $method $path wrapped cancellation rethrown: ${e.message}")
                throw CancellationException(e.message ?: "Request cancelled", e)
            }
            logWarn("HTTP $method $path failed (${e.javaClass.simpleName}): ${e.message}")
            val safeUserMessage = when (e) {
                is javax.net.ssl.SSLHandshakeException,
                is java.security.cert.CertificateException ->
                    "TLS certificate verification failed. Re-pair with the Windows Host QR code."
                is java.net.SocketTimeoutException ->
                    "Connection to Windows Host timed out. Check local Wi-Fi."
                else ->
                    "Unable to reach Windows Host PC. Check Wi-Fi and Host status."
            }
            ApiCallResult(
                ok = false,
                statusCode = 0,
                errorCode = "NETWORK_ERROR",
                errorMessage = safeUserMessage
            )
        }
    }

    private fun isCancellationThrowable(t: Throwable?): Boolean {
        var cur: Throwable? = t
        var depth = 0
        while (cur != null && depth < 6) {
            if (cur is CancellationException) return true
            val msg = cur.message.orEmpty()
            if (msg.contains("StandaloneCoroutine was cancelled", ignoreCase = true) ||
                msg.contains("DeferredCoroutine was cancelled", ignoreCase = true) ||
                msg.contains("Job was cancelled", ignoreCase = true)
            ) return true
            cur = cur.cause
            depth++
        }
        return false
    }

    suspend fun checkHealth(hostUrl: String, certFingerprint: String): ApiCallResult =
        executeJson(hostUrl, "/api/v1/health", "GET", certFingerprint, timeoutSec = 4L)

    suspend fun login(
        hostUrl: String,
        certFingerprint: String,
        identifier: String,
        password: String,
        deviceId: String,
        deviceName: String
    ): ApiCallResult {
        val body = JSONObject().apply {
            put("phone", identifier.trim())
            if (identifier.contains("@")) put("email", identifier.trim())
            put("password", password)
            put("deviceId", deviceId)
            put("deviceName", deviceName)
            put("platform", "ANDROID")
            put("appVersion", "1.9.4-live-sync")
        }
        return executeJson(hostUrl, "/api/v1/auth/login", "POST", certFingerprint, deviceId = deviceId, body = body)
    }

    suspend fun pairAndLogin(
        hostUrl: String,
        certFingerprint: String,
        pairingToken: String,
        identifier: String,
        password: String,
        deviceId: String,
        deviceName: String
    ): ApiCallResult {
        val body = JSONObject().apply {
            put("pairingToken", pairingToken.trim())
            put("phone", identifier.trim())
            if (identifier.contains("@")) put("email", identifier.trim())
            put("password", password)
            put("deviceId", deviceId)
            put("deviceName", deviceName)
            put("platform", "ANDROID")
            put("appVersion", "1.9.4-live-sync")
        }
        return executeJson(hostUrl, "/api/v1/auth/pair", "POST", certFingerprint, deviceId = deviceId, body = body)
    }

    suspend fun refreshTokens(
        hostUrl: String,
        certFingerprint: String,
        refreshToken: String,
        deviceId: String,
        firmId: String? = null
    ): ApiCallResult {
        val body = JSONObject().apply { put("refreshToken", refreshToken) }
        return executeJson(
            hostUrl,
            "/api/v1/auth/refresh",
            "POST",
            certFingerprint,
            firmId = firmId,
            deviceId = deviceId,
            body = body
        )
    }

    suspend fun logout(
        hostUrl: String,
        certFingerprint: String,
        accessToken: String,
        refreshToken: String,
        deviceId: String,
        firmId: String? = null
    ): ApiCallResult {
        val body = JSONObject().apply { put("refreshToken", refreshToken) }
        return executeJson(
            hostUrl,
            "/api/v1/auth/logout",
            "POST",
            certFingerprint,
            accessToken = accessToken,
            firmId = firmId,
            deviceId = deviceId,
            body = body,
            timeoutSec = 5L
        )
    }

    suspend fun fetchBootstrap(
        hostUrl: String,
        certFingerprint: String,
        accessToken: String,
        firmId: String,
        deviceId: String
    ): ApiCallResult = executeJson(
        hostUrl,
        "/api/v1/sync/bootstrap",
        "GET",
        certFingerprint,
        accessToken = accessToken,
        firmId = firmId,
        deviceId = deviceId,
        timeoutSec = 20L
    )

    suspend fun pushSyncBatch(
        hostUrl: String,
        certFingerprint: String,
        accessToken: String,
        firmId: String,
        deviceId: String,
        operations: JSONArray,
        idempotencyKey: String? = null
    ): ApiCallResult {
        val body = JSONObject().apply {
            put("deviceId", deviceId)
            put("operations", operations)
        }
        return executeJson(
            hostUrl,
            "/api/v1/sync/push",
            "POST",
            certFingerprint,
            accessToken = accessToken,
            firmId = firmId,
            deviceId = deviceId,
            body = body,
            timeoutSec = 15L,
            idempotencyKey = idempotencyKey
        )
    }

    suspend fun pullSyncChanges(
        hostUrl: String,
        certFingerprint: String,
        accessToken: String,
        firmId: String,
        deviceId: String,
        cursor: Long,
        limit: Int = 100
    ): ApiCallResult = executeJson(
        hostUrl,
        "/api/v1/sync/pull?cursor=$cursor&sinceSeq=$cursor&firmId=${Uri.encode(firmId)}&limit=$limit",
        "GET",
        certFingerprint,
        accessToken = accessToken,
        firmId = firmId,
        deviceId = deviceId,
        timeoutSec = 15L
    )

    suspend fun getSyncCursor(
        hostUrl: String,
        certFingerprint: String,
        accessToken: String,
        firmId: String,
        deviceId: String
    ): ApiCallResult = executeJson(
        hostUrl,
        "/api/v1/sync/cursor",
        "GET",
        certFingerprint,
        accessToken = accessToken,
        firmId = firmId,
        deviceId = deviceId,
        timeoutSec = 8L
    )

    // ==================== GODOWN & STOCK TRANSFER REST ENDPOINTS ====================

    suspend fun listGodowns(
        hostUrl: String,
        certFingerprint: String,
        accessToken: String,
        firmId: String,
        deviceId: String,
        includeInactive: Boolean = false
    ): ApiCallResult = executeJson(
        hostUrl,
        "/api/v1/godowns?includeInactive=$includeInactive",
        "GET",
        certFingerprint,
        accessToken = accessToken,
        firmId = firmId,
        deviceId = deviceId
    )

    suspend fun createGodown(
        hostUrl: String,
        certFingerprint: String,
        accessToken: String,
        firmId: String,
        deviceId: String,
        body: JSONObject,
        idempotencyKey: String = java.util.UUID.randomUUID().toString()
    ): ApiCallResult = executeJson(
        hostUrl,
        "/api/v1/godowns",
        "POST",
        certFingerprint,
        accessToken = accessToken,
        firmId = firmId,
        deviceId = deviceId,
        body = body,
        idempotencyKey = idempotencyKey
    )

    suspend fun updateGodown(
        hostUrl: String,
        certFingerprint: String,
        accessToken: String,
        firmId: String,
        deviceId: String,
        godownId: String,
        body: JSONObject,
        idempotencyKey: String = java.util.UUID.randomUUID().toString()
    ): ApiCallResult = executeJson(
        hostUrl,
        "/api/v1/godowns/${Uri.encode(godownId)}",
        "PATCH",
        certFingerprint,
        accessToken = accessToken,
        firmId = firmId,
        deviceId = deviceId,
        body = body,
        idempotencyKey = idempotencyKey
    )

    suspend fun deactivateGodown(
        hostUrl: String,
        certFingerprint: String,
        accessToken: String,
        firmId: String,
        deviceId: String,
        godownId: String,
        idempotencyKey: String = java.util.UUID.randomUUID().toString()
    ): ApiCallResult = executeJson(
        hostUrl,
        "/api/v1/godowns/${Uri.encode(godownId)}/deactivate",
        "POST",
        certFingerprint,
        accessToken = accessToken,
        firmId = firmId,
        deviceId = deviceId,
        body = JSONObject(),
        idempotencyKey = idempotencyKey
    )

    suspend fun setDefaultGodown(
        hostUrl: String,
        certFingerprint: String,
        accessToken: String,
        firmId: String,
        deviceId: String,
        godownId: String,
        idempotencyKey: String = java.util.UUID.randomUUID().toString()
    ): ApiCallResult = executeJson(
        hostUrl,
        "/api/v1/godowns/${Uri.encode(godownId)}/set-default",
        "POST",
        certFingerprint,
        accessToken = accessToken,
        firmId = firmId,
        deviceId = deviceId,
        body = JSONObject(),
        idempotencyKey = idempotencyKey
    )

    suspend fun getGodownStock(
        hostUrl: String,
        certFingerprint: String,
        accessToken: String,
        firmId: String,
        deviceId: String,
        godownId: String,
        query: String = "",
        lowStockOnly: Boolean = false
    ): ApiCallResult = executeJson(
        hostUrl,
        "/api/v1/godowns/${Uri.encode(godownId)}/stock?q=${Uri.encode(query)}&lowStockOnly=$lowStockOnly",
        "GET",
        certFingerprint,
        accessToken = accessToken,
        firmId = firmId,
        deviceId = deviceId
    )

    suspend fun getSmartStockLocator(
        hostUrl: String,
        certFingerprint: String,
        accessToken: String,
        firmId: String,
        deviceId: String,
        query: String = ""
    ): ApiCallResult = executeJson(
        hostUrl,
        "/api/v1/godowns/stock/locator?q=${Uri.encode(query)}",
        "GET",
        certFingerprint,
        accessToken = accessToken,
        firmId = firmId,
        deviceId = deviceId
    )

    suspend fun createStockTransfer(
        hostUrl: String,
        certFingerprint: String,
        accessToken: String,
        firmId: String,
        deviceId: String,
        body: JSONObject,
        idempotencyKey: String = java.util.UUID.randomUUID().toString()
    ): ApiCallResult = executeJson(
        hostUrl,
        "/api/v1/godowns/transfers",
        "POST",
        certFingerprint,
        accessToken = accessToken,
        firmId = firmId,
        deviceId = deviceId,
        body = body,
        idempotencyKey = idempotencyKey
    )

    suspend fun transitionStockTransfer(
        hostUrl: String,
        certFingerprint: String,
        accessToken: String,
        firmId: String,
        deviceId: String,
        transferId: String,
        action: String,
        body: JSONObject = JSONObject(),
        idempotencyKey: String = java.util.UUID.randomUUID().toString()
    ): ApiCallResult = executeJson(
        hostUrl,
        "/api/v1/godowns/transfers/${Uri.encode(transferId)}/${Uri.encode(action)}",
        "POST",
        certFingerprint,
        accessToken = accessToken,
        firmId = firmId,
        deviceId = deviceId,
        body = body,
        idempotencyKey = idempotencyKey
    )

    /**
     * Opens a real-time WebSocket connection to /ws/realtime.
     * Authentication is sent strictly via the first JSON frame (NEVER in the URL query string).
     */
    fun openRealtimeWebSocket(
        hostUrl: String,
        certFingerprint: String,
        accessToken: String,
        firmId: String,
        deviceId: String,
        onSyncAvailable: (cursor: Long) -> Unit,
        onDeviceRevoked: (reason: String) -> Unit,
        onAuthFailed: () -> Unit,
        onConnectionChanged: (connected: Boolean) -> Unit
    ): WebSocket? {
        val wsUrl = hostUrl.trimEnd('/')
            .replaceFirst("https://", "wss://", ignoreCase = true)
            .replaceFirst("http://", "ws://", ignoreCase = true) + "/ws/realtime"

        val loopback = isLoopbackUrl(hostUrl)
        if (wsUrl.startsWith("ws://", ignoreCase = true) && !loopback) {
            logWarn("WS_BLOCKED cleartext non-loopback WebSocket rejected")
            onConnectionChanged(false)
            return null
        }
        val allowSystemCaCloud = certFingerprint.equals("SYSTEM_CA", ignoreCase = true) && isPublicCloudHttpsUrl(hostUrl)
        if (!loopback && !allowSystemCaCloud && !isValidSha256Pin(certFingerprint)) {
            logWarn("WS_BLOCKED missing SHA-256 TLS pin rejected")
            onConnectionChanged(false)
            return null
        }

        val client = getBaseClient(certFingerprint).newBuilder()
            .readTimeout(0L, TimeUnit.MILLISECONDS)
            .callTimeout(0L, TimeUnit.MILLISECONDS)
            .pingInterval(25L, TimeUnit.SECONDS)
            .build()
        val request = Request.Builder().url(wsUrl).build()

        return client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: okhttp3.Response) {
                logInfo("WS_OPEN connected to /ws/realtime")
                val authFrame = JSONObject().apply {
                    put("action", "SUBSCRIBE")
                    put("token", accessToken)
                    put("firmId", firmId)
                    put("deviceId", deviceId)
                }
                webSocket.send(authFrame.toString())
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val msg = JSONObject(text)
                    when (msg.optString("event")) {
                        "SUBSCRIBED", "AUTHENTICATED" -> {
                            logInfo("WS_SUBSCRIBED firm=$firmId")
                            onConnectionChanged(true)
                        }
                        "SYNC_AVAILABLE" -> {
                            val cursor = msg.optLong("cursor", 0L)
                            logInfo("WS_SYNC_AVAILABLE cursor=$cursor")
                            onSyncAvailable(cursor)
                        }
                        "DEVICE_SESSION_REVOKED" -> {
                            logWarn("WS_DEVICE_REVOKED")
                            onConnectionChanged(false)
                            onDeviceRevoked(msg.optString("reason", "Device revoked by Host administrator."))
                        }
                        "ERROR" -> {
                            val code = msg.optString("code")
                            logWarn("WS_ERROR code=$code")
                            if (code == "AUTHENTICATION_FAILED") {
                                onAuthFailed()
                            } else {
                                try { webSocket.close(1008, code.ifBlank { "WS_ERROR" }) } catch (_: Exception) {}
                                onConnectionChanged(false)
                            }
                        }
                    }
                } catch (_: Exception) {
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                logInfo("WS_CLOSED code=$code reason=$reason")
                onConnectionChanged(false)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: okhttp3.Response?) {
                logWarn("WS_FAILURE (${t.javaClass.simpleName}): ${t.message}")
                onConnectionChanged(false)
            }
        })
    }
}
