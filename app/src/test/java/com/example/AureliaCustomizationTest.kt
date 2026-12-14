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

    @Test
    fun `folderPathNormalizer unifies MediaStore and SAF keys and prevents name collisions`() {
        val safEnglish = com.example.data.FolderPathNormalizer.canonicalKeyFromDocumentId(
            authority = "com.android.externalstorage.documents",
            documentId = "primary:Music/English"
        )
        val msEnglish = com.example.data.FolderPathNormalizer.canonicalKeyFromMediaStore(
            volumeName = "external_primary",
            relativePath = "Music/English/",
            legacyDataDir = null
        )
        assertEquals("primary:music/english", safEnglish)
        assertEquals(safEnglish, msEnglish)

        // Subtree boundary safety: "primary:music" contains "primary:music/bangla"
        // but must NEVER match "primary:music_videos" or "primary:download/music"
        assertTrue(com.example.data.FolderPathNormalizer.isSameOrDescendant("primary:music", "primary:music/bangla"))
        assertFalse(com.example.data.FolderPathNormalizer.isSameOrDescendant("primary:music", "primary:music_videos"))
        assertFalse(com.example.data.FolderPathNormalizer.isSameOrDescendant("primary:music", "primary:download/music"))

        // SAF track IDs are deterministic and strictly positive
        val safId1 = com.example.data.FolderPathNormalizer.deterministicSafTrackId(
            documentUriString = "content://com.android.externalstorage.documents/tree/primary%3AMusic/document/primary%3AMusic%2Fsong.mp3",
            canonicalFileKey = "primary:music/song.mp3"
        )
        val safId2 = com.example.data.FolderPathNormalizer.deterministicSafTrackId(
            documentUriString = "content://com.android.externalstorage.documents/tree/primary%3AMusic/document/primary%3AMusic%2Fsong.mp3",
            canonicalFileKey = "primary:music/song.mp3"
        )
        assertEquals(safId1, safId2)
        assertTrue(safId1 >= 1_000_000_000_000L)
        assertEquals("Internal Storage / music / english", com.example.data.FolderPathNormalizer.locationLabelFromKey(safEnglish))
    }

    @Test
    fun `folderVisibilityEngine handles toggling OFF and ON, nested folders, deduplication, revoked SAF, and hidden songs`() {
        val tracks = listOf(
            com.example.data.TrackVisibilityDescriptor(1L, "primary:music", "anthem.mp3", 4_200_000L, sourceType = com.example.model.TrackSourceType.MEDIA_STORE),
            // Duplicate physical file discovered by both MediaStore and SAF
            com.example.data.TrackVisibilityDescriptor(1_000_000_000_001L, "primary:music", "anthem.mp3", 4_200_000L, sourceType = com.example.model.TrackSourceType.DOCUMENT_TREE),
            com.example.data.TrackVisibilityDescriptor(2L, "primary:music/bangla", "shonar.mp3", 5_100_000L, sourceType = com.example.model.TrackSourceType.MEDIA_STORE),
            com.example.data.TrackVisibilityDescriptor(3L, "primary:music/english", "horizon.mp3", 3_900_000L, sourceType = com.example.model.TrackSourceType.MEDIA_STORE),
            com.example.data.TrackVisibilityDescriptor(4L, "primary:podcasts", "episode1.mp3", 9_000_000L, sourceType = com.example.model.TrackSourceType.MEDIA_STORE),
            com.example.data.TrackVisibilityDescriptor(1_000_000_000_002L, "primary:recordings", "voice_note.m4a", 1_500_000L, sourceType = com.example.model.TrackSourceType.DOCUMENT_TREE),
        )

        val foldersAllOn = listOf(
            com.example.model.ManagedFolder("primary:music", "Music", "Internal Storage / Music", isEnabled = true, hasValidPermission = true),
            com.example.model.ManagedFolder("primary:music/english", "English", "Internal Storage / Music / English", isEnabled = true, hasValidPermission = true),
            com.example.model.ManagedFolder("primary:podcasts", "Podcasts", "Internal Storage / Podcasts", isEnabled = true, hasValidPermission = true),
            com.example.model.ManagedFolder("primary:recordings", "Recordings", "Internal Storage / Recordings", isEnabled = true, hasValidPermission = true),
        )

        // All enabled: 5 unique tracks (duplicate SAF anthem.mp3 deduplicates to MediaStore ID 1)
        val visibleAll = com.example.data.FolderVisibilityEngine.filterVisibleDescriptors(
            allTracks = tracks,
            managedFolders = foldersAllOn,
            hiddenTrackIds = emptySet()
        )
        assertEquals(listOf(1L, 2L, 3L, 4L, 1_000_000_000_002L), visibleAll.map { it.id })

        // Turn parent Music OFF while registered child Music/English stays ON:
        // Unregistered descendant Music/Bangla hides cleanly, Podcasts & Music/English stay visible
        val parentOffChildOn = foldersAllOn.map {
            if (it.folderKey == "primary:music") it.copy(isEnabled = false) else it
        }
        val visibleAfterParentOff = com.example.data.FolderVisibilityEngine.filterVisibleDescriptors(
            allTracks = tracks,
            managedFolders = parentOffChildOn,
            hiddenTrackIds = emptySet()
        )
        assertEquals(listOf(3L, 4L, 1_000_000_000_002L), visibleAfterParentOff.map { it.id })

        // Revoked SAF permission on Recordings hides SAF-only track 1_000_000_000_002L
        val revokedSaf = foldersAllOn.map {
            if (it.folderKey == "primary:recordings") it.copy(hasValidPermission = false) else it
        }
        val visibleAfterRevoke = com.example.data.FolderVisibilityEngine.filterVisibleDescriptors(
            allTracks = tracks,
            managedFolders = revokedSaf,
            hiddenTrackIds = emptySet()
        )
        assertFalse(visibleAfterRevoke.any { it.id == 1_000_000_000_002L })

        // Individually hidden song (id = 4L) stays hidden even when all folders are ON
        val visibleWithHidden = com.example.data.FolderVisibilityEngine.filterVisibleDescriptors(
            allTracks = tracks,
            managedFolders = foldersAllOn,
            hiddenTrackIds = setOf(4L)
        )
        assertEquals(listOf(1L, 2L, 3L, 1_000_000_000_002L), visibleWithHidden.map { it.id })
    }
}
