package com.example.audio

import android.content.Context
import android.media.audiofx.Equalizer
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.model.Track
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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

data class DeckState(
    val track: Track? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val baseBpm: Int = 120,
    val tempoMultiplier: Float = 1.0f, // 0.88f .. 1.12f
    val cuePointMs: Long = 0L,
    val killLow: Boolean = false,
    val killMid: Boolean = false,
    val killHigh: Boolean = false
) {
    val effectiveBpm: Float get() = baseBpm * tempoMultiplier
}

data class DjBoothState(
    val deckA: DeckState = DeckState(),
    val deckB: DeckState = DeckState(),
    val crossfader: Float = 0.0f, // 0f = full Deck A, 1f = full Deck B
    val autoMixEnabled: Boolean = true,
    val isAutoCrossfading: Boolean = false,
    val syncLocked: Boolean = false,
    val djQueue: List<Track> = emptyList(),
    val activeMasterDeck: Char = 'A'
)

@OptIn(UnstableApi::class)
class DjBoothEngine(
    private val context: Context,
    private val pauseMainPlayerCallback: () -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(DjBoothState())
    val state: StateFlow<DjBoothState> = _state.asStateFlow()

    private var playerA: ExoPlayer? = null
    private var playerB: ExoPlayer? = null
    private var eqA: Equalizer? = null
    private var eqB: Equalizer? = null

    private var crossfadeSeconds: Int = 8
    private var bpmSensitivity: Float = 0.75f
    private var autoMixBassSwapFactorA: Float = 0f // 0..1 extra bass cut during crossfade
    private var autoMixBassSwapFactorB: Float = 0f

    private var monitorJob: Job? = null
    private var transitionJob: Job? = null

    fun ensureInitialized() {
        if (playerA != null && playerB != null) return

        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        playerA = ExoPlayer.Builder(context)
            .setAudioAttributes(attrs, false)
            .build().apply {
                addListener(object : Player.Listener {
                    override fun onAudioSessionIdChanged(audioSessionId: Int) {
                        attachDeckEqualizer(isDeckA = true, sessionId = audioSessionId)
                    }

                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _state.value = _state.value.copy(deckA = _state.value.deckA.copy(isPlaying = isPlaying))
                    }
                })
            }

        playerB = ExoPlayer.Builder(context)
            .setAudioAttributes(attrs, false)
            .build().apply {
                addListener(object : Player.Listener {
                    override fun onAudioSessionIdChanged(audioSessionId: Int) {
                        attachDeckEqualizer(isDeckA = false, sessionId = audioSessionId)
                    }

                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _state.value = _state.value.copy(deckB = _state.value.deckB.copy(isPlaying = isPlaying))
                    }
                })
            }

        applyCrossfaderVolumes(_state.value.crossfader)
        startMonitorLoop()
    }

    fun updatePreferences(crossfadeSec: Int, sensitivity: Float) {
        crossfadeSeconds = crossfadeSec.coerceIn(4, 16)
        bpmSensitivity = sensitivity.coerceIn(0.1f, 1.0f)
    }

    private fun attachDeckEqualizer(isDeckA: Boolean, sessionId: Int) {
        if (sessionId <= 0) return
        runCatching {
            val eq = Equalizer(0, sessionId).apply { enabled = true }
            if (isDeckA) {
                eqA?.release()
                eqA = eq
                applyDeckEq(true)
            } else {
                eqB?.release()
                eqB = eq
                applyDeckEq(false)
            }
        }
    }

    private fun startMonitorLoop() {
        monitorJob?.cancel()
        monitorJob = scope.launch {
            while (isActive) {
                val pA = playerA
                val pB = playerB
                if (pA != null && pB != null) {
                    val cur = _state.value
                    val posA = pA.currentPosition.coerceAtLeast(0L)
                    val durA = pA.duration.takeIf { it > 0 } ?: cur.deckA.track?.durationMs ?: 0L
                    val posB = pB.currentPosition.coerceAtLeast(0L)
                    val durB = pB.duration.takeIf { it > 0 } ?: cur.deckB.track?.durationMs ?: 0L

                    _state.value = cur.copy(
                        deckA = cur.deckA.copy(positionMs = posA, durationMs = durA, isPlaying = pA.isPlaying),
                        deckB = cur.deckB.copy(positionMs = posB, durationMs = durB, isPlaying = pB.isPlaying)
                    )

                    if (cur.autoMixEnabled && !cur.isAutoCrossfading) {
                        checkAutoMixTrigger(cur, posA, durA, posB, durB)
                    }
                }
                delay(80L)
            }
        }
    }

    private fun checkAutoMixTrigger(
        cur: DjBoothState,
        posA: Long,
        durA: Long,
        posB: Long,
        durB: Long
    ) {
        val windowMs = crossfadeSeconds * 1000L
        if (cur.activeMasterDeck == 'A' && cur.deckA.isPlaying && durA > windowMs + 2000L) {
            val remaining = durA - posA
            if (remaining in 400L..windowMs) {
                triggerAutoMixToDeck(targetDeck = 'B')
            }
        } else if (cur.activeMasterDeck == 'B' && cur.deckB.isPlaying && durB > windowMs + 2000L) {
            val remaining = durB - posB
            if (remaining in 400L..windowMs) {
                triggerAutoMixToDeck(targetDeck = 'A')
            }
        }
    }

    fun loadTrackToDeck(track: Track, isDeckA: Boolean) {
        ensureInitialized()
        val player = if (isDeckA) playerA else playerB
        player?.let { p ->
            p.playWhenReady = false
            p.setMediaItem(MediaItem.fromUri(Uri.parse(track.uriString)))
            p.prepare()
            p.seekTo(0L)
        }
        val initialBpm = if (track.bpm > 0) track.bpm else 120
        val cur = _state.value
        val updatedDeck = DeckState(
            track = track,
            isPlaying = false,
            positionMs = 0L,
            durationMs = track.durationMs,
            baseBpm = initialBpm,
            tempoMultiplier = 1.0f,
            cuePointMs = 0L
        )
        _state.value = if (isDeckA) cur.copy(deckA = updatedDeck) else cur.copy(deckB = updatedDeck)

        // If BPM was not pre-analyzed yet, analyze immediately for precision beatmatching
        if (track.bpm <= 0) {
            scope.launch {
                val analysis = BpmAndWaveformAnalyzer.analyze(context, Uri.parse(track.uriString), track.durationMs)
                val latest = _state.value
                if (isDeckA && latest.deckA.track?.uriString == track.uriString) {
                    _state.value = latest.copy(deckA = latest.deckA.copy(baseBpm = analysis.bpm))
                } else if (!isDeckA && latest.deckB.track?.uriString == track.uriString) {
                    _state.value = latest.copy(deckB = latest.deckB.copy(baseBpm = analysis.bpm))
                }
            }
        }
    }

    fun setDjQueue(tracks: List<Track>) {
        _state.value = _state.value.copy(djQueue = tracks)
        if (_state.value.deckA.track == null && tracks.isNotEmpty()) {
            loadTrackToDeck(tracks[0], isDeckA = true)
        }
        if (_state.value.deckB.track == null && tracks.size > 1) {
            loadTrackToDeck(tracks[1], isDeckA = false)
        }
    }

    fun addToDjQueue(track: Track) {
        val q = _state.value.djQueue.toMutableList()
        if (q.none { it.uriString == track.uriString }) {
            q.add(track)
            _state.value = _state.value.copy(djQueue = q)
        }
    }

    fun toggleDeckPlay(isDeckA: Boolean) {
        ensureInitialized()
        val player = (if (isDeckA) playerA else playerB) ?: return
        val deck = if (isDeckA) _state.value.deckA else _state.value.deckB
        if (deck.track == null) return

        if (player.isPlaying) {
            player.pause()
        } else {
            pauseMainPlayerCallback()
            player.play()
        }
    }

    fun seekDeck(isDeckA: Boolean, positionMs: Long) {
        val player = (if (isDeckA) playerA else playerB) ?: return
        player.seekTo(positionMs.coerceAtLeast(0L))
    }

    fun nudgeBeatGrid(isDeckA: Boolean, deltaMs: Long) {
        val player = (if (isDeckA) playerA else playerB) ?: return
        val target = (player.currentPosition + deltaMs).coerceAtLeast(0L)
        player.seekTo(target)
    }

    fun setCuePoint(isDeckA: Boolean) {
        val player = (if (isDeckA) playerA else playerB) ?: return
        val pos = player.currentPosition.coerceAtLeast(0L)
        val cur = _state.value
        _state.value = if (isDeckA) cur.copy(deckA = cur.deckA.copy(cuePointMs = pos))
        else cur.copy(deckB = cur.deckB.copy(cuePointMs = pos))
    }

    fun jumpToCueAndPreview(isDeckA: Boolean) {
        ensureInitialized()
        val player = (if (isDeckA) playerA else playerB) ?: return
        val deck = if (isDeckA) _state.value.deckA else _state.value.deckB
        if (deck.track == null) return
        pauseMainPlayerCallback()
        player.seekTo(deck.cuePointMs)
        if (!player.isPlaying) player.play()
    }

    fun setDeckTempo(isDeckA: Boolean, multiplier: Float) {
        val clamped = multiplier.coerceIn(0.85f, 1.15f)
        val player = if (isDeckA) playerA else playerB
        player?.playbackParameters = PlaybackParameters(clamped, 1.0f)
        val cur = _state.value
        _state.value = if (isDeckA) {
            cur.copy(deckA = cur.deckA.copy(tempoMultiplier = clamped), syncLocked = false)
        } else {
            cur.copy(deckB = cur.deckB.copy(tempoMultiplier = clamped), syncLocked = false)
        }
    }

    fun syncDeckBpm(slaveIsDeckA: Boolean) {
        val cur = _state.value
        val master = if (slaveIsDeckA) cur.deckB else cur.deckA
        val slave = if (slaveIsDeckA) cur.deckA else cur.deckB
        if (master.baseBpm <= 0 || slave.baseBpm <= 0) return

        var ratio = master.effectiveBpm / slave.baseBpm.toFloat()
        if (ratio < 0.65f) ratio *= 2f
        if (ratio > 1.45f) ratio *= 0.5f
        val matched = ratio.coerceIn(0.85f, 1.15f)
        setDeckTempo(slaveIsDeckA, matched)
        _state.value = _state.value.copy(syncLocked = true)
    }

    fun toggleEqKill(isDeckA: Boolean, bandGroup: Int) { // 0 = Low, 1 = Mid, 2 = High
        val cur = _state.value
        val deck = if (isDeckA) cur.deckA else cur.deckB
        val updated = when (bandGroup) {
            0 -> deck.copy(killLow = !deck.killLow)
            1 -> deck.copy(killMid = !deck.killMid)
            else -> deck.copy(killHigh = !deck.killHigh)
        }
        _state.value = if (isDeckA) cur.copy(deckA = updated) else cur.copy(deckB = updated)
        applyDeckEq(isDeckA)
    }

    fun setCrossfader(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        _state.value = _state.value.copy(crossfader = clamped)
        applyCrossfaderVolumes(clamped)
    }

    fun setAutoMixEnabled(enabled: Boolean) {
        _state.value = _state.value.copy(autoMixEnabled = enabled)
    }

    /**
     * Magic Sort: Reorders the DJ queue by nearest compatible BPM (including half/double-time compatibility)
     * starting from the currently playing master deck BPM.
     */
    fun magicSortQueue() {
        val cur = _state.value
        val remaining = cur.djQueue.toMutableList()
        if (remaining.size <= 1) return

        var anchorBpm = (if (cur.activeMasterDeck == 'A') cur.deckA.baseBpm else cur.deckB.baseBpm).takeIf { it > 0 } ?: 124
        val sorted = ArrayList<Track>(remaining.size)

        while (remaining.isNotEmpty()) {
            var bestIdx = 0
            var bestDist = Float.MAX_VALUE
            for (i in remaining.indices) {
                val candBpm = (remaining[i].bpm.takeIf { it > 0 } ?: 120).toFloat()
                val d1 = abs(candBpm - anchorBpm)
                val d2 = abs(candBpm * 2f - anchorBpm)
                val d3 = abs(candBpm * 0.5f - anchorBpm)
                val dist = minOf(d1, d2, d3)
                if (dist < bestDist) {
                    bestDist = dist
                    bestIdx = i
                }
            }
            val chosen = remaining.removeAt(bestIdx)
            sorted.add(chosen)
            anchorBpm = chosen.bpm.takeIf { it > 0 } ?: anchorBpm
        }

        _state.value = cur.copy(djQueue = sorted)
    }

    fun triggerManualAutoMixTransition() {
        val target = if (_state.value.activeMasterDeck == 'A') 'B' else 'A'
        triggerAutoMixToDeck(target)
    }

    private fun triggerAutoMixToDeck(targetDeck: Char) {
        val cur = _state.value
        if (cur.isAutoCrossfading) return
        ensureInitialized()

        val incomingIsA = targetDeck == 'A'
        var incomingTrack = if (incomingIsA) cur.deckA.track else cur.deckB.track

        // Pull next track from DJ Queue if incoming deck is empty or already played
        val queue = cur.djQueue.toMutableList()
        if (incomingTrack == null && queue.isNotEmpty()) {
            incomingTrack = queue.removeAt(0)
            _state.value = _state.value.copy(djQueue = queue)
            loadTrackToDeck(incomingTrack, incomingIsA)
        }
        if (incomingTrack == null) return

        transitionJob?.cancel()
        transitionJob = scope.launch {
            _state.value = _state.value.copy(isAutoCrossfading = true)
            pauseMainPlayerCallback()

            val masterBpm = if (incomingIsA) _state.value.deckB.effectiveBpm else _state.value.deckA.effectiveBpm
            val incomingBaseBpm = (if (incomingIsA) _state.value.deckA.baseBpm else _state.value.deckB.baseBpm).toFloat()
            val maxDiffPct = 0.08f + bpmSensitivity * 0.07f
            var ratio = if (incomingBaseBpm > 0f) masterBpm / incomingBaseBpm else 1f
            if (ratio < 0.65f) ratio *= 2f
            if (ratio > 1.45f) ratio *= 0.5f
            val matchedTempo = ratio.coerceIn(1f - maxDiffPct, 1f + maxDiffPct)
            setDeckTempo(incomingIsA, matchedTempo)
            _state.value = _state.value.copy(syncLocked = true)

            val incomingPlayer = if (incomingIsA) playerA else playerB
            val outgoingPlayer = if (incomingIsA) playerB else playerA
            incomingPlayer?.let { p ->
                if (p.playbackState == Player.STATE_ENDED) p.seekTo(0L)
                p.play()
            }

            val totalMs = crossfadeSeconds * 1000L
            val steps = (totalMs / 40L).toInt().coerceAtLeast(20)
            val startCrossfader = _state.value.crossfader
            val targetCrossfader = if (incomingIsA) 0f else 1f

            for (step in 1..steps) {
                val t = step.toFloat() / steps.toFloat()
                val fader = startCrossfader + (targetCrossfader - startCrossfader) * t
                setCrossfader(fader)

                // Automated EQ Bass Swap around midpoint: outgoing bass cuts, incoming bass blooms in
                val outBassCut = (t * 1.4f).coerceIn(0f, 1f)
                val inBassCut = ((1f - t) * 1.4f).coerceIn(0f, 1f)
                if (incomingIsA) {
                    autoMixBassSwapFactorA = inBassCut
                    autoMixBassSwapFactorB = outBassCut
                } else {
                    autoMixBassSwapFactorA = outBassCut
                    autoMixBassSwapFactorB = inBassCut
                }
                applyDeckEq(true)
                applyDeckEq(false)
                delay(40L)
            }

            autoMixBassSwapFactorA = 0f
            autoMixBassSwapFactorB = 0f
            applyDeckEq(true)
            applyDeckEq(false)

            outgoingPlayer?.pause()
            outgoingPlayer?.seekTo(0L)
            // Gradually relax incoming tempo back to 1.0x
            setDeckTempo(incomingIsA, 1.0f)

            // Queue next song onto the freed outgoing deck if available
            val remainingQueue = _state.value.djQueue.toMutableList()
            val nextQueued = remainingQueue.firstOrNull()
            if (nextQueued != null) {
                remainingQueue.removeAt(0)
                _state.value = _state.value.copy(djQueue = remainingQueue)
                loadTrackToDeck(nextQueued, isDeckA = !incomingIsA)
            }

            _state.value = _state.value.copy(
                isAutoCrossfading = false,
                activeMasterDeck = targetDeck,
                syncLocked = false
            )
        }
    }

    private fun applyCrossfaderVolumes(crossfader: Float) {
        // Constant-power crossfade curve
        val angle = crossfader.coerceIn(0f, 1f) * (PI.toFloat() / 2f)
        val volA = cos(angle)
        val volB = sin(angle)
        playerA?.volume = volA
        playerB?.volume = volB
    }

    private fun applyDeckEq(isDeckA: Boolean) {
        val eq = (if (isDeckA) eqA else eqB) ?: return
        val deck = if (isDeckA) _state.value.deckA else _state.value.deckB
        val bassSwapCut = if (isDeckA) autoMixBassSwapFactorA else autoMixBassSwapFactorB

        runCatching {
            val numBands = eq.numberOfBands.toInt()
            val minLevel = eq.bandLevelRange[0]
            val maxLevel = eq.bandLevelRange[1]
            for (b in 0 until numBands) {
                val centerFreqHz = eq.getCenterFreq(b.toShort()) / 1000
                val targetLevel: Short = when {
                    centerFreqHz <= 250 -> {
                        if (deck.killLow) minLevel
                        else (minLevel * bassSwapCut * 0.85f).toInt().toShort()
                    }
                    centerFreqHz <= 2500 -> if (deck.killMid) minLevel else 0
                    else -> if (deck.killHigh) minLevel else 0
                }
                eq.setBandLevel(b.toShort(), targetLevel.coerceIn(minLevel, maxLevel))
            }
        }
    }

    fun release() {
        monitorJob?.cancel()
        transitionJob?.cancel()
        runCatching { eqA?.release() }
        runCatching { eqB?.release() }
        runCatching { playerA?.release() }
        runCatching { playerB?.release() }
        eqA = null; eqB = null
        playerA = null; playerB = null
    }
}
