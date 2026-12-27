# musyc

[![CI](https://github.com/rustardust/musyc/actions/workflows/ci.yml/badge.svg)](https://github.com/rustardust/musyc/actions/workflows/ci.yml)
[![Release](https://img.shields.io/github/v/release/rustardust/musyc)](https://github.com/rustardust/musyc/releases)
[![License: GPL v3](https://img.shields.io/badge/License-GPL_v3-blue.svg)](LICENSE)

> 歌单驱动的音乐盒。

## 设计理念

**歌单，而不是曲库。** musyc 不试图做一个「什么都能搜到」的音乐平台。首页就是几张歌单：三个在线槽位，一个本地槽位。选一张，听下去。

**歌单可插拔。** 首页前三个在线入口不是写死的。光标停在入口上按 `s`，就能换成任意已加载的源——内置的网易原创、街声推荐、雀乐推荐，或自己写的 TOML 源。第四位固定为本地列表，第五位是最近播放。

**无登录，官方优先。** 不登录任何账号。网易云优先走官方直链；只有官方仅返回 30 秒试听或拿不到直链时，桌面端才通过本机 API 内的 UnblockNeteaseMusic 尝试替代音源，Android 端则使用内置原生解灰；仍失败则回退官方试听或跳过。

**极简主义。** 单一首页、五个入口、一个列表。`Esc` 逐级返回，并停在上次的位置；没有多层侧栏，没有冗余面板。

## 功能

- **五个入口**：网易原创 / 街声推荐 / 雀乐推荐 / 本地列表 / 最近播放，一屏直达。
- **网易云**：优先官方直链；官方只有试听或不可用时，桌面端经本机 API 尝试 UnblockNeteaseMusic（默认源：酷我 / 波点 / 咪咕 / 酷狗 / B站），失败才回退官方 30 秒试听；支持单曲搜索、歌单搜索、链接 / ID / M3U 打开。无法播放自动跳过。
- **街声 / 雀乐**：经本机 API 转发（街声 HLS → MP3，雀乐直接取 CDN MP3），带歌词。
- **Audius**：免费开放 API，热门榜直接播放，无需登录；作为可插拔源出现在换源列表。
- **本地音乐**：递归扫描目录，按 `歌手 - 标题` 识别；`t` 转换选中、`T` 批量补全，先查网易云，再回退 MusicBrainz 与 LRCLIB，繁体先转简再匹配。**转换副本写入独立目录，原始文件不动**。
- **歌词**：默认关闭；`l` 循环「展开 → 纯享 → 关闭」。LRC 自动滚动，纯文本歌词按宽度换行。
- **播放**：四种播放模式，进度 seek，音量记忆，退出保存队列与进度，下次启动停在原位置。
- **定时关闭**：`z` 输入分钟数，到点自动退出；输入框留空回车即可取消。
- **下载**：`d` 下载选中歌曲到 `~/Music/musyc/download/`，自动写入标题 / 歌手 / 专辑 / 歌词 / 封面。
- **换源**：首页三个在线槽位可任意改绑，配置持久化。
- **MPRIS**：媒体键、`playerctl`、桌面媒体控件（Linux）。

### 快捷键

| 按键 | 作用 |
| --- | --- |
| `j` / `k`、`↓` / `↑` | 上下移动 |
| `g` / `G` | 列表首 / 尾 |
| `Enter` | 进入 / 播放 |
| `Esc` | 返回上一级 / 回首页 |
| `/` `f` `o` | 单曲搜索 / 歌单搜索 / 打开路径·链接·ID·M3U |
| `Space` | 播放 / 暂停 |
| `]` / `[` | 下一首 / 上一首 |
| `←` / `→` | 快退 / 快进 5 秒 |
| `+` / `-` | 音量 |
| `r` | 播放模式 |
| `l` | 歌词：展开 → 纯享 → 关闭 |
| `z` | 定时关闭 |
| `PageUp` / `PageDown` | 滚动歌词 |
| `t` / `T` | 转换选中 / 批量补全 |
| `x` / `Delete` | 删除最近播放记录 |
| `d` | 下载 |
| `R` | 刷新当前栏目 |
| `s` | 换源 |
| `?` | 快捷键帮助 |
| `q` | 退出 |

## 使用说明

### 桌面端

1. 按下方「安装」启动本机 API 与 `musyc`。首次启动会在 `~/.config/musyc/config.toml` 生成配置。
2. 首页五个入口：前三个在线歌单可换源，第四个是本地列表，第五个是最近播放。`j` / `k` 或方向键移动，`Enter` 进入 / 播放，`Esc` 逐级返回。
3. **本地音乐**：默认递归扫描 `~/Music/playlist`；把音频放入该目录后进入本地列表即可看到，按 `R` 刷新。选中歌曲按 `t` 补全单曲，按 `T` 批量补全缺失标签：先匹配网易云，失败回退 MusicBrainz 与 LRCLIB；带标签的副本写入 `~/Music/musyc/local`，**原文件不改**。可在 `~/.config/musyc/config.toml` 的 `[local]` 中修改 `dir`（扫描目录）与 `output_dir`（副本目录）。
4. **下载**：按 `d` 下载当前歌曲，默认保存到 `~/Music/musyc/download`，自动写入标题 / 歌手 / 专辑 / 歌词 / 封面；可在 `[download] dir` 修改保存目录。
5. **打开本机路径 / 链接 / ID / M3U**：按 `o` 输入。自定义歌单源放在 `~/.config/musyc/sources/*.toml`；在首页在线入口上按 `s` 换源（仅影响前三个在线入口，本地与最近播放固定）。
6. 其余快捷键见上方表格。

## Android 客户端

`android/` 是一个独立的 Android App（Kotlin + Jetpack Compose + Media3），不依赖电脑上的 api-server，直接连接各在线源；网易云 VIP / 版权曲目内置原生解灰（酷我、咪咕、酷狗，无需看广告，失败回退官方 30 秒试听）。

功能：首页歌单收藏（网易原创 / 街声 / Audius / Jamendo 等可添加与移除，雀乐按期，本地音乐自动扫描 `Music/musyc`，最近播放）；歌单源管理可添加 / 移除内置源或导入自定义 `.toml`；单曲与歌单搜索、打开链接 / ID；全页歌词（点击播放条或面板「词」展开）；顺序 / 列表循环 / 单曲 / 随机四种播放模式；播放队列；本地标签补全（匹配网易云后生成带封面与歌词的标签副本，原文件不动）；最近播放可逐条移除；下载到 `Music/musyc`；定时关闭；系统通知栏 / 锁屏 / 快捷设置媒体控制。

### 安装与更新

- **安装包**：从 [Releases](https://github.com/rustardust/musyc/releases/latest) 下载最新 APK（当前发布为 `musyc-0.5.4.apk`），在手机上允许「安装未知来源应用」后安装。0.4.7 起更换了签名密钥，如已安装 0.4.5 需先卸载旧版再安装。
- **启动自动检测更新**：每次启动 App 时会在后台请求 GitHub Releases 最新版本并与当前版本比较；若有新版本，弹出「发现新版本」对话框展示更新说明，点「下载更新」用浏览器打开最新 APK 下载地址，点「稍后」关闭。没有新版本、没有网络或请求失败时会静默跳过，不影响启动与使用；也可以随时从上方 Releases 页面手动下载安装。
- **自行构建**：运行 `cd android && ./gradlew :app:assembleDebug`，需要 JDK 21 和 Android SDK（platform 35）；先在 `android/local.properties` 配置 `sdk.dir`。产物在 `android/app/build/outputs/apk/debug/app-debug.apk`。当前版本为 `0.5.4`（含原生解灰）。

### 基本操作

- **底部栏**：`唱机`（首页）、`搜索`、`本地`、`最近`。任何页面底部都显示磁带播放面板 / 底栏导航。
- **唱机首页**：顶部为播放面板（播放模式、上一首 / 播放暂停 / 下一首、进度拖动、歌词、右上角 ⋮ 菜单：播放队列 / 下载当前歌曲 / 定时关闭）；下方「歌单收藏」列出各在线源、雀乐推荐、本地与最近；点右侧「歌单源」可添加 / 移除内置源或导入 `.toml`。
- **搜索**：顶部输入关键词，可搜索单曲和歌单；点歌曲播放，点歌单进入列表。
- **播放与歌词**：点击播放条或面板上的「词」进入全页歌词；支持带时间戳 LRC 同步滚动与纯文本歌词。播放队列、下载当前歌曲与定时关闭都在面板右上角 ⋮ 菜单中。
- **最近**：记录最近播放的歌曲，可逐条删除。

### 本地音乐

- **目录**：Android 端固定扫描手机内部存储的 `Music/musyc/`（即 `~/Music/musyc/`，通常为 `/storage/emulated/0/Music/musyc/`）。下载的歌曲也保存到这里。
- **自动扫描**：进入「本地」底部栏时会自动扫描该目录；首次使用需授予音频权限（Android 13+ 为「音乐和音频」权限，旧版为存储读取权限）。若看不到新放入的文件，点本地列表右上角「刷新」重新扫描。
- **播放**：按 MediaStore 音频索引播放 `Music/musyc/` 里的音频文件（支持系统可解码的 MP3、FLAC 等格式）。
- **标签补全**：本地列表右上角「补全」可批量处理，或点击单曲右侧的魔棒图标。补全仅支持 **MP3 / FLAC**：会联网匹配网易云歌曲，将标题、歌手、专辑、封面与 LRC 歌词写入**新副本**保存到 `Music/musyc/`（文件名形如 `歌手 - 歌名.mp3/flac`），**原文件不改**；完成后刷新列表即可看到带标签的新文件。标题、歌手、专辑三项都有值时会视为标签完整而跳过。
- **下载标签**：播放面板 ⋮ →「下载当前歌曲」会把音频保存到 `Music/musyc/`，并写入标题、歌手、专辑、封面与带时间戳的 LRC 歌词（MP3 使用 ID3，FLAC 使用 Vorbis Comment / PICTURE）。本地播放会读取文件内嵌歌词显示。

## 安装

```bash
git clone https://github.com/rustardust/musyc.git
cd musyc
./install.sh                 # 构建并安装到 ~/.local/bin；安装内置源与 API 服务到 ~/.local/share/musyc/

~/.local/share/musyc/api-server/start.sh   # 启动本机 API，默认 127.0.0.1:3000（stop.sh 停止）
musyc
```

需要 Linux（PipeWire / PulseAudio）、Rust 1.88+、Node.js 18+（含 npm）、`ffmpeg` 在 `PATH` 中。编译依赖：Fedora 装 `alsa-lib-devel pkg-config`，Debian / Ubuntu 装 `libasound2-dev pkg-config`。

桌面端解灰默认开启并优先最高码率（默认不取 FLAC，避免单首歌体积过大）；如需调整，在启动 API 前设置环境变量（Android 端使用内置原生解灰，不读取这些变量）：

```bash
# 逗号分隔；可选 qq / kugou / kuwo / bodian / migu / joox / bilibili / bilivideo / pyncmd / ytdlp / youtube / youtubedl
MUSYC_UNBLOCK_SOURCES=kuwo,bodian,migu,kugou,bilibili \
  ~/.local/share/musyc/api-server/start.sh

# 允许无损 FLAC（体积明显更大）；或调整解灰超时（默认 12000 毫秒，上限 20000）
MUSYC_UNBLOCK_FLAC=1 MUSYC_UNBLOCK_TIMEOUT_MS=12000 \
  ~/.local/share/musyc/api-server/start.sh
```

## 版权

本软件只是播放器，不拥有、不存储、不分发任何音乐作品。网络音频仅限个人试听：试听缓存与下载文件请在 **24 小时内删除**，禁止传播或商用。因使用本软件产生的版权纠纷由使用者自行承担。

版权所有 © 2026 rustardust，以 GPL-3.0-or-later 发布，见 [LICENSE](LICENSE)。接口能力来自 [netease-cloud-music-api-alger](https://github.com/algerkong/netease-cloud-music-api)，解灰能力来自 [UnblockNeteaseMusic/server](https://github.com/UnblockNeteaseMusic/server)（LGPL-3.0；桌面端使用其服务端实现，Android 原生解灰参考其接口协议），交互灵感来自 [go-musicfox](https://github.com/go-musicfox/go-musicfox) 与 [AlgerMusicPlayer](https://github.com/algerkong/AlgerMusicPlayer)。
