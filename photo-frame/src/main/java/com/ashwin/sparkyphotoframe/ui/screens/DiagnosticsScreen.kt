package com.ashwin.sparkyphotoframe.ui.screens

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontFamily
import androidx.tv.material3.Text
import com.ashwin.sparkyphotoframe.data.AppLog
import com.ashwin.sparkyphotoframe.ui.components.FrameColors
import com.ashwin.sparkyphotoframe.ui.components.FrameSizes
import com.ashwin.sparkyphotoframe.ui.components.ScreenFrame

/** The app's log, newest first (no tokens or links are ever written to it). Up/Down scroll. */
@Composable
fun DiagnosticsScreen() {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    ScreenFrame(title = "Diagnostics") {
        LazyColumn(Modifier.fillMaxSize().focusRequester(focus).focusable()) {
            items(AppLog.lines) { Text(it, fontSize = FrameSizes.Small, fontFamily = FontFamily.Monospace, color = FrameColors.Text) }
        }
    }
}
