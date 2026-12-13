package com.example.playback

import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.model.AudioTrack
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Discrete playback state (play/pause, active track, shuffle/repeat).
 * Separated from [PlaybackPositionState] so high-frequency progress ticks
 * never trigger recompositions across the library or player chrome.
 */
@Immutable
data class PlaybackStateSnapshot(
    val currentMediaId: String? = null,
    val isPlaying: Boolean = false,
    val playbackState: Int = Player.STATE_IDLE,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val hasQueue: Boolean = false,
    val isConnected: Boolean = false,
)

@Immutable
data class PlaybackPositionState(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
)

class PlaybackController(
    context: Context,
    private val onPlaybackError: (String) -> Unit,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var positionTickerJob: Job? = null
    private var queueBuildJob: Job? = null

    private var isUiForeground: Boolean = true
    private var lastQueueTrackIds: List<Long> = emptyList()

    private val _state = MutableStateFlow(PlaybackStateSnapshot())
    val state: StateFlow<PlaybackStateSnapshot> = _state.asStateFlow()

    private val _positionState = MutableStateFlow(PlaybackPositionState())
    val positionState: StateFlow<PlaybackPositionState> = _positionState.asStateFlow()

    private var pendingQueueAction: ((MediaController) -> Unit)? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            syncSnapshot()
            updateTickerState()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncSnapshot()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncSnapshot()
            updateTickerState()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            syncSnapshot()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            syncSnapshot()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            syncPositionOnly()
        }

        override fun onPlayerError(error: PlaybackException) {
            syncSnapshot()
            val message = when (error.errorCode) {
                PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
                PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
                PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
                -> "Track file is unavailable or was moved."
                PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
                -> "Audio format not supported by this device."
                else -> "Unable to play this track."
            }
            onPlaybackError(message)
        }
    }

    fun connect() {
        if (controllerFuture != null) return
        val sessionToken = SessionToken(
            appContext,
            ComponentName(appContext, MusicPlaybackService::class.java)
        )
        val future = MediaController.Builder(appContext, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                try {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(playerListener)
                    syncSnapshot()
                    updateTickerState()
                    pendingQueueAction?.invoke(controller)
                    pendingQueueAction = null
                } catch (_: Exception) {
                    mediaController = null
                }
            },
            MoreExecutors.directExecutor()
        )
    }

    fun setUiForeground(foreground: Boolean) {
        if (isUiForeground == foreground) return
        isUiForeground = foreground
        if (foreground) {
            syncSnapshot()
        }
        updateTickerState()
    }

    fun playQueue(
        tracks: List<AudioTrack>,
        startIndex: Int,
        speed: Float,
        effectivePitch: Float,
    ) {
        if (tracks.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val requestedIds = tracks.map { it.id }

        val controller = mediaController
        // Fast path: if the exact same queue is already loaded, seek directly without rebuilding MediaItems
        if (controller != null &&
            controller.mediaItemCount == requestedIds.size &&
            lastQueueTrackIds == requestedIds
        ) {
            queueBuildJob?.cancel()
            val params = PlaybackParameters(speed, effectivePitch)
            if (controller.playbackParameters != params) {
                controller.playbackParameters = params
            }
            controller.seekTo(safeIndex, 0L)
            if (controller.playbackState == Player.STATE_IDLE) {
                controller.prepare()
            }
            controller.play()
            syncSnapshot()
            return
        }

        queueBuildJob?.cancel()
        queueBuildJob = scope.launch {
            val mediaItems = if (tracks.size > 150) {
                withContext(Dispatchers.Default) { tracks.map { it.toMediaItem() } }
            } else {
                tracks.map { it.toMediaItem() }
            }

            val action: (MediaController) -> Unit = { mc ->
                lastQueueTrackIds = requestedIds
                mc.playbackParameters = PlaybackParameters(speed, effectivePitch)
                mc.setMediaItems(mediaItems, safeIndex, 0L)
                mc.prepare()
                mc.play()
                syncSnapshot()
            }

            val active = mediaController
            if (active != null) {
                action(active)
            } else {
                pendingQueueAction = action
                connect()
            }
        }
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            if (controller.playbackState == Player.STATE_IDLE && controller.mediaItemCount > 0) {
                controller.prepare()
            }
            controller.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        val clamped = positionMs.coerceIn(0L, controller.duration.coerceAtLeast(0L))
        controller.seekTo(clamped)
        _positionState.update { it.copy(positionMs = clamped) }
    }

    fun skipToNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
            controller.play()
        } else if (controller.mediaItemCount > 0) {
            controller.seekTo(0, 0L)
            controller.play()
        }
    }

    fun skipToPrevious() {
        val controller = mediaController ?: return
        if (controller.currentPosition > 3_500L) {
            controller.seekTo(0L)
            _positionState.update { it.copy(positionMs = 0L) }
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
            controller.play()
        } else if (controller.mediaItemCount > 0) {
            controller.seekTo(controller.mediaItemCount - 1, 0L)
            controller.play()
        }
    }

    fun applyPlaybackParameters(speed: Float, effectivePitch: Float) {
        val controller = mediaController ?: return
        val target = PlaybackParameters(
            speed.coerceIn(0.25f, 4.0f),
            effectivePitch.coerceIn(0.25f, 4.0f)
        )
        if (controller.playbackParameters != target) {
            controller.playbackParameters = target
        }
    }

    fun setShuffleEnabled(enabled: Boolean) {
        val controller = mediaController
        if (controller != null && controller.shuffleModeEnabled != enabled) {
            controller.shuffleModeEnabled = enabled
        }
        _state.update { it.copy(shuffleEnabled = enabled) }
    }

    fun setRepeatMode(mode: Int) {
        val controller = mediaController
        if (controller != null && controller.repeatMode != mode) {
            controller.repeatMode = mode
        }
        _state.update { it.copy(repeatMode = mode) }
    }

    private fun syncSnapshot() {
        val controller = mediaController ?: return
        _state.update {
            it.copy(
                currentMediaId = controller.currentMediaItem?.mediaId,
                isPlaying = controller.isPlaying,
                playbackState = controller.playbackState,
                shuffleEnabled = controller.shuffleModeEnabled,
                repeatMode = controller.repeatMode,
                hasQueue = controller.mediaItemCount > 0,
                isConnected = true,
            )
        }
        syncPositionOnly()
    }

    private fun syncPositionOnly() {
        val controller = mediaController ?: return
        val dur = controller.duration.takeIf { it > 0L } ?: _positionState.value.durationMs
        val pos = controller.currentPosition.coerceAtLeast(0L)
        _positionState.update {
            if (it.positionMs != pos || it.durationMs != dur) {
                PlaybackPositionState(positionMs = pos, durationMs = dur)
            } else it
        }
    }

    private fun updateTickerState() {
        val shouldTick = isUiForeground && (mediaController?.isPlaying == true)
        if (shouldTick) {
            startPositionTicker()
        } else {
            stopPositionTicker()
        }
    }

    private fun startPositionTicker() {
        if (positionTickerJob?.isActive == true) return
        positionTickerJob = scope.launch {
            while (isActive) {
                val controller = mediaController
                if (controller != null && controller.isPlaying && isUiForeground) {
                    syncPositionOnly()
                }
                delay(250L)
            }
        }
    }

    private fun stopPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = null
    }

    fun release() {
        queueBuildJob?.cancel()
        stopPositionTicker()
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
        scope.cancel()
    }
}
