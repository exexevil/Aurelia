package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.media3.common.Player
import coil.ImageLoader
import com.example.R
import com.example.model.AudioSettings
import com.example.model.AudioTrack
import com.example.playback.PlaybackStateSnapshot
import com.example.ui.theme.LocalLiquidGlassPalette
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun MiniPlayerBar(
    track: AudioTrack,
    playback: PlaybackStateSnapshot,
    settings: AudioSettings,
    imageLoader: ImageLoader,
    expandProgress: Animatable<Float, *>,
    dragHeightPx: Float,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onExpandRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val horizontalOffset = remember { Animatable(0f) }

    val progressFraction = if (playback.durationMs > 0L) {
        (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    var gestureAxis by remember { mutableStateOf<Int?>(null) } // 1 = horizontal, 2 = vertical

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .liquidGlassSurface(
                    shape = RoundedCornerShape(24.dp),
                    elevated = true,
                    accentTint = MaterialTheme.colorScheme.primary
                )
                .pointerInput(dragHeightPx) {
                    detectDragGestures(
                        onDragStart = { gestureAxis = null },
                        onDrag = { change, dragAmount ->
                            val axis = gestureAxis ?: when {
                                abs(dragAmount.x) > abs(dragAmount.y) && abs(dragAmount.x) > 4f -> 1
                                abs(dragAmount.y) > abs(dragAmount.x) && abs(dragAmount.y) > 4f -> 2
                                else -> null
                            }.also { gestureAxis = it }

                            if (axis == 1) {
                                change.consume()
                                scope.launch {
                                    val next = (horizontalOffset.value + dragAmount.x)
                                        .coerceIn(-220f, 220f)
                                    horizontalOffset.snapTo(next)
                                }
                            } else if (axis == 2) {
                                change.consume()
                                val deltaProgress = (-dragAmount.y) / dragHeightPx.coerceAtLeast(300f)
                                scope.launch {
                                    expandProgress.snapTo(
                                        (expandProgress.value + deltaProgress).coerceIn(0f, 1f)
                                    )
                                }
                            }
                        },
                        onDragEnd = {
                            if (gestureAxis == 1) {
                                val dx = horizontalOffset.value
                                scope.launch {
                                    when {
                                        dx < -90f -> onSkipNext()
                                        dx > 90f -> onSkipPrevious()
                                    }
                                    horizontalOffset.animateTo(
                                        0f,
                                        spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        )
                                    )
                                }
                            } else if (gestureAxis == 2) {
                                scope.launch {
                                    val target = if (expandProgress.value > 0.22f) 1f else 0f
                                    expandProgress.animateTo(
                                        target,
                                        spring(
                                            dampingRatio = 0.85f,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                }
                            }
                            gestureAxis = null
                        },
                        onDragCancel = {
                            scope.launch {
                                horizontalOffset.animateTo(0f)
                                val target = if (expandProgress.value > 0.5f) 1f else 0f
                                expandProgress.animateTo(target)
                            }
                            gestureAxis = null
                        }
                    )
                }
                .clickable(onClick = onExpandRequest)
                .testTag("mini_player_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TrackArtwork(
                    track = track,
                    imageLoader = imageLoader,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.size(46.dp)
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .offset { IntOffset(horizontalOffset.value.roundToInt(), 0) }
                        .graphicsLayer {
                            alpha = 1f - (abs(horizontalOffset.value) / 260f).coerceIn(0f, 0.5f)
                        }
                ) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (abs(settings.speed - 1.0f) > 0.01f || abs(settings.pitchSemitones) > 0.05f) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "• ${"%.2fx".format(settings.speed)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                IconButton(
                    onClick = onTogglePlayPause,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("mini_player_play_pause")
                ) {
                    Icon(
                        imageVector = if (playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(
                            if (playback.isPlaying) R.string.cd_pause else R.string.cd_play
                        ),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("mini_player_next")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = stringResource(R.string.cd_next_track),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Thin glass progress hairline along bottom edge of Mini-Player
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFraction)
                        .fillMaxHeight()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary
                                )
                            )
                        )
                )
            }
        }
    }
}

