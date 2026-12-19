package com.sparky.iptv.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sparky.iptv.data.FavMatch
import com.sparky.iptv.data.ProviderEntry
import com.sparky.iptv.data.Providers
import com.sparky.iptv.ui.AppViewModel
import com.sparky.iptv.ui.Screen
import com.sparky.iptv.ui.components.AKey
import com.sparky.iptv.ui.components.C
import com.sparky.iptv.ui.components.FocusItem
import com.sparky.iptv.ui.components.Label
import com.sparky.iptv.ui.components.T
import com.sparky.iptv.ui.components.u
import com.sparky.iptv.ui.platform.BackHandler
import com.sparky.iptv.ui.platform.tv
import kotlinx.coroutines.delay

// ---------------------------------------------------------------------------------------------
// Settings → Account → Providers (3.2)
// ---------------------------------------------------------------------------------------------

@Composable
fun ProvidersScreen(vm: AppViewModel) {
    val pf = vm.providers
    var menuFor by remember { mutableStateOf<ProviderEntry?>(null) }
    var renaming by remember { mutableStateOf<ProviderEntry?>(null) }
    BackHandler { vm.pop() }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(150); runCatching { first.requestFocus() } }

    Row(Modifier.fillMaxSize().background(C.Bg).padding(horizontal = 112.u, vertical = 64.u), horizontalArrangement = Arrangement.spacedBy(64.u)) {
        Column(Modifier.width(620.u), verticalArrangement = Arrangement.spacedBy(10.u)) {
            T("Providers", size = 40, weight = FontWeight.Bold)
            T("Each provider keeps its own favorites, folders, watch history and channel list. OK switches; hold OK for more.",
                size = 16, color = C.Muted, maxLines = 3, lineHeight = 1.5f, modifier = Modifier.padding(bottom = 14.u))
            pf.list.forEachIndexed { i, p ->
                val active = p.id == pf.activeId
                FocusItem(
                    onClick = { if (active) menuFor = p else pf.switchTo(p.id) },
                    onLongClick = { menuFor = p },
                    container = C.Panel,
                    modifier = (if (i == 0) Modifier.focusRequester(first) else Modifier).fillMaxWidth().height(68.u),
                ) { f ->
                    Row(Modifier.fillMaxSize().padding(horizontal = 20.u), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            T(p.name, size = 18, weight = FontWeight.SemiBold, color = if (f) C.OnFocus else C.Text)
                            if (p.host.isNotEmpty()) T(p.host, size = 13, color = if (f) C.OnFocusMuted else C.Dim)
                        }
                        T(if (active) "Watching now" else "Switch", size = 14, weight = FontWeight.SemiBold,
                            color = if (f) C.OnFocus else if (active) C.Ok else C.Dim)
                    }
                }
            }
            Spacer(Modifier.height(6.u))
            val full = pf.list.size >= Providers.MAX
            MenuRow("Add provider", if (full) "${Providers.MAX} saved (most)" else "With your phone",
                if (pf.list.isEmpty()) Modifier.focusRequester(first) else Modifier) { pf.startAdd() }
            if (pf.others().isNotEmpty()) MenuRow("Copy favorites from another provider", "") { vm.push(Screen.CarryOver(null)) }
            if (vm.prefs.isXtream) MenuRow("Server addresses", "${vm.prefs.serverAlts.size} backup${if (vm.prefs.serverAlts.size == 1) "" else "s"}") { vm.push(Screen.Servers) }
        }
        Column(Modifier.weight(1f).padding(top = 72.u), verticalArrangement = Arrangement.spacedBy(12.u)) {
            Label("How it works")
            T("Switching stops what's playing and loads the other provider's channels. The first time takes as long as a first start; after that, its saved list opens in a few seconds.",
                size = 15, color = C.Text2, maxLines = 5, lineHeight = 1.5f)
            T("A new provider starts with no favorites. Sparky offers to copy them from the provider you were using, matching channels by guide id and name.",
                size = 15, color = C.Text2, maxLines = 5, lineHeight = 1.5f)
            T("Subtitle style, audio settings and the sleep timer are shared by all providers.", size = 15, color = C.Dim, maxLines = 3, lineHeight = 1.5f)
        }
    }

    menuFor?.let { p -> ProviderMenu(vm, p, onRename = { menuFor = null; renaming = p }) { menuFor = null } }
    renaming?.let { p -> RenameDialog(vm, p) { renaming = null } }
}

