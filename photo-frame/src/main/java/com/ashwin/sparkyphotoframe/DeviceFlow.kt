package com.ashwin.sparkyphotoframe

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException

/**
 * Option B: OAuth 2.0 device flow ("TVs and Limited Input devices"),
 * https://developers.google.com/identity/protocols/oauth2/limited-input-device.
 * Google's docs list the scopes this flow allows, and the Picker scope isn't one of them; this
 * button exists to confirm that on the real device. Tokens stay in memory only.
 */
object DeviceFlow {
    data class Code(val deviceCode: String, val userCode: String, val url: String, val intervalSec: Int, val expiresSec: Int)

    suspend fun start(): Code = withContext(Dispatchers.IO) {
        if (BuildConfig.TV_CLIENT_ID.isBlank()) throw IOException("This build has no TV client ID (GitHub secret PF_OAUTH_CLIENT_ID_TV).")
        val body = FormBody.Builder()
            .add("client_id", BuildConfig.TV_CLIENT_ID)
            .add("scope", SCOPE)
            .build()
        Net.google.newCall(Request.Builder().url("https://oauth2.googleapis.com/device/code").post(body).build()).execute().use { r ->
            val text = r.body?.string().orEmpty()
            if (!r.isSuccessful) throw IOException("Google refused the device code (HTTP ${r.code}): ${PickerApi.googleError(text)}")
            val o = JSONObject(text)
            Code(
                deviceCode = o.getString("device_code"),
                userCode = o.getString("user_code"),
                url = o.optString("verification_url", o.optString("verification_uri")),
                intervalSec = o.optInt("interval", 5),
                expiresSec = o.optInt("expires_in", 1800),
            )
        }
    }

    /** Polls until the user approves on the phone. Returns the access token. */
    suspend fun waitForToken(code: Code): String {
        var interval = code.intervalSec.coerceAtLeast(1)
        val deadline = System.currentTimeMillis() + code.expiresSec * 1000L
        while (System.currentTimeMillis() < deadline) {
            delay(interval * 1000L)
            val (status, o) = withContext(Dispatchers.IO) {
                val body = FormBody.Builder()
                    .add("client_id", BuildConfig.TV_CLIENT_ID)
                    .add("client_secret", BuildConfig.TV_CLIENT_SECRET)
                    .add("device_code", code.deviceCode)
                    .add("grant_type", "urn:ietf:params:oauth:grant-type:device_code")
                    .build()
                Net.google.newCall(Request.Builder().url("https://oauth2.googleapis.com/token").post(body).build()).execute().use { r ->
                    r.code to JSONObject(r.body?.string().orEmpty().ifBlank { "{}" })
                }
            }
            if (status == 200) return o.getString("access_token")
            when (val err = o.optString("error")) {
                "authorization_pending" -> Unit
                "slow_down" -> interval += 5
                else -> throw IOException("Device sign-in failed: $err ${o.optString("error_description")}".trim())
            }
        }
        throw IOException("The code expired before it was approved.")
    }
}
