package com.ashwin.sparkyphotoframe.ui

import android.service.dreams.DreamService
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.ashwin.sparkyphotoframe.FrameApp
import com.ashwin.sparkyphotoframe.data.Photo
import com.ashwin.sparkyphotoframe.data.SlideshowPrefs
import com.ashwin.sparkyphotoframe.ui.components.FrameTheme
import com.ashwin.sparkyphotoframe.ui.screens.PlayerScreen

/**
 * The TV screensaver ("Daydream"). When the TV is idle it plays your slideshows: the one chosen
 * in Settings, or all of them shuffled together. Any button on the remote ends it.
 *
 * DreamService isn't a lifecycle owner, so this class provides the lifecycle and saved state
 * that Compose needs.
 */
class FrameDream : DreamService(), LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val saved = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = saved.savedStateRegistry

    override fun onCreate() {
        super.onCreate()
        saved.performRestore(null)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        isScreenBright = true
        val app = application as FrameApp
        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@FrameDream)
            setViewTreeSavedStateRegistryOwner(this@FrameDream)
            setContent {
                val prefs by app.settings.slideshow.collectAsState(initial = null)
                FrameTheme {
                    Box(Modifier.fillMaxSize().background(Color.Black)) {
                        val p = prefs
                        if (p != null) {
                            val all = p.screensaverSetId < 0
                            PlayerScreen(
                                title = "",
                                shuffle = all || p.alwaysShuffle,
                                prefs = p,
                                interactive = false,
                                load = { photosFor(app, p) },
                            )
                        }
                    }
                }
            }
        }
        window?.decorView?.let {
            it.setViewTreeLifecycleOwner(this)
            it.setViewTreeSavedStateRegistryOwner(this)
        }
        setContentView(view)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onDreamingStopped() {
        registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        super.onDreamingStopped()
    }

    override fun onDestroy() {
        registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        super.onDestroy()
    }

    private suspend fun photosFor(app: FrameApp, p: SlideshowPrefs): List<Photo> {
        val photos = app.db.photos()
        val chosen = p.screensaverSetId
        if (chosen >= 0) {
            val list = photos.photosIn(chosen)
            if (list.isNotEmpty()) return list
        }
        return photos.allPhotos() // chosen set deleted or empty: fall back to everything
    }
}
