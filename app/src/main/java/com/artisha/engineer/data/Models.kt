package com.artisha.engineer.data

import org.json.JSONArray
import org.json.JSONObject

fun JSONObject.s(key: String): String = if (isNull(key)) "" else optString(key, "")
fun JSONObject.longOrNull(key: String): Long? = if (isNull(key)) null else optLong(key, 0L)
fun JSONObject.intOrNull(key: String): Int? = if (isNull(key)) null else optInt(key, 0)
fun JSONObject.doubleOrNull(key: String): Double? = if (isNull(key)) null else optDouble(key, 0.0)
fun JSONObject.bool(key: String): Boolean = !isNull(key) && optBoolean(key, false)

data class UserDto(
    val id: Long, val email: String, val name: String, val realName: String,
    val role: String, val status: String, val profileCompleted: Boolean,
    val avatarUrl: String, val accessState: String, val accessCodeIssued: Boolean,
    val planDays: Long, val planGb: Long, val planExpiresAt: Long?,
    val telegramId: Long?, val telegramUsername: String?, val createdAt: Long,
    val lastLoginAt: Long?, val keyCreatedAt: Long?, val accessCodeExpiresAt: Long?,
    val suiClientId: Long?,
    val rejected: Boolean = false,
    val rejectionReason: String = "",
) {
    val isAdmin: Boolean get() = role == "admin"
    val displayName: String get() = if (name.isNotBlank()) name else realName.ifBlank { email }
    companion object {
        fun fromJson(o: JSONObject): UserDto = UserDto(
            id = o.optLong("id"), email = o.s("email"), name = o.s("name"), realName = o.s("real_name"),
            role = o.s("role").ifBlank { "user" }, status = o.s("status").ifBlank { "pending" },
            profileCompleted = o.bool("profile_completed"), avatarUrl = o.s("avatar_url"),
            accessState = o.s("access_state"), accessCodeIssued = o.bool("access_code_issued"),
            planDays = o.optLong("plan_days"), planGb = o.optLong("plan_gb"),
            planExpiresAt = o.longOrNull("plan_expires_at"), telegramId = o.longOrNull("telegram_id"),
            telegramUsername = o.longOrNull("telegram_id")?.let { o.s("telegram_username").ifBlank { null } },
            createdAt = o.optLong("created_at"), lastLoginAt = o.longOrNull("last_login_at"),
            keyCreatedAt = o.longOrNull("key_created_at"), accessCodeExpiresAt = o.longOrNull("access_code_expires_at"),
            suiClientId = o.longOrNull("sui_client_id"),
            rejected = o.bool("rejected"),
            rejectionReason = o.s("rejection_reason"),
        )
    }
}

data class KeyLink(val scheme: String, val remark: String, val uri: String)
data class KeyInfo(
    val id: Long, val name: String, val used: Long, val volume: Long, val expiry: Long,
    val enable: Boolean, val subscriptionUrl: String, val links: List<KeyLink>,
    val daysLeft: Long?, val expired: Boolean, val percent: Double,
    val lastOnline: Long = 0, val lastIpCount: Long = 0, val limitIp: Long = 0,
    val ipLimitMode: String = "", val autoReset: Boolean = false, val resetDays: Long = 0,
    val nextReset: Long = 0, val totalUp: Long = 0, val totalDown: Long = 0,
    val group: String = "", val desc: String = "",
) {
    companion object {
        fun fromJson(o: JSONObject): KeyInfo {
            val list = mutableListOf<KeyLink>()
            o.optJSONArray("links")?.let { arr -> for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { x ->
                list.add(KeyLink(x.s("scheme"), x.s("remark"), x.s("uri")))
            } }
            return KeyInfo(
                id = o.optLong("id"), name = o.s("name"), used = o.optLong("used"), volume = o.optLong("volume"),
                expiry = o.optLong("expiry"), enable = o.bool("enable"), subscriptionUrl = o.s("subscription_url"),
                links = list, daysLeft = o.longOrNull("days_left"), expired = o.bool("expired"),
                percent = o.doubleOrNull("percent") ?: 0.0,
                lastOnline = o.optLong("last_online"), lastIpCount = o.optLong("last_ip_count"),
                limitIp = o.optLong("limit_ip"), ipLimitMode = o.s("ip_limit_mode").ifBlank { "monitor" },
                autoReset = o.bool("auto_reset"), resetDays = o.optLong("reset_days"),
                nextReset = o.optLong("next_reset"), totalUp = o.optLong("total_up"), totalDown = o.optLong("total_down"),
                group = o.s("group"), desc = o.s("desc"),
            )
        }
    }
}

