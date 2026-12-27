package dev.musyc.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import dev.musyc.app.data.SourceCatalog
import dev.musyc.app.play.PlaybackManager
import dev.musyc.app.ui.theme.Amber
import dev.musyc.app.ui.theme.Ink
import dev.musyc.app.ui.theme.Muted
import dev.musyc.app.ui.theme.Paper
import dev.musyc.app.ui.theme.ScreenBottom
import dev.musyc.app.ui.theme.ScreenTop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class RootTab { Home, Search, Indie, Local }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusycRoot(vm: AppViewModel) {
    val stack by vm.stack.collectAsState()
    val home by vm.home.collectAsState()
    val songs by vm.songs.collectAsState()
    val search by vm.search.collectAsState()
    val indie by vm.indie.collectAsState()
    val player by PlaybackManager.state.collectAsState()
    val lyrics by vm.lyrics.collectAsState()
    val lyricsLoading by vm.lyricsLoading.collectAsState()
    val download by vm.download.collectAsState()
    val tagging by vm.tagging.collectAsState()
    val pickerSlot by vm.pickerSlot.collectAsState()
    val customSources by vm.customSources.collectAsState()

    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var scanning by remember { mutableStateOf(false) }
    var sleepOpen by remember { mutableStateOf(false) }
    var queueOpen by remember { mutableStateOf(false) }
    var linkOpen by remember { mutableStateOf(false) }
    var linkText by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        vm.messages.collect { snackbar.showSnackbar(it) }
    }
    LaunchedEffect(player.message) {
        player.message?.let {
            snackbar.showSnackbar(it)
            PlaybackManager.consumeMessage()
        }
    }

    val current = stack.lastOrNull() ?: Screen.Home
    val selectedTab = when (val screen = current) {
        Screen.Home -> RootTab.Home
        Screen.Search -> RootTab.Search
        Screen.Indie -> RootTab.Indie
        Screen.Local -> RootTab.Local
        is Screen.Songs -> if (screen.source == SongsSource.LOCAL) RootTab.Local else RootTab.Home
        else -> null
    }

    val permission = if (Build.VERSION.SDK_INT >= 33) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    fun hasAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun startScan() {
        if (scanning) return
        scanning = true
        scope.launch {
            runCatching { vm.scanLocal(context) }
                .onSuccess { vm.showLocal(it) }
                .onFailure { vm.toast("扫描失败") }
            scanning = false
        }
    }

    val requestPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) startScan() else vm.toast("需要音频权限")
    }

    fun requestLocalScan() {
        if (hasAudioPermission()) startScan() else requestPermission.launch(permission)
    }

    fun selectTab(tab: RootTab) {
        when (tab) {
            RootTab.Home -> vm.popToHome()
            RootTab.Search -> if (current !is Screen.Search) {
                vm.popToHome()
                vm.push(Screen.Search)
            }
            RootTab.Indie -> if (current !is Screen.Indie) {
                vm.popToHome()
                vm.push(Screen.Indie)
            }
            RootTab.Local -> when {
                current is Screen.Local -> Unit
                current is Screen.Songs && current.source == SongsSource.LOCAL -> startScan()
                else -> {
                    vm.popToHome()
                    vm.push(Screen.Local)
                }
            }
        }
    }

    LaunchedEffect(current) {
        if (current is Screen.Local && !scanning) requestLocalScan()
    }

    val importToml = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                }
                if (text == null) vm.toast("读取失败") else vm.importSource(text)
            }
        }
    }
    val openAudio = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            vm.openLocalUri(context, it)
        }
    }
    val openM3u = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let { vm.openM3u(context, it) } }

    BackHandler(enabled = stack.size > 1) {
        vm.back()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(ScreenTop, Ink, ScreenBottom),
                ),
            ),
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            // 顶部安全区由各页 RetroTopBar 处理；底部由 MiniPlayer / RetroNavBar 处理。
            contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom),
            snackbarHost = {
                SnackbarHost(snackbar) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = Color(0xFF191A1B),
                        contentColor = Paper,
                        actionColor = Amber,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            },
            bottomBar = {
                if (current !is Screen.Lyrics) {
                    Column(Modifier.fillMaxWidth()) {
                        if (current !is Screen.Home && player.song != null) {
                            MiniPlayer(
                                state = player,
                                onOpen = vm::openLyrics,
                                onPrevious = { PlaybackManager.previous() },
                                onMode = { PlaybackManager.cycleMode() },
                                onToggle = { PlaybackManager.toggle() },
                                onNext = { PlaybackManager.next() },
                                onQueue = { queueOpen = true },
                                onDownload = { vm.downloadSong(context) },
                                onSleep = { sleepOpen = true },
                                onSeek = { ms -> PlaybackManager.seekTo(ms) },
                            )
                        }
                        RetroNavBar(
                            selected = selectedTab,
                            onSelect = ::selectTab,
                        )
                    }
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (val screen = current) {
                    Screen.Home -> HomeScreen(
                        slots = home,
                        playback = player,
                        onRefresh = { vm.loadHome(force = true) },
                        onSearch = { vm.push(Screen.Search) },
                        onOpenLink = { linkOpen = true },
                        onSwap = vm::openPicker,
                        onOpen = vm::openSlot,
                        onOpenLyrics = vm::openLyrics,
                        onPrevious = { PlaybackManager.previous() },
                        onMode = { PlaybackManager.cycleMode() },
                        onToggle = { PlaybackManager.toggle() },
                        onNext = { PlaybackManager.next() },
                        onQueue = { queueOpen = true },
                        onDownload = { vm.downloadSong(context) },
                        onSleep = { sleepOpen = true },
                        onSeek = { ms -> PlaybackManager.seekTo(ms) },
                    )
                    Screen.Search -> SearchScreen(
                        state = search,
                        playingKey = player.song?.key,
                        onBack = { vm.back() },
                        onQuery = vm::search,
                        onPlay = { index -> vm.play(search.results, index) },
                        onOpenPlaylist = { index -> search.playlists.getOrNull(index)?.let(vm::openPlaylist) },
                    )
                    Screen.Indie -> IndieScreen(
                        state = indie,
                        onBack = { vm.back() },
                        onOpen = { index -> indie.playlists.getOrNull(index)?.let(vm::openIndiePlaylist) },
                        onRefresh = { vm.loadIndie(force = true) },
                    )
                    Screen.Local -> LocalScreen(
                        scanning = scanning,
                        onBack = { vm.back() },
                        onScan = { requestLocalScan() },
                        onOpenFile = { openAudio.launch(arrayOf("audio/*")) },
                        onOpenM3u = { openM3u.launch(arrayOf("*/*")) },
                    )
                    is Screen.Songs -> {
                        val local = screen.source == SongsSource.LOCAL
                        val recent = screen.source == SongsSource.RECENT
                        SongsScreen(
                            state = songs,
                            playingKey = player.song?.key,
                            canTag = local,
                            tagging = if (local) tagging else null,
                            onBack = { vm.back() },
                            onPlay = { index -> vm.play(songs.songs, index) },
                            onRefresh = { vm.refreshCurrent(context) },
                            onTagAll = { vm.tagSongs(context, songs.songs) },
                            onTagOne = if (local) { song -> vm.tagSongs(context, listOf(song)) } else null,
                            onDelete = if (recent) vm::deleteRecent else null,
                        )
                    }
                    Screen.Lyrics -> LyricsScreen(
                        lyric = lyrics,
                        loading = lyricsLoading,
                        positionMs = player.positionMs,
                        title = player.song?.title.orEmpty(),
                        artist = player.song?.artists.orEmpty(),
                        playback = player,
                        onBack = { vm.back() },
                        onPrevious = { PlaybackManager.previous() },
                        onToggle = { PlaybackManager.toggle() },
                        onNext = { PlaybackManager.next() },
                        onSeek = { ms -> PlaybackManager.seekTo(ms) },
                    )
                    Screen.Recent -> SongsScreen(
                        state = songs,
                        playingKey = player.song?.key,
                        onBack = { vm.back() },
                        onPlay = { index -> vm.play(songs.songs, index) },
                        onRefresh = { vm.refreshCurrent(context) },
                        onDelete = vm::deleteRecent,
                    )
                }
            }
        }
    }

    if (queueOpen) {
        QueueSheet(
            queue = player.queue,
            index = player.index,
            onDismiss = { queueOpen = false },
            onPick = { index ->
                PlaybackManager.play(player.queue, index)
                queueOpen = false
            },
        )
    }
    if (sleepOpen) {
        SleepDialog(
            sleepLeftMs = player.sleepLeftMs,
            onDismiss = { sleepOpen = false },
            onPick = { minutes ->
                PlaybackManager.setSleep(minutes)
                sleepOpen = false
            },
        )
    }
    if (linkOpen) {
        AlertDialog(
            onDismissRequest = { linkOpen = false },
            containerColor = Color(0xFF141516),
            shape = RoundedCornerShape(14.dp),
            title = {
                Column {
                    Eyebrow(text = "OPEN LINK", color = Amber, size = 9)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "打开链接 / ID",
                        color = Paper,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text(
                        text = "支持歌曲 ID、歌单 ID、网易云链接或 http 音频地址",
                        color = Muted,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                    )
                    OutlinedTextField(
                        value = linkText,
                        onValueChange = { linkText = it },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFF0E0F10),
                            unfocusedContainerColor = Color(0xFF0E0F10),
                            focusedBorderColor = Amber,
                            unfocusedBorderColor = Color(0xFF454641),
                            cursorColor = Amber,
                            focusedTextColor = Paper,
                            unfocusedTextColor = Paper,
                        ),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val text = linkText.trim()
                        linkOpen = false
                        if (text.startsWith("http") && !text.contains("music.163.com")) {
                            scope.launch { vm.playRemote(text) }
                        } else if (text.isNotEmpty()) {
                            vm.openLink(text)
                        }
                        linkText = ""
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text("打开", color = Amber, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { linkOpen = false },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text("取消", color = Muted, fontSize = 12.sp)
                }
            },
        )
    }
    pickerSlot?.let { index ->
        SourcePickerDialog(
            sources = SourceCatalog.all(customSources).filter { it.type != dev.musyc.app.data.SourceType.INDIE },
            currentId = home.getOrNull(index)?.def?.id,
            onPick = { def -> vm.bindSlot(index, def) },
            onImport = {
                vm.closePicker()
                importToml.launch(arrayOf("text/*", "application/octet-stream", "*/*"))
            },
            onRemove = { def -> vm.removeCustom(def.id) },
            onDismiss = vm::closePicker,
        )
    }
}

