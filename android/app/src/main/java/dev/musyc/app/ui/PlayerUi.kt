package dev.musyc.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.musyc.app.data.Song
import dev.musyc.app.play.PlayMode
import dev.musyc.app.play.PlaybackUiState
import dev.musyc.app.ui.theme.Amber
import dev.musyc.app.ui.theme.Ink
import dev.musyc.app.ui.theme.Muted
import dev.musyc.app.ui.theme.Orange
import dev.musyc.app.ui.theme.Paper

/**
 * 金属便携播放器，布局参考 Sublaky 的 CompactPlayer / wide player。
 * 首页使用 PlayerPanel；其它页面底部使用 MiniPlayer。
 */
@Composable
fun PlayerPanel(
    state: PlaybackUiState,
    onOpenLyrics: () -> Unit,
    onPrevious: () -> Unit,
    onMode: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onQueue: () -> Unit,
    onDownload: () -> Unit,
    onSleep: () -> Unit,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val wide = maxWidth >= 600.dp
        if (wide) {
            WidePlayerPanel(
                state = state,
                onOpenLyrics = onOpenLyrics,
                onPrevious = onPrevious,
                onMode = onMode,
                onToggle = onToggle,
                onNext = onNext,
                onQueue = onQueue,
                onDownload = onDownload,
                onSleep = onSleep,
                onSeek = onSeek,
            )
        } else {
            CompactPlayerPanel(
                state = state,
                onOpenLyrics = onOpenLyrics,
                onPrevious = onPrevious,
                onMode = onMode,
                onToggle = onToggle,
                onNext = onNext,
                onQueue = onQueue,
                onDownload = onDownload,
                onSleep = onSleep,
                onSeek = onSeek,
            )
        }
    }
}

@Composable
private fun CompactPlayerPanel(
    state: PlaybackUiState,
    onOpenLyrics: () -> Unit,
    onPrevious: () -> Unit,
    onMode: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onQueue: () -> Unit,
    onDownload: () -> Unit,
    onSleep: () -> Unit,
    onSeek: (Long) -> Unit,
) {
    val song = state.song
    val hasSong = song != null
    val active = hasSong && state.playing
    val duration = state.durationMs.coerceAtLeast(0)
    val progress = if (duration > 0) {
        (state.positionMs.toFloat() / duration).coerceIn(0f, 1f)
    } else {
        0f
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .metalPanel(10.dp)
            .padding(horizontal = 14.dp, vertical = 11.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusLamp(active = active, buffering = state.buffering)
            Spacer(Modifier.width(8.dp))
            Eyebrow(
                text = when {
                    state.buffering -> "PORTABLE DECK · BUFFERING"
                    hasSong -> "NOW PLAYING · ${state.mode.label}"
                    else -> "PORTABLE DECK · READY"
                },
                color = if (hasSong) Amber else Muted,
                size = 9,
            )
            Spacer(Modifier.weight(1f))
            MoreMenu(
                onMode = onMode,
                modeLabel = state.mode.label,
                onQueue = onQueue,
                onDownload = onDownload,
                onSleep = onSleep,
                sleepLeftMs = state.sleepLeftMs,
            )
        }
        Spacer(Modifier.height(4.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = hasSong, onClick = onOpenLyrics)
                .padding(vertical = 2.dp),
        ) {
            Text(
                text = song?.title ?: "等待播放",
                color = if (hasSong) Paper else Muted,
                fontFamily = FontFamily.Default,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = song?.artists?.ifBlank { "未知歌手" } ?: "从下方音源选择一首歌",
                color = Muted,
                fontFamily = FontFamily.Default,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CassetteArt(
                song = song,
                playing = active,
                miniature = true,
                modifier = Modifier.width(118.dp),
            )
            SpectrumView(
                playing = active,
                compact = true,
                modifier = Modifier
                    .weight(1f)
                    .height(78.dp),
            )
        }
        Spacer(Modifier.height(4.dp))
        RetroProgress(
            value = progress,
            enabled = hasSong && duration > 0,
            onSeekFinished = { onSeek((it * duration).toLong()) },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = formatTime(state.positionMs),
                color = Muted,
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = formatTime(state.durationMs),
                color = Muted,
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
            )
        }
        Spacer(Modifier.height(3.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                ModeButton(state.mode, onMode, enabled = true)
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                TransportButton(
                    kind = TransportKind.Previous,
                    onClick = onPrevious,
                    enabled = hasSong,
                    tint = Paper,
                    iconSize = 22.dp,
                )
            }
            Box(Modifier.weight(1.25f), contentAlignment = Alignment.Center) {
                TransportButton(
                    kind = if (state.playing) TransportKind.Pause else TransportKind.Play,
                    onClick = onToggle,
                    enabled = hasSong,
                    tint = Amber,
                    iconSize = 30.dp,
                    buttonSize = 54.dp,
                    glow = true,
                )
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                TransportButton(
                    kind = TransportKind.Next,
                    onClick = onNext,
                    enabled = hasSong,
                    tint = Paper,
                    iconSize = 22.dp,
                )
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                LyricsButton(onClick = onOpenLyrics, enabled = hasSong)
            }
        }
    }
}

