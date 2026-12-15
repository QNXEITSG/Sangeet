# Sangeet — Spotify-Inspired Architecture (`docs/architecture.md`)

**Status:** Phase 7 Integration & Hardening (`refactor/p7-integration`)  
**Targets:** Android (`:app`, minSdk 26 / targetSdk 36) & Windows Desktop (`:desktop`, Compose Multiplatform + JavaFX)

---

## 1. Layered Architecture

```
UI (AppShell / TopBar / MediaGrid / PlayerBar / NowPlaying / QueueView)
   │  reads StateFlow selectors / dispatches actions
   ▼
State Layer (PlayerStore, QueueStore, UiToastStore)
   │  orchestrates services; never touches network or platform audio directly
   ▼
Services (AudioEngine, StreamResolver, AssetPipeline, AuthService,
          PersistenceAdapter, SyncService, JamService, ErrorReporter)
```

### Module Layout (`app/src/main/kotlin/com/anmol/echofy/`)
| Layer | Package | Key Components |
| :--- | :--- | :--- |
| **App Shell** | `app/` | `AppShell`, `RegionErrorBoundary` |
| **Browse & Search** | `features/search/`, `features/browse/` | `TopBar`, `SearchBox`, `MediaGrid`, `MediaCard`, `Shelf` |
| **Playback UI** | `features/player/` | `PlayerBar`, `NowPlaying`, `SeekBar`, `QueueView`, `PlayerSelectors` |
| **State Layer** | `state/` | `PlayerStore`, `QueueStore`, `UiToastStore` |
| **Audio Core** | `services/audio/`, `di/AudioModule.kt` | `AudioEngine` (`DefaultAudioEngine`), `PlatformAudioAdapter` (`ExoPlayerAudioAdapter`, `FakePlatformAudioAdapter`), `StreamResolver` (`AndroidYouTubeStreamResolver`), `PlaybackErrorClassifier`, `RetryPolicy` |
| **Assets** | `services/assets/`, `ui/component/assets/`, `di/AssetsModule.kt` | `AssetPipeline` (`DefaultAssetPipeline`), `ImageCache` (`MemoryImageCache`, `DiskImageCache`), `SafeImage`, `FallbackArt`, `LocalAssetPipeline` |
| **Auth, Sync, Jam** | `services/auth/`, `services/persistence/`, `services/sync/`, `services/jam/` | `AuthService`, `TokenStore`, `PersistenceAdapter`, `MigrationRunner`, `SyncService`, `JamService` |
| **Shared & Errors** | `shared/theme/`, `shared/errors/` | `SangeetTokens`, `AppError`, `ErrorReporter`, `RotatingFileErrorSink`, `GlobalErrorHandler` |

---

## 2. Jam ("Together") Sync Protocol
1. **Track Identity + Position Only:** Jam broadcasts `{ sessionId, trackId, positionMs, isPlaying, hostTimestampUtcMs }`. Stream URLs are **never** transmitted or persisted.
2. **Local Resolution:** Each listener resolves its own stream URL via `StreamResolver` and reconciles drift (`> 1,500 ms` threshold) via `AudioEngine.syncTo(...)`.
3. **Resilient Host & Guest Connections:** Both `JamService` and `DesktopJamManager.hostOnline` / `joinOnline` use exponential-backoff WebSocket reconnection (`1s..15s`) and expose `Reconnecting` status instead of silently freezing.

---

## 3. Phase 7 Verification & Test Matrix

| Scenario | Expected Behaviour |
| :--- | :--- |
| **Offline cold start** | App launches in Guest/Offline mode; cached library & `FallbackArt` render without crash. |
| **Airplane mode mid-song** | `AudioEngine` classifies `NETWORK_OFFLINE`, pauses, and resumes when `onNetworkChange(true)` fires. |
| **Expired stream URL (403/410)** | `RetryPolicy` triggers `ReResolveAndResume` once at last `positionMs`. |
| **404 / Decode failure** | `RetryPolicy` tries `StreamQuality.LOW` once, then skips and toasts; ≥ 3 consecutive failures show persistent banner. |
| **Missing / broken cover art** | `SafeImage` catches errors and renders deterministic `FallbackArt(title)`. |
| **Slow / throttled network** | `SearchBox` cancels in-flight requests on new input; `AssetPipeline` caps concurrency at 6 with 8 s timeout. |
| **App killed & relaunched** | `PersistenceAdapter` restores last track ID, position, queue, and settings. |
| **Low memory** | `AssetPipeline.onLowMemory()` clears `MemoryImageCache`. |
| **Two devices on one account** | `SyncService` merges outbox mutations via per-field LWW + delete tombstones. |
| **Jam host drop & rejoin** | Host & listeners show `Reconnecting`, auto-reconnect with backoff, and resync within `1.5 s`. |
| **Updates & Branding** | `Updater` (Android) and `DesktopUpdater` (Windows) + Sangeet branding/credits remain intact. |

---

## 4. Performance Budget
- **First meaningful paint:** `< 2 s` on mid-range Android devices.
- **Scroll smoothness:** `MediaGrid` / `Shelf` stay smooth with `500+` cards via `LazyVerticalGrid`, `SafeImage` off-screen cancellation, and `PlayerSelectors` (`250 ms` progress throttling).
- **Idle CPU:** Near `0%` while paused (progress ticker stops when `isPlaying == false`).
