package com.artisha.engineer.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.SocketException
import java.util.concurrent.Executors

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AdminPlanApiTest {
    private data class Recorded(val method: String, val path: String, val csrf: String?, val body: String)

    private fun readHttpLine(input: InputStream): String {
        val bytes = ByteArrayOutputStream()
        while (true) {
            val b = input.read()
            if (b < 0 || b == '\n'.code) break
            if (b != '\r'.code) bytes.write(b)
        }
        return bytes.toString(Charsets.UTF_8.name())
    }

    private fun withServer(responseCode: Int, responseBody: String, block: suspend (ApiClient, List<Recorded>) -> Unit) = runBlocking {
        val recorded = mutableListOf<Recorded>()
        val server = ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"))
        server.soTimeout = 5_000
        val executor = Executors.newSingleThreadExecutor()
        executor.submit {
            try {
                while (!server.isClosed) {
                    server.accept().use { socket ->
                        val input = BufferedInputStream(socket.getInputStream())
                        val output = BufferedOutputStream(socket.getOutputStream())
                        val requestLine = readHttpLine(input)
                        if (requestLine.isNotBlank()) {
                            val parts = requestLine.split(" ")
                            val headers = mutableMapOf<String, String>()
                            while (true) {
                                val line = readHttpLine(input)
                                if (line.isEmpty()) break
                                val colon = line.indexOf(':')
                                if (colon > 0) headers[line.substring(0, colon).trim().lowercase()] = line.substring(colon + 1).trim()
                            }
                            val length = headers["content-length"]?.toIntOrNull() ?: 0
                            val bodyBytes = ByteArray(length)
                            var read = 0
                            while (read < length) {
                                val n = input.read(bodyBytes, read, length - read)
                                if (n < 0) break
                                read += n
                            }
                            val uri = parts.getOrNull(1) ?: "/"
                            recorded += Recorded(
                                method = parts.getOrNull(0) ?: "",
                                path = uri.substringBefore('?'),
                                csrf = headers["x-csrf-token"],
                                body = String(bodyBytes, 0, read, Charsets.UTF_8),
                            )
                            val bytes = responseBody.toByteArray(Charsets.UTF_8)
                            val head = "HTTP/1.1 $responseCode ${if (responseCode in 200..299) "OK" else "Error"}\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n"
                            output.write(head.toByteArray(Charsets.US_ASCII))
                            output.write(bytes)
                            output.flush()
                        }
                    }
                }
            } catch (_: SocketException) {
                // Server socket closed by the test teardown.
            }
        }
        try {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val api = ApiClient(context, "http://127.0.0.1:${server.localPort}")
            api.csrf = "csrf-test-token"
            block(api, recorded)
        } finally {
            server.close()
            executor.shutdownNow()
        }
    }

    @Test fun changePlanUsesDedicatedPlanEndpointWithCsrfCodeAndDays() = withServer(
        200,
        """{"ok":true,"plan":{"code":"plus","name":"Плюс","traffic_gb":1000},"traffic_gb":1000,"days":90,"expires_at":1800086400,"applied_to_sui":true}""",
    ) { api, recorded ->
        val result = api.adminChangeUserPlan(7, "plus", 90)
        assertEquals("plus", result.plan?.code)
        assertEquals(1000L, result.trafficGb)
        assertEquals(90L, result.days)
        assertEquals(1800086400L, result.expiresAt)
        assertTrue(result.appliedToSui)

        val request = recorded.single()
        assertEquals("POST", request.method)
        assertEquals("/api/admin/users/7/plan", request.path)
        assertEquals("csrf-test-token", request.csrf)
        val body = JSONObject(request.body)
        assertEquals("plus", body.getString("code"))
        assertEquals(90L, body.getLong("days"))
        assertTrue(body.has("days"))
    }

    @Test fun zeroDaysIsSentExplicitlyForIndefinitePlan() = withServer(
        200,
        """{"ok":true,"plan":{"code":"lite","name":"Лайт","traffic_gb":500},"traffic_gb":500,"days":0,"expires_at":0,"applied_to_sui":false}""",
    ) { api, recorded ->
        val result = api.adminChangeUserPlan(42, "lite", 0)
        assertEquals(0L, result.days)
        assertEquals(0L, result.expiresAt)
        val body = JSONObject(recorded.single().body)
        assertTrue(body.has("days"))
        assertEquals(0L, body.getLong("days"))
        assertEquals("/api/admin/users/42/plan", recorded.single().path)
    }

    @Test fun backendPlanErrorIsSurfacedWithStatusAndMessage() {
        var caught: ApiException? = null
        withServer(
            502,
            """{"error":"S-UI не приняла тариф. Изменения не сохранены.","code":"core_error"}""",
        ) { api, _ ->
            try {
                api.adminChangeUserPlan(7, "plus", 90)
            } catch (e: ApiException) {
                caught = e
            }
        }
        val error = caught ?: error("Expected ApiException")
        assertEquals(502, error.status)
        assertEquals("core_error", error.code)
        assertEquals("S-UI не приняла тариф. Изменения не сохранены.", error.message)
    }
}
