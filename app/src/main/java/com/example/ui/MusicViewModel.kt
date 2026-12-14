package com.example.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import com.example.AureliaApplication
import com.example.data.AppIconManager
import com.example.data.AudioSettingsRepository
import com.example.data.FolderVisibilityEngine
import com.example.data.MusicLibraryRepository
import com.example.model.AlbumGroup
import com.example.model.AppIconCatalog
import com.example.model.AppIconConfig
import com.example.model.ArtistGroup
import com.example.model.AudioSettings
import com.example.model.AudioTrack
import com.example.model.BuiltInEqPresets
import com.example.model.CustomEqPreset
import com.example.model.EqualizerSettings
import com.example.model.FolderGroup
import com.example.model.HardwareEqCapabilities
import com.example.model.HiddenTrackInfo
import com.example.model.ManagedFolder
import com.example.model.MiniPlayerConfig
import com.example.model.MiniPlayerPreset
import com.example.model.NavConfig
import com.example.model.NavDestination
import com.example.model.SeekbarStyle
import com.example.model.UserPlaylist
import com.example.playback.AudioEffectsBridge
import com.example.playback.PlaybackController
import com.example.playback.PlaybackPositionState
import com.example.playback.PlaybackStateSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

enum class SettingsSubPage {
    ROOT,
    MANAGE_FOLDERS,
    HIDDEN_SONGS,
    EQUALIZER,
    MINI_PLAYER,
    NAVIGATION,
    APP_ICON,
}

@Immutable
private data class IndexedLibrary(
    val visibleTracks: List<AudioTrack> = emptyList(),
    val allTrackById: Map<Long, AudioTrack> = emptyMap(),
    val albums: List<AlbumGroup> = emptyList(),
    val artists: List<ArtistGroup> = emptyList(),
    val folders: List<FolderGroup> = emptyList(),
    val managedFolders: List<ManagedFolder> = emptyList(),
    val hiddenTracks: List<HiddenTrackInfo> = emptyList(),
    val hiddenTrackIds: Set<Long> = emptySet(),
)

@Immutable
data class MusicUiState(
    val hasPermission: Boolean = false,
    val hasSafFolders: Boolean = false,
    val isScanning: Boolean = false,
    val searchQuery: String = "",
    val activeDestination: NavDestination = NavDestination.SONGS,
    val settingsSubPage: SettingsSubPage = SettingsSubPage.ROOT,
    val selectedAlbumId: Long? = null,
    val selectedArtistName: String? = null,
    val selectedFolderPath: String? = null,
    val selectedPlaylistId: String? = null,
    val allTracks: List<AudioTrack> = emptyList(),
    val filteredTracks: List<AudioTrack> = emptyList(),
    val albums: List<AlbumGroup> = emptyList(),
    val artists: List<ArtistGroup> = emptyList(),
    val folders: List<FolderGroup> = emptyList(),
    val managedFolders: List<ManagedFolder> = emptyList(),
    val hiddenTracks: List<HiddenTrackInfo> = emptyList(),
    val hiddenTrackIds: Set<Long> = emptySet(),
    val favoriteIds: Set<Long> = emptySet(),
    val favoriteTracks: List<AudioTrack> = emptyList(),
    val playlists: List<UserPlaylist> = emptyList(),
    val currentTrack: AudioTrack? = null,
    val playback: PlaybackStateSnapshot = PlaybackStateSnapshot(),
    val settings: AudioSettings = AudioSettings(),
    val equalizer: EqualizerSettings = EqualizerSettings(),
    val eqCapabilities: HardwareEqCapabilities = HardwareEqCapabilities(),
    val miniPlayerConfig: MiniPlayerConfig = MiniPlayerConfig(),
    val navConfig: NavConfig = NavConfig(),
    val appIconConfig: AppIconConfig = AppIconConfig(),
    val statusMessage: String? = null,
) {
    val hasLibraryAccess: Boolean
        get() = hasPermission || hasSafFolders || managedFolders.isNotEmpty() || allTracks.isNotEmpty()
}

