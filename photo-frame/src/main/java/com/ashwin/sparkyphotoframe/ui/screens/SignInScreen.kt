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
import com.ashwin.sparkyphotoframe.ui.SignInState
import com.ashwin.sparkyphotoframe.ui.components.FrameButton
import com.ashwin.sparkyphotoframe.ui.components.FrameColors
import com.ashwin.sparkyphotoframe.ui.components.FrameSizes
import com.ashwin.sparkyphotoframe.ui.components.ScreenFrame

/** QR code for Google's sign-in on the phone, with live status. */
@Composable
fun SignInScreen(state: SignInState, onStart: () -> Unit, onCancel: () -> Unit) {
    LaunchedEffect(Unit) { if (state !is SignInState.Waiting) onStart() }
    BackHandler(onBack = onCancel)
    val focus = remember { FocusRequester() }
    LaunchedEffect(state is SignInState.Failed) { runCatching { focus.requestFocus() } }
    ScreenFrame(title = "Sign in with your phone") {
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(380.dp).background(Color.White, RoundedCornerShape(20.dp)).padding(16.dp), contentAlignment = Alignment.Center) {
                if (state is SignInState.Waiting) Image(state.qr, "QR code for Google sign-in", Modifier.fillMaxSize())
                else Text("…", color = Color.Black)
            }
            Spacer(Modifier.width(56.dp))
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Step("1", "Scan the code with your iPhone's camera.")
                Step("2", "Sign in to Google and allow access to the photos you pick.")
                Step("3", "Your phone says \"Done\" and this screen moves on by itself.")
                Text("Your phone must be on the same Wi-Fi as this TV.", fontSize = FrameSizes.Small, color = FrameColors.TextDim)
                when (state) {
                    is SignInState.Failed -> {
                        Text(state.message, fontSize = FrameSizes.Body, color = FrameColors.Danger)
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            FrameButton("Try again", onStart, Modifier.focusRequester(focus))
                            FrameButton("Cancel", onCancel)
                        }
                    }
                    else -> {
                        Text("Waiting for your phone…", fontSize = FrameSizes.Body, color = FrameColors.Accent)
                        FrameButton("Cancel", onCancel, Modifier.focusRequester(focus))
                    }
                }
            }
        }
    }
}

@Composable
internal fun Step(n: String, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Text(n, fontSize = FrameSizes.Heading, color = FrameColors.Accent, modifier = Modifier.width(36.dp))
        Text(text, fontSize = FrameSizes.Body, color = FrameColors.Text, modifier = Modifier.width(520.dp))
    }
}
