const LRCLIB_GET_URL = "https://lrclib.net/api/get";
const LRCLIB_SEARCH_URL = "https://lrclib.net/api/search";

function cleanTrackTitle(raw) {
  return String(raw || "")
    .replace(/\(From\s+["']?[^)"']+["']?\)/gi, "")
    .replace(/\[[^\]]*\]/g, "")
    .replace(/\(Official[^)]*\)/gi, "")
    .replace(/\(Lyrics[^)]*\)/gi, "")
    .replace(/\s+/g, " ")
    .trim();
}

function cleanArtistName(raw) {
  const firstPart = String(raw || "").split("•")[0].split(",")[0].split("&")[0];
  return firstPart.replace(/YouTube Music/gi, "").trim();
}

export default async function handler(req, res) {
  res.setHeader("Access-Control-Allow-Origin", "*");
  res.setHeader("Access-Control-Allow-Methods", "GET, OPTIONS");
  if (req.method === "OPTIONS") return res.status(204).end();

  const rawTitle = typeof req.query?.title === "string" ? req.query.title : "";
  const rawArtist = typeof req.query?.artist === "string" ? req.query.artist : "";
  const title = cleanTrackTitle(rawTitle);
  const artist = cleanArtistName(rawArtist);

  if (!title) {
    return res.status(400).json({ error: "Missing title", syncedLyrics: null, plainLyrics: null });
  }

  const headers = { "User-Agent": "SangeetWeb/1.0 (https://github.com/QNXEITSG/Sangeet)" };

  try {
    if (artist) {
      const exactUrl = `${LRCLIB_GET_URL}?track_name=${encodeURIComponent(title)}&artist_name=${encodeURIComponent(artist)}`;
      const exactResp = await fetch(exactUrl, { headers, signal: AbortSignal.timeout(4500) });
      if (exactResp.ok) {
        const data = await exactResp.json();
        if (data?.syncedLyrics || data?.plainLyrics) {
          res.setHeader("Cache-Control", "s-maxage=86400, stale-while-revalidate=604800");
          return res.status(200).json({
            syncedLyrics: data.syncedLyrics || null,
            plainLyrics: data.plainLyrics || null,
            source: "LRCLIB",
          });
        }
      }
    }

    const q = artist ? `${title} ${artist}` : title;
    const searchResp = await fetch(`${LRCLIB_SEARCH_URL}?q=${encodeURIComponent(q)}`, {
      headers,
      signal: AbortSignal.timeout(4500),
    });
    if (searchResp.ok) {
      const list = await searchResp.json();
      const match = Array.isArray(list)
        ? list.find((item) => item?.syncedLyrics) || list.find((item) => item?.plainLyrics)
        : null;
      if (match) {
        res.setHeader("Cache-Control", "s-maxage=86400, stale-while-revalidate=604800");
        return res.status(200).json({
          syncedLyrics: match.syncedLyrics || null,
          plainLyrics: match.plainLyrics || null,
          source: "LRCLIB",
        });
      }
    }

    return res.status(200).json({ syncedLyrics: null, plainLyrics: null, source: "none" });
  } catch {
    return res.status(200).json({ syncedLyrics: null, plainLyrics: null, source: "none" });
  }
}
