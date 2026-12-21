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
import com.ashwin.sparkyphotoframe.data.AccessTokens
import com.ashwin.sparkyphotoframe.data.AppLog
import com.ashwin.sparkyphotoframe.data.PickerApi
import com.ashwin.sparkyphotoframe.data.PhoneSignIn
import com.ashwin.sparkyphotoframe.data.SelfUpdate
import com.ashwin.sparkyphotoframe.data.SetSummary
import com.ashwin.sparkyphotoframe.data.Settings
import com.ashwin.sparkyphotoframe.data.TokenStore
import com.ashwin.sparkyphotoframe.domain.DownloadWorker
import com.ashwin.sparkyphotoframe.domain.Library
import com.ashwin.sparkyphotoframe.ui.components.qrBitmap
import kotlinx.coroutines.delay
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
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

/** Picking photos on the phone for a new or existing set. */
sealed interface PickState {
    data object Starting : PickState
    data class Waiting(val qr: ImageBitmap) : PickState
    data object Reading : PickState
    data class Failed(val message: String) : PickState
    data class Done(val setId: Long) : PickState
}

/** Why the TV is asking which sets to delete, and what happens after. */
sealed interface SpacePurpose {
    /** New photos were picked and need room. */
    data class Pick(val photoCount: Int) : SpacePurpose
    /** The storage limit is being lowered below what is used. */
    data class Limit(val newGb: Int) : SpacePurpose
    /** Downloads stopped at the limit. */
    data object Resume : SpacePurpose
}

