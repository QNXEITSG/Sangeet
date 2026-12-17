import crypto from "node:crypto";
import {
  broadcastRealtime,
  generateToken,
  getSupabaseConfig,
  hashToken,
  isValidCode,
  publicParticipant,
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
  if (!isValidCode(code)) {
    return res.status(400).json({ error: "Enter a valid 6-digit session code." });
  }

  const displayName = typeof body.displayName === "string" && body.displayName.trim()
    ? body.displayName.trim().slice(0, 48)
    : "Listener";

  const lookup = await supabaseRest(
    `together_sessions?code=eq.${encodeURIComponent(code)}&select=*&limit=1`,
  );
  if (!lookup.ok) {
    return res.status(502).json({ error: "Failed to look up session." });
  }
  const sessionRow = Array.isArray(lookup.data) ? lookup.data[0] : null;
  if (!sessionRow) {
    return res.status(404).json({ error: "Session not found. Check the 6-digit code." });
  }
  if (sessionRow.status !== "active") {
    return res.status(410).json({ error: "This Listen Together session has ended." });
  }
  if (sessionRow.expires_at && new Date(sessionRow.expires_at).getTime() <= Date.now()) {
    return res.status(410).json({ error: "This Listen Together session has expired." });
  }

  const participantId = crypto.randomUUID();
  const guestToken = generateToken();
  const guestTokenHash = hashToken(guestToken);

  const insertPart = await supabaseRest("together_participants", {
    method: "POST",
    prefer: "return=representation",
    body: {
      session_code: code,
      participant_id: participantId,
      guest_token_hash: guestTokenHash,
      display_name: displayName,
      role: "listener",
    },
  });

  if (!insertPart.ok) {
    return res.status(502).json({ error: "Failed to join session." });
  }

  const participantsRes = await supabaseRest(
    `together_participants?session_code=eq.${encodeURIComponent(code)}&select=participant_id,display_name,role,joined_at,last_seen_at&order=joined_at.asc`,
  );
  const participants = Array.isArray(participantsRes.data)
    ? participantsRes.data.map(publicParticipant)
    : [];

  await broadcastRealtime(code, "participant_joined", {
    code,
    participant: publicParticipant(Array.isArray(insertPart.data) ? insertPart.data[0] : {
      participant_id: participantId,
      display_name: displayName,
      role: "listener",
    }),
    participantCount: participants.length,
  });

  return res.status(200).json({
    code,
    participantId,
    guestToken,
    session: publicSession(sessionRow),
    participants,
  });
}
