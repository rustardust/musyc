package dev.musyc.app.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.musyc.app.data.Lyric
import dev.musyc.app.ui.theme.Amber
import dev.musyc.app.ui.theme.Muted
import dev.musyc.app.ui.theme.Paper
import dev.musyc.app.ui.theme.PixelFontFamily

/** 全页歌词：当前行用颜色区分，自动滚动到视口中心。 */
@Composable
fun LyricsScreen(
    lyric: Lyric?,
    loading: Boolean,
    positionMs: Long,
    title: String = "",
    artist: String = "",
    onBack: (() -> Unit)? = null,
    onRequestTranslation: () -> Unit = {},
    deck: @Composable () -> Unit = {},
) {
    val hasLyric = lyric != null && (lyric.lines.isNotEmpty() || lyric.plain.isNotBlank())
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("musyc_ui", Context.MODE_PRIVATE) }
    var showTranslation by remember {
        mutableStateOf(prefs.getBoolean("lyrics_translation_visible", true))
    }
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
            actions = {
                if (!loading && hasLyric) {
                    val translated = lyric?.hasTranslation == true
                    Text(
                        text = "译文",
                        color = if (translated && showTranslation) Amber else Paper,
                        fontFamily = PixelFontFamily,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .clickable {
                                if (translated) {
                                    showTranslation = !showTranslation
                                    prefs.edit()
                                        .putBoolean("lyrics_translation_visible", showTranslation)
                                        .apply()
                                } else {
                                    if (!showTranslation) {
                                        showTranslation = true
                                        prefs.edit()
                                            .putBoolean("lyrics_translation_visible", true)
                                            .apply()
                                    }
                                    onRequestTranslation()
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
            },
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
                else -> SyncedLyrics(lyric, positionMs, showTranslation)
            }
        }
    }
}

@Composable
private fun SyncedLyrics(lyric: Lyric, positionMs: Long, showTranslation: Boolean) {
    val lines = lyric.lines
    val current = lines.indexOfLast { it.atMs <= positionMs }.coerceAtLeast(0)
    val state = rememberLazyListState()
    val rowHeights = remember { mutableStateMapOf<Int, Int>() }
    val density = LocalDensity.current
    val fallbackHalf = with(density) { 27.sp.toPx() / 2f }.toInt()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // 单次滚动动画完成居中，避免逐帧补偿和高频状态刷新造成卡顿。
        LaunchedEffect(current) {
            val half = (rowHeights[current] ?: fallbackHalf) / 2
            state.animateScrollToItem(current, scrollOffset = half)
        }
        LazyColumn(
            state = state,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = maxHeight / 2),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            itemsIndexed(lines) { index, line ->
                val active = index == current
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onSizeChanged { rowHeights[index] = it.height },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = line.text,
                        color = if (active) Amber else Muted.copy(alpha = 0.62f),
                        fontFamily = PixelFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 17.sp,
                        lineHeight = 27.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (showTranslation && line.translation.isNotBlank()) {
                        Text(
                            text = line.translation,
                            color = if (active) Amber.copy(alpha = 0.82f) else Muted.copy(alpha = 0.45f),
                            fontFamily = PixelFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 3.dp),
                        )
                    }
                }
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
