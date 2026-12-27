#!/bin/bash
# Simplistic mode on the phone, for the website: the real phone app (a test build) on the checks' Android system, the mode
# on, each cover's song put on in turn and Now playing pictured. phone.sh APK SONGS OUT
set +e
PKG=org.omarchy.music; APK="$1"; S="$2"; g="$3"; mkdir -p "$g"; T="${RUNNER_TEMP:-/tmp}"
exec > >(tee "$g/result-phone.txt") 2>&1
say() { echo "SIMPLISTIC PHONE: $*"; }
inst=$(adb install -g "$APK" 2>&1 | tail -3 | tr '\n' ' '); case "$inst" in *Success*) ;; *) say "the app could not be installed: $inst"; exit 0;; esac
# Everything the app would ask about as it starts is answered before it is first opened, so nothing covers a picture
for op in MANAGE_EXTERNAL_STORAGE REQUEST_INSTALL_PACKAGES USE_FULL_SCREEN_INTENT; do adb shell appops set $PKG $op allow; done >/dev/null 2>&1
adb shell cmd deviceidle whitelist +$PKG >/dev/null 2>&1
cat > "$T/radon-2.xml" <<'X'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map><boolean name="simplistic" value="true" /><boolean name="tidal_notice_never" value="true" /></map>
X
adb push "$T/radon-2.xml" /data/local/tmp/radon-2.xml >/dev/null 2>&1; adb shell chmod 644 /data/local/tmp/radon-2.xml
adb shell "run-as $PKG sh -c 'mkdir -p shared_prefs && cat /data/local/tmp/radon-2.xml > shared_prefs/radon-2.xml'"
say "settings put in: $(adb shell "run-as $PKG cat shared_prefs/radon-2.xml" | grep -c simplistic)"
adb shell settings put system screen_off_timeout 1800000; adb shell svc power stayon true
adb shell cmd overlay enable com.android.internal.systemui.navbar.gestural >/dev/null 2>&1
adb shell settings put global sysui_demo_allowed 1
demo() { adb shell am broadcast -a com.android.systemui.demo "$@" >/dev/null 2>&1; }
demo -e command enter; demo -e command clock -e hhmm 0941; demo -e command notifications -e visible false
demo -e command battery -e level 100 -e plugged false; demo -e command network -e mobile hide; demo -e command network -e wifi show -e level 4 -e fully true
adb shell mkdir -p /sdcard/Music/Radon; mkdir -p "$T/push"; cp "$S"/*.flac "$T/push/"; adb push "$T/push/." /sdcard/Music/Radon/ >/dev/null 2>&1
adb shell content call --uri content://media --method scan_volume --arg external_primary >/dev/null 2>&1; sleep 5
adb shell am start -n $PKG/org.omarchy.music.MainActivity >/dev/null 2>&1; sleep 25
F1=/sdcard/Download/radon-shown.txt; F2=/sdcard/Android/data/$PKG/files/radon-shown.txt
ask() { adb shell rm -f $F1 $F2 >/dev/null 2>&1; adb shell "am broadcast -a org.omarchy.music.GALLERY -p $PKG --es do '$1'" >/dev/null 2>&1
  for i in $(seq 1 40); do r=$(adb shell "cat $F1 2>/dev/null || cat $F2 2>/dev/null" </dev/null | tr -d '\r'); [ -n "$r" ] && { printf '%s' "$r"; return 0; }; sleep 0.25; done; return 1; }
# how many windows of the app's are up: more than its own one is a message over it
wins() { adb shell dumpsys window windows </dev/null 2>/dev/null | tr -d '\r' | grep -cE "^ *Window #[0-9]+ Window\{[^}]*$PKG/"; }
adb exec-out screencap -p > "$T/d.png"; convert "$T/d.png" -quality 80 "$g/m-start.jpg"
say "the app says: $(ask status) · its windows: $(wins)"
ask "play $(head -1 "$S/list.tsv" | cut -f2)" >/dev/null; sleep 2; ask 'vis slim' >/dev/null; sleep 1
k=0; bad=0
while IFS=$'\t' read -r n name cols <&3; do
  r=""; for i in 1 2 3; do r=$(ask "play $name"); case "$r" in playing*) break;; esac; sleep 3; done
  case "$r" in playing*) ;; *) say "$n $name would not play: $r"; bad=$((bad+1)); continue;; esac
  sleep 2.2
  w=$(wins); for i in 1 2 3; do [ "$w" -le 1 ] && break; say "$n: a message was over the app ($w windows): closed"; adb shell input keyevent 4 </dev/null; sleep 1; w=$(wins); done
  adb exec-out screencap -p > "$T/s.png" </dev/null && convert "$T/s.png" -quality 84 "$g/m-$n.jpg" && k=$((k+1))
done 3< "$S/list.tsv"
say "$k pictures, $bad left out"
adb logcat -d -t 300 2>/dev/null | grep -iE "AndroidRuntime|FATAL" | head -10
