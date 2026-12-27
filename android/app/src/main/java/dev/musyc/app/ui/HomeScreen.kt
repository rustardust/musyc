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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.musyc.app.ui.theme.Amber
import dev.musyc.app.ui.theme.Muted
import dev.musyc.app.ui.theme.Orange
import dev.musyc.app.ui.theme.Paper
import dev.musyc.app.ui.theme.PixelFontFamily

/**
 * 首页：顶部品牌固定，播放甲板由 Root 作为固定槽位传入，收藏列表在剩余空间滚动。
 * 底部导航由 Root 固定显示（唱机 / 搜索 / 本地 / 最近）。
 */
@Composable
fun HomeScreen(
    slots: List<HomeSlot>,
    playing: Boolean,
    onRefresh: () -> Unit,
    onOpenLink: () -> Unit,
    onManageSources: () -> Unit,
    onOpen: (HomeSlot) -> Unit,
    deck: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        BrandRow(onOpenLink = onOpenLink, onRefresh = onRefresh)
        deck()
        CollectionContent(
            slots = slots,
            playing = playing,
            onManageSources = onManageSources,
            onOpen = onOpen,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        )
    }
}

@Composable
private fun BrandRow(
    onOpenLink: () -> Unit,
    onRefresh: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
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

@Composable
private fun CollectionContent(
    slots: List<HomeSlot>,
    playing: Boolean,
    onManageSources: () -> Unit,
    onOpen: (HomeSlot) -> Unit,
    modifier: Modifier = Modifier,
) {
    val trailing = if (playing) "PLAYING" else "SOURCES"
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        item(key = "collection") {
            CollectionHeader(
                text = "音乐收藏 · ${slots.size}",
                trailing = trailing,
                actions = {
                    HeaderActionButton(text = "歌单源", accent = true, onClick = onManageSources)
                },
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        item(key = "slots-top-space") {
            Spacer(Modifier.height(4.dp))
        }
        itemsIndexed(slots, key = { index, _ -> "slot-$index" }) { index, slot ->
            SlotCard(
                number = index + 1,
                slot = slot,
                onClick = { onOpen(slot) },
            )
        }
    }
}

@Composable
private fun HeaderActionButton(text: String, accent: Boolean, onClick: () -> Unit) {
    val color = if (accent) Amber else Paper.copy(alpha = 0.82f)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 5.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = color,
            fontFamily = PixelFontFamily,
            fontSize = 11.sp,
            maxLines = 1,
        )
    }
}

private fun slotSubtitle(slot: HomeSlot): String = when {
    slot.error != null -> slot.error
    slot.loading -> "加载中…"
    slot.kind is SlotKind.Indie -> "${slot.count} 期 · ${slot.subtitle}"
    slot.count > 0 -> "${slot.count} 首 · ${slot.subtitle}"
    else -> slot.subtitle
}

@Composable
private fun SlotCard(number: Int, slot: HomeSlot, onClick: () -> Unit) {
    val subtitle = slotSubtitle(slot)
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
                        fontFamily = PixelFontFamily,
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
                    fontFamily = PixelFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    color = if (slot.error != null) Orange else Muted,
                    fontFamily = PixelFontFamily,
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
