package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.ImageLoader
import com.example.R
import com.example.model.AudioSettings
import com.example.model.AudioTrack
import com.example.model.MiniArtworkAnimation
import com.example.model.MiniArtworkPosition
import com.example.model.MiniButtonAnimation
import com.example.model.MiniPlayerConfig
import com.example.model.MiniPlayerTheme
import com.example.model.MiniProgressStyle
import com.example.model.MiniTextAlignment
import com.example.playback.PlaybackPositionState
import com.example.playback.PlaybackStateSnapshot
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun ConfigurableMiniPlayer(
    track: AudioTrack?,
    playback: PlaybackStateSnapshot,
    settings: AudioSettings,
    config: MiniPlayerConfig,
    imageLoader: ImageLoader,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onExpandRequest: () -> Unit,
    modifier: Modifier = Modifier,
    positionFlow: StateFlow<PlaybackPositionState>? = null,
    expandProgress: Animatable<Float, *>? = null,
    dragHeightPx: Float = 900f,
    isPreviewMode: Boolean = false,
    isForeground: Boolean = true,
) {
    val scope = rememberCoroutineScope()
    val horizontalOffset = remember { Animatable(0f) }

    val displayTitle = track?.title ?: "Midnight Echoes"
    val displayArtist = track?.artist ?: "Aurelia Studio"

    val themePalette = remember(config.backgroundTheme) {
        miniPlayerThemeColors(config.backgroundTheme)
    }
    val shape = remember(config.cornerRadiusDp) { RoundedCornerShape(config.cornerRadiusDp.dp) }

    val shouldRotateArtwork = config.showArtwork &&
        config.artworkAnimation == MiniArtworkAnimation.ROTATE &&
        playback.isPlaying &&
        isForeground

    val artRotation = if (shouldRotateArtwork) {
        val infiniteTransition = rememberInfiniteTransition(label = "mini_art_anim")
        val animatedRot by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "mini_art_rotation"
        )
        animatedRot
    } else {
        0f
    }

    val artPulse by animateFloatAsState(
        targetValue = if (config.artworkAnimation == MiniArtworkAnimation.PULSE && playback.isPlaying) {
            1.04f
        } else {
            1f
        },
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "mini_art_pulse"
    )

    val containerBgModifier = remember(
        config.gradientBackground,
        config.backgroundAlpha,
        themePalette,
        shape
    ) {
        if (config.gradientBackground) {
            Modifier.background(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        themePalette.start.copy(alpha = config.backgroundAlpha),
                        themePalette.end.copy(alpha = config.backgroundAlpha)
                    )
                ),
                shape = shape
            )
        } else {
            Modifier.background(
                color = themePalette.start.copy(alpha = config.backgroundAlpha),
                shape = shape
            )
        }
    }

    val borderModifier = remember(config.borderEnabled, config.glassEffect, themePalette, shape) {
        if (config.borderEnabled) {
            Modifier.border(
                width = if (config.glassEffect) 1.dp else 0.75.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        themePalette.border.copy(alpha = if (config.glassEffect) 0.75f else 0.35f),
                        themePalette.border.copy(alpha = 0.18f)
                    )
                ),
                shape = shape
            )
        } else {
            Modifier
        }
    }

    val gestureModifier = if (!isPreviewMode && expandProgress != null) {
        Modifier.pointerInput(dragHeightPx) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var axis: Int? = null // 1 = horizontal skip, 2 = vertical expand
                var totalDx = 0f
                var totalDy = 0f
                val velocityTracker = VelocityTracker()
                velocityTracker.addPosition(down.uptimeMillis, down.position)

                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        when (axis) {
                            1 -> {
                                val dx = horizontalOffset.value
                                scope.launch {
                                    when {
                                        dx < -90f -> onSkipNext()
                                        dx > 90f -> onSkipPrevious()
                                    }
                                    horizontalOffset.animateTo(
                                        0f,
                                        spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                                    )
                                }
                            }
                            2 -> {
                                val velY = velocityTracker.calculateVelocity().y
                                val target = if (velY < -600f || (expandProgress.value > 0.20f && velY <= 400f)) 1f else 0f
                                val initVel = (-velY / dragHeightPx.coerceAtLeast(300f)).coerceIn(-8f, 8f)
                                scope.launch {
                                    expandProgress.animateTo(
                                        targetValue = target,
                                        animationSpec = spring(dampingRatio = 0.88f, stiffness = 440f),
                                        initialVelocity = initVel
                                    )
                                }
                            }
                        }
                        break
                    }

                    val delta = change.positionChange()
                    velocityTracker.addPosition(change.uptimeMillis, change.position)

                    if (axis == null) {
                        totalDx += delta.x
                        totalDy += delta.y
                        val touchSlop = viewConfiguration.touchSlop
                        if (abs(totalDx) > touchSlop && abs(totalDx) > abs(totalDy) * 1.15f) {
                            axis = 1
                            change.consume()
                            scope.launch {
                                horizontalOffset.snapTo(totalDx.coerceIn(-220f, 220f))
                            }
                        } else if (abs(totalDy) > touchSlop && abs(totalDy) > abs(totalDx) * 1.15f) {
                            axis = 2
                            change.consume()
                            val deltaProgress = (-totalDy) / dragHeightPx.coerceAtLeast(300f)
                            scope.launch {
                                expandProgress.snapTo((expandProgress.value + deltaProgress).coerceIn(0f, 1f))
                            }
                        }
                    } else if (axis == 1) {
                        change.consume()
                        scope.launch {
                            val next = (horizontalOffset.value + delta.x).coerceIn(-220f, 220f)
                            horizontalOffset.snapTo(next)
                        }
                    } else if (axis == 2) {
                        change.consume()
                        val deltaProgress = (-delta.y) / dragHeightPx.coerceAtLeast(300f)
                        scope.launch {
                            expandProgress.snapTo((expandProgress.value + deltaProgress).coerceIn(0f, 1f))
                        }
                    }
                }
            }
        }
    } else Modifier

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = config.bottomSpacingDp.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(config.widthFraction)
                .heightIn(min = config.heightDp.dp)
                .shadow(
                    elevation = config.shadowElevationDp.dp,
                    shape = shape,
                    ambientColor = themePalette.accent,
                    spotColor = themePalette.accent
                )
                .clip(shape)
                .then(containerBgModifier)
                .then(borderModifier)
                .then(gestureModifier)
                .clickable(onClick = onExpandRequest)
                .testTag(if (isPreviewMode) "mini_player_preview" else "mini_player_bar"),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = config.horizontalPaddingDp.dp,
                        vertical = config.verticalPaddingDp.dp
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val artworkBlock: @Composable () -> Unit = {
                    if (config.showArtwork) {
                        val artMod = Modifier
                            .size(config.artworkSizeDp.dp)
                            .graphicsLayer {
                                when (config.artworkAnimation) {
                                    MiniArtworkAnimation.NONE -> Unit
                                    MiniArtworkAnimation.PULSE -> {
                                        scaleX = artPulse
                                        scaleY = artPulse
                                    }
                                    MiniArtworkAnimation.ROTATE -> {
                                        if (playback.isPlaying && isForeground) {
                                            rotationZ = artRotation
                                        }
                                    }
                                }
                            }
                        TrackArtwork(
                            track = track,
                            imageLoader = imageLoader,
                            shape = RoundedCornerShape(config.artworkCornerRadiusDp.dp),
                            targetSizePx = 192,
                            modifier = artMod
                        )
                    }
                }

                if (config.showArtwork && config.artworkPosition == MiniArtworkPosition.LEFT) {
                    artworkBlock()
                    Spacer(modifier = Modifier.width(12.dp))
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .offset { IntOffset(horizontalOffset.value.roundToInt(), 0) }
                        .graphicsLayer {
                            alpha = 1f - (abs(horizontalOffset.value) / 260f).coerceIn(0f, 0.5f)
                        },
                    horizontalAlignment = if (config.textAlignment == MiniTextAlignment.CENTER) {
                        Alignment.CenterHorizontally
                    } else {
                        Alignment.Start
                    }
                ) {
                    if (config.showTitle) {
                        Text(
                            text = displayTitle,
                            fontSize = config.titleFontSizeSp.sp,
                            lineHeight = (config.titleFontSizeSp + 4).sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = config.textMaxLines,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = if (config.textAlignment == MiniTextAlignment.CENTER) {
                                TextAlign.Center
                            } else TextAlign.Start
                        )
                    }
                    if (config.showArtist) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = if (config.textAlignment == MiniTextAlignment.CENTER) {
                                Arrangement.Center
                            } else Arrangement.Start
                        ) {
                            Text(
                                text = displayArtist,
                                fontSize = config.artistFontSizeSp.sp,
                                lineHeight = (config.artistFontSizeSp + 3).sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (settings.hasNonDefaultTuning) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "• ${"%.2fx".format(settings.speed)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = themePalette.accent
                                )
                            }
                        }
                    }
                }

                if (config.showArtwork && config.artworkPosition == MiniArtworkPosition.RIGHT) {
                    Spacer(modifier = Modifier.width(10.dp))
                    artworkBlock()
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(config.buttonSpacingDp.dp)
                ) {
                    val btnScale by animateFloatAsState(
                        targetValue = if (config.buttonAnimation == MiniButtonAnimation.SPRING && playback.isPlaying) {
                            1.06f
                        } else 1f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                        label = "mini_btn_scale"
                    )

                    if (config.showPrevious) {
                        IconButton(
                            onClick = onSkipPrevious,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("mini_player_prev")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SkipPrevious,
                                contentDescription = stringResource(R.string.cd_previous_track),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(config.controlIconSizeDp.dp)
                            )
                        }
                    }

                    if (config.showPlayPause) {
                        IconButton(
                            onClick = onTogglePlayPause,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .graphicsLayer {
                                    scaleX = btnScale
                                    scaleY = btnScale
                                }
                                .testTag("mini_player_play_pause")
                        ) {
                            Icon(
                                imageVector = if (playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = stringResource(
                                    if (playback.isPlaying) R.string.cd_pause else R.string.cd_play
                                ),
                                tint = if (config.buttonAnimation == MiniButtonAnimation.GLOW && playback.isPlaying) {
                                    themePalette.accent
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.size((config.controlIconSizeDp + 4).dp)
                            )
                        }
                    }

                    if (config.showNext) {
                        IconButton(
                            onClick = onSkipNext,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("mini_player_next")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SkipNext,
                                contentDescription = stringResource(R.string.cd_next_track),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(config.controlIconSizeDp.dp)
                            )
                        }
                    }
                }
            }

            if (config.showProgressBar && config.progressStyle != MiniProgressStyle.NONE) {
                val barHeight = if (config.progressStyle == MiniProgressStyle.THICK_GLOW) 4.dp else 2.dp
                MiniPlayerProgressBar(
                    positionFlow = positionFlow,
                    hasTrack = track != null,
                    isPreviewMode = isPreviewMode,
                    accentColor = themePalette.accent,
                    barHeight = barHeight
                )
            }
        }
    }
}

