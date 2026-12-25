package com.artisha.engineer.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminPlanModelsTest {
    @Test fun overviewParsesPlanCatalogAndPerUserPlan() {
        val overview = AdminOverview.fromJson(JSONObject("""
            {
              "users": [
                {"id": 7, "email": "u@example.test", "plan_gb": 1000, "plan_days": 30,
                 "plan_expires_at": 1800086400, "plan": {"code": "Plus", "name": "Плюс", "traffic_gb": 1000},
                 "subscription_url": "https://vpn.example.test:1488/demo/admin-only-token"},
                {"id": 8, "email": "v@example.test", "plan_gb": 9999}
              ],
              "plans": [
                {"code": "lite", "name": "Лайт", "traffic_gb": 500},
                {"code": "plus", "name": "Плюс", "traffic_gb": 1000, "tagline": "Больше трафика", "features": ["1000 ГБ", "Все локации"]}
              ],
              "counts": {"total": 2, "active": 2},
              "node_online": true, "core_api_online": true
            }
        """))

        assertEquals(2, overview.users.size)
        assertEquals(2, overview.plans.size)
        assertEquals("plus", overview.users[0].plan?.code)
        assertEquals("Плюс", overview.users[0].currentPlan(overview.plans).label)
        assertEquals(1000L, overview.users[0].currentPlan(overview.plans).trafficGb)
        assertEquals("Больше трафика", overview.plans[1].tagline)
        assertEquals(listOf("1000 ГБ", "Все локации"), overview.plans[1].features)
        assertEquals("https://vpn.example.test:1488/demo/admin-only-token", overview.users[0].subscriptionUrl)
        assertEquals("", overview.users[1].subscriptionUrl)

        // A server without per-user plan still resolves through the backend's traffic thresholds.
        assertNull(overview.users[1].plan)
        assertEquals("premium", overview.users[1].currentPlan(overview.plans).code)
        assertEquals("Премиум", overview.users[1].currentPlan(overview.plans).label)
        assertEquals(9999L, overview.users[1].currentPlan(overview.plans).trafficGb)
    }

    @Test fun trafficThresholdsMatchBackend() {
        assertEquals("lite", planCodeForTraffic(1))
        assertEquals("lite", planCodeForTraffic(500))
        assertEquals("plus", planCodeForTraffic(501))
        assertEquals("plus", planCodeForTraffic(1000))
        assertEquals("premium", planCodeForTraffic(1001))
        assertEquals("premium", planCodeForTraffic(9999))
    }

    @Test fun planChangeValidationMatchesEndpointContract() {
        assertNull(validatePlanChange("lite", 0))
        assertNull(validatePlanChange("plus", 90))
        assertNull(validatePlanChange("premium", PLAN_MAX_DAYS))
        assertNotNull(validatePlanChange("premium", PLAN_MAX_DAYS + 1))
        assertNotNull(validatePlanChange("plus", -1))
        assertNotNull(validatePlanChange("plus", null))
        assertNotNull(validatePlanChange("gold", 30))
        assertNotNull(validatePlanChange("plus", 30, listOf(PlanInfo("lite", "Лайт", 500))))
    }

    @Test fun initialDaysPreservesIndefiniteAndRemainingTerm() {
        val now = 1_700_000_000L
        assertEquals(0L, initialPlanDays(null, now))
        assertEquals(0L, initialPlanDays(0L, now))
        assertEquals(30L, initialPlanDays(now - 1, now))
        assertEquals(30L, initialPlanDays(now, now))
        assertEquals(10L, initialPlanDays(now + 10 * 86400L, now))
        assertEquals(11L, initialPlanDays(now + 10 * 86400L + 1, now))
        assertEquals(3650L, initialPlanDays(now + 5000 * 86400L, now))
    }

    @Test fun planChangeResultParsesEndpointResponse() {
        val result = UserPlanChangeResult.fromJson(JSONObject("""
            {"ok":true,"plan":{"code":"premium","name":"Премиум","traffic_gb":9999},
             "traffic_gb":9999,"days":90,"expires_at":1800086400,"applied_to_sui":true}
        """))
        assertTrue(result.ok)
        assertEquals("premium", result.plan?.code)
        assertEquals("Премиум", result.plan?.label)
        assertEquals(9999L, result.trafficGb)
        assertEquals(90L, result.days)
        assertEquals(1800086400L, result.expiresAt)
        assertTrue(result.appliedToSui)

        val noKey = UserPlanChangeResult.fromJson(JSONObject("""{"ok":true,"traffic_gb":500,"days":0,"expires_at":0,"applied_to_sui":false}"""))
        assertNull(noKey.plan)
        assertEquals(0L, noKey.days)
    }
}
