package com.sparky.iptv.data

import org.json.JSONObject

/** Sleep timer lengths, in minutes. */
val SLEEP_CHOICES = listOf(30, 60, 90)

/** Settings → Playback → Live format (2.9). */
val LIVE_FORMAT_CHOICES = listOf("auto", "ts", "m3u8")

/** Settings → Playback → Audio output (3.2). */
val AUDIO_OUTPUT_CHOICES = listOf("auto", "decode")
const val AUDIO_DELAY_MAX = 500

/** All settings, on the device's key-value store (3.0: passed in, so the same code runs on every platform). */
class Prefs(private val sp: KeyValueStore) {

    // The decrypted login, kept in memory: decrypting goes through the Android Keystore, and the
    // login is read for every channel row and guide cell (2.8). Cleared whenever it is set.
    @Volatile private var cachedPlaylist: Playlist? = null
    @Volatile private var playlistLoaded = false

    /** The saved login. Stored encrypted (Android Keystore); an older plain copy is upgraded on first read. */
    var playlist: Playlist?
        get() {
            if (playlistLoaded) return cachedPlaylist
            val enc = sp.getString("playlist_enc", null)
            val raw = if (enc != null) SecretBox.decrypt(enc) else sp.getString("playlist", null)
            if (enc != null && raw == null) AppLog.w("Saved login couldn't be decrypted; enter it again")
            val p = raw?.let { parsePlaylist(it) }
            if (enc == null && p != null) { playlist = p; return p } // upgrade a plain 2.5.1 copy
            cachedPlaylist = p
            playlistLoaded = true
            return p
        }
        set(v) {
            val e = sp.edit()
            if (v == null) {
                e.remove("playlist").remove("playlist_enc")
            } else {
                val json = JSONObject()
                    .put("type", v.type).put("name", v.name).put("url", v.url)
                    .put("user", v.user).put("pass", v.pass).toString()
                val enc = runCatching { SecretBox.encrypt(json) }
                    .onFailure { AppLog.w("Keystore unavailable; login stored unencrypted") }.getOrNull()
                if (enc != null) e.putString("playlist_enc", enc).remove("playlist")
                else e.putString("playlist", json).remove("playlist_enc")
            }
            e.apply()
            cachedPlaylist = v
            playlistLoaded = true
        }

    /** Forgets the cached login, after switching providers swapped the stored keys (3.2). */
    fun invalidate() { playlistLoaded = false; cachedPlaylist = null }

    /** The raw store, for [Providers] (3.2). */
    val store: KeyValueStore get() = sp