@Composable
private fun WidePlayerPanel(
    state: PlaybackUiState,
    onOpenLyrics: () -> Unit,
    onPrevious: () -> Unit,
    onMode: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onQueue: () -> Unit,
    onDownload: () -> Unit,
    onSleep: () -> Unit,
    onSeek: (Long) -> Unit,
) {
    val song = state.song
    val hasSong = song != null
    val active = hasSong && state.playing
    val duration = state.durationMs.coerceAtLeast(0)
    val progress = if (duration > 0) {
        (state.positionMs.toFloat() / duration).coerceIn(0f, 1f)
    } else {
        0f
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .metalPanel(10.dp)
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            CassetteArt(
                song = song,
                playing = active,
                modifier = Modifier.weight(1.05f),
            )
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusLamp(active = active, buffering = state.buffering)
                    Spacer(Modifier.width(8.dp))
                    Eyebrow(
                        text = if (hasSong) "NOW PLAYING · ${state.mode.label}" else "PORTABLE DECK · READY",
                        color = if (hasSong) Amber else Muted,
                        size = 9,
                    )
                    Spacer(Modifier.weight(1f))
                    MoreMenu(
                        onMode = onMode,
                        modeLabel = state.mode.label,
                        onQueue = onQueue,
                        onDownload = onDownload,
                        onSleep = onSleep,
                        sleepLeftMs = state.sleepLeftMs,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = hasSong, onClick = onOpenLyrics),
                ) {
                    Text(
                        text = song?.title ?: "等待播放",
                        color = if (hasSong) Paper else Muted,
                        fontFamily = FontFamily.Default,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = song?.artists?.ifBlank { "未知歌手" } ?: "从下方音源选择一首歌",
                        color = Muted,
                        fontFamily = FontFamily.Default,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(12.dp))
                SpectrumView(
                    playing = active,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp),
                )
                Spacer(Modifier.height(10.dp))
                RetroProgress(
                    value = progress,
                    enabled = hasSong && duration > 0,
                    onSeekFinished = { onSeek((it * duration).toLong()) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                    Text(formatTime(state.positionMs), color = Muted, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    Spacer(Modifier.weight(1f))
                    Text(formatTime(state.durationMs), color = Muted, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        ModeButton(state.mode, onMode)
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        TransportButton(
                            kind = TransportKind.Previous,
                            onClick = onPrevious,
                            enabled = hasSong,
                            tint = Paper,
                            iconSize = 24.dp,
                        )
                    }
                    Box(Modifier.weight(1.25f), contentAlignment = Alignment.Center) {
                        TransportButton(
                            kind = if (state.playing) TransportKind.Pause else TransportKind.Play,
                            onClick = onToggle,
                            enabled = hasSong,
                            tint = Amber,
                            iconSize = 32.dp,
                            buttonSize = 58.dp,
                            glow = true,
                        )
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        TransportButton(
                            kind = TransportKind.Next,
                            onClick = onNext,
                            enabled = hasSong,
                            tint = Paper,
                            iconSize = 24.dp,
                        )
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        LyricsButton(onClick = onOpenLyrics, enabled = hasSong)
                    }
                }
            }
        }
    }
}

