package com.example.data.scanner

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.example.audio.BpmAndWaveformAnalyzer
import com.example.data.local.TrackDao
import com.example.data.local.TrackEntity
import com.example.data.model.AudioFormat
import com.example.data.model.AudioTagDraft
import com.example.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

class MediaScannerRepository(
    private val context: Context,
    private val trackDao: TrackDao
) {
    val tracksFlow: Flow<List<Track>> = trackDao.observeAllTracks().map { list ->
        list.map { it.toDomain() }
    }

    /**
     * Scans local audio strictly from user-selected SAF directory URIs if specified,
     * or indexes MediaStore Audio files (MP3, FLAC, WAV, M4A) when no folder filter is set.
     */
    suspend fun scanLibrary(selectedFolderUris: List<String>): Int = withContext(Dispatchers.IO) {
        val existingByUri = trackDao.getAllTracksOnce().associateBy { it.uriString }
        val discovered = LinkedHashMap<String, Track>()

        if (selectedFolderUris.isNotEmpty()) {
            // 1. Traverse SAF DocumentTrees strictly for user-selected directories
            selectedFolderUris.forEach { folderUriStr ->
                val treeUri = Uri.parse(folderUriStr)
                val folderPathFragment = extractPathFromTreeUri(treeUri)
                val rootDoc = DocumentFile.fromTreeUri(context, treeUri)
                if (rootDoc != null && rootDoc.exists()) {
                    scanDocumentTreeRecursive(
                        doc = rootDoc,
                        folderUri = folderUriStr,
                        folderLabel = rootDoc.name ?: folderPathFragment ?: "Music Folder",
                        existingByUri = existingByUri,
                        out = discovered
                    )
                } else if (!folderPathFragment.isNullOrBlank()) {
                    // Fallback to MediaStore entries whose DATA/RELATIVE_PATH resides inside this selected folder
                    scanMediaStore(
                        folderFilter = folderPathFragment,
                        existingByUri = existingByUri,
                        out = discovered
                    )
                }
            }
        } else {
            scanMediaStore(
                folderFilter = null,
                existingByUri = existingByUri,
                out = discovered
            )
        }

        val trackList = discovered.values.toList()
        if (trackList.isNotEmpty()) {
            trackDao.upsertAll(trackList.map { TrackEntity.fromDomain(it) })
            val staleUris = (existingByUri.keys - discovered.keys).toList()
            staleUris.chunked(500).forEach { chunk ->
                trackDao.deleteTracksByUris(chunk)
            }
        } else if (selectedFolderUris.isNotEmpty()) {
            trackDao.clearAll()
        }
        trackList.size
    }

    /**
     * Asynchronously computes real waveform peaks and BPM for tracks that have not yet been analyzed.
     */
    suspend fun analyzeUnprocessedTracks(limit: Int = 25) = withContext(Dispatchers.IO) {
        val pending = trackDao.getAllTracksOnce()
            .filter { it.waveformCsv.isBlank() || it.bpm <= 0 }
            .take(limit)
        for (entity in pending) {
            val result = BpmAndWaveformAnalyzer.analyze(
                context = context,
                uri = Uri.parse(entity.uriString),
                durationMs = entity.durationMs
            )
            val peaksCsv = result.waveformPeaks.joinToString(",") { String.format(Locale.US, "%.3f", it) }
            trackDao.updateAnalysis(entity.uriString, result.bpm, peaksCsv)
        }
    }

    suspend fun updateTrackMetadataInCache(
        track: Track,
        draft: AudioTagDraft,
        updatedArtworkPath: String?
    ) {
        val updated = track.copy(
            title = draft.title.ifBlank { track.title },
            artist = draft.artist.ifBlank { track.artist },
            album = draft.album.ifBlank { track.album },
            trackNumber = draft.trackNumber.toIntOrNull() ?: track.trackNumber,
            genre = draft.genre.ifBlank { track.genre },
            artworkUri = updatedArtworkPath ?: track.artworkUri
        )
        trackDao.upsertTrack(TrackEntity.fromDomain(updated))
    }

    private fun scanDocumentTreeRecursive(
        doc: DocumentFile,
        folderUri: String,
        folderLabel: String,
        existingByUri: Map<String, TrackEntity>,
        out: MutableMap<String, Track>
    ) {
        val children = doc.listFiles()
        for (child in children) {
            if (child.isDirectory) {
                scanDocumentTreeRecursive(child, folderUri, child.name ?: folderLabel, existingByUri, out)
            } else if (child.isFile) {
                val name = child.name ?: continue
                val ext = name.substringAfterLast('.', "").lowercase()
                val format = AudioFormat.fromExtensionOrMime(ext, child.type) ?: continue
                val uriStr = child.uri.toString()
                if (out.containsKey(uriStr)) continue
                val cached = existingByUri[uriStr]
                val track = extractTrackFromUri(
                    uri = child.uri,
                    filePath = uriStr,
                    displayName = name,
                    format = format,
                    folderPath = folderUri,
                    folderLabel = folderLabel,
                    cached = cached
                )
                if (track != null) out[uriStr] = track
            }
        }
    }

    private fun scanMediaStore(
        folderFilter: String?,
        existingByUri: Map<String, TrackEntity>,
        out: MutableMap<String, Track>
    ) {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.DATE_ADDED
        ).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.GENRE)
                add(MediaStore.Audio.Media.BITRATE)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.DISPLAY_NAME} LIKE '%.flac' OR ${MediaStore.Audio.Media.DISPLAY_NAME} LIKE '%.wav'"
        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val trackCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val dataCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH) else -1
                val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) cursor.getColumnIndex(MediaStore.Audio.Media.GENRE) else -1
                val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE) else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val displayName = cursor.getString(nameCol) ?: "Unknown Track"
                    val mime = cursor.getString(mimeCol)
                    val ext = displayName.substringAfterLast('.', "")
                    val format = AudioFormat.fromExtensionOrMime(ext, mime) ?: continue

                    val filePath = cursor.getString(dataCol) ?: ""
                    val relPath = if (relCol >= 0) cursor.getString(relCol) ?: "" else ""
                    if (!folderFilter.isNullOrBlank()) {
                        val normalizedFilter = folderFilter.trim('/')
                        val matches = filePath.contains(normalizedFilter, ignoreCase = true) ||
                            relPath.contains(normalizedFilter, ignoreCase = true)
                        if (!matches) continue
                    }

                    val contentUri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                    val uriStr = contentUri.toString()
                    if (out.containsKey(uriStr)) continue

                    val cached = existingByUri[uriStr]
                    val albumId = cursor.getLong(albumIdCol)
                    val albumArtUri = ContentUris.withAppendedId(
                        Uri.parse("content://media/external/audio/albumart"),
                        albumId
                    ).toString()

                    val durationMs = cursor.getLong(durCol).coerceAtLeast(0L)
                    if (durationMs < 1500L) continue

                    val rawTrackNum = cursor.getInt(trackCol)
                    val trackNum = if (rawTrackNum > 1000) rawTrackNum % 1000 else rawTrackNum
                    val bitrateKbps = if (bitrateCol >= 0) (cursor.getInt(bitrateCol) / 1000).coerceAtLeast(0) else cached?.bitrateKbps ?: 320
                    val genre = if (genreCol >= 0) cursor.getString(genreCol).orEmpty() else cached?.genre.orEmpty()
                    val folderPath = File(filePath).parent ?: relPath
                    val folderLabel = File(folderPath).name.ifBlank { "Internal Storage" }

                    out[uriStr] = Track(
                        uriString = uriStr,
                        filePath = filePath,
                        displayName = displayName,
                        title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: displayName.substringBeforeLast('.'),
                        artist = cursor.getString(artistCol)?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown Artist",
                        album = cursor.getString(albumCol)?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown Album",
                        trackNumber = trackNum.coerceAtLeast(0),
                        genre = genre.ifBlank { "Electronic" },
                        durationMs = durationMs,
                        bitrateKbps = bitrateKbps,
                        sampleRateHz = cached?.sampleRateHz ?: 44100,
                        format = format,
                        bpm = cached?.bpm ?: 0,
                        folderPath = folderPath,
                        folderLabel = folderLabel,
                        artworkUri = cached?.artworkUri ?: albumArtUri,
                        waveformPeaks = cached?.toDomain()?.waveformPeaks ?: emptyList(),
                        dateAddedSec = cursor.getLong(dateCol)
                    )
                }
            }
        }
    }

    private fun extractTrackFromUri(
        uri: Uri,
        filePath: String,
        displayName: String,
        format: AudioFormat,
        folderPath: String,
        folderLabel: String,
        cached: TrackEntity?
    ): Track? {
        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(context, uri)
            val durationMs = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            if (durationMs < 1000L) return null
            val title = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }
                ?: displayName.substringBeforeLast('.')
            val artist = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }
                ?: "Unknown Artist"
            val album = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() }
                ?: "Unknown Album"
            val trackNum = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
                ?.substringBefore('/')?.toIntOrNull() ?: 0
            val genre = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE).orEmpty().ifBlank { "Electronic" }
            val bitrateKbps = (mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0) / 1000
            val sampleRateHz = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull() ?: 44100
            } else 44100

            val embeddedArtPath = mmr.embeddedPicture?.let { bytes ->
                runCatching {
                    val dir = File(context.cacheDir, "artwork").apply { mkdirs() }
                    val f = File(dir, "art_${uri.toString().hashCode().toUInt()}.jpg")
                    if (!f.exists()) f.writeBytes(bytes)
                    f.absolutePath
                }.getOrNull()
            } ?: cached?.artworkUri

            Track(
                uriString = uri.toString(),
                filePath = filePath,
                displayName = displayName,
                title = title,
                artist = artist,
                album = album,
                trackNumber = trackNum,
                genre = genre,
                durationMs = durationMs,
                bitrateKbps = bitrateKbps,
                sampleRateHz = sampleRateHz,
                format = format,
                bpm = cached?.bpm ?: 0,
                folderPath = folderPath,
                folderLabel = folderLabel,
                artworkUri = embeddedArtPath,
                waveformPeaks = cached?.toDomain()?.waveformPeaks ?: emptyList(),
                dateAddedSec = System.currentTimeMillis() / 1000L
            )
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { mmr.release() }
        }
    }

    private fun extractPathFromTreeUri(treeUri: Uri): String? {
        return runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            docId.substringAfter(':', docId)
        }.getOrNull()
    }
}
