package dev.musyc.app.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit

/** 标签补全与下载元数据：标题 / 歌手 / 专辑 / 封面 / 歌词（保留 LRC 时间戳）。 */
object Tagger {
    data class Meta(
        val title: String,
        val artist: String,
        val album: String,
        val cover: ByteArray?,
        val coverMime: String,
        val lyrics: String,
    )

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun complete(
        context: Context,
        song: Song,
        onStep: (String) -> Unit = {},
    ): String = withContext(Dispatchers.IO) {
        val uri = Uri.parse(song.localUri ?: error("本地文件不存在"))
        val info = fileInfo(context, uri)
        val original = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("读取本地文件失败")
        val format = detectFormat(original, info.name)
        if (format != "mp3" && format != "flac") {
            error("仅支持 MP3 / FLAC 标签写入")
        }
        onStep("匹配中")
        val embedded = EmbeddedTags.readLyrics(context, song.localUri)
        val meta = lookupInternal(song, embedded)
        val tagged = writeTagged(format, original, meta)
        onStep("写入中")
        saveCopy(context, meta, tagged, format)
    }

    /** 给下载得到的音频字节写入标签；支持 MP3 与 FLAC。 */
    suspend fun enrich(context: Context, song: Song, bytes: ByteArray, ext: String): ByteArray =
        withContext(Dispatchers.IO) {
            val format = detectFormat(bytes, ext)
            if (format != "mp3" && format != "flac") return@withContext bytes
            val meta = try {
                metaForDownload(song)
            } catch (_: Exception) {
                baseMeta(song, fallbackLyrics = "")
            }
            runCatching { writeTagged(format, bytes, meta) }.getOrDefault(bytes)
        }

    suspend fun lookup(song: Song): Meta = withContext(Dispatchers.IO) {
        lookupInternal(song, fallbackLyrics = songLyricsDirect(song))
    }

    private fun baseMeta(song: Song, fallbackLyrics: String): Meta {
        val cover = song.coverUrl?.let { download(it) }
        return Meta(
            title = song.title,
            artist = song.artists,
            album = song.album,
            cover = cover,
            coverMime = detectImageMime(cover),
            lyrics = fallbackLyrics,
        )
    }

    private suspend fun metaForDownload(song: Song): Meta {
        var lyrics = songLyricsDirect(song)
        if (lyrics.isBlank() && song.source == Source.LOCAL) {
            // 下载源不会是 LOCAL，此分支保留给潜在调用者
            lyrics = ""
        }
        var meta = baseMeta(song, lyrics)
        val needFallback = meta.title.isBlank() || meta.artist.isBlank() ||
            meta.album.isBlank() || meta.cover == null || meta.lyrics.isBlank()
        if (needFallback) {
            val found = runCatching { lookupInternal(song, meta.lyrics) }.getOrNull()
            if (found != null) {
                meta = Meta(
                    title = meta.title.ifBlank { found.title },
                    artist = meta.artist.ifBlank { found.artist },
                    album = meta.album.ifBlank { found.album },
                    cover = meta.cover ?: found.cover,
                    coverMime = if (meta.cover != null) meta.coverMime else found.coverMime,
                    lyrics = meta.lyrics.ifBlank { found.lyrics },
                )
            }
        }
        return meta
    }

    private suspend fun songLyricsDirect(song: Song): String {
        val lyric = runCatching {
            when (song.source) {
                Source.NETEASE -> NeteaseApi.lyric(song.id)
                Source.STREETVOICE -> StreetVoiceApi.lyric(song)
                Source.INDIE -> IndieApi.lyric(song)
                else -> null
            }
        }.getOrNull() ?: return ""
        return lyricToText(lyric)
    }

    private data class QueryParts(val title: String, val artist: String)

    private val unknownArtists = setOf("", "<unknown>", "unknown", "未知", "未知艺术家", "未知歌手")