/**
 * Isolated composable so 250ms playback timeline updates only invalidate scaleX on GPU layer
 * without recomposing or remeasuring ConfigurableMiniPlayer.
 */
@Composable
private fun MiniPlayerProgressBar(
    positionFlow: StateFlow<PlaybackPositionState>?,
    hasTrack: Boolean,
    isPreviewMode: Boolean,
    accentColor: Color,
    barHeight: Dp,
) {
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val progressFraction = if (positionFlow != null && hasTrack) {
        val posState by positionFlow.collectAsStateWithLifecycle()
        if (posState.durationMs > 0L) {
            (posState.positionMs.toFloat() / posState.durationMs.toFloat()).coerceIn(0f, 1f)
        } else 0f
    } else if (isPreviewMode) {
        0.58f
    } else {
        0f
    }

    val fillBrush = remember(accentColor, secondaryColor) {
        Brush.horizontalGradient(colors = listOf(accentColor, secondaryColor))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(barHeight)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .graphicsLayer {
                    scaleX = progressFraction
                    transformOrigin = TransformOrigin(0f, 0.5f)
                }
                .background(fillBrush)
        )
    }
}

private data class MiniThemeColors(
    val start: Color,
    val end: Color,
    val border: Color,
    val accent: Color,
)

private fun miniPlayerThemeColors(theme: MiniPlayerTheme): MiniThemeColors = when (theme) {
    MiniPlayerTheme.AURELIA_PURPLE -> MiniThemeColors(
        start = Color(0xFF211A30),
        end = Color(0xFF151224),
        border = Color(0xFFB9A4FF),
        accent = Color(0xFFB9A4FF),
    )
    MiniPlayerTheme.OBSIDIAN -> MiniThemeColors(
        start = Color(0xFF13141C),
        end = Color(0xFF0A0B10),
        border = Color(0xFF94A3B8),
        accent = Color(0xFFCEC0FF),
    )
    MiniPlayerTheme.MIDNIGHT_BLUE -> MiniThemeColors(
        start = Color(0xFF131D38),
        end = Color(0xFF0D1428),
        border = Color(0xFF67E8F9),
        accent = Color(0xFF67E8F9),
    )
    MiniPlayerTheme.ROSE_QUARTZ -> MiniThemeColors(
        start = Color(0xFF2F172B),
        end = Color(0xFF1C1124),
        border = Color(0xFFF472B6),
        accent = Color(0xFFF472B6),
    )
    MiniPlayerTheme.EMERALD_GLASS -> MiniThemeColors(
        start = Color(0xFF112927),
        end = Color(0xFF0B191E),
        border = Color(0xFF34D399),
        accent = Color(0xFF34D399),
    )
}
