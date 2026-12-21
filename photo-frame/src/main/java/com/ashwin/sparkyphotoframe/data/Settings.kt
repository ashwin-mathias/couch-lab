package com.ashwin.sparkyphotoframe.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("settings")

/** App settings (DataStore). M1 has the storage limit; M3 and M4 add timing, shuffle and fit. */
class Settings(private val ctx: Context) {
    private val limitKey = intPreferencesKey("storage_limit_gb")

    val storageLimitGb: Flow<Int> = ctx.store.data.map { it[limitKey] ?: DEFAULT_LIMIT_GB }

    suspend fun setStorageLimitGb(gb: Int) {
        ctx.store.edit { it[limitKey] = gb }
    }

    suspend fun clear() {
        ctx.store.edit { it.clear() }
    }

    companion object {
        val LIMIT_CHOICES_GB = listOf(1, 2, 4, 8)
        const val DEFAULT_LIMIT_GB = 2
    }
}
