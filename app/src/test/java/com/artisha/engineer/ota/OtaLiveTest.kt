package com.artisha.engineer.ota

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class OtaLiveTest {
    @Test fun githubReleaseManifestIsLiveAndCompareWorks() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val older = AppUpdater.forTest(ctx, 0)
        older.checkForUpdates()
        val found = withTimeout(45_000) { older.state.first { it.phase == OtaPhase.AVAILABLE || it.phase == OtaPhase.UP_TO_DATE || it.phase == OtaPhase.ERROR } }
        assertEquals("could not fetch live manifest: " + found.error, OtaPhase.AVAILABLE, found.phase)
        val liveVersion = found.manifest?.versionName.orEmpty()
        assertTrue("live manifest has no version name", liveVersion.isNotBlank())
        val apk = found.manifest?.apk
        assertTrue(apk?.url?.startsWith("https://github.com/singularitypage/ArtishaVPN-Engineer/releases/download/") == true)
        assertEquals(64, apk?.sha256?.length)
        val current = AppUpdater.forTest(ctx, found.manifest?.versionCode ?: 0)
        current.checkForUpdates()
        val upToDate = withTimeout(45_000) { current.state.first { it.phase == OtaPhase.UP_TO_DATE || it.phase == OtaPhase.ERROR } }
        assertEquals(upToDate.error, OtaPhase.UP_TO_DATE, upToDate.phase)
        assertEquals(liveVersion, upToDate.manifest?.versionName)
    }
}
