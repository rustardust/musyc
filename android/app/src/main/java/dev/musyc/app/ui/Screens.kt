package dev.musyc.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.musyc.app.data.Playlist
import dev.musyc.app.data.Song
import dev.musyc.app.ui.theme.Amber
import dev.musyc.app.ui.theme.Ink
import dev.musyc.app.ui.theme.Muted
import dev.musyc.app.ui.theme.Paper
import dev.musyc.app.ui.theme.PixelFontFamily

@Composable
fun SongsScreen(
    state: SongsUiState,
    playingKey: String?,
    canTag: Boolean = false,
    tagging: TagProgress? = null,
    onAddToSource: (() -> Unit)? = null,
    onBack: () -> Unit,
    onPlay: (Int) -> Unit,
    onRefresh: () -> Unit = {},
    onTagAll: () -> Unit = {},
    onTagOne: ((Song) -> Unit)? = null,
    onDelete: ((Song) -> Unit)? = null,
    deck: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        RetroTopBar(
            title = state.title,
            eyebrow = state.subtitle.ifBlank { "COLLECTION" },
            titleFontFamily = PixelFontFamily,
            eyebrowFontFamily = PixelFontFamily,
            onBack = onBack,
            actions = {
                if (canTag) {
                    TextButton(
                        onClick = onTagAll,
                        enabled = tagging == null,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "补全",
                            color = if (tagging == null) Paper else Muted.copy(alpha = 0.5f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                TextButton(
                    onClick = onRefresh,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "刷新",
                        color = Paper,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (onAddToSource != null) {
                    IconButton(
                        onClick = onAddToSource,
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "添加到歌单源",
                            tint = Amber,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            },
        )
        deck()
        if (tagging != null) {
            LinearProgressIndicator(
                progress = {
                    if (tagging.total > 0) tagging.done.toFloat() / tagging.total else 0f
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(2.dp),
                color = Amber,
                trackColor = Color(0xFF2B2C2A),
            )
            Text(
                text = "补全中 ${tagging.done}/${tagging.total} · ${tagging.current}",
                color = Muted,
                fontFamily = PixelFontFamily,
                fontSize = 10.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        when {
            state.loading && state.songs.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                RetroLoading(text = "LOADING LIBRARY")
            }
            state.error != null && state.songs.isEmpty() -> Box(
                Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                RetroEmptyState(
                    title = "加载失败",
                    message = state.error,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            state.songs.isEmpty() -> Box(
                Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                RetroEmptyState(
                    title = if (canTag) "Music/musyc 里还没有歌曲" else "这里还没有歌曲",
                    message = if (canTag) {
                        "把音频放进手机 Music/musyc 文件夹，或下载歌曲后回到这里刷新。"
                    } else {
                        "换个来源，或点右上角刷新试试"
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp),
            ) {
                itemsIndexed(state.songs) { index, song ->
                    SongRow(song, index, playing = song.key == playingKey, onClick = { onPlay(index) }) {
                        if (onTagOne != null) {
                            IconButton(
                                onClick = { onTagOne(song) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoFixHigh,
                                    contentDescription = "补全标签",
                                    tint = Muted,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        if (onDelete != null) {
                            IconButton(
                                onClick = { onDelete(song) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "移除",
                                    tint = Muted,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SearchScreen(
    state: SearchUiState,
    playingKey: String?,
    onBack: () -> Unit,
    onSearch: (String, SearchMode) -> Unit,
    onPlay: (Int) -> Unit,
    onOpenPlaylist: (Int) -> Unit,
    deck: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var text by remember { mutableStateOf(state.query) }
    var menuOpen by remember { mutableStateOf(false) }
    val mode = state.mode
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val submitSearch = {
        keyboard?.hide()
        focusManager.clearFocus()
        onSearch(text.trim(), mode)
    }
    Column(modifier.fillMaxSize()) {
        RetroTopBar(
            title = "搜索",
            eyebrow = "NETEASE MUSIC",
            onBack = onBack,
        )
        deck()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                Row(
                    modifier = Modifier
                        .height(54.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF151617))
                        .border(1.dp, Color(0xFF454641), RoundedCornerShape(12.dp))
                        .clickable { menuOpen = true }
                        .padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = mode.label,
                        color = Paper,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = "搜索类型",
                        tint = Amber,
                        modifier = Modifier.size(19.dp),
                    )
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    modifier = Modifier
                        .background(Color(0xFF151617), RoundedCornerShape(9.dp))
                        .border(1.dp, Color(0xFF3B3C39), RoundedCornerShape(9.dp)),
                    containerColor = Color(0xFF151617),
                    shape = RoundedCornerShape(9.dp),
                ) {
                    SearchMode.entries.forEach { item ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = item.label,
                                    color = if (item == mode) Amber else Paper,
                                    fontSize = 13.sp,
                                    fontWeight = if (item == mode) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            },
                            onClick = {
                                menuOpen = false
                                keyboard?.hide()
                                focusManager.clearFocus()
                                onSearch(text.trim(), item)
                            },
                        )
                    }
                }
            }
            Spacer(Modifier.width(8.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text(
                        text = if (mode == SearchMode.SONGS) "搜索歌曲、歌手" else "搜索歌单",
                        color = Muted,
                        fontSize = 13.sp,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = Muted,
                        modifier = Modifier.size(19.dp),
                    )
                },
                trailingIcon = {
                    IconButton(onClick = submitSearch) {
                        Text(
                            text = "搜索",
                            color = Amber,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color(0xFF151617),
                    unfocusedContainerColor = Color(0xFF151617),
                    focusedBorderColor = Amber,
                    unfocusedBorderColor = Color(0xFF454641),
                    cursorColor = Amber,
                    focusedTextColor = Paper,
                    unfocusedTextColor = Paper,
                    focusedPlaceholderColor = Muted,
                    unfocusedPlaceholderColor = Muted,
                    focusedLeadingIconColor = Muted,
                    unfocusedLeadingIconColor = Muted,
                    focusedTrailingIconColor = Amber,
                    unfocusedTrailingIconColor = Amber,
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { submitSearch() }),
            )
        }
        val empty = if (mode == SearchMode.SONGS) state.results.isEmpty() else state.playlists.isEmpty()
        when {
            state.loading && empty -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                RetroLoading(text = "SEARCHING")
            }
            state.error != null && empty -> Box(
                Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                RetroEmptyState(
                    title = "搜索失败",
                    message = state.error,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            empty -> Box(
                Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                RetroEmptyState(
                    title = if (state.query.isBlank()) "搜索${mode.label}" else "没有找到相关${mode.label}",
                    message = if (state.query.isBlank()) {
                        if (mode == SearchMode.SONGS) "输入歌曲、歌手关键词，回车开始搜索。"
                        else "输入歌单关键词，回车开始搜索。"
                    } else {
                        "换个关键词，或检查网络后再试。"
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                if (state.loading) {
                    item(key = "searching") { RetroLoading(text = "SEARCHING") }
                }
                if (mode == SearchMode.SONGS && state.results.isNotEmpty()) {
                    item(key = "songs-header") {
                        SectionLabel(text = "单曲", trailing = "${state.results.size} TRACKS")
                    }
                    itemsIndexed(state.results) { index, song ->
                        SongRow(song, index, playing = song.key == playingKey, onClick = { onPlay(index) })
                    }
                }
                if (mode == SearchMode.PLAYLISTS && state.playlists.isNotEmpty()) {
                    item(key = "playlists-header") {
                        SectionLabel(text = "歌单", trailing = "${state.playlists.size} PLAYLISTS")
                    }
                    itemsIndexed(state.playlists) { index, playlist ->
                        PlaylistCard(
                            playlist = playlist,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            onClick = { onOpenPlaylist(index) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun IndieScreen(
    state: IndieUiState,
    onBack: () -> Unit,
    onOpen: (Int) -> Unit,
    onRefresh: () -> Unit = {},
    deck: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        RetroTopBar(
            title = "雀乐推荐",
            onBack = onBack,
            actions = {
                TextButton(
                    onClick = onRefresh,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "刷新",
                        color = Paper,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            },
        )
        deck()
        when {
            state.loading && state.playlists.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                RetroLoading(text = "LOADING VOLUMES")
            }
            state.error != null && state.playlists.isEmpty() -> Box(
                Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                RetroEmptyState(
                    title = "加载失败",
                    message = state.error,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            state.playlists.isEmpty() -> Box(
                Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                RetroEmptyState(
                    title = "暂无期数",
                    message = "稍后点右上角刷新试试",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
            ) {
                itemsIndexed(state.playlists) { index, playlist ->
                    PlaylistCard(
                        playlist = playlist,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        onClick = { onOpen(index) },
                    )
                }
            }
        }
    }
}

@Composable
fun LocalScreen(
    scanning: Boolean,
    onBack: () -> Unit,
    onScan: () -> Unit,
    onOpenFile: () -> Unit = {},
    onOpenM3u: () -> Unit = {},
    deck: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        RetroTopBar(
            title = "本地音乐",
            eyebrow = "LOCAL LIBRARY",
            onBack = onBack,
        )
        deck()
        ScrollableColumn(Modifier.fillMaxSize()) {
            if (scanning) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 14.dp)
                        .metalPanel(12.dp)
                        .padding(horizontal = 18.dp, vertical = 32.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        RetroLoading(text = "SCANNING LIBRARY")
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "正在扫描 Music/musyc…",
                            color = Muted,
                            fontSize = 12.sp,
                        )
                    }
                }
            } else {
                CassetteArt(
                    song = null,
                    playing = false,
                    modifier = Modifier
                        .padding(horizontal = 44.dp, vertical = 12.dp)
                        .fillMaxWidth(),
                )
                RetroEmptyState(
                    title = "从手机开始听",
                    message = "自动扫描手机 Music/musyc 文件夹里的音频，也可以打开单个音频文件 / M3U 播放列表。只在本机读取，不会上传。",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                )
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
                ) {
                    RetroActionButton(
                        text = "扫描 Music/musyc",
                        onClick = onScan,
                        modifier = Modifier.fillMaxWidth(),
                        primary = true,
                    )
                    RetroActionButton(
                        text = "打开本地文件",
                        onClick = onOpenFile,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    RetroActionButton(
                        text = "打开 M3U 播放列表",
                        onClick = onOpenM3u,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun PlaylistCard(
    playlist: Playlist,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.028f))
                .border(1.dp, Color(0xFF222322), RoundedCornerShape(12.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Cover(playlist.coverUrl, 52)
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = playlist.title,
                    color = Paper,
                    fontFamily = PixelFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (playlist.subtitle.isNotBlank()) {
                    Text(
                        text = playlist.subtitle,
                        color = Muted,
                        fontFamily = PixelFontFamily,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = Muted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
