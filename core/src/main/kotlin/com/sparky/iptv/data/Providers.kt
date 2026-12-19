package com.sparky.iptv.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** One saved provider (3.2). The login itself is in the provider's own keys, encrypted as before. */
data class ProviderEntry(val id: String, val name: String, val host: String = "")

/**
 * Several providers side by side (3.2). The active provider's data lives in the usual keys and
 * files, so every screen, Backup and the Repository work as before. Switching **archives** the
 * active provider (its keys into one `prov_data:<id>` JSON value, its saved lists into
 * `filesDir/prov_<id>/`) and **activates** the other (the reverse).
 */
object Providers {
    const val MAX = 5
    private const val LIST = "providers"
    private const val ACTIVE = "provider_active"
    private const val DATA = "prov_data:"

    /** Keys that belong to one provider. Everything else (subtitle style, audio, sleep timer…) is shared. */
    val PER_PROVIDER_KEYS = setOf(
        "playlist_enc", "playlist", "account", "catchup_format", "live_format", "live_format_choice",
        "pause_nocatchup_max", "favorites", "recents", "my_regions", "regions_prompted", "trk_order",
        "last_refresh", "catchup_scanned", "last_channel", "fav_order", "fav_folders", "regions_closed",
        "restore_pending", "server_alts", "carry_offer",
    )
    val PER_PROVIDER_PREFIXES = listOf("pos:", "slast:", "trk:", "tiles:")

    fun isPerProvider(key: String) = key in PER_PROVIDER_KEYS || PER_PROVIDER_PREFIXES.any { key.startsWith(it) }

    private fun isFile(f: File) = f.isFile && (f.name.startsWith("snap_") || f.name.startsWith("cache_"))

    // ---------- the list ----------
    fun list(sp: KeyValueStore): List<ProviderEntry> = runCatching {
        val arr = JSONArray(sp.getString(LIST, "[]"))
        (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            ProviderEntry(o.optString("id"), o.optString("name"), o.optString("host")).takeIf { it.id.isNotEmpty() }
        }
    }.getOrDefault(emptyList())

