package com.artisha.engineer.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SupportModelsTest {
    @Test fun supportTicketDetailParsesAnonymousSpecialistAndScreenshot() {
        val j = JSONObject("""{"ok":true,"can_escalate":false,"ticket":{"id":44,"subject":"Не подключается VPN","status":"answered","created_at":1798021444,"updated_at":1798021510,"escalated":true,"escalated_at":1798021450,"closed_at":null,"close_reason":"","last_message":"Проверьте обновление подписки","last_author":"admin","message_count":3,"unread":0,"user":{"id":7,"name":"Иван Тестов","email":"u@example.test"}},"messages":[{"id":1,"ticket_id":44,"author_type":"user","author_name":"Иван Тестов","author_role":"Автор обращения","body":"VPN не подключается","created_at":1798021444,"has_screenshot":true,"screenshot_url":"/api/support/messages/1/screenshot"},{"id":2,"ticket_id":44,"author_type":"admin","author_name":"Саша","author_role":"Старший специалист","body":"Проверьте обновление.","created_at":1798021510,"has_screenshot":false}]}""")
        val d = SupportTicketDetail.fromJson(j)
        assertEquals(44L, d.ticket.id); assertEquals("answered", d.ticket.status); assertTrue(d.ticket.escalated)
        assertEquals("Иван Тестов", d.ticket.user?.name); assertEquals(2, d.messages.size)
        assertEquals("admin", d.messages[1].authorType); assertEquals("Саша", d.messages[1].authorName); assertEquals("Старший специалист", d.messages[1].authorRole)
        assertTrue(d.messages[0].hasScreenshot); assertEquals("/api/support/messages/1/screenshot", d.messages[0].screenshotUrl)
    }

    @Test fun supportNotificationCarriesTicketId() {
        val feed = NotificationFeed.fromJson(JSONObject("""{"unread":1,"latest_id":12,"notifications":[{"id":12,"kind":"support_new_ticket","title":"Новый тикет поддержки #44","body":"Иван · вопрос","created_at":1798021444,"read":false,"data":{"ticket_id":44,"user_id":7}}]}"""))
        assertEquals(12L, feed.items[0].id); assertEquals("support_new_ticket", feed.items[0].kind); assertEquals(44L, feed.items[0].dataTicketId)
    }
}
