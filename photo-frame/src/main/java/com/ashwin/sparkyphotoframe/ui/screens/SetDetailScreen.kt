package com.ashwin.sparkyphotoframe.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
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
import androidx.tv.material3.Text
import com.ashwin.sparkyphotoframe.data.SetSummary
import com.ashwin.sparkyphotoframe.ui.components.CARD_H
import com.ashwin.sparkyphotoframe.ui.components.CARD_W
import com.ashwin.sparkyphotoframe.ui.components.ConfirmOverlay
import com.ashwin.sparkyphotoframe.ui.components.CoverCard
import com.ashwin.sparkyphotoframe.ui.components.FrameButton
import com.ashwin.sparkyphotoframe.ui.components.FrameColors
import com.ashwin.sparkyphotoframe.ui.components.FrameSizes
import com.ashwin.sparkyphotoframe.ui.components.ScreenFrame

/** One set: Play, Shuffle play, Add photos, Rename, Delete, and download progress.  */
@Composable
fun SetDetailScreen(
    set: SetSummary?,
    storageFull: Boolean,
    onPlay: (shuffle: Boolean) -> Unit,
    onAdd: () -> Unit,
    onRename: () -> Unit,
    onChooseCover: () -> Unit,
    onMakeRoom: () -> Unit,
    onTick: () -> Unit,
    onDelete: () -> Unit,
) {
    var confirmDelete by remember { mutableStateOf(false) }
    val play = remember { FocusRequester() }
    LaunchedEffect(set != null) { runCatching { play.requestFocus() } }
    // While photos are downloading, keep the storage figure fresh so "storage full" shows promptly.
    LaunchedEffect(set?.pendingCount ?: 0) { onTick() }
    Box(Modifier.fillMaxSize()) {
        ScreenFrame(title = set?.name ?: "Slideshow") {
            if (set == null) {
                Text("This slideshow was deleted.", fontSize = FrameSizes.Body, color = FrameColors.TextDim)
                return@ScreenFrame
            }
            Row {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CoverCard(title = "${set.photoCount} photos", subtitle = mb(set.bytes), coverPath = set.coverPath, onClick = { onPlay(false) },
                        modifier = Modifier.width(CARD_W).height(CARD_H + 64.dp))
                    if (set.pendingCount > 0) {
                        if (storageFull) {
                            Text("${set.pendingCount} photos waiting: storage is full", fontSize = FrameSizes.Body, color = FrameColors.Danger)
                            FrameButton("Make room", onMakeRoom, Modifier.width(320.dp))
                        } else {
                            Text("Downloading… ${set.pendingCount} to go", fontSize = FrameSizes.Body, color = FrameColors.Accent)
                        }
                    }
                }
                Spacer(Modifier.width(48.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FrameButton("Play", { onPlay(false) }, Modifier.width(320.dp).focusRequester(play))
                    FrameButton("Shuffle play", { onPlay(true) }, Modifier.width(320.dp))
                    FrameButton("Add photos", onAdd, Modifier.width(320.dp))
                    FrameButton("Rename", onRename, Modifier.width(320.dp))
                    FrameButton("Choose cover", onChooseCover, Modifier.width(320.dp), enabled = set.photoCount > 0)
                    FrameButton("Delete", { confirmDelete = true }, Modifier.width(320.dp), danger = true)
                }
            }
        }
        if (confirmDelete && set != null) {
            ConfirmOverlay(
                title = "Delete \"${set.name}\"?",
                message = "Its ${set.photoCount} photos are removed from this TV. They stay in Google Photos.",
                confirmText = "Delete",
                onConfirm = { confirmDelete = false; onDelete() },
                onCancel = { confirmDelete = false },
            )
        }
    }
}

fun mb(bytes: Long): String = when {
    bytes >= 1L shl 30 -> "%.1f GB".format(bytes / (1L shl 30).toDouble())
    else -> "%.0f MB".format(bytes / (1L shl 20).toDouble())
}
