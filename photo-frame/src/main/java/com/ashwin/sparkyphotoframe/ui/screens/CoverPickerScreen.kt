package com.ashwin.sparkyphotoframe.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import androidx.compose.foundation.BorderStroke
import com.ashwin.sparkyphotoframe.data.Photo
import com.ashwin.sparkyphotoframe.ui.components.FrameColors
import com.ashwin.sparkyphotoframe.ui.components.FrameSizes
import com.ashwin.sparkyphotoframe.ui.components.ScreenFrame
import com.ashwin.sparkyphotoframe.ui.components.rememberCover

/** All of a set's photos as small thumbnails; OK on one makes it the set's cover. Back cancels. */
@Composable
fun CoverPickerScreen(load: suspend () -> List<Photo>, onPick: (Long) -> Unit) {
    var photos by remember { mutableStateOf<List<Photo>?>(null) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { photos = load() }
    LaunchedEffect(photos) { if (!photos.isNullOrEmpty()) runCatching { first.requestFocus() } }
    ScreenFrame(title = "Choose cover") {
        Text("Pick the photo to show on Home for this slideshow.", fontSize = FrameSizes.Body, color = FrameColors.TextDim)
        LazyVerticalGrid(
            columns = GridCells.Fixed(5),
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(12.dp),
        ) {
            itemsIndexed(photos.orEmpty(), key = { _, p -> p.id }) { i, p ->
                Surface(
                    onClick = { onPick(p.id) },
                    modifier = Modifier.height(90.dp).then(if (i == 0) Modifier.focusRequester(first) else Modifier),
                    shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(10.dp)),
                    colors = ClickableSurfaceDefaults.colors(containerColor = FrameColors.Surface, focusedContainerColor = FrameColors.Surface),
                    border = ClickableSurfaceDefaults.border(
                        focusedBorder = Border(BorderStroke(3.dp, FrameColors.Accent), shape = RoundedCornerShape(10.dp)),
                    ),
                    scale = ClickableSurfaceDefaults.scale(focusedScale = 1.08f),
                ) {
                    val bmp = rememberCover(p.localPath, minWidth = 240)
                    Box(Modifier.fillMaxSize()) {
                        if (bmp != null) Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                }
            }
        }
    }
}
