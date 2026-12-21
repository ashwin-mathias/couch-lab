package com.ashwin.sparkyphotoframe.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ashwin.sparkyphotoframe.BuildConfig
import com.ashwin.sparkyphotoframe.FrameApp
import com.ashwin.sparkyphotoframe.data.AppLog
import com.ashwin.sparkyphotoframe.data.PhoneSignIn
import com.ashwin.sparkyphotoframe.data.SelfUpdate
import com.ashwin.sparkyphotoframe.data.SetSummary
import com.ashwin.sparkyphotoframe.data.Settings
import com.ashwin.sparkyphotoframe.data.TokenStore
import com.ashwin.sparkyphotoframe.ui.components.qrBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

/** Sign-in on the TV: idle, waiting for the phone (with its QR code), or a problem to show. */
sealed interface SignInState {
    data object Idle : SignInState
    data class Waiting(val qr: ImageBitmap) : SignInState
    data class Failed(val message: String) : SignInState
}

/**
 * The app's state and actions, shared by all screens. Screens only draw what is here and call
 * these functions; the work happens in data/ and domain/.
 */
class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val frame = app as FrameApp
    private val ctx get() = getApplication<Application>()

    var signedIn by mutableStateOf(TokenStore.load(app) != null)
        private set
    var signIn by mutableStateOf<SignInState>(SignInState.Idle)
        private set
    var bytesUsed by mutableStateOf(0L)
        private set
    var updateStatus by mutableStateOf<String?>(null)
        private set
    var busy by mutableStateOf(false)
        private set

    val sets: StateFlow<List<SetSummary>> =
        frame.library.sets.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val storageLimitGb: StateFlow<Int> =
        frame.settings.storageLimitGb.stateIn(viewModelScope, SharingStarted.Eagerly, Settings.DEFAULT_LIMIT_GB)

    private var signInJob: Job? = null
    private var pendingUpdate: File? = null

    init {
        AppLog.add("Started ${BuildConfig.VERSION_NAME}, channel ${SelfUpdate.TAG}, Web client …${BuildConfig.WEB_CLIENT_ID.substringBefore('.').takeLast(8)}")
        AppLog.add(if (signedIn) "Signed in (stored)" else "Not signed in")
        refreshStorage()
    }

    // ---- sign-in

    fun startSignIn() {
        signInJob?.cancel()
        signInJob = viewModelScope.launch {
            try {
                val p = PhoneSignIn.start()
                signIn = SignInState.Waiting(qrBitmap(p.authUrl))
                AppLog.add("Sign-in: waiting for the phone (TV at ${p.tvAddress})")
                PhoneSignIn.finish(p, ctx)
                signedIn = true
                signIn = SignInState.Idle
                AppLog.add("Sign-in: done")
            } catch (e: CancellationException) {
                signIn = SignInState.Idle
                throw e
            } catch (e: Throwable) {
                AppLog.add("Sign-in failed: ${e.javaClass.simpleName}: ${e.message}")
                signIn = SignInState.Failed(friendly(e))
            } finally {
                PhoneSignIn.cancel()
            }
        }
    }

    fun cancelSignIn() {
        PhoneSignIn.cancel()
        signInJob?.cancel()
        signIn = SignInState.Idle
    }

    /** Revokes access at Google, then deletes the sign-in, every set and the settings. */
    fun signOut(done: () -> Unit) = viewModelScope.launch {
        busy = true
        runCatching { PhoneSignIn.signOut(ctx) }.onFailure { AppLog.add("Sign out: ${it.message}") }
        frame.library.deleteEverything()
        frame.settings.clear()
        signedIn = false
        busy = false
        refreshStorage()
        AppLog.add("Signed out; all slideshows deleted")
        done()
    }

    // ---- sets and storage

    fun deleteSet(id: Long, done: () -> Unit) = viewModelScope.launch {
        frame.library.deleteSet(id)
        AppLog.add("Deleted set $id")
        refreshStorage()
        done()
    }

    fun refreshStorage() {
        viewModelScope.launch { bytesUsed = frame.library.bytesUsed() }
    }

    /** Moves to the next storage limit choice (1, 2, 4, 8 GB). The ask-before-deleting rule comes with M2. */
    fun nextStorageLimit() = viewModelScope.launch {
        val choices = Settings.LIMIT_CHOICES_GB
        val next = choices[(choices.indexOf(storageLimitGb.value) + 1) % choices.size]
        frame.settings.setStorageLimitGb(next)
    }

    // ---- updates

    fun checkForUpdate() = viewModelScope.launch {
        busy = true
        try {
            updateStatus = "Checking…"
            val info = SelfUpdate.check(ctx)
            if (info == null) {
                updateStatus = "You have the newest version"
                return@launch
            }
            updateStatus = "Downloading build ${info.build}…"
            val f = SelfUpdate.download(ctx, info)
            updateStatus = "Installing build ${info.build}…"
            if (SelfUpdate.canInstall(ctx)) SelfUpdate.launchInstaller(ctx, f)
            else {
                pendingUpdate = f
                updateStatus = "Allow installs from Sparky Photo Frame, then press Back"
                SelfUpdate.openInstallPermission(ctx)
            }
        } catch (e: Throwable) {
            AppLog.add("Update failed: ${e.message}")
            updateStatus = "Update failed: ${e.message}"
        } finally {
            busy = false
        }
    }

    /** Back from the "install unknown apps" setting: carry on with the update. */
    fun onResume() {
        val f = pendingUpdate ?: return
        if (SelfUpdate.canInstall(ctx)) {
            pendingUpdate = null
            SelfUpdate.launchInstaller(ctx, f)
        }
    }

    private fun friendly(e: Throwable): String = when {
        e.message?.contains("home network") == true -> "The TV isn't connected to Wi-Fi or Ethernet."
        e.message?.contains("timed out") == true -> "Sign-in took too long. Try again."
        e.message?.contains("cancelled on the phone") == true -> "Sign-in was cancelled on the phone."
        else -> "Sign-in didn't work: ${e.message}"
    }
}
