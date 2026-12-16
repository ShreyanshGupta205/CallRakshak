package com.scamshield.app.calling

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fetches LiveKit room access tokens from the local self-hosted token service.
 * Never transmits call audio or AI data.
 */
@Singleton
class LiveKitTokenClient @Inject constructor() {

    suspend fun checkHealth(tokenServerBaseUrl: String): Result<Unit> = withContext(Dispatchers.IO) {
        val trimmedBase = tokenServerBaseUrl.trim().trimEnd('/')
        if (trimmedBase.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Token server URL is required"))
        }
        val endpoint = "$trimmedBase/health"
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = HEALTH_TIMEOUT_MS
                readTimeout = HEALTH_TIMEOUT_MS
            }
            val code = connection.responseCode
            if (code in 200..299) {
                Result.success(Unit)
            } else {
                Result.failure(IllegalStateException("Token server health HTTP $code"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun fetchToken(
        tokenServerBaseUrl: String,
        roomName: String,
        participantName: String,
        participantIdentity: String = participantName
    ): Result<TokenResponse> = withContext(Dispatchers.IO) {
        val trimmedBase = tokenServerBaseUrl.trim().trimEnd('/')
        if (trimmedBase.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Token server URL is required"))
        }
        if (roomName.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Room name is required"))
        }
        if (participantName.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Participant name is required"))
        }

        val endpoint = if (trimmedBase.endsWith("/token")) trimmedBase else "$trimmedBase/token"
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
            }

            val resolvedIdentity = participantIdentity.trim().ifBlank { participantName.trim() }
            val payload = JSONObject().apply {
                put("roomName", roomName.trim())
                put("participantName", participantName.trim())
                put("participantIdentity", resolvedIdentity)
            }.toString()

            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload)
                writer.flush()
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.let {
                BufferedReader(InputStreamReader(it, Charsets.UTF_8)).use { reader -> reader.readText() }
            }.orEmpty()

            if (code !in 200..299) {
                val errMsg = runCatching { JSONObject(body).optString("error") }
                    .getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: "HTTP $code from token server"
                return@withContext Result.failure(IllegalStateException(errMsg))
            }

            val json = JSONObject(body)
            val token = json.optString("token", "")
            if (token.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Token server returned empty token"))
            }
            val wsUrl = json.optString("wsUrl", "").takeIf { it.isNotBlank() }
            Result.success(TokenResponse(token = token, wsUrl = wsUrl))
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }

    companion object {
        private const val TIMEOUT_MS = 8_000
        private const val HEALTH_TIMEOUT_MS = 4_000
    }
}
