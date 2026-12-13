package com.example

import com.example.data.SettingsSerialization
import com.example.model.AppIconCatalog
import com.example.model.BuiltInEqPresets
import com.example.model.CustomEqPreset
import com.example.model.EqualizerSettings
import com.example.model.MiniPlayerConfig
import com.example.model.MiniPlayerPreset
import com.example.model.NavConfig
import com.example.model.NavDestination
import com.example.model.NavIconStyle
import com.example.model.NavItemConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AureliaCustomizationTest {

    @Test
    fun `equalizer has 11 built-in presets and computes positive bass boost curve`() {
        assertEquals(11, BuiltInEqPresets.all.size)
        val bands = BuiltInEqPresets.computeBandLevelsMb(
            presetId = "bass_boost",
            centerFreqsHz = listOf(60, 230, 910, 3600, 14000),
            minMb = -1500,
            maxMb = 1500
        )
        assertEquals(5, bands.size)
        assertTrue(bands[0] > bands[2])
        assertTrue(bands[0] >= 600)
    }

    @Test
    fun `stereo balance gains attenuate opposite channel smoothly`() {
        val (centerL, centerR) = BuiltInEqPresets.computeStereoBalanceGains(0f)
        assertEquals(1f, centerL, 0.001f)
        assertEquals(1f, centerR, 0.001f)

        val (leftOnlyL, leftOnlyR) = BuiltInEqPresets.computeStereoBalanceGains(-1f)
        assertEquals(1f, leftOnlyL, 0.001f)
        assertEquals(0f, leftOnlyR, 0.001f)

        val (rightHalfL, rightHalfR) = BuiltInEqPresets.computeStereoBalanceGains(0.5f)
        assertEquals(0.5f, rightHalfL, 0.001f)
        assertEquals(1f, rightHalfR, 0.001f)
    }

    @Test
    fun `navConfig sanitization keeps Settings visible and preserves all destinations`() {
        val unsafe = NavConfig(
            items = listOf(
                NavItemConfig(NavDestination.SETTINGS, visible = false),
                NavItemConfig(NavDestination.HOME, visible = false),
                NavItemConfig(NavDestination.SONGS, visible = false),
            ),
            iconStyle = NavIconStyle.AESTHETIC
        )
        val clean = unsafe.sanitized()
        assertEquals(NavDestination.entries.size, clean.items.size)
        assertTrue(clean.visibleItems.any { it.destination == NavDestination.SETTINGS })
        assertTrue(clean.visibleItems.size >= 2)
    }

    @Test
    fun `appIconCatalog defines 16 built-in gallery icons plus default icon`() {
        assertEquals(16, AppIconCatalog.builtInGallery.size)
        assertEquals(17, AppIconCatalog.allManifestOptions.size)
    }

    @Test
    fun `settings serialization round-trips equalizer, mini player, and navigation configs`() {
        val eq = EqualizerSettings(
            enabled = true,
            activePresetId = "custom_1",
            bandLevelsMb = listOf(300, 100, -100, 200, 400),
            bassBoostStrength = 650,
            virtualizerStrength = 400,
            preampGainDb = 3.5f,
            balance = -0.25f,
            customPresets = listOf(CustomEqPreset("custom_1", "Late Night", listOf(300, 100, -100, 200, 400)))
        )
        val decodedEq = SettingsSerialization.decodeEqualizer(SettingsSerialization.encodeEqualizer(eq))
        assertEquals(eq, decodedEq)

        val mini = MiniPlayerConfig.fromPreset(MiniPlayerPreset.STYLE_D_ARTWORK_FOCUSED)
        val decodedMini = SettingsSerialization.decodeMiniPlayer(SettingsSerialization.encodeMiniPlayer(mini))
        assertEquals(mini, decodedMini)

        val nav = NavConfig(iconStyle = NavIconStyle.MODERN_ROUNDED, barHeightDp = 70)
        val decodedNav = SettingsSerialization.decodeNavConfig(SettingsSerialization.encodeNavConfig(nav))
        assertEquals(nav.sanitized(), decodedNav)
    }

    @Test
    fun `audioArtworkCache calculateInSampleSize picks largest power-of-2 meeting target bucket`() {
        assertEquals(1, com.example.data.AudioArtworkCache.calculateInSampleSize(192, 192, 192, 192))
        assertEquals(4, com.example.data.AudioArtworkCache.calculateInSampleSize(1000, 1000, 192, 192))
        assertEquals(8, com.example.data.AudioArtworkCache.calculateInSampleSize(2048, 2048, 192, 192))
        assertEquals(2, com.example.data.AudioArtworkCache.calculateInSampleSize(1600, 1600, 640, 640))
    }

    @Test
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    fun `stereoBalanceAudioProcessor attenuates channels without allocations`() {
        val processor = com.example.playback.StereoBalanceAudioProcessor()
        val format = androidx.media3.common.audio.AudioProcessor.AudioFormat(
            44100,
            2,
            androidx.media3.common.C.ENCODING_PCM_16BIT
        )
        processor.configure(format)
        @Suppress("DEPRECATION")
        processor.flush()

        val input = java.nio.ByteBuffer.allocateDirect(8)
            .order(java.nio.ByteOrder.nativeOrder())
        input.putShort(10000).putShort(10000)
        input.putShort(-8000).putShort(8000)
        input.flip()

        processor.setBalance(-0.5f)
        processor.queueInput(input)
        val output = processor.getOutput()
        assertEquals(8, output.remaining())
        // Frame 1: left stays 10000, right scaled by 0.5 -> 5000
        assertEquals(10000.toShort(), output.short)
        assertEquals(5000.toShort(), output.short)
        // Frame 2: left stays -8000, right scaled by 0.5 -> 4000
        assertEquals((-8000).toShort(), output.short)
        assertEquals(4000.toShort(), output.short)
    }

    @Test
    fun `playbackPositionState and playbackStateSnapshot remain cleanly decoupled`() {
        val pos1 = com.example.playback.PlaybackPositionState(positionMs = 15_000L, durationMs = 180_000L)
        val pos2 = com.example.playback.PlaybackPositionState(positionMs = 15_250L, durationMs = 180_000L)
        val snap = com.example.playback.PlaybackStateSnapshot(currentMediaId = "42", isPlaying = true)
        assertTrue(pos1 != pos2)
        assertEquals("42", snap.currentMediaId)
        assertTrue(snap.isPlaying)
    }

    @Test
    fun `sessionRefreshGuard allows initial refresh exactly once per session`() {
        val guard = com.example.data.SessionRefreshGuard()
        assertFalse(guard.hasConsumedInitialRefresh())
        assertTrue(guard.tryConsumeInitialRefresh())
        assertTrue(guard.hasConsumedInitialRefresh())
        assertFalse(guard.tryConsumeInitialRefresh())
        assertFalse(guard.tryConsumeInitialRefresh())
    }

    @Test
    fun `sheetDismissMath handles flick velocity, distance threshold, and upward cancel`() {
        // Fast downward flick dismisses even when barely dragged
        assertTrue(
            com.example.ui.components.SheetDismissMath.shouldDismiss(
                expandProgress = 0.96f,
                velocityYPxPerSec = 900f
            )
        )
        // Crossing >22% downward threshold (expandProgress < 0.78) with calm release dismisses
        assertTrue(
            com.example.ui.components.SheetDismissMath.shouldDismiss(
                expandProgress = 0.70f,
                velocityYPxPerSec = 100f
            )
        )
        // Gentle partial drag above threshold snaps back open
        assertFalse(
            com.example.ui.components.SheetDismissMath.shouldDismiss(
                expandProgress = 0.86f,
                velocityYPxPerSec = 120f
            )
        )
        // Strong upward flick cancels dismissal even past halfway
        assertFalse(
            com.example.ui.components.SheetDismissMath.shouldDismiss(
                expandProgress = 0.45f,
                velocityYPxPerSec = -650f
            )
        )
    }
}
