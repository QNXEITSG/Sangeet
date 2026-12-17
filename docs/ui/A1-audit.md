# Sangeet 2026 — Task A1: Repository Audit & Stack Detection

**Date:** 2026-12-17  
**Task:** A1 · Part A: Foundation · Read-only technical discovery  
**Scope:** Audit only. No application source, configuration, assets, lockfiles, package manifests, or OAuth files were modified.

---

## 1. Repository Identity & Pre-Flight Status

- **Authoritative Repository:** `QNXEITSG/Sangeet` (remote `sangeet`: `https://github.com/QNXEITSG/Sangeet.git`)
  - *Note:* Remote `origin` points to `https://github.com/Vidya-Inc/Echofy.git` (disjoint 8-commit history at `ee2bdec`). Per owner direction, `origin/main` was not used.
- **Production Branch:** `main` on `sangeet` (`sangeet/main`)
  - Verified via Vercel project `sangeet` (`prj_8fVFuNIDyZlE4bMVrahsxpilu7Z8`, team `team_Ge3YYP5OzJsDV7aweFJOMLF4`): latest production deployment `dpl_67P54KnvgERBbn1Rj4695yrjwigM` (`READY`, `sangeet-liart.vercel.app`) has `meta.githubOrg: "QNXEITSG"`, `meta.githubRepo: "Sangeet"`, `meta.githubCommitRef: "main"`, `meta.githubCommitSha: "136db23f9ce0ae1a7ec7e40dae3c7a94933d10b7"`.
- **Inspected Commit:** `136db23f9ce0ae1a7ec7e40dae3c7a94933d10b7` (`feat(web): vector icons, pill mini player, profile avatar, EQ toggle & LRCLIB/Lyrics.ovh fallback`)
- **Rollback Tag:** `pre-ui-2026-12` → `136db23f9ce0ae1a7ec7e40dae3c7a94933d10b7` (created locally; not pushed)
- **Working Branch:** `ui/a-foundation` → `136db23f9ce0ae1a7ec7e40dae3c7a94933d10b7` (created locally from `sangeet/main`; not pushed)

### Pre-flight Command Outputs
```text
git status --short --branch (before setup):
## refactor/p7-integration...sangeet/refactor/p7-integration [ahead 1]

git fetch sangeet:
From https://github.com/QNXEITSG/Sangeet
   37bcf28..136db23  main       -> sangeet/main

git rev-parse sangeet/main:
136db23f9ce0ae1a7ec7e40dae3c7a94933d10b7

git checkout sangeet/main && git tag pre-ui-2026-12 && git checkout -b ui/a-foundation:
HEAD is now at 136db23
Switched to a new branch 'ui/a-foundation'

git status --short --branch (after setup):
## ui/a-foundation
```

---

## 2. Stack & Tooling Inventory

