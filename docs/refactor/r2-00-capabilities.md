# Roadmap 2 — Module 0: Baseline & Capability Audit

**Date:** 2026-12-15  
**Scope:** Module 0 only (capability matrix, codec inventory, storage/permissions, AI proxy decision, and baseline latency measurement plan). No code changes.  
**Stack (carried from Roadmap 1 `docs/refactor/00-audit.md` & `docs/architecture.md`):**
- **Android (`:app`):** Kotlin `2.3.10` (JVM 21), Jetpack Compose `1.10.4`, Hilt `2.59.2`, AndroidX Media3 ExoPlayer `1.9.2` (`ExoPlayerAudioAdapter`, `MusicService`), `android.media.audiofx.*`, Room `2.8.4`, DataStore `1.2.0`, Coil `3.4.0`.
- **Windows Desktop (`:desktop`):** Kotlin `2.3.10` (JVM 21), Compose Multiplatform `1.10.0`, JavaFX `21.0.5` (`javafx.scene.media.MediaPlayer` in `DesktopAudioPlayer.kt`), `DesktopStore.kt`.
- **Web / Serverless (`:web` + `api/`):** Kotlin/JS + Vercel serverless functions (`api/search.js`, `api/stream.js`, `vercel.json`).

---

## 1. Capability Matrix

