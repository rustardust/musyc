package dev.musyc.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.musyc.app.data.Lyric
import dev.musyc.app.play.PlaybackUiState
import dev.musyc.app.ui.theme.Amber
import dev.musyc.app.ui.theme.Muted
import dev.musyc.app.ui.theme.Paper
import kotlinx.coroutines.delay
import kotlin.math.abs

/** 全页歌词：Sublaky 式居中高亮，当前行自动滚动到视口中心。 */
@Composable
fun LyricsScreen(
    lyric: Lyric?,
    loading: Boolean,
    positionMs: Long,
    title: String = "",
    artist: String = "",
    playback: PlaybackUiState? = null,
    onBack: (() -> Unit)? = null,
    onPrevious: () -> Unit = {},
    onToggle: () -> Unit = {},
    onNext: () -> Unit = {},
    onSeek: (Long) -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
    ) {
        RetroTopBar(
            title = title.ifBlank { "歌词" },
            eyebrow = artist.ifBlank { "LYRICS" },
            titleFontFamily = FontFamily.Default,
            eyebrowFontFamily = FontFamily.Default,
            onBack = onBack,
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    RetroLoading(text = "LOADING LYRICS")
                }
                lyric == null || (lyric.lines.isEmpty() && lyric.plain.isBlank()) -> Box(
                    Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    RetroEmptyState(
                        title = "暂无歌词",
                        message = "这首歌暂时没有可显示的歌词",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                lyric.lines.isEmpty() -> PlainLyrics(lyric.plain)
                else -> SyncedLyrics(lyric, positionMs)
            }
        }
        if (playback?.song != null) {
            LyricsPlayerBar(
                state = playback,
                onPrevious = onPrevious,
                onToggle = onToggle,
                onNext = onNext,
                onSeek = onSeek,
            )
        }
    }
}

@Composable
private fun LyricsPlayerBar(
    state: PlaybackUiState,
    onPrevious: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
) {
    val progress = if (state.durationMs > 0) {
        (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f)
    } else {
        0f
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 10.dp, end = 10.dp, top = 2.dp, bottom = 8.dp)
            .metalPanel(12.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = formatTime(state.positionMs),
                    color = Muted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    modifier = Modifier.width(42.dp),
                )
                RetroProgress(
                    value = progress,
                    enabled = state.durationMs > 0,
                    onSeekFinished = { fraction ->
                        onSeek((fraction * state.durationMs).toLong())
                    },
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = formatTime(state.durationMs),
                    color = Muted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(42.dp),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TransportButton(
                    kind = TransportKind.Previous,
                    onClick = onPrevious,
                    tint = Paper,
                    iconSize = 22.dp,
                    buttonSize = 46.dp,
                )
                Box(Modifier.width(26.dp))
                TransportButton(
                    kind = if (state.playing) TransportKind.Pause else TransportKind.Play,
                    onClick = onToggle,
                    tint = Amber,
                    iconSize = 28.dp,
                    buttonSize = 54.dp,
                    glow = true,
                )
                Box(Modifier.width(26.dp))
                TransportButton(
                    kind = TransportKind.Next,
                    onClick = onNext,
                    tint = Paper,
                    iconSize = 22.dp,
                    buttonSize = 46.dp,
                )
            }
        }
    }
}

@Composable
private fun SyncedLyrics(lyric: Lyric, positionMs: Long) {
    val lines = lyric.lines
    val current = lines.indexOfLast { it.atMs <= positionMs }.coerceAtLeast(0)
    val state = rememberLazyListState()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // 先滚到当前行，再按实际布局把行中心对齐到视口中心。
        LaunchedEffect(current) {
            state.animateScrollToItem(current)
            repeat(12) {
                val info = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == current }
                    ?: return@repeat
                val viewportCenter =
                    (state.layoutInfo.viewportStartOffset + state.layoutInfo.viewportEndOffset) / 2
                val delta = info.offset + info.size / 2 - viewportCenter
                if (abs(delta) <= 1) return@LaunchedEffect
                state.animateScrollBy(delta.toFloat())
                delay(16)
            }
        }
        LazyColumn(
            state = state,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = maxHeight / 2),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(lines) { index, line ->
                val active = index == current
                Text(
                    text = line.text,
                    color = if (active) Amber else Muted.copy(alpha = 0.62f),
                    fontFamily = FontFamily.Default,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    fontSize = if (active) 21.sp else 15.sp,
                    lineHeight = if (active) 29.sp else 23.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) Color(0x14FF903F) else Color.Transparent)
                        .padding(horizontal = 10.dp, vertical = if (active) 10.dp else 4.dp),
                )
            }
        }
    }
}

@Composable
private fun PlainLyrics(plain: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 24.dp),
    ) {
        Eyebrow(text = "LYRICS · TEXT", color = Amber, size = 9)
        Text(
            text = plain,
            color = Paper.copy(alpha = 0.9f),
            fontFamily = FontFamily.Default,
            fontSize = 15.sp,
            lineHeight = 30.sp,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}
