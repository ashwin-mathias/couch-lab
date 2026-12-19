package com.sparky.iptv

import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import com.sparky.iptv.data.AppLog
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import com.sparky.iptv.platform.AndroidAppPlatform
import com.sparky.iptv.platform.AndroidPlatform
import com.sparky.iptv.player.ExoEngine
import com.sparky.iptv.player.PlayerHolder
import com.sparky.iptv.ui.App
import com.sparky.iptv.ui.AppViewModel
import com.sparky.iptv.ui.Screen
import com.sparky.iptv.ui.platform.Platform
import com.sparky.iptv.ui.platform.tv
import java.lang.ref.WeakReference

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        AndroidPlatform.init(applicationContext)
        // 3.1: the shared screens reach the device through Platform.app and the player through PlayerHolder.
        if (!Platform.isSet()) Platform.app = AndroidAppPlatform(application)
        (Platform.app as? AndroidAppPlatform)?.activity = WeakReference(this)
        PlayerHolder.factory = { ExoEngine(applicationContext) }
        super.onCreate(savedInstanceState)
        setContent { App(vm) }
    }

    // The sleep timer sees every key first (any key in its last minute keeps watching).
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (vm.onAnyKey(event.tv())) return true
        return super.dispatchKeyEvent(event)
    }

    // ---------- picture-in-picture (3.2) ----------
    /** Set when PiP ends; if the activity then stops, the PiP window was closed (not expanded). */
    private var pipEnded = false

    /** Home pressed while a video plays full screen: keep it playing in a small window, if Settings allows. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (vm.current is Screen.Player && vm.prefs.pipOnHome && Platform.app.pipSupported && PlayerHolder.streamState().startsWith("open")) enterPip()
    }

    fun enterPip(): Boolean {
        if (Build.VERSION.SDK_INT < 26 || !Platform.app.pipSupported) return false
        return runCatching {
            enterPictureInPictureMode(PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build())
        }.onFailure { AppLog.w("PiP: couldn't start (${it.message})") }.getOrDefault(false)
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        vm.inPip = isInPictureInPictureMode
        if (isInPictureInPictureMode) { pipEnded = false; AppLog.i("PiP: entered") } else pipEnded = true
    }

    override fun onResume() {
        super.onResume()
        if (pipEnded) { pipEnded = false; AppLog.i("PiP: back to full screen") }
    }

    override fun onStart() {
        super.onStart()
        if (vm.current is Screen.Player || vm.current == Screen.Home) PlayerHolder.resume()
        if (vm.current == Screen.Home) vm.maybeDailyRefresh()
    }

    override fun onStop() {
        if (pipEnded || vm.inPip) {
            // The PiP window was closed: stop the stream so the connection closes (3.2).
            pipEnded = false
            vm.inPip = false
            vm.liveHandoff = false
            PlayerHolder.release()
            if (vm.current is Screen.Player) vm.pop()
            AppLog.i("PiP: closed")
        } else {
            PlayerHolder.pause()
        }
        super.onStop()
    }
}
