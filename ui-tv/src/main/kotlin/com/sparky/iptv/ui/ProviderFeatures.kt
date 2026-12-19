package com.sparky.iptv.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.sparky.iptv.data.AccountInfo
import com.sparky.iptv.data.AppLog
import com.sparky.iptv.data.FavFolder
import com.sparky.iptv.data.FavMatch
import com.sparky.iptv.data.FavName
import com.sparky.iptv.data.Favs
import com.sparky.iptv.data.Library
import com.sparky.iptv.data.Playlist
import com.sparky.iptv.data.ProviderEntry
import com.sparky.iptv.data.Providers
import com.sparky.iptv.data.StreamUrls
import com.sparky.iptv.data.XtreamClient
import com.sparky.iptv.player.PlayerHolder
import com.sparky.iptv.ui.platform.Platform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Saved providers (3.2): add, switch, rename, remove, backup server addresses, and copying
 * favorites from one provider to another. Storage is in [Providers]; state changes go through the ViewModel.
 */
class ProviderFeatures(private val vm: AppViewModel) {
    private val sp get() = vm.prefs.store
    private val filesDir get() = Platform.app.filesDir

    var list by mutableStateOf(Providers.list(sp))
        private set
    var activeId by mutableStateOf(Providers.activeId(sp))
        private set

    /** True while the Setup screen is adding a provider (not changing the current login). */
    var adding by mutableStateOf(false)

    val active: ProviderEntry? get() = list.firstOrNull { it.id == activeId }
    fun others(): List<ProviderEntry> = list.filter { it.id != activeId }

    private fun reread() {
        list = Providers.list(sp)
        activeId = Providers.activeId(sp)
    }

    /** First start of 3.2, or the first login on a fresh install: the login becomes provider 1. */
    fun ensureMigrated() {
        if (Providers.migrate(vm.prefs, sp)) reread()
    }

    /** Favorite key → name and guide id, from the loaded library, kept for copying favorites later. */
    private fun favNames(): Map<String, FavName> {
        val out = HashMap<String, FavName>()
        for (k in vm.favorites) {
            val ch = vm.channelForKey(k)
            val mv = if (ch == null) vm.movieForKey(k) else null
            val sr = if (ch == null && mv == null) vm.seriesForKey(k) else null
            when {
                ch != null -> out[k] = FavName(ch.name, ch.epgId)
                mv != null -> out[k] = FavName(mv.name)
                sr != null -> out[k] = FavName(sr.name + (sr.year?.let { y -> " ($y)" } ?: ""))
            }
        }
        // A favorite missing from today's library keeps the name it had last time.
        activeId?.let { id -> Providers.archived(sp, id) }?.names?.forEach { (k, v) -> if (k in vm.favorites) out.putIfAbsent(k, v) }
        return out
    }

    private fun stopEverything() {
        vm.cancelLoads()
        vm.liveHandoff = false
        PlayerHolder.release()
    }

    /** After the stored keys were swapped: forget everything in memory and load the new provider. */
    private fun reloadAll() {
        vm.prefs.invalidate()
        reread()
        vm.prefs.playlist?.let { StreamUrls.set(it, vm.prefs.effectiveLiveFormat) }
        vm.repo.applyCatchupSettings()
        vm.clearEpg()
        vm.setLib(Library.EMPTY)
        vm.reloadFromPrefs()
        vm.liveGroup = if (vm.favorites.any { it.startsWith("live:") }) GROUP_FAV else GROUP_ALL
        vm.movieCat = CAT_RECENT
        vm.seriesCat = CAT_ALL
        vm.section = Section.HOME
        vm.resetTo(Screen.Loading)
        vm.load()
    }

    fun switchTo(id: String) {
        if (id == activeId) return
        val target = list.firstOrNull { it.id == id } ?: return
        val from = active?.name
        stopEverything()
        Providers.archiveActive(sp, filesDir, favNames())
        Providers.activate(sp, filesDir, id)
        AppLog.i("Providers: switched from ${from ?: "none"} to ${target.name}")
        vm.toast = "Switching to ${target.name}…"
        reloadAll()
    }

