package com.artisha.engineer.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ApiClientLiveTest {
    @Test fun mobileAuthEndpointsAreLiveAndClientParsesThem() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val api = ApiClient(ctx)
        val st = api.getStatus()
        assertEquals("2.4.0", st.version)
        assertTrue(st.nodeOnline)
        val methods = api.getAuthMethods()
        assertTrue(methods.google && methods.telegram)
        assertTrue(api.mobileAuthSupported)
        val start = api.telegramStart()
        assertTrue(start.nonce.length >= 20)
        assertTrue(start.url.startsWith("https://t.me/artishavpn_bot?start="))
        val status = api.telegramStatus(start.nonce)
        assertEquals("waiting", status.optString("state"))
        var unauthorized = false
        try { api.getMe() } catch (_: UnauthorizedException) { unauthorized = true }
        assertTrue(unauthorized)
    }
}
