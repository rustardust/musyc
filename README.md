# musyc

[![CI](https://github.com/rustardust/musyc/actions/workflows/ci.yml/badge.svg)](https://github.com/rustardust/musyc/actions/workflows/ci.yml)
[![Latest release](https://img.shields.io/github/v/release/rustardust/musyc)](https://github.com/rustardust/musyc/releases)
[![License: GPL v3](https://img.shields.io/badge/License-GPL_v3-blue.svg)](LICENSE)

**A playlist-driven music box for your terminal and your phone.**

English | [简体中文](README.zh-CN.md)

musyc is an open-source music player built around curated playlists instead of a huge searchable library. It ships with two independent clients:

- **Desktop TUI** — written in Rust with `ratatui`; plays through PipeWire/PulseAudio and integrates with MPRIS.
- **Android app** — Kotlin, Jetpack Compose and Media3; talks to sources directly and does **not** need the desktop `api-server` to run.

Both clients work without an account. Put on a playlist, let it play, and keep the interface out of the way.

## Design

- **Playlists, not a library.** The home screen is a small collection of playlists and local music. Pick one and listen.
- **Pluggable sources.** Built-in sources sit next to local files and `sources/*.toml` definitions. On Android you can add, remove and import sources from the 歌单源 manager.
- **Official interfaces first.** No login is required. For NetEase Cloud Music, official links are preferred; when a track is VIP-only, region-locked or only has a 30-second preview, musyc tries alternative sources and falls back to the official preview if nothing else works.
- **Minimal by default.** A single deck, a compact collection and a few keyboard shortcuts on desktop; a fixed retro cassette deck and four-tab navigation on Android.
- **Local by default.** No account, no ads and no analytics SDK. Settings, playlists and recent history stay on the device.

## Features

### Desktop TUI

- **Home with five entries**: three configurable online playlist slots, the local library and recently played.
- **Built-in sources**:
  - NetEase Original Chart (100 tracks)
  - StreetVoice recommendations (50 tracks, via the local API server)
  - Indie (雀乐) latest 20 issues
- **Additional pluggable sources** shipped in `sources/*.toml`: Audius Weekly, FMA Weekly, Jamendo Singer-Songwriter and StreetVoice Alternative. Custom TOML sources can be added too.
- **Search**: NetEase songs (up to 50 results) and playlists (up to 50 results); open a path, link, song/playlist ID or M3U list.
- **Netease unblocking**: through the bundled local `api-server` and UnblockNeteaseMusic. Sources and FLAC/timeout behavior are controlled by environment variables (see below).
- **Lyrics**: collapsible/full-screen TUI lyrics, synced LRC scrolling and plain-text fallback; `l` cycles the lyric modes.
- **Local music**: recursively scans `~/Music/playlist` by default. `t` / `T` enrich one or many tracks using NetEase, then MusicBrainz, then LRCLIB; traditional Chinese is converted before matching. Tagged copies are written to `~/Music/musyc/local` and the original files are left untouched.
- **Downloads**: `d` saves the selected track to `~/Music/musyc/download` and embeds title, artist, album, cover and lyrics.
- **Playback**: four play modes, seek, volume memory, queue/progress restore, sleep timer (`z`), automatic skip of unplayable tracks and MPRIS media controls.

#### Keyboard shortcuts

| Key | Action |
| --- | --- |
| `j` / `k`, `↓` / `↑` | Move through the list |
| `g` / `G` | First / last item |
| `Enter` | Open / play |
| `Esc` | Go back one level / return home |
| `/` `f` `o` | Search songs / search playlists / open path, link, ID or M3U |
| `Space` | Play / pause |
| `]` / `[` | Next / previous track |
| `←` / `→` | Seek back / forward 5 seconds |
| `+` / `-` | Volume up / down |
| `r` | Cycle play mode |
| `l` | Lyrics: expand → full screen → off |
| `z` | Sleep timer (empty input cancels) |
| `PageUp` / `PageDown` | Scroll lyrics |
| `t` / `T` | Enrich selected track / enrich all missing tags |
| `x` / `Delete` | Remove a recently played entry |
| `d` | Download the selected track |
| `R` | Refresh the current section |
| `s` | Change the source on an online home slot |
| `?` | Shortcut help |
| `q` | Quit |

### Android app

- **Fixed cassette deck**: a tactile, Sublaky-inspired player panel with cassette artwork, 32-band real-time spectrum, custom progress control and transport buttons. The deck stays fixed across pages; the bottom bar switches between **唱机 / 搜索 / 本地 / 最近**.
- **Home collection**: seven built-in playlist sources are available:
  - 网易原创 / 街声推荐 / 街声 Alternative / 雀乐推荐 (latest 20 issues) / Audius 本周 / Jamendo 创作歌手 / FMA 本周排行.
  - FMA and StreetVoice Alternative are hidden by default and can be added from the **歌单源** manager. Press **打开** in the top-right corner of the home screen and choose **歌单源** to add or remove built-in sources or import a desktop-compatible `.toml` source. Newly added playlist sources are placed first in the list.
- **Search**: switch between songs and playlists; each returns up to 50 results; pressing Enter or the **搜索** button hides the keyboard after searching. Open a NetEase playlist and add it to your home sources with one tap; the added source is placed first.
- **Open links**: paste a NetEase song/playlist link or ID, a local audio URI or an M3U list from the **打开** dialog.
- **Full-screen lyrics**: synced LRC with automatic scrolling, plain-text fallback, automatic reload when the track changes and a **译文** button in the top-right corner. NetEase tracks with translations show them automatically with the button in amber; tap it to turn the button white and hide the translation, or tap again to show it. The visibility choice is remembered across songs and app restarts. When no translation is loaded, tapping **译文** requests a match from NetEase.
- **Local music**:
  - Fixed directory: **`Music/musyc/`** inside shared storage (usually `/storage/emulated/0/Music/musyc/`).
  - Scanned automatically at startup and when entering the **本地** tab; use **刷新** to rescan after copying files.
  - **Tag enrichment** supports MP3 and FLAC. It matches the track on NetEase (or uses embedded metadata) and writes title, artist, album, cover and timestamped LRC lyrics into a **new tagged copy** in `Music/musyc/` (`Artist - Title.mp3/flac`). The original file is never modified.
  - **Embedded lyrics** in local audio files are read and shown on the lyrics screen.
- **Downloads**: save the current track to `Music/musyc/` and embed title, artist, album, cover and timestamped LRC lyrics (ID3 for MP3, Vorbis Comment/PICTURE for FLAC). StreetVoice HLS streams are not downloadable.
- **Netease unblocking** (built in, no ads): tries Kuwo, Migu and Kugou alternatives, then falls back to the official 30-second preview.
- **Playback & system integration**: background playback via Media3, notification/lock-screen/Quick Settings media card with artwork, play/pause/previous/next controls, queue, four play modes (order, list loop, single, shuffle), seek, sleep timer (15/30/45/60/90 minutes), automatic restore of the last track, queue and position after a restart, and automatic skipping of unplayable tracks.
- **Privacy & copyright dialog**: shown on first launch; it explains local storage, permissions, network requests and copyright before you continue. Declining exits the app.
- **Update check**: on startup the app queries the latest GitHub Release and, if a newer version exists, shows update notes with a button that opens the APK download link in the browser.
- **Built-in retro pixel UI**: uses the bundled ChillBitmap 16px font throughout, with extra line spacing for readability.

#### Android installation & build

- Download the latest APK from [Releases](https://github.com/rustardust/musyc/releases/latest) — current release: **`musyc-0.5.11.apk`**.
- Enable “Install unknown apps” for your browser/file manager and install it.
- Starting with **0.4.7** the app uses a new signing key. If you have an older build signed with the previous key (e.g. 0.4.5), uninstall it first.
- Build from source (requires JDK 21 and Android SDK platform 35):

```bash
cd android
# Configure android/local.properties with sdk.dir=/path/to/Android/Sdk if needed
./gradlew :app:assembleDebug      # debug APK
./gradlew :app:assembleRelease    # release APK (uses android/keystore.properties if present)
```

Outputs are written to `android/app/build/outputs/apk/debug/app-debug.apk` and `android/app/build/outputs/apk/release/app-release.apk`. Current version: **0.5.11 (versionCode 23)**.

## Desktop installation

```bash
git clone https://github.com/rustardust/musyc.git
cd musyc
./install.sh
```

`install.sh` builds and installs:

- `musyc` → `~/.local/bin/musyc`
- built-in TOML sources and `api-server` → `~/.local/share/musyc/`

Start the local API server (default `127.0.0.1:3000`), then launch the TUI:

```bash
~/.local/share/musyc/api-server/start.sh
musyc
# stop the API server with:
~/.local/share/musyc/api-server/stop.sh
```

Requirements: Linux with PipeWire or PulseAudio, Rust 1.88+, Node.js 18+ with npm, and `ffmpeg` in `PATH`. Build dependencies: on Fedora install `alsa-lib-devel pkg-config`; on Debian/Ubuntu install `libasound2-dev pkg-config`.

On first launch, `~/.config/musyc/config.toml` is created. Useful settings:

- `[local] dir` — directory scanned by the local library (default `~/Music/playlist`)
- `[local] output_dir` — where tag-enriched copies are written (default `~/Music/musyc/local`)
- `[download] dir` — download destination (default `~/Music/musyc/download`)
- `[home] entries` — playlist source IDs bound to the three online home slots

Custom sources live in `~/.config/musyc/sources/*.toml`. The desktop unblocking configuration is read by the `api-server`:

```bash
# Comma-separated alternatives; valid values include:
# qq, kugou, kuwo, bodian, migu, joox, bilibili, bilivideo, pyncmd, ytdlp, youtube, youtubedl
MUSYC_UNBLOCK_SOURCES=kuwo,bodian,migu,kugou,bilibili \
  ~/.local/share/musyc/api-server/start.sh

# Allow lossless FLAC alternatives (much larger files) and/or change timeout (ms, max 20000)
MUSYC_UNBLOCK_FLAC=1 MUSYC_UNBLOCK_TIMEOUT_MS=12000 \
  ~/.local/share/musyc/api-server/start.sh
```

The Android client uses its own native unblocking implementation and ignores these environment variables.

## Privacy & legal

musyc is a player, not a music provider. It does not host, store or distribute any music. Network audio is for personal preview only: delete cached or downloaded files within **24 hours** and do not redistribute or use them commercially. You are responsible for how you use the app and for any copyright obligations in your jurisdiction.

The app itself does not collect personal information, require an account or include advertising/analytics SDKs. Settings, source definitions, recent history and the privacy-dialog acknowledgement are stored locally on the device. Network requests are made only to load playlists, search results, artwork, lyrics, metadata, audio streams and release information.

## License & credits

Copyright © 2026 rustardust. Licensed under **GPL-3.0-or-later** — see [LICENSE](LICENSE).

- NetEase API capabilities inspired by [netease-cloud-music-api-alger](https://github.com/algerkong/netease-cloud-music-api).
- Unblocking protocol/reference implementation: [UnblockNeteaseMusic/server](https://github.com/UnblockNeteaseMusic/server) (LGPL-3.0); the desktop uses its server implementation, the Android client implements compatible requests natively.
- Interaction inspiration: [go-musicfox](https://github.com/go-musicfox/go-musicfox) and [AlgerMusicPlayer](https://github.com/algerkong/AlgerMusicPlayer).
- Android visual language adapted from [Sublaky](https://github.com/pelikano3491/sublaky) (MIT License, © 2026 Sublaky contributors).
- Bundled font: ChillBitmap 16px (寒蝉点阵体), SIL Open Font License 1.1; license text is in `android/app/src/main/assets/licenses/ChillBitmap_16px_License.txt`.
