package com.ashwin.sparkyphotoframe.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONObject
import java.io.File
import java.io.IOException

/**
 * Google Photos Picker API (https://developers.google.com/photos/picker/reference/rest).
 * Base URL https://photospicker.googleapis.com, verified against the docs on 2026-12-21.
 */
class PickerApi(private val token: suspend () -> String, private val http: OkHttpClient = Net.google) {
    data class Session(
        val id: String,
        val pickerUri: String,
        val pollIntervalSec: Double,
        val timeoutSec: Double,
        val mediaItemsSet: Boolean,
    )

    data class Item(val id: String, val baseUrl: String, val mimeType: String, val type: String, val createTime: String? = null)

    /** A Google HTTP error. 404 or 400 on a session usually means it expired. */
    class HttpError(val code: Int, message: String) : IOException(message)

    private val base = "https://photospicker.googleapis.com/v1"

    suspend fun createSession(): Session = call(
        Request.Builder().url("$base/sessions").post("{}".toRequestBody("application/json".toMediaType()))
    ) { parseSession(JSONObject(it)) }

    suspend fun getSession(id: String): Session =
        call(Request.Builder().url("$base/sessions/$id").get()) { parseSession(JSONObject(it)) }

    suspend fun deleteSession(id: String) {
        runCatching { call(Request.Builder().url("$base/sessions/$id").delete()) { } }
    }

    /** All picked items, every page. */
    suspend fun listItems(sessionId: String): List<Item> {
        val out = mutableListOf<Item>()
        var page: String? = null
        do {
            val url = StringBuilder("$base/mediaItems?sessionId=$sessionId&pageSize=100")
            page?.let { url.append("&pageToken=").append(java.net.URLEncoder.encode(it, "UTF-8")) }
            val o = call(Request.Builder().url(url.toString()).get()) { JSONObject(it) }
            val arr = o.optJSONArray("mediaItems")
            if (arr != null) for (i in 0 until arr.length()) {
                val m = arr.getJSONObject(i)
                val f = m.optJSONObject("mediaFile") ?: continue
                out += Item(
                    id = m.optString("id"),
                    baseUrl = f.optString("baseUrl"),
                    mimeType = f.optString("mimeType"),
                    type = m.optString("type"),
                    createTime = m.optString("createTime").ifBlank { null },
                )
            }
            page = o.optString("nextPageToken").ifBlank { null }
        } while (page != null)
        return out
    }

    /** Downloads one photo, sized to fit the screen. The base URL needs the bearer token too. */
    suspend fun download(item: Item, w: Int, h: Int, dest: File) = withContext(Dispatchers.IO) {
        val req = Request.Builder().url("${item.baseUrl}=w$w-h$h")
            .header("Authorization", "Bearer ${token()}").build()
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw HttpError(r.code, "Photo download failed: HTTP ${r.code}")
            dest.parentFile?.mkdirs()
            val tmp = File(dest.path + ".part")
            r.body!!.byteStream().use { inp -> tmp.outputStream().use { inp.copyTo(it) } }
            if (!tmp.renameTo(dest)) throw IOException("Could not save the photo")
        }
    }

    private suspend fun <T> call(b: Request.Builder, parse: (String) -> T): T = withContext(Dispatchers.IO) {
        http.newCall(b.header("Authorization", "Bearer ${token()}").build()).execute().use { r: Response ->
            val body = r.body?.string().orEmpty()
            if (!r.isSuccessful) throw HttpError(r.code, "Picker API HTTP ${r.code}: ${googleError(body)}")
            parse(body)
        }
    }

    private fun parseSession(o: JSONObject): Session {
        val p = o.optJSONObject("pollingConfig")
        return Session(
            id = o.getString("id"),
            pickerUri = o.optString("pickerUri"),
            pollIntervalSec = seconds(p?.optString("pollInterval"), 5.0),
            timeoutSec = seconds(p?.optString("timeoutIn"), 600.0),
            mediaItemsSet = o.optBoolean("mediaItemsSet", false),
        )
    }

    companion object {
        /** Google durations look like "5s" or "1799.5s". */
        fun seconds(s: String?, fallback: Double) = s?.removeSuffix("s")?.toDoubleOrNull() ?: fallback

        /** The error message from a Google JSON error body (it never contains a token). */
        fun googleError(body: String): String = runCatching {
            val o = JSONObject(body)
            o.optJSONObject("error")?.let { e -> "${e.optString("status")} ${e.optString("message")}".trim() }
                ?: listOf(o.optString("error"), o.optString("error_description")).filter { it.isNotBlank() }.joinToString(": ")
        }.getOrDefault("").ifBlank { body.take(200) }
    }
}

