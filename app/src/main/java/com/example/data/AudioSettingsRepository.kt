package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.media3.common.Player
import com.example.model.AppIconCatalog
import com.example.model.AppIconConfig
import com.example.model.AudioSettings
import com.example.model.EqualizerSettings
import com.example.model.MiniPlayerConfig
import com.example.model.NavConfig
import com.example.model.SeekbarStyle
import com.example.model.UserPlaylist
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.aureliaSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "aurelia_settings_v2"
)

class AudioSettingsRepository(context: Context) {

    private val appContext = context.applicationContext

    private object Keys {
        val SPEED = floatPreferencesKey("playback_speed")
        val PITCH_SEMITONES = floatPreferencesKey("pitch_semitones")
        val PRESERVE_PITCH = booleanPreferencesKey("preserve_pitch")
        val SHUFFLE_ENABLED = booleanPreferencesKey("shuffle_enabled")
        val REPEAT_MODE = intPreferencesKey("repeat_mode")
        val SEEKBAR_STYLE = stringPreferencesKey("seekbar_style")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val GAPLESS_PLAYBACK = booleanPreferencesKey("gapless_playback")

        val EQUALIZER_JSON = stringPreferencesKey("equalizer_json")
        val MINI_PLAYER_JSON = stringPreferencesKey("mini_player_json")
        val NAV_CONFIG_JSON = stringPreferencesKey("nav_config_json")

        val APP_ICON_KEY = stringPreferencesKey("app_icon_key")
        val CUSTOM_ICON_PATH = stringPreferencesKey("custom_icon_path")
        val CUSTOM_ICON_ZOOM = floatPreferencesKey("custom_icon_zoom")

        val FAVORITES_JSON = stringPreferencesKey("favorites_json")
        val PLAYLISTS_JSON = stringPreferencesKey("playlists_json")
        val LEGACY_MIGRATED = booleanPreferencesKey("legacy_migrated_v1")
    }

    val settingsFlow: Flow<AudioSettings> = appContext.aureliaSettingsDataStore.data.map { prefs ->
        val seekbarRaw = prefs[Keys.SEEKBAR_STYLE] ?: SeekbarStyle.GLOW.name
        val seekbar = runCatching { SeekbarStyle.valueOf(seekbarRaw) }.getOrDefault(SeekbarStyle.GLOW)
        AudioSettings(
            speed = (prefs[Keys.SPEED] ?: 1.0f).coerceIn(
                AudioSettings.MIN_SPEED,
                AudioSettings.MAX_SPEED
            ),
            pitchSemitones = (prefs[Keys.PITCH_SEMITONES] ?: 0.0f).coerceIn(
                AudioSettings.MIN_PITCH_SEMITONES,
                AudioSettings.MAX_PITCH_SEMITONES
            ),
            preservePitch = prefs[Keys.PRESERVE_PITCH] ?: true,
            shuffleEnabled = prefs[Keys.SHUFFLE_ENABLED] ?: false,
            repeatMode = prefs[Keys.REPEAT_MODE] ?: Player.REPEAT_MODE_OFF,
            seekbarStyle = seekbar,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: false,
            gaplessPlayback = prefs[Keys.GAPLESS_PLAYBACK] ?: true,
        )
    }

    val equalizerFlow: Flow<EqualizerSettings> = appContext.aureliaSettingsDataStore.data.map { prefs ->
        SettingsSerialization.decodeEqualizer(prefs[Keys.EQUALIZER_JSON])
    }

    val miniPlayerFlow: Flow<MiniPlayerConfig> = appContext.aureliaSettingsDataStore.data.map { prefs ->
        SettingsSerialization.decodeMiniPlayer(prefs[Keys.MINI_PLAYER_JSON])
    }

    val navConfigFlow: Flow<NavConfig> = appContext.aureliaSettingsDataStore.data.map { prefs ->
        SettingsSerialization.decodeNavConfig(prefs[Keys.NAV_CONFIG_JSON])
    }

    val appIconFlow: Flow<AppIconConfig> = appContext.aureliaSettingsDataStore.data.map { prefs ->
        AppIconConfig(
            activeIconKey = prefs[Keys.APP_ICON_KEY] ?: AppIconCatalog.DEFAULT_KEY,
            customIconPath = prefs[Keys.CUSTOM_ICON_PATH],
            customCropZoom = prefs[Keys.CUSTOM_ICON_ZOOM] ?: 1f,
        )
    }

