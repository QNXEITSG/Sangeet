# Sangeet 2026 — Task A4: Home Screen Redesign

**Date:** 2026-12-17  
**Branch:** `ui/a-foundation`  
**Parent Commit:** `a3606bc614e5ffaa3292a3ea79d8a8475f8f7a90` (A3)  
**Scope:** Web Home route (`WebRoute.Home`) only when `v2026` gate is enabled. Gate OFF and all other routes (`Search`, `Library`, `Jam`, `Developers`, `Profile`, `Now Playing`, `Mini-player`, `Sidebar`, `NavigationBar`) remain unchanged.

---

## 1. Home Route State & Composable Map

### Existing State Reused (No Duplication)
- `currentRoute: WebRoute` (`Home`, `Search`, `Library`, `Jam`, `Developers`)
- `currentUser: WebUser?`, `customAvatarUrl: String?`, `showProfileDialog: Boolean`
- `hasUnreadBell: Boolean`, `showNotifications: Boolean`
- `searchQuery: String`, `showSearchBar: Boolean`
- `feedState: WebFeedState` (populated by `LaunchedEffect(searchQuery, selectedMoodQuery, refreshEpoch)` via `/api/search`)
- `selectedMoodQuery: String` (`HOME_MOOD_CHIPS`: Classic, 90s, Modern, Indie, Chill, Bollywood)
- `recentItems: List<WebMediaItem>` (persisted in `localStorage` under `sangeet_web_recent_v1`)
- `playTrack(item, sourceList)`, `bitmapCache`

### New Home-Only File
- `web/src/jsMain/kotlin/com/anmol/sangeet/web/home/Sangeet2026HomeScreen.kt`:
  - `Sangeet2026HomeScreen(...)` — vertically scrollable container (`widthIn(max = 860.dp)` centered on desktop)
  - `HomeProfileHeader(...)` — wide coral (`c.brand`) panel, rounded-square avatar + `"Hello, <name>"` / `"Welcome Back"` on left (`c.onBrand`), `"Listen Together"` button + notification bell on right
  - `HomeSearchPill(...)` — soft rounded search pill (`c.surfaceSubtle` + `c.outline`) bound to existing `searchQuery` / `WebRoute.Search`
  - `DiscoverCarousel(...)` — `LazyRow` of rounded artwork cards with title + subtitle **below** the image
  - `CategoryChips(...)` — `HOME_MOOD_CHIPS` using `c.chipPink` (selected, with `c.brandAccessible` border) and `c.chipLavender` (unselected)
  - `RecentlyPlayedList(...)` — vertical history-style list of `recentItems` with `60.dp` rounded-square thumbnail, title, subtitle, and row click → `playTrack(item, recentItems)`

---

## 2. Files Changed
| File | Action | Purpose |
| :--- | :--- | :--- |
| `web/src/jsMain/kotlin/com/anmol/sangeet/web/home/Sangeet2026HomeScreen.kt` | Created | Pastel Home screen composables consuming `LocalSangeet2026Tokens` |
| `web/src/jsMain/kotlin/com/anmol/sangeet/web/Main.kt` | Modified | Render `Sangeet2026HomeScreen` for `WebRoute.Home` only when `v2026Enabled == true` (keeping legacy header/search/Home for Gate OFF and other routes) |
| `web/build/dist/js/productionExecutable/sangeet-web.js` | Rebuilt | Production web bundle (`:web:jsBrowserDistribution`) |
| `docs/ui/A4-home-redesign.md` | Created | This A4 plan & verification note |

---

## 3. Known Limitations / Observations
- `HOME_MOOD_CHIPS` triggers a real `/api/search` query via `selectedMoodQuery` (existing behaviour preserved; no new filter backend invented).
- `showNotifications` renders the existing inline notification banner (no new notification infrastructure added).
- `WebRoute.Jam` (wired to `"Listen Together"` button) remains the existing client-side stub documented in A1/A3.
