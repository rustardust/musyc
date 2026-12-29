# musyc for Android

The standalone Android client of [musyc](../README.md) — Kotlin, Jetpack Compose and Media3. It talks to music sources directly and does not require the desktop `api-server`. For the full project documentation see the main [English README](../README.md) or [简体中文 README](../README.zh-CN.md).

## Highlights

- Retro cassette deck with real-time spectrum, custom progress control and transport buttons; fixed deck across pages and four-tab navigation (**唱机 / 搜索 / 本地 / 最近**).
- Seven built-in playlist sources: 网易原创, 街声推荐, 街声 Alternative, 雀乐推荐 (latest 20 issues), Audius 本周, Jamendo 创作歌手 and FMA 本周排行. FMA and StreetVoice Alternative are hidden by default and can be added from **打开 → 歌单源**; newly added sources are placed first in the home list, and custom desktop-compatible `.toml` sources can also be imported there.
- NetEase song and playlist search (up to 50 results each); open links, IDs, local audio URIs and M3U lists; add an opened NetEase playlist to the home sources.
- Full-screen lyrics with synced LRC scrolling, plain-text fallback, automatic reload on track change and a **译文** button. Translations are shown by default with the button in amber; tap to turn it white and hide them. The visibility choice is remembered across songs and app restarts. Without a translation, tapping **译文** attempts a NetEase match.
- Local music fixed to **`Music/musyc/`** (`/storage/emulated/0/Music/musyc/`): automatic scan, refresh, embedded-lyrics reading, and MP3/FLAC tag enrichment that writes a new tagged copy (title, artist, album, cover and LRC lyrics) without touching the original.
- Download the current song to `Music/musyc/` with embedded tags and timestamped lyrics; StreetVoice HLS streams are not downloadable.
- Native NetEase unblocking (Kuwo → Migu → Kugou → official 30-second preview), background playback, notification/lock-screen/Quick Settings media card with artwork, queue, four play modes, seek, sleep timer and automatic skip.
- First-launch privacy & copyright dialog; startup GitHub Release update check; no account, ads or analytics SDK.

## Build

Requires JDK 21 and Android SDK platform 35. Configure `android/local.properties` with `sdk.dir=...` if needed.

```bash
cd android
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease   # uses android/keystore.properties when present
```

APKs: `app/build/outputs/apk/debug/app-debug.apk` and `app/build/outputs/apk/release/app-release.apk`. Current version: **0.5.11 (versionCode 23)**.

## Notes

- Only public, no-login endpoints are used. NetEase VIP/copyright tracks are matched by title/artist against alternative public sources (MP3 alternatives; lossless FLAC is not requested) and fall back to the official 30-second preview or are skipped when nothing is available.
- StreetVoice streams are HLS and are played directly by ExoPlayer.
- NetEase direct links are time-limited and resolved on demand.
- The native unblocking protocol is based on [UnblockNeteaseMusic/server](https://github.com/UnblockNeteaseMusic/server) (LGPL-3.0); desktop `MUSYC_UNBLOCK_*` environment variables are not read on Android.
- Visual language adapted from [Sublaky](https://github.com/pelikano3491/sublaky) (MIT). Bundled ChillBitmap 16px font is under OFL-1.1 (`app/src/main/assets/licenses/ChillBitmap_16px_License.txt`).
