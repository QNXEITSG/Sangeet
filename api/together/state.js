import {
  getSupabaseConfig,
  isValidCode,
  publicParticipant,
  publicSession,
  setCors,
  supabaseRest,
} from "./_supabase.js";

export default async function handler(req, res) {
  setCors(res, "GET, OPTIONS");
  if (req.method === "OPTIONS") return res.status(204).end();
  if (req.method !== "GET") return res.status(405).json({ error: "Method not allowed" });

  const cfg = getSupabaseConfig();
  if (!cfg.configured) {
    return res.status(503).json({ error: "Listen Together backend is not configured yet." });
  }

  const code = typeof req.query?.code === "string" ? req.query.code.trim() : "";
  if (!isValidCode(code)) {
    return res.status(400).json({ error: "Enter a valid 6-digit session code." });
  }

  const lookup = await supabaseRest(
    `together_sessions?code=eq.${encodeURIComponent(code)}&select=*&limit=1`,
  );
  if (!lookup.ok) {
    return res.status(502).json({ error: "Failed to fetch session state." });
  }
  const sessionRow = Array.isArray(lookup.data) ? lookup.data[0] : null;
  if (!sessionRow) {
    return res.status(404).json({ error: "Session not found." });
  }

  const participantsRes = await supabaseRest(
    `together_participants?session_code=eq.${encodeURIComponent(code)}&select=participant_id,display_name,role,joined_at,last_seen_at&order=joined_at.asc`,
  );
  const participants = Array.isArray(participantsRes.data)
    ? participantsRes.data.map(publicParticipant)
    : [];

  return res.status(200).json({
    session: publicSession(sessionRow),
    participants,
  });
}
