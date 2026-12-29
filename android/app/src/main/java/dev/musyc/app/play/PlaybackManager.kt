package dev.musyc.app.play

import android.content.Context
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioCapabilities
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import dev.musyc.app.data.Repository
import dev.musyc.app.data.Song
import dev.musyc.app.data.Source
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

enum class PlayMode(val label: String) {
    Sequential("列表播放"),
    ListLoop("循环播放"),
    Single("单曲循环"),
    Shuffle("随机播放"),
}

data class PlaybackUiState(
    val queue: List<Song> = emptyList(),
    val index: Int = -1,
    val song: Song? = null,
    val playing: Boolean = false,
    val buffering: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val sleepLeftMs: Long? = null,
    val message: String? = null,
    val mode: PlayMode = PlayMode.ListLoop,
    val volume: Float = 1f,
)

/**
 * 进程内播放核心：ExoPlayer + 懒解析队列。
 * 队列里的地址按需解析（网易直链有时效性），解析失败自动跳到下一首。
 */
object PlaybackManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    /** 对外暴露的播放器：拦截 seekToPrevious/Next，避免系统媒体控制只回到当前歌曲开头。 */
    lateinit var player: Player
        private set
    private lateinit var exo: ExoPlayer

    private var loadJob: Job? = null
    private var started = false
    private lateinit var prefs: android.content.SharedPreferences
    private var sleepDeadline: Long? = null
    private var lastProgressSave = 0L

    fun init(context: Context) {
        if (started) return
        started = true
        prefs = context.getSharedPreferences("musyc-play", Context.MODE_PRIVATE)
        val savedMode = prefs.getString("mode", null)
            ?.let { name -> PlayMode.entries.firstOrNull { it.name == name } }
            ?: PlayMode.ListLoop
        _state.update { it.copy(mode = savedMode, volume = prefs.getFloat("volume", 1f)) }
        val appContext = context.applicationContext
        val renderersFactory = object : DefaultRenderersFactory(appContext) {
            @OptIn(UnstableApi::class)
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink = DefaultAudioSink.Builder(context)
                .setAudioCapabilities(AudioCapabilities.DEFAULT_AUDIO_CAPABILITIES)
                .setEnableFloatOutput(false)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .setAudioProcessors(arrayOf(TeeAudioProcessor(SpectrumSink())))
                .build()
        }
        exo = ExoPlayer.Builder(appContext, renderersFactory).build().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
            setHandleAudioBecomingNoisy(true)
            volume = prefs.getFloat("volume", 1f)
            repeatMode = Player.REPEAT_MODE_OFF
            addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    when (playbackState) {
                        Player.STATE_BUFFERING -> _state.update { it.copy(buffering = true) }
                        Player.STATE_READY -> {
                            val d = duration
                            _state.update { st ->
                                st.copy(
                                    buffering = false,
                                    durationMs = if (d > 0) d else st.durationMs,
                                )
                            }
                        }
                        Player.STATE_ENDED -> PlaybackManager.next(auto = true)
                        else -> Unit
                    }
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _state.update { it.copy(playing = isPlaying) }
                }

                override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                    _state.update { it.copy(message = "播放失败") }
                    PlaybackManager.next(auto = true)
                }
            })
        }
        player = object : ForwardingPlayer(exo) {
            // 队尾 / 队首也允许上一首、下一首：ExoPlayer 在 repeat=OFF 时会隐藏边界命令，
            // 系统媒体控制因此只剩“回到开头”。这里强制保留命令，再交给自己的循环逻辑。
            override fun getAvailableCommands(): Player.Commands = super.getAvailableCommands()
                .buildUpon()
                .addAll(
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                )
                .build()

            override fun seekToPrevious() = PlaybackManager.previous()
            override fun seekToNext() = PlaybackManager.next()
            override fun seekToPreviousMediaItem() = PlaybackManager.previous()
            override fun seekToNextMediaItem() = PlaybackManager.next()
        }
        restoreSession()
        scope.launch {
            while (true) {
                delay(500)
                val st = _state.value
                val hasItem = player.currentMediaItem != null
                val pos = if (hasItem) player.currentPosition else st.positionMs
                val dur = if (hasItem && player.duration > 0) player.duration else st.durationMs
                val left = sleepDeadline?.let { (it - SystemClock.elapsedRealtime()).coerceAtLeast(0) }
                if (left != null && left <= 0) {
                    sleepDeadline = null
                    player.pause()
                    _state.update { it.copy(message = "定时结束", sleepLeftMs = null) }
                    saveProgress()
                } else if (left != null && st.sleepLeftMs != left) {
                    _state.update { it.copy(sleepLeftMs = left) }
                }
                if (pos != st.positionMs || dur != st.durationMs) {
                    _state.update { it.copy(positionMs = pos, durationMs = dur) }
                }
                if (hasItem) {
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastProgressSave >= 1_500L) {
                        lastProgressSave = now
                        saveProgress(pos)
                    }
                }
            }
        }
    }

    fun play(queue: List<Song>, index: Int) {
        if (queue.isEmpty() || index !in queue.indices) return
        _state.update {
            it.copy(
                queue = queue,
                index = index,
                song = queue[index],
                positionMs = 0,
                durationMs = queue[index].durationMs,
            )
        }
        saveSession(queue, index, queue[index], 0L)
        load(index, autoPlay = true, startMs = 0L)
    }

    fun toggle() {
        val st = _state.value
        if (st.song == null) {
            if (st.queue.isNotEmpty()) load(st.index.coerceAtLeast(0), autoPlay = true, startMs = 0L)
            return
        }
        // 恢复失败或尚未准备媒体时，从保存的歌曲与进度重新加载。
        if (player.currentMediaItem == null) {
            load(st.index.coerceAtLeast(0), autoPlay = true, startMs = st.positionMs)
            return
        }
        if (!player.isPlaying) {
            player.play()
        } else {
            player.pause()
            saveProgress()
        }
    }

    /** auto=true 表示由播放结束触发：单曲循环、列表播放模式播完即停。 */
    fun next(auto: Boolean = false) {
        val st = _state.value
        if (st.queue.isEmpty()) return
        val size = st.queue.size
        val target = when (st.mode) {
            PlayMode.Single -> if (auto) st.index else (st.index + 1) % size
            PlayMode.Shuffle -> if (size == 1) 0 else {
                var n = st.index
                while (n == st.index) n = kotlin.random.Random.nextInt(size)
                n
            }
            PlayMode.Sequential -> {
                if (auto && st.index == size - 1) {
                    player.pause()
                    _state.update { it.copy(playing = false, message = "队列结束") }
                    saveProgress()
                    return
                }
                (st.index + 1) % size
            }
            PlayMode.ListLoop -> (st.index + 1) % size
        }
        _state.update { it.copy(index = target, song = st.queue[target]) }
        load(target)
    }

    fun cycleMode() {
        val st = _state.value
        val mode = PlayMode.entries[(st.mode.ordinal + 1) % PlayMode.entries.size]
        prefs.edit().putString("mode", mode.name).apply()
        _state.update { it.copy(mode = mode, message = mode.label) }
    }

    fun previous() {
        val st = _state.value
        if (st.queue.isEmpty()) return
        val prev = if (st.index <= 0) st.queue.size - 1 else st.index - 1
        _state.update { it.copy(index = prev, song = st.queue[prev]) }
        load(prev)
    }

    fun seekTo(ms: Long) {
        val target = ms.coerceAtLeast(0)
        if (player.currentMediaItem != null) player.seekTo(target)
        _state.update { it.copy(positionMs = target) }
        saveProgress(target)
    }

    /** 对应 TUI 的 ←/→：±5 秒。 */
    fun seekBy(deltaMs: Long) {
        if (player.currentMediaItem == null) return
        val duration = if (player.duration > 0) player.duration else _state.value.durationMs
        val target = (player.currentPosition + deltaMs).coerceIn(0, duration.coerceAtLeast(0))
        player.seekTo(target)
        _state.update { it.copy(positionMs = target) }
        saveProgress(target)
    }

    fun setVolume(value: Float) {
        val v = value.coerceIn(0f, 1f)
        if (::player.isInitialized) player.volume = v
        prefs.edit().putFloat("volume", v).apply()
        _state.update { it.copy(volume = v) }
    }

    /** minutes <= 0 表示取消。 */
    fun setSleep(minutes: Int) {
        sleepDeadline = if (minutes <= 0) null else SystemClock.elapsedRealtime() + minutes * 60_000L
        _state.update {
            it.copy(
                sleepLeftMs = sleepDeadline?.minus(SystemClock.elapsedRealtime()),
                message = if (minutes <= 0) "定时取消" else "定时 $minutes 分",
            )
        }
    }

    fun consumeMessage() {
        _state.update { it.copy(message = null) }
    }

    /** 立即落盘当前歌曲、队列和进度；Activity 退到后台 / 服务销毁前调用。 */
    fun flush() {
        if (!started) return
        val st = _state.value
        val pos = if (::player.isInitialized && player.currentMediaItem != null) {
            player.currentPosition
        } else {
            st.positionMs
        }
        if (st.queue.isNotEmpty() && st.index in st.queue.indices) {
            saveSession(st.queue, st.index, st.song, pos.coerceAtLeast(0L))
        } else {
            saveProgress(pos)
        }
    }

    private fun restoreSession() {
        val raw = prefs.getString("queue_json", null) ?: return
        val queue = runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    songFromJson(array.getJSONObject(i))?.let(::add)
                }
            }
        }.getOrNull().orEmpty()
        if (queue.isEmpty()) return
        val savedKey = prefs.getString("song_key", null)
        val savedIndex = prefs.getInt("queue_index", 0)
        var index = if (savedKey != null) queue.indexOfFirst { it.key == savedKey } else -1
        if (index !in queue.indices) index = savedIndex.coerceIn(0, queue.lastIndex)
        val position = prefs.getLong("position_ms", 0L).coerceAtLeast(0L)
        val song = queue[index]
        _state.update {
            it.copy(
                queue = queue,
                index = index,
                song = song,
                playing = false,
                buffering = false,
                positionMs = position,
                durationMs = if (song.durationMs > 0) song.durationMs else it.durationMs,
            )
        }
        load(index, autoPlay = false, startMs = position)
    }

    private fun saveSession(queue: List<Song>, index: Int, song: Song?, positionMs: Long) {
        if (!::prefs.isInitialized) return
        val array = JSONArray()
        queue.forEach { array.put(songToJson(it)) }
        prefs.edit()
            .putString("queue_json", array.toString())
            .putInt("queue_index", index)
            .putString("song_key", song?.key)
            .putLong("position_ms", positionMs.coerceAtLeast(0L))
            .apply()
    }

    private fun saveProgress(positionMs: Long? = null) {
        if (!::prefs.isInitialized) return
        val st = _state.value
        val pos = positionMs ?: if (::player.isInitialized && player.currentMediaItem != null) {
            player.currentPosition
        } else {
            st.positionMs
        }
        prefs.edit()
            .putLong("position_ms", pos.coerceAtLeast(0L))
            .putString("song_key", st.song?.key)
            .apply()
    }

    private fun songToJson(song: Song): JSONObject = JSONObject().apply {
        put("id", song.id)
        put("title", song.title)
        put("artists", song.artists)
        put("album", song.album)
        put("durationMs", song.durationMs)
        put("coverUrl", song.coverUrl ?: JSONObject.NULL)
        put("source", song.source.name)
        put("playUrl", song.playUrl ?: JSONObject.NULL)
        put("lyricUrl", song.lyricUrl ?: JSONObject.NULL)
        put("localUri", song.localUri ?: JSONObject.NULL)
    }

    private fun JSONObject.optNullableString(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }

    private fun songFromJson(obj: JSONObject): Song? = runCatching {
        Song(
            id = obj.getString("id"),
            title = obj.getString("title"),
            artists = obj.optString("artists", ""),
            album = obj.optString("album", ""),
            durationMs = obj.optLong("durationMs", 0L),
            coverUrl = obj.optNullableString("coverUrl"),
            source = Source.valueOf(obj.getString("source")),
            playUrl = obj.optNullableString("playUrl"),
            lyricUrl = obj.optNullableString("lyricUrl"),
            localUri = obj.optNullableString("localUri"),
        )
    }.getOrNull()

    private fun load(index: Int, autoPlay: Boolean = true, startMs: Long = 0L) {
        loadJob?.cancel()
        val queue = _state.value.queue
        val song = queue.getOrNull(index) ?: return
        loadJob = scope.launch {
            _state.update { it.copy(buffering = true, durationMs = song.durationMs) }
            var tries = 0
            var cursor = index
            var current = song
            var start = startMs.coerceAtLeast(0L)
            // 与 TUI 一致：连续失败超过 8 首就停下，避免整张 VIP 歌单被逐首跳过。
            while (tries < queue.size.coerceAtMost(8)) {
                val resolved = withContext(Dispatchers.IO) { Repository.resolve(current) }
                val playable = resolved != null &&
                    if (current.source == dev.musyc.app.data.Source.LOCAL) {
                        !resolved.localUri.isNullOrBlank()
                    } else {
                        resolved.playUrl?.startsWith("http") == true
                    }
                if (playable) {
                    resolved ?: continue
                    val uri = if (current.source == Source.LOCAL) current.localUri else resolved.playUrl
                    player.setMediaItem(buildItem(resolved, uri!!))
                    player.prepare()
                    if (start > 0L) player.seekTo(start)
                    if (autoPlay) player.play()
                    _state.update {
                        it.copy(
                            queue = queue,
                            song = resolved,
                            index = cursor,
                            buffering = false,
                            playing = autoPlay,
                            positionMs = start,
                        )
                    }
                    saveSession(queue, cursor, resolved, start)
                    return@launch
                }
                tries++
                cursor = (cursor + 1) % queue.size
                current = queue[cursor]
                start = 0L
            }
            _state.update { it.copy(buffering = false, playing = false, message = "无可播放") }
        }
    }

    private fun buildItem(song: Song, uri: String): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artists)
            .setAlbumTitle(song.album)
            .setArtworkUri(song.coverUrl?.let(android.net.Uri::parse))
            .build()
        return MediaItem.Builder()
            .setMediaId(song.key)
            .setUri(uri)
            .setMediaMetadata(metadata)
            .build()
    }
}
