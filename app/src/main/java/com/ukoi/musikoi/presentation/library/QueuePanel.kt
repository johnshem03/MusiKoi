package com.ukoi.musikoi.presentation.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ukoi.musikoi.core.theme.MusiKoiTheme
import com.ukoi.musikoi.core.theme.MusiKoiTypography
import com.ukoi.musikoi.core.ui.GriddyIcons
import com.ukoi.musikoi.domain.model.Track
import java.util.Locale

@Composable
fun QueuePanel(
    queue: List<Track>,
    currentTrackId: Long?,
    onSelectTrack: (Track) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MusiKoiTheme.colors

    if (queue.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = GriddyIcons.Queue,
                    contentDescription = null,
                    tint = colors.textInactive,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Up-Next Queue is empty",
                    style = MusiKoiTypography.titleCompact,
                    color = colors.textSecondary
                )
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        itemsIndexed(queue, key = { index, track -> "${track.id}_$index" }) { index, track ->
            val isActive = track.id == currentTrackId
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
                            color = if (isActive) colors.accent.copy(alpha = 0.55f) else colors.hairline
                        ),
                        shape = shape
                    )
                    .clickable { onSelectTrack(track) }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = String.format(Locale.US, "%02d", index + 1),
                    style = MusiKoiTypography.timestampMono,
                    color = if (isActive) colors.accent else colors.textInactive,
                    modifier = Modifier.width(24.dp)
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MusiKoiTypography.titleCompact,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = track.artist,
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
                    color = if (isActive) colors.accent else colors.textInactive
                )
            }
        }
    }
}
