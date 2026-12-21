package com.ashwin.sparkyphotoframe

import androidx.compose.runtime.mutableStateListOf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * A short on-screen log, so Ashwin can read back what happened. Never put tokens, picker links or
 * photo URLs in here.
 */
object SpikeLog {
    val lines = mutableStateListOf<String>()
    private val fmt = SimpleDateFormat("HH:mm:ss", Locale.US)

    fun add(msg: String) {
        android.util.Log.i("SparkyFrame", msg)
        val line = "${fmt.format(Date())}  $msg"
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            lines.add(0, line)
            while (lines.size > 40) lines.removeAt(lines.size - 1)
        }
    }
}