@Composable
fun StatusLamp(active: Boolean, buffering: Boolean = false) {
    Box(
        modifier = Modifier
            .size(9.dp)
            .clip(CircleShape)
            .background(
                when {
                    buffering -> Orange
                    active -> Amber
                    else -> Color(0xFF4B4C48)
                },
            )
            .border(1.dp, Color.Black.copy(alpha = 0.35f), CircleShape),
    )
}

@Composable
private fun ModeButton(
    mode: PlayMode,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = modeIcon(mode),
            contentDescription = "播放模式：${mode.label}",
            tint = if (enabled) Paper else Paper.copy(alpha = 0.35f),
            modifier = Modifier.size(21.dp),
        )
    }
}

@Composable
private fun LyricsButton(
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(6.dp))
            .metalPanel(6.dp)
            .border(1.dp, Color(0xFF5C5D58), RoundedCornerShape(6.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "词",
            color = if (enabled) Paper else Muted.copy(alpha = 0.4f),
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
        )
    }
}

/**
 * 底部播放条：金属紧凑版，点击封面/标题展开歌词。
 */
@Composable
fun MiniPlayer(
    state: PlaybackUiState,
    onOpen: () -> Unit,
    onPrevious: () -> Unit,
    onMode: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onQueue: () -> Unit,
    onDownload: () -> Unit,
    onSleep: () -> Unit,
    onSeek: (Long) -> Unit,
) {
    val song = state.song ?: return
    val progress = if (state.durationMs > 0) {
        (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f)
    } else {
        0f
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .metalPanel(8.dp),
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, top = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = formatTime(state.positionMs),
                    color = Muted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    modifier = Modifier.width(34.dp),
                )
                RetroProgress(
                    value = progress,
                    enabled = state.durationMs > 0,
                    onSeekFinished = { fraction ->
                        onSeek((fraction * state.durationMs).toLong())
                    },
                    modifier = Modifier.weight(1f).height(24.dp),
                )
                Text(
                    text = formatTime(state.durationMs),
                    color = Muted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(34.dp),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 2.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpen)
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Cover(song.coverUrl, 38)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = song.title,
                            color = Paper,
                            fontFamily = FontFamily.Default,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = song.artists.ifBlank { "未知歌手" },
                                color = Muted,
                                fontFamily = FontFamily.Default,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            if (state.buffering) {
                                Spacer(Modifier.width(6.dp))
                                Eyebrow("BUFFERING", color = Amber, size = 8)
                            }
                        }
                    }
                }
                TransportButton(
                    kind = TransportKind.Previous,
                    onClick = onPrevious,
                    tint = Paper,
                    iconSize = 18.dp,
                    buttonSize = 38.dp,
                )
                TransportButton(
                    kind = if (state.playing) TransportKind.Pause else TransportKind.Play,
                    onClick = onToggle,
                    tint = Amber,
                    iconSize = 23.dp,
                    buttonSize = 42.dp,
                    glow = true,
                )
                TransportButton(
                    kind = TransportKind.Next,
                    onClick = onNext,
                    tint = Paper,
                    iconSize = 18.dp,
                    buttonSize = 38.dp,
                )
                MoreMenu(
                    onMode = onMode,
                    modeLabel = state.mode.label,
                    onQueue = onQueue,
                    onDownload = onDownload,
                    onSleep = onSleep,
                    sleepLeftMs = state.sleepLeftMs,
                    compact = true,
                )
            }
        }
    }
}

