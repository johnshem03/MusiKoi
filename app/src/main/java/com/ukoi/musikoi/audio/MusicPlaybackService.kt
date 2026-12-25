package com.ukoi.musikoi.audio

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.ukoi.musikoi.MainActivity
import com.ukoi.musikoi.audio.dsp.BassAnalyzerAudioProcessor
import com.ukoi.musikoi.audio.dsp.BassEnergyBus
import com.ukoi.musikoi.data.local.PreferencesStore
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MusicPlaybackService : MediaSessionService() {

    @Inject
    lateinit var preferencesStore: PreferencesStore

    @Inject
    lateinit var bassEnergyBus: BassEnergyBus

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var dualDeckController: DualDeckController? = null
    private var mediaSession: MediaSession? = null
    private var attachedPlayer: ExoPlayer? = null
    private var initialActivePlayer: ExoPlayer? = null
    private val deckBassProcessors = mutableListOf<BassAnalyzerAudioProcessor>()

    private val playbackStatePersistenceListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val trackId = mediaItem?.mediaId?.toLongOrNull() ?: return
            val posMs = attachedPlayer?.currentPosition?.coerceAtLeast(0L) ?: 0L
            serviceScope.launch {
                preferencesStore.saveLastTrack(trackId, posMs)
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying) {
                bassEnergyBus.reset()
                persistCurrentSnapshot()
            }
        }
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()

        deckBassProcessors.clear()
        val deckController = DualDeckController(
            context = this,
            onActiveDeckChanged = { incomingPlayer ->
                mediaSession?.player = incomingPlayer
                attachedPlayer?.removeListener(playbackStatePersistenceListener)
                attachedPlayer = incomingPlayer
                incomingPlayer.addListener(playbackStatePersistenceListener)
                val isDeckA = incomingPlayer === initialActivePlayer
                deckBassProcessors.getOrNull(0)?.isActiveDeck = isDeckA
                deckBassProcessors.getOrNull(1)?.isActiveDeck = !isDeckA
                persistCurrentSnapshot()
            },
            extraProcessorsProvider = {
                val processor = BassAnalyzerAudioProcessor(bassEnergyBus).apply {
                    isActiveDeck = deckBassProcessors.isEmpty()
                }
                deckBassProcessors.add(processor)
                arrayOf(processor)
            }
        )
        dualDeckController = deckController
        initialActivePlayer = deckController.activePlayer
        deckBassProcessors.getOrNull(0)?.isActiveDeck = true
        deckBassProcessors.getOrNull(1)?.isActiveDeck = false

        attachedPlayer = deckController.activePlayer.also { player ->
            player.addListener(playbackStatePersistenceListener)
        }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaSession = MediaSession.Builder(this, deckController.activePlayer)
            .setSessionActivity(sessionActivityPendingIntent)
            .build()

        serviceScope.launch {
            preferencesStore.preferencesFlow
                .distinctUntilChanged()
                .collect { prefs ->
                    deckController.updateSettings(
                        crossfadeEnabled = prefs.isCrossfadeEnabled,
                        crossfadeDurationSec = prefs.crossfadeDurationSec,
                        automixEnabled = prefs.isAutomixEnabled
                    )
                }
        }

        deckController.startMonitoring()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        persistCurrentSnapshot()
        val activePlayer = mediaSession?.player
        if (activePlayer == null || !activePlayer.playWhenReady || activePlayer.mediaItemCount == 0) {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        persistCurrentSnapshot()
        bassEnergyBus.reset()
        serviceScope.cancel()
        attachedPlayer?.removeListener(playbackStatePersistenceListener)
        attachedPlayer = null
        mediaSession?.release()
        mediaSession = null
        dualDeckController?.release()
        dualDeckController = null
        super.onDestroy()
    }

    private fun persistCurrentSnapshot() {
        val player = attachedPlayer ?: return
        val trackId = player.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        val posMs = player.currentPosition.coerceAtLeast(0L)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            preferencesStore.saveLastTrack(trackId, posMs)
        }
    }
}