| Feature / Capability | Android (`:app` — Media3 ExoPlayer `1.9.2`) | Windows (`:desktop` — JavaFX `21.0.5` `MediaPlayer`) | Notes & Recommended Path |
| :--- | :--- | :--- | :--- |
| **Multiple simultaneous players (2 decks)** | **Supported** — Two `ExoPlayer` instances (`DeckA`, `DeckB`) can prepare and play concurrently with independent `player.volume` (`0f..1f`). | **Supported (with caveats)** — Multiple `javafx.scene.media.MediaPlayer` instances can be constructed on the FX thread with independent `volume` (`0.0..1.0`). | Build `Deck` / `DeckManager` behind `PlatformAudioAdapter`; keep Deck B preloaded idle and swap roles on transition. |
| **Per-player gain control** | **Supported** — `ExoPlayer.setVolume(0f..1f)` on Main thread (already exposed in `ExoPlayerAudioAdapter.setVolume`). | **Supported** — `MediaPlayer.setVolume(0.0..1.0)` on FX thread. | Drive equal-power / linear ramps from `CrossfadeMixer` on an audio/frame-aligned scheduler; apply normalizer gain before mixing. |
| **Preload / prepare without playing** | **Supported** — `player.setMediaItem(...)`, `player.prepare()`, `player.playWhenReady = false`. | **Supported** — `MediaPlayer(Media(url))` buffers on creation; `setOnReady` fires when ready to `play()`. | Trigger idle-deck preload at `max(duration - 15s, duration * 0.70)`; fall back to hard cut if not `READY` at boundary. |
| **Seek accuracy** | **Supported** — `ExoPlayer.seekTo(ms)` (keyframe/sample accurate depending on container index). | **Partial** — `MediaPlayer.seek(Duration)` works for MP4/AAC; less accurate on unindexed streams. | Cancel any active transition on seek and snap to active deck. |
| **Gapless metadata & playback** | **Partial** — ExoPlayer supports `GaplessInfoHolder` (iTunSMPB / LAME tags) and `AudioProcessor` pipeline, but YouTube adaptive streams (WebM/Opus, M4A/AAC) often lack gapless tags. | **Partial** — JavaFX `MediaPlayer` does not expose encoder-delay / pre-skip trimming or sample-accurate clock callbacks. | Use dual-deck preload + audio-clock lookahead (`GaplessScheduler`). On Android, leverage ExoPlayer gapless/AudioProcessor; on Windows/missing-metadata streams, target near-gapless (`< 50 ms`) and log `GAPLESS_MISSED` on late preload. |
| **Crossfade** | **Supported** — Dual `ExoPlayer` instances + volume ramp (or `CrossfadeAudioProcessor` PCM mixing). | **Supported** — Dual `MediaPlayer` instances + FX-thread/scheduled volume ramp; degrade to short dip if second player fails. | Dual-deck `CrossfadeMixer` with equal-power curve (`cos`/`sin`); 200–400 ms fade on manual skip; skip crossfade when gapless wins. |
| **Audio normalization (LUFS + Limiter)** | **Supported** — `LoudnessEnhancer` / custom `AudioProcessor` (PCM K-weighted RMS + soft limiter) in ExoPlayer's `DefaultAudioSink`. | **Partial** — JavaFX `MediaPlayer` has no native PCM `AudioProcessor` hook; only `mediaPlayer.volume` (`0.0..1.0`) is exposed. | Use metadata/cached `LoudnessInfo` on both platforms. On Android, attach `NormalizerAudioProcessor` + `Limiter` in ExoPlayer; on Windows, apply attenuation/gain via `volume` (clamped `<= 1.0`, no boost beyond 0 dB unless external DSP is added). |
| **10-band Equalizer + Preamp** | **Supported** — `android.media.audiofx.Equalizer` / `DynamicsProcessing` (API 28+, `minSdk` is 26 so guard `DynamicsProcessing` with `Build.VERSION.SDK_INT >= 28` and fall back to `Equalizer`). | **Supported (JavaFX `AudioEqualizer`)** — `mediaPlayer.audioEqualizer` exposes `EqualizerBand`s (default 10 bands: 32 Hz–16 kHz, `-24..+12 dB`). | Unify behind `EqService`; map 10 bands (`31..16k Hz`) to `DynamicsProcessing` (API 28+) / `Equalizer` (API 26–27) on Android and `MediaPlayer.audioEqualizer` on Windows. Hide unsupported controls (e.g., Virtualizer on Desktop). |
| **Localized audio caching (LRU + Range)** | **Supported** — ExoPlayer `SimpleCache` / custom `DataSource` tee + OkHttp range requests in `context.filesDir` / `cacheDir`. | **Partial** — JavaFX `Media(url)` expects an HTTP/HTTPS or `file://` URI (no custom `DataSource` hook). | On Android, tee stream into private `AudioCache` and play from `file://` on hit. On Windows, download/stream to local temp/cache file (or local loopback HTTP proxy for range-aware teeing) and pass `file://` URI to `Media`. |
| **Dynamic theming & ambient loop** | **Supported** — `androidx.palette` / bitmap downsampling + Compose `Canvas`/shader/animated gradients. | **Supported** — Skia/Compose Multiplatform bitmap sampling + animated Compose gradient blobs. | Shared pure-Kotlin `PaletteService` (quantization + WCAG AA contrast guard) + Compose `AmbientBackground` with reduce-motion/battery-saver pause guards. |
| **On-device recommendations (`TasteEngine`)** | **Supported** — Room `2.8.4` + `:innertube` radio/related endpoints. | **Supported** — `DesktopStore` JSON/SQLite + `:innertube` radio/related endpoints. | Shared Kotlin `TasteEngine` & `RecommendationService` consuming `PlaybackEvents`. |
| **Voice STT & AI Search** | **Partial** — Android `SpeechRecognizer` (runtime `RECORD_AUDIO` permission) + `AudioManager` ducking. | **Partial / Not Possible natively** — JVM/JavaFX has no built-in OS STT API; requires Windows Speech API bridge or audio capture + proxy STT. | Use `SpeechRecognizer` on Android; on Windows, keep AI text search enabled and hide `MicButton` unless a local/proxy STT adapter is configured. Route LLM intent parsing through Vercel `api/` proxy. |

---

## 2. Codec & Container Inventory

From `AndroidYouTubeStreamResolver.kt`, `YTPlayerUtils.kt`, and `DesktopAudioPlayer.kt`:
- **Android (`:innertube` + `NewPipeExtractor`):**
  - `audio/mp4` (`mp4a.40.2` / AAC-LC, M4A container): widely supported by Media3 ExoPlayer; sometimes carries `iTunSMPB` gapless metadata, though YouTube DASH fragments typically omit it.
  - `audio/webm` (`opus`, WebM/Matroska container): primary high-efficiency format on Android; Opus carries `PreSkip` in the `OpusHead` header (supported by ExoPlayer), though end-padding metadata is often absent on adaptive chunks.
