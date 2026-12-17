package com.example

import android.app.Application
import com.example.audio.BassVaultDspEngine
import com.example.audio.FftAudioProcessor
import com.example.audio.PlaybackCoordinator
import com.example.data.local.BassVaultDatabase
import com.example.data.local.SettingsRepository
import com.example.data.model.AppSettings
import com.example.data.model.AudioOutputDeviceType
import com.example.data.scanner.MediaScannerRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BassVaultApp : Application() {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    lateinit var database: BassVaultDatabase
        private set
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var scannerRepository: MediaScannerRepository
        private set
    lateinit var fftAudioProcessor: FftAudioProcessor
        private set
    lateinit var dspEngine: BassVaultDspEngine
        private set
    lateinit var playbackCoordinator: PlaybackCoordinator
        private set

    private var lastSettings: AppSettings = AppSettings()

    override fun onCreate() {
        super.onCreate()
        database = BassVaultDatabase.getInstance(this)
        settingsRepository = SettingsRepository(this)
        scannerRepository = MediaScannerRepository(this, database.trackDao())
        fftAudioProcessor = FftAudioProcessor()
        dspEngine = BassVaultDspEngine(this)
        playbackCoordinator = PlaybackCoordinator(this)

        appScope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                lastSettings = settings
                val activeProfile = when (dspEngine.activeDeviceType.value) {
                    AudioOutputDeviceType.SPEAKER -> settings.speakerProfile
                    AudioOutputDeviceType.WIRED_DAC -> settings.wiredProfile
                    AudioOutputDeviceType.BLUETOOTH -> settings.bluetoothProfile
                }
                dspEngine.applyProfile(activeProfile)
                playbackCoordinator.setGaplessPlayback(settings.gaplessPlayback)
            }
        }

        appScope.launch {
            dspEngine.activeDeviceType.collect { deviceType ->
                val settings = settingsRepository.settingsFlow.first()
                val profile = when (deviceType) {
                    AudioOutputDeviceType.SPEAKER -> settings.speakerProfile
                    AudioOutputDeviceType.WIRED_DAC -> settings.wiredProfile
                    AudioOutputDeviceType.BLUETOOTH -> settings.bluetoothProfile
                }
                dspEngine.applyProfile(profile)
            }
        }
    }

    fun onMainAudioSessionReady(audioSessionId: Int) {
        val deviceType = dspEngine.activeDeviceType.value
        val profile = when (deviceType) {
            AudioOutputDeviceType.SPEAKER -> lastSettings.speakerProfile
            AudioOutputDeviceType.WIRED_DAC -> lastSettings.wiredProfile
            AudioOutputDeviceType.BLUETOOTH -> lastSettings.bluetoothProfile
        }
        dspEngine.attachToAudioSession(audioSessionId, profile)
    }
}
