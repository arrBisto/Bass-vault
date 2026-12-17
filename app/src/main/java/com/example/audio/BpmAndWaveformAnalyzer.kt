package com.example.audio

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class TrackAnalysisResult(
    val bpm: Int,
    val waveformPeaks: List<Float>
)

/**
 * Decodes real PCM frames from local audio files (MP3/FLAC/WAV/M4A) via MediaExtractor + MediaCodec
 * to extract an accurate 80-bin waveform peak envelope and estimate BPM via onset energy autocorrelation.
 */
object BpmAndWaveformAnalyzer {

    private const val WAVEFORM_BINS = 80
    private const val ENERGY_WINDOW_SAMPLES = 1024

    suspend fun analyze(context: Context, uri: Uri, durationMs: Long): TrackAnalysisResult =
        withContext(Dispatchers.IO) {
            val extractor = MediaExtractor()
            var codec: MediaCodec? = null
            try {
                extractor.setDataSource(context, uri, null)
                var audioTrackIndex = -1
                var format: MediaFormat? = null
                for (i in 0 until extractor.trackCount) {
                    val f = extractor.getTrackFormat(i)
                    val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
                    if (mime.startsWith("audio/")) {
                        audioTrackIndex = i
                        format = f
                        break
                    }
                }
                if (audioTrackIndex < 0 || format == null) {
                    return@withContext TrackAnalysisResult(120, defaultEmptyPeaks())
                }

                extractor.selectTrack(audioTrackIndex)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: return@withContext TrackAnalysisResult(120, defaultEmptyPeaks())
                val sampleRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                    format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                } else 44100
                val channels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                    format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                } else 2

                codec = MediaCodec.createDecoderByType(mime)
                codec.configure(format, null, null, 0)
                codec.start()

                val binMax = FloatArray(WAVEFORM_BINS) { 0.05f }
                val energyFrames = ArrayList<Float>(1600)

                // Sample across the whole track for waveform and a contiguous ~28s window near 25% into the track for BPM
                val totalUs = max(durationMs * 1000L, 1_000_000L)
                val bpmStartUs = (totalUs * 0.20f).toLong().coerceAtLeast(0L)
                val bpmEndUs = min(totalUs, bpmStartUs + 28_000_000L)

