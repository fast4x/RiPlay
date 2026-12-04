#!/usr/bin/env bash
# Boots the AVD headless; adb server listens on 0.0.0.0:5037 so other containers/host can attach.
set -e
adb -a start-server >/dev/null 2>&1 || true
exec emulator -avd riplay -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect \
  -memory 4096 -cores 4 -netdelay none -netspeed full -ports 5554,5555 ${EMU_ARGS:-}
