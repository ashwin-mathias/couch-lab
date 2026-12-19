package com.sparky.iptv.ui.screens

import com.sparky.iptv.ui.platform.Platform

import com.sparky.iptv.ui.platform.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.sparky.iptv.ui.platform.painterRes
import androidx.compose.ui.text.font.FontWeight
import com.sparky.iptv.R
import com.sparky.iptv.setup.Net
import com.sparky.iptv.setup.Qr
import com.sparky.iptv.ui.AppViewModel
import com.sparky.iptv.ui.components.C
import com.sparky.iptv.ui.components.FocusItem
import com.sparky.iptv.ui.components.Label
import com.sparky.iptv.ui.components.T
import com.sparky.iptv.ui.components.u
import com.sparky.iptv.ui.components.su
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale

data class Release(val version: String, val date: String, val title: String, val notes: List<String>)
data class AboutInfo(
    val name: String,
    val role: String,
    val dog: String,
    val venmo: String,
    val venmoHandle: String,
    val zelle: String,
)

private fun readAsset(name: String): String? = runCatching { Platform.app.readAsset(name) }.getOrNull()

fun loadAbout(): AboutInfo {
    val o = readAsset("about.json")?.let { runCatching { JSONObject(it) }.getOrNull() }
    return AboutInfo(
        name = o?.optString("name").orEmpty().ifBlank { "Ashwin Mathias" },
        role = o?.optString("role").orEmpty(),
        dog = o?.optString("dog").orEmpty().ifBlank { "Sparky" },
        venmo = o?.optString("venmo").orEmpty().trim(),
        venmoHandle = o?.optString("venmoHandle").orEmpty().trim(),
        zelle = o?.optString("zelle").orEmpty().trim(),
    )
}

fun loadReleases(): List<Release> {
    val arr = readAsset("changelog.json")?.let { runCatching { JSONArray(it) }.getOrNull() } ?: return emptyList()
    return (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val notes = o.optJSONArray("notes")
        Release(
            version = o.optString("version"),
            date = o.optString("date"),
            title = o.optString("title"),
            notes = if (notes == null) emptyList() else (0 until notes.length()).map { notes.optString(it) },
        )
    }
}

private fun prettyDate(iso: String): String = runCatching {
    val d = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso)
    SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(d!!)
}.getOrDefault(iso)

private val credits = listOf(
    "AndroidX Media3 / ExoPlayer — Apache 2.0",
    "Jetpack Compose for TV — Apache 2.0",
    "OkHttp — Apache 2.0",
    "Coil — Apache 2.0",
    "NanoHTTPD — BSD 3-Clause",
    "ZXing — Apache 2.0",
    "Inter typeface — SIL Open Font License",
    // 3.2: the Android TV app's audio decoder; LGPL asks for the licence and where the source is.
    "FFmpeg (audio decoders, Android TV) — LGPL 2.1+ · source: ffmpeg.org, built by tools/ffmpeg in github.com/ashwin-mathias/couch-lab",
    "libVLC (Windows and Mac) — LGPL 2.1+ · videolan.org",
)