| Area | Verified Evidence |
| :--- | :--- |
| **Framework** | **Web (`:web`):** Kotlin Multiplatform (`2.3.10` in `gradle/libs.versions.toml`) + JetBrains Compose Multiplatform (`1.10.0` in `gradle/libs.versions.toml`) targeting `js(IR)` / Skiko Canvas (`web/build.gradle.kts:8-24`). **No React/Next.js/Vite.**<br>**Desktop (`:desktop`):** Compose Multiplatform JVM (`1.10.0`) + JavaFX Media `21.0.5` (`desktop/build.gradle.kts:19-44`).<br>**Android (`:app`):** Jetpack Compose (`1.10.4`), Material3 (`1.5.0-alpha09`), AGP `9.1.1` (`gradle/libs.versions.toml:2-10`). |
| **Language** | Kotlin `2.3.10` (Gradle wrapper reports Kotlin `2.2.21` bundled with Gradle `9.3.1`; `libs.versions.toml:5` declares `kotlin = "2.3.10"`). Server API functions in `api/*.js` and `scripts/local-dev-server.mjs` are plain ES Module JavaScript (`export default async function handler(req, res)`). No `tsconfig.json` or `jsconfig.json`. |
| **Bundler / dev server** | Gradle Kotlin/JS IR + Webpack (`:web:jsBrowserDistribution` outputs to `web/build/dist/js/productionExecutable/sangeet-web.js`, configured in `web/build.gradle.kts:8-14`). Local dev server: `scripts/local-dev-server.mjs` (Node HTTP server on `127.0.0.1:3000` serving `web/build/kotlin-webpack/js/developmentExecutable`, `web/src/jsMain/resources`, `web/build/dist/js/productionExecutable`, and `/api/*`). |
| **Styling** | Web UI is rendered via Compose Multiplatform Skiko `<canvas>` in `web/src/jsMain/kotlin/com/anmol/sangeet/web/Main.kt` using `WebWinter` (`Main.kt:118-130`) and `darkColorScheme` (`Main.kt:723-729`). Global HTML/CSS shell is `web/src/jsMain/resources/index.html:7-17` (inline `<style>` setting `html, body` `#121212`, `overflow: hidden`, system sans font). |
| **Package manager** | Gradle `9.3.1` (`gradle/wrapper/gradle-wrapper.properties:3`) for Kotlin/Android/Desktop/Web builds. Kotlin/JS manages npm/webpack internally via `kotlin-js-store/yarn.lock` (`build/js/package.json`). No root `package.json` or `api/package.json`. |
| **Node runtime** | Local machine: `node -v` → `v26.14.0`. Vercel project `sangeet` (`get_project`): `nodeVersion: "26.x"`. No `.nvmrc` or `.node-version` in repo. |
| **Routing** | **Web:** Enum-based local state `currentRoute by remember { mutableStateOf(WebRoute.Home) }` (`Main.kt:148-154, 737`) with `WebRoute` values `Home`, `Search`, `Library`, `Jam`, `Developers` (plus `isMiniPlayerOpen` overlay for Now Playing, `Main.kt:755`). No URL-path router (`vercel.json:5-10` rewrites non-`/api/` paths to `/index.html`).<br>**Android:** `androidx.navigation:navigation-compose:2.9.7` (`app/src/main/kotlin/com/anmol/echofy/ui/screens/NavigationBuilder.kt`). |
| **State / data** | **Web:** Compose `remember { mutableStateOf(...) }` / `mutableStateMapOf` inside `SangeetWebApp()` (`Main.kt:722-778`), backed by `window.localStorage` helpers (`Main.kt:244-249, 288-350`).<br>**Desktop:** `DesktopStore.kt` + Compose state in `desktop/Main.kt`.<br>**Android:** Hilt `2.59.2`, Room `2.8.4`, DataStore `1.2.0`, ViewModels. |
| **API layer** | **Web:** `window.fetch(...)` to same-origin Vercel Serverless Functions in `api/`: `/api/search` (`api/search.js`), `/api/audio` (`api/audio.js`), `/api/stream` (`api/stream.js`), `/api/lyrics` (`api/lyrics.js`), `/api/auth/callback` (`api/auth/callback.js`).<br>**Native:** `:innertube`, `:lrclib`, `:kugou`, `:lastfm`, `:simpmusic`, `:betterlyrics` Ktor/OkHttp modules. |
| **Auth** | **Read-only.** Web uses Google OAuth 2.0 implicit/token-hash flow initiated by `startGoogleOAuth()` (`Main.kt:362-373`) using `GOOGLE_CLIENT_ID` (`Main.kt:250`), fetching `https://www.googleapis.com/oauth2/v3/userinfo` (`fetchGoogleUserInfo`, `Main.kt:789`), plus optional server-side code exchange in `api/auth/callback.js:45-80`. |
| **Android package** | Gradle module `:app` (`app/build.gradle.kts:18-28`): `namespace = "com.anmol.echofy"`, `applicationId = "com.anmol.sangeet"`, `minSdk = 26`, `targetSdk = 36`, `compileSdk = 36`, `versionName = "1.0.0"`. Build command in CI (`.github/workflows/release.yml:49-51`): `./gradlew :app:assembleUniversalRelease --no-daemon` (or `:app:assembleUniversalDebug`). |
| **Windows package** | Gradle module `:desktop` (`desktop/build.gradle.kts:47-69`): Compose Desktop `mainClass = "com.anmol.sangeet.desktop.MainKt"`, `TargetFormat.Exe, TargetFormat.Msi`, `packageName = "Sangeet"`, `packageVersion = "1.0.0"`. Build command in CI (`.github/workflows/release.yml:83`): `.\gradlew.bat :desktop:packageExe --no-daemon`. |
| **Tests** | **Web (`:web`):** 0 test files (`:web:jsTest` → `NO-SOURCE`).<br>**Desktop (`:desktop`):** 0 test files (`:desktop:test` → `NO-SOURCE`).<br>**Android (`:app`):** 7 JUnit4 (`4.13.2`) unit test files under `app/src/test/kotlin/com/anmol/echofy/` (`LyricsModuleTest.kt`, `CookieParsingTest.kt`, `StopMusicOnTaskClearTest.kt`, `TogetherCoreTest.kt`, `TogetherGuestPlaybackPlannerTest.kt`, `AddToPlaylistDialogFilterTest.kt`, `SyncLikedSongsOrderingTest.kt`). Command `:app:testUniversalDebugUnitTest` is **BLOCKED** locally due to missing Android SDK (`ANDROID_HOME` / `local.properties`). |
| **Lint / format** | `lint.xml` (Android Lint `UnsafeOptInUsageError` ignore for Media3 `UnstableApi`). No ESLint, Prettier, Biome, ktlint, or detekt config found. `node --check` passes on all `api/*.js` and `scripts/local-dev-server.mjs`. |
| **CI / deployment** | **Vercel:** `vercel.json` (`buildCommand: "true"`, `outputDirectory: "web/build/dist/js/productionExecutable"` — prebuilt `sangeet-web.js` is committed in git and served directly).<br>**GitHub Actions:** `.github/workflows/release.yml` (triggers on `v*` tags / `workflow_dispatch`; builds Android APK, Windows EXE, Web distribution, and deploys to Vercel). `.githubworkflow/vercel.yml` is a legacy/malformed workflow file outside `.github/workflows/`. |

