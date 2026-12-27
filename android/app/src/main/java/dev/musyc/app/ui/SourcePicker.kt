package dev.musyc.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import dev.musyc.app.data.SourceDef
import dev.musyc.app.ui.theme.Amber
import dev.musyc.app.ui.theme.Ink
import dev.musyc.app.ui.theme.Muted
import dev.musyc.app.ui.theme.Paper
import dev.musyc.app.ui.theme.PixelFontFamily

/** 首页在线槽位的换源浮层，同时提供自定义 TOML 导入。 */
@Composable
fun SourcePickerDialog(
    sources: List<SourceDef>,
    currentId: String?,
    onPick: (SourceDef) -> Unit,
    onRemove: ((SourceDef) -> Unit)? = null,
    onImport: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141516),
        shape = RoundedCornerShape(14.dp),
        title = {
            Column {
                Eyebrow(text = "SOURCE", color = Amber, size = 9)
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "换源",
                    color = Paper,
                    fontFamily = PixelFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                )
            }
        },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                items(sources, key = { it.id }) { def ->
                    val selected = def.id == currentId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) Color(0xFF34271E) else Color.White.copy(alpha = 0.028f))
                            .border(
                                1.dp,
                                if (selected) Amber.copy(alpha = 0.4f) else Color(0xFF262725),
                                RoundedCornerShape(9.dp),
                            )
                            .clickable { onPick(def) }
                            .padding(horizontal = 11.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = def.name,
                                color = if (selected) Amber else Paper,
                                fontFamily = PixelFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (def.desc.isNotBlank()) {
                                Text(
                                    text = def.desc,
                                    color = Muted,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (selected) {
                            Eyebrow(
                                text = "当前",
                                color = Amber,
                                size = 8,
                                modifier = Modifier.padding(horizontal = 6.dp),
                            )
                        }
                        if (def.custom && onRemove != null) {
                            IconButton(
                                onClick = { onRemove(def) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "删除自定义源",
                                    tint = Muted,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text("关闭", color = Paper, fontSize = 12.sp)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onImport,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text("导入 .toml", color = Amber, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        },
    )
}

/** 歌单源管理浮层：内置源可添加/移除，已添加显示「已添加」。 */
@Composable
fun SourceManageDialog(
    sources: List<SourceDef>,
    addedIds: Set<String>,
    onAdd: (SourceDef) -> Unit,
    onRemove: (SourceDef) -> Unit,
    onImport: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141516),
        shape = RoundedCornerShape(14.dp),
        title = {
            Column {
                Eyebrow(text = "SOURCE", color = Amber, size = 9)
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "歌单源",
                    color = Paper,
                    fontFamily = PixelFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                )
            }
        },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                items(sources, key = { it.id }) { def ->
                    val added = def.id in addedIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (added) Color(0xFF1D1E1E) else Color.White.copy(alpha = 0.028f))
                            .border(
                                1.dp,
                                if (added) Color(0xFF262725) else Amber.copy(alpha = 0.28f),
                                RoundedCornerShape(9.dp),
                            )
                            .then(if (added) Modifier else Modifier.clickable { onAdd(def) })
                            .padding(horizontal = 11.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = def.name,
                                color = if (added) Muted else Paper,
                                fontFamily = PixelFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (def.desc.isNotBlank()) {
                                Text(
                                    text = def.desc,
                                    color = Muted,
                                    fontSize = 11.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (added) {
                            Text(
                                text = "已添加",
                                color = Muted,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                            IconButton(
                                onClick = { onRemove(def) },
                                modifier = Modifier.size(30.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "删除歌单源",
                                    tint = Amber,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                        } else {
                            Text(
                                text = "添加",
                                color = Amber,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 6.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text("关闭", color = Paper, fontSize = 12.sp)
            }
        },
        dismissButton = if (onImport != null) {
            {
                TextButton(
                    onClick = onImport,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text("导入 .toml", color = Amber, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        } else null,
    )
}

/** 删除自定义歌单源的浮层。 */
@Composable
fun SourceDeleteDialog(
    sources: List<SourceDef>,
    onRemove: (SourceDef) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141516),
        shape = RoundedCornerShape(14.dp),
        title = {
            Column {
                Eyebrow(text = "SOURCE", color = Amber, size = 9)
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "删除歌单源",
                    color = Paper,
                    fontFamily = PixelFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                )
            }
        },
        text = {
            if (sources.isEmpty()) {
                Text("暂无可删除的自定义歌单源", color = Muted, fontSize = 12.sp)
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    items(sources, key = { it.id }) { def ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(Color.White.copy(alpha = 0.028f))
                                .border(1.dp, Color(0xFF262725), RoundedCornerShape(9.dp))
                                .padding(horizontal = 11.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = def.name,
                                    color = Paper,
                                    fontFamily = PixelFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (def.desc.isNotBlank()) {
                                    Text(
                                        text = def.desc,
                                        color = Muted,
                                        fontSize = 11.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onRemove(def) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "删除歌单源",
                                    tint = Amber,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text("关闭", color = Paper, fontSize = 12.sp)
            }
        },
    )
}
