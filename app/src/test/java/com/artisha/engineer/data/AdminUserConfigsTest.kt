package com.artisha.engineer.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdminUserConfigsTest {
    @Test fun parsesOnDemandKeySubscriptionLinksAndInbounds() {
        val config = AdminUserConfigs.fromJson(JSONObject("""
            {
              "ok": true, "has_key": true, "message": "",
              "inbound_ids": [1, 4],
              "key": {
                "id": 9002, "name": "Test", "used": 123456, "volume": 987654321,
                "expiry": 1800086400, "enable": true,
                "subscription_url": "https://vpn.example.test:1488/demo/token",
                "links": [
                  {"scheme": "vless", "remark": "VLESS Reality", "uri": "vless://demo@vpn.example.test:9443?security=reality#TEST"},
                  {"scheme": "hysteria2", "remark": "Hysteria2", "uri": "hysteria2://demo@vpn.example.test:447#TEST"}
                ],
                "days_left": 30, "expired": false, "percent": 12.5
              }
            }
        """))

        assertTrue(config.hasKey)
        assertTrue(config.message.isEmpty())
        assertEquals(listOf(1L, 4L), config.inboundIds)
        val key = config.key!!
        assertEquals(9002L, key.id)
        assertEquals("https://vpn.example.test:1488/demo/token", key.subscriptionUrl)
        assertEquals(2, key.links.size)
        assertEquals("VLESS Reality", key.links[0].remark)
        assertEquals("hysteria2", key.links[1].scheme)
        assertEquals("hysteria2://demo@vpn.example.test:447#TEST", key.links[1].uri)
    }

    @Test fun parsesNoKeyResponseWithoutInventingAKey() {
        val config = AdminUserConfigs.fromJson(JSONObject("""{"ok":true,"has_key":false,"message":"Ключ ещё не выпущен.","key":null,"inbound_ids":[]}"""))

        assertFalse(config.hasKey)
        assertEquals("Ключ ещё не выпущен.", config.message)
        assertNull(config.key)
        assertTrue(config.inboundIds.isEmpty())
    }

    @Test fun toleratesMissingOptionalArrays() {
        val config = AdminUserConfigs.fromJson(JSONObject("""{"has_key":false}"""))
        assertFalse(config.hasKey)
        assertNull(config.key)
        assertTrue(config.inboundIds.isEmpty())
    }
}
