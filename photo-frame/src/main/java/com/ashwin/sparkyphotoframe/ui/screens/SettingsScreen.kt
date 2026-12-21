package com.ashwin.sparkyphotoframe.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import com.ashwin.sparkyphotoframe.BuildConfig
import com.ashwin.sparkyphotoframe.data.Settings
import com.ashwin.sparkyphotoframe.data.SetSummary
import androidx.compose.ui.platform.LocalContext
import com.ashwin.sparkyphotoframe.data.SlideshowPrefs
import com.ashwin.sparkyphotoframe.data.Transition
import com.ashwin.sparkyphotoframe.ui.components.ConfirmOverlay
import com.ashwin.sparkyphotoframe.ui.components.ScreenFrame
import com.ashwin.sparkyphotoframe.ui.components.SettingRow

@Composable
fun SettingsScreen(
    bytesUsed: Long,
    limitGb: Int,
    updateStatus: String?,
    onRefresh: () -> Unit,
    onNextLimit: () -> Unit,
    onCheckUpdate: () -> Unit,
    onDiagnostics: () -> Unit,
    onClearAll: () -> Unit,
    onSignOut: () -> Unit,
    slideshow: SlideshowPrefs,
    onSlideshow: (SlideshowPrefs) -> Unit,
    sets: List<SetSummary> = emptyList(),
) {
    val ctx = LocalContext.current
    var confirmSignOut by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { onRefresh(); runCatching { first.requestFocus() } }
    Box(Modifier.fillMaxSize()) {
        ScreenFrame(title = "Settings") {
            LazyColumn(Modifier.width(900.dp).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    val c = Settings.SECONDS_CHOICES
                    val label = if (slideshow.seconds >= 60) "1 minute" else "${slideshow.seconds} seconds"
                    SettingRow("Time per photo", label, {
                        onSlideshow(slideshow.copy(seconds = c[(c.indexOf(slideshow.seconds) + 1) % c.size]))
                    }, Modifier.focusRequester(first))
                }
                item {
                    SettingRow("Photo size", if (slideshow.fill) "Fill the screen (edges cropped)" else "Fit (whole photo)", {
                        onSlideshow(slideshow.copy(fill = !slideshow.fill))
                    })
                }
                item {
                    val t = Transition.entries
                    SettingRow("Transition", slideshow.transition.label, {
                        onSlideshow(slideshow.copy(transition = t[(slideshow.transition.ordinal + 1) % t.size]))
                    })
                }
                item {
                    SettingRow("Always shuffle", if (slideshow.alwaysShuffle) "On" else "Off", {
                        onSlideshow(slideshow.copy(alwaysShuffle = !slideshow.alwaysShuffle))
                    })
                }
                item {
                    SettingRow("Show clock", if (slideshow.showClock) "On" else "Off", {
                        onSlideshow(slideshow.copy(showClock = !slideshow.showClock))
                    })
                }
                item {
                    SettingRow("Show photo date", if (slideshow.showDate) "On" else "Off", {
                        onSlideshow(slideshow.copy(showDate = !slideshow.showDate))
                    })
                }
                item {
                    // Cycles: All slideshows, then each slideshow by name.
                    val ids = listOf(-1L) + sets.map { it.id }
                    val cur = slideshow.screensaverSetId.takeIf { it in ids } ?: -1L
                    val name = if (cur < 0) "All slideshows, shuffled" else sets.first { it.id == cur }.name
                    SettingRow("Screensaver plays", name, {
                        onSlideshow(slideshow.copy(screensaverSetId = ids[(ids.indexOf(cur) + 1) % ids.size]))
                    })
                }
                item {
                    SettingRow("Turn on the screensaver", "Opens the TV's screensaver settings", {
                        val opened = runCatching {
                            ctx.startActivity(
                                android.content.Intent(android.provider.Settings.ACTION_DREAM_SETTINGS)
                                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }.isSuccess
                        if (!opened) android.widget.Toast.makeText(
                            ctx, "This TV has no screensaver menu. See the setup guide for the one-time command.",
                            android.widget.Toast.LENGTH_LONG,
                        ).show()
                    })
                }
                item { SettingRow("Storage used", "${mb(bytesUsed)} of $limitGb GB", onRefresh) }
                item { SettingRow("Storage limit", "$limitGb GB  (press to change)", onNextLimit) }
                item { SettingRow("Delete all slideshows", "Frees all space; photos stay in Google Photos", { confirmClear = true }) }
                item { SettingRow("Check for update", updateStatus ?: "", onCheckUpdate) }
                item { SettingRow("Version", BuildConfig.VERSION_NAME, onCheckUpdate) }
                item { SettingRow("Diagnostics", "Log for troubleshooting", onDiagnostics) }
                item { SettingRow("Sign out", "Also deletes all slideshows on this TV", { confirmSignOut = true }) }
            }
        }
        if (confirmClear) {
            ConfirmOverlay(
                title = "Delete all slideshows?",
                message = "Every slideshow and its photos are removed from this TV. Your photos stay in Google Photos.",
                confirmText = "Delete all",
                onConfirm = { confirmClear = false; onClearAll() },
                onCancel = { confirmClear = false },
            )
        }
        if (confirmSignOut) {
            ConfirmOverlay(
                title = "Sign out?",
                message = "This removes Google access and deletes every slideshow on this TV. Your photos stay in Google Photos.",
                confirmText = "Sign out",
                onConfirm = { confirmSignOut = false; onSignOut() },
                onCancel = { confirmSignOut = false },
            )
        }
    }
}
