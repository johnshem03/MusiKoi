package com.ukoi.musikoi.audio.dsp

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Pass-through PCM AudioProcessor that computes lock-free RMS amplitude in dBFS
 * for Automix trailing-silence detection (< -45 dBFS).
 */
@OptIn(UnstableApi::class)
class SilenceDetectorAudioProcessor : BaseAudioProcessor() {

    @Volatile
    var latestRmsDbfs: Float = 0f
        private set

    private var currentEncoding: Int = C.ENCODING_INVALID

    override fun onConfigure(
        inputAudioFormat: AudioProcessor.AudioFormat
    ): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        currentEncoding = inputAudioFormat.encoding
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val rms = computeRms(inputBuffer.asReadOnlyBuffer().order(ByteOrder.LITTLE_ENDIAN))
        latestRmsDbfs = if (rms <= 1e-6) {
            -120f
        } else {
            (20.0 * log10(rms)).toFloat()
        }

        val out = replaceOutputBuffer(remaining)
        out.put(inputBuffer)
        out.flip()
    }

    override fun onFlush() {
        latestRmsDbfs = 0f
    }

    override fun onReset() {
        latestRmsDbfs = 0f
        currentEncoding = C.ENCODING_INVALID
    }

    private fun computeRms(readBuf: ByteBuffer): Double {
        var sumSquares = 0.0
        var count = 0

        when (currentEncoding) {
            C.ENCODING_PCM_16BIT -> {
                while (readBuf.remaining() >= 2) {
                    val sample = readBuf.getShort().toDouble() / 32768.0
                    sumSquares += sample * sample
                    count++
                }
            }
            C.ENCODING_PCM_FLOAT -> {
                while (readBuf.remaining() >= 4) {
                    val sample = readBuf.getFloat().toDouble()
                    sumSquares += sample * sample
                    count++
                }
            }
        }

        return if (count > 0) sqrt(sumSquares / count.toDouble()) else 1.0
    }

    companion object {
        const val SILENCE_THRESHOLD_DBFS = -45f
    }
}
