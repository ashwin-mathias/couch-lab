package com.ashwin.sparkyphotoframe.data

import android.content.Context
import com.ashwin.sparkyphotoframe.BuildConfig
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * User-triggered self-update from this repo's GitHub Releases, modelled on Sparky IPTV's updater.
 * The photo frame uses its own release tags, so it never touches the IPTV app's "latest" release.
 *
 * Safety checks before Android's installer is opened:
 * 1. The APK link must be in this repo's photo-frame release.
 * 2. The file's SHA-256 must match the checksum published with it.
 * 3. The APK must be signed with the same certificate as the installed app.
 */
object SelfUpdate {
    /** "photo-frame-latest" for builds from main, "photo-frame-test" for test builds from a branch. */
    val TAG: String = BuildConfig.RELEASE_TAG
    private val RELEASE = "https://api.github.com/repos/ashwin-mathias/couch-lab/releases/tags/$TAG"
    private val TRUSTED_PREFIX = "https://github.com/ashwin-mathias/couch-lab/releases/download/$TAG/"
    const val APK_NAME = "sparky-photo-frame.apk"

    data class Info(val build: Int, val apkUrl: String, val sha256: String)

    @Suppress("DEPRECATION")
    fun installedBuild(ctx: Context): Int {
        val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        return if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode.toInt() else pi.versionCode
    }

    /** The newer build, or null if this is already the newest. */
    suspend fun check(ctx: Context): Info? = withContext(Dispatchers.IO) {
        val o = JSONObject(get(RELEASE))
        val build = Regex("build (\\d+)").find(o.optString("name"))?.groupValues?.get(1)?.toIntOrNull()
            ?: throw IOException("The release has no build number")
        var apk: String? = null
        var sha: String? = null
        val assets = o.optJSONArray("assets")
        if (assets != null) for (i in 0 until assets.length()) {
            val a = assets.getJSONObject(i)
            val link = a.optString("browser_download_url")
            if (!link.startsWith(TRUSTED_PREFIX)) continue
            when (a.optString("name")) {
                APK_NAME -> apk = link
                "$APK_NAME.sha256" -> sha = link
            }
        }
        val installed = installedBuild(ctx)
        AppLog.add("Update check: installed build $installed, newest build $build")
        if (apk == null || build <= installed) return@withContext null
        val digest = Regex("^[0-9a-fA-F]{64}").find(get(sha ?: throw IOException("No checksum published")).trim())?.value
            ?: throw IOException("Checksum file is unreadable")
        Info(build, apk, digest)
    }

    fun apkFile(ctx: Context) = File(File(ctx.cacheDir, "updates"), APK_NAME)

    /** Downloads the APK and runs checks 2 and 3. Throws if any check fails. */
    suspend fun download(ctx: Context, info: Info): File = withContext(Dispatchers.IO) {
        val f = apkFile(ctx)
        f.parentFile?.mkdirs()
        Net.github.newCall(Request.Builder().url(info.apkUrl).build()).execute().use { r ->
            if (!r.isSuccessful) throw IOException("Download failed: HTTP ${r.code}")
            r.body!!.byteStream().use { inp -> f.outputStream().use { inp.copyTo(it) } }
        }
        if (!sha256(f).equals(info.sha256, ignoreCase = true)) {
            f.delete(); throw IOException("Checksum doesn't match; update not installed")
        }
        if (!sameSigner(ctx, f)) {
            f.delete(); throw IOException("The update isn't signed with this app's key; not installed")
        }
        f
    }

    fun canInstall(ctx: Context) = ctx.packageManager.canRequestPackageInstalls()

    fun openInstallPermission(ctx: Context) {
        ctx.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun launchInstaller(ctx: Context, f: File) {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        ctx.startActivity(
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun get(url: String): String =
        Net.github.newCall(Request.Builder().url(url).header("Accept", "application/vnd.github+json").build()).execute().use { r ->
            if (!r.isSuccessful) throw IOException("GitHub HTTP ${r.code}")
            r.body!!.string()
        }

    private fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { inp ->
            val buf = ByteArray(64 * 1024)
            while (true) { val n = inp.read(buf); if (n < 0) break; md.update(buf, 0, n) }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    @Suppress("DEPRECATION")
    private fun signers(pi: PackageInfo?): Set<String> {
        if (pi == null) return emptySet()
        val sigs = if (Build.VERSION.SDK_INT >= 28) {
            pi.signingInfo?.let { if (it.hasMultipleSigners()) it.apkContentsSigners else it.signingCertificateHistory }
        } else pi.signatures
        return sigs.orEmpty().map { s ->
            MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
        }.toSet()
    }

    @Suppress("DEPRECATION")
    private fun sameSigner(ctx: Context, apk: File): Boolean {
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
        val mine = signers(ctx.packageManager.getPackageInfo(ctx.packageName, flags))
        val theirs = signers(ctx.packageManager.getPackageArchiveInfo(apk.path, flags))
        val pkgOk = ctx.packageManager.getPackageArchiveInfo(apk.path, 0)?.packageName == ctx.packageName
        return pkgOk && mine.isNotEmpty() && mine == theirs
    }
}
