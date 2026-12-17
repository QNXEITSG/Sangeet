# Sangeet 2026 — Task A5: Floating Liquid-Glass Bottom Navigation

**Date:** 2026-12-17  
**Branch:** `ui/a-foundation`  
**Parent Commit:** `edc0aa1d0c8ef39028f7962b9a5878a4bddc43c8` (A4)  
**Scope:** Replace legacy sidebar / compact `NavigationBar` with one floating translucent liquid-glass bottom pill (`V2026BottomNavigation`) when `v2026` gate is enabled. Gate OFF and all screen contents/mini-player remain unchanged.

---

## 1. Navigation & Route Mapping

| Pill Destination (Order) | Vector Icon | Target State / Action | Notes |
| :--- | :--- | :--- | :--- |
| 1. **Home** | `HomeVectorIcon` | `showProfileDialog = false; currentRoute = WebRoute.Home` | Reuses existing `WebRoute.Home` |
| 2. **Search** | `SearchVectorIcon` | `showProfileDialog = false; currentRoute = WebRoute.Search` | Reuses existing `WebRoute.Search` + `searchQuery` |
| 3. **Library** | `LibraryVectorIcon` | `showProfileDialog = false; currentRoute = WebRoute.Library` | Reuses existing `WebRoute.Library` |
| 4. **Profile** | Google `avatarUrl` (`SafeWebArt`) or `ProfileVectorIcon` | `showProfileDialog = !showProfileDialog` | Reuses existing `showProfileDialog` (no duplicate Profile route created); `Developers` & `Sign out` paths remain unchanged |

- **Gate OFF (`v2026Enabled == false`):** Renders exact legacy desktop sidebar (`!isCompact`) and compact bottom `NavigationBar` (`isCompact`).
- **Gate ON (`v2026Enabled == true`):** Hides legacy sidebar and compact `NavigationBar`; renders `V2026BottomNavigation` floating at `Alignment.BottomCenter` across all viewports (`390x844`, `768x900`, `1280x800`), with `88.dp` bottom content inset on the main shell so scrollable content and the untouched `MiniPlayer` clear the floating pill cleanly.

---

## 2. Glass Rendering & Blur Capability

- **Renderer check:** Compose Multiplatform `1.10.0` (`js(IR)` / Skiko Canvas) `Modifier.blur(...)` blurs a composable's own content rather than performing a CSS `backdrop-filter` backdrop blur behind the canvas layer.
- **Fallback used:** Layered Compose/Skiko translucent light-glass capsule:
  - Restrained floating shadow (`tokens.elevation.floating`, `6.dp`)
  - Translucent light specular gradient (`Color.White.copy(alpha = 0.88f)` → `c.surfaceSubtle.copy(alpha = 0.78f)`)
  - Fine bright edge highlight (`1.dp` `Color.White.copy(alpha = 0.92f)` → `c.outlineStrong.copy(alpha = 0.55f)`)
  - Soft inset active capsule (`c.chipPink` `#FCE8E8` with `1.dp` `c.brand.copy(alpha = 0.5f)` border, animated via `tokens.motion.effectiveDurationMs(tokens.motion.shortMs)` respecting `prefers-reduced-motion`).

---

## 3. Files Changed
| File | Action | Purpose |
| :--- | :--- | :--- |
| `web/src/jsMain/kotlin/com/anmol/sangeet/web/nav/V2026BottomNavigation.kt` | Created | Floating liquid-glass bottom pill + vector icons (`HomeVectorIcon`, `LibraryVectorIcon`, `ProfileVectorIcon`) |
| `web/src/jsMain/kotlin/com/anmol/sangeet/web/Main.kt` | Modified | Hide legacy sidebar/NavigationBar when `v2026Enabled == true`, add `88.dp` bottom shell inset, and overlay `V2026BottomNavigation` |
| `web/build/dist/js/productionExecutable/sangeet-web.js` | Rebuilt | Production web bundle (`:web:jsBrowserDistribution`) |
| `docs/ui/A5-navigation-redesign.md` | Created | This A5 navigation architecture & verification note |

---

## 4. Known Limitations
- True backdrop blur behind Skiko Canvas is not supported by Compose/JS `Modifier.blur`; layered translucent specular surface is used as documented above.
- Desktop (`:desktop`) and Android (`:app`) navigation remain separate modules and were not modified in Web A5.
