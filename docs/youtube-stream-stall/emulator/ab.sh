#!/usr/bin/env bash
WV='Mozilla/5.0 (Linux; Android 14; sdk_gphone64_x86_64 Build/UE1A.230829.050; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/113.0.5672.136 Mobile Safari/537.36'
CM='Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/113.0.5672.136 Mobile Safari/537.36'
mkdir -p /tmp/ab; rm -f /tmp/ab/*
for i in 1 2 3 4 5 6; do
  /tmp/sess.sh A$i 55 ""   >/dev/null 2>&1; cp /tmp/out_A$i.txt /tmp/ab/
  /tmp/sess.sh B$i 55 "$WV" >/dev/null 2>&1; cp /tmp/out_B$i.txt /tmp/ab/
  /tmp/sess.sh C$i 55 "$CM" >/dev/null 2>&1; cp /tmp/out_C$i.txt /tmp/ab/
  echo "round $i done" >> /tmp/ab/progress
done
echo ALLDONE >> /tmp/ab/progress
