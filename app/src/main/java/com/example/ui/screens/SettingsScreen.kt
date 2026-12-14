package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.MusicVideo
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import com.example.BuildConfig
import com.example.R
import com.example.model.AppIconCatalog
import com.example.model.SeekbarStyle
import com.example.ui.MusicUiState
import com.example.ui.MusicViewModel
import com.example.ui.SettingsSubPage
import com.example.ui.components.PitchEngineBottomSheet
import com.example.ui.components.PlaybackSpeedBottomSheet
import com.example.ui.components.liquidGlassSurface

@Composable
fun SettingsRouter(
    uiState: MusicUiState,
    viewModel: MusicViewModel,
    imageLoader: ImageLoader,
    bottomContentPadding: Dp,
    onOpenSystemSettings: () -> Unit,
    onPickSafFolder: () -> Unit,
    rootListState: LazyListState = rememberLazyListState(),
) {
    if (uiState.settingsSubPage != SettingsSubPage.ROOT) {
        BackHandler { viewModel.navigateBackInSettings() }
    }

    AnimatedContent(
        targetState = uiState.settingsSubPage,
        transitionSpec = {
            if (targetState != SettingsSubPage.ROOT) {
                (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                    (slideOutHorizontally { -it / 4 } + fadeOut())
            } else {
                (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                    (slideOutHorizontally { it / 4 } + fadeOut())
            }
        },
        label = "settings_subpage_router"
    ) { subPage ->
        when (subPage) {
            SettingsSubPage.ROOT -> SettingsRootScreen(
                uiState = uiState,
                viewModel = viewModel,
                bottomContentPadding = bottomContentPadding,
                listState = rootListState,
                onOpenSystemSettings = onOpenSystemSettings
            )

            SettingsSubPage.MANAGE_FOLDERS -> ManageFoldersScreen(
                folders = uiState.managedFolders,
                isScanning = uiState.isScanning,
                onBack = { viewModel.navigateBackInSettings() },
                onAddFolder = onPickSafFolder,
                onToggleFolder = viewModel::setManagedFolderEnabled,
                onEnableAll = { viewModel.setAllManagedFoldersEnabled(true) },
                onDisableAll = { viewModel.setAllManagedFoldersEnabled(false) },
                onRescanFolder = viewModel::rescanManagedFolder,
                onRemoveFolder = viewModel::removeManagedFolder,
                onRefreshStatuses = viewModel::refreshFolderPermissions,
            )

            SettingsSubPage.HIDDEN_SONGS -> HiddenSongsScreen(
                hiddenTracks = uiState.hiddenTracks,
                imageLoader = imageLoader,
                onBack = { viewModel.navigateBackInSettings() },
                onUnhideTrack = viewModel::unhideTrack,
                onUnhideAll = viewModel::unhideAllTracks,
            )

            SettingsSubPage.EQUALIZER -> EqualizerScreen(
                equalizer = uiState.equalizer,
                capabilities = uiState.eqCapabilities,
                onBack = { viewModel.navigateBackInSettings() },
                onToggleEnabled = viewModel::setEqualizerEnabled,
                onSelectBuiltInPreset = viewModel::selectBuiltInEqPreset,
                onSelectCustomPreset = viewModel::selectCustomEqPreset,
                onBandLevelChange = viewModel::setEqBandLevel,
                onSaveCustomPreset = viewModel::saveCustomEqPreset,
                onDeleteCustomPreset = viewModel::deleteCustomEqPreset,
                onBassBoostChange = viewModel::setBassBoostStrength,
                onVirtualizerChange = viewModel::setVirtualizerStrength,
                onPreampChange = viewModel::setPreampGainDb,
                onBalanceChange = viewModel::setStereoBalance,
                onResetAll = viewModel::resetEqualizerAndEffects,
            )

            SettingsSubPage.MINI_PLAYER -> MiniPlayerSettingsScreen(
                config = uiState.miniPlayerConfig,
                previewTrack = uiState.currentTrack ?: uiState.allTracks.firstOrNull(),
                playback = uiState.playback,
                audioSettings = uiState.settings,
                imageLoader = imageLoader,
                positionFlow = viewModel.playbackPosition,
                onBack = { viewModel.navigateBackInSettings() },
                onConfigChange = viewModel::updateMiniPlayerConfig,
                onPresetSelected = viewModel::applyMiniPlayerPreset,
                onTogglePlayPause = viewModel::togglePlayPause,
                onSkipNext = viewModel::skipToNext,
                onSkipPrevious = viewModel::skipToPrevious,
                onResetDefault = viewModel::resetMiniPlayerConfig,
            )

            SettingsSubPage.NAVIGATION -> NavigationSettingsScreen(
                savedConfig = uiState.navConfig,
                onBack = { viewModel.navigateBackInSettings() },
                onApplyConfig = viewModel::saveNavConfig,
                onResetDefault = viewModel::resetNavConfig,
            )

            SettingsSubPage.APP_ICON -> AppIconScreen(
                iconConfig = uiState.appIconConfig,
                appIconManager = viewModel.appIconManager,
                onBack = { viewModel.navigateBackInSettings() },
                onSelectBuiltInIcon = viewModel::applyBuiltInAppIcon,
                onDecodeGalleryBitmap = viewModel::decodeGalleryBitmap,
                onApplyCustomCroppedIcon = viewModel::applyCustomCroppedIcon,
                onPinCustomShortcut = viewModel::pinCustomShortcutOnly,
                onRestoreOriginal = viewModel::restoreOriginalAppIcon,
            )
        }
    }
}

@Composable
private fun SettingsRootScreen(
    uiState: MusicUiState,
    viewModel: MusicViewModel,
    bottomContentPadding: Dp,
    listState: LazyListState,
    onOpenSystemSettings: () -> Unit,
) {
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showPitchSheet by remember { mutableStateOf(false) }

    val activeIconLabel = if (uiState.appIconConfig.activeIconKey == AppIconCatalog.CUSTOM_KEY) {
        "Custom Gallery Icon"
    } else {
        AppIconCatalog.findByKey(uiState.appIconConfig.activeIconKey).title
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_root_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.settings_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Category 1: Playback Settings
        item {
            SettingsCategoryCard(title = stringResource(R.string.settings_cat_playback)) {
                SettingsNavRow(
                    icon = Icons.Filled.Equalizer,
                    title = stringResource(R.string.eq_title),
                    subtitle = if (uiState.equalizer.enabled) {
                        "Active • Preset: ${uiState.equalizer.activePresetId.replace('_', ' ').replaceFirstChar { it.uppercase() }}"
                    } else {
                        "Multiband EQ, Bass Boost, Virtualizer & Balance"
                    },
                    onClick = { viewModel.openSettingsSubPage(SettingsSubPage.EQUALIZER) },
                    testTag = "settings_open_equalizer"
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Filled.Speed,
                    title = stringResource(R.string.menu_playback_speed),
                    subtitle = "Current: ${"%.2fx".format(uiState.settings.speed)}",
                    onClick = { showSpeedSheet = true },
                    testTag = "settings_open_speed"
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Filled.GraphicEq,
                    title = stringResource(R.string.menu_pitch_engine),
                    subtitle = "Pitch ${"%.1f".format(uiState.settings.pitchSemitones)} st • ${if (uiState.settings.preservePitch) "Independent" else "Linked"}",
                    onClick = { showPitchSheet = true },
                    testTag = "settings_open_pitch"
                )
                SettingsDivider()
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(
                        text = "Seekbar Style",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SeekbarStyle.entries.forEach { style ->
                            FilterChip(
                                selected = uiState.settings.seekbarStyle == style,
                                onClick = { viewModel.setSeekbarStyle(style) },
                                label = { Text(style.displayName) }
                            )
                        }
                    }
                }
                SettingsDivider()
                SettingsToggleRow(
                    icon = Icons.Filled.BrightnessHigh,
                    title = "Keep Screen On",
                    subtitle = "Prevent display sleep while listening",
                    checked = uiState.settings.keepScreenOn,
                    onCheckedChange = viewModel::setKeepScreenOn
                )
            }
        }

        // Category 2: Music Library Management
        item {
            val enabledFolders = remember(uiState.managedFolders) {
                uiState.managedFolders.count { it.isEnabled }
            }
            SettingsCategoryCard(title = stringResource(R.string.settings_cat_library_management)) {
                SettingsNavRow(
                    icon = Icons.Filled.FolderOpen,
                    title = stringResource(R.string.manage_folders_title),
                    subtitle = if (uiState.managedFolders.isEmpty()) {
                        stringResource(R.string.manage_folders_subtitle)
                    } else {
                        "$enabledFolders of ${uiState.managedFolders.size} folders ON • ${uiState.allTracks.size} tracks visible"
                    },
                    onClick = { viewModel.openSettingsSubPage(SettingsSubPage.MANAGE_FOLDERS) },
                    testTag = "settings_open_manage_folders"
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Filled.VisibilityOff,
                    title = stringResource(R.string.hidden_songs_title),
                    subtitle = if (uiState.hiddenTracks.isEmpty()) {
                        "No individually hidden songs"
                    } else {
                        "${uiState.hiddenTracks.size} hidden tracks • Tap to unhide"
                    },
                    onClick = { viewModel.openSettingsSubPage(SettingsSubPage.HIDDEN_SONGS) },
                    testTag = "settings_open_hidden_songs"
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Filled.Refresh,
                    title = "Rescan Local Audio Library",
                    subtitle = "${uiState.allTracks.size} active tracks • Folder toggles preserved",
                    onClick = viewModel::refreshLibraryManual,
                    testTag = "settings_rescan_library"
                )
            }
        }

        // Category 3: Mini Player
        item {
            SettingsCategoryCard(title = stringResource(R.string.settings_cat_mini_player)) {
                SettingsNavRow(
                    icon = Icons.Filled.MusicVideo,
                    title = stringResource(R.string.mini_player_custom_title),
                    subtitle = "${uiState.miniPlayerConfig.preset.label} • Live Preview",
                    onClick = { viewModel.openSettingsSubPage(SettingsSubPage.MINI_PLAYER) },
                    testTag = "settings_open_mini_player"
                )
            }
        }

        // Category 4: Appearance & Personalization
        item {
            SettingsCategoryCard(title = stringResource(R.string.settings_cat_appearance)) {
                SettingsNavRow(
                    icon = Icons.Filled.Apps,
                    title = stringResource(R.string.app_icon_title),
                    subtitle = "Active: $activeIconLabel (16 AI icons + custom crop)",
                    onClick = { viewModel.openSettingsSubPage(SettingsSubPage.APP_ICON) },
                    testTag = "settings_open_app_icon"
                )
                SettingsDivider()
                SettingsNavRow(
                    icon = Icons.Filled.Layers,
                    title = stringResource(R.string.nav_custom_title),
                    subtitle = "${uiState.navConfig.visibleItems.size} active tabs • ${uiState.navConfig.iconStyle.label} icons",
                    onClick = { viewModel.openSettingsSubPage(SettingsSubPage.NAVIGATION) },
                    testTag = "settings_open_navigation"
                )
            }
        }

        // Category 5: General Settings
        item {
            SettingsCategoryCard(title = stringResource(R.string.settings_cat_general)) {
                SettingsNavRow(
                    icon = Icons.Filled.Security,
                    title = "Permissions & System Info",
                    subtitle = if (uiState.hasPermission) "Audio permission granted" else "Tap to grant storage access",
                    onClick = onOpenSystemSettings
                )
                SettingsDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Aurelia Music Player",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) • Offline Media3 Engine",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    if (showSpeedSheet) {
        PlaybackSpeedBottomSheet(
            settings = uiState.settings,
            onSpeedChange = viewModel::setSpeed,
            onResetSpeed = viewModel::resetSpeed,
            onDismiss = { showSpeedSheet = false }
        )
    }

    if (showPitchSheet) {
        PitchEngineBottomSheet(
            settings = uiState.settings,
            onPitchSemitonesChange = viewModel::setPitchSemitones,
            onPreservePitchChange = viewModel::setPreservePitch,
            onResetPitch = viewModel::resetPitch,
            onDismiss = { showPitchSheet = false }
        )
    }
}

@Composable
fun SubPageTopBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("subpage_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.cd_back),
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        trailing?.invoke()
    }
}

@Composable
private fun SettingsCategoryCard(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .liquidGlassSurface(shape = RoundedCornerShape(24.dp), elevated = true)
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .let { if (testTag != null) it.testTag(testTag) else it },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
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
private fun SettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    )
}
