package com.artisha.engineer.data

import android.content.Context
import com.artisha.engineer.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

class UnauthorizedException : Exception("Требуется вход")
class ApiException(val status: Int, val code: String, override val message: String) : Exception(message)

data class ExchangeResult(val next: String, val csrf: String)
data class TelegramStart(val nonce: String, val url: String, val expiresIn: Long)
data class TelegramResult(val ok: Boolean, val state: String, val next: String)

class ApiClient(context: Context, baseUrl: String = BuildConfig.SITE_URL) {
    private val prefs = context.getSharedPreferences("artisha_cabinet_session", Context.MODE_PRIVATE)
    private val base = baseUrl.trimEnd('/')
    private val cookies = linkedMapOf<String, String>()
    var csrf: String = ""
    var mobileAuthSupported: Boolean = false

    init {
        val raw = prefs.getString("cookie_header", "") ?: ""
        raw.split("; ").forEach { pair -> val i = pair.indexOf('='); if (i > 0) cookies[pair.substring(0, i)] = pair.substring(i + 1) }
    }

    private fun cookieHeader(): String = cookies.entries.joinToString("; ") { it.key + "=" + it.value }
    private fun persistCookies() { prefs.edit().putString("cookie_header", cookieHeader()).apply() }
    private fun acceptCookies(conn: HttpURLConnection) {
        var changed = false
        conn.headerFields.forEach { (key, vals) ->
            if (key != null && key.equals("Set-Cookie", true)) {
                vals?.forEach { value ->
                    val first = value.substringBefore(';').trim()
                    val eq = first.indexOf('=')
                    if (eq > 0) {
                        val n = first.substring(0, eq).trim(); val v = first.substring(eq + 1).trim()
                        if (v.isEmpty() || value.contains("Max-Age=0", true) || value.contains("Max-Age=-1", true)) cookies.remove(n) else cookies[n] = v
                        changed = true
                    }
                }
            }
        }
        if (changed) persistCookies()
    }

    private fun parseError(status: Int, body: String): ApiException {
        return try {
            val o = JSONObject(body.ifBlank { "{}" })
            val msg = o.optString("error").ifBlank { o.optString("message").ifBlank { "Ошибка сервера ($status)" } }
            ApiException(status, o.optString("code"), msg)
        } catch (_: Exception) { ApiException(status, "", "Ошибка сервера ($status)") }
    }

    private suspend fun request(method: String, path: String, body: ByteArray? = null, contentType: String? = null, json: Boolean = true): ByteArray = withContext(Dispatchers.IO) {
        val conn = (URL(base + path).openConnection() as HttpURLConnection)
        try {
            conn.requestMethod = method
            conn.connectTimeout = 15000
            conn.readTimeout = 30000
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("Accept", if (json) "application/json" else "*/*")
            conn.setRequestProperty("User-Agent", "ArtishaCabinet/1.0 (Android)")
            val ch = cookieHeader(); if (ch.isNotEmpty()) conn.setRequestProperty("Cookie", ch)
            if (json && !csrf.isEmpty()) conn.setRequestProperty("X-CSRF-Token", csrf)
            if (body != null) {
                conn.doOutput = true
                if (contentType != null) conn.setRequestProperty("Content-Type", contentType)
                conn.setFixedLengthStreamingMode(body.size)
                conn.outputStream.use { it.write(body) }
            }
            val code = conn.responseCode
            acceptCookies(conn)
            val stream: InputStream? = if (code in 200..299) conn.inputStream else conn.errorStream
            val bytes = stream?.use { it.readBytes() } ?: ByteArray(0)
            if (code == 401) throw UnauthorizedException()
            if (code !in 200..299) throw parseError(code, bytes.toString(Charsets.UTF_8))
            bytes
        } finally { conn.disconnect() }
    }

    private suspend fun getJson(path: String): JSONObject = JSONObject(request("GET", path).toString(Charsets.UTF_8))
    private suspend fun postJson(path: String, obj: JSONObject = JSONObject()): JSONObject = JSONObject(request("POST", path, obj.toString().toByteArray(Charsets.UTF_8), "application/json").toString(Charsets.UTF_8))
    private suspend fun postJson(path: String, obj: Map<String, Any?>): JSONObject = postJson(path, JSONObject(obj))
    private suspend fun deleteJson(path: String): JSONObject = JSONObject(request("DELETE", path).toString(Charsets.UTF_8))
    private suspend fun putJson(path: String, obj: JSONObject = JSONObject()): JSONObject = JSONObject(request("PUT", path, obj.toString().toByteArray(Charsets.UTF_8), "application/json").toString(Charsets.UTF_8))

