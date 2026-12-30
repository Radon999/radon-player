#!/bin/bash
# (The owner's: "when you update the app… it has a bar and can do it in the background, even if another app is taking the front") On an
# Android emulator: Update pressed, another app opened, the app swiped away, the connection cut once: does the notification's bar go on, is
# there one to tap when it's done, and does that tap bring Android's question and put the new one in? Saved as phone-size.sh's result is.
APK=$1; PKG=org.omarchy.music
T=$(mktemp -d); g="$RUNNER_TEMP/phone-size"; mkdir -p "$g"; O="$RUNNER_TEMP/result-phone-size.txt"; : > "$O"
say() { echo "PHONE UPDATE: $*" | tee -a "$O"; }
adb root >/dev/null 2>&1; sleep 3; adb wait-for-device
adb install -r -g "$APK" | tail -1 | tee -a "$O"
adb shell appops set $PKG MANAGE_EXTERNAL_STORAGE allow; adb shell appops set $PKG REQUEST_INSTALL_PACKAGES allow
F1=/sdcard/Download/radon-shown.txt; F2=/sdcard/Android/data/$PKG/files/radon-shown.txt
ask() { adb shell rm -f $F1 $F2 >/dev/null 2>&1; adb shell "am broadcast -a org.omarchy.music.GALLERY -p $PKG --es do '$1'" >/dev/null 2>&1
  for i in $(seq 1 ${2:-40}); do r=$(adb shell "cat $F1 2>/dev/null || cat $F2 2>/dev/null" | tr -d '\r'); [ -n "$r" ] && { printf '%s' "$r"; return 0; }; sleep 0.5; done; return 1; }
app() { adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard; adb shell am start -n $PKG/org.omarchy.music.MainActivity >/dev/null 2>&1; sleep ${1:-12}; }
front() { adb shell dumpsys activity activities | grep -m1 -E "topResumedActivity|ResumedActivity" | grep -oE "[a-zA-Z0-9_.]+/[a-zA-Z0-9_.]+" | head -1; }
bar() { adb shell dumpsys notification --noredact | tr -d '\r' | awk -v p="pkg=$PKG" '/NotificationRecord\(/ {on = index($0, p)} on' | grep -E "android.title=|android.text=|android.progress=" | sed 's/^ *//' | tr '\n' ' '; }
now() { say "$1 | in front: $(front) | the app runs: $(adb shell pidof $PKG >/dev/null && echo yes || echo no) | notifications: $(bar)"; }
shot() { adb exec-out screencap -p > "$T/s.png"; convert "$T/s.png" -resize 50% -quality 88 "$g/$1.jpg"; }
tap() {   # what is written there
  adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; b=$(adb shell cat /sdcard/u.xml | tr '>' '\n' | grep -iE "text=\"$1" | head -1 | grep -oE 'bounds="[^"]+"' | grep -oE "[0-9]+" | tr '\n' ' ')
  [ -n "$b" ] || { say "nothing says \"$1\" on the screen"; return 1; }; set -- $b; adb shell input tap $((($1 + $3) / 2)) $((($2 + $4) / 2)); }
put() { adb shell dumpsys package $PKG | grep -m1 lastUpdateTime | tr -d '\r' | sed 's/^ *//'; }
python3 ci/slow-server.py "$APK" 8765 45 0.4 > "$T/server.txt" 2>&1 & S=$!
adb logcat -c; app 30; say "in now: $(put)"
say "$(ask "update 99.0.0 http://10.0.2.2:8765/app.apk")"; sleep 4; now "Update pressed"; shot 1-app
adb shell am start -a android.settings.SETTINGS >/dev/null 2>&1; sleep 3; now "another app in front"
adb shell cmd statusbar expand-notifications; sleep 2; shot 2-bar; adb shell cmd statusbar collapse
t=$(adb shell am stack list 2>/dev/null | grep "$PKG" | grep -oE "taskId=[0-9]+" | head -1 | cut -d= -f2); adb shell am stack remove $t >/dev/null 2>&1; sleep 4; now "swiped away"
adb shell input keyevent KEYCODE_SLEEP; for i in 1 2 3; do sleep 8; now "the screen off"; done; adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard
for i in $(seq 40); do bar | grep -q "is downloaded" && break; sleep 2; done; now "done"
adb shell cmd statusbar expand-notifications; sleep 3; shot 3-ready; tap "Radon Player 99" ; sleep 5; shot 4-question; now "the note tapped"
was=$(put); tap "Update" || tap "Install"; for i in $(seq 40); do [ "$(put)" != "$was" ] && break; sleep 1; done; sleep 3; say "in now: $(put)"
adb shell cmd statusbar collapse; app 20; now "opened after"; say "it says: $(ask updating)"
# With the app on the screen, Android's question comes by itself; and Cancel
say "$(ask "update 99.0.1 http://10.0.2.2:8765/app.apk")"; for i in $(seq 45); do front | grep -qi installer && break; sleep 2; done; now "on the screen the whole time"; shot 5-in-app
kill $S; say "the server was asked:"; tee -a "$O" < "$T/server.txt"
adb logcat -d | grep -E "AndroidRuntime|not allowed|ForegroundServiceStart|update:" | tail -30 | cut -c1-240 | tee -a "$O"; true
