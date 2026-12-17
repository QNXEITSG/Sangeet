# Sangeet 2026 — Task A2: Design Tokens, Fonts & Light Theme Foundation

**Date:** 2026-12-17  
**Branch:** `ui/a-foundation`  
**Baseline:** `QNXEITSG/Sangeet` `main` @ `136db23f9ce0ae1a7ec7e40dae3c7a94933d10b7` (tag: `pre-ui-2026-12`)  
**Scope:** Design-system foundation, local OFL font bundling, `v2026` OFF-by-default gate, and hidden developer style guide. No production screen redesigns.

---

## 1. Path Map & Source-Set Decisions

- **Source-set decision:** Per `docs/ui/A1-audit.md`, `:web`, `:desktop`, and `:app` have independent UI codebases with no shared `commonMain` UI module. All A2 web design tokens, fonts, theme provider, and style guide live in `web/src/jsMain/kotlin/com/anmol/sangeet/web/theme/`, and local font assets live in `web/src/jsMain/resources/fonts/` (packaged automatically into `web/build/dist/js/productionExecutable/fonts/` by `:web:jsProcessResources`).
- **Existing theme entry preserved:** `SangeetLegacyWebApp()` in `web/src/jsMain/kotlin/com/anmol/sangeet/web/Main.kt` retains `WebWinter` and `darkColorScheme(...)` unchanged when `v2026` is OFF (default) and for all normal routes when `v2026` is ON.

### Files Changed / Added
| File | Action | Purpose |
| :--- | :--- | :--- |
| `web/src/jsMain/kotlin/com/anmol/sangeet/web/theme/Sangeet2026Tokens.kt` | Created | Semantic colour, typography, spacing, shape, elevation, motion, and dock tokens + WCAG luminance/contrast helpers |
| `web/src/jsMain/kotlin/com/anmol/sangeet/web/theme/Sangeet2026Fonts.kt` | Created | Local same-origin loader for bundled Quicksand & Noto Sans Devanagari OFL fonts |
| `web/src/jsMain/kotlin/com/anmol/sangeet/web/theme/Sangeet2026Theme.kt` | Created | `LocalSangeet2026Tokens` provider, `Sangeet2026ThemeProvider`, `readSangeet2026GateFromUrl()`, reduced-motion detection |
| `web/src/jsMain/kotlin/com/anmol/sangeet/web/theme/Sangeet2026StyleGuide.kt` | Created | Hidden developer-only style guide displaying swatches, live WCAG contrast ratios, Latin + Devanagari specimens, spacing, radii, elevation, motion, and dock dims |
| `web/src/jsMain/kotlin/com/anmol/sangeet/web/Main.kt` | Modified | Minimal `SangeetWebApp()` wrapper reading `readSangeet2026GateFromUrl()`, wrapping with `Sangeet2026ThemeProvider`, and showing `Sangeet2026StyleGuideScreen` only when gated |
| `web/src/jsMain/resources/fonts/Quicksand-Variable.ttf` | Added | Locally bundled Quicksand variable TrueType font (weights 500/600/700) |
| `web/src/jsMain/resources/fonts/Quicksand-OFL.txt` | Added | SIL Open Font License 1.1 text for Quicksand |
| `web/src/jsMain/resources/fonts/NotoSansDevanagari-Variable.ttf` | Added | Locally bundled Noto Sans Devanagari variable TrueType font |
| `web/src/jsMain/resources/fonts/NotoSansDevanagari-OFL.txt` | Added | SIL Open Font License 1.1 text for Noto Sans Devanagari |
| `web/build/dist/js/productionExecutable/sangeet-web.js` | Rebuilt | Production web bundle (`:web:jsBrowserDistribution`) |
| `docs/ui/A2-theme-foundation.md` | Created | This implementation & verification note |

---

## 2. Token Table & Sampling Notes

### Colour Sampling
- Primary coral (`#F87670`), canvas (`#FFFFFF`), subtle search pill (`#F7F7F7`), pink chip (`#FCE8E8`), lavender chip (`#EEEAFB`), and dark navy ink (`#16203B`) were sampled from the supplied `ref_pastel_full.jpg` Home/Profile reference.
- **Accessibility fix for coral:** White text on `#F87670` yields `~2.58:1` (fails WCAG AA). Therefore `onBrand` is dark navy `#16203B` (`5.99:1` AA PASS), and `brandAccessible` (`#C83E3B`) + `onBrandAccessible` (`#FFFFFF`, `4.99:1` AA PASS) is provided for any future white-on-coral badge/label.

