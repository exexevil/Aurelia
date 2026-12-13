package com.example.ui.components

import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.AudioArtRequest
import com.example.model.AudioTrack
import com.example.ui.LibraryTab
import com.example.ui.theme.LocalLiquidGlassPalette
import kotlin.math.roundToInt

fun Modifier.liquidGlassSurface(
    shape: Shape = RoundedCornerShape(24.dp),
    elevated: Boolean = false,
    accentTint: Color? = null,
): Modifier = composed {
    val glass = LocalLiquidGlassPalette.current
    val fillTop = if (elevated) glass.glassElevatedTop else glass.glassFillTop
    val fillBottom = if (elevated) glass.glassElevatedBottom else glass.glassFillBottom

    val baseModifier = this
        .clip(shape)
        .background(
            brush = Brush.verticalGradient(
                colors = listOf(fillTop, fillBottom)
            ),
            shape = shape
        )

    val tintedModifier = if (accentTint != null) {
        baseModifier.background(
            brush = Brush.radialGradient(
                colors = listOf(accentTint.copy(alpha = 0.18f), Color.Transparent)
            ),
            shape = shape
        )
    } else {
        baseModifier
    }

    tintedModifier
        .drawBehind {
            // Subtle specular glass highlight along the upper edge
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        glass.innerSheen,
                        Color.Transparent
                    )
                ),
                start = Offset(size.width * 0.08f, 1.5f),
                end = Offset(size.width * 0.92f, 1.5f),
                strokeWidth = 2f
            )
        }
        .border(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    glass.glassBorderHighlight,
                    glass.glassBorderSubtle,
                    glass.glassBorderHighlight.copy(alpha = 0.25f)
                ),
                start = Offset.Zero,
                end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
            ),
            shape = shape
        )
}

@Composable
fun LiquidGlassAmbientBackdrop(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val glass = LocalLiquidGlassPalette.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary

    val infiniteTransition = rememberInfiniteTransition(label = "ambient_backdrop")
    val drift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12_000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ambient_drift"
    )

    val orbAlpha by animateFloatAsState(
        targetValue = if (isPlaying) 0.36f else 0.22f,
        animationSpec = tween(700),
        label = "orb_alpha"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(glass.backdropTop, glass.backdropBottom)
                )
            )
    ) {
        val orbModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Modifier
                .fillMaxSize()
                .blur(90.dp)
        } else {
            Modifier.fillMaxSize()
        }

        Canvas(modifier = orbModifier) {
            val w = size.width
            val h = size.height

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glass.orbPrimary.copy(alpha = orbAlpha),
                        Color.Transparent
                    ),
                    center = Offset(w * (0.22f + 0.14f * drift), h * (0.16f + 0.05f * drift)),
                    radius = w * 0.62f
                ),
                center = Offset(w * (0.22f + 0.14f * drift), h * (0.16f + 0.05f * drift)),
                radius = w * 0.62f
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        glass.orbSecondary.copy(alpha = orbAlpha * 0.85f),
                        Color.Transparent
                    ),
                    center = Offset(w * (0.82f - 0.15f * drift), h * (0.48f + 0.08f * drift)),
                    radius = w * 0.58f
                ),
                center = Offset(w * (0.82f - 0.15f * drift), h * (0.48f + 0.08f * drift)),
                radius = w * 0.58f
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = orbAlpha * 0.65f),
                        secondaryColor.copy(alpha = orbAlpha * 0.25f),
                        Color.Transparent
                    ),
                    center = Offset(w * (0.35f + 0.2f * (1f - drift)), h * 0.86f),
                    radius = w * 0.55f
                ),
                center = Offset(w * (0.35f + 0.2f * (1f - drift)), h * 0.86f),
                radius = w * 0.55f
            )
        }
    }
}

