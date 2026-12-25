package com.ukoi.musikoi.presentation.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ukoi.musikoi.core.theme.MusiKoiTheme
import com.ukoi.musikoi.core.theme.MusiKoiTypography
import com.ukoi.musikoi.core.ui.GriddyIcons
import com.ukoi.musikoi.domain.model.Track

/**
 * Responsive Matte Black free-form song list that adapts between 1-column portrait
 * and 2-column landscape/wide layouts.
 */
@Composable
fun FreeFormSongList(
    tracks: List<Track>,
    currentTrackId: Long?,
    onSelectTrack: (Track) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MusiKoiTheme.colors

    if (tracks.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = GriddyIcons.MusicNote,
                    contentDescription = null,
                    tint = colors.textInactive,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "No matching tracks in Music/",
                    style = MusiKoiTypography.titleCompact,
                    color = colors.textSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Try another folder chip or search term",
                    style = MusiKoiTypography.subtitleCompact,
                    color = colors.textInactive
                )
            }
        }
        return
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val columnCount = if (maxWidth >= 380.dp) 2 else 1

        LazyVerticalGrid(
            columns = GridCells.Fixed(columnCount),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(tracks, key = { it.id }) { track ->
                SongCardItem(
                    track = track,
                    isActive = track.id == currentTrackId,
                    onClick = { onSelectTrack(track) }
                )
            }
        }
    }
}

@Composable
private fun SongCardItem(
    track: Track,
    isActive: Boolean,
    onClick: () -> Unit
) {
    val colors = MusiKoiTheme.colors
    val shape = RoundedCornerShape(10.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                color = if (isActive) colors.elevatedSurface else colors.surface,
                shape = shape
            )
            .border(
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isActive) colors.accent.copy(alpha = 0.5f) else colors.hairline
                ),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isActive) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(30.dp)
                    .drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    colors.accentGlow.copy(alpha = 0.45f),
                                    Color.Transparent
                                ),
                                center = Offset(size.width / 2f, size.height / 2f),
                                radius = size.height * 0.75f
                            )
                        )
                    }
                    .background(colors.accent, RoundedCornerShape(2.dp))
            )
            Spacer(modifier = Modifier.width(10.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MusiKoiTypography.titleCompact,
                color = if (isActive) colors.textPrimary else colors.textPrimary.copy(alpha = 0.92f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${track.artist}  ·  ${track.folderName}",
                style = MusiKoiTypography.subtitleCompact,
                color = if (isActive) colors.textSecondary else colors.textInactive,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Text(
            text = track.formattedDuration,
            style = MusiKoiTypography.timestampMono,
            color = if (isActive) colors.accent else colors.textInactive,
            modifier = Modifier
                .background(
                    color = if (isActive) colors.accentSubtle else colors.canvas,
                    shape = RoundedCornerShape(5.dp)
                )
                .padding(horizontal = 6.dp, vertical = 3.dp)
        )
    }
}
