# musyc

[![CI](https://github.com/rustardust/musyc/actions/workflows/ci.yml/badge.svg)](https://github.com/rustardust/musyc/actions/workflows/ci.yml)
[![Latest release](https://img.shields.io/github/v/release/rustardust/musyc)](https://github.com/rustardust/musyc/releases)
[![License: GPL v3](https://img.shields.io/badge/License-GPL_v3-blue.svg)](LICENSE)

**一款以歌单为核心的终端 / Android 音乐盒。**

简体中文 | [English](README.en.md)

musyc 不是大而全的曲库搜索引擎，而是围绕「选一张歌单听下去」设计的开源播放器。项目包含两个互相独立的客户端：

- **桌面 TUI**：Rust + `ratatui`，通过 PipeWire / PulseAudio 播放，支持 MPRIS。
- **Android App**：Kotlin + Jetpack Compose + Media3，直接访问各在线源，不依赖电脑上的 `api-server`。

两个客户端都不需要登录账号。选一张歌单，让它播放，界面尽量不打扰你。

## 设计理念

- **歌单，而不是曲库。** 首页只有少量歌单、本地音乐和最近播放，一屏直达。
- **歌单源可插拔。** 内置源与本地文件、`sources/*.toml` 自定义源平级；Android 端可在「歌单源」管理面板中增删内置源并导入 `.toml`。
- **官方接口优先。** 不要求登录。网易云优先使用官方直链；遇到 VIP、版权受限或只有 30 秒试听的曲目时尝试替代音源，全部失败再回退官方试听。
- **克制而统一。** 桌面端是一个播放甲板、一列歌单和少量快捷键；Android 端固定磁带播放面板与「唱机 / 搜索 / 本地 / 最近」四栏导航。
- **本地优先。** 无账号、无广告、无统计 SDK；设置、歌单源、最近播放等数据都保存在本机。

## 功能

### 桌面 TUI

- **首页五个入口**：三个可配置的在线歌单槽位、本地列表、最近播放。
- **内置源**：
  - 网易原创榜（100 首）
  - 街声推荐（50 首，经本机 API 转发）
  - 雀乐推荐（最新 20 期）
- **随包附带的扩展源**（`sources/*.toml`）：Audius Weekly、FMA Weekly、Jamendo Singer-Songwriter、街声 Alternative；也支持添加自定义 TOML 源。
- **搜索**：网易云单曲（最多 50 条）与歌单（最多 50 条）；支持打开本机路径、链接、歌曲 / 歌单 ID 与 M3U 列表。
- **网易云解灰**：通过随包安装的本机 `api-server` 调用 UnblockNeteaseMusic，可用环境变量调整替代源、FLAC 与超时。
- **歌词**：展开 / 纯享 / 关闭三态，带时间戳的 LRC 自动滚动，纯文本歌词按宽度换行。
- **本地音乐**：默认递归扫描 `~/Music/playlist`；`t` / `T` 补全单曲或批量补全，依次匹配网易云、MusicBrainz、LRCLIB，匹配前会做繁转简。带标签的副本写入 `~/Music/musyc/local`，**原文件不改**。
- **下载**：`d` 将当前歌曲保存到 `~/Music/musyc/download`，写入标题、歌手、专辑、封面与歌词。
- **播放**：四种播放模式、进度跳转、音量记忆、退出时保存队列与进度、定时关闭（`z`）、无法播放自动跳过、MPRIS 媒体控制。

#### 快捷键

| 按键 | 作用 |
| --- | --- |
| `j` / `k`、`↓` / `↑` | 上下移动 |
| `g` / `G` | 跳到列表首 / 尾 |
| `Enter` | 进入 / 播放 |
| `Esc` | 返回上一级 / 回首页 |
| `/` `f` `o` | 搜索单曲 / 搜索歌单 / 打开路径、链接、ID 或 M3U |
| `Space` | 播放 / 暂停 |
| `]` / `[` | 下一首 / 上一首 |
| `←` / `→` | 快退 / 快进 5 秒 |
| `+` / `-` | 音量加 / 减 |
| `r` | 切换播放模式 |
| `l` | 歌词：展开 → 纯享 → 关闭 |
| `z` | 定时关闭（留空回车取消） |
| `PageUp` / `PageDown` | 滚动歌词 |
| `t` / `T` | 补全选中歌曲 / 批量补全缺失标签 |
| `x` / `Delete` | 删除一条最近播放记录 |
| `d` | 下载选中歌曲 |
| `R` | 刷新当前栏目 |
| `s` | 更换在线首页槽位的歌单源 |
| `?` | 快捷键帮助 |
| `q` | 退出 |

### Android 客户端

- **固定磁带甲板**：Sublaky 风格的复古播放面板，包含磁带封面、32 段实时频谱、自绘进度条与播放控制；甲板在所有页面保持固定，底部栏切换 **唱机 / 搜索 / 本地 / 最近**。
- **首页歌单收藏**：共有七个内置源：
  - 网易原创 / 街声推荐 / 街声 Alternative / 雀乐推荐（最新 20 期）/ Audius 本周 / Jamendo 创作歌手 / FMA 本周排行。
  - FMA 与街声 Alternative 默认收在「歌单源」面板中，可按需添加。点首页右上角 **打开**，选择 **歌单源** 即可增删内置源或导入桌面端格式的 `.toml`；新添加的歌单源默认排在首位。
- **搜索**：歌曲 / 歌单切换，各最多返回 50 条结果；按回车或点 **搜索** 后会自动收起输入法。打开网易云歌单后可以一键加入首页歌单源，并默认排到首位。
- **打开链接**：在「打开」对话框中粘贴网易云歌曲 / 歌单链接或 ID、本地音频 URI 或 M3U 列表。
- **全页歌词**：带时间戳的 LRC 自动滚动并居中当前句，支持纯文本歌词、切歌自动刷新，以及右上角 **译文** 按钮。有译文时默认显示译文，按钮为黄色，点击变白并隐藏译文，再次点击恢复，显示状态会跨歌曲和重启保留；尚无译文时点击 **译文** 会尝试在网易云匹配译文。
- **本地音乐**：
  - 固定目录：共享存储下的 **`Music/musyc/`**（通常为 `/storage/emulated/0/Music/musyc/`）。
  - 应用启动时与进入 **本地** 栏时自动扫描；复制新文件后可点右上角 **刷新**。
  - **标签补全**支持 MP3 / FLAC：匹配网易云（或使用内嵌元数据）后，将标题、歌手、专辑、封面与带时间戳的 LRC 歌词写入 `Music/musyc/` 下的**新副本**（文件名形如 `歌手 - 歌名.mp3/flac`），**不改原文件**。
  - 本地播放会读取音频文件内嵌的歌词。
- **下载**：将当前歌曲保存到 `Music/musyc/`，写入标题、歌手、专辑、封面与带时间戳的 LRC 歌词（MP3 使用 ID3，FLAC 使用 Vorbis Comment / PICTURE）。街声是 HLS 流，暂不支持离线下载。
- **网易云解灰**（内置原生实现，不用看广告）：依次尝试酷我、咪咕、酷狗，仍失败时回退官方 30 秒试听。
- **播放与系统集成**：Media3 后台播放、通知栏 / 锁屏 / 快捷设置媒体卡片（含封面与播放控制）、播放队列、顺序 / 列表循环 / 单曲 / 随机四种模式、进度拖动、定时关闭（15 / 30 / 45 / 60 / 90 分钟）、重启后自动恢复上次歌曲 / 队列 / 进度、不可播放自动跳过。
- **隐私与版权说明**：首次启动展示隐私政策与版权说明，说明本地存储、权限用途、网络请求与版权提示；选择不同意会退出应用。
- **更新检查**：每次启动在后台查询 GitHub Releases 最新版本；发现新版本时弹出更新说明，点「下载更新」用浏览器打开 APK 地址。
- **复古点阵界面**：全局使用内置的寒蝉点阵体 ChillBitmap 16px（OFL-1.1），并针对点阵字形调整了行距。

#### Android 安装与构建

- 从 [Releases](https://github.com/rustardust/musyc/releases/latest) 下载最新安装包（当前发布：**`musyc-0.6.1.apk`**）。
- 在手机上允许「安装未知来源应用」后安装。
- 从 **0.4.7** 起更换了签名密钥；如果已安装使用旧签名的版本（例如 0.4.5），需要先卸载旧版。
- 源码构建需要 JDK 21 与 Android SDK platform 35：

```bash
cd android
# 如需要，先在 android/local.properties 写入 sdk.dir=/path/to/Android/Sdk
./gradlew :app:assembleDebug      # Debug APK
./gradlew :app:assembleRelease    # Release APK（检测到 android/keystore.properties 时使用其签名）
```

产物分别位于 `android/app/build/outputs/apk/debug/app-debug.apk` 与 `android/app/build/outputs/apk/release/app-release.apk`。当前版本：**0.6.1（versionCode 26）**。

## 桌面端安装

```bash
git clone https://github.com/rustardust/musyc.git
cd musyc
./install.sh
```

`install.sh` 会构建并安装：

- `musyc` → `~/.local/bin/musyc`
- 内置 TOML 源与 `api-server` → `~/.local/share/musyc/`

启动本机 API 服务（默认 `127.0.0.1:3000`），然后运行 TUI：

```bash
~/.local/share/musyc/api-server/start.sh
musyc
# 停止本机 API 服务：
~/.local/share/musyc/api-server/stop.sh
```

环境要求：Linux（PipeWire 或 PulseAudio）、Rust 1.88+、Node.js 18+（含 npm），以及位于 `PATH` 中的 `ffmpeg`。编译依赖：Fedora 安装 `alsa-lib-devel pkg-config`；Debian / Ubuntu 安装 `libasound2-dev pkg-config`。

首次启动会生成 `~/.config/musyc/config.toml`。常用配置：

- `[local] dir` — 本地扫描目录（默认 `~/Music/playlist`）
- `[local] output_dir` — 补全标签副本目录（默认 `~/Music/musyc/local`）
- `[download] dir` — 下载目录（默认 `~/Music/musyc/download`）
- `[home] entries` — 首页三个在线槽位绑定的源 ID

自定义歌单源放在 `~/.config/musyc/sources/*.toml`。桌面端解灰配置由 `api-server` 读取：

```bash
# 逗号分隔；可选 qq / kugou / kuwo / bodian / migu / joox / bilibili / bilivideo / pyncmd / ytdlp / youtube / youtubedl
MUSYC_UNBLOCK_SOURCES=kuwo,bodian,migu,kugou,bilibili \
  ~/.local/share/musyc/api-server/start.sh

# 允许无损 FLAC 替代源（体积明显更大）；或调整解灰超时（毫秒，最大 20000）
MUSYC_UNBLOCK_FLAC=1 MUSYC_UNBLOCK_TIMEOUT_MS=12000 \
  ~/.local/share/musyc/api-server/start.sh
```

Android 端使用内置原生解灰，不读取这些环境变量。

## 隐私与版权

musyc 只是播放器，不拥有、不存储、不分发任何音乐作品。网络音频仅限个人试听：下载或缓存的音乐请在 **24 小时内删除**，禁止传播或商用。因使用本软件产生的版权问题由使用者自行承担。

应用本身不收集个人信息、不要求账号、不包含广告或统计 SDK。设置、歌单源、最近播放与隐私提示确认状态都只保存在本机。网络请求仅用于加载歌单、搜索结果、封面、歌词、元数据、音频流与版本更新信息。

## 许可与致谢

Copyright © 2026 rustardust，以 **GPL-3.0-or-later** 发布，见 [LICENSE](LICENSE)。

- 网易云接口能力参考 [netease-cloud-music-api-alger](https://github.com/algerkong/netease-cloud-music-api)。
- 解灰协议 / 参考实现：[UnblockNeteaseMusic/server](https://github.com/UnblockNeteaseMusic/server)（LGPL-3.0）；桌面端使用其服务端实现，Android 端为兼容其协议的原生实现。
- 交互灵感：[go-musicfox](https://github.com/go-musicfox/go-musicfox)、[AlgerMusicPlayer](https://github.com/algerkong/AlgerMusicPlayer)。
- Android 视觉语言改编自 [Sublaky](https://github.com/pelikano3491/sublaky)（MIT License，© 2026 Sublaky contributors）。
- 内置字体：寒蝉点阵体 ChillBitmap 16px，SIL Open Font License 1.1；许可文本见 `android/app/src/main/assets/licenses/ChillBitmap_16px_License.txt`。
