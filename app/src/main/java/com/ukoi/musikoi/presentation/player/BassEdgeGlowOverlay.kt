package com.ukoi.musikoi.presentation.player

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.ukoi.musikoi.audio.dsp.BassFrame
import com.ukoi.musikoi.core.theme.MusiKoiTheme
import kotlin.math.exp

/**
 * Draw-phase-only perimeter lighting overlay that pulses softly along the screen edges
 * in sync with sub-bass and kick transients while keeping the center lyrics area untouched.
 *
 * All animation and gradient drawing happens inside [LaunchedEffect] + [Canvas] draw lambdas
 * so parent composables never recompose on audio frames.
 */
@Composable
fun BassEdgeGlowOverlay(
    sampleBass: () -> BassFrame,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MusiKoiTheme.colors
    val accent = colors.accent
    val accentGlow = colors.accentGlow

    var smoothEnergy by remember { mutableFloatStateOf(0f) }
    var smoothPunch by remember { mutableFloatStateOf(0f) }
    var smoothTilt by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying) {
        var lastFrameNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                val dtSeconds = if (lastFrameNanos == 0L) {
                    0.016f
                } else {
                    ((frameNanos - lastFrameNanos).toFloat() / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                }
                lastFrameNanos = frameNanos

                val raw = if (isPlaying) sampleBass() else BassFrame()
                val targetEnergy = if (isPlaying) raw.energy else 0f
                val targetPunch = if (isPlaying) raw.punch else 0f
                val targetTilt = if (isPlaying) raw.stereoTilt else 0f

                val energyCoeff = if (targetEnergy > smoothEnergy) {
                    1f - exp(-dtSeconds / ATTACK_TAU_SEC)
                } else {
                    1f - exp(-dtSeconds / ENERGY_DECAY_TAU_SEC)
                }
                val punchCoeff = if (targetPunch > smoothPunch) {
                    1f - exp(-dtSeconds / ATTACK_TAU_SEC)
                } else {
                    1f - exp(-dtSeconds / PUNCH_DECAY_TAU_SEC)
                }
                val tiltCoeff = 1f - exp(-dtSeconds / TILT_TAU_SEC)

                val nextEnergy = smoothEnergy + energyCoeff * (targetEnergy - smoothEnergy)
                val nextPunch = smoothPunch + punchCoeff * (targetPunch - smoothPunch)
                val nextTilt = smoothTilt + tiltCoeff * (targetTilt - smoothTilt)

                smoothEnergy = if (!isPlaying && nextEnergy < 0.002f) 0f else nextEnergy
                smoothPunch = if (!isPlaying && nextPunch < 0.002f) 0f else nextPunch
                smoothTilt = if (!isPlaying && kotlin.math.abs(nextTilt) < 0.002f) 0f else nextTilt
            }
            if (!isPlaying && smoothEnergy == 0f && smoothPunch == 0f && smoothTilt == 0f) {
                break
            }
        }
    }

    Canvas(modifier = modifier) {
        val energy = smoothEnergy
        val punch = smoothPunch
        val intensity = (energy * 0.65f + punch * 0.55f).coerceIn(0f, 1f)
        if (intensity <= 0.004f) return@Canvas

        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Keep side glow strictly <= 25% of screen width so center lyrics remain crystal-clear
        val sideGlowWidth = (w * (0.045f + 0.145f * energy + 0.055f * punch))
            .coerceAtMost(w * 0.25f)
        val topGlowHeight = h * (0.025f + 0.065f * energy + 0.025f * punch)
        val bottomGlowHeight = h * (0.03f + 0.08f * energy + 0.03f * punch)

        val leftBias = (1f - smoothTilt * 0.22f).coerceIn(0.78f, 1.22f)
        val rightBias = (1f + smoothTilt * 0.22f).coerceIn(0.78f, 1.22f)

        val baseAlpha = (0.06f + 0.28f * intensity).coerceIn(0f, 0.36f)
        val peakHighlightAlpha = (0.04f + 0.22f * punch).coerceIn(0f, 0.28f)
        val rimThickness = 1.dp.toPx() + 2.dp.toPx() * intensity
        val rimAlpha = (0.20f + 0.62f * intensity).coerceIn(0f, 0.85f)

        // Left matte wash + crimson rim
        val leftAlpha = (baseAlpha * leftBias).coerceIn(0f, 0.42f)
        drawRect(
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.0f to accentGlow.copy(alpha = (leftAlpha * 0.65f + peakHighlightAlpha * 0.45f).coerceIn(0f, 0.52f)),
                    0.35f to accent.copy(alpha = leftAlpha),
                    1.0f to Color.Transparent
                ),
                startX = 0f,
                endX = sideGlowWidth
            ),
            topLeft = Offset.Zero,
            size = Size(sideGlowWidth, h)
        )
        drawRect(
            color = accentGlow.copy(alpha = (rimAlpha * leftBias).coerceIn(0f, 0.90f)),
            topLeft = Offset.Zero,
            size = Size(rimThickness, h)
        )

        // Right matte wash + crimson rim
        val rightAlpha = (baseAlpha * rightBias).coerceIn(0f, 0.42f)
        drawRect(
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.65f to accent.copy(alpha = rightAlpha),
                    1.0f to accentGlow.copy(alpha = (rightAlpha * 0.65f + peakHighlightAlpha * 0.45f).coerceIn(0f, 0.52f))
                ),
                startX = w - sideGlowWidth,
                endX = w
            ),
            topLeft = Offset(w - sideGlowWidth, 0f),
            size = Size(sideGlowWidth, h)
        )
        drawRect(
            color = accentGlow.copy(alpha = (rimAlpha * rightBias).coerceIn(0f, 0.90f)),
            topLeft = Offset(w - rimThickness, 0f),
            size = Size(rimThickness, h)
        )

        // Top subtle atmospheric wash + rim
        val topAlpha = (baseAlpha * 0.62f).coerceIn(0f, 0.28f)
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to accentGlow.copy(alpha = (topAlpha + peakHighlightAlpha * 0.25f).coerceIn(0f, 0.36f)),
                    0.45f to accent.copy(alpha = topAlpha * 0.7f),
                    1.0f to Color.Transparent
                ),
                startY = 0f,
                endY = topGlowHeight
            ),
            topLeft = Offset.Zero,
            size = Size(w, topGlowHeight)
        )
        drawRect(
            color = accent.copy(alpha = (rimAlpha * 0.55f).coerceIn(0f, 0.55f)),
            topLeft = Offset.Zero,
            size = Size(w, rimThickness)
        )

        // Bottom subtle atmospheric wash + rim (around dock)
        val bottomAlpha = (baseAlpha * 0.78f).coerceIn(0f, 0.34f)
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.55f to accent.copy(alpha = bottomAlpha * 0.75f),
                    1.0f to accentGlow.copy(alpha = (bottomAlpha + peakHighlightAlpha * 0.30f).coerceIn(0f, 0.42f))
                ),
                startY = h - bottomGlowHeight,
                endY = h
            ),
            topLeft = Offset(0f, h - bottomGlowHeight),
            size = Size(w, bottomGlowHeight)
        )
        drawRect(
            color = accentGlow.copy(alpha = (rimAlpha * 0.70f).coerceIn(0f, 0.70f)),
            topLeft = Offset(0f, h - rimThickness),
            size = Size(w, rimThickness)
        )

        // Focused radial kick blooms anchored along lower-mid side edges
        if (punch > 0.06f) {
            val bloomRadius = (w * (0.15f + 0.10f * punch)).coerceAtMost(w * 0.25f)
            val bloomCenterY = h * 0.72f
            val bloomAlpha = (0.08f + 0.26f * punch).coerceIn(0f, 0.36f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentGlow.copy(alpha = (bloomAlpha * leftBias).coerceIn(0f, 0.40f)),
                        accent.copy(alpha = (bloomAlpha * 0.45f * leftBias).coerceIn(0f, 0.20f)),
                        Color.Transparent
                    ),
                    center = Offset(0f, bloomCenterY),
                    radius = bloomRadius
                ),
                radius = bloomRadius,
                center = Offset(0f, bloomCenterY)
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        accentGlow.copy(alpha = (bloomAlpha * rightBias).coerceIn(0f, 0.40f)),
                        accent.copy(alpha = (bloomAlpha * 0.45f * rightBias).coerceIn(0f, 0.20f)),
                        Color.Transparent
                    ),
                    center = Offset(w, bloomCenterY),
                    radius = bloomRadius
                ),
                radius = bloomRadius,
                center = Offset(w, bloomCenterY)
            )
        }
    }
}

private const val ATTACK_TAU_SEC = 0.028f
private const val ENERGY_DECAY_TAU_SEC = 0.220f
private const val PUNCH_DECAY_TAU_SEC = 0.170f
private const val TILT_TAU_SEC = 0.120f