    /** Backup server addresses for this provider, tried in order when the main one can't be found (3.2). */
    var serverAlts: List<String>
        get() = runCatching {
            val a = org.json.JSONArray(sp.getString("server_alts", "[]"))
            List(a.length()) { a.getString(it) }.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
        set(v) = sp.edit().putString("server_alts", org.json.JSONArray(v.filter { it.isNotBlank() }.take(2)).toString()).apply()

    /** Settings → Playback → Audio output (3.2): "auto" (passthrough when the receiver supports it) or "decode". */
    var audioOutput: String
        get() = sp.getString("audio_output", "auto")?.takeIf { it in AUDIO_OUTPUT_CHOICES } ?: "auto"
        set(v) = sp.edit().putString("audio_output", v).apply()

    /** Audio delay in ms (3.2), −500…+500 in steps of 50; positive plays the sound later. Per device. */
    var audioDelayMs: Int
        get() = sp.getInt("audio_delay_ms", 0).coerceIn(-AUDIO_DELAY_MAX, AUDIO_DELAY_MAX)
        set(v) = sp.edit().putInt("audio_delay_ms", v.coerceIn(-AUDIO_DELAY_MAX, AUDIO_DELAY_MAX)).apply()

    /** Picture-in-picture when Home is pressed during full-screen playback (3.2; Android). */
    var pipOnHome: Boolean
        get() = sp.getBoolean("pip_on_home", true)
        set(v) = sp.edit().putBoolean("pip_on_home", v).apply()

    /** Source provider id offered once this provider's library is loaded (3.2). */
    var carryOffer: String?
        get() = sp.getString("carry_offer", null)
        set(v) = sp.edit().apply { if (v == null) remove("carry_offer") else putString("carry_offer", v) }.apply()

    /** True for an Xtream login (cheap: uses the cached login). */
    val isXtream: Boolean get() = playlist?.type == "xtream"

    private fun parsePlaylist(raw: String): Playlist? = runCatching {
        val o = JSONObject(raw)
        Playlist(
            type = o.getString("type"),
            name = o.optString("name", "Home"),
            url = o.getString("url"),
            user = o.optString("user", ""),
            pass = o.optString("pass", ""),
        )
    }.getOrNull()

    /** The live format the provider reports at login ("m3u8" or "ts"). */
    var liveFormat: String
        get() = sp.getString("live_format", "m3u8") ?: "m3u8"
        set(v) = sp.edit().putString("live_format", v).apply()

    /** Settings → Playback → Live format (2.9): "auto" (the provider's format), "ts" or "m3u8". */
    var liveFormatChoice: String
        get() = sp.getString("live_format_choice", "auto")?.takeIf { it in LIVE_FORMAT_CHOICES } ?: "auto"
        set(v) = sp.edit().putString("live_format_choice", v).apply()

    /** The format live links use: the chosen one, or the provider's when Automatic. */
    val effectiveLiveFormat: String
        get() = liveFormatChoice.takeIf { it != "auto" } ?: liveFormat

    /** Longest pause that resumed on a channel without catch-up, in seconds (2.9; 0 = none yet). */
    var pauseNoCatchupMax: Int
        get() = sp.getInt("pause_nocatchup_max", 0)
        set(v) = sp.edit().putInt("pause_nocatchup_max", v).apply()

    var account: AccountInfo?
        get() = sp.getString("account", null)?.let { raw ->
            runCatching {
                val o = JSONObject(raw)
                AccountInfo(
                    status = o.optString("status").ifBlank { null },
                    expires = o.optLong("expires", 0L).takeIf { it > 0 },
                    maxConnections = o.optString("max").ifBlank { null },
                    liveFormat = o.optString("format", "m3u8"),
                    timezone = o.optString("tz").ifBlank { null },
                    offsetMin = if (o.has("off")) o.optInt("off") else null,
                )
            }.getOrNull()
        }
        set(v) {
            if (v == null) { sp.edit().remove("account").apply(); return }
            sp.edit().putString(
                "account",
                JSONObject().put("status", v.status ?: "").put("expires", v.expires ?: 0L)
                    .put("max", v.maxConnections ?: "").put("format", v.liveFormat)
                    .put("tz", v.timezone ?: "")
                    .apply { v.offsetMin?.let { put("off", it) } }
                    .toString()
            ).apply()
        }

    fun favorites(): Set<String> = sp.getStringSet("favorites", emptySet())?.toSet() ?: emptySet()
    fun saveFavorites(s: Set<String>) = sp.edit().putStringSet("favorites", HashSet(s)).apply()

    /** Your order of favorites (all types); null until 2.7 first sets it. */
    fun favOrder(): List<String>? = Favs.orderFromJson(sp.getString("fav_order", null))
    fun saveFavOrder(order: List<String>) = sp.edit().putString("fav_order", Favs.orderToJson(order)).apply()

    fun favFolders(): List<FavFolder> = Favs.foldersFromJson(sp.getString("fav_folders", null))
    fun saveFavFolders(f: List<FavFolder>) = sp.edit().putString("fav_folders", Favs.foldersToJson(f).toString()).apply()

    /** Region headings closed in the group lists (all open by default). */
    fun regionsClosed(): Set<String> = sp.getStringSet("regions_closed", emptySet())?.toSet() ?: emptySet()
    fun saveRegionsClosed(s: Set<String>) = sp.edit().putStringSet("regions_closed", HashSet(s)).apply()

    /** Favorite names from a restored backup, used to find channels the provider renumbered. */
    var restorePending: String?
        get() = sp.getString("restore_pending", null)
        set(v) = sp.edit().apply { if (v == null) remove("restore_pending") else putString("restore_pending", v) }.apply()

    /** Raw access for backup and restore (see Backup). */
    internal fun all(): Map<String, *> = sp.all()
    internal fun edit(): KeyValueStore.Editor = sp.edit()

    fun progress(key: String): Progress? {
        val parts = sp.getString("pos:$key", null)?.split(",") ?: return null
        if (parts.size != 3) return null
        return runCatching { Progress(key, parts[0].toLong(), parts[1].toLong(), parts[2].toLong()) }.getOrNull()
    }

    fun saveProgress(key: String, pos: Long, dur: Long) {
        sp.edit().putString("pos:$key", "$pos,$dur,${System.currentTimeMillis()}").apply()
    }

    fun clearProgress(key: String) = sp.edit().remove("pos:$key").apply()

    fun allProgress(prefix: String): List<Progress> =
        sp.all().keys.filter { it.startsWith("pos:$prefix") }.mapNotNull { progress(it.removePrefix("pos:")) }

    fun clearAllProgress() {
        val e = sp.edit()
        // Watch history, plus remembered audio / subtitle choices.
        sp.all().keys.filter { it.startsWith("pos:") || it.startsWith("slast:") || it.startsWith("trk:") }.forEach { e.remove(it) }
        e.remove("trk_order").remove("vod_audio_lang").remove("vod_text_lang")
        e.apply()
    }

    // ---- regions ----
    fun myRegions(): Set<String> = sp.getStringSet("my_regions", emptySet())?.toSet() ?: emptySet()
    fun saveMyRegions(s: Set<String>) = sp.edit().putStringSet("my_regions", HashSet(s)).apply()

    var regionsPrompted: Boolean
        get() = sp.getBoolean("regions_prompted", false)
        set(v) = sp.edit().putBoolean("regions_prompted", v).apply()

    // ---- recently watched (newest first, up to 12) ----
    fun recents(): List<RecentItem> = runCatching {
        val arr = org.json.JSONArray(sp.getString("recents", "[]"))
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            RecentItem(o.optString("t"), o.optString("id"), o.optLong("ts"))
        }
    }.getOrDefault(emptyList())