@Composable
private fun RetroNavBar(
    selected: RootTab?,
    onSelect: (RootTab) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 10.dp, end = 10.dp, top = 2.dp, bottom = 6.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .metalPanel(9.dp)
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RootTab.entries.forEach { tab ->
                val active = tab == selected
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .padding(horizontal = 2.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (active) Color(0xFF34271E) else Color.Transparent)
                        .border(
                            1.dp,
                            if (active) Amber.copy(alpha = 0.30f) else Color.Transparent,
                            RoundedCornerShape(6.dp),
                        )
                        .clickable { onSelect(tab) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = tabIcon(tab),
                        contentDescription = tabLabel(tab),
                        tint = if (active) Amber else Muted,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = tabLabel(tab),
                        color = if (active) Amber else Muted,
                        fontSize = 10.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

private fun tabLabel(tab: RootTab): String = when (tab) {
    RootTab.Home -> "首页"
    RootTab.Search -> "搜索"
    RootTab.Indie -> "雀乐"
    RootTab.Local -> "本地"
}

private fun tabIcon(tab: RootTab): ImageVector = when (tab) {
    RootTab.Home -> Icons.Default.Home
    RootTab.Search -> Icons.Default.Search
    RootTab.Indie -> Icons.Default.Radio
    RootTab.Local -> Icons.Default.Storage
}
