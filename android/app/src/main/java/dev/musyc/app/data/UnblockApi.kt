package dev.musyc.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * 网易云 VIP / 版权曲目的原生解灰（不依赖电脑上的 api-server）。
 *
 * 思路与 UnblockNeteaseMusic/server (enhanced) 一致：按歌名 + 歌手搜索其它平台，
 * 优先选时长接近的结果，再取最高码率的直链。默认只取 MP3，不拉 FLAC。
 * 已移植的核心源：酷我、咪咕、酷狗。
 */
object UnblockApi {
    private const val CACHE_MS = 5 * 60 * 1000L
    private const val MAX_CACHE = 200

    private const val UA_KUWO = "okhttp/3.10.0"
    private const val UA_MIGU = "Android_migu"

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .build()

    private val cache = ConcurrentHashMap<String, CacheEntry>()

    private data class CacheEntry(val at: Long, val value: AudioSource)

    /** 解析一首网易云歌曲；所有源并发查询，取检测到的最高码率结果。 */
    suspend fun resolve(song: Song): AudioSource? = withContext(Dispatchers.IO) {
        val key = "${song.title}\u0001${song.artists}\u0001${song.durationMs}"
        val now = System.currentTimeMillis()
        cache[key]?.takeIf { now - it.at < CACHE_MS }?.let { return@withContext it.value }
        if (cache.size > MAX_CACHE) {
            for ((k, v) in cache) {
                if (now - v.at >= CACHE_MS) cache.remove(k, v)
            }
        }

        val results = coroutineScope {
            listOf(
                async { attempt { kuwoFamily(song) } },
                async { attempt { migu(song) } },
                async { attempt { kugou(song) } },
            ).awaitAll().filterNotNull()
        }
        val best = results.maxByOrNull { it.br } ?: return@withContext null
        cache[key] = CacheEntry(now, best)
        best
    }

