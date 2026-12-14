package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOff
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.FolderVisibilityEngine
import com.example.model.FolderSourceType
import com.example.model.ManagedFolder
import com.example.ui.components.liquidGlassSurface
import java.text.DateFormat
import java.util.Date

@Composable
fun ManageFoldersScreen(
    folders: List<ManagedFolder>,
    isScanning: Boolean,
    onBack: () -> Unit,
    onAddFolder: () -> Unit,
    onToggleFolder: (String, Boolean) -> Unit,
    onEnableAll: () -> Unit,
    onDisableAll: () -> Unit,
    onRescanFolder: (String) -> Unit,
    onRemoveFolder: (String, String) -> Unit,
    onRefreshStatuses: () -> Unit,
) {
    var globalMenuExpanded by remember { mutableStateOf(false) }
    var infoFolder by remember { mutableStateOf<ManagedFolder?>(null) }

    val enabledCount = remember(folders) { folders.count { it.isEnabled } }

    Column(modifier = Modifier.fillMaxSize()) {
        SubPageTopBar(
            title = stringResource(R.string.manage_folders_title),
            subtitle = if (folders.isEmpty()) {
                stringResource(R.string.manage_folders_subtitle)
            } else {
                "$enabledCount of ${folders.size} folders visible in library"
            },
            onBack = onBack,
            trailing = {
                Box {
                    IconButton(
                        onClick = { globalMenuExpanded = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("folders_global_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.cd_more_playback_options),
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    DropdownMenu(
                        expanded = globalMenuExpanded,
                        onDismissRequest = { globalMenuExpanded = false },
                        modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.add_folder)) },
                            leadingIcon = {
                                Icon(Icons.Filled.CreateNewFolder, contentDescription = null)
                            },
                            onClick = {
                                globalMenuExpanded = false
                                onAddFolder()
                            },
                            modifier = Modifier.testTag("menu_add_folder")
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.enable_all_folders)) },
                            leadingIcon = {
                                Icon(Icons.Filled.Visibility, contentDescription = null)
                            },
                            onClick = {
                                globalMenuExpanded = false
                                onEnableAll()
                            },
                            enabled = folders.isNotEmpty(),
                            modifier = Modifier.testTag("menu_enable_all_folders")
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.disable_all_folders)) },
                            leadingIcon = {
                                Icon(Icons.Filled.VisibilityOff, contentDescription = null)
                            },
                            onClick = {
                                globalMenuExpanded = false
                                onDisableAll()
                            },
                            enabled = folders.isNotEmpty(),
                            modifier = Modifier.testTag("menu_disable_all_folders")
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.refresh_folder_statuses)) },
                            leadingIcon = {
                                Icon(Icons.Filled.Refresh, contentDescription = null)
                            },
                            onClick = {
                                globalMenuExpanded = false
                                onRefreshStatuses()
                            },
                            modifier = Modifier.testTag("menu_refresh_folder_statuses")
                        )
                    }
                }
            }
        )

        if (isScanning) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 2.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("manage_folders_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "header_controls") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(24.dp),
                            elevated = true,
                            accentTint = MaterialTheme.colorScheme.primary
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Control Folder Visibility",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Toggle ON to show a folder's audio in Aurelia, or OFF to hide it from your library. Turning a folder OFF never deletes or modifies files on your device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = onAddFolder,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("add_folder_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CreateNewFolder,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.add_folder),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    if (folders.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onEnableAll,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("enable_all_folders_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Visibility,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Enable All", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onDisableAll,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("disable_all_folders_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VisibilityOff,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Disable All", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            if (folders.isEmpty()) {
                item(key = "empty_folders") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassSurface(shape = RoundedCornerShape(24.dp), elevated = true)
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.empty_folders_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.empty_folders_description),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                items(
                    items = folders,
                    key = { it.folderKey },
                    contentType = { "managed_folder_row" }
                ) { folder ->
                    val parentFolder = remember(folder.folderKey, folders) {
                        FolderVisibilityEngine.findNearestRegisteredParent(folder, folders)
                    }
                    ManagedFolderRowCard(
                        folder = folder,
                        parentFolderName = parentFolder?.displayName,
                        onToggle = { enabled -> onToggleFolder(folder.folderKey, enabled) },
                        onRescan = { onRescanFolder(folder.folderKey) },
                        onViewInfo = { infoFolder = folder },
                        onRegrantAccess = onAddFolder,
                        onRemove = { onRemoveFolder(folder.folderKey, folder.displayName) }
                    )
                }
            }
        }
    }

    infoFolder?.let { folder ->
        val parent = remember(folder.folderKey, folders) {
            FolderVisibilityEngine.findNearestRegisteredParent(folder, folders)
        }
        FolderInfoDialog(
            folder = folder,
            parentFolder = parent,
            onDismiss = { infoFolder = null }
        )
    }
}

