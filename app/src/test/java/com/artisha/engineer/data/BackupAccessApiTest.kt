package com.artisha.engineer.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

/**
 * Wire-level tests for the five backup-access endpoints. A throwaway local HTTP server records
 * method, path, CSRF header and body, so the contract with the Go backend is verified without
 * touching the real site or the shared Android state.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackupAccessApiTest {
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

    @Test fun userListReadsTheAssignedItemsFromTheUserEndpoint() = withServer(
        200,
        """{"ok":true,"items":[{"id":3,"title":"Запасной","url":"vless://demo@vpn.example.test:9443?security=reality#BACKUP","updated_at":1800000000}]}""",
    ) { api, recorded ->
        val items = api.getBackupAccess()
        assertEquals(1, items.size)
        assertEquals(3L, items[0].id)
        assertEquals("Запасной", items[0].title)
        assertEquals("vless://demo@vpn.example.test:9443?security=reality#BACKUP", items[0].url)
        assertEquals(1800000000L, items[0].updatedAt)
        val request = recorded.single()
        assertEquals("GET", request.method)
        assertEquals("/api/backup-access", request.path)
        assertEquals("csrf-test-token", request.csrf)
        assertEquals("", request.body)
    }

    @Test fun emptyUserListIsNotAnError() = withServer(200, """{"ok":true,"items":[]}""") { api, recorded ->
        assertTrue(api.getBackupAccess().isEmpty())
        assertEquals("/api/backup-access", recorded.single().path)
    }

    @Test fun adminListParsesRecipientIdsAsNumbers() = withServer(
        200,
        """{"ok":true,"items":[{"id":9,"title":"","url":"https://vpn.example.test/b/9","user_ids":[2,5],"user_count":2,"created_at":100,"updated_at":200}]}""",
    ) { api, recorded ->
        val items = api.adminBackupAccess()
        val item = items.single()
        assertEquals(listOf(2L, 5L), item.userIds)
        assertEquals(2, item.userCount)
        assertEquals("Резервный доступ", item.displayTitle)
        assertEquals("https://vpn.example.test/b/9", item.url)
        assertEquals(100L, item.createdAt)
        assertEquals(200L, item.updatedAt)
        assertEquals("GET", recorded.single().method)
        assertEquals("/api/admin/backup-access", recorded.single().path)
    }

    @Test fun createPostsTitleUrlAndNumericRecipientIdsWithCsrf() = withServer(
        201,
        """{"ok":true,"item":{"id":31,"title":"Резервный доступ","url":"https://vpn.example.test/b/31","user_ids":[2,7],"user_count":2,"created_at":10,"updated_at":10}}""",
    ) { api, recorded ->
        val saved = api.adminCreateBackupAccess("  ", " https://vpn.example.test/b/31 ", listOf(7L, 2L, 7L))
        assertEquals(31L, saved.id)
        assertEquals(listOf(2L, 7L), saved.userIds)
        assertEquals(2, saved.recipientCount)
        val request = recorded.single()
        assertEquals("POST", request.method)
        assertEquals("/api/admin/backup-access", request.path)
        assertEquals("csrf-test-token", request.csrf)
        val body = JSONObject(request.body)
        assertEquals("", body.getString("title"))
        assertEquals("https://vpn.example.test/b/31", body.getString("url"))
        val ids = body.getJSONArray("user_ids")
        assertEquals(2, ids.length())
        assertEquals(listOf(2L, 7L), (0 until ids.length()).map { ids.getLong(it) })
        assertTrue("user_ids entries must be JSON numbers", ids.get(0) is Number)
        assertFalse("user_ids entries must not be strings", ids.get(0) is String)
    }

    @Test fun updatePutsTheSameBodyToTheItemPath() = withServer(
        200,
        """{"ok":true,"item":{"id":31,"title":"Новая","url":"https://vpn.example.test/b/31b","user_ids":[],"user_count":0,"created_at":10,"updated_at":20}}""",
    ) { api, recorded ->
        val saved = api.adminUpdateBackupAccess(31, "Новая", "https://vpn.example.test/b/31b", emptyList())
        assertEquals(31L, saved.id)
        assertTrue(saved.userIds.isEmpty())
        assertEquals(0, saved.recipientCount)
        val request = recorded.single()
        assertEquals("PUT", request.method)
        assertEquals("/api/admin/backup-access/31", request.path)
        assertEquals("csrf-test-token", request.csrf)
        val body = JSONObject(request.body)
        assertEquals("Новая", body.getString("title"))
        assertEquals("https://vpn.example.test/b/31b", body.getString("url"))
        assertTrue(body.has("user_ids"))
        assertEquals("[]", body.getJSONArray("user_ids").toString())
    }

    @Test fun deleteSendsTheMethodToTheItemPathWithCsrf() = withServer(200, """{"ok":true}""") { api, recorded ->
        api.adminDeleteBackupAccess(31)
        val request = recorded.single()
        assertEquals("DELETE", request.method)
        assertEquals("/api/admin/backup-access/31", request.path)
        assertEquals("csrf-test-token", request.csrf)
        assertEquals("", request.body)
    }

    @Test fun backendErrorIsSurfacedWithStatusAndMessage() {
        var caught: ApiException? = null
        withServer(
            400,
            """{"ok":false,"error":"Пользователь №99 не найден.","code":"params"}""",
        ) { api, _ ->
            try {
                api.adminCreateBackupAccess("", "https://vpn.example.test/b", listOf(99L))
            } catch (e: ApiException) {
                caught = e
            }
        }
        val error = caught ?: error("Expected ApiException")
        assertEquals(400, error.status)
        assertEquals("params", error.code)
        assertEquals("Пользователь №99 не найден.", error.message)
    }
}