    /** 本地无标签文件常把文件名放进标题：从“歌手 - 歌名”拆出检索字段。 */
    private fun queryParts(song: Song): QueryParts {
        val rawTitle = song.title.trim()
        val rawArtist = song.artists.trim()
        var artist = rawArtist.takeUnless { it.lowercase() in unknownArtists || it in unknownArtists }.orEmpty()
        var title = rawTitle
        if (artist.isBlank()) {
            val match = Regex("^(.+?)\\s+[-–—]\\s+(.+)$").find(rawTitle)
            if (match != null) {
                val maybeArtist = match.groupValues[1].trim()
                val maybeTitle = match.groupValues[2].trim()
                if (maybeArtist.isNotBlank() && maybeTitle.isNotBlank()) {
                    artist = maybeArtist
                    title = maybeTitle
                }
            }
        }
        return QueryParts(title, artist)
    }

    private suspend fun lookupInternal(song: Song, fallbackLyrics: String): Meta {
        val parts = queryParts(song)
        val query = listOf(parts.title, parts.artist)
            .filter { it.isNotBlank() }
            .joinToString(" ")
        val candidates = if (query.isBlank()) {
            emptyList()
        } else {
            runCatching { NeteaseApi.searchSongs(query, 10) }.getOrDefault(emptyList())
        }
        val best = pick(parts, candidates)
        val cover = best?.coverUrl?.let { download(it) } ?: song.coverUrl?.let { download(it) }
        val lyric = if (best != null) {
            runCatching { NeteaseApi.lyric(best.id) }.getOrNull()?.let { lyricToText(it) }.orEmpty()
        } else {
            ""
        }.ifBlank {
            songLyricsDirect(song).ifBlank { fallbackLyrics }
        }
        return Meta(
            title = best?.title?.takeIf { it.isNotBlank() } ?: song.title,
            artist = best?.artists?.takeIf { it.isNotBlank() } ?: song.artists,
            album = best?.album?.takeIf { it.isNotBlank() } ?: song.album,
            cover = cover,
            coverMime = detectImageMime(cover),
            lyrics = lyric,
        )
    }

    private fun pick(parts: QueryParts, candidates: List<Song>): Song? {
        if (candidates.isEmpty()) return null
        fun norm(s: String) = s.lowercase().replace(Regex("[\\s　·・\\-—_()（）\\[\\]]"), "")
        val title = norm(parts.title)
        val artist = norm(parts.artist)
        if (title.isBlank() && artist.isBlank()) return candidates.first()
        return candidates.maxByOrNull { c ->
            var score = 0
            val ct = norm(c.title)
            val ca = norm(c.artists)
            if (title.isNotBlank()) {
                score += when {
                    ct == title -> 8
                    ct.startsWith(title) || title.startsWith(ct) -> 4
                    ct.contains(title) || title.contains(ct) -> 3
                    else -> 0
                }
            }
            if (artist.isNotBlank() && ca.isNotBlank()) {
                score += when {
                    ca == artist -> 6
                    ca.contains(artist) || artist.contains(ca) -> 4
                    else -> 0
                }
            }
            score
        }?.takeIf { candidate ->
            val ct = norm(candidate.title)
            val ca = norm(candidate.artists)
            (title.isNotBlank() && (ct.contains(title) || title.contains(ct))) ||
                (artist.isNotBlank() && (ca.contains(artist) || artist.contains(ca)))
        } ?: candidates.first()
    }

    private fun lyricToText(lyric: Lyric): String {
        lyric.raw.trim().takeIf { it.isNotBlank() }?.let { return it }
        lyric.plain.trim().takeIf { it.isNotBlank() }?.let { return it }
        if (lyric.lines.isEmpty()) return ""
        return lyric.lines.joinToString("\n") { line ->
            val totalSec = line.atMs / 1000
            val min = totalSec / 60
            val sec = totalSec % 60
            val cs = (line.atMs % 1000) / 10
            String.format(Locale.US, "[%02d:%02d.%02d] %s", min, sec, cs, line.text)
        }
    }

