package com.example.audio

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.model.Track
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackUiState(
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val currentTrack: Track? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF
)

/**
 * Coordinates MediaController connection to PlaybackService, queue management,
 * and 144Hz-friendly playback position updates.
 */
class PlaybackCoordinator(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var desiredGapless: Boolean = true

    fun connect() {
        if (controllerFuture != null) return
        // Avoid Robolectric ShadowInstrumentation null ComponentName crash when binding MediaSessionService in JVM tests
        if (android.os.Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) return
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching {
                val mc = future.get()
                controller = mc
                attachPlayerListener(mc)
                syncFromController(mc)
                setGaplessPlayback(desiredGapless)
            }
        }, ContextCompat.getMainExecutor(context))

        scope.launch {
            while (isActive) {
                val mc = controller
                if (mc != null && mc.isPlaying) {
                    _state.value = _state.value.copy(
                        positionMs = mc.currentPosition.coerceAtLeast(0L),
                        durationMs = mc.duration.takeIf { it > 0 } ?: _state.value.currentTrack?.durationMs ?: 0L
                    )
                }
                delay(50L)
            }
        }
    }

    private fun attachPlayerListener(mc: MediaController) {
        mc.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                syncFromController(mc)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                syncFromController(mc)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                syncFromController(mc)
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                syncFromController(mc)
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                syncFromController(mc)
            }
        })
    }

    private fun syncFromController(mc: MediaController) {
        val queue = _state.value.queue
        val idx = mc.currentMediaItemIndex.takeIf { it in queue.indices } ?: -1
        val current = queue.getOrNull(idx)
        _state.value = _state.value.copy(
            currentIndex = idx,
            currentTrack = current,
            isPlaying = mc.isPlaying,
            positionMs = mc.currentPosition.coerceAtLeast(0L),
            durationMs = mc.duration.takeIf { it > 0 } ?: current?.durationMs ?: 0L,
            shuffleEnabled = mc.shuffleModeEnabled,
            repeatMode = mc.repeatMode
        )
    }

    fun playTracks(tracks: List<Track>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        val safeIdx = startIndex.coerceIn(0, tracks.lastIndex)
        _state.value = _state.value.copy(
            queue = tracks,
            currentIndex = safeIdx,
            currentTrack = tracks[safeIdx],
            durationMs = tracks[safeIdx].durationMs
        )
        val mc = controller ?: return
        val mediaItems = tracks.map { it.toMediaItem() }
        mc.setMediaItems(mediaItems, safeIdx, 0L)
        mc.prepare()
        mc.play()
    }

    fun playNextInQueue(track: Track) {
        val mc = controller ?: return
        val currentQueue = _state.value.queue.toMutableList()
        if (currentQueue.isEmpty()) {
            playTracks(listOf(track), 0)
            return
        }
        val insertIndex = (mc.currentMediaItemIndex + 1).coerceIn(0, currentQueue.size)
        currentQueue.add(insertIndex, track)
        _state.value = _state.value.copy(queue = currentQueue)
        mc.addMediaItem(insertIndex, track.toMediaItem())
    }

    fun addToQueue(track: Track) {
        val mc = controller ?: return
        val currentQueue = _state.value.queue.toMutableList()
        if (currentQueue.isEmpty()) {
            playTracks(listOf(track), 0)
            return
        }
        currentQueue.add(track)
        _state.value = _state.value.copy(queue = currentQueue)
        mc.addMediaItem(track.toMediaItem())
    }

    fun togglePlayPause() {
        val mc = controller ?: return
        if (mc.isPlaying) {
            mc.pause()
        } else {
            if (mc.playbackState == Player.STATE_IDLE && _state.value.queue.isNotEmpty()) {
                val idx = _state.value.currentIndex.coerceAtLeast(0)
                mc.setMediaItems(_state.value.queue.map { it.toMediaItem() }, idx, _state.value.positionMs)
                mc.prepare()
            }
            mc.play()
        }
    }

    fun pauseIfPlaying() {
        controller?.let { if (it.isPlaying) it.pause() }
    }

    fun skipNext() {
        val mc = controller ?: return
        if (mc.hasNextMediaItem()) {
            mc.seekToNextMediaItem()
        } else if (mc.mediaItemCount > 0) {
            mc.seekTo(0, 0L)
        }
        mc.play()
    }

    fun skipPrevious() {
        val mc = controller ?: return
        if (mc.currentPosition > 3500L) {
            mc.seekTo(0L)
        } else if (mc.hasPreviousMediaItem()) {
            mc.seekToPreviousMediaItem()
        } else {
            mc.seekTo(0L)
        }
    }

    fun seekTo(positionMs: Long) {
        val mc = controller ?: return
        mc.seekTo(positionMs.coerceAtLeast(0L))
        _state.value = _state.value.copy(positionMs = positionMs.coerceAtLeast(0L))
    }

    fun toggleShuffle() {
        val mc = controller ?: return
        mc.shuffleModeEnabled = !mc.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val mc = controller ?: return
        mc.repeatMode = when (mc.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun setGaplessPlayback(enabled: Boolean) {
        desiredGapless = enabled
        val mc = controller ?: return
        val cmd = androidx.media3.session.SessionCommand(
            PlaybackService.ACTION_SET_GAPLESS,
            android.os.Bundle.EMPTY
        )
        val args = android.os.Bundle().apply { putBoolean("gapless", enabled) }
        mc.sendCustomCommand(cmd, args)
    }

    fun refreshTrackInQueue(updated: Track) {
        val queue = _state.value.queue.toMutableList()
        var changed = false
        queue.forEachIndexed { index, track ->
            if (track.uriString == updated.uriString) {
                queue[index] = updated
                changed = true
            }
        }
        if (changed) {
            val current = if (_state.value.currentTrack?.uriString == updated.uriString) updated else _state.value.currentTrack
            _state.value = _state.value.copy(queue = queue, currentTrack = current)
        }
    }

    fun release() {
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller = null
    }

    private fun Track.toMediaItem(): MediaItem {
        val artUri = artworkUri?.let {
            if (it.startsWith("/")) Uri.fromFile(java.io.File(it)) else Uri.parse(it)
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(artUri)
            .build()
        return MediaItem.Builder()
            .setMediaId(uriString)
            .setUri(Uri.parse(uriString))
            .setMediaMetadata(metadata)
            .build()
    }
}
