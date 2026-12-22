package com.artisha.engineer.ui

import android.content.Context
import android.graphics.Bitmap
import com.github.takahirom.roborazzi.captureRoboImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.artisha.engineer.AppState
import com.artisha.engineer.data.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xhdpi")
class CabinetScreensScreenshotTest {
    @get:Rule val composeRule = createComposeRule()
    private val outputDir = File("build/screenshots").apply { mkdirs() }

    private fun capture(name: String) {
        composeRule.waitForIdle()
        composeRule.onRoot().captureRoboImage(filePath = File(outputDir, name).absolutePath)
    }

    private fun baseState(): AppState {
        val c = ApplicationProvider.getApplicationContext<Context>()
        val s = AppState(c); s.previewNoNetwork = true; s.booting = false
        return s
    }
    private fun demoMonitor(enabled: Boolean = false): MonitorPayload {
        val now = System.currentTimeMillis() / 1000
        val hist = (0 until 70).map { i -> MonitorSample(now - (69 - i) * 60, 1.2 + ((i * 7) % 9) * 0.16, true) }
        return MonitorPayload(MonitorMetrics(true, "online", linkedMapOf("trojan_v1" to true, "vless_bypass_1" to true, "vless_bypass_2" to true, "vless_tls" to true, "vless_v1" to true), 99.98, now, 1.74, hist, 24360, 24.0, 1), Maintenance(enabled, if (enabled) "В настоящий момент идут технические работы. Сервис может работать некорректно" else "", now, 1))
    }
    private fun demoKey(): KeyInfo {
        val now = System.currentTimeMillis() / 1000
        val links = listOf(KeyLink("trojan", "Протокол Trojan v1", "trojan://demo-password@artishavpn.hopto.org:443#Artisha"), KeyLink("vless", "Протокол VLESS v1", "vless://demo-uuid@artishavpn.hopto.org:443?security=reality#Artisha"), KeyLink("vless", "Протокол VLESS v2", "vless://demo-uuid@artishavpn.hopto.org:7443?security=tls#Artisha"), KeyLink("tuic", "Протокол TUIC v1", "tuic://demo-uuid:demo@artishavpn.hopto.org:446#Artisha"), KeyLink("hysteria2", "Протокол Hysteria2", "hy2://demo-password@artishavpn.hopto.org:447#Artisha"), KeyLink("vless", "ОБХОД № 1 [БЕТА]", "vless://demo-uuid@artishavpn.hopto.org:8443#Bypass 1"), KeyLink("vless", "ОБХОД № 2 [БЕТА]", "vless://demo-uuid@artishavpn.hopto.org:8450#Bypass 2"))
        return KeyInfo(42, "[Artisha VPN] Web 0001", 32740000000L, 1073741824000L, now + 27 * 86400, true, "https://artishavpn.hopto.org:1488/demo/subscription-demo-token", links, 27, false, 3.05, lastOnline = now - 120, lastIpCount = 3, limitIp = 2, ipLimitMode = "monitor", autoReset = true, resetDays = 7, nextReset = now + 6 * 86400, totalUp = 20000000000L, totalDown = 12740000000L, group = "Artisha VPN Web", desc = "Artisha VPN account #1")
    }
    private fun user(id: Long, email: String, name: String, role: String = "user", state: String = "active", profile: Boolean = true, planGb: Long = 1000, days: Long = 30): UserDto = UserDto(id, email, name, name, role, if (state == "awaiting_code" || state == "profile_required") "pending" else state, profile, "", state, state == "awaiting_code", days, planGb, System.currentTimeMillis() / 1000 + days * 86400, null, null, System.currentTimeMillis() / 1000 - 86400 * 12, System.currentTimeMillis() / 1000 - 3600, System.currentTimeMillis() / 1000 - 3600 * 24, null, 42 + id)
    private fun setupPublic(s: AppState, maintenance: Boolean = false) {
        s.authMethods = AuthMethods(true, true, "artishavpn_bot", "2.0.0")
        s.status = ServiceStatus("2.0.0", true, "online", 1.74, 7, 1)
        s.monitor = demoMonitor(maintenance)
        s.androidLatest = AndroidLatest(true, "1.8.0-experimental", 15, "https://github.com/singularpage/ArtishaVPN-updates/releases/latest", "https://github.com/singularpage/ArtishaVPN-updates/releases/latest", "2026-12-22T00:41:53Z", 95603108L)
    }
    private fun activeUser(name: String = "Артур Шевцов", role: String = "user"): UserDto = UserDto(1, "demo@artisha.test", name, name, role, "active", true, "", "active", false, 30, 1000, System.currentTimeMillis() / 1000 + 27 * 86400, 777001, "demo_user", System.currentTimeMillis() / 1000 - 86400 * 12, System.currentTimeMillis() / 1000 - 3600, System.currentTimeMillis() / 1000 - 86400 * 10, null, 42)

