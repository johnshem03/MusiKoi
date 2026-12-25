package com.ukoi.musikoi.presentation.player

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ukoi.musikoi.R
import com.ukoi.musikoi.core.theme.MusiKoiTheme
import com.ukoi.musikoi.core.theme.MusiKoiTypography
import com.ukoi.musikoi.core.ui.GriddyIcons
import com.ukoi.musikoi.core.ui.SlidingGlassSidebar
import com.ukoi.musikoi.presentation.MainViewModel
import com.ukoi.musikoi.presentation.library.AudioSettingsSheet
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.delay

/**
 * Root player screen enforcing the strict 80/20 viewport split:
 * - Top 80%: Full-bleed Matte Black Synced Lyrics Canvas
 * - Bottom 20%: Precision Control Dock
 * Overlaid by the frosted-glass SlidingGlassSidebar via Haze.
 */
@Composable
fun PlayerScreen(
    viewModel: MainViewModel = hiltViewModel()
) {
    val colors = MusiKoiTheme.colors
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val filteredTracks by viewModel.filteredTracks.collectAsStateWithLifecycle()
    val hasAudioPermission by viewModel.hasAudioPermission.collectAsStateWithLifecycle()
    val isScanningLibrary by viewModel.isScanningLibrary.collectAsStateWithLifecycle()
    val isLoadingLyrics by viewModel.isLoadingLyrics.collectAsStateWithLifecycle()
    val lyricsSourceLabel by viewModel.lyricsSourceLabel.collectAsStateWithLifecycle()
    val isManualLyricsDialogOpen by viewModel.isManualLyricsDialogOpen.collectAsStateWithLifecycle()
    val isAudioSettingsSheetOpen by viewModel.isAudioSettingsSheetOpen.collectAsStateWithLifecycle()
    val hazeState = remember { HazeState() }

    var hasDeniedPermissionOnce by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            hasDeniedPermissionOnce = true
        }
        viewModel.syncAudioPermission(granted)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.syncAudioPermission(hasAudioReadPermission(context))
    }

    LaunchedEffect(state.statusMessage) {
        if (state.statusMessage != null) {
            delay(2200L)
            viewModel.clearStatusMessage()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        // Strict 80/20 Viewport Split + bass edge glow wrapped as Haze blur source
        Box(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(state = hazeState)
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
            Box(
                modifier = Modifier
                    .weight(0.80f)
                    .fillMaxWidth()
            ) {
                if (hasAudioPermission && state.tracks.isNotEmpty()) {
                    LyricsCanvas(
                        currentTrack = state.currentTrack,
                        lyrics = state.lyrics,
                        activeLyricIndex = state.activeLyricIndex,
                        onLyricTap = viewModel::seekTo,
                        onLongPressCanvas = viewModel::onLyricsLongPress,
                        onOpenSidebar = { viewModel.setSidebarOpen(true) },
                        modifier = Modifier.fillMaxSize(),
                        isLoadingLyrics = isLoadingLyrics,
                        lyricsSourceLabel = lyricsSourceLabel
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(colors.canvas)
                            .statusBarsPadding()
                    ) {
                        val handleShape = RoundedCornerShape(10.dp)
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                .clip(handleShape)
                                .background(colors.surface, handleShape)
                                .border(BorderStroke(1.dp, colors.hairline), handleShape)
                                .clickable { viewModel.setSidebarOpen(true) }
                                .padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = GriddyIcons.SidebarHandle,
                                contentDescription = stringResource(R.string.cd_open_sidebar),
                                tint = colors.textPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(7.dp))
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(colors.accent, RoundedCornerShape(3.dp))
                            )
                        }

                        if (!hasAudioPermission) {
                            AudioPermissionCard(
                                showSettingsAction = hasDeniedPermissionOnce,
                                onRequestPermission = {
                                    permissionLauncher.launch(requiredAudioPermission())
                                },
                                onOpenSettings = {
                                    val settingsIntent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", context.packageName, null)
                                    )
                                    context.startActivity(settingsIntent)
                                },
                                modifier = Modifier.align(Alignment.Center)
                            )
                        } else {
                            EmptyLibraryOverlay(
                                isScanning = isScanningLibrary,
                                onRescan = viewModel::scanLibrary,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    }
                }
            }

            ControlDock(
                state = state,
                onSeekTo = viewModel::seekTo,
                onTogglePlayPause = viewModel::togglePlayPause,
                onSkipPrevious = viewModel::skipPrevious,
                onSkipNext = viewModel::skipNext,
                onToggleShuffle = viewModel::toggleShuffle,
                onCycleRepeat = viewModel::cycleRepeatMode,
                onToggleCrossfade = viewModel::toggleCrossfade,
                onLongPressCrossfade = viewModel::onCrossfadeLongPress,
                    modifier = Modifier
                        .weight(0.20f)
                        .fillMaxWidth()
                )
            }

            BassEdgeGlowOverlay(
                sampleBass = viewModel::sampleBassFrame,
                isPlaying = state.isPlaying,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Left-edge swipe gesture strip to slide open the glass sidebar
        if (!state.isSidebarOpen) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(24.dp)
                    .fillMaxHeight()
                    .pointerInput(Unit) {
                        var totalDrag = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { totalDrag = 0f },
                            onHorizontalDrag = { _, dragAmount ->
                                totalDrag += dragAmount
                                if (totalDrag > 48f) {
                                    viewModel.setSidebarOpen(true)
                                }
                            }
                        )
                    }
            )
        }

        // Sliding Frosted Glass Sidebar
        SlidingGlassSidebar(
            isOpen = state.isSidebarOpen,
            hazeState = hazeState,
            tracks = filteredTracks,
            upNextQueue = state.upNextQueue,
            currentTrackId = state.currentTrack?.id,
            folders = state.folders,
            selectedFolder = state.selectedFolder,
            searchQuery = state.searchQuery,
            onSelectFolder = viewModel::selectFolder,
            onSearchQueryChange = viewModel::updateSearchQuery,
            onSelectTrack = viewModel::selectTrack,
            onDismiss = { viewModel.setSidebarOpen(false) }
        )

        val dialogTrack = state.currentTrack
        if (isManualLyricsDialogOpen && dialogTrack != null) {
            ManualLyricsDialog(
                track = dialogTrack,
                isSearching = isLoadingLyrics,
                onDismiss = viewModel::dismissManualLyricsDialog,
                onSearch = viewModel::submitManualLyricsSearch
            )
        }

        if (isAudioSettingsSheetOpen) {
            AudioSettingsSheet(
                isCrossfadeEnabled = state.isCrossfadeEnabled,
                crossfadeDurationSec = state.crossfadeDurationSec,
                isAutomixEnabled = state.isAutomixEnabled,
                onToggleCrossfade = viewModel::toggleCrossfade,
                onCrossfadeDurationChange = viewModel::setCrossfadeDurationSec,
                onToggleAutomix = viewModel::toggleAutomix,
                onDismiss = viewModel::dismissAudioSettingsSheet
            )
        }

        // Minimal transient matte status pill
        AnimatedVisibility(
            visible = state.statusMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 56.dp)
        ) {
            val pillShape = RoundedCornerShape(8.dp)
            Box(
                modifier = Modifier
                    .background(colors.elevatedSurface, pillShape)
                    .border(BorderStroke(1.dp, colors.accent.copy(alpha = 0.6f)), pillShape)
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(
                    text = state.statusMessage.orEmpty(),
                    style = MusiKoiTypography.subtitleCompact,
                    color = colors.textPrimary
                )
            }
        }
    }
}
