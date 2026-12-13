package com.example.ui

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import com.example.data.AudioSettingsRepository
import com.example.data.MusicLibraryRepository
import com.example.model.AlbumGroup
import com.example.model.AudioSettings
import com.example.model.AudioTrack
import com.example.model.FolderGroup
import com.example.playback.PlaybackController
import com.example.playback.PlaybackStateSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LibraryTab {
    SONGS,
    ALBUMS,
    FOLDERS,
}

@Immutable
data class MusicUiState(
    val hasPermission: Boolean = false,
    val isScanning: Boolean = false,
    val searchQuery: String = "",
    val selectedTab: LibraryTab = LibraryTab.SONGS,
    val selectedAlbumId: Long? = null,
    val selectedFolderPath: String? = null,
    val allTracks: List<AudioTrack> = emptyList(),
    val filteredTracks: List<AudioTrack> = emptyList(),
    val albums: List<AlbumGroup> = emptyList(),
    val folders: List<FolderGroup> = emptyList(),
    val currentTrack: AudioTrack? = null,
    val playback: PlaybackStateSnapshot = PlaybackStateSnapshot(),
    val settings: AudioSettings = AudioSettings(),
    val statusMessage: String? = null,
)

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val libraryRepository = MusicLibraryRepository(application)
    private val settingsRepository = AudioSettingsRepository(application)
    private val playbackController = PlaybackController(application) { errorMessage ->
        _transientState.update { it.copy(statusMessage = errorMessage) }
        viewModelScope.launch {
            libraryRepository.refreshManual()
        }
    }

    private data class TransientUiState(
        val hasPermission: Boolean = false,
        val searchQuery: String = "",
        val selectedTab: LibraryTab = LibraryTab.SONGS,
        val selectedAlbumId: Long? = null,
        val selectedFolderPath: String? = null,
        val statusMessage: String? = null,
    )

    private val _transientState = MutableStateFlow(
        TransientUiState(hasPermission = libraryRepository.hasAudioPermission())
    )

    val uiState: StateFlow<MusicUiState> = combine(
        _transientState,
        libraryRepository.tracks,
        libraryRepository.isScanning,
        playbackController.state,
        settingsRepository.settingsFlow,
    ) { transient, tracks, isScanning, playback, settings ->
        val query = transient.searchQuery.trim()
        val filtered = if (query.isEmpty()) {
            tracks
        } else {
            tracks.filter { track ->
                track.title.contains(query, ignoreCase = true) ||
                    track.artist.contains(query, ignoreCase = true) ||
                    track.album.contains(query, ignoreCase = true) ||
                    track.folderName.contains(query, ignoreCase = true)
            }
        }

        val albums = tracks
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

        val folders = tracks
            .groupBy { it.relativePath }
            .values
            .map { groupTracks ->
                val first = groupTracks.first()
                FolderGroup(
                    path = first.relativePath,
                    name = first.folderName,
                    tracks = groupTracks.sortedBy { it.title.lowercase() }
                )
            }
            .sortedBy { it.name.lowercase() }

        val activeTrack = playback.currentMediaId?.toLongOrNull()?.let { id ->
            tracks.firstOrNull { it.id == id }
        }

        val validAlbumId = transient.selectedAlbumId?.takeIf { id ->
            albums.any { it.albumId == id }
        }
        val validFolderPath = transient.selectedFolderPath?.takeIf { path ->
            folders.any { it.path == path }
        }

        MusicUiState(
            hasPermission = transient.hasPermission,
            isScanning = isScanning,
            searchQuery = transient.searchQuery,
            selectedTab = transient.selectedTab,
            selectedAlbumId = validAlbumId,
            selectedFolderPath = validFolderPath,
            allTracks = tracks,
            filteredTracks = filtered,
            albums = albums,
            folders = folders,
            currentTrack = activeTrack,
            playback = playback,
            settings = settings,
            statusMessage = transient.statusMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MusicUiState(hasPermission = libraryRepository.hasAudioPermission())
    )

    init {
        playbackController.connect()
        viewModelScope.launch {
            if (libraryRepository.hasAudioPermission()) {
                libraryRepository.refreshOnStartOrResume(force = true)
            }
        }
    }

    fun onPermissionUpdated(granted: Boolean) {
        _transientState.update { it.copy(hasPermission = granted) }
        if (granted) {
            viewModelScope.launch {
                libraryRepository.refreshOnStartOrResume(force = true)
            }
        }
    }

    fun onForegroundResumed() {
        val granted = libraryRepository.hasAudioPermission()
        _transientState.update { it.copy(hasPermission = granted) }
        if (granted) {
            playbackController.connect()
            viewModelScope.launch {
                libraryRepository.refreshOnStartOrResume(force = false)
            }
        }
    }

    fun refreshLibraryManual() {
        viewModelScope.launch {
            libraryRepository.refreshManual()
        }
    }

    fun updateSearchQuery(query: String) {
        _transientState.update { it.copy(searchQuery = query) }
    }

    fun selectTab(tab: LibraryTab) {
        _transientState.update {
            it.copy(
                selectedTab = tab,
                selectedAlbumId = null,
                selectedFolderPath = null,
            )
        }
    }

    fun openAlbum(albumId: Long) {
        _transientState.update { it.copy(selectedAlbumId = albumId) }
    }

    fun openFolder(folderPath: String) {
        _transientState.update { it.copy(selectedFolderPath = folderPath) }
    }

    fun navigateBackInLibrary(): Boolean {
        val current = _transientState.value
        return when {
            current.selectedAlbumId != null -> {
                _transientState.update { it.copy(selectedAlbumId = null) }
                true
            }
            current.selectedFolderPath != null -> {
                _transientState.update { it.copy(selectedFolderPath = null) }
                true
            }
            else -> false
        }
    }

    fun playTrack(track: AudioTrack, queue: List<AudioTrack>) {
        val index = queue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
        val settings = uiState.value.settings
        playbackController.playQueue(
            tracks = queue,
            startIndex = index,
            speed = settings.speed,
            effectivePitch = settings.effectivePitch,
        )
    }

    fun togglePlayPause() {
        val state = uiState.value
        if (!state.playback.hasQueue && state.allTracks.isNotEmpty()) {
            playTrack(state.allTracks.first(), state.allTracks)
        } else {
            playbackController.togglePlayPause()
        }
    }

    fun seekTo(positionMs: Long) {
        playbackController.seekTo(positionMs)
    }

    fun skipToNext() {
        playbackController.skipToNext()
    }

    fun skipToPrevious() {
        playbackController.skipToPrevious()
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(AudioSettings.MIN_SPEED, AudioSettings.MAX_SPEED)
        val current = uiState.value.settings
        val updated = current.copy(speed = clamped)
        playbackController.applyPlaybackParameters(updated.speed, updated.effectivePitch)
        viewModelScope.launch {
            settingsRepository.setSpeed(clamped)
        }
    }

    fun setPitchSemitones(semitones: Float) {
        val clamped = semitones.coerceIn(
            AudioSettings.MIN_PITCH_SEMITONES,
            AudioSettings.MAX_PITCH_SEMITONES
        )
        val current = uiState.value.settings
        val updated = current.copy(pitchSemitones = clamped)
        playbackController.applyPlaybackParameters(updated.speed, updated.effectivePitch)
        viewModelScope.launch {
            settingsRepository.setPitchSemitones(clamped)
        }
    }

    fun setPreservePitch(preserve: Boolean) {
        val current = uiState.value.settings
        val updated = current.copy(preservePitch = preserve)
        playbackController.applyPlaybackParameters(updated.speed, updated.effectivePitch)
        viewModelScope.launch {
            settingsRepository.setPreservePitch(preserve)
        }
    }

    fun resetSpeed() {
        setSpeed(1.0f)
    }

    fun resetPitch() {
        setPitchSemitones(0.0f)
    }

    fun resetAllAudioTuning() {
        playbackController.applyPlaybackParameters(1.0f, 1.0f)
        viewModelScope.launch {
            settingsRepository.resetAllAudioTuning()
        }
    }

    fun toggleShuffle() {
        val next = !uiState.value.playback.shuffleEnabled
        playbackController.setShuffleEnabled(next)
        viewModelScope.launch {
            settingsRepository.setShuffleEnabled(next)
        }
    }

    fun cycleRepeatMode() {
        val next = when (uiState.value.playback.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        playbackController.setRepeatMode(next)
        viewModelScope.launch {
            settingsRepository.setRepeatMode(next)
        }
    }

    fun clearStatusMessage() {
        _transientState.update { it.copy(statusMessage = null) }
    }

    override fun onCleared() {
        playbackController.release()
        libraryRepository.release()
        super.onCleared()
    }
}
