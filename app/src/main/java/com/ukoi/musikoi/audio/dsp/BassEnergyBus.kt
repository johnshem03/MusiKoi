package com.ukoi.musikoi.audio.dsp

import androidx.compose.runtime.Immutable
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Snapshot of real-time sub-bass/kick envelope values produced by [BassAnalyzerAudioProcessor].
 */
@Immutable
data class BassFrame(
    val energy: Float = 0f,
    val punch: Float = 0f,
    val stereoTilt: Float = 0f
)

/**
 * Lock-free audio-to-UI bridge with a circular delay ring that compensates for
 * ExoPlayer AudioTrack output buffering (~115 ms) so the visual edge glow hits
 * simultaneously with the audible kick/bass.
 */
@Singleton
class BassEnergyBus @Inject constructor() {

    private data class TimestampedSample(
        val readyAtNanos: Long = 0L,
        val frame: BassFrame = BassFrame()
    )

    private val ring = Array(RING_SIZE) { AtomicReference(TimestampedSample()) }

    @Volatile
    private var writeCursor = 0

    @Volatile
    private var latestPublishedNanos = 0L

    /**
     * Publishes a new bass analysis frame from the Media3 audio thread,
     * scheduled to become active after [SYNC_DELAY_NANOS].
     */
    fun publish(energy: Float, punch: Float, stereoTilt: Float) {
        val now = System.nanoTime()
        val idx = writeCursor and RING_MASK
        writeCursor = idx + 1
        ring[idx].set(
            TimestampedSample(
                readyAtNanos = now + SYNC_DELAY_NANOS,
                frame = BassFrame(
                    energy = energy.coerceIn(0f, 1f),
                    punch = punch.coerceIn(0f, 1f),
                    stereoTilt = stereoTilt.coerceIn(-1f, 1f)
                )
            )
        )
        latestPublishedNanos = now
    }

    /**
     * Samples the most recent delay-aligned [BassFrame] for the UI render loop.
     * Returns an exponentially decayed or zero frame when playback is paused/stale.
     */
    fun sampleCurrent(nowNanos: Long = System.nanoTime()): BassFrame {
        val lastWrite = latestPublishedNanos
        if (lastWrite == 0L) return ZERO_FRAME

        val staleAge = nowNanos - lastWrite
        if (staleAge > STALE_TIMEOUT_NANOS) {
            return ZERO_FRAME
        }

        var bestReadyNanos = Long.MIN_VALUE
        var bestFrame: BassFrame? = null
        var earliestFrame: BassFrame? = null
        var earliestReadyNanos = Long.MAX_VALUE

        for (i in 0 until RING_SIZE) {
            val sample = ring[i].get()
            if (sample.readyAtNanos == 0L) continue

            if (sample.readyAtNanos <= nowNanos && sample.readyAtNanos > bestReadyNanos) {
                bestReadyNanos = sample.readyAtNanos
                bestFrame = sample.frame
            }
            if (sample.readyAtNanos < earliestReadyNanos) {
                earliestReadyNanos = sample.readyAtNanos
                earliestFrame = sample.frame
            }
        }

        val selected = bestFrame ?: earliestFrame ?: return ZERO_FRAME
        return if (staleAge > FADE_START_NANOS) {
            val fadeProgress = (staleAge - FADE_START_NANOS).toFloat() /
                (STALE_TIMEOUT_NANOS - FADE_START_NANOS).toFloat()
            val scale = (1f - fadeProgress).coerceIn(0f, 1f)
            BassFrame(
                energy = selected.energy * scale,
                punch = selected.punch * scale,
                stereoTilt = selected.stereoTilt * scale
            )
        } else {
            selected
        }
    }

    /**
     * Clears queued samples when playback pauses, stops, or flushes.
     */
    fun reset() {
        latestPublishedNanos = 0L
        for (i in 0 until RING_SIZE) {
            ring[i].set(TimestampedSample())
        }
    }

    private companion object {
        const val RING_SIZE = 32
        const val RING_MASK = RING_SIZE - 1
        const val SYNC_DELAY_NANOS = 115_000_000L
        const val FADE_START_NANOS = 160_000_000L
        const val STALE_TIMEOUT_NANOS = 350_000_000L
        val ZERO_FRAME = BassFrame()
    }
}
