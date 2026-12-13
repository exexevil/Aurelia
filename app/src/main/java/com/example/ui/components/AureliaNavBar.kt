package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.NavAnimationStyle
import com.example.model.NavBackgroundStyle
import com.example.model.NavConfig
import com.example.model.NavDestination
import com.example.model.NavIconStyle
import com.example.model.NavIconVariant
import com.example.model.NavIndicatorStyle
import com.example.model.NavItemConfig
import com.example.model.NavLabelMode
import com.example.ui.theme.LocalLiquidGlassPalette
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun AureliaNavBar(
    navConfig: NavConfig,
    selectedDestination: NavDestination,
    onDestinationSelected: (NavDestination) -> Unit,
    modifier: Modifier = Modifier,
    isPreviewMode: Boolean = false,
) {
    val cleanConfig = remember(navConfig) { navConfig.sanitized() }
    val visibleItems = cleanConfig.visibleItems
    if (visibleItems.isEmpty()) return

    val selectedIndex = visibleItems.indexOfFirst { it.destination == selectedDestination }
        .coerceAtLeast(0)
    val glass = LocalLiquidGlassPalette.current
    val density = LocalDensity.current

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember(selectedIndex) { mutableFloatStateOf(selectedIndex.toFloat()) }

    val animSpec = when (cleanConfig.animationStyle) {
        NavAnimationStyle.SPRING -> spring<Float>(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMediumLow
        )
        NavAnimationStyle.SMOOTH -> tween(durationMillis = 240)
        NavAnimationStyle.INSTANT -> tween(durationMillis = 60)
    }

    val animatedIndex by animateFloatAsState(
        targetValue = if (isScrubbing) scrubFraction else selectedIndex.toFloat(),
        animationSpec = animSpec,
        label = "nav_active_fraction"
    )

    val barShape = RoundedCornerShape(cleanConfig.cornerRadiusDp.dp)
    val outerModifier = if (isPreviewMode) {
        modifier.fillMaxWidth()
    } else {
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    }

    val barContainerModifier = when (cleanConfig.backgroundStyle) {
        NavBackgroundStyle.LIQUID_GLASS -> Modifier
            .liquidGlassSurface(shape = barShape, elevated = true)

        NavBackgroundStyle.AURELIA_DARK -> Modifier
            .clip(barShape)
            .background(Color(0xEE141122))
            .border(1.dp, Color(0x45B9A4FF), barShape)

        NavBackgroundStyle.GRADIENT_PRISM -> Modifier
            .clip(barShape)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xDF211A30),
                        Color(0xDF1B2542),
                        Color(0xDF2B1D3F)
                    )
                )
            )
            .border(1.dp, Color(0x66CEC0FF), barShape)

        NavBackgroundStyle.SOLID_MINIMAL -> Modifier
            .clip(barShape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, barShape)
    }

    Box(
        modifier = outerModifier,
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .fillMaxWidth()
                .height(cleanConfig.barHeightDp.dp)
                .then(barContainerModifier)
                .padding(4.dp)
                .testTag(if (isPreviewMode) "nav_bar_preview" else "aurelia_bottom_bar")
        ) {
            val totalWidthPx = with(density) { maxWidth.toPx() }
            val count = visibleItems.size
            val segmentWidthPx = (totalWidthPx / count).coerceAtLeast(1f)
            val segmentWidthDp = maxWidth / count

            val dragModifier = Modifier.pointerInput(count, totalWidthPx) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isScrubbing = true
                        scrubFraction = ((offset.x / segmentWidthPx) - 0.5f)
                            .coerceIn(0f, (count - 1).toFloat())
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        scrubFraction = (scrubFraction + (dragAmount / segmentWidthPx))
                            .coerceIn(0f, (count - 1).toFloat())
                    },
                    onDragEnd = {
                        val target = scrubFraction.roundToInt().coerceIn(0, count - 1)
                        isScrubbing = false
                        onDestinationSelected(visibleItems[target].destination)
                    },
                    onDragCancel = {
                        isScrubbing = false
                    }
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(dragModifier)
            ) {
                // Active Indicator Layer
                val indicatorOffsetX = (animatedIndex * segmentWidthPx).roundToInt()
                when (cleanConfig.indicatorStyle) {
                    NavIndicatorStyle.CAPSULE -> {
                        Box(
                            modifier = Modifier
                                .width(segmentWidthDp)
                                .fillMaxHeight()
                                .offset { IntOffset(indicatorOffsetX, 0) }
                                .clip(RoundedCornerShape((cleanConfig.cornerRadiusDp - 4).coerceAtLeast(10).dp))
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(glass.activePillTop, glass.activePillBottom)
                                    )
                                )
                                .border(
                                    width = 1.dp,
                                    color = glass.glassBorderHighlight.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape((cleanConfig.cornerRadiusDp - 4).coerceAtLeast(10).dp)
                                )
                        )
                    }

                    NavIndicatorStyle.PILL_GLOW -> {
                        Box(
                            modifier = Modifier
                                .width(segmentWidthDp)
                                .fillMaxHeight()
                                .offset { IntOffset(indicatorOffsetX, 0) }
                                .padding(horizontal = 3.dp, vertical = 2.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.36f),
                                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)
                                        )
                                    )
                                )
                        )
                    }

                    NavIndicatorStyle.UNDERLINE -> {
                        Box(
                            modifier = Modifier
                                .width(segmentWidthDp)
                                .fillMaxHeight()
                                .offset { IntOffset(indicatorOffsetX, 0) },
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(segmentWidthDp * 0.45f)
                                    .height(3.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }

                    NavIndicatorStyle.NONE -> Unit
                }

                // Destination Items Row
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(cleanConfig.itemSpacingDp.dp)
                ) {
                    visibleItems.forEachIndexed { idx, item ->
                        val proximity = (1f - abs(animatedIndex - idx)).coerceIn(0f, 1f)
                        val isSelected = proximity > 0.5f
                        val icon = resolveNavIcon(
                            item = item,
                            iconStyle = cleanConfig.iconStyle,
                            selected = isSelected
                        )
                        val showLabel = when (cleanConfig.labelMode) {
                            NavLabelMode.ICON_AND_TEXT -> true
                            NavLabelMode.ICON_ONLY -> false
                            NavLabelMode.SELECTED_ONLY -> isSelected
                        }
                        val tint = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }

                        val interactionSource = remember { MutableInteractionSource() }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(24.dp))
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = ripple(bounded = true),
                                    role = Role.Tab,
                                    onClick = { onDestinationSelected(item.destination) }
                                )
                                .testTag("nav_tab_${item.destination.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = item.resolvedLabel,
                                tint = tint,
                                modifier = Modifier
                                    .size(cleanConfig.iconSizeDp.dp)
                                    .graphicsLayer {
                                        val s = 0.94f + 0.12f * proximity
                                        scaleX = s
                                        scaleY = s
                                    }
                            )
                            AnimatedVisibility(visible = showLabel) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = item.resolvedLabel,
                                        fontSize = cleanConfig.labelSizeSp.sp,
                                        lineHeight = (cleanConfig.labelSizeSp + 2).sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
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
    }
}

