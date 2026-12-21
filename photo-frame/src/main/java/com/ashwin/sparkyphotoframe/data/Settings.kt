package com.ashwin.sparkyphotoframe.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("settings")

/** How slideshows play. Defaults: 10 seconds, fit (whole photo), crossfade, in order. */
data class SlideshowPrefs(
    val seconds: Int = 10,
    val fill: Boolean = false,
    val transition: Transition = Transition.Crossfade,
    val alwaysShuffle: Boolean = false,
    /** Small clock in the top-right corner while photos play. */
    val showClock: Boolean = false,
    /** The photo's date in the bottom-left corner while photos play. */
    val showDate: Boolean = false,
    /** What the screensaver plays: a set id, or -1 for all slideshows shuffled together. */
    val screensaverSetId: Long = -1,
)

enum class Transition(val label: String, val fadeMs: Int) {
    Crossfade("Crossfade", 1_000),
    Slow("Slow crossfade", 2_500),
    None("None", 0),
}

/** App settings (DataStore): storage limit and how slideshows play. */
class Settings(private val ctx: Context) {
    private val limitKey = intPreferencesKey("storage_limit_gb")
    private val secondsKey = intPreferencesKey("photo_seconds")
    private val fillKey = booleanPreferencesKey("fill_screen")
    private val transitionKey = intPreferencesKey("transition")
    private val shuffleKey = booleanPreferencesKey("always_shuffle")
    private val clockKey = booleanPreferencesKey("show_clock")
    private val dateKey = booleanPreferencesKey("show_date")
    private val dreamSetKey = longPreferencesKey("screensaver_set")

    val slideshow: Flow<SlideshowPrefs> = ctx.store.data.map { p ->
        SlideshowPrefs(
            seconds = p[secondsKey] ?: 10,
            fill = p[fillKey] ?: false,
            transition = Transition.entries.getOrElse(p[transitionKey] ?: 0) { Transition.Crossfade },
            alwaysShuffle = p[shuffleKey] ?: false,
            showClock = p[clockKey] ?: false,
            showDate = p[dateKey] ?: false,
            screensaverSetId = p[dreamSetKey] ?: -1L,
        )
    }

    suspend fun setSlideshow(s: SlideshowPrefs) {
        ctx.store.edit {
            it[secondsKey] = s.seconds
            it[fillKey] = s.fill
            it[transitionKey] = s.transition.ordinal
            it[shuffleKey] = s.alwaysShuffle
            it[clockKey] = s.showClock
            it[dateKey] = s.showDate
            it[dreamSetKey] = s.screensaverSetId
        }
    }

    val storageLimitGb: Flow<Int> = ctx.store.data.map { it[limitKey] ?: DEFAULT_LIMIT_GB }

    suspend fun setStorageLimitGb(gb: Int) {
        ctx.store.edit { it[limitKey] = gb }
    }

    suspend fun clear() {
        ctx.store.edit { it.clear() }
    }

    companion object {
        val LIMIT_CHOICES_GB = listOf(1, 2, 4, 8)
        val SECONDS_CHOICES = listOf(5, 10, 20, 30, 60)
        const val DEFAULT_LIMIT_GB = 2
    }
}
