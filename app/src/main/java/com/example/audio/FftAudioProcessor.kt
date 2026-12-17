package com.example.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class AudioVisualFrame(
    val spectrum: FloatArray = FloatArray(64),
    val leftWave: FloatArray = FloatArray(128),
    val rightWave: FloatArray = FloatArray(128),
    val bassEnergy: Float = 0f,
    val midEnergy: Float = 0f,
    val highEnergy: Float = 0f,
    val beatPulse: Float = 0f,
    val timestampNs: Long = 0L
) {
    override fun equals(other: Any?): Boolean = other is AudioVisualFrame && timestampNs == other.timestampNs
    override fun hashCode(): Int = timestampNs.hashCode()
}

/**
 * Real-time ExoPlayer PCM AudioProcessor tap performing a 1024-point Cooley-Tukey Radix-2 FFT
 * with Hann windowing and dual-channel stereo waveform extraction for 60Hz/144Hz visualisers.
 */
@OptIn(UnstableApi::class)
class FftAudioProcessor : BaseAudioProcessor() {

    companion object {
        private const val FFT_SIZE = 1024
        private const val NUM_BANDS = 64
        private const val WAVE_SAMPLES = 128
    }

    private val _visualFrame = MutableStateFlow(AudioVisualFrame())
    val visualFrame: StateFlow<AudioVisualFrame> = _visualFrame.asStateFlow()

    private val ringLeft = FloatArray(FFT_SIZE)
    private val ringRight = FloatArray(FFT_SIZE)
    private var ringWritePos = 0
    private var samplesSinceEmit = 0

    private val hannWindow = FloatArray(FFT_SIZE) { i ->
        (0.5 * (1.0 - cos(2.0 * PI * i / (FFT_SIZE - 1)))).toFloat()
    }
    private val fftReal = FloatArray(FFT_SIZE)
    private val fftImag = FloatArray(FFT_SIZE)
    private val smoothedBands = FloatArray(NUM_BANDS)
    private var prevBassEnergy = 0f
    private var beatEnvelope = 0f

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val outBuf = replaceOutputBuffer(remaining)
        val duplicate = inputBuffer.slice().order(ByteOrder.LITTLE_ENDIAN)
        outBuf.put(inputBuffer)
        outBuf.flip()

        val channels = max(1, inputAudioFormat.channelCount)
        val sampleRate = max(8000, inputAudioFormat.sampleRate)
        val emitIntervalSamples = max(256, sampleRate / 144)

        when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT -> {
                val shortBuf = duplicate.asShortBuffer()
                val total = shortBuf.remaining()
                var i = 0
                while (i < total) {
                    val l = shortBuf.get(i) / 32768f
                    val r = if (channels > 1 && i + 1 < total) shortBuf.get(i + 1) / 32768f else l
                    ringLeft[ringWritePos] = l
                    ringRight[ringWritePos] = r
                    ringWritePos = (ringWritePos + 1) % FFT_SIZE
                    samplesSinceEmit++
                    if (samplesSinceEmit >= emitIntervalSamples) {
                        samplesSinceEmit = 0
                        computeAndEmitFft(sampleRate)
                    }
                    i += channels
                }
            }

