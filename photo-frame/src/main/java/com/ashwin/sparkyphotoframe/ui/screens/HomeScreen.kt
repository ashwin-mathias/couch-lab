package com.ashwin.sparkyphotoframe.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import com.ashwin.sparkyphotoframe.R
import com.ashwin.sparkyphotoframe.ui.components.IconButton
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

/** Home: a grid of slideshow covers (4 across, 8 on screen), "New slideshow" first, a gear for Settings. */
@Composable
fun HomeScreen(
    sets: List<SetSummary>,
    onNewSet: () -> Unit,
    onOpenSet: (Long) -> Unit,
    onSettings: () -> Unit,
    onAbout: () -> Unit,
) {
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }
    ScreenFrame(title = null) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.app_icon_small), null, Modifier.height(96.dp))
            Spacer(Modifier.width(16.dp))
            Text("Sparky Photo Gallery", fontSize = FrameSizes.Title, color = FrameColors.Text, modifier = Modifier.weight(1f))
            IconButton(R.drawable.ic_info, "About", onAbout)
            Spacer(Modifier.width(16.dp))
            IconButton(R.drawable.ic_settings, "Settings", onSettings)
        }
        Spacer(Modifier.height(4.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 10.dp, horizontal = 12.dp),
        ) {
            item {
                CoverCard(
                    title = "New slideshow",
                    subtitle = "Pick photos on your phone",
                    coverPath = null,
                    onClick = onNewSet,
                    modifier = Modifier.focusRequester(first),
                    width = TILE_W, height = TILE_H, small = true,
                    placeholder = { Text("+", fontSize = 44.sp, color = FrameColors.Accent) },
                )
            }
            items(sets, key = { it.id }) { s ->
                CoverCard(
                    title = s.name,
                    subtitle = if (s.pendingCount > 0) "${s.photoCount} photos · ${s.pendingCount} downloading" else "${s.photoCount} photos",
                    coverPath = s.coverPath,
                    onClick = { onOpenSet(s.id) },
                    width = TILE_W, height = TILE_H, small = true,
                )
            }
            if (sets.isEmpty()) {
                item(span = { GridItemSpan(3) }) {
                    Text(
                        "No slideshows yet. Choose New slideshow, then pick photos in Google Photos on your phone. " +
                            "You can open an album there and select all.",
                        fontSize = FrameSizes.Body, color = FrameColors.TextDim, modifier = Modifier.padding(start = 12.dp, top = 8.dp),
                    )
                }
            }
        }
    }
}

private val TILE_W = 188.dp
private val TILE_H = 106.dp
