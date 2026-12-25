package com.ukoi.musikoi.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ukoi.musikoi.domain.model.RepeatMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.musikoiDataStore by preferencesDataStore(name = "musikoi_preferences")

data class UserPreferences(
    val isShuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val selectedFolder: String = "All",
    val isCrossfadeEnabled: Boolean = false,
    val crossfadeDurationSec: Int = 4,
    val isAutomixEnabled: Boolean = false,
    val lastTrackId: Long = -1L,
    val lastTrackFolder: String = "All",
    val lastPositionMs: Long = 0L
)

@Singleton
class PreferencesStore @Inject constructor(
    @ApplicationContext private val context: Context
) {

    val preferencesFlow: Flow<UserPreferences> = context.musikoiDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val repeatMode = prefs[KEY_REPEAT_MODE]?.let { raw ->
                runCatching { RepeatMode.valueOf(raw) }.getOrDefault(RepeatMode.OFF)
            } ?: RepeatMode.OFF

            UserPreferences(
                isShuffleEnabled = prefs[KEY_SHUFFLE_ENABLED] ?: false,
                repeatMode = repeatMode,
                selectedFolder = prefs[KEY_SELECTED_FOLDER] ?: "All",
                isCrossfadeEnabled = prefs[KEY_CROSSFADE_ENABLED] ?: false,
                crossfadeDurationSec = (prefs[KEY_CROSSFADE_DURATION_SEC] ?: 4).coerceIn(1, 12),
                isAutomixEnabled = prefs[KEY_AUTOMIX_ENABLED] ?: false,
                lastTrackId = prefs[KEY_LAST_TRACK_ID] ?: -1L,
                lastTrackFolder = prefs[KEY_LAST_TRACK_FOLDER] ?: "All",
                lastPositionMs = (prefs[KEY_LAST_POSITION_MS] ?: 0L).coerceAtLeast(0L)
            )
        }

    suspend fun setShuffleEnabled(enabled: Boolean) {
        context.musikoiDataStore.edit { prefs ->
            prefs[KEY_SHUFFLE_ENABLED] = enabled
        }
    }

    suspend fun setRepeatMode(mode: RepeatMode) {
        context.musikoiDataStore.edit { prefs ->
            prefs[KEY_REPEAT_MODE] = mode.name
        }
    }

    suspend fun setSelectedFolder(folder: String) {
        context.musikoiDataStore.edit { prefs ->
            prefs[KEY_SELECTED_FOLDER] = folder
        }
    }

    suspend fun setCrossfadeEnabled(enabled: Boolean) {
        context.musikoiDataStore.edit { prefs ->
            prefs[KEY_CROSSFADE_ENABLED] = enabled
        }
    }

    suspend fun setCrossfadeDurationSec(seconds: Int) {
        context.musikoiDataStore.edit { prefs ->
            prefs[KEY_CROSSFADE_DURATION_SEC] = seconds.coerceIn(1, 12)
        }
    }

    suspend fun setAutomixEnabled(enabled: Boolean) {
        context.musikoiDataStore.edit { prefs ->
            prefs[KEY_AUTOMIX_ENABLED] = enabled
        }
    }

    suspend fun saveLastPlayed(trackId: Long, folder: String, positionMs: Long) {
        context.musikoiDataStore.edit { prefs ->
            prefs[KEY_LAST_TRACK_ID] = trackId
            prefs[KEY_LAST_TRACK_FOLDER] = folder
            prefs[KEY_LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
        }
    }

    suspend fun saveLastTrack(trackId: Long, positionMs: Long) {
        context.musikoiDataStore.edit { prefs ->
            prefs[KEY_LAST_TRACK_ID] = trackId
            prefs[KEY_LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
        }
    }

    suspend fun saveLastPosition(positionMs: Long) {
        context.musikoiDataStore.edit { prefs ->
            prefs[KEY_LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
        }
    }

    private companion object {
        val KEY_SHUFFLE_ENABLED = booleanPreferencesKey("shuffle_enabled")
        val KEY_REPEAT_MODE = stringPreferencesKey("repeat_mode")
        val KEY_SELECTED_FOLDER = stringPreferencesKey("selected_folder")
        val KEY_CROSSFADE_ENABLED = booleanPreferencesKey("crossfade_enabled")
        val KEY_CROSSFADE_DURATION_SEC = intPreferencesKey("crossfade_duration_sec")
        val KEY_AUTOMIX_ENABLED = booleanPreferencesKey("automix_enabled")
        val KEY_LAST_TRACK_ID = longPreferencesKey("last_track_id")
        val KEY_LAST_TRACK_FOLDER = stringPreferencesKey("last_track_folder")
        val KEY_LAST_POSITION_MS = longPreferencesKey("last_position_ms")
    }
}
