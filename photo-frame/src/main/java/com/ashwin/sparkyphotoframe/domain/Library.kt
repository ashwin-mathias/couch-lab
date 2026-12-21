package com.ashwin.sparkyphotoframe.domain

import android.content.Context
import com.ashwin.sparkyphotoframe.data.FrameDb
import com.ashwin.sparkyphotoframe.data.SetSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The saved sets and their files. Photos live in app-internal storage only:
 * filesDir/sets/<setId>/. Nothing is deleted without the user choosing it.
 */
class Library(private val ctx: Context, private val db: FrameDb) {
    val sets: Flow<List<SetSummary>> = db.sets().observeSets()

    fun setDir(id: Long) = File(root(), id.toString())

    /** Bytes used by all downloaded photos. */
    suspend fun bytesUsed(): Long = withContext(Dispatchers.IO) {
        root().walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    suspend fun deleteSet(id: Long) = withContext(Dispatchers.IO) {
        db.sets().deleteSet(id)
        setDir(id).deleteRecursively()
    }

    suspend fun deleteEverything() = withContext(Dispatchers.IO) {
        db.sets().deleteAll()
        root().deleteRecursively()
        // Photos from the M0 test app, if any.
        File(ctx.filesDir, "spike-photos").deleteRecursively()
    }

    private fun root() = File(ctx.filesDir, "sets")
}
