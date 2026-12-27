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
import androidx.compose.foundation.layout.padding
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
import dev.musyc.app.ui.theme.Amber
import dev.musyc.app.ui.theme.Muted
import dev.musyc.app.ui.theme.Paper
import dev.musyc.app.ui.theme.PixelFontFamily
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
    onBack: (() -> Unit)? = null,
    deck: @Composable () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent),
    ) {
        RetroTopBar(
            title = title.ifBlank { "歌词" },
            eyebrow = artist.ifBlank { "LYRICS" },
            titleFontFamily = PixelFontFamily,
            eyebrowFontFamily = PixelFontFamily,
            onBack = onBack,
        )
        deck()
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 12.dp)
                .metalPanel(radius = 12.dp)
                .background(Color.Black.copy(alpha = 0.30f)),
        ) {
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
                    fontFamily = PixelFontFamily,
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
            fontFamily = PixelFontFamily,
            fontSize = 15.sp,
            lineHeight = 30.sp,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}
