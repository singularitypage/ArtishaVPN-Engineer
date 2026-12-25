package com.artisha.engineer.data

import org.json.JSONObject

/** A tariff plan from the backend catalog (`plans`, `plan` on admin overview users). */
data class PlanInfo(
    val code: String,
    val name: String,
    val trafficGb: Long,
    val tagline: String = "",
    val features: List<String> = emptyList(),
) {
    val label: String get() = name.ifBlank { code }

    companion object {
        fun fromJson(o: JSONObject): PlanInfo = PlanInfo(
            code = o.s("code").trim().lowercase(),
            name = o.s("name").trim(),
            trafficGb = o.optLong("traffic_gb"),
            tagline = o.s("tagline"),
            features = o.optJSONArray("features")?.let { arr ->
                (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotBlank() } }
            } ?: emptyList(),
        )
    }
}

/** Fallback for older backends that do not include the catalog in `/api/admin/overview`. */
fun defaultPlanCatalog(): List<PlanInfo> = listOf(
    PlanInfo("lite", "Лайт", 500),
    PlanInfo("plus", "Плюс", 1000),
    PlanInfo("premium", "Премиум", 9999),
)

/** Mirrors the backend thresholds used when an old overview has no per-user `plan` object. */
fun planCodeForTraffic(gb: Long): String = when {
    gb <= 500 -> "lite"
    gb <= 1000 -> "plus"
    else -> "premium"
}

fun AdminUser.currentPlan(plans: List<PlanInfo> = defaultPlanCatalog()): PlanInfo {
    val code = plan?.code?.takeIf { it.isNotBlank() } ?: planCodeForTraffic(base.planGb)
    return plans.firstOrNull { it.code == code }
        ?: plan?.takeIf { it.code == code }
        ?: defaultPlanCatalog().firstOrNull { it.code == code }
        ?: PlanInfo(code, code, plan?.trafficGb ?: base.planGb)
}

const val PLAN_MAX_DAYS = 3650L

/**
 * Pre-fills the duration field without extending or truncating the current expiry by accident:
 * indefinite stays indefinite, an expired plan gets a fresh 30 days, a live plan keeps its
 * remaining whole days (rounded up, as the backend treats `days` from now).
 */
fun initialPlanDays(expiresAt: Long?, nowSec: Long): Long {
    if (expiresAt == null || expiresAt <= 0L) return 0L
    val remaining = expiresAt - nowSec
    if (remaining <= 0L) return 30L
    return ((remaining - 1L) / 86400L + 1L).coerceIn(1L, PLAN_MAX_DAYS)
}

fun validatePlanChange(code: String, days: Long?, plans: List<PlanInfo> = defaultPlanCatalog()): String? = when {
    plans.none { it.code == code } -> "Выбери тариф из списка"
    days == null -> "Укажи срок в целых днях"
    days !in 0L..PLAN_MAX_DAYS -> "Срок тарифа — от 0 до 3650 дней (0 — бессрочно)"
    else -> null
}

data class UserPlanChangeResult(
    val ok: Boolean,
    val plan: PlanInfo?,
    val trafficGb: Long,
    val days: Long,
    val expiresAt: Long,
    val appliedToSui: Boolean,
) {
    companion object {
        fun fromJson(o: JSONObject): UserPlanChangeResult = UserPlanChangeResult(
            ok = o.bool("ok"),
            plan = o.optJSONObject("plan")?.let { PlanInfo.fromJson(it) },
            trafficGb = o.optLong("traffic_gb"),
            days = o.optLong("days"),
            expiresAt = o.optLong("expires_at"),
            appliedToSui = o.bool("applied_to_sui"),
        )
    }
}