@Composable
fun AboutScreen(vm: AppViewModel) {
    BackHandler { vm.pop() }
    val about = remember { loadAbout() }
    val releases = remember { loadReleases() }
    // Treat links as clean QR codes in the app's style (no bank-app screenshots).
    val venmoQr = remember(about.venmo) { about.venmo.takeIf { it.isNotBlank() }?.let { Qr.bitmap(it, 360) } }
    val zelleQr = remember(about.zelle) { about.zelle.takeIf { it.isNotBlank() }?.let { Qr.bitmap(it, 360) } }
    val version = remember {
        Platform.app.versionName
    }
    val device = remember { Platform.app.deviceLine.substringBefore(" (SDK") }
    val ip = remember { Net.localIp() }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(150); runCatching { first.requestFocus() } }

    Row(Modifier.fillMaxSize().padding(horizontal = 64.u, vertical = 44.u), horizontalArrangement = Arrangement.spacedBy(56.u)) {
        // Left: the person behind the app
        Column(Modifier.width(380.u).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(16.u)) {
            Label("About")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterRes(R.drawable.avatar),
                    contentDescription = null,
                    modifier = Modifier.size(64.u).clip(CircleShape),
                )
                Spacer(Modifier.width(16.u))
                Column(verticalArrangement = Arrangement.spacedBy(3.u)) {
                    T(about.name, size = 22, weight = FontWeight.Bold)
                    if (about.role.isNotBlank()) T(about.role, size = 13, color = C.Muted)
                }
            }
            // Sparky: the dog the app is named after, with ways to buy her a treat.
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.u)).background(C.Panel).padding(18.u),
                verticalArrangement = Arrangement.spacedBy(14.u),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterRes(R.drawable.sparky),
                        contentDescription = about.dog,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.size(96.u).clip(CircleShape),
                    )
                    Spacer(Modifier.width(16.u))
                    com.sparky.iptv.ui.components.RichText(
                        text = androidx.compose.ui.text.buildAnnotatedString {
                            append("Designed with love for ")
                            pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold, color = C.Text))
                            append(about.dog)
                            pop()
                            append(", who sits on the couch while we watch TV.")
                        },
                        style = androidx.compose.ui.text.TextStyle(
                            fontFamily = com.sparky.iptv.ui.components.Inter,
                            fontSize = 15.su,
                            lineHeight = (15 * 1.45f * 0.75f).sp,
                            color = C.Text2,
                        ),
                        modifier = Modifier.weight(1f),
                    )
                }
                if (venmoQr != null || zelleQr != null) {
                    T("Buy ${about.dog} a treat", size = 14, weight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(16.u)) {
                        venmoQr?.let { TreatQr(it, "Venmo", about.venmoHandle) }
                        zelleQr?.let { TreatQr(it, "Zelle", "Scan with your bank app") }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Info2("Version", "Sparky IPTV $version")
            Info2("Device", device)
            if (ip != null) Info2("Network", ip)
            T(
                "Your login is stored only on this TV and is only sent to your provider.",
                size = 13, color = C.Dim, maxLines = 2, lineHeight = 1.5f,
            )
        }

        // Right: release history (focusable cards so the remote can scroll it)
        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.u)) {
            Label("Release history")
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.u), contentPadding = PaddingValues(bottom = 24.u)) {
                itemsIndexed(releases, key = { idx, r -> "$idx:" + (r.version + r.date) }) { i, r ->
                    FocusItem(
                        onClick = {},
                        container = C.Panel,
                        focusedContainer = C.Raised,
                        shape = RoundedCornerShape(14.u),
                        modifier = Modifier.fillMaxWidth().let { if (i == 0) it.focusRequester(first) else it },
                    ) { _ ->
                        Column(Modifier.padding(horizontal = 22.u, vertical = 18.u), verticalArrangement = Arrangement.spacedBy(8.u)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                T("Version ${r.version}", size = 13, weight = FontWeight.Bold, color = C.Text2)
                                Spacer(Modifier.width(12.u))
                                T(prettyDate(r.date), size = 13, color = C.Dim)
                                if (i == 0) {
                                    Spacer(Modifier.width(12.u))
                                    T("LATEST", size = 11, weight = FontWeight.Bold, color = C.Accent, letterSpacing = 0.08f)
                                }
                            }
                            T(r.title, size = 18, weight = FontWeight.Bold, color = C.Text)
                            r.notes.forEach { n ->
                                Row {
                                    T("•", size = 14, color = C.Dim, modifier = Modifier.width(18.u))
                                    T(n, size = 14, color = C.Muted, maxLines = 2, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
                item {
                    FocusItem(
                        onClick = {},
                        container = C.Bg,
                        focusedContainer = C.Panel,
                        shape = RoundedCornerShape(14.u),
                        modifier = Modifier.fillMaxWidth(),
                    ) { _ ->
                        Column(Modifier.padding(horizontal = 22.u, vertical = 18.u), verticalArrangement = Arrangement.spacedBy(6.u)) {
                            Label("Open-source credits")
                            Spacer(Modifier.height(2.u))
                            credits.forEach { T(it, size = 13, color = C.Dim) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Info2(label: String, value: String) {
    Row {
        T(label, size = 13, color = C.Dim, modifier = Modifier.width(100.u))
        T(value, size = 13, color = C.Text2, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun TreatQr(bmp: androidx.compose.ui.graphics.ImageBitmap, label: String, sub: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.u)) {
        Box(Modifier.size(128.u).clip(RoundedCornerShape(12.u)).background(C.Text).padding(10.u)) {
            Image(bitmap = bmp, contentDescription = "$label QR code", modifier = Modifier.fillMaxSize())
        }
        T(label, size = 13, weight = FontWeight.SemiBold)
        if (sub.isNotBlank()) T(sub, size = 11, color = C.Dim)
    }
}
