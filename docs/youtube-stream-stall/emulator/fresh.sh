#!/usr/bin/env bash
# fresh.sh VIDEO_ID : fresh profile, launch, dismiss, deep-link video
P=it.fast4x.riplay.debug
adb shell am force-stop $P; adb shell pm clear $P >/dev/null; adb shell pm grant $P android.permission.POST_NOTIFICATIONS 2>/dev/null
adb shell monkey -p $P -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1; sleep 8; adb shell input tap 540 2232; sleep 6
adb shell am start -a android.intent.action.VIEW -d "https://music.youtube.com/watch?v=$1" $P >/dev/null 2>&1; sleep 4
