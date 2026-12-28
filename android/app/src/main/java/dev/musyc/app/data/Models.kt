package dev.musyc.app.data

enum class Source(val label: String) {
    NETEASE("网易云"),
    STREETVOICE("街声"),
    INDIE("雀乐"),
    AUDIUS("Audius"),
    CUSTOM("自定义"),
    LOCAL("本地"),
}

data class Song(
    val id: String,
    val title: String,
    val artists: String = "",
    val album: String = "",
    val durationMs: Long = 0,
    val coverUrl: String? = null,
    val source: Source,
    val playUrl: String? = null,
    val lyricUrl: String? = null,
    val localUri: String? = null,
) {
    val key: String get() = "${source.name.lowercase()}:$id"
}

data class AudioSource(
    val url: String,
    val provider: String = "网易云",
    val br: Int = 0,
    val format: String = "mp3",
    val preview: Boolean = false,
)

data class Playlist(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val coverUrl: String? = null,
    val songs: List<Song> = emptyList(),
)

data class LyricLine(
    val atMs: Long,
    val text: String,
    val translation: String = "",
)

data class Lyric(
    val lines: List<LyricLine>,
    val plain: String = "",
    /** 原始 LRC 文本（保留时间戳，供嵌入标签使用）。 */
    val raw: String = "",
) {
    val synced: Boolean get() = lines.isNotEmpty()
    val hasTranslation: Boolean get() = lines.any { it.translation.isNotBlank() }
}
