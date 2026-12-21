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

    /**
     * [viaWebClient] = Option A2: also name the "Web application" OAuth client as the server client
     * (requestOfflineAccess). Test for Google's "This OAuth client is not permitted to request" error,
     * which the Android client got for the Picker scope on 2026-12-21.
     */
    private fun request(viaWebClient: Boolean) = AuthorizationRequest.builder()
        .setRequestedScopes(listOf(Scope(SCOPE)))
        .apply { if (viaWebClient) requestOfflineAccess(BuildConfig.WEB_CLIENT_ID) }
        .build()

    /** Asks Play services for a token. If the user hasn't agreed yet, returns the consent screen to show. */
    suspend fun authorize(ctx: Context, viaWebClient: Boolean = false): Outcome {
        if (viaWebClient && BuildConfig.WEB_CLIENT_ID.isBlank())
            throw java.io.IOException("This build has no Web client ID (GitHub secret PF_OAUTH_CLIENT_ID_WEB).")
        val r = Identity.getAuthorizationClient(ctx).authorize(request(viaWebClient)).await()
        return toOutcome(r)
    }

    /** Reads the result of Google's consent screen. */
    suspend fun fromConsentResult(ctx: Context, data: Intent?): Outcome =
        toOutcome(Identity.getAuthorizationClient(ctx).getAuthorizationResultFromIntent(data))

    private suspend fun toOutcome(r: AuthorizationResult): Outcome {
        if (r.hasResolution()) return Outcome.NeedsConsent(r.pendingIntent!!)
        val granted = r.grantedScopes.contains(SCOPE)
        SpikeLog.add("Token step: Picker scope granted = $granted, access token = ${r.accessToken != null}, server code = ${r.serverAuthCode != null}")
        r.accessToken?.let { return Outcome.Token(it) }
        val code = r.serverAuthCode ?: error("Google returned no access token and no code")
        return Outcome.Token(exchangeCode(code))
    }

    /** Swaps the one-time server code for an access token, using the Web client (spike only). */
    private suspend fun exchangeCode(code: String): String = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val body = okhttp3.FormBody.Builder()
            .add("code", code)
            .add("client_id", BuildConfig.WEB_CLIENT_ID)
            .add("client_secret", BuildConfig.WEB_CLIENT_SECRET)
            .add("grant_type", "authorization_code")
            .add("redirect_uri", "")
            .build()
        Net.google.newCall(okhttp3.Request.Builder().url("https://oauth2.googleapis.com/token").post(body).build()).execute().use { res ->
            val text = res.body?.string().orEmpty()
            if (!res.isSuccessful) throw java.io.IOException("Code exchange failed (HTTP ${res.code}): ${PickerApi.googleError(text)}")
            SpikeLog.add("Code exchanged for a token (refresh token returned = ${org.json.JSONObject(text).has("refresh_token")})")
            org.json.JSONObject(text).getString("access_token")
        }
    }
}

suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { c ->
    addOnSuccessListener { c.resume(it) }
    addOnFailureListener { c.resumeWithException(it) }
    addOnCanceledListener { c.cancel() }
}
