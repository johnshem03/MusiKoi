package com.ukoi.musikoi.audio.dsp

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Zero-allocation pass-through Media3 [BaseAudioProcessor] that measures sub-bass
 * and kick energy (< 135 Hz) via a 2nd-order Butterworth low-pass filter on each
 * stereo channel and publishes normalized frames to [BassEnergyBus].
 *
 * Audio samples are forwarded bit-identical without modification.
 */
@OptIn(UnstableApi::class)
class BassAnalyzerAudioProcessor(
    private val bassEnergyBus: BassEnergyBus
) : BaseAudioProcessor() {

    @Volatile
    var isActiveDeck: Boolean = true

    // Biquad LPF coefficients
    private var b0 = 0f
    private var b1 = 0f
    private var b2 = 0f
    private var a1 = 0f
    private var a2 = 0f

    // Filter state (Left & Right)
    private var lx1 = 0f
    private var lx2 = 0f
    private var ly1 = 0f
    private var ly2 = 0f

    private var rx1 = 0f
    private var rx2 = 0f
    private var ry1 = 0f
    private var ry2 = 0f

    // Adaptive envelope state
    private var adaptivePeak = MIN_ADAPTIVE_PEAK
    private var shortAverage = 0f
    private var lastPublishNanos = 0L

    override fun onConfigure(
        inputAudioFormat: AudioProcessor.AudioFormat
    ): AudioProcessor.AudioFormat {
        val encoding = inputAudioFormat.encoding
        if (encoding != C.ENCODING_PCM_16BIT && encoding != C.ENCODING_PCM_FLOAT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        if (inputAudioFormat.channelCount < 1 || inputAudioFormat.sampleRate <= 0) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        computeButterworthLowPass(
            sampleRate = inputAudioFormat.sampleRate.toFloat(),
            cutoffHz = BASS_CUTOFF_HZ,
            q = BUTTERWORTH_Q
        )
        resetFilterState()
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        if (isActiveDeck) {
            analyzeBuffer(inputBuffer.asReadOnlyBuffer().order(inputBuffer.order()))
        }

        val outputBuffer = replaceOutputBuffer(remaining)
        outputBuffer.put(inputBuffer)
        outputBuffer.flip()
    }

    override fun onFlush() {
        resetFilterState()
        if (isActiveDeck) {
            bassEnergyBus.reset()
        }
    }

    override fun onReset() {
        resetFilterState()
        if (isActiveDeck) {
            bassEnergyBus.reset()
        }
    }

    private fun analyzeBuffer(readOnly: ByteBuffer) {
        val channels = inputAudioFormat.channelCount
        val encoding = inputAudioFormat.encoding
        val bytesPerSample = if (encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val frameStrideBytes = channels * bytesPerSample
        val totalFrames = readOnly.remaining() / frameStrideBytes
        if (totalFrames <= 0) return

        var sumLeftSq = 0.0
        var sumRightSq = 0.0
        var count = 0

        if (encoding == C.ENCODING_PCM_16BIT) {
            while (readOnly.remaining() >= frameStrideBytes) {
                val left = readOnly.short.toFloat() * INV_PCM_16
                val right = if (channels >= 2) {
                    readOnly.short.toFloat() * INV_PCM_16
                } else {
                    left
                }
                if (channels > 2) {
                    readOnly.position(readOnly.position() + (channels - 2) * 2)
                }

                val lpL = stepLeft(left)
                val lpR = stepRight(right)
                sumLeftSq += (lpL * lpL).toDouble()
                sumRightSq += (lpR * lpR).toDouble()
                count++
            }
        } else {
            while (readOnly.remaining() >= frameStrideBytes) {
                val left = readOnly.float
                val right = if (channels >= 2) readOnly.float else left
                if (channels > 2) {
                    readOnly.position(readOnly.position() + (channels - 2) * 4)
                }

                val lpL = stepLeft(left)
                val lpR = stepRight(right)
                sumLeftSq += (lpL * lpL).toDouble()
                sumRightSq += (lpR * lpR).toDouble()
                count++
            }
        }

        if (count == 0) return

        val rmsLeft = sqrt(sumLeftSq / count).toFloat()
        val rmsRight = sqrt(sumRightSq / count).toFloat()
        val bassRms = 0.5f * (rmsLeft + rmsRight)

        adaptivePeak = if (bassRms > adaptivePeak) {
            adaptivePeak + PEAK_ATTACK * (bassRms - adaptivePeak)
        } else {
            (adaptivePeak * PEAK_DECAY).coerceAtLeast(MIN_ADAPTIVE_PEAK)
        }

        val normalized = (bassRms / adaptivePeak).coerceIn(0f, 1f)
        val curvedEnergy = normalized.pow(1.4f)

        val delta = normalized - shortAverage
        shortAverage += SHORT_AVG_ALPHA * delta
        val punch = (delta * 3.0f).coerceIn(0f, 1f)

        val lrSum = rmsLeft + rmsRight
        val stereoTilt = if (lrSum > 1e-5f) {
            ((rmsRight - rmsLeft) / lrSum).coerceIn(-1f, 1f)
        } else {
            0f
        }

        val now = System.nanoTime()
        if (now - lastPublishNanos >= MIN_PUBLISH_INTERVAL_NANOS || punch > 0.35f) {
            lastPublishNanos = now
            bassEnergyBus.publish(
                energy = curvedEnergy,
                punch = punch,
                stereoTilt = stereoTilt
            )
        }
    }

    private fun stepLeft(x: Float): Float {
        val y = b0 * x + b1 * lx1 + b2 * lx2 - a1 * ly1 - a2 * ly2
        lx2 = lx1
        lx1 = x
        ly2 = ly1
        ly1 = y
        return y
    }

    private fun stepRight(x: Float): Float {
        val y = b0 * x + b1 * rx1 + b2 * rx2 - a1 * ry1 - a2 * ry2
        rx2 = rx1
        rx1 = x
        ry2 = ry1
        ry1 = y
        return y
    }

    private fun computeButterworthLowPass(sampleRate: Float, cutoffHz: Float, q: Float) {
        val omega = 2.0 * PI * (cutoffHz.toDouble() / sampleRate.toDouble())
        val cosOmega = cos(omega)
        val alpha = sin(omega) / (2.0 * q.toDouble())
        val a0 = 1.0 + alpha

        b0 = (((1.0 - cosOmega) * 0.5) / a0).toFloat()
        b1 = ((1.0 - cosOmega) / a0).toFloat()
        b2 = b0
        a1 = ((-2.0 * cosOmega) / a0).toFloat()
        a2 = ((1.0 - alpha) / a0).toFloat()
    }

    private fun resetFilterState() {
        lx1 = 0f; lx2 = 0f; ly1 = 0f; ly2 = 0f
        rx1 = 0f; rx2 = 0f; ry1 = 0f; ry2 = 0f
        adaptivePeak = MIN_ADAPTIVE_PEAK
        shortAverage = 0f
        lastPublishNanos = 0L
    }

    private companion object {
        const val BASS_CUTOFF_HZ = 135f
        const val BUTTERWORTH_Q = 0.70710677f
        const val INV_PCM_16 = 1f / 32768f
        const val MIN_ADAPTIVE_PEAK = 0.055f
        const val PEAK_ATTACK = 0.28f
        const val PEAK_DECAY = 0.994f
        const val SHORT_AVG_ALPHA = 0.16f
        const val MIN_PUBLISH_INTERVAL_NANOS = 8_000_000L
    }
}
