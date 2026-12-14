package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import com.example.R
import com.example.model.AlbumGroup
import com.example.model.AudioTrack
import com.example.model.FolderGroup
import com.example.model.NavDestination
import com.example.ui.MusicUiState
import com.example.ui.MusicViewModel
import com.example.ui.SettingsSubPage
import com.example.ui.components.PlayingPulseIndicator
import com.example.ui.components.TrackArtwork
import com.example.ui.components.formatDurationMs
import com.example.ui.components.liquidGlassSurface

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppViewport(
    uiState: MusicUiState,
    viewModel: MusicViewModel,
    imageLoader: ImageLoader,
    bottomContentPadding: Dp,
    onRequestPermission: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    modifier: Modifier = Modifier,
    isForeground: Boolean = true,
    onPickSafFolder: () -> Unit = {},
) {
    val isSettingsRoot = uiState.activeDestination == NavDestination.SETTINGS
    val inSettingsSubPage = isSettingsRoot && uiState.settingsSubPage != SettingsSubPage.ROOT

    // Hoisted scroll states preserve exact scroll offsets when switching tabs
    val homeListState = rememberLazyListState()
    val songsListState = rememberLazyListState()
    val albumsGridState = rememberLazyGridState()
    val artistsListState = rememberLazyListState()
    val playlistsListState = rememberLazyListState()
    val foldersListState = rememberLazyListState()
    val favoritesListState = rememberLazyListState()
    val settingsListState = rememberLazyListState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        if (!isSettingsRoot) {
            LibraryHeader(
                trackCount = uiState.allTracks.size,
                isScanning = uiState.isScanning,
                searchQuery = uiState.searchQuery,
                showSearch = uiState.hasLibraryAccess &&
                    uiState.allTracks.isNotEmpty() &&
                    uiState.activeDestination == NavDestination.SONGS,
                onSearchQueryChange = viewModel::updateSearchQuery,
                onRefresh = viewModel::refreshLibraryManual
            )
        }

        if (!uiState.hasLibraryAccess && !isSettingsRoot) {
            PermissionPromptCard(
                onRequestPermission = onRequestPermission,
                onPickSafFolder = onPickSafFolder,
                onOpenSettings = onOpenSystemSettings,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = bottomContentPadding)
            )
            return@Column
        }

        if (isSettingsRoot) {
            SettingsRouter(
                uiState = uiState,
                viewModel = viewModel,
                imageLoader = imageLoader,
                bottomContentPadding = if (inSettingsSubPage) 24.dp else bottomContentPadding,
                onOpenSystemSettings = onOpenSystemSettings,
                onPickSafFolder = onPickSafFolder,
                rootListState = settingsListState,
            )
        } else {
            val onSongsTrackClick: (AudioTrack) -> Unit = remember(uiState.filteredTracks, viewModel) {
                { track -> viewModel.playTrack(track, uiState.filteredTracks) }
            }
            val onBackInLibrary: () -> Unit = remember(viewModel) {
                { viewModel.navigateBackInLibrary() }
            }
            PullToRefreshBox(
                isRefreshing = uiState.isScanning,
                onRefresh = viewModel::refreshLibraryManual,
                modifier = Modifier.fillMaxSize()
            ) {
                Crossfade(
                    targetState = uiState.activeDestination,
                    animationSpec = tween(150),
                    label = "destination_crossfade"
                ) { destination ->
                    when (destination) {
                        NavDestination.HOME -> HomeDestinationPage(
                            allTracks = uiState.allTracks,
                            favoriteTracks = uiState.favoriteTracks,
                            currentTrack = uiState.currentTrack,
                            isPlaying = uiState.playback.isPlaying,
                            isForeground = isForeground,
                            imageLoader = imageLoader,
                            bottomContentPadding = bottomContentPadding,
                            listState = homeListState,
                            onTrackClick = viewModel::playTrack,
                            onHideTrack = viewModel::hideTrack,
                            onShuffleAll = viewModel::shuffleAllAndPlay,
                            onRefresh = viewModel::refreshLibraryManual
                        )

                        NavDestination.SONGS -> SongsListPage(
                            tracks = uiState.filteredTracks,
                            allTrackCount = uiState.allTracks.size,
                            currentTrackId = uiState.currentTrack?.id,
                            isPlaying = uiState.playback.isPlaying,
                            isForeground = isForeground,
                            imageLoader = imageLoader,
                            bottomContentPadding = bottomContentPadding,
                            listState = songsListState,
                            onTrackClick = onSongsTrackClick,
                            onHideTrack = viewModel::hideTrack,
                            onRefresh = viewModel::refreshLibraryManual
                        )

                        NavDestination.ALBUMS -> AlbumsTabPage(
                            albums = uiState.albums,
                            selectedAlbumId = uiState.selectedAlbumId,
                            currentTrackId = uiState.currentTrack?.id,
                            isPlaying = uiState.playback.isPlaying,
                            isForeground = isForeground,
                            imageLoader = imageLoader,
                            bottomContentPadding = bottomContentPadding,
                            gridState = albumsGridState,
                            onAlbumClick = viewModel::openAlbum,
                            onBackFromDetail = onBackInLibrary,
                            onTrackClick = viewModel::playTrack,
                            onHideTrack = viewModel::hideTrack,
                            onRefresh = viewModel::refreshLibraryManual
                        )

                        NavDestination.ARTISTS -> ArtistsDestinationPage(
                            artists = uiState.artists,
                            selectedArtistName = uiState.selectedArtistName,
                            currentTrackId = uiState.currentTrack?.id,
                            isPlaying = uiState.playback.isPlaying,
                            isForeground = isForeground,
                            imageLoader = imageLoader,
                            bottomContentPadding = bottomContentPadding,
                            listState = artistsListState,
                            onArtistClick = viewModel::openArtist,
                            onBackFromDetail = onBackInLibrary,
                            onTrackClick = viewModel::playTrack,
                            onHideTrack = viewModel::hideTrack,
                            onRefresh = viewModel::refreshLibraryManual
                        )

                        NavDestination.PLAYLISTS -> PlaylistsDestinationPage(
                            playlists = uiState.playlists,
                            allTracks = uiState.allTracks,
                            selectedPlaylistId = uiState.selectedPlaylistId,
                            currentTrackId = uiState.currentTrack?.id,
                            isPlaying = uiState.playback.isPlaying,
                            isForeground = isForeground,
                            imageLoader = imageLoader,
                            bottomContentPadding = bottomContentPadding,
                            listState = playlistsListState,
                            onSelectPlaylist = viewModel::openPlaylist,
                            onBackFromDetail = onBackInLibrary,
                            onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
                            onRenamePlaylist = viewModel::renamePlaylist,
                            onDeletePlaylist = viewModel::deletePlaylist,
                            onTrackClick = viewModel::playTrack,
                            onHideTrack = viewModel::hideTrack,
                        )

                        NavDestination.FOLDERS -> FoldersTabPage(
                            folders = uiState.folders,
                            selectedFolderPath = uiState.selectedFolderPath,
                            currentTrackId = uiState.currentTrack?.id,
                            isPlaying = uiState.playback.isPlaying,
                            isForeground = isForeground,
                            imageLoader = imageLoader,
                            bottomContentPadding = bottomContentPadding,
                            listState = foldersListState,
                            onFolderClick = viewModel::openFolder,
                            onBackFromDetail = onBackInLibrary,
                            onTrackClick = viewModel::playTrack,
                            onHideTrack = viewModel::hideTrack,
                            onRefresh = viewModel::refreshLibraryManual
                        )

                        NavDestination.FAVORITES -> FavoritesDestinationPage(
                            favoriteTracks = uiState.favoriteTracks,
                            currentTrackId = uiState.currentTrack?.id,
                            isPlaying = uiState.playback.isPlaying,
                            isForeground = isForeground,
                            imageLoader = imageLoader,
                            bottomContentPadding = bottomContentPadding,
                            listState = favoritesListState,
                            onTrackClick = viewModel::playTrack,
                            onHideTrack = viewModel::hideTrack,
                        )

                        NavDestination.SETTINGS -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryHeader(
    trackCount: Int,
    isScanning: Boolean,
    searchQuery: String,
    showSearch: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onRefresh: () -> Unit,
) {
    val rotation = if (isScanning) {
        val spinTransition = rememberInfiniteTransition(label = "refresh_spin")
        val animRot by spinTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "refresh_angle"
        )
        animRot
    } else {
        0f
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = stringResource(R.string.library_subtitle_count, trackCount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .liquidGlassSurface(shape = CircleShape)
                    .clickable(onClick = onRefresh)
                    .testTag("refresh_library_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = stringResource(R.string.cd_refresh_library),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .size(22.dp)
                        .graphicsLayer { rotationZ = if (isScanning) rotation else 0f }
                )
            }
        }

        if (showSearch) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .liquidGlassSurface(shape = RoundedCornerShape(24.dp))
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_placeholder),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("library_search_input")
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { onSearchQueryChange("") },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("clear_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.cd_clear_search),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SongsListPage(
    tracks: List<AudioTrack>,
    allTrackCount: Int,
    currentTrackId: Long?,
    isPlaying: Boolean,
    isForeground: Boolean,
    imageLoader: ImageLoader,
    bottomContentPadding: Dp,
    listState: LazyListState,
    onTrackClick: (AudioTrack) -> Unit,
    onHideTrack: (AudioTrack) -> Unit,
    onRefresh: () -> Unit,
) {
    if (tracks.isEmpty()) {
        EmptyLibraryCard(
            isSearchEmpty = allTrackCount > 0,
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
            .testTag("songs_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(items = tracks, key = { it.id }, contentType = { "track_row" }) { track ->
            val onItemClick = remember(track.id, onTrackClick) { { onTrackClick(track) } }
            val onHideClick = remember(track.id, onHideTrack) { { onHideTrack(track) } }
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
private fun AlbumsTabPage(
    albums: List<AlbumGroup>,
    selectedAlbumId: Long?,
    currentTrackId: Long?,
    isPlaying: Boolean,
    isForeground: Boolean,
    imageLoader: ImageLoader,
    bottomContentPadding: Dp,
    gridState: LazyGridState,
    onAlbumClick: (Long) -> Unit,
    onBackFromDetail: () -> Unit,
    onTrackClick: (AudioTrack, List<AudioTrack>) -> Unit,
    onHideTrack: (AudioTrack) -> Unit,
    onRefresh: () -> Unit,
) {
    val selectedAlbum = remember(albums, selectedAlbumId) {
        albums.firstOrNull { it.albumId == selectedAlbumId }
    }
    if (selectedAlbum != null) BackHandler(onBack = onBackFromDetail)

    AnimatedContent(
        targetState = selectedAlbum,
        transitionSpec = {
            if (targetState != null) {
                (slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it / 3 } + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally { -it / 4 } + fadeOut(tween(180)))
            } else {
                (slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { -it / 3 } + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally { it / 4 } + fadeOut(tween(180)))
            }
        },
        label = "album_detail_transition"
    ) { album ->
        if (album == null) {
            if (albums.isEmpty()) {
                EmptyLibraryCard(
                    isSearchEmpty = false,
                    onRefresh = onRefresh,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = bottomContentPadding)
                )
            } else {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(minSize = 156.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("albums_grid"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomContentPadding),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = albums,
                        key = { it.albumId },
                        contentType = { "album_grid_card" }
                    ) { group ->
                        val onCardClick = remember(group.albumId, onAlbumClick) {
                            { onAlbumClick(group.albumId) }
                        }
                        AlbumGridCard(
                            album = group,
                            imageLoader = imageLoader,
                            onClick = onCardClick
                        )
                    }
                }
            }
        } else {
            DetailTrackList(
                title = album.name,
                subtitle = "${album.artist} • ${trackCountLabel(album.tracks.size)}",
                tracks = album.tracks,
                currentTrackId = currentTrackId,
                isPlaying = isPlaying,
                isForeground = isForeground,
                imageLoader = imageLoader,
                bottomContentPadding = bottomContentPadding,
                onBack = onBackFromDetail,
                onTrackClick = { track -> onTrackClick(track, album.tracks) },
                onHideTrack = onHideTrack,
                onPlayAll = { album.tracks.firstOrNull()?.let { onTrackClick(it, album.tracks) } }
            )
        }
    }
}

@Composable
private fun FoldersTabPage(
    folders: List<FolderGroup>,
    selectedFolderPath: String?,
    currentTrackId: Long?,
    isPlaying: Boolean,
    isForeground: Boolean,
    imageLoader: ImageLoader,
    bottomContentPadding: Dp,
    listState: LazyListState,
    onFolderClick: (String) -> Unit,
    onBackFromDetail: () -> Unit,
    onTrackClick: (AudioTrack, List<AudioTrack>) -> Unit,
    onHideTrack: (AudioTrack) -> Unit,
    onRefresh: () -> Unit,
) {
    val selectedFolder = remember(folders, selectedFolderPath) {
        folders.firstOrNull { it.path == selectedFolderPath }
    }
    if (selectedFolder != null) BackHandler(onBack = onBackFromDetail)

    AnimatedContent(
        targetState = selectedFolder,
        transitionSpec = {
            if (targetState != null) {
                (slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { it / 3 } + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally { -it / 4 } + fadeOut(tween(180)))
            } else {
                (slideInHorizontally(spring(stiffness = Spring.StiffnessMediumLow)) { -it / 3 } + fadeIn(tween(220))) togetherWith
                    (slideOutHorizontally { it / 4 } + fadeOut(tween(180)))
            }
        },
        label = "folder_detail_transition"
    ) { folder ->
        if (folder == null) {
            if (folders.isEmpty()) {
                EmptyLibraryCard(
                    isSearchEmpty = false,
                    onRefresh = onRefresh,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = bottomContentPadding)
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("folders_list"),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomContentPadding),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = folders,
                        key = { it.path },
                        contentType = { "folder_row" }
                    ) { group ->
                        val onRowClick = remember(group.path, onFolderClick) {
                            { onFolderClick(group.path) }
                        }
                        FolderRowCard(folder = group, onClick = onRowClick)
                    }
                }
            }
        } else {
            DetailTrackList(
                title = folder.name,
                subtitle = "${folder.tracks.firstOrNull()?.relativePath ?: folder.path} • ${trackCountLabel(folder.tracks.size)}",
                tracks = folder.tracks,
                currentTrackId = currentTrackId,
                isPlaying = isPlaying,
                isForeground = isForeground,
                imageLoader = imageLoader,
                bottomContentPadding = bottomContentPadding,
                onBack = onBackFromDetail,
                onTrackClick = { track -> onTrackClick(track, folder.tracks) },
                onHideTrack = onHideTrack,
                onPlayAll = { folder.tracks.firstOrNull()?.let { onTrackClick(it, folder.tracks) } }
            )
        }
    }
}

@Composable
fun DetailTrackList(
    title: String,
    subtitle: String,
    tracks: List<AudioTrack>,
    currentTrackId: Long?,
    isPlaying: Boolean,
    imageLoader: ImageLoader,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onTrackClick: (AudioTrack) -> Unit,
    onPlayAll: () -> Unit,
    isForeground: Boolean = true,
    onHideTrack: ((AudioTrack) -> Unit)? = null,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomContentPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlassSurface(shape = RoundedCornerShape(24.dp), elevated = true)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("detail_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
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
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable(onClick = onPlayAll)
                        .testTag("detail_play_all_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play),
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }

        items(items = tracks, key = { it.id }, contentType = { "detail_track_row" }) { track ->
            val onItemClick = remember(track.id, onTrackClick) { { onTrackClick(track) } }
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
fun TrackRowCard(
    track: AudioTrack,
    isActive: Boolean,
    isPlaying: Boolean,
    imageLoader: ImageLoader,
    onClick: () -> Unit,
    isForeground: Boolean = true,
    onHideTrack: (() -> Unit)? = null,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = RoundedCornerShape(20.dp),
                elevated = isActive,
                accentTint = if (isActive) MaterialTheme.colorScheme.primary else null
            )
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = if (onHideTrack != null) 4.dp else 12.dp, top = 10.dp, bottom = 10.dp)
            .testTag("track_item_${track.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(52.dp)) {
            TrackArtwork(
                track = track,
                imageLoader = imageLoader,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxSize()
            )
            if (isActive) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.52f)),
                    contentAlignment = Alignment.Center
                ) {
                    PlayingPulseIndicator(isPlaying = isPlaying, isVisible = isForeground)
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${track.artist} • ${track.album}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = formatDurationMs(track.durationMs),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = track.formatBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        if (onHideTrack != null) {
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("track_menu_${track.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "Options for ${track.title}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.cd_play)) },
                        leadingIcon = {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                        },
                        onClick = {
                            menuExpanded = false
                            onClick()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.hide_song)) },
                        leadingIcon = {
                            Icon(Icons.Filled.VisibilityOff, contentDescription = null)
                        },
                        onClick = {
                            menuExpanded = false
                            onHideTrack()
                        },
                        modifier = Modifier.testTag("hide_song_menu_${track.id}")
                    )
                }
            }
        }
    }
}

