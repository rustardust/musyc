package dev.musyc.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.musyc.app.play.PlaybackUiState
import dev.musyc.app.ui.theme.Amber
import dev.musyc.app.ui.theme.Ink
import dev.musyc.app.ui.theme.Muted
import dev.musyc.app.ui.theme.Orange
import dev.musyc.app.ui.theme.Paper

@Composable
fun HomeScreen(
    slots: List<HomeSlot>,
    playback: PlaybackUiState,
    onRefresh: () -> Unit,
    onSearch: () -> Unit,
    onOpenLink: () -> Unit,
    onSwap: (Int) -> Unit,
    onOpen: (HomeSlot) -> Unit,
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
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item(key = "brand") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TapeMark(modifier = Modifier.size(31.dp), color = Amber)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "MUSYC",
                    color = Paper,
                    fontWeight = FontWeight.Black,
                    fontSize = 31.sp,
                    letterSpacing = (-0.8).sp,
                )
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = onOpenLink,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "打开",
                        color = Paper,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                TextButton(
                    onClick = onRefresh,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "刷新",
                        color = Amber,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
        item(key = "player") {
            PlayerPanel(
                state = playback,
                onOpenLyrics = onOpenLyrics,
                onPrevious = onPrevious,
                onMode = onMode,
                onToggle = onToggle,
                onNext = onNext,
                onQueue = onQueue,
                onDownload = onDownload,
                onSleep = onSleep,
                onSeek = onSeek,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        item(key = "collection") {
            CollectionHeader(
                text = "音乐收藏 · ${slots.size}",
                trailing = if (playback.song != null && playback.playing) "PLAYING" else "SOURCES",
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        item(key = "search-entry") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 5.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF151617))
                    .border(1.dp, Color(0xFF62635E), RoundedCornerShape(12.dp))
                    .clickable(onClick = onSearch)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = Muted,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(9.dp))
                Text(
                    text = "搜索歌曲、歌手或歌单",
                    color = Muted,
                    fontSize = 13.sp,
                )
            }
        }
        item(key = "slots-top-space") {
            Spacer(Modifier.height(4.dp))
        }
        itemsIndexed(slots) { index, slot ->
            SlotCard(
                number = index + 1,
                slot = slot,
                onClick = { onOpen(slot) },
                onSwap = if (slot.kind is SlotKind.Online) ({ onSwap(index) }) else null,
            )
        }
    }
}

@Composable
private fun SlotCard(number: Int, slot: HomeSlot, onClick: () -> Unit, onSwap: (() -> Unit)?) {
    val subtitle = when {
        slot.error != null -> slot.error
        slot.loading -> "加载中…"
        slot.kind is SlotKind.Indie -> "${slot.count} 期 · ${slot.subtitle}"
        slot.count > 0 -> "${slot.count} 首 · ${slot.subtitle}"
        else -> slot.subtitle
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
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
            if (slot.coverUrl.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF292B2B))
                        .border(1.dp, Color(0xFF3B3C39), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "%02d".format(number),
                        color = Muted,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                    )
                }
            } else {
                Cover(slot.coverUrl, 44)
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = slot.title,
                    color = Paper,
                    fontFamily = FontFamily.Default,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    color = if (slot.error != null) Orange else Muted,
                    fontFamily = FontFamily.Default,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (slot.loading) {
                CircularProgressIndicator(
                    color = Amber,
                    strokeWidth = 2.dp,
                    modifier = Modifier
                        .padding(horizontal = 8.dp)
                        .size(18.dp),
                )
            } else {
                if (onSwap != null) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onSwap),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapVert,
                            contentDescription = "换源",
                            tint = Muted,
                            modifier = Modifier.size(18.dp),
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
}
