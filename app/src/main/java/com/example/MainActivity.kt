package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.MusicLibraryRepository
import com.example.data.createLuminaImageLoader
import com.example.ui.LibraryTab
import com.example.ui.MusicViewModel
import com.example.ui.components.FullScreenPlayerSheet
import com.example.ui.components.LiquidGlassAmbientBackdrop
import com.example.ui.components.LiquidGlassBottomBar
import com.example.ui.components.MiniPlayerBar
import com.example.ui.screens.LibraryScreenContent
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val musicViewModel: MusicViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                LuminaApp(viewModel = musicViewModel)
            }
        }
    }
}

@Composable
fun LuminaApp(viewModel: MusicViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val imageLoader = remember(context) { createLuminaImageLoader(context) }
    val scope = rememberCoroutineScope()

    val audioPermission = remember { MusicLibraryRepository.requiredAudioPermission() }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Media notification remains optional if user denies */ }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onPermissionUpdated(granted)
        if (granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val notifGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!notifGranted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!uiState.hasPermission) {
            audioPermissionLauncher.launch(audioPermission)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onForegroundResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearStatusMessage()
    }

    val pagerState = rememberPagerState(
        initialPage = uiState.selectedTab.ordinal,
        pageCount = { LibraryTab.entries.size }
    )

    // Keep ViewModel selectedTab synced when user swipes the pager
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { page ->
                val tab = LibraryTab.entries[page]
                if (tab != uiState.selectedTab) {
                    viewModel.selectTab(tab)
                }
            }
    }

    val expandProgress = remember { Animatable(0f) }

    // Collapse player cleanly if queue clears
    LaunchedEffect(uiState.currentTrack) {
        if (uiState.currentTrack == null && expandProgress.value > 0f) {
            expandProgress.animateTo(0f)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val dragHeightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }
        val progress = expandProgress.value.coerceIn(0f, 1f)
        val hasActiveTrack = uiState.currentTrack != null
        val bottomPadding = if (hasActiveTrack) 174.dp else 96.dp

        LiquidGlassAmbientBackdrop(isPlaying = uiState.playback.isPlaying)

        // Main Library Viewport (scales softly as player expands)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val scale = 1f - (0.04f * progress)
                    scaleX = scale
                    scaleY = scale
                    alpha = 1f - (0.28f * progress)
                }
        ) {
            LibraryScreenContent(
                uiState = uiState,
                pagerState = pagerState,
                imageLoader = imageLoader,
                bottomContentPadding = bottomPadding,
                onSearchQueryChange = viewModel::updateSearchQuery,
                onRefresh = viewModel::refreshLibraryManual,
                onRequestPermission = { audioPermissionLauncher.launch(audioPermission) },
                onOpenSettings = {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)
                    )
                    context.startActivity(intent)
                },
                onTrackClick = { track, queue ->
                    viewModel.playTrack(track, queue)
                },
                onAlbumClick = viewModel::openAlbum,
                onFolderClick = viewModel::openFolder,
                onBackFromDetail = { viewModel.navigateBackInLibrary() }
            )
        }

        // Bottom Dock: Mini-Player + Finger-Following Liquid Glass Navigation Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .graphicsLayer {
                    val dockAlpha = (1f - progress * 2.4f).coerceIn(0f, 1f)
                    alpha = dockAlpha
                    translationY = progress * 60f
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnimatedVisibility(
                visible = hasActiveTrack,
                enter = slideInVertically { it / 2 } + fadeIn(),
                exit = slideOutVertically { it / 2 } + fadeOut()
            ) {
                uiState.currentTrack?.let { activeTrack ->
                    MiniPlayerBar(
                        track = activeTrack,
                        playback = uiState.playback,
                        settings = uiState.settings,
                        imageLoader = imageLoader,
                        expandProgress = expandProgress,
                        dragHeightPx = dragHeightPx,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onSkipNext = viewModel::skipToNext,
                        onSkipPrevious = viewModel::skipToPrevious,
                        onExpandRequest = {
                            scope.launch {
                                expandProgress.animateTo(
                                    1f,
                                    spring(
                                        dampingRatio = 0.85f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                        },
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
            }

            LiquidGlassBottomBar(
                selectedTab = uiState.selectedTab,
                pagerPositionFraction = pagerState.currentPage + pagerState.currentPageOffsetFraction,
                onTabSelected = { tab ->
                    viewModel.selectTab(tab)
                    scope.launch {
                        pagerState.animateScrollToPage(
                            page = tab.ordinal,
                            animationSpec = spring(
                                dampingRatio = 0.88f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    }
                },
                onScrubFraction = { fraction ->
                    val page = fraction.toInt().coerceIn(0, LibraryTab.entries.lastIndex)
                    val offset = (fraction - page).coerceIn(-0.5f, 0.5f)
                    scope.launch {
                        pagerState.scrollToPage(page, offset)
                    }
                },
                onScrubEnd = { targetTab ->
                    viewModel.selectTab(targetTab)
                    scope.launch {
                        pagerState.animateScrollToPage(
                            page = targetTab.ordinal,
                            animationSpec = spring(
                                dampingRatio = 0.85f,
                                stiffness = Spring.StiffnessMedium
                            )
                        )
                    }
                }
            )
        }

        // Continuous Full-Screen Player Sheet
        val currentTrack = uiState.currentTrack
        if (currentTrack != null && progress > 0.005f) {
            FullScreenPlayerSheet(
                track = currentTrack,
                playback = uiState.playback,
                settings = uiState.settings,
                imageLoader = imageLoader,
                expandProgress = expandProgress,
                onCollapse = {
                    scope.launch {
                        expandProgress.animateTo(
                            0f,
                            spring(
                                dampingRatio = 0.86f,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        )
                    }
                },
                onTogglePlayPause = viewModel::togglePlayPause,
                onSeekTo = viewModel::seekTo,
                onSkipNext = viewModel::skipToNext,
                onSkipPrevious = viewModel::skipToPrevious,
                onToggleShuffle = viewModel::toggleShuffle,
                onCycleRepeat = viewModel::cycleRepeatMode,
                onSpeedChange = viewModel::setSpeed,
                onPitchSemitonesChange = viewModel::setPitchSemitones,
                onPreservePitchChange = viewModel::setPreservePitch,
                onResetSpeed = viewModel::resetSpeed,
                onResetPitch = viewModel::resetPitch,
                onResetAllTuning = viewModel::resetAllAudioTuning
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) { data ->
            Snackbar(
                shape = RoundedCornerShape(18.dp),
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Text(text = data.visuals.message)
            }
        }
    }
}