@Composable
private fun AlbumGridCard(
    album: AlbumGroup,
    imageLoader: ImageLoader,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(shape = RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .padding(10.dp)
            .testTag("album_card_${album.albumId}")
    ) {
        TrackArtwork(
            track = album.tracks.firstOrNull(),
            imageLoader = imageLoader,
            shape = RoundedCornerShape(16.dp),
            targetSizePx = 384,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = album.name,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${album.artist} • ${trackCountLabel(album.tracks.size)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FolderRowCard(
    folder: FolderGroup,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(shape = RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .testTag("folder_item_${folder.name}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .liquidGlassSurface(
                    shape = RoundedCornerShape(14.dp),
                    accentTint = MaterialTheme.colorScheme.primary
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.FolderOpen,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = folder.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = folder.path,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = trackCountLabel(folder.tracks.size),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun PermissionPromptCard(
    onRequestPermission: () -> Unit,
    onPickSafFolder: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .liquidGlassSurface(shape = RoundedCornerShape(28.dp), elevated = true)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_library),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(20.dp))
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.permission_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.permission_description),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = onRequestPermission,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("grant_audio_permission_button"),
                shape = RoundedCornerShape(25.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text(
                    text = stringResource(R.string.permission_grant_button),
                    style = MaterialTheme.typography.labelLarge
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onPickSafFolder,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pick_saf_folder_permission_button"),
                shape = RoundedCornerShape(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CreateNewFolder,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.choose_music_folder),
                    style = MaterialTheme.typography.labelLarge
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("open_app_settings_button"),
                shape = RoundedCornerShape(24.dp)
            ) {
                Text(
                    text = stringResource(R.string.permission_settings_button),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
fun EmptyLibraryCard(
    isSearchEmpty: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .liquidGlassSurface(shape = RoundedCornerShape(28.dp), elevated = true)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_library),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .clip(RoundedCornerShape(20.dp))
            )
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = stringResource(
                    if (isSearchEmpty) R.string.empty_search_title else R.string.empty_library_title
                ),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(
                    if (isSearchEmpty) R.string.empty_search_description else R.string.empty_library_description
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (!isSearchEmpty) {
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onRefresh,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("empty_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.refresh_now),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
fun trackCountLabel(count: Int): String {
    return if (count == 1) {
        stringResource(R.string.track_count_singular)
    } else {
        stringResource(R.string.track_count_plural, count)
    }
}
