package com.ashwin.sparkyphotoframe.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.ashwin.sparkyphotoframe.ui.components.FrameButton
import com.ashwin.sparkyphotoframe.ui.components.FrameColors
import com.ashwin.sparkyphotoframe.ui.components.FrameSizes
import com.ashwin.sparkyphotoframe.ui.components.ScreenFrame

/** Rename a set with the TV's on-screen keyboard. */
@Composable
fun RenameScreen(current: String, onSave: (String) -> Unit, onCancel: () -> Unit) {
    var text by remember { mutableStateOf(current) }
    var focused by remember { mutableStateOf(false) }
    val field = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { field.requestFocus() } }
    ScreenFrame(title = "Rename slideshow") {
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Text("Press OK to type with the remote's keyboard.", fontSize = FrameSizes.Body, color = FrameColors.TextDim)
            BasicTextField(
                value = text,
                onValueChange = { text = it.take(60) },
                singleLine = true,
                textStyle = TextStyle(color = FrameColors.Text, fontSize = FrameSizes.Heading),
                cursorBrush = SolidColor(FrameColors.Accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onSave(text) }),
                modifier = Modifier
                    .width(800.dp)
                    .focusRequester(field)
                    .onFocusChanged { focused = it.isFocused }
                    .background(FrameColors.Surface, RoundedCornerShape(14.dp))
                    .border(3.dp, if (focused) FrameColors.Accent else Color.Transparent, RoundedCornerShape(14.dp))
                    .padding(horizontal = 24.dp, vertical = 18.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                FrameButton("Save", { onSave(text) }, enabled = text.isNotBlank())
                FrameButton("Cancel", onCancel)
            }
        }
    }
}
