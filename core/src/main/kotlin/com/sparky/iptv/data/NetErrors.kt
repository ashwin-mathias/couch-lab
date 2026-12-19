package com.sparky.iptv.data

import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Plain wording for network failures that aren't an HTTP answer (3.1.2). The 6 Dec log showed
 * "UnknownHostException: Unable to resolve host …" for a provider whose address stopped working,
 * and the movie page then said "Loading details…" for ever.
 */
object NetErrors {
    /** The host name if [t] (or a cause) means the server's name can't be found, else null. */
    fun unknownHost(t: Throwable?): String? {
        val u = find<UnknownHostException>(t) ?: return null
        // Android: "Unable to resolve host "x.cc": No address associated with hostname"; the JVM: "x.cc".
        val msg = u.message.orEmpty()
        return Regex("\"([^\"]+)\"").find(msg)?.groupValues?.get(1)
            ?: msg.substringBefore(':').trim().takeIf { it.isNotEmpty() && ' ' !in it }
            ?: ""
    }

    /** The on-screen text for a server name that can't be found. */
    fun unknownHostMessage(host: String): String =
        "Can't find your provider's server" + (if (host.isNotEmpty()) " ($host)" else "") +
            ". Its address may have changed: add the new one in Settings → Providers → Server addresses, or ask your provider."

    /**
     * A message for the screen, or [fallback] (then the exception's own message) when the cause is
     * something else.
     */
    fun describe(t: Throwable, fallback: String? = null): String {
        unknownHost(t)?.let { return unknownHostMessage(it) }
        if (find<SocketTimeoutException>(t) != null) return "Provider didn't respond in time: check your internet connection"
        if (find<ConnectException>(t) != null || find<NoRouteToHostException>(t) != null) {
            return "Couldn't connect to your provider: check your internet connection"
        }
        return fallback ?: t.message ?: "Couldn't reach your provider."
    }

    private inline fun <reified E : Throwable> find(t: Throwable?): E? {
        var c = t
        var depth = 0
        while (c != null && depth < 8) {
            if (c is E) return c
            c = c.cause
            depth++
        }
        return null
    }
}
