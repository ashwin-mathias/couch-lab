package com.ashwin.sparkyphotoframe.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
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

/** What Home and Set detail show for a set. */
data class SetSummary(
    val id: Long,
    val name: String,
    val updatedAt: Long,
    val lastPlayedAt: Long?,
    val photoCount: Int,
    val bytes: Long,
    val coverPath: String?,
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
               ) AS coverPath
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
}

@Database(entities = [PhotoSet::class, Photo::class], version = 1, exportSchema = false)
abstract class FrameDb : RoomDatabase() {
    abstract fun sets(): SetDao

    companion object {
        fun open(ctx: Context): FrameDb = Room.databaseBuilder(ctx, FrameDb::class.java, "frame.db").build()
    }
}
