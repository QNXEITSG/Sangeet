import {
  generateSixDigitCode,
  generateToken,
  getSupabaseConfig,
  hashToken,
  publicSession,
  readJsonBody,
  setCors,
  supabaseRest,
} from "./_supabase.js";

export default async function handler(req, res) {
  setCors(res, "POST, OPTIONS");
  if (req.method === "OPTIONS") return res.status(204).end();
  if (req.method !== "POST") return res.status(405).json({ error: "Method not allowed" });

  const cfg = getSupabaseConfig();
  if (!cfg.configured) {
    return res.status(503).json({ error: "Listen Together backend is not configured yet." });
  }

  const body = readJsonBody(req);
  const hostName = typeof body.hostName === "string" && body.hostName.trim()
    ? body.hostName.trim().slice(0, 48)
    : "Host";
  const hostToken = generateToken();
  const hostTokenHash = hashToken(hostToken);

  const initialTrackId = typeof body.trackId === "string" && body.trackId.trim() ? body.trackId.trim() : null;
  const initialTrackTitle = typeof body.trackTitle === "string" && body.trackTitle.trim() ? body.trackTitle.trim().slice(0, 160) : null;
  const initialTrackArtist = typeof body.trackArtist === "string" && body.trackArtist.trim() ? body.trackArtist.trim().slice(0, 160) : null;
  const initialThumb = typeof body.trackThumbnailUrl === "string" && body.trackThumbnailUrl.trim() ? body.trackThumbnailUrl.trim() : null;
  const isPlaying = Boolean(body.isPlaying);
  const positionMs = Math.max(0, Number(body.positionMs || 0) || 0);

  for (let attempt = 0; attempt < 6; attempt++) {
    const code = generateSixDigitCode();
    const insert = await supabaseRest("together_sessions", {
      method: "POST",
      prefer: "return=representation",
      body: {
        code,
        host_token_hash: hostTokenHash,
        host_name: hostName,
        status: "active",
        track_id: initialTrackId,
        track_title: initialTrackTitle,
        track_artist: initialTrackArtist,
        track_thumbnail_url: initialThumb,
        is_playing: isPlaying,
        position_ms: Math.floor(positionMs),
        seq: 1,
      },
    });

    if (insert.ok && Array.isArray(insert.data) && insert.data[0]) {
      return res.status(201).json({
        code,
        hostToken,
        session: publicSession(insert.data[0]),
      });
    }

    // 409 conflict on duplicate 6-digit code -> retry with a new random code
    if (insert.status !== 409) {
      return res.status(502).json({
        error: insert.data?.message || "Failed to create Listen Together session",
      });
    }
  }

  return res.status(503).json({ error: "Could not allocate a unique 6-digit session code. Retry." });
}
