package com.ashwin.sparkyphotoframe

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Only scope the app ever asks for. */
const val SCOPE = "https://www.googleapis.com/auth/photospicker.mediaitems.readonly"

/**
 * Option A: Google Identity Services AuthorizationClient
 * (https://developer.android.com/identity/authorization). Play services keeps the credential and
 * refreshes it; the app only ever holds a short-lived access token in memory.
 */
object GoogleAuth {
    sealed interface Outcome {
        data class Token(val accessToken: String) : Outcome
        data class NeedsConsent(val intent: PendingIntent) : Outcome
    }

    private fun request() = AuthorizationRequest.builder()
        .setRequestedScopes(listOf(Scope(SCOPE)))
        .build()

    /** Asks Play services for a token. If the user hasn't agreed yet, returns the consent screen to show. */
    suspend fun authorize(ctx: Context): Outcome {
        val r = Identity.getAuthorizationClient(ctx).authorize(request()).await()
        return toOutcome(r)
    }

    /** Reads the result of Google's consent screen. */
    fun fromConsentResult(ctx: Context, data: Intent?): Outcome =
        toOutcome(Identity.getAuthorizationClient(ctx).getAuthorizationResultFromIntent(data))

    private fun toOutcome(r: AuthorizationResult): Outcome {
        if (r.hasResolution()) return Outcome.NeedsConsent(r.pendingIntent!!)
        val granted = r.grantedScopes.contains(SCOPE)
        SpikeLog.add("Option A: token received, Picker scope granted = $granted")
        return Outcome.Token(r.accessToken ?: error("Google returned no access token"))
    }
}

suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { c ->
    addOnSuccessListener { c.resume(it) }
    addOnFailureListener { c.resumeWithException(it) }
    addOnCanceledListener { c.cancel() }
}
