package com.sparky.iptv.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.sparky.iptv.player.PlayerHolder
import com.sparky.iptv.ui.App
import com.sparky.iptv.ui.AppViewModel
import com.sparky.iptv.ui.platform.BackDispatcher
import com.sparky.iptv.ui.platform.Platform
import com.sparky.iptv.ui.platform.tv

/**
 * Sparky IPTV for Windows and Mac (3.1). The TV layout (960 × 540 design units) is scaled to fill
 * the window, letterboxed to 16:9. Keyboard: arrows = D-pad, Enter = OK (hold for the long press),
 * Esc = Back, Space = play/pause, Page Up/Down = channel, M = audio & subtitles, F11 = full screen,
 * P = mini player (3.2).
 */
fun main() = application {
    val platform = remember {
        DesktopPlatform(onExit = ::exitApplication).also {
            Platform.app = it
            DesktopPlatform.init(it)
            PlayerHolder.factory = { VlcEngine() }
        }
    }
    val vm = remember { AppViewModel() }
    val state = rememberWindowState(size = DpSize(1280.dp, 760.dp))
    // 3.2: the mini player — a small window, always on top, in the bottom-right corner. Same single stream.
    var mini by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf<Triple<DpSize, WindowPosition, WindowPlacement>?>(null) }
    fun setMini(on: Boolean) {
        if (on == mini) return
        if (on) {
            if (vm.current !is com.sparky.iptv.ui.Screen.Player) return
            saved = Triple(state.size, state.position, state.placement)
            val area = java.awt.GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds
            val w = 480.dp; val h = 300.dp
            state.placement = WindowPlacement.Floating
            state.size = DpSize(w, h)
            state.position = WindowPosition((area.x + area.width).dp - w - 24.dp, (area.y + area.height).dp - h - 24.dp)
            com.sparky.iptv.data.AppLog.i("Mini player: on")
        } else {
            saved?.let { (sz, pos, pl) -> state.size = sz; state.position = pos; state.placement = pl }
            com.sparky.iptv.data.AppLog.i("Mini player: off")
        }
        mini = on
        vm.inPip = on
    }
    platform.miniPlayer = { setMini(it) }
    // Leaving the player (Back, end of a movie, sleep timer) also ends the mini player.
    androidx.compose.runtime.LaunchedEffect(vm.current) { if (mini && vm.current !is com.sparky.iptv.ui.Screen.Player) setMini(false) }
    Window(
        onCloseRequest = { PlayerHolder.release(); exitApplication() },
        title = "Sparky IPTV",
        icon = painterResource("drawable/logo.webp"),
        state = state,
        alwaysOnTop = mini,
        onPreviewKeyEvent = { ev ->
            when {
                // Mini player: P toggles; Enter returns to the full window; Esc stops and closes it.
                ev.key == Key.P && vm.current is com.sparky.iptv.ui.Screen.Player -> {
                    if (ev.type == KeyEventType.KeyDown) setMini(!mini)
                    true
                }
                mini && (ev.key == Key.Enter || ev.key == Key.NumPadEnter) -> {
                    if (ev.type == KeyEventType.KeyUp) setMini(false)
                    true
                }
                mini && ev.key == Key.Escape -> {
                    if (ev.type == KeyEventType.KeyUp) { setMini(false); BackDispatcher.back() }
                    true
                }
                mini -> true
                ev.key == Key.F11 && ev.type == KeyEventType.KeyDown -> {
                    state.placement = if (state.placement == WindowPlacement.Fullscreen) WindowPlacement.Floating else WindowPlacement.Fullscreen
                    true
                }
                vm.onAnyKey(ev.tv()) -> true
                ev.key == Key.Escape -> {
                    // Back on key release, like the remote.
                    if (ev.type == KeyEventType.KeyUp && !BackDispatcher.back() && state.placement == WindowPlacement.Fullscreen) {
                        state.placement = WindowPlacement.Floating
                    }
                    true
                }
                else -> false
            }
        },
    ) {
        BoxWithConstraints(
            Modifier.fillMaxSize().background(Color.Black)
                .pointerInput(mini) { if (mini) detectTapGestures(onDoubleTap = { setMini(false) }) },
            contentAlignment = Alignment.Center,
        ) {
            val scale = minOf(maxWidth.value / 960f, maxHeight.value / 540f)
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density * scale, d.fontScale)) {
                Box(Modifier.requiredSize(960.dp, 540.dp)) {
                    // Test hook for CI (SPARKY_DEMO_VIDEO=<url>): plays the video full screen, to check
                    // the libVLC path on a machine without a provider login. Not used otherwise.
                    val demo = System.getenv("SPARKY_DEMO_VIDEO")
                    if (demo != null) {
                        androidx.compose.runtime.LaunchedEffect(Unit) { PlayerHolder.play(demo) }
                        com.sparky.iptv.ui.components.PlayerSurface(Modifier.fillMaxSize())
                    } else {
                        App(vm)
                    }
                }
            }
        }
    }
    @Suppress("UNUSED_EXPRESSION") platform
}
