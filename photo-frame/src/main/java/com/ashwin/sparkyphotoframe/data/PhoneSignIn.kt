package com.ashwin.sparkyphotoframe.data

import com.ashwin.sparkyphotoframe.BuildConfig
import android.content.Context
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom

/** Only scope the app ever asks for. */
const val SCOPE = "https://www.googleapis.com/auth/photospicker.mediaitems.readonly"

/**
 * Option C: sign in on the phone's browser (the only path Google allowed for the Picker scope, see
 * docs/auth-decision.md).
 *
 * 1. The TV opens a one-shot listener on the home network and shows a QR code for Google's normal
 *    web sign-in (Web OAuth client, PKCE). The `state` carries the TV's address and a random check value.
 * 2. Google sends the phone to the helper page (photo-frame/pages/signin.html on GitHub Pages), which
 *    forwards the phone to http://<tv>/cb with the one-time code.
 * 3. The TV checks the value, swaps the code for tokens with Google, and keeps the refresh token
 *    encrypted (TokenStore). The TV only ever talks to Google.
 */
object PhoneSignIn {
    const val REDIRECT = "https://ashwin-mathias.github.io/couch-lab/signin.html"
    private const val PORT = 8787

    /** The listener of the sign-in in progress, if any. Only one at a time. */
    @Volatile private var server: ServerSocket? = null

    /** Stops listening (Back pressed, or a new sign-in started). Frees the port at once. */
    fun cancel() {
        server?.let { runCatching { it.close() } }
        server = null
    }

    class Pending(
        val authUrl: String,
        val tvAddress: String,
        internal val nonce: String,
        internal val verifier: String,
    )