data class PlanLimits(val planGb: Long, val planDays: Long)
data class MePayload(
    val user: UserDto, val key: KeyInfo?, val keyError: String?, val accessState: String,
    val nodeOnline: Boolean, val limits: PlanLimits, val oauthConfigured: Boolean, val csrf: String,
) {
    companion object {
        fun fromJson(o: JSONObject, csrfFallback: String = ""): MePayload = MePayload(
            user = UserDto.fromJson(o.getJSONObject("user")),
            key = o.optJSONObject("key")?.let { KeyInfo.fromJson(it) },
            keyError = if (o.isNull("key_error")) null else o.optString("key_error").ifBlank { null },
            accessState = o.s("access_state"), nodeOnline = o.optJSONObject("node")?.bool("online") ?: false,
            limits = o.optJSONObject("limits")?.let { PlanLimits(it.optLong("plan_gb"), it.optLong("plan_days")) } ?: PlanLimits(0, 0),
            oauthConfigured = o.bool("oauth_configured"),
            csrf = o.optString("csrf", csrfFallback),
        )
    }
}

data class Maintenance(val enabled: Boolean, val message: String, val updatedAt: Long = 0, val updatedBy: Long? = null) {
    companion object { fun fromJson(o: JSONObject): Maintenance = Maintenance(o.bool("enabled"), o.s("message"), o.optLong("updated_at"), o.longOrNull("updated_by")) }
}

data class MonitorSample(val t: Long, val latencyMs: Double, val online: Boolean)
data class MonitorMetrics(
    val online: Boolean, val status: String, val tcp: Map<String, Boolean>,
    val availabilityPercent: Double?, val checkedAt: Long, val coreLatencyMs: Double?,
    val history: List<MonitorSample>, val sampleCount: Long, val observationHours: Double,
    val intervalSeconds: Long,
) {
    companion object {
        fun fromJson(o: JSONObject): MonitorMetrics {
            val tcp = linkedMapOf<String, Boolean>()
            o.optJSONObject("tcp")?.let { t -> for (k in t.keys()) tcp[k] = t.bool(k) }
            val hist = mutableListOf<MonitorSample>()
            o.optJSONArray("history")?.let { arr -> for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { h ->
                hist.add(MonitorSample(h.optLong("t"), h.optDouble("latency_ms", 0.0), h.bool("online")))
            } }
            return MonitorMetrics(o.bool("online"), o.s("status"), tcp, o.doubleOrNull("availability_percent"),
                o.optLong("checked_at"), o.doubleOrNull("core_latency_ms"), hist, o.optLong("sample_count"),
                o.optDouble("observation_hours", 24.0), o.optLong("interval_seconds"))
        }
    }
}
data class MonitorPayload(val metrics: MonitorMetrics, val maintenance: Maintenance)
data class ServiceStatus(val version: String, val nodeOnline: Boolean, val nodeStatus: String, val coreLatencyMs: Double?, val protocols: Int, val countries: Int)
data class AuthMethods(val google: Boolean, val telegram: Boolean, val telegramUsername: String, val version: String)
data class AndroidApk(val name: String, val versionName: String, val sizeBytes: Long, val url: String)
data class AndroidLatest(val ok: Boolean, val versionName: String, val versionCode: Int, val downloadUrl: String, val releaseUrl: String, val publishedAt: String, val sizeBytes: Long)

