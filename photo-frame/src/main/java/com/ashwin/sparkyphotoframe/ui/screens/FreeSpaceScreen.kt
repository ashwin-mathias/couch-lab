package com.ashwin.sparkyphotoframe.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.ashwin.sparkyphotoframe.data.SetSummary
import com.ashwin.sparkyphotoframe.ui.SpaceAsk
import com.ashwin.sparkyphotoframe.ui.SpacePurpose
import com.ashwin.sparkyphotoframe.ui.components.FrameButton
import com.ashwin.sparkyphotoframe.ui.components.FrameColors
import com.ashwin.sparkyphotoframe.ui.components.FrameSizes
import com.ashwin.sparkyphotoframe.ui.components.SettingRow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * "Make room": the sets, least recently played first, each with its size. The user ticks the ones
 * to delete. Nothing is deleted until they press Delete; Cancel or Back deletes nothing.
 */
@Composable
fun FreeSpaceScreen(ask: SpaceAsk, allSets: List<SetSummary>, onDelete: (List<Long>) -> Unit, onCancel: () -> Unit) {
    BackHandler(onBack = onCancel)
    val sets = remember(allSets, ask) {
        allSets.filter { it.id != ask.excludeSetId }.sortedBy { it.lastPlayedAt ?: it.updatedAt }
    }
    var chosen by remember(ask) { mutableStateOf(setOf<Long>()) }
    val freed = sets.filter { it.id in chosen }.sumOf { it.bytes }
    val enough = freed >= ask.needBytes
    val possible = sets.sumOf { it.bytes } >= ask.needBytes
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }

    val why = when (val p = ask.purpose) {
        is SpacePurpose.Pick -> "Your ${p.photoCount} new photos need about ${mb(ask.needBytes)} more than your storage limit allows."
        is SpacePurpose.Limit -> "A ${p.newGb} GB limit is ${mb(ask.needBytes)} less than this TV already uses."
        SpacePurpose.Resume -> "Downloads stopped at your storage limit."
    }
    val dateFmt = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }

    Box(Modifier.fillMaxSize().background(FrameColors.Background).padding(48.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Make room", fontSize = FrameSizes.Title, color = FrameColors.Text)
            Text(
                "$why Choose slideshows to delete from this TV. Your photos stay in Google Photos.",
                fontSize = FrameSizes.Body, color = FrameColors.TextDim, modifier = Modifier.width(1100.dp),
            )
            Row(Modifier.fillMaxWidth()) {
                LazyColumn(Modifier.width(900.dp).height(440.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(sets, key = { it.id }) { s ->
                        val on = s.id in chosen
                        val played = s.lastPlayedAt?.let { "played ${dateFmt.format(Date(it))}" } ?: "added ${dateFmt.format(Date(s.updatedAt))}"
                        SettingRow(
                            label = (if (on) "✓  " else "○  ") + s.name,
                            value = "${s.photoCount} photos · ${mb(s.bytes)} · $played",
                            onClick = { chosen = if (on) chosen - s.id else chosen + s.id },
                            modifier = if (s.id == sets.first().id) Modifier.focusRequester(first) else Modifier,
                        )
                    }
                }
                Column(Modifier.padding(start = 40.dp), verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.Start) {
                    Text("Frees ${mb(freed)} of ${mb(ask.needBytes)} needed", fontSize = FrameSizes.Body,
                        color = if (enough) FrameColors.Accent else FrameColors.Text)
                    if (!possible) {
                        Text("Even deleting all of these isn't enough. Raise the limit in Settings or pick fewer photos.",
                            fontSize = FrameSizes.Small, color = FrameColors.Danger, modifier = Modifier.width(420.dp))
                    }
                    FrameButton(
                        if (chosen.isEmpty()) "Delete" else "Delete ${chosen.size} and continue",
                        { onDelete(chosen.toList()) },
                        Modifier.width(380.dp),
                        danger = true, enabled = enough,
                    )
                    FrameButton("Cancel", onCancel, Modifier.width(380.dp).then(if (sets.isEmpty()) Modifier.focusRequester(first) else Modifier))
                }
            }
        }
    }
}
