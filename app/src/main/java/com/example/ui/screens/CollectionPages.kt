package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import com.example.R
import com.example.model.ArtistGroup
import com.example.model.AudioTrack
import com.example.model.UserPlaylist
import com.example.ui.components.TrackArtwork
import com.example.ui.components.liquidGlassSurface

@Composable
fun HomeDestinationPage(
    allTracks: List<AudioTrack>,
    favoriteTracks: List<AudioTrack>,
    currentTrack: AudioTrack?,
    isPlaying: Boolean,
    imageLoader: ImageLoader,
    bottomContentPadding: Dp,
    onTrackClick: (AudioTrack, List<AudioTrack>) -> Unit,
    onShuffleAll: () -> Unit,
    onRefresh: () -> Unit,
    isForeground: Boolean = true,
    listState: LazyListState = rememberLazyListState(),
    onHideTrack: ((AudioTrack) -> Unit)? = null,
) {
    if (allTracks.isEmpty()) {
        EmptyLibraryCard(
            isSearchEmpty = false,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
                .padding(bottom = bottomContentPadding)
        )
        return
    }

    val recentTracks = remember(allTracks) {
        allTracks.sortedByDescending { it.dateAddedSeconds }.take(12)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_feed_list"),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 4.dp,
            bottom = bottomContentPadding
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(
                        shape = RoundedCornerShape(24.dp),
                        elevated = true,
                        accentTint = MaterialTheme.colorScheme.primary
                    )
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (currentTrack != null) {
                            stringResource(R.string.home_resume_title)
                        } else {
                            "Offline Ready"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = currentTrack?.title ?: allTracks.first().title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = currentTrack?.artist ?: "${allTracks.size} local tracks ready",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onShuffleAll,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.testTag("home_shuffle_all_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Shuffle,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.home_quick_shuffle))
                        }
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                TrackArtwork(
                    track = currentTrack ?: allTracks.first(),
                    imageLoader = imageLoader,
                    shape = RoundedCornerShape(18.dp),
                    targetSizePx = 384,
                    modifier = Modifier.size(84.dp)
                )
            }
        }

        if (favoriteTracks.isNotEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.home_favorites_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    favoriteTracks.take(10).forEach { fav ->
                        Column(
                            modifier = Modifier
                                .width(124.dp)
                                .liquidGlassSurface(shape = RoundedCornerShape(18.dp))
                                .clickable { onTrackClick(fav, favoriteTracks) }
                                .padding(8.dp)
                        ) {
                            TrackArtwork(
                                track = fav,
                                imageLoader = imageLoader,
                                shape = RoundedCornerShape(12.dp),
                                targetSizePx = 384,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(104.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = fav.title,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = fav.artist,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.home_recent_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        items(
            items = recentTracks,
            key = { "recent_${it.id}" },
            contentType = { "track_row" }
        ) { track ->
            val onItemClick = remember(track.id, recentTracks, onTrackClick) {
                { onTrackClick(track, recentTracks) }
            }
            val onHideClick = remember(track.id, onHideTrack) {
                onHideTrack?.let { cb -> { cb(track) } }
            }
            TrackRowCard(
                track = track,
                isActive = track.id == currentTrack?.id,
                isPlaying = isPlaying && track.id == currentTrack?.id,
                isForeground = isForeground,
                imageLoader = imageLoader,
                onClick = onItemClick,
                onHideTrack = onHideClick,
            )
        }
    }
}

@Composable
fun ArtistsDestinationPage(
    artists: List<ArtistGroup>,
    selectedArtistName: String?,
    currentTrackId: Long?,
    isPlaying: Boolean,
    imageLoader: ImageLoader,
    bottomContentPadding: Dp,
    onArtistClick: (String) -> Unit,
    onBackFromDetail: () -> Unit,
    onTrackClick: (AudioTrack, List<AudioTrack>) -> Unit,
    onRefresh: () -> Unit,
    isForeground: Boolean = true,
    listState: LazyListState = rememberLazyListState(),
    onHideTrack: ((AudioTrack) -> Unit)? = null,
) {
    val selected = remember(artists, selectedArtistName) {
        artists.firstOrNull { it.name == selectedArtistName }
    }
    if (selected != null) {
        BackHandler(onBack = onBackFromDetail)
        DetailTrackList(
            title = selected.name,
            subtitle = "${selected.albumCount} albums • ${trackCountLabel(selected.tracks.size)}",
            tracks = selected.tracks,
            currentTrackId = currentTrackId,
            isPlaying = isPlaying,
            isForeground = isForeground,
            imageLoader = imageLoader,
            bottomContentPadding = bottomContentPadding,
            onBack = onBackFromDetail,
            onTrackClick = { onTrackClick(it, selected.tracks) },
            onHideTrack = onHideTrack,
            onPlayAll = { selected.tracks.firstOrNull()?.let { onTrackClick(it, selected.tracks) } }
        )
        return
    }

    if (artists.isEmpty()) {
        EmptyLibraryCard(
            isSearchEmpty = false,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
                .padding(bottom = bottomContentPadding)
        )
        return
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("artists_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(
            items = artists,
            key = { it.name },
            contentType = { "artist_row" }
        ) { artist ->
            val onArtistItemClick = remember(artist.name, onArtistClick) {
                { onArtistClick(artist.name) }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(shape = RoundedCornerShape(20.dp))
                    .clickable(onClick = onArtistItemClick)
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .liquidGlassSurface(
                            shape = CircleShape,
                            accentTint = MaterialTheme.colorScheme.primary
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = artist.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${artist.albumCount} albums • ${trackCountLabel(artist.tracks.size)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun FavoritesDestinationPage(
    favoriteTracks: List<AudioTrack>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    imageLoader: ImageLoader,
    bottomContentPadding: Dp,
    onTrackClick: (AudioTrack, List<AudioTrack>) -> Unit,
    isForeground: Boolean = true,
    listState: LazyListState = rememberLazyListState(),
    onHideTrack: ((AudioTrack) -> Unit)? = null,
) {
    if (favoriteTracks.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
                .padding(bottom = bottomContentPadding),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(shape = RoundedCornerShape(28.dp), elevated = true)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Filled.Favorite,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(44.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.empty_favorites_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.empty_favorites_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("favorites_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(
            items = favoriteTracks,
            key = { it.id },
            contentType = { "track_row" }
        ) { track ->
            val onItemClick = remember(track.id, favoriteTracks, onTrackClick) {
                { onTrackClick(track, favoriteTracks) }
            }
            val onHideClick = remember(track.id, onHideTrack) {
                onHideTrack?.let { cb -> { cb(track) } }
            }
            TrackRowCard(
                track = track,
                isActive = track.id == currentTrackId,
                isPlaying = isPlaying && track.id == currentTrackId,
                isForeground = isForeground,
                imageLoader = imageLoader,
                onClick = onItemClick,
                onHideTrack = onHideClick,
            )
        }
    }
}

@Composable
fun PlaylistsDestinationPage(
    playlists: List<UserPlaylist>,
    allTracks: List<AudioTrack>,
    selectedPlaylistId: String?,
    currentTrackId: Long?,
    isPlaying: Boolean,
    imageLoader: ImageLoader,
    bottomContentPadding: Dp,
    onSelectPlaylist: (String) -> Unit,
    onBackFromDetail: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onRenamePlaylist: (String, String) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onTrackClick: (AudioTrack, List<AudioTrack>) -> Unit,
    isForeground: Boolean = true,
    listState: LazyListState = rememberLazyListState(),
    onHideTrack: ((AudioTrack) -> Unit)? = null,
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingPlaylist by remember { mutableStateOf<UserPlaylist?>(null) }
    val trackMap = remember(allTracks) { allTracks.associateBy { it.id } }

    val selected = remember(playlists, selectedPlaylistId) {
        playlists.firstOrNull { it.id == selectedPlaylistId }
    }
    if (selected != null) {
        BackHandler(onBack = onBackFromDetail)
        val tracks = remember(selected, trackMap) {
            selected.trackIds.mapNotNull { trackMap[it] }
        }
        DetailTrackList(
            title = selected.name,
            subtitle = trackCountLabel(tracks.size),
            tracks = tracks,
            currentTrackId = currentTrackId,
            isPlaying = isPlaying,
            isForeground = isForeground,
            imageLoader = imageLoader,
            bottomContentPadding = bottomContentPadding,
            onBack = onBackFromDetail,
            onTrackClick = { onTrackClick(it, tracks) },
            onHideTrack = onHideTrack,
            onPlayAll = { tracks.firstOrNull()?.let { onTrackClick(it, tracks) } }
        )
        return
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("playlists_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedButton(
                onClick = { showCreateDialog = true },
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("create_playlist_button")
            ) {
                Icon(imageVector = Icons.Filled.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.create_playlist))
            }
        }

        if (playlists.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(shape = RoundedCornerShape(24.dp), elevated = true)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.empty_playlists_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.empty_playlists_description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(
                items = playlists,
                key = { it.id },
                contentType = { "playlist_row" }
            ) { playlist ->
                val resolvedTracks = remember(playlist.trackIds, trackMap) {
                    playlist.trackIds.mapNotNull { trackMap[it] }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassSurface(shape = RoundedCornerShape(20.dp))
                        .clickable { onSelectPlaylist(playlist.id) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = playlist.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = trackCountLabel(resolvedTracks.size),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { editingPlaylist = playlist }) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = stringResource(R.string.rename_playlist),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onDeletePlaylist(playlist.id) }) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = stringResource(R.string.delete_playlist),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                    if (resolvedTracks.isNotEmpty()) {
                        IconButton(onClick = { onTrackClick(resolvedTracks.first(), resolvedTracks) }) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = stringResource(R.string.cd_play),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        PlaylistNameDialog(
            title = stringResource(R.string.create_playlist),
            initialName = "",
            onConfirm = { name ->
                onCreatePlaylist(name)
                showCreateDialog = false
            },
            onDismiss = { showCreateDialog = false }
        )
    }

    editingPlaylist?.let { target ->
        PlaylistNameDialog(
            title = stringResource(R.string.rename_playlist),
            initialName = target.name,
            onConfirm = { name ->
                onRenamePlaylist(target.id, name)
                editingPlaylist = null
            },
            onDismiss = { editingPlaylist = null }
        )
    }
}

@Composable
private fun PlaylistNameDialog(
    title: String,
    initialName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.SemiBold) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text(stringResource(R.string.playlist_name_hint)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (name.isNotBlank()) onConfirm(name) },
                enabled = name.isNotBlank()
            ) {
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
