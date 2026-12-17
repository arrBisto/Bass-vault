package com.example.data.model

import com.squareup.moshi.JsonClass

enum class AudioFormat(val extension: String, val label: String) {
    MP3("mp3", "MP3"),
    FLAC("flac", "FLAC"),
    WAV("wav", "WAV"),
    M4A("m4a", "M4A");

    companion object {
        fun fromExtensionOrMime(ext: String?, mime: String?): AudioFormat? {
            val e = ext?.lowercase().orEmpty()
            val m = mime?.lowercase().orEmpty()
            return when {
                e == "mp3" || m.contains("mpeg") -> MP3
                e == "flac" || m.contains("flac") -> FLAC
                e == "wav" || m.contains("wav") || m.contains("x-wav") -> WAV
                e == "m4a" || e == "mp4" || m.contains("mp4") || m.contains("aac") -> M4A
                else -> null
            }
        }
    }
}

data class Track(
    val uriString: String,
    val filePath: String,
    val displayName: String,
    val title: String,
    val artist: String,
    val album: String,
    val trackNumber: Int,
    val genre: String,
    val durationMs: Long,
    val bitrateKbps: Int,
    val sampleRateHz: Int,
    val format: AudioFormat,
    val bpm: Int,
    val folderPath: String,
    val folderLabel: String,
    val artworkUri: String?,
    val waveformPeaks: List<Float>,
    val dateAddedSec: Long
) {
    val formatSpecLabel: String
        get() {
            val khz = if (sampleRateHz > 0) "${sampleRateHz / 1000}kHz" else ""
            val kbps = if (bitrateKbps > 0) "${bitrateKbps}kbps" else ""
            return listOf(format.label, khz, kbps).filter { it.isNotBlank() }.joinToString(" • ")
        }
}

data class AlbumGroup(
    val id: String,
    val name: String,
    val artist: String,
    val artworkUri: String?,
    val tracks: List<Track>
)

data class ArtistGroup(
    val name: String,
    val albumCount: Int,
    val artworkUri: String?,
    val tracks: List<Track>
)

data class PlaylistSummary(
    val id: Long,
    val name: String,
    val tracks: List<Track>
)

enum class AudioOutputDeviceType(val label: String) {
    SPEAKER("ROG Stereo Speakers"),
    WIRED_DAC("Wired / Quad-DAC"),
    BLUETOOTH("Bluetooth Audio")
}

@JsonClass(generateAdapter = true)
data class EqProfile(
    val name: String = "Flat Reference",
    val preAmpDb: Float = 0f,
    val bandGainsDb: List<Float> = List(10) { 0f },
    val bassBoostStrength: Int = 0, // 0..1000
    val virtualizerStrength: Int = 0, // 0..1000
    val limiterEnabled: Boolean = true
) {
    companion object {
        val BAND_LABELS = listOf("31", "62", "125", "250", "500", "1K", "2K", "4K", "8K", "16K")
        val BAND_FREQUENCIES_HZ = listOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)

        val DEFAULT_SPEAKER = EqProfile(
            name = "ROG Front Stereo",
            preAmpDb = 1.5f,
            bandGainsDb = listOf(1.0f, 2.0f, 2.5f, 1.0f, 0.0f, 0.5f, 1.5f, 2.5f, 3.0f, 2.0f),
            bassBoostStrength = 250,
            virtualizerStrength = 350,
            limiterEnabled = true
        )

        val DEFAULT_WIRED = EqProfile(
            name = "Quad-DAC Sub-Bass",
            preAmpDb = 0.0f,
            bandGainsDb = listOf(5.5f, 4.5f, 3.0f, 1.0f, 0.0f, 0.5f, 1.5f, 2.5f, 3.5f, 3.0f),
            bassBoostStrength = 680,
            virtualizerStrength = 420,
            limiterEnabled = true
        )

        val DEFAULT_BLUETOOTH = EqProfile(
            name = "Wireless Punch",
            preAmpDb = 1.0f,
            bandGainsDb = listOf(4.5f, 3.5f, 2.0f, 0.5f, 0.0f, 1.0f, 2.0f, 2.5f, 3.0f, 2.5f),
            bassBoostStrength = 540,
            virtualizerStrength = 380,
            limiterEnabled = true
        )
    }
}