---

## 3. Screen & Component Map (Web Application)

All Web screens and shared components reside in `web/src/jsMain/kotlin/com/anmol/sangeet/web/Main.kt` (2,026 lines) inside `SangeetWebApp()` (`Main.kt:722`).

| Screen / Area | Entry / Location | Key Child Elements & Dependencies | States & Known Issues |
| :--- | :--- | :--- | :--- |
| **Home** | `WebRoute.Home` (`Main.kt:1300-1476`) | Header (`Main.kt:1090-1190`: avatar, `"Hello, <name>"` / `"Welcome Back"`, Search & Bell icons), Search pill (`Main.kt:1257-1297`), Hero card + `Discover` `LazyRow` (`Main.kt:1317-1383`), `CATEGORIES` chips (`HOME_MOOD_CHIPS`, `Main.kt:1387-1420`), `RECENTLY PLAYED` `LazyRow` (`Main.kt:1422-1455`), `HomeFooter` (`Main.kt:1458-1474`). | `WebFeedState` (`Loading`, `Empty`, `Error` with Retry, `Loaded`). Footer sits near/behind docked mini-player when active. |
| **Search** | `WebRoute.Search` (`Main.kt:1478-1494`) | Shared search pill (`BasicTextField`, 300ms debounce in `LaunchedEffect(searchQuery, selectedMoodQuery, refreshEpoch)` at `Main.kt:985-1000`), `TrackGridSection` (`Main.kt:1977-2025`) calling `fetchTracksFromApi(effectiveQuery)` (`/api/search`). | `Loading`, `Empty`, `Error` (Retry button), `Loaded`. Compact mode hides search bar unless `showSearchBar` or `WebRoute.Search`. |
| **Library** | `WebRoute.Library` (`Main.kt:1496-1509`) | Combines `(likedItems + recentItems).distinctBy { it.id }` into `TrackGridSection`. Persisted in `localStorage` (`sangeet_web_liked_v1`, `sangeet_web_recent_v1`, `Main.kt:244-245`). | `Empty` message (`"Play or like songs to build your Library."`) or `Loaded` grid. No playlists/collections on Web. |
| **Jam / Listen Together** | `WebRoute.Jam` (`Main.kt:1511-1542`) | `"Jam Together"` title, `jamRoomCode` `BasicTextField`, `"Join Room"` and `"Leave"` buttons, `jamStatusText`. | **Known Defect:** Web Jam is a **UI-only stub**—clicking `"Join Room"` only sets `jamStatusText` locally (`Main.kt:1533-1535`); there is no WebSocket/HTTP transport. Also omitted from compact bottom `NavigationBar` (`Main.kt:1633`). |
| **Now Playing** | `if (isMiniPlayerOpen && miniTrack != null)` (`Main.kt:1646-1935`) | Full-screen overlay with album-seed vertical gradient, `"PLAYING"` header, `Art`/`Lyrics` toggle (`Main.kt:1678-1730`), 5-star rating (`ratingsMap`), Heart like button, 44-bar `Canvas` waveform scrubber (`Main.kt:1783-1819`), `Prev`/`WebCrystalButton`/`Next`/EQ drawer toggle (`Main.kt:1822-1861`), `-10s`/`+10s`, Volume `Slider`, 5-band Equalizer UI (`eqBandsDb` — UI state only, not wired to Web Audio API), bottom `DownChevronIcon`. | Lyrics show loading, instrumental, empty, or synced/plain lines (`/api/lyrics`). Note: `eqBandsDb` has no DSP/WebAudio effect on `<audio>` or iframe. |
| **Developers** | `WebRoute.Developers` (`Main.kt:1544-1575`) | `WebDeveloperCard` (`Main.kt:1942-1974`) for `WebCredits.DEV_NAME` (`Anmol Srivastava`) and `WebCredits.CONTRIB_NAME` (`Sachin Vishwakarma`), GitHub/Instagram links, `"Sangeet Repository on GitHub"` button. | Accessible from desktop sidebar, compact bottom nav, HomeFooter `"Developers"` link, and Profile dialog. |
| **Profile / Auth** | Desktop sidebar card (`Main.kt:1052-1078`) + Header avatar (`Main.kt:1095-1136`) + `showProfileDialog` (`Main.kt:1192-1246`) | Displays Google user name/email/avatar (`USER_STORAGE_KEY`) or Guest Mode (`GUEST_STORAGE_KEY`), `"Google Sign-In"` (`startGoogleOAuth()`), `"Sign out"`, `"Upload Picture"` (`pickAvatarImage` via `<input type="file">` → `FileReader` → `AVATAR_STORAGE_KEY`). | Compact header shows `"Sign in"` button when `user == null` (`Main.kt:1157-1161`). |
| **Footer** | `HomeFooter` (`Main.kt:1458-1474`) | Rendered at bottom of `WebRoute.Home` scroll column: `"Made with ♥ by Vidya"`, GitHub (`QNXEITSG`), IG (`@this.is.rishav`), `"Developers"` link. | Only rendered on `WebRoute.Home`. |
| **Shared Infrastructure** | `Main.kt` | Docked pill MiniPlayer (`Main.kt:1581-1629`), Desktop 220dp sidebar (`Main.kt:1013-1079`), Compact `NavigationBar` (`Main.kt:1631-1642`, `isCompact = maxWidth < 680.dp`), `WinterGlassBox`, `WebCrystalButton`, `SafeWebArt`, vector icon composables (`Main.kt:432-615`), inline `showNotifications` card (`Main.kt:1248-1255`). | No dedicated modal/toast library; notifications and profile dialog are inline `WinterGlassBox` panels. |

