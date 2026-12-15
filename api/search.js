const INNERTUBE_SEARCH_URL = "https://music.youtube.com/youtubei/v1/search?prettyPrint=false";
const INNERTUBE_BROWSE_URL = "https://music.youtube.com/youtubei/v1/browse?prettyPrint=false";

const WEB_REMIX_CONTEXT = {
  client: {
    clientName: "WEB_REMIX",
    clientVersion: "1.20241120.01.00",
    hl: "en",
    gl: "US",
  },
};

function extractRunsText(runs) {
  if (!Array.isArray(runs)) return "";
  return runs.map((r) => r?.text || "").join("").trim();
}

function parseRendererItems(data) {
  const results = [];
  const seen = new Set();

  function walk(node) {
    if (!node || typeof node !== "object") return;
    if (Array.isArray(node)) {
      for (const item of node) walk(item);
      return;
    }

    const renderer = node.musicResponsiveListItemRenderer || node.musicTwoRowItemRenderer;
    if (renderer) {
      const videoId =
        renderer?.playlistItemData?.videoId ||
        renderer?.navigationEndpoint?.watchEndpoint?.videoId ||
        renderer?.overlay?.musicItemThumbnailOverlayRenderer?.content?.musicPlayButtonRenderer
          ?.playNavigationEndpoint?.watchEndpoint?.videoId;

      if (videoId && !seen.has(videoId)) {
        seen.add(videoId);
        let title = "";
        let subtitle = "";

        if (renderer.flexColumns) {
          title = extractRunsText(renderer.flexColumns[0]?.musicResponsiveListItemFlexColumnRenderer?.text?.runs);
          subtitle = extractRunsText(renderer.flexColumns[1]?.musicResponsiveListItemFlexColumnRenderer?.text?.runs);
        } else if (renderer.title) {
          title = extractRunsText(renderer.title?.runs);
          subtitle = extractRunsText(renderer.subtitle?.runs);
        }

        const thumbs =
          renderer?.thumbnail?.musicThumbnailRenderer?.thumbnail?.thumbnails ||
          renderer?.thumbnailRenderer?.musicThumbnailRenderer?.thumbnail?.thumbnails ||
          [];
        const thumbnailUrl = thumbs.length ? thumbs[thumbs.length - 1].url : null;

        if (title) {
          results.push({
            id: videoId,
            title,
            subtitle: subtitle || "YouTube Music",
            thumbnailUrl,
          });
        }
      }
    }

    for (const key of Object.keys(node)) {
      walk(node[key]);
    }
  }

  walk(data);
  return results.slice(0, 30);
}

export default async function handler(req, res) {
  res.setHeader("Access-Control-Allow-Origin", "*");
  res.setHeader("Access-Control-Allow-Methods", "GET, OPTIONS");
  if (req.method === "OPTIONS") return res.status(204).end();

  const query = typeof req.query?.q === "string" ? req.query.q.trim() : "";

  try {
    const endpoint = query ? INNERTUBE_SEARCH_URL : INNERTUBE_BROWSE_URL;
    const payload = query
      ? { context: WEB_REMIX_CONTEXT, query, params: "EgWKAQIIAWoMEAMQBBAJEAoQBRAV" }
      : { context: WEB_REMIX_CONTEXT, browseId: "FEmusic_home" };

    const upstream = await fetch(endpoint, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36",
        Origin: "https://music.youtube.com",
        Referer: "https://music.youtube.com/",
      },
      body: JSON.stringify(payload),
    });

    if (!upstream.ok) {
      return res.status(upstream.status).json({ error: `Upstream HTTP ${upstream.status}`, items: [] });
    }

    const json = await upstream.json();
    const items = parseRendererItems(json);
    res.setHeader("Cache-Control", "s-maxage=60, stale-while-revalidate=300");
    return res.status(200).json({ items });
  } catch (err) {
    return res.status(500).json({ error: err?.message || "Search failed", items: [] });
  }
}
