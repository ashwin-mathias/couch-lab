package com.sparky.iptv.platform

import android.app.Activity
import android.app.Application
import android.net.ConnectivityManager
import android.os.Build
import android.provider.Settings
import com.sparky.iptv.data.KeyValueStore
import com.sparky.iptv.setup.Net
import com.sparky.iptv.ui.platform.AppPlatform
import java.io.File
import java.lang.ref.WeakReference
import java.net.Inet4Address

/** The Google TV app's [AppPlatform] (3.1): everything here behaves as it did in 3.0. */
class AndroidAppPlatform(private val app: Application) : AppPlatform {
    /** The activity on screen, so Back on Home can close it. */
    var activity: WeakReference<Activity>? = null

    override val filesDir: File get() = app.filesDir
    override val cacheDir: File get() = app.cacheDir
    override val store: KeyValueStore by lazy { AndroidPlatform.store(app) }
    override fun isOnline() = AndroidPlatform.isOnline(app)

    override val versionName: String by lazy {
        runCatching { app.packageManager.getPackageInfo(app.packageName, 0).versionName }.getOrNull() ?: ""
    }
    override val deviceLine: String
        get() = "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})"
    override val deviceName: String
        get() = runCatching { Settings.Global.getString(app.contentResolver, "device_name") }.getOrNull()
            ?: Build.MODEL ?: "Your TV"

    override fun localIp(): String? {
        runCatching {
            val cm = app.getSystemService(ConnectivityManager::class.java)
            val lp = cm.getLinkProperties(cm.activeNetwork)
            lp?.linkAddresses?.map { it.address }
                ?.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
                ?.hostAddress?.let { return it }
        }
        return Net.fromInterfaces()
    }

    override fun readAsset(name: String): String? =
        runCatching { app.assets.open(name).bufferedReader().use { it.readText() } }.getOrNull()

    override fun exit() { activity?.get()?.finish() }

    override val selfUpdates = true
    override fun installedBuild() = AndroidUpdates.installedBuild(app)
    override fun updateFile() = AndroidUpdates.apkFile(app)
    override fun canInstall() = AndroidUpdates.canInstall(app)
    override fun openInstallPermission() = AndroidUpdates.openInstallPermission(app)
    override fun launchInstaller() = AndroidUpdates.launchInstaller(app)

    // ---- audio (3.2) ----
    override val audioPassthrough = true

    override fun applyAudio(output: String, delayMs: Int) {
        val rebuild = com.sparky.iptv.player.ExoEngine.audioOutput != output
        com.sparky.iptv.player.ExoEngine.audioOutput = output
        com.sparky.iptv.player.ExoEngine.audioDelayMs = delayMs
        // The renderers are made with the player: a new Audio output needs a new player (the next stream builds it).
        if (rebuild && com.sparky.iptv.player.PlayerHolder.current() != null) com.sparky.iptv.player.PlayerHolder.release()
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    @Suppress("DEPRECATION")
    override fun audioReport(): List<String> {
        val caps = runCatching { androidx.media3.exoplayer.audio.AudioCapabilities.getCapabilities(app) }.getOrNull()
        val names = listOf(
            androidx.media3.common.C.ENCODING_AC3 to "Dolby Digital",
            androidx.media3.common.C.ENCODING_E_AC3 to "Dolby Digital Plus",
            androidx.media3.common.C.ENCODING_E_AC3_JOC to "Atmos (DD+)",
            androidx.media3.common.C.ENCODING_DTS to "DTS",
            androidx.media3.common.C.ENCODING_DTS_HD to "DTS-HD",
            androidx.media3.common.C.ENCODING_DOLBY_TRUEHD to "TrueHD",
        )
        val accepted = names.filter { caps?.supportsEncoding(it.first) == true }.map { it.second }
        val out = mutableListOf(
            "HDMI accepts: " + (accepted.joinToString(", ").ifEmpty { "stereo / PCM only" }) +
                (caps?.maxChannelCount?.let { " · up to $it channels" } ?: ""),
            "Audio output: " + (if (com.sparky.iptv.player.ExoEngine.audioOutput == "decode") "Always decode" else "Automatic (passthrough)") +
                " · delay ${com.sparky.iptv.player.ExoEngine.audioDelayMs} ms",
            "Software decoder (FFmpeg): " + if (com.sparky.iptv.player.ExoEngine.ffmpegAvailable()) "included" else "not in this build",
            "Playing now: " + (com.sparky.iptv.player.ExoEngine.currentAudio ?: "—"),
        )
        if (accepted.isEmpty() && Build.MODEL.contains("SHIELD", ignoreCase = true)) {
            out += "Tip: on the SHIELD, set Settings → Device Preferences → Display & Sound → Advanced → Audio passthrough to Auto"
        }
        return out
    }

    // ---- picture-in-picture (3.2) ----
    override val pipSupported: Boolean
        get() = Build.VERSION.SDK_INT >= 26 && app.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)

    override val pipMenuLabel: String? get() = if (pipSupported) "Picture-in-picture" else null

    override fun enterPip(): Boolean =
        (activity?.get() as? com.sparky.iptv.MainActivity)?.enterPip() == true
}
