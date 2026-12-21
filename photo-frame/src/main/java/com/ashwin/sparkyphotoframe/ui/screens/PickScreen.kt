package com.ashwin.sparkyphotoframe.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.ashwin.sparkyphotoframe.ui.PickState
import com.ashwin.sparkyphotoframe.ui.components.FrameButton
import com.ashwin.sparkyphotoframe.ui.components.FrameColors
import com.ashwin.sparkyphotoframe.ui.components.FrameSizes
import com.ashwin.sparkyphotoframe.ui.components.ScreenFrame

/** QR code that opens the Google Photos Picker on the phone, then live status. */
@Composable
fun PickScreen(state: PickState, adding: Boolean, onRetry: () -> Unit, onCancel: () -> Unit) {
    BackHandler(onBack = onCancel)
    val focus = remember { FocusRequester() }
    LaunchedEffect(state::class) { runCatching { focus.requestFocus() } }
    ScreenFrame(title = if (adding) "Add photos" else "New slideshow") {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(380.dp).background(Color.White, RoundedCornerShape(20.dp)).padding(16.dp), contentAlignment = Alignment.Center) {
                if (state is PickState.Waiting) Image(state.qr, "QR code that opens Google Photos", Modifier.fillMaxSize())
                else Text("…", color = Color.Black)
            }
            Spacer(Modifier.width(56.dp))
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Step("1", "Scan the code with your iPhone's camera. Google Photos opens.")
                Step("2", "Choose photos. For a whole album, open Albums, open the album and select all (up to 2,000).")
                Step("3", "Tap Done on the phone. The TV saves the photos and you can put the phone away.")
                when (state) {
                    is PickState.Failed -> {
                        Text(state.message, fontSize = FrameSizes.Body, color = FrameColors.Danger, modifier = Modifier.width(560.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            FrameButton("Try again", onRetry, Modifier.focusRequester(focus))
                            FrameButton("Back", onCancel)
                        }
                    }
                    else -> {
                        val status = when (state) {
                            PickState.Starting -> "Opening Google Photos…"
                            PickState.Reading -> "Getting your photos…"
                            else -> "Waiting for your picks…"
                        }
                        Text(status, fontSize = FrameSizes.Body, color = FrameColors.Accent)
                        FrameButton("Cancel", onCancel, Modifier.focusRequester(focus))
                    }
                }
            }
        }
    }
}
