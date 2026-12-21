package com.ashwin.sparkyphotoframe.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PhoneSignInTest {
    @Test fun parsesTheCallbackQuery() {
        val p = PhoneSignIn.parseQuery("code=4%2F0Ab_c&state=192.168.1.5%3A8787~xyz&scope=a+b")
        assertEquals("4/0Ab_c", p["code"])
        assertEquals("192.168.1.5:8787~xyz", p["state"])
        assertEquals("a b", p["scope"])
    }
}
