package com.ashwin.sparkyphotoframe.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HostAllowlistTest {
    private val g = HostAllowlist.GOOGLE
    private val gh = HostAllowlist.GITHUB_UPDATES

    @Test fun googleHostsAreAllowed() {
        listOf(
            "photospicker.googleapis.com",
            "oauth2.googleapis.com",
            "www.googleapis.com",
            "accounts.google.com",
            "lh3.googleusercontent.com",
            "PhotosPicker.GoogleApis.com.",
        ).forEach { assertTrue(it, g.isAllowed(it)) }
    }

    @Test fun lookalikesAndOtherHostsAreBlocked() {
        listOf(
            "googleapis.com.evil.example",
            "evilgoogleapis.com",
            "googleusercontent.com.example",
            "google.com",
            "example.com",
            "github.com",
            "api.github.com",
        ).forEach { assertFalse(it, g.isAllowed(it)) }
    }

    @Test fun updaterOnlyReachesGitHub() {
        assertTrue(gh.isAllowed("api.github.com"))
        assertTrue(gh.isAllowed("github.com"))
        assertTrue(gh.isAllowed("objects.githubusercontent.com"))
        assertTrue(gh.isAllowed("release-assets.githubusercontent.com"))
        assertFalse(gh.isAllowed("raw.githubusercontent.com"))
        assertFalse(gh.isAllowed("photospicker.googleapis.com"))
        assertFalse(gh.isAllowed("github.com.evil.example"))
    }
}
