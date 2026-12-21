package com.ashwin.sparkyphotoframe.data

import androidx.compose.runtime.mutableStateListOf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * A short in-app log, shown on the Diagnostics screen, so problems can be read back from the TV. Never put tokens, picker links or
 * photo URLs in here.
 */
object AppLog {
    val lines = mutableStateListOf<String>()
    private val fmt = SimpleDateFormat("HH:mm:ss", Locale.US)

    fun add(msg: String) {
        android.util.Log.i("SparkyPhotoFrame", msg)
        val line = "${fmt.format(Date())}  $msg"
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            lines.add(0, line)
            while (lines.size > 200) lines.removeAt(lines.size - 1)
        }
    }
}
