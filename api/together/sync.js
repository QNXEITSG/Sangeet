import {
  broadcastRealtime,
  getSupabaseConfig,
  hashToken,
  isValidCode,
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
  const code = typeof body.code === "string" ? body.code.trim() : "";
  const hostToken = typeof body.hostToken === "string" ? body.hostToken.trim() : "";
  if (!isValidCode(code)) {
    return res.status(400).json({ error: "Invalid 6-digit session code." });
  }
  if (!hostToken) {
    return res.status(403).json({ error: "Host authorization token is required." });
  }

  const lookup = await supabaseRest(
    `together_sessions?code=eq.${encodeURIComponent(code)}&select=*&limit=1`,
  );
  if (!lookup.ok) {
    return res.status(502).json({ error: "Failed to verify session." });
  }
  const sessionRow = Array.isArray(lookup.data) ? lookup.data[0] : null;
  if (!sessionRow) {
    return res.status(404).json({ error: "Session not found." });
  }
  if (sessionRow.status !== "active") {
    return res.status(410).json({ error: "Session has ended." });
  }
  if (sessionRow.host_token_hash !== hashToken(hostToken)) {
    return res.status(403).json({ error: "Only the session host can update playback state." });
  }

  const nextSeq = Number(sessionRow.seq || 0) + 1;
  const patch = {
    seq: nextSeq,
    updated_at: new Date().toISOString(),
  };
  if (body.trackId !== undefined) {
    patch.track_id = typeof body.trackId === "string" && body.trackId.trim() ? body.trackId.trim() : null;
  }
  if (body.trackTitle !== undefined) {
    patch.track_title = typeof body.trackTitle === "string" && body.trackTitle.trim() ? body.trackTitle.trim().slice(0, 160) : null;
  }
  if (body.trackArtist !== undefined) {
    patch.track_artist = typeof body.trackArtist === "string" && body.trackArtist.trim() ? body.trackArtist.trim().slice(0, 160) : null;
  }
  if (body.trackThumbnailUrl !== undefined) {
    patch.track_thumbnail_url = typeof body.trackThumbnailUrl === "string" && body.trackThumbnailUrl.trim()
      ? body.trackThumbnailUrl.trim()
      : null;
  }
  if (body.isPlaying !== undefined) {
    patch.is_playing = Boolean(body.isPlaying);
  }
  if (body.positionMs !== undefined) {
    patch.position_ms = Math.max(0, Math.floor(Number(body.positionMs || 0) || 0));
  }

  const updateRes = await supabaseRest(
    `together_sessions?code=eq.${encodeURIComponent(code)}&host_token_hash=eq.${encodeURIComponent(sessionRow.host_token_hash)}`,
    {
      method: "PATCH",
      prefer: "return=representation",
      body: patch,
    },
  );
  if (!updateRes.ok || !Array.isArray(updateRes.data) || !updateRes.data[0]) {
    return res.status(502).json({ error: "Failed to persist playback state." });
  }

  const updated = publicSession(updateRes.data[0]);
  await broadcastRealtime(code, "playback_sync", {
    code,
    session: updated,
    action: typeof body.action === "string" ? body.action : "sync",
  });

  return res.status(200).json({ session: updated });
}
