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
  const participantId = typeof body.participantId === "string" ? body.participantId.trim() : "";
  const guestToken = typeof body.guestToken === "string" ? body.guestToken.trim() : "";

  if (!isValidCode(code) || !participantId || !guestToken) {
    return res.status(400).json({ error: "Missing session code or listener credentials." });
  }

  const tokenHash = hashToken(guestToken);
  const delRes = await supabaseRest(
    `together_participants?session_code=eq.${encodeURIComponent(code)}&participant_id=eq.${encodeURIComponent(participantId)}&guest_token_hash=eq.${encodeURIComponent(tokenHash)}`,
    {
      method: "DELETE",
      prefer: "return=representation",
    },
  );

  if (!delRes.ok) {
    return res.status(502).json({ error: "Failed to leave session." });
  }

  const remainingRes = await supabaseRest(
    `together_participants?session_code=eq.${encodeURIComponent(code)}&select=participant_id`,
  );
  const participantCount = Array.isArray(remainingRes.data) ? remainingRes.data.length : 0;

  await broadcastRealtime(code, "participant_left", {
    code,
    participantId,
    participantCount,
  });

  return res.status(200).json({ ok: true, code, participantCount });
}
