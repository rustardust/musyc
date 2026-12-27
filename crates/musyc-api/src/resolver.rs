//! 音源解析：网易云优先官方直链，仅拿不到直链或只有 30 秒试听时
//! 回退本机 API 的 UnblockNeteaseMusic 解灰；雀乐 / 街声使用各自 CDN。

use std::collections::HashMap;
use std::sync::Arc;
use std::time::{Duration, Instant};

use musyc_core::model::{Quality, Song, SourceKind};
use musyc_core::{Error, Result};
use tokio::sync::Mutex;

use crate::client::ApiClient;

#[derive(Debug, Clone)]
pub struct ResolvedSource {
    pub url: String,
    pub provider: String,
    pub br: u64,
    pub format: String,
    /// 是否为试听片段（网易官方 30 秒试听）。
    pub preview: bool,
    /// 解析时顺带拿到的准确时长（街声详情）。
    pub duration_ms: Option<u64>,
    /// 解析时顺带拿到的专辑名（街声详情）。
    pub album: Option<String>,
    /// 解析时顺带拿到的封面（街声详情）。
    pub cover_url: Option<String>,
}

#[derive(Debug, Clone)]
struct CachedSource {
    source: ResolvedSource,
    at: Instant,
}

pub struct Resolver {
    api: Arc<ApiClient>,
    /// 解析结果短时缓存，避免反复触发官方风控。
    cache: Mutex<HashMap<String, CachedSource>>,
}

impl Resolver {
    pub fn new(api: Arc<ApiClient>) -> Self {
        Self {
            api,
            cache: Mutex::new(HashMap::new()),
        }
    }

