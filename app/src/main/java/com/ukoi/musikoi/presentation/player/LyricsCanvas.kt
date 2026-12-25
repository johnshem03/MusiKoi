package com.ukoi.musikoi.presentation.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ukoi.musikoi.R
import com.ukoi.musikoi.core.theme.MusiKoiTheme
import com.ukoi.musikoi.core.theme.MusiKoiTypography
import com.ukoi.musikoi.core.ui.GriddyIcons
import com.ukoi.musikoi.domain.model.LyricLine
import com.ukoi.musikoi.domain.model.Track

/**
 * Top 80% synced lyrics canvas in Matte Black (#111113).
 * Features auto-centering active lyric with Hot Rod Red (#D90429) left bar,
 * tap-to-seek on timestamped lines, and long-press manual query hook.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LyricsCanvas(
    currentTrack: Track?,
    lyrics: List<LyricLine>,
    activeLyricIndex: Int,
    onLyricTap: (Long) -> Unit,
    onLongPressCanvas: () -> Unit,
    onOpenSidebar: () -> Unit,
    modifier: Modifier = Modifier,
    isLoadingLyrics: Boolean = false,
    lyricsSourceLabel: String? = null
) {
    val colors = MusiKoiTheme.colors
    val listState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current
    val hasSyncedLines = remember(lyrics) { lyrics.any { it.isSynced } }

    LaunchedEffect(activeLyricIndex, lyrics.size) {
        if (activeLyricIndex in lyrics.indices) {
            val viewportHeight = listState.layoutInfo.viewportSize.height
            if (viewportHeight > 0) {
                listState.animateScrollToItem(
                    index = activeLyricIndex,
                    scrollOffset = -(viewportHeight / 3)
                )
            } else {
                listState.animateScrollToItem((activeLyricIndex - 2).coerceAtLeast(0))
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
            .statusBarsPadding()
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPressCanvas()
                }
            )
    ) {
        // Minimal top pill/handle + whisper track metadata
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val handleShape = RoundedCornerShape(10.dp)
            Row(
                modifier = Modifier
                    .clip(handleShape)
                    .background(colors.surface, handleShape)
                    .border(BorderStroke(1.dp, colors.hairline), handleShape)
                    .clickable(onClick = onOpenSidebar)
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

            if (currentTrack != null) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 14.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = currentTrack.title,
                        style = MusiKoiTypography.titleCompact,
                        color = colors.textPrimary.copy(alpha = 0.9f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = if (!lyricsSourceLabel.isNullOrBlank()) {
                        "${currentTrack.artist}  ·  $lyricsSourceLabel"
                    } else {
                        currentTrack.artist
                    }
                    Text(
                        text = subtitle,
                        style = MusiKoiTypography.subtitleCompact,
                        color = colors.textInactive,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (lyrics.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = currentTrack?.title ?: "MusiKoi",
                        style = MusiKoiTypography.lyricActive,
                        color = colors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = when {
                            isLoadingLyrics -> "Matching synced lyrics…"
                            lyricsSourceLabel == "Instrumental" -> "Instrumental track — long-press to search"
                            else -> "No lyrics matched — long-press to search manually"
                        },
                        style = MusiKoiTypography.subtitleCompact,
                        color = colors.textInactive
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 24.dp,
                    end = 24.dp,
                    top = 48.dp,
                    bottom = 96.dp
                ),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                itemsIndexed(
                    items = lyrics,
                    key = { index, line -> "${index}_${line.timestampMs ?: -1L}" }
                ) { index, line ->
                    val isActive = hasSyncedLines && index == activeLyricIndex
                    LyricLineRow(
                        line = line,
                        isActive = isActive,
                        isUnsyncedMode = !hasSyncedLines,
                        onTap = {
                            val ts = line.timestampMs
                            if (ts != null) onLyricTap(ts)
                        },
                        onLongPress = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPressCanvas()
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LyricLineRow(
    line: LyricLine,
    isActive: Boolean,
    isUnsyncedMode: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    val colors = MusiKoiTheme.colors

    val scale by animateFloatAsState(
        targetValue = if (isActive) 1.0f else if (isUnsyncedMode) 0.98f else 0.94f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "lyricScale"
    )
    val textColor by animateColorAsState(
        targetValue = when {
            isActive -> colors.textPrimary
            isUnsyncedMode -> colors.textPrimary.copy(alpha = 0.86f)
            else -> colors.textInactive
        },
        animationSpec = tween(200),
        label = "lyricColor"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0.5f)
            }
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onTap,
                onLongClick = onLongPress
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isActive) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(26.dp)
                    .background(colors.accent, RoundedCornerShape(2.dp))
            )
            Spacer(modifier = Modifier.width(12.dp))
        } else {
            Spacer(modifier = Modifier.width(15.dp))
        }

        Text(
            text = line.text,
            style = if (isActive) MusiKoiTypography.lyricActive else MusiKoiTypography.lyricInactive,
            color = textColor
        )
    }
}
