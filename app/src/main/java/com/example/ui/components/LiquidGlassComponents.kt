package com.example.ui.components

import android.os.Build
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
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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
                colors = listOf(accentTint.copy(alpha = 0.20f), Color.Transparent)
            ),
            shape = shape
        )
    } else {
        baseModifier
    }

    tintedModifier
        .drawBehind {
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
                    glass.glassBorderHighlight.copy(alpha = 0.28f)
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
                        glass.orbSecondary.copy(alpha = orbAlpha * 0.72f),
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
