package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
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
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import com.example.model.MiniEntryAnimation
import com.example.model.NavDestination
import com.example.ui.MusicViewModel
import com.example.ui.SettingsSubPage
import com.example.ui.components.AureliaNavBar
import com.example.ui.components.ConfigurableMiniPlayer
import com.example.ui.components.FullScreenPlayerSheet
import com.example.ui.components.LiquidGlassAmbientBackdrop
import com.example.ui.screens.MainAppViewport
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val musicViewModel: MusicViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme(darkTheme = true, dynamicColor = false) {
                AureliaApp(viewModel = musicViewModel)
            }
        }
    }
}

@Composable
fun AureliaApp(viewModel: MusicViewModel) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val imageLoader = remember(context) { createLuminaImageLoader(context) }
    val scope = rememberCoroutineScope()

    val audioPermission = remember { MusicLibraryRepository.requiredAudioPermission() }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Media notification remains optional */ }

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

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            viewModel.addSafFolder(treeUri)
        }
    }

    LaunchedEffect(Unit) {
        if (!uiState.hasPermission && !uiState.hasSafFolders) {
            audioPermissionLauncher.launch(audioPermission)
        }
    }

    // Apply keepScreenOn preference to current Activity window
    LaunchedEffect(uiState.settings.keepScreenOn) {
        val window = (context as? Activity)?.window ?: return@LaunchedEffect
        if (uiState.settings.keepScreenOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    var isForeground by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    isForeground = true
                    viewModel.setUiForeground(true)
                }
                Lifecycle.Event.ON_RESUME -> {
                    isForeground = true
                    viewModel.setUiForeground(true)
                    viewModel.onForegroundResumed()
                }
                Lifecycle.Event.ON_STOP -> {
                    isForeground = false
                    viewModel.setUiForeground(false)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearStatusMessage()
    }

    val expandProgress = remember { Animatable(0f) }

    LaunchedEffect(uiState.currentTrack) {
        if (uiState.currentTrack == null && expandProgress.value > 0f) {
            expandProgress.animateTo(0f)
        }
    }

    val inSettingsSubPage = uiState.activeDestination == NavDestination.SETTINGS &&
        uiState.settingsSubPage != SettingsSubPage.ROOT

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val dragHeightPx = with(density) { maxHeight.toPx().coerceAtLeast(1f) }
        val isPlayerSheetVisible by remember { derivedStateOf { expandProgress.value > 0.002f } }
        val isPlayerSheetOpaque by remember { derivedStateOf { expandProgress.value > 0.98f } }
        val hasActiveTrack = uiState.currentTrack != null
        val miniBarAllowance = if (hasActiveTrack && !inSettingsSubPage) {
            (uiState.miniPlayerConfig.heightDp + uiState.miniPlayerConfig.bottomSpacingDp).dp
        } else 0.dp
        val navBarAllowance = if (!inSettingsSubPage) {
            (uiState.navConfig.barHeightDp + 24).dp
        } else 0.dp
        val bottomPadding = miniBarAllowance + navBarAllowance + 12.dp

        LiquidGlassAmbientBackdrop(
            isPlaying = uiState.playback.isPlaying,
            isForeground = isForeground && !isPlayerSheetOpaque
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = expandProgress.value.coerceIn(0f, 1f)
                    val scale = 1f - (0.04f * p)
                    scaleX = scale
                    scaleY = scale
                    alpha = 1f - (0.28f * p)
                }
        ) {
            MainAppViewport(
                uiState = uiState,
                viewModel = viewModel,
                imageLoader = imageLoader,
                bottomContentPadding = bottomPadding,
                isForeground = isForeground && !isPlayerSheetOpaque,
                onRequestPermission = { audioPermissionLauncher.launch(audioPermission) },
                onPickSafFolder = { folderPickerLauncher.launch(null) },
                onOpenSystemSettings = {
                    val intent = Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.fromParts("package", context.packageName, null)
                    )
                    context.startActivity(intent)
                }
            )
        }

        // Bottom Dock: Customizable Mini Player + Customizable Navigation Bar
        if (!inSettingsSubPage) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .graphicsLayer {
                        val p = expandProgress.value.coerceIn(0f, 1f)
                        alpha = (1f - p * 1.85f).coerceIn(0f, 1f)
                        translationY = p * 54f
                    },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val enterTransition = remember(uiState.miniPlayerConfig.entryAnimation) {
                    when (uiState.miniPlayerConfig.entryAnimation) {
                        MiniEntryAnimation.SLIDE -> slideInVertically { it / 2 } + fadeIn()
                        MiniEntryAnimation.FADE -> fadeIn()
                        MiniEntryAnimation.SCALE -> scaleIn(initialScale = 0.9f) + fadeIn()
                    }
                }
                val exitTransition = remember(uiState.miniPlayerConfig.entryAnimation) {
                    when (uiState.miniPlayerConfig.entryAnimation) {
                        MiniEntryAnimation.SLIDE -> slideOutVertically { it / 2 } + fadeOut()
                        MiniEntryAnimation.FADE -> fadeOut()
                        MiniEntryAnimation.SCALE -> scaleOut(targetScale = 0.9f) + fadeOut()
                    }
                }

                AnimatedVisibility(
                    visible = hasActiveTrack,
                    enter = enterTransition,
                    exit = exitTransition
                ) {
                    uiState.currentTrack?.let { activeTrack ->
                        ConfigurableMiniPlayer(
                            track = activeTrack,
                            playback = uiState.playback,
                            settings = uiState.settings,
                            config = uiState.miniPlayerConfig,
                            imageLoader = imageLoader,
                            positionFlow = viewModel.playbackPosition,
                            expandProgress = expandProgress,
                            dragHeightPx = dragHeightPx,
                            isForeground = isForeground,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onSkipNext = viewModel::skipToNext,
                            onSkipPrevious = viewModel::skipToPrevious,
                            onExpandRequest = {
                                scope.launch {
                                    expandProgress.animateTo(
                                        1f,
                                        spring(
                                            dampingRatio = 0.88f,
                                            stiffness = 440f
                                        )
                                    )
                                }
                            }
                        )
                    }
                }

                AureliaNavBar(
                    navConfig = uiState.navConfig,
                    selectedDestination = uiState.activeDestination,
                    onDestinationSelected = viewModel::selectDestination
                )
            }
        }

        // Full-Screen Now Playing Sheet
        val currentTrack = uiState.currentTrack
        if (currentTrack != null && isPlayerSheetVisible) {
            FullScreenPlayerSheet(
                track = currentTrack,
                isFavorite = uiState.favoriteIds.contains(currentTrack.id),
                playlists = uiState.playlists,
                eqEnabled = uiState.equalizer.enabled,
                playback = uiState.playback,
                positionFlow = viewModel.playbackPosition,
                settings = uiState.settings,
                imageLoader = imageLoader,
                expandProgress = expandProgress,
                onCollapse = {
                    scope.launch {
                        expandProgress.animateTo(
                            0f,
                            spring(dampingRatio = 0.88f, stiffness = 440f)
                        )
                    }
                },
                onTogglePlayPause = viewModel::togglePlayPause,
                onSeekTo = viewModel::seekTo,
                onSkipNext = viewModel::skipToNext,
                onSkipPrevious = viewModel::skipToPrevious,
                onToggleShuffle = viewModel::toggleShuffle,
                onCycleRepeat = viewModel::cycleRepeatMode,
                onToggleFavorite = { viewModel.toggleFavorite(currentTrack.id) },
                onHideTrack = { viewModel.hideTrack(currentTrack) },
                onAddToPlaylist = { pid -> viewModel.addTrackToPlaylist(pid, currentTrack.id) },
                onCreatePlaylistWithTrack = { name -> viewModel.createPlaylist(name, currentTrack.id) },
                onOpenEqualizer = {
                    scope.launch {
                        expandProgress.animateTo(0f)
                        viewModel.openSettingsSubPage(SettingsSubPage.EQUALIZER)
                    }
                },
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