data class AuditEntry(val at: Long, val actorId: Long?, val action: String, val target: String, val details: String)
data class Invitation(
    val id: Long, val code: String, val email: String, val note: String, val url: String,
    val uses: Long, val maxUses: Long, val createdAt: Long, val expiresAt: Long?,
    val planDays: Long, val planGb: Long, val state: String, val revokedAt: Long?,
) {
    companion object { fun fromJson(o: JSONObject): Invitation = Invitation(o.optLong("id"), o.s("code"), o.s("email"), o.s("note"), o.s("url"), o.optLong("uses"), o.optLong("max_uses"), o.optLong("created_at"), o.longOrNull("expires_at"), o.optLong("plan_days"), o.optLong("plan_gb"), o.s("state"), o.longOrNull("revoked_at")) }
}
data class AdminCounts(val total: Int, val active: Int, val pending: Int, val suspended: Int, val keys: Int, val invitesActive: Int)
data class AdminUser(
    val base: UserDto, val isOwner: Boolean, val isSelf: Boolean, val ownerAppointed: Boolean,
    val canDemote: Boolean, val live: Boolean, val used: Long, val expiry: Long, val volume: Long,
    val plan: PlanInfo? = null,
) {
    val id: Long get() = base.id
    companion object { fun fromJson(o: JSONObject): AdminUser = AdminUser(UserDto.fromJson(o), o.bool("is_owner"), o.bool("is_self"), o.bool("owner_appointed"), o.bool("can_demote"), o.bool("live"), o.optLong("used"), o.optLong("expiry"), o.optLong("volume"), o.optJSONObject("plan")?.let { PlanInfo.fromJson(it) }) }
}
data class AdminUserConfigs(
    val hasKey: Boolean,
    val message: String,
    val key: KeyInfo?,
    val inboundIds: List<Long>,
) {
    companion object {
        fun fromJson(o: JSONObject): AdminUserConfigs {
            val ids = mutableListOf<Long>()
            o.optJSONArray("inbound_ids")?.let { a -> for (i in 0 until a.length()) ids.add(a.optLong(i)) }
            return AdminUserConfigs(o.bool("has_key"), o.s("message"), o.optJSONObject("key")?.let { KeyInfo.fromJson(it) }, ids)
        }
    }
}

data class AdminOverview(
    val users: List<AdminUser>, val invitations: List<Invitation>, val counts: AdminCounts,
    val audit: List<AuditEntry>, val nodeOnline: Boolean, val coreApiOnline: Boolean,
    val plans: List<PlanInfo> = emptyList(),
) {
    companion object { fun fromJson(o: JSONObject): AdminOverview {
        val us = mutableListOf<AdminUser>(); o.optJSONArray("users")?.let { a -> for (i in 0 until a.length()) us.add(AdminUser.fromJson(a.getJSONObject(i))) }
        val iv = mutableListOf<Invitation>(); o.optJSONArray("invitations")?.let { a -> for (i in 0 until a.length()) iv.add(Invitation.fromJson(a.getJSONObject(i))) }
        val au = mutableListOf<AuditEntry>(); o.optJSONArray("audit")?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.let { x -> au.add(AuditEntry(x.optLong("at"), x.longOrNull("actor_id"), x.s("action"), x.s("target"), x.s("details"))) } }
        val pl = mutableListOf<PlanInfo>(); o.optJSONArray("plans")?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.let { pl.add(PlanInfo.fromJson(it)) } }
        val c = o.optJSONObject("counts")
        return AdminOverview(us, iv, AdminCounts(c?.optInt("total") ?: 0, c?.optInt("active") ?: 0, c?.optInt("pending") ?: 0, c?.optInt("suspended") ?: 0, c?.optInt("keys") ?: 0, c?.optInt("invites_active") ?: 0), au, o.bool("node_online"), o.bool("core_api_online"), pl)
    } }
}
data class CoreInfo(
    val state: String, val running: Boolean, val cpuPercent: Double?, val memoryPercent: Double?,
    val memoryUsed: Long?, val memoryTotal: Long?, val clients: Int?, val inbounds: Int?,
    val threads: Int?, val uptimeS: Long?, val latencyMs: Double?, val appVersion: String?,
)
data class Throughput(val rxBytesPerSecond: Long, val txBytesPerSecond: Long, val rxTotalBytes: Long, val txTotalBytes: Long)
data class AdminLive(
    val active: Boolean, val systemd: String, val core: CoreInfo, val throughput: Throughput, val maintenance: Maintenance,
) {
    companion object { fun fromJson(o: JSONObject): AdminLive {
        val sv = o.optJSONObject("service"); val co = o.optJSONObject("core") ?: JSONObject(); val th = o.optJSONObject("throughput") ?: JSONObject()
        return AdminLive(sv?.bool("active") ?: false, sv?.s("systemd") ?: "unknown",
            CoreInfo(co.s("state").ifBlank { "unknown" }, co.bool("running"), co.doubleOrNull("cpu_percent"), co.doubleOrNull("memory_percent"), co.longOrNull("memory_used"), co.longOrNull("memory_total"), co.intOrNull("clients"), co.intOrNull("inbounds"), co.intOrNull("threads"), co.longOrNull("uptime_s"), co.doubleOrNull("latency_ms"), co.s("app_version").ifBlank { null }),
            Throughput(th.optLong("rx_bytes_per_second"), th.optLong("tx_bytes_per_second"), th.optLong("rx_total_bytes"), th.optLong("tx_total_bytes")),
            Maintenance.fromJson(o.optJSONObject("maintenance") ?: JSONObject()))
    } }
}


