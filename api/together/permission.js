import {
  broadcastRealtime,
  getSupabaseConfig,
  hashToken,
  isValidCode,
  publicParticipant,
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
  const targetParticipantId = typeof body.participantId === "string" ? body.participantId.trim() : "";
  const action = typeof body.action === "string" ? body.action.trim() : "";
  const requestedRole = typeof body.role === "string" ? body.role.trim() : "";

  if (!isValidCode(code)) {
    return res.status(400).json({ error: "Invalid 6-digit session code." });
  }
  if (!hostToken) {
    return res.status(403).json({ error: "Only the session host can manage permissions." });
  }
  if (!targetParticipantId) {
    return res.status(400).json({ error: "Missing target participantId." });
  }

  const lookup = await supabaseRest(
    `together_sessions?code=eq.${encodeURIComponent(code)}&select=code,host_token_hash,status&limit=1`,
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
    return res.status(403).json({ error: "Only the original session host can manage permissions." });
  }

  if (action === "remove") {
    const delRes = await supabaseRest(
      `together_participants?session_code=eq.${encodeURIComponent(code)}&participant_id=eq.${encodeURIComponent(targetParticipantId)}`,
      { method: "DELETE", prefer: "return=representation" },
    );
    if (!delRes.ok) {
      return res.status(502).json({ error: "Failed to remove participant." });
    }
    const listRes = await supabaseRest(
      `together_participants?session_code=eq.${encodeURIComponent(code)}&select=participant_id,display_name,role,joined_at,last_seen_at&order=joined_at.asc`,
    );
    const participants = Array.isArray(listRes.data) ? listRes.data.map(publicParticipant) : [];
    await broadcastRealtime(code, "participant_removed", {
      code,
      participantId: targetParticipantId,
      participants,
    });
    return res.status(200).json({ ok: true, removedParticipantId: targetParticipantId, participants });
  }

  const nextRole = requestedRole === "co_host" ? "co_host" : requestedRole === "listener" ? "listener" : "";
  if (!nextRole) {
    return res.status(400).json({ error: "Role must be 'co_host' or 'listener'." });
  }

  const patchRes = await supabaseRest(
    `together_participants?session_code=eq.${encodeURIComponent(code)}&participant_id=eq.${encodeURIComponent(targetParticipantId)}`,
    {
      method: "PATCH",
      prefer: "return=representation",
      body: {
        role: nextRole,
        last_seen_at: new Date().toISOString(),
      },
    },
  );
  if (!patchRes.ok) {
    return res.status(patchRes.status || 502).json({
      error: patchRes.data?.message || "Failed to update participant role.",
    });
  }
  if (!Array.isArray(patchRes.data) || !patchRes.data[0]) {
    return res.status(404).json({ error: "Participant not found in this session." });
  }

  const listRes = await supabaseRest(
    `together_participants?session_code=eq.${encodeURIComponent(code)}&select=participant_id,display_name,role,joined_at,last_seen_at&order=joined_at.asc`,
  );
  const participants = Array.isArray(listRes.data) ? listRes.data.map(publicParticipant) : [];
  const updatedParticipant = publicParticipant(patchRes.data[0]);

  await broadcastRealtime(code, "role_updated", {
    code,
    participantId: targetParticipantId,
    role: nextRole,
    participant: updatedParticipant,
    participants,
  });

  return res.status(200).json({
    ok: true,
    participant: updatedParticipant,
    participants,
  });
}
