package com.ashwin.sparkyphotoframe.domain

import android.content.Context
import android.graphics.BitmapFactory
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ashwin.sparkyphotoframe.FrameApp
import com.ashwin.sparkyphotoframe.data.AccessTokens
import com.ashwin.sparkyphotoframe.data.AppLog
import com.ashwin.sparkyphotoframe.data.Photo
import com.ashwin.sparkyphotoframe.data.PickerApi
import kotlinx.coroutines.flow.first
import java.io.File
import java.io.IOException

/**
 * Downloads the queued photos (PendingPhoto) one by one. WorkManager keeps the job across app
 * restarts and reboots, and waits for a network. It stops, without deleting anything, when the
 * storage limit is reached; the TV then asks the user what to delete.
 */
class DownloadWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as FrameApp
        val photos = app.db.photos()
        val api = PickerApi({ AccessTokens.get(app) })
        val (w, h) = screenSize()
        try {
            while (true) {
                val pending = photos.allPending()
                if (pending.isEmpty()) {
                    AppLog.add("Downloads: all done")
                    return Result.success()
                }
                for ((sessionId, batch) in pending.groupBy { it.sessionId }) {
                    // Fresh base URLs (they last 60 minutes) for this session's photos.
                    val fresh = try {
                        api.listItems(sessionId).associateBy { it.id }
                    } catch (e: PickerApi.HttpError) {
                        if (e.code == 400 || e.code == 404 || e.code == 403) {
                            AppLog.add("Downloads: picker session ended before ${batch.size} photos arrived; they were skipped")
                            photos.deleteSession(sessionId)
                            continue
                        }
                        throw e
                    }
                    val started = System.currentTimeMillis()
                    for (p in batch) {
                        if (isStopped) return Result.retry()
                        // Base URLs are good for 60 minutes; list again after 50.
                        if (System.currentTimeMillis() - started > 50 * 60_000L) break
                        val limit = Library.limitBytes(app.settings.storageLimitGb.first())
                        if (app.library.bytesUsed() >= limit) {
                            AppLog.add("Downloads: paused, storage limit reached")
                            return Result.success()
                        }
                        val item = fresh[p.googleMediaId]
                        if (item == null || item.type == "VIDEO") {
                            photos.deletePending(p.id)
                            continue
                        }
                        val dest = File(app.library.setDir(p.setId), "${p.id}.jpg")
                        try {
                            api.download(item, w, h, dest)
                        } catch (e: PickerApi.HttpError) {
                            if (e.code == 401) AccessTokens.clear()
                            if (e.code == 403 || e.code == 401) break // URL or token expired: list again
                            throw e
                        }
                        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(dest.path, b)
                        val ok = runCatching {
                            photos.insertPhoto(
                                Photo(
                                    setId = p.setId, googleMediaId = p.googleMediaId, localPath = dest.path,
                                    width = b.outWidth, height = b.outHeight, createTime = p.createTime,
                                    position = p.position, bytes = dest.length(),
                                )
                            )
                        }.getOrDefault(-1L)
                        if (ok == -1L) dest.delete() // set deleted meanwhile, or a duplicate
                        photos.deletePending(p.id)
                        app.db.sets().touch(p.setId, System.currentTimeMillis())
                    }
                    if (photos.pendingInSession(sessionId) == 0) api.deleteSession(sessionId)
                }
            }
        } catch (e: IOException) {
            AppLog.add("Downloads: will retry (${e.message})")
            return Result.retry()
        }
    }

    /** The TV's screen size, landscape, at most 4K. Photos are stored at this size. */
    private fun screenSize(): Pair<Int, Int> {
        val m = applicationContext.resources.displayMetrics
        val w = maxOf(m.widthPixels, m.heightPixels).coerceIn(1280, 3840)
        val h = minOf(m.widthPixels, m.heightPixels).coerceIn(720, 2160)
        return w to h
    }

    companion object {
        private const val NAME = "photo-downloads"

        /** Starts (or continues) downloading whatever is queued. Safe to call any time. */
        fun start(ctx: Context) {
            val req = OneTimeWorkRequestBuilder<DownloadWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(ctx).enqueueUniqueWork(NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, req)
        }
    }
}
