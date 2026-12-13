package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.media3.common.Player
import com.example.model.AudioSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.audioSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lumina_audio_settings"
)

class AudioSettingsRepository(private val context: Context) {

    private object Keys {
        val SPEED = floatPreferencesKey("playback_speed")
        val PITCH_SEMITONES = floatPreferencesKey("pitch_semitones")
        val PRESERVE_PITCH = booleanPreferencesKey("preserve_pitch")
        val SHUFFLE_ENABLED = booleanPreferencesKey("shuffle_enabled")
        val REPEAT_MODE = intPreferencesKey("repeat_mode")
    }

    val settingsFlow: Flow<AudioSettings> = context.audioSettingsDataStore.data.map { prefs ->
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
        )
    }

    suspend fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(AudioSettings.MIN_SPEED, AudioSettings.MAX_SPEED)
        context.audioSettingsDataStore.edit { prefs ->
            prefs[Keys.SPEED] = clamped
        }
    }

    suspend fun setPitchSemitones(semitones: Float) {
        val clamped = semitones.coerceIn(
            AudioSettings.MIN_PITCH_SEMITONES,
            AudioSettings.MAX_PITCH_SEMITONES
        )
        context.audioSettingsDataStore.edit { prefs ->
            prefs[Keys.PITCH_SEMITONES] = clamped
        }
    }

    suspend fun setPreservePitch(preserve: Boolean) {
        context.audioSettingsDataStore.edit { prefs ->
            prefs[Keys.PRESERVE_PITCH] = preserve
        }
    }

    suspend fun resetSpeed() {
        setSpeed(1.0f)
    }

    suspend fun resetPitch() {
        setPitchSemitones(0.0f)
    }

    suspend fun resetAllAudioTuning() {
        context.audioSettingsDataStore.edit { prefs ->
            prefs[Keys.SPEED] = 1.0f
            prefs[Keys.PITCH_SEMITONES] = 0.0f
            prefs[Keys.PRESERVE_PITCH] = true
        }
    }

    suspend fun setShuffleEnabled(enabled: Boolean) {
        context.audioSettingsDataStore.edit { prefs ->
            prefs[Keys.SHUFFLE_ENABLED] = enabled
        }
    }

    suspend fun setRepeatMode(mode: Int) {
        context.audioSettingsDataStore.edit { prefs ->
            prefs[Keys.REPEAT_MODE] = mode
        }
    }
}
