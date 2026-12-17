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

async function authorizeController(code, sessionRow, body) {
  const hostToken = typeof body.hostToken === "string" ? body.hostToken.trim() : "";
  if (hostToken && sessionRow.host_token_hash === hashToken(hostToken)) {
    return { authorized: true, actorRole: "host", actorId: "host" };
  }

  const participantId = typeof body.participantId === "string" ? body.participantId.trim() : "";
  const guestToken = typeof body.guestToken === "string" ? body.guestToken.trim() : "";
  if (!participantId || !guestToken) {
    return { authorized: false, status: 403, error: "Playback authorization token is required." };
  }

  const pRes = await supabaseRest(
    `together_participants?session_code=eq.${encodeURIComponent(code)}&participant_id=eq.${encodeURIComponent(participantId)}&select=participant_id,guest_token_hash,role&limit=1`,
  );
  if (!pRes.ok) {
    return { authorized: false, status: 502, error: "Failed to verify participant permissions." };
  }
  const participant = Array.isArray(pRes.data) ? pRes.data[0] : null;
  if (!participant || participant.guest_token_hash !== hashToken(guestToken)) {
    return { authorized: false, status: 403, error: "Invalid participant credentials." };
  }
  if (participant.role !== "co_host") {
    return { authorized: false, status: 403, error: "Playback control permission required. Ask the host for Co-Host access." };
  }

  return { authorized: true, actorRole: "co_host", actorId: participantId };
}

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
  if (!isValidCode(code)) {
    return res.status(400).json({ error: "Invalid 6-digit session code." });
  }

  // Retry optimistic CAS on seq so simultaneous Host/Co-Host commands converge cleanly.
  for (let attempt = 0; attempt < 4; attempt++) {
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

    const auth = await authorizeController(code, sessionRow, body);
    if (!auth.authorized) {
      return res.status(auth.status).json({ error: auth.error });
    }

    const currentSeq = Number(sessionRow.seq || 0);
    const nextSeq = currentSeq + 1;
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
      `together_sessions?code=eq.${encodeURIComponent(code)}&seq=eq.${currentSeq}&status=eq.active`,
      {
        method: "PATCH",
        prefer: "return=representation",
        body: patch,
      },
    );

    if (updateRes.ok && Array.isArray(updateRes.data) && updateRes.data[0]) {
      const updated = publicSession(updateRes.data[0]);
      await broadcastRealtime(code, "playback_sync", {
        code,
        session: updated,
        action: typeof body.action === "string" ? body.action : "sync",
        actorRole: auth.actorRole,
        actorId: auth.actorId,
      });
      return res.status(200).json({ session: updated, actorRole: auth.actorRole });
    }
  }

  return res.status(409).json({ error: "Concurrent playback update conflict. Please retry." });
}