**Quoted Snippet — Routing & Responsive Breakpoint (`web/src/jsMain/kotlin/com/anmol/sangeet/web/Main.kt:148-154, 1008`):**
```kotlin
private enum class WebRoute(val label: String) {
    Home("Home"), Search("Search"), Library("Library"), Jam("Jam"), Developers("Developers"),
}
// ...
val isCompact = maxWidth < 680.dp
```

---

## 4. Behaviour & Integration Map

### Playback State & Audio Pipeline (Web)
1. **Source of truth:** `SangeetWebApp()` local Compose state (`activeTrack`, `queue`, `isPlaying`, `isResolvingAudio`, `currentTimeSec`, `durationSec`, `usingEmbedFallback`, `playbackError`) + browser `org.w3c.dom.Audio` (`audioPlayer`) or dynamically mounted `#sangeet-embed-player` `HTMLIFrameElement`.
2. **Play flow (`playTrack`, `Main.kt:859-923`):**
   - Sets `activeTrack`, clears previous embed iframe, prepends to `recentItems` (`localStorage`), and fetches lyrics from `/api/lyrics` (with in-memory `lyricsCache`).
   - Sets `audioPlayer.src = "/api/audio?id=<videoId>"` and calls `audioPlayer.play()`.
   - On rejection or `audioPlayer.onerror`, calls `/api/stream?id=<videoId>` (`fetchStreamTarget`) and mounts a fixed-position YouTube `<iframe>` (`mountEmbedFrame`, `Main.kt:816-835`) controlled via `postMessage` (`playVideo`, `pauseVideo`, `seekTo`, `setVolume`) and `infoDelivery` window message events (`Main.kt:941-954`).