    fun save(sp: KeyValueStore, list: List<ProviderEntry>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("id", it.id).put("name", it.name).put("host", it.host)) }
        sp.edit().putString(LIST, arr.toString()).apply()
    }

    fun activeId(sp: KeyValueStore): String? = sp.getString(ACTIVE, null)
    fun active(sp: KeyValueStore): ProviderEntry? = activeId(sp)?.let { id -> list(sp).firstOrNull { it.id == id } }

    fun newId(list: List<ProviderEntry>): String {
        var n = list.size + 1
        while (list.any { it.id == "p$n" }) n++
        return "p$n"
    }

    fun hostOf(url: String): String =
        runCatching { java.net.URI(XtreamClient.normalizeBase(url)).host }.getOrNull().orEmpty()

    /**
     * First start of 3.2 with a login and no provider list: today's login and everything saved with it
     * become provider 1, named after the login's name. Nothing moves. Returns true if it ran.
     */
    fun migrate(prefs: Prefs, sp: KeyValueStore): Boolean {
        if (sp.contains(LIST)) return false
        val p = prefs.playlist ?: return false
        val name = p.name.takeIf { it.isNotBlank() && it != "Home" } ?: hostOf(p.url).ifEmpty { "Provider 1" }
        save(sp, listOf(ProviderEntry("p1", name, hostOf(p.url))))
        sp.edit().putString(ACTIVE, "p1").apply()
        AppLog.i("Providers: your login and its data are now provider 1 ($name)")
        return true
    }

    fun rename(sp: KeyValueStore, id: String, name: String) =
        save(sp, list(sp).map { if (it.id == id) it.copy(name = name.trim()) else it })

    fun setHost(sp: KeyValueStore, id: String, host: String) =
        save(sp, list(sp).map { if (it.id == id) it.copy(host = host) else it })

    // ---------- archive / activate ----------
    /**
     * Moves the active provider's keys into `prov_data:<id>` and its files into `prov_<id>/`, leaving
     * the usual keys empty. [favNames] (favorite key → name and guide id) is kept with them for copying
     * favorites to another provider later.
     */
    fun archiveActive(sp: KeyValueStore, filesDir: File, favNames: Map<String, FavName>) {
        val id = activeId(sp) ?: return
        val all = sp.all()
        val data = JSONObject()
        val e = sp.edit()
        for ((k, v) in all) {
            if (!isPerProvider(k) || v == null) continue
            data.put(k, encode(v))
            e.remove(k)
        }
        data.put("fav_names", FavName.toJson(favNames))
        e.putString(DATA + id, data.toString())
        e.remove(ACTIVE)
        e.commit()
        val dir = File(filesDir, "prov_$id").apply { mkdirs() }
        dir.listFiles()?.forEach { if (isFile(it)) it.delete() }
        filesDir.listFiles()?.filter { isFile(it) }?.forEach { f ->
            if (!f.renameTo(File(dir, f.name))) f.delete()
        }
    }

    /** Makes [id] the active provider: its keys back into the usual places, its files back into filesDir. */
    fun activate(sp: KeyValueStore, filesDir: File, id: String) {
        val raw = sp.getString(DATA + id, null)
        val e = sp.edit()
        // Anything left in the usual keys (there shouldn't be) would mix providers: clear it first.
        sp.all().keys.filter { isPerProvider(it) }.forEach { e.remove(it) }
        if (raw != null) {
            val o = runCatching { JSONObject(raw) }.getOrNull() ?: JSONObject()
            for (k in o.keys()) {
                if (k == "fav_names" || !isPerProvider(k)) continue
                decode(e, k, o.optJSONObject(k) ?: continue)
            }
        }
        e.remove(DATA + id)
        e.putString(ACTIVE, id)
        e.commit()
        filesDir.listFiles()?.filter { isFile(it) }?.forEach { it.delete() }
        val dir = File(filesDir, "prov_$id")
        dir.listFiles()?.filter { isFile(it) }?.forEach { f ->
            if (!f.renameTo(File(filesDir, f.name))) f.delete()
        }
        dir.delete()
    }

    /** Sets [id] active with nothing saved yet (a provider being added). */
    fun startEmpty(sp: KeyValueStore, id: String) {
        val e = sp.edit()
        sp.all().keys.filter { isPerProvider(it) }.forEach { e.remove(it) }
        e.putString(ACTIVE, id)
        e.commit()
    }

    /** Deletes an inactive provider's saved data and files. */
    fun removeArchived(sp: KeyValueStore, filesDir: File, id: String) {
        sp.edit().remove(DATA + id).apply()
        File(filesDir, "prov_$id").deleteRecursively()
        save(sp, list(sp).filter { it.id != id })
    }

    // ---------- reading an archived provider (copying favorites) ----------
    class Archived(
        val favorites: Set<String>,
        val order: List<String>,
        val folders: List<FavFolder>,
        val names: Map<String, FavName>,
        /** Movie resume points: "movie:id" → "pos,dur,ts". */
        val moviePos: Map<String, String>,
    )

    fun archived(sp: KeyValueStore, id: String): Archived? {
        val o = sp.getString(DATA + id, null)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return null
        fun str(k: String) = o.optJSONObject(k)?.optString("v")
        val favs = o.optJSONObject("favorites")?.optJSONArray("v")?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } ?: emptySet()
        val pos = HashMap<String, String>()
        for (k in o.keys()) if (k.startsWith("pos:movie:")) o.optJSONObject(k)?.optString("v")?.let { pos[k.removePrefix("pos:")] = it }
        return Archived(
            favs,
            Favs.orderFromJson(str("fav_order")) ?: favs.toList(),
            Favs.foldersFromJson(str("fav_folders")),
            FavName.fromJson(o.optJSONObject("fav_names")),
            pos,
        )
    }

    // ---------- typed values ----------
    private fun encode(v: Any): JSONObject = when (v) {
        is String -> JSONObject().put("t", "s").put("v", v)
        is Int -> JSONObject().put("t", "i").put("v", v)
        is Long -> JSONObject().put("t", "l").put("v", v)
        is Boolean -> JSONObject().put("t", "b").put("v", v)
        is Set<*> -> JSONObject().put("t", "set").put("v", JSONArray(v.map { it.toString() }))
        else -> JSONObject().put("t", "s").put("v", v.toString())
    }

    private fun decode(e: KeyValueStore.Editor, k: String, o: JSONObject) {
        when (o.optString("t")) {
            "i" -> e.putInt(k, o.optInt("v"))
            "l" -> e.putLong(k, o.optLong("v"))
            "b" -> e.putBoolean(k, o.optBoolean("v"))
            "set" -> o.optJSONArray("v")?.let { a -> e.putStringSet(k, (0 until a.length()).map { a.getString(it) }.toSet()) }
            else -> e.putString(k, o.optString("v"))
        }
    }
}

/** A favorite's name and guide id, kept with an archived provider for matching (3.2). */
data class FavName(val name: String, val epg: String? = null) {
    companion object {
        fun toJson(m: Map<String, FavName>): JSONObject {
            val o = JSONObject()
            m.forEach { (k, v) -> o.put(k, JSONObject().put("n", v.name).apply { v.epg?.let { put("e", it) } }) }
            return o
        }

        fun fromJson(o: JSONObject?): Map<String, FavName> {
            o ?: return emptyMap()
            val out = HashMap<String, FavName>()
            for (k in o.keys()) {
                val v = o.optJSONObject(k) ?: continue
                out[k] = FavName(v.optString("n"), v.optString("e").ifBlank { null })
            }
            return out
        }
    }
}
