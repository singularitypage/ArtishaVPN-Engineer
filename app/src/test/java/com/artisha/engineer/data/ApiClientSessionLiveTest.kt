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
class ApiClientSessionLiveTest {
    @Test fun exchangeTicketStoresSessionCookieAndCsrfAndLogoutClearsIt() = runBlocking {
        val ticket = System.getenv("MOBILE_TICKET"); if (ticket.isNullOrBlank()) return@runBlocking
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences("artisha_cabinet_session", Context.MODE_PRIVATE).edit().clear().commit()
        val api = ApiClient(ctx)
        val ex = api.exchangeTicket(ticket)
        assertEquals("/admin", ex.next)
        assertTrue(ex.csrf.isNotBlank())
        val me = api.getMe()
        assertEquals(1L, me.user.id)
        assertEquals("active", me.accessState)
        assertEquals(ex.csrf, me.csrf)
        assertEquals(ex.csrf, api.csrf)
        api.logout()
        var unauthorized = false
        try { api.getMe() } catch (_: UnauthorizedException) { unauthorized = true }
        assertTrue("logout should clear the cookie session", unauthorized)
    }
}