3. **Mini-player visibility:** Rendered whenever `activeTrack != null` (`Main.kt:1581`) above the compact `NavigationBar` (or bottom of main column on desktop). Clicking opens the full-screen `isMiniPlayerOpen` overlay (`Main.kt:1647`).

### Listen Together / Jam Lifecycle
- **Web (`Main.kt:1511-1542`):** UI-only stub; no network/WebSocket client.
- **Desktop (`desktop/src/main/kotlin/com/anmol/sangeet/desktop/DesktopJamManager.kt:32-36`):** Full Ktor WebSocket/HTTP client targeting `https://echofy-server.onrender.com/v1` with `JamRoomState` sync.
- **Android (`app/src/main/kotlin/com/anmol/echofy/together/*`):** Full host/guest WebSocket + LAN/online sync (`TogetherClient.kt`, `TogetherServer.kt`, `TogetherOnlineHost.kt`, `TogetherGuestPlaybackPlanner.kt`).

### Persistence (`localStorage` on Web)
- `sangeet_web_liked_v1` — JSON list of liked `WebMediaItem`s
- `sangeet_web_recent_v1` — JSON list of recently played `WebMediaItem`s (max 20)
- `sangeet_web_user_v1` — JSON `WebUser` (`name`, `email`, `picture`)
- `sangeet_web_avatar_v1` — Base64 data URL of custom uploaded profile picture
- `sangeet_web_guest_v1` — `"true"` if guest mode selected
- `sangeet_web_ratings_v1` — JSON map of `trackId -> 1..5`

### Environment Variables (Names Only) & API Endpoints
- **Env vars referenced in `api/`:** `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` (`api/auth/callback.js:45-46`), `LRCLIB_APP_ID` (`api/lyrics.js:125`).
- **Env vars referenced in `app/build.gradle.kts` / CI:** `LASTFM_API_KEY`, `LASTFM_SECRET`, `TOGETHER_BEARER_TOKEN`, `ANDROID_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`, `VERCEL_TOKEN`, `VERCEL_ORG_ID`, `VERCEL_PROJECT_ID`.
- **API Endpoints (`api/`):**
  - `GET /api/search?q=...` → YouTube Music `youtubei/v1/search` & `browse`
  - `GET /api/audio?id=...` → YouTube `youtubei/v1/player` audio stream proxy (2 MB chunked)
  - `GET /api/stream?id=...` → YouTube `youtubei/v1/player` URL + embed fallback resolver
  - `GET /api/lyrics?title=...&artist=...` → LRCLIB (`lrclib.net/api/get`, `/search`) + Lyrics.ovh (`api.lyrics.ovh/v1`, `/suggest`)
  - `GET /api/auth/callback` → Google OAuth `oauth2.googleapis.com/token` / redirect handler

