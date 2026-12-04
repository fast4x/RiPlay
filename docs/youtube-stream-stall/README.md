# Online songs stalling at ~40-60 s (#552 / #553): findings, fix, validation

## Cause
YouTube's stream protection flags some embedded-player sessions (UMP part 58 `STREAM_PROTECTION_STATUS` goes 2 -> 3 at ~30 s). Media stops at ~60 s of track time and the IFrame reports error 5 around 41-47 s. The app amplified it: the page's RESCUE rewound to 0, `onError` paused/skipped, and nothing was shown to the user.

On an Android emulator (WebView 124) the forced Windows/Chrome 134 user agent that the player WebView sent was flagged in 4/10 fresh sessions; the stock WebView UA in 0/10.

## What changed
- Page JS: stall recovery resumes from the reached position (never from 0), bounded attempts, diagnostics.
- Android: bounded `onError`/retry policy, screen-off handling.
- Android: the native WebView UA is now the default (`youtubeNativeUserAgent`); the Windows UA remains as a setting-level rollback and as a per-video fallback on embed errors 101/150/153 (`NativeUaFallbackPolicy`).
- Desktop (KCEF): same stall recovery.
- When recovery is exhausted the player shows "YouTube stopped playback for this session" with **Retry** instead of a permanent spinner.

## Validation (emulator, Android 15, WebView 124, fresh profile per session, anonymous)
| Check | Result |
|---|---|
| A/B real APKs, N=10/arm | forced Windows UA 4/10 gated, native UA 0/10 |
| Gate rate on the final build, N=20 | 0/20 |
| 4-min track | plays to the end |
| Seek to 2:00 at t=10 s / t=40 s | resumes in ~1 s, no restart from 0 |
| Forced-gated session | no restart from 0; banner + Retry; Retry resumes from the reached position |
| 3-track playlist, ~8.5 min | auto-advance x2, standby deck pre-buffers |
| Screen off 2 min | keeps playing |
| Tests / builds | unit tests, foss + full assemble, desktop compile green |

Not verified: real device, logged-in account, a real embed-disabled/age-gated video (fallback exercised via injected error 150), IFrame error 152 (not mapped by the bridge). Retry can be gated again in a truly flagged session (a fresh WebView shares the cookie jar).

## Reproducing
- [testing-methodology.md](testing-methodology.md): environment, scripts, per-check procedure and pass criteria, harness gotchas.
- [android-emulator-repro.md](android-emulator-repro.md): the original reproduction and the first UA A/B (arms A/B/C).
- [emulator/](emulator/): Dockerfile, entrypoint and the session/probe scripts.
