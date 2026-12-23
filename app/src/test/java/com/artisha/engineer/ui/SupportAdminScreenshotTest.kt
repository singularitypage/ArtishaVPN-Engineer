package com.artisha.engineer.ui

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.artisha.engineer.AppState
import com.artisha.engineer.data.SupportCounts
import com.artisha.engineer.data.SupportTicketDetail
import com.artisha.engineer.data.SupportTicketMessage
import com.artisha.engineer.data.SupportTicketSummary
import com.artisha.engineer.data.SupportTicketUser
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
class SupportAdminScreenshotTest {
    @get:Rule val composeRule = createComposeRule()
    private val out = File("build/screenshots").apply { mkdirs() }
    private val now = 1798021444L
    private val user = SupportTicketUser(2, "Иван Тестов", "support@example.test")
    private fun state(): AppState { val s = AppState(ApplicationProvider.getApplicationContext<Context>()); s.previewNoNetwork = true; s.booting = false; return s }
    private fun ticket(id: Long, subject: String, status: String, escalated: Boolean, unread: Int) = SupportTicketSummary(id, subject, status, now - 300, now - 30, escalated, if (escalated) now - 40 else null, null, "", "Здравствуйте! Задайте вопрос, а я постараюсь на него дать ответы.", if (id == 1L) "admin" else "user", 3, unread, user)

    @Test fun supportAdminQueueScreenshot() {
        val s = state()
        s.adminSupportTickets = listOf(ticket(2, "Вопрос сложный", "open", true, 1), ticket(1, "Не подключается VPN", "answered", false, 0))
        s.adminSupportCounts = SupportCounts(2, 1, 1, 1, 0)
        composeRule.setContent { val scope = rememberCoroutineScope(); ArtishaTheme { AppBackground { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) { AdminSupportSection(s, scope) } } } }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Очередь обращений").assertIsDisplayed()
        composeRule.onNodeWithText("Вопрос сложный").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage(filePath = File(out, "15-support-admin-queue.png").absolutePath)
    }

    @Test fun supportAdminDetailShowsAnonymousSpecialistAndReply() {
        val s = state()
        val t = ticket(1, "Не подключается VPN", "answered", false, 0)
        s.adminSupportTickets = listOf(t)
        s.adminSupportDetail = SupportTicketDetail(t, listOf(
            SupportTicketMessage(1, 1, "user", "Иван Тестов", "Автор обращения", "После обновления VPN не подключается, пишет ошибка подключения.", now - 300, false, ""),
            SupportTicketMessage(2, 1, "bot", "Artisha Помощник", "Автоответ", "Здравствуйте! Задайте вопрос, а я постараюсь на него дать ответы.", now - 299, false, ""),
            SupportTicketMessage(3, 1, "admin", "Саша", "Старший специалист", "Проверьте обновление подписки в приложении и пришлите новую ошибку.", now - 30, false, ""),
        ), false)
        composeRule.setContent { val scope = rememberCoroutineScope(); ArtishaTheme { AppBackground { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) { AdminSupportSection(s, scope) } } } }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Не подключается VPN").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Саша").assertIsDisplayed()
        composeRule.onNodeWithText("Старший специалист").assertIsDisplayed()
        composeRule.onNodeWithText("Публикуется как «Саша» или «Женя» · Старший специалист").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage(filePath = File(out, "16-support-admin-detail.png").absolutePath)
    }
}
