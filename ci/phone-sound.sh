#!/bin/bash
# (9.2.5) On an Android emulator: does the player's sound output say where it plays (SoundPlace reads it from the player by name, so an
# update of the player could take it away), playing, paused and at the next song? Saved as phone-size.sh's result is.
APK=$1; PKG=org.omarchy.music
T=$(mktemp -d); g="$RUNNER_TEMP/phone-size"; mkdir -p "$g"; O="$RUNNER_TEMP/result-phone-size.txt"; : > "$O"
say() { echo "PHONE SOUND: $*" | tee -a "$O"; }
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
sleep 6; say "playing: $(ask place)"; now "playing"
key pause; sleep 3; say "paused: $(ask place)"
key play; sleep 5; say "playing again: $(ask place)"
ask "play Ready" >/dev/null; sleep 6; say "another song: $(ask place)"
key pause; sleep 2; say "before listening: $(ask 'quiet off')"; say "listening: $(ask 'quiet on')"; say "after: $(ask 'quiet off')"
adb logcat -d | grep -E "AndroidRuntime|FATAL" | tail -20 | cut -c1-240 | tee -a "$O"; true
