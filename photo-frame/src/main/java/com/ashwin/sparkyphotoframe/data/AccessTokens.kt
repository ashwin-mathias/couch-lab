package com.ashwin.sparkyphotoframe.data

import android.content.Context
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException

/**
 * Short-lived Google access tokens, made from the stored refresh token and reused for 45 minutes
 * (Google's last an hour). Kept in memory only, never written or logged.
 */
object AccessTokens {
    private val lock = Mutex()
    private var token: String? = null
    private var madeAt = 0L

    suspend fun get(ctx: Context): String = lock.withLock {
        val now = System.currentTimeMillis()
        token?.takeIf { now - madeAt < 45 * 60_000L }?.let { return@withLock it }
        val fresh = PhoneSignIn.accessToken(ctx.applicationContext) ?: throw IOException("Not signed in")
        token = fresh
        madeAt = now
        fresh
    }

    /** Forget the cached token (sign out, or Google said it is no longer valid). */
    fun clear() {
        token = null
    }
}
