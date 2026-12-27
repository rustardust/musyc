package dev.musyc.app.data

import android.content.Context
import android.net.Uri
import java.io.BufferedInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset

/** 读取本地音频文件中嵌入的歌词：MP3 ID3v2(USLT/ULT) 与 FLAC VORBIS_COMMENT。 */
object EmbeddedTags {
    private const val MAX_TAG_BYTES = 32 * 1024 * 1024

    fun readLyrics(context: Context, uriString: String?): String {
        if (uriString.isNullOrBlank()) return ""
        return runCatching {
            context.contentResolver.openInputStream(Uri.parse(uriString))?.use { input ->
                val stream = if (input is BufferedInputStream) input else BufferedInputStream(input)
                stream.mark(16)
                val head = readN(stream, 10) ?: return@use ""
                if (head.size >= 10 && head[0] == 'I'.code.toByte() && head[1] == 'D'.code.toByte() &&
                    head[2] == '3'.code.toByte()
                ) {
                    readId3Lyrics(stream, head)
                } else {
                    stream.reset()
                    readFlacLyrics(stream)
                }
            }.orEmpty()
        }.getOrDefault("")
    }

    private fun readId3Lyrics(stream: InputStream, head: ByteArray): String {
        val version = head[3].toInt() and 0xff
        if (version != 2 && version != 3 && version != 4) return ""
        val tagSize = syncSafe(head, 6)
        if (tagSize <= 0 || tagSize > MAX_TAG_BYTES) return ""
        val tag = readN(stream, tagSize) ?: return ""
        var at = 0
        while (at + 10 <= tag.size) {
            val idLen = if (version == 2) 3 else 4
            val headerLen = if (version == 2) 6 else 10
            if (at + headerLen > tag.size) break
            val id = String(tag, at, idLen, Charsets.ISO_8859_1)
            if (id[0] == '\u0000') break
            val size = if (version == 2) {
                ((tag[at + 3].toInt() and 0xff) shl 16) or
                    ((tag[at + 4].toInt() and 0xff) shl 8) or
                    (tag[at + 5].toInt() and 0xff)
            } else if (version == 4) {
                syncSafe(tag, at + 4)
            } else {
                bigEndian(tag, at + 4)
            }
            val start = at + headerLen
            if (size <= 0 || start + size > tag.size) break
            if (id == "USLT" || id == "ULT") {
                parseUslt(tag, start, size)?.takeIf { it.isNotBlank() }?.let { return it }
            }
            at = start + size
        }
        return ""
    }

    private fun parseUslt(data: ByteArray, offset: Int, size: Int): String? {
        if (size < 5) return null
        val encoding = data[offset].toInt() and 0xff
        var p = offset + 4 // encoding(1) + language(3)
        val end = offset + size
        if (encoding == 0 || encoding == 3) {
            while (p < end && data[p] != 0.toByte()) p++
            p++
        } else {
            while (p + 1 < end && !(data[p] == 0.toByte() && data[p + 1] == 0.toByte())) p += 2
            p += 2
        }
        if (p >= end) return null
        val bytes = data.copyOfRange(p, end)
        return decodeText(bytes, encoding)
    }

    private fun decodeText(bytes: ByteArray, encoding: Int): String {
        val charset = when (encoding) {
            0 -> Charsets.ISO_8859_1
            1 -> Charsets.UTF_16
            2 -> Charsets.UTF_16BE
            3 -> Charsets.UTF_8
            else -> Charsets.UTF_8
        }
        return String(bytes, charset).trimEnd('\u0000', ' ', '\r', '\n')
    }

    private fun readFlacLyrics(stream: InputStream): String {
        val magic = readN(stream, 4) ?: return ""
        if (String(magic, Charsets.ISO_8859_1) != "fLaC") return ""
        while (true) {
            val header = readN(stream, 4) ?: return ""
            val last = (header[0].toInt() and 0x80) != 0
            val type = header[0].toInt() and 0x7f
            val length = ((header[1].toInt() and 0xff) shl 16) or
                ((header[2].toInt() and 0xff) shl 8) or
                (header[3].toInt() and 0xff)
            if (type == 4) {
                if (length > MAX_TAG_BYTES) return ""
                val block = readN(stream, length) ?: return ""
                return parseVorbisComment(block)
            }
            if (!skip(stream, length.toLong())) return ""
            if (last) return ""
        }
    }

    private fun parseVorbisComment(block: ByteArray): String {
        if (block.size < 8) return ""
        val buf = ByteBuffer.wrap(block).order(ByteOrder.LITTLE_ENDIAN)
        val vendorLen = buf.int
        if (vendorLen < 0 || vendorLen > buf.remaining()) return ""
        buf.position(buf.position() + vendorLen)
        if (buf.remaining() < 4) return ""
        val count = buf.int
        if (count < 0 || count > 10000) return ""
        repeat(count) {
            if (buf.remaining() < 4) return ""
            val len = buf.int
            if (len < 0 || len > buf.remaining()) return ""
            val bytes = ByteArray(len)
            buf.get(bytes)
            val text = String(bytes, Charsets.UTF_8)
            val eq = text.indexOf('=')
            if (eq > 0) {
                val key = text.substring(0, eq).uppercase()
                if (key == "LYRICS" || key == "UNSYNCEDLYRICS" || key == "LYRIC" ||
                    key == "LYRICS_LRC" || key == "SYNCEDLYRICS"
                ) {
                    val value = text.substring(eq + 1).trim()
                    if (value.isNotEmpty()) return value
                }
            }
        }
        return ""
    }

    private fun readN(stream: InputStream, count: Int): ByteArray? {
        if (count < 0) return null
        val out = ByteArray(count)
        var off = 0
        while (off < count) {
            val read = stream.read(out, off, count - off)
            if (read < 0) return if (off == 0) null else out.copyOf(off)
            off += read
        }
        return out
    }

    private fun skip(stream: InputStream, count: Long): Boolean {
        var left = count
        val buf = ByteArray(8192)
        while (left > 0) {
            val read = stream.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
            if (read < 0) return false
            left -= read
        }
        return true
    }

    private fun syncSafe(data: ByteArray, at: Int): Int =
        ((data[at].toInt() and 0x7f) shl 21) or
            ((data[at + 1].toInt() and 0x7f) shl 14) or
            ((data[at + 2].toInt() and 0x7f) shl 7) or
            (data[at + 3].toInt() and 0x7f)

    private fun bigEndian(data: ByteArray, at: Int): Int =
        ((data[at].toInt() and 0xff) shl 24) or
            ((data[at + 1].toInt() and 0xff) shl 16) or
            ((data[at + 2].toInt() and 0xff) shl 8) or
            (data[at + 3].toInt() and 0xff)

    @Suppress("unused")
    private val utf8: Charset = Charsets.UTF_8
}
