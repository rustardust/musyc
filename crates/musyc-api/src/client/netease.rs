use super::*;

impl ApiClient {
    pub async fn search_songs(&self, keywords: &str, limit: u32, offset: u32) -> Result<Vec<Song>> {
        let v = self
            .get(
                "cloudsearch",
                vec![
                    ("keywords", keywords.to_string()),
                    ("type", "1".into()),
                    ("limit", limit.to_string()),
                    ("offset", offset.to_string()),
                ],
            )
            .await?;
        let songs = v
            .pointer("/result/songs")
            .and_then(Value::as_array)
            .map(|arr| arr.iter().filter_map(dto::song_from).collect::<Vec<_>>())
            .unwrap_or_default();
        if songs.is_empty() {
            // 回退旧接口（字段是 artists / album）
            let v = self
                .get(
                    "search",
                    vec![
                        ("keywords", keywords.to_string()),
                        ("type", "1".into()),
                        ("limit", limit.to_string()),
                        ("offset", offset.to_string()),
                    ],
                )
                .await?;
            return Ok(v
                .pointer("/result/songs")
                .and_then(Value::as_array)
                .map(|arr| arr.iter().filter_map(dto::song_from).collect())
                .unwrap_or_default());
        }
        Ok(songs)
    }

    pub async fn search_playlists(&self, keywords: &str, limit: u32) -> Result<Vec<Playlist>> {
        let v = self
            .get(
                "cloudsearch",
                vec![
                    ("keywords", keywords.to_string()),
                    ("type", "1000".into()),
                    ("limit", limit.to_string()),
                ],
            )
            .await?;
        Ok(v.pointer("/result/playlists")
            .and_then(Value::as_array)
            .map(|arr| arr.iter().filter_map(dto::playlist_from).collect())
            .unwrap_or_default())
    }

    pub async fn song_detail(&self, ids: &[String]) -> Result<Vec<Song>> {
        if ids.is_empty() {
            return Ok(Vec::new());
        }
        // 一次请求太多 ID 会让 URL 过长，分块查询并保持原顺序。
        const CHUNK: usize = 100;
        let mut songs = Vec::with_capacity(ids.len());
        for chunk in ids.chunks(CHUNK) {
            let v = self
                .get("song/detail", vec![("ids", chunk.join(","))])
                .await?;
            songs.extend(
                dto::array_of(&v, &["songs"])
                    .iter()
                    .filter_map(dto::song_from),
            );
        }
        Ok(songs)
    }

    pub async fn song_url(&self, id: &str, quality: Quality) -> Result<Option<SongUrl>> {
        match self.song_url_v1(id, quality).await {
            Ok(Some(url)) => Ok(Some(url)),
            // song/url/v1 被上游 -460 风控时不要直接放弃：旧接口 song/url?id&br=
            // 返回的是标准音质（br=128010），至少能让歌放出声来。
            Ok(None) => self.song_url_legacy(id).await,
            Err(e) => match self.song_url_legacy(id).await {
                Ok(Some(url)) => Ok(Some(url)),
                // 旧接口也没有结果时保留 v1 的错误（例如 -460 风控），
                // 让上层能识别并直接走解灰，而不是继续逐档重试。
                Ok(None) | Err(_) => Err(e),
            },
        }
    }

    /// 调用本机 api-server 的 UnblockNeteaseMusic 解灰路由。
    /// 失败时返回可读原因，由解析器决定是否回退官方试听。
    pub async fn unblock_url(&self, id: &str) -> Result<UnblockUrl> {
        let v = self
            .get_local("musyc/unblock", vec![("id", id.to_string())])
            .await?;
        if !v.get("ok").and_then(Value::as_bool).unwrap_or(false) {
            let msg = v
                .get("error")
                .and_then(Value::as_str)
                .filter(|s| !s.trim().is_empty())
                .unwrap_or("解灰无可用音源");
            return Err(Error::Api(msg.to_string()));
        }
        let url = v
            .get("url")
            .and_then(Value::as_str)
            .map(str::trim)
            .filter(|u| u.starts_with("http://") || u.starts_with("https://"))
            .ok_or_else(|| Error::Api("解灰返回的播放地址无效".into()))?;
        let format = v
            .get("format")
            .and_then(Value::as_str)
            .map(|s| s.trim().trim_start_matches('.').to_ascii_lowercase())
            .filter(|s| {
                !s.is_empty() && s.len() <= 5 && s.chars().all(|c| c.is_ascii_alphanumeric())
            })
            .unwrap_or_else(|| "mp3".into());
        Ok(UnblockUrl {
            url: url.to_string(),
            source: v
                .get("source")
                .and_then(Value::as_str)
                .unwrap_or("")
                .to_string(),
            br: v.get("br").and_then(Value::as_u64).unwrap_or(0),
            format,
        })
    }

    pub async fn lyric(&self, id: &str) -> Result<RawLyric> {
        let v = match self.get("lyric/new", vec![("id", id.to_string())]).await {
            Ok(v) => v,
            Err(_) => {
                let old = self.get("lyric", vec![("id", id.to_string())]).await?;
                return Ok(RawLyric {
                    lrc: old
                        .pointer("/lrc/lyric")
                        .and_then(Value::as_str)
                        .unwrap_or("")
                        .to_string(),
                    tlyric: old
                        .pointer("/tlyric/lyric")
                        .and_then(Value::as_str)
                        .unwrap_or("")
                        .to_string(),
                });
            }
        };
        Ok(RawLyric {
            lrc: v
                .pointer("/lrc/lyric")
                .and_then(Value::as_str)
                .unwrap_or("")
                .to_string(),
            tlyric: v
                .pointer("/tlyric/lyric")
                .and_then(Value::as_str)
                .unwrap_or("")
                .to_string(),
        })
    }

    pub async fn playlist_meta(&self, id: &str) -> Result<Playlist> {
        let v = self
            .get("playlist/detail", vec![("id", id.to_string())])
            .await?;
        v.pointer("/playlist")
            .and_then(dto::playlist_from)
            .ok_or_else(|| Error::Api("歌单不存在".into()))
    }

    pub async fn playlist_tracks(&self, id: &str, limit: u32, offset: u32) -> Result<Vec<Song>> {
        // `/playlist/track/all` 一次拉上千首很容易被上游重置，按 100 首分页。
        const PAGE: u32 = 100;
        let limit = limit.max(1);
        let mut songs = Vec::new();
        let mut offset = offset;
        while (songs.len() as u32) < limit {
            let want = PAGE.min(limit - songs.len() as u32);
            let v = self
                .get(
                    "playlist/track/all",
                    vec![
                        ("id", id.to_string()),
                        ("limit", want.to_string()),
                        ("offset", offset.to_string()),
                    ],
                )
                .await?;
            let page = dto::array_of(&v, &["songs"]);
            let count = page.len();
            songs.extend(page.iter().filter_map(dto::song_from));
            if count < want as usize {
                break;
            }
            offset += count as u32;
        }
        songs.truncate(limit as usize);
        Ok(songs)
    }

    /// 拉取歌单全部曲目（与 Android 一致，不设 1000 首上限）。
    pub async fn playlist_tracks_all(&self, id: &str) -> Result<Vec<Song>> {
        self.playlist_tracks(id, u32::MAX, 0).await
    }

    /// 网易原创榜前 N 首（榜单 ID 2884035）。
    pub async fn original_chart(&self, limit: u32) -> Result<Vec<Song>> {
        self.playlist_tracks("2884035", limit, 0).await
    }
}