@Composable
private fun ProviderMenu(vm: AppViewModel, p: ProviderEntry, onRename: () -> Unit, onClose: () -> Unit) {
    val pf = vm.providers
    val active = p.id == pf.activeId
    var confirmRemove by remember { mutableStateOf(false) }
    LaunchedEffect(confirmRemove) { if (confirmRemove) { delay(3000); confirmRemove = false } }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(100); runCatching { first.requestFocus() } }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.width(460.u).clip(RoundedCornerShape(18.u)).background(C.Panel).border(1.u, C.Line, RoundedCornerShape(18.u))
                .padding(22.u),
            verticalArrangement = Arrangement.spacedBy(6.u),
        ) {
            T(p.name, size = 20, weight = FontWeight.Bold, modifier = Modifier.padding(start = 4.u, bottom = 8.u))
            if (!active) MenuRow("Switch to ${p.name}", "", Modifier.focusRequester(first)) { onClose(); pf.switchTo(p.id) }
            MenuRow("Rename", "", if (active) Modifier.focusRequester(first) else Modifier) { onRename() }
            if (active && vm.prefs.isXtream) MenuRow("Server addresses", "") { onClose(); vm.push(Screen.Servers) }
            if (active) MenuRow("Change login", "") { onClose(); vm.changeLogin() }
            if (!active) MenuRow("Copy its favorites here", "") { onClose(); vm.push(Screen.CarryOver(p.id)) }
            if (!active) MenuRow(if (confirmRemove) "Press OK again to remove" else "Remove", "") {
                if (confirmRemove) { onClose(); pf.remove(p.id) } else confirmRemove = true
            }
            MenuRow("Close", "") { onClose() }
        }
    }
}

@Composable
private fun RenameDialog(vm: AppViewModel, p: ProviderEntry, onClose: () -> Unit) {
    var name by remember { mutableStateOf(p.name) }
    var error by remember { mutableStateOf<String?>(null) }
    val field = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(100); runCatching { field.requestFocus() } }
    fun save() { error = vm.providers.rename(p.id, name); if (error == null) onClose() }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.width(460.u).clip(RoundedCornerShape(18.u)).background(C.Panel).border(1.u, C.Line, RoundedCornerShape(18.u))
                .padding(22.u),
            verticalArrangement = Arrangement.spacedBy(10.u),
        ) {
            T("Rename provider", size = 20, weight = FontWeight.Bold)
            NameField(name, { name = it.take(30) }, { save() }, Modifier.focusRequester(field), placeholder = "Provider name")
            error?.let { T(it, size = 14, color = C.Accent) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.u)) {
                PillButton("Save", primary = true) { save() }
                PillButton("Cancel") { onClose() }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Server addresses (3.2): edited on the phone
// ---------------------------------------------------------------------------------------------

@Composable
fun ServersScreen(vm: AppViewModel) {
    BackHandler { vm.pop() }
    DisposableEffect(Unit) {
        vm.startPhonePage(AppViewModel.PhonePage.SERVERS)
        onDispose { vm.stopPhonePage() }
    }
    val servers = vm.providers.servers()
    Row(Modifier.fillMaxSize().background(C.Bg).padding(horizontal = 112.u, vertical = 64.u), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(18.u)) {
            T("Server addresses", size = 40, weight = FontWeight.Bold)
            T("Add the backup addresses your provider gives you. When the main address can't be found, Sparky tries them in order and keeps the first that answers.",
                size = 18, color = C.Muted, maxLines = 4, lineHeight = 1.6f, modifier = Modifier.widthIn(max = 600.u))
            Spacer(Modifier.height(4.u))
            servers.forEachIndexed { i, s ->
                Row {
                    T(if (i == 0) "Main" else "Backup $i", size = 15, color = C.Dim, modifier = Modifier.width(120.u))
                    T(Providers.hostOf(s).ifEmpty { s }, size = 15, color = C.Text2)
                }
            }
            if (servers.size < 2) T("No backup addresses yet.", size = 15, color = C.Dim)
            Spacer(Modifier.height(8.u))
            T("Press Back when you're done. Your username and password don't change.", size = 14, color = C.Dim, maxLines = 2)
        }
        Spacer(Modifier.width(80.u))
        PhoneQr(vm.phoneUrl, "Scan with your phone", "Edit the addresses on your phone. Nothing leaves your home network.")
    }
}

// ---------------------------------------------------------------------------------------------
// Copy favorites from another provider (3.2)
// ---------------------------------------------------------------------------------------------