@Composable
private fun ManagedFolderRowCard(
    folder: ManagedFolder,
    parentFolderName: String?,
    onToggle: (Boolean) -> Unit,
    onRescan: () -> Unit,
    onViewInfo: () -> Unit,
    onRegrantAccess: () -> Unit,
    onRemove: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    val contentAlpha by animateFloatAsState(
        targetValue = if (folder.isEnabled && folder.hasValidPermission) 1f else 0.72f,
        animationSpec = tween(220),
        label = "folder_alpha"
    )
    val accentTint by animateColorAsState(
        targetValue = when {
            !folder.hasValidPermission -> MaterialTheme.colorScheme.error
            folder.isEnabled -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.surfaceVariant
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "folder_tint"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = RoundedCornerShape(22.dp),
                elevated = folder.isEnabled,
                accentTint = if (folder.isEnabled || !folder.hasValidPermission) accentTint else null
            )
            .clickable { onToggle(!folder.isEnabled) }
            .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
            .testTag("managed_folder_row_${folder.folderKey}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    when {
                        !folder.hasValidPermission -> MaterialTheme.colorScheme.error.copy(alpha = 0.18f)
                        folder.isEnabled -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = when {
                    !folder.hasValidPermission -> Icons.Filled.WarningAmber
                    folder.isEnabled -> Icons.Filled.Folder
                    else -> Icons.Filled.FolderOff
                },
                contentDescription = null,
                tint = when {
                    !folder.hasValidPermission -> MaterialTheme.colorScheme.error
                    folder.isEnabled -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(22.dp)
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .alpha(contentAlpha)
        ) {
            Text(
                text = folder.displayName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = folder.locationLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            val statusLine = buildString {
                if (!folder.hasValidPermission) {
                    append(stringResource(R.string.folder_access_revoked))
                } else {
                    append("${folder.trackCount} ")
                    append(if (folder.trackCount == 1) "audio file" else "audio files")
                    append(" • ")
                    append(if (folder.isEnabled) "ON" else "OFF")
                    if (parentFolderName != null) {
                        append(" • Subfolder of $parentFolderName")
                    }
                }
            }
            Text(
                text = statusLine,
                style = MaterialTheme.typography.labelSmall,
                color = when {
                    !folder.hasValidPermission -> MaterialTheme.colorScheme.error
                    folder.isEnabled -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(6.dp))

        Switch(
            checked = folder.isEnabled,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
            ),
            modifier = Modifier.testTag("folder_toggle_${folder.folderKey}")
        )

        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("folder_menu_${folder.folderKey}")
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "Folder options for ${folder.displayName}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (!folder.hasValidPermission) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.regrant_folder_access)) },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.CreateNewFolder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onRegrantAccess()
                        }
                    )
                }
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.rescan_selected_folder)) },
                    leadingIcon = {
                        Icon(Icons.Filled.Refresh, contentDescription = null)
                    },
                    onClick = {
                        menuExpanded = false
                        onRescan()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.view_folder_info)) },
                    leadingIcon = {
                        Icon(Icons.Filled.Info, contentDescription = null)
                    },
                    onClick = {
                        menuExpanded = false
                        onViewInfo()
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(R.string.remove_folder_management),
                            color = MaterialTheme.colorScheme.error
                        )
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onRemove()
                    }
                )
            }
        }
    }
}

@Composable
private fun FolderInfoDialog(
    folder: ManagedFolder,
    parentFolder: ManagedFolder?,
    onDismiss: () -> Unit,
) {
    val lastScanText = remember(folder.lastScannedAtMs) {
        if (folder.lastScannedAtMs <= 0L) "Not yet scanned"
        else DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(folder.lastScannedAtMs))
    }
    val sourceLabel = when (folder.sourceType) {
        FolderSourceType.DOCUMENT_TREE -> "Selected Folder Picker (SAF)"
        FolderSourceType.MEDIA_STORE -> "Device MediaStore Library"
        FolderSourceType.BOTH -> "MediaStore + Folder Picker (SAF)"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = folder.displayName,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoRow("Location", folder.locationLabel)
                InfoRow("Visibility", if (folder.isEnabled) "ON (Shown in Library)" else "OFF (Hidden in Aurelia)")
                InfoRow("Detected Audio", "${folder.trackCount} files")
                InfoRow("Source", sourceLabel)
                InfoRow("Access", if (folder.hasValidPermission) "Active" else "Permission revoked")
                if (parentFolder != null) {
                    InfoRow("Parent Folder", "${parentFolder.displayName} (Independent rule)")
                }
                InfoRow("Last Scanned", lastScanText)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Aurelia never deletes, moves, or modifies original audio files on your storage.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
