package dev.musyc.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import dev.musyc.app.ui.theme.Amber
import dev.musyc.app.ui.theme.Muted
import dev.musyc.app.ui.theme.Paper
import dev.musyc.app.ui.theme.PixelFontFamily

/** 首次启动必须确认的隐私政策与版权说明。 */
@Composable
fun PrivacyDialog(
    onAgree: () -> Unit,
    onDecline: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = {},
        containerColor = Color(0xFF141516),
        shape = RoundedCornerShape(14.dp),
        title = {
            Column {
                Eyebrow(text = "PRIVACY & COPYRIGHT", color = Amber, size = 9)
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "隐私政策与版权说明",
                    color = Paper,
                    fontFamily = PixelFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 21.sp,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 390.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "欢迎使用 Musyc。请在使用前阅读以下说明，点击“同意并继续”即表示你已理解并同意本说明。",
                    color = Paper.copy(alpha = 0.9f),
                    fontFamily = PixelFontFamily,
                    fontSize = 13.sp,
                    lineHeight = 22.sp,
                )
                PolicySection(
                    title = "隐私说明",
                    body = "Musyc 不需要注册或登录账号，不收集、不上传、不出售你的个人信息，也不包含广告或统计 SDK。应用设置、播放记录、收藏和隐私确认状态只保存在你的设备本地。",
                )
                PolicySection(
                    title = "本地文件与权限",
                    body = "Musyc 只读取你授权访问的音频文件（包括下载目录 Music/musyc 和本地音乐库），用于展示歌曲信息、封面、标签与歌词。下载和手动导入的歌曲仅保存在你的设备上，不会同步到任何服务器。",
                )
                PolicySection(
                    title = "网络请求",
                    body = "联网仅用于获取歌单与歌曲信息、搜索歌曲、解析播放地址、加载封面与歌词、导入在线歌单源以及检查应用更新。请求会发送给对应音乐服务的公开接口，Musyc 自身不运营账号或云端内容服务。",
                )
                PolicySection(
                    title = "版权说明与免责声明",
                    body = "Musyc 是本地音乐播放与歌单聚合工具，不存储、不制作、不销售任何音乐内容。歌曲、封面、歌词等版权归原作者及权利人所有；在线内容来自第三方公开接口，其可用性、准确性和合法性由来源方负责。请仅下载、播放和传播你拥有合法权利或已获授权的内容，并遵守所在地法律法规。",
                )
                PolicySection(
                    title = "第三方服务",
                    body = "使用网易云音乐、街声、Audius、Jamendo、雀乐等来源时，相关内容与数据处理同时受对应服务条款约束。若你是权利人并认为某处内容侵犯了你的合法权益，请通过项目仓库反馈，我们会尽快处理。",
                )
                Text(
                    text = "如你不同意上述内容，请选择“不同意并退出”。",
                    color = Muted,
                    fontFamily = PixelFontFamily,
                    fontSize = 11.sp,
                    lineHeight = 18.sp,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onAgree,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text("同意并继续", color = Amber, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDecline,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text("不同意并退出", color = Muted, fontSize = 12.sp)
            }
        },
    )
}

@Composable
private fun PolicySection(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = title,
            color = Amber,
            fontFamily = PixelFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
        )
        Text(
            text = body,
            color = Paper.copy(alpha = 0.82f),
            fontFamily = PixelFontFamily,
            fontSize = 12.sp,
            lineHeight = 21.sp,
        )
    }
}