data class SuiClient(
    val id: Long, val name: String, val enable: Boolean, val group: String, val desc: String,
    val volume: Long, val up: Long, val down: Long, val used: Long, val totalUp: Long, val totalDown: Long,
    val expiry: Long, val lastOnline: Long, val lastIpCount: Long, val limitIp: Long,
    val ipLimitMode: String, val autoReset: Boolean, val resetDays: Long, val nextReset: Long,
    val online: Boolean, val linkedUserId: Long?, val linkedEmail: String?, val linkedName: String?,
    val inbounds: List<Long> = emptyList(),
) {
    companion object {
        fun fromJson(o: JSONObject): SuiClient = SuiClient(
            id = o.optLong("id"), name = o.s("name"), enable = o.bool("enable"), group = o.s("group"), desc = o.s("desc"),
            volume = o.optLong("volume"), up = o.optLong("up"), down = o.optLong("down"), used = o.optLong("used"),
            totalUp = o.optLong("total_up"), totalDown = o.optLong("total_down"), expiry = o.optLong("expiry"),
            lastOnline = o.optLong("last_online"), lastIpCount = o.optLong("last_ip_count"), limitIp = o.optLong("limit_ip"),
            ipLimitMode = o.s("ip_limit_mode"), autoReset = o.bool("auto_reset"), resetDays = o.optLong("reset_days"),
            nextReset = o.optLong("next_reset"), online = o.bool("online"), linkedUserId = o.longOrNull("linked_user_id"),
            linkedEmail = if (o.isNull("linked_email")) null else o.s("linked_email"),
            linkedName = if (o.isNull("linked_name")) null else o.s("linked_name"),
            inbounds = o.optJSONArray("inbounds")?.let { a -> (0 until a.length()).map { a.optLong(it) } } ?: emptyList(),
        )
    }
}
data class SuiSyncStatus(val at: Long, val ok: Boolean, val changed: Int, val total: Int, val online: Int, val error: String) {
    companion object { fun fromJson(o: JSONObject?): SuiSyncStatus = if (o == null) SuiSyncStatus(0,false,0,0,0,"") else SuiSyncStatus(o.optLong("at"), o.bool("ok"), o.optInt("changed"), o.optInt("total"), o.optInt("online"), o.s("error")) }
}
data class SuiInbound(val id: Long, val type: String, val tag: String, val listen: String, val listenPort: Long, val tlsId: Long, val usersCount: Int) {
    companion object { fun fromJson(o: JSONObject) = SuiInbound(o.optLong("id"), o.s("type"), o.s("tag"), o.s("listen"), o.optLong("listen_port"), o.optLong("tls_id"), o.optInt("users_count")) }
}
data class SuiSnapshot(
    val at: Long, val total: Int, val online: Int, val enabled: Int, val disabled: Int, val expired: Int, val linked: Int,
    val usedBytes: Long, val volumeBytes: Long, val enableTraffic: Boolean, val clients: List<SuiClient>, val sync: SuiSyncStatus,
    val inbounds: List<SuiInbound> = emptyList(),
) {
    companion object { fun fromJson(o: JSONObject): SuiSnapshot {
        val clients = mutableListOf<SuiClient>(); o.optJSONArray("clients")?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.let { clients.add(SuiClient.fromJson(it)) } }
        val inbounds = mutableListOf<SuiInbound>(); o.optJSONArray("inbounds")?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.let { inbounds.add(SuiInbound.fromJson(it)) } }
        return SuiSnapshot(o.optLong("at"), o.optInt("total"), o.optInt("online"), o.optInt("enabled"), o.optInt("disabled"), o.optInt("expired"), o.optInt("linked"), o.optLong("used_bytes"), o.optLong("volume_bytes"), o.bool("enable_traffic"), clients, SuiSyncStatus.fromJson(o.optJSONObject("sync")), inbounds)
    } }
}


