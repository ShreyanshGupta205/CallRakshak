package com.scamshield.app.calling

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LiveKitTokenClientTest {

    private fun startOneShotHttpServer(statusCode: Int, statusText: String, responseJson: String): Pair<ServerSocket, Thread> {
        val serverSocket = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val worker = thread(isDaemon = true) {
            serverSocket.accept().use { socket ->
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                var contentLength = 0
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isEmpty()) break
                    if (line.startsWith("Content-Length:", ignoreCase = true)) {
                        contentLength = line.substringAfter(":").trim().toIntOrNull() ?: 0
                    }
                }
                if (contentLength > 0) {
                    val buf = CharArray(contentLength)
                    reader.read(buf, 0, contentLength)
                }
                val bodyBytes = responseJson.toByteArray(Charsets.UTF_8)
                val header = (
                    "HTTP/1.1 $statusCode $statusText\r\n" +
                        "Content-Type: application/json\r\n" +
                        "Content-Length: ${bodyBytes.size}\r\n" +
                        "Connection: close\r\n\r\n"
                    ).toByteArray(Charsets.US_ASCII)
                socket.getOutputStream().apply {
                    write(header)
                    write(bodyBytes)
                    flush()
                }
            }
        }
        return serverSocket to worker
    }

    @Test
    fun fetchToken_parsesValidTokenAndWsUrlFromLocalHttpServer() = runBlocking {
        val (server, worker) = startOneShotHttpServer(
            200,
            "OK",
            """{"token":"jwt.rakshak-99.UserA","wsUrl":"ws://127.0.0.1:7880"}"""
        )
        try {
            val client = LiveKitTokenClient()
            val result = client.fetchToken(
                tokenServerBaseUrl = "http://127.0.0.1:${server.localPort}",
                roomName = "rakshak-99",
                participantName = "UserA"
            )
            assertTrue(result.isSuccess)
            val tokenResponse = result.getOrThrow()
            assertEquals("jwt.rakshak-99.UserA", tokenResponse.token)
            assertEquals("ws://127.0.0.1:7880", tokenResponse.wsUrl)
        } finally {
            server.close()
            worker.join(2000)
        }
    }

    @Test
    fun fetchToken_returnsFailureOnServerErrorOrBlankInputs() = runBlocking {
        val client = LiveKitTokenClient()
        assertTrue(client.fetchToken("", "room", "user").isFailure)
        assertTrue(client.fetchToken("http://127.0.0.1:8080", "", "user").isFailure)

        val (server, worker) = startOneShotHttpServer(
            400,
            "Bad Request",
            """{"error":"roomName is required"}"""
        )
        try {
            val result = client.fetchToken(
                tokenServerBaseUrl = "http://127.0.0.1:${server.localPort}",
                roomName = "room",
                participantName = "user"
            )
            assertTrue(result.isFailure)
            assertEquals("roomName is required", result.exceptionOrNull()?.message)
        } finally {
            server.close()
            worker.join(2000)
        }
    }
}
