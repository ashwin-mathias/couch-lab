package com.ashwin.sparkyphotoframe.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.ashwin.sparkyphotoframe.BuildConfig
import com.ashwin.sparkyphotoframe.R
import com.ashwin.sparkyphotoframe.ui.components.FrameColors
import com.ashwin.sparkyphotoframe.ui.components.FrameSizes
import com.ashwin.sparkyphotoframe.ui.components.ScreenFrame

/** About: the app icon, name, version, what the app does and how it treats your photos. Back returns. */
@Composable
fun AboutScreen() {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    ScreenFrame(title = null) {
        Row(
            Modifier.fillMaxSize().focusRequester(focus).focusable(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(painterResource(R.drawable.app_icon), "Sparky Photo Gallery icon", Modifier.size(300.dp))
            Spacer(Modifier.width(56.dp))
            Column(Modifier.width(520.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Sparky Photo Gallery", fontSize = 40.sp, lineHeight = 48.sp, color = FrameColors.Text)
                Text("Version ${BuildConfig.VERSION_NAME}", fontSize = FrameSizes.Body, color = FrameColors.Accent)
                Text(
                    "Slideshows of your Google Photos on this TV. Pick photos on your phone; they're saved on this TV " +
                        "and play even without internet.",
                    fontSize = FrameSizes.Body, color = FrameColors.Text,
                )
                Text(
                    "Private by design: the app sees only the photos you pick, keeps them in its own storage on this TV, " +
                        "and talks only to Google (and GitHub for updates). No ads, no tracking.",
                    fontSize = FrameSizes.Small, color = FrameColors.TextDim,
                )
                Text("Press Back to return.", fontSize = FrameSizes.Small, color = FrameColors.TextDim)
            }
        }
    }
}
