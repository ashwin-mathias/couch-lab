package com.ashwin.sparkyphotoframe

import android.app.Application
import com.ashwin.sparkyphotoframe.data.FrameDb
import com.ashwin.sparkyphotoframe.data.Settings
import com.ashwin.sparkyphotoframe.domain.Library

/** Holds the app's single instances (no dependency-injection library needed at this size). */
class FrameApp : Application() {
    val db by lazy { FrameDb.open(this) }
    val settings by lazy { Settings(this) }
    val library by lazy { Library(this, db) }
}
