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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BuiltInEqPresets
import com.example.model.CustomEqPreset
import com.example.model.EqualizerSettings
import com.example.model.HardwareEqCapabilities
import com.example.ui.components.liquidGlassSurface
import kotlin.math.abs

@Composable
fun EqualizerScreen(
    equalizer: EqualizerSettings,
    capabilities: HardwareEqCapabilities,
    onBack: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectBuiltInPreset: (String) -> Unit,
    onSelectCustomPreset: (CustomEqPreset) -> Unit,
    onBandLevelChange: (Int, Int) -> Unit,
    onSaveCustomPreset: (String, String?) -> Unit,
    onDeleteCustomPreset: (String) -> Unit,
    onBassBoostChange: (Int) -> Unit,
    onVirtualizerChange: (Int) -> Unit,
    onPreampChange: (Float) -> Unit,
    onBalanceChange: (Float) -> Unit,
    onResetAll: () -> Unit,
) {
    var showSaveDialog by remember { mutableStateOf(false) }
    var editingPreset by remember { mutableStateOf<CustomEqPreset?>(null) }

    val normalizedBands = remember(equalizer.bandLevelsMb, capabilities.bandCount) {
        BuiltInEqPresets.normalizeBandCount(equalizer.bandLevelsMb, capabilities.bandCount)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SubPageTopBar(
            title = stringResource(R.string.eq_title),
            subtitle = if (capabilities.isBoundToAudioSession) {
                "Hardware AudioSession #${capabilities.audioSessionId} • ${capabilities.bandCount} bands"
            } else {
                "Ready • Play any track to engage hardware DSP"
            },
            onBack = onBack,
            trailing = {
                IconButton(
                    onClick = onResetAll,
                    modifier = Modifier.testTag("eq_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = stringResource(R.string.eq_reset_effects),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("equalizer_screen"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Enable / Disable Toggle Card
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(22.dp),
                            elevated = equalizer.enabled,
                            accentTint = if (equalizer.enabled) MaterialTheme.colorScheme.primary else null
                        )
                        .clickable { onToggleEnabled(!equalizer.enabled) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.eq_enable_label),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (equalizer.enabled) "Active across songs & queue" else "Bypassed (flat natural output)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = equalizer.enabled,
                        onCheckedChange = onToggleEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("eq_enable_switch")
                    )
                }
            }

            // Built-in & Custom Presets
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(shape = RoundedCornerShape(24.dp), elevated = true)
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.eq_presets_label),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f))
                                .clickable {
                                    editingPreset = null
                                    showSaveDialog = true
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("eq_save_custom_preset_button"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Save Preset",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BuiltInEqPresets.all.forEach { preset ->
                            val selected = equalizer.activePresetId == preset.id
                            EqPresetChip(
                                label = preset.displayName,
                                selected = selected,
                                onClick = { onSelectBuiltInPreset(preset.id) },
                                modifier = Modifier.testTag("eq_preset_${preset.id}")
                            )
                        }
                    }

                    if (equalizer.customPresets.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Custom Presets",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            equalizer.customPresets.forEach { custom ->
                                val selected = equalizer.activePresetId == custom.id
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                            else MaterialTheme.colorScheme.surface.copy(alpha = 0.45f)
                                        )
                                        .clickable { onSelectCustomPreset(custom) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = custom.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = {
                                        editingPreset = custom
                                        showSaveDialog = true
                                    }) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = "Edit preset",
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onDeleteCustomPreset(custom.id) }) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "Delete preset",
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Multi-Band Equalizer Sliders
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(shape = RoundedCornerShape(24.dp), elevated = true)
                        .padding(16.dp)
                ) {
                    Text(
                        text = stringResource(R.string.eq_bands_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    val minMb = capabilities.minBandLevelMb.toFloat()
                    val maxMb = capabilities.maxBandLevelMb.toFloat().coerceAtLeast(minMb + 100f)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (bandIdx in 0 until capabilities.bandCount) {
                            val mb = normalizedBands.getOrElse(bandIdx) { 0 }
                            val db = mb / 100f
                            val freqLabel = capabilities.formatFreqLabel(bandIdx)
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "${if (db > 0.05f) "+" else ""}${"%.1f".format(db)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    VerticalSlider(
                                        value = mb.toFloat(),
                                        onValueChange = { onBandLevelChange(bandIdx, it.toInt()) },
                                        valueRange = minMb..maxMb,
                                        enabled = true,
                                        modifier = Modifier.testTag("eq_band_slider_$bandIdx")
                                    )
                                }
                                Text(
                                    text = freqLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Spatial & Output Effects
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(shape = RoundedCornerShape(24.dp), elevated = true)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.eq_effects_label),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    EffectSliderRow(
                        label = stringResource(R.string.eq_bass_boost),
                        valueText = "${(equalizer.bassBoostStrength / 10)}%",
                        value = equalizer.bassBoostStrength.toFloat(),
                        valueRange = 0f..1000f,
                        supported = capabilities.bassBoostSupported,
                        onValueChange = { onBassBoostChange(it.toInt()) },
                        testTag = "eq_bass_boost_slider"
                    )

                    EffectSliderRow(
                        label = stringResource(R.string.eq_virtualizer),
                        valueText = "${(equalizer.virtualizerStrength / 10)}%",
                        value = equalizer.virtualizerStrength.toFloat(),
                        valueRange = 0f..1000f,
                        supported = capabilities.virtualizerSupported,
                        onValueChange = { onVirtualizerChange(it.toInt()) },
                        testTag = "eq_virtualizer_slider"
                    )

                    val preampSign = if (equalizer.preampGainDb > 0.05f) "+" else ""
                    EffectSliderRow(
                        label = stringResource(R.string.eq_preamp),
                        valueText = "${preampSign}${"%.1f".format(equalizer.preampGainDb)} dB",
                        value = equalizer.preampGainDb,
                        valueRange = -12f..12f,
                        supported = capabilities.loudnessSupported,
                        onValueChange = onPreampChange,
                        testTag = "eq_preamp_slider"
                    )

                    val balanceText = when {
                        abs(equalizer.balance) < 0.03f -> "Center"
                        equalizer.balance < 0f -> "Left ${(-equalizer.balance * 100).toInt()}%"
                        else -> "Right ${(equalizer.balance * 100).toInt()}%"
                    }
                    EffectSliderRow(
                        label = stringResource(R.string.eq_balance),
                        valueText = balanceText,
                        value = equalizer.balance,
                        valueRange = -1f..1f,
                        supported = true,
                        onValueChange = onBalanceChange,
                        testTag = "eq_balance_slider"
                    )

                    OutlinedButton(
                        onClick = onResetAll,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text(stringResource(R.string.eq_reset_effects))
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        SaveEqPresetDialog(
            initialName = editingPreset?.name.orEmpty(),
            isEditing = editingPreset != null,
            onConfirm = { name ->
                onSaveCustomPreset(name, editingPreset?.id)
                showSaveDialog = false
                editingPreset = null
            },
            onDismiss = {
                showSaveDialog = false
                editingPreset = null
            }
        )
    }
}

@Composable
private fun EqPresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                else MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
            )
            .border(
                width = 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun VerticalSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        enabled = enabled,
        colors = SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.primary,
            activeTrackColor = MaterialTheme.colorScheme.primary,
            inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
        ),
        modifier = modifier
            .graphicsLayer {
                rotationZ = 270f
                transformOrigin = TransformOrigin(0f, 0f)
            }
            .layout { measurable, constraints ->
                val placeable = measurable.measure(
                    Constraints(
                        minWidth = constraints.minHeight,
                        maxWidth = constraints.maxHeight,
                        minHeight = constraints.minWidth,
                        maxHeight = constraints.maxHeight,
                    )
                )
                layout(placeable.height, placeable.width) {
                    placeable.place(-placeable.width, 0)
                }
            }
    )
}

@Composable
private fun EffectSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    supported: Boolean,
    onValueChange: (Float) -> Unit,
    testTag: String,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (supported) label else "$label (Device N/A)",
                style = MaterialTheme.typography.titleSmall,
                color = if (supported) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = supported,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
    }
}

@Composable
private fun SaveEqPresetDialog(
    initialName: String,
    isEditing: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (isEditing) "Rename EQ Preset" else stringResource(R.string.eq_save_preset))
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text("Preset name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onConfirm(name) },
                enabled = name.isNotBlank()
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
