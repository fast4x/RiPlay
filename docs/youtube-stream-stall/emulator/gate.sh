#!/usr/bin/env bash
N=${1:-20}; mkdir -p /tmp/gate; rm -f /tmp/gate/*
P=it.fast4x.riplay.debug
adb install -g -r /tmp/p2a.apk >/dev/null 2>&1
for i in $(seq 1 $N); do /tmp/sess.sh g$i 55 "" >/dev/null 2>&1; cp /tmp/out_g$i.txt /tmp/gate/; echo "run $i" >> /tmp/gate/progress; done
echo ALLDONE >> /tmp/gate/progress
