# Task A8 — Listen Together (Session Creation, Joining & Playback Synchronization)

## Overview
Task A8 implements real-time **Listen Together** rooms on `:web` behind the `?v2026=1` feature gate using:
- **Persistence & Authorization:** Supabase PostgreSQL (`public.together_sessions`, `public.together_participants`) with Row Level Security (RLS) enabled and `anon`/`authenticated` table privileges revoked.
- **Serverless API:** Vercel Node.js ESM endpoints under `/api/together/*` (`config`, `create`, `join`, `state`, `sync`, `leave`, `end`) using `SUPABASE_SERVICE_ROLE_KEY` strictly server-side.
- **Realtime Transport:** Supabase Realtime WebSockets (`wss://<project>.supabase.co/realtime/v1/websocket`, Phoenix v1 protocol) for instant `playback_sync`, `session_ended`, `participant_joined`, `participant_left`, and Presence tracking, paired with `/api/together/state` recovery on reconnect.

## Architecture & Files
- `supabase/a8_listen_together.sql`: Idempotent SQL schema, indexes, and RLS lockdown (`revoke all on table ... from anon, authenticated`).
- `api/together/_supabase.js`: Server-side Supabase REST + Realtime Broadcast helpers, SHA-256 token hashing, and 6-digit numeric code generator (`000000`–`999999`).
- `api/together/config.js`: Returns `{ configured, supabaseUrl, supabaseAnonKey }` (never exposes `SUPABASE_SERVICE_ROLE_KEY`).
- `api/together/create.js`: Generates a unique 6-digit session code with collision retry and returns an ephemeral `hostToken` (stored hashed in `host_token_hash`).
- `api/together/join.js`: Validates `/^\d{6}$/` codes (preserving leading zeroes), verifies `status = 'active'` and `expires_at`, registers a listener in `together_participants`, and returns `guestToken`.
- `api/together/state.js`: Returns sanitized session state and participant list (strips token hashes).
- `api/together/sync.js`: Host-authorized (`host_token_hash` check, `403` for guests/unauthorized callers) monotonic `seq` playback update + Realtime broadcast.
- `api/together/leave.js`: Guest-authorized listener departure without terminating the host session.
- `api/together/end.js`: Host-authorized session termination + Realtime `session_ended` broadcast.
- `scripts/local-dev-server.mjs`: Loads `.env.local`/`.env` locally, parses JSON request bodies, and routes `/api/together/*`.
- `web/src/jsMain/kotlin/com/anmol/sangeet/web/together/V2026ListenTogetherClient.kt`: Kotlin/JS HTTP + Supabase Realtime WebSocket client with `seq` monotonicity, 25s Phoenix heartbeats, and automatic reconnect + state recovery.
- `web/src/jsMain/kotlin/com/anmol/sangeet/web/together/V2026ListenTogetherScreen.kt`: Light-pastel `Sangeet2026Theme` UI covering Entry, Host Active, Listener Active, Session Ended, Error, and Backend Not Configured states.
- `web/src/jsMain/kotlin/com/anmol/sangeet/web/Main.kt`: Wires `WebRoute.Jam` (when `v2026Enabled == true`) to `V2026ListenTogetherScreen`, hooks host playback (`playTrack`, `togglePlayPause`, `seekToSec`), and applies remote sync on listeners without feedback loops. Legacy `WebRoute.Jam` (`v2026Enabled == false`) is unchanged.

## Security Policies
- `.gitignore` excludes `.env`, `.env.local`, and `.env.*.local`.
- `SUPABASE_SERVICE_ROLE_KEY` is read only in `api/together/_supabase.js` and never serialized to browser responses or Kotlin/JS code.
- `host_token_hash` and `guest_token_hash` are SHA-256 digests stored in Postgres and stripped from all public API responses.
- Direct `anon` REST queries to `together_sessions` and `together_participants` are denied (`HTTP 401`, SQLSTATE `42501`).

## Known Audio Limitation (Tracked Separately)
During two-client browser verification, `/api/audio?id=...` returned **HTTP 403 Forbidden** from upstream YouTube CDN (`googlevideo.com`) on both Host and Listener, causing both clients to fall back to `/api/stream` + the YouTube embed iframe (`https://www.youtube.com/embed/...`). Session metadata, play/pause state, track changes, and participant presence synchronize end-to-end; synchronized listening is **not** marked production-ready until direct listener audio playback (without HTTP 403) is resolved and verified.