    /** Opens the Setup screen to add a provider. */
    fun startAdd() {
        if (list.size >= Providers.MAX) {
            vm.toast = "You have ${Providers.MAX} providers saved. Remove one first."
            return
        }
        adding = true
        vm.push(Screen.Setup)
    }

    /** A new provider's login worked: save the current one away and start the new one empty. */
    fun commitAdd(p: Playlist, acct: AccountInfo) {
        adding = false
        stopEverything()
        val old = activeId
        val oldHadFavs = vm.favorites.isNotEmpty()
        if (old != null) Providers.archiveActive(sp, filesDir, favNames())
        val cur = Providers.list(sp)
        val id = Providers.newId(cur)
        val name = uniqueName(p.name.takeIf { it.isNotBlank() && it != "Home" } ?: Providers.hostOf(p.url).ifEmpty { "Provider ${cur.size + 1}" }, cur)
        Providers.save(sp, cur + ProviderEntry(id, name, Providers.hostOf(p.url)))
        Providers.startEmpty(sp, id)
        vm.prefs.invalidate()
        vm.prefs.playlist = p.copy(name = name)
        vm.prefs.account = acct
        vm.prefs.liveFormat = acct.liveFormat
        if (old != null && oldHadFavs) vm.prefs.carryOffer = old
        AppLog.i("Providers: added $name (${cur.size + 1} saved)")
        reloadAll()
    }

    private fun uniqueName(base: String, cur: List<ProviderEntry>): String {
        if (cur.none { it.name.equals(base, true) }) return base
        var n = 2
        while (cur.any { it.name.equals("$base $n", true) }) n++
        return "$base $n"
    }

    /** Change login on the current provider: keep its data, update its name and server. */
    fun updateActive(p: Playlist) {
        ensureMigrated()
        val id = activeId ?: return
        Providers.save(sp, Providers.list(sp).map { if (it.id == id) it.copy(name = p.name.takeIf { n -> n.isNotBlank() && n != "Home" } ?: it.name, host = Providers.hostOf(p.url)) else it })
        reread()
    }

    /** Returns an error message, or null when renamed. */
    fun rename(id: String, name: String): String? {
        val n = name.trim()
        if (n.isEmpty()) return "Enter a name"
        if (n.length > 30) return "Use 30 characters or fewer"
        if (list.any { it.id != id && it.name.equals(n, true) }) return "Another provider already has that name"
        Providers.rename(sp, id, n)
        if (id == activeId) vm.prefs.playlist?.let { vm.prefs.playlist = it.copy(name = n) }
        reread()
        vm.toast = "Renamed to $n"
        return null
    }

    fun remove(id: String) {
        if (id == activeId) { vm.toast = "Switch to another provider before removing this one"; return }
        val name = list.firstOrNull { it.id == id }?.name ?: return
        Providers.removeArchived(sp, filesDir, id)
        reread()
        AppLog.i("Providers: removed $name")
        vm.toast = "Removed $name"
    }

    // ---------- server addresses ----------
    private var lastFailover = 0L

    /** Main address and backups of the current provider. */
    fun servers(): List<String> = listOfNotNull(vm.prefs.playlist?.url) + vm.prefs.serverAlts

