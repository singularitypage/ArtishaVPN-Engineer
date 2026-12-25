package com.artisha.engineer.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.artisha.engineer.AppState
import com.artisha.engineer.data.AdminCounts
import com.artisha.engineer.data.AdminLive
import com.artisha.engineer.data.AdminOverview
import com.artisha.engineer.data.AdminUser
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
    subscriptionUrl: String = "https://vpn.example.test:1488/demo/SECRET-TOKEN-$id",
): AdminUser {
    val nowSec = System.currentTimeMillis() / 1000
    val days = if (expiresAt == null) 0L else ((expiresAt - nowSec) / 86400L).coerceAtLeast(0L)
    return AdminUser(
        base = adminTestUserDto(id = id, name = name, email = email, planGb = planGb, planDays = days, expiresAt = expiresAt),
        isOwner = false, isSelf = isSelf, ownerAppointed = false, canDemote = false,
        live = false, used = 12_000_000_000L, expiry = expiresAt ?: 0L,
        volume = planGb * 1024L * 1024L * 1024L, plan = plan, subscriptionUrl = subscriptionUrl,
    )
}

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
