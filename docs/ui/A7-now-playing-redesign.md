# Sangeet 2026 — Task A7: Now Playing Screen Redesign

**Date:** 2026-12-17  
**Branch:** `ui/a-foundation`  
**Parent Commit:** `5dacfc2b80577ee2accd502d120a5bd3d2d4053e` (A6)  
**Scope:** Full Now Playing screen redesign (`V2026NowPlayingScreen`) under the `v2026` gate, coexisting with the anchored A5/A6 two-tier dock. Gate OFF legacy Now Playing, A5/A6 dock, audio engine, OAuth, and APIs remain unchanged.

---

## 1. Component, State & Callback Map

- **File:** `web/src/jsMain/kotlin/com/anmol/sangeet/web/player/V2026NowPlayingScreen.kt`
- **Composables:**
  - `V2026NowPlayingScreen` — light-pastel canvas with restrained top artwork halo, centered `widthIn(max = 600.dp)` scroll column, reusing `shellBottomInset` (`164.dp`) so content clears the anchored A5/A6 dock
  - `V2026NowPlayingTopBar` — single collapse button (`DownChevronIcon` → `isMiniPlayerOpen = false`) + `"NOW PLAYING"` label (no duplicate Lyrics button)
  - `V2026ArtworkHero` — proportional rounded-square `SafeWebArt` (`240.dp` compact / `280.dp` wide, `RoundedCornerShape(24.dp)`) with A2 pastel fallback
  - `V2026TrackMetadata` — full title/artist (`maxLines = 2`), `VerifiedBadgeIcon`, 5-star rating (`ratingsMap`), and Favourite heart (`likedItems`)
  - `V2026PlaybackTimeline` — 44-bar `Canvas` waveform scrubber (`c.brandAccessible` played / `c.outlineStrong` unplayed) + safe duration/position handling (`durationSec <= 0.0` → `0f` & `"--:--"`) + existing `seekToSec`
  - `V2026TransportControls` — `PrevVectorIcon`, prominent coral `Play/Pause` circle (`64.dp`, `c.brandAccessible` / `c.onBrandAccessible`), `NextVectorIcon`, and single `"Lyrics"` toggle pill
  - `V2026LyricsSection` — `AnimatedVisibility` expandable panel (respecting `tokens.motion.effectiveDurationMs`) showing existing `lyricsState` (`isLoading`, `isInstrumental`, empty, or synced/plain lines with `t.devanagariFamily` and tap-to-seek)

---

## 2. Route Integration & Dock Coexistence (`Main.kt`)

- Gate OFF (`!v2026Enabled`): renders exact legacy Now Playing (`Main.kt:1873-2135+`).
- Gate ON (`v2026Enabled`): renders `V2026NowPlayingScreen` *behind* the A5/A6 root dock (`BoxWithConstraints`) with `Modifier.padding(bottom = shellBottomInset)`, so the A6 mini-player + A5 nav pill remain anchored at the bottom and Now Playing content scrolls cleanly above the dock.
- Selecting `Home`, `Search`, `Library`, or `Profile` in `V2026BottomNavigation` sets `isMiniPlayerOpen = false` so navigation from Now Playing via the dock works seamlessly.

---

## 3. Files Changed
| File | Action | Purpose |
| :--- | :--- | :--- |
| `web/src/jsMain/kotlin/com/anmol/sangeet/web/player/V2026NowPlayingScreen.kt` | Created | Light-pastel Now Playing screen & subcomponents |
| `web/src/jsMain/kotlin/com/anmol/sangeet/web/Main.kt` | Modified | Gate `V2026NowPlayingScreen` behind `v2026Enabled`, reuse `shellBottomInset`, close Now Playing on dock tab selection (`PrevVectorIcon`, `NextVectorIcon`, `HeartVectorIcon`, `StarVectorIcon`, `DownChevronIcon`, `VerifiedBadgeIcon`, `WebLyricsState`, `formatDuration` made `internal`) |
| `web/build/dist/js/productionExecutable/sangeet-web.js` | Rebuilt | Production web bundle (`:web:jsBrowserDistribution`) |
| `docs/ui/A7-now-playing-redesign.md` | Created | This A7 architecture & verification note |

---

## 4. Known Limitations
- Local `/api/audio` returns `HTTP 403` (known A1 baseline), preventing live audio playback progression; waveform seek and duration display (`--:--`) are verified against real state.
- Desktop (`:desktop`) and Android (`:app`) Now Playing screens are separate modules and were not modified in Web A7.