    /** Saves the addresses from the phone page. Returns an error message or null. */
    fun saveServers(main: String, alts: List<String>): String? {
        val p = vm.prefs.playlist ?: return "No login on this TV."
        val m = main.trim()
        if (m.isEmpty()) return "Enter the server address."
        val all = (listOf(m) + alts.map { it.trim() }).filter { it.isNotEmpty() }
        if (all.any { !it.startsWith("http://") && !it.startsWith("https://") && it.contains("://") }) return "Addresses start with http:// or https://"
        val changed = XtreamClient.normalizeBase(m) != XtreamClient.normalizeBase(p.url)
        val np = p.copy(url = m)
        vm.prefs.playlist = np
        vm.prefs.serverAlts = all.drop(1).distinct().filter { XtreamClient.normalizeBase(it) != XtreamClient.normalizeBase(m) }
        StreamUrls.set(np, vm.prefs.effectiveLiveFormat)
        activeId?.let { Providers.setHost(sp, it, Providers.hostOf(m)) }
        reread()
        lastFailover = 0L
        AppLog.i("Server addresses saved: main ${Providers.hostOf(m)}, ${vm.prefs.serverAlts.size} backup${if (vm.prefs.serverAlts.size == 1) "" else "s"}")
        vm.viewModelScope.launch {
            vm.toast = "Server addresses saved"
            if (changed && (vm.library.isEmpty || vm.loadError != null)) { vm.resetTo(Screen.Loading); vm.load() }
        }
        return null
    }

    fun canFailover(): Boolean =
        vm.prefs.isXtream && vm.prefs.serverAlts.isNotEmpty() && System.currentTimeMillis() - lastFailover > 60_000

    /**
     * The main address can't be found: tries each backup with a login check. The first that answers
     * becomes the main address (the old one moves to the end of the backups). True if one worked.
     */
    suspend fun tryBackupServer(): Boolean {
        if (!canFailover()) return false
        lastFailover = System.currentTimeMillis()
        val p = vm.prefs.playlist ?: return false
        val alts = vm.prefs.serverAlts
        for ((i, alt) in alts.withIndex()) {
            val np = p.copy(url = alt)
            val ok = withContext(Dispatchers.IO) { runCatching { vm.repo.validate(np) } }
            if (ok.isSuccess) {
                vm.prefs.playlist = np
                vm.prefs.serverAlts = alts.filter { it != alt } + p.url
                StreamUrls.set(np, vm.prefs.effectiveLiveFormat)
                activeId?.let { Providers.setHost(sp, it, Providers.hostOf(alt)) }
                reread()
                AppLog.i("Server: main address not found; using backup ${i + 1} (${Providers.hostOf(alt)})")
                vm.toast = "Using your backup server address"
                return true
            }
            AppLog.w("Server: backup ${i + 1} (${Providers.hostOf(alt)}) didn't answer: ${ok.exceptionOrNull()?.message}")
        }
        return false
    }

    /** For the player: tries the backups, then calls [then] on the main thread with the result. */
    fun failover(then: (Boolean) -> Unit) {
        vm.viewModelScope.launch { then(tryBackupServer()) }
    }

    // ---------- copying favorites (3.2) ----------
    class CarryState(
        val sourceId: String,
        val sourceName: String,
        val total: Int,
        val found: List<FavMatch.Found>,
        val folders: List<FavFolder>,
        val order: List<String>,
        val moviePos: Map<String, String>,
    ) {
        val exact get() = found.count { it.how == FavMatch.How.GUIDE_ID || it.how == FavMatch.How.NAME }
        val suggested get() = found.count { it.how == FavMatch.How.SUGGESTED }
        val notFound get() = found.count { it.how == FavMatch.How.NOT_FOUND }
        /** Rows to review: suggestions first, then not found. */
        val review get() = found.filter { it.how == FavMatch.How.SUGGESTED } + found.filter { it.how == FavMatch.How.NOT_FOUND }
    }

    var carry by mutableStateOf<CarryState?>(null)
        private set
    var carryBusy by mutableStateOf(false)
        private set
    /** Review choices: source key → target key, or null to skip. */
    val choices = mutableStateMapOf<String, String?>()

    /** Called when a library finishes loading: offer to copy favorites to a newly added provider once. */
    fun onLibraryComplete() {
        val src = vm.prefs.carryOffer ?: return
        vm.prefs.carryOffer = null
        if (list.none { it.id == src } || vm.library.isEmpty) return
        // After the first load, Loading is replaced by Home just after this call: open it once that's done.
        vm.viewModelScope.launch {
            kotlinx.coroutines.delay(400)
            if (vm.current != Screen.Loading && vm.current != Screen.Setup) vm.push(Screen.CarryOver(src))
        }
    }

