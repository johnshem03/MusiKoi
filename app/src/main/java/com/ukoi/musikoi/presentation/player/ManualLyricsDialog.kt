package com.ukoi.musikoi.presentation.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.ukoi.musikoi.core.security.InputSanitizer
import com.ukoi.musikoi.core.theme.MusiKoiTheme
import com.ukoi.musikoi.core.theme.MusiKoiTypography
import com.ukoi.musikoi.domain.model.Track

@Composable
fun ManualLyricsDialog(
    track: Track,
    isSearching: Boolean,
    onDismiss: () -> Unit,
    onSearch: (title: String, artist: String, album: String) -> Unit
) {
    val colors = MusiKoiTheme.colors
    val initial = remember(track.id) { InputSanitizer.parseTrackMetadata(track) }

    var title by rememberSaveable(track.id) { mutableStateOf(initial.title) }
    var artist by rememberSaveable(track.id) { mutableStateOf(initial.artist) }
    var album by rememberSaveable(track.id) { mutableStateOf(initial.album) }

    Dialog(onDismissRequest = { if (!isSearching) onDismiss() }) {
        val dialogShape = RoundedCornerShape(14.dp)

        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(dialogShape)
                .background(colors.surface, dialogShape)
                .border(BorderStroke(1.dp, colors.hairline), dialogShape)
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(18.dp)
                            .background(colors.accent, RoundedCornerShape(2.dp))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Manual Lyrics Match",
                        style = MusiKoiTypography.titleCompact.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = colors.textPrimary
                    )
                }

                Text(
                    text = track.formattedDuration,
                    style = MusiKoiTypography.timestampMono,
                    color = colors.accent,
                    modifier = Modifier
                        .background(colors.accentSubtle, RoundedCornerShape(5.dp))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Refine query to match synced lyrics via LRCLIB",
                style = MusiKoiTypography.subtitleCompact,
                color = colors.textInactive
            )

            Spacer(modifier = Modifier.height(14.dp))

            MatteInputField(
                label = "Song Title",
                value = title,
                placeholder = "Required track title",
                onValueChange = { title = it }
            )

            Spacer(modifier = Modifier.height(10.dp))

            MatteInputField(
                label = "Artist",
                value = artist,
                placeholder = "Optional artist name",
                onValueChange = { artist = it }
            )

            Spacer(modifier = Modifier.height(10.dp))

            MatteInputField(
                label = "Album",
                value = album,
                placeholder = "Optional album name",
                onValueChange = { album = it }
            )

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val cancelShape = RoundedCornerShape(10.dp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(cancelShape)
                        .background(colors.elevatedSurface, cancelShape)
                        .border(BorderStroke(1.dp, colors.hairline), cancelShape)
                        .clickable(enabled = !isSearching, onClick = onDismiss)
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Cancel",
                        style = MusiKoiTypography.titleCompact.copy(fontSize = 13.sp),
                        color = colors.textSecondary
                    )
                }

                val canSubmit = title.isNotBlank() && !isSearching
                val submitShape = RoundedCornerShape(10.dp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(submitShape)
                        .background(
                            color = if (canSubmit) colors.accent else colors.accent.copy(alpha = 0.45f),
                            shape = submitShape
                        )
                        .clickable(enabled = canSubmit) {
                            onSearch(title, artist, album)
                        }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isSearching) "Searching…" else "Fetch Lyrics",
                        style = MusiKoiTypography.titleCompact.copy(fontSize = 13.sp),
                        color = colors.textPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun MatteInputField(
    label: String,
    value: String,
    placeholder: String,
    onValueChange: (String) -> Unit
) {
    val colors = MusiKoiTheme.colors
    val fieldShape = RoundedCornerShape(9.dp)

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MusiKoiTypography.subtitleCompact.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            ),
            color = colors.textSecondary
        )
        Spacer(modifier = Modifier.height(5.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(fieldShape)
                .background(colors.canvas, fieldShape)
                .border(BorderStroke(1.dp, colors.hairline), fieldShape)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MusiKoiTypography.subtitleCompact,
                    color = colors.textInactive
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MusiKoiTypography.subtitleCompact.copy(
                    color = colors.textPrimary,
                    fontSize = 13.sp
                ),
                cursorBrush = SolidColor(colors.accent),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
