#!/usr/bin/env bash
# usage: ab2.sh N   -> arms: OFF (forced Windows UA, current default) vs ON (native UA default); no CDP override
N=${1:-6}; mkdir -p /tmp/ab2; rm -f /tmp/ab2/*
P=it.fast4x.riplay.debug
for i in $(seq 1 $N); do
  for arm in off on; do
    adb uninstall $P >/dev/null 2>&1; adb install -g /tmp/$arm.apk >/dev/null 2>&1 || echo "INSTALL FAIL $arm" >> /tmp/ab2/progress
    /tmp/sess.sh ${arm}$i 55 "" >/dev/null 2>&1; cp /tmp/out_${arm}$i.txt /tmp/ab2/
  done
  echo "round $i" >> /tmp/ab2/progress
done
echo ALLDONE >> /tmp/ab2/progress
