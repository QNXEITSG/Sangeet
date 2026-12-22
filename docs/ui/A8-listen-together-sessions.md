# Task A8 & A8.1 — Listen Together (Sessions, Realtime Sync & Co-Host Playback Control)

## Overview
Task A8 + A8.1 implements real-time **Listen Together** rooms on `:web` behind `?v2026=1` using:
- **Persistence & Authorization:** Supabase PostgreSQL (`public.together_sessions`, `public.together_participants`) with Row Level Security (RLS) enabled and `anon`/`authenticated` privileges revoked.
- **Serverless API:** Consolidated Vercel Node.js ESM router `api/together/[action].js` (with server-side helpers in `lib/together-supabase.js`) serving `/api/together/{config,create,join,state,sync,permission,leave,end}` using `SUPABASE_SERVICE_ROLE_KEY` strictly server-side, keeping total `api/` functions at 6 (within Vercel Hobby's 12-function limit).
- **Realtime Transport:** Supabase Realtime WebSockets (`wss://<project>.supabase.co/realtime/v1/websocket`, Phoenix v1 protocol) for `playback_sync`, `role_updated`, `participant_removed`, `session_ended`, `participant_joined`, `participant_left`, and Presence tracking, paired with `/api/together/state` recovery on reconnect.

## A8.1 Co-Host Expansion & Migration
- `supabase/a8_cohost_migration.sql`: Expands `together_participants_role_check` to `('host', 'co_host', 'listener')`.
- `api/together/permission.js`: Host-only (`hostToken` verified against `host_token_hash`) endpoint to grant `co_host`, revoke to `listener`, or remove a participant, broadcasting `role_updated` / `participant_removed`.
- `api/together/sync.js`: Accepts either `hostToken` OR (`participantId` + `guestToken` with `role === 'co_host'`); uses optimistic `seq=eq.<currentSeq>` compare-and-swap (up to 4 retries) so simultaneous Host/Co-Host commands converge monotonically.
- `web/src/jsMain/kotlin/com/anmol/sangeet/web/together/V2026ListenTogetherClient.kt`: Adds `TogetherRole.CoHost`, `canControlPlayback`, `setParticipantRole`, `removeParticipant`, and real-time `role_updated` / `participant_removed` handling.
- `web/src/jsMain/kotlin/com/anmol/sangeet/web/together/V2026ListenTogetherScreen.kt`: Adds Host-only **Grant Playback Control** / **Revoke Control** / **Remove** controls, `Co-Host` / `Co-Host Approved` badges, and Safari **"Tap to Start Listening"** audio-unlock prompt.
- `web/src/jsMain/kotlin/com/anmol/sangeet/web/Main.kt`: Wires `canControlPlayback` into `playTrack`, `togglePlayPause`, `seekToSec`, configures `HTMLAudioElement` (`playsinline="true"`, `preload="auto"`), and handles `NotAllowedError` promise rejections via `audioUnlockRequired`.

## Audio `/api/audio.js` 1 MB Chunk Fix & Remaining Limitation
- `api/audio.js` `CHUNK_BYTES` was reduced from `2 * 1024 * 1024` (2 MB) to `1024 * 1024` (1 MB).
- **Verified:** Initial `Range: bytes=0-` now returns **HTTP 206** (`bytes 0-1048575/6336206`, `audio/mp4`, `1048576` bytes).
- **Remaining Limitation:** Upstream `googlevideo.com` still rejects byte offsets `>= 1048576` (`bytes=1048576-`) with **HTTP 403**, causing `:web` to fall back to the YouTube embed iframe after the first 1 MB chunk. Resolving full-track `<audio>` streaming past 1 MB requires URL-resolution/PO-token changes in `api/audio.js` (not authorized in A8.1).
- **A8.2 Hold:** Android (`app/`) and Windows (`desktop/`) native clients remain untouched on `echofy-server.onrender.com` until A8.2 approval.
