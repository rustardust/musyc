package dev.musyc.app.data

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * 最小 FLAC 标签写入器：更新 VORBIS_COMMENT（标题/歌手/专辑/歌词）与前封面 PICTURE，
 * 其余元数据块与音频帧原样保留。
 */
object FlacTagWriter {
    fun write(
        audio: ByteArray,
        title: String,
        artist: String,
        album: String,
        cover: ByteArray?,
        coverMime: String = "image/jpeg",
        lyrics: String? = null,
    ): ByteArray {
        if (audio.size < 4 || String(audio, 0, 4, Charsets.ISO_8859_1) != "fLaC") {
            return audio
        }
        data class Block(val type: Int, val data: ByteArray)
        val blocks = mutableListOf<Block>()
        var at = 4
        var last = false
        while (!last) {
            require(at + 4 <= audio.size) { "FLAC 元数据不完整" }
            val h = audio[at].toInt() and 0xff
            last = h and 0x80 != 0
            val type = h and 0x7f
            val len = ((audio[at + 1].toInt() and 0xff) shl 16) or
                ((audio[at + 2].toInt() and 0xff) shl 8) or
                (audio[at + 3].toInt() and 0xff)
            val start = at + 4
            require(start + len <= audio.size) { "FLAC 元数据长度错误" }
            val data = audio.copyOfRange(start, start + len)
            if (type == 4) {
                // 丢弃旧评论块，重建以写入最新标签
            } else if (type == 6 && cover != null) {
                // 有新封面时替换旧封面
            } else {
                blocks.add(Block(type, data))
            }
            at = start + len
        }

        val vendor = "musyc".toByteArray(Charsets.UTF_8)
        val comments = buildList {
            if (title.isNotBlank()) add("TITLE=$title")
            if (artist.isNotBlank()) add("ARTIST=$artist")
            if (album.isNotBlank()) add("ALBUM=$album")
            if (!lyrics.isNullOrBlank()) add("LYRICS=$lyrics")
        }
        val vc = ByteArrayOutputStream()
        vc.write(le32(vendor.size))
        vc.write(vendor)
        vc.write(le32(comments.size))
        comments.forEach { c ->
            val bytes = c.toByteArray(Charsets.UTF_8)
            vc.write(le32(bytes.size))
            vc.write(bytes)
        }
        blocks.add(Block(4, vc.toByteArray()))

        if (cover != null && cover.isNotEmpty()) {
            val mime = coverMime.toByteArray(Charsets.ISO_8859_1)
            val pic = ByteArrayOutputStream()
            pic.write(be32(3)) // front cover
            pic.write(be32(mime.size))
            pic.write(mime)
            pic.write(be32(0)) // empty description
            pic.write(be32(0)) // width unknown
            pic.write(be32(0)) // height unknown
            pic.write(be32(0)) // color depth unknown
            pic.write(be32(0)) // indexed colors unknown
            pic.write(be32(cover.size))
            pic.write(cover)
            blocks.add(Block(6, pic.toByteArray()))
        }

        val out = ByteArrayOutputStream(audio.size + 4096)
        out.write("fLaC".toByteArray(Charsets.ISO_8859_1))
        blocks.forEachIndexed { index, block ->
            val isLast = index == blocks.lastIndex
            val typeByte = (block.type and 0x7f) or (if (isLast) 0x80 else 0)
            val len = block.data.size
            require(len <= 0xFFFFFF) { "FLAC 元数据块过大" }
            out.write(typeByte)
            out.write((len ushr 16) and 0xff)
            out.write((len ushr 8) and 0xff)
            out.write(len and 0xff)
            out.write(block.data)
        }
        out.write(audio, at, audio.size - at)
        return out.toByteArray()
    }

    private fun le32(v: Int): ByteArray =
        ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(v).array()

    private fun be32(v: Int): ByteArray = byteArrayOf(
        ((v ushr 24) and 0xff).toByte(),
        ((v ushr 16) and 0xff).toByte(),
        ((v ushr 8) and 0xff).toByte(),
        (v and 0xff).toByte(),
    )
}
