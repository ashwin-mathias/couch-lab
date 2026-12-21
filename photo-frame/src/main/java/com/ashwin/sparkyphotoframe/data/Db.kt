package com.ashwin.sparkyphotoframe.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/** A saved slideshow: photos picked in Google Photos and kept on the TV. */
@Entity
data class PhotoSet(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long,
    val updatedAt: Long,
    val coverPhotoId: Long? = null,
    /** Used to suggest which sets to delete when storage is full (M2). */
    val lastPlayedAt: Long? = null,
)

/** One downloaded photo. The same Google photo is stored once per set. */
@Entity(
    foreignKeys = [ForeignKey(entity = PhotoSet::class, parentColumns = ["id"], childColumns = ["setId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["setId", "googleMediaId"], unique = true)],
)
data class Photo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val setId: Long,
    val googleMediaId: String,
    val localPath: String,
    val width: Int,
    val height: Int,
    val createTime: String?,
    val position: Int,
    val bytes: Long,
)

/**
 * A picked photo still to download. Kept in the database so downloads carry on after a restart.
 * Base URLs expire after 60 minutes, so they are not stored: the downloader asks the Picker
 * session for fresh ones each time it runs.
 */
@Entity(
    foreignKeys = [ForeignKey(entity = PhotoSet::class, parentColumns = ["id"], childColumns = ["setId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("setId"), Index("sessionId")],
)
data class PendingPhoto(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val setId: Long,
    val sessionId: String,
    val googleMediaId: String,
    val createTime: String?,
    val position: Int,
)

/** What Home and Set detail show for a set. */
data class SetSummary(
    val id: Long,
    val name: String,
    val updatedAt: Long,
    val lastPlayedAt: Long?,
    val photoCount: Int,
    val bytes: Long,
    val coverPath: String?,
    val pendingCount: Int,
)

@Dao
interface SetDao {
    @Query(
        """
        SELECT s.id, s.name, s.updatedAt, s.lastPlayedAt,
               (SELECT COUNT(*) FROM Photo p WHERE p.setId = s.id) AS photoCount,
               (SELECT IFNULL(SUM(p.bytes), 0) FROM Photo p WHERE p.setId = s.id) AS bytes,
               COALESCE(
                   (SELECT c.localPath FROM Photo c WHERE c.id = s.coverPhotoId),
                   (SELECT f.localPath FROM Photo f WHERE f.setId = s.id ORDER BY f.position LIMIT 1)
               ) AS coverPath,
               (SELECT COUNT(*) FROM PendingPhoto q WHERE q.setId = s.id) AS pendingCount
        FROM PhotoSet s ORDER BY s.updatedAt DESC
        """
    )
    fun observeSets(): Flow<List<SetSummary>>

    @Query("SELECT * FROM PhotoSet WHERE id = :id")
    suspend fun getSet(id: Long): PhotoSet?

    @Query("DELETE FROM PhotoSet WHERE id = :id")
    suspend fun deleteSet(id: Long)

    @Query("DELETE FROM PhotoSet")
    suspend fun deleteAll()

    @Insert
    suspend fun insertSet(set: PhotoSet): Long

    @Query("UPDATE PhotoSet SET name = :name, updatedAt = :now WHERE id = :id")
    suspend fun rename(id: Long, name: String, now: Long)

    @Query("UPDATE PhotoSet SET coverPhotoId = :photoId WHERE id = :id")
    suspend fun setCover(id: Long, photoId: Long)

    @Query("UPDATE PhotoSet SET lastPlayedAt = :now WHERE id = :id")
    suspend fun markPlayed(id: Long, now: Long)

    @Query("UPDATE PhotoSet SET updatedAt = :now WHERE id = :id")
    suspend fun touch(id: Long, now: Long)

    @Query("SELECT name FROM PhotoSet")
    suspend fun names(): List<String>
}

@Dao
interface PhotoDao {
    @Query("SELECT * FROM Photo WHERE setId = :setId ORDER BY position")
    suspend fun photosIn(setId: Long): List<Photo>

    @Query("SELECT * FROM Photo ORDER BY setId, position")
    suspend fun allPhotos(): List<Photo>

    /** Returns -1 when the photo is already in the set. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPhoto(photo: Photo): Long

    @Query("SELECT googleMediaId FROM Photo WHERE setId = :setId")
    suspend fun mediaIds(setId: Long): List<String>

    @Query("SELECT IFNULL(MAX(position), -1) FROM Photo WHERE setId = :setId")
    suspend fun maxPhotoPosition(setId: Long): Int

    @Query("SELECT IFNULL(MAX(position), -1) FROM PendingPhoto WHERE setId = :setId")
    suspend fun maxPendingPosition(setId: Long): Int

    @Query("SELECT googleMediaId FROM PendingPhoto WHERE setId = :setId")
    suspend fun pendingMediaIds(setId: Long): List<String>

    @Insert
    suspend fun insertPending(items: List<PendingPhoto>)

    @Query("SELECT * FROM PendingPhoto ORDER BY setId, position")
    suspend fun allPending(): List<PendingPhoto>

    @Query("SELECT COUNT(*) FROM PendingPhoto")
    suspend fun pendingCount(): Int

    @Query("SELECT COUNT(*) FROM PendingPhoto WHERE sessionId = :sessionId")
    suspend fun pendingInSession(sessionId: String): Int

    @Query("DELETE FROM PendingPhoto WHERE id = :id")
    suspend fun deletePending(id: Long)

    @Query("DELETE FROM PendingPhoto WHERE sessionId = :sessionId")
    suspend fun deleteSession(sessionId: String)
}

@Database(entities = [PhotoSet::class, Photo::class, PendingPhoto::class], version = 2, exportSchema = false)
abstract class FrameDb : RoomDatabase() {
    abstract fun sets(): SetDao
    abstract fun photos(): PhotoDao

    companion object {
        fun open(ctx: Context): FrameDb = Room.databaseBuilder(ctx, FrameDb::class.java, "frame.db")
            .addMigrations(M1_TO_M2)
            .build()

        /** M1 -> M2: adds the download queue. Existing sets and photos are kept. */
        private val M1_TO_M2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `PendingPhoto` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`setId` INTEGER NOT NULL, `sessionId` TEXT NOT NULL, `googleMediaId` TEXT NOT NULL, " +
                        "`createTime` TEXT, `position` INTEGER NOT NULL, " +
                        "FOREIGN KEY(`setId`) REFERENCES `PhotoSet`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_PendingPhoto_setId` ON `PendingPhoto` (`setId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_PendingPhoto_sessionId` ON `PendingPhoto` (`sessionId`)")
            }
        }
    }
}
