package dev.musyc.app.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.musyc.app.data.Downloader
import dev.musyc.app.data.LocalMusic
import dev.musyc.app.data.Lyric
import dev.musyc.app.data.NeteaseApi
import dev.musyc.app.data.Playlist
import dev.musyc.app.data.RecentStore
import dev.musyc.app.data.Repository
import dev.musyc.app.data.Song
import dev.musyc.app.data.Source
import dev.musyc.app.data.SourceCatalog
import dev.musyc.app.data.SourceDef
import dev.musyc.app.data.SourceLoader
import dev.musyc.app.data.SourceStore
import dev.musyc.app.data.SourceType
import dev.musyc.app.data.Tagger
import dev.musyc.app.data.UpdateChecker
import dev.musyc.app.data.UpdateInfo
import dev.musyc.app.play.PlaybackManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

sealed interface Screen {
    data object Home : Screen
    data object Search : Screen
    data object Indie : Screen
    data object Local : Screen
    data object Recent : Screen
    data object Lyrics : Screen
    data class Songs(
        val title: String,
        val subtitle: String,
        val source: SongsSource,
        val key: String = "${source.name}:$title",
    ) : Screen
}

enum class SongsSource { ONLINE, NETEASE_PLAYLIST, INDIE_VOL, RECENT, LOCAL }

/** 根据当前导航栈推断所属底部 Tab：搜索进入的嵌套页面保留在搜索 Tab。 */
fun screenTab(stack: List<Screen>): BottomTab {
    stack.asReversed().forEach { screen ->
        when (screen) {
            Screen.Home -> return BottomTab.Player
            Screen.Search -> return BottomTab.Search
            Screen.Local -> return BottomTab.Local
            Screen.Recent -> return BottomTab.Recent
            is Screen.Songs -> when (screen.source) {
                SongsSource.LOCAL -> return BottomTab.Local
                SongsSource.RECENT -> return BottomTab.Recent
                else -> Unit
            }
            Screen.Lyrics, Screen.Indie -> Unit
        }
    }
    return BottomTab.Player
}

sealed interface SlotKind {
    data class Online(val def: SourceDef) : SlotKind
    data object Indie : SlotKind
    data object Local : SlotKind
    data object Recent : SlotKind
}

data class HomeSlot(
    val kind: SlotKind,
    val title: String,
    val subtitle: String,
    val count: Int = 0,
    val coverUrl: String? = null,
    val loading: Boolean = false,
    val error: String? = null,
) {
    val def: SourceDef? get() = (kind as? SlotKind.Online)?.def
}

data class SongsUiState(
    val title: String = "",
    val subtitle: String = "",
    val songs: List<Song> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val neteasePlaylist: Playlist? = null,
)

enum class SearchMode(val label: String) {
    SONGS("歌曲"),
    PLAYLISTS("歌单"),
}

data class SearchUiState(
    val query: String = "",
    val mode: SearchMode = SearchMode.SONGS,
    val loading: Boolean = false,
    val results: List<Song> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val error: String? = null,
)

data class IndieUiState(
    val playlists: List<Playlist> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
)

