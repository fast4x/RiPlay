#!/usr/bin/env bash
# sessv.sh LABEL SECONDS UA : like sess.sh but screenshots at the end and leaves the app running
L=$1; DUR=$2; UA=$3; P=it.fast4x.riplay.debug
adb shell am force-stop $P; adb shell pm clear $P >/dev/null
adb shell pm grant $P android.permission.POST_NOTIFICATIONS 2>/dev/null
adb shell monkey -p $P -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
sleep 8; adb shell input tap 540 2232; sleep 7
python3 /tmp/cdp.py $DUR "$UA" > /tmp/out_$L.txt 2>&1 &
sleep 3
adb shell am start -a android.intent.action.VIEW -d "https://music.youtube.com/watch?v=fRyhqobl0sk" $P >/dev/null 2>&1
wait
adb exec-out screencap -p > /tmp/$L.png
