package com.ukoi.musikoi.audio

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import com.ukoi.musikoi.audio.dsp.SilenceDetectorAudioProcessor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Dual-Deck ExoPlayer orchestrator (Deck A & Deck B) supporting:
 * - Equal-power crossfade curves (cos fade-out / sin fade-in)
 * - Automix trailing-silence detection (< -45 dBFS)
 * - Seamless MediaSession active-player handover
 */
@OptIn(UnstableApi::class)
class DualDeckController(
    context: Context,
    private val onActiveDeckChanged: (ExoPlayer) -> Unit,
    private val extraProcessorsProvider: () -> Array<AudioProcessor> = { emptyArray() }
) {

    private data class Deck(
        val player: ExoPlayer,
        val silenceDetector: SilenceDetectorAudioProcessor
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()

    private val deckA: Deck = buildDeck(context, handleAudioFocus = true)
    private val deckB: Deck = buildDeck(context, handleAudioFocus = false)

    private var activeDeck: Deck = deckA
    private var standbyDeck: Deck = deckB

    val activePlayer: ExoPlayer
        get() = activeDeck.player

    @Volatile
    private var crossfadeEnabled: Boolean = false

    @Volatile
    private var crossfadeDurationSec: Int = 4

    @Volatile
    private var automixEnabled: Boolean = false

    private var monitorJob: Job? = null
    private var transitionJob: Job? = null
    private var isTransitioning: Boolean = false
    private var sustainedSilenceMs: Long = 0L

    private val manualInterruptListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying && isTransitioning) {
                cancelActiveTransition()
            }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            if (isTransitioning && (
                reason == Player.DISCONTINUITY_REASON_SEEK ||
                    reason == Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT ||
                    reason == Player.DISCONTINUITY_REASON_SKIP
                )
            ) {
                cancelActiveTransition()
            }
        }
    }

    init {
        activeDeck.player.addListener(manualInterruptListener)
    }

    fun updateSettings(
        crossfadeEnabled: Boolean,
        crossfadeDurationSec: Int,
        automixEnabled: Boolean
    ) {
        this.crossfadeEnabled = crossfadeEnabled
        this.crossfadeDurationSec = crossfadeDurationSec.coerceIn(1, 12)
        this.automixEnabled = automixEnabled
    }

    fun startMonitoring() {
        if (monitorJob?.isActive == true) return
        monitorJob = scope.launch {
            while (isActive) {
                delay(MONITOR_INTERVAL_MS)
                evaluateTransitionOpportunity()
            }
        }
    }

    private fun evaluateTransitionOpportunity() {
        if (isTransitioning) return
        if (!crossfadeEnabled && !automixEnabled) {
            sustainedSilenceMs = 0L
            return
        }

        val player = activeDeck.player
        if (!player.isPlaying || player.playbackState != Player.STATE_READY) {
            sustainedSilenceMs = 0L
            return
        }
        if (player.repeatMode == Player.REPEAT_MODE_ONE) {
            sustainedSilenceMs = 0L
            return
        }

        val durationMs = player.duration
        val positionMs = player.currentPosition
        if (durationMs == C.TIME_UNSET || durationMs <= MIN_TRACK_DURATION_FOR_MIX_MS || positionMs < 4_000L) {
            sustainedSilenceMs = 0L
            return
        }

        val remainingMs = (durationMs - positionMs).coerceAtLeast(0L)
        val nextIndex = resolveNextIndex(player)
        if (nextIndex == C.INDEX_UNSET) {
            sustainedSilenceMs = 0L
            return
        }

        val requestedCrossfadeMs = (crossfadeDurationSec * 1_000L)
        val effectiveCrossfadeMs = min(requestedCrossfadeMs, (durationMs / 3L).coerceAtLeast(1_000L))

        val automixTriggered = if (automixEnabled && remainingMs <= AUTOMIX_TAIL_WINDOW_MS) {
            val dbfs = activeDeck.silenceDetector.latestRmsDbfs
            if (dbfs < SilenceDetectorAudioProcessor.SILENCE_THRESHOLD_DBFS) {
                sustainedSilenceMs += MONITOR_INTERVAL_MS
            } else {
                sustainedSilenceMs = 0L
            }
            sustainedSilenceMs >= SUSTAINED_SILENCE_MS
        } else {
            sustainedSilenceMs = 0L
            false
        }

        val crossfadeTriggered = crossfadeEnabled && remainingMs <= effectiveCrossfadeMs

        if (automixTriggered || crossfadeTriggered) {
            sustainedSilenceMs = 0L
            val fadeMs = if (crossfadeEnabled) {
                min(effectiveCrossfadeMs, remainingMs.coerceAtLeast(600L))
            } else {
                AUTOMIX_OVERLAP_FADE_MS
            }
            launchCrossfadeTransition(
                outgoingDeck = activeDeck,
                incomingDeck = standbyDeck,
                nextIndex = nextIndex,
                fadeDurationMs = fadeMs
            )
        }
    }

    private fun launchCrossfadeTransition(
        outgoingDeck: Deck,
        incomingDeck: Deck,
        nextIndex: Int,
        fadeDurationMs: Long
    ) {
        val items = collectMediaItems(outgoingDeck.player)
        if (nextIndex !in items.indices) return

        isTransitioning = true
        transitionJob?.cancel()
        transitionJob = scope.launch {
            val outgoing = outgoingDeck.player
            val incoming = incomingDeck.player

            try {
                // Hand audio focus ownership cleanly before starting standby deck
                outgoing.setAudioAttributes(audioAttributes, false)
                incoming.setAudioAttributes(audioAttributes, true)

                incoming.shuffleModeEnabled = outgoing.shuffleModeEnabled
                incoming.repeatMode = outgoing.repeatMode
                incoming.volume = 0f
                incoming.setMediaItems(items, nextIndex, 0L)
                incoming.prepare()
                incoming.play()

                var waitedMs = 0L
                while (isActive && incoming.playbackState == Player.STATE_BUFFERING && waitedMs < 1_500L) {
                    delay(FADE_STEP_MS)
                    waitedMs += FADE_STEP_MS
                }

                // Swap active deck and update MediaSession immediately
                outgoing.removeListener(manualInterruptListener)
                activeDeck = incomingDeck
                standbyDeck = outgoingDeck
                incoming.addListener(manualInterruptListener)
                onActiveDeckChanged(incoming)

                val steps = (fadeDurationMs / FADE_STEP_MS).coerceAtLeast(1L)
                for (step in 1..steps) {
                    if (!isActive || !incoming.isPlaying) break
                    val t = (step.toDouble() / steps.toDouble()).coerceIn(0.0, 1.0)
                    val angle = t * (PI / 2.0)
                    val outgoingGain = cos(angle).toFloat().coerceIn(0f, 1f)
                    val incomingGain = sin(angle).toFloat().coerceIn(0f, 1f)
                    outgoing.volume = outgoingGain
                    incoming.volume = incomingGain
                    delay(FADE_STEP_MS)
                }

                incoming.volume = 1f
                outgoing.pause()
                outgoing.stop()
                outgoing.clearMediaItems()
                outgoing.volume = 1f
            } finally {
                isTransitioning = false
            }
        }
    }

    private fun cancelActiveTransition() {
        transitionJob?.cancel()
        transitionJob = null
        isTransitioning = false

        standbyDeck.player.apply {
            pause()
            stop()
            clearMediaItems()
            volume = 1f
            setAudioAttributes(audioAttributes, false)
        }
        activeDeck.player.apply {
            volume = 1f
            setAudioAttributes(audioAttributes, true)
        }
    }

    private fun resolveNextIndex(player: Player): Int {
        val timeline = player.currentTimeline
        if (timeline.isEmpty || player.mediaItemCount == 0) return C.INDEX_UNSET
        val currentIndex = player.currentMediaItemIndex
        if (currentIndex == C.INDEX_UNSET || currentIndex !in 0 until player.mediaItemCount) {
            return C.INDEX_UNSET
        }
        val next = timeline.getNextWindowIndex(
            currentIndex,
            player.repeatMode,
            player.shuffleModeEnabled
        )
        return if (next == currentIndex && player.mediaItemCount > 1) C.INDEX_UNSET else next
    }

    private fun collectMediaItems(player: Player): List<MediaItem> {
        val count = player.mediaItemCount
        return List(count) { index -> player.getMediaItemAt(index) }
    }

    private fun buildDeck(context: Context, handleAudioFocus: Boolean): Deck {
        val silenceDetector = SilenceDetectorAudioProcessor()
        val renderersFactory = object : DefaultRenderersFactory(context) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                val processors = extraProcessorsProvider() + arrayOf<AudioProcessor>(silenceDetector)
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(processors)
                    .build()
            }
        }

        val player = ExoPlayer.Builder(context, renderersFactory)
            .setAudioAttributes(audioAttributes, handleAudioFocus)
            .setHandleAudioBecomingNoisy(true)
            .build()

        return Deck(player = player, silenceDetector = silenceDetector)
    }

    fun release() {
        monitorJob?.cancel()
        transitionJob?.cancel()
        activeDeck.player.removeListener(manualInterruptListener)
        deckA.player.release()
        deckB.player.release()
        scope.cancel()
    }

    private companion object {
        const val MONITOR_INTERVAL_MS = 100L
        const val FADE_STEP_MS = 25L
        const val MIN_TRACK_DURATION_FOR_MIX_MS = 8_000L
        const val AUTOMIX_TAIL_WINDOW_MS = 15_000L
        const val SUSTAINED_SILENCE_MS = 400L
        const val AUTOMIX_OVERLAP_FADE_MS = 600L
    }
}