    private suspend fun attempt(block: suspend () -> AudioSource?): AudioSource? = try {
        block()
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    // ---------- 酷我 ----------

    private data class Hit(
        val id: String,
        val durationMs: Long,
        val hqHash: String = "",
        val albumId: String = "",
    )

    private fun kuwoFamily(song: Song): AudioSource? {
        val hit = kuwoSearch(song) ?: return null
        val kuwoUrl = kuwoAntiserver(hit.id) ?: return null
        return AudioSource(
            url = kuwoUrl,
            provider = "解灰·酷我",
            br = 128_000,
            format = formatFromUrl(kuwoUrl),
        )
    }

    private fun kuwoSearch(song: Song): Hit? {
        // 与 UNM 一致：搜索前把 "歌手 - 歌名" 里的 " - " 去掉（replace 只替换第一处）。
        val keyword = keywordOf(song).replaceFirst(" - ", " ")
        val url = "http://search.kuwo.cn/r.s?&correct=1&vipver=1&stype=comprehensive" +
            "&encoding=utf8&rformat=json&mobi=1&show_copyright_off=1&searchapi=6&all=" +
            enc(keyword)
        val json = getJson(url, mapOf("User-Agent" to UA_KUWO)) ?: return null
        val content = json.optJSONArray("content") ?: return null
        val absList = content.optJSONObject(1)
            ?.optJSONObject("musicpage")
            ?.optJSONArray("abslist")
            ?: return null
        val list = mutableListOf<Hit>()
        for (i in 0 until absList.length()) {
            val o = absList.optJSONObject(i) ?: continue
            val id = o.optString("MUSICRID").substringAfterLast('_')
            if (id.isBlank()) continue
            list.add(Hit(id = id, durationMs = o.optLong("DURATION") * 1000L))
        }
        return pick(list, song.durationMs)
    }

    private fun kuwoAntiserver(id: String): String? {
        val url = "http://antiserver.kuwo.cn/anti.s?type=convert_url&format=mp3&response=url" +
            "&rid=MUSIC_$id"
        val body = getText(url, mapOf("User-Agent" to UA_KUWO)) ?: return null
        val match = Regex("""https?://[^\s"']+""").find(body) ?: return null
        return match.value.trim()
    }

    // ---------- 咪咕 ----------

    private fun migu(song: Song): AudioSource? {
        val headers = mapOf(
            "Origin" to "https://h5.nf.migu.cn",
            "Referer" to "https://h5.nf.migu.cn/",
            "User-Agent" to UA_MIGU,
            "version" to "6.8.8",
            "aversionid" to "",
            "channel" to "014021I",
            "subchannel" to "014021I",
        )
        val switch = """{"song":1,"album":0,"singer":0,"tagSong":1,"mvSong":0,"bestShow":1}"""
        val query = listOf(
            "text" to keywordOf(song),
            "pageNo" to "1",
            "pageSize" to "20",
            "isCopyright" to "1",
            "sort" to "1",
            "searchSwitch" to switch,
        ).joinToString("&") { "${it.first}=${enc(it.second)}" }
        val searchUrl = "https://c.musicapp.migu.cn/v1.0/content/search_all.do?$query"
        val json = getJson(searchUrl, headers) ?: return null
        val result = json.optJSONObject("songResultData")?.optJSONArray("result") ?: return null
        val first = result.optJSONObject(0) ?: return null
        val id = first.optString("id").takeIf { it.isNotBlank() } ?: return null

        // 与 UNM 默认（未开启 FLAC）一致：先 HQ，再 PQ。
        for (fmt in listOf("HQ", "PQ")) {
            val url = "https://app.c.nf.migu.cn/MIGUM2.0/strategy/listen-url/v2.4" +
                "?netType=01&resourceType=E&songId=${enc(id)}&toneFlag=$fmt"
            val trackJson = getJson(
                url,
                mapOf(
                    "User-Agent" to UA_MIGU,
                    "channel" to "014000D",
                    "token" to "",
                    "aversionid" to "",
                ),
            ) ?: continue
            val data = trackJson.optJSONObject("data") ?: continue
            val type = data.optString("audioFormatType")
            val playUrl = data.optString("url")
            if (type == fmt && (playUrl.startsWith("http://") || playUrl.startsWith("https://"))) {
                return AudioSource(
                    url = playUrl,
                    provider = "解灰·咪咕",
                    br = if (fmt == "HQ") 320_000 else 128_000,
                    format = formatFromUrl(playUrl),
                )
            }
        }
        return null
    }

    // ---------- 酷狗 ----------

    private fun kugou(song: Song): AudioSource? {
        val url = "http://mobilecdn.kugou.com/api/v3/search/song?keyword=${enc(keywordOf(song))}" +
            "&page=1&pagesize=10"
        val json = getJson(url) ?: return null
        val info = json.optJSONObject("data")?.optJSONArray("info") ?: return null
        val list = mutableListOf<Hit>()
        for (i in 0 until info.length()) {
            val o = info.optJSONObject(i) ?: continue
            val hash = o.optString("hash")
            if (hash.isBlank()) continue
            list.add(
                Hit(
                    id = hash,
                    durationMs = o.optLong("duration") * 1000L,
                    hqHash = o.optString("320hash"),
                    albumId = o.optString("album_id"),
                ),
            )
        }
        val hit = pick(list, song.durationMs) ?: return null
        val candidates = listOf(
            hit.hqHash to 320_000,
            hit.id to 128_000,
        )
        for ((hash, br) in candidates) {
            if (hash.isBlank()) continue
            val key = md5("${hash}kgcloudv2")
            val trackUrl = "http://trackercdn.kugou.com/i/v2/?key=$key&hash=$hash" +
                "&appid=1005&pid=2&cmd=25&behavior=play&album_id=${enc(hit.albumId)}"
            val trackJson = getJson(trackUrl) ?: continue
            val playUrl = parseKugouUrl(trackJson) ?: continue
            return AudioSource(
                url = playUrl,
                provider = "解灰·酷狗",
                br = br,
                format = formatFromUrl(playUrl),
            )
        }
        return null
    }

    private fun parseKugouUrl(json: JSONObject): String? {
        val value = json.opt("url") ?: return null
        val url = when (value) {
            is JSONArray -> value.optString(0)
            is String -> value
            else -> ""
        }
        return url.takeIf { it.startsWith("http://") || it.startsWith("https://") }
    }

    // ---------- 公共 ----------

    private fun pick(list: List<Hit>, targetMs: Long): Hit? {
        if (list.isEmpty()) return null
        val firstFive = list.take(5)
        return firstFive.firstOrNull {
            it.durationMs > 0 && targetMs > 0 && kotlin.math.abs(it.durationMs - targetMs) < 5_000
        } ?: list.first()
    }

    private fun keywordOf(song: Song): String {
        val artists = song.artists.trim()
        return if (artists.isBlank()) song.title else "${song.title} - $artists"
    }

    private fun formatFromUrl(url: String): String {
        val ext = url.substringBefore('?')
            .substringBefore('#')
            .substringAfterLast('.', "")
            .lowercase(Locale.US)
        return if (ext in setOf("mp3", "flac", "m4a", "ogg", "opus", "wav", "aac")) ext else "mp3"
    }

    private fun enc(text: String): String =
        URLEncoder.encode(text, "UTF-8").replace("+", "%20")

    private fun md5(text: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { String.format(Locale.US, "%02x", it) }
    }

    private fun getJson(url: String, headers: Map<String, String> = emptyMap()): JSONObject? =
        getText(url, headers)?.let { runCatching { JSONObject(it) }.getOrNull() }

    private fun getText(url: String, headers: Map<String, String> = emptyMap()): String? {
        val builder = Request.Builder().url(url).get()
        headers.forEach { (k, v) -> builder.header(k, v) }
        return try {
            client.newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful) null else resp.body?.string()
            }
        } catch (_: Exception) {
            null
        }
    }
}