private data class TransientUiState(
    val hasPermission: Boolean = false,
    val activeDestination: NavDestination = NavDestination.SONGS,
    val settingsSubPage: SettingsSubPage = SettingsSubPage.ROOT,
    val selectedAlbumId: Long? = null,
    val selectedArtistName: String? = null,
    val selectedFolderPath: String? = null,
    val selectedPlaylistId: String? = null,
    val statusMessage: String? = null,
)

private data class CustomizationBundle(
    val equalizer: EqualizerSettings,
    val capabilities: HardwareEqCapabilities,
    val miniPlayer: MiniPlayerConfig,
    val navConfig: NavConfig,
    val appIconConfig: AppIconConfig,
)

private data class UserCollectionsBundle(
    val favoriteIds: Set<Long>,
    val favoriteTracks: List<AudioTrack>,
    val playlists: List<UserPlaylist>,
)

private data class LibraryViewBundle(
    val indexed: IndexedLibrary,
    val filteredTracks: List<AudioTrack>,
    val searchQuery: String,
    val isScanning: Boolean,
)

@OptIn(FlowPreview::class)
class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val libraryRepository: MusicLibraryRepository =
        (application as? AureliaApplication)?.libraryRepository ?: MusicLibraryRepository(application)
    private val settingsRepository = AudioSettingsRepository(application)
    val appIconManager = AppIconManager(application)

    private val playbackController = PlaybackController(application) { errorMessage ->
        _transientState.update { it.copy(statusMessage = errorMessage) }
        viewModelScope.launch {
            libraryRepository.refreshManual()
        }
    }

    /**
     * High-frequency playback timeline stream isolated from [uiState] so 250ms ticks
     * only recompose tiny progress bars / time labels instead of the entire UI tree.
     */
    val playbackPosition: StateFlow<PlaybackPositionState> = playbackController.positionState

    private val _transientState = MutableStateFlow(
        TransientUiState(hasPermission = libraryRepository.hasAudioPermission())
    )
    private val _searchQuery = MutableStateFlow("")

    // Reactive Room-backed indexing + FolderVisibilityEngine filtering on Dispatchers.Default.
    // Recomputes ONLY when cached tracks, folder ON/OFF toggles, or hidden songs change.
    private val indexedLibraryFlow: StateFlow<IndexedLibrary> = combine(
        libraryRepository.cachedTracksFlow,
        libraryRepository.managedFoldersFlow,
        libraryRepository.hiddenTracksFlow,
        libraryRepository.excludedMediaStoreKeysFlow,
    ) { allCachedTracks, managedFolders, hiddenTracks, excludedKeys ->
        val allTrackById = HashMap<Long, AudioTrack>(allCachedTracks.size)
        allCachedTracks.forEach { allTrackById[it.id] = it }

        val hiddenIds = hiddenTracks.mapTo(HashSet(hiddenTracks.size)) { it.trackId }
        val visibleTracks = FolderVisibilityEngine.filterVisibleTracks(
            allTracks = allCachedTracks,
            managedFolders = managedFolders,
            hiddenTrackIds = hiddenIds,
            excludedMediaStoreKeys = excludedKeys,
        )

        val folderCounts = FolderVisibilityEngine.computeFolderTrackCounts(
            allTracks = allCachedTracks,
            managedFolders = managedFolders,
        )
        val enrichedFolders = managedFolders.map { folder ->
            folder.copy(trackCount = folderCounts[folder.folderKey] ?: folder.trackCount)
        }

        val albums = visibleTracks
            .groupBy { it.albumId }
            .values
            .map { groupTracks ->
                val first = groupTracks.first()
                AlbumGroup(
                    albumId = first.albumId,
                    name = first.album,
                    artist = first.artist,
                    albumArtUri = first.albumArtUri,
                    sampleTrackUri = first.contentUri,
                    tracks = groupTracks.sortedBy { it.title.lowercase() }
                )
            }
            .sortedBy { it.name.lowercase() }

        val artists = visibleTracks
            .groupBy { it.artist }
            .map { (artistName, artistTracks) ->
                ArtistGroup(
                    name = artistName,
                    albumCount = artistTracks.map { it.albumId }.distinct().size,
                    tracks = artistTracks.sortedBy { it.title.lowercase() }
                )
            }
            .sortedBy { it.name.lowercase() }

        val folders = visibleTracks
            .groupBy { it.folderKey }
            .values
            .map { groupTracks ->
                val first = groupTracks.first()
                FolderGroup(
                    path = first.folderKey,
                    name = first.folderName,
                    tracks = groupTracks.sortedBy { it.title.lowercase() }
                )
            }
            .sortedBy { it.name.lowercase() }

        IndexedLibrary(
            visibleTracks = visibleTracks,
            allTrackById = allTrackById,
            albums = albums,
            artists = artists,
            folders = folders,
            managedFolders = enrichedFolders,
            hiddenTracks = hiddenTracks,
            hiddenTrackIds = hiddenIds,
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), IndexedLibrary())

    // Debounced filtering off the main thread for 5,000+ track smoothness
    private val filteredTracksFlow: StateFlow<List<AudioTrack>> = combine(
        indexedLibraryFlow,
        _searchQuery.debounce(110L),
    ) { indexed, rawQuery ->
        val query = rawQuery.trim()
        if (query.isEmpty()) {
            indexed.visibleTracks
        } else {
            indexed.visibleTracks.filter { track ->
                track.title.contains(query, ignoreCase = true) ||
                    track.artist.contains(query, ignoreCase = true) ||
                    track.album.contains(query, ignoreCase = true) ||
                    track.folderName.contains(query, ignoreCase = true)
            }
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    private val libraryViewBundleFlow = combine(
        indexedLibraryFlow,
        filteredTracksFlow,
        _searchQuery,
        libraryRepository.isScanning,
    ) { indexed, filtered, query, scanning ->
        LibraryViewBundle(indexed, filtered, query, scanning)
    }

    private val customizationFlow = combine(
        settingsRepository.equalizerFlow,
        AudioEffectsBridge.capabilities,
        settingsRepository.miniPlayerFlow,
        settingsRepository.navConfigFlow.map { it.sanitized() },
        settingsRepository.appIconFlow,
    ) { eq, caps, miniPlayer, navConfig, appIcon ->
        CustomizationBundle(eq, caps, miniPlayer, navConfig, appIcon)
    }

    private val collectionsFlow = combine(
        indexedLibraryFlow,
        settingsRepository.favoriteIdsFlow,
        settingsRepository.playlistsFlow,
    ) { indexed, favorites, playlists ->
        val favTracks = indexed.visibleTracks.filter { favorites.contains(it.id) }
        UserCollectionsBundle(favorites, favTracks, playlists)
    }.flowOn(Dispatchers.Default)

    val uiState: StateFlow<MusicUiState> = combine(
        _transientState,
        libraryViewBundleFlow,
        playbackController.state,
        settingsRepository.settingsFlow,
        customizationFlow,
    ) { transient, lib, playback, settings, custom ->
        val indexed = lib.indexed
        // Keep currentTrack resolved from allTrackById so active playback stays uninterrupted
        // even if the user disables that track's folder or hides it from browsing.
        val activeTrack = playback.currentMediaId?.toLongOrNull()?.let { id ->
            indexed.allTrackById[id]
        }
        val visibleDestinations = custom.navConfig.visibleItems.map { it.destination }
        val safeDestination = if (visibleDestinations.contains(transient.activeDestination)) {
            transient.activeDestination
        } else {
            visibleDestinations.firstOrNull() ?: NavDestination.SONGS
        }

        MusicUiState(
            hasPermission = transient.hasPermission,
            hasSafFolders = indexed.managedFolders.any { it.treeUri != null && it.hasValidPermission },
            isScanning = lib.isScanning,
            searchQuery = lib.searchQuery,
            activeDestination = safeDestination,
            settingsSubPage = transient.settingsSubPage,
            selectedAlbumId = transient.selectedAlbumId?.takeIf { id -> indexed.albums.any { it.albumId == id } },
            selectedArtistName = transient.selectedArtistName?.takeIf { n -> indexed.artists.any { it.name == n } },
            selectedFolderPath = transient.selectedFolderPath?.takeIf { p -> indexed.folders.any { it.path == p } },
            selectedPlaylistId = transient.selectedPlaylistId,
            allTracks = indexed.visibleTracks,
            filteredTracks = lib.filteredTracks,
            albums = indexed.albums,
            artists = indexed.artists,
            folders = indexed.folders,
            managedFolders = indexed.managedFolders,
            hiddenTracks = indexed.hiddenTracks,
            hiddenTrackIds = indexed.hiddenTrackIds,
            currentTrack = activeTrack,
            playback = playback,
            settings = settings,
            equalizer = custom.equalizer,
            eqCapabilities = custom.capabilities,
            miniPlayerConfig = custom.miniPlayer,
            navConfig = custom.navConfig,
            appIconConfig = custom.appIconConfig,
            statusMessage = transient.statusMessage,
        )
    }.combine(collectionsFlow) { state, collections ->
        state.copy(
            favoriteIds = collections.favoriteIds,
            favoriteTracks = collections.favoriteTracks,
            playlists = collections.playlists,
            selectedPlaylistId = state.selectedPlaylistId?.takeIf { pid ->
                collections.playlists.any { it.id == pid }
            },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MusicUiState(
            hasPermission = libraryRepository.hasAudioPermission(),
            hasSafFolders = libraryRepository.hasAnyPersistedSafFolders(),
        )
    )

    init {
        playbackController.connect()
        viewModelScope.launch {
            settingsRepository.migrateLegacyIfNeeded()
            libraryRepository.refreshOncePerSession()
        }
    }

    fun setUiForeground(foreground: Boolean) {
        playbackController.setUiForeground(foreground)
    }

    fun onPermissionUpdated(granted: Boolean) {
        _transientState.update { it.copy(hasPermission = granted) }
        viewModelScope.launch {
            libraryRepository.refreshOncePerSession()
        }
    }

    fun onForegroundResumed() {
        val granted = libraryRepository.hasAudioPermission()
        _transientState.update { it.copy(hasPermission = granted) }
        if (granted) {
            playbackController.connect()
        }
        viewModelScope.launch {
            libraryRepository.refreshOncePerSession()
        }
    }

    fun refreshLibraryManual() {
        viewModelScope.launch {
            libraryRepository.refreshManual()
            postMessage("Music library synchronized")
        }
    }

    // ---- Folder Visibility & Hidden Songs ----

    fun addSafFolder(treeUri: Uri) {
        viewModelScope.launch {
            val result = libraryRepository.addSafFolder(treeUri)
            if (!result.permissionGranted) {
                postMessage("Permission could not be persisted for \"${result.folderName}\"")
            } else if (result.alreadyManaged) {
                postMessage("Updated \"${result.folderName}\" (${result.detectedTracks} songs • ON)")
            } else {
                postMessage("Added \"${result.folderName}\" (${result.detectedTracks} songs • ON)")
            }
        }
    }

    fun setManagedFolderEnabled(folderKey: String, enabled: Boolean) {
        viewModelScope.launch {
            libraryRepository.setFolderEnabled(folderKey, enabled)
        }
    }

    fun setAllManagedFoldersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            libraryRepository.setAllFoldersEnabled(enabled)
            postMessage(if (enabled) "All folders enabled" else "All folders disabled")
        }
    }

    fun rescanManagedFolder(folderKey: String) {
        viewModelScope.launch {
            val count = libraryRepository.rescanSingleFolder(folderKey)
            postMessage("Rescanned folder • $count audio files detected")
        }
    }

    fun removeManagedFolder(folderKey: String, displayName: String) {
        viewModelScope.launch {
            libraryRepository.removeManagedFolder(folderKey)
            postMessage("Removed \"$displayName\" from Aurelia (device files untouched)")
        }
    }

    fun refreshFolderPermissions() {
        viewModelScope.launch {
            libraryRepository.refreshFolderPermissions()
        }
    }

    fun hideTrack(track: AudioTrack) {
        viewModelScope.launch {
            libraryRepository.hideTrack(track)
            postMessage("Hid \"${track.title}\" — Manage in Settings → Hidden Songs")
        }
    }

    fun unhideTrack(trackId: Long) {
        viewModelScope.launch {
            libraryRepository.unhideTrack(trackId)
            postMessage("Song restored to library")
        }
    }

    fun unhideAllTracks() {
        viewModelScope.launch {
            libraryRepository.unhideAllTracks()
            postMessage("All hidden songs restored")
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectDestination(destination: NavDestination) {
        _transientState.update { current ->
            if (current.activeDestination == destination) {
                // Re-tapping active tab cleanly pops back to that tab's root
                current.copy(
                    settingsSubPage = if (destination == NavDestination.SETTINGS) SettingsSubPage.ROOT else current.settingsSubPage,
                    selectedAlbumId = if (destination == NavDestination.ALBUMS) null else current.selectedAlbumId,
                    selectedArtistName = if (destination == NavDestination.ARTISTS) null else current.selectedArtistName,
                    selectedFolderPath = if (destination == NavDestination.FOLDERS) null else current.selectedFolderPath,
                    selectedPlaylistId = if (destination == NavDestination.PLAYLISTS) null else current.selectedPlaylistId,
                )
            } else {
                // Switching tabs preserves scroll & detail state across navigation
                current.copy(activeDestination = destination)
            }
        }
    }

    fun openSettingsSubPage(subPage: SettingsSubPage) {
        _transientState.update {
            it.copy(
                activeDestination = NavDestination.SETTINGS,
                settingsSubPage = subPage
            )
        }
    }

    fun navigateBackInSettings(): Boolean {
        val sub = _transientState.value.settingsSubPage
        return if (_transientState.value.activeDestination == NavDestination.SETTINGS && sub != SettingsSubPage.ROOT) {
            _transientState.update { it.copy(settingsSubPage = SettingsSubPage.ROOT) }
            true
        } else {
            false
        }
    }

    fun openAlbum(albumId: Long) = _transientState.update { it.copy(selectedAlbumId = albumId) }
    fun openArtist(artistName: String) = _transientState.update { it.copy(selectedArtistName = artistName) }
    fun openFolder(folderPath: String) = _transientState.update { it.copy(selectedFolderPath = folderPath) }
    fun openPlaylist(playlistId: String) = _transientState.update { it.copy(selectedPlaylistId = playlistId) }

    fun navigateBackInLibrary(): Boolean {
        val current = _transientState.value
        return when {
            current.activeDestination == NavDestination.ALBUMS && current.selectedAlbumId != null -> {
                _transientState.update { it.copy(selectedAlbumId = null) }
                true
            }
            current.activeDestination == NavDestination.ARTISTS && current.selectedArtistName != null -> {
                _transientState.update { it.copy(selectedArtistName = null) }
                true
            }
            current.activeDestination == NavDestination.FOLDERS && current.selectedFolderPath != null -> {
                _transientState.update { it.copy(selectedFolderPath = null) }
                true
            }
            current.activeDestination == NavDestination.PLAYLISTS && current.selectedPlaylistId != null -> {
                _transientState.update { it.copy(selectedPlaylistId = null) }
                true
            }
            else -> false
        }
    }

    // ---- Playback ----

    fun playTrack(track: AudioTrack, queue: List<AudioTrack>) {
        val safeQueue = if (queue.isEmpty()) listOf(track) else queue
        val index = safeQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        val settings = uiState.value.settings
        playbackController.playQueue(
            tracks = safeQueue,
            startIndex = index,
            speed = settings.speed,
            effectivePitch = settings.effectivePitch,
        )
    }

    fun shuffleAllAndPlay() {
        val tracks = uiState.value.allTracks
        if (tracks.isEmpty()) return
        val shuffled = tracks.shuffled()
        playbackController.setShuffleEnabled(true)
        viewModelScope.launch { settingsRepository.setShuffleEnabled(true) }
        playTrack(shuffled.first(), shuffled)
    }

    fun togglePlayPause() {
        val state = uiState.value
        if (!state.playback.hasQueue && state.allTracks.isNotEmpty()) {
            playTrack(state.allTracks.first(), state.allTracks)
        } else {
            playbackController.togglePlayPause()
        }
    }

    fun seekTo(positionMs: Long) = playbackController.seekTo(positionMs)
    fun skipToNext() = playbackController.skipToNext()
    fun skipToPrevious() = playbackController.skipToPrevious()

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(AudioSettings.MIN_SPEED, AudioSettings.MAX_SPEED)
        val updated = uiState.value.settings.copy(speed = clamped)
        playbackController.applyPlaybackParameters(updated.speed, updated.effectivePitch)
        viewModelScope.launch { settingsRepository.setSpeed(clamped) }
    }

    fun setPitchSemitones(semitones: Float) {
        val clamped = semitones.coerceIn(
            AudioSettings.MIN_PITCH_SEMITONES,
            AudioSettings.MAX_PITCH_SEMITONES
        )
        val updated = uiState.value.settings.copy(pitchSemitones = clamped)
        playbackController.applyPlaybackParameters(updated.speed, updated.effectivePitch)
        viewModelScope.launch { settingsRepository.setPitchSemitones(clamped) }
    }

    fun setPreservePitch(preserve: Boolean) {
        val updated = uiState.value.settings.copy(preservePitch = preserve)
        playbackController.applyPlaybackParameters(updated.speed, updated.effectivePitch)
        viewModelScope.launch { settingsRepository.setPreservePitch(preserve) }
    }

    fun resetSpeed() = setSpeed(1.0f)
    fun resetPitch() = setPitchSemitones(0.0f)

    fun resetAllAudioTuning() {
        playbackController.applyPlaybackParameters(1.0f, 1.0f)
        viewModelScope.launch {
            settingsRepository.resetAllAudioTuning()
            postMessage("Playback speed & pitch reset to default")
        }
    }

    fun toggleShuffle() {
        val next = !uiState.value.playback.shuffleEnabled
        playbackController.setShuffleEnabled(next)
        viewModelScope.launch { settingsRepository.setShuffleEnabled(next) }
    }

    fun cycleRepeatMode() {
        val next = when (uiState.value.playback.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        playbackController.setRepeatMode(next)
        viewModelScope.launch { settingsRepository.setRepeatMode(next) }
    }

    fun setSeekbarStyle(style: SeekbarStyle) {
        viewModelScope.launch { settingsRepository.setSeekbarStyle(style) }
    }

    fun setKeepScreenOn(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setKeepScreenOn(enabled) }
    }

    fun setGaplessPlayback(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setGaplessPlayback(enabled) }
    }

    // ---- Favorites & Playlists ----

    fun toggleFavorite(trackId: Long) {
        viewModelScope.launch { settingsRepository.toggleFavorite(trackId) }
    }

    fun createPlaylist(name: String, initialTrackId: Long? = null) {
        viewModelScope.launch {
            val created = settingsRepository.createPlaylist(name, initialTrackId)
            postMessage("Created playlist \"${created.name}\"")
        }
    }

    fun renamePlaylist(playlistId: String, newName: String) {
        viewModelScope.launch {
            settingsRepository.renamePlaylist(playlistId, newName)
            postMessage("Playlist renamed")
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            settingsRepository.deletePlaylist(playlistId)
            postMessage("Playlist deleted")
        }
    }

    fun addTrackToPlaylist(playlistId: String, trackId: Long) {
        viewModelScope.launch {
            settingsRepository.addTrackToPlaylist(playlistId, trackId)
            postMessage("Added track to playlist")
        }
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: Long) {
        viewModelScope.launch { settingsRepository.removeTrackFromPlaylist(playlistId, trackId) }
    }

    // ---- Equalizer & Audio Effects ----

    fun setEqualizerEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateEqualizer { it.copy(enabled = enabled) }
        }
    }

    fun selectBuiltInEqPreset(presetId: String) {
        val caps = uiState.value.eqCapabilities
        val levels = BuiltInEqPresets.computeBandLevelsMb(
            presetId = presetId,
            centerFreqsHz = caps.centerFreqsHz,
            minMb = caps.minBandLevelMb,
            maxMb = caps.maxBandLevelMb
        )
        viewModelScope.launch {
            settingsRepository.updateEqualizer { eq ->
                eq.copy(
                    enabled = true,
                    activePresetId = presetId,
                    bandLevelsMb = levels
                )
            }
        }
    }

    fun selectCustomEqPreset(preset: CustomEqPreset) {
        val caps = uiState.value.eqCapabilities
        val normalized = BuiltInEqPresets.normalizeBandCount(preset.bandLevelsMb, caps.bandCount)
            .map { it.coerceIn(caps.minBandLevelMb, caps.maxBandLevelMb) }
        viewModelScope.launch {
            settingsRepository.updateEqualizer { eq ->
                eq.copy(
                    enabled = true,
                    activePresetId = preset.id,
                    bandLevelsMb = normalized
                )
            }
        }
    }

    fun setEqBandLevel(bandIndex: Int, levelMb: Int) {
        val caps = uiState.value.eqCapabilities
        val clamped = levelMb.coerceIn(caps.minBandLevelMb, caps.maxBandLevelMb)
        viewModelScope.launch {
            settingsRepository.updateEqualizer { eq ->
                val current = BuiltInEqPresets.normalizeBandCount(eq.bandLevelsMb, caps.bandCount)
                    .toMutableList()
                if (bandIndex in current.indices) {
                    current[bandIndex] = clamped
                }
                val matchingPreset = BuiltInEqPresets.findMatchingBuiltInPresetId(
                    levelsMb = current,
                    centerFreqsHz = caps.centerFreqsHz,
                    minMb = caps.minBandLevelMb,
                    maxMb = caps.maxBandLevelMb
                ) ?: "custom"
                eq.copy(
                    enabled = true,
                    activePresetId = matchingPreset,
                    bandLevelsMb = current
                )
            }
        }
    }

    fun saveCustomEqPreset(name: String, editingId: String? = null) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val caps = uiState.value.eqCapabilities
        viewModelScope.launch {
            settingsRepository.updateEqualizer { eq ->
                val levels = BuiltInEqPresets.normalizeBandCount(eq.bandLevelsMb, caps.bandCount)
                val newId = editingId ?: "custom_${UUID.randomUUID()}"
                val updatedList = if (editingId != null) {
                    eq.customPresets.map {
                        if (it.id == editingId) it.copy(name = clean, bandLevelsMb = levels) else it
                    }
                } else {
                    eq.customPresets + CustomEqPreset(id = newId, name = clean, bandLevelsMb = levels)
                }
                eq.copy(
                    activePresetId = newId,
                    customPresets = updatedList
                )
            }
            postMessage("Saved preset \"$clean\"")
        }
    }

    fun deleteCustomEqPreset(presetId: String) {
        viewModelScope.launch {
            settingsRepository.updateEqualizer { eq ->
                val remaining = eq.customPresets.filterNot { it.id == presetId }
                val nextActive = if (eq.activePresetId == presetId) "normal" else eq.activePresetId
                eq.copy(customPresets = remaining, activePresetId = nextActive)
            }
            postMessage("Deleted custom preset")
        }
    }

    fun setBassBoostStrength(strength: Int) {
        viewModelScope.launch {
            settingsRepository.updateEqualizer {
                it.copy(enabled = true, bassBoostStrength = strength.coerceIn(0, 1000))
            }
        }
    }

    fun setVirtualizerStrength(strength: Int) {
        viewModelScope.launch {
            settingsRepository.updateEqualizer {
                it.copy(enabled = true, virtualizerStrength = strength.coerceIn(0, 1000))
            }
        }
    }

    fun setPreampGainDb(gainDb: Float) {
        viewModelScope.launch {
            settingsRepository.updateEqualizer {
                it.copy(enabled = true, preampGainDb = gainDb.coerceIn(-12f, 12f))
            }
        }
    }

    fun setStereoBalance(balance: Float) {
        viewModelScope.launch {
            settingsRepository.updateEqualizer {
                it.copy(enabled = true, balance = balance.coerceIn(-1f, 1f))
            }
        }
    }

    fun resetEqualizerAndEffects() {
        val caps = uiState.value.eqCapabilities
        viewModelScope.launch {
            settingsRepository.updateEqualizer { eq ->
                eq.copy(
                    enabled = false,
                    activePresetId = "normal",
                    bandLevelsMb = List(caps.bandCount) { 0 },
                    bassBoostStrength = 0,
                    virtualizerStrength = 0,
                    preampGainDb = 0f,
                    balance = 0f,
                )
            }
            postMessage("Equalizer and effects reset")
        }
    }

    // ---- Mini Player Customization ----

    fun updateMiniPlayerConfig(config: MiniPlayerConfig) {
        viewModelScope.launch { settingsRepository.saveMiniPlayerConfig(config) }
    }

    fun applyMiniPlayerPreset(preset: MiniPlayerPreset) {
        viewModelScope.launch {
            settingsRepository.saveMiniPlayerConfig(MiniPlayerConfig.fromPreset(preset))
        }
    }

    fun resetMiniPlayerConfig() {
        viewModelScope.launch {
            settingsRepository.saveMiniPlayerConfig(MiniPlayerConfig())
            postMessage("Mini Player restored to default")
        }
    }

    // ---- Navigation Customization ----

    fun saveNavConfig(config: NavConfig) {
        viewModelScope.launch {
            settingsRepository.saveNavConfig(config.sanitized())
            postMessage("Navigation layout applied")
        }
    }

    fun resetNavConfig() {
        viewModelScope.launch {
            settingsRepository.saveNavConfig(NavConfig())
            postMessage("Navigation reset to default")
        }
    }

    // ---- App Icon Gallery & Custom Cropper ----

    fun applyBuiltInAppIcon(iconKey: String) {
        viewModelScope.launch {
            val applied = withContext(Dispatchers.Default) {
                appIconManager.applyManifestIconAlias(iconKey)
            }
            settingsRepository.setAppIconConfig(iconKey)
            val option = AppIconCatalog.findByKey(iconKey)
            postMessage(
                if (applied) "Launcher icon switched to ${option.title}"
                else "Saved ${option.title} theme icon"
            )
        }
    }

    fun applyCustomCroppedIcon(
        source: Bitmap,
        zoom: Float,
        panX: Float,
        panY: Float,
    ) {
        viewModelScope.launch {
            val path = withContext(Dispatchers.IO) {
                appIconManager.cropAndSaveCustomIcon(source, zoom, panX, panY)
            }
            if (path != null) {
                settingsRepository.setAppIconConfig(
                    iconKey = AppIconCatalog.CUSTOM_KEY,
                    customPath = path,
                    zoom = zoom
                )
                val pinned = withContext(Dispatchers.Main) {
                    appIconManager.requestPinCustomShortcut("Aurelia Music")
                }
                postMessage(
                    if (pinned) "Custom icon saved — confirm home shortcut prompt if shown"
                    else "Custom icon saved to Aurelia profile"
                )
            } else {
                postMessage("Unable to crop selected image")
            }
        }
    }

    fun pinCustomShortcutOnly() {
        val ok = appIconManager.requestPinCustomShortcut("Aurelia Music")
        postMessage(
            if (ok) "Home screen shortcut request sent"
            else "Custom launcher pinning is not supported by this launcher"
        )
    }

    fun restoreOriginalAppIcon() {
        viewModelScope.launch {
            withContext(Dispatchers.Default) {
                appIconManager.clearCustomIconFile()
                appIconManager.applyManifestIconAlias(AppIconCatalog.DEFAULT_KEY)
            }
            settingsRepository.setAppIconConfig(AppIconCatalog.DEFAULT_KEY)
            postMessage("Restored original Aurelia Music icon")
        }
    }

    suspend fun decodeGalleryBitmap(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        appIconManager.decodeSampledBitmapFromUri(uri)
    }

    private fun postMessage(message: String) {
        _transientState.update { it.copy(statusMessage = message) }
    }

    fun clearStatusMessage() {
        _transientState.update { it.copy(statusMessage = null) }
    }

    override fun onCleared() {
        playbackController.release()
        super.onCleared()
    }
}