    private fun writeTagged(format: String, bytes: ByteArray, meta: Meta): ByteArray =
        when (format) {
            "flac" -> FlacTagWriter.write(
                audio = bytes,
                title = meta.title,
                artist = meta.artist,
                album = meta.album,
                cover = meta.cover,
                coverMime = meta.coverMime,
                lyrics = meta.lyrics,
            )
            else -> Id3Writer.write(
                audio = bytes,
                title = meta.title,
                artist = meta.artist,
                album = meta.album,
                cover = meta.cover,
                coverMime = meta.coverMime,
                lyrics = meta.lyrics,
            )
        }

    private fun download(url: String): ByteArray? = runCatching {
        http.newCall(
            Request.Builder().url(url).header("User-Agent", "Mozilla/5.0").build()
        ).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val bytes = resp.body?.bytes() ?: return null
            if (bytes.size > 8 * 1024 * 1024) null else bytes
        }
    }.getOrNull()

    fun detectFormat(bytes: ByteArray, nameOrExt: String = ""): String {
        if (bytes.size >= 4 && String(bytes, 0, 4, Charsets.ISO_8859_1) == "fLaC") return "flac"
        if (bytes.size >= 3 && bytes[0] == 'I'.code.toByte() && bytes[1] == 'D'.code.toByte() &&
            bytes[2] == '3'.code.toByte()
        ) return "mp3"
        if (bytes.size >= 2 && (bytes[0].toInt() and 0xff) == 0xff &&
            (bytes[1].toInt() and 0xe0) == 0xe0
        ) return "mp3"
        val ext = nameOrExt.substringBefore('?').substringAfterLast('.', "").lowercase()
        if (ext == "flac" || ext == "mp3") return ext
        if (nameOrExt.lowercase().endsWith(".flac")) return "flac"
        if (nameOrExt.lowercase().endsWith(".mp3")) return "mp3"
        return ext
    }

    private fun detectImageMime(bytes: ByteArray?): String {
        if (bytes == null || bytes.size < 4) return "image/jpeg"
        return when {
            bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() -> "image/jpeg"
            bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
                bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte() -> "image/png"
            bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
                bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte() -> "image/webp"
            bytes[0] == 'G'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
                bytes[2] == 'F'.code.toByte() -> "image/gif"
            else -> "image/jpeg"
        }
    }

    private data class FileInfo(val name: String, val mime: String)

    private fun fileInfo(context: Context, uri: Uri): FileInfo {
        val projection = arrayOf(MediaStore.Audio.Media.DISPLAY_NAME, MediaStore.Audio.Media.MIME_TYPE)
        context.contentResolver.query(uri, projection, null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                return FileInfo(
                    name = c.getString(0).orEmpty(),
                    mime = c.getString(1).orEmpty(),
                )
            }
        }
        return FileInfo("", "")
    }

    private fun saveCopy(context: Context, meta: Meta, bytes: ByteArray, format: String): String {
        val ext = if (format == "flac") "flac" else "mp3"
        val mime = if (format == "flac") "audio/flac" else "audio/mpeg"
        val name = listOf(meta.artist, meta.title)
            .filter { it.isNotBlank() }
            .joinToString(" - ")
            .ifBlank { meta.title }
            .replace(Regex("[\\\\/:*?\"<>|\\n\\r\\t]"), "_")
            .take(120) + ".$ext"
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, name)
                put(MediaStore.Audio.Media.MIME_TYPE, mime)
                put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/musyc")
                put(MediaStore.Audio.Media.IS_MUSIC, 1)
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("无法创建输出文件")
            try {
                resolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("无法写入输出文件")
                values.clear()
                values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
            return "音乐/musyc/$name"
        }
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
            "musyc",
        ).apply { mkdirs() }
        val file = File(dir, name)
        file.outputStream().use { it.write(bytes) }
        return file.absolutePath
    }

    /** 供批量补全复用：判断一首本地歌曲是否已有完整标签。 */
    fun needsTag(song: Song): Boolean =
        song.title.isBlank() || song.artists.isBlank() || song.artists == "<unknown>" ||
            song.album.isBlank()
}
