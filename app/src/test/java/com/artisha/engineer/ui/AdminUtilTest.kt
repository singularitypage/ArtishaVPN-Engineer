package com.artisha.engineer.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class AdminUtilTest {
    @Test fun maskSubscriptionUrlHidesTokenPathAndQuery() {
        assertEquals("https://vpn.example.test:1488/demo/…", maskSubscriptionUrl("https://vpn.example.test:1488/demo/SECRET-TOKEN?flag=1#frag"))
        assertEquals("https://vpn.example.test/…", maskSubscriptionUrl("https://vpn.example.test/SECRET-TOKEN"))
        assertEquals("https://vpn.example.test/…", maskSubscriptionUrl("https://vpn.example.test"))
        assertEquals("", maskSubscriptionUrl("   "))
    }
}
