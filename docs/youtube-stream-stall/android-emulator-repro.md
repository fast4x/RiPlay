# Android emulator repro: the ~40 s stall reproduces on a real Android WebView

Date: 2026-12-03. Status: **root cause now confirmed on Android (was desktop-only).** A native-style UA avoided the gate in 6/6 sessions.

## TL;DR
- Ran the real RiPlay `foss` debug APK (v0.8.9-rc.2, unmodified) on an Android 14 x86_64 emulator (KVM, Docker) and attached Chrome DevTools to the player WebView.
- **Reproduced:** song freezes at ~0:42, spinner forever, then the page's RESCUE restarts it from 0 (#552). Identical to the desktop lab.
- **Mechanism seen on the wire (UMP part 58 STREAM_PROTECTION_STATUS):** status 2 (pending) from the first response, media flows, then at ~29-32 s wall time status **3 (required, max_retries 10)** and every reply shrinks to 127-129 B with no media. RESCUE fires ~47-48 s after load.
- **UA A/B (fresh app profile each time, same video, 55 s):**

| Arm | User-Agent on the wire | Gated (status 3) |
|---|---|---|
| A | app default: forced `Windows NT 10.0 ... Chrome/134` (`WebViewYouTubePlayer.kt:163-164`) | **4 / 6** |
| B | stock WebView UA (`Linux; Android 14; ...; wv ... Version/4.0 Chrome/113 Mobile`) | **0 / 6** |
| C | Chrome-Mobile UA (no `wv`/`Version/4.0`) | 2 / 6 |

  Two further 125 s runs on arm B played to 1:39+ with no status 3, no RESCUE.
- Fisher exact A vs B: p ~ 0.06 (one-sided 0.03). Alone this is suggestive; together with the desktop lab (Android-style UA 0/60 gated vs 45-60 % for Windows/Linux UAs) it is consistent evidence that **the forced Windows UA is the trigger the app controls.**
- So: patch `04-android-ua-optin.patch` (native UA) is the best-supported fix. Consider making it the **default** rather than an opt-in, after an on-device check.

## Caveats (read before acting)
- Emulator WebView is **Chrome 113** (system image default). Real phones run 130+. UA string was the variable tested, not engine version.
- Arm B/C used a DevTools `Network.setUserAgentOverride`, not the patched APK. It changes the on-wire header (confirmed in logs) but not `navigator.userAgent` consistency checks inside the iframe beyond what the override covers. Patch 04 itself is untested on-device.
- N = 6 per arm, one video (`fRyhqobl0sk`), one IP (this machine), anonymous sessions, no Google login, no Play Services account.
- Anonymous only. A logged-in user (cookie set) may be treated differently.
- Emulator reports `sdk_gphone64_x86_64` which YouTube may treat differently from a retail device.

## What the logs show (arm A, session A1)
```
 ~4   s  first videoplayback: ~0.5 MB UMP, SPS status=2
 ~5-30 s  media replies 50-500 KB each, SPS status=2
 29.5 s  first reply of 129 B, no MEDIA parts, SPS status=3 max_retries=10  (repeats every ~2-3 s, 10x)
 48.1 s  [RESCUE] state=-1 stuck=47s -> re-issue   (page reloads the song from 0)
 ~54  s  restarted track: normal media again, SPS status=2 -> same cycle
```
Per-session logs are not included in the repo (gated sessions: A1 A2 A3 A6 C1 C3; clean: A4 A5 B1-B6 C2 C4-C6; BL1/BL2 = long clean runs).

Notes on the Android side:
- App logs **no** `onError` for this case on Android; the first visible symptom in logcat is `state=-1` then `[RESCUE] ... re-issue`. Earlier "A onError" lines in logcat belong to a Google app process (pid 1874), not RiPlay.
- Deep link works for reproducing without UI taps: `adb shell am start -a android.intent.action.VIEW -d "https://music.youtube.com/watch?v=fRyhqobl0sk" it.fast4x.riplay.debug`.
- The WebView DevTools socket is available in this debug build (`webview_devtools_remote_<pid>`), so `adb forward` + CDP works.

## How to rerun
Files: [`emulator/`](emulator/) (`Dockerfile.emulator`, `emulator-entrypoint.sh`, `cdp.py`, `sess.sh`, `ab.sh`, ...). See also [testing-methodology.md](testing-methodology.md) (use API 35, not 34). Needs `/dev/kvm` and you in the `kvm` group.
```bash
docker build -f docs/youtube-stream-stall/emulator/Dockerfile.emulator -t riplay-emu:34 docs/youtube-stream-stall/emulator   # ~3 min, ~3 GB
./gradlew :androidApp:assembleFossDebug                            # APK -> androidApp/build/outputs/apk/foss/debug/
docker run -d --name emu --device /dev/kvm --shm-size 2g riplay-emu:34
docker cp androidApp/build/outputs/apk/foss/debug/*.apk emu:/tmp/riplay.apk
docker exec emu bash -c 'adb wait-for-device; until [ "$(adb shell getprop sys.boot_completed|tr -d "\r")" = 1 ]; do sleep 3; done; adb install -r -g /tmp/riplay.apk'
docker exec -u 0 emu bash -c 'apt-get update -qq && apt-get install -y -qq python3-pip && pip3 install websocket-client'
docker cp docs/youtube-stream-stall/emulator/. emu:/tmp/ && docker exec emu bash -c 'chmod +x /tmp/*.sh; /tmp/sess.sh run1 60'   # one fresh-profile session -> /tmp/out_run1.txt
```
`ab.sh` runs the 3-arm A/B (about 20 min). Classify with: gated = any line with `status=3`.
Screenshots: `adb exec-out screencap -p > shot.png`. Stop: `docker rm -f emu`.

## Next steps
Superseded: see [README.md](README.md) for what was changed and validated afterwards.
