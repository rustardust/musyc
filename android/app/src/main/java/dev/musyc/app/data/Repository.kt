package dev.musyc.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 各来源的统一入口，UI 只跟这里打交道。 */
object Repository {
    @Volatile private var chartCache: Playlist? = null
    @Volatile private var streetCache: Playlist? = null
    @Volatile private var indieCache: List<Playlist>? = null

    suspend fun neteaseChart(force: Boolean = false): Playlist = withContext(Dispatchers.IO) {
        chartCache?.takeUnless { force }?.let { return@withContext it }
        val songs = NeteaseApi.chart()
        Playlist(
            id = "netease-chart",
            title = "网易原创",
            subtitle = "网易原创榜 · 官方直链",
            coverUrl = songs.firstOrNull()?.coverUrl,
            songs = songs,
        ).also { chartCache = it }
    }

    suspend fun streetVoice(force: Boolean = false): Playlist = withContext(Dispatchers.IO) {
        streetCache?.takeUnless { force }?.let { return@withContext it }
        val songs = StreetVoiceApi.recommend()
        Playlist(
            id = "streetvoice",
            title = "街声推荐",
            subtitle = "${songs.size} 首 · 街声",
            coverUrl = songs.firstOrNull()?.coverUrl,
            songs = songs,
        ).also { streetCache = it }
    }

    suspend fun indie(force: Boolean = false): List<Playlist> = withContext(Dispatchers.IO) {
        indieCache?.takeUnless { force }?.let { return@withContext it }
        IndieApi.catalog(indieCache.orEmpty()).also { indieCache = it }
    }

    /** 播放前解析出可播放地址。官方完整直链优先，VIP/版权曲目走原生解灰，失败再回退官方试听。 */
    suspend fun resolve(song: Song): Song? = withContext(Dispatchers.IO) {
        when (song.source) {
            Source.LOCAL -> song
            Source.INDIE, Source.AUDIUS, Source.CUSTOM -> song.takeIf { !it.playUrl.isNullOrBlank() }
            Source.STREETVOICE -> StreetVoiceApi.prepare(song)
            Source.NETEASE -> resolveNetease(song)
        }
    }

    private suspend fun resolveNetease(song: Song): Song? {
        val official = NeteaseApi.streamUrlInfo(song.id)
        if (official != null && !official.preview) {
            return song.copy(playUrl = official.url)
        }
        val unblocked = runCatching { UnblockApi.resolve(song) }.getOrNull()
        val chosen = unblocked ?: official?.takeIf { it.preview }
        return chosen?.let { song.copy(playUrl = it.url) }
    }

    suspend fun lyric(song: Song, context: Context? = null): Lyric = withContext(Dispatchers.IO) {
        when (song.source) {
            Source.NETEASE -> NeteaseApi.lyric(song.id)
            Source.STREETVOICE -> StreetVoiceApi.lyric(song)
            Source.INDIE -> IndieApi.lyric(song)
            Source.LOCAL -> {
                val text = context?.let { EmbeddedTags.readLyrics(it, song.localUri) }.orEmpty()
                if (text.isBlank()) Lyric(emptyList()) else LyricParser.parse(text)
            }
            else -> Lyric(emptyList())
        }
    }
}
