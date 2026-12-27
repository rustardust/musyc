package dev.musyc.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.musyc.app.data.UpdateInfo
import dev.musyc.app.ui.theme.Amber
import dev.musyc.app.ui.theme.Muted
import dev.musyc.app.ui.theme.Paper
import dev.musyc.app.ui.theme.PixelFontFamily

@Composable
fun UpdateDialog(
    update: UpdateInfo,
    currentVersion: String,
    onDownload: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141516),
        shape = RoundedCornerShape(14.dp),
        title = {
            Column {
                Eyebrow(text = "UPDATE AVAILABLE", color = Amber, size = 9)
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "发现新版本 ${update.version}",
                    color = Paper,
                    fontFamily = PixelFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(9.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = "当前版本 $currentVersion · 最新版本 ${update.version}",
                    color = Muted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                )
                if (update.notes.isNotBlank()) {
                    Text(
                        text = prettyNotes(update.notes),
                        color = Paper,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDownload,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = if (update.apkUrl != null) "下载更新" else "查看更新",
                    color = Amber,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text("稍后", color = Muted, fontSize = 12.sp)
            }
        },
    )
}

private fun prettyNotes(raw: String): String =
    raw.lines().mapNotNull { line ->
        val text = line.trim()
        when {
            text.isEmpty() -> ""
            text.matches(Regex("-{3,}")) -> null
            else -> text
                .replaceFirst(Regex("^#{1,6}\\s+"), "")
                .replaceFirst(Regex("^[-*]\\s+"), "· ")
        }
    }.filter { it.isNotEmpty() }.joinToString("\n").trim()