enum class VisualiserStyle(val displayName: String, val defaultPrimary: Long, val defaultSecondary: Long) {
    NEON_SPECTRUM_BARS("Neon Spectrum Bars", 0xFF00E5FF, 0xFFFF1E8A),
    LIQUID_WAVEFORM_3D("3D Liquid Waveform", 0xFF00E5FF, 0xFFA855F7),
    RADIAL_PULSE_RING("Radial Pulse Ring", 0xFFFF1E8A, 0xFF00E5FF),
    PARTICLE_VORTEX("Particle Vortex", 0xFFA855F7, 0xFF22FF44),
    CLUB_LASER_SHOW("Club Laser Show", 0xFF22FF44, 0xFF00E5FF),
    BEAT_STROBE_MATRIX("Beat Strobe Matrix", 0xFFFFAE00, 0xFFFF1E8A),
    PLASMA_ENERGY_ORB("Plasma Energy Orb", 0xFF00E5FF, 0xFFFF1744),
    RETRO_OSCILLOSCOPE("Retro Oscilloscope", 0xFF22FF44, 0xFF00E5FF),
    CYBER_TUNNEL("Cyber Tunnel", 0xFFA855F7, 0xFFFF1E8A),
    DUAL_MIRROR_WAVE("Dual-Channel Mirror Wave", 0xFF00E5FF, 0xFFFFAE00)
}

@JsonClass(generateAdapter = true)
data class VisualiserPalette(
    val primaryArgb: Long,
    val secondaryArgb: Long,
    val dualTone: Boolean = true
)

@JsonClass(generateAdapter = true)
data class TabColorSettings(
    val songsArgb: Long = 0xFF00E5FF,
    val albumsArgb: Long = 0xFFFF1E8A,
    val artistsArgb: Long = 0xFFA855F7,
    val playlistsArgb: Long = 0xFF22FF44,
    val djBoothArgb: Long = 0xFFFFAE00,
    val settingsArgb: Long = 0xFFD8E4F8
)

@JsonClass(generateAdapter = true)
data class AppSettings(
    val selectedFolderUris: List<String> = emptyList(),
    val frameRateHz: Int = 144,
    val strobeIntensity: Float = 0.65f,
    val crossfadeSeconds: Int = 8,
    val bpmSyncSensitivity: Float = 0.75f,
    val gaplessPlayback: Boolean = true,
    val activeVisualiser: String = VisualiserStyle.NEON_SPECTRUM_BARS.name,
    val tabGlowPulsating: Boolean = true,
    val tabColors: TabColorSettings = TabColorSettings(),
    val visualiserPalettes: Map<String, VisualiserPalette> = VisualiserStyle.entries.associate {
        it.name to VisualiserPalette(it.defaultPrimary, it.defaultSecondary, dualTone = true)
    },
    val speakerProfile: EqProfile = EqProfile.DEFAULT_SPEAKER,
    val wiredProfile: EqProfile = EqProfile.DEFAULT_WIRED,
    val bluetoothProfile: EqProfile = EqProfile.DEFAULT_BLUETOOTH
)

@JsonClass(generateAdapter = true)
data class BackupPlaylistEntry(
    val name: String,
    val trackUris: List<String>
)

@JsonClass(generateAdapter = true)
data class BassVaultBackup(
    val version: Int = 1,
    val exportedAtMs: Long = System.currentTimeMillis(),
    val settings: AppSettings,
    val customPresets: List<EqProfile> = emptyList(),
    val playlists: List<BackupPlaylistEntry> = emptyList()
)

enum class SongSortOrder(val label: String) {
    TITLE("Title A–Z"),
    ARTIST("Artist"),
    ALBUM("Album"),
    BPM("BPM"),
    DURATION("Duration"),
    RECENT("Recently Added")
}

data class AudioTagDraft(
    val title: String,
    val artist: String,
    val album: String,
    val trackNumber: String,
    val genre: String,
    val newArtworkUri: String? = null
)
