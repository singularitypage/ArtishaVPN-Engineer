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
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.artisha.engineer.AppState
import com.artisha.engineer.data.AppNotification
import com.artisha.engineer.data.MePayload
import com.artisha.engineer.data.NotificationFeed
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
class NotificationScreenshotTest {
    @get:Rule val composeRule = createComposeRule()
    private val out = File("build/screenshots").apply { mkdirs() }
    private fun state(): AppState { val s = AppState(ApplicationProvider.getApplicationContext<Context>()); s.previewNoNetwork = true; s.booting = false; return s }
    private fun request(): AppNotification = AppNotification(901, "access_request", "Новая заявка на доступ", "Пользователь заполнил анкету и ждёт решения.", System.currentTimeMillis() / 1000, false, 12, "Новый Пользователь", "new@example.test")

    @Test fun notificationsInboxScreenshot() {
        val s = state()
        s.notifications = listOf(
            AppNotification(900, "access_rejected", "Заявка отклонена", "Администратор отклонил заявку на доступ.", System.currentTimeMillis() / 1000 - 3600, true, null, "", ""),
            AppNotification(899, "access_request", "Новая заявка на доступ", "Заявка уже обработана другим администратором.", System.currentTimeMillis() / 1000 - 7200, false, 11, "Старый Пользователь", "old@example.test", stale = true),
            request(),
        )
        s.notificationUnread = 1
        composeRule.setContent { ArtishaTheme { AppBackground { NotificationsScreen(s) } } }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithText("НЕАКТУАЛЬНО").assertCountEquals(1)
        composeRule.onRoot().captureRoboImage(filePath = File(out, "10-notifications.png").absolutePath)
    }

    @Test fun notificationDeleteAllAsksForConfirmation() {
        val s = state(); s.notifications = listOf(request()); s.notificationUnread = 1
        composeRule.setContent { ArtishaTheme { AppBackground { NotificationsScreen(s) } } }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Удалить все").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Удалить все уведомления?").assertIsDisplayed()
        composeRule.onNodeWithText("Все уведомления будут удалены без возможности восстановления.").assertIsDisplayed()
    }

    @Test fun accessRequestDialogHasNoCodeApproveAction() {
        val s = state(); s.accessRequestNotification = request()
        composeRule.setContent { ArtishaTheme { AppBackground { AccessRequestDialog(s) } } }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Одобрить без кода").assertIsDisplayed()
        composeRule.onNodeWithText("Одобрить и выдать код").assertIsDisplayed()
        composeRule.onNodeWithText("Отклонить заявку").assertIsDisplayed()
    }

    @Test fun laterKeepsTheRequestUnreadAndReopenable() {
        val s = state(); val n = request()
        s.notifications = listOf(n); s.notificationUnread = 1; s.accessRequestNotification = n
        runBlocking { s.deferAccessRequest() }
        assertNull(s.accessRequestNotification)
        assertFalse("Deferring must not mark the server notification read", s.notifications.single().read)
        assertEquals(1, s.notificationUnread)
        s.reopenAccessRequest(n)
        assertEquals(n.id, s.accessRequestNotification?.id)
    }

    @Test fun pollCannotSilentlyCloseAnOpenRequest() {
        val s = state(); val n = request(); s.accessRequestNotification = n
        // Another device marking it read, or a pagination gap, must not close the dialog.
        s.applyNotificationFeed(NotificationFeed(listOf(n.copy(read = true)), 0, n.id))
        assertEquals(n.id, s.accessRequestNotification?.id)
        s.applyNotificationFeed(NotificationFeed(emptyList(), 0, n.id))
        assertEquals(n.id, s.accessRequestNotification?.id)
        // A genuinely resolved request stays visible in read-only state instead of vanishing.
        s.applyNotificationFeed(NotificationFeed(listOf(n.copy(stale = true)), 0, n.id))
        assertTrue(s.accessRequestNotification?.stale == true)
    }

    @Test fun concurrentPollsAreSerializedAndOldFeedCannotEraseNewRequest() {
        val s = state(); s.previewNoNetwork = false
        s.me = MePayload.fromJson(JSONObject("""{"user":{"id":1,"email":"admin@example.test","role":"admin","status":"active"},"access_state":"active"}"""))
        val n = request()
        val oldStarted = CompletableDeferred<Unit>()
        val releaseOld = CompletableDeferred<Unit>()
        var calls = 0
        s.notificationFeedLoader = {
            if (++calls == 1) { oldStarted.complete(Unit); releaseOld.await(); NotificationFeed(emptyList(), 0, n.id - 1) }
            else NotificationFeed(listOf(n), 1, n.id)
        }
        runBlocking {
            val oldPoll = launch(Dispatchers.Default) { s.pollNotifications() }
            oldStarted.await()
            val freshPoll = launch(Dispatchers.Default) { s.pollNotifications() }
            delay(100)
            releaseOld.complete(Unit)
            oldPoll.join(); freshPoll.join()
        }
        assertEquals(listOf(n.id), s.notifications.map { it.id })
        assertEquals(1, s.notificationUnread)
        assertEquals(n.id, s.accessRequestNotification?.id)
    }

    @Test fun staleAccessRequestDialogIsReadOnlyAndExplainsWhy() {
        val s = state(); s.accessRequestNotification = request().copy(stale = true)
        composeRule.setContent { ArtishaTheme { AppBackground { AccessRequestDialog(s) } } }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Заявка уже обработана").assertIsDisplayed()
        composeRule.onNodeWithText("Понятно").assertIsDisplayed()
        composeRule.onAllNodesWithText("Одобрить без кода").assertCountEquals(0)
    }
}
