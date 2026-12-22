package com.artisha.engineer.ui

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.artisha.engineer.AppState
import com.artisha.engineer.data.SuiClient
import com.artisha.engineer.data.SuiInbound
import com.artisha.engineer.data.SuiSnapshot
import com.artisha.engineer.data.SuiSyncStatus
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
class AdminSuiScreenshotTest {
    @get:Rule val composeRule = createComposeRule()
    @Test fun adminSuiScreenshot() {
        val s = AppState(ApplicationProvider.getApplicationContext<Context>()); s.previewNoNetwork = true; s.booting = false
        val now = System.currentTimeMillis() / 1000
        val c1 = SuiClient(9001, "[ArtishaVPN] Web 0001", true, "Artisha VPN Web", "Artisha VPN account #1", 1073741824000L, 15000000000L, 2500000000L, 17500000000L, 31000000000L, 12000000000L, now + 30 * 86400, now - 120, 3, 0, "monitor", false, 0, 0, true, 1, "owner@artisha.test", "Артур Шевцов", listOf(1L, 2L, 3L))
        val c2 = SuiClient(9002, "[ArtishaVPN] Artisha", false, "", "operator", 0L, 12500000000L, 8000000000L, 20500000000L, 25000000000L, 18000000000L, 0L, now - 36000, 7, 2, "monitor", true, 7, now + 6 * 86400, false, null, null, null, listOf(3L))
        s.adminSui = SuiSnapshot(now, 2, 1, 1, 1, 0, 1, 38000000000L, 2147483648000L, true, listOf(c1, c2), SuiSyncStatus(now - 120, true, 1, 2, 1, ""), listOf(SuiInbound(1, "vless", "Протокол VLESS 1", "::", 9443, 1, 2), SuiInbound(2, "vless", "Протокол VLESS 2", "::", 7443, 2, 1), SuiInbound(3, "trojan", "Протокол Trojan 1", "::", 449, 1, 1)))
        composeRule.setContent { ArtishaTheme { AppBackground { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) { AdminSuiSection(s, rememberCoroutineScope()) } } } }
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(filePath = File(File("build/screenshots").apply { mkdirs() }, "09-admin-sui.png").absolutePath)
    }
}
