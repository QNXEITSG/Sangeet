# Sangeet 2026 — Task A6: Mini-Player Redesign and Final Docking

**Date:** 2026-12-17  
**Branch:** `ui/a-foundation`  
**Parent Commit:** `400fe4021f7252df45f0ec2f6596af7f8f7e3a7d` (A5)  
**Scope:** Redesigned docked mini-player (`V2026MiniPlayer`) and two-tier root dock immediately above `V2026BottomNavigation` when `v2026` gate is enabled. Gate OFF legacy mini-player, audio engine, Now Playing, Home, Nav pill, and all APIs remain unchanged.

---

## 1. Component, Data & Callback Map

- **Component:** `V2026MiniPlayer` in `web/src/jsMain/kotlin/com/anmol/sangeet/web/player/V2026MiniPlayer.kt`
- **Data Sources (Reused, Zero Duplication):**
  - `track: WebMediaItem` (`activeTrack` in `Main.kt`) → `title`, `subtitle`, `thumbnailUrl`
  - `isPlaying: Boolean`, `isResolvingAudio: Boolean`, `playbackError: String?`
  - `currentTimeSec: Double`, `durationSec: Double` → passive progress fraction `(currentTimeSec / durationSec).coerceIn(0f, 1f)`
  - `bitmap: ImageBitmap?` (`bitmapCache[track.thumbnailUrl]`) → `SafeWebArt` + restrained album-art tint
- **Callbacks:**
  - `onOpenNowPlaying` → `{ isMiniPlayerOpen = true }` (body tap)
  - `onTogglePlayPause` → existing `audioPlayer` / `sendEmbedCommand` / `playTrack(track)` logic (isolated trailing button)

---

## 2. Dynamic Album-Art Tint & Contrast Safety

- **Extraction (`extractRestrainedArtTint`):** Reads an 8×8 grid from `ImageBitmap.toPixelMap()` (decoded Skia bitmap already in `bitmapCache`, no DOM canvas or extra dependency). If `bitmap == null` or extraction fails, returns `null` cleanly.
- **Blending:** Blends `10%` of the extracted dominant colour into `tokens.colors.surface` (`#FFFFFF`) (`lerp(c.surface, dominant, 0.10f)`), or falls back to `lerp(c.surface, c.chipPink, 0.45f)` (`#FEF5F5`) when artwork is unavailable.
- **WCAG AA Guarantee:** Checks `wcagContrastRatio(c.textSecondary, compositedBg) >= 4.5`; if a dark/saturated tint lowers `textSecondary` below `4.5:1`, automatically upgrades secondary text to `c.textPrimary.copy(alpha = 0.85f)`.
- **Transition:** Single restrained `animateColorAsState` using `tokens.motion.effectiveDurationMs(tokens.motion.standardMs)` (`0ms` when `prefers-reduced-motion` is active).

---

## 3. Two-Tier Root Dock Geometry (`Main.kt`)

- Positioned at `Alignment.BottomCenter` of the root `BoxWithConstraints` with `padding(horizontal = tokens.dock.dockHorizontalMargin, vertical = tokens.dock.dockGap)`:
  - Top tier (`activeTrack != null`): `V2026MiniPlayer` (`widthIn(min = 312.dp, max = 432.dp)`, height `tokens.dock.miniPlayerHeight` = `64.dp`)
  - Gap: `tokens.dock.dockGap` (`10.dp`)
  - Bottom tier: `V2026BottomNavigation` (`height = 64.dp`)
- Shell bottom content inset: `164.dp` when `v2026Enabled && activeTrack != null`, `88.dp` when `v2026Enabled && activeTrack == null`.

---

## 4. Files Changed
| File | Action | Purpose |
| :--- | :--- | :--- |
| `web/src/jsMain/kotlin/com/anmol/sangeet/web/player/V2026MiniPlayer.kt` | Created | Redesigned pastel mini-player with progress line & safe album-art tint |
| `web/src/jsMain/kotlin/com/anmol/sangeet/web/Main.kt` | Modified | Two-tier root dock host + dynamic `164.dp`/`88.dp` shell bottom inset when `v2026Enabled == true` |
| `web/build/dist/js/productionExecutable/sangeet-web.js` | Rebuilt | Production web bundle (`:web:jsBrowserDistribution`) |
| `docs/ui/A6-mini-player-redesign.md` | Created | This A6 architecture & verification note |

---

## 5. Known Limitations
- Progress bar is passive (informational) and does not seek on tap/drag in the mini-player (seeking remains in Now Playing).
- Desktop (`:desktop`) and Android (`:app`) mini-players are separate modules and were not modified in Web A6.
