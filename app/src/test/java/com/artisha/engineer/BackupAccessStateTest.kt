package com.artisha.engineer

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.artisha.engineer.data.AdminBackupAccessLink
import com.artisha.engineer.data.ApiException
import com.artisha.engineer.data.BackupAccessLink
import com.artisha.engineer.data.MePayload
import com.artisha.engineer.data.PlanLimits
import com.artisha.engineer.data.UserDto
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * State-level tests for backup access. They use the AppState test seams, so no network, real
 * backend or real session is involved; the production code paths are identical.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackupAccessStateTest {
    private fun state(): AppState {
        val s = AppState(ApplicationProvider.getApplicationContext<Context>())
        s.previewNoNetwork = true
        s.booting = false
        return s
    }

    private fun me(accessState: String = "active", id: Long = 1L, role: String = "user"): MePayload {
        val user = UserDto(
            id = id, email = "demo@artisha.test", name = "Демо Пользователь", realName = "Демо Пользователь",
            role = role, status = "active", profileCompleted = true, avatarUrl = "", accessState = accessState,
            accessCodeIssued = false, planDays = 30, planGb = 1000, planExpiresAt = null,
            telegramId = null, telegramUsername = null, createdAt = 1L, lastLoginAt = null,
            keyCreatedAt = null, accessCodeExpiresAt = null, suiClientId = null,
        )
        return MePayload(user, null, null, accessState, true, PlanLimits(1000, 30), true, "csrf")
    }

    @Test fun userLoadStoresReturnedLinksAndClearsThemForInactiveAccountsWithoutCallingAgain() = runBlocking {
        val s = state()
        var calls = 0
        val assigned = listOf(
            BackupAccessLink(11, "Запасной", "https://vpn.example.test/backup/11", 100L),
            BackupAccessLink(12, "", "vless://demo@vpn.example.test:9443#BACKUP", 200L),
        )
        s.userBackupAccessSource = { calls++; assigned }
        s.me = me("active")

        assertTrue(s.loadBackupAccess())
        assertEquals(assigned, s.backupLinks)
        assertEquals(1, calls)
        assertNull(s.backupLinksError)
        assertFalse(s.backupLinksLoading)

        // Suspended accounts lose the section and never hit the endpoint.
        s.me = me("suspended")
        assertFalse(s.loadBackupAccess())
        assertTrue(s.backupLinks.isEmpty())
        assertEquals(1, calls)

        // Signed out: same guard.
        s.me = me("active")
        s.loadBackupAccess()
        assertEquals(2, calls)
        s.me = null
        assertFalse(s.loadBackupAccess())
        assertTrue(s.backupLinks.isEmpty())
        assertEquals(2, calls)
    }

    @Test fun emptyReplyClearsTheSection() = runBlocking {
        val s = state()
        s.me = me("active")
        s.userBackupAccessSource = { listOf(BackupAccessLink(11, "Запасной", "https://vpn.example.test/backup/11")) }
        assertTrue(s.loadBackupAccess())
        assertEquals(1, s.backupLinks.size)
        s.userBackupAccessSource = { emptyList() }
        assertTrue(s.loadBackupAccess())
        assertTrue(s.backupLinks.isEmpty())
        assertNull(s.backupLinksError)
    }

    @Test fun failedRefreshKeepsCachedLinksAndRetryClearsTheError() = runBlocking {
        val s = state()
        s.me = me("active")
        val first = listOf(BackupAccessLink(11, "Запасной", "https://vpn.example.test/backup/11"))
        s.userBackupAccessSource = { first }
        assertTrue(s.loadBackupAccess())

        var attempts = 0
        s.userBackupAccessSource = {
            attempts++
            throw ApiException(502, "core_error", "Сервис временно недоступен")
        }
        assertFalse(s.loadBackupAccess())
        assertEquals("Сервис временно недоступен", s.backupLinksError)
        assertEquals("A failed refresh keeps the already visible link", first, s.backupLinks)
        assertFalse(s.backupLinksLoading)

        s.userBackupAccessSource = { attempts++; listOf(first[0].copy(title = "Обновлённый")) }
        assertTrue(s.loadBackupAccess())
        assertNull(s.backupLinksError)
        assertEquals("Обновлённый", s.backupLinks.single().title)
        assertEquals(2, attempts)
    }

    @Test fun logoutClearsUserAndAdminBackupState() = runBlocking {
        val s = state()
        s.me = me("active", role = "admin")
        s.userBackupAccessSource = { listOf(BackupAccessLink(11, "Запасной", "https://vpn.example.test/backup/11")) }
        s.adminBackupAccessSource = { listOf(AdminBackupAccessLink(5, "Резервный доступ", "https://vpn.example.test/backup/5", listOf(2L), 1, 10, 10)) }
        s.logoutSender = {}
        assertTrue(s.loadBackupAccess())
        assertTrue(s.loadAdminBackupAccess())
        assertEquals(1, s.backupLinks.size)
        assertEquals(1, s.adminBackupLinks.size)
        assertTrue(s.adminBackupLoaded)

        s.logout()
        assertNull(s.me)
        assertTrue(s.backupLinks.isEmpty())
        assertTrue(s.adminBackupLinks.isEmpty())
        assertFalse(s.adminBackupLoaded)
        assertNull(s.backupLinksError)
        assertNull(s.adminBackupError)
        assertFalse(s.backupLinksLoading)
        assertFalse(s.adminBackupLoading)
    }

    @Test fun adminCreateEditAndDeletePassNormalizedInputAndRefreshTheList() = runBlocking {
        val s = state()
        s.me = me("active", role = "admin")
        val stored = mutableListOf(AdminBackupAccessLink(5, "Старая", "https://vpn.example.test/backup/5", listOf(2L), 1, 10, 10))
        // The real backend orders by updated_at DESC, id DESC; keep the fake list in the same order.
        fun backendList() = stored.sortedWith(compareByDescending<AdminBackupAccessLink> { it.updatedAt }.thenByDescending { it.id })
        s.adminBackupAccessSource = { backendList() }

        var created: List<Any?>? = null
        s.adminBackupCreator = { title, url, ids ->
            created = listOf(title, url, ids)
            AdminBackupAccessLink(6, title.ifBlank { "Резервный доступ" }, url, ids, ids.size, 20, 20).also { stored.add(it) }
        }
        var updated: List<Any?>? = null
        s.adminBackupUpdater = { id, title, url, ids ->
            updated = listOf(id, title, url, ids)
            AdminBackupAccessLink(id, title.ifBlank { "Резервный доступ" }, url, ids, ids.size, 10, 30).also { saved ->
                stored.removeAll { it.id == id }; stored.add(saved)
            }
        }
        var deletedId: Long? = null
        s.adminBackupDeleter = { id -> deletedId = id; stored.removeAll { it.id == id } }

        assertTrue(s.loadAdminBackupAccess())
        assertEquals(listOf(5L), s.adminBackupLinks.map { it.id })
        assertTrue(s.adminBackupLoaded)
        assertNull(s.adminBackupError)

        val newItem = s.saveAdminBackupAccess(null, "  Новая  ", "  https://vpn.example.test/backup/6  ", listOf(7L, 3L, 7L))
        assertEquals("Title and URL are trimmed and ids are sorted and deduplicated", listOf("Новая", "https://vpn.example.test/backup/6", listOf(3L, 7L)), created)
        assertEquals(6L, newItem.id)
        assertEquals("The saved link is merged and the list is refreshed", listOf("Новая", "Старая"), s.adminBackupLinks.map { it.displayTitle })
        assertEquals(2, s.adminBackupLinks.size)

        val edited = s.saveAdminBackupAccess(6, "", "https://vpn.example.test/backup/6b", emptyList())
        assertEquals(listOf(6L, "", "https://vpn.example.test/backup/6b", emptyList<Long>()), updated)
        assertEquals("An empty title falls back to the server default", "Резервный доступ", edited.displayTitle)
        assertEquals("Zero recipients is allowed and stays zero", 0, s.adminBackupLinks.first { it.id == 6L }.recipientCount)

        s.deleteAdminBackupAccess(6)
        assertEquals(6L, deletedId)
        assertEquals("The deleted link is gone from state and from the refreshed list", listOf(5L), s.adminBackupLinks.map { it.id })
        assertEquals(listOf(5L), stored.map { it.id })
    }

    @Test fun adminSaveFailureIsRethrownAndLeavesTheListUntouched() = runBlocking {
        val s = state()
        val first = AdminBackupAccessLink(5, "Старая", "https://vpn.example.test/backup/5", listOf(2L), 1, 10, 10)
        s.adminBackupAccessSource = { listOf(first) }
        assertTrue(s.loadAdminBackupAccess())
        s.adminBackupCreator = { _, _, _ -> throw ApiException(400, "params", "Пользователь №99 не найден.") }

        val error = runCatching { s.saveAdminBackupAccess(null, "Новая", "https://vpn.example.test/backup/6", listOf(99L)) }.exceptionOrNull()
        assertTrue(error is ApiException)
        assertEquals(400, (error as ApiException).status)
        assertEquals("params", error.code)
        assertEquals("Пользователь №99 не найден.", error.message)
        assertEquals(listOf(first), s.adminBackupLinks)

        // A failed list refresh is reported but keeps the previously loaded links visible.
        s.adminBackupAccessSource = { throw ApiException(502, "core_error", "Список недоступен") }
        assertFalse(s.loadAdminBackupAccess())
        assertEquals("Список недоступен", s.adminBackupError)
        assertEquals(listOf(first), s.adminBackupLinks)
        assertFalse(s.adminBackupLoading)
    }
}