@Composable
fun TrackArtwork(
    track: AudioTrack?,
    imageLoader: ImageLoader,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(14.dp),
) {
    val context = LocalContext.current
    val request = remember(track?.contentUri, track?.albumArtUri) {
        track?.let {
            ImageRequest.Builder(context)
                .data(AudioArtRequest(it.contentUri, it.albumArtUri))
                .crossfade(true)
                .build()
        }
    }

    val fallback = painterResource(id = R.drawable.img_default_artwork)

    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
        contentAlignment = Alignment.Center
    ) {
        if (request != null) {
            AsyncImage(
                model = request,
                imageLoader = imageLoader,
                contentDescription = stringResource(R.string.cd_album_artwork),
                placeholder = fallback,
                error = fallback,
                fallback = fallback,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            androidx.compose.foundation.Image(
                painter = fallback,
                contentDescription = stringResource(R.string.cd_album_artwork),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun LiquidGlassBottomBar(
    selectedTab: LibraryTab,
    pagerPositionFraction: Float,
    onTabSelected: (LibraryTab) -> Unit,
    onScrubFraction: (Float) -> Unit,
    onScrubEnd: (LibraryTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glass = LocalLiquidGlassPalette.current
    val tabs = remember { LibraryTab.entries }
    val density = LocalDensity.current

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(selectedTab.ordinal.toFloat()) }

    val indicatorFraction = if (isScrubbing) {
        scrubFraction.coerceIn(0f, (tabs.size - 1).toFloat())
    } else {
        pagerPositionFraction.coerceIn(0f, (tabs.size - 1).toFloat())
    }

    val pillScale by animateFloatAsState(
        targetValue = if (isScrubbing) 1.06f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "nav_pill_scale"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .height(64.dp)
                .liquidGlassSurface(
                    shape = RoundedCornerShape(32.dp),
                    elevated = true,
                )
                .padding(4.dp)
                .testTag("liquid_glass_bottom_bar")
        ) {
            val totalWidthPx = with(density) { maxWidth.toPx() }
            val tabCount = tabs.size
            val segmentWidthPx = (totalWidthPx / tabCount).coerceAtLeast(1f)
            val segmentWidthDp = maxWidth / tabCount

            val gestureModifier = Modifier.pointerInput(tabCount, totalWidthPx) {
                detectHorizontalDragGestures(
                    onDragStart = { startOffset ->
                        isScrubbing = true
                        val initial = ((startOffset.x / segmentWidthPx) - 0.5f)
                            .coerceIn(0f, (tabCount - 1).toFloat())
                        scrubFraction = initial
                        onScrubFraction(initial)
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        val delta = dragAmount / segmentWidthPx
                        scrubFraction = (scrubFraction + delta)
                            .coerceIn(0f, (tabCount - 1).toFloat())
                        onScrubFraction(scrubFraction)
                    },
                    onDragEnd = {
                        val targetIndex = scrubFraction.roundToInt().coerceIn(0, tabCount - 1)
                        isScrubbing = false
                        onScrubEnd(tabs[targetIndex])
                    },
                    onDragCancel = {
                        val targetIndex = scrubFraction.roundToInt().coerceIn(0, tabCount - 1)
                        isScrubbing = false
                        onScrubEnd(tabs[targetIndex])
                    }
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(gestureModifier)
            ) {
                // Finger-following active liquid glass capsule
                Box(
                    modifier = Modifier
                        .width(segmentWidthDp)
                        .fillMaxHeight()
                        .offset {
                            IntOffset(
                                x = (indicatorFraction * segmentWidthPx).roundToInt(),
                                y = 0
                            )
                        }
                        .graphicsLayer {
                            scaleX = pillScale
                            scaleY = pillScale
                        }
                        .clip(RoundedCornerShape(28.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(glass.activePillTop, glass.activePillBottom)
                            )
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    glass.glassBorderHighlight,
                                    glass.glassBorderSubtle
                                )
                            ),
                            shape = RoundedCornerShape(28.dp)
                        )
                )

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val activeProximity = (1f - kotlin.math.abs(indicatorFraction - index))
                            .coerceIn(0f, 1f)
                        val isSelected = activeProximity > 0.5f

                        val icon = when (tab) {
                            LibraryTab.SONGS -> if (isSelected) Icons.Filled.MusicNote else Icons.Outlined.MusicNote
                            LibraryTab.ALBUMS -> if (isSelected) Icons.Filled.Album else Icons.Outlined.Album
                            LibraryTab.FOLDERS -> if (isSelected) Icons.Filled.Folder else Icons.Outlined.Folder
                        }
                        val label = when (tab) {
                            LibraryTab.SONGS -> stringResource(R.string.nav_songs)
                            LibraryTab.ALBUMS -> stringResource(R.string.nav_albums)
                            LibraryTab.FOLDERS -> stringResource(R.string.nav_folders)
                        }
                        val tint = if (isSelected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }

                        val interactionSource = remember { MutableInteractionSource() }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(28.dp))
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = ripple(bounded = true),
                                    role = Role.Tab,
                                    onClick = { onTabSelected(tab) }
                                )
                                .testTag("nav_tab_${tab.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = tint,
                                modifier = Modifier
                                    .size(22.dp)
                                    .graphicsLayer {
                                        val s = 0.94f + 0.1f * activeProximity
                                        scaleX = s
                                        scaleY = s
                                    }
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = tint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlayingPulseIndicator(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "eq_bars")
    val bar1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bar1"
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(520, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bar2"
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(360, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bar3"
    )

    val color = MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        listOf(bar1, bar2, bar3).forEach { fraction ->
            val heightFraction = if (isPlaying) fraction else 0.35f
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight(heightFraction)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

fun formatDurationMs(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L)) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}