    val favoriteIdsFlow: Flow<Set<Long>> = appContext.aureliaSettingsDataStore.data.map { prefs ->
        SettingsSerialization.decodeIdSet(prefs[Keys.FAVORITES_JSON])
    }

    val playlistsFlow: Flow<List<UserPlaylist>> = appContext.aureliaSettingsDataStore.data.map { prefs ->
        SettingsSerialization.decodePlaylists(prefs[Keys.PLAYLISTS_JSON])
    }

    suspend fun migrateLegacyIfNeeded() {
        appContext.aureliaSettingsDataStore.edit { prefs ->
            if (prefs[Keys.LEGACY_MIGRATED] == true) return@edit
            val legacy = appContext.getSharedPreferences("aurelia_preferences", Context.MODE_PRIVATE)
            if (legacy.all.isNotEmpty()) {
                if (legacy.contains("playback_speed")) {
                    prefs[Keys.SPEED] = legacy.getFloat("playback_speed", 1.0f)
                        .coerceIn(AudioSettings.MIN_SPEED, AudioSettings.MAX_SPEED)
                }
                if (legacy.contains("pitch_semitones")) {
                    prefs[Keys.PITCH_SEMITONES] = legacy.getFloat("pitch_semitones", 0.0f)
                        .coerceIn(AudioSettings.MIN_PITCH_SEMITONES, AudioSettings.MAX_PITCH_SEMITONES)
                }
                if (legacy.contains("preserve_pitch")) {
                    prefs[Keys.PRESERVE_PITCH] = legacy.getBoolean("preserve_pitch", true)
                }
                if (legacy.contains("keep_screen_on")) {
                    prefs[Keys.KEEP_SCREEN_ON] = legacy.getBoolean("keep_screen_on", false)
                }
            }
            prefs[Keys.LEGACY_MIGRATED] = true
        }
    }