@Composable
fun MoreMenu(
    onMode: () -> Unit,
    modeLabel: String,
    onQueue: () -> Unit,
    onDownload: () -> Unit,
    onSleep: () -> Unit,
    sleepLeftMs: Long? = null,
    compact: Boolean = false,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        Box(
            modifier = Modifier
                .size(if (compact) 38.dp else 40.dp)
                .clip(CircleShape)
                .clickable { open = true },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.MoreVert,
                contentDescription = "更多",
                tint = if (open) Amber else Paper,
                modifier = Modifier.size(if (compact) 20.dp else 22.dp),
            )
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier
                .background(Color(0xFF151617), RoundedCornerShape(9.dp))
                .border(1.dp, Color(0xFF3B3C39), RoundedCornerShape(9.dp)),
            containerColor = Color(0xFF151617),
            shape = RoundedCornerShape(9.dp),
        ) {
            DropdownMenuItem(
                text = { Text("播放模式 · $modeLabel", color = Paper, fontSize = 13.sp) },
                leadingIcon = { Icon(modeIcon(PlayMode.ListLoop), contentDescription = null, tint = Amber, modifier = Modifier.size(18.dp)) },
                onClick = {
                    open = false
                    onMode()
                },
            )
            DropdownMenuItem(
                text = { Text("播放列表", color = Paper, fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.QueueMusic, contentDescription = null, tint = Amber, modifier = Modifier.size(18.dp)) },
                onClick = {
                    open = false
                    onQueue()
                },
            )
            DropdownMenuItem(
                text = { Text("下载当前歌曲", color = Paper, fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Download, contentDescription = null, tint = Amber, modifier = Modifier.size(18.dp)) },
                onClick = {
                    open = false
                    onDownload()
                },
            )
            DropdownMenuItem(
                text = {
                    Text(
                        text = when {
                            sleepLeftMs != null -> "定时关闭 · ${formatTime(sleepLeftMs)}"
                            else -> "定时关闭"
                        },
                        color = Paper,
                        fontSize = 13.sp,
                    )
                },
                leadingIcon = { Icon(Icons.Default.Timer, contentDescription = null, tint = Amber, modifier = Modifier.size(18.dp)) },
                onClick = {
                    open = false
                    onSleep()
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(
    queue: List<Song>,
    index: Int,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF121314),
        contentColor = Paper,
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF5E5B54)),
            )
        },
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                Eyebrow("UP NEXT", color = Amber, size = 9)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "播放列表 · ${queue.size} 首",
                    color = Paper,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 21.sp,
                )
            }
            Spacer(Modifier.height(4.dp))
            if (queue.isEmpty()) {
                EmptyState("播放列表还是空的")
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 440.dp)) {
                    itemsIndexed(queue) { i, song ->
                        SongRow(
                            song = song,
                            index = i,
                            playing = i == index,
                            onClick = { onPick(i) },
                        )
                    }
                    item { Spacer(Modifier.height(18.dp)) }
                }
            }
        }
    }
}

@Composable
fun SleepDialog(
    sleepLeftMs: Long? = null,
    onDismiss: () -> Unit,
    onPick: (Int) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141516),
        shape = RoundedCornerShape(14.dp),
        title = {
            Column {
                Eyebrow("SLEEP TIMER", color = Amber, size = 9)
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "定时关闭",
                    color = Paper,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (sleepLeftMs != null) {
                    Eyebrow("当前剩余 ${formatTime(sleepLeftMs)}", color = Amber, size = 9)
                }
                listOf(15, 30, 45, 60, 90).forEach { minutes ->
                    SleepOption(text = "$minutes 分钟后", onClick = { onPick(minutes) })
                }
                SleepOption(text = "取消定时", onClick = { onPick(0) }, accent = false)
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭", color = Muted)
            }
        },
    )
}

@Composable
private fun SleepOption(
    text: String,
    onClick: () -> Unit,
    accent: Boolean = true,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(if (accent) Color.White.copy(alpha = 0.03f) else Color.Transparent)
            .border(1.dp, Color(0xFF2E2F2D), RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (accent) Paper else Muted,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
}

private fun modeIcon(mode: PlayMode): ImageVector = when (mode) {
    PlayMode.Sequential -> Icons.AutoMirrored.Filled.PlaylistPlay
    PlayMode.ListLoop -> Icons.Default.Repeat
    PlayMode.Single -> Icons.Default.RepeatOne
    PlayMode.Shuffle -> Icons.Default.Shuffle
}