fun resolveNavIcon(
    item: NavItemConfig,
    iconStyle: NavIconStyle,
    selected: Boolean,
): ImageVector {
    val filled = when (iconStyle) {
        NavIconStyle.MINIMAL, NavIconStyle.OUTLINE -> false
        NavIconStyle.FILLED, NavIconStyle.MODERN_ROUNDED, NavIconStyle.AESTHETIC -> selected || iconStyle == NavIconStyle.FILLED
    }
    val rounded = iconStyle == NavIconStyle.MODERN_ROUNDED

    return when (item.iconVariant) {
        NavIconVariant.MUSIC_NOTE -> when {
            rounded -> Icons.Rounded.MusicNote
            filled -> Icons.Filled.MusicNote
            else -> Icons.Outlined.MusicNote
        }
        NavIconVariant.DISC -> when {
            rounded -> Icons.Rounded.Album
            filled -> Icons.Filled.Album
            else -> Icons.Outlined.Album
        }
        NavIconVariant.WAVE -> if (rounded) Icons.Rounded.GraphicEq else Icons.Filled.GraphicEq
        NavIconVariant.HEART -> when {
            rounded -> Icons.Rounded.Favorite
            filled -> Icons.Filled.Favorite
            else -> Icons.Outlined.FavoriteBorder
        }
        NavIconVariant.STAR -> when {
            rounded -> Icons.Rounded.AutoAwesome
            filled -> Icons.Filled.AutoAwesome
            else -> Icons.Outlined.AutoAwesome
        }
        NavIconVariant.COMPASS -> when {
            rounded -> Icons.Rounded.Explore
            filled -> Icons.Filled.Explore
            else -> Icons.Outlined.Explore
        }
        NavIconVariant.HEADPHONES -> when {
            rounded -> Icons.Rounded.Headphones
            filled -> Icons.Filled.Headphones
            else -> Icons.Outlined.Headphones
        }
        NavIconVariant.DEFAULT -> when (item.destination) {
            NavDestination.HOME -> when {
                iconStyle == NavIconStyle.AESTHETIC -> if (selected) Icons.Filled.Explore else Icons.Outlined.Explore
                rounded -> Icons.Rounded.Home
                filled -> Icons.Filled.Home
                else -> Icons.Outlined.Home
            }
            NavDestination.SONGS -> when {
                iconStyle == NavIconStyle.AESTHETIC -> if (selected) Icons.Filled.GraphicEq else Icons.Outlined.MusicNote
                rounded -> Icons.Rounded.MusicNote
                filled -> Icons.Filled.MusicNote
                else -> Icons.Outlined.MusicNote
            }
            NavDestination.ALBUMS -> when {
                rounded -> Icons.Rounded.Album
                filled -> Icons.Filled.Album
                else -> Icons.Outlined.Album
            }
            NavDestination.ARTISTS -> when {
                iconStyle == NavIconStyle.AESTHETIC -> if (selected) Icons.Filled.Headphones else Icons.Outlined.Headphones
                rounded -> Icons.Rounded.Person
                filled -> Icons.Filled.Person
                else -> Icons.Outlined.Person
            }
            NavDestination.PLAYLISTS -> when {
                iconStyle == NavIconStyle.AESTHETIC -> if (selected) Icons.Filled.LibraryMusic else Icons.Outlined.LibraryMusic
                rounded -> Icons.AutoMirrored.Rounded.QueueMusic
                filled -> Icons.AutoMirrored.Filled.QueueMusic
                else -> Icons.AutoMirrored.Outlined.QueueMusic
            }
            NavDestination.FOLDERS -> when {
                rounded -> Icons.Rounded.Folder
                filled -> Icons.Filled.Folder
                else -> Icons.Outlined.Folder
            }
            NavDestination.FAVORITES -> when {
                rounded -> Icons.Rounded.Favorite
                filled -> Icons.Filled.Favorite
                else -> Icons.Outlined.FavoriteBorder
            }
            NavDestination.SETTINGS -> when {
                iconStyle == NavIconStyle.AESTHETIC -> Icons.Filled.Tune
                rounded -> Icons.Rounded.Settings
                filled -> Icons.Filled.Settings
                else -> Icons.Outlined.Settings
            }
        }
    }
}
