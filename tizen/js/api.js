const API_BASE = "https://b.jw-cdn.org/apis/mediator/v1";
const TOKEN_URL = "https://b.jw-cdn.org/tokens/jworg.jwt";
export const QUALITY_STORAGE_KEY = "jw_tv_quality";

let cachedToken = null;
let tokenPromise = null;
const responseCache = new Map();

const POPULAR_LANG_CODES = ["U", "K", "E", "P", "X", "S", "F", "I", "T", "J", "KO", "CHS", "TR", "RSL"];

async function getAuthToken(forceRefresh = false) {
  if (cachedToken && !forceRefresh) return cachedToken;
  if (tokenPromise && !forceRefresh) return tokenPromise;

  tokenPromise = fetch(TOKEN_URL)
    .then((res) => {
      if (!res.ok) throw new Error(`Token HTTP ${res.status}`);
      return res.text();
    })
    .then((token) => {
      cachedToken = token.trim();
      tokenPromise = null;
      return cachedToken;
    })
    .catch((err) => {
      tokenPromise = null;
      console.warn("JWT token fetch failed, falling back to unauthenticated request:", err);
      return null;
    });

  return tokenPromise;
}

async function apiGet(endpoint, { useCache = true } = {}) {
  const url = `${API_BASE}${endpoint}`;
  if (useCache && responseCache.has(url)) {
    return responseCache.get(url);
  }

  const doFetch = async (forceRefreshToken = false) => {
    const token = await getAuthToken(forceRefreshToken);
    const headers = token ? { Authorization: `Bearer ${token}` } : {};
    return fetch(url, { headers });
  };

  let res = await doFetch(false);
  if ((res.status === 401 || res.status === 403) && cachedToken) {
    res = await doFetch(true);
  }
  if (!res.ok) {
    throw new Error(`JW API ${res.status}: ${endpoint}`);
  }

  const data = await res.json();
  if (useCache) {
    responseCache.set(url, data);
  }
  return data;
}

export function clearApiCache() {
  responseCache.clear();
}

export async function fetchLanguages(langCode = "U") {
  const data = await apiGet(`/languages/${encodeURIComponent(langCode)}/all?clientType=www`);
  const list = Array.isArray(data.languages) ? data.languages : [];
  return list;
}

export function sortLanguagesWithPopular(languages) {
  const byCode = new Map(languages.map((l) => [l.code, l]));
  const popular = [];
  const seen = new Set();

  for (const code of POPULAR_LANG_CODES) {
    const found = byCode.get(code);
    if (found) {
      popular.push(found);
      seen.add(code);
    }
  }

  const rest = languages
    .filter((l) => !seen.has(l.code))
    .sort((a, b) => (a.vernacular || a.name || "").localeCompare(b.vernacular || b.name || ""));

  return { popular, rest, all: [...popular, ...rest] };
}

export function allSettled(promises) {
  return Promise.all(
    promises.map((p) =>
      Promise.resolve(p).then(
        (value) => ({ status: "fulfilled", value }),
        (reason) => ({ status: "rejected", reason })
      )
    )
  );
}

export async function fetchHomeData(langCode = "U") {
  const enc = encodeURIComponent(langCode);
  const [featuredRes, latestRes, vodRes] = await allSettled([
    apiGet(`/categories/${enc}/FeaturedLibraryVideos?detailed=1&clientType=www`),
    apiGet(`/categories/${enc}/LatestVideos?detailed=1&clientType=www`),
    apiGet(`/categories/${enc}/VideoOnDemand?detailed=1&mediaLimit=0&clientType=www`),
  ]);

  const featuredCategory = featuredRes.status === "fulfilled" ? featuredRes.value.category : null;
  const latestCategory = latestRes.status === "fulfilled" ? latestRes.value.category : null;
  const vodCategory = vodRes.status === "fulfilled" ? vodRes.value.category : null;

  if (!featuredCategory && !latestCategory && !vodCategory) {
    const reason = vodRes.reason || latestRes.reason || featuredRes.reason;
    throw reason || new Error("Не удалось загрузить каталог");
  }

  const featuredVideos = filterPlayableVideos((featuredCategory && featuredCategory.media) || []);
  const latestVideos = filterPlayableVideos((latestCategory && latestCategory.media) || []);
  const categories = ((vodCategory && vodCategory.subcategories) || []).filter(
    (sub) => !(sub.tags || []).includes("WebExclude")
  );

  return {
    featuredCategory,
    featuredVideos,
    latestCategory,
    latestVideos,
    vodCategory,
    categories,
    language: vodRes.status === "fulfilled" ? vodRes.value.language : null,
  };
}

