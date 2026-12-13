package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import com.example.R
import com.example.model.AudioSettings
import com.example.model.AudioTrack
import com.example.model.MiniArtworkAnimation
import com.example.model.MiniArtworkPosition
import com.example.model.MiniButtonAnimation
import com.example.model.MiniEntryAnimation
import com.example.model.MiniPlayerConfig
import com.example.model.MiniPlayerLayoutMode
import com.example.model.MiniPlayerPreset
import com.example.model.MiniPlayerTheme
import com.example.model.MiniProgressStyle
import com.example.model.MiniTextAlignment
import com.example.playback.PlaybackPositionState
import com.example.playback.PlaybackStateSnapshot
import com.example.ui.components.ConfigurableMiniPlayer
import com.example.ui.components.liquidGlassSurface
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt

@Composable
fun MiniPlayerSettingsScreen(
    config: MiniPlayerConfig,
    previewTrack: AudioTrack?,
    playback: PlaybackStateSnapshot,
    audioSettings: AudioSettings,
    imageLoader: ImageLoader,
    onBack: () -> Unit,
    onConfigChange: (MiniPlayerConfig) -> Unit,
    onPresetSelected: (MiniPlayerPreset) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onResetDefault: () -> Unit,
    positionFlow: StateFlow<PlaybackPositionState>? = null,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        SubPageTopBar(
            title = stringResource(R.string.mini_player_custom_title),
            subtitle = stringResource(R.string.mini_player_custom_subtitle),
            onBack = onBack,
            trailing = {
                IconButton(
                    onClick = onResetDefault,
                    modifier = Modifier.testTag("mini_player_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = stringResource(R.string.reset_to_default),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        )

        // Sticky Live Preview Section at the top of the screen
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .liquidGlassSurface(shape = RoundedCornerShape(22.dp), elevated = true)
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.live_preview_label).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = config.preset.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            ConfigurableMiniPlayer(
                track = previewTrack,
                playback = playback,
                settings = audioSettings,
                config = config,
                imageLoader = imageLoader,
                positionFlow = positionFlow,
                onTogglePlayPause = onTogglePlayPause,
                onSkipNext = onSkipNext,
                onSkipPrevious = onSkipPrevious,
                onExpandRequest = onTogglePlayPause,
                isPreviewMode = true
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("mini_player_settings_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Presets
            item {
                SectionGlassCard(title = "Presets (Styles A – E)") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MiniPlayerPreset.entries.forEach { preset ->
                            val selected = config.preset == preset
                            Column(
                                modifier = Modifier
                                    .width(148.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                        else MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .clickable { onPresetSelected(preset) }
                                    .padding(12.dp)
                                    .testTag("mini_preset_${preset.name}")
                            ) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = preset.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Layout Section
            item {
                SectionGlassCard(title = "1. Layout & Sizing") {
                    EnumChipsRow(
                        label = "Layout Style",
                        options = MiniPlayerLayoutMode.entries,
                        selected = config.layoutMode,
                        labelOf = { it.label },
                        onSelect = { onConfigChange(config.copy(layoutMode = it)) }
                    )
                    LabeledSlider(
                        label = "Mini Player Height",
                        valueText = "${config.heightDp} dp",
                        value = config.heightDp.toFloat(),
                        range = 56f..110f,
                        onValueChange = { onConfigChange(config.copy(heightDp = it.roundToInt())) }
                    )
                    LabeledSlider(
                        label = "Width",
                        valueText = "${(config.widthFraction * 100).roundToInt()}%",
                        value = config.widthFraction,
                        range = 0.82f..1.0f,
                        onValueChange = { onConfigChange(config.copy(widthFraction = it)) }
                    )
                    LabeledSlider(
                        label = "Bottom Dock Spacing",
                        valueText = "${config.bottomSpacingDp} dp",
                        value = config.bottomSpacingDp.toFloat(),
                        range = 0f..18f,
                        onValueChange = { onConfigChange(config.copy(bottomSpacingDp = it.roundToInt())) }
                    )
                }
            }

            // Album Artwork Section
            item {
                SectionGlassCard(title = "2. Album Artwork") {
                    LabeledSwitch(
                        label = "Show Album Artwork",
                        checked = config.showArtwork,
                        onCheckedChange = { onConfigChange(config.copy(showArtwork = it)) }
                    )
                    if (config.showArtwork) {
                        EnumChipsRow(
                            label = "Artwork Position",
                            options = MiniArtworkPosition.entries,
                            selected = config.artworkPosition,
                            labelOf = { it.label },
                            onSelect = { onConfigChange(config.copy(artworkPosition = it)) }
                        )
                        EnumChipsRow(
                            label = "Artwork Animation",
                            options = MiniArtworkAnimation.entries,
                            selected = config.artworkAnimation,
                            labelOf = { it.label },
                            onSelect = { onConfigChange(config.copy(artworkAnimation = it)) }
                        )
                        LabeledSlider(
                            label = "Artwork Size",
                            valueText = "${config.artworkSizeDp} dp",
                            value = config.artworkSizeDp.toFloat(),
                            range = 34f..70f,
                            onValueChange = { onConfigChange(config.copy(artworkSizeDp = it.roundToInt())) }
                        )
                        LabeledSlider(
                            label = "Artwork Corner Radius",
                            valueText = "${config.artworkCornerRadiusDp} dp",
                            value = config.artworkCornerRadiusDp.toFloat(),
                            range = 0f..35f,
                            onValueChange = { onConfigChange(config.copy(artworkCornerRadiusDp = it.roundToInt())) }
                        )
                    }
                }
            }

            // Text Section
            item {
                SectionGlassCard(title = "3. Text & Typography") {
                    LabeledSwitch(
                        label = "Show Track Title",
                        checked = config.showTitle,
                        onCheckedChange = { onConfigChange(config.copy(showTitle = it)) }
                    )
                    LabeledSwitch(
                        label = "Show Artist Subtitle",
                        checked = config.showArtist,
                        onCheckedChange = { onConfigChange(config.copy(showArtist = it)) }
                    )
                    EnumChipsRow(
                        label = "Text Alignment",
                        options = MiniTextAlignment.entries,
                        selected = config.textAlignment,
                        labelOf = { it.label },
                        onSelect = { onConfigChange(config.copy(textAlignment = it)) }
                    )
                    LabeledSlider(
                        label = "Title Size",
                        valueText = "${config.titleFontSizeSp} sp",
                        value = config.titleFontSizeSp.toFloat(),
                        range = 12f..19f,
                        onValueChange = { onConfigChange(config.copy(titleFontSizeSp = it.roundToInt())) }
                    )
                }
            }

            // Playback Controls Section
            item {
                SectionGlassCard(title = "4. Playback Controls") {
                    LabeledSwitch(
                        label = "Show Play / Pause",
                        checked = config.showPlayPause,
                        onCheckedChange = { onConfigChange(config.copy(showPlayPause = it)) }
                    )
                    LabeledSwitch(
                        label = "Show Previous Track",
                        checked = config.showPrevious,
                        onCheckedChange = { onConfigChange(config.copy(showPrevious = it)) }
                    )
                    LabeledSwitch(
                        label = "Show Next Track",
                        checked = config.showNext,
                        onCheckedChange = { onConfigChange(config.copy(showNext = it)) }
                    )
                    EnumChipsRow(
                        label = "Progress Bar Style",
                        options = MiniProgressStyle.entries,
                        selected = config.progressStyle,
                        labelOf = { it.label },
                        onSelect = {
                            onConfigChange(
                                config.copy(
                                    progressStyle = it,
                                    showProgressBar = it != MiniProgressStyle.NONE
                                )
                            )
                        }
                    )
                    LabeledSlider(
                        label = "Control Icon Size",
                        valueText = "${config.controlIconSizeDp} dp",
                        value = config.controlIconSizeDp.toFloat(),
                        range = 18f..30f,
                        onValueChange = { onConfigChange(config.copy(controlIconSizeDp = it.roundToInt())) }
                    )
                }
            }

            // Appearance & Animation Section
            item {
                SectionGlassCard(title = "5. Appearance & Animations") {
                    EnumChipsRow(
                        label = "Surface Theme",
                        options = MiniPlayerTheme.entries,
                        selected = config.backgroundTheme,
                        labelOf = { it.label },
                        onSelect = { onConfigChange(config.copy(backgroundTheme = it)) }
                    )
                    LabeledSlider(
                        label = "Background Opacity",
                        valueText = "${(config.backgroundAlpha * 100).roundToInt()}%",
                        value = config.backgroundAlpha,
                        range = 0.40f..0.98f,
                        onValueChange = { onConfigChange(config.copy(backgroundAlpha = it)) }
                    )
                    LabeledSlider(
                        label = "Corner Radius",
                        valueText = "${config.cornerRadiusDp} dp",
                        value = config.cornerRadiusDp.toFloat(),
                        range = 8f..36f,
                        onValueChange = { onConfigChange(config.copy(cornerRadiusDp = it.roundToInt())) }
                    )
                    LabeledSwitch(
                        label = "Glass Highlight Effect",
                        checked = config.glassEffect,
                        onCheckedChange = { onConfigChange(config.copy(glassEffect = it)) }
                    )
                    LabeledSwitch(
                        label = "Gradient Surface",
                        checked = config.gradientBackground,
                        onCheckedChange = { onConfigChange(config.copy(gradientBackground = it)) }
                    )
                    LabeledSwitch(
                        label = "Border Outline",
                        checked = config.borderEnabled,
                        onCheckedChange = { onConfigChange(config.copy(borderEnabled = it)) }
                    )
                    EnumChipsRow(
                        label = "Entry Animation",
                        options = MiniEntryAnimation.entries,
                        selected = config.entryAnimation,
                        labelOf = { it.label },
                        onSelect = { onConfigChange(config.copy(entryAnimation = it)) }
                    )
                    EnumChipsRow(
                        label = "Button Feedback",
                        options = MiniButtonAnimation.entries,
                        selected = config.buttonAnimation,
                        labelOf = { it.label },
                        onSelect = { onConfigChange(config.copy(buttonAnimation = it)) }
                    )
                }
            }
        }
    }
}

@Composable
fun SectionGlassCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(shape = RoundedCornerShape(22.dp), elevated = true)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        content()
    }
}

@Composable
fun LabeledSwitch(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

@Composable
fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range
        )
    }
}

@Composable
fun <T> EnumChipsRow(
    label: String,
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { opt ->
                FilterChip(
                    selected = opt == selected,
                    onClick = { onSelect(opt) },
                    label = { Text(labelOf(opt)) }
                )
            }
        }
    }
}