data class TagProgress(val done: Int, val total: Int, val current: String)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val recentStore = RecentStore(app)
    private val sourceStore = SourceStore(app)

    private val _stack = MutableStateFlow<List<Screen>>(listOf(Screen.Home))
    val stack = _stack.asStateFlow()
    private val tabStacks = mutableMapOf<BottomTab, List<Screen>>()
    private val songsSnapshots = mutableMapOf<String, SongsUiState>()

    private val _customSources = MutableStateFlow(sourceStore.custom())
    val customSources = _customSources.asStateFlow()

    private val _hiddenBuiltins = MutableStateFlow(sourceStore.hiddenBuiltins())
    val hiddenBuiltins = _hiddenBuiltins.asStateFlow()

    private var slotIds: List<String> = sourceStore.slotIds()

    private val _home = MutableStateFlow(buildHome())
    val home = _home.asStateFlow()

    private val _songs = MutableStateFlow(SongsUiState())
    val songs = _songs.asStateFlow()

    private val _search = MutableStateFlow(SearchUiState())
    val search = _search.asStateFlow()

    private val _indie = MutableStateFlow(IndieUiState())
    val indie = _indie.asStateFlow()

    private val _playerOpen = MutableStateFlow(false)
    val playerOpen = _playerOpen.asStateFlow()

    private val _lyrics = MutableStateFlow<Lyric?>(null)
    val lyrics = _lyrics.asStateFlow()

    private val _lyricsLoading = MutableStateFlow(false)
    val lyricsLoading = _lyricsLoading.asStateFlow()

    private val _download = MutableStateFlow<Pair<String, Float>?>(null)
    val download = _download.asStateFlow()

    private val _tagging = MutableStateFlow<TagProgress?>(null)
    val tagging = _tagging.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    private var cachedLocal: List<Song>? = null
    private val _localScanning = MutableStateFlow(false)
    val localScanning = _localScanning.asStateFlow()

    private val _update = MutableStateFlow<UpdateInfo?>(null)
    val update = _update.asStateFlow()

    private val _recent = MutableStateFlow<List<Song>>(emptyList())
    val recent = _recent.asStateFlow()

    private var currentDef: SourceDef? = null

    init {
        loadHome()
        checkUpdate()
        // 播放歌曲变化时，如果停留在歌词页则重新加载歌词。
        viewModelScope.launch {
            var lastSong: Song? = null
            PlaybackManager.state.collect { state ->
                val song = state.song
                if (song?.id != lastSong?.id || song?.source != lastSong?.source) {
                    lastSong = song
                    if (_stack.value.lastOrNull() is Screen.Lyrics) {
                        if (song == null) {
                            lyricsJob?.cancel()
                            _lyrics.value = null
                            _lyricsLoading.value = false
                        } else {
                            loadLyrics(song)
                        }
                    }
                }
            }
        }
    }

    private fun checkUpdate() {
        viewModelScope.launch {
            val info = runCatching { UpdateChecker.check(getApplication()) }.getOrNull()
            if (info != null) _update.value = info
        }
    }

    fun dismissUpdate() {
        _update.value = null
    }

    private fun buildHome(): List<HomeSlot> {
        val hidden = _hiddenBuiltins.value
        val catalog = SourceCatalog.all(_customSources.value).filter { it.custom || it.id !in hidden }
        val onlineCatalog = catalog.filter { it.type != SourceType.INDIE }
        // 前三个固定槽位优先展示，其余歌单源按目录顺序展示。
        val bound = slotIds.mapNotNull { id -> onlineCatalog.firstOrNull { it.id == id } }
            .distinctBy { it.id }
            .toMutableList()
        onlineCatalog.forEach { def ->
            if (bound.size < 3 && bound.none { it.id == def.id }) bound += def
        }
        val firstThree = bound.take(3)
        val slots = firstThree.map { HomeSlot(SlotKind.Online(it), it.name, it.desc) }.toMutableList()
        catalog.forEach { def ->
            if (firstThree.any { it.id == def.id }) return@forEach
            val kind = if (def.type == SourceType.INDIE) SlotKind.Indie else SlotKind.Online(def)
            slots += HomeSlot(kind, def.name, def.desc)
        }
        return slots
    }

    fun current(): Screen = _stack.value.last()

    fun push(screen: Screen) {
        _stack.update { it + screen }
    }

    fun back(): Boolean {
        val stack = _stack.value
        if (stack.size <= 1) return false
        _stack.value = stack.dropLast(1)
        return true
    }

    private fun songsKey(screen: Screen?): String? = when (screen) {
        is Screen.Songs -> screen.key
        Screen.Recent -> "recent"
        else -> null
    }

    private fun saveSongsSnapshot() {
        val key = songsKey(_stack.value.lastOrNull()) ?: return
        songsSnapshots[key] = _songs.value
    }

    private fun restoreSongsSnapshot(stack: List<Screen>) {
        val key = songsKey(stack.lastOrNull()) ?: return
        songsSnapshots[key]?.let { _songs.value = it }
    }

    fun selectTab(tab: BottomTab) {
        val stack = _stack.value
        val currentTab = screenTab(stack)
        if (currentTab == tab) {
            // 再次点击「唱机」回到首页根节点；其他 Tab 保留当前页面，避免丢失列表/歌单位置。
            if (tab == BottomTab.Player && stack.size > 1) {
                saveSongsSnapshot()
                tabStacks[BottomTab.Player] = listOf(Screen.Home)
                _stack.value = listOf(Screen.Home)
            }
            return
        }
        saveSongsSnapshot()
        tabStacks[currentTab] = stack
        when (tab) {
            BottomTab.Player -> {
                val restored = tabStacks[BottomTab.Player] ?: listOf(Screen.Home)
                _stack.value = restored
                restoreSongsSnapshot(restored)
            }
            BottomTab.Search -> {
                val restored = tabStacks[BottomTab.Search] ?: listOf(Screen.Home, Screen.Search)
                _stack.value = restored
                restoreSongsSnapshot(restored)
            }
            BottomTab.Local -> {
                val restored = tabStacks[BottomTab.Local]
                if (restored != null) {
                    _stack.value = restored
                    restoreSongsSnapshot(restored)
                } else {
                    openLocalTabFresh()
                }
            }
            BottomTab.Recent -> {
                val restored = tabStacks[BottomTab.Recent]
                if (restored != null) {
                    _stack.value = restored
                    restoreSongsSnapshot(restored)
                } else {
                    openRecentTabFresh()
                }
            }
        }
    }

    fun popToHome() {
        selectTab(BottomTab.Player)
    }

    // ---------- 底部固定导航 ----------

    fun openSearchTab() {
        selectTab(BottomTab.Search)
    }

    private fun openLocalTabFresh() {
        val cached = cachedLocal
        if (cached != null) {
            _songs.value = SongsUiState(title = "本地音乐", subtitle = "${cached.size} 首", songs = cached)
            _stack.value = listOf(Screen.Home, Screen.Songs("本地音乐", "${cached.size} 首", SongsSource.LOCAL))
        } else {
            _stack.value = listOf(Screen.Home, Screen.Local)
        }
    }

    fun openLocalTab() {
        selectTab(BottomTab.Local)
    }

    private fun openRecentTabFresh() {
        refreshRecent()
        _songs.value = SongsUiState(
            title = "最近播放",
            subtitle = "${_recent.value.size} 首",
            songs = _recent.value,
        )
        _stack.value = listOf(Screen.Home, Screen.Recent)
    }

    fun openRecentTab() {
        selectTab(BottomTab.Recent)
    }

    // ---------- 首页槽位 ----------

    fun loadHome(force: Boolean = false) {
        refreshRecent()
        _home.update { slots ->
            slots.map {
                if (it.kind is SlotKind.Online) it.copy(loading = true, error = null) else it
            }
        }
        _home.value.forEachIndexed { index, slot ->
            when (val kind = slot.kind) {
                is SlotKind.Online -> viewModelScope.launch {
                    runCatching { SourceLoader.load(kind.def) }
                        .onSuccess { songs ->
                            updateSlot(index, songs.size, songs.firstOrNull()?.coverUrl, null)
                        }
                        .onFailure { e -> updateSlot(index, 0, null, friendly(e)) }
                }
                SlotKind.Indie -> viewModelScope.launch {
                    runCatching { Repository.indie(force) }
                        .onSuccess { list ->
                            _indie.value = IndieUiState(playlists = list)
                            updateSlot(index, list.size, list.firstOrNull()?.coverUrl, null)
                        }
                        .onFailure { e -> updateSlot(index, 0, null, friendly(e)) }
                }
                else -> Unit
            }
        }
    }

    private fun updateSlot(index: Int, count: Int, cover: String?, error: String?) {
        _home.update { slots ->
            slots.mapIndexed { i, slot ->
                if (i == index) {
                    slot.copy(loading = false, count = count, coverUrl = cover, error = error)
                } else {
                    slot
                }
            }
        }
    }

    private fun refreshRecent() {
        _recent.value = recentStore.load()
        _home.update { slots ->
            slots.map {
                if (it.kind is SlotKind.Recent) it.copy(count = _recent.value.size) else it
            }
        }
    }

    fun openSlot(slot: HomeSlot) {
        when (val kind = slot.kind) {
            is SlotKind.Online -> openOnline(kind.def)
            SlotKind.Indie -> {
                push(Screen.Indie)
                if (_indie.value.playlists.isEmpty() && !_indie.value.loading) loadIndie()
            }
            SlotKind.Local -> push(Screen.Local)
            SlotKind.Recent -> {
                refreshRecent()
                _songs.value = SongsUiState(
                    title = "最近播放",
                    subtitle = "${_recent.value.size} 首",
                    songs = _recent.value,
                )
                push(Screen.Songs("最近播放", "${_recent.value.size} 首", SongsSource.RECENT))
            }
        }
    }

    fun openOnline(def: SourceDef) {
        currentDef = def
        val already = (_stack.value.lastOrNull() as? Screen.Songs)?.source == SongsSource.ONLINE
        if (!already) {
            _songs.value = SongsUiState(title = def.name, subtitle = def.desc, loading = true)
            push(Screen.Songs(def.name, def.desc, SongsSource.ONLINE))
        } else {
            _songs.update { it.copy(title = def.name, subtitle = def.desc, loading = true, error = null) }
        }
        viewModelScope.launch {
            runCatching { SourceLoader.load(def) }
                .onSuccess { list ->
                    _songs.update { it.copy(songs = list, loading = false) }
                }
                .onFailure { e ->
                    _songs.update { it.copy(loading = false, error = friendly(e)) }
                }
        }
    }

    private fun promoteSourceToFirst(id: String) {
        slotIds = (listOf(id) + slotIds.filterNot { it == id }).take(3)
        sourceStore.saveSlots(slotIds)
    }

    private fun rebuildHomeAndLoad() {
        val fresh = buildHome().toMutableList()
        _home.value.forEachIndexed { i, old ->
            if (i < fresh.size) fresh[i] = fresh[i].copy(count = old.count, coverUrl = old.coverUrl)
        }
        _home.value = fresh
        loadHome()
    }

    fun importSource(text: String) {
        val def = SourceStore.parseToml(text)
        if (def == null) {
            _messages.tryEmit("TOML 无法识别")
            return
        }
        sourceStore.addCustom(def)
        _customSources.value = sourceStore.custom()
        promoteSourceToFirst(def.id)
        rebuildHomeAndLoad()
        _messages.tryEmit("已导入 ${def.name}")
    }

    fun removeCustom(id: String) {
        sourceStore.removeCustom(id)
        _customSources.value = sourceStore.custom()
        rebuildHomeAndLoad()
    }

    /** 内置歌单源：从收藏列表隐藏（可再添加），自定义源直接删除。 */
    fun removeSource(def: SourceDef) {
        if (def.custom) {
            removeCustom(def.id)
        } else {
            val next = _hiddenBuiltins.value + def.id
            sourceStore.saveHiddenBuiltins(next)
            _hiddenBuiltins.value = next
            rebuildHomeAndLoad()
        }
    }

    fun addBuiltinSource(id: String) {
        val current = _hiddenBuiltins.value
        if (id !in current) return
        val next = current - id
        sourceStore.saveHiddenBuiltins(next)
        _hiddenBuiltins.value = next
        promoteSourceToFirst(id)
        rebuildHomeAndLoad()
        _messages.tryEmit("已收藏到唱机")
    }

    // ---------- 列表 ----------

    fun loadIndie(force: Boolean = false) {
        viewModelScope.launch {
            _indie.value = _indie.value.copy(loading = true, error = null)
            runCatching { Repository.indie(force) }
                .onSuccess { _indie.value = IndieUiState(playlists = it) }
                .onFailure { e -> _indie.value = IndieUiState(error = friendly(e)) }
        }
    }

    fun openIndiePlaylist(playlist: Playlist) {
        _songs.value = SongsUiState(
            title = playlist.title,
            subtitle = playlist.subtitle,
            songs = playlist.songs,
        )
        push(Screen.Songs(playlist.title, playlist.subtitle, SongsSource.INDIE_VOL))
    }

    suspend fun scanLocal(context: Context): List<Song> = withContext(Dispatchers.IO) {
        LocalMusic.scan(context)
    }

    fun localCache(): List<Song>? = cachedLocal

    fun cacheLocal(songs: List<Song>) {
        cachedLocal = songs
    }

    /** 启动时后台扫描一次；手动扫描/刷新时 openIfLocal=true。 */
    fun startLocalScan(context: Context, openIfLocal: Boolean = true) {
        if (_localScanning.value) return
        _localScanning.value = true
        viewModelScope.launch {
            runCatching { scanLocal(context) }
                .onSuccess { songs ->
                    cachedLocal = songs
                    val cur = current()
                    if (openIfLocal || cur is Screen.Local ||
                        (cur is Screen.Songs && cur.source == SongsSource.LOCAL)
                    ) {
                        showLocal(songs)
                    }
                }
                .onFailure { _messages.tryEmit("扫描失败") }
            _localScanning.value = false
        }
    }

    fun showLocal(songs: List<Song>) {
        cachedLocal = songs
        _songs.value = SongsUiState(title = "本地音乐", subtitle = "${songs.size} 首", songs = songs)
        val target = Screen.Songs("本地音乐", "${songs.size} 首", SongsSource.LOCAL)
        _stack.update { stack ->
            val top = stack.lastOrNull()
            if (top is Screen.Local || (top is Screen.Songs && top.source == SongsSource.LOCAL)) {
                stack.dropLast(1) + target
            } else {
                stack + target
            }
        }
    }

    fun deleteRecent(song: Song) {
        recentStore.remove(song)
        refreshRecent()
        _songs.update { st ->
            val list = st.songs.filterNot { s -> s.key == song.key }
            st.copy(songs = list, subtitle = "${list.size} 首")
        }
        _messages.tryEmit("已移除")
    }

    fun refreshCurrent(context: Context) {
        when (val screen = current()) {
            is Screen.Songs -> when (screen.source) {
                SongsSource.ONLINE -> currentDef?.let { openOnline(it) }
                SongsSource.LOCAL -> viewModelScope.launch {
                    val list = runCatching { scanLocal(context) }.getOrDefault(emptyList())
                    cachedLocal = list
                    _songs.update { it.copy(songs = list, subtitle = "${list.size} 首") }
                    _messages.tryEmit("已刷新")
                }
                SongsSource.RECENT -> {
                    refreshRecent()
                    _songs.update { it.copy(songs = _recent.value, subtitle = "${_recent.value.size} 首") }
                    _messages.tryEmit("已刷新")
                }
                SongsSource.INDIE_VOL -> {
                    val title = _songs.value.title
                    _indie.value.playlists.firstOrNull { it.title == title }?.let { p ->
                        _songs.update { it.copy(songs = p.songs) }
                        _messages.tryEmit("已刷新")
                    }
                }
                SongsSource.NETEASE_PLAYLIST -> {
                    val id = _songs.value.neteasePlaylist?.id
                        ?: screen.key.takeIf { it.startsWith("netease:") }
                            ?.removePrefix("netease:")
                            ?.takeIf { it.isNotBlank() }
                    if (id != null) {
                        _songs.update { it.copy(loading = true, error = null) }
                        viewModelScope.launch {
                            runCatching { NeteaseApi.playlistSongs(id) }
                                .onSuccess { list ->
                                    _songs.update { s ->
                                        s.copy(songs = list, loading = false, error = null)
                                    }
                                    _messages.tryEmit("已刷新")
                                }
                                .onFailure { e ->
                                    _songs.update { it.copy(loading = false) }
                                    _messages.tryEmit(friendly(e))
                                }
                        }
                    }
                }
            }
            Screen.Indie -> loadIndie(force = true)
            Screen.Home -> loadHome(force = true)
            Screen.Local -> Unit
            else -> Unit
        }
    }

    // ---------- 搜索 ----------

    private var searchJob: kotlinx.coroutines.Job? = null

    fun search(query: String, mode: SearchMode = _search.value.mode) {
        searchJob?.cancel()
        if (query.isBlank()) {
            _search.value = SearchUiState(mode = mode)
            return
        }
        _search.value = SearchUiState(query = query, mode = mode, loading = true)
        searchJob = viewModelScope.launch {
            var songs: List<Song> = emptyList()
            var playlists: List<Playlist> = emptyList()
            var error: String? = null
            if (mode == SearchMode.SONGS) {
                val result = runCatching { NeteaseApi.searchSongs(query, 50) }
                songs = result.getOrDefault(emptyList())
                error = result.exceptionOrNull()?.let(::friendly)
            } else {
                val result = runCatching { NeteaseApi.searchPlaylists(query, 50) }
                playlists = result.getOrDefault(emptyList())
                error = result.exceptionOrNull()?.let(::friendly)
            }
            _search.value = SearchUiState(
                query = query,
                mode = mode,
                results = songs,
                playlists = playlists,
                error = error,
            )
        }
    }

    /** 打开搜索到的网易云歌单，拉取全部曲目后进入歌曲页。 */
    fun openPlaylist(playlist: Playlist) {
        _songs.value = SongsUiState(
            title = playlist.title,
            subtitle = playlist.subtitle,
            loading = true,
            neteasePlaylist = playlist,
        )
        push(Screen.Songs(playlist.title, playlist.subtitle, SongsSource.NETEASE_PLAYLIST, key = "netease:${playlist.id}"))
        viewModelScope.launch {
            runCatching { NeteaseApi.playlistSongs(playlist.id) }
                .onSuccess { _songs.update { s -> s.copy(songs = it, loading = false) } }
                .onFailure { e -> _songs.update { s -> s.copy(loading = false, error = friendly(e)) } }
        }
    }

    // ---------- 打开链接 / 本地文件 / M3U ----------

    fun openLink(text: String) {
        val raw = text.trim()
        if (raw.isEmpty()) return
        val id = Regex("[?&]id=(\\d+)").find(raw)?.groupValues?.get(1)
            ?: Regex("/song/(\\d+)").find(raw)?.groupValues?.get(1)
            ?: Regex("/playlist/(\\d+)").find(raw)?.groupValues?.get(1)
            ?: raw.takeIf { it.matches(Regex("\\d+")) }
        if (id == null) {
            _messages.tryEmit("无法识别链接")
            return
        }
        val playlist = raw.contains("playlist") || raw.contains("歌单")
        viewModelScope.launch {
            if (playlist) {
                val placeholder = Playlist(id = id, title = "网易歌单", subtitle = id)
                _songs.value = SongsUiState(
                    title = placeholder.title,
                    subtitle = placeholder.subtitle,
                    loading = true,
                    neteasePlaylist = placeholder,
                )
                push(Screen.Songs(placeholder.title, placeholder.subtitle, SongsSource.NETEASE_PLAYLIST, key = "netease:$id"))
                val info = runCatching { NeteaseApi.playlistInfo(id) }.getOrNull()
                val resolved = info ?: placeholder
                if (info != null && current() is Screen.Songs) {
                    _songs.update { it.copy(title = info.title, subtitle = info.subtitle.ifBlank { info.id }, neteasePlaylist = info) }
                }
                runCatching { NeteaseApi.playlistSongs(id) }
                    .onSuccess { list ->
                        _songs.update { s ->
                            s.copy(
                                songs = list,
                                loading = false,
                                subtitle = info?.subtitle?.ifBlank { null } ?: "${list.size} 首",
                                neteasePlaylist = resolved.copy(subtitle = info?.subtitle?.ifBlank { null } ?: "${list.size} 首"),
                            )
                        }
                    }
                    .onFailure { e -> _songs.update { s -> s.copy(loading = false, error = friendly(e)) } }
            } else {
                val list = runCatching { NeteaseApi.songDetail(listOf(id)) }.getOrDefault(emptyList())
                if (list.isEmpty()) {
                    _messages.tryEmit("未找到歌曲")
                } else {
                    play(list, 0)
                    _messages.tryEmit("已打开")
                }
            }
        }
    }

    /** 将当前打开的网易云歌单加入「歌单源」，首页会作为一个在线歌单源展示。 */
    fun addPlaylistSource(playlist: Playlist? = _songs.value.neteasePlaylist) {
        val p = playlist ?: return
        if (p.id.isBlank()) return
        val existing = SourceCatalog.all(_customSources.value).firstOrNull {
            it.type == SourceType.NETEASE_PLAYLIST && it.playlistId == p.id
        }
        if (existing != null) {
            _messages.tryEmit("已在歌单源")
            return
        }
        val creator = p.subtitle.substringAfter(" · ", "").trim()
        val def = SourceDef(
            id = "netease-playlist-${p.id}",
            name = p.title.ifBlank { "网易歌单" },
            desc = if (creator.isNotBlank()) "网易云歌单 · $creator" else "网易云歌单",
            type = SourceType.NETEASE_PLAYLIST,
            playlistId = p.id,
            custom = true,
        )
        sourceStore.addCustom(def)
        _customSources.value = sourceStore.custom()
        promoteSourceToFirst(def.id)
        rebuildHomeAndLoad()
        _messages.tryEmit("已收藏到唱机")
    }

    /** 直接播放一条可访问的音频地址（M3U / 打开链接里的 http 条目）。 */
    fun playRemote(url: String) {
        val name = url.substringAfterLast('/').substringBefore('?').substringBeforeLast('.')
        val song = Song(
            id = url,
            title = name.ifBlank { "网络音频" },
            source = Source.CUSTOM,
            playUrl = url,
        )
        _songs.value = SongsUiState(title = "网络音频", subtitle = "1 首", songs = listOf(song))
        push(Screen.Songs("网络音频", "1 首", SongsSource.ONLINE))
        play(listOf(song), 0)
    }

    fun openLocalUri(context: Context, uri: Uri) {
        val name = displayName(context, uri) ?: "本地音频"
        val title = name.substringBeforeLast('.')
        val song = Song(
            id = uri.toString(),
            title = title.ifBlank { name },
            source = Source.LOCAL,
            localUri = uri.toString(),
        )
        _songs.value = SongsUiState(title = "本地文件", subtitle = "1 首", songs = listOf(song))
        push(Screen.Songs("本地文件", "1 首", SongsSource.LOCAL))
        play(listOf(song), 0)
    }

    fun openM3u(context: Context, uri: Uri) {
        viewModelScope.launch {
            val text = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }
            }.getOrNull() ?: run {
                _messages.tryEmit("读取歌单失败")
                return@launch
            }
            val entries = text.lineSequence()
                .map(String::trim)
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .toList()
            val songs = entries.mapIndexedNotNull { i, entry ->
                when {
                    entry.startsWith("http") -> Song(
                        id = "m3u-$i",
                        title = entry.substringAfterLast('/')
                            .substringBeforeLast('.')
                            .ifBlank { "网络音频" },
                        source = Source.CUSTOM,
                        playUrl = entry,
                    )
                    entry.startsWith("file://") || entry.startsWith("/") -> null
                    else -> null
                }
            }
            if (songs.isEmpty()) {
                _messages.tryEmit("没有可播条目")
                return@launch
            }
            _songs.value = SongsUiState(title = "M3U", subtitle = "${songs.size} 首", songs = songs)
            push(Screen.Songs("M3U", "${songs.size} 首", SongsSource.ONLINE))
            play(songs, 0)
            _messages.tryEmit("已打开 ${songs.size} 首")
        }
    }

    private fun displayName(context: Context, uri: Uri): String? =
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }.getOrNull()

    // ---------- 标签补全 ----------

    /** 补全一首或一批本地歌曲：匹配网易元数据后生成带标签/封面/歌词的副本。 */
    fun tagSongs(context: Context, list: List<Song>) {
        if (_tagging.value != null) {
            _messages.tryEmit("正在补全中")
            return
        }
        val pending = list.filter { Tagger.needsTag(it) }
        if (pending.isEmpty()) {
            _messages.tryEmit("标签已完整")
            return
        }
        viewModelScope.launch {
            var ok = 0
            var fail = 0
            _tagging.value = TagProgress(0, pending.size, "")
            pending.forEachIndexed { i, song ->
                _tagging.value = TagProgress(i, pending.size, song.title)
                runCatching { Tagger.complete(context, song) }
                    .onSuccess { ok++ }
                    .onFailure { fail++ }
            }
            _tagging.value = null
            _messages.tryEmit("补全完成：成功 $ok 失败 $fail")
            if ((current() as? Screen.Songs)?.source == SongsSource.LOCAL) {
                val list = runCatching { scanLocal(context) }.getOrNull() ?: return@launch
                cachedLocal = list
                _songs.update { it.copy(songs = list, subtitle = "${list.size} 首") }
            }
        }
    }

    // ---------- 播放 ----------

    fun play(list: List<Song>, index: Int) {
        PlaybackManager.play(list, index)
        refreshRecentSoon()
    }

    fun playSingle(song: Song, list: List<Song> = listOf(song)) {
        val index = list.indexOfFirst { it.key == song.key }.coerceAtLeast(0)
        play(list, index)
    }

    private fun refreshRecentSoon() {
        viewModelScope.launch {
            delay(1500)
            PlaybackManager.state.value.song?.let { recentStore.push(it) }
            refreshRecent()
        }
    }

    fun openPlayer() {
        _playerOpen.value = true
    }

    fun closePlayer() {
        _playerOpen.value = false
    }

    private var lyricsJob: kotlinx.coroutines.Job? = null
    private var translationJob: kotlinx.coroutines.Job? = null

    /** 打开全页歌词；重复点击同一页时仅刷新，不再叠栈。 */
    /** 点击播放条：当前在歌词页就收起，否则打开全页歌词。 */
    fun toggleLyrics() {
        if (current() is Screen.Lyrics) back() else openLyrics()
    }

    fun openLyrics() {
        val song = PlaybackManager.state.value.song ?: return
        _playerOpen.value = false
        if (_stack.value.lastOrNull() !is Screen.Lyrics) push(Screen.Lyrics)
        loadLyrics(song)
    }

    private fun loadLyrics(song: Song) {
        translationJob?.cancel()
        _lyrics.value = null
        _lyricsLoading.value = true
        lyricsJob?.cancel()
        lyricsJob = viewModelScope.launch {
            _lyrics.value = runCatching { Repository.lyric(song, getApplication()) }.getOrNull()
            _lyricsLoading.value = false
        }
    }

    /** 为当前歌词查找并合并翻译歌词（本地/其他来源通过网易搜索补查）。 */
    fun requestTranslation() {
        val current = _lyrics.value ?: return
        if (current.hasTranslation) return
        val song = PlaybackManager.state.value.song ?: return
        translationJob?.cancel()
        translationJob = viewModelScope.launch {
            val base = _lyrics.value ?: return@launch
            if (base.hasTranslation) return@launch
            val found = runCatching {
                val target = if (song.source == Source.NETEASE) {
                    song
                } else {
                    val query = listOf(song.title, song.artists.substringBefore('/').trim())
                        .filter { it.isNotBlank() }
                        .joinToString(" ")
                    val list = NeteaseApi.searchSongs(query, 5)
                    list.firstOrNull { it.title.trim().equals(song.title.trim(), ignoreCase = true) }
                        ?: list.firstOrNull()
                }
                target?.let { NeteaseApi.lyric(it.id) }
            }.getOrNull()
            val translated = found?.lines?.filter { it.translation.isNotBlank() }.orEmpty()
            if (translated.isEmpty()) {
                _messages.tryEmit("暂无翻译")
                return@launch
            }
            val latest = _lyrics.value ?: return@launch
            val byText = translated.associate { it.text.trim() to it.translation }
            val byTime = translated.associateBy({ it.atMs }, { it.translation })
            val merged = latest.lines.map { line ->
                val translation = byText[line.text.trim()]
                    ?: byTime[line.atMs]
                    ?: translated.minByOrNull { abs(it.atMs - line.atMs) }
                        ?.takeIf { abs(it.atMs - line.atMs) <= 200 }
                        ?.translation
                    ?: ""
                line.copy(translation = translation)
            }
            if (merged.any { it.translation.isNotBlank() }) {
                _lyrics.value = latest.copy(lines = merged)
            } else {
                _messages.tryEmit("暂无翻译")
            }
        }
    }

    fun closeLyrics() {
        if (_stack.value.lastOrNull() is Screen.Lyrics) back()
    }

    fun downloadSong(context: Context) {
        val song = PlaybackManager.state.value.song ?: return
        if (_download.value != null) {
            _messages.tryEmit("已有下载")
            return
        }
        viewModelScope.launch {
            _download.value = song.title to 0f
            try {
                val resolved = Repository.resolve(song) ?: error("无法解析地址")
                val path = Downloader.download(context, resolved) { p ->
                    _download.update { song.title to p }
                }
                _messages.tryEmit("已保存 $path")
            } catch (e: Exception) {
                _messages.tryEmit(friendly(e))
            } finally {
                _download.value = null
            }
        }
    }

    fun toast(text: String) {
        _messages.tryEmit(text)
    }

    private fun friendly(error: Throwable): String =
        error.message?.take(80)?.ifBlank { null } ?: "网络错误"
}