    fun start(): Pending {
        cancel()
        if (BuildConfig.WEB_CLIENT_ID.isBlank()) throw IOException("This build has no Web client ID (GitHub secret PF_OAUTH_CLIENT_ID_WEB).")
        val ip = lanAddress() ?: throw IOException("The TV isn't on a home network (no local IPv4 address)")
        val tv = "$ip:$PORT"
        val nonce = random(16)
        val verifier = random(48)
        val challenge = b64(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()))
        val q = linkedMapOf(
            "client_id" to BuildConfig.WEB_CLIENT_ID,
            "redirect_uri" to REDIRECT,
            "response_type" to "code",
            "scope" to SCOPE,
            "access_type" to "offline",
            "prompt" to "consent",
            "code_challenge" to challenge,
            "code_challenge_method" to "S256",
            "state" to "$tv~$nonce",
        )
        val url = "https://accounts.google.com/o/oauth2/v2/auth?" +
            q.entries.joinToString("&") { "${it.key}=${URLEncoder.encode(it.value, "UTF-8")}" }
        return Pending(url, tv, nonce, verifier)
    }

    /** Waits (up to 10 minutes) for the phone to arrive with the code, then gets the tokens. */
    suspend fun finish(p: Pending, ctx: Context): String {
        val code = withContext(Dispatchers.IO) { awaitCode(p) }
        AppLog.add("Phone sign-in: code received from the phone; asking Google for tokens")
        val o = tokenCall(
            FormBody.Builder()
                .add("code", code)
                .add("client_id", BuildConfig.WEB_CLIENT_ID)
                .add("client_secret", BuildConfig.WEB_CLIENT_SECRET)
                .add("redirect_uri", REDIRECT)
                .add("grant_type", "authorization_code")
                .add("code_verifier", p.verifier)
                .build()
        )
        val refresh = o.optString("refresh_token")
        if (refresh.isBlank()) throw IOException("Google returned no refresh token")
        TokenStore.save(ctx, refresh)
        AppLog.add("Phone sign-in: refresh token stored (encrypted); scope = ${o.optString("scope") == SCOPE}")
        return o.getString("access_token")
    }

    /** A fresh access token from the stored refresh token, or null if not signed in. */
    suspend fun accessToken(ctx: Context): String? {
        val refresh = TokenStore.load(ctx) ?: return null
        val o = tokenCall(
            FormBody.Builder()
                .add("refresh_token", refresh)
                .add("client_id", BuildConfig.WEB_CLIENT_ID)
                .add("client_secret", BuildConfig.WEB_CLIENT_SECRET)
                .add("grant_type", "refresh_token")
                .build()
        )
        return o.getString("access_token")
    }

    /** Revokes the grant at Google and deletes the stored token. */
    suspend fun signOut(ctx: Context) {
        val refresh = TokenStore.load(ctx)
        TokenStore.clear(ctx)
        if (refresh != null) withContext(Dispatchers.IO) {
            val body = FormBody.Builder().add("token", refresh).build()
            Net.google.newCall(Request.Builder().url("https://oauth2.googleapis.com/revoke").post(body).build()).execute().use { r ->
                AppLog.add("Sign out: Google revoke answered HTTP ${r.code}")
            }
        }
    }

    private suspend fun tokenCall(body: FormBody): JSONObject = withContext(Dispatchers.IO) {
        Net.google.newCall(Request.Builder().url("https://oauth2.googleapis.com/token").post(body).build()).execute().use { r ->
            val text = r.body?.string().orEmpty()
            if (!r.isSuccessful) throw IOException("Google token request failed (HTTP ${r.code}): ${PickerApi.googleError(text)}")
            JSONObject(text)
        }
    }

    /** A tiny one-shot HTTP listener. Only GET /cb with the right check value is accepted. */
    private fun awaitCode(p: Pending): String {
        val listener = ServerSocket().apply {
            reuseAddress = true
            soTimeout = 10 * 60 * 1000
            bind(java.net.InetSocketAddress(PORT))
        }
        server = listener
        listener.use { srv ->
            while (true) {
                val s = try {
                    srv.accept()
                } catch (e: SocketTimeoutException) {
                    throw IOException("Sign-in timed out")
                } catch (e: java.net.SocketException) {
                    throw kotlinx.coroutines.CancellationException("Sign-in cancelled")
                }
                s.use { sock ->
                    sock.soTimeout = 10_000
                    val line = sock.getInputStream().bufferedReader().readLine().orEmpty()
                    val path = line.split(" ").getOrNull(1).orEmpty()
                    val params = if (path.startsWith("/cb?")) parseQuery(path.substringAfter('?')) else emptyMap()
                    val stateOk = params["state"] == "${p.tvAddress}~${p.nonce}"
                    val code = params["code"]
                    val error = params["error"]
                    val (status, msg) = when {
                        !stateOk -> "403 Forbidden" to "This link doesn't match the TV's sign-in. Start again on the TV."
                        error != null -> "200 OK" to "Google said: $error. You can close this page."
                        code != null -> "200 OK" to "Done! Sparky Photo Gallery is signed in. You can close this page."
                        else -> "400 Bad Request" to "Something was missing. Start again on the TV."
                    }
                    respond(sock, status, msg)
                    if (stateOk && error != null) throw IOException("Sign-in cancelled on the phone: $error")
                    if (stateOk && code != null) return code
                }
            }
        }
    }

    private fun respond(sock: java.net.Socket, status: String, msg: String) {
        val html = """<!doctype html><meta name="viewport" content="width=device-width,initial-scale=1">
            |<title>Sparky Photo Gallery</title><body style="font-family:-apple-system,sans-serif;margin:40px;color:#111">
            |<h2>Sparky Photo Gallery</h2><p>${msg.replace("<", "&lt;")}</p></body>""".trimMargin()
        val bytes = html.toByteArray()
        val out = sock.getOutputStream()
        out.write("HTTP/1.1 $status\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nCache-Control: no-store\r\nReferrer-Policy: no-referrer\r\nConnection: close\r\n\r\n".toByteArray())
        out.write(bytes)
        out.flush()
    }

    fun parseQuery(q: String): Map<String, String> = q.split('&').filter { '=' in it }.associate {
        URLDecoder.decode(it.substringBefore('='), "UTF-8") to URLDecoder.decode(it.substringAfter('='), "UTF-8")
    }

    private fun lanAddress(): String? = NetworkInterface.getNetworkInterfaces().toList()
        .filter { it.isUp && !it.isLoopback }
        .flatMap { it.inetAddresses.toList() }
        .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }
        ?.hostAddress

    private fun random(n: Int) = ByteArray(n).also { SecureRandom().nextBytes(it) }.let(::b64)
    private fun b64(b: ByteArray) = Base64.encodeToString(b, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
}