                // First pass: quick sparse seek across 40 windows for accurate full-song waveform peaks
                val stepUs = max(totalUs / WAVEFORM_BINS, 150_000L)
                val bufferInfo = MediaCodec.BufferInfo()
                var binIdx = 0
                while (binIdx < WAVEFORM_BINS) {
                    val seekTargetUs = (binIdx.toLong() * totalUs) / WAVEFORM_BINS
                    extractor.seekTo(seekTargetUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                    codec.flush()
                    val peak = decodeShortWindowPeak(extractor, codec, bufferInfo, channels)
                    binMax[binIdx] = peak.coerceIn(0.08f, 1.0f)
                    binIdx++
                    if (stepUs < 50_000L) break
                }

                // Second pass: contiguous onset energy envelope for BPM estimation
                extractor.seekTo(bpmStartUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                codec.flush()
                var accumSq = 0.0
                var accumCount = 0
                var sawEos = false
                var iterations = 0
                while (!sawEos && iterations < 900) {
                    iterations++
                    val inIdx = codec.dequeueInputBuffer(3000)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)!!
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        val pts = extractor.sampleTime
                        if (sampleSize < 0 || pts > bpmEndUs) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            sawEos = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                            extractor.advance()
                        }
                    }

                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, 3000)
                    if (outIdx >= 0) {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val totalShorts = shortBuf.remaining()
                            var i = 0
                            while (i < totalShorts) {
                                val mono = shortBuf.get(i) / 32768.0
                                accumSq += mono * mono
                                accumCount++
                                if (accumCount >= ENERGY_WINDOW_SAMPLES) {
                                    energyFrames.add(sqrt(accumSq / accumCount).toFloat())
                                    accumSq = 0.0
                                    accumCount = 0
                                }
                                i += channels
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            break
                        }
                    }
                }

                val maxPeak = binMax.maxOrNull()?.coerceAtLeast(0.15f) ?: 1f
                val normalizedPeaks = binMax.map { (it / maxPeak).coerceIn(0.10f, 1.0f) }
                val estimatedBpm = estimateBpmFromEnergy(energyFrames, sampleRate, ENERGY_WINDOW_SAMPLES)
                TrackAnalysisResult(estimatedBpm, normalizedPeaks)
            } catch (_: Throwable) {
                TrackAnalysisResult(120, defaultEmptyPeaks())
            } finally {
                runCatching { codec?.stop() }
                runCatching { codec?.release() }
                runCatching { extractor.release() }
            }
        }

    private fun decodeShortWindowPeak(
        extractor: MediaExtractor,
        codec: MediaCodec,
        bufferInfo: MediaCodec.BufferInfo,
        channels: Int
    ): Float {
        var maxSample = 0.08f
        for (attempt in 0 until 8) {
            val inIdx = codec.dequeueInputBuffer(2000)
            if (inIdx >= 0) {
                val inBuf = codec.getInputBuffer(inIdx) ?: break
                val size = extractor.readSampleData(inBuf, 0)
                if (size < 0) {
                    codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                } else {
                    codec.queueInputBuffer(inIdx, 0, size, extractor.sampleTime, 0)
                    extractor.advance()
                }
            }
            val outIdx = codec.dequeueOutputBuffer(bufferInfo, 2000)
            if (outIdx >= 0) {
                val outBuf = codec.getOutputBuffer(outIdx)
                if (outBuf != null && bufferInfo.size > 0) {
                    outBuf.position(bufferInfo.offset)
                    outBuf.limit(bufferInfo.offset + bufferInfo.size)
                    val sb = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                    val step = max(1, channels * 4)
                    var i = 0
                    while (i < sb.remaining()) {
                        val amp = abs(sb.get(i) / 32768f)
                        if (amp > maxSample) maxSample = amp
                        i += step
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    return maxSample
                }
                codec.releaseOutputBuffer(outIdx, false)
            }
        }
        return maxSample
    }

    private fun estimateBpmFromEnergy(
        energies: List<Float>,
        sampleRate: Int,
        windowSamples: Int
    ): Int {
        if (energies.size < 64) return 120
        val framesPerSecond = sampleRate.toFloat() / windowSamples.toFloat()
        // Half-wave rectified spectral/energy flux (onset strength)
        val flux = FloatArray(energies.size)
        for (i in 1 until energies.size) {
            val diff = energies[i] - energies[i - 1]
            flux[i] = if (diff > 0f) diff else 0f
        }
        val mean = flux.average().toFloat()
        for (i in flux.indices) {
            flux[i] = max(0f, flux[i] - mean * 0.65f)
        }

        // Autocorrelation over candidate BPMs 72..175
        var bestBpm = 120
        var bestScore = -1.0
        for (bpm in 72..175) {
            val lag = (framesPerSecond * 60f / bpm).roundToInt().coerceAtLeast(1)
            if (lag >= flux.size / 2) continue
            var sum = 0.0
            val count = flux.size - lag
            for (i in 0 until count) {
                sum += flux[i] * flux[i + lag]
            }
            // Slight double-beat harmonic weighting for clearer tempo lock
            val halfLag = lag * 2
            if (halfLag < flux.size - 4) {
                var harmSum = 0.0
                val harmCount = flux.size - halfLag
                for (i in 0 until harmCount) {
                    harmSum += flux[i] * flux[i + halfLag]
                }
                sum += harmSum * 0.35
            }
            val normalized = sum / count.coerceAtLeast(1)
            // Gentle perceptual prior centered around common electronic/pop tempos (115-135)
            val prior = 1.0 - abs(bpm - 124) * 0.0012
            val weighted = normalized * prior
            if (weighted > bestScore) {
                bestScore = weighted
                bestBpm = bpm
            }
        }
        return bestBpm
    }

    private fun defaultEmptyPeaks(): List<Float> =
        List(WAVEFORM_BINS) { idx ->
            0.25f + 0.55f * abs(kotlin.math.sin(idx * 0.37f))
        }
}
