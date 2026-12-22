package com.artisha.engineer.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationModelsTest {
    @Test fun notificationFeedParses() {
        val json = JSONObject("""{"ok":true,"unread":2,"latest_id":42,"notifications":[{"id":41,"kind":"access_request","title":"Новая заявка на доступ","body":"Пользователь · user@example.test","created_at":1700000000,"read":false,"data":{"user_id":7,"name":"Пользователь","email":"user@example.test"}}]}""")
        val feed = NotificationFeed.fromJson(json)
        assertEquals(2, feed.unread); assertEquals(42L, feed.latestId); assertEquals(1, feed.items.size)
        val n = feed.items[0]
        assertEquals("access_request", n.kind); assertFalse(n.read); assertEquals(7L, n.dataUserId); assertEquals("Пользователь", n.dataName)
        assertEquals("user@example.test", n.dataEmail)
    }
    @Test fun rejectedAccessStateIsParsed() {
        val u = UserDto.fromJson(JSONObject("""{"id":9,"email":"x@example.test","access_state":"rejected","rejected":true,"rejection_reason":"тест","status":"pending"}"""))
        assertEquals("rejected", u.accessState); assertTrue(u.rejected); assertEquals("тест", u.rejectionReason)
    }
}