@Composable
fun CarryOverScreen(vm: AppViewModel, sourceId: String?) {
    val pf = vm.providers
    val others = pf.others()
    var src by remember { mutableStateOf(sourceId?.takeIf { id -> others.any { it.id == id } } ?: others.firstOrNull()?.id) }
    BackHandler { pf.closeCarry(); vm.pop() }
    DisposableEffect(Unit) { onDispose { pf.closeCarry() } }
    // Movies and series load after the channels; match once everything is in.
    LaunchedEffect(src, vm.vodLoading, vm.library) { if (src != null && !vm.vodLoading && !vm.library.isEmpty) pf.prepareCarry(src!!) }
    val st = pf.carry
    val primary = remember { FocusRequester() }
    LaunchedEffect(st != null) { if (st != null) { delay(150); runCatching { primary.requestFocus() } } }

    fun close() { pf.closeCarry(); vm.pop() }

    Column(Modifier.fillMaxSize().background(C.Bg).padding(horizontal = 112.u, vertical = 56.u), verticalArrangement = Arrangement.spacedBy(14.u)) {
        val srcName = others.firstOrNull { it.id == src }?.name ?: "another provider"
        T("Copy favorites from $srcName", size = 36, weight = FontWeight.Bold)
        if (others.size > 1) {
            // ◀ ▶ on this row picks the provider to copy from.
            FocusItem(
                onClick = {
                    val i = others.indexOfFirst { it.id == src }
                    src = others[(i + 1) % others.size].id
                },
                container = C.Panel,
                modifier = Modifier.width(520.u).height(48.u).onPreviewKeyEvent { ev ->
                    if (ev.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val i = others.indexOfFirst { it.id == src }.coerceAtLeast(0)
                    when (ev.tv().keyCode) {
                        AKey.KEYCODE_DPAD_LEFT -> { src = others[(i - 1 + others.size) % others.size].id; true }
                        AKey.KEYCODE_DPAD_RIGHT -> { src = others[(i + 1) % others.size].id; true }
                        else -> false
                    }
                },
            ) { f ->
                Row(Modifier.fillMaxSize().padding(horizontal = 20.u), verticalAlignment = Alignment.CenterVertically) {
                    T("From", size = 15, color = if (f) C.OnFocusMuted else C.Dim, modifier = Modifier.width(80.u))
                    T("◀  $srcName  ▶", size = 16, weight = FontWeight.SemiBold, color = if (f) C.OnFocus else C.Text)
                }
            }
        }
        when {
            src == null -> T("There's no other provider to copy from.", size = 17, color = C.Muted)
            vm.vodLoading || vm.library.isEmpty || pf.carryBusy || st == null ->
                T(if (vm.vodLoading || vm.library.isEmpty) "Waiting for this provider's movies and series to finish loading…" else "Matching your favorites…", size = 17, color = C.Muted)
            st.total == 0 -> {
                T("${st.sourceName} has no favorites to copy.", size = 17, color = C.Muted)
                PillButton("Close", Modifier.focusRequester(primary), primary = true) { close() }
            }
            else -> CarryBody(vm, st, primary) { close() }
        }
    }
}

@Composable
private fun CarryBody(vm: AppViewModel, st: com.sparky.iptv.ui.ProviderFeatures.CarryState, primary: FocusRequester, close: () -> Unit) {
    val pf = vm.providers
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.u)) {
            run {
                val chosen = st.found.count { pf.choices[it.source] != null }
                T("Matched ${st.exact} of ${st.total} favorites · ${st.suggested} suggestion${if (st.suggested == 1) "" else "s"} · ${st.notFound} not found",
                    size = 18, color = C.Text2)
                T("$chosen will be copied, with your order and folders. Skipped ones stay with ${st.sourceName}; nothing is deleted there.",
                    size = 15, color = C.Dim, maxLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(12.u)) {
                    PillButton("Copy · add to favorites", Modifier.focusRequester(primary), primary = true) { pf.applyCarry(replace = false); vm.pop() }
                    PillButton("Copy · replace favorites") { pf.applyCarry(replace = true); vm.pop() }
                    PillButton("Not now") { close() }
                }
                val rows = st.review
                if (rows.isNotEmpty()) {
                    Label("Check these · OK changes the choice", modifier = Modifier.padding(top = 10.u))
                    LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(6.u), contentPadding = PaddingValues(bottom = 24.u)) {
                        items(rows, key = { it.source }) { f -> CarryRow(vm, f) }
                    }
                }
            }
    }
}

@Composable
private fun CarryRow(vm: AppViewModel, f: FavMatch.Found) {
    val choice = vm.providers.choices[f.source]
    val label = choice?.let { vm.nameOf(it) ?: it } ?: "Skip"
    val kind = when {
        f.source.startsWith("movie:") -> "Movie"
        f.source.startsWith("series:") -> "Series"
        else -> "Channel"
    }
    FocusItem(onClick = { vm.providers.cycleChoice(f) }, container = C.Panel, modifier = Modifier.fillMaxWidth().height(56.u)) { fo ->
        Row(Modifier.fillMaxSize().padding(horizontal = 20.u), verticalAlignment = Alignment.CenterVertically) {
            T(kind, size = 13, color = if (fo) C.OnFocusMuted else C.Dim, modifier = Modifier.width(80.u))
            T(f.sourceName.ifBlank { "(no name saved)" }, size = 16, weight = FontWeight.SemiBold, color = if (fo) C.OnFocus else C.Text, modifier = Modifier.weight(1f))
            T("→", size = 16, color = if (fo) C.OnFocusMuted else C.Dim, modifier = Modifier.padding(horizontal = 16.u))
            Box(Modifier.weight(1f)) {
                T(label, size = 16, color = if (fo) C.OnFocus else if (choice == null) C.Dim else C.Text2, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
