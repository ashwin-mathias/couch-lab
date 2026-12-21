package com.ashwin.sparkyphotoframe.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.ashwin.sparkyphotoframe.data.SetSummary
import com.ashwin.sparkyphotoframe.ui.components.CoverCard
import com.ashwin.sparkyphotoframe.ui.components.FrameButton
import com.ashwin.sparkyphotoframe.ui.components.FrameColors
import com.ashwin.sparkyphotoframe.ui.components.FrameSizes
import com.ashwin.sparkyphotoframe.ui.components.ScreenFrame

/** Home: one row of large set covers, a "New slideshow" tile first, Settings at the top right. */
@Composable
fun HomeScreen(
    sets: List<SetSummary>,
    onNewSet: () -> Unit,
    onOpenSet: (Long) -> Unit,
    onSettings: () -> Unit,
) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
    ScreenFrame(title = null) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Sparky Photo Gallery", fontSize = FrameSizes.Title, color = FrameColors.Text, modifier = Modifier.weight(1f))
            FrameButton("Settings", onSettings)
        }
        Spacer(Modifier.height(48.dp))
        Text(if (sets.isEmpty()) "No slideshows yet" else "Your slideshows", fontSize = FrameSizes.Heading, color = FrameColors.Text)
        Spacer(Modifier.height(4.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            contentPadding = PaddingValues(vertical = 24.dp, horizontal = 16.dp),
        ) {
            item {
                CoverCard(
                    title = "New slideshow",
                    subtitle = "Pick photos on your phone",
                    coverPath = null,
                    onClick = onNewSet,
                    modifier = Modifier.focusRequester(first),
                    placeholder = { Text("+", fontSize = 72.sp, color = FrameColors.Accent) },
                )
            }
            items(sets, key = { it.id }) { s ->
                CoverCard(
                    title = s.name,
                    subtitle = if (s.pendingCount > 0) "${s.photoCount} photos · ${s.pendingCount} downloading" else "${s.photoCount} photos",
                    coverPath = s.coverPath,
                    onClick = { onOpenSet(s.id) },
                )
            }
        }
        if (sets.isEmpty()) {
            Column(Modifier.padding(top = 24.dp)) {
                Text(
                    "Choose New slideshow, then pick photos in Google Photos on your phone. " +
                        "You can open an album there and select all.",
                    fontSize = FrameSizes.Body, color = FrameColors.TextDim,
                )
            }
        }
    }
}
