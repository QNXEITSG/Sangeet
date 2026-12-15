# Sangeet → Spotify-Inspired Architecture: Phase 0 Audit

**Date:** 2026-12-15  
**Scope:** Phase 0 baseline audit only (no code or behaviour changes).  
**Repository:** `Sangeet` (branch `sangeet-main`, remote `sangeet` → `https://github.com/QNXEITSG/Sangeet.git`)

---

## 1. Detected Stack & Build System

| Dimension | Android (`:app`) | Desktop / Windows (`:desktop`) | Shared / Library Modules |
| :--- | :--- | :--- | :--- |
| **Language** | Kotlin `2.3.10`, JVM 21 | Kotlin `2.3.10`, JVM 21 | Kotlin `2.3.10` |
| **Build System** | Gradle Kotlin DSL, AGP `9.1.1`, KSP `2.3.6` | Gradle Kotlin DSL (`org.jetbrains.compose` `1.10.0`) | Gradle Kotlin DSL |
| **Targets** | `compileSdk = 36`, `minSdk = 26`, `targetSdk = 36`, `applicationId = "com.anmol.sangeet"`, ABI flavors (`universal`, `arm64`, `armeabi`, `x86`, `x86_64`) | Windows `TargetFormat.Exe`, `TargetFormat.Msi` (`mainClass = com.anmol.sangeet.desktop.MainKt`) | JVM / Android library modules |
| **UI Framework** | Jetpack Compose `1.10.4`, Material3 `1.5.0-alpha09`, Navigation Compose `2.9.7`, Glance Widget | Compose Multiplatform `1.10.0` (single-file `Main.kt` shell) | — |
| **DI & State** | Hilt `2.59.2`, ViewModels (`2.10.0`), `StateFlow`/`MutableStateFlow`, `PlayerConnection` bound to `MusicService`, DataStore Preferences | `remember` / `MutableStateFlow` in `Main.kt` & `DesktopStore.kt` | — |
| **Audio Engine** | AndroidX Media3 ExoPlayer `1.9.2` (`media3-exoplayer`, `media3-exoplayer-hls`, `media3-session`, `media3-datasource-okhttp`), `MusicService.kt` (~4,789 lines) | JavaFX `21.0.5` `javafx.scene.media.MediaPlayer` (`DesktopAudioPlayer.kt`) | `:innertube` + `NewPipeExtractor` (`master-SNAPSHOT`) |
| **Image Loading** | Coil 3 (`3.4.0`) + `coil-network-okhttp` | Custom/Compose desktop loading | — |
| **Networking** | Ktor `3.4.1` (OkHttp client + WebSockets + CIO server for local Jam), OkHttp | Ktor `3.4.1` (OkHttp client + WebSockets) | `:innertube` (93 files), `:kugou` (5), `:lrclib` (2), `:lastfm` (2), `:simpmusic` (2), `:betterlyrics` (4), `:kizzy` (22), `:canvas` (1) |
| **Persistence** | Room `2.8.4` (`MusicDatabase.kt`, 29 entities), DataStore Preferences (`1.2.0`), `BackupRestoreViewModel` | Local JSON/file store (`DesktopStore.kt`) | — |
| **Logging** | Timber `5.0.1`, `GlobalLog.kt`, `AppKizzyLogger.kt` | Console / state flows | — |

---

## 2. Module Map & Migration Table

Current Android packages live under `app/src/main/kotlin/com/anmol/echofy/` and Desktop under `desktop/src/main/kotlin/com/anmol/sangeet/desktop/`.

