package com.example.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import com.example.data.model.AudioOutputDeviceType
import com.example.data.model.EqProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Hardware-accelerated 10-Band Studio Graphic Equaliser, Pre-Amp, Bass Boost,
 * 3D Stereo Virtualizer, Dynamic Anti-Clipper Limiter, and Smart Output Device Profiler.
 */
class BassVaultDspEngine(context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _activeDeviceType = MutableStateFlow(detectCurrentOutputDevice())
    val activeDeviceType: StateFlow<AudioOutputDeviceType> = _activeDeviceType.asStateFlow()

    private var currentSessionId: Int = 0
    private var dynamicsProcessing: DynamicsProcessing? = null
    private var fallbackEqualizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var currentProfile: EqProfile = EqProfile.DEFAULT_SPEAKER

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            _activeDeviceType.value = detectCurrentOutputDevice()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            _activeDeviceType.value = detectCurrentOutputDevice()
        }
    }

    init {
        audioManager.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
    }

    fun detectCurrentOutputDevice(): AudioOutputDeviceType {
        val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val hasBluetooth = devices.any {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                it.type == AudioDeviceInfo.TYPE_HEARING_AID
        }
        val hasWired = devices.any {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                it.type == AudioDeviceInfo.TYPE_AUX_LINE
        }
        return when {
            hasWired -> AudioOutputDeviceType.WIRED_DAC
            hasBluetooth -> AudioOutputDeviceType.BLUETOOTH
            else -> AudioOutputDeviceType.SPEAKER
        }
    }

    fun attachToAudioSession(audioSessionId: Int, profile: EqProfile) {
        if (audioSessionId <= 0) return
        if (currentSessionId == audioSessionId && (dynamicsProcessing != null || fallbackEqualizer != null)) {
            applyProfile(profile)
            return
        }
        releaseEffects()
        currentSessionId = audioSessionId
        currentProfile = profile

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            initDynamicsProcessing(audioSessionId)
        } else {
            initFallbackEqualizer(audioSessionId)
        }

        runCatching {
            bassBoost = BassBoost(0, audioSessionId).apply { enabled = true }
        }
        runCatching {
            virtualizer = Virtualizer(0, audioSessionId).apply { enabled = true }
        }
        applyProfile(profile)
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun initDynamicsProcessing(sessionId: Int) {
        runCatching {
            val cfg = DynamicsProcessing.Config.Builder(
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                2, // stereo channels
                true, 10, // 10-band Pre-EQ
                false, 0, // MBC disabled
                false, 0, // Post-EQ disabled
                true // Dynamic Anti-Clipper Limiter enabled
            ).build()

            dynamicsProcessing = DynamicsProcessing(0, sessionId, cfg).apply {
                enabled = true
                // Configure 10 exact studio bands
                for (bandIdx in 0 until 10) {
                    val cutoff = EqProfile.BAND_FREQUENCIES_HZ[bandIdx]
                    val eqBand = DynamicsProcessing.EqBand(true, cutoff, 0f)
                    setPreEqBandAllChannelsTo(bandIdx, eqBand)
                }
            }
        }.onFailure {
            initFallbackEqualizer(sessionId)
        }
    }

    private fun initFallbackEqualizer(sessionId: Int) {
        runCatching {
            fallbackEqualizer = Equalizer(0, sessionId).apply { enabled = true }
        }
    }

    fun applyProfile(profile: EqProfile) {
        currentProfile = profile
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            dynamicsProcessing?.let { dp ->
                runCatching {
                    dp.setInputGainAllChannelsTo(profile.preAmpDb.coerceIn(-12f, 12f))
                    for (i in 0 until 10) {
                        val gain = profile.bandGainsDb.getOrElse(i) { 0f }.coerceIn(-15f, 15f)
                        val band = DynamicsProcessing.EqBand(true, EqProfile.BAND_FREQUENCIES_HZ[i], gain)
                        dp.setPreEqBandAllChannelsTo(i, band)
                    }
                    val limiter = if (profile.limiterEnabled) {
                        DynamicsProcessing.Limiter(
                            true, // inUse
                            true, // enabled
                            0, // linkGroup
                            1.5f, // attackTime ms
                            70f, // releaseTime ms
                            12f, // high ratio brickwall protection
                            -1.2f, // threshold dB
                            0f // postGain dB
                        )
                    } else {
                        DynamicsProcessing.Limiter(false, false, 0, 1.5f, 70f, 1f, 0f, 0f)
                    }
                    dp.setLimiterAllChannelsTo(limiter)
                }
            }
        }

        fallbackEqualizer?.let { eq ->
            runCatching {
                val numBands = eq.numberOfBands.toInt()
                val range = eq.bandLevelRange
                val minLevel = range[0].toFloat()
                val maxLevel = range[1].toFloat()
                for (b in 0 until numBands) {
                    val mappedIdx = ((b.toFloat() / numBands) * 10).toInt().coerceIn(0, 9)
                    val totalGain = (profile.bandGainsDb.getOrElse(mappedIdx) { 0f } + profile.preAmpDb * 0.5f)
                    val millibels = (totalGain * 100f).coerceIn(minLevel, maxLevel).toInt().toShort()
                    eq.setBandLevel(b.toShort(), millibels)
                }
            }
        }

        bassBoost?.let { bb ->
            runCatching {
                if (bb.strengthSupported) {
                    bb.setStrength(profile.bassBoostStrength.coerceIn(0, 1000).toShort())
                }
                bb.enabled = profile.bassBoostStrength > 0
            }
        }

        virtualizer?.let { virt ->
            runCatching {
                if (virt.strengthSupported) {
                    virt.setStrength(profile.virtualizerStrength.coerceIn(0, 1000).toShort())
                }
                virt.enabled = profile.virtualizerStrength > 0
            }
        }
    }

    fun releaseEffects() {
        runCatching { dynamicsProcessing?.release() }
        runCatching { fallbackEqualizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        dynamicsProcessing = null
        fallbackEqualizer = null
        bassBoost = null
        virtualizer = null
        currentSessionId = 0
    }

    fun shutdown() {
        runCatching { audioManager.unregisterAudioDeviceCallback(deviceCallback) }
        releaseEffects()
    }
}
