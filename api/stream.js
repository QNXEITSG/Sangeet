const INNERTUBE_PLAYER_URL = "https://music.youtube.com/youtubei/v1/player?prettyPrint=false";

const CLIENTS = [
  {
    clientName: "IOS",
    clientVersion: "19.29.1",
    deviceModel: "iPhone16,2",
    osName: "iPhone",
    osVersion: "17.5.1.21F90",
    userAgent: "com.google.ios.youtube/19.29.1 (iPhone16,2; U; CPU iOS 17_5_1 like Mac OS X;)",
  },
  {
    clientName: "ANDROID_VR",
    clientVersion: "1.60.19",
    deviceMake: "Oculus",
    deviceModel: "Quest 3",
    osName: "Android",
    osVersion: "12L",
    userAgent: "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip",
  },
];

export default async function handler(req, res) {
  res.setHeader("Access-Control-Allow-Origin", "*");
  res.setHeader("Access-Control-Allow-Methods", "GET, OPTIONS");
  if (req.method === "OPTIONS") return res.status(204).end();

  const videoId = typeof req.query?.id === "string" ? req.query.id.trim() : "";
  if (!videoId) {
    return res.status(400).json({ error: "Missing video id" });
  }

  for (const client of CLIENTS) {
    try {
      const upstream = await fetch(INNERTUBE_PLAYER_URL, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "User-Agent": client.userAgent,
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
              hl: "en",
              gl: "US",
            },
          },
          videoId,
          contentCheckOk: true,
          racyCheckOk: true,
        }),
      });

      if (!upstream.ok) continue;
      const data = await upstream.json();
      const formats = [
        ...(data?.streamingData?.adaptiveFormats || []),
        ...(data?.streamingData?.formats || []),
      ];
      const audio = formats
        .filter((f) => typeof f.mimeType === "string" && f.mimeType.startsWith("audio/") && f.url)
        .sort((a, b) => (b.bitrate || 0) - (a.bitrate || 0))[0];

      if (audio?.url) {
        return res.status(200).json({
          videoId,
          url: audio.url,
          mimeType: audio.mimeType,
        });
      }
    } catch {
      // Try next client
    }
  }

  return res.status(404).json({ error: "No playable audio stream found" });
}