### Cross-Platform & Browser/Native Differences
- `:web`, `:desktop`, and `:app` have **completely separate UI codebases** (no shared UI module). Changing `:web` UI does not alter `:desktop` or `:app` UI.
- Web runs inside a single Skiko `<canvas>` (`ComposeViewport` in `index.html`), so DOM `<audio>`, YouTube `<iframe>`, and `<input type="file">` are bridged via `kotlinx.browser` / JS interop, unlike Android Media3 ExoPlayer or Desktop JavaFX Media.

---

## 5. Baseline Build, Test & Check Results

| Check | Exact Command | Exit Code | Duration / Result |
| :--- | :--- | :--- | :--- |
| **Web Production Build** | `.\gradlew.bat :web:jsBrowserDistribution --no-daemon` | `0` | `57s` (wall `1m3s`) — **PASS** (`BUILD SUCCESSFUL`, 23 tasks: 2 executed, 21 up-to-date) |
| **Desktop & Web Tests** | `.\gradlew.bat :desktop:test :web:jsTest --no-daemon` | `0` | `2m31s` (wall `2m35s`) — **NO-SOURCE** (0 test files in `:desktop` and `:web`; `:desktop:compileKotlin` succeeded with 1 warning in `DesktopAudioPlayer.kt:81:47`) |
| **Android Unit Tests** | `.\gradlew.bat :app:testUniversalDebugUnitTest :desktop:test :web:jsTest --no-daemon` | `1` | `36s` — **BLOCKED** (`SDK location not found. Define a valid SDK location with an ANDROID_HOME environment variable or by setting the sdk.dir path in your project's local properties file at 'E:\Sangeet.app\local.properties'.`) |
| **API JS Syntax Check** | `node --check` on `api/*.js`, `api/auth/callback.js`, `scripts/local-dev-server.mjs` | `0` | **PASS** (all 6 files valid ES module syntax) |

---

## 6. Baseline Smoke Checklist (`http://127.0.0.1:3000` via `scripts/local-dev-server.mjs`)

| Check | Status | Observed Evidence |
| :--- | :--- | :--- |
| **App startup** | **PASS** | `http://127.0.0.1:3000/` returned HTTP 200; Compose Web canvas rendered with no fatal runtime error. |
| **Home** | **PASS** | Rendered desktop sidebar, Profile header (`"Hello, there / Welcome Back"`), search pill, `Discover` carousel, `CATEGORIES` chips, `RECENTLY PLAYED`, and `HomeFooter`. |
| **Search** | **PASS** | Search tab and search input opened; rendered 5-column `Discover` grid on desktop. |
| **Library** | **PASS** | Library opened `"Liked & Recently Played"` grid. |
| **Now Playing** | **PASS** | Clicking mini-player opened full-screen `PLAYING` view with artwork/lyrics toggle, 5-star rating, heart, waveform, transport controls, and EQ drawer. |
| **Playback** | **FAIL** | UI play/pause state toggled, but audio did not advance (`0:00 / --:--`) because `/api/audio?id=7siAvflp46s` returned `HTTP 403 Forbidden` and the YouTube embed fallback (`https://www.youtube.com/embed/7siAvflp46s?...`) aborted (`net::ERR_ABORTED`). |
| **Mini-player** | **PASS** | Docked pill mini-player appeared on track selection and updated with track metadata and play/pause/loading state. |
| **Listen Together / Jam** | **PASS (UI) / DEFECT** | Desktop sidebar `Jam` opened `"Jam Together"` join-code UI; no real-time transport/sync implemented on Web, and `Jam` is missing from mobile bottom nav. |
| **Profile / sign-out** | **PASS** | Clicking header avatar opened inline `"Upload Profile Picture"` card (`"Upload Picture"`, `"Developers"`, `"Close"`) without signing out. |
| **Developers** | **PASS** | `Developers` tab rendered `Anmol Srivastava (DEVELOPER)`, `Sachin Vishwakarma (CONTRIBUTOR)`, and GitHub/Instagram links. |
| **Responsive** | **PASS** | Verified at `390x844` (bottom 4-tab `NavigationBar`, mini-player above nav, `"Welcome Back"` truncated beside `"Sign in"` pill) and `1280x800` (full sidebar restored). |
| **Console/network** | **OBSERVED** | 0 console errors; network failures on `/api/audio?id=7siAvflp46s` (`403`) and YouTube embed (`net::ERR_ABORTED`). |

