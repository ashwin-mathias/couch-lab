package com.ashwin.sparkyphotoframe.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private val focusBorder = Border(BorderStroke(3.dp, FrameColors.Accent), shape = RoundedCornerShape(14.dp))
private val cardFocusBorder = Border(BorderStroke(3.dp, FrameColors.Accent), shape = RoundedCornerShape(16.dp))

/** The app's button: clear yellow highlight when the remote is on it. */
@Composable
fun FrameButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = ButtonDefaults.shape(RoundedCornerShape(14.dp)),
        colors = ButtonDefaults.colors(
            containerColor = FrameColors.Surface,
            contentColor = if (danger) FrameColors.Danger else FrameColors.Text,
            focusedContainerColor = FrameColors.Accent,
            focusedContentColor = Color(0xFF1A1400),
        ),
        scale = ButtonDefaults.scale(focusedScale = 1.04f),
    ) {
        Text(text, fontSize = FrameSizes.Body)
    }
}

/** A focusable row in a list (Settings): label on the left, value on the right. */
@Composable
fun SettingRow(label: String, value: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(14.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = FrameColors.Surface,
            focusedContainerColor = FrameColors.SurfaceFocused,
        ),
        border = ClickableSurfaceDefaults.border(focusedBorder = focusBorder),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
    ) {
        Row(Modifier.padding(horizontal = 24.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = FrameSizes.Body, color = FrameColors.Text, modifier = Modifier.weight(1f))
            Text(value, fontSize = FrameSizes.Body, color = FrameColors.TextDim)
        }
    }
}

/** A large card on Home: a set's cover photo, name and photo count. */
@Composable
fun CoverCard(
    title: String,
    subtitle: String,
    coverPath: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: androidx.compose.ui.unit.Dp = CARD_W,
    height: androidx.compose.ui.unit.Dp = CARD_H,
    small: Boolean = false,
    placeholder: @Composable () -> Unit = {},
) {
    Column(modifier.width(width)) {
        Surface(
            onClick = onClick,
            modifier = Modifier.size(width, height),
            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(16.dp)),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = FrameColors.Surface,
                focusedContainerColor = FrameColors.SurfaceFocused,
            ),
            border = ClickableSurfaceDefaults.border(focusedBorder = cardFocusBorder),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f),
        ) {
            val cover = rememberCover(coverPath)
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (cover != null) Image(cover, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else placeholder()
            }
        }
        Text(title, fontSize = if (small) FrameSizes.Small else FrameSizes.Body, color = FrameColors.Text, maxLines = 1,
            overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = if (small) 8.dp else 12.dp))
        Text(subtitle, fontSize = if (small) 15.sp else FrameSizes.Small, color = FrameColors.TextDim, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
    }
}

val CARD_W = 384.dp
val CARD_H = 216.dp

/** Loads a small version of a photo for a card, off the main thread. */
@Composable
fun rememberCover(path: String?, minWidth: Int = 768): ImageBitmap? {
    val state = produceState<ImageBitmap?>(null, path) {
        value = if (path == null) null else withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(path, bounds)
                var sample = 1
                while (bounds.outWidth / (sample * 2) >= minWidth) sample *= 2
                BitmapFactory.decodeFile(File(path).path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
            }.getOrNull()
        }
    }
    return state.value
}

/**
 * A yes/no question over the current screen. Focus starts on Cancel, so a stray OK press never
 * deletes anything.
 */
@Composable
fun ConfirmOverlay(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onCancel: () -> Unit,
) {
    val cancelFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { cancelFocus.requestFocus() } }
    androidx.activity.compose.BackHandler(onBack = onCancel)
    Box(Modifier.fillMaxSize().background(Color(0xCC000000)), contentAlignment = Alignment.Center) {
        Column(
            Modifier.width(640.dp).background(FrameColors.Surface, RoundedCornerShape(20.dp)).padding(36.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(title, fontSize = FrameSizes.Heading, color = FrameColors.Text)
            Text(message, fontSize = FrameSizes.Body, color = FrameColors.TextDim)
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                FrameButton("Cancel", onCancel, Modifier.focusRequester(cancelFocus))
                FrameButton(confirmText, onConfirm, danger = true)
            }
        }
    }
}

/** Screen frame: safe margins and a title. */
@Composable
fun ScreenFrame(title: String?, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().background(FrameColors.Background).padding(FrameSizes.SafeMargin)) {
        if (title != null) {
            Text(title, fontSize = FrameSizes.Title, color = FrameColors.Text)
            Box(Modifier.height(24.dp))
        }
        content()
    }
}


/** A round icon button (the gear on Home). Yellow when the remote is on it. */
@Composable
fun IconButton(icon: Int, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        onClick = onClick,
        modifier = modifier.size(56.dp).onFocusChanged { focused = it.isFocused },
        shape = ClickableSurfaceDefaults.shape(androidx.compose.foundation.shape.CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = FrameColors.Surface,
            focusedContainerColor = FrameColors.Accent,
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Image(
                painterResource(icon), description, Modifier.size(32.dp),
                colorFilter = ColorFilter.tint(if (focused) Color(0xFF1A1400) else FrameColors.Text),
            )
        }
    }
}
