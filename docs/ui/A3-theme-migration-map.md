# Sangeet 2026 — Task A3: Theme Migration Map

**Date:** 2026-12-17  
**Branch:** `ui/a-foundation`  
**Parent Commit:** `8dbd32b9e59b41b94f257621fdf16ea5cbe5916c` (A2)  
**Target:** `:web` (`web/src/jsMain/kotlin/com/anmol/sangeet/web/Main.kt`)

---

## 1. Composition Boundary

- `SangeetWebApp()` (`Main.kt:726-738`) reads `readSangeet2026GateFromUrl()` and wraps the entire application in `Sangeet2026ThemeProvider(v2026Enabled = gate.v2026Enabled)`.
- `SangeetLegacyWebApp(v2026Enabled = gate.v2026Enabled)` receives `v2026Enabled` and resolves a single `WebActivePalette` via `rememberWebActivePalette(v2026Enabled)` from `LocalSangeet2026Tokens.current` when `v2026Enabled == true`, or `WebWinter` legacy values when `v2026Enabled == false`.
- **No duplicate hex values** are introduced in `Main.kt`; all light-pastel values come strictly from `LocalSangeet2026Tokens.current`.

---

## 2. Shared Consumer & Route Inventory

| Component / Route | Legacy Hard-Coded Values | A3 Token Mapping (`v2026 == true`) | Gate OFF (`v2026 == false`) |
| :--- | :--- | :--- | :--- |
| **Root `MaterialTheme` & Canvas** | `darkColorScheme(...)`, `WebWinter.BgBrush` (`#1B2329`→`#0E1317`) | `lightColorScheme(...)` + `Brush.verticalGradient(c.background, c.surfaceSubtle, c.background)` | Unchanged (`darkColorScheme` + `WebWinter.BgBrush`) |
| **Desktop Sidebar (`!isCompact`)** | `Color(0xFF0C171C)`, `WebWinter.GlassFill`, `WebWinter.IceHighlight`, `WebWinter.TextSecondary` | `c.surfaceSubtle`, `c.selectedContainer`, `c.selectedContent`, `c.textSecondary` | Unchanged |
| **Compact Bottom `NavigationBar` (`isCompact`)** | `Color(0xFF0C171C)`, `Color.White` icon | `c.surfaceElevated`, `c.textPrimary` / `c.textSecondary`, `NavigationBarItemDefaults.colors(indicatorColor = c.selectedContainer)` | Unchanged |
| **Shared `WinterGlassBox`** | `WebWinter.GlassFill`, `WebWinter.BorderStart/End` | `c.surface`, `c.outlineStrong` → `c.outline` | Unchanged |
| **Shared `WebCrystalButton`** | `Color.White.copy(alpha = ...)` snowflake strokes | `c.brandAccessible.copy(alpha = ...)` | Unchanged |
| **Shared `SafeWebArt`** | `fallbackGradientFor(title)`, `Color.White` initial | `listOf(c.chipPink, c.chipLavender)`, `c.textPrimary` initial | Unchanged |
| **Shared `VerifiedBadgeIcon`** | `WebWinter.Amber`, `Color.Black` check | `c.brand`, `c.onBrand` | Unchanged |
| **Home (`WebRoute.Home`)** | `Color.White`, `FontFamily.Cursive`, `Color(0xFFFFD54F)`/`0xFFFF6F00` chips, `WebWinter.Amber` | `c.textPrimary`, `t.display`/`t.title`/`t.body`, `c.chipPink`/`c.chipLavender` chips, `c.brandAccessible` play icon; white text kept only over dark photo scrims on image cards | Unchanged |
| **Header & Profile / Auth** | `WebWinter.AmberBrush` avatar, `Color.White` greeting, `showProfileDialog` & `showNotifications` `WinterGlassBox` | `c.brand` / `c.onBrand` avatar, `c.textPrimary`, `c.brandAccessible` search icon, `c.error` unread dot; OAuth/session logic untouched | Unchanged |
| **Search (`WebRoute.Search`)** | `WebWinter.GlassFill` search pill, `Color.White` input, `TrackGridSection` | `c.surfaceSubtle` search pill with `c.outline` border, `c.textPrimary` input, `TrackGridSection` via `c.surfaceElevated` / `c.selectedContainer` | Unchanged |
| **Library (`WebRoute.Library`)** | `Color.White` heading, `TrackGridSection` | `c.textPrimary` heading, `TrackGridSection` | Unchanged |
| **Jam / Listen Together (`WebRoute.Jam`)** | `Color.White`, `WebWinter.GlassFill`, `WebWinter.Amber` button, `WebWinter.IceHighlight` status | `c.textPrimary`, `c.surfaceSubtle` input, `c.brandAccessible`/`c.onBrandAccessible` Join button, `c.textSecondary` status | Unchanged |
| **Developers (`WebRoute.Developers`)** | `Color.White`, `FontFamily.Cursive`, `WebDeveloperCard` (`WebWinter.AmberBrush`, `Color.Black`) | `c.textPrimary`, `t.display`/`t.title`, `c.brand`/`c.onBrand` badge, `c.brandAccessible` role & heart | Unchanged |
| **Mini-Player** | `WinterGlassBox`, `Color.White` title & play circle, `WebWinter.Amber` icon | `c.surface` pill, `c.textPrimary`/`c.textSecondary`, `c.brandAccessible` play circle with `c.onBrandAccessible` icon | Unchanged |
| **Now Playing (`isMiniPlayerOpen`)** | Dark `fallbackGradientFor(title) + Color(0xFF0A1418)`, `Color.White` controls, `Color.White.copy(0.25f)` waveform, `WebWinter.Amber` active bars & EQ chips | Light pastel `Brush.verticalGradient(c.chipPink, c.chipLavender, c.background)`, `c.textPrimary`/`c.textSecondary` controls, `c.outlineStrong` unplayed waveform, `c.brand` played waveform, `c.brandAccessible`/`c.onBrandAccessible` primary play button & EQ chips | Unchanged |
| **Footer (`HomeFooter`)** | `WebWinter.BorderEnd`, `WebWinter.Amber`, `WebWinter.IceHighlight` | `c.outline`, `c.brandAccessible`, `c.textPrimary` | Unchanged |

---

## 3. Deferred Items
- `:app` (Android) and `:desktop` (Windows) are separate UI modules and are out of scope for Web A3.
- Individual screen layout/navigation redesigns (Home pastel layout, liquid-glass bottom nav pill, Listen Together header relocation, Now Playing layout) belong to B1–E2.
