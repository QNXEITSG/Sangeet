const LRCLIB_GET_URL = "https://lrclib.net/api/get";
const LRCLIB_SEARCH_URL = "https://lrclib.net/api/search";
const LYRICS_OVH_URL = "https://api.lyrics.ovh/v1";
const LYRICS_OVH_SUGGEST_URL = "https://api.lyrics.ovh/suggest";

const lyricsMemoryCache = new Map();
const CACHE_TTL_MS = 6 * 60 * 60 * 1000;
const NEGATIVE_TTL_MS = 10 * 60 * 1000;

function cleanTrackTitle(raw) {
  return String(raw || "")
    .replace(/\(From\s+["']?[^)"']+["']?\)/gi, "")
    .replace(/\(\s*(?:feat\.|ft\.|featuring)\s+[^)]*\)/gi, "")
    .replace(/\[[^\]]*\]/g, "")
    .replace(/\((?:Official|Lyrics|Audio|Video|Full\s*Song|Slowed|Reverb|Remix|HD|4K)[^)]*\)/gi, "")
    .replace(/\s*\|\s*.*$/g, "")
    .replace(/\s+(?:feat\.|ft\.)\s+.*$/gi, "")
    .replace(/\s+/g, " ")
    .trim();
}

function cleanArtistName(raw) {
  const segments = String(raw || "").split("•").map((s) => s.trim()).filter(Boolean);
  const typeLabels = new Set(["song", "video", "single", "ep", "album", "audio", "track"]);
  const candidate = segments.find((seg) => !typeLabels.has(seg.toLowerCase())) || segments[0] || "";
  const firstPart = candidate.split(",")[0].split("&")[0].split(/feat\./i)[0];
  const cleaned = firstPart.replace(/YouTube Music/gi, "").trim();
  if (/^\d+(\.\d+)?[KMB]?\s*views?$/i.test(cleaned) || /^\d+:\d+$/.test(cleaned)) return "";
  return cleaned;
}

function normalizeToken(str) {
  return String(str || "")
    .toLowerCase()
    .replace(/[^a-z0-9\u0900-\u097f\s]/g, " ")
    .replace(/\s+/g, " ")
    .trim();
}

function isReasonableMatch(candidate, targetTitle, targetArtist) {
  const candTitle = normalizeToken(candidate?.trackName || candidate?.name);
  const wantTitle = normalizeToken(targetTitle);
  if (!candTitle || !wantTitle) return false;
  const titleWords = wantTitle.split(" ").filter((w) => w.length > 1);
  const titleMatch =
    candTitle.includes(wantTitle) ||
    wantTitle.includes(candTitle) ||
    (titleWords.length > 0 && titleWords.every((w) => candTitle.includes(w)));
  if (!titleMatch) return false;

  const wantArtist = normalizeToken(targetArtist);
  if (!wantArtist) return true;
  const candArtist = normalizeToken(candidate?.artistName);
  if (!candArtist) return true;
  return candArtist.includes(wantArtist) || wantArtist.includes(candArtist);
}

async function fetchLyricsOvhDirect(artist, title) {
  if (!artist || !title) return null;
  try {
    const url = `${LYRICS_OVH_URL}/${encodeURIComponent(artist)}/${encodeURIComponent(title)}`;
    const resp = await fetch(url, { signal: AbortSignal.timeout(4500) });
    if (!resp.ok) return null;
    const data = await resp.json();
    const plain = typeof data?.lyrics === "string" ? data.lyrics.trim() : "";
    return plain.length > 0 ? plain : null;
  } catch {
    return null;
  }
}

async function fetchLyricsOvh(artist, title) {
  const direct = await fetchLyricsOvhDirect(artist, title);
  if (direct) return direct;

  // Fallback: query Lyrics.ovh suggest when artist is missing or slightly mismatched
  try {
    const q = artist ? `${title} ${artist}` : title;
    const resp = await fetch(`${LYRICS_OVH_SUGGEST_URL}/${encodeURIComponent(q)}`, {
      signal: AbortSignal.timeout(4500),
    });
    if (!resp.ok) return null;
    const json = await resp.json();
    const candidates = Array.isArray(json?.data) ? json.data : [];
    const match = candidates.find((c) => {
      const candTitle = normalizeToken(c?.title);
      const wantTitle = normalizeToken(title);
      return candTitle && wantTitle && (candTitle.includes(wantTitle) || wantTitle.includes(candTitle));
    });
    const sugArtist = match?.artist?.name;
    const sugTitle = match?.title;
    if (sugArtist && sugTitle) {
      return await fetchLyricsOvhDirect(sugArtist, sugTitle);
    }
  } catch {
    // ignore
  }
  return null;
}