### Contrast Verification (Live-Computed in Style Guide)
| Pairing | Ratio | WCAG AA Status |
| :--- | :--- | :--- |
| `textPrimary` (`#16203B`) / `background` (`#FFFFFF`) | `16.11:1` | AA PASS |
| `textSecondary` (`#5E687D`) / `background` (`#FFFFFF`) | `5.60:1` | AA PASS |
| `textDisabled` (`#6B758A`) / `background` (`#FFFFFF`) | `4.63:1` | AA PASS |
| `textPrimary` (`#16203B`) / `surfaceSubtle` (`#F7F7F7`) | `15.03:1` | AA PASS |
| `onBrand` (`#16203B`) / `brand` (`#F87670`) | `5.99:1` | AA PASS |
| `onBrandAccessible` (`#FFFFFF`) / `brandAccessible` (`#C83E3B`) | `4.99:1` | AA PASS |
| `selectedContent` (`#16203B`) / `chipPink` (`#FCE8E8`) | `13.69:1` | AA PASS |
| `textPrimary` (`#16203B`) / `chipLavender` (`#EEEAFB`) | `13.65:1` | AA PASS |
| `onError` (`#FFFFFF`) / `error` (`#B91C1C`) | `6.47:1` | AA PASS |

### Other Token Families
- **Typography:** `display` (`28sp/34sp Bold`), `headline` (`22sp/28sp Bold`), `title` (`18sp/24sp SemiBold`), `body` (`14sp/20sp Medium`), `label` (`12sp/16sp SemiBold`), `caption` (`11sp/14sp Medium`), plus `devanagariFamily` (`Noto Sans Devanagari`).
- **Spacing:** `4, 8, 12, 16, 20, 24, 32 dp` (`xxs`–`xxl`).
- **Shapes:** `controlSmall=8dp`, `card=20dp`, `cardHero=24dp`, `sheet=28dp`, `chip=999dp`, `pill=999dp`.
- **Elevation:** `none=0dp`, `subtle=1dp`, `card=2dp`, `floating=6dp`, `sheet=8dp`.
- **Motion:** `shortMs=150`, `standardMs=250`, `longMs=400`, with `prefers-reduced-motion` detection (`effectiveDurationMs()` returns `0` when reduced motion is active).
- **Dock dimensions (tokens only):** `miniPlayerHeight=64dp`, `navPillHeight=64dp`, `dockGap=10dp`, `dockHorizontalMargin=16dp`.

---

## 3. Feature Gate & Hidden Style Guide Access

- **Mechanism:** In-memory URL query parameter check `readSangeet2026GateFromUrl()` in `Sangeet2026Theme.kt`.
  - Default (normal `/`): `v2026Enabled = false`, `styleGuideRequested = false`. No `localStorage` persistence, no OAuth/profile inference, no public settings toggle.
  - Developer preview (`/?v2026=1`): `v2026Enabled = true`, normal screens remain visually unchanged.
  - Hidden style guide (`/?v2026=1&styleguide=1`): `v2026Enabled = true`, `styleGuideRequested = true`, opens `Sangeet2026StyleGuideScreen`.

---

## 4. Build, Test & Browser Verification

- **Production Web Build:** `.\gradlew.bat :web:jsBrowserDistribution --no-daemon` → `BUILD SUCCESSFUL` (`exit 0`).
- **Dev Web Build:** `.\gradlew.bat :web:jsBrowserDevelopmentWebpack --no-daemon` → `BUILD SUCCESSFUL`.
- **Desktop & Web Unit Tests:** `.\gradlew.bat :desktop:test :web:jsTest --no-daemon` → `NO-SOURCE` (0 test files in `:desktop` and `:web`, `exit 0` from A1).
- **Android Unit Tests:** `:app:testUniversalDebugUnitTest` → **BLOCKED** locally (missing `ANDROID_HOME` / `local.properties`).
- **Browser Verification (`http://127.0.0.1:3000`):**
  - Gate OFF (`/`): Existing dark Winter Home renders unchanged; no style guide or `v2026` toggle.
  - Gate ON (`/?v2026=1&styleguide=1`): Hidden style guide renders all 5 sections, loads `/fonts/Quicksand-Variable.ttf` and `/fonts/NotoSansDevanagari-Variable.ttf` (`HTTP 200`), and renders both Latin (`Sangeet Pastel Audio • 0123456789 (!?&)`) and Devanagari (`हिन्दी संगीत — शाम सुहानी, राग यमन`) cleanly with zero tofu boxes and zero console/network errors.

---

## 5. Known Limitations

1. Compose Multiplatform Skiko selects one typeface per `(weight, style)` within a single `FontFamily`; therefore `SangeetTypographyTokens` exposes `devanagariFamily` separately for Hindi/Devanagari text rather than relying on implicit intra-family fallback.
2. `:app` and `:desktop` UIs are separate modules and were not modified in A2.
