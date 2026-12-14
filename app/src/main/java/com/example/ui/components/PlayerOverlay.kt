package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import coil.ImageLoader
import com.example.R
import com.example.model.AudioSettings
import com.example.model.AudioTrack
import com.example.model.SeekbarStyle
import com.example.model.UserPlaylist
import com.example.playback.PlaybackPositionState
import com.example.playback.PlaybackStateSnapshot
import com.example.ui.theme.LocalLiquidGlassPalette
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin

private val PRECOMPUTED_WAVEFORM_HEIGHTS = FloatArray(42) { i ->
    0.30f + 0.65f * abs(sin(i * 0.72f + 0.4f))
}

private val SHEET_ROUNDED_SHAPE = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

internal object SheetDismissMath {
    const val DISMISS_DISTANCE_FRACTION = 0.22f
    const val DISMISS_VELOCITY_PX_PER_SEC = 750f
    const val CANCEL_UP_VELOCITY_PX_PER_SEC = -450f

    fun shouldDismiss(
        expandProgress: Float,
        velocityYPxPerSec: Float,
    ): Boolean {
        if (velocityYPxPerSec >= DISMISS_VELOCITY_PX_PER_SEC) return true
        if (velocityYPxPerSec <= CANCEL_UP_VELOCITY_PX_PER_SEC) return false
        return expandProgress < (1f - DISMISS_DISTANCE_FRACTION)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullScreenPlayerSheet(
    track: AudioTrack,
    isFavorite: Boolean,
    playlists: List<UserPlaylist>,
    eqEnabled: Boolean,
    playback: PlaybackStateSnapshot,
    positionFlow: StateFlow<PlaybackPositionState>,
    settings: AudioSettings,
    imageLoader: ImageLoader,
    expandProgress: Animatable<Float, *>,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onHideTrack: () -> Unit,
    onAddToPlaylist: (String) -> Unit,
    onCreatePlaylistWithTrack: (String) -> Unit,
    onOpenEqualizer: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onPitchSemitonesChange: (Float) -> Unit,
    onPreservePitchChange: (Boolean) -> Unit,
    onResetSpeed: () -> Unit,
    onResetPitch: () -> Unit,
    onResetAllTuning: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalLiquidGlassPalette.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var showSpeedSheet by remember { mutableStateOf(false) }
    var showPitchSheet by remember { mutableStateOf(false) }
    var showPlaylistSheet by remember { mutableStateOf(false) }

    val isSheetExpanded by remember(expandProgress) {
        derivedStateOf { expandProgress.value > 0.5f }
    }
    if (isSheetExpanded) {
        BackHandler(onBack = onCollapse)
    }

    val sheetBackdropBrush = remember(glass) {
        Brush.verticalGradient(
            colors = listOf(
                glass.backdropTop.copy(alpha = 0.88f),
                glass.backdropBottom.copy(alpha = 0.94f)
            )
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val totalHeightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }
        val isWideLayout = maxWidth > 680.dp
        val isCompactHeight = maxHeight < 740.dp
        val scrollState = rememberScrollState()

        val applyDragDelta: (Float) -> Unit = remember(totalHeightPx, expandProgress) {
            { deltaY ->
                val next = (expandProgress.value - (deltaY / totalHeightPx)).coerceIn(0f, 1f)
                scope.launch { expandProgress.snapTo(next) }
            }
        }

        val settleSheet: (Float) -> Unit = remember(totalHeightPx, expandProgress) {
            { velocityYPxPerSec ->
                val shouldDismiss = SheetDismissMath.shouldDismiss(
                    expandProgress = expandProgress.value,
                    velocityYPxPerSec = velocityYPxPerSec
                )
                val target = if (shouldDismiss) 0f else 1f
                val initialProgressVelocity = (-velocityYPxPerSec / totalHeightPx).coerceIn(-8f, 8f)
                scope.launch {
                    expandProgress.animateTo(
                        targetValue = target,
                        animationSpec = spring(
                            dampingRatio = 0.88f,
                            stiffness = 440f
                        ),
                        initialVelocity = initialProgressVelocity
                    )
                }
            }
        }

        val sheetNestedScroll = remember(totalHeightPx, scrollState, expandProgress) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    if (source != NestedScrollSource.UserInput) return Offset.Zero
                    if (expandProgress.value < 0.999f && available.y != 0f) {
                        applyDragDelta(available.y)
                        return Offset(0f, available.y)
                    }
                    return Offset.Zero
                }

                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    if (source != NestedScrollSource.UserInput) return Offset.Zero
                    if (available.y > 0f) {
                        applyDragDelta(available.y)
                        return Offset(0f, available.y)
                    }
                    return Offset.Zero
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    val pullingSheet = expandProgress.value < 0.999f
                    val fastDownFromTop = scrollState.value == 0 &&
                        available.y >= SheetDismissMath.DISMISS_VELOCITY_PX_PER_SEC
                    if (pullingSheet || fastDownFromTop) {
                        settleSheet(available.y)
                        return available
                    }
                    return Velocity.Zero
                }

                override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                    if (expandProgress.value < 0.999f) {
                        settleSheet(available.y)
                        return available
                    }
                    return Velocity.Zero
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = expandProgress.value.coerceIn(0f, 1f)
                    val s = lerp(0.95f, 1f, p)
                    translationY = (1f - p) * totalHeightPx
                    scaleX = s
                    scaleY = s
                    transformOrigin = TransformOrigin(0.5f, 1f)
                    alpha = (p * 1.45f).coerceIn(0f, 1f)
                    shape = if (p < 0.995f) SHEET_ROUNDED_SHAPE else RectangleShape
                    clip = p < 0.995f
                }
                .background(sheetBackdropBrush)
                .nestedScroll(sheetNestedScroll)
                .pointerInput(totalHeightPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var activeDrag = false
                        var totalDx = 0f
                        var totalDy = 0f
                        val velocityTracker = VelocityTracker()
                        velocityTracker.addPosition(down.uptimeMillis, down.position)

                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Main)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (activeDrag) {
                                    settleSheet(velocityTracker.calculateVelocity().y)
                                }
                                break
                            }
                            if (change.isConsumed) {
                                if (activeDrag) {
                                    settleSheet(velocityTracker.calculateVelocity().y)
                                }
                                break
                            }

                            val delta = change.positionChange()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)

                            if (!activeDrag) {
                                totalDx += delta.x
                                totalDy += delta.y
                                val touchSlop = viewConfiguration.touchSlop
                                if (abs(totalDy) > touchSlop && abs(totalDy) > abs(totalDx) * 1.15f) {
                                    if (totalDy > 0f || expandProgress.value < 0.999f) {
                                        activeDrag = true
                                        change.consume()
                                        applyDragDelta(totalDy)
                                    } else {
                                        break
                                    }
                                } else if (abs(totalDx) > touchSlop && abs(totalDx) > abs(totalDy)) {
                                    break
                                }
                            } else {
                                change.consume()
                                applyDragDelta(delta.y)
                            }
                        }
                    }
                }
                .testTag("full_screen_player")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                PlayerTopBar(
                    track = track,
                    settings = settings,
                    onCollapse = onCollapse,
                    onOpenSpeedSheet = { showSpeedSheet = true },
                    onOpenPitchSheet = { showPitchSheet = true },
                    onHideTrack = onHideTrack,
                    onResetAllTuning = onResetAllTuning,
                )

                if (isWideLayout) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 28.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(32.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            GestureArtworkShowcase(
                                track = track,
                                isPlaying = playback.isPlaying,
                                imageLoader = imageLoader,
                                artworkSizeDp = 280.dp,
                                expandProgress = expandProgress,
                                onSkipNext = onSkipNext,
                                onSkipPrevious = onSkipPrevious
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1.1f)
                                .verticalScroll(scrollState),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            TrackTitleActionRow(
                                track = track,
                                isFavorite = isFavorite,
                                onToggleFavorite = onToggleFavorite,
                                onOpenPlaylistPicker = { showPlaylistSheet = true }
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            PlaybackTimeline(
                                positionFlow = positionFlow,
                                seekbarStyle = settings.seekbarStyle,
                                onSeekTo = onSeekTo
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            TransportControlRow(
                                isPlaying = playback.isPlaying,
                                shuffleEnabled = playback.shuffleEnabled,
                                repeatMode = playback.repeatMode,
                                onTogglePlayPause = onTogglePlayPause,
                                onSkipPrevious = onSkipPrevious,
                                onSkipNext = onSkipNext,
                                onToggleShuffle = onToggleShuffle,
                                onCycleRepeat = onCycleRepeat
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            PlayerBottomUtilityRow(
                                settings = settings,
                                eqEnabled = eqEnabled,
                                onOpenEqualizer = onOpenEqualizer,
                                onOpenSpeedSheet = { showSpeedSheet = true },
                                onOpenPitchSheet = { showPitchSheet = true }
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .padding(horizontal = 24.dp)
                            .padding(bottom = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Spacer(modifier = Modifier.height(if (isCompactHeight) 8.dp else 18.dp))

                        val artworkDp = if (isCompactHeight) 220.dp else 286.dp
                        GestureArtworkShowcase(
                            track = track,
                            isPlaying = playback.isPlaying,
                            imageLoader = imageLoader,
                            artworkSizeDp = artworkDp,
                            expandProgress = expandProgress,
                            onSkipNext = onSkipNext,
                            onSkipPrevious = onSkipPrevious
                        )

                        Spacer(modifier = Modifier.height(if (isCompactHeight) 18.dp else 28.dp))

                        TrackTitleActionRow(
                            track = track,
                            isFavorite = isFavorite,
                            onToggleFavorite = onToggleFavorite,
                            onOpenPlaylistPicker = { showPlaylistSheet = true }
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        PlaybackTimeline(
                            positionFlow = positionFlow,
                            seekbarStyle = settings.seekbarStyle,
                            onSeekTo = onSeekTo
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        TransportControlRow(
                            isPlaying = playback.isPlaying,
                            shuffleEnabled = playback.shuffleEnabled,
                            repeatMode = playback.repeatMode,
                            onTogglePlayPause = onTogglePlayPause,
                            onSkipPrevious = onSkipPrevious,
                            onSkipNext = onSkipNext,
                            onToggleShuffle = onToggleShuffle,
                            onCycleRepeat = onCycleRepeat
                        )

                        Spacer(modifier = Modifier.height(22.dp))

                        PlayerBottomUtilityRow(
                            settings = settings,
                            eqEnabled = eqEnabled,
                            onOpenEqualizer = onOpenEqualizer,
                            onOpenSpeedSheet = { showSpeedSheet = true },
                            onOpenPitchSheet = { showPitchSheet = true }
                        )
                    }
                }
            }
        }
    }

    if (showSpeedSheet) {
        PlaybackSpeedBottomSheet(
            settings = settings,
            onSpeedChange = onSpeedChange,
            onResetSpeed = onResetSpeed,
            onDismiss = { showSpeedSheet = false }
        )
    }

    if (showPitchSheet) {
        PitchEngineBottomSheet(
            settings = settings,
            onPitchSemitonesChange = onPitchSemitonesChange,
            onPreservePitchChange = onPreservePitchChange,
            onResetPitch = onResetPitch,
            onDismiss = { showPitchSheet = false }
        )
    }

    if (showPlaylistSheet) {
        AddToPlaylistBottomSheet(
            track = track,
            playlists = playlists,
            onSelectPlaylist = { pid ->
                onAddToPlaylist(pid)
                showPlaylistSheet = false
            },
            onCreatePlaylist = { name ->
                onCreatePlaylistWithTrack(name)
                showPlaylistSheet = false
            },
            onDismiss = { showPlaylistSheet = false }
        )
    }
}

@Composable
private fun PlayerTopBar(
    track: AudioTrack,
    settings: AudioSettings,
    onCollapse: () -> Unit,
    onOpenSpeedSheet: () -> Unit,
    onOpenPitchSheet: () -> Unit,
    onHideTrack: () -> Unit,
    onResetAllTuning: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .width(42.dp)
                .height(4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f))
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onCollapse,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("collapse_player_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.cd_collapse_player),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = track.album,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.formatBadge} • ${track.folderName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Vertical Three-Dot Menu Button for Speed & Pitch Controls
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("more_playback_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.cd_more_playback_options),
                        tint = if (settings.hasNonDefaultTuning) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(
                                    text = stringResource(R.string.menu_playback_speed),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "%.2fx".format(settings.speed),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Speed,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onOpenSpeedSheet()
                        },
                        modifier = Modifier.testTag("menu_playback_speed")
                    )

                    DropdownMenuItem(
                        text = {
                            Column {
                                val sign = if (settings.pitchSemitones > 0.05f) "+" else ""
                                Text(
                                    text = stringResource(R.string.menu_pitch_engine),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "${sign}${"%.1f".format(settings.pitchSemitones)} st",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onOpenPitchSheet()
                        },
                        modifier = Modifier.testTag("menu_pitch_engine")
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.hide_song),
                                style = MaterialTheme.typography.titleSmall
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.VisibilityOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onHideTrack()
                        },
                        modifier = Modifier.testTag("player_hide_song")
                    )

                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.menu_reset_playback),
                                style = MaterialTheme.typography.titleSmall,
                                color = if (settings.hasNonDefaultTuning) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.RestartAlt,
                                contentDescription = null,
                                tint = if (settings.hasNonDefaultTuning) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onResetAllTuning()
                        },
                        modifier = Modifier.testTag("menu_reset_playback")
                    )
                }
            }
        }
    }
}