    @Test fun landingScreenshot() {
        composeRule.mainClock.autoAdvance = false
        val s = baseState(); setupPublic(s, true); s.booting = false
        composeRule.setContent { ArtishaTheme { LandingScreen(s, {}) } }
        composeRule.mainClock.advanceTimeByFrame(); composeRule.mainClock.advanceTimeBy(160)
        capture("01-landing.png")
    }
    @Test fun onboardingScreenshot() {
        val s = baseState(); setupPublic(s); s.me = MePayload(user(2, "new@artisha.test", "Новый Пользователь", state = "profile_required", profile = false), null, null, "profile_required", true, PlanLimits(1000, 30), true, "csrf")
        composeRule.setContent { ArtishaTheme { OnboardingScreen(s) } }; capture("02-onboarding.png")
    }
    @Test fun awaitingCodeScreenshot() {
        val s = baseState(); setupPublic(s); s.me = MePayload(user(3, "new@artisha.test", "Новый Пользователь", state = "awaiting_code", profile = true), null, null, "awaiting_code", true, PlanLimits(1000, 30), true, "csrf")
        composeRule.setContent { ArtishaTheme { AwaitCodeScreen(s, {}) } }; capture("03-awaiting-code.png")
    }
    @Test fun dashboardScreenshot() {
        val s = baseState(); setupPublic(s); val u = activeUser(); s.me = MePayload(u, demoKey(), null, "active", true, PlanLimits(1000, 30), true, "csrf")
        composeRule.setContent { ArtishaTheme { AppBackground { DashboardScreen(s, {}) } } }; capture("04-dashboard.png")
    }
    @Test fun keyScreenshot() {
        val s = baseState(); setupPublic(s); val u = activeUser(); s.me = MePayload(u, demoKey(), null, "active", true, PlanLimits(1000, 30), true, "csrf")
        composeRule.setContent { ArtishaTheme { AppBackground { KeyScreen(s) } } }; capture("05-key.png")
    }
    @Test fun profileScreenshot() {
        val s = baseState(); setupPublic(s); val u = activeUser(); s.me = MePayload(u, demoKey(), null, "active", true, PlanLimits(1000, 30), true, "csrf")
        composeRule.setContent { ArtishaTheme { AppBackground { ProfileScreen(s) } } }; capture("06-profile.png")
    }
    @Test fun mainShellScreenshot() {
        val s = baseState(); setupPublic(s); val u = activeUser(); s.me = MePayload(u, demoKey(), null, "active", true, PlanLimits(1000, 30), true, "csrf")
        composeRule.setContent { ArtishaTheme { MainShell(s) } }; capture("08-main-shell.png")
    }
    @Test fun adminScreenshot() {
        val s = baseState(); setupPublic(s)
        val users = listOf(activeUser("Артур Шевцов", "admin"), activeUser("Иван Петров"), user(3,"pending@artisha.test","Алексей Смирнов",state="awaiting_code"), user(4,"suspended@artisha.test","Мария Орлова",state="suspended"), user(5,"new@artisha.test","Новый Пользователь",state="profile_required", profile=false))
        s.adminOverview = AdminOverview(users.mapIndexed { i, u -> AdminUser(u, i == 0, i == 0, i == 0, i == 0, true, 32740000000L, demoKey().expiry, 1073741824000L) }, listOf(Invitation(1,"INVITE-DEMO-CODE","friend@example.test","для друга", "https://artishavpn.hopto.org/invite/INVITE-DEMO-CODE",1,3,System.currentTimeMillis()/1000-3600,System.currentTimeMillis()/1000+7*86400,30,1000,"active",null)), AdminCounts(5,2,2,1,4,1), listOf(AuditEntry(System.currentTimeMillis()/1000-120,1,"access_code_issued","user:3",""),AuditEntry(System.currentTimeMillis()/1000-300,1,"maintenance_enabled","site:landing",""),AuditEntry(System.currentTimeMillis()/1000-900,3,"login_first","user:3",""),AuditEntry(System.currentTimeMillis()/1000-3600,1,"invite_created","invite:1","")), true, true)
        s.adminLive = AdminLive(true, "active", CoreInfo("running", true, 18.4, 25.2, 520000000, 2063000000, 42, 7, 148, 11500, 1.7, "1.5.11"), Throughput(120000, 95000, 35171402524, 40541355131), Maintenance(false,""))
        s.me = MePayload(users[0], demoKey(), null, "active", true, PlanLimits(1000,30), true, "csrf")
        composeRule.setContent { ArtishaTheme { AppBackground { AdminRoot(s) } } }; capture("07-admin-overview.png")
    }
}