            C.ENCODING_PCM_FLOAT -> {
                val floatBuf = duplicate.asFloatBuffer()
                val total = floatBuf.remaining()
                var i = 0
                while (i < total) {
                    val l = floatBuf.get(i).coerceIn(-1f, 1f)
                    val r = if (channels > 1 && i + 1 < total) floatBuf.get(i + 1).coerceIn(-1f, 1f) else l
                    ringLeft[ringWritePos] = l
                    ringRight[ringWritePos] = r
                    ringWritePos = (ringWritePos + 1) % FFT_SIZE
                    samplesSinceEmit++
                    if (samplesSinceEmit >= emitIntervalSamples) {
                        samplesSinceEmit = 0
                        computeAndEmitFft(sampleRate)
                    }
                    i += channels
                }
            }
        }
    }

    private fun computeAndEmitFft(sampleRate: Int) {
        val leftWave = FloatArray(WAVE_SAMPLES)
        val rightWave = FloatArray(WAVE_SAMPLES)
        val stride = FFT_SIZE / WAVE_SAMPLES

        for (i in 0 until FFT_SIZE) {
            val idx = (ringWritePos + i) % FFT_SIZE
            val mono = 0.5f * (ringLeft[idx] + ringRight[idx])
            fftReal[i] = mono * hannWindow[i]
            fftImag[i] = 0f
            if (i % stride == 0) {
                val wIdx = i / stride
                if (wIdx < WAVE_SAMPLES) {
                    leftWave[wIdx] = ringLeft[idx]
                    rightWave[wIdx] = ringRight[idx]
                }
            }
        }

        radix2Fft(fftReal, fftImag)

        val halfSize = FFT_SIZE / 2
        val minFreq = 24f
        val maxFreq = min(sampleRate / 2f, 18500f)
        val logRatio = maxFreq / minFreq

        val bands = FloatArray(NUM_BANDS)
        var bassSum = 0f
        var bassCount = 0
        var midSum = 0f
        var midCount = 0
        var highSum = 0f
        var highCount = 0

        for (b in 0 until NUM_BANDS) {
            val fLow = minFreq * Math.pow(logRatio.toDouble(), b.toDouble() / NUM_BANDS).toFloat()
            val fHigh = minFreq * Math.pow(logRatio.toDouble(), (b + 1).toDouble() / NUM_BANDS).toFloat()
            val binStart = ((fLow * FFT_SIZE) / sampleRate).toInt().coerceIn(1, halfSize - 1)
            val binEnd = ((fHigh * FFT_SIZE) / sampleRate).toInt().coerceIn(binStart, halfSize - 1)

            var magMax = 0f
            for (k in binStart..binEnd) {
                val re = fftReal[k]
                val im = fftImag[k]
                val mag = sqrt(re * re + im * im) / (FFT_SIZE * 0.25f)
                if (mag > magMax) magMax = mag
            }
            val dbNorm = if (magMax > 1e-5f) {
                ((20f * log10(magMax) + 48f) / 48f).coerceIn(0f, 1f)
            } else 0f

            // Fast attack, smooth decay for crisp 144Hz motion
            val prev = smoothedBands[b]
            val next = if (dbNorm > prev) prev * 0.28f + dbNorm * 0.72f else prev * 0.84f + dbNorm * 0.16f
            smoothedBands[b] = next
            bands[b] = next

            when {
                b < 14 -> { bassSum += next; bassCount++ }
                b < 42 -> { midSum += next; midCount++ }
                else -> { highSum += next; highCount++ }
            }
        }

        val bass = if (bassCount > 0) bassSum / bassCount else 0f
        val mid = if (midCount > 0) midSum / midCount else 0f
        val high = if (highCount > 0) highSum / highCount else 0f

        val bassDelta = (bass - prevBassEnergy).coerceAtLeast(0f)
        prevBassEnergy = prevBassEnergy * 0.78f + bass * 0.22f
        beatEnvelope = max(beatEnvelope * 0.86f, (bassDelta * 3.8f + bass * 0.45f).coerceIn(0f, 1f))

        _visualFrame.value = AudioVisualFrame(
            spectrum = bands,
            leftWave = leftWave,
            rightWave = rightWave,
            bassEnergy = bass,
            midEnergy = mid,
            highEnergy = high,
            beatPulse = beatEnvelope,
            timestampNs = System.nanoTime()
        )
    }

    private fun radix2Fft(real: FloatArray, imag: FloatArray) {
        val n = real.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = real[i]; real[i] = real[j]; real[j] = tr
                val ti = imag[i]; imag[i] = imag[j]; imag[j] = ti
            }
        }
        var len = 2
        while (len <= n) {
            val half = len shr 1
            val ang = (-2.0 * PI / len)
            val wLenRe = cos(ang).toFloat()
            val wLenIm = sin(ang).toFloat()
            var i = 0
            while (i < n) {
                var wRe = 1f
                var wIm = 0f
                for (k in 0 until half) {
                    val evenIdx = i + k
                    val oddIdx = evenIdx + half
                    val uRe = real[evenIdx]
                    val uIm = imag[evenIdx]
                    val vRe = real[oddIdx] * wRe - imag[oddIdx] * wIm
                    val vIm = real[oddIdx] * wIm + imag[oddIdx] * wRe
                    real[evenIdx] = uRe + vRe
                    imag[evenIdx] = uIm + vIm
                    real[oddIdx] = uRe - vRe
                    imag[oddIdx] = uIm - vIm
                    val nextWRe = wRe * wLenRe - wIm * wLenIm
                    wIm = wRe * wLenIm + wIm * wLenRe
                    wRe = nextWRe
                }
                i += len
            }
            len = len shl 1
        }
    }

    fun emitIdleDecay() {
        var anyNonZero = false
        for (i in smoothedBands.indices) {
            smoothedBands[i] *= 0.85f
            if (smoothedBands[i] > 0.005f) anyNonZero = true else smoothedBands[i] = 0f
        }
        beatEnvelope *= 0.85f
        if (anyNonZero || beatEnvelope > 0.01f) {
            _visualFrame.value = AudioVisualFrame(
                spectrum = smoothedBands.copyOf(),
                leftWave = FloatArray(WAVE_SAMPLES),
                rightWave = FloatArray(WAVE_SAMPLES),
                bassEnergy = _visualFrame.value.bassEnergy * 0.85f,
                midEnergy = _visualFrame.value.midEnergy * 0.85f,
                highEnergy = _visualFrame.value.highEnergy * 0.85f,
                beatPulse = beatEnvelope,
                timestampNs = System.nanoTime()
            )
        }
    }
}
