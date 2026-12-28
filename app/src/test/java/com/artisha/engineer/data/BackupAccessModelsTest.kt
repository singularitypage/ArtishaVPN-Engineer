package com.artisha.engineer.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupAccessModelsTest {
    @Test fun userResponseParsesTitlesUrlsAndTimestamps() {
        val items = BackupAccessLink.listFromJson(JSONObject("""
            {"ok":true,"items":[
              {"id":11,"title":"  Запасной VLESS  ","url":"https://vpn.example.test:1488/demo/backup-token-a","updated_at":1800000100},
              {"id":12,"title":"","url":"vless://demo@vpn.example.test:9443?security=reality#BACKUP","updated_at":1800000200}
            ]}
        """))

        assertEquals(2, items.size)
        assertEquals(11L, items[0].id)
        assertEquals("Запасной VLESS", items[0].title)
        assertEquals("https://vpn.example.test:1488/demo/backup-token-a", items[0].url)
        assertEquals(1800000100L, items[0].updatedAt)
        // An empty title is replaced by the server default exactly like the backend does.
        assertEquals("Резервный доступ", items[1].displayTitle)
        assertEquals("vless://demo@vpn.example.test:9443?security=reality#BACKUP", items[1].url)
    }

    @Test fun emptyMissingOrNullItemsMeanNoAssignedLinks() {
        assertTrue(BackupAccessLink.listFromJson(JSONObject("""{"ok":true,"items":[]}""")).isEmpty())
        assertTrue(BackupAccessLink.listFromJson(JSONObject("""{"ok":true}""")).isEmpty())
        assertTrue(BackupAccessLink.listFromJson(JSONObject("""{"ok":true,"items":null}""")).isEmpty())
        assertTrue(AdminBackupAccessLink.listFromJson(JSONObject("""{"ok":true,"items":[]}""")).isEmpty())
    }

    @Test fun adminItemsParseNumericRecipientIdsAndCounts() {
        val items = AdminBackupAccessLink.listFromJson(JSONObject("""
            {"ok":true,"items":[
              {"id":5,"title":"Резервный доступ","url":"https://vpn.example.test/backup/5",
               "user_ids":[2,7,9],"user_count":3,"created_at":1799990000,"updated_at":1800000000},
              {"id":6,"title":"","url":"https://vpn.example.test/backup/6",
               "user_ids":[],"user_count":0,"created_at":1799990001,"updated_at":1799990001}
            ]}
        """))

        assertEquals(2, items.size)
        val first = items[0]
        assertEquals(listOf(2L, 7L, 9L), first.userIds)
        assertEquals(3, first.userCount)
        assertEquals(3, first.recipientCount)
        assertEquals(1799990000L, first.createdAt)
        assertEquals(1800000000L, first.updatedAt)
        assertEquals("Резервный доступ", items[1].displayTitle)
        assertEquals(0, items[1].recipientCount)
        assertEquals("[]", JSONObject("""{"user_ids":[]}""").getJSONArray("user_ids").toString())
    }

    @Test fun recipientCountFallsBackToServerCountWhenIdsAreOmitted() {
        val item = AdminBackupAccessLink.fromJson(JSONObject("""{"id":8,"title":"Без списка","url":"https://vpn.example.test/b","user_count":4}"""))
        assertTrue(item.userIds.isEmpty())
        assertEquals(4, item.recipientCount)
    }

    @Test fun envelopeParsesSavedItemAndRejectsMissingItem() {
        val saved = AdminBackupAccessLink.fromEnvelope(JSONObject("""
            {"ok":true,"item":{"id":21,"title":"Новая","url":"https://vpn.example.test/new",
             "user_ids":[3],"user_count":1,"created_at":1,"updated_at":2}}
        """))
        assertEquals(21L, saved.id)
        assertEquals("Новая", saved.title)
        assertEquals(listOf(3L), saved.userIds)
        assertEquals(2L, saved.updatedAt)

        val error = runCatching { AdminBackupAccessLink.fromEnvelope(JSONObject("""{"ok":true}""")) }.exceptionOrNull()
        assertTrue(error is ApiException)
        assertEquals("bad_response", (error as ApiException).code)
    }

    @Test fun payloadAlwaysCarriesAnArrayOfNumericUserIds() {
        val payload = backupAccessPayload("  Запасной  ", "  https://vpn.example.test/backup/a  ", listOf(7L, 2L, 7L))
        assertEquals("Запасной", payload.getString("title"))
        assertEquals("https://vpn.example.test/backup/a", payload.getString("url"))
        val ids = payload.getJSONArray("user_ids")
        assertEquals(2, ids.length())
        assertEquals(listOf(2L, 7L), (0 until ids.length()).map { ids.getLong(it) })
        assertTrue("user_ids entries must be JSON numbers", ids.get(0) is Number)
        assertFalse("user_ids entries must not be strings", ids.get(0) is String)

        // Clearing all recipients is explicit: the key stays present as an empty numeric array.
        val empty = backupAccessPayload("", "vless://demo@vpn.example.test:9443#BACKUP", emptyList())
        assertEquals("", empty.getString("title"))
        assertTrue(empty.has("user_ids"))
        assertEquals("[]", empty.getJSONArray("user_ids").toString())
    }

    @Test fun validationMirrorsBackendAndAllowsEmptyTitleAndRecipients() {
        assertNull(validateBackupAccessDraft("", "vless://demo@vpn.example.test:9443#BACKUP"))
        assertNull(validateBackupAccessDraft("Резервный доступ", "https://vpn.example.test/backup/a"))
        assertNull(validateBackupAccessDraft("x".repeat(160), "https://vpn.example.test/backup/a"))
        assertEquals("Укажи ссылку резервного доступа.", validateBackupAccessDraft("", "   "))
        assertEquals("Ссылка не должна содержать пробелы и управляющие символы.", validateBackupAccessDraft("", "https://vpn.example.test/a b"))
        assertEquals("Ссылка не должна содержать пробелы и управляющие символы.", validateBackupAccessDraft("", "https://vpn.example.test/a\nb"))
        assertEquals("Ссылка резервного доступа должна быть не длиннее 8192 байт.", validateBackupAccessDraft("", "https://vpn.example.test/" + "a".repeat(8192)))
        assertEquals("Название резервного доступа должно быть не длиннее 160 символов.", validateBackupAccessDraft("я".repeat(161), "https://vpn.example.test/a"))
        assertEquals("Название резервного доступа не должно содержать управляющие символы.", validateBackupAccessDraft("Запасной\u0001", "https://vpn.example.test/a"))
    }

    @Test fun recipientNamesResolveByUserIdAndKeepUnknownIds() {
        val users = listOf(adminUser(2, "Иван Петров"), adminUser(7, "Мария Орлова"))
        val item = AdminBackupAccessLink(5, "Резервный доступ", "https://vpn.example.test/b", userIds = listOf(7L, 42L, 2L), userCount = 3)
        assertEquals(listOf("Мария Орлова", "Пользователь #42", "Иван Петров"), item.recipientNames(users))
        assertTrue(AdminBackupAccessLink(6, "x", "https://vpn.example.test/b").recipientNames(users).isEmpty())
    }

    @Test fun secretUrlIsOmittedFromToString() {
        val token = "secret-backup-token-123"
        val userItem = BackupAccessLink(1, "Резервный доступ", "https://vpn.example.test/" + token)
        val adminItem = AdminBackupAccessLink(2, "Резервный доступ", "https://vpn.example.test/" + token, listOf(2L))
        assertFalse(userItem.toString().contains(token))
        assertFalse(adminItem.toString().contains(token))
        assertTrue(userItem.toString().contains("url=<hidden>"))
        assertTrue(adminItem.toString().contains("url=<hidden>"))
    }

    private fun adminUser(id: Long, name: String): AdminUser = AdminUser(
        base = UserDto(
            id = id, email = "u$id@example.test", name = name, realName = name, role = "user", status = "active",
            profileCompleted = true, avatarUrl = "", accessState = "active", accessCodeIssued = false,
            planDays = 30, planGb = 500, planExpiresAt = null, telegramId = null, telegramUsername = null,
            createdAt = 0, lastLoginAt = null, keyCreatedAt = null, accessCodeExpiresAt = null, suiClientId = null,
        ),
        isOwner = false, isSelf = false, ownerAppointed = false, canDemote = false,
        live = false, used = 0, expiry = 0, volume = 0,
    )
}
