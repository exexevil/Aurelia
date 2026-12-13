package com.example.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import androidx.media3.common.C
import com.example.model.BuiltInEqPresets
import com.example.model.EqualizerSettings
import com.example.model.HardwareEqCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

/**
 * Publishes real-time device AudioEffect capabilities discovered from ExoPlayer's active
 * audioSessionId so the Equalizer UI always mirrors actual hardware bands and frequencies.
 */
object AudioEffectsBridge {
    private val _capabilities = MutableStateFlow(HardwareEqCapabilities())
    val capabilities: StateFlow<HardwareEqCapabilities> = _capabilities.asStateFlow()

    internal fun publish(capabilities: HardwareEqCapabilities) {
        _capabilities.value = capabilities
    }

    internal fun resetUnbound() {
        _capabilities.value = HardwareEqCapabilities(isBoundToAudioSession = false)
    }
}

/**
 * Manages single instances of Android hardware audio effects (`Equalizer`, `BassBoost`,
 * `Virtualizer`, `LoudnessEnhancer`) attached strictly to ExoPlayer's real audioSessionId.
 */
class AureliaAudioEffectsManager {

    private var boundSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    private var latestCapabilities = HardwareEqCapabilities()
    private var latestSettings = EqualizerSettings()

    fun attachToSession(sessionId: Int) {
        if (sessionId == C.AUDIO_SESSION_ID_UNSET || sessionId <= 0) return
        if (boundSessionId == sessionId && equalizer != null) {
            applySettings(latestSettings)
            return
        }

        releaseEffectsOnly()
        boundSessionId = sessionId

        var bandCount = 5
        var minMb = -1500
        var maxMb = 1500
        val centerFreqsHz = mutableListOf<Int>()

        try {
            val eq = Equalizer(0, sessionId)
            equalizer = eq
            bandCount = eq.numberOfBands.toInt().coerceAtLeast(1)
            val range = eq.bandLevelRange
            if (range.size >= 2) {
                minMb = range[0].toInt()
                maxMb = range[1].toInt()
            }
            for (b in 0 until bandCount) {
                val freqHz = (eq.getCenterFreq(b.toShort()) / 1000).coerceAtLeast(20)
                centerFreqsHz.add(freqHz)
            }
        } catch (_: Exception) {
            equalizer = null
        }

        val bassSupported = try {
            bassBoost = BassBoost(0, sessionId)
            bassBoost?.strengthSupported == true
        } catch (_: Exception) {
            bassBoost = null
            false
        }

        val virtSupported = try {
            virtualizer = Virtualizer(0, sessionId)
            virtualizer?.strengthSupported == true
        } catch (_: Exception) {
            virtualizer = null
            false
        }

        val loudnessSupported = try {
            loudnessEnhancer = LoudnessEnhancer(sessionId)
            true
        } catch (_: Exception) {
            loudnessEnhancer = null
            false
        }

        val caps = HardwareEqCapabilities(
            isBoundToAudioSession = true,
            audioSessionId = sessionId,
            bandCount = bandCount,
            minBandLevelMb = minMb,
            maxBandLevelMb = maxMb,
            centerFreqsHz = if (centerFreqsHz.isNotEmpty()) centerFreqsHz else latestCapabilities.centerFreqsHz,
            bassBoostSupported = bassSupported,
            virtualizerSupported = virtSupported,
            loudnessSupported = loudnessSupported,
        )
        latestCapabilities = caps
        AudioEffectsBridge.publish(caps)
        applySettings(latestSettings)
    }

    fun applySettings(settings: EqualizerSettings) {
        latestSettings = settings
        val enabled = settings.enabled

        equalizer?.let { eq ->
            try {
                eq.enabled = enabled
                val bandCount = eq.numberOfBands.toInt()
                val range = eq.bandLevelRange
                val minMb = range.getOrElse(0) { (-1500).toShort() }.toInt()
                val maxMb = range.getOrElse(1) { 1500.toShort() }.toInt()
                val normalized = BuiltInEqPresets.normalizeBandCount(settings.bandLevelsMb, bandCount)
                for (band in 0 until bandCount) {
                    val targetMb = if (enabled) {
                        normalized[band].coerceIn(minMb, maxMb)
                    } else {
                        0
                    }
                    eq.setBandLevel(band.toShort(), targetMb.toShort())
                }
            } catch (_: Exception) {
            }
        }

        bassBoost?.let { bb ->
            try {
                val strength = if (enabled) settings.bassBoostStrength.coerceIn(0, 1000) else 0
                bb.enabled = enabled && strength > 0
                if (bb.strengthSupported) {
                    bb.setStrength(strength.toShort())
                }
            } catch (_: Exception) {
            }
        }

        virtualizer?.let { virt ->
            try {
                val strength = if (enabled) settings.virtualizerStrength.coerceIn(0, 1000) else 0
                virt.enabled = enabled && strength > 0
                if (virt.strengthSupported) {
                    virt.setStrength(strength.toShort())
                }
            } catch (_: Exception) {
            }
        }

        loudnessEnhancer?.let { le ->
            try {
                val gainMb = if (enabled) {
                    (settings.preampGainDb * 100f).roundToInt().coerceIn(-1200, 1200)
                } else {
                    0
                }
                le.enabled = enabled && gainMb > 0
                le.setTargetGain(gainMb.coerceAtLeast(0))
            } catch (_: Exception) {
            }
        }
    }

    private fun releaseEffectsOnly() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
    }

    fun release() {
        releaseEffectsOnly()
        boundSessionId = C.AUDIO_SESSION_ID_UNSET
        AudioEffectsBridge.resetUnbound()
    }
}