export async function fetchCategory(langCode, categoryKey, { detailed = 1, mediaLimit = null, offset = 0 } = {}) {
  const encLang = encodeURIComponent(langCode);
  const encKey = encodeURIComponent(categoryKey);
  const params = new URLSearchParams({
    detailed: String(detailed),
    clientType: "www",
  });
  if (mediaLimit !== null && mediaLimit !== undefined) {
    params.set("mediaLimit", String(mediaLimit));
  }
  if (offset > 0) {
    params.set("offset", String(offset));
  }
  const data = await apiGet(`/categories/${encLang}/${encKey}?${params.toString()}`);
  return {
    category: data.category,
    pagination: data.pagination || null,
    language: data.language || null,
  };
}

export async function fetchMediaItem(langCode, naturalKey) {
  const encLang = encodeURIComponent(langCode);
  const encKey = encodeURIComponent(naturalKey);
  const data = await apiGet(`/media-items/${encLang}/${encKey}?clientType=www`);
  const media = Array.isArray(data.media) ? data.media[0] : null;
  return { media, language: data.language || null };
}

export function filterPlayableVideos(mediaList) {
  if (!Array.isArray(mediaList)) return [];
  return mediaList.filter((item) => {
    if (!item) return false;
    if (item.type && item.type !== "video") return false;
    return true;
  });
}

export function getBestImage(images, preferHero = false) {
  if (!images || typeof images !== "object") return null;
  const order = preferHero
    ? ["pnr", "lsr", "wss", "lss", "sqr", "cvr", "pss"]
    : ["wss", "lsr", "lss", "pnr", "sqr", "cvr", "pss"];
  // Cards are ~360px wide: prefer sm/md (~600px) so ARMv7 Smart TVs avoid decoding
  // 100+ MB of 1920px textures and repainting slowly on focus. Hero keeps lg/xl.
  const sizes = preferHero ? ["lg", "xl", "md", "sm", "xs"] : ["sm", "md", "lg", "xs", "xl"];

  for (const key of order) {
    const group = images[key];
    if (!group || typeof group !== "object") continue;
    for (const size of sizes) {
      if (typeof group[size] === "string" && group[size].length > 0) {
        return group[size];
      }
    }
  }
  return null;
}

export function getVideoStreams(media) {
  const raw = media && Array.isArray(media.files) ? media.files : [];
  const videos = raw.filter(
    (f) => f && f.progressiveDownloadURL && (!f.mimetype || f.mimetype.startsWith("video/"))
  );

  // Group by quality label (e.g. 720p, 480p, 360p, 240p), preferring non-burned-in subtitles
  // when both exist, since we support soft WebVTT subtitles separately.
  const byLabel = new Map();
  for (const file of videos) {
    const label = file.label || (file.frameHeight ? `${file.frameHeight}p` : "SD");
    const existing = byLabel.get(label);
    if (!existing) {
      byLabel.set(label, file);
    } else if (existing.subtitled && !file.subtitled) {
      byLabel.set(label, file);
    }
  }

  return Array.from(byLabel.values()).sort((a, b) => {
    const hDiff = (b.frameHeight || 0) - (a.frameHeight || 0);
    if (hDiff !== 0) return hDiff;
    return (b.bitRate || 0) - (a.bitRate || 0);
  });
}

export function getSubtitleUrl(media, selectedStream = null) {
  if (selectedStream && selectedStream.subtitles && selectedStream.subtitles.url) {
    return selectedStream.subtitles.url;
  }
  const files = media && Array.isArray(media.files) ? media.files : [];
  for (const f of files) {
    if (f && f.subtitles && f.subtitles.url) return f.subtitles.url;
  }
  return null;
}

export function pickStreamByQuality(streams, preferredLabel = "auto") {
  if (!streams.length) return null;
  if (preferredLabel && preferredLabel !== "auto") {
    const exact = streams.find((s) => s.label === preferredLabel);
    if (exact) return exact;
    const targetHeight = parseInt(preferredLabel, 10);
    if (!Number.isNaN(targetHeight)) {
      const closest = [...streams].sort(
        (a, b) => Math.abs((a.frameHeight || 0) - targetHeight) - Math.abs((b.frameHeight || 0) - targetHeight)
      )[0];
      if (closest) return closest;
    }
  }
  // Auto: highest quality available (typically 720p on JW CDN)
  return streams[0];
}

export function formatDuration(seconds) {
  if (!Number.isFinite(seconds) || seconds < 0) return "0:00";
  const total = Math.floor(seconds);
  const h = Math.floor(total / 3600);
  const m = Math.floor((total % 3600) / 60);
  const s = total % 60;
  const ss = String(s).padStart(2, "0");
  if (h > 0) {
    return `${h}:${String(m).padStart(2, "0")}:${ss}`;
  }
  return `${m}:${ss}`;
}
