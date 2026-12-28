package com.artisha.engineer.ui

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import com.artisha.engineer.AppState
import com.artisha.engineer.data.ApiException
import com.artisha.engineer.data.AdminUserConfigs
import com.artisha.engineer.data.PlanInfo
import com.artisha.engineer.data.SuiSnapshot
import com.artisha.engineer.data.UserPlanChangeResult
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class AdminPanelUiTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun adminRootShowsOfficialSiteHeaderHeroAndStatusTerminal() {
        val state = adminTestState()
        state.adminOverview = adminTestOverview(listOf(adminTestAdminUser(2, "Иван Петров", "ivan@example.test")))
        composeRule.setContent { ArtishaTheme { AppBackground { AdminRoot(state) } } }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Artisha VPN").assertExists()
        composeRule.onNodeWithText("Глобальная статистика", ignoreCase = true).assertExists()
        composeRule.onNodeWithText("Панель разработчика.", substring = true).assertExists()
        composeRule.onNodeWithText("Сетевое ядро").assertExists()
        composeRule.onNodeWithText("S-UI API").assertExists()
        composeRule.onNodeWithText("Администратор").assertExists()
        composeRule.onNodeWithContentDescription("Обновить").assertExists()
        composeRule.onNodeWithText("Открыть S-UI панель").assertExists()
        composeRule.onNodeWithText("Последние действия").assertExists()
        composeRule.onNodeWithText("Обзор").assertIsSelected()
    }

    @Test fun adminTabsKeepSingleSelectionAndScrollIndependently() {
        val state = adminTestState()
        state.adminOverview = adminTestOverview(listOf(
            adminTestAdminUser(2, "Иван Петров", "ivan@example.test"),
            adminTestAdminUser(3, "Мария Орлова", "maria@example.test", PlanInfo("plus", "Плюс", 1000)),
        ))
        composeRule.setContent { ArtishaTheme { AppBackground { AdminRoot(state) } } }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Обзор").assertIsSelected()

        composeRule.onNodeWithText("Люди").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Люди").assertIsSelected()
        composeRule.onNodeWithText("Обзор").assertIsNotSelected()

        // Swipe/scroll to the end: all nine tabs (including the last one) are reachable.
        composeRule.onNodeWithTag(ADMIN_SECTION_TABS_TAG).performScrollToIndex(8)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Резервный доступ").assertIsDisplayed()
        composeRule.onNodeWithText("Клиенты").assertIsDisplayed()
        composeRule.onNodeWithText("Баннер").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Баннер").assertIsSelected()
        composeRule.onNodeWithText("Клиенты").assertIsNotSelected()

        // Scrolling back must not drag selection along with the scroll position.
        composeRule.onNodeWithTag(ADMIN_SECTION_TABS_TAG).performScrollToIndex(0)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Люди").assertIsNotSelected()
        composeRule.onNodeWithText("Люди").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Люди").assertIsSelected()
        composeRule.onNodeWithText("Обзор").assertIsNotSelected()
    }

    @Test fun planDialogSendsPlanCodeAndDaysThenRefreshesOverviewAndSui() {
        val state = adminTestState()
        val user = adminTestAdminUser(2, "Иван Петров", "ivan@example.test", PlanInfo("lite", "Лайт", 500), planGb = 500)
        state.adminOverview = adminTestOverview(listOf(user))
        var call: Triple<Long, String, Long>? = null
        var overviewLoads = 0
        var suiLoads = 0
        var closed = false
        state.adminPlanUpdater = { uid, code, days ->
            call = Triple(uid, code, days)
            UserPlanChangeResult(true, PlanInfo("plus", "Плюс", 1000), 1000, days, 1_800_086_400L, true)
        }
        state.adminOverviewSource = {
            overviewLoads++
            val updated = user.copy(
                base = user.base.copy(planGb = 1000, planDays = 90, planExpiresAt = 1_800_086_400L),
                plan = PlanInfo("plus", "Плюс", 1000),
            )
            adminTestOverview(listOf(updated))
        }
        state.adminSuiSource = {
            suiLoads++
            SuiSnapshot.fromJson(JSONObject("{}"))
        }
        composeRule.setContent { ArtishaTheme { AppBackground { ChangePlanDialog(state, user) { closed = true } } } }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("plan-option-lite").assertIsSelected()
        composeRule.onNodeWithTag("plan-option-plus").performClick()
        composeRule.onNodeWithText("90 дн.").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("plan-option-plus").assertIsSelected()
        composeRule.onNodeWithTag("plan-option-lite").assertIsNotSelected()

        composeRule.onNodeWithText("Применить тариф").performClick()
        composeRule.waitUntil(5_000) { closed && overviewLoads == 1 && suiLoads == 1 }
        assertEquals(Triple(2L, "plus", 90L), call)
        assertEquals(1, overviewLoads)
        assertEquals(1, suiLoads)
        assertEquals("plus", state.adminOverview?.users?.single()?.plan?.code)
        assertTrue(closed)
    }

    @Test fun planDialogShowsBackendErrorAndAllowsRetry() {
        val state = adminTestState()
        val user = adminTestAdminUser(2, "Иван Петров", "ivan@example.test", PlanInfo("lite", "Лайт", 500), planGb = 500)
        state.adminOverview = adminTestOverview(listOf(user))
        var attempts = 0
        var overviewLoads = 0
        var closed = false
        val errorText = "S-UI не приняла тариф. Изменения не сохранены."
        state.adminPlanUpdater = { _, _, days ->
            attempts++
            if (attempts == 1) throw ApiException(502, "core_error", errorText)
            UserPlanChangeResult(true, PlanInfo("plus", "Плюс", 1000), 1000, days, 1_800_086_400L, true)
        }
        state.adminOverviewSource = {
            overviewLoads++
            adminTestOverview(listOf(user.copy(plan = PlanInfo("plus", "Плюс", 1000))))
        }
        state.adminSuiSource = { SuiSnapshot.fromJson(JSONObject("{}")) }
        composeRule.setContent { ArtishaTheme { AppBackground { ChangePlanDialog(state, user) { closed = true } } } }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("plan-option-plus").performClick()
        composeRule.onNodeWithText("Применить тариф").performClick()
        composeRule.waitUntil(5_000) { attempts == 1 && composeRule.onAllNodesWithText(errorText).fetchSemanticsNodes().isNotEmpty() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(errorText).assertIsDisplayed()
        assertFalse("The dialog stays open after a failed plan change", closed)
        assertEquals("A failed mutation must not refetch/replace the overview", 0, overviewLoads)
        composeRule.onNodeWithText("Применить тариф").assertIsEnabled()

        composeRule.onNodeWithText("Применить тариф").performClick()
        composeRule.waitUntil(5_000) { closed }
        assertEquals(2, attempts)
        assertEquals(1, overviewLoads)
    }

    @Test fun planDialogBlocksOutOfRangeDays() {
        val state = adminTestState()
        val user = adminTestAdminUser(2, "Иван Петров", "ivan@example.test", PlanInfo("lite", "Лайт", 500), planGb = 500)
        state.adminOverview = adminTestOverview(listOf(user))
        var called = false
        state.adminPlanUpdater = { _, _, _ -> called = true; error("Invalid days must not reach the API") }
        composeRule.setContent { ArtishaTheme { AppBackground { ChangePlanDialog(state, user) {} } } }
        composeRule.waitForIdle()

        composeRule.onNode(hasSetTextAction()).performTextReplacement("3651")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Срок тарифа — от 0 до 3650 дней (0 — бессрочно)").assertIsDisplayed()
        composeRule.onNodeWithText("Применить тариф").assertIsNotEnabled()

        composeRule.onNode(hasSetTextAction()).performTextReplacement("0")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Новый срок: бессрочно").assertIsDisplayed()
        composeRule.onNodeWithText("Применить тариф").assertIsEnabled()
        assertFalse(called)
    }

    @Test fun userDetailExposesPlanAndHidesTestSubscriptionActions() {
        val state = adminTestState()
        state.adminOverview = adminTestOverview(listOf(adminTestAdminUser(2, "Иван Петров", "ivan@example.test")))
        composeRule.setContent { ArtishaTheme { AppBackground { AdminRoot(state) } } }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Люди").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Иван Петров").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Изменить тариф").assertIsDisplayed()
        composeRule.onNodeWithText("Конфиги пользователя").assertIsDisplayed()
        composeRule.onNodeWithText("Взять подписку для теста").assertDoesNotExist()
        composeRule.onNodeWithText("Индивидуальные лимиты").assertIsDisplayed()
        composeRule.onNodeWithText("Изменить тариф").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Применить тариф").assertIsDisplayed()
        composeRule.onNodeWithTag("plan-option-lite").assertIsSelected()
    }

    @Test fun selfUserAlsoHasNoBorrowTestSubscriptionAction() {
        val state = adminTestState()
        state.adminOverview = adminTestOverview(listOf(adminTestAdminUser(1, "Админ Панели", "admin@example.test", isSelf = true)))
        composeRule.setContent { ArtishaTheme { AppBackground { AdminRoot(state) } } }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Люди").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Админ Панели").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Изменить тариф").assertIsDisplayed()
        composeRule.onNodeWithText("Взять подписку для теста").assertDoesNotExist()
    }
    @Test fun userDetailOpensConfigsDialogAndCopiesSecretsAsSensitive() {
        val state = adminTestState()
        val cfg = adminTestConfigs()
        val user = adminTestAdminUser(2, "Иван Петров", "ivan@example.test")
        state.adminOverview = adminTestOverview(listOf(user))
        state.adminUserConfigsLoader = { cfg }
        composeRule.setContent { ArtishaTheme { AppBackground { AdminRoot(state) } } }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Люди").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Иван Петров").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Конфиги пользователя").performClick()
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText("ПОДПИСКА · ВСЕ КОНФИГИ ОДНИМ URL").fetchSemanticsNodes().isNotEmpty() }

        composeRule.onNodeWithText("ДОСТУП ПОЛЬЗОВАТЕЛЯ · КОНФИГИ").assertIsDisplayed()
        composeRule.onNodeWithText(cfg.key!!.subscriptionUrl).assertExists()
        composeRule.onNodeWithText("ПРЯМЫЕ КОНФИГИ · 3").assertExists()
        cfg.key!!.links.forEach { composeRule.onNodeWithText(it.uri).assertExists() }
        composeRule.onNodeWithText("Клиент S-UI").assertExists()
        composeRule.onNodeWithText("#9002 · включён").assertExists()

        composeRule.onNodeWithText("Скопировать подписку").performClick()
        composeRule.waitForIdle()
        val context = ApplicationProvider.getApplicationContext<Context>()
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        assertEquals(cfg.key!!.subscriptionUrl, clipboard.primaryClip?.getItemAt(0)?.text?.toString())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            assertTrue("Subscription clipboard must be sensitive", clipboard.primaryClipDescription?.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false) == true)
        }

        composeRule.onNodeWithContentDescription("Копировать конфиг VLESS Reality").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(cfg.key!!.links.first().uri, clipboard.primaryClip?.getItemAt(0)?.text?.toString())
    }

    @Test fun configsDialogShowsMissingKeyStateWithoutCopy() {
        val state = adminTestState()
        val user = adminTestAdminUser(2, "Иван Петров", "ivan@example.test")
        state.adminUserConfigsLoader = { AdminUserConfigs(hasKey = false, message = "Ключ ещё не выпущен.", key = null, inboundIds = emptyList()) }
        composeRule.setContent { ArtishaTheme { AppBackground { UserConfigsDialog(state, user) {} } } }
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText("Ключ ещё не выпущен.").fetchSemanticsNodes().isNotEmpty() }

        composeRule.onNodeWithText("Ключ ещё не выпущен.").assertIsDisplayed()
        composeRule.onNodeWithText("Скопировать подписку").assertDoesNotExist()
    }

    @Test fun configsDialogRetriesAfterLoadError() {
        val state = adminTestState()
        val user = adminTestAdminUser(2, "Иван Петров", "ivan@example.test")
        val cfg = adminTestConfigs()
        var calls = 0
        state.adminUserConfigsLoader = { if (++calls == 1) throw ApiException(502, "core_error", "S-UI временно не ответила") else cfg }
        composeRule.setContent { ArtishaTheme { AppBackground { UserConfigsDialog(state, user) {} } } }
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText("S-UI временно не ответила").fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithText("Повторить").performClick()
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText("ПОДПИСКА · ВСЕ КОНФИГИ ОДНИМ URL").fetchSemanticsNodes().isNotEmpty() }

        composeRule.onNodeWithText(cfg.key!!.subscriptionUrl).assertExists()
        assertEquals(2, calls)
    }

    @Test fun userWithoutSuiKeyHasNoConfigsButton() {
        val state = adminTestState()
        val user = adminTestAdminUser(2, "Иван Петров", "ivan@example.test")
        val noKey = user.copy(base = user.base.copy(suiClientId = null), live = false)
        state.adminOverview = adminTestOverview(listOf(noKey))
        composeRule.setContent { ArtishaTheme { AppBackground { AdminRoot(state) } } }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Люди").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Иван Петров").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Изменить тариф").assertIsDisplayed()
        composeRule.onNodeWithText("Конфиги пользователя").assertDoesNotExist()
    }
}
