package com.ukoi.musikoi.presentation.player

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.ukoi.musikoi.core.theme.MusiKoiTheme
import com.ukoi.musikoi.core.theme.MusiKoiTypography
import com.ukoi.musikoi.core.ui.GriddyIcons

fun requiredAudioPermission(): String {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
}

fun hasAudioReadPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(
        context,
        requiredAudioPermission()
    ) == PackageManager.PERMISSION_GRANTED
}

@Composable
fun AudioPermissionCard(
    showSettingsAction: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MusiKoiTheme.colors
    val cardShape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier
            .widthIn(max = 400.dp)
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .clip(cardShape)
            .background(colors.surface, cardShape)
            .border(BorderStroke(1.dp, colors.hairline), cardShape)
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(20.dp)
                    .background(colors.accent, RoundedCornerShape(2.dp))
            )
            Spacer(modifier = Modifier.width(10.dp))
            Icon(
                imageVector = GriddyIcons.MusicNote,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Read-Only Music Access",
                style = MusiKoiTypography.titleCompact.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = colors.textPrimary
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "MusiKoi scans strictly inside your Music/ folder (including subfolders) with read-only audio permission. Zero telemetry, zero external storage sweep.",
            style = MusiKoiTypography.subtitleCompact.copy(lineHeight = 18.sp),
            color = colors.textSecondary
        )

        Spacer(modifier = Modifier.height(16.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val primaryShape = RoundedCornerShape(10.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(primaryShape)
                    .background(colors.accent, primaryShape)
                    .clickable(onClick = onRequestPermission)
                    .padding(vertical = 11.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Grant Music Access",
                    style = MusiKoiTypography.titleCompact.copy(fontSize = 13.sp),
                    color = colors.textPrimary
                )
            }

            if (showSettingsAction) {
                val secondaryShape = RoundedCornerShape(10.dp)
                Box(
                    modifier = Modifier
                        .clip(secondaryShape)
                        .background(colors.elevatedSurface, secondaryShape)
                        .border(BorderStroke(1.dp, colors.hairline), secondaryShape)
                        .clickable(onClick = onOpenSettings)
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Settings",
                        style = MusiKoiTypography.titleCompact.copy(fontSize = 13.sp),
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyLibraryOverlay(
    isScanning: Boolean,
    onRescan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MusiKoiTheme.colors
    val cardShape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier
            .widthIn(max = 380.dp)
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .clip(cardShape)
            .background(colors.surface, cardShape)
            .border(BorderStroke(1.dp, colors.hairline), cardShape)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = GriddyIcons.MusicNote,
            contentDescription = null,
            tint = colors.accent,
            modifier = Modifier.size(26.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = if (isScanning) "Scanning Music/…" else "No audio files found in Music/",
            style = MusiKoiTypography.titleCompact.copy(fontSize = 15.sp),
            color = colors.textPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Supported: .mp3, .flac, .m4a, .wav, .ogg, .opus",
            style = MusiKoiTypography.timestampMono,
            color = colors.textInactive
        )
        Spacer(modifier = Modifier.height(14.dp))

        val buttonShape = RoundedCornerShape(10.dp)
        Box(
            modifier = Modifier
                .clip(buttonShape)
                .background(colors.elevatedSurface, buttonShape)
                .border(BorderStroke(1.dp, colors.accent.copy(alpha = 0.6f)), buttonShape)
                .clickable(enabled = !isScanning, onClick = onRescan)
                .padding(horizontal = 18.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (isScanning) "Scanning…" else "Rescan Music/",
                style = MusiKoiTypography.titleCompact.copy(fontSize = 13.sp),
                color = colors.textPrimary
            )
        }
    }
}
