package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.AudioArtRequest
import com.example.model.AudioTrack
import com.example.ui.theme.LocalLiquidGlassPalette

@Composable
fun Modifier.liquidGlassSurface(
    shape: Shape = RoundedCornerShape(24.dp),
    elevated: Boolean = false,
    accentTint: Color? = null,
): Modifier {
    val glass = LocalLiquidGlassPalette.current
    val fillTop = if (elevated) glass.glassElevatedTop else glass.glassFillTop
    val fillBottom = if (elevated) glass.glassElevatedBottom else glass.glassFillBottom
    val borderBrush = remember(glass) {
        Brush.linearGradient(
            colors = listOf(
                glass.glassBorderHighlight,
                glass.glassBorderSubtle,
                glass.glassBorderHighlight.copy(alpha = 0.28f)
            ),
            start = Offset.Zero,
            end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
        )
    }

    return this
        .clip(shape)
        .drawWithCache {
            val fillBrush = Brush.verticalGradient(
                colors = listOf(fillTop, fillBottom),
                startY = 0f,
                endY = size.height
            )
            val tintBrush = accentTint?.let { tint ->
                Brush.radialGradient(
                    colors = listOf(tint.copy(alpha = 0.20f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                    radius = (maxOf(size.width, size.height) * 0.5f).coerceAtLeast(1f)
                )
            }
            val sheenBrush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    glass.innerSheen,
                    Color.Transparent
                ),
                startX = size.width * 0.08f,
                endX = size.width * 0.92f
            )
            onDrawBehind {
                drawRect(brush = fillBrush)
                if (tintBrush != null) {
                    drawRect(brush = tintBrush)
                }
                drawLine(
                    brush = sheenBrush,
                    start = Offset(size.width * 0.08f, 1.5f),
                    end = Offset(size.width * 0.92f, 1.5f),
                    strokeWidth = 2f
                )
            }
        }
        .border(
            width = 1.dp,
            brush = borderBrush,
            shape = shape
        )
}

@Composable
fun LiquidGlassAmbientBackdrop(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    isForeground: Boolean = true,
) {
    val glass = LocalLiquidGlassPalette.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary

    val drift = if (isPlaying && isForeground) {
        val infiniteTransition = rememberInfiniteTransition(label = "ambient_backdrop")
        val animatedDrift by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12_000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ambient_drift"
        )
        animatedDrift
    } else {
        0.35f
    }

    val orbAlpha by animateFloatAsState(
        targetValue = if (isPlaying) 0.30f else 0.20f,
        animationSpec = tween(700),
        label = "orb_alpha"
    )

    val backdropBrush = remember(glass) {
        Brush.verticalGradient(
            colors = listOf(glass.backdropTop, glass.backdropBottom)
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(backdropBrush)
    ) {
        // Multi-stop radial gradients replicate soft aurora diffusion with zero offscreen blur pass
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            val c1 = Offset(w * (0.22f + 0.14f * drift), h * (0.16f + 0.05f * drift))
            val r1 = w * 0.78f
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to glass.orbPrimary.copy(alpha = orbAlpha),
                    0.38f to glass.orbPrimary.copy(alpha = orbAlpha * 0.56f),
                    0.72f to glass.orbPrimary.copy(alpha = orbAlpha * 0.18f),
                    1.0f to Color.Transparent,
                    center = c1,
                    radius = r1
                ),
                center = c1,
                radius = r1
            )

            val c2 = Offset(w * (0.82f - 0.15f * drift), h * (0.48f + 0.08f * drift))
            val r2 = w * 0.72f
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to glass.orbSecondary.copy(alpha = orbAlpha * 0.68f),
                    0.40f to glass.orbSecondary.copy(alpha = orbAlpha * 0.36f),
                    0.75f to glass.orbSecondary.copy(alpha = orbAlpha * 0.10f),
                    1.0f to Color.Transparent,
                    center = c2,
                    radius = r2
                ),
                center = c2,
                radius = r2
            )

            val c3 = Offset(w * (0.35f + 0.2f * (1f - drift)), h * 0.86f)
            val r3 = w * 0.68f
            drawCircle(
                brush = Brush.radialGradient(
                    0.0f to primaryColor.copy(alpha = orbAlpha * 0.58f),
                    0.42f to secondaryColor.copy(alpha = orbAlpha * 0.24f),
                    0.75f to secondaryColor.copy(alpha = orbAlpha * 0.08f),
                    1.0f to Color.Transparent,
                    center = c3,
                    radius = r3
                ),
                center = c3,
                radius = r3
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
    targetSizePx: Int = 192,
) {
    val context = LocalContext.current
    val request = remember(track?.id, track?.albumId, track?.contentUri, track?.albumArtUri, targetSizePx) {
        track?.let {
            ImageRequest.Builder(context)
                .data(AudioArtRequest(it.id, it.albumId, it.contentUri, it.albumArtUri))
                .size(targetSizePx)
                .crossfade(true)
                .build()
        }
    }

    val fallback = painterResource(id = R.drawable.img_default_artwork)

    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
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
            Image(
                painter = fallback,
                contentDescription = stringResource(R.string.cd_album_artwork),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun PlayingPulseIndicator(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    isVisible: Boolean = true,
) {
    val color = MaterialTheme.colorScheme.primary
    if (!isPlaying || !isVisible) {
        Row(
            modifier = modifier.height(16.dp),
            horizontalArrangement = Arrangement.spacedBy(2.5.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            repeat(3) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight(0.35f)
                        .clip(CircleShape)
                        .background(color)
                )
            }
        }
        return
    }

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

    Row(
        modifier = modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        BarSlice(bar1, color)
        BarSlice(bar2, color)
        BarSlice(bar3, color)
    }
}

@Composable
private fun BarSlice(fraction: Float, color: Color) {
    Box(
        modifier = Modifier
            .width(3.dp)
            .fillMaxHeight(fraction)
            .clip(CircleShape)
            .background(color)
    )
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
