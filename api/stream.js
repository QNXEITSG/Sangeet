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

export default async function handler(req, res) {
  res.setHeader("Access-Control-Allow-Origin", "*");
  res.setHeader("Access-Control-Allow-Methods", "GET, OPTIONS");
  if (req.method === "OPTIONS") return res.status(204).end();

  const videoId = typeof req.query?.id === "string" ? req.query.id.trim() : "";
  if (!videoId) {
    return res.status(400).json({ error: "Missing video id" });
  }

  const visitorData = await fetchVisitorData();
  const diagnostics = [];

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

        if (!upstream.ok) {
          diagnostics.push(`${client.clientName}:${upstream.status}`);
          continue;
        }
        const data = await upstream.json();
        const status = data?.playabilityStatus?.status;
        const formats = [
          ...(data?.streamingData?.adaptiveFormats || []),
          ...(data?.streamingData?.formats || []),
        ];
        const audioFormats = formats.filter(
          (f) => typeof f.mimeType === "string" && f.mimeType.startsWith("audio/") && f.url,
        );
        const mp4Audio = audioFormats
          .filter((f) => f.mimeType.startsWith("audio/mp4"))
          .sort((a, b) => (b.bitrate || 0) - (a.bitrate || 0))[0];
        const audio =
          mp4Audio || audioFormats.sort((a, b) => (b.bitrate || 0) - (a.bitrate || 0))[0];

        if (audio?.url) {
          return res.status(200).json({
            videoId,
            url: audio.url,
            mimeType: audio.mimeType,
            source: client.clientName,
            embedUrl: `https://www.youtube.com/embed/${encodeURIComponent(videoId)}?autoplay=1&enablejsapi=1`,
          });
        }
        diagnostics.push(`${client.clientName}:${status || "NO_URL"}`);
      } catch (e) {
        diagnostics.push(`${client.clientName}:ERR`);
      }
    }
  }

  // Fallback: return 200 with YouTube embed URL so the client never hits a 404
  return res.status(200).json({
    videoId,
    url: null,
    embedUrl: `https://www.youtube.com/embed/${encodeURIComponent(videoId)}?autoplay=1&enablejsapi=1`,
    diagnostics,
  });
}