data class AppNotification(
    val id: Long, val kind: String, val title: String, val body: String, val createdAt: Long,
    val read: Boolean, val dataUserId: Long?, val dataName: String, val dataEmail: String, val dataTicketId: Long? = null, val stale: Boolean = false,
) {
    companion object {
        fun fromJson(o: JSONObject): AppNotification {
            val d = o.optJSONObject("data")
            return AppNotification(o.optLong("id"), o.s("kind"), o.s("title"), o.s("body"), o.optLong("created_at"), o.bool("read"), d?.longOrNull("user_id"), d?.s("name") ?: "", d?.s("email") ?: "", d?.longOrNull("ticket_id"), o.bool("stale"))
        }
    }
}
data class NotificationFeed(val items: List<AppNotification>, val unread: Int, val latestId: Long) {
    companion object {
        fun fromJson(o: JSONObject): NotificationFeed {
            val list = mutableListOf<AppNotification>()
            o.optJSONArray("notifications")?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.let { list.add(AppNotification.fromJson(it)) } }
            return NotificationFeed(list, o.optInt("unread"), o.optLong("latest_id"))
        }
    }
}

data class SuiPanelAccess(val url: String, val cookieName: String, val cookieValue: String) {
    companion object { fun fromJson(o: JSONObject) = SuiPanelAccess(o.s("url"), o.s("cookie_name"), o.s("cookie_value")) }
}

data class SupportTicketUser(val id: Long, val name: String, val email: String)
data class SupportTicketSummary(
    val id: Long, val subject: String, val status: String, val createdAt: Long, val updatedAt: Long,
    val escalated: Boolean, val escalatedAt: Long?, val closedAt: Long?, val closeReason: String,
    val lastMessage: String, val lastAuthor: String, val messageCount: Int, val unread: Int,
    val user: SupportTicketUser? = null,
) {
    companion object {
        fun fromJson(o: JSONObject): SupportTicketSummary {
            val u = o.optJSONObject("user")
            return SupportTicketSummary(
                id = o.optLong("id"), subject = o.s("subject"), status = o.s("status"), createdAt = o.optLong("created_at"), updatedAt = o.optLong("updated_at"),
                escalated = o.bool("escalated"), escalatedAt = o.longOrNull("escalated_at"), closedAt = o.longOrNull("closed_at"), closeReason = o.s("close_reason"),
                lastMessage = o.s("last_message"), lastAuthor = o.s("last_author"), messageCount = o.optInt("message_count"), unread = o.optInt("unread"),
                user = u?.let { SupportTicketUser(it.optLong("id"), it.s("name"), it.s("email")) },
            )
        }
    }
}
data class SupportTicketMessage(
    val id: Long, val ticketId: Long, val authorType: String, val authorName: String, val authorRole: String,
    val body: String, val createdAt: Long, val hasScreenshot: Boolean, val screenshotUrl: String,
) {
    companion object {
        fun fromJson(o: JSONObject): SupportTicketMessage = SupportTicketMessage(
            id = o.optLong("id"), ticketId = o.optLong("ticket_id"), authorType = o.s("author_type"), authorName = o.s("author_name"), authorRole = o.s("author_role"),
            body = o.s("body"), createdAt = o.optLong("created_at"), hasScreenshot = o.bool("has_screenshot"), screenshotUrl = o.s("screenshot_url"),
        )
    }
}
data class SupportTicketDetail(val ticket: SupportTicketSummary, val messages: List<SupportTicketMessage>, val canEscalate: Boolean) {
    companion object {
        fun fromJson(o: JSONObject): SupportTicketDetail {
            val list = mutableListOf<SupportTicketMessage>()
            o.optJSONArray("messages")?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.let { list.add(SupportTicketMessage.fromJson(it)) } }
            return SupportTicketDetail(SupportTicketSummary.fromJson(o.getJSONObject("ticket")), list, o.bool("can_escalate"))
        }
    }
}
data class SupportCounts(val total: Int = 0, val open: Int = 0, val escalated: Int = 0, val answered: Int = 0, val closed: Int = 0)
data class SupportTicketList(val tickets: List<SupportTicketSummary>, val counts: SupportCounts) {
    companion object {
        fun fromJson(o: JSONObject): SupportTicketList {
            val list = mutableListOf<SupportTicketSummary>()
            o.optJSONArray("tickets")?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.let { list.add(SupportTicketSummary.fromJson(it)) } }
            val c = o.optJSONObject("counts") ?: JSONObject()
            return SupportTicketList(list, SupportCounts(c.optInt("total"), c.optInt("open"), c.optInt("escalated"), c.optInt("answered"), c.optInt("closed")))
        }
    }
}