@Composable
fun FullScreenPlayerSheet(
    track: AudioTrack,
    playback: PlaybackStateSnapshot,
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
    onSpeedChange: (Float) -> Unit,
    onPitchSemitonesChange: (Float) -> Unit,
    onPreservePitchChange: (Boolean) -> Unit,
    onResetSpeed: () -> Unit,
    onResetPitch: () -> Unit,
    onResetAllTuning: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val glass = LocalLiquidGlassPalette.current
    val density = LocalDensity.current

    if (expandProgress.value > 0.5f) {
        BackHandler(onBack = onCollapse)
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val totalHeightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }
        val isWideLayout = maxWidth > 680.dp
        val isCompactHeight = maxHeight < 740.dp
        val progress = expandProgress.value.coerceIn(0f, 1f)

        val cornerDp = lerp(28f, 0f, progress).dp
        val sheetAlpha = (progress * 1.35f).coerceIn(0f, 1f)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .offset {
                    IntOffset(
                        x = 0,
                        y = ((1f - progress) * totalHeightPx).roundToInt()
                    )
                }
                .graphicsLayer { alpha = sheetAlpha }
                .clip(RoundedCornerShape(topStart = cornerDp, topEnd = cornerDp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            glass.backdropTop.copy(alpha = 0.96f),
                            glass.backdropBottom.copy(alpha = 0.98f)
                        )
                    )
                )
                .testTag("full_screen_player")
        ) {
            LiquidGlassAmbientBackdrop(isPlaying = playback.isPlaying)

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                // Top Handle + Collapse Header (finger-following vertical drag down)
                PlayerTopBar(
                    track = track,
                    dragHeightPx = totalHeightPx,
                    expandProgress = expandProgress,
                    onCollapse = onCollapse
                )

                if (isWideLayout) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            GestureArtworkShowcase(
                                track = track,
                                isPlaying = playback.isPlaying,
                                imageLoader = imageLoader,
                                artworkSizeDp = 240.dp,
                                dragHeightPx = totalHeightPx,
                                expandProgress = expandProgress,
                                onSkipNext = onSkipNext,
                                onSkipPrevious = onSkipPrevious
                            )
                            Spacer(modifier = Modifier.height(18.dp))
                            TrackTitleAndMeta(track = track)
                            Spacer(modifier = Modifier.height(12.dp))
                            PlaybackTimeline(
                                positionMs = playback.positionMs,
                                durationMs = playback.durationMs,
                                onSeekTo = onSeekTo
                            )
                            Spacer(modifier = Modifier.height(10.dp))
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
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                        ) {
                            SpeedPitchEnginePanel(
                                settings = settings,
                                onSpeedChange = onSpeedChange,
                                onPitchSemitonesChange = onPitchSemitonesChange,
                                onPreservePitchChange = onPreservePitchChange,
                                onResetSpeed = onResetSpeed,
                                onResetPitch = onResetPitch,
                                onResetAll = onResetAllTuning
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val artworkDp = if (isCompactHeight) 186.dp else 232.dp
                        GestureArtworkShowcase(
                            track = track,
                            isPlaying = playback.isPlaying,
                            imageLoader = imageLoader,
                            artworkSizeDp = artworkDp,
                            dragHeightPx = totalHeightPx,
                            expandProgress = expandProgress,
                            onSkipNext = onSkipNext,
                            onSkipPrevious = onSkipPrevious
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        TrackTitleAndMeta(track = track)
                        Spacer(modifier = Modifier.height(12.dp))
                        PlaybackTimeline(
                            positionMs = playback.positionMs,
                            durationMs = playback.durationMs,
                            onSeekTo = onSeekTo
                        )
                        Spacer(modifier = Modifier.height(8.dp))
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
                        Spacer(modifier = Modifier.height(16.dp))
                        SpeedPitchEnginePanel(
                            settings = settings,
                            onSpeedChange = onSpeedChange,
                            onPitchSemitonesChange = onPitchSemitonesChange,
                            onPreservePitchChange = onPreservePitchChange,
                            onResetSpeed = onResetSpeed,
                            onResetPitch = onResetPitch,
                            onResetAll = onResetAllTuning
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayerTopBar(
    track: AudioTrack,
    dragHeightPx: Float,
    expandProgress: Animatable<Float, *>,
    onCollapse: () -> Unit,
) {
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(dragHeightPx) {
                detectVerticalDragGestures(
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        val delta = (-dragAmount) / dragHeightPx
                        scope.launch {
                            expandProgress.snapTo((expandProgress.value + delta).coerceIn(0f, 1f))
                        }
                    },
                    onDragEnd = {
                        scope.launch {
                            val target = if (expandProgress.value > 0.72f) 1f else 0f
                            expandProgress.animateTo(
                                target,
                                spring(
                                    dampingRatio = 0.85f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            )
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            expandProgress.animateTo(if (expandProgress.value > 0.5f) 1f else 0f)
                        }
                    }
                )
            }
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

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.GraphicEq,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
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
    dragHeightPx: Float,
    expandProgress: Animatable<Float, *>,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val horizontalOffset = remember { Animatable(0f) }
    var dragAxis by remember { mutableStateOf<Int?>(null) }

    val playingScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.0f else 0.93f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "artwork_playing_scale"
    )

    Box(
        modifier = Modifier
            .size(artworkSizeDp)
            .pointerInput(track.id, dragHeightPx) {
                detectDragGestures(
                    onDragStart = { dragAxis = null },
                    onDrag = { change, dragAmount ->
                        val axis = dragAxis ?: when {
                            abs(dragAmount.x) > abs(dragAmount.y) && abs(dragAmount.x) > 5f -> 1
                            abs(dragAmount.y) > abs(dragAmount.x) && abs(dragAmount.y) > 5f -> 2
                            else -> null
                        }.also { dragAxis = it }

                        if (axis == 1) {
                            change.consume()
                            scope.launch {
                                val next = (horizontalOffset.value + dragAmount.x)
                                    .coerceIn(-360f, 360f)
                                horizontalOffset.snapTo(next)
                            }
                        } else if (axis == 2) {
                            change.consume()
                            val delta = (-dragAmount.y) / dragHeightPx
                            scope.launch {
                                expandProgress.snapTo(
                                    (expandProgress.value + delta).coerceIn(0f, 1f)
                                )
                            }
                        }
                    },
                    onDragEnd = {
                        if (dragAxis == 1) {
                            val dx = horizontalOffset.value
                            scope.launch {
                                when {
                                    dx < -110f -> onSkipNext()
                                    dx > 110f -> onSkipPrevious()
                                }
                                horizontalOffset.animateTo(
                                    0f,
                                    spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                        } else if (dragAxis == 2) {
                            scope.launch {
                                val target = if (expandProgress.value > 0.72f) 1f else 0f
                                expandProgress.animateTo(
                                    target,
                                    spring(
                                        dampingRatio = 0.85f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                        }
                        dragAxis = null
                    },
                    onDragCancel = {
                        scope.launch {
                            horizontalOffset.animateTo(0f)
                            expandProgress.animateTo(if (expandProgress.value > 0.5f) 1f else 0f)
                        }
                        dragAxis = null
                    }
                )
            }
            .graphicsLayer {
                translationX = horizontalOffset.value
                rotationZ = (horizontalOffset.value / 38f).coerceIn(-8f, 8f)
                val swipeFade = 1f - (abs(horizontalOffset.value) / 520f).coerceIn(0f, 0.35f)
                alpha = swipeFade
                scaleX = playingScale
                scaleY = playingScale
            }
            .liquidGlassSurface(
                shape = RoundedCornerShape(30.dp),
                elevated = true,
                accentTint = MaterialTheme.colorScheme.primary
            )
            .padding(6.dp)
            .testTag("full_player_artwork")
    ) {
        TrackArtwork(
            track = track,
            imageLoader = imageLoader,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun TrackTitleAndMeta(track: AudioTrack) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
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
}

@Composable
private fun PlaybackTimeline(
    positionMs: Long,
    durationMs: Long,
    onSeekTo: (Long) -> Unit,
) {
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    val safeDuration = durationMs.coerceAtLeast(1L)
    val liveFraction = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    val sliderFraction = if (isScrubbing) scrubFraction else liveFraction
    val displayedMs = if (isScrubbing) {
        (scrubFraction * safeDuration).toLong()
    } else {
        positionMs
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Slider(
            value = sliderFraction,
            onValueChange = { next ->
                isScrubbing = true
                scrubFraction = next
            },
            onValueChangeFinished = {
                val targetMs = (scrubFraction * safeDuration).toLong()
                isScrubbing = false
                onSeekTo(targetMs)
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
                tint = if (shuffleEnabled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }

        Box(
            modifier = Modifier
                .size(52.dp)
                .liquidGlassSurface(shape = CircleShape)
                .clickable(onClick = onSkipPrevious)
                .testTag("previous_track_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.SkipPrevious,
                contentDescription = stringResource(R.string.cd_previous_track),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(28.dp)
            )
        }

        Box(
            modifier = Modifier
                .size(68.dp)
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
                contentDescription = stringResource(
                    if (isPlaying) R.string.cd_pause else R.string.cd_play
                ),
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(34.dp)
            )
        }

        Box(
            modifier = Modifier
                .size(52.dp)
                .liquidGlassSurface(shape = CircleShape)
                .clickable(onClick = onSkipNext)
                .testTag("next_track_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.SkipNext,
                contentDescription = stringResource(R.string.cd_next_track),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(28.dp)
            )
        }

        IconButton(
            onClick = onCycleRepeat,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("repeat_button")
        ) {
            val repeatIcon = if (repeatMode == Player.REPEAT_MODE_ONE) {
                Icons.Filled.RepeatOne
            } else {
                Icons.Filled.Repeat
            }
            Icon(
                imageVector = repeatIcon,
                contentDescription = stringResource(R.string.cd_repeat),
                tint = if (repeatMode != Player.REPEAT_MODE_OFF) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
fun SpeedPitchEnginePanel(
    settings: AudioSettings,
    onSpeedChange: (Float) -> Unit,
    onPitchSemitonesChange: (Float) -> Unit,
    onPreservePitchChange: (Boolean) -> Unit,
    onResetSpeed: () -> Unit,
    onResetPitch: () -> Unit,
    onResetAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalLiquidGlassPalette.current
    val isCustomized = abs(settings.speed - 1.0f) > 0.01f ||
        abs(settings.pitchSemitones) > 0.05f ||
        !settings.preservePitch

    Column(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassSurface(shape = RoundedCornerShape(26.dp), elevated = true)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("speed_pitch_panel")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.speed_pitch_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            AnimatedVisibility(
                visible = isCustomized,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                        .clickable(onClick = onResetAll)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("reset_all_tuning_button"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.reset_all),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Speed Section
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.speed_label),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "%.2fx".format(settings.speed),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("speed_value_label")
                )
                if (abs(settings.speed - 1.0f) > 0.01f) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.reset_speed),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onResetSpeed)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("reset_speed_button")
                    )
                }
            }
        }

        Slider(
            value = settings.speed,
            onValueChange = onSpeedChange,
            valueRange = AudioSettings.MIN_SPEED..AudioSettings.MAX_SPEED,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("speed_slider")
        )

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
                            if (selected) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                            } else {
                                glass.glassFillBottom
                            }
                        )
                        .border(
                            width = 1.dp,
                            color = if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                glass.glassBorderSubtle
                            },
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { onSpeedChange(preset) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .testTag("speed_preset_${preset}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${preset}x",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Pitch Section
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.pitch_label),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                val sign = if (settings.pitchSemitones > 0.05f) "+" else ""
                Text(
                    text = "${sign}${"%.1f".format(settings.pitchSemitones)} st (${"%.2fx".format(settings.effectivePitch)})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("pitch_value_label")
                )
                if (abs(settings.pitchSemitones) > 0.05f) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.reset_pitch),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onResetPitch)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("reset_pitch_button")
                    )
                }
            }
        }

        Slider(
            value = settings.pitchSemitones,
            onValueChange = { raw ->
                val snapped = if (abs(raw) < 0.25f) 0.0f else raw
                onPitchSemitonesChange(snapped)
            },
            valueRange = AudioSettings.MIN_PITCH_SEMITONES..AudioSettings.MAX_PITCH_SEMITONES,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.secondary,
                activeTrackColor = MaterialTheme.colorScheme.secondary,
                inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("pitch_slider")
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Independent Pitch Preservation Switch
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(glass.glassFillBottom.copy(alpha = 0.6f))
                .clickable { onPreservePitchChange(!settings.preservePitch) }
                .padding(horizontal = 12.dp, vertical = 8.dp),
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
            Spacer(modifier = Modifier.width(12.dp))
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
    }
}