    suspend fun getStatus(): ServiceStatus { val o = getJson("/api/status"); return ServiceStatus(o.optString("version"), o.optJSONObject("node")?.optBoolean("online") == true, o.optJSONObject("node")?.optString("status") ?: "offline", o.doubleOrNull("core_latency_ms"), o.optInt("protocols"), o.optInt("countries")) }
    suspend fun getMonitor(): MonitorPayload { val o = getJson("/api/monitor"); return MonitorPayload(MonitorMetrics.fromJson(o.getJSONObject("metrics")), Maintenance.fromJson(o.getJSONObject("maintenance"))) }
    suspend fun getAuthMethods(): AuthMethods {
        return try { val o = getJson("/api/mobile/auth/methods"); mobileAuthSupported = true; AuthMethods(o.optBoolean("google"), o.optBoolean("telegram"), o.s("telegram_username"), o.s("version")) }
        catch (e: ApiException) { if (e.status != 404) throw e; mobileAuthSupported = false; AuthMethods(true, true, "artishavpn_bot", "") }
    }
    suspend fun getAndroidLatest(): AndroidLatest { val o = getJson("/api/android/latest"); val a = o.optJSONObject("app"); return AndroidLatest(o.optBoolean("ok"), a?.s("version_name") ?: "", a?.optInt("version_code") ?: 0, a?.s("download_url") ?: "", a?.s("release_url") ?: "", a?.s("published_at") ?: "", a?.optLong("size_bytes") ?: 0L) }
    suspend fun getMe(): MePayload {
        val p = MePayload.fromJson(getJson("/api/me"))
        if (p.csrf.isNotBlank()) { csrf = p.csrf; return p }
        val c = csrfFromLanding(); if (c.isNotBlank()) { csrf = c; return p.copy(csrf = c) }
        return p
    }
    private suspend fun csrfFromLanding(): String {
        val html = request("GET", "/", json = false).toString(Charsets.UTF_8)
        val m = Regex("<script id=\"boot\" type=\"application/json\">(.*?)</script>", RegexOption.DOT_MATCHES_ALL).find(html) ?: return ""
        return try { JSONObject(m.groupValues[1]).optString("csrf") } catch (_: Throwable) { "" }
    }
    suspend fun profileRegister(realName: String): MePayload = MePayload.fromJson(postJson("/api/profile/register", mapOf("real_name" to realName, "consent" to true)), csrf)
    suspend fun redeem(code: String): MePayload = MePayload.fromJson(postJson("/api/access/redeem", mapOf("code" to code)), csrf)
    suspend fun logout() { postJson("/api/logout"); csrf = ""; cookies.clear(); persistCookies() }
    suspend fun regenerateKey(): MePayload = MePayload.fromJson(postJson("/api/key/regenerate"), csrf)
    suspend fun deleteAvatar(): MePayload = MePayload.fromJson(deleteJson("/api/profile/avatar"), csrf)

    suspend fun uploadAvatar(bytes: ByteArray): MePayload {
        val boundary = "----ArtishaCabinet" + UUID.randomUUID().toString().replace("-", "")
        val out = ByteArrayOutputStream()
        out.write(("--$boundary\r\nContent-Disposition: form-data; name=\"avatar\"; filename=\"avatar.jpg\"\r\nContent-Type: image/jpeg\r\n\r\n").toByteArray())
        out.write(bytes)
        out.write(("\r\n--$boundary--\r\n").toByteArray())
        val raw = request("POST", "/api/profile/avatar", out.toByteArray(), "multipart/form-data; boundary=$boundary")
        return MePayload.fromJson(JSONObject(raw.toString(Charsets.UTF_8)), csrf)
    }

    suspend fun getBytes(path: String): ByteArray = request("GET", path, json = false)
    fun importCookieHeader(header: String?) {
        if (header.isNullOrBlank()) return
        header.split("; ").forEach { pair -> val i = pair.indexOf('='); if (i > 0) cookies[pair.substring(0, i)] = pair.substring(i + 1) }
        persistCookies()
    }
    suspend fun exchangeTicket(ticket: String): ExchangeResult {
        val o = postJson("/auth/mobile/exchange", mapOf("ticket" to ticket))
        val c = o.optString("csrf", ""); if (c.isNotBlank()) csrf = c
        return ExchangeResult(o.optString("next", "/cabinet"), c)
    }
    suspend fun telegramStart(): TelegramStart {
        try { val o = getJson("/api/mobile/telegram/start"); return TelegramStart(o.optString("nonce"), o.optString("url"), o.optLong("expires_in", 600)) }
        catch (e: ApiException) { if (e.status != 404) throw e }
        val html = request("GET", "/auth/telegram", json = false).toString(Charsets.UTF_8)
        val m = Regex("https://t\\.me/[A-Za-z0-9_]+\\?start=([A-Za-z0-9_-]+)").find(html) ?: throw ApiException(500, "", "Не удалось открыть вход через Telegram")
        return TelegramStart(m.groupValues[1], m.value, 600)
    }
    suspend fun telegramStatus(nonce: String): JSONObject = getJson("/auth/telegram/status?nonce=" + URLEncoder.encode(nonce, "UTF-8"))
    suspend fun telegramCode(nonce: String, code: String): TelegramResult { val o = postJson("/auth/telegram/code", mapOf("nonce" to nonce, "code" to code)); return TelegramResult(o.optBoolean("ok"), o.optString("state"), o.optString("next")) }

