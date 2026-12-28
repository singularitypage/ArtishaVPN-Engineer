package com.artisha.engineer.ui

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.artisha.engineer.AppState
import com.artisha.engineer.data.AdminBackupAccessLink
import com.artisha.engineer.data.ApiException
import com.artisha.engineer.data.BackupAccessLink
import com.artisha.engineer.data.MePayload
import com.artisha.engineer.data.PlanInfo
import com.artisha.engineer.data.PlanLimits
import com.artisha.engineer.data.UserDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Compose tests for the user «Резервный доступ» card and the developer-side management tab.
 * State seams replace the network, exactly like the existing admin UI tests do.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class BackupAccessUiTest {
    @get:Rule val composeRule = createComposeRule()

    private val backupTabIndex = 8

    private fun AppState.loginAs(user: UserDto) {
        me = MePayload(user, null, null, user.accessState, true, PlanLimits(user.planGb, user.planDays), true, "csrf")
    }

    private fun openBackupTab() {
        composeRule.onNodeWithTag(ADMIN_SECTION_TABS_TAG).performScrollToIndex(backupTabIndex)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Резервный доступ").performClick()
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText("Добавить ссылку").fetchSemanticsNodes().isNotEmpty() }
        composeRule.waitForIdle()
    }

    private fun adminUsers(): List<com.artisha.engineer.data.AdminUser> = listOf(
        adminTestAdminUser(2, "Иван Петров", "ivan@example.test", PlanInfo("lite", "Лайт", 500)),
        adminTestAdminUser(3, "Мария Орлова", "maria@example.test", PlanInfo("plus", "Плюс", 1000)),
    )

    // ---- User cabinet ----

    @Test fun cabinetShowsOnlyReturnedLinksWithExactTitleDescriptionAndSensitiveCopy() {
        val state = adminTestState()
        state.loginAs(adminTestUserDto(1, "Артур Шевцов", "demo@artisha.test"))
        val assigned = listOf(
            BackupAccessLink(11, "Запасной VLESS", "vless://demo@vpn.example.test:9443?security=reality#BACKUP-ONE", 1_800_000_000L),
            BackupAccessLink(12, "", "https://vpn.example.test:1488/demo/backup-token-two", 0L),
        )
        state.userBackupAccessSource = { assigned }
        composeRule.setContent { ArtishaTheme { AppBackground { DashboardScreen(state, {}) } } }
        composeRule.waitUntil(5_000) { state.backupLinks == assigned }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dashboard-list").performScrollToNode(hasText("Резервный доступ"))
        composeRule.waitForIdle()
        // 1. The section exists only because /api/backup-access returned items assigned to this user.
        // The card heading plus the blank-title link, which falls back to the server default title.
        composeRule.onAllNodesWithText("Резервный доступ").assertCountEquals(2)
        composeRule.onNodeWithText("Он предназначен, если твоя основная подписка не работает.").assertExists()
        composeRule.onNodeWithText("Запасной VLESS").assertExists()
        assigned.forEach { composeRule.onNodeWithText(it.url).assertExists() }
        // Links belonging to other users are not invented client-side.
        composeRule.onNodeWithText("vless://unassigned@vpn.example.test:443#NOT-ASSIGNED").assertDoesNotExist()

        // 2. Copying is one tap and marks the clip sensitive on Android 13+.
        composeRule.onAllNodesWithText("Копировать")[0].performScrollTo().performClick()
        composeRule.waitForIdle()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        assertEquals(assigned[0].url, clipboard.primaryClip?.getItemAt(0)?.text?.toString())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            assertTrue("Backup link clipboard must be sensitive", clipboard.primaryClipDescription?.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false) == true)
        }
        composeRule.onAllNodesWithText("Копировать")[1].performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(assigned[1].url, clipboard.primaryClip?.getItemAt(0)?.text?.toString())
    }

    @Test fun cabinetHidesTheSectionWhenNoLinksAreAssigned() {
        val state = adminTestState()
        state.loginAs(adminTestUserDto(1, "Артур Шевцов", "demo@artisha.test"))
        var loads = 0
        state.userBackupAccessSource = { loads++; emptyList() }
        composeRule.setContent { ArtishaTheme { AppBackground { DashboardScreen(state, {}) } } }
        composeRule.waitUntil(5_000) { loads == 1 && !state.backupLinksLoading }
        composeRule.waitForIdle()
        assertEquals(1, loads)
        // Empty /api/backup-access response -> the whole section disappears.
        composeRule.onNodeWithText("Резервный доступ").assertDoesNotExist()
        composeRule.onNodeWithText("Он предназначен, если твоя основная подписка не работает.").assertDoesNotExist()
    }

    @Test fun cabinetHidesTheSectionForNonActiveAccountWithoutCallingTheEndpoint() {
        val state = adminTestState()
        state.loginAs(adminTestUserDto(1, "Приостановленный", "suspended@artisha.test").copy(accessState = "suspended", status = "suspended"))
        var loads = 0
        state.userBackupAccessSource = { loads++; listOf(BackupAccessLink(11, "Запасной", "https://vpn.example.test/backup/11")) }
        composeRule.setContent { ArtishaTheme { AppBackground { DashboardScreen(state, {}) } } }
        composeRule.waitForIdle()
        assertEquals(0, loads)
        composeRule.onNodeWithText("Резервный доступ").assertDoesNotExist()
        composeRule.onNodeWithText("https://vpn.example.test/backup/11").assertDoesNotExist()
    }

    @Test fun cabinetShowsTheLoadErrorAndRetryRevealsTheLinks() {
        val state = adminTestState()
        state.loginAs(adminTestUserDto(1, "Артур Шевцов", "demo@artisha.test"))
        val assigned = listOf(BackupAccessLink(11, "Запасной", "https://vpn.example.test/backup/11"))
        var attempts = 0
        state.userBackupAccessSource = {
            attempts++
            if (attempts == 1) throw ApiException(502, "core_error", "Сервис временно недоступен")
            assigned
        }
        composeRule.setContent { ArtishaTheme { AppBackground { DashboardScreen(state, {}) } } }
        composeRule.waitUntil(5_000) { attempts == 1 && state.backupLinksError != null }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard-list").performScrollToNode(hasText("Сервис временно недоступен"))
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Резервный доступ").assertExists()
        composeRule.onNodeWithText("Он предназначен, если твоя основная подписка не работает.").assertExists()
        composeRule.onNodeWithText("Сервис временно недоступен").assertExists()

        composeRule.onNodeWithText("Повторить").performScrollTo().performClick()
        composeRule.waitUntil(5_000) { attempts == 2 && state.backupLinks == assigned && state.backupLinksError == null }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Повторить").assertDoesNotExist()
        composeRule.onNodeWithText("https://vpn.example.test/backup/11").assertExists()
    }

    // ---- Developer panel ----

    @Test fun adminCreatesLinkWithSearchAndSelectedRecipient() {
        val state = adminTestState()
        state.adminOverview = adminTestOverview(adminUsers())
        val stored = mutableListOf<AdminBackupAccessLink>()
        state.adminBackupAccessSource = { stored.toList() }
        var sent: List<Any?>? = null
        val linkUrl = "vless://demo@vpn.example.test:9443?security=reality&fp=chrome#BACKUP-LONG-LINK-0123456789"
        state.adminBackupCreator = { title, url, ids ->
            sent = listOf(title, url, ids)
            AdminBackupAccessLink(41, title.ifBlank { "Резервный доступ" }, url, ids, ids.size, 100, 200).also { stored.add(it) }
        }
        composeRule.setContent { ArtishaTheme { AppBackground { AdminRoot(state) } } }
        composeRule.waitForIdle()
        openBackupTab()
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText("Резервных ссылок пока нет").fetchSemanticsNodes().isNotEmpty() }

        composeRule.onNodeWithText("Добавить ссылку").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Новая резервная ссылка").assertExists()
        composeRule.onNodeWithTag(BACKUP_EDITOR_TITLE_TAG).performTextReplacement("Запасной VLESS")
        composeRule.onNodeWithTag(BACKUP_EDITOR_URL_TAG).performTextReplacement(linkUrl)
        composeRule.onNodeWithText("Укажи ссылку резервного доступа.").assertDoesNotExist()

        // Search narrows the roster; picking Maria checks her tag and keeps Ivan unchecked.
        composeRule.onNodeWithTag(BACKUP_EDITOR_SEARCH_TAG).performTextReplacement("Мария")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(BACKUP_RECIPIENT_TAG_PREFIX + 2).assertDoesNotExist()
        composeRule.onNodeWithTag(BACKUP_RECIPIENT_TAG_PREFIX + 3).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(BACKUP_RECIPIENT_TAG_PREFIX + 3).assertIsOn()
        composeRule.onNodeWithText("Выбрано получателей: 1").assertExists()

        composeRule.onNodeWithText("Сохранить").performScrollTo().performClick()
        composeRule.waitUntil(5_000) { stored.size == 1 && state.adminBackupLinks.size == 1 && sent != null }
        composeRule.waitForIdle()
        assertEquals(listOf("Запасной VLESS", linkUrl, listOf(3L)), sent)
        assertEquals(listOf(3L), state.adminBackupLinks.single().userIds)
        // Dialog closed and the refreshed list shows title, URL and the resolved recipient name.
        composeRule.onNodeWithText("Новая резервная ссылка").assertDoesNotExist()
        composeRule.onNodeWithText("Запасной VLESS").assertExists()
        composeRule.onNodeWithText(linkUrl).assertExists()
        composeRule.onNodeWithText("Мария Орлова").assertExists()
        composeRule.onNodeWithText("ПОЛУЧАТЕЛИ · 1").assertExists()
        composeRule.onNodeWithText("Иван Петров").assertDoesNotExist()
    }

    @Test fun adminSavesLinkWithZeroRecipientsAndDefaultTitle() {
        val state = adminTestState()
        state.adminOverview = adminTestOverview(adminUsers())
        val stored = mutableListOf<AdminBackupAccessLink>()
        state.adminBackupAccessSource = { stored.toList() }
        var sentTitle: String? = null
        var sentIds: List<Long>? = null
        state.adminBackupCreator = { title, url, ids ->
            sentTitle = title; sentIds = ids
            AdminBackupAccessLink(42, title.ifBlank { "Резервный доступ" }, url, ids, ids.size, 100, 200).also { stored.add(it) }
        }
        composeRule.setContent { ArtishaTheme { AppBackground { AdminRoot(state) } } }
        composeRule.waitForIdle()
        openBackupTab()
        composeRule.onNodeWithText("Добавить ссылку").performScrollTo().performClick()
        composeRule.waitForIdle()

        // No title, no recipients: both are explicitly allowed by the backend contract.
        composeRule.onNodeWithText("Никому не назначено — ссылка будет скрыта от всех пользователей.").assertExists()
        composeRule.onNodeWithTag(BACKUP_EDITOR_URL_TAG).performTextReplacement("https://vpn.example.test:1488/demo/backup-token-three")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Сохранить").performScrollTo().performClick()
        composeRule.waitUntil(5_000) { stored.size == 1 && state.adminBackupLinks.size == 1 }
        composeRule.waitForIdle()
        assertEquals("", sentTitle)
        assertEquals(emptyList<Long>(), sentIds)
        assertEquals("Резервный доступ", state.adminBackupLinks.single().displayTitle)
        composeRule.onNodeWithText("https://vpn.example.test:1488/demo/backup-token-three").assertExists()
        composeRule.onNodeWithText("Никому не назначено — ссылка скрыта от всех пользователей.").assertExists()
        composeRule.onNodeWithText("Новая резервная ссылка").assertDoesNotExist()
    }

    @Test fun adminEditsRecipientsAndDeletesTheLinkAfterConfirmation() {
        val state = adminTestState()
        state.adminOverview = adminTestOverview(adminUsers())
        val stored = mutableListOf(AdminBackupAccessLink(51, "Старая ссылка", "https://vpn.example.test/backup/old", listOf(2L), 1, 100, 200))
        state.adminBackupAccessSource = { stored.toList() }
        var updated: List<Any?>? = null
        state.adminBackupUpdater = { id, title, url, ids ->
            updated = listOf(id, title, url, ids)
            AdminBackupAccessLink(id, title.ifBlank { "Резервный доступ" }, url, ids, ids.size, 100, 300).also { saved ->
                stored.removeAll { it.id == id }; stored.add(saved)
            }
        }
        var deletedId: Long? = null
        state.adminBackupDeleter = { id -> deletedId = id; stored.removeAll { it.id == id } }
        composeRule.setContent { ArtishaTheme { AppBackground { AdminRoot(state) } } }
        composeRule.waitForIdle()
        openBackupTab()
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText("Старая ссылка").fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithText("Старая ссылка").assertExists()
        composeRule.onNodeWithText("https://vpn.example.test/backup/old").assertExists()
        composeRule.onNodeWithText("Иван Петров").assertExists()
        composeRule.onNodeWithText("ПОЛУЧАТЕЛИ · 1").assertExists()

        composeRule.onNodeWithText("Изменить").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Изменить резервную ссылку").assertExists()
        // Existing values are pre-filled and the recipient stays checked.
        composeRule.onNodeWithTag(BACKUP_EDITOR_TITLE_TAG).assertTextContains("Старая ссылка")
        composeRule.onNodeWithTag(BACKUP_EDITOR_URL_TAG).assertTextContains("https://vpn.example.test/backup/old")
        composeRule.onNodeWithTag(BACKUP_RECIPIENT_TAG_PREFIX + 2).assertIsOn()
        composeRule.onNodeWithTag(BACKUP_RECIPIENT_TAG_PREFIX + 2).performScrollTo().performClick()
        composeRule.onNodeWithTag(BACKUP_RECIPIENT_TAG_PREFIX + 3).performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(BACKUP_RECIPIENT_TAG_PREFIX + 2).assertIsOff()
        composeRule.onNodeWithTag(BACKUP_RECIPIENT_TAG_PREFIX + 3).assertIsOn()
        composeRule.onNodeWithTag(BACKUP_EDITOR_TITLE_TAG).performTextReplacement("Новая ссылка")
        composeRule.onNodeWithTag(BACKUP_EDITOR_URL_TAG).performTextReplacement("https://vpn.example.test/backup/new")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Сохранить").performScrollTo().performClick()
        composeRule.waitUntil(5_000) { updated != null && state.adminBackupLinks.singleOrNull()?.title == "Новая ссылка" }
        composeRule.waitForIdle()
        assertEquals(listOf(51L, "Новая ссылка", "https://vpn.example.test/backup/new", listOf(3L)), updated)
        composeRule.onNodeWithText("Новая ссылка").assertExists()
        composeRule.onNodeWithText("https://vpn.example.test/backup/new").assertExists()
        composeRule.onNodeWithText("Мария Орлова").assertExists()
        composeRule.onNodeWithText("Иван Петров").assertDoesNotExist()

        // Delete asks for confirmation first and only then calls the state action.
        composeRule.onNodeWithText("Удалить").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Удалить резервный доступ?").assertExists()
        assertEquals(null, deletedId)
        composeRule.onNodeWithText("Удалить навсегда").performClick()
        composeRule.waitUntil(5_000) { deletedId == 51L && state.adminBackupLinks.isEmpty() }
        composeRule.waitForIdle()
        assertEquals(51L, deletedId)
        composeRule.onNodeWithText("Резервных ссылок пока нет").assertExists()
        composeRule.onNodeWithText("https://vpn.example.test/backup/new").assertDoesNotExist()
    }

    @Test fun adminEditorValidatesTheUrlBeforeSaving() {
        val state = adminTestState()
        state.adminOverview = adminTestOverview(adminUsers())
        state.adminBackupAccessSource = { emptyList() }
        var creatorCalls = 0
        state.adminBackupCreator = { _, _, _ -> creatorCalls++; error("An invalid draft must never reach the API") }
        composeRule.setContent { ArtishaTheme { AppBackground { AdminRoot(state) } } }
        composeRule.waitForIdle()
        openBackupTab()
        composeRule.onNodeWithText("Добавить ссылку").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Empty URL: a live message and a disabled save button, no request.
        composeRule.onNodeWithText("Укажи ссылку резервного доступа.").assertExists()
        composeRule.onNodeWithText("Сохранить").assertIsNotEnabled()
        composeRule.onNodeWithTag(BACKUP_EDITOR_URL_TAG).performTextReplacement("https://vpn.example.test/a b")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Ссылка не должна содержать пробелы и управляющие символы.").assertExists()
        composeRule.onNodeWithText("Сохранить").assertIsNotEnabled()

        // A valid multiline draft enables saving, but the test never clicks it.
        composeRule.onNodeWithTag(BACKUP_EDITOR_URL_TAG).performTextReplacement("vless://demo@vpn.example.test:9443?security=reality&fp=chrome#BACKUP-VALID")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Укажи ссылку резервного доступа.").assertDoesNotExist()
        composeRule.onNodeWithText("Ссылка не должна содержать пробелы и управляющие символы.").assertDoesNotExist()
        composeRule.onNodeWithText("Сохранить").assertIsEnabled()
        assertEquals(0, creatorCalls)
    }

    @Test fun adminEditorShowsBackendErrorAndStaysOpenForRetry() {
        val state = adminTestState()
        state.adminOverview = adminTestOverview(adminUsers())
        val stored = mutableListOf<AdminBackupAccessLink>()
        state.adminBackupAccessSource = { stored.toList() }
        var attempts = 0
        state.adminBackupCreator = { title, url, ids ->
            attempts++
            if (attempts == 1) throw ApiException(400, "params", "Пользователь №99 не найден.")
            AdminBackupAccessLink(61, title.ifBlank { "Резервный доступ" }, url, ids, ids.size, 1, 2).also { stored.add(it) }
        }
        composeRule.setContent { ArtishaTheme { AppBackground { AdminRoot(state) } } }
        composeRule.waitForIdle()
        openBackupTab()
        composeRule.onNodeWithText("Добавить ссылку").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(BACKUP_EDITOR_URL_TAG).performTextReplacement("https://vpn.example.test/backup/retry")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Сохранить").performScrollTo().performClick()
        composeRule.waitUntil(5_000) { attempts == 1 && composeRule.onAllNodesWithText("Пользователь №99 не найден.").fetchSemanticsNodes().isNotEmpty() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Пользователь №99 не найден.").assertIsDisplayed()
        // The dialog stays open with the draft intact so the developer can fix recipients or retry.
        composeRule.onNodeWithText("Новая резервная ссылка").assertExists()
        composeRule.onNodeWithTag(BACKUP_EDITOR_URL_TAG).assertTextContains("https://vpn.example.test/backup/retry")
        assertTrue(stored.isEmpty())

        composeRule.onNodeWithText("Сохранить").performScrollTo().performClick()
        composeRule.waitUntil(5_000) { attempts == 2 && stored.size == 1 && state.adminBackupLinks.size == 1 }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Новая резервная ссылка").assertDoesNotExist()
        composeRule.onNodeWithText("https://vpn.example.test/backup/retry").assertExists()
    }
}