data class TelemetryUsageBucket(val at: Long, val samples: Int, val connected: Int)
data class TelemetryEvent(val at: Long, val kind: String, val text: String)

data class TelemetryClient(
    val id: String, val platform: String, val hostname: String, val os: String, val ip: String,
    val version: String, val mode: String, val phase: String, val profile: String,
    val connected: Boolean, val configOrigin: String, val configServer: String,
    val configProtocol: String, val configSubscription: String,
    val lastSeen: Long, val firstSeen: Long, val online: Boolean, val ago: Long,
    val logBytes: Int, val logsAt: Long, val logs: String = "",
    val hardwareId: String = "", val deviceModel: String = "", val androidVersion: String = "",
    val androidSdk: Int = 0, val buildNumber: String = "", val lastAlertAt: Long = 0L,
    val alertCount: Int = 0, val banned: Boolean = false, val banReason: String = "",
    val history: List<TelemetryUsageBucket> = emptyList(), val events: List<TelemetryEvent> = emptyList(),
) {
    val isMobile: Boolean get() = platform == "mobile"
    val originLabel: String get() = when (configOrigin) { "own" -> "СВОЙ КОНФИГ"; "third_party" -> "СТОРОННИЙ КОНФИГ"; else -> "ИСТОЧНИК НЕИЗВЕСТЕН" }
    companion object {
        fun fromJson(o: JSONObject): TelemetryClient {
            val hist = mutableListOf<TelemetryUsageBucket>()
            o.optJSONArray("history")?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.let { h ->
                hist.add(TelemetryUsageBucket(h.optLong("at"), h.optInt("samples"), h.optInt("connected")))
            } }
            val events = mutableListOf<TelemetryEvent>()
            o.optJSONArray("events")?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.let { e ->
                events.add(TelemetryEvent(e.optLong("at"), e.s("kind"), e.s("text")))
            } }
            return TelemetryClient(
                o.s("id"), o.s("platform"), o.s("hostname"), o.s("os"), o.s("ip"), o.s("version"),
                o.s("mode"), o.s("phase"), o.s("profile"), o.bool("connected"), o.s("config_origin"),
                o.s("config_server"), o.s("config_protocol"), o.s("config_subscription"),
                o.optLong("last_seen"), o.optLong("first_seen"), o.bool("online"), o.optLong("ago"),
                o.optInt("log_bytes"), o.optLong("logs_at"), o.s("logs"),
                o.s("hardware_id"), o.s("device_model"), o.s("android_version"), o.optInt("android_sdk"),
                o.s("build_number"), o.optLong("last_alert_at"), o.optInt("alert_count"), o.bool("banned"),
                o.s("ban_reason"), hist, events,
            )
        }
    }
}

data class TelemetryList(
    val total: Int, val online: Int, val connected: Int, val retentionDays: Int, val now: Long, val clients: List<TelemetryClient>,
) {
    companion object {
        fun fromJson(o: JSONObject): TelemetryList {
            val list = mutableListOf<TelemetryClient>()
            o.optJSONArray("clients")?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.let { list.add(TelemetryClient.fromJson(it)) } }
            return TelemetryList(o.optInt("total"), o.optInt("online"), o.optInt("connected"), o.optInt("retention_days", 3), o.optLong("now"), list)
        }
    }
}