| Target Layer / Module | Current Files & Packages | Notes / Coupling Issues |
| :--- | :--- | :--- |
| **`app/`** (Shell, Routing, Error Boundaries, Providers) | `MainActivity.kt`, `App.kt`, `DebugActivity.kt`, `di/AppModule.kt`, `di/NetworkModule.kt`, `ui/utils/AppBar.kt`, `ui/utils/NavControllerUtils.kt` | `MainActivity.kt` (>1,590 lines) mixes navigation, `PlayerConnection` binding, top bar, and player sheet state. No `RegionErrorBoundary` per region. |
| **`features/search/`** | `ui/screens/search/*` (3 files), `viewmodels/OnlineSearchViewModel.kt`, `viewmodels/OnlineSearchSuggestionViewModel.kt`, `viewmodels/LocalSearchViewModel.kt` | Search is a route rather than a persistent `TopBar` `SearchBox` across all routes. |
| **`features/browse/`** | `ui/screens/HomeScreen`, `ExploreScreen`, `ChartsScreen`, `MoodAndGenresScreen`, `NewReleaseScreen`, `YouTubeBrowseScreen`, `ui/screens/artist/*` (4), `ui/screens/playlist/*` (6), `utils/ForYouSuggestionEngine.kt`, `viewmodels/HomeViewModel.kt`, `ExploreViewModel.kt`, etc. | Recommendation logic (`ForYouSuggestionEngine`) and grid rendering are coupled to screen-specific composables. |
| **`features/player/`** | `ui/player/*` (10 files: `MiniPlayer.kt`, `MiniPlayerComponents.kt`, `Thumbnail.kt`, `Queue.kt`, `LyricsScreen.kt`, etc.), `ui/component/Lyrics.kt`, `ui/menu/PlayerMenu.kt` | UI directly reads `PlayerConnection` / `MusicService` and catches exceptions silently in `MiniPlayer.kt` & `Thumbnail.kt`. |
| **`features/library/`** | `ui/screens/library/*` (6 files), `ui/screens/StatsScreen.kt`, `HistoryViewModel.kt`, `LibraryViewModels.kt`, `LocalPlaylistViewModel.kt`, `AutoPlaylistViewModel.kt` | Directly queries Room DAOs without a unified `PersistenceAdapter` / `libraryStore`. |
| **`features/auth/`** | `ui/screens/LoginScreen.kt`, `PoTokenViewModel.kt`, `ui/screens/settings/DiscordLoginScreen.kt`, `AccountViewModel.kt` | Credentials/cookies stored in DataStore; no unified `AuthService` or `TokenStore` abstraction. |
| **`features/jam/`** | `together/*` (11 files), `desktop/DesktopJamManager.kt`, Jam UI in `MainActivity.kt` / `ui/player/` / `desktop/Main.kt` | Jam state and playback application live inside `MusicService.kt` (lines 2052–3097) and `Main.kt` (lines 121–160). |
| **`features/settings/`** | `ui/screens/settings/*` (27 files, including `UpdateScreen.kt`, `StorageSettings.kt`, `ThemeCreatorScreen.kt`) | Settings read/write DataStore keys directly via `PreferenceKeys.kt`. |
| **`state/`** (Stores + Selectors) | Scattered across `PlayerConnection.kt`, `MusicService.kt` `StateFlow`s, `DesktopStore.kt`, and 27 `viewmodels/*.kt` | No single source of truth; `MusicService` owns both ExoPlayer and queue/Jam/persistence state. |
| **`services/audio/`** | `playback/MusicService.kt` (4,789 lines), `playback/PlayerConnection.kt`, `playback/CrossfadeAudio.kt`, `CrossfadeAudioProcessor.kt`, `EqualizerModels.kt`, `SleepTimer.kt`, `playback/queues/*` (7 files), `desktop/DesktopAudioPlayer.kt`, `utils/YTPlayerUtils.kt`, `utils/StreamClientUtils.kt` | **High coupling:** `MusicService.kt` mixes ExoPlayer, `ResolvingDataSource`, MediaSession, Room writes, Discord RPC, Last.fm scrobbling, Lyrics preloading, and Jam WebSocket client/host. |
| **`services/assets/`** | `utils/CoilBitmapLoader.kt`, `utils/ArtworkStorage.kt`, `utils/ResolveImages.kt`, `utils/DiscordImageResolver.kt`, `ui/component/shimmer/*` (5 files) | No unified `AssetPipeline` or deterministic `FallbackArt`; image failures fall back ad-hoc or leave blank boxes. |
| **`services/api/`** | `:innertube`, `:kugou`, `:lrclib`, `:lastfm`, `:simpmusic`, `:betterlyrics`, `:kizzy`, `:canvas`, `lyrics/*` (11 files), `utils/NetworkUtils.kt`, `utils/NetworkConnectivityObserver.kt` | Well-modularized into Gradle subprojects, but consumed directly by UI/ViewModels/Service without a unified `ApiClient` / `StreamResolver`. |
| **`services/persistence/`** | `db/MusicDatabase.kt`, `db/DatabaseDao.kt`, `db/entities/*` (29 files), `utils/DataStore.kt`, `constants/PreferenceKeys.kt`, `playback/DownloadUtil.kt`, `ExoDownloadService.kt`, `viewmodels/BackupRestoreViewModel.kt`, `desktop/DesktopStore.kt` | Room + DataStore on Android; separate `DesktopStore` on Windows. |
| **`services/sync/`** | `utils/SyncUtils.kt`, `utils/ScrobbleManager.kt`, `utils/DiscordRPC.kt` | No offline-first outbox or cross-device sync abstraction. |
| **`services/update/`** | `utils/Updater.kt`, `utils/UpdateCheckWorker.kt`, `utils/UpdateNotificationManager.kt`, `desktop/DesktopUpdater.kt` | Separate Android/Desktop updaters; must be preserved. |
| **`shared/`** | `models/*` (6 files), `constants/*` (6 files), `extensions/*` (10 files), `ui/theme/*` (5 files), `ui/component/*` (41 files), `ui/utils/*` (11 files), `utils/Utils.kt`, `utils/GlobalLog.kt` | Theme tokens and UI primitives are mixed with Android-specific utilities. |

