import crypto from "node:crypto";

export function getSupabaseConfig() {
  const url = (process.env.SUPABASE_URL || "").trim().replace(/\/+$/, "");
  const anonKey = (process.env.SUPABASE_ANON_KEY || "").trim();
  const serviceRoleKey = (process.env.SUPABASE_SERVICE_ROLE_KEY || "").trim();
  return {
    url,
    anonKey,
    serviceRoleKey,
    configured: Boolean(url && anonKey && serviceRoleKey),
  };
}

export function setCors(res, methods = "GET, POST, OPTIONS") {
  res.setHeader("Access-Control-Allow-Origin", "*");
  res.setHeader("Access-Control-Allow-Methods", methods);
  res.setHeader("Access-Control-Allow-Headers", "Content-Type, Authorization");
  res.setHeader("Cache-Control", "no-store");
}

export function hashToken(token) {
  return crypto.createHash("sha256").update(String(token)).digest("hex");
}

export function generateToken() {
  return crypto.randomBytes(24).toString("hex");
}

export function generateSixDigitCode() {
  return String(crypto.randomInt(0, 1000000)).padStart(6, "0");
}

export function isValidCode(code) {
  return typeof code === "string" && /^\d{6}$/.test(code.trim());
}

export function publicSession(row) {
  if (!row) return null;
  return {
    code: row.code,
    hostName: row.host_name || "Host",
    status: row.status,
    trackId: row.track_id || null,
    trackTitle: row.track_title || null,
    trackArtist: row.track_artist || null,
    trackThumbnailUrl: row.track_thumbnail_url || null,
    isPlaying: Boolean(row.is_playing),
    positionMs: Number(row.position_ms || 0),
    seq: Number(row.seq || 0),
    createdAt: row.created_at,
    updatedAt: row.updated_at,
    expiresAt: row.expires_at,
  };
}

export function publicParticipant(row) {
  if (!row) return null;
  return {
    participantId: row.participant_id,
    displayName: row.display_name || "Listener",
    role: row.role || "listener",
    joinedAt: row.joined_at,
    lastSeenAt: row.last_seen_at,
  };
}

export async function supabaseRest(path, { method = "GET", body, prefer } = {}) {
  const cfg = getSupabaseConfig();
  if (!cfg.configured) {
    throw new Error("Supabase environment variables are not configured");
  }
  const headers = {
    apikey: cfg.serviceRoleKey,
    Authorization: `Bearer ${cfg.serviceRoleKey}`,
    "Content-Type": "application/json",
  };
  if (prefer) headers.Prefer = prefer;

  const response = await fetch(`${cfg.url}/rest/v1/${path}`, {
    method,
    headers,
    body: body !== undefined ? JSON.stringify(body) : undefined,
    signal: AbortSignal.timeout(8000),
  });
  const text = await response.text();
  let data = null;
  if (text) {
    try {
      data = JSON.parse(text);
    } catch {
      data = text;
    }
  }
  return { ok: response.ok, status: response.status, data };
}

export async function broadcastRealtime(code, event, payload) {
  const cfg = getSupabaseConfig();
  if (!cfg.configured) return;
  try {
    await fetch(`${cfg.url}/realtime/v1/api/broadcast`, {
      method: "POST",
      headers: {
        apikey: cfg.serviceRoleKey,
        Authorization: `Bearer ${cfg.serviceRoleKey}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        messages: [
          {
            topic: `together:${code}`,
            event,
            payload,
          },
        ],
      }),
      signal: AbortSignal.timeout(4000),
    });
  } catch {
    // Non-fatal: DB state remains authoritative and client WS/poll can recover.
  }
}

export function readJsonBody(req) {
  if (req.body && typeof req.body === "object") return req.body;
  if (typeof req.body === "string" && req.body.trim()) {
    try {
      return JSON.parse(req.body);
    } catch {
      return {};
    }
  }
  return {};
}
