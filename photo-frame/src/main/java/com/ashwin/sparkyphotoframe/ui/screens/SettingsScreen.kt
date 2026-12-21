package com.ashwin.sparkyphotoframe.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
) {
    var confirmSignOut by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { onRefresh(); runCatching { first.requestFocus() } }
    Box(Modifier.fillMaxSize()) {
        ScreenFrame(title = "Settings") {
            LazyColumn(Modifier.width(900.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item { SettingRow("Storage used", "${mb(bytesUsed)} of $limitGb GB", onRefresh, Modifier.focusRequester(first)) }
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
