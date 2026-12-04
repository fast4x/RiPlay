# Testing methodology: online-song stall (#552 / #553)

How the validation of the stall fix was run, so it can be repeated from a clean checkout. Summary and results: [README.md](README.md); original repro: [android-emulator-repro.md](android-emulator-repro.md). Scripts and the emulator image definition are in [`emulator/`](emulator/).

## 1. Environment
- Host needs `/dev/kvm` (user in `kvm` group) and Docker. Build/test: `./gradlew <tasks>` from the repo root (JDK 21 + Android SDK).
- **Emulator image: use API 35** (`google_apis;x86_64`, WebView 124, stable):
  ```bash
  docker build -f docs/youtube-stream-stall/emulator/Dockerfile.emulator --build-arg API=35 \
    -t riplay-emu:35 docs/youtube-stream-stall/emulator      # ~3 min, ~3 GB
  docker run -d --name emu35 --device /dev/kvm --shm-size 2g -e EMU_ARGS="-partition-size 8192 -wipe-data" riplay-emu:35
  ```
  - API 34 works but ships **WebView 113** (confound: real phones run 130+).
  - **API 37 is unusable** with `-gpu swiftshader_indirect`: SurfaceFlinger aborts (`!rcEnc->featureInfo()->hasReadColorBufferDma`), system_server restarts in a loop, `pm`/`cmd package` fail with "Can't find service" and every session silently fails. Symptom to recognise: `adb shell pidof system_server` changes pid every minute.
  - A second emulator can run in parallel (`--name emu35b`) to double throughput (16 cores handled two fine).
- Prepare a container once:
  ```bash
  docker exec emu35 bash -c 'adb wait-for-device; until [ "$(adb shell getprop sys.boot_completed|tr -d "\r")" = 1 ]; do sleep 3; done; sleep 45'
  docker exec -u 0 emu35 bash -c 'apt-get update -qq && apt-get install -y -qq python3-pip && pip3 install websocket-client'
  docker cp docs/youtube-stream-stall/emulator/. emu35:/tmp/ && docker exec emu35 chmod +x /tmp/*.sh
  docker cp RiPlay/androidApp/build/outputs/apk/foss/debug/RiPlay-foss-debug-*.apk emu35:/tmp/build.apk
  ```
- Build the APK: `./gradlew :androidApp:assembleFossDebug`.
- **Install gotcha:** debug builds are signed differently per build, so `adb install -r` fails with `INSTALL_FAILED_UPDATE_INCOMPATIBLE`. Always `adb uninstall it.fast4x.riplay.debug` first. A run against a stale APK looks like a pass; check the `AYP-UA ... mode=` line in logcat.

## 2. Scripts (`emulator/`, run inside the emulator container)
| Script | Purpose |
|---|---|
| `sess.sh LABEL SEC [UA]` | One fresh-profile session (pm clear, launch, dismiss dialog at 540,2232, attach `cdp.py`, deep-link video `fRyhqobl0sk`), then force-stop. Output `/tmp/out_LABEL.txt`. Optional `UA` = CDP user-agent override. |
| `sessv.sh LABEL SEC [UA]` | Same, but screenshots at the end (`/tmp/LABEL.png`) and **leaves the app running** (for UI checks, e.g. tap Retry). |
| `cdp.py SEC [UA]` | Attaches to the WebView over DevTools; logs console, network and parses UMP part 58 (`SPS(status=N)`). **Gated = any line with `status=3`.** |
| `probe.py SEC [UA] [t:js ...]` | 1 Hz probe of the active deck (`decks[activeDeckIndex]`: time, state, video id, duration) plus console lines (RESCUE, RECOVER, seekTo, loadVideo). Runs JS at given times, e.g. `probe.py 62 "" 40:"seekTo(120)"`. |
| `fresh.sh VIDEO_ID` | Fresh profile, launch, deep-link a given video; leaves the app running for `probe.py`/`inj.py`. |
| `inj.py CODE` | Calls `YouTubePlayerBridge.sendError("CODE")` in the page, i.e. simulates an IFrame error (`150` = embed-blocked) through the real service path. |
| `ab.sh` | Original 3-arm UA A/B with CDP overrides (A/B/C arms). |
| `ab2.sh N` | Real-APK A/B: `/tmp/off.apk` (Windows UA) vs `/tmp/on.apk` (native UA), N sessions each, **no CDP override**. Results in `/tmp/ab2/`, `ALLDONE` in `/tmp/ab2/progress`. |
| `gate.sh N` | N sessions of `/tmp/p2a.apk` (the build under test, default settings); results in `/tmp/gate/`. |

Per-session timing: ~15 s setup + duration. A 55 s session is ~75 s wall; N=20 is ~25 min. Run long jobs with `docker exec -d` and poll the `progress` file.

