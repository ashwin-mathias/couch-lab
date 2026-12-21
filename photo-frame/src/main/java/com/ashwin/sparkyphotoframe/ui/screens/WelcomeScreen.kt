package com.ashwin.sparkyphotoframe.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.ashwin.sparkyphotoframe.R
import com.ashwin.sparkyphotoframe.ui.components.FrameButton
import com.ashwin.sparkyphotoframe.ui.components.FrameColors
import com.ashwin.sparkyphotoframe.ui.components.FrameSizes
import com.ashwin.sparkyphotoframe.ui.components.ScreenFrame

/** First run: one action, sign in. */
@Composable
fun WelcomeScreen(onSignIn: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    ScreenFrame(title = null) {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Image(
                painterResource(R.drawable.logo), null,
                Modifier.size(width = 450.dp, height = 300.dp),
            )
            Spacer(Modifier.width(64.dp))
            Column(Modifier.width(560.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Text("Sparky Photo Gallery", fontSize = 44.sp, lineHeight = 54.sp, color = FrameColors.Text)
                Text(
                    "Slideshows of your Google Photos on this TV. Pick photos on your phone; " +
                        "they're saved here and play even without internet.",
                    fontSize = FrameSizes.Body, color = FrameColors.TextDim,
                )
                FrameButton("Sign in with Google", onSignIn, Modifier.padding(top = 12.dp).focusRequester(focus))
            }
        }
    }
}