---

## 3. Targeted Audits

### 3.1 Audio API Call Sites
- **Android (`ExoPlayer` / `MediaSession` / `AudioManager`):**
  - `playback/MusicService.kt` (41 matches): owns `ExoPlayer`, `MediaLibrarySession`, `AudioManager` audio focus, `ResolvingDataSource`, `CrossfadeAudioProcessor`.
  - `playback/MediaLibrarySessionCallback.kt` (33 matches): Media3 session callbacks.
  - `playback/CrossfadeAudio.kt` (5 matches), `extensions/ExoPlayerExtensions.kt` (4 matches).
  - `playback/DownloadUtil.kt` (3 matches), `playback/ExoDownloadService.kt` (6 matches).
  - `di/AppModule.kt` (1 match), `constants/MediaSessionConstants.kt` (1 match).
  - **UI/Menu leakage:** `ui/player/Thumbnail.kt` (18 matches), `ui/player/Queue.kt` (1 match), `ui/component/Items.kt` (4 matches), `ui/component/GridMenu.kt` (1 match), `ui/menu/*` (27 matches across 8 files), `ui/screens/*` (12 matches across 4 files), `viewmodels/AutoPlaylistViewModel.kt` & `LibraryViewModels.kt` (1 match each).
- **Desktop (`javafx.scene.media.MediaPlayer`):**
  - `desktop/src/main/kotlin/com/anmol/sangeet/desktop/DesktopAudioPlayer.kt`: wraps JavaFX `MediaPlayer` on FX thread.

### 3.2 Stream / URL Resolution Call Sites
- `app/.../utils/YTPlayerUtils.kt` (26 matches): resolves YouTube stream URLs via `:innertube` + `NewPipeExtractor` signature deciphering.
- `app/.../playback/MusicService.kt` (26 matches) & `playback/DownloadUtil.kt` (8 matches): calls `YTPlayerUtils.playerResponseForPlayback` inside `ResolvingDataSource.Factory` (line 4111).
- `app/.../utils/StreamClientUtils.kt` (1 match) & `db/entities/FormatEntity.kt` (1 match).
- `desktop/.../DesktopAudioPlayer.kt` (`resolveAudioUrl`): iterates `ANDROID_MUSIC`, `IOS`, `ANDROID_VR_NO_AUTH`, `WEB_REMIX` via `YouTube.player(...)` without `NewPipeExtractor` deciphering (fails if `url` is null/ciphered).

### 3.3 Local Persistence Call Sites
- `app/.../db/MusicDatabase.kt` (3 matches): Room database + 29 entity classes in `db/entities/`.
- `app/.../utils/DataStore.kt` (2 matches) & `constants/PreferenceKeys.kt`: DataStore Preferences.
- `app/.../playback/MusicService.kt` (4 matches): persists queue/player state (`PersistQueue`, `PersistPlayerState`).
- `app/.../viewmodels/BackupRestoreViewModel.kt` (2 matches): ZIP/DB backup & restore.
- `app/.../ui/widget/EchofyWidget.kt` (2 matches) & `utils/ComposeToImage.kt` (2 matches).
- `desktop/.../DesktopStore.kt`: desktop local state persistence.

### 3.4 Silent `catch` Blocks
A regex scan across `app/src/main/kotlin`, `desktop/src/main/kotlin`, and `innertube/src/main/kotlin` found **74 empty or comment-only `catch` blocks** (plus `SilentHandler` coroutine exception handlers in `MusicService.kt`):

