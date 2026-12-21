package com.ashwin.sparkyphotoframe.domain

import android.content.Context
import com.ashwin.sparkyphotoframe.data.FrameDb
import com.ashwin.sparkyphotoframe.data.PendingPhoto
import com.ashwin.sparkyphotoframe.data.PhotoSet
import com.ashwin.sparkyphotoframe.data.PickerApi
import com.ashwin.sparkyphotoframe.data.SetSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

    /** A new, empty set named after today, e.g. "Dec 21, 2026" or "Dec 21, 2026 (2)". */
    suspend fun createSet(): Long {
        val base = SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date())
        val names = db.sets().names().toSet()
        var name = base
        var n = 2
        while (name in names) name = "$base (${n++})"
        val now = System.currentTimeMillis()
        return db.sets().insertSet(PhotoSet(name = name, createdAt = now, updatedAt = now))
    }

    suspend fun rename(id: Long, name: String) = db.sets().rename(id, name.trim().take(60), System.currentTimeMillis())

    /**
     * Adds picked photos to a set's download queue. Photos already in the set are skipped.
     * Returns how many were queued.
     */
    suspend fun queue(setId: Long, sessionId: String, items: List<PickerApi.Item>): Int {
        val photos = db.photos()
        val have = (photos.mediaIds(setId) + photos.pendingMediaIds(setId)).toSet()
        var pos = maxOf(photos.maxPhotoPosition(setId), photos.maxPendingPosition(setId)) + 1
        val fresh = items.filter { it.id !in have }.distinctBy { it.id }
            .map { PendingPhoto(setId = setId, sessionId = sessionId, googleMediaId = it.id, createTime = it.createTime, position = pos++) }
        if (fresh.isNotEmpty()) photos.insertPending(fresh)
        return fresh.size
    }

    private fun root() = File(ctx.filesDir, "sets")

    companion object {
        /** A screen-size JPEG is usually 0.3 to 1 MB; this errs on the safe side for space checks. */
        const val ESTIMATED_PHOTO_BYTES = 900L * 1024

        fun limitBytes(gb: Int) = gb.toLong() * 1024 * 1024 * 1024
    }
}
