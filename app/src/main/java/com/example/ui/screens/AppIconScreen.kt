package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppIconManager
import com.example.model.AppIconCatalog
import com.example.model.AppIconConfig
import com.example.model.AppIconOption
import com.example.model.IconCollection
import com.example.ui.components.liquidGlassSurface
import kotlinx.coroutines.launch

@Composable
fun AppIconScreen(
    iconConfig: AppIconConfig,
    appIconManager: AppIconManager,
    onBack: () -> Unit,
    onSelectBuiltInIcon: (String) -> Unit,
    onDecodeGalleryBitmap: suspend (Uri) -> Bitmap?,
    onApplyCustomCroppedIcon: (Bitmap, Float, Float, Float) -> Unit,
    onPinCustomShortcut: () -> Unit,
    onRestoreOriginal: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var pendingCropBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val customSavedBitmap = remember(iconConfig.customIconPath, iconConfig.activeIconKey) {
        if (iconConfig.activeIconKey == AppIconCatalog.CUSTOM_KEY) {
            appIconManager.loadCustomIconBitmap()
        } else null
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = onDecodeGalleryBitmap(uri)
                if (bmp != null) {
                    pendingCropBitmap = bmp
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SubPageTopBar(
            title = stringResource(R.string.app_icon_title),
            subtitle = stringResource(R.string.app_icon_subtitle),
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("app_icon_gallery_screen"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Active Icon Summary & Primary Cat Icon Card
            item {
                val isDefaultActive = iconConfig.activeIconKey == AppIconCatalog.DEFAULT_KEY
                val activeTitle = if (iconConfig.activeIconKey == AppIconCatalog.CUSTOM_KEY) {
                    "Custom Cropped Icon"
                } else {
                    AppIconCatalog.findByKey(iconConfig.activeIconKey).title
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(
                            shape = RoundedCornerShape(24.dp),
                            elevated = true,
                            accentTint = MaterialTheme.colorScheme.primary
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .border(1.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(18.dp))
                        ) {
                            if (customSavedBitmap != null) {
                                Image(
                                    bitmap = customSavedBitmap.asImageBitmap(),
                                    contentDescription = activeTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                val option = AppIconCatalog.findByKey(iconConfig.activeIconKey)
                                val resId = appIconManager.getDrawableIdByName(option.previewDrawableName)
                                    .takeIf { it != 0 } ?: R.drawable.ic_aurelia_primary
                                Image(
                                    painter = painterResource(resId),
                                    contentDescription = activeTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Current Launcher Icon",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = activeTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "16 built-in themes + custom 1:1 gallery crop",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("import_custom_icon_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddPhotoAlternate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.import_gallery_image), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        OutlinedButton(
                            onClick = onRestoreOriginal,
                            enabled = !isDefaultActive,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("restore_original_icon_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Restore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Original", maxLines = 1)
                        }
                    }

                    if (customSavedBitmap != null) {
                        OutlinedButton(
                            onClick = onPinCustomShortcut,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        ) {
                            Icon(Icons.Filled.PushPin, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.pin_custom_shortcut))
                        }
                    }
                }
            }

            // Primary Identity Card
            item {
                IconCollectionSection(
                    collection = IconCollection.PRIMARY,
                    options = listOf(AppIconCatalog.defaultOption),
                    activeKey = iconConfig.activeIconKey,
                    appIconManager = appIconManager,
                    onSelect = onSelectBuiltInIcon
                )
            }

            // Built-in 4 Collections (4 x 4 = 16 icons)
            listOf(
                IconCollection.GLASS,
                IconCollection.MODERN,
                IconCollection.AESTHETIC,
                IconCollection.CREATIVE,
            ).forEach { collection ->
                item {
                    val options = AppIconCatalog.builtInGallery.filter { it.collection == collection }
                    IconCollectionSection(
                        collection = collection,
                        options = options,
                        activeKey = iconConfig.activeIconKey,
                        appIconManager = appIconManager,
                        onSelect = onSelectBuiltInIcon
                    )
                }
            }
        }
    }

    pendingCropBitmap?.let { sourceBmp ->
        CustomIconCropDialog(
            bitmap = sourceBmp,
            onApply = { zoom, panX, panY ->
                onApplyCustomCroppedIcon(sourceBmp, zoom, panX, panY)
                pendingCropBitmap = null
            },
            onDismiss = { pendingCropBitmap = null }
        )
    }
}

@Composable
private fun IconCollectionSection(
    collection: IconCollection,
    options: List<AppIconOption>,
    activeKey: String,
    appIconManager: AppIconManager,
    onSelect: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(shape = RoundedCornerShape(22.dp), elevated = true)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column {
            Text(
                text = collection.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = collection.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            options.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { option ->
                        val selected = activeKey == option.key
                        val resId = appIconManager.getDrawableIdByName(option.previewDrawableName)
                            .takeIf { it != 0 } ?: R.drawable.ic_aurelia_primary
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                    else MaterialTheme.colorScheme.surface.copy(alpha = 0.48f)
                                )
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .clickable { onSelect(option.key) }
                                .padding(10.dp)
                                .testTag("icon_option_${option.key}"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(modifier = Modifier.size(72.dp)) {
                                Image(
                                    painter = painterResource(resId),
                                    contentDescription = option.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(18.dp))
                                )
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Active",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(22.dp)
                                            .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = option.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomIconCropDialog(
    bitmap: Bitmap,
    onApply: (zoom: Float, panX: Float, panY: Float) -> Unit,
    onDismiss: () -> Unit,
) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Crop App Icon (1:1)") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(210.dp)
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(36.dp))
                        .background(Color.Black)
                        .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(36.dp))
                        .pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                panX = (panX + dragAmount.x / 180f).coerceIn(-1f, 1f)
                                panY = (panY + dragAmount.y / 180f).coerceIn(-1f, 1f)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Icon crop preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = zoom
                                scaleY = zoom
                                translationX = panX * 80f * (zoom - 1f).coerceAtLeast(0.3f)
                                translationY = panY * 80f * (zoom - 1f).coerceAtLeast(0.3f)
                            }
                    )
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Zoom: ${"%.2fx".format(zoom)} (Drag image above to center)",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Slider(
                        value = zoom,
                        onValueChange = { zoom = it },
                        valueRange = 1f..3f
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(zoom, panX, panY) },
                modifier = Modifier.testTag("apply_cropped_icon_button")
            ) {
                Text("Apply Icon")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