    suspend fun notifications(after: Long = 0L): NotificationFeed = NotificationFeed.fromJson(getJson("/api/notifications?limit=50" + if (after > 0) "&after=" + after else ""))
    suspend fun markNotificationRead(id: Long): JSONObject = postJson("/api/notifications/" + id + "/read")
    suspend fun markAllNotificationsRead(): JSONObject = postJson("/api/notifications/read-all")
    suspend fun deleteAllNotifications(): JSONObject = postJson("/api/notifications/delete-all")
    suspend fun adminOverview(): AdminOverview = AdminOverview.fromJson(getJson("/api/admin/overview"))
    suspend fun adminUserConfigs(userId: Long): AdminUserConfigs = AdminUserConfigs.fromJson(getJson("/api/admin/users/$userId/configs"))
    suspend fun adminChangeUserPlan(userId: Long, code: String, days: Long): UserPlanChangeResult =
        UserPlanChangeResult.fromJson(postJson("/api/admin/users/$userId/plan", JSONObject().put("code", code).put("days", days)))
    suspend fun adminLive(): AdminLive = AdminLive.fromJson(getJson("/api/admin/live"))
    suspend fun adminTelemetryClients(): TelemetryList = TelemetryList.fromJson(getJson("/api/admin/desktop-clients"))
    suspend fun adminTelemetryClient(id: String): TelemetryClient = TelemetryClient.fromJson(getJson("/api/admin/desktop-clients?id=" + java.net.URLEncoder.encode(id, "UTF-8")).getJSONObject("client"))
    suspend fun adminDeleteTelemetry(id: String): JSONObject = deleteJson("/api/admin/desktop-clients/" + java.net.URLEncoder.encode(id, "UTF-8"))
    suspend fun adminBanTelemetry(id: String, reason: String): JSONObject = postJson("/api/admin/desktop-clients/" + java.net.URLEncoder.encode(id, "UTF-8") + "/ban", JSONObject().put("reason", reason))
    suspend fun adminUnbanTelemetry(id: String): JSONObject = postJson("/api/admin/desktop-clients/" + java.net.URLEncoder.encode(id, "UTF-8") + "/unban")
    suspend fun getVpnMaintenance(): Maintenance { val o = getJson("/api/maintenance"); return Maintenance.fromJson(o.optJSONObject("vpn_maintenance") ?: JSONObject()) }
    suspend fun adminSetVpnMaintenance(enabled: Boolean, message: String): JSONObject = postJson("/api/admin/vpn-maintenance", JSONObject().put("enabled", enabled).put("message", message))
    suspend fun adminSuiSnapshot(): SuiSnapshot = SuiSnapshot.fromJson(getJson("/api/admin/sui/snapshot"))
    suspend fun adminSuiConfigs(id: Long, inboundIDs: List<Long>): JSONObject = postJson("/api/admin/sui/clients/" + id + "/configs", JSONObject().put("inbound_ids", JSONArray(inboundIDs)))
    suspend fun adminSuiAccess(): SuiPanelAccess = SuiPanelAccess.fromJson(getJson("/api/admin/sui/access"))
    suspend fun adminSupportTickets(): SupportTicketList = SupportTicketList.fromJson(getJson("/api/admin/support/tickets"))
    suspend fun adminSupportTicket(id: Long): SupportTicketDetail = SupportTicketDetail.fromJson(getJson("/api/admin/support/tickets/" + id))
    suspend fun adminSupportReply(id: Long, message: String): SupportTicketDetail = SupportTicketDetail.fromJson(postJson("/api/admin/support/tickets/" + id + "/reply", mapOf("message" to message)))
    suspend fun adminSupportClose(id: Long): SupportTicketDetail = SupportTicketDetail.fromJson(postJson("/api/admin/support/tickets/" + id + "/close"))
    suspend fun adminSupportReopen(id: Long): SupportTicketDetail = SupportTicketDetail.fromJson(postJson("/api/admin/support/tickets/" + id + "/reopen"))
    /** Fallback links assigned to the signed-in user; the backend returns only those. */
    suspend fun getBackupAccess(): List<BackupAccessLink> = BackupAccessLink.listFromJson(getJson("/api/backup-access"))
    /** Admin-only list. URLs live only in this dedicated response, never in /api/admin/overview. */
    suspend fun adminBackupAccess(): List<AdminBackupAccessLink> = AdminBackupAccessLink.listFromJson(getJson("/api/admin/backup-access"))
    suspend fun adminCreateBackupAccess(title: String, url: String, userIds: List<Long>): AdminBackupAccessLink =
        AdminBackupAccessLink.fromEnvelope(postJson("/api/admin/backup-access", backupAccessPayload(title, url, userIds)))
    suspend fun adminUpdateBackupAccess(id: Long, title: String, url: String, userIds: List<Long>): AdminBackupAccessLink =
        AdminBackupAccessLink.fromEnvelope(putJson("/api/admin/backup-access/" + id, backupAccessPayload(title, url, userIds)))
    suspend fun adminDeleteBackupAccess(id: Long): JSONObject = deleteJson("/api/admin/backup-access/" + id)
    suspend fun adminPost(path: String, body: JSONObject = JSONObject()): JSONObject = postJson(path, body)
    suspend fun adminDelete(path: String): JSONObject = deleteJson(path)
}
