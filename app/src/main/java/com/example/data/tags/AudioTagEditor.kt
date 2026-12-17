package com.example.data.tags

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.net.Uri
import com.example.data.model.AudioFormat
import com.example.data.model.AudioTagDraft
import com.example.data.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

sealed interface TagWriteResult {
    data class Success(val updatedArtworkPath: String?) : TagWriteResult
    data class NeedsWritePermission(val uri: Uri) : TagWriteResult
    data class Failure(val reason: String) : TagWriteResult
}

/**
 * Pure-Kotlin binary metadata & embedded cover art editor for MP3 (ID3v2.3), FLAC (Vorbis Comment + PICTURE),
 * M4A (MP4 ilst atoms), and WAV (RIFF LIST/INFO + id3 chunk).
 */
object AudioTagEditor {

    suspend fun writeTags(
        context: Context,
        track: Track,
        draft: AudioTagDraft
    ): TagWriteResult = withContext(Dispatchers.IO) {
        val uri = Uri.parse(track.uriString)
        val artworkBytes = draft.newArtworkUri?.let { artUriStr ->
            loadCompressedArtworkBytes(context, Uri.parse(artUriStr))
        }
        val cachedArtworkPath = if (artworkBytes != null) {
            saveCachedArtwork(context, track.uriString, artworkBytes)
        } else {
            track.artworkUri
        }

        try {
            val originalBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext TagWriteResult.Failure("Unable to read audio file stream.")

            val updatedBytes = when (track.format) {
                AudioFormat.MP3 -> rewriteMp3Id3v2(originalBytes, draft, artworkBytes)
                AudioFormat.FLAC -> rewriteFlacMetadata(originalBytes, draft, artworkBytes)
                AudioFormat.WAV -> rewriteWavMetadata(originalBytes, draft, artworkBytes)
                AudioFormat.M4A -> rewriteM4aAtoms(originalBytes, draft, artworkBytes)
            }

            try {
                context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                    out.write(updatedBytes)
                    out.flush()
                } ?: run {
                    // Fallback direct File write if file path is writable
                    val directFile = File(track.filePath)
                    if (directFile.exists() && directFile.canWrite()) {
                        FileOutputStream(directFile, false).use { it.write(updatedBytes) }
                    } else {
                        return@withContext TagWriteResult.Failure("Storage location is read-only.")
                    }
                }
            } catch (sec: SecurityException) {
                return@withContext TagWriteResult.NeedsWritePermission(uri)
            }

            if (track.filePath.isNotBlank()) {
                MediaScannerConnection.scanFile(context, arrayOf(track.filePath), null, null)
            }

            TagWriteResult.Success(cachedArtworkPath)
        } catch (t: Throwable) {
            TagWriteResult.Failure(t.message ?: "Failed to update audio metadata.")
        }
    }

    private fun loadCompressedArtworkBytes(context: Context, imageUri: Uri): ByteArray? {
        return runCatching {
            val raw = context.contentResolver.openInputStream(imageUri)?.use { it.readBytes() } ?: return null
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(raw, 0, raw.size, opts)
            val maxDim = maxOf(opts.outWidth, opts.outHeight)
            var sampleSize = 1
            while (maxDim / sampleSize > 1200) sampleSize *= 2
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bmp = BitmapFactory.decodeByteArray(raw, 0, raw.size, decodeOpts) ?: return raw
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
            bmp.recycle()
            out.toByteArray()
        }.getOrNull()
    }

    private fun saveCachedArtwork(context: Context, trackKey: String, bytes: ByteArray): String? {
        return runCatching {
            val dir = File(context.cacheDir, "artwork").apply { mkdirs() }
            val prefix = "art_${trackKey.hashCode().toUInt()}"
            dir.listFiles { f -> f.name.startsWith(prefix) }?.forEach { it.delete() }
            val file = File(dir, "${prefix}_${System.currentTimeMillis()}.jpg")
            file.writeBytes(bytes)
            file.absolutePath
        }.getOrNull()
    }

    // -------------------------------------------------------------------------
    // 1. MP3 ID3v2.3 Writer
    // -------------------------------------------------------------------------
    private fun rewriteMp3Id3v2(
        data: ByteArray,
        draft: AudioTagDraft,
        newArtJpeg: ByteArray?
    ): ByteArray {
        var audioStart = 0
        var existingApicFrame: ByteArray? = null
        val preservedFrames = ArrayList<ByteArray>()

        if (data.size >= 10 && data[0] == 'I'.code.toByte() && data[1] == 'D'.code.toByte() && data[2] == '3'.code.toByte()) {
            val majorVersion = data[3].toInt() and 0xFF
            val tagSize = decodeSyncSafeInt(data, 6)
            audioStart = (10 + tagSize).coerceAtMost(data.size)

            val replacedIds = setOf("TIT2", "TPE1", "TALB", "TRCK", "TCON", "APIC")
            var pos = 10
            val limit = audioStart
            while (pos + 10 <= limit) {
                val frameId = String(data, pos, 4, StandardCharsets.ISO_8859_1)
                if (frameId.all { it == '\u0000' }) break
                val frameSize = if (majorVersion >= 4) decodeSyncSafeInt(data, pos + 4) else decodeBigEndianInt(data, pos + 4)
                if (frameSize <= 0 || pos + 10 + frameSize > limit) break
                val totalFrameBytes = data.copyOfRange(pos, pos + 10 + frameSize)
                if (frameId == "APIC") {
                    existingApicFrame = totalFrameBytes
                } else if (!replacedIds.contains(frameId)) {
                    preservedFrames.add(totalFrameBytes)
                }
                pos += 10 + frameSize
            }
        }

        val frameStream = ByteArrayOutputStream()
        preservedFrames.forEach { frameStream.write(it) }
        frameStream.write(buildId3TextFrame("TIT2", draft.title))
        frameStream.write(buildId3TextFrame("TPE1", draft.artist))
        frameStream.write(buildId3TextFrame("TALB", draft.album))
        if (draft.trackNumber.isNotBlank()) frameStream.write(buildId3TextFrame("TRCK", draft.trackNumber))
        if (draft.genre.isNotBlank()) frameStream.write(buildId3TextFrame("TCON", draft.genre))

        if (newArtJpeg != null) {
            frameStream.write(buildId3ApicFrame(newArtJpeg))
        } else if (existingApicFrame != null) {
            frameStream.write(existingApicFrame)
        }

        val framesBytes = frameStream.toByteArray()
        val out = ByteArrayOutputStream(10 + framesBytes.size + (data.size - audioStart))
        out.write(byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 3, 0, 0))
        out.write(encodeSyncSafeInt(framesBytes.size))
        out.write(framesBytes)
        out.write(data, audioStart, data.size - audioStart)
        return out.toByteArray()
    }

    private fun buildId3TextFrame(id: String, value: String): ByteArray {
        val textBytes = value.toByteArray(StandardCharsets.UTF_8)
        val payload = ByteArray(1 + textBytes.size)
        payload[0] = 3 // UTF-8 encoding
        System.arraycopy(textBytes, 0, payload, 1, textBytes.size)
        val out = ByteArrayOutputStream(10 + payload.size)
        out.write(id.toByteArray(StandardCharsets.ISO_8859_1))
        out.write(encodeBigEndianInt(payload.size))
        out.write(byteArrayOf(0, 0))
        out.write(payload)
        return out.toByteArray()
    }

    private fun buildId3ApicFrame(jpegBytes: ByteArray): ByteArray {
        val mime = "image/jpeg".toByteArray(StandardCharsets.ISO_8859_1)
        val payload = ByteArrayOutputStream(1 + mime.size + 1 + 1 + 1 + jpegBytes.size)
        payload.write(0) // ISO-8859-1
        payload.write(mime)
        payload.write(0) // null terminator
        payload.write(3) // Cover (front)
        payload.write(0) // empty description null
        payload.write(jpegBytes)
        val p = payload.toByteArray()
        val out = ByteArrayOutputStream(10 + p.size)
        out.write("APIC".toByteArray(StandardCharsets.ISO_8859_1))
        out.write(encodeBigEndianInt(p.size))
        out.write(byteArrayOf(0, 0))
        out.write(p)
        return out.toByteArray()
    }

    // -------------------------------------------------------------------------
    // 2. FLAC Metadata Block Rewriter (Vorbis Comment + PICTURE)
    // -------------------------------------------------------------------------
    private fun rewriteFlacMetadata(
        data: ByteArray,
        draft: AudioTagDraft,
        newArtJpeg: ByteArray?
    ): ByteArray {
        if (data.size < 8 || String(data, 0, 4, StandardCharsets.ISO_8859_1) != "fLaC") {
            return data
        }
        var pos = 4
        var streamInfoBlock: ByteArray? = null
        val otherBlocks = ArrayList<Pair<Int, ByteArray>>()
        var existingPictureBlock: ByteArray? = null

        while (pos + 4 <= data.size) {
            val headerByte = data[pos].toInt() and 0xFF
            val isLast = (headerByte and 0x80) != 0
            val type = headerByte and 0x7F
            val len = ((data[pos + 1].toInt() and 0xFF) shl 16) or
                ((data[pos + 2].toInt() and 0xFF) shl 8) or
                (data[pos + 3].toInt() and 0xFF)
            val bodyStart = pos + 4
            val bodyEnd = (bodyStart + len).coerceAtMost(data.size)
            val body = data.copyOfRange(bodyStart, bodyEnd)
            when (type) {
                0 -> streamInfoBlock = body
                4 -> Unit // replace Vorbis comment
                6 -> existingPictureBlock = body
                else -> otherBlocks.add(type to body)
            }
            pos = bodyEnd
            if (isLast) break
        }

        val vorbisCommentBody = buildVorbisComment(draft)
        val pictureBody = if (newArtJpeg != null) buildFlacPictureBlock(newArtJpeg) else existingPictureBlock

        val blocks = ArrayList<Pair<Int, ByteArray>>()
        streamInfoBlock?.let { blocks.add(0 to it) }
        blocks.addAll(otherBlocks.filter { it.first != 1 }) // drop padding so file stays tight
        blocks.add(4 to vorbisCommentBody)
        pictureBody?.let { blocks.add(6 to it) }

        val out = ByteArrayOutputStream(data.size + 4096)
        out.write("fLaC".toByteArray(StandardCharsets.ISO_8859_1))
        blocks.forEachIndexed { idx, (type, body) ->
            val isLast = idx == blocks.lastIndex
            val firstByte = ((if (isLast) 0x80 else 0) or (type and 0x7F)).toByte()
            out.write(firstByte.toInt())
            out.write((body.size shr 16) and 0xFF)
            out.write((body.size shr 8) and 0xFF)
            out.write(body.size and 0xFF)
            out.write(body)
        }
        out.write(data, pos, data.size - pos)
        return out.toByteArray()
    }

    private fun buildVorbisComment(draft: AudioTagDraft): ByteArray {
        val vendor = "Bass-Vault TagEngine".toByteArray(StandardCharsets.UTF_8)
        val comments = buildList {
            add("TITLE=${draft.title}")
            add("ARTIST=${draft.artist}")
            add("ALBUM=${draft.album}")
            if (draft.trackNumber.isNotBlank()) add("TRACKNUMBER=${draft.trackNumber}")
            if (draft.genre.isNotBlank()) add("GENRE=${draft.genre}")
        }
        val out = ByteArrayOutputStream()
        out.write(encodeLittleEndianInt(vendor.size))
        out.write(vendor)
        out.write(encodeLittleEndianInt(comments.size))
        comments.forEach { c ->
            val b = c.toByteArray(StandardCharsets.UTF_8)
            out.write(encodeLittleEndianInt(b.size))
            out.write(b)
        }
        return out.toByteArray()
    }

    private fun buildFlacPictureBlock(jpegBytes: ByteArray): ByteArray {
        val mime = "image/jpeg".toByteArray(StandardCharsets.ISO_8859_1)
        val out = ByteArrayOutputStream(32 + mime.size + jpegBytes.size)
        out.write(encodeBigEndianInt(3)) // Front Cover
        out.write(encodeBigEndianInt(mime.size))
        out.write(mime)
        out.write(encodeBigEndianInt(0)) // Description length
        out.write(encodeBigEndianInt(0)) // Width
        out.write(encodeBigEndianInt(0)) // Height
        out.write(encodeBigEndianInt(24)) // Depth
        out.write(encodeBigEndianInt(0)) // Colors
        out.write(encodeBigEndianInt(jpegBytes.size))
        out.write(jpegBytes)
        return out.toByteArray()
    }

    // -------------------------------------------------------------------------
    // 3. WAV (RIFF LIST/INFO + id3 chunk) Rewriter
    // -------------------------------------------------------------------------
    private fun rewriteWavMetadata(
        data: ByteArray,
        draft: AudioTagDraft,
        newArtJpeg: ByteArray?
    ): ByteArray {
        if (data.size < 12 ||
            String(data, 0, 4, StandardCharsets.ISO_8859_1) != "RIFF" ||
            String(data, 8, 4, StandardCharsets.ISO_8859_1) != "WAVE"
        ) {
            return data
        }

        val chunks = ArrayList<Pair<String, ByteArray>>()
        var existingId3Bytes: ByteArray? = null
        var pos = 12
        while (pos + 8 <= data.size) {
            val id = String(data, pos, 4, StandardCharsets.ISO_8859_1)
            val size = decodeLittleEndianInt(data, pos + 4)
            val bodyStart = pos + 8
            val bodyEnd = (bodyStart + size).coerceAtMost(data.size)
            val body = data.copyOfRange(bodyStart, bodyEnd)
            val paddedEnd = bodyEnd + (size and 1)

            when {
                id == "LIST" && body.size >= 4 && String(body, 0, 4, StandardCharsets.ISO_8859_1) == "INFO" -> Unit
                id.equals("id3 ", ignoreCase = true) -> existingId3Bytes = body
                else -> chunks.add(id to body)
            }
            pos = paddedEnd
        }

        val infoChunk = buildWavInfoChunk(draft)
        val newId3Chunk = if (newArtJpeg != null) {
            rewriteMp3Id3v2(existingId3Bytes ?: ByteArray(0), draft, newArtJpeg)
        } else {
            rewriteMp3Id3v2(existingId3Bytes ?: ByteArray(0), draft, null)
        }

        val bodyOut = ByteArrayOutputStream(data.size + 4096)
        bodyOut.write("WAVE".toByteArray(StandardCharsets.ISO_8859_1))
        chunks.forEach { (id, body) ->
            writeRiffChunk(bodyOut, id, body)
        }
        writeRiffChunk(bodyOut, "LIST", infoChunk)
        writeRiffChunk(bodyOut, "id3 ", newId3Chunk)

        val riffBody = bodyOut.toByteArray()
        val full = ByteArrayOutputStream(8 + riffBody.size)
        full.write("RIFF".toByteArray(StandardCharsets.ISO_8859_1))
        full.write(encodeLittleEndianInt(riffBody.size))
        full.write(riffBody)
        return full.toByteArray()
    }

    private fun buildWavInfoChunk(draft: AudioTagDraft): ByteArray {
        val sub = ByteArrayOutputStream()
        sub.write("INFO".toByteArray(StandardCharsets.ISO_8859_1))
        listOf(
            "INAM" to draft.title,
            "IART" to draft.artist,
            "IPRD" to draft.album,
            "ITRK" to draft.trackNumber,
            "IGNR" to draft.genre
        ).filter { it.second.isNotBlank() }.forEach { (id, text) ->
            val bytes = (text + "\u0000").toByteArray(StandardCharsets.UTF_8)
            writeRiffChunk(sub, id, bytes)
        }
        return sub.toByteArray()
    }

    private fun writeRiffChunk(out: ByteArrayOutputStream, id: String, body: ByteArray) {
        out.write(id.toByteArray(StandardCharsets.ISO_8859_1).copyOf(4))
        out.write(encodeLittleEndianInt(body.size))
        out.write(body)
        if ((body.size and 1) == 1) out.write(0)
    }

    // -------------------------------------------------------------------------
    // 4. M4A / MP4 Atom Rewriter (ilst + stco offset adjustment)
    // -------------------------------------------------------------------------
    private fun rewriteM4aAtoms(
        data: ByteArray,
        draft: AudioTagDraft,
        newArtJpeg: ByteArray?
    ): ByteArray {
        val topAtoms = parseAtoms(data, 0, data.size)
        val moovAtom = topAtoms.firstOrNull { it.type == "moov" } ?: return data

        val newIlst = buildM4aIlstAtom(draft, newArtJpeg ?: extractExistingM4aCover(data, moovAtom))
        val updatedMoov = rebuildMoovWithIlst(data, moovAtom, newIlst)
        val delta = updatedMoov.size - moovAtom.size

        val moovFinal = if (delta != 0 && moovAtom.start < (topAtoms.firstOrNull { it.type == "mdat" }?.start ?: Int.MAX_VALUE)) {
            adjustChunkOffsetsInMoov(updatedMoov, delta)
        } else {
            updatedMoov
        }

        val out = ByteArrayOutputStream(data.size + delta)
        topAtoms.forEach { atom ->
            if (atom.type == "moov") {
                out.write(moovFinal)
            } else {
                out.write(data, atom.start, atom.size)
            }
        }
        return out.toByteArray()
    }

    private data class Mp4Atom(val type: String, val start: Int, val size: Int, val headerSize: Int)

    private fun parseAtoms(data: ByteArray, from: Int, to: Int): List<Mp4Atom> {
        val list = ArrayList<Mp4Atom>()
        var pos = from
        while (pos + 8 <= to) {
            val size32 = decodeBigEndianInt(data, pos)
            val type = String(data, pos + 4, 4, StandardCharsets.ISO_8859_1)
            val size = if (size32 == 0) to - pos else size32
            if (size < 8 || pos + size > to) break
            list.add(Mp4Atom(type, pos, size, 8))
            pos += size
        }
        return list
    }

    private fun extractExistingM4aCover(data: ByteArray, moov: Mp4Atom): ByteArray? {
        val moovChildren = parseAtoms(data, moov.start + 8, moov.start + moov.size)
        val udta = moovChildren.firstOrNull { it.type == "udta" } ?: return null
        val meta = parseAtoms(data, udta.start + 8, udta.start + udta.size).firstOrNull { it.type == "meta" } ?: return null
        val ilst = parseAtoms(data, meta.start + 12, meta.start + meta.size).firstOrNull { it.type == "ilst" } ?: return null
        val covr = parseAtoms(data, ilst.start + 8, ilst.start + ilst.size).firstOrNull { it.type == "covr" } ?: return null
        val dataAtom = parseAtoms(data, covr.start + 8, covr.start + covr.size).firstOrNull { it.type == "data" } ?: return null
        if (dataAtom.size <= 16) return null
        return data.copyOfRange(dataAtom.start + 16, dataAtom.start + dataAtom.size)
    }

    private fun rebuildMoovWithIlst(data: ByteArray, moov: Mp4Atom, newIlst: ByteArray): ByteArray {
        val children = parseAtoms(data, moov.start + 8, moov.start + moov.size)
        val hdlrBody = byteArrayOf(
            0, 0, 0, 0, // version/flags
            0, 0, 0, 0, // pre_defined
            'm'.code.toByte(), 'd'.code.toByte(), 'i'.code.toByte(), 'r'.code.toByte(),
            'a'.code.toByte(), 'p'.code.toByte(), 'p'.code.toByte(), 'l'.code.toByte(),
            0, 0, 0, 0, 0, 0, 0, 0, 0
        )
        val hdlrAtom = wrapAtom("hdlr", hdlrBody)
        val metaBody = ByteArrayOutputStream().apply {
            write(byteArrayOf(0, 0, 0, 0)) // fullbox version/flags
            write(hdlrAtom)
            write(newIlst)
        }.toByteArray()
        val metaAtom = wrapAtom("meta", metaBody)
        val udtaAtom = wrapAtom("udta", metaAtom)

        val moovContent = ByteArrayOutputStream()
        children.filter { it.type != "udta" }.forEach { child ->
            moovContent.write(data, child.start, child.size)
        }
        moovContent.write(udtaAtom)
        return wrapAtom("moov", moovContent.toByteArray())
    }

    private fun buildM4aIlstAtom(draft: AudioTagDraft, coverBytes: ByteArray?): ByteArray {
        val items = ByteArrayOutputStream()
        items.write(buildM4aTextItem("\u00A9nam", draft.title))
        items.write(buildM4aTextItem("\u00A9ART", draft.artist))
        items.write(buildM4aTextItem("\u00A9alb", draft.album))
        if (draft.genre.isNotBlank()) items.write(buildM4aTextItem("\u00A9gen", draft.genre))
        draft.trackNumber.toIntOrNull()?.let { trackNum ->
            val dataPayload = ByteArray(16).apply {
                this[3] = 0 // type 0 implicit
                this[10] = (trackNum shr 8).toByte()
                this[11] = (trackNum and 0xFF).toByte()
            }
            items.write(wrapAtom("trkn", wrapAtom("data", dataPayload)))
        }
        if (coverBytes != null) {
            val dataPayload = ByteArrayOutputStream(8 + coverBytes.size).apply {
                write(byteArrayOf(0, 0, 0, 13, 0, 0, 0, 0)) // type 13 = JPEG
                write(coverBytes)
            }.toByteArray()
            items.write(wrapAtom("covr", wrapAtom("data", dataPayload)))
        }
        return wrapAtom("ilst", items.toByteArray())
    }

    private fun buildM4aTextItem(tag: String, value: String): ByteArray {
        val text = value.toByteArray(StandardCharsets.UTF_8)
        val dataPayload = ByteArrayOutputStream(8 + text.size).apply {
            write(byteArrayOf(0, 0, 0, 1, 0, 0, 0, 0)) // type 1 = UTF-8
            write(text)
        }.toByteArray()
        val tagBytes = tag.toByteArray(StandardCharsets.ISO_8859_1).copyOf(4)
        val dataAtom = wrapAtom("data", dataPayload)
        return ByteArrayOutputStream(8 + dataAtom.size).apply {
            write(encodeBigEndianInt(8 + dataAtom.size))
            write(tagBytes)
            write(dataAtom)
        }.toByteArray()
    }

    private fun wrapAtom(type: String, body: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(8 + body.size)
        out.write(encodeBigEndianInt(8 + body.size))
        out.write(type.toByteArray(StandardCharsets.ISO_8859_1).copyOf(4))
        out.write(body)
        return out.toByteArray()
    }

    private fun adjustChunkOffsetsInMoov(moovBytes: ByteArray, delta: Int): ByteArray {
        val buf = ByteBuffer.wrap(moovBytes.copyOf()).order(ByteOrder.BIG_ENDIAN)
        fun walk(from: Int, to: Int) {
            var p = from
            while (p + 8 <= to) {
                val sz = buf.getInt(p)
                if (sz < 8 || p + sz > to) break
                val t = String(moovBytes, p + 4, 4, StandardCharsets.ISO_8859_1)
                when (t) {
                    "trak", "mdia", "minf", "stbl" -> walk(p + 8, p + sz)
                    "stco" -> {
                        val count = buf.getInt(p + 12)
                        for (i in 0 until count) {
                            val offPos = p + 16 + i * 4
                            if (offPos + 4 <= p + sz) {
                                buf.putInt(offPos, buf.getInt(offPos) + delta)
                            }
                        }
                    }
                    "co64" -> {
                        val count = buf.getInt(p + 12)
                        for (i in 0 until count) {
                            val offPos = p + 16 + i * 8
                            if (offPos + 8 <= p + sz) {
                                buf.putLong(offPos, buf.getLong(offPos) + delta)
                            }
                        }
                    }
                }
                p += sz
            }
        }
        walk(8, moovBytes.size)
        return buf.array()
    }

    private fun decodeSyncSafeInt(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0x7F) shl 21) or
            ((b[off + 1].toInt() and 0x7F) shl 14) or
            ((b[off + 2].toInt() and 0x7F) shl 7) or
            (b[off + 3].toInt() and 0x7F)

    private fun encodeSyncSafeInt(v: Int): ByteArray = byteArrayOf(
        ((v shr 21) and 0x7F).toByte(),
        ((v shr 14) and 0x7F).toByte(),
        ((v shr 7) and 0x7F).toByte(),
        (v and 0x7F).toByte()
    )

    private fun decodeBigEndianInt(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0xFF) shl 24) or
            ((b[off + 1].toInt() and 0xFF) shl 16) or
            ((b[off + 2].toInt() and 0xFF) shl 8) or
            (b[off + 3].toInt() and 0xFF)

    private fun encodeBigEndianInt(v: Int): ByteArray = byteArrayOf(
        ((v shr 24) and 0xFF).toByte(),
        ((v shr 16) and 0xFF).toByte(),
        ((v shr 8) and 0xFF).toByte(),
        (v and 0xFF).toByte()
    )

    private fun decodeLittleEndianInt(b: ByteArray, off: Int): Int =
        (b[off].toInt() and 0xFF) or
            ((b[off + 1].toInt() and 0xFF) shl 8) or
            ((b[off + 2].toInt() and 0xFF) shl 16) or
            ((b[off + 3].toInt() and 0xFF) shl 24)

    private fun encodeLittleEndianInt(v: Int): ByteArray = byteArrayOf(
        (v and 0xFF).toByte(),
        ((v shr 8) and 0xFF).toByte(),
        ((v shr 16) and 0xFF).toByte(),
        ((v shr 24) and 0xFF).toByte()
    )
}
