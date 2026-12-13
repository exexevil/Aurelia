package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.NavAnimationStyle
import com.example.model.NavBackgroundStyle
import com.example.model.NavConfig
import com.example.model.NavDestination
import com.example.model.NavIconStyle
import com.example.model.NavIconVariant
import com.example.model.NavIndicatorStyle
import com.example.model.NavItemConfig
import com.example.model.NavLabelMode
import com.example.ui.components.AureliaNavBar
import com.example.ui.components.liquidGlassSurface
import com.example.ui.components.resolveNavIcon
import kotlin.math.roundToInt

@Composable
fun NavigationSettingsScreen(
    savedConfig: NavConfig,
    onBack: () -> Unit,
    onApplyConfig: (NavConfig) -> Unit,
    onResetDefault: () -> Unit,
) {
    var draft by remember(savedConfig) { mutableStateOf(savedConfig.sanitized()) }
    var previewSelected by remember(draft) {
        mutableStateOf(draft.visibleItems.firstOrNull()?.destination ?: NavDestination.SONGS)
    }
    var editingItem by remember { mutableStateOf<NavItemConfig?>(null) }

    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragAccumulatedY by remember { mutableFloatStateOf(0f) }

    Column(modifier = Modifier.fillMaxSize()) {
        SubPageTopBar(
            title = stringResource(R.string.nav_custom_title),
            subtitle = stringResource(R.string.nav_custom_subtitle),
            onBack = onBack,
            trailing = {
                IconButton(
                    onClick = {
                        draft = NavConfig()
                        onResetDefault()
                    },
                    modifier = Modifier.testTag("nav_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = stringResource(R.string.reset_to_default),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        )

        // Sticky Live Preview Section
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
                    text = "${draft.visibleItems.size} tabs • ${draft.iconStyle.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            AureliaNavBar(
                navConfig = draft,
                selectedDestination = previewSelected,
                onDestinationSelected = { previewSelected = it },
                isPreviewMode = true
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("nav_settings_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    text = "Destinations (Long-press drag or arrows to reorder)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }

            itemsIndexed(
                items = draft.items,
                key = { _, item -> item.destination.name }
            ) { index, item ->
                val isDragging = draggingIndex == index
                val icon = resolveNavIcon(item, draft.iconStyle, selected = true)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            if (isDragging) {
                                scaleX = 1.02f
                                scaleY = 1.02f
                                alpha = 0.92f
                            }
                        }
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(18.dp),
                            elevated = isDragging || item.visible
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("nav_editor_item_${item.destination.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.DragHandle,
                        contentDescription = "Drag to reorder",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(28.dp)
                            .pointerInput(draft.items.size) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        draggingIndex = index
                                        dragAccumulatedY = 0f
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragAccumulatedY += dragAmount.y
                                        val rowHeightPx = 140f
                                        val steps = (dragAccumulatedY / rowHeightPx).toInt()
                                        if (steps != 0 && draggingIndex in draft.items.indices) {
                                            val targetIdx = (draggingIndex + steps).coerceIn(0, draft.items.lastIndex)
                                            if (targetIdx != draggingIndex) {
                                                val mutable = draft.items.toMutableList()
                                                val moved = mutable.removeAt(draggingIndex)
                                                mutable.add(targetIdx, moved)
                                                draft = draft.copy(items = mutable).sanitized()
                                                draggingIndex = targetIdx
                                                dragAccumulatedY = 0f
                                            }
                                        }
                                    },
                                    onDragEnd = {
                                        draggingIndex = -1
                                        dragAccumulatedY = 0f
                                    },
                                    onDragCancel = {
                                        draggingIndex = -1
                                        dragAccumulatedY = 0f
                                    }
                                )
                            }
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (item.visible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.resolvedLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (item.destination.isEssential) {
                            Text(
                                text = "Essential • Always visible",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Text(
                                text = if (item.visible) "Shown in bar" else "Hidden",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            if (index > 0) {
                                val mutable = draft.items.toMutableList()
                                val moved = mutable.removeAt(index)
                                mutable.add(index - 1, moved)
                                draft = draft.copy(items = mutable).sanitized()
                            }
                        },
                        enabled = index > 0
                    ) {
                        Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                    }

                    IconButton(
                        onClick = {
                            if (index < draft.items.lastIndex) {
                                val mutable = draft.items.toMutableList()
                                val moved = mutable.removeAt(index)
                                mutable.add(index + 1, moved)
                                draft = draft.copy(items = mutable).sanitized()
                            }
                        },
                        enabled = index < draft.items.lastIndex
                    ) {
                        Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                    }

                    IconButton(onClick = { editingItem = item }) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Edit icon & label",
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }

                    if (item.destination.isEssential) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = "Locked visible",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(horizontal = 10.dp)
                                .size(20.dp)
                        )
                    } else {
                        Switch(
                            checked = item.visible,
                            onCheckedChange = { checked ->
                                val updated = draft.items.map {
                                    if (it.destination == item.destination) it.copy(visible = checked) else it
                                }
                                draft = draft.copy(items = updated).sanitized()
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
            }

            item {
                SectionGlassCard(title = "Icon Style & Labels") {
                    EnumChipsRow(
                        label = "Icon Pack",
                        options = NavIconStyle.entries,
                        selected = draft.iconStyle,
                        labelOf = { it.label },
                        onSelect = { draft = draft.copy(iconStyle = it) }
                    )
                    EnumChipsRow(
                        label = "Label Display Mode",
                        options = NavLabelMode.entries,
                        selected = draft.labelMode,
                        labelOf = { it.label },
                        onSelect = { draft = draft.copy(labelMode = it) }
                    )
                }
            }

            item {
                SectionGlassCard(title = "Navigation Appearance & Spacing") {
                    EnumChipsRow(
                        label = "Background Style",
                        options = NavBackgroundStyle.entries,
                        selected = draft.backgroundStyle,
                        labelOf = { it.label },
                        onSelect = { draft = draft.copy(backgroundStyle = it) }
                    )
                    EnumChipsRow(
                        label = "Active Indicator",
                        options = NavIndicatorStyle.entries,
                        selected = draft.indicatorStyle,
                        labelOf = { it.label },
                        onSelect = { draft = draft.copy(indicatorStyle = it) }
                    )
                    EnumChipsRow(
                        label = "Transition Feel",
                        options = NavAnimationStyle.entries,
                        selected = draft.animationStyle,
                        labelOf = { it.label },
                        onSelect = { draft = draft.copy(animationStyle = it) }
                    )
                    LabeledSlider(
                        label = "Icon Size",
                        valueText = "${draft.iconSizeDp} dp",
                        value = draft.iconSizeDp.toFloat(),
                        range = 18f..28f,
                        onValueChange = { draft = draft.copy(iconSizeDp = it.roundToInt()) }
                    )
                    LabeledSlider(
                        label = "Label Size",
                        valueText = "${draft.labelSizeSp} sp",
                        value = draft.labelSizeSp.toFloat(),
                        range = 9f..13f,
                        onValueChange = { draft = draft.copy(labelSizeSp = it.roundToInt()) }
                    )
                    LabeledSlider(
                        label = "Bar Height",
                        valueText = "${draft.barHeightDp} dp",
                        value = draft.barHeightDp.toFloat(),
                        range = 56f..78f,
                        onValueChange = { draft = draft.copy(barHeightDp = it.roundToInt()) }
                    )
                }
            }
        }

        // Apply / Reset Bottom Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = {
                    draft = NavConfig()
                    onResetDefault()
                },
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Text(stringResource(R.string.reset_to_default))
            }

            Button(
                onClick = { onApplyConfig(draft) },
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("nav_apply_changes_button")
            ) {
                Text(stringResource(R.string.apply_changes))
            }
        }
    }

    editingItem?.let { item ->
        EditNavItemDialog(
            item = item,
            onConfirm = { newLabel, newVariant ->
                val updated = draft.items.map {
                    if (it.destination == item.destination) {
                        it.copy(customLabel = newLabel, iconVariant = newVariant)
                    } else it
                }
                draft = draft.copy(items = updated).sanitized()
                editingItem = null
            },
            onDismiss = { editingItem = null }
        )
    }
}

@Composable
private fun EditNavItemDialog(
    item: NavItemConfig,
    onConfirm: (String, NavIconVariant) -> Unit,
    onDismiss: () -> Unit,
) {
    var label by remember(item) { mutableStateOf(item.customLabel) }
    var variant by remember(item) { mutableStateOf(item.iconVariant) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Customize ${item.destination.defaultLabel}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Custom Label (blank = default)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Select Icon", style = MaterialTheme.typography.labelLarge)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    NavIconVariant.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { v ->
                                FilterChip(
                                    selected = variant == v,
                                    onClick = { variant = v },
                                    label = { Text(v.label) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(label, variant) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
