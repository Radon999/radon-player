#!/bin/bash
# (30 Dec 2026) On the Android system the checks start: Size of everything changed while a song plays, and whether the
# visualizers still hear the music after it; and pictures of Neon frame on a screen with round corners and of Your queues.
# Out: $RUNNER_TEMP/phone-size/*.jpg and $RUNNER_TEMP/result-phone-size.txt. Nothing is published from here.
set +e
PKG=org.omarchy.music; APK="$1"; T="$RUNNER_TEMP"; g="$T/phone-size"; mkdir -p "$g"
exec > >(tee "$T/result-phone-size.txt") 2>&1
say() { echo "PHONE SIZE: $*"; }
for n in 1 2; do
  ffmpeg -nostdin -loglevel error -y -f lavfi -i "anoisesrc=c=pink:d=900:a=0.9:r=44100" -f lavfi -i "color=c=0x$([ $n = 1 ] && echo B02040 || echo 505050):s=600x600" -map 0:a -map 1:v -frames:v 1 \
    -c:a flac -c:v mjpeg -disposition:v attached_pic -metadata title="Test sound $n" -metadata artist="Nobody" -metadata album="Radon test $n" "$T/t$n.flac"; done
adb install -g "$APK" 2>&1 | tail -1
adb shell appops set $PKG MANAGE_EXTERNAL_STORAGE allow; adb shell appops set $PKG REQUEST_INSTALL_PACKAGES allow; adb shell appops set $PKG USE_FULL_SCREEN_INTENT allow
adb shell cmd deviceidle whitelist +$PKG >/dev/null 2>&1; adb shell svc power stayon true; adb shell media volume --stream 3 --set 12 >/dev/null 2>&1
adb shell cmd overlay enable com.android.internal.systemui.navbar.gestural >/dev/null 2>&1
say "round corners on offer: $(adb shell cmd overlay list | tr -d '\r' | grep -i "emulation" | tr '\n' ';' | cut -c1-900)"
for o in com.android.internal.emulation.pixel_6 com.android.internal.emulation.pixel_6_pro com.android.internal.emulation.pixel_7_pro; do
  adb shell cmd overlay enable-exclusive --category $o >/dev/null 2>&1; r=$(adb shell dumpsys display | tr -d '\r' | grep -o "RoundedCorner{[^}]*}" | head -1); case "$r" in *"radius=0"*|"") ;; *) break;; esac; done
say "the screen's corner: $r"
adb shell mkdir -p /sdcard/Music/Radon; for n in 1 2; do adb push "$T/t$n.flac" /sdcard/Music/Radon/ >/dev/null 2>&1; done
adb shell content call --uri content://media --method scan_volume --arg external_primary >/dev/null 2>&1
adb logcat -c; adb shell am start -n $PKG/org.omarchy.music.MainActivity >/dev/null 2>&1; sleep 30
F1=/sdcard/Download/radon-shown.txt; F2=/sdcard/Android/data/$PKG/files/radon-shown.txt
ask() { adb shell rm -f $F1 $F2 >/dev/null 2>&1; adb shell "am broadcast -a org.omarchy.music.GALLERY -p $PKG --es do '$1'" >/dev/null 2>&1
  for i in $(seq 1 50); do r=$(adb shell "cat $F1 2>/dev/null || cat $F2 2>/dev/null" | tr -d '\r'); [ -n "$r" ] && { printf '%s' "$r"; return 0; }; sleep 0.3; done; return 1; }
snap() { adb exec-out screencap -p > "$T/g.png" 2>/dev/null; [ -s "$T/g.png" ] && convert "$T/g.png" -quality 88 "$g/$1.jpg"; }
play() { for i in 1 2 3 4 5 6 7 8; do r=$(ask "play $1"); case "$r" in playing*) return 0;; esac; sleep 4; done; say "could not play $1: $r"; }
bad=0; looks() { # what the visualizers hear, looked at five times over about six seconds
  ok=0; for i in 1 2 3 4 5; do h=$(ask hub); [ "$(printf '%s' "$h" | cut -f1 | awk '{print ($3 >= 0.05) ? 1 : 0}')" = 1 ] && ok=$((ok + 1)); sleep 1; done
  [ $ok -ge 3 ] && v=HEARS || { v=SILENT; bad=$((bad + 1)); }; say "$1: $v ($ok of 5) $h"; }
play "Radon test 1"; sleep 3; play "Radon test 2"; sleep 3
ask "vis blocks" >/dev/null; sleep 3; looks "at the start"; snap 1-start
n=2
for s in 125 90 110; do
  ask settings >/dev/null; sleep 2; ask "size $s" >/dev/null; sleep 5; ask player >/dev/null; sleep 3; looks "after Size of everything $s"; snap "$n-size-$s"; n=$((n + 1))
done
# from Now playing itself (as a preset with another size does), and three in a row
ask "size 80" >/dev/null; sleep 5; ask player >/dev/null; sleep 3; looks "changed on Now playing"
for s in 100 120 100; do ask "size $s" >/dev/null; sleep 1; done; sleep 4; ask player >/dev/null; sleep 3; looks "three in a row"
adb shell input keyevent KEYCODE_HOME; sleep 4; adb shell am start -n $PKG/org.omarchy.music.MainActivity >/dev/null 2>&1; sleep 4; looks "out of the app and back"
ask "theme rounded" >/dev/null; ask "fx frame;notes" >/dev/null; ask player >/dev/null; sleep 3; snap 7-frame; ask queue >/dev/null; sleep 3; snap 8-queue
say "SUMMARY: $bad of 7 looks silent"
adb logcat -d | grep -iE "visualizer|AudioEffect|EffectModule|AudioFlinger.*effect|AndroidRuntime" | tail -60 | cut -c1-220
