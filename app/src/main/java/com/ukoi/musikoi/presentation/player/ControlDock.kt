package com.ukoi.musikoi.presentation.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ukoi.musikoi.R
import com.ukoi.musikoi.core.theme.MusiKoiTheme
import com.ukoi.musikoi.core.theme.MusiKoiTypography
import com.ukoi.musikoi.core.ui.GriddyIcons
import com.ukoi.musikoi.core.ui.TactileModeButton
import com.ukoi.musikoi.core.ui.TactilePlayPauseButton
import com.ukoi.musikoi.core.ui.TactileTransportButton
import com.ukoi.musikoi.domain.model.PlaybackState
import com.ukoi.musikoi.domain.model.RepeatMode
import com.ukoi.musikoi.domain.model.formatDurationMs

/**
 * Bottom 20% Precision Control Dock in Matte Charcoal (#1A1A1E) with hairline border (#2A2A30).
 */
@Composable
fun ControlDock(
    state: PlaybackState,
    onSeekTo: (Long) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSkipNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleCrossfade: () -> Unit,
    onLongPressCrossfade: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MusiKoiTheme.colors

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
            .navigationBarsPadding()
    ) {
        HorizontalDivider(thickness = 1.dp, color = colors.hairline)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.SpaceEvenly
        ) {
            PrecisionSeekBar(
                positionMs = state.positionMs,
                durationMs = state.durationMs,
                onSeekTo = onSeekTo
            )

            // Primary Core Playback Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TactileTransportButton(
                    icon = GriddyIcons.SkipPrevious,
                    contentDescription = stringResource(R.string.cd_previous),
                    onClick = onSkipPrevious
                )

                TactilePlayPauseButton(
                    isPlaying = state.isPlaying,
                    onClick = onTogglePlayPause,
                    playDescription = stringResource(R.string.cd_play),
                    pauseDescription = stringResource(R.string.cd_pause)
                )

                TactileTransportButton(
                    icon = GriddyIcons.SkipNext,
                    contentDescription = stringResource(R.string.cd_next),
                    onClick = onSkipNext
                )
            }

            // Secondary Queue & Playback Modes
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TactileModeButton(
                    icon = GriddyIcons.Shuffle,
                    contentDescription = stringResource(R.string.cd_shuffle),
                    isActive = state.isShuffleEnabled,
                    onClick = onToggleShuffle
                )

                TactileModeButton(
                    icon = if (state.repeatMode == RepeatMode.ONE) {
                        GriddyIcons.RepeatOne
                    } else {
                        GriddyIcons.Repeat
                    },
                    contentDescription = stringResource(R.string.cd_repeat),
                    isActive = state.repeatMode != RepeatMode.OFF,
                    badgeText = when (state.repeatMode) {
                        RepeatMode.ONE -> "1"
                        RepeatMode.ALL -> "ALL"
                        RepeatMode.OFF -> null
                    },
                    onClick = onCycleRepeat
                )

                TactileModeButton(
                    icon = GriddyIcons.Crossfade,
                    contentDescription = stringResource(R.string.cd_crossfade),
                    isActive = state.isCrossfadeEnabled,
                    badgeText = if (state.isCrossfadeEnabled) "${state.crossfadeDurationSec}s" else null,
                    onClick = onToggleCrossfade,
                    onLongClick = onLongPressCrossfade
                )
            }
        }
    }
}

@Composable
private fun PrecisionSeekBar(
    positionMs: Long,
    durationMs: Long,
    onSeekTo: (Long) -> Unit
) {
    val colors = MusiKoiTheme.colors
    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(0f) }

    val playbackProgress = if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val activeProgress = if (isDragging) dragProgress else playbackProgress
    val displayedPositionMs = if (isDragging) {
        (dragProgress * durationMs).toLong()
    } else {
        positionMs
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = formatDurationMs(displayedPositionMs),
            style = MusiKoiTypography.timestampMono,
            color = colors.textSecondary,
            modifier = Modifier.widthIn(min = 38.dp),
            textAlign = TextAlign.Start
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .height(22.dp)
                .pointerInput(durationMs) {
                    detectTapGestures { offset ->
                        if (durationMs > 0L && size.width > 0) {
                            val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            onSeekTo((ratio * durationMs).toLong())
                        }
                    }
                }
                .pointerInput(durationMs) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            if (size.width > 0) {
                                dragProgress = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            }
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            if (size.width > 0) {
                                dragProgress = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            }
                        },
                        onDragEnd = {
                            if (durationMs > 0L) {
                                onSeekTo((dragProgress * durationMs).toLong())
                            }
                            isDragging = false
                        },
                        onDragCancel = {
                            isDragging = false
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
            ) {
                val trackHeight = 2.5.dp.toPx()
                val centerY = size.height / 2f
                val trackTop = centerY - trackHeight / 2f
                val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)

                // Inactive track (#2A2A30)
                drawRoundRect(
                    color = colors.hairline,
                    topLeft = Offset(0f, trackTop),
                    size = Size(size.width, trackHeight),
                    cornerRadius = corner
                )

                val fillWidth = (size.width * activeProgress).coerceIn(0f, size.width)

                // Active Hot Rod Red track (#D90429)
                if (fillWidth > 0f) {
                    drawRoundRect(
                        color = colors.accent,
                        topLeft = Offset(0f, trackTop),
                        size = Size(fillWidth, trackHeight),
                        cornerRadius = corner
                    )
                }

                // Glowing Racing Red playhead dot (#FF2A2A)
                val dotCenter = Offset(fillWidth, centerY)
                val haloRadius = if (isDragging) 11.dp.toPx() else 8.dp.toPx()
                val dotRadius = if (isDragging) 5.5.dp.toPx() else 4.2.dp.toPx()

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.accentGlow.copy(alpha = 0.55f),
                            Color.Transparent
                        ),
                        center = dotCenter,
                        radius = haloRadius
                    ),
                    radius = haloRadius,
                    center = dotCenter
                )
                drawCircle(
                    color = colors.accentGlow,
                    radius = dotRadius,
                    center = dotCenter
                )
            }
        }

        Text(
            text = formatDurationMs(durationMs),
            style = MusiKoiTypography.timestampMono,
            color = colors.textInactive,
            modifier = Modifier.widthIn(min = 38.dp),
            textAlign = TextAlign.End
        )
    }
}