## 3. Phase 1: does the native UA avoid the gate?
Build two real APKs from a scratch copy: setting off (`youtubeNativeUserAgent=false`, Windows UA) and on. Then:
```bash
docker cp off.apk emu35:/tmp/off.apk; docker cp on.apk emu35:/tmp/on.apk
docker exec -d emu35 bash -c '/tmp/ab2.sh 10 > /tmp/ab2.log 2>&1'
docker exec emu35 bash -c 'cd /tmp/ab2; for a in off on; do g=0; for f in out_${a}*.txt; do grep -q status=3 $f && g=$((g+1)); done; echo $a gated=$g; done'
```
Validity check before trusting counts: each `out_*.txt` must contain `videoplayback` lines (`grep -c videoplayback`). A file with only a Python traceback (`pidof` failed) means the app never started; those runs prove nothing. Result: 4/10 vs 0/10 (p ~ 0.043).

## 4. Phase 3 matrix: procedure and pass criteria
Common setup: fresh profile per session, anonymous, video `fRyhqobl0sk` (4:01) unless noted, build under test installed after an uninstall.

| Row | How | Pass criterion |
|---|---|---|
| Gate rate | `gate.sh 20` | <= 5 % sessions with `status=3` (got 0/20); all sessions valid |
| Full song | `fresh.sh fRyhqobl0sk; probe.py 262` | position runs 0 -> duration, ends in state 0, 0 RESCUE |
| Seek | `probe.py 62 "" 10:"seekTo(120)"` and `40:"seekTo(120)"` | playing again <= 3 s after the seek, no drop back to 0 |
| Gated session | `sessv.sh X 110 "<Windows UA>"` (attach first!), repeat until `status=3` appears (about 40 % of runs) | no restart from 0; a bounded in-page recovery (`[REC] RECOVER ... att=0/2`) resumes near the stall position; then a visible banner (`STREAM-BLOCKED visible error`) instead of a spinner; tap Retry (880,1865) -> resumes from the reached position |
| Preload / auto-advance | `fresh.sh` (any), collapse the player (tap 93,166), open a home playlist, tap its play button (458,1114 on the playlist page), `probe.py 520` | video id advances through >= 3 tracks, log shows `preloadVideo pre-buffering standby deck`, <= 1 s of non-playing samples per swap, 0 RESCUE |
| Background | `(sleep 20; adb shell input keyevent 223; sleep 125; adb shell input keyevent 224) & probe.py 165` | position advances continuously while the screen is off |
| Restricted video | deep-link candidate IDs, grep logcat for `UA-FALLBACK\|permanent error`; plus `inj.py 150` twice | 1st error: `UA-FALLBACK ... switch=true`, WebView recreated with `FORCED_DESKTOP`; 2nd: `desktop-ua-already-active`, track marked unplayable, next track |
| Regression | `./gradlew :androidApp:testFossDebugUnitTest :androidApp:assembleDebug :composeApp:compileKotlinJvm` | green. `SpotifyTrackMatcherTest` needs network and is flaky: rerun before investigating |
| Real device | not run | one physical phone, logged-in account, 3 songs played fully |

## 5. Harness gotchas (each cost a wasted run)
- **Attach before navigating.** The CDP user-agent override only applies to the page if `cdp.py` attaches *before* the deep link; starting it after the page loaded leaves the native UA (0/8 gated in a run that should have been ~40 %). `sess.sh`/`sessv.sh` do this in the right order; `fresh.sh` + a later `cdp.py` does not.
- `Network.setUserAgentOverride` ends when the DevTools socket closes, so a later Retry/recreate uses the app's real UA (native), which is the intended behaviour but means "retry under the same gated conditions" is not reproducible this way.
- **Deep links.** `https://music.youtube.com/watch?v=ID` works; `/search?q=` did not resolve; an invalid ID did not produce an error either, so it is not a usable negative test.
- `probe.py` uses port 9223 and `cdp.py` 9222, so both can attach at once.
- Keep a clean line between "no `status=3`" (not gated) and "no data" (session never ran). Always report `valid/N` next to `gated/N`.
- DevTools console parsing is truncated at 170 chars; read the raw `out_*.txt` for detail.

## 6. Interpreting results and limits
- Gated sessions end at the ~60 s media cap with IFrame error 5; the page's `[REC] EXHAUSTED` then forwards to the service (`STREAM-RECOVERY stall-suspected recover=false`).
- N is small (10-20 per arm), one video, one IP, anonymous, emulator `sdk_gphone64_x86_64`. Treat p-values as indicative, not conclusive.
- Not covered: real device, logged-in sessions, a real embed-disabled/age-gated video, IFrame error 152 (unmapped by the bridge), desktop KCEF behaviour on the changed UA.