    suspend fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(AudioSettings.MIN_SPEED, AudioSettings.MAX_SPEED)
        appContext.aureliaSettingsDataStore.edit { prefs -> prefs[Keys.SPEED] = clamped }
    }

    suspend fun setPitchSemitones(semitones: Float) {
        val clamped = semitones.coerceIn(
            AudioSettings.MIN_PITCH_SEMITONES,
            AudioSettings.MAX_PITCH_SEMITONES
        )
        appContext.aureliaSettingsDataStore.edit { prefs -> prefs[Keys.PITCH_SEMITONES] = clamped }
    }

    suspend fun setPreservePitch(preserve: Boolean) {
        appContext.aureliaSettingsDataStore.edit { prefs -> prefs[Keys.PRESERVE_PITCH] = preserve }
    }

    suspend fun resetSpeed() = setSpeed(1.0f)
    suspend fun resetPitch() = setPitchSemitones(0.0f)

    suspend fun resetAllAudioTuning() {
        appContext.aureliaSettingsDataStore.edit { prefs ->
            prefs[Keys.SPEED] = 1.0f
            prefs[Keys.PITCH_SEMITONES] = 0.0f
            prefs[Keys.PRESERVE_PITCH] = true
        }
    }

    suspend fun setShuffleEnabled(enabled: Boolean) {
        appContext.aureliaSettingsDataStore.edit { prefs -> prefs[Keys.SHUFFLE_ENABLED] = enabled }
    }

    suspend fun setRepeatMode(mode: Int) {
        appContext.aureliaSettingsDataStore.edit { prefs -> prefs[Keys.REPEAT_MODE] = mode }
    }

    suspend fun setSeekbarStyle(style: SeekbarStyle) {
        appContext.aureliaSettingsDataStore.edit { prefs -> prefs[Keys.SEEKBAR_STYLE] = style.name }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        appContext.aureliaSettingsDataStore.edit { prefs -> prefs[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setGaplessPlayback(enabled: Boolean) {
        appContext.aureliaSettingsDataStore.edit { prefs -> prefs[Keys.GAPLESS_PLAYBACK] = enabled }
    }

    suspend fun updateEqualizer(transform: (EqualizerSettings) -> EqualizerSettings) {
        appContext.aureliaSettingsDataStore.edit { prefs ->
            val current = SettingsSerialization.decodeEqualizer(prefs[Keys.EQUALIZER_JSON])
            prefs[Keys.EQUALIZER_JSON] = SettingsSerialization.encodeEqualizer(transform(current))
        }
    }

    suspend fun saveMiniPlayerConfig(config: MiniPlayerConfig) {
        appContext.aureliaSettingsDataStore.edit { prefs ->
            prefs[Keys.MINI_PLAYER_JSON] = SettingsSerialization.encodeMiniPlayer(config)
        }
    }

    suspend fun saveNavConfig(config: NavConfig) {
        appContext.aureliaSettingsDataStore.edit { prefs ->
            prefs[Keys.NAV_CONFIG_JSON] = SettingsSerialization.encodeNavConfig(config.sanitized())
        }
    }

    suspend fun setAppIconConfig(iconKey: String, customPath: String? = null, zoom: Float = 1f) {
        appContext.aureliaSettingsDataStore.edit { prefs ->
            prefs[Keys.APP_ICON_KEY] = iconKey
            if (customPath != null) {
                prefs[Keys.CUSTOM_ICON_PATH] = customPath
                prefs[Keys.CUSTOM_ICON_ZOOM] = zoom
            } else if (iconKey == AppIconCatalog.DEFAULT_KEY) {
                prefs.remove(Keys.CUSTOM_ICON_PATH)
                prefs[Keys.CUSTOM_ICON_ZOOM] = 1f
            }
        }
    }

    suspend fun toggleFavorite(trackId: Long) {
        appContext.aureliaSettingsDataStore.edit { prefs ->
            val current = SettingsSerialization.decodeIdSet(prefs[Keys.FAVORITES_JSON]).toMutableSet()
            if (!current.add(trackId)) {
                current.remove(trackId)
            }
            prefs[Keys.FAVORITES_JSON] = SettingsSerialization.encodeIdSet(current)
        }
    }

    suspend fun createPlaylist(name: String, initialTrackId: Long? = null): UserPlaylist {
        val cleanName = name.trim().ifEmpty { "My Playlist" }
        val created = UserPlaylist(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            trackIds = listOfNotNull(initialTrackId),
        )
        appContext.aureliaSettingsDataStore.edit { prefs ->
            val current = SettingsSerialization.decodePlaylists(prefs[Keys.PLAYLISTS_JSON])
            prefs[Keys.PLAYLISTS_JSON] = SettingsSerialization.encodePlaylists(current + created)
        }
        return created
    }

    suspend fun renamePlaylist(playlistId: String, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        appContext.aureliaSettingsDataStore.edit { prefs ->
            val updated = SettingsSerialization.decodePlaylists(prefs[Keys.PLAYLISTS_JSON]).map {
                if (it.id == playlistId) it.copy(name = clean) else it
            }
            prefs[Keys.PLAYLISTS_JSON] = SettingsSerialization.encodePlaylists(updated)
        }
    }

    suspend fun deletePlaylist(playlistId: String) {
        appContext.aureliaSettingsDataStore.edit { prefs ->
            val updated = SettingsSerialization.decodePlaylists(prefs[Keys.PLAYLISTS_JSON])
                .filterNot { it.id == playlistId }
            prefs[Keys.PLAYLISTS_JSON] = SettingsSerialization.encodePlaylists(updated)
        }
    }

    suspend fun addTrackToPlaylist(playlistId: String, trackId: Long) {
        appContext.aureliaSettingsDataStore.edit { prefs ->
            val updated = SettingsSerialization.decodePlaylists(prefs[Keys.PLAYLISTS_JSON]).map {
                if (it.id == playlistId && !it.trackIds.contains(trackId)) {
                    it.copy(trackIds = it.trackIds + trackId)
                } else it
            }
            prefs[Keys.PLAYLISTS_JSON] = SettingsSerialization.encodePlaylists(updated)
        }
    }

    suspend fun removeTrackFromPlaylist(playlistId: String, trackId: Long) {
        appContext.aureliaSettingsDataStore.edit { prefs ->
            val updated = SettingsSerialization.decodePlaylists(prefs[Keys.PLAYLISTS_JSON]).map {
                if (it.id == playlistId) {
                    it.copy(trackIds = it.trackIds.filterNot { id -> id == trackId })
                } else it
            }
            prefs[Keys.PLAYLISTS_JSON] = SettingsSerialization.encodePlaylists(updated)
        }
    }
}