    fun prepareCarry(sourceId: String) {
        val src = list.firstOrNull { it.id == sourceId } ?: return
        val a = Providers.archived(sp, sourceId) ?: run { carry = null; return }
        carryBusy = true
        val lib = vm.library
        vm.viewModelScope.launch {
            val st = withContext(Dispatchers.Default) {
                val keys = a.order.filter { it in a.favorites } + a.favorites.filter { it !in a.order }
                fun srcItems(prefix: String) = keys.filter { it.startsWith(prefix) }.map { k ->
                    val n = a.names[k]
                    FavMatch.Item(k, n?.name ?: "", n?.epg)
                }
                val live = FavMatch.match(srcItems("live:"), lib.channels.asSequence().filter { !it.divider }
                    .map { FavMatch.Item(it.favKey, it.name, it.epgId, FavMatch.region(it.name)) }.toList())
                val movies = FavMatch.match(srcItems("movie:"), lib.movies.map { FavMatch.Item(it.favKey, it.name) })
                val series = FavMatch.match(srcItems("series:"), lib.series.map { FavMatch.Item(it.favKey, it.name + (it.year?.let { y -> " ($y)" } ?: "")) })
                CarryState(sourceId, src.name, keys.size, live + movies + series, a.folders, keys, a.moviePos)
            }
            choices.clear()
            st.found.forEach { choices[it.source] = it.target }
            carry = st
            carryBusy = false
            AppLog.i("Copy favorites from ${src.name}: ${st.exact} matched, ${st.suggested} suggestions, ${st.notFound} not found (of ${st.total})")
        }
    }

    /** OK on a review row: the next option, then Skip, then round again. */
    fun cycleChoice(f: FavMatch.Found) {
        val opts = f.options.map { it.key }.ifEmpty { listOfNotNull(f.target) }
        val cur = choices[f.source]
        val i = if (cur == null) -1 else opts.indexOf(cur)
        choices[f.source] = if (i + 1 < opts.size) opts[i + 1] else null
    }

    fun applyCarry(replace: Boolean) {
        val st = carry ?: return
        val map = LinkedHashMap<String, String>()
        st.order.forEach { k -> choices[k]?.let { if (it !in map.values) map[k] = it } }
        val baseFavs = if (replace) emptySet() else vm.favorites
        val newFavs = baseFavs + map.values
        val order = (if (replace) emptyList() else vm.favOrder) + st.order.mapNotNull { map[it] }
        var folders = if (replace) emptyList() else vm.folders
        for (f in st.folders) {
            val keys = f.keys.mapNotNull { map[it] }
            val existing = folders.firstOrNull { it.name.equals(f.name, true) }
            folders = if (existing != null) folders.map { if (it.id == existing.id) it.copy(keys = (it.keys + keys).distinct()) else it }
            else folders + FavFolder(Favs.newId(folders), f.name, keys)
        }
        vm.saveFavs(newFavs, order.distinct(), folders)
        // Movie resume points move with their favorites (episodes can't be matched without each series' details).
        val e = sp.edit()
        var moved = 0
        map.forEach { (s, t) ->
            if (s.startsWith("movie:")) st.moviePos[s]?.let { v -> if (vm.prefs.progress(t) == null) { e.putString("pos:$t", v); moved++ } }
        }
        e.apply()
        AppLog.i("Copied ${map.size} of ${st.total} favorites from ${st.sourceName} (${if (replace) "replace" else "add"}), $moved resume points")
        vm.toast = "Copied ${map.size} favorites from ${st.sourceName}"
        carry = null
        vm.reloadFromPrefs()
    }

    fun closeCarry() { carry = null; choices.clear() }
}
