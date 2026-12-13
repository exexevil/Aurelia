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
}
