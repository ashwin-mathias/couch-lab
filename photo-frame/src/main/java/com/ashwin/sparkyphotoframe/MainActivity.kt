package com.ashwin.sparkyphotoframe

import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import androidx.tv.material3.darkColorScheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/**
 * M0 spike: sign in (Option A or B), pick photos on the phone, download them, show them.
 * Throwaway code; the real app starts in M1.
 */
class MainActivity : ComponentActivity() {
    private sealed interface Screen {
        data object Home : Screen
        data class DeviceCode(val code: DeviceFlow.Code) : Screen
        data class Picking(val qr: ImageBitmap, val uri: String, val status: String) : Screen
        data class Viewer(val files: List<File>) : Screen
    }

    private var screen by mutableStateOf<Screen>(Screen.Home)
    private var status by mutableStateOf("Not signed in")
    private var busy by mutableStateOf(false)

    /** Short-lived access token, in memory only. */
    private var token: String? = null
    private var tokenSource = ""
    private var job: Job? = null
    private var pendingUpdate: File? = null
    private var pendingOption = "A"

    private val consent = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        SpikeLog.add("Option A: consent screen closed (result code ${res.resultCode})")
        lifecycleScope.launch {
            runCatching { GoogleAuth.fromConsentResult(this@MainActivity, res.data) }
                .onSuccess { if (it is GoogleAuth.Outcome.Token) signedIn(it.accessToken, "$pendingOption (after Google's screen)") }
                .onFailure { fail("Option $pendingOption after consent", it) }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SpikeLog.add("Started ${BuildConfig.VERSION_NAME}; Web client set = ${BuildConfig.WEB_CLIENT_ID.isNotBlank()}, TV client set = ${BuildConfig.TV_CLIENT_ID.isNotBlank()}")
        // Does Option A remember the sign-in after a restart, with no screen shown?
        lifecycleScope.launch {
            runCatching { GoogleAuth.authorize(this@MainActivity) }
                .onSuccess {
                    if (it is GoogleAuth.Outcome.Token) signedIn(it.accessToken, "A (remembered, no screen shown)")
                    else SpikeLog.add("Option A: not signed in yet")
                }
                .onFailure { SpikeLog.add("Option A silent check failed: ${it.javaClass.simpleName}: ${it.message}") }
        }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Box(Modifier.fillMaxSize().background(Color(0xFF111214))) {
                    when (val s = screen) {
                        Screen.Home -> Home()
                        is Screen.DeviceCode -> DeviceCodeScreen(s.code)
                        is Screen.Picking -> PickingScreen(s)
                        is Screen.Viewer -> ViewerScreen(s.files)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Back from the "install unknown apps" setting: carry on with the update.
        pendingUpdate?.let { f -> if (SelfUpdate.canInstall(this)) { pendingUpdate = null; SelfUpdate.launchInstaller(this, f) } }
    }

    // ---------------------------------------------------------------- actions

    private fun signedIn(t: String, how: String) {
        token = t
        tokenSource = how
        status = "Signed in with Option $how"
        SpikeLog.add("Signed in: Option $how")
    }

    private fun fail(what: String, e: Throwable) {
        if (e is CancellationException) return
        busy = false
        val msg = "$what failed: ${e.javaClass.simpleName}: ${e.message}"
        status = msg
        SpikeLog.add(msg)
    }

    private fun run(what: String, block: suspend () -> Unit) {
        job?.cancel()
        job = lifecycleScope.launch {
            busy = true
            try { block() } catch (e: Throwable) { fail(what, e) } finally { busy = false }
        }
    }

    private fun signInA(viaWebClient: Boolean) = run(if (viaWebClient) "Option A2" else "Option A") {
        val name = if (viaWebClient) "A2" else "A"
        pendingOption = name
        SpikeLog.add("Option $name: asking Play services")
        when (val o = GoogleAuth.authorize(this, viaWebClient)) {
            is GoogleAuth.Outcome.Token -> signedIn(o.accessToken, "$name (no screen needed)")
            is GoogleAuth.Outcome.NeedsConsent -> {
                SpikeLog.add("Option $name: showing Google's consent screen")
                consent.launch(IntentSenderRequest.Builder(o.intent.intentSender).build())
            }
        }
    }

    private fun signInB() = run("Option B") {
        SpikeLog.add("Option B: asking Google for a device code")
        val code = DeviceFlow.start()
        SpikeLog.add("Option B: got a code; waiting for approval on the phone")
        screen = Screen.DeviceCode(code)
        try {
            signedIn(DeviceFlow.waitForToken(code), "B (phone code)")
        } finally {
            screen = Screen.Home
        }
    }

    private fun pick() = run("Picking") {
        val t = token ?: error("Sign in first")
        val api = PickerApi({ t })
        val session = api.createSession()
        SpikeLog.add("Picker session created (poll every ${session.pollIntervalSec}s, timeout ${session.timeoutSec.toInt()}s)")
        val qr = qrBitmap(session.pickerUri)
        fun show(msg: String) { screen = Screen.Picking(qr, session.pickerUri, msg) }
        show("Waiting for your selection…")
        try {
            val deadline = System.currentTimeMillis() + (session.timeoutSec * 1000).toLong()
            var s = session
            while (!s.mediaItemsSet) {
                if (System.currentTimeMillis() > deadline) error("Timed out waiting for the selection")
                delay((s.pollIntervalSec * 1000).toLong().coerceAtLeast(1000))
                s = api.getSession(session.id)
            }
            val all = api.listItems(session.id)
            val photos = all.filter { it.mimeType.startsWith("image/") && it.type != "VIDEO" }
            SpikeLog.add("Picked ${all.size} item(s), ${photos.size} photo(s)")
            val dir = photoDir(this).apply { deleteRecursively(); mkdirs() }
            val dm = resources.displayMetrics
            val w = maxOf(dm.widthPixels, dm.heightPixels).coerceAtMost(3840)
            val h = minOf(dm.widthPixels, dm.heightPixels).coerceAtMost(2160)
            val files = photos.mapIndexed { i, item ->
                show("Downloading ${i + 1} of ${photos.size}…")
                File(dir, "%03d.jpg".format(i)).also { api.download(item, w, h, it) }
            }
            SpikeLog.add("Downloaded ${files.size} photo(s) at up to ${w}x$h, ${files.sumOf { it.length() } / 1024} KB")
            api.deleteSession(session.id)
            SpikeLog.add("Picker session deleted")
            screen = if (files.isEmpty()) Screen.Home else Screen.Viewer(files)
        } catch (e: Throwable) {
            screen = Screen.Home
            api.deleteSession(session.id)
            throw e
        }
    }

    private fun showSaved() {
        val files = photoDir(this).listFiles()?.filter { it.isFile }?.sortedBy { it.name }.orEmpty()
        if (files.isEmpty()) SpikeLog.add("No downloaded photos yet") else screen = Screen.Viewer(files)
    }

    private fun update() = run("Update") {
        status = "Checking for an update…"
        val info = SelfUpdate.check(this)
        if (info == null) { status = "You have the newest build"; return@run }
        status = "Downloading build ${info.build}…"
        val f = SelfUpdate.download(this, info)
        SpikeLog.add("Update build ${info.build}: checksum and signing key match")
        status = "Installing build ${info.build}…"
        if (SelfUpdate.canInstall(this)) SelfUpdate.launchInstaller(this, f)
        else {
            pendingUpdate = f
            SpikeLog.add("Asking for permission to install updates (turn it on, then press Back)")
            SelfUpdate.openInstallPermission(this)
        }
    }

    // ---------------------------------------------------------------- screens

    @Composable
    private fun Home() {
        val first = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
        Row(Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 32.dp)) {
            Column(Modifier.width(520.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Sparky Photo Frame", fontSize = 30.sp, color = Color.White)
                Text("Sign-in test (M0) · ${BuildConfig.VERSION_NAME}", fontSize = 14.sp, color = Color(0xFFAAAAAA))
                Text(status, fontSize = 16.sp, color = Color(0xFFF2C14E))
                Spacer(Modifier.height(8.dp))
                Button(onClick = { signInA(false) }, enabled = !busy, modifier = Modifier.fillMaxWidth().focusRequester(first)) {
                    Text("1. Sign in with this TV's Google account")
                }
                Button(onClick = { signInA(true) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text("1b. Same, through the Web client")
                }
                Button(onClick = ::signInB, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text("2. Sign in with a code on my phone")
                }
                Button(onClick = ::pick, enabled = !busy && token != null, modifier = Modifier.fillMaxWidth()) {
                    Text("3. Pick photos on my phone")
                }
                Button(onClick = ::showSaved, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text("4. Show downloaded photos")
                }
                Button(onClick = ::update, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text("Check for update")
                }
            }
            Spacer(Modifier.width(32.dp))
            Column(Modifier.fillMaxSize()) {
                Text("Log (newest first)", fontSize = 14.sp, color = Color(0xFFAAAAAA))
                LazyColumn(Modifier.fillMaxSize()) {
                    items(SpikeLog.lines) { Text(it, fontSize = 13.sp, fontFamily = FontFamily.Monospace, color = Color(0xFFDDDDDD)) }
                }
            }
        }
    }

    @Composable
    private fun DeviceCodeScreen(code: DeviceFlow.Code) {
        BackHandler { job?.cancel(); screen = Screen.Home }
        val qr = remember(code) { qrBitmap(code.url) }
        CodeLayout(qr, "On your phone, open ${code.url}\nand enter this code:", code.userCode, "Waiting for approval… (Back to cancel)")
    }

    @Composable
    private fun PickingScreen(s: Screen.Picking) {
        BackHandler { job?.cancel(); screen = Screen.Home }
        CodeLayout(s.qr, "Scan with your phone to pick photos in Google Photos.\nPick 3 photos, then tap Done.", s.uri, "${s.status}  (Back to cancel)")
    }

    @Composable
    private fun CodeLayout(qr: ImageBitmap, intro: String, big: String, foot: String) {
        val f = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { f.requestFocus() } }
        Row(Modifier.fillMaxSize().padding(48.dp).focusRequester(f).focusable(), verticalAlignment = Alignment.CenterVertically) {
            Image(qr, null, Modifier.size(360.dp))
            Spacer(Modifier.width(48.dp))
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(intro, fontSize = 22.sp, color = Color.White)
                Text(big, fontSize = if (big.length > 20) 16.sp else 40.sp, color = Color(0xFFF2C14E))
                Text(foot, fontSize = 18.sp, color = Color(0xFFAAAAAA))
            }
        }
    }

    @Composable
    private fun ViewerScreen(files: List<File>) {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        BackHandler { window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); screen = Screen.Home }
        var i by remember { mutableIntStateOf(0) }
        var bmp by remember { mutableStateOf<ImageBitmap?>(null) }
        LaunchedEffect(i) {
            bmp = runCatching { decode(files[i]) }.onFailure { SpikeLog.add("Couldn't show photo ${i + 1}: ${it.message}") }.getOrNull()
        }
        LaunchedEffect(i) { delay(8000); i = (i + 1) % files.size }
        val f = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { f.requestFocus() } }
        Box(
            Modifier.fillMaxSize().background(Color.Black).focusRequester(f).focusable().onKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (e.key) {
                    Key.DirectionRight -> { i = (i + 1) % files.size; true }
                    Key.DirectionLeft -> { i = (i - 1 + files.size) % files.size; true }
                    else -> false
                }
            }
        ) {
            bmp?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
            Text("${i + 1} / ${files.size}", Modifier.align(Alignment.BottomEnd).padding(24.dp), color = Color(0x99FFFFFF), fontSize = 14.sp)
        }
    }

    private fun decode(f: File): ImageBitmap {
        val dm = resources.displayMetrics
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= dm.widthPixels && bounds.outHeight / (sample * 2) >= dm.heightPixels) sample *= 2
        return (BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
            ?: error("not an image")).asImageBitmap()
    }
}