    /// 解析播放地址。网易云优先官方直链；拿不到直链或只有试听时
    /// 尝试解灰，解灰也失败则保留官方试听作为最后兜底。
    pub async fn resolve(&self, song: &Song, quality: Quality) -> Result<ResolvedSource> {
        let cache_key = format!("{}:{}", song.key(), quality.level());
        if let Some(source) = self.cached(&cache_key).await {
            return Ok(source);
        }

        match song.source {
            SourceKind::Indie => {
                let url = song
                    .play_url
                    .clone()
                    .filter(|u| !u.trim().is_empty())
                    .ok_or_else(|| Error::Api("雀乐歌曲缺少播放地址".into()))?;
                let source = ResolvedSource {
                    url,
                    provider: "雀乐".into(),
                    br: 0,
                    format: "mp3".into(),
                    preview: false,
                    duration_ms: None,
                    album: None,
                    cover_url: None,
                };
                self.remember(&cache_key, &source).await;
                return Ok(source);
            }
            SourceKind::StreetVoice => {
                let detail = self.api.streetvoice_detail(&song.id).await.ok();
                let source = ResolvedSource {
                    url: format!(
                        "{}/musyc/stream/streetvoice/{}",
                        self.api.base_url(),
                        song.id
                    ),
                    provider: "街声".into(),
                    br: 96_000,
                    format: "mp3".into(),
                    preview: false,
                    duration_ms: detail.as_ref().map(|d| d.duration_ms).filter(|d| *d > 0),
                    album: detail
                        .as_ref()
                        .map(|d| d.album.clone())
                        .filter(|a| !a.trim().is_empty()),
                    cover_url: detail.as_ref().and_then(|d| d.cover_url.clone()),
                };
                self.remember(&cache_key, &source).await;
                return Ok(source);
            }
            SourceKind::Audius => {
                let url = song
                    .play_url
                    .clone()
                    .filter(|u| !u.trim().is_empty())
                    .ok_or_else(|| Error::Api("Audius 歌曲缺少播放地址".into()))?;
                let source = ResolvedSource {
                    url,
                    provider: "Audius".into(),
                    br: 0,
                    format: "mp3".into(),
                    preview: false,
                    duration_ms: None,
                    album: None,
                    cover_url: None,
                };
                self.remember(&cache_key, &source).await;
                return Ok(source);
            }
            SourceKind::Local => {
                return Err(Error::Api("本地文件不需要解析音源".into()));
            }
            SourceKind::Custom => {
                // TOML 自定义源（fma-charts / jamendo-playlist / generic-json …）：
                // play_url 已经过探活，直接当可播直链返回。
                let url = song
                    .play_url
                    .clone()
                    .filter(|u| !u.trim().is_empty())
                    .ok_or_else(|| Error::Api("自定义源缺少播放地址".into()))?;
                let format = url
                    .rsplit('.')
                    .next()
                    .and_then(|ext| ext.split(['?', '#']).next())
                    .map(|ext| ext.to_ascii_lowercase())
                    .filter(|ext| ext.len() <= 5 && ext.chars().all(|c| c.is_ascii_alphanumeric()))
                    .unwrap_or_else(|| "mp3".into());
                let source = ResolvedSource {
                    url,
                    provider: song.source_id.clone().unwrap_or_else(|| "自定义".into()),
                    br: 0,
                    format,
                    preview: false,
                    duration_ms: None,
                    album: None,
                    cover_url: None,
                };
                self.remember(&cache_key, &source).await;
                return Ok(source);
            }
            _ => {}
        }

        let mut errors = Vec::new();
        let mut trial = None;

        // 官方直链：从请求档位逐级降档，避免无损不可用导致整首失败。
        let mut level = Some(quality);
        while let Some(q) = level {
            match self.api.song_url(&song.id, q).await {
                Ok(Some(u)) => {
                    let source = ResolvedSource {
                        url: u.url,
                        provider: if u.trial {
                            "网易云·试听".into()
                        } else {
                            "网易云".into()
                        },
                        br: u.br,
                        format: if u.format.is_empty() {
                            "mp3".into()
                        } else {
                            u.format
                        },
                        preview: u.trial,
                        duration_ms: None,
                        album: None,
                        cover_url: None,
                    };
                    if !u.trial {
                        self.remember(&cache_key, &source).await;
                        return Ok(source);
                    }
                    if trial.is_none() {
                        trial = Some(source);
                    }
                    // 官方已经只给试听，降档也只会继续给试听，直接去解灰。
                    break;
                }
                Ok(None) => errors.push(format!("官方直链 {} 为空", q.level())),
                Err(e) => {
                    let risk_control = e.to_string().contains("-460");
                    errors.push(format!("官方直链 {} 失败: {e}", q.level()));
                    // -460 是账号/IP 级风控，换档位也一样，直接走解灰。
                    if risk_control {
                        break;
                    }
                }
            }
            level = q.downgrade();
        }

        // 官方直链只有试听或全部失败时，尝试本机 UnblockNeteaseMusic。
        match self.api.unblock_url(&song.id).await {
            Ok(u) => {
                let label = unblock_source_label(&u.source);
                let source = ResolvedSource {
                    url: u.url,
                    provider: if label.is_empty() {
                        "解灰".into()
                    } else {
                        format!("解灰·{label}")
                    },
                    br: u.br,
                    format: u.format,
                    preview: false,
                    duration_ms: None,
                    album: None,
                    cover_url: None,
                };
                self.remember(&cache_key, &source).await;
                return Ok(source);
            }
            Err(e) => errors.push(format!("解灰不可用: {e}")),
        }

        if let Some(trial) = trial {
            return Ok(trial);
        }

        Err(Error::Api(format!(
            "网易云官方音源不可用（{}）",
            errors.join("；")
        )))
    }

    async fn cached(&self, key: &str) -> Option<ResolvedSource> {
        let mut cache = self.cache.lock().await;
        match cache.get(key) {
            Some(entry) if entry.at.elapsed() < Duration::from_secs(300) => {
                Some(entry.source.clone())
            }
            Some(_) => {
                cache.remove(key);
                None
            }
            None => None,
        }
    }

    async fn remember(&self, key: &str, source: &ResolvedSource) {
        let mut cache = self.cache.lock().await;
        if cache.len() >= 256 {
            cache.clear();
        }
        cache.insert(
            key.to_string(),
            CachedSource {
                source: source.clone(),
                at: Instant::now(),
            },
        );
    }
}

fn unblock_source_label(source: &str) -> &str {
    match source {
        "kuwo" => "酷我",
        "bodian" => "波点",
        "migu" => "咪咕",
        "kugou" => "酷狗",
        "bilibili" | "bilivideo" => "B站",
        "qq" => "QQ音乐",
        "joox" => "JOOX",
        "youtube" | "ytdlp" | "youtubedl" => "YouTube",
        "pyncmd" => "GD音乐台",
        other => other,
    }
}
