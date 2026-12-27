'use strict';

// 网易云解灰：仅在官方直链只有试听或拿不到直链时由 musyc 客户端调用。
// 这里把 UnblockNeteaseMusic/server (enhanced) 嵌入现有 API 服务，
// 不修改网易云官方接口，也不做代理/MITM。

// 实测默认源覆盖较好且响应快；ytdlp/pyncmd 依赖外部环境或容易超时，默认不启用。
const DEFAULT_SOURCES = ['kuwo', 'bodian', 'migu', 'kugou', 'bilibili'];
const KNOWN_SOURCES = new Set([
  'qq',
  'kugou',
  'kuwo',
  'bodian',
  'migu',
  'joox',
  'youtube',
  'youtubedl',
  'ytdlp',
  'bilibili',
  'bilivideo',
  'pyncmd',
]);

function configuredSources() {
  const raw = process.env.MUSYC_UNBLOCK_SOURCES;
  if (!raw) return DEFAULT_SOURCES;
  const list = raw
    .split(',')
    .map((s) => s.trim())
    .filter((s) => KNOWN_SOURCES.has(s));
  return list.length > 0 ? list : DEFAULT_SOURCES;
}

function timeoutMs() {
  const n = Number(process.env.MUSYC_UNBLOCK_TIMEOUT_MS);
  if (!Number.isFinite(n) || n <= 0) return 12_000;
  return Math.min(Math.max(Math.trunc(n), 1_000), 20_000);
}

let matcher = null;

function getMatcher() {
  if (matcher) return matcher;

  // 必须在 require 之前设置：select.js 在模块加载时就读取 ENABLE_FLAC。
  // 默认优先最高码率但关闭 FLAC，避免每首歌下载 30–50MB；需要无损可设
  // MUSYC_UNBLOCK_FLAC=1。
  if (process.env.SELECT_MAX_BR === undefined) {
    process.env.SELECT_MAX_BR = 'true';
  }
  if (
    process.env.ENABLE_FLAC === undefined &&
    ['1', 'true', 'yes'].includes(
      String(process.env.MUSYC_UNBLOCK_FLAC || '').toLowerCase()
    )
  ) {
    process.env.ENABLE_FLAC = 'true';
  }
  // 默认只输出错误，避免歌曲替换日志刷满 api-server/server.log。
  if (process.env.LOG_LEVEL === undefined) {
    process.env.LOG_LEVEL = 'error';
  }

  matcher = require('@unblockneteasemusic/server');
  return matcher;
}

function formatFromUrl(url) {
  try {
    const pathname = new URL(url).pathname;
    const match = pathname.match(/\.([a-zA-Z0-9]{2,5})$/);
    if (!match) return 'mp3';
    const ext = match[1].toLowerCase();
    return ['flac', 'm4a', 'mp3', 'ogg', 'opus', 'wav', 'aac'].includes(ext)
      ? ext
      : 'mp3';
  } catch {
    return 'mp3';
  }
}

async function handleUnblock(req, res) {
  const id = String(Array.isArray(req.query.id) ? req.query.id[0] : req.query.id || '').trim();
  if (!/^\d+$/.test(id)) {
    // 统一返回 HTTP 200 + code 0，避免客户端按网络错误重试。
    res.json({ code: 0, ok: false, error: '无效的歌曲 ID' });
    return;
  }

  let timer;
  try {
    const match = getMatcher();
    const result = await Promise.race([
      match(Number(id), configuredSources()),
      new Promise((_, reject) => {
        timer = setTimeout(
          () => reject(new Error('解灰超时')),
          timeoutMs()
        );
      }),
    ]);

    const url = result && typeof result.url === 'string' ? result.url : '';
    if (!/^https?:\/\//i.test(url)) {
      throw new Error('解灰未返回有效地址');
    }

    res.json({
      code: 0,
      ok: true,
      url,
      source: typeof result.source === 'string' ? result.source : '',
      br: Number.isFinite(Number(result.br)) ? Number(result.br) : 0,
      size: Number.isFinite(Number(result.size)) ? Number(result.size) : 0,
      duration:
        Number.isFinite(Number(result.duration)) ? Number(result.duration) : 0,
      format: formatFromUrl(url),
    });
  } catch (error) {
    const message = String((error && error.message) || error || '解灰失败');
    res.json({ code: 0, ok: false, error: message.slice(0, 240) });
  } finally {
    if (timer) clearTimeout(timer);
  }
}

module.exports = { handleUnblock };
