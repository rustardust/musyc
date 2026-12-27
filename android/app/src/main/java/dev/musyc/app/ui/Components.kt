package dev.musyc.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import dev.musyc.app.data.Song
import dev.musyc.app.ui.theme.Amber
import dev.musyc.app.ui.theme.Ink
import dev.musyc.app.ui.theme.Muted
import dev.musyc.app.ui.theme.Paper
import dev.musyc.app.ui.theme.PixelFontFamily

fun formatTime(ms: Long): String {
    if (ms <= 0) return "--:--"
    val total = ms / 1000
    val m = total / 60
    val s = total % 60
    return "%d:%02d".format(m, s)
}

@Composable
fun Cover(
    url: String?,
    size: Int,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(7.dp)
    Box(
        modifier = modifier
            .size(size.dp)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF343638), Color(0xFF1D1E20)),
                ),
            )
            .border(1.dp, Color(0xFF41423E), shape),
        contentAlignment = Alignment.Center,
    ) {
        if (url.isNullOrBlank()) {
            TapeMark(modifier = Modifier.size((size * 0.48f).dp), color = Muted.copy(alpha = 0.42f))
        } else {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(size.dp),
            )
        }
    }
}

@Composable
fun SongRow(
    song: Song,
    index: Int,
    playing: Boolean,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 3.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(if (playing) Color(0xFF34271E) else Color.White.copy(alpha = 0.028f))
                .border(
                    width = 1.dp,
                    color = if (playing) Amber.copy(alpha = 0.35f) else Color(0xFF222322),
                    shape = RoundedCornerShape(12.dp),
                )
                .clickable(onClick = onClick)
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (playing) Amber else Color(0xFF292B2B))
                    .border(
                        1.dp,
                        if (playing) Color(0xFFFFC998) else Color(0xFF3B3C39),
                        RoundedCornerShape(7.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (playing) {
                    TransportIcon(
                        kind = TransportKind.Play,
                        tint = Ink,
                        modifier = Modifier.size(14.dp),
                    )
                } else {
                    Text(
                        text = (index + 1).toString().padStart(2, '0'),
                        color = Muted,
                        fontFamily = PixelFontFamily,
                        fontSize = 10.sp,
                    )
                }
            }
            Spacer(Modifier.width(9.dp))
            Cover(song.coverUrl, 42)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    color = if (playing) Amber else Paper,
                    fontFamily = PixelFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (song.artists.isNotBlank()) {
                    Text(
                        text = song.artists,
                        color = Muted,
                        fontFamily = PixelFontFamily,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            if (song.durationMs > 0) {
                Text(
                    text = formatTime(song.durationMs),
                    color = Muted,
                    fontFamily = PixelFontFamily,
                    fontSize = 10.sp,
                )
            }
            trailing?.invoke()
        }
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Eyebrow(
        text = text,
        color = Amber,
        size = 10,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 9.dp),
    )
}

@Composable
fun EmptyState(text: String, modifier: Modifier = Modifier) {
    RetroEmptyState(
        title = text,
        message = "",
        modifier = modifier,
    )
}

@Composable
fun DividerLine() {
    HorizontalHairline(Modifier.padding(horizontal = 16.dp))
}

@Composable
fun RowSpacer(height: Int) {
    Spacer(Modifier.height(height.dp))
}

@Composable
fun MiniProgress(progress: Float, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(2.dp)
            .background(Color(0xFF2B2C2A)),
    ) {
        Box(
            Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(2.dp)
                .background(
                    Brush.horizontalGradient(listOf(Color(0xFFFFD2A2), Amber, Color(0xFFAC4A24))),
                ),
        )
    }
}

@Composable
fun IconTextRow(text: String, icon: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        icon()
        Text(text, color = Paper)
    }
}