    fun saveRecents(list: List<RecentItem>) {
        val arr = org.json.JSONArray()
        list.forEach { arr.put(JSONObject().put("t", it.type).put("id", it.id).put("ts", it.ts)) }
        sp.edit().putString("recents", arr.toString()).apply()
    }

    // ---- tile or list view, per list ----
    fun tileView(key: String, default: Boolean): Boolean = sp.getBoolean("tiles:$key", default)
    fun setTileView(key: String, on: Boolean) = sp.edit().putBoolean("tiles:$key", on).apply()

    /** Set once the playlist has been downloaded by a version that records catch-up info. */
    var catchupScanned: Boolean
        get() = sp.getBoolean("catchup_scanned", false)
        set(v) = sp.edit().putBoolean("catchup_scanned", v).apply()

    // ---- audio / subtitle choice per channel ("audioLang|textLang", text "off" = subtitles off) ----
    fun trackChoice(key: String): Pair<String?, String?> {
        val raw = sp.getString("trk:$key", null) ?: return null to null
        val parts = raw.split("|")
        return parts.getOrNull(0)?.ifBlank { null } to parts.getOrNull(1)?.ifBlank { null }
    }

    /** Saves a channel's choice. Only the 200 most recently changed channels are kept. */
    fun saveTrackChoice(key: String, audio: String?, text: String?) {
        val order = trackOrder().filter { it != key }.toMutableList()
        order.add(0, key)
        val e = sp.edit()
        while (order.size > MAX_TRACK_CHOICES) e.remove("trk:" + order.removeAt(order.lastIndex))
        e.putString("trk:$key", "${audio ?: ""}|${text ?: ""}")
        e.putString("trk_order", org.json.JSONArray(order).toString())
        e.apply()
    }

    private fun trackOrder(): List<String> = runCatching {
        // Choices saved before the cap existed are picked up the first time.
        val raw = sp.getString("trk_order", null)
            ?: return sp.all().keys.filter { it.startsWith("trk:") }.map { it.removePrefix("trk:") }
        val arr = org.json.JSONArray(raw)
        List(arr.length()) { arr.getString(it) }
    }.getOrDefault(emptyList())

    /** Which catch-up link format works with this provider ("path" or "php"); null until tested. */
    var catchupFormat: String?
        get() = sp.getString("catchup_format", null)
        set(v) = sp.edit().putString("catchup_format", v).apply()

    /** Subtitle look ("size,color,background,edge,position"); see SubStyle. */
    var subStyle: String?
        get() = sp.getString("sub_style", null)
        set(v) = sp.edit().putString("sub_style", v).apply()

    // ---- one general audio / subtitle setting for all movies and episodes ----
    fun vodTrackChoice(): Pair<String?, String?> =
        sp.getString("vod_audio_lang", null)?.ifBlank { null } to sp.getString("vod_text_lang", null)?.ifBlank { null }

    fun saveVodTrackChoice(audio: String?, text: String?) {
        val e = sp.edit()
        if (audio != null) e.putString("vod_audio_lang", audio)
        if (text != null) e.putString("vod_text_lang", text)
        e.apply()
    }

    // ---- daily refresh ----
    var lastRefresh: Long
        get() = sp.getLong("last_refresh", 0L)
        set(v) = sp.edit().putLong("last_refresh", v).apply()

    var lastChannel: String?
        get() = sp.getString("last_channel", null)
        set(v) = sp.edit().putString("last_channel", v).apply()

    /** Sleep timer length offered first, in minutes: 30, 60 or 90 (default 90). */
    var sleepDefault: Int
        get() = sp.getInt("sleep_default", 90).takeIf { it in SLEEP_CHOICES } ?: 90
        set(v) = sp.edit().putInt("sleep_default", v).apply()

    fun seriesLastEpisode(seriesId: String): String? = sp.getString("slast:$seriesId", null)
    fun setSeriesLastEpisode(seriesId: String, episodeId: String) =
        sp.edit().putString("slast:$seriesId", episodeId).apply()

    companion object {
        const val MAX_TRACK_CHOICES = 200
    }
}
