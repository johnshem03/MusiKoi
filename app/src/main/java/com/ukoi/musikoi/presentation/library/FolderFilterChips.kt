package com.ukoi.musikoi.presentation.library

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ukoi.musikoi.core.theme.MusiKoiTheme
import com.ukoi.musikoi.core.theme.MusiKoiTypography

@Composable
fun FolderFilterChips(
    folders: List<String>,
    selectedFolder: String,
    onSelectFolder: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MusiKoiTheme.colors

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(folders, key = { it }) { folder ->
            val isSelected = folder == selectedFolder
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) colors.accentSubtle else colors.surface,
                animationSpec = tween(150),
                label = "chipBg"
            )
            val borderColor by animateColorAsState(
                targetValue = if (isSelected) colors.accent else colors.hairline,
                animationSpec = tween(150),
                label = "chipBorder"
            )
            val textColor by animateColorAsState(
                targetValue = if (isSelected) colors.textPrimary else colors.textInactive,
                animationSpec = tween(150),
                label = "chipText"
            )
            val shape = RoundedCornerShape(8.dp)

            Box(
                modifier = Modifier
                    .clip(shape)
                    .background(bgColor, shape)
                    .border(BorderStroke(1.dp, borderColor), shape)
                    .clickable { onSelectFolder(folder) }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = folder,
                    style = MusiKoiTypography.subtitleCompact.copy(
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
