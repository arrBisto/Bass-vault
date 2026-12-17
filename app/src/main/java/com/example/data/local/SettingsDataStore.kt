package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppSettings
import com.example.data.model.AudioOutputDeviceType
import com.example.data.model.EqProfile
import com.example.data.model.TabColorSettings
import com.example.data.model.VisualiserPalette
import com.example.data.model.VisualiserStyle
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.bassVaultDataStore: DataStore<Preferences> by preferencesDataStore(name = "bass_vault_settings")

class SettingsRepository(private val context: Context) {

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
    private val settingsAdapter = moshi.adapter(AppSettings::class.java)
    private val settingsKey = stringPreferencesKey("app_settings_json")

    val settingsFlow: Flow<AppSettings> = context.bassVaultDataStore.data.map { prefs ->
        val json = prefs[settingsKey]
        if (json.isNullOrBlank()) {
            AppSettings()
        } else {
            runCatching { settingsAdapter.fromJson(json) }.getOrNull() ?: AppSettings()
        }
    }

    suspend fun updateSettings(transform: (AppSettings) -> AppSettings) {
        context.bassVaultDataStore.edit { prefs ->
            val current = prefs[settingsKey]?.let {
                runCatching { settingsAdapter.fromJson(it) }.getOrNull()
            } ?: AppSettings()
            val updated = transform(current)
            prefs[settingsKey] = settingsAdapter.toJson(updated)
        }
    }

    suspend fun replaceSettings(settings: AppSettings) {
        context.bassVaultDataStore.edit { prefs ->
            prefs[settingsKey] = settingsAdapter.toJson(settings)
        }
    }

    suspend fun addMusicFolderUri(uriString: String) = updateSettings { s ->
        if (s.selectedFolderUris.contains(uriString)) s
        else s.copy(selectedFolderUris = s.selectedFolderUris + uriString)
    }

    suspend fun removeMusicFolderUri(uriString: String) = updateSettings { s ->
        s.copy(selectedFolderUris = s.selectedFolderUris - uriString)
    }

    suspend fun setFrameRateHz(hz: Int) = updateSettings { s ->
        s.copy(frameRateHz = if (hz >= 120) 144 else 60)
    }

    suspend fun setStrobeIntensity(intensity: Float) = updateSettings { s ->
        s.copy(strobeIntensity = intensity.coerceIn(0.1f, 1.0f))
    }

    suspend fun setCrossfadeSeconds(seconds: Int) = updateSettings { s ->
        s.copy(crossfadeSeconds = seconds.coerceIn(4, 16))
    }

    suspend fun setBpmSyncSensitivity(value: Float) = updateSettings { s ->
        s.copy(bpmSyncSensitivity = value.coerceIn(0.1f, 1.0f))
    }

    suspend fun setGaplessPlayback(enabled: Boolean) = updateSettings { s ->
        s.copy(gaplessPlayback = enabled)
    }

    suspend fun setActiveVisualiser(style: VisualiserStyle) = updateSettings { s ->
        s.copy(activeVisualiser = style.name)
    }

    suspend fun updateTabColors(tabColors: TabColorSettings) = updateSettings { s ->
        s.copy(tabColors = tabColors)
    }

    suspend fun setTabGlowPulsating(enabled: Boolean) = updateSettings { s ->
        s.copy(tabGlowPulsating = enabled)
    }

    suspend fun updateVisualiserPalette(style: VisualiserStyle, palette: VisualiserPalette) = updateSettings { s ->
        val updated = s.visualiserPalettes.toMutableMap()
        updated[style.name] = palette
        s.copy(visualiserPalettes = updated)
    }

    suspend fun updateEqProfile(deviceType: AudioOutputDeviceType, profile: EqProfile) = updateSettings { s ->
        when (deviceType) {
            AudioOutputDeviceType.SPEAKER -> s.copy(speakerProfile = profile)
            AudioOutputDeviceType.WIRED_DAC -> s.copy(wiredProfile = profile)
            AudioOutputDeviceType.BLUETOOTH -> s.copy(bluetoothProfile = profile)
        }
    }
}
