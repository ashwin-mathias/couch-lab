package com.ashwin.sparkyphotoframe.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

/** Calm and minimal: neutral dark background, photos as the hero, one warm accent (Sparky's yellow). */
object FrameColors {
    val Background = Color(0xFF111214)
    val Surface = Color(0xFF1C1E22)
    val SurfaceFocused = Color(0xFF2A2D33)
    val Accent = Color(0xFFF2C14E)
    val Text = Color(0xFFF4F4F5)
    val TextDim = Color(0xFFA1A1AA)
    val Danger = Color(0xFFE5675A)
}

object FrameSizes {
    /** TV safe area: nothing important closer than this to any edge. */
    val SafeMargin = 48.dp
    val Title = 34.sp
    val Heading = 24.sp
    val Body = 20.sp
    val Small = 18.sp
}

@Composable
fun FrameTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = FrameColors.Accent,
            onPrimary = Color(0xFF1A1400),
            background = FrameColors.Background,
            surface = FrameColors.Surface,
            onSurface = FrameColors.Text,
        ),
        content = content,
    )
}
