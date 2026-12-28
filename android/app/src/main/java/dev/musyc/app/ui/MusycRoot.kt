package dev.musyc.app.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import dev.musyc.app.data.SourceCatalog
import dev.musyc.app.data.UpdateChecker
import dev.musyc.app.play.PlaybackManager
import dev.musyc.app.ui.theme.Amber
import dev.musyc.app.ui.theme.Ink
import dev.musyc.app.ui.theme.Muted
import dev.musyc.app.ui.theme.Paper
import dev.musyc.app.ui.theme.ScreenBottom
import dev.musyc.app.ui.theme.ScreenTop
import dev.musyc.app.ui.theme.PixelFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    val customSources by vm.customSources.collectAsState()
    val update by vm.update.collectAsState()
    val scanning by vm.localScanning.collectAsState()

    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var sleepOpen by remember { mutableStateOf(false) }
    var queueOpen by remember { mutableStateOf(false) }
    var linkOpen by remember { mutableStateOf(false) }
    var sourceManageOpen by remember { mutableStateOf(false) }
    var linkText by remember { mutableStateOf("") }
    val privacyPrefs = remember { context.getSharedPreferences("musyc_privacy", Context.MODE_PRIVATE) }
    var privacyAccepted by remember { mutableStateOf(privacyPrefs.getBoolean("accepted", false)) }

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

    val permission = if (Build.VERSION.SDK_INT >= 33) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    fun hasAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    val requestPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            val cur = vm.current()
            val open = cur is Screen.Local || (cur is Screen.Songs && cur.source == SongsSource.LOCAL)
            vm.startLocalScan(context, openIfLocal = open)
        } else {
            vm.toast("需要音频权限")
        }
    }

    fun requestLocalScan() {
        if (hasAudioPermission()) {
            vm.startLocalScan(context, openIfLocal = true)
        } else {
            requestPermission.launch(permission)
        }
    }

    // 本地库只在应用启动时后台扫描一次；底部栏「本地」直接使用缓存结果。
    LaunchedEffect(Unit) {
        if (hasAudioPermission() && vm.localCache() == null && !vm.localScanning.value) {
            vm.startLocalScan(context, openIfLocal = false)
        }
    }
    var askedAudio by remember { mutableStateOf(false) }
    LaunchedEffect(current) {
        if (current is Screen.Local && vm.localCache() == null && !vm.localScanning.value && !askedAudio) {
            askedAudio = true
            requestLocalScan()
        }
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

    val deck: @Composable () -> Unit = {
        PlayerPanel(
            state = player,
            onOpenLyrics = vm::toggleLyrics,
            onPrevious = { PlaybackManager.previous() },
            onMode = { PlaybackManager.cycleMode() },
            onToggle = { PlaybackManager.toggle() },
            onNext = { PlaybackManager.next() },
            onQueue = { queueOpen = true },
            onDownload = { vm.downloadSong(context) },
            onSleep = { sleepOpen = true },
            onSeek = { ms -> PlaybackManager.seekTo(ms) },
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }

    BackHandler(enabled = stack.size > 1) {
        vm.back()
    }

    val selectedTab = remember(stack) {
        stack.asReversed().firstNotNullOfOrNull { screen ->
            when (screen) {
                Screen.Home -> BottomTab.Player
                Screen.Search -> BottomTab.Search
                Screen.Local -> BottomTab.Local
                Screen.Recent -> BottomTab.Recent
                is Screen.Songs -> when (screen.source) {
                    SongsSource.LOCAL -> BottomTab.Local
                    SongsSource.RECENT -> BottomTab.Recent
                    else -> null
                }
                else -> null
            }
        } ?: BottomTab.Player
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
            // 所有页面固定显示底部导航栏；顶部安全区由各页 RetroTopBar / 首页品牌栏处理。
            contentWindowInsets = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom),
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
                MusycBottomBar(
                    selected = selectedTab,
                    onSelect = { tab ->
                        when (tab) {
                            BottomTab.Player -> vm.popToHome()
                            BottomTab.Search -> vm.openSearchTab()
                            BottomTab.Local -> vm.openLocalTab()
                            BottomTab.Recent -> vm.openRecentTab()
                        }
                    },
                )
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (val screen = current) {
                    Screen.Home -> HomeScreen(
                        slots = home,
                        onRefresh = { vm.loadHome(force = true) },
                        onOpenLink = { linkOpen = true },
                        onOpen = vm::openSlot,
                        deck = deck,
                    )
                    Screen.Search -> SearchScreen(
                        state = search,
                        playingKey = player.song?.key,
                        onBack = { vm.back() },
                        onSearch = vm::search,
                        onPlay = { index -> vm.play(search.results, index) },
                        onOpenPlaylist = { index -> search.playlists.getOrNull(index)?.let(vm::openPlaylist) },
                        deck = deck,
                    )
                    Screen.Indie -> IndieScreen(
                        state = indie,
                        onBack = { vm.back() },
                        onOpen = { index -> indie.playlists.getOrNull(index)?.let(vm::openIndiePlaylist) },
                        onRefresh = { vm.loadIndie(force = true) },
                        deck = deck,
                    )
                    Screen.Local -> LocalScreen(
                        scanning = scanning,
                        onBack = { vm.back() },
                        onScan = { requestLocalScan() },
                        onOpenFile = { openAudio.launch(arrayOf("audio/*")) },
                        onOpenM3u = { openM3u.launch(arrayOf("*/*")) },
                        deck = deck,
                    )
                    is Screen.Songs -> {
                        val local = screen.source == SongsSource.LOCAL
                        val recent = screen.source == SongsSource.RECENT
                        SongsScreen(
                            state = songs,
                            playingKey = player.song?.key,
                            canTag = local,
                            tagging = if (local) tagging else null,
                            onAddToSource = if (screen.source == SongsSource.NETEASE_PLAYLIST) {
                                { vm.addPlaylistSource() }
                            } else {
                                null
                            },
                            onBack = { vm.back() },
                            onPlay = { index -> vm.play(songs.songs, index) },
                            onRefresh = { vm.refreshCurrent(context) },
                            onTagAll = { vm.tagSongs(context, songs.songs) },
                            onTagOne = if (local) { song -> vm.tagSongs(context, listOf(song)) } else null,
                            onDelete = if (recent) vm::deleteRecent else null,
                            deck = deck,
                        )
                    }
                    Screen.Lyrics -> LyricsScreen(
                        lyric = lyrics,
                        loading = lyricsLoading,
                        positionMs = player.positionMs,
                        title = player.song?.title.orEmpty(),
                        artist = player.song?.artists.orEmpty(),
                        onBack = { vm.back() },
                        onRequestTranslation = vm::requestTranslation,
                        deck = deck,
                    )
                    Screen.Recent -> SongsScreen(
                        state = songs,
                        playingKey = player.song?.key,
                        onBack = { vm.back() },
                        onPlay = { index -> vm.play(songs.songs, index) },
                        onRefresh = { vm.refreshCurrent(context) },
                        onDelete = vm::deleteRecent,
                        deck = deck,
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
                        fontFamily = PixelFontFamily,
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = {
                            linkOpen = false
                            sourceManageOpen = true
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text("歌单源", color = Amber, fontSize = 12.sp)
                    }
                    TextButton(
                        onClick = { linkOpen = false },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text("取消", color = Muted, fontSize = 12.sp)
                    }
                }
            },
        )
    }
    if (sourceManageOpen) {
        val addedIds = home.mapNotNull { slot ->
            when (val kind = slot.kind) {
                is SlotKind.Online -> kind.def.id
                SlotKind.Indie -> "indie"
                else -> null
            }
        }.toSet()
        SourceManageDialog(
            sources = SourceCatalog.all(customSources),
            addedIds = addedIds,
            onAdd = { def -> vm.addBuiltinSource(def.id) },
            onRemove = { def -> vm.removeSource(def) },
            onImport = {
                sourceManageOpen = false
                importToml.launch(arrayOf("text/*", "application/octet-stream", "*/*"))
            },
            onDismiss = { sourceManageOpen = false },
        )
    }
    update?.let { info ->
        UpdateDialog(
            update = info,
            currentVersion = remember { UpdateChecker.currentVersion(context) },
            onDownload = {
                val url = info.apkUrl ?: info.releaseUrl
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse(url))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    )
                }.onFailure { vm.toast("无法打开浏览器") }
                vm.dismissUpdate()
            },
            onDismiss = vm::dismissUpdate,
        )
    }
    if (!privacyAccepted) {
        PrivacyDialog(
            onAgree = {
                privacyPrefs.edit().putBoolean("accepted", true).apply()
                privacyAccepted = true
            },
            onDecline = { (context as? Activity)?.finishAffinity() },
        )
    }
}
