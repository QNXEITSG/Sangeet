# Roadmap 2.5 — Module U7: Performance, Parity QA & Regression Checklist

## 1. Performance Budgets & Measurement Steps

| Metric | Budget | Measurement Steps |
| :--- | :--- | :--- |
| **Home First Paint** | `< 2.0 s` | Android Studio Profiler / `adb shell am start -W` cold launch to first `HomeScreen` frame on mid-range device. |
| **Carousel Scroll** | `60 fps` (no jank) | Enable Profile GPU Rendering / `dumpsys gfxinfo` while flinging `MixesCarousel` & `RecentlyPlayedCarousel`. |
| **Blur Layer Limit** | `<= 1` real blur per region | Inspect Compose Layout Inspector: verify `GlassSurface` uses `FAKED_AMBIENT_BLUR` on `< API 31` and never nests `Modifier.blur`. |
| **Idle / Background Animations** | `0%` animation CPU | Background app or pause playback; verify `CrystalButton` spin and `SnowLayer` coroutine ticks stop. |
| **30-min Memory Stability** | Flat heap growth | Android Profiler heap dump at `t = 0`, `t = 15m`, `t = 30m` across track changes and `NowPlayingSheet` expand/collapse. |

## 2. Screenshot Parity QA Steps

1. Capture `HomeScreen` and `NowPlayingSheet` (States A, B, C) at:
   - `390×844` (standard phone)
   - `360×800` (compact phone — verify zero overflow)
   - `1280×800` (Windows Desktop wide layout)
2. Overlay `390×844` captures over the reference mockup at **50% opacity**.
3. Verify spacing, `20–28 dp` corner radii, script/sans hierarchy, and `MiniPlayer` clearance are within `<= 4 dp` of [00-spec.md](00-spec.md).

## 3. Regression Checklist (Mandatory Before Release)

- [ ] **Google OAuth:** Sign-in, token refresh, and sign-out on Android, Windows, and Web work identically to before (no auth internals touched).
- [ ] **Guest Mode:** Full local browsing, playback, and header `"Hello, there"` + `"Sign in"` work without an account.
- [ ] **Playback & Jam:** Play, pause, seek, skip, and Jam host/guest sync work across all screens.
- [ ] **In-App Updates:** `UpdateService` check from `DeveloperScreen` and `NotificationCenterSheet` functions cleanly.
- [ ] **Search & Offline Cache:** Persistent search (header icon -> search bar on mobile, top bar on desktop) and cached offline Home/Lyrics degrade gracefully.
