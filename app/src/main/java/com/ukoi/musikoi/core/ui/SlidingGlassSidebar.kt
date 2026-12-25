package com.ukoi.musikoi.core.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ukoi.musikoi.R
import com.ukoi.musikoi.core.theme.MusiKoiTheme
import com.ukoi.musikoi.core.theme.MusiKoiTypography
import com.ukoi.musikoi.domain.model.Track
import com.ukoi.musikoi.presentation.library.AudioSettingsSheet
import com.ukoi.musikoi.presentation.library.AudioSettingsViewModel
import com.ukoi.musikoi.presentation.library.FolderFilterChips
import com.ukoi.musikoi.presentation.library.FreeFormSongList
import com.ukoi.musikoi.presentation.library.QueuePanel
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

private enum class SidebarTab {
    LIBRARY,
    UP_NEXT
}

/**
 * Sliding frosted-glass sidebar powered by Haze 1.5.x blur.
 * Adapts width across portrait, landscape, and split-screen layouts.
 */
@Composable
fun SlidingGlassSidebar(
    isOpen: Boolean,
    hazeState: HazeState,
    tracks: List<Track>,
    upNextQueue: List<Track>,
    currentTrackId: Long?,
    folders: List<String>,
    selectedFolder: String,
    searchQuery: String,
    onSelectFolder: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectTrack: (Track) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    settingsViewModel: AudioSettingsViewModel = hiltViewModel()
) {
    val colors = MusiKoiTheme.colors
    var activeTab by rememberSaveable { mutableStateOf(SidebarTab.LIBRARY) }
    var showAudioSettings by rememberSaveable { mutableStateOf(false) }

    val preferences by settingsViewModel.preferences.collectAsStateWithLifecycle()

    val glassStyle = remember(colors) {
        HazeStyle(
            backgroundColor = colors.canvas,
            blurRadius = 24.dp,
            tint = HazeTint(colors.glassSidebarTint),
            noiseFactor = 0.08f
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth > maxHeight || maxWidth >= 600.dp
        val sidebarWidth = if (isWide) {
            (maxWidth * 0.48f).coerceAtMost(440.dp)
        } else {
            (maxWidth * 0.86f).coerceAtMost(360.dp)
        }

        // Dark scrim behind sidebar
        AnimatedVisibility(
            visible = isOpen,
            enter = fadeIn(animationSpec = tween(220)),
            exit = fadeOut(animationSpec = tween(200))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.scrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
            )
        }

        // Frosted glass panel sliding from left edge
        AnimatedVisibility(
            visible = isOpen,
            enter = slideInHorizontally(
                initialOffsetX = { -it },
                animationSpec = tween(260)
            ),
            exit = slideOutHorizontally(
                targetOffsetX = { -it },
                animationSpec = tween(220)
            )
        ) {
            Row(
                modifier = Modifier
                    .width(sidebarWidth)
                    .fillMaxHeight()
                    .hazeEffect(state = hazeState, style = glassStyle)
                    .pointerInput(onDismiss) {
                        var totalDrag = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { totalDrag = 0f },
                            onHorizontalDrag = { _, dragAmount ->
                                totalDrag += dragAmount
                                if (totalDrag < -72f) {
                                    onDismiss()
                                }
                            }
                        )
                    }
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    SidebarHeader(
                        activeTab = activeTab,
                        onTabSelect = { activeTab = it },
                        onOpenSettings = { showAudioSettings = true },
                        onDismiss = onDismiss
                    )

                    if (activeTab == SidebarTab.LIBRARY) {
                        Spacer(modifier = Modifier.height(10.dp))
                        SidebarSearchBar(
                            query = searchQuery,
                            onQueryChange = onSearchQueryChange
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FolderFilterChips(
                            folders = folders,
                            selectedFolder = selectedFolder,
                            onSelectFolder = onSelectFolder
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FreeFormSongList(
                            tracks = tracks,
                            currentTrackId = currentTrackId,
                            onSelectTrack = onSelectTrack,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(modifier = Modifier.height(6.dp))
                        QueuePanel(
                            queue = upNextQueue,
                            currentTrackId = currentTrackId,
                            onSelectTrack = onSelectTrack,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    SidebarEngineStatusBar(
                        isCrossfadeEnabled = preferences.isCrossfadeEnabled,
                        crossfadeDurationSec = preferences.crossfadeDurationSec,
                        isAutomixEnabled = preferences.isAutomixEnabled,
                        onClick = { showAudioSettings = true }
                    )

                    UkoiFooter()
                }

                // Crisp 1dp right border
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(colors.hairline)
                )
            }
        }

        if (showAudioSettings) {
            AudioSettingsSheet(
                isCrossfadeEnabled = preferences.isCrossfadeEnabled,
                crossfadeDurationSec = preferences.crossfadeDurationSec,
                isAutomixEnabled = preferences.isAutomixEnabled,
                onToggleCrossfade = settingsViewModel::toggleCrossfade,
                onCrossfadeDurationChange = settingsViewModel::setCrossfadeDurationSec,
                onToggleAutomix = settingsViewModel::toggleAutomix,
                onDismiss = { showAudioSettings = false }
            )
        }
    }
}

@Composable
private fun SidebarEngineStatusBar(
    isCrossfadeEnabled: Boolean,
    crossfadeDurationSec: Int,
    isAutomixEnabled: Boolean,
    onClick: () -> Unit
) {
    val colors = MusiKoiTheme.colors
    val shape = RoundedCornerShape(8.dp)
    val anyActive = isCrossfadeEnabled || isAutomixEnabled

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(shape)
            .background(colors.surface, shape)
            .border(BorderStroke(1.dp, colors.hairline), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Crossfade & Automix",
                style = MusiKoiTypography.subtitleCompact.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = if (anyActive) colors.textPrimary else colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = buildString {
                    append(if (isCrossfadeEnabled) "Crossfade ${crossfadeDurationSec}s" else "Crossfade Off")
                    append(" · ")
                    append(if (isAutomixEnabled) "Automix On" else "Automix Off")
                },
                style = MusiKoiTypography.timestampMono.copy(fontSize = 10.sp),
                color = colors.textInactive,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = if (isCrossfadeEnabled) "${crossfadeDurationSec}s" else if (isAutomixEnabled) "AUTO" else "OFF",
            style = MusiKoiTypography.badgeLabel,
            color = if (anyActive) colors.textPrimary else colors.textSecondary,
            modifier = Modifier
                .background(
                    color = if (anyActive) colors.accent else colors.elevatedSurface,
                    shape = RoundedCornerShape(4.dp)
                )
                .padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun SidebarHeader(
    activeTab: SidebarTab,
    onTabSelect: (SidebarTab) -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MusiKoiTheme.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 12.dp, top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(18.dp)
                    .background(colors.accent, RoundedCornerShape(2.dp))
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "MusiKoi",
                style = MusiKoiTypography.titleCompact.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = colors.textPrimary
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            SidebarTabSwitch(
                activeTab = activeTab,
                onTabSelect = onTabSelect
            )
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surface)
                    .border(BorderStroke(1.dp, colors.hairline), RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenSettings),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = GriddyIcons.Sliders,
                    contentDescription = "Audio & Vocal Settings",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surface)
                    .border(BorderStroke(1.dp, colors.hairline), RoundedCornerShape(8.dp))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = GriddyIcons.Close,
                    contentDescription = stringResource(R.string.cd_close_sidebar),
                    tint = colors.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun SidebarTabSwitch(
    activeTab: SidebarTab,
    onTabSelect: (SidebarTab) -> Unit
) {
    val colors = MusiKoiTheme.colors
    val containerShape = RoundedCornerShape(8.dp)

    Row(
        modifier = Modifier
            .clip(containerShape)
            .background(colors.surface, containerShape)
            .border(BorderStroke(1.dp, colors.hairline), containerShape)
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        SidebarTabChip(
            label = "Library",
            isSelected = activeTab == SidebarTab.LIBRARY,
            onClick = { onTabSelect(SidebarTab.LIBRARY) }
        )
        SidebarTabChip(
            label = "Up Next",
            isSelected = activeTab == SidebarTab.UP_NEXT,
            onClick = { onTabSelect(SidebarTab.UP_NEXT) }
        )
    }
}

@Composable
private fun SidebarTabChip(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val colors = MusiKoiTheme.colors
    val shape = RoundedCornerShape(6.dp)

    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (isSelected) colors.accent else colors.surface, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MusiKoiTypography.subtitleCompact.copy(
                fontSize = 11.sp,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (isSelected) colors.textPrimary else colors.textInactive
        )
    }
}

@Composable
private fun SidebarSearchBar(
    query: String,
    onQueryChange: (String) -> Unit
) {
    val colors = MusiKoiTheme.colors
    val shape = RoundedCornerShape(10.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(shape)
            .background(colors.surface, shape)
            .border(BorderStroke(1.dp, colors.hairline), shape)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = GriddyIcons.Search,
            contentDescription = null,
            tint = colors.textInactive,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = "Search title, artist, or folder…",
                    style = MusiKoiTypography.subtitleCompact,
                    color = colors.textInactive
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MusiKoiTypography.subtitleCompact.copy(
                    color = colors.textPrimary,
                    fontSize = 13.sp
                ),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (query.isNotEmpty()) {
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = GriddyIcons.Close,
                contentDescription = stringResource(R.string.cd_clear_search),
                tint = colors.textSecondary,
                modifier = Modifier
                    .size(15.dp)
                    .clickable { onQueryChange("") }
            )
        }
    }
}
