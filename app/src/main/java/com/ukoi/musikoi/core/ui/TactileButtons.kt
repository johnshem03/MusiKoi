package com.ukoi.musikoi.core.ui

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
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ukoi.musikoi.core.theme.MusiKoiTheme
import com.ukoi.musikoi.core.theme.MusiKoiTypography

/**
 * Tactile focal Play/Pause button inspired by cssbuttons.io with recessed press physics
 * and subtle Hot Rod Red / Racing Red outer glow.
 */
@Composable
fun TactilePlayPauseButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    playDescription: String,
    pauseDescription: String,
    modifier: Modifier = Modifier
) {
    val colors = MusiKoiTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "playPauseScale"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.55f
            isPlaying -> 0.36f
            else -> 0.16f
        },
        animationSpec = tween(180),
        label = "playPauseGlow"
    )

    val shape = CircleShape
    val bezelBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isPressed) 0.08f else 0.24f),
            colors.accent.copy(alpha = 0.4f),
            Color.Black.copy(alpha = 0.35f)
        )
    )

    Box(
        modifier = modifier
            .size(56.dp)
            .scale(scale)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            colors.accentGlow.copy(alpha = glowAlpha),
                            Color.Transparent
                        ),
                        radius = size.minDimension * 0.78f
                    ),
                    radius = size.minDimension * 0.78f
                )
            }
            .clip(shape)
            .background(
                brush = Brush.verticalGradient(
                    colors = if (isPressed) {
                        listOf(colors.accent.copy(alpha = 0.88f), colors.accent)
                    } else {
                        listOf(colors.accentGlow.copy(alpha = 0.92f), colors.accent)
                    }
                ),
                shape = shape
            )
            .border(BorderStroke(1.dp, bezelBrush), shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = if (isPlaying) pauseDescription else playDescription
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isPlaying) GriddyIcons.Pause else GriddyIcons.Play,
            contentDescription = if (isPlaying) pauseDescription else playDescription,
            tint = colors.textPrimary,
            modifier = Modifier
                .size(24.dp)
                .offset(x = if (isPlaying) 0.dp else 1.dp)
        )
    }
}

/**
 * Primary matte transport button (Skip Previous / Skip Next) with recessed press state
 * and crisp 1dp bevel border.
 */
@Composable
fun TactileTransportButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MusiKoiTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "transportScale"
    )
    val surfaceColor by animateColorAsState(
        targetValue = if (isPressed) colors.elevatedSurface else colors.surface,
        animationSpec = tween(120),
        label = "transportBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isPressed) colors.accent.copy(alpha = 0.55f) else colors.hairline,
        animationSpec = tween(120),
        label = "transportBorder"
    )

    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier = modifier
            .size(46.dp)
            .scale(scale)
            .clip(shape)
            .background(surfaceColor, shape)
            .border(BorderStroke(1.dp, borderColor), shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = colors.textPrimary,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * Compact secondary playback mode toggle (Shuffle, Repeat, Crossfade, Vocal Remover).
 * Supports both tap and optional long-press with a >= 44dp accessible touch target.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TactileModeButton(
    icon: ImageVector,
    contentDescription: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeText: String? = null,
    onLongClick: (() -> Unit)? = null
) {
    val colors = MusiKoiTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "modeScale"
    )
    val iconTint by animateColorAsState(
        targetValue = if (isActive) colors.accent else colors.textInactive,
        animationSpec = tween(160),
        label = "modeTint"
    )
    val bgColor by animateColorAsState(
        targetValue = when {
            isPressed -> colors.elevatedSurface
            isActive -> colors.accentSubtle
            else -> Color.Transparent
        },
        animationSpec = tween(160),
        label = "modeBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isActive) colors.accent.copy(alpha = 0.45f) else Color.Transparent,
        animationSpec = tween(160),
        label = "modeBorder"
    )

    val shape = RoundedCornerShape(10.dp)

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
            .scale(scale)
            .clip(shape)
            .background(bgColor, shape)
            .border(BorderStroke(1.dp, borderColor), shape)
            .semantics { this.contentDescription = contentDescription }
            .combinedClickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick?.let { callback ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        callback()
                    }
                }
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(18.dp)
        )

        if (!badgeText.isNullOrBlank()) {
            Text(
                text = badgeText,
                style = MusiKoiTypography.badgeLabel,
                color = if (isActive) colors.textPrimary else colors.textInactive,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 6.dp, y = (-4).dp)
                    .background(
                        color = if (isActive) colors.accent else colors.elevatedSurface,
                        shape = RoundedCornerShape(4.dp)
                    )
                    .padding(horizontal = 3.dp, vertical = 1.dp)
            )
        }
    }
}
