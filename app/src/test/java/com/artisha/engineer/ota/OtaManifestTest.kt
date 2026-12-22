package com.artisha.engineer.ota

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OtaManifestTest {
    private fun valid(versionCode: Int = 2, sha: String = "a".repeat(64), url: String = "https://github.com/singularitypage/ArtishaVPN-Engineer/releases/download/v1.0.1/app.apk") = """{
      "schema": 1, "versionName": "1.0.1", "versionCode": $versionCode,
      "publishedAt": "2026-12-22T00:00:00Z", "notes": "OTA test",
      "apks": {"universal": {"url": "$url", "sha256": "$sha", "sizeBytes": 12345}}
    }""".trimIndent()

    @Test fun parsesValidManifestAndComparesVersions() {
        val m = OtaManifestParser.parse(valid())
        assertEquals("1.0.1", m.versionName); assertEquals(2, m.versionCode)
        assertEquals(12345L, m.apk.sizeBytes); assertEquals("OTA test", m.notes)
        assertTrue(m.isNewerThan(1)); assertFalse(m.isNewerThan(2)); assertFalse(m.isNewerThan(3))
    }

    @Test fun rejectsNonHttpsAndBadHashAndMissingVersion() {
        for (bad in listOf(valid(url = "http://example.test/app.apk"), valid(sha = "zz"), valid(versionCode = 0), valid().replace("\"versionName\": \"1.0.1\",", ""))) {
            var threw = false
            try { OtaManifestParser.parse(bad) } catch (_: OtaFormatException) { threw = true }
            assertTrue(threw)
        }
    }

    @Test fun sha256KnownVector() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", OtaHashes.sha256Hex("abc".toByteArray()))
    }
}
