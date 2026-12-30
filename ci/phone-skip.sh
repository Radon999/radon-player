#!/bin/bash
# (The owner's, 30 Dec 2026: "I would like it to be completely smooth when switching songs, even if you skip really fast") On an
# Android emulator: 24 songs, each with a big cover of its own inside its file, skipped through slowly, fast and very fast.
# GalleryHook's "skips" says how long each cover took and how long the screen stood still. Saved as phone-size.sh's result is.
APK=$1; PKG=org.omarchy.music;   # (a test build: not Next)
T=$(mktemp -d); g="$RUNNER_TEMP/phone-size"; mkdir -p "$g"; O="$RUNNER_TEMP/result-phone-size.txt"; : > "$O"
say() { echo "PHONE SKIP: $*" | tee -a "$O"; }
one() { convert -size 700x700 -seed $1 plasma:fractal -modulate 100,140,$(( ($1 * 37) % 200 )) -resize 3000x3000 -attenuate 0.4 +noise Gaussian -quality 90 "$T/c$1.jpg"
  ffmpeg -nostdin -loglevel error -y -f lavfi -i "sine=frequency=$((200 + $1 * 20)):duration=120" -i "$T/c$1.jpg" -map 0:a -map 1:v -c:a flac -c:v copy -disposition:v attached_pic \
    -metadata title="Skip song $1" -metadata artist="Nobody" -metadata album="$(printf 'Skip %02d' $1)" "$T/s$1.flac"; }
( for i in $(seq 1 24); do one $i & [ $((i % 3)) = 0 ] && wait; done; wait ) & songs=$!
adb install -r -g "$APK" | tail -1 | tee -a "$O"
adb shell appops set $PKG MANAGE_EXTERNAL_STORAGE allow; adb shell appops set $PKG REQUEST_INSTALL_PACKAGES allow; adb shell appops set $PKG USE_FULL_SCREEN_INTENT allow
adb shell cmd deviceidle whitelist +$PKG >/dev/null 2>&1; adb shell svc power stayon true; adb shell settings put global window_animation_scale 0
wait $songs; say "the songs: $(ls "$T"/s*.flac | wc -l), a cover $(du -k "$T/c1.jpg" | cut -f1) KB"
adb shell mkdir -p /sdcard/Music/Radon; for i in $(seq 1 24); do adb push "$T/s$i.flac" /sdcard/Music/Radon/ >/dev/null 2>&1; done
adb shell content call --uri content://media --method scan_volume --arg external_primary >/dev/null 2>&1
adb logcat -c; adb shell am start -n $PKG/org.omarchy.music.MainActivity >/dev/null 2>&1; sleep 30
F1=/sdcard/Download/radon-shown.txt; F2=/sdcard/Android/data/$PKG/files/radon-shown.txt
ask() { adb shell rm -f $F1 $F2 >/dev/null 2>&1; adb shell "am broadcast -a org.omarchy.music.GALLERY -p $PKG --es do '$1'" >/dev/null 2>&1
  for i in $(seq 1 ${2:-60}); do r=$(adb shell "cat $F1 2>/dev/null || cat $F2 2>/dev/null" | tr -d '\r'); [ -n "$r" ] && { printf '%s' "$r"; return 0; }; sleep 0.5; done; return 1; }
for i in 1 2 3 4 5 6; do r=$(ask "play Skip 01" 20); case "$r" in playing*) break;; esac; sleep 5; done; say "$r"
case "$r" in playing*) ;; *) adb exec-out screencap -p > "$T/g.png"; convert "$T/g.png" -quality 88 "$g/skip.jpg"; adb logcat -d | grep -E "AndroidRuntime" | tail -20 | cut -c1-220 | tee -a "$O"; exit 0;; esac
ask "look simplistic" >/dev/null; ask "fx notes" >/dev/null; ask "vis ring" >/dev/null; sleep 5; say "a visualizer over the cover: $(adb shell pidof $PKG >/dev/null && echo "the app is still running" || echo "THE APP STOPPED")"; ask "vis bars" >/dev/null; ask player >/dev/null; sleep 4
for s in "15 1500" "20 400" "20 150"; do ask "play Skip 01" >/dev/null; sleep 2; say "$(ask "skips $s" 160)"; sleep 2; done
adb exec-out screencap -p > "$T/g.png"; convert "$T/g.png" -quality 88 "$g/skip.jpg"
adb logcat -d | grep -E "AndroidRuntime|OutOfMemory" | tail -20 | cut -c1-220 | tee -a "$O"; true
