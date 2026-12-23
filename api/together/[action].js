import crypto from "node:crypto";
import {
  broadcastRealtime,
  generateSixDigitCode,
  generateToken,
  getSupabaseConfig,
  hashToken,
  isValidCode,
  publicParticipant,
  publicSession,
  readJsonBody,
  setCors,
  supabaseRest,
} from "../../lib/together-supabase.js";

async function handleConfig(req, res) {
  setCors(res, "GET, OPTIONS");
  if (req.method === "OPTIONS") return res.status(204).end();
  if (req.method !== "GET") return res.status(405).json({ error: "Method not allowed" });

  const cfg = getSupabaseConfig();
  if (!cfg.configured) {
    return res.status(200).json({
      configured: false,
      reason: "SUPABASE_URL, SUPABASE_ANON_KEY, or SUPABASE_SERVICE_ROLE_KEY is missing.",
    });
  }

  return res.status(200).json({
    configured: true,
    supabaseUrl: cfg.url,
    supabaseAnonKey: cfg.anonKey,
  });
}

async function handleCreate(req, res) {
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

    if (insert.status !== 409) {
      return res.status(502).json({
        error: insert.data?.message || "Failed to create Listen Together session",
      });
    }
  }

  return res.status(503).json({ error: "Could not allocate a unique 6-digit session code. Retry." });
}

async function handleJoin(req, res) {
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

async function handleState(req, res) {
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

async function handleSync(req, res) {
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

async function handlePermission(req, res) {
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

async function handleLeave(req, res) {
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

async function handleEnd(req, res) {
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

function resolveAction(req) {
  const fromQuery = typeof req.query?.action === "string" ? req.query.action.trim() : "";
  if (fromQuery) return fromQuery;
  const rawUrl = String(req.url || "").split("?")[0];
  const prefix = "/api/together/";
  if (!rawUrl.startsWith(prefix)) return "";
  return rawUrl.slice(prefix.length).replace(/\/+$/, "");
}

export default async function handler(req, res) {
  try {
    const action = resolveAction(req);
    switch (action) {
      case "config":
        return await handleConfig(req, res);
      case "create":
        return await handleCreate(req, res);
      case "join":
        return await handleJoin(req, res);
      case "state":
        return await handleState(req, res);
      case "sync":
        return await handleSync(req, res);
      case "permission":
        return await handlePermission(req, res);
      case "leave":
        return await handleLeave(req, res);
      case "end":
        return await handleEnd(req, res);
      default:
        setCors(res, "GET, POST, OPTIONS");
        if (req.method === "OPTIONS") return res.status(204).end();
        return res.status(404).json({ error: "Unknown Listen Together endpoint." });
    }
  } catch (err) {
    setCors(res, "GET, POST, OPTIONS");
    return res.status(500).json({ error: err?.message || "Internal server error" });
  }
}