export default async function handler(req, res) {
  res.setHeader("Access-Control-Allow-Origin", "*");
  res.setHeader("Access-Control-Allow-Methods", "GET, OPTIONS");
  if (req.method === "OPTIONS") return res.status(204).end();

  const rawTitle = typeof req.query?.title === "string" ? req.query.title : "";
  const rawArtist = typeof req.query?.artist === "string" ? req.query.artist : "";
  const durationSec = Number(req.query?.duration);
  const title = cleanTrackTitle(rawTitle);
  const artist = cleanArtistName(rawArtist);

  if (!title) {
    return res.status(400).json({
      error: "Missing title",
      syncedLyrics: null,
      plainLyrics: null,
      instrumental: false,
      source: "none",
    });
  }

  const cacheKey = `${normalizeToken(title)}::${normalizeToken(artist)}`;
  const cached = lyricsMemoryCache.get(cacheKey);
  if (cached && cached.expiresAt > Date.now()) {
    res.setHeader("X-Lyrics-Cache", "HIT");
    return res.status(200).json(cached.payload);
  }

  const appId = process.env.LRCLIB_APP_ID || "eRT6W6gtLHB48t1bqz5J1ANX-nnuIVay76WW8Fbc2WY";
  const headers = {
    "User-Agent": `Sangeet/1.0 (https://github.com/QNXEITSG/Sangeet; app=${appId})`,
  };

  try {
    if (artist) {
      const exactUrl = `${LRCLIB_GET_URL}?track_name=${encodeURIComponent(title)}&artist_name=${encodeURIComponent(artist)}`;
      const exactResp = await fetch(exactUrl, { headers, signal: AbortSignal.timeout(5000) });
      if (exactResp.ok) {
        const data = await exactResp.json();
        if (data?.instrumental) {
          const payload = { syncedLyrics: null, plainLyrics: null, instrumental: true, source: "LRCLIB" };
          lyricsMemoryCache.set(cacheKey, { payload, expiresAt: Date.now() + CACHE_TTL_MS });
          res.setHeader("Cache-Control", "s-maxage=86400, stale-while-revalidate=604800");
          return res.status(200).json(payload);
        }
        if (data?.syncedLyrics || data?.plainLyrics) {
          const payload = {
            syncedLyrics: data.syncedLyrics || null,
            plainLyrics: data.plainLyrics || null,
            instrumental: false,
            source: "LRCLIB",
          };
          lyricsMemoryCache.set(cacheKey, { payload, expiresAt: Date.now() + CACHE_TTL_MS });
          res.setHeader("Cache-Control", "s-maxage=86400, stale-while-revalidate=604800");
          return res.status(200).json(payload);
        }
      }
    }

    const q = artist ? `${title} ${artist}` : title;
    const searchResp = await fetch(`${LRCLIB_SEARCH_URL}?q=${encodeURIComponent(q)}`, {
      headers,
      signal: AbortSignal.timeout(5000),
    });
    if (searchResp.ok) {
      const list = await searchResp.json();
      const matching = Array.isArray(list)
        ? list.filter((item) => isReasonableMatch(item, title, artist))
        : [];

      const ordered = Number.isFinite(durationSec) && durationSec > 0
        ? [...matching].sort((a, b) => Math.abs((a.duration || 0) - durationSec) - Math.abs((b.duration || 0) - durationSec))
        : matching;

      const inst = ordered.find((item) => item?.instrumental);
      const synced = ordered.find((item) => item?.syncedLyrics);
      const plain = ordered.find((item) => item?.plainLyrics);
      const chosen = synced || plain || inst;

      if (chosen) {
        const payload = {
          syncedLyrics: chosen.syncedLyrics || null,
          plainLyrics: chosen.plainLyrics || null,
          instrumental: Boolean(chosen.instrumental && !chosen.syncedLyrics && !chosen.plainLyrics),
          source: "LRCLIB",
        };
        lyricsMemoryCache.set(cacheKey, { payload, expiresAt: Date.now() + CACHE_TTL_MS });
        res.setHeader("Cache-Control", "s-maxage=86400, stale-while-revalidate=604800");
        return res.status(200).json(payload);
      }
    }

    const ovhPlain = await fetchLyricsOvh(artist, title);
    if (ovhPlain) {
      const ovhPayload = {
        syncedLyrics: null,
        plainLyrics: ovhPlain,
        instrumental: false,
        source: "Lyrics.ovh",
      };
      lyricsMemoryCache.set(cacheKey, { payload: ovhPayload, expiresAt: Date.now() + CACHE_TTL_MS });
      res.setHeader("Cache-Control", "s-maxage=86400, stale-while-revalidate=604800");
      return res.status(200).json(ovhPayload);
    }

    const emptyPayload = { syncedLyrics: null, plainLyrics: null, instrumental: false, source: "none" };
    lyricsMemoryCache.set(cacheKey, { payload: emptyPayload, expiresAt: Date.now() + NEGATIVE_TTL_MS });
    return res.status(200).json(emptyPayload);
  } catch {
    const ovhPlain = await fetchLyricsOvh(artist, title);
    if (ovhPlain) {
      const ovhPayload = {
        syncedLyrics: null,
        plainLyrics: ovhPlain,
        instrumental: false,
        source: "Lyrics.ovh",
      };
      lyricsMemoryCache.set(cacheKey, { payload: ovhPayload, expiresAt: Date.now() + CACHE_TTL_MS });
      return res.status(200).json(ovhPayload);
    }
    return res.status(200).json({ syncedLyrics: null, plainLyrics: null, instrumental: false, source: "none" });
  }
}