@Composable
private fun GestureArtworkShowcase(
    track: AudioTrack,
    isPlaying: Boolean,
    imageLoader: ImageLoader,
    artworkSizeDp: androidx.compose.ui.unit.Dp,
    expandProgress: Animatable<Float, *>,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val horizontalOffset = remember { Animatable(0f) }

    val playingScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.94f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "artwork_playing_scale"
    )

    Box(
        modifier = Modifier
            .size(artworkSizeDp)
            .pointerInput(track.id) {
                // Directional horizontal swipe: vertical drags pass cleanly to sheet dismissal
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var horizontalLocked = false
                    var totalDx = 0f
                    var totalDy = 0f

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Main)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (horizontalLocked) {
                                val dx = horizontalOffset.value
                                scope.launch {
                                    when {
                                        dx < -110f -> onSkipNext()
                                        dx > 110f -> onSkipPrevious()
                                    }
                                    horizontalOffset.animateTo(
                                        0f,
                                        spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                                    )
                                }
                            }
                            break
                        }
                        if (change.isConsumed) {
                            if (horizontalLocked) {
                                scope.launch { horizontalOffset.animateTo(0f) }
                            }
                            break
                        }

                        val delta = change.positionChange()
                        if (!horizontalLocked) {
                            totalDx += delta.x
                            totalDy += delta.y
                            val touchSlop = viewConfiguration.touchSlop
                            if (abs(totalDx) > touchSlop && abs(totalDx) > abs(totalDy) * 1.2f) {
                                horizontalLocked = true
                                change.consume()
                                scope.launch {
                                    horizontalOffset.snapTo(totalDx.coerceIn(-360f, 360f))
                                }
                            } else if (abs(totalDy) > touchSlop && abs(totalDy) >= abs(totalDx)) {
                                // Vertical gesture — do not consume so sheet dismiss handles it from artwork!
                                break
                            }
                        } else {
                            change.consume()
                            scope.launch {
                                val next = (horizontalOffset.value + delta.x).coerceIn(-360f, 360f)
                                horizontalOffset.snapTo(next)
                            }
                        }
                    }
                }
            }
            .graphicsLayer {
                val p = expandProgress.value.coerceIn(0f, 1f)
                val sheetFollowScale = lerp(0.86f, 1f, p)
                translationX = horizontalOffset.value
                rotationZ = (horizontalOffset.value / 38f).coerceIn(-8f, 8f)
                alpha = 1f - (abs(horizontalOffset.value) / 520f).coerceIn(0f, 0.35f)
                scaleX = playingScale * sheetFollowScale
                scaleY = playingScale * sheetFollowScale
            }
            .liquidGlassSurface(
                shape = RoundedCornerShape(32.dp),
                elevated = true,
                accentTint = MaterialTheme.colorScheme.primary
            )
            .padding(6.dp)
            .testTag("full_player_artwork")
    ) {
        TrackArtwork(
            track = track,
            imageLoader = imageLoader,
            shape = RoundedCornerShape(26.dp),
            targetSizePx = 640,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun TrackTitleActionRow(
    track: AudioTrack,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onOpenPlaylistPicker: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = track.artist,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("player_favorite_button")
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = stringResource(R.string.cd_favorite_track),
                tint = if (isFavorite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        IconButton(
            onClick = onOpenPlaylistPicker,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("player_add_playlist_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                contentDescription = stringResource(R.string.cd_add_to_playlist),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PlaybackTimeline(
    positionFlow: StateFlow<PlaybackPositionState>,
    seekbarStyle: SeekbarStyle,
    onSeekTo: (Long) -> Unit,
) {
    val positionState by positionFlow.collectAsStateWithLifecycle()
    val positionMs = positionState.positionMs
    val durationMs = positionState.durationMs

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    val safeDuration = durationMs.coerceAtLeast(1L)
    val liveFraction = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val sliderFraction = if (isScrubbing) scrubFraction else liveFraction
    val displayedMs = if (isScrubbing) (scrubFraction * safeDuration).toLong() else positionMs

    Column(modifier = Modifier.fillMaxWidth()) {
        when (seekbarStyle) {
            SeekbarStyle.STANDARD -> {
                Slider(
                    value = sliderFraction,
                    onValueChange = {
                        isScrubbing = true
                        scrubFraction = it
                    },
                    onValueChangeFinished = {
                        isScrubbing = false
                        onSeekTo((scrubFraction * safeDuration).toLong())
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("playback_timeline_slider")
                )
            }

            SeekbarStyle.WAVEFORM, SeekbarStyle.CAPSULE, SeekbarStyle.GLOW -> {
                val primary = MaterialTheme.colorScheme.primary
                val secondary = MaterialTheme.colorScheme.secondary
                val inactive = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)
                val activeBrush = remember(primary, secondary) {
                    Brush.horizontalGradient(listOf(primary, secondary))
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .pointerInput(safeDuration) {
                            detectTapGestures { offset ->
                                val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                onSeekTo((frac * safeDuration).toLong())
                            }
                        }
                        .pointerInput(safeDuration) {
                            // Strictly directional horizontal scrubbing so vertical drags dismiss the sheet cleanly
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                var scrubbing = false
                                var totalDx = 0f
                                var totalDy = 0f

                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Main)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        if (scrubbing) {
                                            isScrubbing = false
                                            onSeekTo((scrubFraction * safeDuration).toLong())
                                        }
                                        break
                                    }
                                    if (change.isConsumed) {
                                        if (scrubbing) {
                                            isScrubbing = false
                                        }
                                        break
                                    }

                                    val delta = change.positionChange()
                                    if (!scrubbing) {
                                        totalDx += delta.x
                                        totalDy += delta.y
                                        val touchSlop = viewConfiguration.touchSlop
                                        if (abs(totalDx) > touchSlop && abs(totalDx) > abs(totalDy) * 1.25f) {
                                            scrubbing = true
                                            isScrubbing = true
                                            change.consume()
                                            scrubFraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                        } else if (abs(totalDy) > touchSlop && abs(totalDy) >= abs(totalDx)) {
                                            // Vertical drag wins -> pass through to sheet dismissal without seeking
                                            break
                                        }
                                    } else {
                                        change.consume()
                                        scrubFraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                    }
                                }
                            }
                        }
                        .testTag("playback_timeline_slider"),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val midY = h / 2f
                        when (seekbarStyle) {
                            SeekbarStyle.WAVEFORM -> {
                                val bars = PRECOMPUTED_WAVEFORM_HEIGHTS.size
                                val step = w / bars
                                val barW = step * 0.56f
                                val xOffset = step * 0.2f
                                val maxBarH = h * 0.85f
                                for (i in 0 until bars) {
                                    val barFrac = i.toFloat() / bars
                                    val amp = PRECOMPUTED_WAVEFORM_HEIGHTS[i] * maxBarH
                                    val active = barFrac <= sliderFraction
                                    drawRoundRect(
                                        color = if (active) primary else inactive,
                                        topLeft = Offset(i * step + xOffset, midY - amp / 2f),
                                        size = Size(barW, amp),
                                        cornerRadius = CornerRadius(4f, 4f)
                                    )
                                }
                            }

                            SeekbarStyle.CAPSULE -> {
                                val trackH = 12.dp.toPx()
                                drawRoundRect(
                                    color = inactive,
                                    topLeft = Offset(0f, midY - trackH / 2f),
                                    size = Size(w, trackH),
                                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                                )
                                drawRoundRect(
                                    brush = activeBrush,
                                    topLeft = Offset(0f, midY - trackH / 2f),
                                    size = Size((w * sliderFraction).coerceAtLeast(trackH), trackH),
                                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                                )
                            }

                            else -> {
                                val trackH = 6.dp.toPx()
                                drawRoundRect(
                                    color = inactive,
                                    topLeft = Offset(0f, midY - trackH / 2f),
                                    size = Size(w, trackH),
                                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                                )
                                val fillW = (w * sliderFraction).coerceAtLeast(0f)
                                drawRoundRect(
                                    brush = activeBrush,
                                    topLeft = Offset(0f, midY - trackH / 2f),
                                    size = Size(fillW, trackH),
                                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f)
                                )
                                drawCircle(
                                    color = primary.copy(alpha = 0.28f),
                                    radius = 12.dp.toPx(),
                                    center = Offset(fillW, midY)
                                )
                                drawCircle(
                                    color = Color.White,
                                    radius = 6.dp.toPx(),
                                    center = Offset(fillW, midY)
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatDurationMs(displayedMs),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatDurationMs(durationMs),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TransportControlRow(
    isPlaying: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: Int,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onToggleShuffle,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("shuffle_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Shuffle,
                contentDescription = stringResource(R.string.cd_shuffle),
                tint = if (shuffleEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Box(
            modifier = Modifier
                .size(54.dp)
                .liquidGlassSurface(shape = CircleShape)
                .clickable(onClick = onSkipPrevious)
                .testTag("previous_track_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.SkipPrevious,
                contentDescription = stringResource(R.string.cd_previous_track),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(30.dp)
            )
        }

        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.secondary
                        )
                    )
                )
                .clickable(onClick = onTogglePlayPause)
                .testTag("play_pause_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = stringResource(if (isPlaying) R.string.cd_pause else R.string.cd_play),
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(36.dp)
            )
        }

        Box(
            modifier = Modifier
                .size(54.dp)
                .liquidGlassSurface(shape = CircleShape)
                .clickable(onClick = onSkipNext)
                .testTag("next_track_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.SkipNext,
                contentDescription = stringResource(R.string.cd_next_track),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(30.dp)
            )
        }

        IconButton(
            onClick = onCycleRepeat,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("repeat_button")
        ) {
            val repeatIcon = if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat
            Icon(
                imageVector = repeatIcon,
                contentDescription = stringResource(R.string.cd_repeat),
                tint = if (repeatMode != Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PlayerBottomUtilityRow(
    settings: AudioSettings,
    eqEnabled: Boolean,
    onOpenEqualizer: () -> Unit,
    onOpenSpeedSheet: () -> Unit,
    onOpenPitchSheet: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        UtilityBadgeChip(
            icon = Icons.Filled.Equalizer,
            label = if (eqEnabled) "EQ On" else "EQ",
            highlighted = eqEnabled,
            onClick = onOpenEqualizer,
            modifier = Modifier.testTag("player_eq_shortcut")
        )

        if (abs(settings.speed - 1.0f) > 0.01f) {
            UtilityBadgeChip(
                icon = Icons.Filled.Speed,
                label = "%.2fx".format(settings.speed),
                highlighted = true,
                onClick = onOpenSpeedSheet,
                modifier = Modifier.testTag("player_active_speed_badge")
            )
        }

        if (abs(settings.pitchSemitones) > 0.05f || !settings.preservePitch) {
            val sign = if (settings.pitchSemitones > 0.05f) "+" else ""
            UtilityBadgeChip(
                icon = Icons.Filled.GraphicEq,
                label = "${sign}${"%.1f".format(settings.pitchSemitones)} st",
                highlighted = true,
                onClick = onOpenPitchSheet,
                modifier = Modifier.testTag("player_active_pitch_badge")
            )
        }
    }
}

@Composable
private fun UtilityBadgeChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .liquidGlassSurface(
                shape = RoundedCornerShape(18.dp),
                accentTint = if (highlighted) MaterialTheme.colorScheme.primary else null
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaybackSpeedBottomSheet(
    settings: AudioSettings,
    onSpeedChange: (Float) -> Unit,
    onResetSpeed: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
                .testTag("playback_speed_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.speed_label),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "%.2fx".format(settings.speed),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Slider(
                value = settings.speed,
                onValueChange = onSpeedChange,
                valueRange = AudioSettings.MIN_SPEED..AudioSettings.MAX_SPEED,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("speed_slider")
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AudioSettings.SPEED_PRESETS.forEach { preset ->
                    val selected = abs(settings.speed - preset) < 0.015f
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                                else MaterialTheme.colorScheme.surface
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onSpeedChange(preset) }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("speed_preset_${preset}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${preset}x",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            OutlinedButton(
                onClick = onResetSpeed,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("reset_speed_button"),
                shape = RoundedCornerShape(24.dp)
            ) {
                Text(stringResource(R.string.normal_speed))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PitchEngineBottomSheet(
    settings: AudioSettings,
    onPitchSemitonesChange: (Float) -> Unit,
    onPreservePitchChange: (Boolean) -> Unit,
    onResetPitch: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
                .testTag("pitch_engine_sheet")
        ) {
            val sign = if (settings.pitchSemitones > 0.05f) "+" else ""
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.menu_pitch_engine),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${sign}${"%.1f".format(settings.pitchSemitones)} st (${"%.2fx".format(settings.effectivePitch)})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Slider(
                value = settings.pitchSemitones,
                onValueChange = onPitchSemitonesChange,
                valueRange = AudioSettings.MIN_PITCH_SEMITONES..AudioSettings.MAX_PITCH_SEMITONES,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.secondary,
                    activeTrackColor = MaterialTheme.colorScheme.secondary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pitch_slider")
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(-12f, -5f, -2f, 0f, 2f, 5f, 12f).forEach { st ->
                    val selected = abs(settings.pitchSemitones - st) < 0.25f
                    val chipText = if (st > 0f) "+${st.toInt()} st" else "${st.toInt()} st"
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f)
                                else MaterialTheme.colorScheme.surface
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outline,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onPitchSemitonesChange(st) }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = chipText,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.preserve_pitch_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.preserve_pitch_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.preservePitch,
                    onCheckedChange = onPreservePitchChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("preserve_pitch_switch")
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedButton(
                onClick = onResetPitch,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("reset_pitch_button"),
                shape = RoundedCornerShape(24.dp)
            ) {
                Text(stringResource(R.string.reset_default))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddToPlaylistBottomSheet(
    track: AudioTrack,
    playlists: List<UserPlaylist>,
    onSelectPlaylist: (String) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var newName by remember { mutableStateOf("") }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = stringResource(R.string.add_to_playlist_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text(stringResource(R.string.playlist_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        if (newName.isNotBlank()) onCreatePlaylist(newName)
                    },
                    enabled = newName.isNotBlank(),
                    modifier = Modifier.height(50.dp)
                ) {
                    Text(stringResource(R.string.create_playlist))
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            playlists.forEach { playlist ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectPlaylist(playlist.id) }
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = playlist.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${playlist.trackIds.size} tracks",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}
