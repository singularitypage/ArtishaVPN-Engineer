package com.artisha.engineer.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.artisha.engineer.AppState
import com.artisha.engineer.data.AdminCounts
import com.artisha.engineer.data.AdminLive
import com.artisha.engineer.data.AdminOverview
import com.artisha.engineer.data.AdminUser
import com.artisha.engineer.data.AdminUserConfigs
import com.artisha.engineer.data.KeyInfo
import com.artisha.engineer.data.KeyLink
import com.artisha.engineer.data.AuditEntry
import com.artisha.engineer.data.CoreInfo
import com.artisha.engineer.data.Invitation
import com.artisha.engineer.data.Maintenance
import com.artisha.engineer.data.PlanInfo
import com.artisha.engineer.data.Throughput
import com.artisha.engineer.data.UserDto
import com.artisha.engineer.data.defaultPlanCatalog

internal fun adminTestUserDto(
    id: Long = 2,
    name: String = "Иван Петров",
    email: String = "ivan@example.test",
    planGb: Long = 500,
    planDays: Long = 30,
    expiresAt: Long? = System.currentTimeMillis() / 1000 + 10 * 86400,
    suiClientId: Long? = 9000 + id,
): UserDto = UserDto(
    id = id, email = email, name = name, realName = name, role = "user", status = "active",
    profileCompleted = true, avatarUrl = "", accessState = "active", accessCodeIssued = false,
    planDays = planDays, planGb = planGb, planExpiresAt = expiresAt,
    telegramId = null, telegramUsername = null, createdAt = 1_790_000_000L,
    lastLoginAt = 1_790_000_000L, keyCreatedAt = 1_790_000_000L, accessCodeExpiresAt = null,
    suiClientId = suiClientId,
)

internal fun adminTestAdminUser(
    id: Long = 2,
    name: String = "Иван Петров",
    email: String = "ivan@example.test",
    plan: PlanInfo? = PlanInfo("lite", "Лайт", 500),
    planGb: Long = plan?.trafficGb ?: 500,
    expiresAt: Long? = System.currentTimeMillis() / 1000 + 10 * 86400,
    isSelf: Boolean = false,
): AdminUser {
    val nowSec = System.currentTimeMillis() / 1000
    val days = if (expiresAt == null) 0L else ((expiresAt - nowSec) / 86400L).coerceAtLeast(0L)
    return AdminUser(
        base = adminTestUserDto(id = id, name = name, email = email, planGb = planGb, planDays = days, expiresAt = expiresAt),
        isOwner = false, isSelf = isSelf, ownerAppointed = false, canDemote = false,
        live = false, used = 12_000_000_000L, expiry = expiresAt ?: 0L,
        volume = planGb * 1024L * 1024L * 1024L, plan = plan,
    )
}

internal fun adminTestConfigs(
    subscriptionUrl: String = "https://vpn.example.test:1488/demo/config-test-token-12345",
    links: List<KeyLink> = listOf(
        KeyLink("vless", "VLESS Reality", "vless://demo@vpn.example.test:9443?security=reality#ARTISHA-REALITY"),
        KeyLink("hysteria2", "Hysteria2", "hysteria2://demo@vpn.example.test:447?security=tls#ARTISHA-QUIC"),
        KeyLink("trojan", "Trojan Reality", "trojan://demo@vpn.example.test:449?security=reality#ARTISHA-TROJAN"),
    ),
    inboundIds: List<Long> = listOf(1L, 2L, 3L, 4L),
): AdminUserConfigs = AdminUserConfigs(
    hasKey = true, message = "", inboundIds = inboundIds,
    key = KeyInfo(
        id = 9002, name = "[Artisha Continuum] Web 0002", used = 12_000_000_000L,
        volume = 500L * 1024L * 1024L * 1024L, expiry = System.currentTimeMillis() / 1000 + 30 * 86400,
        enable = true, subscriptionUrl = subscriptionUrl, links = links, daysLeft = 30,
        expired = false, percent = 2.4,
    ),
)

internal fun adminTestOverview(
    users: List<AdminUser>,
    plans: List<PlanInfo> = defaultPlanCatalog(),
    invitations: List<Invitation> = emptyList(),
    audit: List<AuditEntry> = emptyList(),
    counts: AdminCounts? = null,
): AdminOverview = AdminOverview(
    users = users, invitations = invitations,
    counts = counts ?: AdminCounts(users.size, users.count { it.base.status == "active" }, 0, 0, users.count { it.base.suiClientId != null }, invitations.size),
    audit = audit, nodeOnline = true, coreApiOnline = true, plans = plans,
)

internal fun adminTestLive(active: Boolean = true): AdminLive = AdminLive(
    active = active, systemd = "active",
    core = CoreInfo("running", true, 18.4, 25.2, 520_000_000, 2_063_000_000, 42, 7, 148, 11500, 1.7, "1.5.11"),
    throughput = Throughput(120000, 95000, 35171402524, 40541355131),
    maintenance = Maintenance(false, ""),
)

internal fun adminTestState(): AppState {
    val state = AppState(ApplicationProvider.getApplicationContext<Context>())
    state.previewNoNetwork = true
    state.booting = false
    return state
}
