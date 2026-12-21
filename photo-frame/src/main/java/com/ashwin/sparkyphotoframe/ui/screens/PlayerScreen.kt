package com.ashwin.sparkyphotoframe.ui.screens

import android.graphics.BitmapFactory
import android.view.KeyEvent as AndroidKey
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.nativeKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.ashwin.sparkyphotoframe.data.Photo
import com.ashwin.sparkyphotoframe.ui.components.FrameColors
import com.ashwin.sparkyphotoframe.ui.components.FrameSizes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/** How long each photo shows (M4 makes this a setting) and the crossfade between photos. */
private const val SHOW_MS = 10_000L
private const val FADE_MS = 1_000

/**
 * Full-screen slideshow. Remote: OK or Play/Pause pauses, Right/Left (or Next/Previous) moves,
 * Up/Down (or Info/Menu) shows the info bar, Back leaves. The screen stays on while it plays.
 * [load] is called again at the end of each round so newly downloaded photos join in.
 */
@Composable
fun PlayerScreen(title: String, shuffle: Boolean, load: suspend () -> List<Photo>) {
    var photos by remember { mutableStateOf<List<Photo>?>(null) }
    var index by remember { mutableIntStateOf(0) }
    var paused by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf(true) }
    var infoTick by remember { mutableIntStateOf(0) }
    var shown by remember { mutableStateOf<Pair<Long, ImageBitmap>?>(null) }
    var skipTick by remember { mutableIntStateOf(0) }
    val focus = remember { FocusRequester() }

    // Keep the TV awake while the slideshow is on screen.
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    LaunchedEffect(Unit) {
        photos = load().let { if (shuffle) it.shuffled() else it }
        runCatching { focus.requestFocus() }
    }

    val list = photos
    // Show the current photo (decoded off the main thread), then wait and move on.
    LaunchedEffect(list, index, paused, skipTick) {
        if (list.isNullOrEmpty()) return@LaunchedEffect
        val p = list[index.mod(list.size)]
        if (shown?.first != p.id) decode(p.localPath)?.let { shown = p.id to it }
        if (paused) return@LaunchedEffect
        delay(SHOW_MS)
        advance(list.size, index, forward = true) { next, wrapped ->
            if (wrapped) {
                val fresh = load()
                if (fresh.size != list.size) {
                    photos = if (shuffle) fresh.shuffled() else fresh
                    index = 0
                    skipTick++
                    return@advance
                }
            }
            index = next
            skipTick++
        }
    }
    // The info bar hides itself after a few seconds (unless paused).
    LaunchedEffect(info, infoTick, paused) {
        if (info && !paused) { delay(5_000); info = false }
    }

    fun move(forward: Boolean) {
        val n = list?.size ?: return
        if (n == 0) return
        index = (index + if (forward) 1 else -1).mod(n)
        skipTick++
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focus)
            .focusable()
            .onKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (e.nativeKeyEvent.keyCode) {
                    AndroidKey.KEYCODE_DPAD_CENTER, AndroidKey.KEYCODE_ENTER, AndroidKey.KEYCODE_NUMPAD_ENTER,
                    AndroidKey.KEYCODE_MEDIA_PLAY_PAUSE, AndroidKey.KEYCODE_MEDIA_PLAY, AndroidKey.KEYCODE_MEDIA_PAUSE -> {
                        paused = !paused; info = true; infoTick++; true
                    }
                    AndroidKey.KEYCODE_DPAD_RIGHT, AndroidKey.KEYCODE_MEDIA_NEXT, AndroidKey.KEYCODE_MEDIA_FAST_FORWARD -> {
                        move(true); true
                    }
                    AndroidKey.KEYCODE_DPAD_LEFT, AndroidKey.KEYCODE_MEDIA_PREVIOUS, AndroidKey.KEYCODE_MEDIA_REWIND -> {
                        move(false); true
                    }
                    AndroidKey.KEYCODE_DPAD_UP, AndroidKey.KEYCODE_DPAD_DOWN, AndroidKey.KEYCODE_INFO, AndroidKey.KEYCODE_MENU -> {
                        info = !info; infoTick++; true
                    }
                    else -> false
                }
            },
    ) {
        when {
            list == null -> Unit
            list.isEmpty() -> Text(
                "No photos here yet. If they're still downloading, try again in a minute.",
                fontSize = FrameSizes.Body, color = FrameColors.TextDim, modifier = Modifier.align(Alignment.Center),
            )
            else -> Crossfade(targetState = shown, animationSpec = tween(FADE_MS), label = "photo") { s ->
                if (s != null) Image(s.second, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
            }
        }
        AnimatedVisibility(
            visible = info && !list.isNullOrEmpty(),
            enter = fadeIn(), exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            val n = list?.size ?: 0
            val p = list?.getOrNull(index.mod(maxOf(n, 1)))
            Box(
                Modifier.fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xCC000000))))
                    .padding(horizontal = 48.dp, vertical = 36.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(title, fontSize = FrameSizes.Heading, color = Color.White)
                        Text(
                            listOfNotNull("${index.mod(maxOf(n, 1)) + 1} of $n", p?.createTime?.let(::prettyDate)).joinToString("  ·  "),
                            fontSize = FrameSizes.Body, color = Color(0xFFD4D4D8),
                        )
                    }
                    Text(
                        if (paused) "Paused  ·  OK to play" else "OK pause  ·  ◀ ▶ previous / next",
                        fontSize = FrameSizes.Small, color = if (paused) FrameColors.Accent else Color(0xFFD4D4D8),
                    )
                }
            }
        }
    }
}

private inline fun advance(size: Int, index: Int, forward: Boolean, set: (next: Int, wrapped: Boolean) -> Unit) {
    val next = (index + if (forward) 1 else -1).mod(size)
    set(next, forward && next == 0)
}

/** Photos are already stored at screen size, so they decode whole; RGB_565 is not used (banding). */
private suspend fun decode(path: String): ImageBitmap? = withContext(Dispatchers.IO) {
    runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
}

/** "2024-06-01T10:20:30Z" -> "June 1, 2024". */
private fun prettyDate(iso: String): String? = runCatching {
    val inFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
    SimpleDateFormat("MMMM d, yyyy", Locale.getDefault()).format(inFmt.parse(iso.take(19))!!)
}.getOrNull()