/** The question "which sets should be deleted to make room?". Nothing is deleted until answered. */
data class SpaceAsk(val needBytes: Long, val excludeSetId: Long?, val purpose: SpacePurpose)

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
    var pick by mutableStateOf<PickState>(PickState.Starting)
        private set
    var space by mutableStateOf<SpaceAsk?>(null)
        private set

    val sets: StateFlow<List<SetSummary>> =
        frame.library.sets.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val slideshow: StateFlow<com.ashwin.sparkyphotoframe.data.SlideshowPrefs> =
        frame.settings.slideshow.stateIn(viewModelScope, SharingStarted.Eagerly, com.ashwin.sparkyphotoframe.data.SlideshowPrefs())
    val storageLimitGb: StateFlow<Int> =
        frame.settings.storageLimitGb.stateIn(viewModelScope, SharingStarted.Eagerly, Settings.DEFAULT_LIMIT_GB)

    private var signInJob: Job? = null
    private var pickJob: Job? = null
    private var pickTarget: Long? = null
    private var picked: Pair<String, List<PickerApi.Item>>? = null
    private val api = PickerApi({ AccessTokens.get(ctx) })
    private var pendingUpdate: File? = null

    init {
        AppLog.add("Started ${BuildConfig.VERSION_NAME}, channel ${SelfUpdate.TAG}, Web client …${BuildConfig.WEB_CLIENT_ID.substringBefore('.').takeLast(8)}")
        AppLog.add(if (signedIn) "Signed in (stored)" else "Not signed in")
        refreshStorage()
        if (signedIn) DownloadWorker.start(app)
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
        AccessTokens.clear()
        frame.library.deleteEverything()
        frame.settings.clear()
        signedIn = false
        busy = false
        refreshStorage()
        AppLog.add("Signed out; all slideshows deleted")
        done()
    }

    // ---- picking photos

    /** Opens a Google Photos Picker session and waits for the phone. [target] is null for a new set. */
    fun startPick(target: Long?) {
        pickJob?.cancel()
        pickTarget = target
        picked = null
        pick = PickState.Starting
        pickJob = viewModelScope.launch {
            var sessionId: String? = null
            try {
                val s = api.createSession()
                sessionId = s.id
                pick = PickState.Waiting(qrBitmap(s.pickerUri))
                AppLog.add("Pick: session open, waiting for the phone")
                val deadline = System.currentTimeMillis() + (s.timeoutSec * 1000).toLong()
                var cur = s
                while (!cur.mediaItemsSet) {
                    if (System.currentTimeMillis() > deadline) throw java.io.IOException("timed out")
                    delay((cur.pollIntervalSec.coerceIn(2.0, 15.0) * 1000).toLong())
                    cur = api.getSession(s.id)
                }
                pick = PickState.Reading
                val items = api.listItems(s.id).filter { it.type != "VIDEO" }
                AppLog.add("Pick: ${items.size} photos picked")
                if (items.isEmpty()) {
                    api.deleteSession(s.id)
                    pick = PickState.Failed("No photos were picked. Videos aren't supported yet.")
                    return@launch
                }
                picked = s.id to items
                sessionId = null // kept open: the downloader needs it
                val need = spaceNeeded(items.size)
                if (need > 0) {
                    space = SpaceAsk(need, pickTarget, SpacePurpose.Pick(items.size))
                } else {
                    commitPick()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                AppLog.add("Pick failed: ${e.javaClass.simpleName}: ${e.message}")
                pick = PickState.Failed(
                    if (e.message == "timed out") "Picking took too long. Try again."
                    else "Couldn't get the photos: ${e.message}"
                )
            } finally {
                sessionId?.let { id -> withContext(NonCancellable) { api.deleteSession(id) } }
            }
        }
    }

    /** Ready for the next pick (after leaving the pick screen). */
    fun resetPick() {
        if (pick is PickState.Done || pick is PickState.Failed) pick = PickState.Starting
    }

    /** Back on the pick screen: stop waiting and close the Picker session. */
    fun cancelPick() {
        pickJob?.cancel()
        val p = picked
        picked = null
        if (p != null && pick !is PickState.Done) {
            viewModelScope.launch { withContext(NonCancellable) { api.deleteSession(p.first) } }
        }
        if (space?.purpose is SpacePurpose.Pick) space = null
        pick = PickState.Starting
    }

    /** True when no pick is in progress, so the pick screen should start one. */
    val pickIdle: Boolean get() = pick is PickState.Starting && pickJob?.isActive != true

    private suspend fun commitPick() {
        val (sessionId, items) = picked ?: return
        val setId = pickTarget ?: frame.library.createSet()
        val n = frame.library.queue(setId, sessionId, items)
        AppLog.add("Pick: $n photos queued for set $setId")
        if (n == 0) api.deleteSession(sessionId)
        picked = null
        DownloadWorker.start(ctx)
        pick = PickState.Done(setId)
    }

    /** Bytes that must be freed before [newPhotos] more photos fit (0 if they fit). */
    private suspend fun spaceNeeded(newPhotos: Int): Long {
        val used = frame.library.bytesUsed()
        val queued = frame.db.photos().pendingCount()
        val limit = Library.limitBytes(storageLimitGb.value)
        return (used + (queued + newPhotos) * Library.ESTIMATED_PHOTO_BYTES - limit).coerceAtLeast(0)
    }

    // ---- making room (always asks first)

    /** Downloads stopped at the limit: ask which sets to delete so they can carry on. */
    fun askToResume(setId: Long) = viewModelScope.launch {
        val need = spaceNeeded(0).coerceAtLeast(Library.ESTIMATED_PHOTO_BYTES)
        space = SpaceAsk(need, setId, SpacePurpose.Resume)
    }

    /** The user chose these sets on the "make room" screen. */
    fun freeSpace(ids: List<Long>) = viewModelScope.launch {
        val ask = space ?: return@launch
        busy = true
        ids.forEach { frame.library.deleteSet(it) }
        AppLog.add("Make room: deleted ${ids.size} sets")
        space = null
        busy = false
        refreshStorage()
        when (val p = ask.purpose) {
            is SpacePurpose.Pick -> commitPick()
            is SpacePurpose.Limit -> { frame.settings.setStorageLimitGb(p.newGb); DownloadWorker.start(ctx) }
            SpacePurpose.Resume -> DownloadWorker.start(ctx)
        }
    }

    /** "Cancel" on the make-room screen: nothing is deleted. */
    fun cancelSpace() {
        val ask = space ?: return
        space = null
        if (ask.purpose is SpacePurpose.Pick) {
            cancelPick()
            pick = PickState.Failed("Nothing was downloaded. Free up space or raise the storage limit, then try again.")
        }
    }

    // ---- playing

    /** Makes one photo the set's cover on Home. */
    fun setCover(setId: Long, photoId: Long, done: () -> Unit) = viewModelScope.launch {
        frame.db.sets().setCover(setId, photoId)
        done()
    }

    /** Remembers when a set was last played (Make room suggests the least recently played first). */
    fun markPlayed(setId: Long) = viewModelScope.launch {
        frame.db.sets().markPlayed(setId, System.currentTimeMillis())
    }

    suspend fun photosIn(setId: Long) = frame.db.photos().photosIn(setId)

    // ---- sets and storage

    fun rename(id: Long, name: String, done: () -> Unit) = viewModelScope.launch {
        if (name.isNotBlank()) frame.library.rename(id, name)
        done()
    }

    fun setSlideshow(p: com.ashwin.sparkyphotoframe.data.SlideshowPrefs) = viewModelScope.launch { frame.settings.setSlideshow(p) }

    /** Deletes every set after the user confirmed. */
    fun clearAll() = viewModelScope.launch {
        frame.library.deleteEverything()
        AppLog.add("Cleared all slideshows")
        refreshStorage()
    }

    fun deleteSet(id: Long, done: () -> Unit) = viewModelScope.launch {
        frame.library.deleteSet(id)
        AppLog.add("Deleted set $id")
        refreshStorage()
        done()
    }

    fun refreshStorage() {
        viewModelScope.launch { bytesUsed = frame.library.bytesUsed() }
    }

    /**
     * Moves to the next storage limit choice (1, 2, 4, 8 GB). Going below what is already used
     * asks which sets to delete first; Cancel keeps the old limit.
     */
    fun nextStorageLimit() = viewModelScope.launch {
        val choices = Settings.LIMIT_CHOICES_GB
        val next = choices[(choices.indexOf(storageLimitGb.value) + 1) % choices.size]
        val used = frame.library.bytesUsed()
        bytesUsed = used
        val over = used - Library.limitBytes(next)
        if (over > 0) {
            space = SpaceAsk(over, null, SpacePurpose.Limit(next))
        } else {
            frame.settings.setStorageLimitGb(next)
            DownloadWorker.start(ctx)
        }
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
                updateStatus = "Allow installs from Sparky Photo Gallery, then press Back"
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
