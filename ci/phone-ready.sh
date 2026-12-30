#!/bin/bash
# (The owner's: "if you pause the song for too long, you then will hit the headphone buttons… and the music doesn't play") On an Android
# emulator: Always show the player notification, off and on. Paused past the time it lets go (made 15 seconds here), swiped away, and
# closed by Android: is the notification there, and does a headphone's Play play? Saved as phone-size.sh's result is.
APK=$1; PKG=org.omarchy.music
T=$(mktemp -d); g="$RUNNER_TEMP/phone-size"; mkdir -p "$g"; O="$RUNNER_TEMP/result-phone-size.txt"; : > "$O"
say() { echo "PHONE READY: $*" | tee -a "$O"; }
for i in 1 2; do ffmpeg -nostdin -loglevel error -y -f lavfi -i "sine=frequency=$((200 + i * 60)):duration=1500" -c:a flac -metadata title="Ready song $i" -metadata artist="Nobody" -metadata album="Ready" "$T/r$i.flac"; done
adb root >/dev/null 2>&1; sleep 3; adb wait-for-device
adb install -r -g "$APK" | tail -1 | tee -a "$O"
adb shell appops set $PKG MANAGE_EXTERNAL_STORAGE allow; adb shell mkdir -p /sdcard/Music/Radon
for i in 1 2; do adb push "$T/r$i.flac" /sdcard/Music/Radon/ >/dev/null 2>&1; done
adb shell content call --uri content://media --method scan_volume --arg external_primary >/dev/null 2>&1
F1=/sdcard/Download/radon-shown.txt; F2=/sdcard/Android/data/$PKG/files/radon-shown.txt
ask() { adb shell rm -f $F1 $F2 >/dev/null 2>&1; adb shell "am broadcast -a org.omarchy.music.GALLERY -p $PKG --es do '$1'" >/dev/null 2>&1
  for i in $(seq 1 ${2:-60}); do r=$(adb shell "cat $F1 2>/dev/null || cat $F2 2>/dev/null" | tr -d '\r'); [ -n "$r" ] && { printf '%s' "$r"; return 0; }; sleep 0.5; done; return 1; }
app() { adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard; adb shell am start -n $PKG/org.omarchy.music.MainActivity >/dev/null 2>&1; sleep ${1:-12}; }
music() { adb shell dumpsys media_session | grep -A25 "package=$PKG" | grep -oE "state=[A-Z]+\([0-9]\)|state=PlaybackState \{state=[0-9]+" | head -1; }
fg() { adb shell dumpsys activity services $PKG/org.omarchy.music.MusicService | grep -oE "isForeground=[a-z]+" | head -1; }
note() { adb shell dumpsys notification --noredact | grep -A12 "NotificationRecord.*pkg=$PKG" | grep -c "MediaStyle\|category=transport"; }
now() { say "$1: the music $(music | grep -qE "PLAYING|state=3" && echo PLAYS || echo "doesn't play ($(music))"), foreground: $(fg | sed 's/.*=//'), player notifications: $(note), the app: $(adb shell pidof $PKG >/dev/null && echo running || echo closed)"; }
key() { adb shell cmd media_session dispatch $1; }
adb logcat -c; app 30
for i in 1 2 3 4 5 6; do r=$(ask "play Ready" 20); case "$r" in playing*) break;; esac; sleep 5; done; say "$r"
round() {   # on or off
  say "--- the switch $1"; ask "ready $1 15" >/dev/null || say "the app didn't answer"
  key play; sleep 4; now "playing"; adb shell input keyevent KEYCODE_HOME; key pause; sleep 2; adb shell input keyevent KEYCODE_SLEEP; sleep 35
  now "paused past its time, the screen off"; key play; sleep 6; now "…then Play on the headphones"; key pause; sleep 3
  t=$(adb shell am stack list 2>/dev/null | grep "$PKG" | grep -oE "taskId=[0-9]+" | head -1 | cut -d= -f2); adb shell am stack remove $t >/dev/null 2>&1; sleep 5
  now "swiped away while paused"; key play; sleep 8; now "…then Play on the headphones"; key pause; sleep 3
}
round off; app; round on; app 15
closed() {   # what it's after, and how long after Android closed it the button is pressed
  key play; sleep 5; key pause; sleep 3; adb shell input keyevent KEYCODE_HOME; sleep 2
  P=$(adb shell pidof $PKG | tr -d '\r'); adb shell kill -9 $P; sleep $2; say "closed by the system, $1, $2 seconds ago (it was $P, now: $(adb shell pidof $PKG | tr -d '\r'))"
  key play; sleep 25; now "…then Play on the headphones"; }
closed "the switch turned on in this very run" 20
adb shell am force-stop $PKG; sleep 2; app 25; closed "the app opened since the switch was turned on" 1
closed "again" 20
adb shell input keyevent KEYCODE_WAKEUP; adb shell cmd statusbar expand-notifications; sleep 3; adb exec-out screencap -p > "$T/g.png"; convert "$T/g.png" -quality 88 "$g/ready.jpg"; adb shell cmd statusbar collapse
ask "ready off 600" >/dev/null
adb logcat -d | grep -E "AndroidRuntime|not allowed|ForegroundServiceStart" | tail -20 | cut -c1-240 | tee -a "$O"; true
