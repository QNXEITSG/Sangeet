import {
  broadcastRealtime,
  getSupabaseConfig,
  hashToken,
  isValidCode,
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
    `together_sessions?code=eq.${encodeURIComponent(code)}&select=code,host_token_hash,seq,status&limit=1`,
  );
  if (!lookup.ok) {
    return res.status(502).json({ error: "Failed to verify session." });
  }
  const sessionRow = Array.isArray(lookup.data) ? lookup.data[0] : null;
  if (!sessionRow) {
    return res.status(404).json({ error: "Session not found." });
  }
  if (sessionRow.host_token_hash !== hashToken(hostToken)) {
    return res.status(403).json({ error: "Only the session host can end the session." });
  }

  const nextSeq = Number(sessionRow.seq || 0) + 1;
  await supabaseRest(
    `together_sessions?code=eq.${encodeURIComponent(code)}&host_token_hash=eq.${encodeURIComponent(sessionRow.host_token_hash)}`,
    {
      method: "PATCH",
      body: {
        status: "ended",
        is_playing: false,
        seq: nextSeq,
        updated_at: new Date().toISOString(),
      },
    },
  );

  await supabaseRest(`together_participants?session_code=eq.${encodeURIComponent(code)}`, {
    method: "DELETE",
  });

  await broadcastRealtime(code, "session_ended", {
    code,
    seq: nextSeq,
  });

  return res.status(200).json({ ok: true, code, status: "ended" });
}