- **Windows Desktop (`DesktopAudioPlayer.kt`):**
  - Explicitly filters for `audio/mp4` first (`formats.filter { it.mimeType.startsWith("audio/mp4") }`), falling back to `audio/*`. JavaFX `MediaPlayer` on Windows supports AAC/M4A and MP3 reliably, **not** WebM/Opus.
  - *Gap from Roadmap 1:* `DesktopAudioPlayer.resolveAudioUrl` still lacks `NewPipeExtractor` signature deciphering for ciphered streams; must be kept in mind when unifying `StreamResolver`.

---

## 3. Storage Locations & Permissions

| Platform | Cache & Private Storage Paths | Permissions Required |
| :--- | :--- | :--- |
| **Android (`:app`)** | - Audio/Image LRU cache: `context.cacheDir` (or `context.filesDir/audio_cache` for user-pinned/managed LRU)<br>- Pinned/offline metadata & `LoudnessInfo` / `TasteEngine` DB: Room (`MusicDatabase`) + DataStore in `context.filesDir`<br>- Never use shared/external storage for cached streams. | - `INTERNET`, `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK` (already present)<br>- `RECORD_AUDIO` (runtime permission, Module 9 Voice only; graceful denial fallback) |
| **Windows (`:desktop`)** | - Private app data: `%LOCALAPPDATA%\Sangeet\` (or `System.getProperty("user.home")/.sangeet/` matching `DesktopStore.kt`) for `audio_cache/`, `api_cache/`, `palette_cache/`, and `prefs.json`. | - No runtime filesystem permissions for user-local app data.<br>- Windows Microphone privacy permission (if desktop STT is later added in Module 9). |

---

## 4. AI Proxy Approach (Module 9)

- **Decision:** Use **Vercel Serverless Functions** in the existing `api/` directory (alongside `api/search.js` and `api/stream.js`, routed via `vercel.json` where `/api/*` bypasses the SPA rewrite).
- **Endpoint:** `POST /api/ai-intent` (and optional `POST /api/ai-stt` if needed).
- **Security & Privacy:**
  - LLM API keys live **only** in Vercel Environment Variables (never in `:app`, `:desktop`, or `:web` client builds).
  - Proxy enforces per-IP rate limiting, strict max token caps, structured JSON schema output, and zero-retention logging (no user listening history persisted server-side).
  - Client sends only the utterance text and (only if opted in) a minimal anonymized taste summary.

---

## 5. Baseline Latency Measurement Plan

Before writing Module 1 (two-deck engine), record the current **track-to-track transition latency** (defined as `T_first_audio(N+1) - T_end_of_stream(N)` in milliseconds) on both platforms:

1. **Instrumentation Points (Read-only measurement, no production behavior change):**
   - `T_end`: Timestamp when `PlatformAdapterEvent.Ended` (Android) or `setOnEndOfMedia` (Windows) fires for Track N.
   - `T_resolve_done`: Timestamp when `StreamResolver.resolve(track_N+1)` returns.
   - `T_ready`: Timestamp when `PlatformAdapterEvent.Ready` (Android) or `setOnReady` (Windows) fires for Track N+1.
   - `T_first_audio`: Timestamp when `PlatformAdapterEvent.Playing` / first rendered audio position `> 0 ms` is observed for Track N+1.
2. **Test Matrix (5 runs each, report median & p95):**
   - **Cold stream (uncached):** Track N ends -> Track N+1 resolved over Wi-Fi + buffered + started.
   - **Warm stream (cached URL in memory):** Track N ends -> Track N+1 already has resolved URL -> buffered + started.
   - **Manual skip:** User triggers `next()` mid-track -> `T_first_audio(N+1) - T_skip_tap`.
3. **Target to Beat:**
   - **Module 1 + 2 (Gapless):** `< 50 ms` on supported/preloaded sources (vs. typical `300–1,500+ ms` cold single-player baseline).
   - **Module 6 (Audio Cache Hit):** `< 20 ms` cache lookup + near-instant start.
