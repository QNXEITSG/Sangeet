const INNERTUBE_PLAYER_URLS = [
  "https://www.youtube.com/youtubei/v1/player?prettyPrint=false",
  "https://music.youtube.com/youtubei/v1/player?prettyPrint=false",
];

const CLIENTS = [
  {
    clientName: "IOS",
    clientVersion: "20.10.4",
    deviceMake: "Apple",
    deviceModel: "iPhone16,2",
    osName: "iPhone",
    osVersion: "18.3.2.22D82",
    userAgent: "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X)",
  },
  {
    clientName: "ANDROID",
    clientVersion: "20.10.38",
    osName: "Android",
    osVersion: "15",
    userAgent: "com.google.android.youtube/20.10.38 (Linux; U; Android 15)",
  },
  {
    clientName: "WEB_EMBEDDED_PLAYER",
    clientVersion: "1.20241120.01.00",
    userAgent: "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36",
  },
  {
    clientName: "ANDROID_VR",
    clientVersion: "1.61.48",
    deviceMake: "Oculus",
    deviceModel: "Quest 3",
    osName: "Android",
    osVersion: "12L",
    userAgent:
      "com.google.android.apps.youtube.vr.oculus/1.61.48 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
  },
];

const CHUNK_BYTES = 1024 * 1024; // 1 MB keeps every Vercel response under 4.5 MB and avoids googlevideo >1 MB 403
const streamUrlCache = new Map();

async function fetchVisitorData() {
  try {
    const r = await fetch("https://music.youtube.com/youtubei/v1/visitor_id?prettyPrint=false", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        context: { client: { clientName: "WEB_REMIX", clientVersion: "1.20241120.01.00", hl: "en", gl: "US" } },
      }),
      signal: AbortSignal.timeout(3000),
    });
    const d = await r.json();
    return d?.responseContext?.visitorData || null;
  } catch {
    return null;
  }
}

async function resolveAudioStream(videoId) {
  const cached = streamUrlCache.get(videoId);
  if (cached && cached.expiresAt > Date.now()) {
    return cached;
  }

  const visitorData = await fetchVisitorData();

  for (const playerUrl of INNERTUBE_PLAYER_URLS) {
    for (const client of CLIENTS) {
      try {
        const upstream = await fetch(playerUrl, {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            "User-Agent": client.userAgent,
            ...(visitorData ? { "X-Goog-Visitor-Id": visitorData } : {}),
          },
          body: JSON.stringify({
            context: {
              client: {
                clientName: client.clientName,
                clientVersion: client.clientVersion,
                deviceMake: client.deviceMake,
                deviceModel: client.deviceModel,
                osName: client.osName,
                osVersion: client.osVersion,
                visitorData: visitorData || undefined,
                hl: "en",
                gl: "US",
              },
              thirdParty: { embedUrl: "https://www.youtube.com/" },
            },
            videoId,
            contentCheckOk: true,
            racyCheckOk: true,
          }),
          signal: AbortSignal.timeout(5000),
        });
        if (!upstream.ok) continue;
        const data = await upstream.json();
        const formats = [
          ...(data?.streamingData?.adaptiveFormats || []),
          ...(data?.streamingData?.formats || []),
        ];
        const audioFormats = formats.filter(
          (f) => typeof f.mimeType === "string" && f.mimeType.startsWith("audio/") && f.url,
        );
        const mp4 = audioFormats
          .filter((f) => f.mimeType.startsWith("audio/mp4"))
          .sort((a, b) => (b.bitrate || 0) - (a.bitrate || 0))[0];
        const best = mp4 || audioFormats.sort((a, b) => (b.bitrate || 0) - (a.bitrate || 0))[0];

        if (best?.url) {
          const entry = {
            url: best.url,
            mimeType: best.mimeType.split(";")[0],
            userAgent: client.userAgent,
            expiresAt: Date.now() + 10 * 60 * 1000,
          };
          streamUrlCache.set(videoId, entry);
          return entry;
        }
      } catch {
        // try next client
      }
    }
  }
  return null;
}

function buildUpstreamRange(rangeHeader, isHead) {
  if (isHead) return "bytes=0-0";
  if (!rangeHeader || !rangeHeader.startsWith("bytes=")) {
    return `bytes=0-${CHUNK_BYTES - 1}`;
  }
  const [startStr, endStr] = rangeHeader.replace("bytes=", "").split("-");
  const start = Math.max(0, parseInt(startStr || "0", 10) || 0);
  const parsedEnd = endStr ? parseInt(endStr, 10) : NaN;
  const end = Number.isFinite(parsedEnd)
    ? Math.min(parsedEnd, start + CHUNK_BYTES - 1)
    : start + CHUNK_BYTES - 1;
  return `bytes=${start}-${end}`;
}

export default async function handler(req, res) {
  res.setHeader("Access-Control-Allow-Origin", "*");
  res.setHeader("Access-Control-Allow-Methods", "GET, HEAD, OPTIONS");
  res.setHeader("Access-Control-Allow-Headers", "Range");
  if (req.method === "OPTIONS") return res.status(204).end();

  const videoId = typeof req.query?.id === "string" ? req.query.id.trim() : "";
  if (!videoId) return res.status(400).json({ error: "Missing video id" });

  const resolved = await resolveAudioStream(videoId);
  if (!resolved) {
    return res.status(404).json({ error: "No audio stream found" });
  }

  const isHead = req.method === "HEAD";
  const upstreamRange = buildUpstreamRange(req.headers.range, isHead);

  try {
    const upstream = await fetch(resolved.url, {
      method: "GET",
      headers: {
        "User-Agent": resolved.userAgent,
        Range: upstreamRange,
      },
      signal: AbortSignal.timeout(15000),
    });

    if (!upstream.ok && upstream.status !== 206) {
      streamUrlCache.delete(videoId);
      return res.status(upstream.status).end();
    }

    res.status(isHead ? 200 : upstream.status);
    res.setHeader("Content-Type", upstream.headers.get("content-type") || resolved.mimeType || "audio/mp4");
    res.setHeader("Accept-Ranges", "bytes");
    const contentLength = upstream.headers.get("content-length");
    const contentRange = upstream.headers.get("content-range");
    if (contentLength && !isHead) res.setHeader("Content-Length", contentLength);
    if (contentRange) res.setHeader("Content-Range", contentRange);

    if (isHead || !upstream.body) {
      return res.end();
    }

    const reader = upstream.body.getReader();
    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      res.write(Buffer.from(value));
    }
    return res.end();
  } catch (err) {
    return res.status(502).json({ error: err?.message || "Audio proxy failed" });
  }
}
