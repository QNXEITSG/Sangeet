# Roadmap 2.5 — Module U0: Design Intake, Tokens & Parity Spec

**Date:** 2026-12-16  
**Scope:** Module U0 only (measurement table, Winter tokens, font candidates, Design Gallery skeleton, parity-QA plan). No feature code.  
**Note on Reference Image:** No reference screenshot file was attached in the prompt; baseline proportions below are derived from Section 1 of Roadmap 2.5 at a `390×844` logical viewport and marked for 50%-opacity visual parity overlay once the reference image is supplied.

---

## 1. Measurement Table (`390×844` Logical Viewport)

| Element / Token | Value (`dp` / `sp`) | Notes |
| :--- | :--- | :--- |
| **Screen horizontal padding** | `20.dp` | Consistent left/right gutter on Home & NowPlaying |
| **Spacing scale** | `4, 8, 12, 16, 20, 24, 32.dp` | `xxs` through `xxl` |
| **Card corner radii** | `24.dp` (hero), `20.dp` (recent), `28.dp` (mini-player / sheets) | Matches 20–28 dp reference spec |
| **Profile avatar** | `42.dp` circle | Top-left header; `48.dp` touch target |
| **Notification bell + search icon** | `24.dp` icon inside `48.dp` touch target | Unread dot: `8.dp` `#FF3B30` top-right |
| **Mixes hero card (focused)** | `220.dp × 280.dp` | Next card peeks at `0.9x` scale |
| **Category chip** | Height `36.dp`, horizontal pad `16.dp`, pill radius `999.dp` | Min touch height `48.dp` via hit-slop |
| **Recently played card** | `140.dp × 168.dp` | Circular play button `36.dp` bottom-right |
| **Docked MiniPlayer** | Height `68.dp`, margin `12.dp`, radius `28.dp` | Above floating bottom nav (`64.dp`) |
| **Expanded album art (State A)** | `310.dp × 310.dp`, radius `24.dp` | Scales to `180–220.dp` in Split (State B) |
| **Primary CrystalButton (Play/Pause)** | `68.dp` circle | Surrounding transport buttons: `48.dp` |
| **Typography — Display script** | `28.sp` (Welcome Back), `24.sp` (Mix/Track title) | Line height `34.sp` / `30.sp` |
| **Typography — Section / Small caps** | `12.sp`, letter-spacing `1.4.sp`, SemiBold | Categories, Recently Played, PLAYING |
| **Typography — Body / Labels** | `14.sp` Regular/Medium, `12.sp` Caption | Geometric sans + Devanagari fallback |

---

## 2. Color Palette & Winter Variant (`WinterTokens.kt`)

| Role | Hex / Alpha | Notes |
| :--- | :--- | :--- |
| **Background Gradient** | `#0A1418` → `#101E24` → `#0B1216` | Dark charcoal-teal base |
| **Glass Surface Fill** | `#FFFFFF @ 10%` (range `8%–14%`) | Frosted container base |
| **Glass Border Gradient** | `#FFFFFF @ 40%` (top-left) → `#FFFFFF @ 5%` (bottom-right) | `1.dp` edge-light |
| **Winter Ice Highlight** | `#FFFFFF` → `#DDF8FF` | Replaces reference fire glow behind Play/Pause |
| **Winter Soft Cyan Glow** | `#7CE8FF @ 30%` | Outer glow on `GlassSurface` & `CrystalButton` |
| **Frost Texture Tint** | `#E6FAFF @ 8%` | Radially masked denser at edges |
| **Reference Amber Accent** | `#FFB300` → `#FF6F00` | Selected category chip & default waveform; overridden by album-art palette (R2 M7) |
| **Text Primary / Secondary** | `#F8FAFC` / `#A8B8C0` | Checked against WCAG AA (`4.5:1`) |
| **Unread Notification Dot** | `#FF3B30` | Bell indicator |

---

## 3. Open-Licence Font Candidates (Pick Required)

All candidates are SIL Open Font License (OFL) and can be bundled locally in `res/font/` for offline safety:

### Script / Handwritten Display (Greeting, Mix Titles, Track Title)
1. **Caveat** (`Caveat-SemiBold.ttf`, `Caveat-Bold.ttf`) — expressive, legible handwritten brush script; clean at `20–32 sp`.
2. **Pacifico** (`Pacifico-Regular.ttf`) — smoother, rounder retro brush script; slightly heavier stroke weight.

### Geometric Sans (Labels, Categories, Body)
1. **Plus Jakarta Sans** (`PlusJakartaSans-Regular/Medium/SemiBold/Bold.ttf`) — crisp geometric proportions with warm readability.
2. **Outfit** (`Outfit-Regular/Medium/SemiBold/Bold.ttf`) — clean geometric sans that pairs well with script headers.

### Devanagari Fallback (Hindi Lyrics & Track Titles)
- **Noto Sans Devanagari** (`NotoSansDevanagari-Regular/Bold.ttf`, OFL) — bundled alongside the chosen Latin sans.

---

## 4. Screenshot-Parity Check Plan

1. Render `Home` and `NowPlaying` previews/screenshots at **`390×844`** and **`360×800`** (plus Windows Desktop `1280×800`).
2. Overlay each capture over the reference mockup at **50% opacity**.
3. Flag any spacing, radius, or typography deviation `> 4.dp` before Module U7 sign-off.