| File | Silent `catch` Count | Notable Lines |
| :--- | :---: | :--- |
| `playback/MusicService.kt` | **34** | Lines 826, 836, 977, 987, 1248, 3091–3101, 3288–3300, 3664, 3767, 3782, 3832, 3848, 4365, 4385, 4573–4669, 4708 |
| `MainActivity.kt` | **3** | Lines 316, 379, 1590 |
| `App.kt` | **3** | Lines 91, 202, 310 |
| `ui/player/Thumbnail.kt` | **3** | Lines 372, 377, 603 |
| `utils/ArtworkStorage.kt` | **3** | Lines 51, 60, 72 |
| `utils/UpdateNotificationManager.kt` | **3** | Lines 119, 134, 177 |
| `playback/PlayerConnection.kt` | **2** | Lines 147, 164 |
| `ui/player/MiniPlayer.kt` | **2** | Lines 262, 267 |
| `ui/player/MiniPlayerComponents.kt` | **2** | Lines 182, 187 |
| `ui/component/Lyrics.kt` | **2** | Lines 779, 2375 |
| `ui/screens/settings/ListenBrainzManager.kt` | **2** | Lines 44, 57 |
| `utils/ForYouSuggestionEngine.kt` | **2** | Lines 155, 180 |
| Other (`ExoPlayerExtensions.kt`, `DraggableScrollBarOverlay.kt`, `LyricsMenu.kt`, `LyricsScreen.kt`, `LoginScreen.kt`, `DiscordLoginScreen.kt`, `ComposeToImage.kt`, `GlobalLog.kt`, `ResolveImages.kt`, `TranslatorLanguages.kt`, `BackupRestoreViewModel.kt`, `HomeViewModel.kt`, `LyricsMenuViewModel.kt`) | **13** | 1 each |

---

## 4. Jam ("Together") Bug Investigation

**Symptom:** Listeners join a Jam room and see the current song metadata/queue in the UI, but audio does not play on their device, and the host connection is flaky.

### Root Causes Observed in Code
1. **Desktop listener ignores state updates when `queueHash` is unchanged (`desktop/.../Main.kt` lines 124–147):**
   - `onRemoteState` only calls `player.playTrack(...)` inside `if (newTracks.isNotEmpty() && remote.queueHash != currentQueueHash)`.
   - Play/pause, seek, and `currentIndex` changes within the same queue never reach `DesktopAudioPlayer`, and `DesktopAudioPlayer.resolveAudioUrl` has no signature-deciphering fallback when `url` is absent.
2. **Android listener playback & clock-base mismatch (`app/.../MusicService.kt` lines 2913–3048):**
   - `applyRemoteRoomState` builds `MediaItem`s from `TogetherTrack` and calls `player.setMediaItems(...)` + `player.prepare()`, relying on `ResolvingDataSource`. When stream resolution fails or `player` enters `STATE_IDLE`/error, `SilentHandler` swallows coroutine errors and no user-facing retry/fallback runs.
   - `MusicService.kt` (line 2940) compares `sentAt <= lastSentAt` and computes `now - correctedSentAt` using `SystemClock.elapsedRealtime()`, whereas `DesktopJamManager.kt` (line 231) sends `System.currentTimeMillis()`. Mixing wall-clock epoch ms with device-uptime ms corrupts drift calculation across Android ↔ Desktop sessions.
3. **Host WebSocket has no reconnection (`TogetherOnlineHost.kt` lines 94–137, `DesktopJamManager.kt` lines 216–247):**
   - `TogetherOnlineHost.connect()` opens `client.webSocket(...)` once without a retry/backoff loop. Any transient drop (e.g., Render.com idle timeout or network handoff) terminates `runLoop`, leaving `MusicService.togetherBroadcastJob` (line 2198) silently sending `RoomState` into a closed `session`.
   - `DesktopJamManager.hostOnline` similarly lacks a reconnect loop and immediately transitions to `DesktopJamStatus.Error` on socket close.

### Fix Strategy (Target Phases 2 & 5)
- Sync **only** `{ trackId, positionMs, status, hostTimestamp }` (using a consistent UTC epoch or server-synced clock, never stream URLs).
- Let each client's `AudioEngine` + `StreamResolver` resolve its own playable stream at play time with full retry/fallback.
- Add exponential-backoff WebSocket reconnection + "reconnecting…" state to both `JamService` host and guest roles.

---

## 5. Baseline Smoke-Test Checklist

Run before and after each phase on both **Android** and **Windows Desktop**:

- [ ] **Launch:** Cold start app; Home screen renders without crash.
- [ ] **Search:** Search for a track by title/artist; results and cover art load.
- [ ] **Play:** Tap a search result; audio starts within 3 s and PlayerBar/MiniPlayer updates.
- [ ] **Pause / Resume:** Pause and resume playback; position is preserved.
- [ ] **Seek:** Scrub seek bar forward and backward; audio jumps to target position.
- [ ] **Skip:** Skip next / previous in queue; metadata, cover art, and audio stay in sync.
- [ ] **Background:** Background the app (Android); audio continues and media notification controls work.
- [ ] **Kill & Relaunch:** Force-stop app and relaunch; last queue/track/position and settings are restored.
- [ ] **Jam:** Host a Jam session, join from a second device, verify listener audio plays, stays synced within ~1.5 s, and recovers if host/guest briefly disconnects.
- [ ] **Updates & Branding:** Verify in-app updater check and Sangeet branding/credits remain intact.
