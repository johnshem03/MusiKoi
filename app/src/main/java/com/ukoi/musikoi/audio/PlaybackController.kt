package com.ukoi.musikoi.audio

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.ukoi.musikoi.domain.model.RepeatMode
import com.ukoi.musikoi.domain.model.Track
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

data class PlayerSnapshot(
    val isConnected: Boolean = false,
    val isPlaying: Boolean = false,
    val currentMediaId: String? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isShuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val queueMediaIds: List<String> = emptyList()
)

@Singleton
class PlaybackController @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _snapshot = MutableStateFlow(PlayerSnapshot())
    val snapshot: StateFlow<PlayerSnapshot> = _snapshot.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var positionPollJob: Job? = null

    private var pendingQueue: PendingQueue? = null
    private var pendingShuffle: Boolean? = null
    private var pendingRepeat: RepeatMode? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            updateSnapshotFromController()
            if (isPlaying) {
                startPositionPolling()
            } else {
                positionPollJob?.cancel()
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            updateSnapshotFromController()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            updateSnapshotFromController()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            updateSnapshotFromController()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            updateSnapshotFromController()
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            updateSnapshotFromController()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            updateSnapshotFromController()
        }
    }

    fun connect() {
        mainScope.launch {
            if (mediaController != null || controllerFuture != null) return@launch

            val sessionToken = SessionToken(
                context,
                ComponentName(context, MusicPlaybackService::class.java)
            )
            val future = MediaController.Builder(context, sessionToken).buildAsync()
            controllerFuture = future

            future.addListener(
                {
                    val controller = runCatching { future.get() }.getOrNull()
                    if (controller == null) {
                        controllerFuture = null
                        return@addListener
                    }
                    mediaController = controller
                    controller.addListener(playerListener)
                    applyPendingOperations(controller)
                    updateSnapshotFromController()
                    if (controller.isPlaying) {
                        startPositionPolling()
                    }
                },
                ContextCompat.getMainExecutor(context)
            )
        }
    }

    fun setQueue(
        tracks: List<Track>,
        startIndex: Int,
        playWhenReady: Boolean,
        startPositionMs: Long = 0L
    ) {
        mainScope.launch {
            val controller = mediaController
            if (controller == null) {
                pendingQueue = PendingQueue(tracks, startIndex, playWhenReady, startPositionMs)
                connect()
                return@launch
            }
            applyQueue(controller, tracks, startIndex, playWhenReady, startPositionMs)
        }
    }

    fun togglePlayPause() {
        mainScope.launch {
            val controller = mediaController ?: return@launch
            if (controller.isPlaying) {
                controller.pause()
            } else {
                if (controller.playbackState == Player.STATE_IDLE) {
                    controller.prepare()
                }
                controller.play()
            }
        }
    }

    fun seekTo(positionMs: Long) {
        mainScope.launch {
            val controller = mediaController ?: return@launch
            val duration = controller.duration.takeIf { it != C.TIME_UNSET && it > 0L }
            val clamped = if (duration != null) {
                positionMs.coerceIn(0L, duration)
            } else {
                positionMs.coerceAtLeast(0L)
            }
            controller.seekTo(clamped)
            updateSnapshotFromController()
        }
    }

    fun skipNext() {
        mainScope.launch {
            val controller = mediaController ?: return@launch
            if (controller.hasNextMediaItem()) {
                controller.seekToNextMediaItem()
                controller.play()
            } else if (controller.mediaItemCount > 0) {
                controller.seekTo(0, 0L)
                controller.play()
            }
        }
    }

    fun skipPrevious() {
        mainScope.launch {
            val controller = mediaController ?: return@launch
            if (controller.currentPosition > 3_000L) {
                controller.seekTo(0L)
                updateSnapshotFromController()
            } else if (controller.hasPreviousMediaItem()) {
                controller.seekToPreviousMediaItem()
                controller.play()
            } else if (controller.mediaItemCount > 0) {
                controller.seekTo(controller.mediaItemCount - 1, 0L)
                controller.play()
            }
        }
    }

    fun setShuffleEnabled(enabled: Boolean) {
        mainScope.launch {
            val controller = mediaController
            if (controller == null) {
                pendingShuffle = enabled
                return@launch
            }
            controller.shuffleModeEnabled = enabled
            updateSnapshotFromController()
        }
    }

    fun setRepeatMode(mode: RepeatMode) {
        mainScope.launch {
            val controller = mediaController
            if (controller == null) {
                pendingRepeat = mode
                return@launch
            }
            controller.repeatMode = mode.toMedia3RepeatMode()
            updateSnapshotFromController()
        }
    }

    fun release() {
        mainScope.launch {
            positionPollJob?.cancel()
            mediaController?.removeListener(playerListener)
            controllerFuture?.let { MediaController.releaseFuture(it) }
            controllerFuture = null
            mediaController = null
            _snapshot.value = PlayerSnapshot()
        }
    }

    private fun applyPendingOperations(controller: MediaController) {
        pendingShuffle?.let { enabled ->
            controller.shuffleModeEnabled = enabled
            pendingShuffle = null
        }
        pendingRepeat?.let { mode ->
            controller.repeatMode = mode.toMedia3RepeatMode()
            pendingRepeat = null
        }
        pendingQueue?.let { queue ->
            applyQueue(
                controller,
                queue.tracks,
                queue.startIndex,
                queue.playWhenReady,
                queue.startPositionMs
            )
            pendingQueue = null
        }
    }

    private fun applyQueue(
        controller: MediaController,
        tracks: List<Track>,
        startIndex: Int,
        playWhenReady: Boolean,
        startPositionMs: Long
    ) {
        if (tracks.isEmpty()) {
            controller.clearMediaItems()
            updateSnapshotFromController()
            return
        }
        val mediaItems = tracks.map { track ->
            MediaItem.Builder()
                .setMediaId(track.id.toString())
                .setUri(track.contentUri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(track.title)
                        .setArtist(track.artist)
                        .setAlbumTitle(track.album)
                        .build()
                )
                .build()
        }
        val safeIndex = startIndex.coerceIn(0, mediaItems.lastIndex)
        controller.setMediaItems(mediaItems, safeIndex, startPositionMs.coerceAtLeast(0L))
        controller.prepare()
        controller.playWhenReady = playWhenReady
        updateSnapshotFromController()
    }

    private fun startPositionPolling() {
        positionPollJob?.cancel()
        positionPollJob = mainScope.launch {
            while (isActive) {
                val controller = mediaController ?: break
                updateSnapshotFromController()
                if (!controller.isPlaying) break
                delay(250L)
            }
        }
    }

    private fun updateSnapshotFromController() {
        val controller = mediaController ?: return
        val rawDuration = controller.duration
        val safeDuration = if (rawDuration == C.TIME_UNSET || rawDuration < 0L) 0L else rawDuration
        val safePosition = controller.currentPosition.coerceAtLeast(0L)

        _snapshot.value = PlayerSnapshot(
            isConnected = true,
            isPlaying = controller.isPlaying,
            currentMediaId = controller.currentMediaItem?.mediaId,
            positionMs = safePosition,
            durationMs = safeDuration,
            isShuffleEnabled = controller.shuffleModeEnabled,
            repeatMode = controller.repeatMode.toDomainRepeatMode(),
            queueMediaIds = readOrderedQueueIds(controller)
        )
    }

    private fun readOrderedQueueIds(controller: MediaController): List<String> {
        val timeline = controller.currentTimeline
        if (timeline.isEmpty || controller.mediaItemCount == 0) return emptyList()

        val startIndex = controller.currentMediaItemIndex
            .takeIf { it != C.INDEX_UNSET && it in 0 until controller.mediaItemCount }
            ?: 0

        val orderedIds = ArrayList<String>(controller.mediaItemCount)
        val visited = HashSet<Int>(controller.mediaItemCount)
        var cursor = startIndex

        while (cursor != C.INDEX_UNSET && cursor in 0 until controller.mediaItemCount && visited.add(cursor)) {
            orderedIds += controller.getMediaItemAt(cursor).mediaId
            cursor = timeline.getNextWindowIndex(
                cursor,
                Player.REPEAT_MODE_OFF,
                controller.shuffleModeEnabled
            )
        }
        return orderedIds
    }

    private fun RepeatMode.toMedia3RepeatMode(): Int = when (this) {
        RepeatMode.OFF -> Player.REPEAT_MODE_OFF
        RepeatMode.ALL -> Player.REPEAT_MODE_ALL
        RepeatMode.ONE -> Player.REPEAT_MODE_ONE
    }

    private fun Int.toDomainRepeatMode(): RepeatMode = when (this) {
        Player.REPEAT_MODE_ALL -> RepeatMode.ALL
        Player.REPEAT_MODE_ONE -> RepeatMode.ONE
        else -> RepeatMode.OFF
    }

    private data class PendingQueue(
        val tracks: List<Track>,
        val startIndex: Int,
        val playWhenReady: Boolean,
        val startPositionMs: Long = 0L
    )
}
