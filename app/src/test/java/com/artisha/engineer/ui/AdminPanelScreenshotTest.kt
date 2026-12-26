package com.artisha.engineer.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.dp
import com.artisha.engineer.AppState
import com.artisha.engineer.data.AdminCounts
import com.artisha.engineer.data.AuditEntry
import com.artisha.engineer.data.PlanInfo
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class AdminPanelScreenshotTest {
    @get:Rule val composeRule = createComposeRule()
    private val outputDir = File("build/screenshots").apply { mkdirs() }

    private fun adminWithUsers(): AppState {
        val state = adminTestState()
        state.adminOverview = adminTestOverview(listOf(
            adminTestAdminUser(2, "Иван Петров", "ivan@example.test", PlanInfo("plus", "Плюс", 1000)),
            adminTestAdminUser(3, "Мария Орлова", "maria@example.test", PlanInfo("premium", "Премиум", 9999), planGb = 9999),
            adminTestAdminUser(4, "Алексей Смирнов", "alexey@example.test", PlanInfo("lite", "Лайт", 500), expiresAt = null),
        ))
        return state
    }

    @Test fun adminUsersTabScreenshot() {
        val state = adminWithUsers()
        composeRule.setContent { ArtishaTheme { AppBackground { AdminRoot(state) } } }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Люди").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Иван Петров").assertExists()
        composeRule.onRoot().captureRoboImage(filePath = File(outputDir, "17-admin-users.png").absolutePath)
    }

    @Test fun adminPlanDialogScreenshot() {
        val state = adminTestState()
        val user = adminTestAdminUser(2, "Иван Петров", "ivan@example.test", PlanInfo("lite", "Лайт", 500), planGb = 500)
        state.adminOverview = adminTestOverview(listOf(user))
        composeRule.setContent {
            ArtishaTheme {
                AppBackground {
                    Box(Modifier.fillMaxSize().padding(18.dp), contentAlignment = Alignment.Center) {
                        ChangePlanDialogContent(state, user, {})
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("plan-option-plus").performClick()
        composeRule.onNodeWithText("90 дн.").performClick()
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(filePath = File(outputDir, "18-admin-plan-dialog.png").absolutePath)
    }

    @Test fun adminScrolledTabsScreenshot() {
        val state = adminWithUsers()
        composeRule.setContent { ArtishaTheme { AppBackground { AdminRoot(state) } } }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(ADMIN_SECTION_TABS_TAG).performScrollToIndex(6)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Баннер").performClick()
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(filePath = File(outputDir, "20-admin-tabs-banner.png").absolutePath)
    }

    @Test fun adminOverviewAuditScreenshot() {
        val state = adminWithUsers()
        val nowSec = System.currentTimeMillis() / 1000
        state.adminOverview = adminTestOverview(
            users = state.adminOverview?.users.orEmpty(),
            audit = listOf(
                AuditEntry(nowSec - 120, 1, "access_code_issued", "user:3", ""),
                AuditEntry(nowSec - 300, 1, "maintenance_enabled", "site:landing", ""),
                AuditEntry(nowSec - 900, 1, "user_plan_changed", "user:2", ""),
                AuditEntry(nowSec - 3600, 1, "invite_created", "invite:1", ""),
            ),
            counts = AdminCounts(5, 2, 2, 1, 4, 1),
        )
        composeRule.setContent { ArtishaTheme { AppBackground { AdminRoot(state) } } }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Приглашение создано").performScrollTo()
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(filePath = File(outputDir, "25-admin-overview-audit.png").absolutePath)
    }

    @Test fun adminLiveTabScreenshot() {
        val state = adminWithUsers()
        state.adminLive = adminTestLive()
        composeRule.setContent { ArtishaTheme { AppBackground { AdminRoot(state) } } }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(ADMIN_SECTION_TABS_TAG).performScrollToIndex(3)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Live").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Ядро и сеть прямо сейчас").assertExists()
        composeRule.onRoot().captureRoboImage(filePath = File(outputDir, "26-admin-live.png").absolutePath)
    }

    @Test @Config(qualifiers = "w360dp-h800dp-xhdpi")
    fun adminOverviewOnNarrowPhoneScreenshot() {
        val state = adminWithUsers()
        composeRule.setContent { ArtishaTheme { AppBackground { AdminRoot(state) } } }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(filePath = File(outputDir, "27-admin-overview-360dp.png").absolutePath)
    }

    @Test fun adminUserConfigsDialogScreenshot() {
        val state = adminTestState()
        val user = adminTestAdminUser(2, "Иван Петров", "ivan@example.test", PlanInfo("plus", "Плюс", 1000))
        state.adminOverview = adminTestOverview(listOf(user))
        state.adminUserConfigsLoader = { adminTestConfigs() }
        composeRule.setContent {
            ArtishaTheme {
                AppBackground {
                    Box(Modifier.fillMaxSize().padding(18.dp), contentAlignment = Alignment.Center) {
                        UserConfigsDialogContent(state, user, {}, Modifier.fillMaxWidth())
                    }
                }
            }
        }
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText("ПОДПИСКА · ВСЕ КОНФИГИ ОДНИМ URL").fetchSemanticsNodes().isNotEmpty() }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(filePath = File(outputDir, "28-admin-user-configs.png").absolutePath)
    }
}