---

## 7. Known Defects, Risks, Unknowns & Blockers

1. **Stack mismatch with Master Guide reference snippets (CRITICAL for A2+):** Master Guide (00) reference code is React + TypeScript + plain CSS, whereas `:web` is **Kotlin/JS + Compose Multiplatform (`Skiko` Canvas)** (`web/src/jsMain/kotlin/com/anmol/sangeet/web/Main.kt`). All UI updates in A2+ must be ported into Compose Multiplatform Kotlin/JS (or intentionally migrated only if explicitly authorized).
2. **Web Jam / Listen Together is a stub:** `WebRoute.Jam` (`Main.kt:1511-1542`) has no WebSocket/API transport and is absent from the compact `NavigationBar` (`Main.kt:1633`).
3. **Web Equalizer UI is non-functional:** `eqBandsDb` / `eqEnabled` (`Main.kt:761-763, 1889-1921`) are visual-only state variables with no Web Audio API `BiquadFilterNode` wiring (EQ engine work is out of scope for this UI release).
4. **Local `/api/audio` 403 & embed abort:** Observed during local smoke test against YouTube upstream; playback verification in local dev may require valid YouTube session/network conditions.
5. **Android unit tests blocked locally:** `:app:testUniversalDebugUnitTest` requires `ANDROID_HOME` / `local.properties`.
6. **Prebuilt JS committed in git:** `vercel.json` sets `buildCommand: "true"` and serves `web/build/dist/js/productionExecutable/sangeet-web.js` directly from git. Any `:web` source change requires rebuilding `:web:jsBrowserDistribution` before deployment.
7. **Licences / third-party providers:** Repository `LICENSE` is GPL-3.0 (`desktop/build.gradle.kts:57`). Media/lyrics providers: YouTube Music Innertube, LRCLIB, Lyrics.ovh, Kugou, Last.fm, SimpMusic, BetterLyrics.

---

## 8. A2-Relevant Implementation Notes (Observations Only)

- **Global CSS entry:** `web/src/jsMain/resources/index.html:7-17` (inline `<style>` on `html, body`). Compose UI itself renders on Skiko `<canvas>`, not DOM CSS.
- **Font strategy:** `index.html:15` sets system sans stack (`-apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif`); `Main.kt` uses `FontFamily.Cursive` for script headings (`"Welcome Back"`, track titles, `"Discover"`, `"Developers"`) and default `FontFamily` elsewhere. No custom `.ttf`/`.woff2` font files are bundled in `web/src/jsMain/resources/`.
- **Feature-flag conventions:** None present in `:web`.
- **Hidden-route / navigation filtering:** `WebRoute` enum defines 5 routes (`Home`, `Search`, `Library`, `Jam`, `Developers`), while compact `NavigationBar` (`Main.kt:1633`) explicitly filters to 4 (`Home`, `Search`, `Library`, `Developers`), hiding `Jam` on narrow viewports.
- **Responsive layout approach:** `BoxWithConstraints` at `Main.kt:1003-1008` switches `isCompact = maxWidth < 680.dp` between a `220.dp` left sidebar (`!isCompact`) and a bottom `NavigationBar` (`isCompact`).

---

**Explicit Confirmation:** No application source, configuration, asset, lockfile, package manifest, or Google OAuth files were modified during Task A1. Only `docs/ui/A1-audit.md` and the authorized local git tag (`pre-ui-2026-12`) and branch (`ui/a-foundation`) were created.
