# Roadmap 2.5 — Module U7: Accessibility Checklist

Verify on both **Android** (TalkBack + Font Scale 130%) and **Windows Desktop** before enabling `flags.newHome` / `flags.newPlayer` by default.

- [ ] **Contrast (WCAG AA):** All text over album-art cards (`MixesCarousel`, `RecentlyPlayedCarousel`) sits over a dark gradient scrim (`>= 4.5:1` for body/captions, `>= 3.0:1` for large script titles & icons).
- [ ] **CrystalButton Legibility:** Foreground play/pause/transport icon is `100%` white with `>= 3.0:1` contrast against blended glass + snowflake surface.
- [ ] **Touch Targets:** Every interactive element (`AvatarCircle`, `NotificationBell`, `CategoryChips`, `CrystalButton`, `HomeFooter` links) has `>= 48×48 dp` minimum touch target.
- [ ] **Screen Reader Labels (`contentDescription`):**
  - [ ] Avatar: `"Open profile menu"`
  - [ ] Notification bell: `"Notifications"` / `"Notifications, unread items"`
  - [ ] Primary `CrystalButton`: `"Play"` / `"Pause"`
  - [ ] Transport buttons: `"Minimize player"`, `"Previous track"`, `"Next track"`, `"Toggle shuffle"`
  - [ ] `LyricsView` lines: not auto-announced during playback; only tappable synced lines expose `"Seek to lyric line"` action.
- [ ] **Focus Order:** Header -> Mixes -> Discover -> Categories -> Recently Played -> Footer -> MiniPlayer -> Bottom Nav.
- [ ] **Dynamic Type (130%):** Home header, `CategoryChips`, `NowPlayingSheet` (3 layout states), and `DeveloperScreen` render at `1.3x` font scale without clipping or overlapping controls.
- [ ] **Reduce Motion:** `ProvideReduceMotion(true)` disables `CrystalButton` spin, `SnowLayer`, `LyricsView` scale/smooth-scroll, and `WinterMotion` transitions (`duration = 0`).
