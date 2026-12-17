package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.Junction
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import com.example.data.model.AudioFormat
import com.example.data.model.EqProfile
import com.example.data.model.Track
import kotlinx.coroutines.flow.Flow
import java.util.Locale

@Entity(tableName = "tracks")
data class TrackEntity(
    @PrimaryKey val uriString: String,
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
    val formatName: String,
    val bpm: Int,
    val folderPath: String,
    val folderLabel: String,
    val artworkUri: String?,
    val waveformCsv: String,
    val dateAddedSec: Long
) {
    fun toDomain(): Track = Track(
        uriString = uriString,
        filePath = filePath,
        displayName = displayName,
        title = title,
        artist = artist,
        album = album,
        trackNumber = trackNumber,
        genre = genre,
        durationMs = durationMs,
        bitrateKbps = bitrateKbps,
        sampleRateHz = sampleRateHz,
        format = AudioFormat.entries.firstOrNull { it.name == formatName } ?: AudioFormat.MP3,
        bpm = bpm,
        folderPath = folderPath,
        folderLabel = folderLabel,
        artworkUri = artworkUri,
        waveformPeaks = if (waveformCsv.isBlank()) emptyList()
        else waveformCsv.split(",").mapNotNull { it.toFloatOrNull() },
        dateAddedSec = dateAddedSec
    )

    companion object {
        fun fromDomain(track: Track): TrackEntity = TrackEntity(
            uriString = track.uriString,
            filePath = track.filePath,
            displayName = track.displayName,
            title = track.title,
            artist = track.artist,
            album = track.album,
            trackNumber = track.trackNumber,
            genre = track.genre,
            durationMs = track.durationMs,
            bitrateKbps = track.bitrateKbps,
            sampleRateHz = track.sampleRateHz,
            formatName = track.format.name,
            bpm = track.bpm,
            folderPath = track.folderPath,
            folderLabel = track.folderLabel,
            artworkUri = track.artworkUri,
            waveformCsv = track.waveformPeaks.joinToString(",") { String.format(Locale.US, "%.3f", it) },
            dateAddedSec = track.dateAddedSec
        )
    }
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val playlistId: Long = 0L,
    val name: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "uriString"],
    indices = [androidx.room.Index("uriString")]
)
data class PlaylistTrackCrossRef(
    val playlistId: Long,
    val uriString: String,
    val position: Int
)

data class PlaylistWithTracksRelation(
    @Embedded val playlist: PlaylistEntity,
    @Relation(
        parentColumn = "playlistId",
        entityColumn = "uriString",
        associateBy = Junction(PlaylistTrackCrossRef::class)
    )
    val tracks: List<TrackEntity>
)

@Entity(tableName = "custom_eq_presets")
data class CustomEqPresetEntity(
    @PrimaryKey val name: String,
    val preAmpDb: Float,
    val bandGainsCsv: String,
    val bassBoostStrength: Int,
    val virtualizerStrength: Int,
    val limiterEnabled: Boolean
) {
    fun toDomain(): EqProfile = EqProfile(
        name = name,
        preAmpDb = preAmpDb,
        bandGainsDb = bandGainsCsv.split(",").mapNotNull { it.toFloatOrNull() }
            .let { if (it.size == 10) it else List(10) { 0f } },
        bassBoostStrength = bassBoostStrength,
        virtualizerStrength = virtualizerStrength,
        limiterEnabled = limiterEnabled
    )

    companion object {
        fun fromDomain(profile: EqProfile): CustomEqPresetEntity = CustomEqPresetEntity(
            name = profile.name,
            preAmpDb = profile.preAmpDb,
            bandGainsCsv = profile.bandGainsDb.joinToString(",") { String.format(Locale.US, "%.2f", it) },
            bassBoostStrength = profile.bassBoostStrength,
            virtualizerStrength = profile.virtualizerStrength,
            limiterEnabled = profile.limiterEnabled
        )
    }
}

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks ORDER BY title COLLATE NOCASE ASC")
    fun observeAllTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks")
    suspend fun getAllTracksOnce(): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE uriString = :uriString LIMIT 1")
    suspend fun getTrackByUri(uriString: String): TrackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tracks: List<TrackEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrack(track: TrackEntity)

    @Query("UPDATE tracks SET bpm = :bpm, waveformCsv = :waveformCsv WHERE uriString = :uriString")
    suspend fun updateAnalysis(uriString: String, bpm: Int, waveformCsv: String)

    @Query("DELETE FROM tracks WHERE uriString IN (:uris)")
    suspend fun deleteTracksByUris(uris: List<String>)

    @Query("DELETE FROM tracks")
    suspend fun clearAll()
}

@Dao
interface PlaylistDao {
    @Transaction
    @Query("SELECT * FROM playlists ORDER BY createdAtMs DESC")
    fun observePlaylists(): Flow<List<PlaylistWithTracksRelation>>

    @Transaction
    @Query("SELECT * FROM playlists ORDER BY createdAtMs DESC")
    suspend fun getPlaylistsOnce(): List<PlaylistWithTracksRelation>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addTrackToPlaylist(ref: PlaylistTrackCrossRef)

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun nextPosition(playlistId: Long): Int

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND uriString = :uriString")
    suspend fun removeTrackFromPlaylist(playlistId: Long, uriString: String)

    @Query("DELETE FROM playlists WHERE playlistId = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun clearPlaylistTracks(playlistId: Long)
}

@Dao
interface EqPresetDao {
    @Query("SELECT * FROM custom_eq_presets ORDER BY name COLLATE NOCASE ASC")
    fun observePresets(): Flow<List<CustomEqPresetEntity>>

    @Query("SELECT * FROM custom_eq_presets ORDER BY name COLLATE NOCASE ASC")
    suspend fun getPresetsOnce(): List<CustomEqPresetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPreset(preset: CustomEqPresetEntity)

    @Query("DELETE FROM custom_eq_presets WHERE name = :name")
    suspend fun deletePreset(name: String)
}

@Database(
    entities = [
        TrackEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        CustomEqPresetEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class BassVaultDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun eqPresetDao(): EqPresetDao

    companion object {
        @Volatile
        private var INSTANCE: BassVaultDatabase? = null

        fun getInstance(context: Context): BassVaultDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BassVaultDatabase::class.java,
                    "bass_vault_db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
            }
    }
}
