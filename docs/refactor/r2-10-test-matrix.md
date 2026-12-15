# Roadmap 2 — Module 10 Test Matrix & Hardening Checklist

Run on both **Android (`:app`)** and **Windows Desktop (`:desktop`)** before enabling all R2 feature flags by default.

## 1. Performance Budgets
- [ ] **Idle CPU:** Near `0%` when paused (no background progress or ambient animation ticks).
- [ ] **Crossfade CPU:** `< 10%` on a mid-range Android device during active dual-deck overlap.
- [ ] **Ambient Animation:** `<= 30 fps`, paused immediately on background, battery saver, or reduce motion.
- [ ] **Cache Lookup:** `< 20 ms` for `AudioCache.lookup`.
- [ ] **Memory Stability:** Flat heap/native memory over a 2-hour continuous playback session.

## 2. Functional & Edge-Case Test Matrix

| # | Scenario | Expected Behaviour | Android | Windows |
| :---: | :--- | :--- | :---: | :---: |
| 1 | **Gapless album** | Album-continuous tracks transition via `GAPLESS` (`< 50 ms` gap), crossfade skipped. | [ ] | [ ] |
| 2 | **Crossfade with short tracks** | Track `< 2 * crossfadeDuration` skips crossfade automatically. | [ ] | [ ] |
| 3 | **Seek during crossfade** | Crossfade cancels immediately, idle deck is dropped, exactly one deck remains audible. | [ ] | [ ] |
| 4 | **Device switch mid-track** | Switching Speaker <-> Wired <-> Bluetooth loads that device's saved EQ profile cleanly. | [ ] | [ ] |
| 5 | **EQ on/off & bypass** | Toggling A/B bypass is bit-transparent; auto-preamp prevents clipping on heavy boosts. | [ ] | [ ] |
| 6 | **Expired URL mid-preload** | Preload failure resets idle deck without stalling current track; boundary falls back to hard cut + retry. | [ ] | [ ] |
| 7 | **Cache full** | `AudioCache` evicts LRU entries to stay within user cap; `PinnedStore` items are never evicted. | [ ] | [ ] |
| 8 | **Airplane mode** | Cached tracks play instantly with no network; `RecommendationService` serves stale-labeled cached shelves. | [ ] | [ ] |
| 9 | **Mic permission denied** | `VoiceService` enters `ERROR` with Settings deep-link; `AISearchSheet` text search still works. | [ ] | N/A |
| 10 | **Hinglish voice phrases** | `"rok do"`, `"agla gaana"`, `"awaaz badhao"`, `"Kesariya chala do"` parse via `RULE` tier offline. | [ ] | [ ] |
| 11 | **Jam host skip during crossfade** | Listener treats host skip as manual skip (short fade); crossfade suppressed for `3 s` after sync correction. | [ ] | [ ] |
| 12 | **Low-battery / Reduce motion** | `AmbientBackground` pauses animation and renders static gradient; audio features remain unaffected. | [ ] | [ ] |
| 13 | **Crash-loop Safe Mode** | 2 consecutive startup crashes activate `FeatureFlags.SAFE_MODE` and restore baseline Roadmap 1 behavior. | [ ] | [ ] |
