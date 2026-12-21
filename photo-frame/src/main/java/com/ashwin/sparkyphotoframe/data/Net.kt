package com.ashwin.sparkyphotoframe.data

import okhttp3.Dns
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import java.io.IOException
import java.net.InetAddress
import java.util.concurrent.TimeUnit

/**
 * The app only talks to hosts on an allowlist. A host that isn't on it is refused before any
 * connection is made (DNS), and again on every redirect hop (network interceptor).
 */
class HostAllowlist(private val exact: Set<String>, private val suffixes: Set<String>) {
    fun isAllowed(host: String): Boolean {
        val h = host.lowercase().trimEnd('.')
        if (h in exact) return true
        // "*.googleapis.com" matches "photospicker.googleapis.com" but not "googleapis.com.evil.io".
        return suffixes.any { h.endsWith(".$it") }
    }

    companion object {
        /** Google sign-in, the Picker API and the photo files. */
        val GOOGLE = HostAllowlist(
            exact = setOf("accounts.google.com", "oauth2.googleapis.com", "photospicker.googleapis.com"),
            suffixes = setOf("googleapis.com", "googleusercontent.com"),
        )

        /** Approved exception: GitHub Releases, used only by the user-triggered self-update. */
        val GITHUB_UPDATES = HostAllowlist(
            exact = setOf(
                "api.github.com",
                "github.com",
                "objects.githubusercontent.com",
                "release-assets.githubusercontent.com",
            ),
            suffixes = emptySet(),
        )
    }
}

class BlockedHostException(host: String) : IOException("Blocked a request to a host that isn't allowed: $host")

fun HostAllowlist.client(): OkHttpClient {
    val list = this
    return OkHttpClient.Builder()
        .dns(object : Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                if (!list.isAllowed(hostname)) throw BlockedHostException(hostname)
                return Dns.SYSTEM.lookup(hostname)
            }
        })
        .addNetworkInterceptor(Interceptor { chain ->
            val host = chain.request().url.host
            if (!list.isAllowed(host)) throw BlockedHostException(host)
            chain.proceed(chain.request())
        })
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
}

object Net {
    val google: OkHttpClient by lazy { HostAllowlist.GOOGLE.client() }
    val github: OkHttpClient by lazy { HostAllowlist.GITHUB_UPDATES.client() }
}
