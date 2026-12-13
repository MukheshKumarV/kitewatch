// Kite Connect v3 HTTP client: login URL, token exchange, holdings fetch.
// Part of Kitewatch. See ARCHITECTURE.md for how the pieces fit together.
package com.mukheshv.kitewatch.kite

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

class KiteException(val code: Int, val errorType: String?, message: String) : Exception(message) {
    val isSessionExpired: Boolean get() = code == 403 || errorType == "TokenException"
}

/**
 * Minimal Kite Connect v3 client on the platform HttpURLConnection (OkHttp under the hood on Android),
 * so there's no extra HTTP dependency. Connections are left open for keep-alive reuse.
 */
object KiteApi {
    const val REDIRECT_URL = "http://127.0.0.1/kite"
    private const val BASE = "https://api.kite.trade"

    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    fun loginUrl(apiKey: String) = "https://kite.zerodha.com/connect/login?v=3&api_key=${enc(apiKey)}"

    suspend fun createSession(apiKey: String, requestToken: String, apiSecret: String): KiteSession {
        val checksum = sha256(apiKey + requestToken + apiSecret)
        val body = "api_key=${enc(apiKey)}&request_token=${enc(requestToken)}&checksum=$checksum"
        val data = call("POST", "/session/token", auth = null, body = body, SessionData.serializer())
        return KiteSession(apiKey, data.accessToken, data.userId, data.userName, System.currentTimeMillis())
    }

    suspend fun holdings(session: KiteSession): List<Holding> =
        call("GET", "/portfolio/holdings", session.auth, body = null, ListSerializer(Holding.serializer()))

    private val KiteSession.auth get() = "token $apiKey:$accessToken"

    private suspend fun <T> call(
        method: String,
        path: String,
        auth: String?,
        body: String?,
        serializer: KSerializer<T>,
    ): T = withContext(Dispatchers.IO) {
        val conn = URL(BASE + path).openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.connectTimeout = 10_000
        conn.readTimeout = 15_000
        conn.setRequestProperty("X-Kite-Version", "3")
        auth?.let { conn.setRequestProperty("Authorization", it) }
        if (body != null) {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            conn.outputStream.use { it.write(body.toByteArray()) }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        val resp = runCatching { json.decodeFromString(KiteResponse.serializer(serializer), text) }.getOrNull()
        if (code !in 200..299 || resp?.status != "success" || resp.data == null) {
            throw KiteException(code, resp?.errorType, resp?.message ?: "HTTP $code")
        }
        resp.data
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun sha256(s: String) =
        MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
}
